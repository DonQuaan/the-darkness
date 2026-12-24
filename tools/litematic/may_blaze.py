"""Máy quỷ lửa (blaze): spawner đặt sẵn trong file, xếp thành một cột trong buồng tối 9x9 -> rơi xuống sàn nước
(nước đẩy về giữa và làm blaze mất máu) -> rơi vào rãnh đánh 1x3 -> người chơi chém qua khe dưới phiến (một nhát
quét trúng cả rãnh), blaze không nhìn thấy người nên không bắn -> hopper -> kho 25 rương đôi lọc que, đồ lạ và đồ
tràn huỷ.
Công tắc: cần gạt. TẮT = 4 đèn redstone trong tường buồng sáng lên, spawner chỉ sinh khi ánh sáng khối <= 3.
Không observer, không đồng hồ: trạng thái nằm trong khối nên khởi động lại hay bỏ nạp chunk không lệch.

Gốc toạ độ trong file này: spawner thấp nhất ở (0,0,0).
Ý tưởng dồn blaze rồi chém qua khe, đẩy bằng dòng chảy, là của cộng đồng (gnembon, Cheesedud6, EthosLab,
minecraft.wiki Tutorial:Blaze farming). Bố cục, sàn nước làm yếu, công tắc đèn là tự dựng.

Chạy: python may_blaze.py            -> xuất ra/blaze.{litematic,nbt,json}
      python may_blaze.py h2 do      -> dán lên máy thử, cho người chơi giả đánh, đo que/giờ
"""
import json
import sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
import modun
from build import Build, Int, Short, doc_nbt, luu_nbt

LONG = (0, 3, 6)          # y của các spawner; cao hơn nữa thì người đánh ra ngoài tầm 16 khối
NOC = 9                   # nóc buồng: trên đỉnh hộp sinh cao nhất (y 7 + 1,8)
NEN = "stone_bricks"      # vỏ phải đặc để đèn redstone bên ngoài không lọt vào buồng
CAN = (4, -8, 1)          # cần gạt
DUNG = (2, -9, 0)         # ô đứng đánh
NGUONG_SANG = 3           # spawner chỉ sinh khi ánh sáng khối <= ngưỡng
# các hộp ruột máy phải rỗng. Ngoài các hộp này file .nbt không ghi air nên dán vào lòng đất không tạo hang tối quanh máy
RUOT = (((-4, -6, -4), (4, 8, 4)), ((0, -7, -4), (0, -7, 4)), ((0, -9, -1), (0, -8, 1)), ((1, -9, -1), (1, -9, 1)),
        ((2, -9, -2), (4, -8, 3)), ((4, -18, 3), (4, -10, 3)), ((0, -18, -4), (13, -11, 2)), ((0, -18, 3), (13, -11, 4)))
O = range(-1, 2)          # ô đánh dài 3 khối theo z: một nhát quét trúng cả ba


def _spawner(b, p):
    b.set(p, "spawner", be={"id": "minecraft:mob_spawner",
                            "SpawnData": {"entity": {"id": "minecraft:blaze"},
                                          "custom_spawn_rules": {"block_light_limit": [Int(0), Int(NGUONG_SANG)]}},
                            "Delay": Short(100), "MinSpawnDelay": Short(200), "MaxSpawnDelay": Short(800),
                            "SpawnCount": Short(4), "MaxNearbyEntities": Short(6),
                            "RequiredPlayerRange": Short(16), "SpawnRange": Short(4)})


def _nuoc(b, p, muc):
    b.set(p, f"water[level={muc}]")


def _cong_dong_nuoc(b, p, huong="east"):
    # cổng rào mở: không va chạm nên blaze đi/rơi qua, nhưng nước không chảy vào được
    b.set(p, f"warped_fence_gate[facing={huong},in_wall=false,open=true,powered=false]")


