"""o03 Ngai Đổ: sảnh dài dẫn từ cửa phía nam tới bệ ngai phía bắc. Mỗi biến thể là một kiểu sảnh riêng:
thánh đường đổ mái, hàng cột trên đài trời, hầm vòm chìm, sân cửa tháp trước đài bậc, đường mộ tới tháp đơn,
nhà dài mái dốc có cánh ngang, và sảnh xoè quạt cao dần về phía ngai."""
import math

from nen import Khuon

# dang   : sơ đồ sảnh (đổi hẳn hình bao và phân bố chiều cao)
# dai    : chiều dài sảnh theo trục bắc nam
# gian   : số gian, hàng cột hay đoạn tường
# canh   : số cánh bên mỗi phía
BIEN_THE = [
    {"dang": "thanh_duong", "dai": 41, "gian": 7, "canh": 1},
    {"dang": "dai_troi", "dai": 42, "gian": 5, "canh": 1},
    {"dang": "ham_vom", "dai": 39, "gian": 4, "canh": 3},
    {"dang": "cua_thap", "dai": 39, "gian": 3, "canh": 0},
    {"dang": "duong_mo", "dai": 45, "gian": 6, "canh": 1},
    {"dang": "nha_dai", "dai": 41, "gian": 8, "canh": 2},
    {"dang": "quat", "dai": 41, "gian": 5, "canh": 0},
]


