"""b08 Cổng Cổ Thần: cổng vòm khổng lồ và một lõi lớn để làm việc.

Tham số đổi SƠ ĐỒ: "xep" là cách các cổng đứng với nhau, "so_cong" là số cổng.
  hang    ba cổng nối nhau theo một trục, lõi là mộ thất giữa hai cổng sau
  don     một cổng ngang khổng lồ, lõi trong hai chân cổng, có thang lên nóc
  vong    cổng xếp vòng quanh sân tròn, cao thấp xen kẽ
  vom     bốn cổng bốn hướng, bốn gân đá chụm lại thành đỉnh vòm
  goc     hai cổng đứng vuông góc, một cái đã gãy, lõi là gian nhà ở góc khuất
  banh    một vành tròn dựng đứng như bánh răng, hai khối máy hai bên
  dan     đàn ba tầng, cổng trên đỉnh, lõi nằm trong ruột đàn
"""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong

BIEN_THE = [
    {"so_cong": 3, "xep": "hang", "nua_ho": 3, "cao_cong": 21, "so_be": 1, "hang": 3},
    {"so_cong": 1, "xep": "don", "nua_ho": 7, "cao_cong": 26, "so_be": 1, "hang": 3},
    {"so_cong": 6, "xep": "vong", "nua_ho": 3, "cao_cong": 20, "so_be": 4, "hang": 3},
    {"so_cong": 4, "xep": "vom", "nua_ho": 4, "cao_cong": 13, "so_be": 4, "hang": 3},
    {"so_cong": 2, "xep": "goc", "nua_ho": 5, "cao_cong": 22, "so_be": 3, "hang": 3},
    {"so_cong": 1, "xep": "banh", "nua_ho": 10, "cao_cong": 23, "so_be": 3, "hang": 3},
    {"so_cong": 1, "xep": "dan", "nua_ho": 5, "cao_cong": 38, "so_be": 0, "hang": 3},
]


# ---------------------------------------------------------------- hình thuần
def vom_cao(u, nua_ho, chan, nhip):
    """Lớp không khí cao nhất của ô cửa tại độ lệch u so với giữa cổng (vòm nửa bầu dục)."""
    if abs(u) > nua_ho:
        return 0
    return chan + round(nhip * math.sqrt(max(0.0, 1 - (u / (nua_ho + 0.5)) ** 2)))


def dinh_cao(u, nua_rong, cao, kieu):
    """Mặt trên của cổng tại độ lệch u: sừng ở hai đầu, chóp nhọn, giật bậc hay phẳng."""
    a = abs(u)
    if kieu == "sung":
        return cao + (5 if a > nua_rong - 1 else 3 if a > nua_rong - 2 else 0)
    if kieu == "nhon":
        return cao + round((1 - a / nua_rong) * 5)
    if kieu == "bac":
        return cao - int(a / max(1.0, nua_rong / 3)) * 2
    return cao


# ---------------------------------------------------------------- khối dùng chung
def nen(k, ds, khi=5):
    """Lát nền và ghi không khí thật phía trên để cây, sườn đồi không chen vào lối đi."""
    for x, z in ds:
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, khi, z))


def dia_o(r, cx=0, cz=0):
    n = math.ceil(r)
    return [(cx + x, cz + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r]


def o_chu_nhat(x0, x1, z0, z1):
    return [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)]


def cong_da(k, cx, cz, tiep, nua_ho, tru, day, chan, nhip, cao, dinh, y0=1):
    """Một cổng vòm. tiep = (tx, tz): véc-tơ đơn vị chạy dọc mặt cổng. tru: bề ngang mỗi chân; cao tính từ y0."""
    tx, tz = tiep
    w_nua = day / 2
    rong = nua_ho + tru
    n = math.ceil(rong + w_nua) + 1
    for dx in range(-n, n + 1):
        for dz in range(-n, n + 1):
            u, w = round(dx * tx + dz * tz, 3), round(dz * tx - dx * tz, 3)
            if abs(u) > rong + 0.3 or abs(w) > w_nua + 0.01:
                continue
            x, z = cx + dx, cz + dz
            tren = dinh_cao(u, rong, cao, dinh)
            ho = vom_cao(u, nua_ho, chan, nhip)
            mat = abs(w) > w_nua - 1
            for h in range(1, tren + 1):
                y = y0 + h - 1
                if h <= ho:
                    k.khi((x, y, z))
                    continue
                vai = "tuong"
                if mat and abs(u) > rong - 1.2:
                    vai = "cot"                      # gờ góc chạy suốt chiều cao
                elif mat and ho and h <= ho + 1:
                    vai = "nhan"                     # viền vòm để từ xa đọc ra ô cửa
                elif h == tren or h == cao - 4:
                    vai = "cot" if dinh != "sung" else "mai"
                elif h == 1:
                    vai = "nhan"
                k.dat((x, y, z), vai)
            if abs(u) < 0.5 and mat and ho:
                k.dat((x, y0 + ho + 1, z), "sang")   # đá khoá vòm phát sáng