def _buong(b):
    b.fill((-5, -7, -5), (5, NOC, 5), NEN, mode="hollow")
    b.o = {p: v for p, v in b.o.items() if not (p[1] == -7 and p[0] == 0 and abs(p[2]) <= 4)}  # rãnh giữa
    # sàn nước y=-6: nguồn ở hai vách x=±4 chảy vào giữa
    for z in range(-4, 5):
        for muc, x in enumerate((4, 3, 2, 1)):
            _nuoc(b, (x, -6, z), muc)
            _nuoc(b, (-x, -6, z), muc)
        _cong_dong_nuoc(b, (0, -6, z))
    # rãnh y=-7: nguồn ở hai đầu chảy vào, cổng rào chặn nước trước ô đánh nên đoạn giữa khô
    for muc, z in enumerate((4, 3, 2)):
        _nuoc(b, (0, -7, z), muc)
        _nuoc(b, (0, -7, -z), muc)
    for z in (-1, 1):
        _cong_dong_nuoc(b, (0, -7, z), "south")
    for z in (-5, -4, -3, -2, 2, 3, 4, 5):
        b.set((0, -8, z), NEN)
    for z in (-5, 5):
        b.set((0, -7, z), NEN, giu=True)
    for y in LONG:
        _spawner(b, (0, y, 0))
        # con nào rơi trúng đỉnh spawner thì chết cóng, không nằm đó chiếm chỗ trong trần 6 con
        b.set((0, y + 1, 0), "powder_snow")


def _o_danh(b):
    for z in O:
        # phiến nửa dưới kê blaze cao hơn người nửa khối: mắt blaze (2,03) bị che cả khi người đứng lẫn khi ngồi
        b.set((0, -9, z), "smooth_stone_slab[type=bottom,waterlogged=false]")
        b.hopper((0, -10, z), "down" if z == 0 else "north" if z > 0 else "south")
        b.hopper((1, -10, z), "west")  # que văng ra phía khe
        # khe: hở dưới, phiến nửa trên che tầm mắt, người vẫn ngắm xuống chân blaze được
        b.set((1, -8, z), "smooth_stone_slab[type=top,waterlogged=false]")
    for y in (-9, -8):
        for z in O:
            b.set((-1, y, z), NEN)
        for x in (-1, 0, 1):
            for z in (-2, 2):
                b.set((x, y, z), NEN)
    for z in O:
        b.set((-1, -10, z), NEN)


def _phong_danh(b):
    b.fill((1, -10, -3), (5, -10, 4), "smooth_stone", mode="keep")
    b.set((2, -10, 0), "yellow_concrete", replace=True)  # ô đứng
    for y in (-9, -8, -7):
        b.fill((5, y, -3), (5, y, 4), NEN, mode="keep")
        for z in (-3, 4):
            b.fill((1, y, z), (4, y, z), NEN, mode="keep")
        for z in (-2, 2, 3):
            b.set((1, y, z), NEN, giu=True)
    b.fill((1, -7, -3), (4, -7, 4), NEN, mode="keep")  # trần phần thò ra ngoài buồng
    # đèn hồn (sáng 10): đèn thường (15) hắt qua khe vào buồng tới mức 2, sát ngưỡng sinh
    b.set((4, -8, -2), "soul_lantern[hanging=true,waterlogged=false]")
    for y, nua in ((-9, "lower"), (-8, "upper")):
        b.set((5, y, -2), f"oak_door[facing=west,half={nua},hinge=left,open=false,powered=false]", replace=True)


def _cong_tac(b):
    """Cần TẮT -> đuốc sáng -> tháp đuốc 14 khối -> vòng dây -> 4 đèn sáng -> spawner ngừng. Mặc định TẮT."""
    b.set(CAN, "lever[face=wall,facing=west,powered=false]")
    b.set((6, -8, 1), "redstone_wall_torch[facing=east,lit=true]")
    sang = True
    for y in range(-7, 4, 2):
        b.set((6, y, 1), NEN)
        sang = not sang
        b.set((6, y + 1, 1), f"redstone_torch[lit={'true' if sang else 'false'}]")
    # vòng dây trên gờ y=3, khối gờ bị cấp nguồn yếu làm đèn sát nó sáng
    vong = [(6, z) for z in range(-6, 7)] + [(-6, z) for z in range(-6, 7)] + \
           [(x, z) for x in range(-5, 6) for z in (-6, 6)]
    for x, z in vong:
        b.set((x, 3, z), NEN, giu=True)
        if (x, z) == (6, 1):
            continue  # đỉnh tháp đuốc nằm ngay đây
        if (x, z) == (-3, 6):
            b.set((x, 4, z), "repeater[facing=east,delay=1,locked=false,powered=true]")
            continue
        ns, ew = abs(x) == 6, abs(z) == 6
        noi = {"north": "side" if ns and z > -6 else "none", "south": "side" if ns and z < 6 else "none",
               "west": "side" if ew and x > -6 else "none", "east": "side" if ew and x < 6 else "none"}
        b.set((x, 4, z), "redstone_wire[" + ",".join(f"{k}={v}" for k, v in noi.items()) + ",power=%d]" % _muc(x, z))
    for p in ((5, 3, 0), (-5, 3, 0), (0, 3, 5), (0, 3, -5)):
        b.set(p, "redstone_lamp[lit=true]", replace=True)


