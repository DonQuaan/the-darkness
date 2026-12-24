"""Máy chất nhờn (slime) trong 2 slime chunk liền nhau, 14 tầng.

Slime sinh trên sàn (slime chunk, y < 40, bất kể ánh sáng) -> golem sắt lơ lửng trong rãnh dụ -> rơi xuống rãnh -> chết
(ngã + lửa trại linh hồn) -> hopper -> kho 25 rương đôi có lọc, đồ lạ và đồ tràn huỷ.
Công tắc tổng: cần gạt ở chỗ treo máy, có điện = chạy. TẮT = dispenser đổ nước vào sàn đá (waterlogged), nước phủ kín mọi tầng
nên không sinh. Bản vẽ ở trạng thái TẮT: sàn đã có nước, dispenser cầm xô rỗng.
Đặt bằng mod dqmay: mod đặt khối không kích observer nên mọi dispenser cùng pha, và lúc máy chạy mod chỉ cho slime sinh quanh đó.

Toạ độ trong file này: x, z tính từ góc tây bắc cụm chunk (sàn x 0..15, z 0..31); y là y THẾ GIỚI.
Ý tưởng farm slime chunk + golem dụ + rơi chết là của cộng đồng (ilmango, minecraft.wiki Tutorial:Slime farming);
bố cục, công tắc nước qua đá waterlogged và dây observer-dispenser là tự dựng.

Chạy: python may_slime.py            -> xuất ra/slime.{litematic,nbt,json}
      python may_slime.py h3 dat     -> dán lên máy thử (thế giới "that")
"""
import json
import sys
import tempfile
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
import modun
from build import Build, Int, doc_nbt, luu_nbt

SO_TANG, CACH = 14, 4            # CACH 4: dispenser/observer nằm trong sàn không thò xuống hộp sinh 2,08 của tầng dưới
F0 = 36 - CACH * (SO_TANG - 1)   # sàn thấp nhất; sàn cao nhất 36 (sinh ở 37 < 40)
YB = F0 - 6                      # hopper đáy rãnh
NOC = F0 + CACH * SO_TANG        # nóc (40): slime không sinh trên y >= 40
YA = 101                         # chân người treo máy: cách đáy rãnh < 128 nên slime không biến mất giữa đường
RONG = 3                         # rãnh rộng 3: slime to (2,04) lọt
CHUNK = (16, -64)              # ví dụ: tự tìm cụm hai slime chunk theo seed của bạn
VUNG_TRONG = []                  # (lo, hi): chỉ những hộp này được ghi "air" khi dán, còn lại giữ nguyên địa hình


def _trong(x1, y1, z1, x2, y2, z2):
    VUNG_TRONG.append(((x1, y1, z1), (x2, y2, z2)))


def _bien(b, p, dong, huong=None, rot=0):
    b.sign(p, dong, huong=huong, rot=rot, glow=True, mau="white", loai="dark_oak", replace=True)


def _san(b):
    """Sàn đá nửa trên. Mỗi sàn phía trên một tầng mang 2 dây observer-dispenser để tắt tầng dưới nó."""
    for k in range(SO_TANG + 1):
        y = F0 + CACH * k
        b.fill((0, y, 0), (15, y, 31), "smooth_stone_slab[type=top]")
        if k < SO_TANG:
            for x in (1, 7, 14):
                for z in (2, 9, 16, 23, 29):
                    b.set((x, y + 2, z), "light[level=15]")  # chặn quái thường; slime trong slime chunk không sợ sáng
        if k < SO_TANG:
            # cổng rào MỞ ở mép sàn: slime đi xuyên rồi rơi, nhưng nước không qua được nên nước công tắc phủ kín sàn
            # (không có cổng, nước chảy thẳng ra rãnh và chỉ phủ 3 cột mép)
            for x, huong in ((-1, "east"), (16, "west")):
                for z in range(32):
                    b.set((x, y + 1, z), f"oak_fence_gate[facing={huong},in_wall=false,open=true,powered=false]")
        if not k:
            continue
        # dây truyền xung: observer -> khối nốt -> observer...; khối nốt cấp điện cho dispenser cạnh nó.
        # Dây không chứa block entity nên /place lần hai không tạo xung mới: nhờ vậy dán 2 lần là mọi dispenser cùng pha.
        for x, x_dis, huong in ((4, 3, "west"), (11, 12, "east")):
            for z in range(32):
                if z % 2:
                    b.set((x, y, z), "note_block[instrument=harp,note=0,powered=false]", replace=True)
                    b.dispenser((x_dis, y, z), huong, [(4, "bucket", 1)], replace=True)  # đổ/hút nước ở tấm đá bên cạnh
                    b.set((2 * x_dis - x, y, z), "smooth_stone_slab[type=top,waterlogged=true]", replace=True)
                else:
                    b.set((x, y, z), "observer[facing=north,powered=false]", replace=True)