def be_le(k, x, z, y=1):
    """Bệ kê: khối nhấn, bốn bậc quanh, mốc nằm ngay trên."""
    ten = k.chon("bac", (x, y, z))
    k.dat((x, y, z), "nhan")
    for m in NGANG:
        q = cong((x, y, z), HUONG[m])
        k.dat(q, f"{ten}[facing={NGUOC[m]},half=bottom]")
        k.khoet((q[0], y + 1, q[2]), (q[0], y + 2, q[2]))
    k.moc("be", (x, y + 1, z))


def vong_giu(k, x, z, r, y=0):
    """Vòng đứng giữ: vành nền sáng màu khác, tâm có khối đèn."""
    for p in dia_o(r + 0.5, x, z):
        d = math.hypot(p[0] - x, p[1] - z)
        if d > r - 0.6:
            k.dat((p[0], y, p[1]), "nhan")
    k.dat((x, y, z), "sang")


def cot_den(k, x, z, cao, y=1):
    """Cột đá thấp đội đèn: dẫn mắt dọc lối đi."""
    for i in range(cao):
        k.dat((x, y + i, z), "rao")
    k.den((x, y + cao, z))


def tuong_vo(k, x, z, dx, dz, dai=4):
    """Mảng tường đổ cao thấp, đủ che một người."""
    for i in range(dai):
        for y in range(1, 2 + int(k.hat(x + i * dx, z + i * dz, 71) * 2) + (i < 2)):
            k.dat((x + i * dx, y, z + i * dz), "tuong")


# ---------------------------------------------------------------- bảy sơ đồ
def so_do_hang(k, ts):
    a, cao = ts["nua_ho"], ts["cao_cong"]
    nen(k, o_chu_nhat(-11, 11, -20, 21), 6)
    for cz, h, dinh in ((15, cao - 10, "phang"), (3, cao - 5, "bac"), (-17, cao, "nhon")):
        cong_da(k, 0, cz, (1, 0), a, 4 if cz > -17 else 7, 3, h - 8 if cz > -17 else 7, 4, h, dinh)
    # mộ thất: lõi giữa cổng thứ hai và cổng cuối
    k.phong((-9, 0, -16), (9, 7, -3), tran="mai")
    for nx, z0, z1, y in ((7, -15, -4, 8), (4, -14, -5, 9)):           # mái giật hai cấp cho ra dáng lăng mộ
        k.hop((-nx, y, z0), (nx, y, z1), "mai")
    k.khoet((-2, 7, -11), (2, 9, -8))                                  # giếng trời rọi xuống vòng giữ
    for x in (-9, 9):
        for z in (-16, -10, -3):
            k.cot(x, z, 8, 8, "nhan")
    k.cong_vom((0, 1, -3), "north", 5, 5, 1)
    k.khoet((-9, 1, -9), (-9, 3, -8))                                  # lỗ sập bên hông: lối thoát tắt
    for x in (-6, 6):
        k.cot(x, -12, 1, 6)
        k.cot(x, -7, 1, 6)
    k.lam_cu("west", 0.45, 0.4)
    for x in (-9, -6, 6, 9):                                           # hai dãy bia mộ giữa hai cổng trước, nấp được
        for z in (7, 11):
            cao_bia = 2 if k.hat(x, z, 72) < 0.65 else 1
            k.cot(x, z, 1, cao_bia)
            k.dat((x, cao_bia + 1, z), "phien")
    for z in (19, 9, -1):
        for x in (-3, 3):
            cot_den(k, x, z, 2)
    vong_giu(k, 0, -9, 3)
    k.moc("be", (0, 1, -9))
    for x in (-7, 7):
        k.den((x, 7, -9), xich=2)
    k.ruong((-7, 1, -15), ts["hang"], "south")
    k.ruong((7, 1, -15), ts["hang"] - 1, "south")
    k.dat((-8, 1, -15), "trang_tri")
    k.dat((8, 1, -15), "trang_tri")
    k.moc("cua", (0, 1, 21))


