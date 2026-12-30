"""y01 Quán Trọ: quán hai tầng, phòng nối phòng. Bảy biến thể đổi hẳn sơ đồ: nhà dài chữ I, sân trong chữ U, quán kèm tháp đèn, nhà sàn chữ L,
quán tháp bốn tầng, hai chái nối cầu, và một nền quán đổ còn ống khói.

Toạ độ: nam (+z) là mặt tiền, y = 0 là mặt đất, mỗi tầng cao 4 (sàn, ba lớp khoảng trống)."""
import math

from nen import Khuon

# dang: sơ đồ dựng; so_do: chữ I, L, U của mặt bằng; tang: số tầng của khối chính; dai, rong: cỡ khối chính theo x, z
BIEN_THE = [
    {"dang": "nha_dai", "so_do": "I", "tang": 2, "dai": 23, "rong": 11},
    {"dang": "san_trong", "so_do": "U", "tang": 2, "dai": 25, "rong": 21},
    {"dang": "thap_den", "so_do": "I", "tang": 1, "dai": 19, "rong": 11},
    {"dang": "nha_san", "so_do": "L", "tang": 1, "dai": 19, "rong": 22},
    {"dang": "thap_tro", "so_do": "L", "tang": 4, "dai": 11, "rong": 11},
    {"dang": "cau_noi", "so_do": "I", "tang": 3, "dai": 27, "rong": 11},
    {"dang": "nen_do", "so_do": "U", "tang": 2, "dai": 27, "rong": 23},
]
NGOI = {"nui_bang": "spruce_stairs", "the_end": "purpur_stairs", "bien_sau": "dark_prismarine_stairs", "rung_dam": "mangrove_stairs",
        "co_may": "waxed_weathered_cut_copper_stairs", "nether": "nether_brick_stairs", "san_chuong": "dark_oak_stairs"}
VAN = {"nui_bang": "spruce", "the_end": "warped", "bien_sau": "warped", "rung_dam": "mangrove", "co_may": "spruce", "nether": "crimson", "san_chuong": "dark_oak"}


# ---------------------------------------------------------------- mảnh dùng chung
def vo(k, x0, z0, x1, z1, tang, day=0):
    """Vỏ một chái: nền, tường đặc, cột gỗ cách bốn ô, sàn từng tầng. Ruột khoét riêng bằng ruot() sau khi vẽ xong mọi chái."""
    cao = day + 4 * tang
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            k.dat((x, day, z), "san")
            bien_x, bien_z = x in (x0, x1), z in (z0, z1)
            if bien_x or bien_z:
                cot = bien_x and bien_z or (bien_z and (x - x0) % 4 == 0) or (bien_x and (z - z0) % 4 == 0)
                for y in range(day + 1, cao + 1):
                    k.dat((x, y, z), "cot" if cot or (y - day) % 4 == 0 else "tuong")


def ruot(k, x0, z0, x1, z1, tang, day=0):
    """Khoét ruột từng tầng, lát sàn giữa các tầng, mở cửa sổ kính ở mỗi mặt."""
    for s in range(tang):
        y = day + 4 * s
        k.khoet((x0 + 1, y + 1, z0 + 1), (x1 - 1, y + 3, z1 - 1))
        if s:
            k.hop((x0 + 1, y, z0 + 1), (x1 - 1, y, z1 - 1), "san")
        for x in range(x0 + 2, x1 - 1, 4):
            for z in (z0, z1):
                k.dat((x, y + 2, z), "glass_pane")
        for z in range(z0 + 2, z1 - 1, 4):
            for x in (x0, x1):
                k.dat((x, y + 2, z), "glass_pane")


def cua(k, x, y, z, doc=False, cao=2, rong=1):
    """Khoét cửa ở ô ngưỡng (x, y, z); doc: cửa nằm trên tường chạy theo z."""
    for v in range(rong):
        q = (x, y, z + v) if doc else (x + v, y, z)
        k.khoet(q, (q[0], y + cao - 1, q[2]))


def thang(k, x, y, z, huong, so=4):
    k.thang((x, y, z), huong, so, bac=NGOI[k.vung], than="tuong")