def _ranh(b):
    for x1 in (-RONG, 16):
        giua = x1 + 1
        for x in range(x1, x1 + RONG):
            b.fill((x, YB - 1, 0), (x, YB - 1, 31), "smooth_stone", mode="keep")
            for z in range(32):
                f = "east" if x < giua else "west" if x > giua else "south" if z < 16 else "north"
                if z == 16:  # hàng z=16 gom về kho (1, YB, 16)
                    f = "east" if x1 < 0 else "west"
                b.hopper((x, YB, z), f)
                b.set((x, YB + 1, z), "soul_campfire[lit=true,facing=north,signal_fire=false,waterlogged=false]")
    for x in range(0, 16):  # đường hopper dưới sàn đáy
        b.hopper((x, YB, 16), "down" if x == 1 else "west" if x > 1 else "east")
    b.fill((0, YB + 1, 0), (15, F0 - 1, 31), "stone")  # bít khoảng dưới sàn đáy kẻo slime chui vào nằm đó
    for x in (-RONG - 1, 16 + RONG):
        b.fill((x, YB - 1, -1), (x, NOC + 1, 32), "glass", mode="keep")
    for z in (-1, 32):
        b.fill((-RONG, YB - 1, z), (15 + RONG, NOC + 1, z), "glass", mode="keep")
    _trong(-RONG, YB + 1, 0, 15 + RONG, NOC + 1, 31)
    for k in (1, 4, 7, 10, 13):  # golem NoAI đứng yên trên không, Kháng V nên slime không làm hại
        for x in (-2.25, 18.25):
            for z in (8, 24):
                b.entity("iron_golem", (x, F0 + CACH * k + 1, float(z)), {
                    "NoAI": 1, "PersistenceRequired": 1,
                    "active_effects": [{"id": "minecraft:resistance", "amplifier": 4, "duration": -1}]})


def _cong_tac(b):
    """Cột observer từ cần gạt xuống, mỗi sàn rẽ một hàng sang tây tới 2 dây. Đổi cần 1 lần = 1 xung = đổ hoặc hút."""
    day = F0 + CACH
    for y in range(day, YA + 1):
        b.set((20, y, -1), "observer[facing=up,powered=false]", replace=True)
    for k in range(1, SO_TANG + 1):
        for x in range(4, 20):
            b.set((x, F0 + CACH * k, -1), "observer[facing=east,powered=false]", replace=True)
    b.set((20, YA + 1, -2), "smooth_stone")
    b.set((20, YA + 1, -1), "lever[face=wall,facing=south,powered=false]")


def _kho(b):
    b.put(modun.kho_loc(["slime_ball"] * 5, tang=5), (1, YB - 2, 16))  # 5 cột x 5 tầng = 25 rương đôi
    # một lớp đá ngăn đường gom (y=YB) với hàng lọc: hopper lọc hút được từ hopper phía trên và làm đồ lọt vào bộ huỷ
    b.fill((0, YB - 1, 16), (15, YB - 1, 16), "smooth_stone", mode="keep")
    b.hopper((1, YB - 1, 16), "down", replace=True)
    s = YB - 10  # sàn phòng kho: -32
    # hầm kho: chừa trống quanh mạch lọc (đá tự nhiên đè lên sẽ cắt dây) và xây vỏ chặn nước ngầm
    _trong(0, s + 1, 12, 15, YB - 2, 18)
    b.fill((0, s, 11), (15, YB - 2, 11), "smooth_stone", mode="keep")
    b.fill((0, s, 12), (15, s, 18), "glass", mode="keep")
    for x in (-1, 16):
        b.fill((x, s, 11), (x, YB - 3, 18), "smooth_stone", mode="keep")
    b.fill((0, s, 19), (20, s, 22), "glass", mode="keep")  # sàn kính: phòng kho nằm trong slime chunk, kính không cho sinh
    b.fill((0, s + 7, 19), (20, s + 7, 22), "smooth_stone", mode="keep")
    for x1, x2, z1, z2 in ((-1, -1, 19, 22), (0, 20, 23, 23)):
        b.fill((x1, s, z1), (x2, s + 7, z2), "smooth_stone", mode="keep")
    _trong(0, s + 1, 19, 19, s + 6, 22)
    for x in (2, 8, 14, 18):
        b.set((x, s + 6, 21), "lantern[hanging=true,waterlogged=false]")
    _bien(b, (15, s + 2, 22), ["KHO SLIME", "25 rương đôi", "đồ thừa tự huỷ", "lên: cửa phải"], huong="north")