def so_do_don(k, ts):
    a, cao = ts["nua_ho"], ts["cao_cong"]
    nen(k, o_chu_nhat(-21, 21, -10, 13), 6)
    cong_da(k, 0, 0, (1, 0), a, 11, 11, 10, 8, cao, "phang")
    for s in (-1, 1):                                                  # hai tháp canh nhô trên đầu cổng
        for x in range(13, 19):
            for z in range(-4, 5):
                for y in range(cao + 1, cao + (7 if s < 0 else 4)):
                    if x in (13, 18) or z in (-4, 4):
                        if not (z == 4 and x in (15, 16) and y < cao + 3):
                            k.dat((s * x, y, z), "cot" if x in (13, 18) and z in (-4, 4) else "tuong")
                    else:
                        k.khi((s * x, y, z))
        k.mai_doc((s * 13, 0, -4), (s * 18, 0, 4), cao + (7 if s < 0 else 4), "z")
    k.khoet((13, cao + 1, -1), (13, cao + 3, 1))                       # cửa tháp đông mở ra nóc cổng
    k.khoet((-12, cao + 1, -5), (12, cao + 3, 5))                      # lối đi trên nóc
    for x in range(-11, 12):                                           # lan can trên nóc
        for z in (-5, 5):
            if x % 2 == 0:
                k.dat((x, cao + 1, z), "rao")
    # lõi: hai gian rộng khoét trong chân cổng, cửa mở ra lòng vòm và ra mặt trước
    for s in (-1, 1):
        k.khoet((s * 9, 1, -3), (s * 16, 7, 3))
        k.khoet((s * 7, 1, -1), (s * 8, 3, 1))
        k.cong_vom((s * 13, 1, 5), "north", 3, 4, 2)
        k.cot(s * 11, 2, 1, 7)
    k.lam_cu("north", 0.3, 0.15)
    k.khoet((14, 8, -3), (14, cao + 3, -3))                            # giếng thang trong chân đông
    k.hop((14, 1, -4), (14, cao, -4), "cot")
    k.thang_leo((14, 1, -3), cao, "south")
    for x in (-16, 16):
        k.den((x, 8, 0), xich=2)
    k.den((-10, 8, -2), xich=3)
    for s in (-1, 1):
        k.den((s * 5, 17, 3), xich=4)
    for x in (-9, 9):
        for z in (8, 11):
            cot_den(k, x, z, 2)
    for x, z, rong in ((-16, 9, 3.6), (4, -8, 3.2), (17, 9, 2.8)):
        k.dong_vun((x, 1, z), rong, 2.6)
    vong_giu(k, 0, 0, 4)
    k.moc("be", (0, 1, 0))
    k.ruong((-15, 1, -3), ts["hang"] - 1, "south")
    k.ruong((6, cao + 1, 0), ts["hang"], "east")
    k.dat((5, cao + 1, 0), "trang_tri")
    k.den((6, cao + 1, 2))
    k.moc("cua", (0, 1, 13))