def mai_hai_doc(k, x0, z0, x1, z1, y, truc):
    """Mái hai dốc, diềm chìa ra một ô theo phía dốc."""
    if truc == "x":
        k.mai_doc((x0, y, z0 - 1), (x1, y, z1 + 1), y, "x", "mai", NGOI[k.vung])
    else:
        k.mai_doc((x0 - 1, y, z0), (x1 + 1, y, z1), y, "z", "mai", NGOI[k.vung])


def san_thuong(k, x0, z0, x1, z1, y):
    """Mái bằng lát sàn, tường chắn xen kẽ."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            k.dat((x, y, z), "mai")
            k.khoet((x, y + 1, z), (x, y + 2, z))
            if x in (x0, x1) or z in (z0, z1):
                goc = x in (x0, x1) and z in (z0, z1)
                k.dat((x, y + 1, z), "cot" if goc else "rao")
                if goc:
                    k.den((x, y + 2, z))
                elif (x + z) % 2 == 0:
                    k.dat((x, y + 1, z), "tuong")


def ban_ghe(k, x, y, z):
    """Bàn nhỏ phủ khăn, hai ghế hai đầu theo trục x."""
    go = VAN[k.vung]
    k.dat((x, y, z), f"{go}_fence")
    k.dat((x, y + 1, z), "red_carpet")
    k.dat((x - 1, y, z), f"{go}_stairs[facing=west]")
    k.dat((x + 1, y, z), f"{go}_stairs[facing=east]")


def giuong(k, x, y, z, huong="north"):
    """Giường kê bằng len và nửa khối: gối ở phía huong."""
    dz = -1 if huong == "north" else 1
    k.dat((x, y, z), f"{VAN[k.vung]}_slab[type=bottom]")
    k.dat((x, y, z + dz), "white_wool")


def quay(k, x, y, z0, z1):
    """Quầy rót chạy theo z, có kệ sách sau lưng."""
    for z in range(z0, z1 + 1):
        k.dat((x, y, z), f"{VAN[k.vung]}_slab[type=top]")
    k.dat((x, y, z0), "nhan")


def lo_suoi(k, x, y, z, huong):
    """Lò sưởi áp tường: hộc đá quanh khối sáng sau chấn song. huong: mặt lò quay ra."""
    ngang = huong in ("north", "south")
    for v in (-1, 0, 1):
        q = (x + v, y, z) if ngang else (x, y, z + v)
        k.dat((q[0], y, q[2]), "tuong" if v else "shroomlight")
        k.dat((q[0], y + 1, q[2]), "tuong")


def ong_khoi(k, x, z, y1, day=0):
    for y in range(day, y1 + 1):
        for dx in (0, 1):
            for dz in (0, 1):
                k.dat((x + dx, y, z + dz), "tuong" if y < y1 else "nhan")


def loi_vao(k, x, z0, z1, nua=1):
    """Lối lát tới cửa, dọn cây cỏ phía trên, hai cột đèn ở đầu lối."""
    for z in range(z0, z1 + 1):
        for v in range(-nua, nua + 1):
            k.dat((x + v, 0, z), "san")
            k.khoet((x + v, 1, z), (x + v, 3, z))
    for v in (-nua - 1, nua + 1):
        k.dat((x + v, 0, z1), "san")
        k.cot(x + v, z1, 1, 2, "rao")
        k.den((x + v, 3, z1))


# ---------------------------------------------------------------- bảy sơ đồ
def nha_dai(k, ts):
    """Chữ I: nhà dài mái dốc đứng, hai ống khói ở hai đầu hồi, hiên trước, cửa sau."""
    a, b, tang = ts["dai"] // 2, ts["rong"] // 2, ts["tang"]
    vo(k, -a, -b, a, b, tang)
    ruot(k, -a, -b, a, b, tang)
    dinh = 4 * tang
    mai_hai_doc(k, -a, -b, a, b, dinh, "x")
    for x in (-a - 2, a + 1):
        ong_khoi(k, x, -1, dinh + 9)
    for x in (-6, 0, 6):  # xà ngang đỡ đèn dưới mái
        k.hop((x, dinh, -b + 1), (x, dinh, b - 1), "cot")
        k.den((x, dinh, 0), xich=1)
    # hiên
    for x in range(-8, 9):
        for z in range(b + 1, b + 4):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
            k.dat((x, 4, z), f"{VAN[k.vung]}_slab[type=bottom]")
    for x in (-8, -4, 4, 8):
        k.cot(x, b + 3, 1, 3, "cot")
    for x in (-2, 2):
        k.dat((x, 4, b + 2), "mai")
        k.den((x, 4, b + 2), xich=1)
    loi_vao(k, 0, b + 4, b + 6)
    cua(k, 0, 1, b, cao=3)
    cua(k, 6, 1, -b)  # cửa sau, lối thoát ra sườn núi
    # tầng trệt: phòng ăn, quầy phía tây, lò sưởi phía đông, bếp ngăn bằng vách
    quay(k, -a + 4, 1, -b + 1, 0)
    for z in (-b + 1, -b + 3):
        k.dat((-a + 1, 1, z), "bookshelf")
        k.dat((-a + 1, 2, z), "bookshelf")
    lo_suoi(k, a - 1, 1, 0, "west")
    ban_ghe(k, -3, 1, 2)
    ban_ghe(k, 4, 1, 2)
    for x in (-7, 7):
        k.den((x, 4, 0), xich=1)
    # cầu thang dọc tường bắc, gầm thang là chỗ núp
    thang(k, -2, 1, -b + 1, "east")
    k.khoet((0, 1, -b + 1), (1, 1, -b + 1))
    k.khoet((0, 1, -b + 2), (1, 2, -b + 2))
    k.ruong((1, 1, -b + 1), 1, "south")
    # tầng hai: hành lang bắc, ba buồng trọ phía nam
    k.hop((-a + 1, 5, -1), (a - 1, 7, -1), "tuong")
    for x in (-4, 4):
        k.hop((x, 5, 0), (x, 7, b - 1), "tuong")
    for x in (-8, 0, 8):
        cua(k, x, 5, -1)
        giuong(k, x - 2, 5, b - 1, "north")
        k.dat((x + 2, 5, b - 1), "crafting_table" if x < 0 else "bookshelf")
        if k.dac((x, 8, 1)):  # buồng nằm dưới xà thì treo đèn, không thì đặt đèn lên đầu tủ
            k.den((x, 8, 1), xich=1)
        else:
            k.den((x + 2, 6, b - 1))
    k.ruong((a - 1, 5, 2), 2, "west")
    k.moc("be", (-a + 5, 1, 1))
    k.moc("be", (3, 1, b - 2))
    k.moc("cua", (0, 1, b + 6))


def san_trong(k, ts):
    """Chữ U: ba dãy mái bằng ôm sân giữa, hai tháp canh ở đầu cánh, lên được mái."""
    a, sau, tang = ts["dai"] // 2, ts["rong"], ts["tang"]
    z0 = -sau // 2
    zg = z0 + 8          # tường chung giữa dãy sau và hai cánh
    z1 = z0 + sau - 1
    chai = [(-a, z0, a, zg), (-a, zg, -5, z1), (5, zg, a, z1)]
    for c in chai:
        vo(k, *c, tang)
    for c in chai:
        ruot(k, *c, tang)
    dinh = 4 * tang
    for c in chai:
        san_thuong(k, *c, dinh)
    k.khoet((-a + 1, dinh + 1, zg), (-6, dinh + 2, zg))
    k.khoet((6, dinh + 1, zg), (a - 1, dinh + 2, zg))
    for x in (-a, a - 4):  # tháp nhỏ ở đầu hai cánh
        vo(k, x, z1 - 4, x + 4, z1, 1, dinh)
        k.khoet((x + 1, dinh + 1, z1 - 3), (x + 3, dinh + 3, z1 - 1))
        k.mai_non((x + 2, dinh + 5, z1 - 2), 3.2, 6, "mai")
        cua(k, x + 2, dinh + 1, z1 - 4)
        k.den((x + 2, dinh + 5, z1 - 2), xich=1)
    # sân trong
    for x in range(-4, 5):
        for z in range(zg + 1, z1 + 1):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 6, z))
    k.dia((0, 0, zg + 6), 2.5, "nhan")
    k.dat((0, 1, zg + 6), "cot")
    k.dat((0, 2, zg + 6), "cot")
    k.dat((0, 3, zg + 6), "end_rod[facing=up]")
    loi_vao(k, 0, z1 + 1, z1 + 3)
    cua(k, -1, 1, zg, cao=3, rong=3)
    for s in range(tang):
        y = 4 * s + 1
        cua(k, -9, y, zg, rong=2)
        cua(k, 8, y, zg, rong=2)
        cua(k, -5, y, zg + 5, doc=True)
        cua(k, 5, y, zg + 5, doc=True)
        k.den((-6, y + 3, z0 + 4), xich=1)
        k.den((6, y + 3, z0 + 4), xich=1)
        k.den((-8, y + 3, zg + 5), xich=1)
        k.den((8, y + 3, zg + 5), xich=1)
    cua(k, a, 1, zg + 6, doc=True)  # cửa hông
    quay(k, -6, 1, z0 + 1, z0 + 5)
    lo_suoi(k, 0, 1, z0 + 1, "south")
    ban_ghe(k, -2, 1, z0 + 4)
    ban_ghe(k, 3, 1, z0 + 4)
    ban_ghe(k, 8, 1, zg + 3)
    thang(k, -a + 1, 1, zg + 7, "north")
    for x in (-3, 3):  # vách chia buồng ở dãy sau, tầng hai
        k.hop((x, 5, z0 + 1), (x, 7, zg - 1), "tuong")
        cua(k, x, 5, z0 + 4, doc=True)
    for x in (-8, 0, 8):
        giuong(k, x, 5, z0 + 2, "north")
    for z in (zg + 4, zg + 8):
        giuong(k, a - 1, 5, z, "north")
    k.ruong((10, 5, z0 + 1), 2, "south")
    k.thang_leo((a - 1, 5, zg + 1), dinh - 4, "west")
    k.ruong((a - 2, dinh + 1, z1 - 2), 3, "west")
    k.moc("be", (-7, 1, z0 + 3))
    k.moc("be", (2, 1, zg - 2))
    k.moc("cua", (0, 1, z1 + 3))


def thap_den(k, ts):
    """Chữ I thấp bên một tháp đèn tròn cao: cầu tàu trước cửa, thang đứng trong tháp."""
    b, tang = ts["rong"] // 2, ts["tang"]
    x0, x1 = -3, -3 + ts["dai"] - 1
    vo(k, x0, -b, x1, b, tang)
    ruot(k, x0, -b, x1, b, tang)
    mai_hai_doc(k, x0, -b, x1, b, 4 * tang, "x")
    for x in (x0 + 5, x1 - 5):
        k.hop((x, 4, -b + 1), (x, 4, b - 1), "cot")
        k.den((x, 4, 0), xich=1)
    # tháp
    tx, cao = x0 - 5, 22
    k.tru((tx, 0, 0), 5.3, 1, "san")
    k.tru((tx, 1, 0), 5.3, cao, "tuong", day=1.4)
    for y in (8, 14, cao):
        k.dia((tx, y, 0), 4.4, "san")
    for y in range(4, cao, 6):
        for dx, dz in ((0, 5), (0, -5), (-5, 0)):
            k.dat((tx + dx, y, dz), "glass_pane")
    k.dia((tx, cao + 1, 0), 6.3, "nhan")
    k.tru((tx, cao + 2, 0), 5.6, 1, "rao", day=1.2)
    for dx, dz in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
        k.cot(tx + dx, dz, cao + 2, cao + 4, "cot")
    k.hop((tx - 1, cao + 2, -1), (tx + 1, cao + 4, 1), "sea_lantern")
    k.vom((tx, cao + 5, 0), 4.5, "mai", day=1.2)
    k.cot(tx, 0, cao + 10, cao + 12, "rao")
    k.khoet((tx + 2, cao + 2, -2), (tx + 3, cao + 3, 1))
    # thang dựa một trụ đá giữa tháp, xuyên mọi sàn
    k.cot(tx, -1, 1, cao, "cot")
    k.thang_leo((tx, 1, 0), cao + 1, "south")
    cua(k, tx + 4, 1, 0, cao=3)
    cua(k, tx + 5, 1, 0, cao=3)
    for y in (1, 9, 15):
        k.den((tx - 3, y, 0))
    k.den((tx, cao, 2), xich=1)
    k.ruong((tx - 2, 15, -2), 3, "south")
    giuong(k, tx - 2, 9, 1, "north")
    # quán
    cx = (x0 + x1) // 2
    cua(k, cx, 1, b, cao=3)
    cua(k, x1, 1, -1, doc=True)
    loi_vao(k, cx, b + 1, b + 7)
    for x in range(cx - 5, cx + 6):  # mạn cầu tàu
        for z in (b + 2, b + 3):
            k.dat((x, 0, z), "san")
    for x in (cx - 5, cx + 5):
        k.cot(x, b + 3, 1, 2, "cot")
        k.den((x, 3, b + 3))
    quay(k, x1 - 3, 1, -b + 1, -1)
    lo_suoi(k, cx, 1, -b + 1, "south")
    ban_ghe(k, x0 + 4, 1, 2)
    ban_ghe(k, cx + 3, 1, 2)
    for z in (-3, 2):
        giuong(k, x1 - 1, 1, z + 1, "north")
    k.hop((x0 + 1, 1, -b + 3), (x0 + 3, 2, -b + 3), "bookshelf")
    k.ruong((x0 + 1, 1, -b + 1), 1, "east")
    k.moc("be", (x1 - 4, 1, 0))
    k.moc("be", (cx - 2, 1, b - 2))
    k.moc("cua", (cx, 1, b + 7))


def nha_san(k, ts):
    """Chữ L trên cột: hai chái mái dốc vuông góc, sàn phơi ở khuỷu, gầm sàn là chỗ núp."""
    tang, d = ts["tang"], 3
    ax0, az0, ax1, az1 = -ts["dai"] // 2 - 2, -ts["rong"] // 2, ts["dai"] // 2 - 2, -ts["rong"] // 2 + 8
    bx0, bz0, bx1, bz1 = ax0, az1, ax0 + 8, az0 + ts["rong"] - 1
    san = (bx1 + 1, az1 + 1, ax1, bz1 - 2)
    for x0, z0, x1, z1 in ((ax0, az0, ax1, az1), (bx0, bz0, bx1, bz1), san):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                k.khoet((x, 1, z), (x, d - 1, z))
                k.dat((x, d, z), "san")
    cao = d + 4 * tang
    for x0, z0, x1, z1 in ((ax0, az0, ax1, az1), (bx0, bz0, bx1, bz1)):
        vo(k, x0, z0, x1, z1, tang, d)
    for x0, z0, x1, z1 in ((ax0, az0, ax1, az1), (bx0, bz0, bx1, bz1)):
        ruot(k, x0, z0, x1, z1, tang, d)
    mai_hai_doc(k, ax0, az0, ax1, az1, cao, "x")
    mai_hai_doc(k, bx0, bz0 + 2, bx1, bz1, cao, "z")
    k.hop((bx0, cao, bz0 + 1), (bx1, cao, bz0 + 1), "cot")
    for x in range(ax0, ax1 + 1, 4):
        for z in (az0, az0 + 4, az1):
            k.cot(x, z, 0, d, "cot")
    for x in (bx0, bx0 + 4, bx1):
        for z in range(bz0, bz1 + 1, 4):
            k.cot(x, z, 0, d, "cot")
        k.cot(x, bz1, 0, d, "cot")
    for x in (san[0] + 3, san[2]):
        for z in (san[1] + 4, san[3]):
            k.cot(x, z, 0, d, "cot")
    # sàn phơi: lan can, cột đèn, dây treo
    for x in range(san[0], san[2] + 1):
        k.khoet((x, d + 1, san[1] + 2), (x, d + 3, san[3]))
        k.dat((x, d + 1, san[3]), "rao")
    for z in range(san[1] + 1, san[3]):
        k.dat((san[2], d + 1, z), "rao")
    for x, z in ((san[2], san[3]), (san[0], san[3])):
        k.cot(x, z, d + 1, d + 2, "rao")
        k.den((x, d + 3, z))
    ban_ghe(k, san[0] + 4, d + 1, san[1] + 3)
    # thang lên từ phía nam
    sx = san[0] + 6
    k.khoet((sx - 1, d + 1, san[3]), (sx + 1, d + 2, san[3]))
    thang(k, sx - 1, 1, san[3] + d, "north", d)
    thang(k, sx, 1, san[3] + d, "north", d)
    thang(k, sx + 1, 1, san[3] + d, "north", d)
    loi_vao(k, sx, san[3] + d + 1, san[3] + d + 3)
    cua(k, ax1 - 4, d + 1, az1, cao=3)
    cua(k, bx1, d + 1, az1 + 6, doc=True, cao=3)
    cua(k, bx0 + 3, d + 1, az1, rong=3, cao=3)
    cua(k, ax1, d + 1, az0 + 4, doc=True)
    for x in (ax0 + 4, ax0 + 12):
        k.hop((x, cao, az0 + 1), (x, cao, az1 - 1), "cot")
        k.den((x, cao, az0 + 4), xich=1)
    for z in (bz0 + 5, bz1 - 3):
        k.hop((bx0 + 1, cao, z), (bx1 - 1, cao, z), "cot")
        k.den((bx0 + 4, cao, z), xich=1)
    quay(k, ax0 + 3, d + 1, az0 + 1, az0 + 5)
    lo_suoi(k, ax0 + 9, d + 1, az0 + 1, "south")
    ban_ghe(k, ax0 + 9, d + 1, az0 + 5)
    ban_ghe(k, ax1 - 3, d + 1, az0 + 3)
    k.hop((bx0 + 1, d + 1, bz1 - 6), (bx1 - 3, d + 3, bz1 - 6), "tuong")
    for x in (bx0 + 1, bx0 + 3, bx0 + 5):
        giuong(k, x, d + 1, bz1 - 1 if x % 2 else bz1 - 2, "south")
    k.ruong((bx1 - 1, d + 1, bz1 - 1), 2, "west")
    # gầm sàn: lọt xuống từ lỗ sàn sau quầy
    k.thang_leo((ax0 + 1, 1, az0 + 1), d, "south")
    k.cot(ax0 + 1, az0, 0, d, "cot")
    k.dat((ax0 + 6, 0, az0 + 3), "san")
    k.ruong((ax0 + 6, 1, az0 + 2), 1, "south")
    k.dat((ax0 + 7, 1, az0 + 2), "hay_block")
    k.den((ax0 + 4, d, az0 + 3), xich=1)
    for x in range(ax0, ax1 + 1):
        for z in range(az0, az1 + 1):
            k.dat((x, 0, z), "san")
    k.moc("be", (ax0 + 4, d + 1, az0 + 3))
    k.moc("be", (ax1 - 6, d + 1, az1 - 2))
    k.moc("cua", (sx, 1, san[3] + d + 3))


def thap_tro(k, ts):
    """Quán tháp bốn tầng vuông, bồn đồng trên mái, chuồng kho thấp chìa sang đông thành chữ L."""
    a, tang = ts["dai"] // 2, ts["tang"]
    dinh = 4 * tang
    vo(k, -a, -a, a, a, tang)
    vo(k, a, 0, a + 12, a, 1)
    ruot(k, -a, -a, a, a, tang)
    ruot(k, a, 0, a + 12, a, 1)
    san_thuong(k, -a, -a, a, a, dinh)
    mai_hai_doc(k, a + 1, 0, a + 12, a, 4, "x")
    for y in range(4, dinh + 1, 4):  # đai đồng quanh từng tầng, chìa một ô
        for i in range(-a - 1, a + 2):
            for x, z, h in ((i, -a - 1, "south"), (i, a + 1, "north"), (-a - 1, i, "east"), (a + 1, i, "west")):
                if y > 8 or x != a + 1 and not (y == 4 and z == a + 1 and abs(x) < 3):
                    k.dat((x, y, z), f"{NGOI[k.vung]}[facing={h},half=top]")
    # bồn nước và ống khói trên mái
    for x in (-2, 2):
        for z in (-2, 2):
            k.cot(x, z, dinh + 1, dinh + 3, "cot")
    k.tru((0, dinh + 4, 0), 3.4, 5, "nhan")
    k.dia((0, dinh + 9, 0), 2.5, "mai")
    k.dia((0, dinh + 10, 0), 1.0, "mai")
    k.cot(a - 1, -a + 1, dinh + 1, dinh + 7, "tuong")
    k.dat((a - 1, dinh + 8, -a + 1), "campfire[lit=true]")
    cua(k, 0, 1, a, cao=3)
    cua(k, a, 1, 2, doc=True)
    cua(k, a + 12, 1, 2, doc=True, rong=2)
    loi_vao(k, 0, a + 1, a + 5)
    for s in range(tang):
        y = 4 * s + 1
        x, z, huong = (-2, -a + 1, "east") if s % 2 == 0 else (2, a - 1, "west")
        thang(k, x, y, z, huong)
    for s in range(tang):
        y = 4 * s + 1
        k.den((-a + 1, y, 0))
        k.den((a - 1, y, -1))
    quay(k, -a + 3, 1, -2, 2)
    ban_ghe(k, 2, 1, 0)
    lo_suoi(k, -a + 1, 1, 3, "east")
    for x in (-3, -1):
        giuong(k, x, 5, -1, "north")
    ban_ghe(k, 1, 5, 0)
    k.hop((-a + 1, 9, -1), (0, 11, -1), "bookshelf")
    for z in (-2, 1):
        giuong(k, 3, 9, z + 1, "north")
    giuong(k, -3, 13, 1, "north")
    k.ruong((-a + 1, 13, 0), 3, "east")
    k.ruong((a + 9, 1, 1), 1, "south")
    for x in (a + 4, a + 7):
        k.dat((x, 1, 1), "hay_block")
    k.dat((a + 5, 1, 1), "hay_block")
    if k.dac((a + 6, 4, 3)):
        k.den((a + 6, 4, 3), xich=1)
    else:
        k.den((a + 6, 1, a - 1))
    k.ruong((-a + 2, dinh + 1, a - 2), 2, "east")
    k.moc("be", (-a + 2, 1, 0))
    k.moc("be", (2, 1, a - 2))
    k.moc("cua", (0, 1, a + 5))


def cau_noi(k, ts):
    """Hai chái tháp lệch cao hai bên đường, buồng cầu vắt ngang ở tầng ba; bốn bia rải từ mặt đường lên cầu."""
    a, b, tang = ts["dai"] // 2, ts["rong"] // 2, ts["tang"]
    trai, phai = (-a, -b, -a + 7, b), (a - 7, -b, a, b)
    vo(k, *trai, tang + 1)
    vo(k, *phai, tang)
    ruot(k, *trai, tang + 1)
    ruot(k, *phai, tang)
    cau = (-a + 7, -3, a - 7, 3)
    vo(k, *cau, 1, 8)
    ruot(k, *cau, 1, 8)
    mai_hai_doc(k, -a + 8, -3, a - 8, 3, 12, "x")
    san_thuong(k, *trai, 4 * (tang + 1))
    mai_hai_doc(k, *phai, 4 * tang, "z")
    for x, z in ((-a, -b), (-a + 7, -b), (-a, b), (-a + 7, b)):
        k.cot(x, z, 17, 19 + (x == -a) * 2, "cot")
    # đường dưới cầu
    for x in range(-a + 8, a - 7):
        for z in range(-b - 1, b + 4):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 4, z))
    for x in (-a + 8, a - 8):  # vai vòm đỡ cầu
        for z in (-3, 3):
            k.cot(x, z, 1, 7, "cot")
        k.hop((x, 7, -2), (x, 7, 2), "tuong")
    for x in (-3, 3):
        k.den((x, 8, 0), xich=3)
    k.lam_cu(("west", "north"), 0.45, 0.2)
    thang(k, -a + 1, 1, -b + 1, "east")
    thang(k, -a + 6, 5, b - 1, "west")
    thang(k, a - 6, 1, -b + 1, "east")
    thang(k, a - 1, 5, b - 1, "west")
    for x in (-a + 7, a - 7):
        cua(k, x, 1, 0, doc=True, cao=3)
        cua(k, x, 9, 0, doc=True, cao=3)
        k.khoet((x - 1 if x < 0 else x + 1, 9, -1), (x - 1 if x < 0 else x + 1, 11, 1))
    for x in (-a + 3, a - 3):
        k.den((x, 1, 2))
        k.den((x, 9, -2))
    k.den((0, 9, -2))
    k.thang_leo((-a + 1, 9, 3), 8, "east")
    for y in range(9, 17):
        k.dat((-a, y, 3), "cot")
    k.ruong((3, 9, 2), 2, "north")
    k.ruong((-a + 5, 17, 2), 3, "north")
    ban_ghe(k, -a + 3, 1, -1)
    giuong(k, a - 2, 5, -2, "north")
    giuong(k, a - 4, 5, -2, "north")
    k.moc("bia", (0, 1, 0))
    k.moc("bia", (-a + 3, 1, 1))
    k.moc("bia", (-3, 9, 2))
    k.moc("bia", (a - 4, 9, 0))
    k.moc("cua", (0, 1, b + 3))


def nen_do(k, ts):
    """Nền quán cháy đổ hình chữ U: tường lởm chởm thấp dần về tây nam, góc đông bắc còn gác, ống khói đá đứng trơ giữa."""
    a, sau = ts["dai"] // 2, ts["rong"]
    z0 = -sau // 2
    z1 = z0 + sau - 1
    zg = z0 + 9
    chai = [(-a, z0, a, zg), (-a, zg, -6, z1), (6, zg, a, z1)]
    for x0, c0, x1, c1 in chai:
        for x in range(x0, x1 + 1):
            for z in range(c0, c1 + 1):
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, 3, z))
    for x0, c0, x1, c1 in chai:
        for x in range(x0, x1 + 1):
            for z in range(c0, c1 + 1):
                if x in (x0, x1) or z in (c0, c1):
                    xa = math.hypot(x - a, z - z0)
                    h = max(2, round(9 - xa * 0.2 + (k.hat(x // 3, z // 3, 81) - 0.5) * 3))
                    k.hop((x, 1, z), (x, h, z), "tuong")
                    if (x + z) % 4 == 0 and h >= 3:
                        k.cot(x, z, 1, h + 1, "cot")
    for x in range(-5, 6):
        for z in range(zg + 1, z1 + 1):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 4, z))
    # góc còn lại: hai tầng và mảng mái
    goc = (a - 9, z0, a, z0 + 7)
    vo(k, *goc, 2)
    ruot(k, *goc, 2)
    mai_hai_doc(k, *goc, 8, "x")
    for x in (-2, -1, 0):  # ống khói đơn độc
        for z in (z0 + 1, z0 + 2):
            k.cot(x, z, 1, 17 if x < 0 else 15, "tuong")
    k.hop((-2, 18, z0 + 1), (-1, 18, z0 + 2), "nhan")
    k.lam_cu(("west", "south"), 0.5, 0.4)
    lo_suoi(k, -1, 1, z0 + 3, "south")
    cua(k, -1, 1, zg, rong=3, cao=4)
    cua(k, -11, 1, zg, rong=2, cao=4)
    cua(k, 9, 1, zg, rong=2, cao=4)
    cua(k, a - 9, 1, z0 + 3, doc=True, cao=3, rong=2)
    cua(k, a, 1, zg + 6, doc=True, cao=4)  # tường vỡ, lối tắt phía đông
    cua(k, -a, 1, z0 + 4, doc=True, cao=4, rong=2)
    thang(k, a - 8, 1, z0 + 1, "east")
    k.khoet((a - 4, 5, z0 + 1), (a - 1, 7, z0 + 2))
    for x, z, n in ((-9, zg + 3, 2.6), (10, z1 - 3, 2.2), (-3, z0 + 6, 1.8)):
        k.dong_vun((x, 1, z), n, 2, "trang_tri" if x < 0 else "tuong")
    # giá chuông giữa sân: chuông đã mất, còn xích và đèn
    for x in (-3, 3):
        k.cot(x, zg + 6, 1, 5, "cot")
    k.hop((-3, 6, zg + 6), (3, 6, zg + 6), "cot")
    k.den((0, 6, zg + 6), xich=3)
    ban_ghe(k, -10, 1, z0 + 6)
    giuong(k, -a + 2, 1, z1 - 2, "south")
    giuong(k, a - 2, 5, z0 + 5, "north")
    k.den((a - 1, 5, z0 + 1))
    k.den((-a + 2, 1, z0 + 1))
    k.ruong((a - 1, 5, z0 + 6), 3, "west")
    k.ruong((-a + 1, 1, z1 - 1), 2, "east")
    for p in ((-9, 1, z0 + 3), (4, 1, z0 + 5), (-10, 1, z1 - 4), (3, 1, z1 - 2), (a - 3, 5, z0 + 3)):
        k.moc("be", p)
    loi_vao(k, 0, z1 + 1, z1 + 3)
    k.moc("cua", (0, 1, z1 + 3))


DUNG = {"nha_dai": nha_dai, "san_trong": san_trong, "thap_den": thap_den, "nha_san": nha_san, "thap_tro": thap_tro, "cau_noi": cau_noi, "nen_do": nen_do}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DUNG[ts["dang"]](k, ts)
    k.don_vun()
    return k