def _thang(b):
    """Lên bằng cột bong bóng, xuống bằng hố rơi có nước đỡ; thêm thang leo từ mặt đất lên chỗ treo máy."""
    s = YB - 10
    san = YA - 1
    b.fill((20, san, -2), (22, san, 22), "smooth_stone", mode="keep")  # lối đi nằm ngoài 2 chunk, không che cột sinh
    _trong(20, YA, 0, 22, YA + 2, 17)
    for z in (-1, 6, 12, 22):  # đèn lối đi: đêm không cho quái sinh trên lối
        b.set((22, YA + 2, z), "light[level=15]", giu=True)
    for z_gieng in (19, 21):
        for y in range(s, YA + 2):
            for x, z in ((20, z_gieng), (22, z_gieng), (21, z_gieng - 1), (21, z_gieng + 1)):
                cua = x == 20 and (s + 1 <= y <= s + 2 or y >= YA)
                if not cua:
                    b.set((x, y, z), "glass", giu=True)
    b.set((21, s, 21), "soul_sand", replace=True)
    b.set((21, s, 19), "water[level=0]", replace=True)  # hố đỡ chìm dưới sàn nên nước không tràn ra phòng
    b.set((21, s - 1, 19), "smooth_stone", giu=True)
    b.o.pop((21, san, 19), None)  # miệng hố ở lối đi
    for y in range(s + 1, YA):
        b.set((21, y, 21), "bubble_column[drag=false]", replace=True)
    _trong(21, s + 1, 19, 21, YA + 1, 19)
    _trong(21, YA, 21, 21, YA + 1, 21)
    b.fill((20, s, 18), (22, s + 7, 18), "smooth_stone", mode="keep")
    _trong(20, s + 1, 19, 20, s + 2, 22)
    # 2 biển chắn nước ở cửa cột bong bóng, người đi xuyên qua
    b.set((20, s + 2, 20), "smooth_stone", replace=True)
    _bien(b, (20, s + 1, 21), ["", "LÊN", "", ""], rot=4)
    _bien(b, (20, s + 2, 21), ["", "LÊN", "", ""], huong="south")
    # thang leo từ mặt đất (y 71-75)
    for y in range(62, YA):
        b.set((23, y, 8), "smooth_stone", giu=True)
        b.set((22, y, 8), "ladder[facing=west,waterlogged=false]", replace=True)
    b.set((22, san, 8), "ladder[facing=west,waterlogged=false]", replace=True)
    _trong(21, 68, 7, 21, 78, 9)


def _bien_chi(b):
    y = YA
    _bien(b, (22, y, 16), ["ĐỨNG TREO MÁY", "ngay ô này", "cao y=%d" % YA, "chờ 1 phút"], rot=4)
    _bien(b, (22, y, 2), ["CẦN GẠT <-", "Gạt cần: CHẠY", "Gạt lại: TẮT", "(sàn ngập nước)"], rot=4)
    _bien(b, (22, y, 4), ["Kẹt ngược:", "phá cần, đặt", "lại, gạt 1 lần", ""], rot=4)
    _bien(b, (22, y, 18), ["LẤY SLIME", "hố giữa: xuống", "kho (nước đỡ)", "hố xa: lên lại"], rot=4)