def so_do_vong(k, ts):
    so, a, cao = ts["so_cong"], ts["nua_ho"], ts["cao_cong"]
    R = 17
    nen(k, dia_o(22.3), 7)
    for p in dia_o(22.3):
        d = math.hypot(*p)
        if 5.5 < d < 6.6 or 13 < d < 14.1:
            k.dat((p[0], 0, p[1]), "nhan")
    for i in range(so):
        g = math.radians(90 + 360 * i / so)
        cx, cz = round(math.cos(g) * R), round(math.sin(g) * R)
        h = cao if i % 2 else cao - 8
        cong_da(k, cx, cz, (-math.sin(g), math.cos(g)), a, 3, 3, h - 8, 4, h, "sung")
        m = math.radians(90 + 360 * (i + 0.5) / so)                    # tường gãy giữa hai cổng
        for r in (18, 19):
            x, z = round(math.cos(m) * r), round(math.sin(m) * r)
            k.hop((x, 1, z), (x, 2 + (i + r) % 3, z), "tuong")
    k.lam_cu(("east", "north"), 0.35, 0.0)
    for i in range(so):
        g = math.radians(90 + 360 * i / so)
        x, z = round(math.cos(g) * 13), round(math.sin(g) * 13)
        if i:
            cot_den(k, x, z, 1 + i % 2)
    for i in range(4):
        g = math.radians(45 + 90 * i)
        be_le(k, round(math.cos(g) * 9), round(math.sin(g) * 9))
    k.dat((0, 0, 0), "sang")
    for p in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        k.dat((p[0], 0, p[1]), "sang")
    for x, z, hang, mat in ((0, -21, ts["hang"], "south"), (19, 10, ts["hang"] - 1, "west")):
        k.khoet((x, 1, z), (x, 2, z))
        k.ruong((x, 1, z), hang, mat)
        for dx in (-1, 1):
            k.dat((x + (dx if mat == "south" else 0), 1, z + (dx if mat != "south" else 0)), "nhan")
    k.moc("cua", (0, 1, 21))


def so_do_vom(k, ts):
    a, cao = ts["nua_ho"], ts["cao_cong"]
    R = 17
    nen(k, [p for p in o_chu_nhat(-20, 20, -20, 20) if abs(p[0]) + abs(p[1]) <= 32], 8)
    for dx, dz in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        cong_da(k, dx * R, dz * R, (abs(dz), abs(dx)), a, 4, 5, 6, 4, cao, "nhon" if dz else "bac")
        for r in range(0, R + 1):                                      # gân vòm từ đầu cổng chụm về giữa
            y = cao + round(13 * (1 - (r / R) ** 2))
            for v in (-1, 0, 1):
                x, z = dx * r + dz * v, dz * r + dx * v
                k.hop((x, y - 1, z), (x, y + (v == 0), z), "cot" if v == 0 else "mai")
            if r % 5 == 4:
                k.den((dx * r, y - 1, dz * r), xich=3)
    for p in dia_o(3.5):
        k.dat((p[0], cao + 13, p[1]), "nhan")
    k.hop((0, cao + 10, 0), (0, cao + 12, 0), "sang")
    for sx in (-1, 1):                                                 # bốn mỏm san hô ở góc: chỗ nấp và hốc rương
        for sz in (-1, 1):
            k.dong_vun((sx * 14, 1, sz * 14), 4.6, 5.0, "trang_tri")
    for p in dia_o(11.5):
        if 10.4 < math.hypot(*p):
            k.dat((p[0], 0, p[1]), "nhan")
    k.lam_cu("east", 0.3, 0.0)
    for sx in (-1, 1):
        for sz in (-1, 1):
            be_le(k, sx * 6, sz * 6)
            cot_den(k, sx * 10, sz * 10, 2)
    k.dat((0, 0, 0), "sang")
    for x, z, hang, mat, dz in ((-14, -14, ts["hang"], "south", 1), (14, -14, ts["hang"] - 1, "south", 1)):
        for i in range(0, 6):
            k.khoet((x - 1, 1, z + i * dz), (x + 1, 3, z + i * dz))
            k.dat((x, 0, z + i * dz), "san")
        k.hop((x - 1, 4, z), (x + 1, 4, z + 3), "mai")
        k.ruong((x, 1, z), hang, mat)
    k.don_vun()
    k.moc("cua", (0, 1, 20))


