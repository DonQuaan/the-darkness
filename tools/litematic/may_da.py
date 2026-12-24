"""Máy đá cuội TNT treo máy (26.4.1, đã thử với Lithium): duper TNT nổ trong buồng sinh đá, nước gom đá về 28 rương đôi.

Cơ chế học từ hai file mẫu của cộng đồng (chỉ lấy ý tưởng, bố trí ở đây tự dựng và tự đo):
- lõi duper "observer" 10 khối và ô sinh đá bằng lá ngậm nước + lava: "Cobblestone farm" (herb_mc);
- cùng lõi duper đó trong "9b-day CobbleFactory" (MatiMan1).

Đo trên máy thử (tick sprint, 2 giờ game): khoảng 46.000 đá cuội/giờ vào kho; TNT phá khoảng 95.000 khối/giờ, phần còn lại
cháy trong lava của buồng hoặc bị quả sau nổ mất. Kho 28 rương đôi đầy sau khoảng 2 giờ.
Gốc (0,0,0) = cửa sập thả TNT. Buồng đá ở dưới, duper ở trên, kho ở đáy, cần gạt ở lối đi kho.
Chạy file này để ghi ra/da.litematic, ra/da.nbt, ra/da.json."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import modun
from build import Build

B = "obsidian"
DE = "smooth_stone"
CHU_KY = (2, 4)                      # dong_ho(tầng, trễ): một quả TNT mỗi 2+4*tầng*trễ = 34 tick (2.117 quả/giờ)
TRE_CUA = 15                         # số repeater trễ 1 thêm vào đường cửa sập: cửa mở khi quả TNT được 58 tick.
                                     # Quả sau đặt chân lên cửa từ tuổi 29 (đo), lần mở trước đó rơi vào tuổi 24 nên không lọt sớm
BUONG = range(-11, -5)               # 6 lớp ô đá, tâm nổ ở khoảng y=-8,6
DAY_BE = BUONG[0] - 9                # lớp nước gom đồ (cách tâm nổ hơn 8 khối nên đá rơi không bị nổ mất)
CHAN = DAY_BE - 12                   # sàn lối đi trước rương
LAN = range(-3, 4)                   # 7 cột kho
TANG = 4                             # số tầng rương đôi mỗi cột: 7 x 4 = 28 rương đôi
LAVA = {(-1, -2), (2, -1), (1, 2), (-2, 1)}
O_DA = {(x + dx, z + dz) for x, z in LAVA for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))}
LA = {(0, -3), (1, -2), (-2, -1), (-3, 0), (3, 0), (2, 1), (-1, 2), (0, 3)}
GIENG = {(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)}
LA_NUOC = "oak_leaves[distance=7,persistent=true,waterlogged=true]"


def _day(b, p, manh=0, **noi):
    b.set((p[0], p[1] - 1, p[2]), B, giu=True)
    modun._day(b, p, manh, **noi)


def _lap(b, p, vao, tre=1, bat=False):
    b.set((p[0], p[1] - 1, p[2]), B, giu=True)
    b.set(p, "repeater[facing=%s,delay=%d,locked=false,powered=%s]" % (vao, tre, "true" if bat else "false"))


def buong(b):
    """Buồng sinh đá trong vỏ obsidian kín trên và quanh: nổ không chạm được mạch."""
    for y in BUONG:
        for x in range(-4, 5):
            for z in range(-4, 5):
                o = (x, z)
                if o in GIENG:
                    continue
                b.set((x, y, z), "cobblestone" if o in O_DA else "lava[level=0]" if o in LAVA else LA_NUOC if o in LA else B)
    y = BUONG[0] - 1                                         # đáy: lá đỡ cột lava, chỗ khác để đá rơi qua
    for x in range(-4, 5):
        for z in range(-4, 5):
            if (x, z) in LAVA:
                b.set((x, y, z), LA_NUOC)
            elif max(abs(x), abs(z)) == 4:
                b.set((x, y, z), B)
    for y in range(BUONG[-1] + 1, 0):                        # trần dày tới sát cửa sập, chừa một lỗ 1x1 cho TNT rơi
        for x in range(-4, 5):
            for z in range(-4, 5):
                if (x, z) != (0, 0):
                    b.set((x, y, z), B)
    for y in range(DAY_BE + 1, BUONG[0] - 1):                # giếng đá rơi
        for i in range(-4, 5):
            for p in ((i, y, -4), (i, y, 4), (-4, y, i), (4, y, i)):
                b.set(p, B, giu=True)


def be_gom(b):
    """Bể nước đẩy đá về nam qua HAI hàng hopper (z=1, z=2). Đá lọt qua (hopper bận hoặc kho đầy) bị nước đẩy tiếp trên
    băng xanh ở z=3 rồi rơi xuống hố lava ở z=4: đồ thừa tự huỷ, không tốn redstone. Vạc lava đã thử và bỏ: đồ dừng trên
    vành vạc, chất hàng nghìn món."""
    y = DAY_BE
    for x in LAN:
        b.set((x, y, -4), "water[level=0]")
        for i, z in enumerate(range(-3, 4), 1):
            b.set((x, y, z), "water[level=%d]" % i)
        for z in range(-4, 1):
            b.set((x, y - 1, z), B)
        b.set((x, y - 1, 3), "blue_ice")
        b.set((x, y - 2, 4), "lava[level=0]")
        b.set((x, y - 3, 4), B)
        for p in ((x, y, -5), (x, y, 5), (x, y - 1, 5), (x, y - 2, 5), (x, y - 2, 3), (x, y - 1, -5)):
            b.set(p, B, giu=True)
    for z in range(-5, 6):
        for x in (-4, 4):
            for dy in (0, -1):
                b.set((x, y + dy, z), B, giu=True)
    for x in (-4, 4):
        b.set((x, y - 2, 4), B)


def duong_ong(b, diem):
    """Chuỗi hopper đi qua các điểm gãy `diem`, mỗi hopper trỏ sang cái kế; điểm cuối là hopper đã có sẵn (không đặt)."""
    for a, c in zip(diem, diem[1:]):
        if a == c:
            continue
        buoc = tuple((j > i) - (j < i) for i, j in zip(a, c))
        huong = {(0, -1, 0): "down", (1, 0, 0): "east", (-1, 0, 0): "west", (0, 0, 1): "south"}[buoc]
        p = a
        while p != c:
            b.hopper(p, huong, giu=True)
            p = tuple(i + d for i, d in zip(p, buoc))


def ong(b):
    """Đá rơi dồn vào 3 làn giữa (đo được). Mỗi hopper nhận nhiều được rút HAI đường cùng lúc (đẩy ngang + hopper dưới
    hút) nên được 18.000/giờ; 7 đường vào 7 cột kho = trần 63.000/giờ. Đường rẽ xa đi nông hơn để các ống không cắt nhau."""
    t = DAY_BE - 1                                           # tầng hopper hứng dưới bể
    ra = DAY_BE - 5                                          # hopper đầu cột kho
    n1, n2 = t - 1, t - 3                                    # hai độ sâu đoạn ngang: cách nhau, không thì ống dưới hút hết ống trên
    # hopper hứng ít đồ đổ ké vào hopper bên trong
    for x, z, huong in ((-3, 1, "east"), (-3, 2, "east"), (-2, 2, "east"), (2, 1, "west"), (3, 1, "west"),
                        (2, 2, "west"), (3, 2, "west")):
        b.hopper((x, t, z), huong)
    # hàng z=2 đi thẳng xuống đầu cột (0, -2, 2)
    b.hopper((0, t, 2), "east")                              # (0) đẩy sang (1) -> cột 2; hopper dưới hút -> cột 0
    duong_ong(b, [(0, n1, 2), (0, ra, 2)])
    duong_ong(b, [(1, t, 2), (1, n1, 2), (2, n1, 2), (2, ra, 2)])
    duong_ong(b, [(-1, t, 2), (-1, n1, 2), (-2, n1, 2), (-2, ra, 2)])
    # hàng z=1 đi ở mặt z=1 rồi rẽ nam vào đầu cột
    b.hopper((0, t, 1), "east")                              # đẩy -> cột 6, hút -> cột 4
    b.hopper((-1, t, 1), "west")                             # đẩy -> cột -6, hút -> cột -4
    for lx, cx, ngang, dau in ((1, 6, n1, t), (0, 4, n2, n1), (-2, -6, n1, t), (-1, -4, n2, n1)):
        duong_ong(b, [(lx, dau, 1), (lx, ngang, 1), (cx, ngang, 1), (cx, ra + 1, 1), (cx, ra + 1, 2), (cx, ra, 2)])


def kho(b):
    """7 cột lọc đá cuội, mỗi cột 4 rương đôi mặt nam. Vật khác kẹt lại ở hopper đầu cột, không vào rương."""
    k = Build("kho-da")
    for lx in LAN:
        u = 2 * lx
        k.hopper((u, 0, 0), "north")
        modun._cot_loc(k, u, "cobblestone", 64)
        k.hopper((u, -2, 1), "down")
        for y in range(-3, -3 - TANG, -1):
            k.hopper((u, y, 1), "south")
            k.chest((u, y, 2), "south", double_to=(u + 1, y, 2))
    b.put(k, (0, DAY_BE - 5, 2))


def duper(b):
    """Lõi duper (tầng y=2, z=1) + kênh nước đưa TNT tới cửa sập + đường xung."""
    b.set((-2, 2, 1), "sticky_piston[facing=east]")
    b.set((-1, 2, 1), "observer[facing=north]")
    b.set((0, 2, 1), "tnt")
    b.set((2, 2, 1), "piston[facing=west]")
    b.set((-1, 2, 2), "redstone_block")
    b.set((0, 1, 2), "soul_sand")
    _day(b, (0, 2, 2), east="side", west="side")
    b.set((1, 2, 2), "note_block")
    # kênh: nguồn dưới chỗ TNT sinh ra, chảy bắc 1 ô tới trên cửa sập
    b.set((0, 0, 0), "iron_trapdoor[facing=south,half=bottom,open=false,powered=false,waterlogged=true]")
    b.set((0, 1, 1), "water[level=0]")
    b.set((0, 1, 0), "water[level=1]")
    for p in ((0, 1, -1), (0, 0, 1), (0, 0, -1)):
        b.set(p, B, giu=True)
    # Kênh rộng 5 ô ở hàng cửa sập: nước hai bên chảy vào giữa nên quả TNT (rộng 0,98) lệch bao nhiêu cũng bị đẩy về
    # tâm, không tì lên mép khối đặc rồi nằm lại cạnh duper (đã gặp khi thử: nổ tung máy). Ô nguồn thì hai bên là LÁ CỜ
    # (không va chạm, giữ được nước; không dùng biển vì biển ngậm nước được, dán đè là nước tràn ra mạch). Khối đỡ dây (0,1,2) là CÁT LINH HỒN, thấp hơn mặt nước 1/72 ô nên TNT tì lên mép vẫn bị cuốn đi.
    for x in (-1, 1):
        b.set((x, 1, 0), "water[level=1]")
        b.set((2 * x, 1, 0), "water[level=0]")
        b.set((x, 0, 1), B, giu=True)
        b.set((x, 1, 1), "black_banner[rotation=0]", be={"id": "minecraft:banner"})
        for p in ((x, 1, -1), (2 * x, 1, -1), (2 * x, 1, 1), (x, 0, 0), (2 * x, 0, 0)):
            b.set(p, B, giu=True)
    b.set((3, 0, 0), B, giu=True)
    b.set((3, 1, 0), "black_banner[rotation=0]", be={"id": "minecraft:banner"})
    b.set((-4, 1, 0), B, giu=True)
    b.set((-3, 1, 0), "black_wall_banner[facing=east]", be={"id": "minecraft:banner"})   # ô dưới là dây: cờ treo tường
    # xung: mắt đọc đồng hồ -> cổng chặn -> P1, P2 (sau P1 4 tick), cửa sập (trễ theo TRE_CUA)
    b.set((-5, 2, 1), "observer[facing=north]")
    # cổng chặn: piston dính chỉ đẩy khối dẫn vào giữa mắt và dây khi cần gạt BẬT. Lúc dán hay lúc tắt, mắt có chớp
    # cũng không tới piston nên TNT không bị nhân ngoài ý muốn (repeater khoá thì có thể kẹt ở mức BẬT, comparator nuốt xung ngắn)
    b.set((-7, 2, 2), "sticky_piston[facing=east,extended=false]")
    b.set((-6, 2, 2), DE)
    _lap(b, (-4, 2, 2), "west")
    _day(b, (-3, 2, 2), west="side", south="side", north="side")
    _day(b, (-3, 2, 3), north="side", east="side")
    _day(b, (-2, 2, 3), west="side", north="side", south="side")
    _lap(b, (-2, 2, 2), "south")                                 # -> piston dính
    _day(b, (-2, 2, 4), north="side", east="side")
    _lap(b, (-1, 2, 4), "west", 2)
    _day(b, (0, 2, 4), west="side", east="side")
    _day(b, (1, 2, 4), west="side", east="side")
    _day(b, (2, 2, 4), west="side", north="side")
    _day(b, (2, 2, 3), north="side", south="side")
    _lap(b, (2, 2, 2), "south")                                  # -> piston đẩy TNT về
    _day(b, (-3, 1, 1), south="up", north="side")
    _day(b, (-3, 0, 0), south="up", north="side")
    # trễ tới cửa sập bằng repeater trễ 1 nối tiếp (trễ lớn hơn sẽ kéo dài xung, cửa mở lâu thì nước tràn xuống buồng).
    # Đường ngoằn: xuống nam->bắc 2 cái, sang tây, vòng lại sang đông, rồi 2 cái về cửa.
    tay = TRE_CUA - 4                                        # số repeater trên hai đoạn đông - tây
    n3 = tay // 2                                            # đoạn z=-3 (đi tây), còn lại ở z=-4 (đi đông)
    n4 = tay - n3
    goc = -4 - max(n3, n4 - 2)                               # cột góc quay đầu
    for z in (-1, -2):
        _lap(b, (-3, 0, z), "south")
    _day(b, (-3, 0, -3), south="side", west="side")
    for x in range(-4, goc, -1):
        if x >= -3 - n3:
            _lap(b, (x, 0, -3), "east")
        else:
            _day(b, (x, 0, -3), west="side", east="side")
    _day(b, (goc, 0, -3), east="side", north="side")
    _day(b, (goc, 0, -4), east="side", south="side")
    for x in range(goc + 1, 0):
        if x >= -n4:
            _lap(b, (x, 0, -4), "west")
        else:
            _day(b, (x, 0, -4), west="side", east="side")
    _day(b, (0, 0, -4), west="side", south="side")
    for z in (-3, -2):
        _lap(b, (0, 0, z), "north")


def cong_tac(b):
    """Đồng hồ ở trên, cần gạt ở lối đi kho: tín hiệu leo tháp đuốc (16 đuốc, số chẵn nên không đảo)."""
    b.put(modun.dong_ho(*CHU_KY), (-5, 2, -2), rot=90)
    _day(b, (-5, 2, 0), north="side", south="side", east="side", west="side")
    b.set((-5, 2, -3), "redstone_lamp[lit=false]")
    b.set((5, CHAN + 2, 6), "lever[face=wall,facing=west,powered=false]")
    for y in range(CHAN + 2, 2, 2):
        b.set((6, y, 6), B)
        b.set((6, y + 1, 6), "redstone_torch[lit=%s]" % ("true" if (y - CHAN - 2) % 4 == 0 else "false"))
    b.set((6, 2, 6), B, giu=True)                            # khối trên cùng, đuốc dưới cấp nguồn mạnh
    # nhánh giữ cổng chặn mở khi BẬT
    for x in range(5, -1, -1):
        _day(b, (x, 2, 6), west="side", east="side")
    _lap(b, (-1, 2, 6), "east")
    for x in range(-2, -7, -1):
        _day(b, (x, 2, 6), west="side", east="side")
    _day(b, (-7, 2, 6), east="side", north="side")
    for z in (5, 4, 3):
        _day(b, (-7, 2, z), north="side", south="side")
    # nhánh tới đèn đồng hồ (vòng sau duper, z=-5)
    for z in range(5, -5, -1):
        if z == 0:
            _lap(b, (6, 2, z), "south")                      # dây xa quá 15 ô: lặp lại
        else:
            _day(b, (6, 2, z), north="side", south="side")
    _day(b, (6, 2, -5), south="side", west="side")
    for x in range(5, -5, -1):
        if x == 0:
            _lap(b, (x, 2, -5), "east")
        else:
            _day(b, (x, 2, -5), west="side", east="side")
    _day(b, (-5, 2, -5), east="side", south="side")
    _lap(b, (-5, 2, -4), "north")

def loi_di(b):
    """Sàn trước rương, đèn, biển."""
    for x in range(-6, 8):
        for z in (4, 5, 6, 7):
            if z == 4:
                b.set((x, CHAN, z), B, giu=True)
            else:
                b.set((x, CHAN, z), "sea_lantern" if (x % 4 == 2 and z == 6) else B, giu=True)
    bien = (
        ((-1, CHAN + 1, 7), ["MÁY ĐÁ CUỘI", "Đứng ở lối đi", "này (gần máy", "máy mới chạy)"]),
        ((1, CHAN + 1, 7), ["CẦN GẠT bên", "TRÁI biển này:", "gạt để BẬT", "hay TẮT máy"]),
        ((3, CHAN + 1, 7), ["Lấy đá cuội ở", "28 rương đôi", "trước mặt"]),
        ((-3, CHAN + 1, 7), ["Kho đầy: đá", "thừa tự cháy.", "Không dùng thì", "TẮT máy"]),
    )
    for p, chu in bien:
        b.sign(p, chu, rot=8)


def den(b):
    """Đèn chống quái sinh trên nóc và trong các khoảng tối quanh máy (quái nổ, quái mod phá khối làm hỏng duper)."""
    b.set((0, 5, 0), "sea_lantern")
    for y in range(DAY_BE + 3, -2, 8):
        for p in ((6, y, -4), (-7, y, -4), (-7, y, 4)):
            b.set(p, "sea_lantern", giu=True)


def may():
    b = Build("may-da", "DonQuaan server", "Máy đá cuội TNT + kho 28 rương đôi")
    buong(b)
    duper(b)
    be_gom(b)
    ong(b)
    kho(b)
    cong_tac(b)
    loi_di(b)
    den(b)
    b.step("Dán MỘT lần (dán đè lên máy cũ thì xoá máy cũ trước), rồi gạt cần ở lối đi kho")
    return b


def thong_tin(b):
    """Nội dung ra/da.json: toạ độ tính từ góc nhỏ nhất của file (góc nên đặt trùng góc chunk)."""
    lo = b.bbox()[0]
    tu_goc = lambda p: [a - c for a, c in zip(p, lo)]
    return {
        "ten": "Máy đá cuội TNT (da)",
        "chieu": "overworld",
        "kichThuoc": list(b.size()),
        "choDung": tu_goc((3, CHAN + 1, 6)),
        "congTac": tu_goc((5, CHAN + 2, 6)),
        "kho": "28 rương đôi (7 cột x 4 tầng, có lọc đá cuội); đá lọt hoặc kho đầy rơi vào hố lava",
        "yeuCauCho": "Overworld, khối rộng 17 (x) x cao 38 (y) x sâu 13 (z). Đặt góc nhỏ nhất trùng góc chunk. Cách căn cứ và công "
                     "trình ít nhất 32 ô (TNT của máy không được vùng bảo vệ chặn); nên thêm vùng máy vào vùng bảo vệ chống quái nổ",
        "nangSuat": "khoảng 45.000-47.000 đá cuội/giờ vào kho (đo bằng tick sprint trên máy thử); kho đầy sau khoảng 2 giờ",
        "msptThem": 0.3,
        "cachDung": [
            "Dán MỘT lần; dán đè lên máy cũ thì xoá máy cũ trước",
            "Đứng ở lối đi trước rương (gần máy trong 6 chunk thì máy mới chạy)",
            "Gạt cần cạnh lối đi: xuống = BẬT, gạt lại = TẮT",
            "Lấy đá cuội ở 28 rương đôi; đầy kho thì đá thừa tự cháy, không dùng thì tắt máy",
        ],
    }


if __name__ == "__main__":
    import json
    ra = Path(__file__).resolve().parent / "ra"
    b = may()
    b.litematic(ra / "da.litematic")
    b.structure(ra / "da.nbt")
    (ra / "da.json").write_text(json.dumps(thong_tin(b), ensure_ascii=False, indent=1), encoding="utf-8")
    print("đã ghi", ra, b.size())