def may():
    VUNG_TRONG.clear()
    b = Build("slime", "DQ", "Máy slime 14 tầng trong 2 slime chunk. Dán đúng slime chunk.")
    _san(b)
    _ranh(b)
    _cong_tac(b)
    _kho(b)
    _thang(b)
    _bien_chi(b)
    goc_nbt = b.structure

    def cau_truc(path, khong_khi=True):
        """Chỉ ghi air trong VUNG_TRONG: ghi cả hộp bao thì /place xoá mất địa hình phía trên máy."""
        goc_nbt(path, khong_khi=False)
        t = doc_nbt(path)
        lo, _ = b.bbox()
        co = set(b.o)
        for a, c in VUNG_TRONG:
            for x in range(a[0], c[0] + 1):
                for y in range(a[1], c[1] + 1):
                    for z in range(a[2], c[2] + 1):
                        if (x, y, z) not in co:
                            co.add((x, y, z))
                            t["blocks"].append({"state": Int(0), "pos": [Int(x - lo[0]), Int(y - lo[1]), Int(z - lo[2])]})
        luu_nbt(path, t)
        return path

    b.structure = cau_truc
    return b


def goc_dan(b, chunk=CHUNK):
    lo, _ = b.bbox()
    return (chunk[0] + lo[0], lo[1], chunk[1] + lo[2])


NANG_SUAT = ("Đặt bằng mod dqmay trên máy thử đúng hạt giống, một người đứng ở chỗ treo máy: ban ngày 6.015 slimeball/giờ (24.037 tick), "
             "ban đêm 6.519/giờ (24.045 tick). Đặt trên hang lưu huỳnh chỉ còn khoảng 3.630/giờ nên lệnh thử tự tránh vùng đó")

CACH_DUNG = [
    "Leo thang lên cao (hoặc tới bằng cột dịch chuyển), gạt cần ở đầu bắc lối đi: máy chạy",
    "Đứng yên ở ô có biển ĐỨNG TREO MÁY. Đi xa quá 16 ô là máy nghỉ",
    "Lấy đồ: nhảy xuống hố giữa hai cột kính (có nước đỡ), rương ở dưới; lên lại bằng cột bong bóng",
    "Tắt: gạt cần lại, đợi khoảng 30 giây cho nước phủ kín sàn. Nếu kẹt ngược: phá cần, đặt lại, gạt 1 lần",
]


def xuat():
    b = may()
    ra = DAY / "ra"
    b.litematic(ra / "slime.litematic")
    b.structure(ra / "slime.nbt")
    lo, _ = b.bbox()
    tinh = lambda p: [p[i] - lo[i] for i in range(3)]
    thong_tin = {
        "ten": "slime", "chieu": "overworld", "kichThuoc": list(b.size()),
        "choDung": tinh((21, YA, 16)), "congTac": tinh((20, YA + 1, -1)),
        "kho": "25 rương đôi slimeball ở phòng kho y=-31..-25 (xuống bằng hố rơi vào nước), đồ lạ và đồ tràn huỷ bằng lava",
        "yeuCauCho": f"Thế giới thường, đúng 2 slime chunk liền nhau theo hướng bắc nam, đất khô cao 63-90, góc máy ở y={lo[1]}, cách Căn cứ từ 160 khối. "
                     "Bấm Xem thử ở gần chỗ muốn đặt: nếu sai chỗ, máy tự chỉ toạ độ đúng gần nhất.",
        "slimeChunk": [[-lo[0], -lo[2]], [-lo[0], 16 - lo[2]]], "yGoc": lo[1], "chiSinh": "minecraft:slime",
        "nangSuat": NANG_SUAT,
        "msptThem": 0.6,  # bật trừ tắt, đo 2 lần trên máy thử: 10,7 so với 9,9-10,2 ms
        "cachDung": CACH_DUNG,
    }
    (ra / "slime.json").write_text(json.dumps(thong_tin, ensure_ascii=False, indent=1), encoding="utf-8")
    return b


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    b = xuat()
    khoi, do, _ = b.materials()
    print(b.stats(), "gốc dán", goc_dan(b))
    print("cảnh báo:", *[c for c in b.check()][:15], sep="\n  ")
    if len(sys.argv) > 2 and sys.argv[2] == "dat":
        import thu
        m = thu.May(sys.argv[1])
        ban = m.dat(b, goc_dan(b), don=False)
        def trong_vung(d):
            v = tuple(int(x) for x in d[1:d.index(")")].split(","))
            return any(all(a[i] <= v[i] <= c[i] for i in range(3)) for a, c in VUNG_TRONG)

        loi = [d for d in ban.so_khoi(bo_qua=("waterlogged",)) if "thừa" not in d or trong_vung(d)]
        print("khác bản vẽ:", len(loi), *loi[:20], sep="\n  ")