def so_do_goc(k, ts):
    a, cao = ts["nua_ho"], ts["cao_cong"]
    nen(k, o_chu_nhat(-19, 19, -18, 19), 6)
    cong_da(k, -3, -13, (1, 0), a, 5, 5, 9, 5, cao, "bac")
    cong_da(k, 15, 3, (0, 1), a, 4, 3, 7, 4, cao - 5, "sung")
    for x in range(13, 18):                                            # cổng đông đã gãy mất nửa phía nam
        for z in range(3, 13):
            day = 3 + max(0, 12 - z) // 2 + int(k.hat(x, z, 73) * 3)
            for y in range(day, cao + 2):
                if k.co((x, y, z)):
                    k.khi((x, y, z))
    k.dong_vun((10, 1, 11), 5.5, 4.0)
    k.dong_vun((6, 1, 15), 3.0, 2.2)
    # lõi: gian thờ góc tây nam, mái sập một nửa
    k.phong((-17, 0, 1), (-5, 6, 15), tran="mai")
    k.khoet((-11, 6, 9), (-6, 6, 14))
    k.cong_vom((-5, 1, 8), "west", 5, 4, 1)
    k.khoet((-12, 1, 1), (-11, 2, 1))                                  # lỗ tường phía sau gian: lối tắt ra sân bắc
    for z in (4, 12):
        k.cot(-8, z, 1, 5)
    k.lam_cu("east", 0.55, 0.7)
    for x, z, r in ((-12, -13, 2.6), (7, -13, 2.3), (-15, 3, 2.4)):    # tán lá và rễ phủ đỉnh
        y = max((p[1] for p, v in k.o.items() if p[0] == x and p[2] == z and v[0] != "minecraft:air"), default=0)
        for px, pz in dia_o(r, x, z):
            k.dat((px, y + 1, pz), "mangrove_leaves[persistent=true]")
            if (px, pz) != (x, z) and k.hat(px, pz, 74) < 0.35:
                k.dat((px, y + 2, pz), "mangrove_leaves[persistent=true]")
        k.dat((x, y + 1, z), "mangrove_log[axis=y]")
    for x, z, dx, dz in ((3, -1, 1, 0), (-2, 9, 0, 1), (6, 5, 1, 0)):
        tuong_vo(k, x, z, dx, dz)
    for x, z in ((-4, 1), (6, -3), (-2, 15)):
        cot_den(k, x, z, 2)
    for p in ((-13, 6, 5), (-9, 6, 4)):
        k.den(p, xich=2)
    for x, z in ((2, 4), (-8, -5), (8, -5)):
        be_le(k, x, z)
    k.ruong((-16, 1, 14), ts["hang"], "east")
    k.ruong((-16, 1, 2), ts["hang"] - 1, "east")
    k.dat((-16, 1, 8), "nhan")
    k.den((-16, 2, 8))
    k.moc("cua", (0, 1, 19))


def so_do_banh(k, ts):
    nh, cao = ts["nua_ho"], ts["cao_cong"]
    ngoai = nh + 3.2
    tam = cao - 13
    nen(k, o_chu_nhat(-23, 21, -12, 16), 6)
    for x in range(-18, 19):
        for y in range(1, cao + 4):
            d = math.hypot(x, y - tam)
            goc = math.degrees(math.atan2(y - tam, x)) % 30
            rang = d <= ngoai + 3.0 and 7 < goc < 23
            for z in range(-2, 3):
                if nh < d <= ngoai:
                    k.dat((x, y, z), "nhan" if d < nh + 1.1 and abs(z) == 2 else "tuong" if abs(z) == 2 else "mai")
                elif ngoai < d and rang and abs(z) <= 2:
                    k.dat((x, y, z), "cot" if abs(z) == 2 else "nhan")
                elif d <= nh:
                    k.khi((x, y, z))
    for x in (-12, -11, -10, 10, 11, 12):                              # chân đỡ vành
        for z in range(-4, 5):
            k.hop((x, 1, z), (x, 3 if abs(z) > 2 else 2, z), "tuong")
    # lõi: nhà máy phía tây, hai tầng, ống khói
    k.phong((-22, 0, -8), (-13, 10, 8), tran="mai")
    k.cong_vom((-13, 1, 5), "west", 3, 4, 1)
    k.cong_vom((-17, 1, 8), "north", 3, 4, 1)
    k.hop((-21, 5, -7), (-17, 5, 7), "san")                            # gác xép
    k.thang((-16, 1, 3), "north", 5, rong=1)
    k.khoet((-16, 6, -1), (-16, 8, -2))
    k.tru((-20, 11, -6), 2.4, cao - 6, "tuong", day=1)
    # khối đông: kho thấp mái phẳng, nồi hơi nhô cao
    k.phong((14, 0, -3), (20, 6, 7), tran="mai")
    k.cong_vom((14, 1, 2), "east", 3, 4, 1)
    k.tru((17, 7, 2), 2.6, 5, "mai")
    k.lam_cu("north", 0.25, 0.0)
    for x, z in ((-20, -3), (-20, 3)):
        k.den((x, 10, z), xich=2)
        k.den((x, 5, z), xich=1)
    k.den((18, 6, 3), xich=1)
    for x in (-7, 7):
        for z in (7, 13):
            cot_den(k, x, z, 2)
    k.den((0, tam + nh + 1, 0), xich=6)
    for x, z in ((-6, 8), (6, 8), (0, -8)):
        be_le(k, x, z)
    for x, z in ((8, -7), (-9, -8)):
        tuong_vo(k, x, z, -1 if x > 0 else 1, 0)
    k.ruong((-21, 6, -7), ts["hang"], "south")
    k.ruong((19, 1, -2), ts["hang"] - 1, "south")
    k.dat((-21, 1, -7), "waxed_copper_block" if k.vung == "co_may" else "trang_tri")
    k.moc("cua", (0, 1, 16))