def _muc(x, z):
    """Mức tín hiệu của dây trên vòng lúc TẮT (để dán xong đã đúng trạng thái)."""
    if x == 6:
        return max(0, 15 - (abs(z - 1) - 1))
    if z == -6:
        return max(0, 15 - (6 + 6 - x))
    if z == 6 and x > -3:
        return max(0, 15 - (4 + 6 - x))
    if z == 6:
        return 15 - (-4 - x)
    return 15 - 2 - (6 - z)


def _kho(b):
    b.put(modun.kho_loc(["blaze_rod"] * 5, tang=5), (0, -11, 0))
    # vỏ chặn nước ngầm quanh hầm kho, sàn và lối đi trước rương
    for x in (-1, 14):
        b.fill((x, -19, -5), (x, -11, 5), NEN, mode="keep")
    for z in (-5, 5):
        b.fill((0, -19, z), (13, -11, z), NEN, mode="keep")
    # sàn phiến nửa dưới: khoảng tối dưới mạch lọc không sinh được quái
    b.fill((0, -19, -4), (13, -19, 2), "smooth_stone_slab[type=bottom,waterlogged=false]", mode="keep")
    b.fill((0, -19, 3), (13, -19, 4), "smooth_stone", mode="keep")  # lối đi có đèn lồng đứng
    b.fill((0, -10, -4), (13, -10, 4), NEN, mode="keep")
    b.o.pop((4, -10, 3))  # miệng thang
    for y in range(-18, -9):
        b.set((5, y, 3), NEN, giu=True)
        b.set((4, y, 3), "ladder[facing=west,waterlogged=false]", replace=True)
    for x in (1, 7, 12):
        b.set((x, -18, 4), "lantern[hanging=false,waterlogged=false]")


def _bien(b):
    def bien(p, dong, huong):
        b.sign(p, dong, huong=huong, glow=True, mau="white", loai="dark_oak")

    bien((2, -8, -2), ["ĐỨNG Ô VÀNG", "chém vào khe", "kiếm Looting +", "Lưỡi Quét"], "south")
    bien((4, -8, 0), ["CẦN GẠT ->", "bật: CHẠY", "tắt: đèn sáng,", "ngừng sinh"], "west")
    bien((3, -8, 3), ["LẤY QUE", "xuống thang", "25 rương đôi", "đồ thừa tự huỷ"], "north")
    bien((4, -8, -1), ["Đừng đặt đuốc", "gần buồng quỷ:", "sáng là spawner", "ngừng"], "west")
    bien((8, -16, 4), ["KHO QUE LỬA", "thang: lên chỗ", "đứng đánh", ""], "north")


def may():
    b = Build("blaze", "DQ", "Máy quỷ lửa 3 spawner, đứng chém. Đặt ở Overworld.")
    _buong(b)
    _o_danh(b)
    _phong_danh(b)
    _cong_tac(b)
    _kho(b)
    _bien(b)
    goc_nbt = b.structure

    def cau_truc(path, khong_khi=True):
        goc_nbt(path, khong_khi=False)
        t, (lo, _), co = doc_nbt(path), b.bbox(), set(b.o)
        for a, c in RUOT:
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


# số đo trên máy thử standard-3, 23/12/2026: tick sprint 72.040 tick, người chơi giả chém mỗi 12 tick,
# kiếm Sharpness V + Looting III + Lưỡi Quét III, đủ mod
NANG_SUAT = ("khoảng 2.350-2.600 que quỷ lửa/giờ khi chém liên tục bằng kiếm Looting III + Lưỡi Quét "
             "(đo 2.353 trong 18.000 tick, 2.589 trong 72.000 tick, 2.643 sau nạp lại chunk, bằng người chơi giả; "
             "người thật chém thưa hơn thì ít hơn); khoảng 70 cấp XP trong giờ đầu")
MSPT_THEM = 0.5           # máy thử: 3,85 ms lúc tắt, 4,38 ms lúc bật và đang chém