def nen_lat(k, x0, x1, z0, z1, tham=0):
    """Lát sàn y = 0; tham > 0 thì có dải giữa dẫn mắt từ cửa tới ngai."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            k.dat((x, 0, z), "nhan" if tham and abs(x) == tham else "san")


def be_ngai(k, zb, nua, sau, bac, day=0):
    """Bệ bậc: tựa vào z = zb, rộng 2*nua+1, sâu sau, cao bac; mép trước mỗi lớp là cầu thang. day: mặt sàn đỡ bệ."""
    ten = k.chon("bac", (0, 0, 0))
    for i in range(bac):
        y = day + 1 + i
        w, zt = nua - i, zb + sau - 1 - i
        k.hop((-w, y, zb), (w, y, zt), "tuong")
        for x in range(-w, w + 1):
            k.dat((x, y, zt), f"{ten}[facing=north]")
    k.giu((-nua, day + 1, zb), (nua, day + bac, zb + sau))


def ngai(k, y, z, cao, gay=1):
    """Ngai đổ: ghế quay mặt về nam, hai tay vịn, lưng cao phía sau đã gãy một bên. y là lớp đặt ghế, z là hàng ghế."""
    ten = k.chon("bac", (0, 0, 0))
    k.dat((0, y, z), f"{ten}[facing=north]")
    for s in (-1, 1):
        k.dat((s, y, z), "nhan")
        k.dat((s, y + 1, z), "rao")
    for x in range(-2, 3):
        h = cao if x * gay <= 0 else max(2, cao - 2 - 2 * abs(x))
        k.hop((x, y, z - 1), (x, y + h - 1, z - 1), "cot" if abs(x) == 2 else "tuong")
        k.giu((x, y, z - 1), (x, y + h - 1, z - 1))
    k.dat((0, y + 2, z - 1), "sang")
    k.dat((0, y + cao, z - 1), "nhan")
    # mảnh lưng ngai rơi xuống ngay cạnh ghế
    k.dat((3 * gay, y, z), "nhan")
    k.dat((3 * gay, y, z + 1), f"{ten}[facing=west]")


def den_dung(k, x, y, z, cao=1):
    """Trụ đèn: cao khối tường thấp rồi một ngọn đèn."""
    for i in range(cao):
        k.dat((x, y + i, z), "rao")
    k.den((x, y + cao, z))


# ---------------------------------------------------------------- 1. thánh đường đổ mái
def thanh_duong(ts, k):
    z1 = ts["dai"] // 2
    z0 = -z1
    nen_lat(k, -11, 11, z0, z1, tham=2)
    k.khoet((-10, 1, z0 + 1), (10, 13, z1 - 1))
    buoc = (z1 - z0) / ts["gian"]
    cot_z = [round(z0 + i * buoc) for i in range(ts["gian"] + 1)]
    for s in (-1, 1):
        k.hop((11 * s, 1, z0), (11 * s, 6, z1), "tuong")
        for i, z in enumerate(cot_z):
            k.hop((11 * s, 1, z), (11 * s, 8, z), "cot")
            k.hop((12 * s, 0, z), (12 * s, 4, z), "tuong")  # trụ ốp ngoài
            k.hop((6 * s, 1, z), (6 * s, 9, z), "cot")
            if i < ts["gian"]:
                g = (z + cot_z[i + 1]) // 2
                k.khoet((11 * s, 2, g), (11 * s, 4, g))
        # tường cao trên hàng cột, cửa sổ nhỏ; đỉnh răng cưa vì đã đổ
        for z in range(z0, z1 + 1):
            h = 14 - (0 if z < -4 else int(k.hat(z // 3, s, 11) * 4))
            k.hop((6 * s, 7, z), (6 * s, h, z), "tuong")
            if (z - z0) % 5 in (2, 3) and h >= 12:
                k.khoet((6 * s, 9, z), (6 * s, 11, z))
        for x in range(7, 11):  # mái chái thấp
            k.hop((x * s, 7, z0 + 1), (x * s, 7, z1 - 1), "mai")
    # một đoạn chái tây nam đã sập: lối tắt vào bằng tường hông
    k.khoet((-10, 7, 4), (-7, 7, z1 - 1))
    k.khoet((-12, 1, 8), (-11, 8, 12))
    k.dong_vun((-9, 1, 14), 3.4, 3)
    # đầu hồi bắc và nam
    for z, dinh in ((z0, 22), (z1, 17)):
        for x in range(-11, 12):
            h = 6 if abs(x) > 6 else dinh - abs(x)
            k.hop((x, 1, z), (x, h, z), "cot" if abs(x) in (6, 11) else "tuong")
    for x in range(-2, 3):
        for y in range(10, 15):
            if abs(x) + abs(y - 12) <= 2:
                k.dat((x, y, z1), "song")
    k.cong_vom((0, 1, z1), "north", 5, 6, 1)
    # mái còn lại chỉ che gian ngai
    k.mai_doc((-6, 0, z0 + 1), (6, 0, z0 + 10), 14, truc="z", bac="brick_stairs")
    k.khoet((2, 14, z0 + 7), (6, 21, z0 + 10))
    k.lam_cu("west", 0.35, 0.6)

    be_ngai(k, z0 + 2, 5, 6, 3)
    ngai(k, 4, z0 + 4, 8)
    for s in (-1, 1):
        den_dung(k, 5 * s, 2, z0 + 5, 2)
        for z in cot_z[1:-1]:
            k.den((8 * s, 7, z), xich=2) if k.co((8 * s, 7, z)) else den_dung(k, 9 * s, 1, z + 1)
    den_dung(k, -3, 1, z1 - 2)
    den_dung(k, 3, 1, z1 - 2)
    # ghế dài còn lại, lộn xộn: chỗ nấp
    bac = k.chon("bac", (0, 0, 0))
    for z in (-3, 2, 11):
        for x in (-5, -4, 4, 5):
            if k.hat(x, z, 12) < 0.75:
                k.dat((x, 1, z), f"{bac}[facing=south]")
    k.dat((8, 1, z0 + 3), "trang_tri")
    k.dat((8, 1, z0 + 2), "trang_tri")
    k.ruong((0, 1, z0 + 1), 3, "east")  # khe sau ngai, chui vào từ hai đầu bệ
    k.khoet((-6, 1, z0 + 1), (-1, 2, z0 + 1))
    k.khoet((1, 1, z0 + 1), (6, 2, z0 + 1))
    k.ruong((10, 1, z0 + 2), 2, "west")
    for x in (-3, 3):
        k.moc("be", (x, 1, -5))
        k.moc("be", (x, 1, 7))
    k.moc("cua", (0, 1, z1))


# ---------------------------------------------------------------- 2. đài cột giữa trời
def dai_troi(ts, k):
    z1 = ts["dai"] // 2 - 1
    z0 = -ts["dai"] // 2
    bac = k.chon("bac", (0, 0, 0))

    def mat_dai(x, z):
        return (abs(x) <= 8 and -9 <= z <= z1) or (abs(x) <= 8 + 12 * ts["canh"] and z0 <= z <= -9)

    for x in range(-20, 21):
        for z in range(z0, z1 + 1):
            if not mat_dai(x, z):
                continue
            k.dat((x, 0, z), "san")
            vien = not (mat_dai(x + 1, z) and mat_dai(x - 1, z) and mat_dai(x, z + 1) and mat_dai(x, z - 1))
            k.hop((x, 1, z), (x, 2, z), "tuong")
            k.dat((x, 3, z), "cot" if vien else "nhan" if abs(x) == 3 else "san")
            k.khoet((x, 4, z), (x, 7, z))
    # bậc lên chính diện và hai đầu cánh
    for i in range(3):
        for x in range(-4, 5):
            z = z1 + 3 - i
            k.hop((x, 0, z), (x, i, z), "tuong")
            k.dat((x, i + 1, z), f"{bac}[facing=north]")
            k.khoet((x, i + 2, z), (x, 6, z))
        for s, mat in ((-1, "east"), (1, "west")):
            for z in range(-13, -10):
                x = s * (23 - i)
                k.hop((x, 0, z), (x, i, z), "tuong")
                k.dat((x, i + 1, z), f"{bac}[facing={mat}]")
                k.khoet((x, i + 2, z), (x, 6, z))
    # đường hầm dưới đài, xuyên từ cánh tây sang cánh đông
    zh = z0 + 5
    k.khoet((-23, 1, zh), (23, 2, zh))
    for s in (-1, 1):
        k.hop((s * 21, 0, zh), (s * 23, 0, -11), "san")
        k.khoet((s * 23, 1, zh), (s * 23, 4, -11))
    k.khoet((-2, 1, zh - 2), (2, 2, zh - 1))
    for x in (-12, -6, 6, 12):
        k.dat((x, 3, zh), "sang")
    k.dat((0, 3, zh - 1), "sang")

    def tru(x, z, dinh):
        k.hop((x, 4, z), (x, dinh, z), "cot")
        k.hop((x - 1, 4, z), (x + 1, 4, z), "nhan")
        k.hop((x, 4, z - 1), (x, 4, z + 1), "nhan")
        k.hop((x - 1, dinh + 1, z - 1), (x + 1, dinh + 1, z + 1), "mai")
        k.dat((x, dinh + 1, z), "sang")
        k.giu((x, 3, z), (x, dinh + 1, z))

    hang = [-5 + round(i * (z1 - 2 + 5) / (ts["gian"] - 1)) for i in range(ts["gian"])]
    for i, z in enumerate(hang):
        for s in (-1, 1):
            if i == 3 and s == 1:  # cột đổ nằm vắt trên sàn
                k.hop((7, 4, z), (7, 6, z), "cot")
                k.hop((2, 4, z + 1), (6, 4, z + 1), "cot")
                continue
            tru(7 * s, z, 17 - i)
    for s in (-1, 1):
        tru(18 * s, z0 + 1, 12)
        tru(18 * s, -10, 10)
        tru(12 * s, -10, 8)
    # lưng trời sau ngai: tấm cao có lỗ tròn như vầng trăng
    for x in range(-6, 7):
        h = 27 - 2 * abs(x) if x < 3 else 19 - x
        k.hop((x, 4, z0), (x, h, z0), "cot" if abs(x) == 6 else "tuong")
    for x in range(-4, 5):
        for y in range(14, 23):
            d = math.hypot(x, y - 18)
            if d <= 2.6:
                k.khi((x, y, z0))
            elif d <= 3.7 and k.co((x, y, z0)):
                k.dat((x, y, z0), "sang" if (x + y) % 3 == 0 else "nhan")
    k.lam_cu("east", 0.25, 0.1)

    be_ngai(k, z0 + 1, 5, 7, 2, day=3)
    ngai(k, 6, z0 + 3, 7, gay=-1)
    for s in (-1, 1):
        den_dung(k, 6 * s, 4, z0 + 2, 2)
        den_dung(k, 5 * s, 4, z1, 1)
        for z in (-12, -16):
            k.hop((9 * s, 4, z), (10 * s, 5, z), "tuong")  # tường lửng: chỗ nấp ở hai cánh
    k.ruong((0, 1, zh - 2), 3)
    k.ruong((-19, 4, z0 + 1), 2, "east")
    for x in (-4, 4):
        k.moc("be", (x, 4, -2))
        k.moc("be", (x, 4, 12))
    k.moc("cua", (0, 1, z1 + 3))


# ---------------------------------------------------------------- 3. hầm vòm và các ngách hông
def ham_vom(ts, k):
    z1 = ts["dai"] // 2
    z0 = -z1
    nen_lat(k, -9, 9, z0, z1, tham=3)
    tam = [-12 + round(i * 24 / (ts["canh"] - 1)) for i in range(ts["canh"])]
    buoc = (z1 - z0 - 2) / ts["gian"]
    suon = {round(z0 + 1 + i * buoc) for i in range(ts["gian"] + 1)}
    for z in range(z0, z1 + 1):
        for x in range(-11, 12):
            for y in range(1, 12):
                d = math.hypot(x, y - 0.5)
                if z == z0 and d <= 9.4:
                    k.dat((x, y, z), "tuong")
                elif d <= 7.6:
                    k.khi((x, y, z))
                elif d <= 9.4:
                    k.dat((x, y, z), "cot" if z in suon else "tuong")
                elif z in suon and d <= 10.6:
                    k.dat((x, y, z), "cot")
    # ngách hông: phòng thấp có mái, thông với nhau bằng khe hẹp phía ngoài
    for s in (-1, 1):
        for i, zc in enumerate(tam):
            for x in range(9, 17):
                for z in range(zc - 4, zc + 5):
                    k.dat((x * s, 0, z), "san")
                    vien = x == 16 or abs(z - zc) == 4
                    cao = 5 + (i == 1)
                    if vien:
                        k.hop((x * s, 1, z), (x * s, cao, z), "tuong")
                    else:
                        k.khoet((x * s, 1, z), (x * s, cao - 1, z))
                        k.dat((x * s, cao, z), "mai")
            k.khoet((6 * s, 1, zc - 1), (10 * s, 3, zc + 1))
            k.den((12 * s, 5 + (i == 1), zc), xich=1)
        for a, b in zip(tam, tam[1:]):
            k.hop((13 * s, 0, a + 3), (15 * s, 4, b - 3), "tuong")
            k.khoet((14 * s, 1, a + 3), (14 * s, 2, b - 3))
    # cửa nam và một chỗ vòm thủng để lọt sáng, đá đổ dưới đó
    for x in range(-9, 10):
        for y in range(1, 11):
            if math.hypot(x, y - 0.5) <= 9.4:
                k.dat((x, y, z1), "tuong")
    k.cong_vom((0, 1, z1), "north", 7, 6, 1)
    for x in range(1, 6):
        for z in range(3, 9):
            for y in range(5, 12):
                if math.hypot(x - 3, z - 6) < 2.8 and math.hypot(x, y - 0.5) > 7:
                    k.khi((x, y, z))
    k.dong_vun((4, 1, 6), 2.6, 2.4)
    k.lam_cu("east", 0.2, 0.2)
    # chiếc ngai khổng lồ dựng trên nóc đầu hầm, lưng gãy chéo một bên: từ xa đã biết vua ngồi phía nào
    ngai_cao = {}
    for x in range(-9, 10):
        for z in range(z0, z0 + 15):
            if z < z0 + 3:  # lưng ngai
                h = 34 - abs(x) // 2 if x <= -1 else round(31 - (x + 1) * 1.7 - k.hat(x, 92) * 3)
                h += 3 if x in (-9, -5) else 0
            elif abs(x) >= 7:  # tay vịn, đầu tay vịn nhô cao
                h = 21 if z >= z0 + 12 else 18
            else:
                h = 14 if z < z0 + 13 else 0
            if h:
                ngai_cao[x, z] = h
    for (x, z), h in ngai_cao.items():
        y = h
        while y > 0 and not (y < 11 and k.co((x, y, z))):
            vien = x in (-9, 9) and z in (z0, z0 + 2) or abs(x) == 7 and z == z0 + 14
            k.dat((x, y, z), "nhan" if y == h else "cot" if vien or y % 8 == 6 and z != z0 + 1 else "tuong")
            y -= 1
    for x in (-6, -3):  # hai mắt đá sáng trên lưng ngai và viền sáng trước mặt ghế
        k.hop((x, 24, z0 + 2), (x, 26, z0 + 2), "sang")
    for x in range(-5, 6, 2):
        k.dat((x, 13, z0 + 12), "sang")
    k.dat((0, 12, z0), "sang")

    for z in sorted(suon):
        if z0 + 8 < z < z1:
            for s in (-1, 1):
                k.dat((4 * s, 8, z), "sang") if k.co((4 * s, 8, z)) else None
    for z in range(z0 + 9, z1 - 1, 8):
        k.den((0, 9, z), xich=3) if k.co((0, 9, z)) else None
    be_ngai(k, z0 + 1, 5, 7, 2)
    ngai(k, 3, z0 + 3, 4, gay=1)
    for s in (-1, 1):
        den_dung(k, 5 * s, 1, z0 + 8, 2)
        den_dung(k, 4 * s, 1, z1 - 2)
        for z in (-5, 7):
            k.hop((4 * s, 1, z), (5 * s, 2 if s < 0 else 1, z), "trang_tri")
    for s in (-1, 1):
        k.dat((15 * s, 1, tam[-1] - 2), "trang_tri")
        k.dat((15 * s, 1, tam[-1] - 1), "trang_tri")
    k.ruong((-15, 1, tam[0]), 3, "east")
    k.ruong((15, 1, tam[1]), 2, "west")
    for z in (-7, 1, 10):
        k.moc("be", (0, 1, z))
    k.moc("cua", (0, 1, z1))


# ---------------------------------------------------------------- 4. cửa tháp, sân cột, đài bậc
def cua_thap(ts, k):
    z1 = ts["dai"] // 2 - 1
    z0 = z1 - ts["dai"] + 1
    bac = k.chon("bac", (0, 0, 0))
    nen_lat(k, -17, 17, z0, z1, tham=3)
    k.khoet((-16, 1, -8), (16, 8, z1 - 7))
    k.khoet((-3, 1, z1 - 7), (3, 8, z1))
    # hai tháp cửa thon dần
    for s in (-1, 1):
        for y in range(1, 22):
            lui = y // 6
            for x in range(4 + lui // 2, 18 - lui):
                for z in range(z1 - 6 + lui // 2, z1 + 1 - lui // 2):
                    k.dat((x * s, y, z), "cot" if y % 6 == 0 else "tuong")
        for x in range(5, 17, 2):
            k.dat((x * s, 22, z1 - 4), "rao")
        for y in (9, 10, 11, 12):
            k.khoet((10 * s, y, z1 - 1), (10 * s, y, z1))
        k.dat((10 * s, 9, z1 - 2), "sang")
    k.hop((-4, 9, z1 - 4), (4, 11, z1 - 2), "tuong")
    k.dat((0, 10, z1 - 2), "sang")
    # phòng trong tháp tây, cửa mở ra sân
    k.khoet((-13, 1, z1 - 4), (-7, 3, z1 - 2))
    k.khoet((-9, 1, z1 - 6), (-8, 3, z1 - 5))
    k.den((-10, 4, z1 - 3), xich=1)
    # tường sân, sập một khúc phía đông
    for s in (-1, 1):
        k.hop((17 * s, 1, -8), (17 * s, 5, z1 - 7), "tuong")
        for z in range(-7, z1 - 6, 3):
            k.dat((17 * s, 6, z), "rao")
    k.khoet((17, 1, 1), (17, 6, 5))
    k.dong_vun((15, 1, 7), 2.6, 2)
    # hàng cột và dầm đá
    cot_z = [-4 + 7 * i for i in range(ts["gian"])]
    for s in (-1, 1):
        for x in (9, 13):
            for i, z in enumerate(cot_z):
                h = 3 if (s, x, i) == (1, 9, 1) else 8
                k.hop((x * s, 1, z), (x * s, h, z), "cot")
                if h == 8:
                    k.hop((x * s - 1, 9, z), (x * s + 1, 9, z), "nhan")
            k.hop((13 * s, 10, cot_z[0]), (13 * s, 10, cot_z[-1]), "mai")
    # đài bậc bốn tầng phía bắc
    for i in range(4):
        w, zt, y = 15 - 3 * i, -8 - 2 * i, 1 + 3 * i
        k.hop((-w, y, z0), (w, y + 2, zt), "tuong")
        k.hop((-w, y + 2, zt), (w, y + 2, zt), "nhan")
    k.thang((-1, 1, -3), "north", 12, rong=3)
    k.lam_cu("east", 0.2, 0.0)
    # buồng kín dưới đài, lối vào từ sườn tây
    k.khoet((-15, 1, z0 + 4), (-7, 3, z0 + 5))
    k.hop((-17, 0, z0 + 4), (-16, 0, -8), "san")
    k.khoet((-17, 1, z0 + 4), (-16, 3, -9))
    k.khoet((-16, 1, -9), (-16, 3, -8))
    k.khoet((-7, 1, z0 + 2), (5, 4, z0 + 7))
    for x in (-4, 2):
        k.dat((x, 5, z0 + 4), "sang")
    k.dat((-11, 4, z0 + 4), "sang")
    for x in (-3, 0, 3):
        k.dat((x, 1, z0 + 2), "trang_tri")

    ngai(k, 13, z0 + 3, 6, gay=-1)
    for s in (-1, 1):
        den_dung(k, 5 * s, 13, -15, 1)
        den_dung(k, 3 * s, 1, z1 - 8, 2)
        den_dung(k, 3 * s, 1, -5, 1)
    k.ruong((4, 1, z0 + 5), 3, "west")
    k.ruong((-12, 1, z1 - 3), 2, "east")
    for p in ((-6, 9), (6, 9), (-6, 0), (6, 0), (0, 5)):
        k.moc("be", (p[0], 1, p[1]))
    k.moc("cua", (0, 1, z1))


# ---------------------------------------------------------------- 5. đường mộ và tháp ngai đơn độc
def duong_mo(ts, k):
    z1 = ts["dai"] // 2
    z0 = z1 - ts["dai"] + 1
    tz = z0 + 7
    nen_lat(k, -6, 6, tz + 6, z1, tham=1)
    k.khoet((-6, 1, tz + 7), (6, 5, z1))
    for s in (-1, 1):
        for z in range(tz + 7, z1 + 1):
            k.dat((6 * s, 1, z), "tuong")
            if (z - z1) % 6 == 0:
                k.hop((6 * s, 1, z), (6 * s, 4, z), "cot")
                k.den((6 * s, 5, z))
            elif k.hat(z, s, 13) < 0.6:
                k.dat((6 * s, 2, z), "rao")
        # bia mộ thành hàng, cao thấp khác nhau, đủ che người
        for i in range(ts["gian"]):
            z = z1 - 3 - 4 * i
            if abs(z - 4) <= 4:
                continue
            k.dat((4 * s, 1, z), "tuong")
            k.dat((4 * s, 2, z), "rao" if k.hat(i, s, 14) < 0.5 else "nhan")
    k.khoet((6, 1, 11), (6, 3, 14))  # tường đông đổ: lối tắt
    k.dia((0, 0, 4), 4.6, "cot")
    k.dia((0, 0, 4), 3.2, "san")
    # cổng vòm đầu đường
    for s in (-1, 1):
        k.hop((4 * s, 1, z1), (3 * s, 7, z1), "cot")
    k.hop((-4, 8, z1), (4, 8, z1), "mai")
    k.hop((-2, 9, z1), (2, 9, z1), "mai")
    k.den((0, 8, z1), xich=1)
    # nhà mộ bên tây
    for c in range(ts["canh"]):
        zc = 2 - 12 * c
        k.phong((-14, 0, zc - 4), (-6, 5, zc + 4))
        k.mai_doc((-14, 0, zc - 4), (-6, 0, zc + 4), 6, truc="x")
        k.khoet((-6, 1, zc - 1), (-6, 3, zc + 1))
        k.dat((-10, 5, zc), "sang")
    # tháp ngai
    k.tru((0, 1, tz), 7.0, 26, "tuong", day=1.6)
    k.dia((0, 0, tz), 7.0, "san")
    for y in (9, 17, 25):
        k.tru((0, y, tz), 7.6, 1, "cot", day=1.6, ruot=False)
    for y in (11, 19):
        for dx, dz in ((1, 0), (-1, 0), (0, 1)):
            k.khoet((dx * 6, y, tz + dz * 6), (dx * 7, y + 3, tz + dz * 7))
    for i in range(12):
        g = math.radians(30 * i)
        x, z = round(6.2 * math.cos(g)), tz + round(6.2 * math.sin(g))
        k.hop((x, 26, z), (x, 26 + (3, 1, 2)[i % 3] * 2, z), "tuong")
    k.cong_vom((0, 1, tz + 7), "north", 3, 5, 3)
    for y in (13, 21):
        k.dia((0, y, tz), 1.2, "sang")
        for x in range(-6, 7):
            k.dat((x, y, tz), "cot")
        k.dat((0, y, tz), "sang")
    k.lam_cu(("west", "north"), 0.3, 0.45)

    be_ngai(k, tz - 4, 2, 4, 2)
    ngai(k, 3, tz - 3, 6, gay=1)
    for s in (-1, 1):
        den_dung(k, 4 * s, 1, tz, 2)
        den_dung(k, 2 * s, 1, tz + 9, 1)
    k.ruong((0, 1, tz - 5), 4, "east")
    k.khoet((-3, 1, tz - 5), (-1, 2, tz - 5))
    k.khoet((1, 1, tz - 5), (3, 2, tz - 5))
    k.ruong((-13, 1, 2), 2, "east")
    for z in (0, 1, 3, 4):
        k.dat((-13 + (z > 2), 1, z + 1 if z > 2 else z - 1), "trang_tri")
    k.moc("be", (0, 1, 4))
    k.moc("cua", (0, 1, z1))


# ---------------------------------------------------------------- 6. nhà dài mái dốc, hai cánh ngang
def nha_dai(ts, k):
    z1 = ts["dai"] // 2
    z0 = -z1
    bac = "spruce_stairs"
    nen_lat(k, -7, 7, z0, z1, tham=2)
    nen_lat(k, -18, 18, -6, 4)
    for x in (-18, 18):
        k.hop((x, 1, -6), (x, 5, 4), "tuong")
    for z in (-6, 4):
        k.hop((-18, 1, z), (18, 5, z), "tuong")
        for x in (-18, -13, 13, 18):
            k.hop((x, 1, z), (x, 6, z), "cot")
    k.mai_doc((-19, 0, -7), (19, 0, 5), 6, truc="x", bac=bac)
    for x in (-7, 7):
        k.hop((x, 1, z0), (x, 7, z1), "tuong")
    buoc = (z1 - z0) / ts["gian"]
    cot_z = [round(z0 + i * buoc) for i in range(ts["gian"] + 1)]
    for z in cot_z:
        for x in (-7, 7):
            if not -6 < z < 4:
                k.hop((x, 1, z), (x, 7, z), "cot")
                k.hop((x + (1 if x > 0 else -1), 0, z), (x + (1 if x > 0 else -1), 3, z), "cot")
    for z in (z0, z1):
        k.hop((-7, 1, z), (7, 7, z), "tuong")
    k.mai_doc((-8, 0, z0), (8, 0, z1), 8, truc="z", bac=bac)
    k.khoet((-6, 1, z0 + 1), (6, 7, z1 - 1))
    k.khoet((-17, 1, -5), (17, 5, 3))
    for z in cot_z[1:-1]:
        for x in (-7, 7):
            if -6 <= z <= 4:
                continue
            k.khoet((x, 3, z + 2), (x, 4, z + 2))
    for z in cot_z[1:-1]:
        k.hop((-7, 8, z), (7, 8, z), "cot")
        k.den((-3, 8, z), xich=2)
        k.den((3, 8, z), xich=2)
    # ống khói đá
    k.hop((-10, 1, -14), (-8, 19, -12), "tuong")
    k.hop((-10, 20, -14), (-8, 20, -12), "nhan")
    k.khoet((-9, 14, -13), (-9, 20, -13))
    k.cong_vom((0, 1, z1), "north", 5, 6, 1)
    for x in (-2, -1, 0, 1, 2):
        k.dat((x, 10 if abs(x) < 2 else 9, z1), "song")
    for s in (-1, 1):
        k.khoet((18 * s, 1, -2), (18 * s, 3, 0))
        k.den((13 * s, 6, -1), xich=1) if k.co((13 * s, 6, -1)) else None
    k.khoet((6, 1, z0), (6, 2, z0))  # cửa hậu nhỏ: lối tắt vào sau ngai
    k.lam_cu("north", 0.12, 0.1)

    be_ngai(k, z0 + 2, 4, 6, 2)
    ngai(k, 3, z0 + 4, 7, gay=-1)
    # bàn tiệc dài bị lật, bếp lửa giữa nhà đã nguội
    for x in (-4, 4):
        for z in (7, 8, 9, 12, 13, 14):
            if not (x > 0 and z in (12, 13)):
                k.dat((x, 1, z), "spruce_slab[type=top]")
        k.dat((x + 1, 1, 9), "trang_tri")
    k.hop((4, 1, 11), (4, 2, 11), "spruce_planks")
    for z in (-9, -8):
        for x in (-4, 4):
            k.hop((x, 1, z), (x, 2, z), "trang_tri")
    for x, z in ((-16, -4), (-16, -3), (-15, -4), (16, 2), (15, 2)):
        k.dat((x, 1, z), "trang_tri")
    k.ruong((0, 1, z0 + 1), 3, "west")
    k.khoet((1, 1, z0 + 1), (5, 2, z0 + 1))
    k.ruong((-17, 1, 2), 2, "east")
    k.ruong((17, 1, -4), 2, "west")
    for z in (-3, 10, -10):
        k.moc("be", (0, 1, z))
    k.moc("cua", (0, 1, z1))


# ---------------------------------------------------------------- 7. sảnh quạt cao dần
def quat(ts, k):
    z1 = ts["dai"] // 2
    z0 = -z1

    def rong(z):
        return round(5 + (z1 - z) * 13 / (z1 - z0))

    def cao(z):
        return 2 + 4 * min(ts["gian"] - 1, (z1 - z) * ts["gian"] // (z1 - z0))

    for z in range(z0, z1 + 1):
        w, h = rong(z), cao(z)
        for x in range(-w - 2, w + 3):
            k.dat((x, 0, z), "nhan" if abs(x) == 2 else "san")
            if abs(x) <= w:
                k.khoet((x, 1, z), (x, 8, z))
            else:
                k.hop((x, 1, z), (x, h, z), "cot" if cao(z) != cao(z + 1) else "tuong")
    # cuối mỗi đoạn tường: trụ ngoài vươn cao hơn đoạn tường, đỉnh đèn
    for z in range(z0 + 1, z1 + 1):
        if cao(z) != cao(z - 1) or z == z1:
            w, h = rong(z), cao(z)
            for s in (-1, 1):
                k.hop((s * (w + 2), 1, z), (s * (w + 3), h + 2, z), "cot")
                k.dat((s * (w + 2), h + 3, z), "sang")
                k.hop((s * w, 1, z), (s * w, 2, z), "cot")  # gờ trong: chỗ nấp
    # vách sau, hai tháp nhọn và hai khám kín
    for x in range(-18, 19):
        k.hop((x, 1, z0), (x, 18 - (abs(x) % 4 == 2) * 2, z0 + 3), "tuong")
    for s in (-1, 1):
        for x in range(10, 15):
            for z in range(z0, z0 + 5):
                k.hop((x * s, 1, z), (x * s, 24, z), "cot" if x in (10, 14) else "tuong")
        k.hop((11 * s, 25, z0 + 1), (13 * s, 28, z0 + 3), "mai")
        k.hop((12 * s, 29, z0 + 2), (12 * s, 33 if s < 0 else 30, z0 + 2), "cot")
        k.dat((12 * s, 22, z0 + 4), "sang")
        k.khoet((4 * s + (s < 0) * -4, 1, z0 + 1), (4 * s + (s > 0) * 4, 4, z0 + 2))
        k.khoet((6 * s, 1, z0 + 3), (7 * s, 3, z0 + 3))
        k.dat((6 * s, 5, z0 + 2), "sang")
    for x in range(-3, 4):
        k.hop((x, 19, z0), (x, 22 - abs(x), z0 + 1), "nhan" if x == 0 else "mai")
    for y in (9, 16):  # hai đai ngang cho vách sau đỡ đơn điệu
        k.hop((-9, y, z0 + 3), (9, y, z0 + 3), "cot")
    # tường tây thủng một quãng
    for z in range(3, 7):
        k.khoet((-rong(z) - 3, 1, z), (-rong(z) - 1, 20, z))
    k.dong_vun((-11, 1, 8), 2.4, 2)
    k.lam_cu("west", 0.25, 0.0)

    be_ngai(k, z0 + 4, 7, 7, 4)
    ngai(k, 5, z0 + 6, 9, gay=1)
    for s in (-1, 1):
        den_dung(k, 8 * s, 1, z0 + 6, 3)
        den_dung(k, 4 * s, 1, 14, 1)
        for z in (-3, 9):  # trụ đá đứng lẻ: núp khỏi đòn thẳng
            k.hop((7 * s, 1, z), (7 * s, 4, z), "cot")
            k.dat((7 * s, 5, z), "sang")
    k.ruong((-8, 1, z0 + 1), 3, "east")
    k.ruong((8, 1, z0 + 1), 2, "west")
    for x in (-4, 4):
        k.moc("be", (x, 1, -5))
        k.moc("be", (x, 1, 7))
    k.moc("cua", (0, 1, z1))


DANG = {f.__name__: f for f in (thanh_duong, dai_troi, ham_vom, cua_thap, duong_mo, nha_dai, quat)}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](ts, k)
    k.don_vun()
    return k