def so_do_dan(k, ts):
    a, cao = ts["nua_ho"], ts["cao_cong"]
    nen(k, o_chu_nhat(-21, 21, -21, 22), 5)
    tang = ((18, 1, 4), (14, 5, 8), (10, 9, 12))
    for nua, y0, y1 in tang:
        for x, z in o_chu_nhat(-nua, nua, -nua, nua):
            goc = abs(x) == nua and abs(z) == nua
            vien = max(abs(x), abs(z)) == nua
            for y in range(y0, y1 + 1):
                k.dat((x, y, z), "cot" if goc else "nhan" if vien and y == y1 else "tuong")
            if vien is False and y1 == 12:
                k.dat((x, y1, z), "san")
            k.khoet((x, y1 + 1, z), (x, y1 + 3, z)) if y1 == 12 else None
        for x, z in o_chu_nhat(-nua, nua, -nua, nua):                  # mặt tầng còn lộ ra cũng là khí thật
            if max(abs(x), abs(z)) > nua - 4 and y1 < 12:
                k.khoet((x, y1 + 1, z), (x, y1 + 3, z))
    cong_da(k, 0, -3, (1, 0), a, 5, 5, 12, 6, cao - 12, "sung", y0=13)
    for s in (-1, 1):  # hai sừng đá cong ra ngoài trên đầu cổng
        for i, (dx, y) in enumerate(((8, 39), (9, 40), (10, 41), (11, 42), (11, 43), (11, 44), (10, 45), (10, 46))):
            k.hop((s * dx, y, -4), (s * dx + s, y + 1, -2 if i < 5 else -3), "nhan" if i > 5 else "mai")
    k.thang((-2, 1, 22), "north", 12, rong=5)
    # lõi: hầm bia trong ruột đàn, cửa từ phía đông
    k.khoet((-8, 1, -8), (8, 7, 6))
    for x in (-5, 5):
        for z in (-4, 2):
            k.cot(x, z, 1, 7)
    k.khoet((9, 1, -2), (18, 3, 0))
    k.lam_cu("south", 0.2, 0.0)
    k.khoet((-7, 8, -8), (-7, 15, -8))                                 # giếng thang từ hầm lên đỉnh
    k.hop((-7, 1, -9), (-7, 12, -9), "cot")
    k.thang_leo((-7, 1, -8), 12, "south")
    for x in (-5, 5):
        k.den((x, 8, -1), xich=2)
    k.den((0, 8, -6), xich=2)
    for x in (-4, 4):
        for y, z in ((5, 17), (9, 13), (13, 9)):
            k.den((x, y, z))
    for x in (-18, 18):
        for z in (-18, 18):
            cot_den(k, x, z, 2, y=5)
    for x in (11, 17):
        for z in (-3, 1):
            if x == 17:
                cot_den(k, 20, z, 2)
    for p in dia_o(2.5, 0, -5):
        k.dat((p[0], 0, p[1]), "nhan")
    k.dat((0, 0, -5), "sang")
    k.moc("bia", (0, 1, -5))
    k.ruong((7, 1, -8), ts["hang"] - 1, "south")
    k.ruong((0, 13, -8), ts["hang"], "north")
    k.den((-1, 13, -8))
    k.den((1, 13, -8))
    k.moc("cua", (0, 1, 22))


SO_DO = {"hang": so_do_hang, "don": so_do_don, "vong": so_do_vong, "vom": so_do_vom, "goc": so_do_goc, "banh": so_do_banh, "dan": so_do_dan}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["xep"]](k, ts)
    k.don_vun()
    return k