def thong_tin(b, nang=NANG_SUAT, mspt=MSPT_THEM):
    lo, _ = b.bbox()
    tinh = lambda p: [p[i] - lo[i] for i in range(3)]
    return {
        "ten": "blaze", "chieu": "overworld", "kichThuoc": list(b.size()),
        "choDung": tinh(DUNG), "congTac": tinh(CAN),
        "kho": "25 rương đôi que quỷ lửa dưới phòng đánh (xuống bằng thang), đồ lạ và đồ tràn huỷ bằng lava",
        "yeuCauCho": "Overworld (Nether không dùng được: nước bay hơi), tránh sông/biển. Hộp %d x %d x %d (x, y, z); "
                     "sàn phòng đánh ở cao %d tính từ góc dán, kho nằm dưới sàn đó. Đặt ngầm được (file chỉ dọn ruột máy)."
                     % (*b.size(), DUNG[1] - 1 - lo[1]),
        "nangSuat": nang,
        "msptThem": mspt,
        "cachDung": [
            "Dán bằng /place template thì gõ lệnh HAI lần liền (lần đầu vài linh kiện có thể rụng). Không cần đổ nước hay nạp gì",
            "Vào cửa gỗ phía đông, đứng ô bê tông vàng, quay mặt vào khe",
            "Gạt cần cạnh cửa: đèn trong buồng tắt, máy chạy",
            "Chém vào khe bằng kiếm Looting III + Lưỡi Quét, đợi thanh đòn đầy rồi chém. Đừng đứng chỗ khác khi chém",
            "Lấy que: xuống thang góc phòng, mở 25 rương đôi",
            "Nghỉ: gạt tắt cần, chém nốt con còn lại. Để bật mà không chém thì quỷ dồn tới khoảng 50 con (vẫn không bắn được)",
            "Đừng đặt đuốc trong hay sát buồng quỷ: sáng là spawner ngừng",
        ],
    }


def xuat(b=None, **kw):
    b = b or may()
    ra = DAY / "ra"
    b.litematic(ra / "blaze.litematic")
    b.structure(ra / "blaze.nbt")
    (ra / "blaze.json").write_text(json.dumps(thong_tin(b, **kw), ensure_ascii=False, indent=1), encoding="utf-8")
    return b


def do(may_thu, tick=72000):
    """Dán lên máy thử (thế giới "trong"), người chơi giả đánh `tick` tick, in số spawner sinh / cách chết / que mỗi giờ."""
    import thu
    m = thu.May(may_thu).san_sang("trong")
    ban = m.dat(may(), (0, 100, 0))
    print("khác bản vẽ:", ban.so_khoi()[:10])
    m.day_chu(DEM_SC, "/data/world/scripts/dem.sc")
    m.r("script unload dem", "script load dem")
    ban.gat(CAN)
    kiem = 'netherite_sword[enchantments={"minecraft:sharpness":5,"minecraft:looting":3,"minecraft:sweeping_edge":3}]'
    ban.bot("Danh", DUNG, nhin=(0.5, -8.1, 0.5), tay=kiem, lam=["attack interval 12"])
    ban.sprint(2400)
    m.r("script in dem run reset()")
    a = ban.dem()
    nhanh = ban.sprint(tick)
    c = ban.dem()
    que, gt = c.kho["blaze_rod"] - a.kho["blaze_rod"], c.gt - a.gt
    print("que/giờ:", round(que * 72000 / gt), "trong", gt, "tick |", m.r("script in dem run xem()"),
          "| đồ rơi", dict(c.roi), "| thực thể", dict(c.thuc_the), "|", nhanh["log"])
    return ban


# đếm blaze sinh ra và cách chết; "co-nguoi" = còn tính công người chơi nên rơi que
DEM_SC = """__config() -> {'scope' -> 'global'};
global_s = 0; global_d = {};
entity_load_handler('blaze', _(e, new) -> if(new, global_s += 1; entity_event(e, 'on_death', '_chet')));
_chet(e, ly) -> (k = ly + if((query(e, 'nbt', 'last_hurt_by_player_memory_time') || 0) > 0, ' co-nguoi', ' khong'); global_d:k = (global_d:k || 0) + 1);
xem() -> str('sinh=%d chet=%s', global_s, global_d);
reset() -> (global_s = 0; global_d = {});
"""


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    if sys.argv[2:3] == ["do"]:
        do(sys.argv[1], *map(int, sys.argv[3:4]))
    else:
        b = xuat()
        print(b.stats())
        print("cảnh báo:", *b.check()[:25], sep="\n  ")
