"""o13 Đền Bậc: khối đặc dựng theo từng bậc, bên trong là các phòng chồng tầng, lối lên mặt đền là thang ngoài.

Mỗi biến thể là một sơ đồ riêng (khoá "dang"), đo được bằng bản đồ độ cao:
  cut       kim tự tháp vuông đỉnh cụt, sân thượng rộng
  bon_thap  bốn tháp bậc nhọn ôm một đài thấp ở giữa
  dai       dãy đền dài lệch đầu, hai cột bậc trên sống
  goc_sup   đền vuông sập mất một góc, hở ra các tầng phòng
  banh_rang đền tròn đỉnh nhọn, chân xoè răng
  doi_dinh  hai đền cao thấp nối bằng cầu chéo
  san_kin   thành bậc bao quanh sân, tháp chuông ở cạnh bắc
Tham số: so_bac (3 tới 8), cao_bac (chiều cao một bậc), dinh ("cut" hoặc "nhon"), ban_kinh, hang (hạng rương tốt nhất)."""
import math

from nen import HUONG, NGANG, Khuon

BIEN_THE = [
    {"dang": "cut", "so_bac": 5, "cao_bac": 3, "dinh": "cut", "ban_kinh": 22, "hang": 3},
    {"dang": "bon_thap", "so_bac": 6, "cao_bac": 3, "dinh": "nhon", "ban_kinh": 22, "hang": 4},
    {"dang": "dai", "so_bac": 5, "cao_bac": 2, "dinh": "cut", "ban_kinh": 23, "hang": 2},
    {"dang": "goc_sup", "so_bac": 4, "cao_bac": 3, "dinh": "cut", "ban_kinh": 21, "hang": 2},
    {"dang": "banh_rang", "so_bac": 8, "cao_bac": 3, "dinh": "nhon", "ban_kinh": 17, "hang": 4},
    {"dang": "doi_dinh", "so_bac": 6, "cao_bac": 3, "dinh": "nhon", "ban_kinh": 12, "hang": 2},
    {"dang": "san_kin", "so_bac": 3, "cao_bac": 3, "dinh": "cut", "ban_kinh": 22, "hang": 3},
]


def vuong(x, z, cx=0, cz=0):
    return max(abs(x - cx), abs(z - cz))


def bac(d, ban_kinh, rong, so_bac, cao):
    """Mặt trên của đền bậc tại khoảng cách d từ trục; 0 là ngoài chân đền."""
    if d > ban_kinh:
        return 0
    return min(so_bac, int((ban_kinh - d) // rong) + 1) * cao


def khoi_dac(k, H, cao, dinh_cao):
    """Đổ khối theo bản đồ độ cao H {(x, z): y}, mạch ngang ở mỗi mép bậc; phía trên ghi không khí thật."""
    tran = max(H.values()) + 3
    for (x, z), h in H.items():
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            if y == h:
                k.dat((x, y, z), "mai" if h >= dinh_cao else "san")
            else:
                k.dat((x, y, z), "cot" if y % cao == 0 else "tuong")
        k.khoet((x, h + 1, z), (x, tran, z))


def lam_cu(k, huong, vung):
    k.lam_cu(huong, 0.3, 0.55 if vung in ("rung_dam", "bien_sau") else 0.2)


def phong(k, x0, x1, z0, z1, y=1, tran=True):
    """Phòng cao 3 ô: sàn ở y - 1, ruột là không khí thật, trần ở y + 3 (vá chỗ đã mòn)."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            k.dat((x, y - 1, z), "san")
            k.khoet((x, y, z), (x, y + 2, z))
            if tran and not k.dac((x, y + 3, z)):
                k.dat((x, y + 3, z), "mai")


def khung_cua(k, x, z, doc):
    """Khung cửa rộng 3: hai trụ và một thanh đà sáng màu để nhìn từ xa ra lối vào. doc: lối đi chạy theo trục z."""
    dx, dz = (1, 0) if doc else (0, 1)
    for s in (-2, 2):
        k.hop((x + dx * s, 1, z + dz * s), (x + dx * s, 3, z + dz * s), "cot")
    for s in range(-2, 3):
        k.dat((x + dx * s, 4, z + dz * s), "nhan")


def thang_ngoai(k, x, z, huong, so_bac, rong=3):
    """Thang đá từ mặt đất lên độ cao so_bac, xẻ vào sườn bậc; bậc đầu ở (x, z), đi lên theo huong."""
    dx, _, dz = HUONG[huong]
    for i in range(so_bac):
        for v in range(rong):
            px, pz = x + dx * i - dz * v, z + dz * i + dx * v
            for y in range(1, i + 1):
                k.dat((px, y, pz), "tuong")
            k.dat((px, i + 1, pz), f"{k.chon('bac', (px, i, pz))}[facing={huong},half=bottom]")
            k.khoet((px, i + 2, pz), (px, i + 5, pz))


def den_treo(k, x, tran, z):
    k.dat((x, tran, z), "mai")
    k.den((x, tran, z), xich=1)


def den_dung(k, x, y, z):
    """Đèn trên trụ tường thấp; khối dưới chân được vá nếu đã mòn."""
    if not k.dac((x, y - 1, z)):
        k.dat((x, y - 1, z), "tuong")
    k.dat((x, y, z), "rao")
    k.den((x, y + 1, z))


def be(k, x, y, z):
    """Bệ lửa: khối nhấn nằm chìm ở mặt sàn y - 1, điểm việc ở ô trống ngay trên."""
    k.dat((x, y - 1, z), "nhan")
    k.moc("be", (x, y, z))


def vuong_cut(k, ts, vung):
    R, n, cao = ts["ban_kinh"], ts["so_bac"], ts["cao_bac"]
    dinh = n * cao
    H = {(x, z): bac(vuong(x, z), R, 3, n, cao) for x in range(-R, R + 1) for z in range(-R, R + 1)}
    for x in range(-1, 2):
        H[x, R + 1] = 0
    goc = {(-19, -19): 30, (19, -19): 27, (-19, 19): 20, (19, 19): 23}  # bốn tháp tuyết trấn bốn góc, cao thấp khác nhau
    for (cx, cz), cao_thap in goc.items():
        for x in range(cx - 3, cx + 4):
            for z in range(cz - 3, cz + 4):
                H[x, z] = cao_thap
    for x in range(-13, 14):  # vương miện băng sau lưng sân thượng: tường nhọn dần về giữa
        nhon = 34 - abs(x) * 1.15 - (4 if x % 4 == 2 else 0)
        for z in range(-14, -10):
            H[x, z] = max(H[x, z], round(nhon - (3 if z in (-14, -11) else 0)))
    khoi_dac(k, H, cao, 99)
    for x in range(-13, 14):
        for z in range(-14, -10):
            for y in range(dinh + 1, H[x, z] + 1):
                k.dat((x, y, z), "blue_ice" if y > H[x, z] - 2 else "packed_ice" if y > H[x, z] - 7 else "tuong")
    lam_cu(k, "north", vung)
    for (cx, cz), cao_thap in goc.items():
        for h in NGANG:  # hai khe sáng mỗi mặt tháp
            dx, _, dz = HUONG[h]
            for y in (cao_thap - 4, cao_thap - 11):
                if y > H.get((cx + dx * 4, cz + dz * 4), 0) + 1:
                    k.hop((cx + dx * 3, y, cz + dz * 3), (cx + dx * 3, y + 1, cz + dz * 3), "sang")
        for i, n_mai in enumerate((4, 4, 3, 2, 1, 0, 0)):  # mái gỗ chìa ra một khối, chóp nhọn
            k.hop((cx - n_mai, cao_thap + 1 + i, cz - n_mai), (cx + n_mai, cao_thap + 1 + i, cz + n_mai), "mai" if i else "cot")
    # tầng dưới: điện thờ có bốn cột, lối tắt chui từ sườn đông
    phong(k, -5, 5, -5, 5)
    phong(k, 6, R, -1, 1)
    khung_cua(k, R, 0, False)
    for x, z in ((2, -2), (2, 2), (-2, -2), (-2, 2)):
        k.hop((x, 1, z), (x, 3, z), "cot")
    # tầng trên: kho kín, lên bằng thang trong
    phong(k, -4, 4, -4, 4, y=5)
    k.thang((-4, 1, 3), "north", 4, rong=2)
    den_treo(k, 0, 4, 0)
    den_treo(k, 1, 8, 1)
    den_treo(k, 14, 4, 0)
    k.ruong((5, 1, -5), ts["hang"] - 2, "west")
    k.ruong((4, 5, -4), ts["hang"], "south")
    # thang lớn mặt nam và sân thượng
    thang_ngoai(k, -1, R, "north", dinh)
    khung_cua(k, 0, R + 1, True)
    for x, z in ((-5, -5), (5, -5), (-5, 5), (5, 5)):
        be(k, x, dinh + 1, z)
    for x, z in ((-7, -7), (7, -7), (-7, 7), (7, 7)):
        den_dung(k, x, dinh + 1, z)
    for x, z, dx, dz in ((-3, -6, 1, 0), (3, -6, -1, 0), (-6, 0, 0, 1), (6, 0, 0, 1)):  # tường đổ để núp
        k.hop((x, dinh + 1, z), (x + dx, dinh + 1, z + dz), "tuong")
        k.dat((x, dinh + 2, z), "trang_tri")
    for t in range(4, n):  # đèn góc bậc trên; ba bậc dưới đã có tháp soi
        r = R - 3 * (t - 1)
        for sx in (-1, 1):
            for sz in (-1, 1):
                den_dung(k, sx * r, t * cao + 1, sz * r)
    k.ruong((0, dinh + 1, -7), ts["hang"] - 1, "south")
    k.moc("cua", (0, 1, R + 1))
    k.moc("cua", (R, 1, 0))


def bon_thap(k, ts, vung):
    R, cao = ts["ban_kinh"], ts["cao_bac"]
    thap = {(-16, -16): ts["so_bac"] + 2, (16, -16): ts["so_bac"], (-16, 16): ts["so_bac"] - 1, (16, 16): 3}
    H = {}
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            d = vuong(x, z)
            h = 2 if d <= 5 else 1 if d <= 9 else 0
            for (cx, cz), n in thap.items():
                e = vuong(x, z, cx, cz)
                if e <= 6:
                    h = min(n, 7 - e) * cao
            H[x, z] = h
    khoi_dac(k, H, cao, 18)
    lam_cu(k, "east", vung)
    for (cx, cz), n in thap.items():
        s = 1 if cx < 0 else -1  # cửa quay vào giữa
        phong(k, cx - 2, cx + 2, cz - 2, cz + 2)
        for t in range(3, 7):
            phong(k, cx + s * t, cx + s * t, cz - 1, cz + 1, tran=False)
        khung_cua(k, cx + s * 6, cz, False)
        den_treo(k, cx, 4, cz)
    k.ruong((-18, 1, -18), ts["hang"], "south")
    k.ruong((18, 1, -18), ts["hang"] - 1, "south")
    # tầng hai trong tháp cao nhất
    phong(k, -18, -14, -18, -14, y=5)
    k.thang((-18, 1, -14), "north", 4)
    k.ruong((-14, 5, -18), 2, "west")
    den_treo(k, -16, 8, -16)
    # tháp cụt: trên nóc còn một rương
    thang_ngoai(k, 17, 4, "south", 9)
    k.ruong((18, 10, 18), 1, "north")
    for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        be(k, x, 3, z)
    den_dung(k, 0, 3, 0)
    for x, z, dx, dz in ((-12, -1, 0, 1), (12, -1, 0, 1), (-1, -12, 1, 0), (-1, 12, 1, 0)):
        k.hop((x, 1, z), (x + dx * 2, 2, z + dz * 2), "tuong")
    for (cx, cz), n in thap.items():
        if n > 3:
            den_dung(k, cx, H[cx, cz] + 1, cz)
    k.moc("cua", (0, 1, R))


def dai(k, ts, vung):
    R, n, cao = ts["ban_kinh"], ts["so_bac"], ts["cao_bac"]
    H = {}
    for x in range(-R, R + 1):
        for z in range(-11, 12):
            h = max(0, min(n, (x + R + 1) // 2, (R + 1 - x) // 5, (11 - abs(z)) // 2)) * cao
            for cx, them in ((-13, 10), (3, 6)):  # hai cột bậc trên sống
                e = vuong(x, z, cx)
                if e <= 4:
                    h = max(h, h + min(them, (5 - e) * cao))
            H[x, z] = h
    khoi_dac(k, H, cao, 16)
    lam_cu(k, "south", vung)
    phong(k, -17, -5, -4, 4)
    phong(k, -13, -11, 5, 11, tran=False)
    khung_cua(k, -12, 8, True)
    phong(k, -16, -14, -7, -5)  # ngách núp phía bắc
    phong(k, -14, -10, -1, 1, y=5)
    k.thang((-6, 1, 0), "west", 4)
    for x in (-15, -9):
        for z in (-2, 2):
            k.hop((x, 1, z), (x, 3, z), "cot")
    den_treo(k, -12, 4, 2)
    den_treo(k, -7, 4, -2)
    den_treo(k, -12, 8, 0)
    k.ruong((-17, 1, -4), ts["hang"] - 1, "east")
    k.ruong((-14, 5, 0), ts["hang"], "east")
    thang_ngoai(k, -3, 10, "north", n * cao)
    be(k, -9, 1, 0)
    be(k, -3, n * cao + 1, -1)
    for x in (-19, -7, 9, 15):
        den_dung(k, x, H[x, 0] + 1, 0)
    for x in (10, 16):  # mảng tường đổ dọc sân nam
        k.hop((x, 1, 10), (x + 2, 2, 10), "tuong")
    k.ruong((8, H[8, 3] + 1, 3), 1, "south")
    k.moc("cua", (-12, 1, 11))
    k.moc("cua", (0, 1, 11))


def goc_sup(k, ts, vung):
    R, n, cao = ts["ban_kinh"], ts["so_bac"], ts["cao_bac"]
    dinh = n * cao
    H = {(x, z): 0 if x >= 0 and z >= 0 else bac(vuong(x, z), R, 4, n, cao) for x in range(-R - 1, R + 2) for z in range(-R - 1, R + 2)}
    for x in range(-17, -6):  # ngọn tháp cổ ở góc còn nguyên, đỉnh gãy chéo về phía góc đã sập
        for z in range(-17, -6):
            tru_goc = x in (-17, -7) and z in (-17, -7)
            H[x, z] = max(dinh + 2, round(33 - (x + 17) * 0.75 - (z + 17) * 0.75 - k.hat(x // 2, z // 2, 91) * 4 + (3 if tru_goc else 0)))
    khoi_dac(k, H, cao, 99)
    for y in (dinh + 5, dinh + 11):  # khe sáng xanh trên thân tháp, bốn mặt
        for t in (-14, -12, -10):
            for p in ((t, y, -17), (t, y, -7), (-17, y, t), (-7, y, t)):
                if k.co((p[0], y + 2, p[2])):
                    k.dat(p, "sang")
                    k.dat((p[0], y + 1, p[2]), "sang")
    lam_cu(k, ("east", "south"), vung)
    # hai tầng phòng hở ra phía góc sập
    phong(k, -9, -1, 1, 8)
    phong(k, -7, -1, 1, 7, y=5)
    for z in (1, 4, 8):
        k.hop((-1, 1, z), (-1, 3, z), "cot")
    for z in range(1, 8):
        k.dat((0, 4, z), "san")
        k.khoet((0, 5, z), (0, 7, z))
    k.thang((4, 1, 4), "west", 4, rong=2)
    for z in (1, 7):
        k.hop((0, 1, z), (0, 3, z), "cot")
    den_treo(k, -5, 4, 4)
    den_treo(k, -4, 8, 4)
    k.ruong((-9, 1, 8), ts["hang"] - 1, "east")
    k.ruong((-7, 5, 1), ts["hang"], "east")
    # thang bắc lên sân thượng, lối tắt không phải qua đống đổ
    thang_ngoai(k, -2, -R, "south", dinh)
    khung_cua(k, -3, -R - 1, True)
    k.ruong((-6, dinh + 1, -6), 1, "south")
    for x, z in ((8, -8), (-8, 8), (-8, -2)):
        den_dung(k, x, dinh + 1, z)
    for x, z, r, c in ((12, 3, 3.5, 3), (3, 13, 3.5, 3), (19, 19, 2.5, 2), (11, 11, 2.5, 2)):
        k.dong_vun((x, 1, z), r, c, "trang_tri" if x == z else "tuong")
    for x, z in ((6, 7), (17, 7), (17, 16), (7, 17)):
        be(k, x, 1, z)
    for x, z in ((21, 1), (1, 21), (21, 21)):
        den_dung(k, x, 1, z)
    k.don_vun()
    k.moc("cua", (10, 1, R + 1))
    k.moc("cua", (-3, 1, -R - 1))


def banh_rang(k, ts, vung):
    R, n, cao = ts["ban_kinh"], ts["so_bac"], ts["cao_bac"]
    H = {}
    for x in range(-R - 4, R + 5):
        for z in range(-R - 4, R + 5):
            d = math.hypot(x, z)
            # trục giữa vót nhọn, một rãnh sâu, rồi vành bánh răng dày: nhìn từ xa ra đúng cái bánh răng nằm ngửa
            h = n * cao + 4 if d <= 1.5 else n * cao if d <= 3.3 else n * cao - 6 if d <= 5.4 else n * cao - 12 if d <= 7.6 else 6 if d <= 11.4 else 12 if d <= R + 0.3 else 0
            if not h:
                for i in range(8):  # tám răng đá quanh vành, cao hơn vành một nấc
                    g = math.pi * i / 4
                    u, v = x * math.cos(g) + z * math.sin(g), z * math.cos(g) - x * math.sin(g)
                    if 0 < u <= R + 4.2 and abs(v) <= 2.6:
                        h = 15
            if h or d <= R + 4.3:
                H[x, z] = h
    khoi_dac(k, H, cao, 12)
    lam_cu(k, "west", vung)
    for i in range(4):  # bốn nan nối trục với vành
        g = math.pi * i / 2 + math.pi / 4
        for t in range(28, 48):
            x, z = round(math.cos(g) * t / 4), round(math.sin(g) * t / 4)
            for a, b in ((0, 0), (1, 0), (0, 1)):
                k.hop((x + a, 6, z + b), (x + a, 11, z + b), "nhan" if t % 9 == 0 else "mai")
    for x in range(-6, 7):
        for z in range(-6, 7):
            if x * x + z * z <= 40:
                phong(k, x, x, z, z)
    phong(k, -1, 1, 6, R + 4, tran=False)
    khung_cua(k, 0, R + 3, True)
    phong(k, -R - 4, -7, 0, 0, tran=False)  # khe chui phía tây
    phong(k, -3, 3, -3, 3, y=5)
    k.thang((-5, 1, 3), "north", 4, rong=2)
    for x, z in ((3, 3), (3, -3), (0, -4)):
        k.hop((x, 1, z), (x, 3, z), "cot")
    den_treo(k, 0, 4, 3)
    den_treo(k, 2, 8, 0)
    k.ruong((0, 1, -6), ts["hang"] - 2, "south")
    k.ruong((3, 5, -3), ts["hang"], "west")
    k.ruong((5, 1, 0), ts["hang"] - 1, "west")
    be(k, 0, 5, 0)
    for i in range(8):
        g = math.pi * i / 4
        x, z = round(math.cos(g) * (R + 2.5)), round(math.sin(g) * (R + 2.5))
        den_dung(k, x, H[x, z] + 1, z)
    den_dung(k, 0, H[0, 0] + 1, 0)
    k.moc("cua", (0, 1, R + 3))


def doi_dinh(k, ts, vung):
    R, n, cao = ts["ban_kinh"], ts["so_bac"], ts["cao_bac"]
    a, b = (-11, 9), (12, -10)
    H = {}
    for x in range(-23, 24):
        for z in range(-21, 22):
            H[x, z] = max(bac(vuong(x, z, *a), R, 2, n, cao), bac(vuong(x, z, *b), R - 1, 3, 3, cao))  # đền thấp nhỏ hơn một khối
    khoi_dac(k, H, cao, n * cao)
    lam_cu(k, "north", vung)
    san = 3 * cao  # mặt cầu ngang đỉnh đền thấp
    # đền cao: điện dưới quay ra sân, điện trên chỉ vào được từ cầu
    phong(k, a[0] - 4, a[0] + 4, a[1] - 4, a[1] + 4)
    phong(k, a[0] + 5, a[0] + R, a[1] - 1, a[1] + 1, tran=False)
    khung_cua(k, a[0] + R - 1, a[1], False)
    phong(k, a[0] - 3, a[0] + 3, a[1] - 3, a[1] + 3, y=san + 1)
    dx, dz = a[0] - b[0], a[1] - b[1]
    dai_cau = dx * dx + dz * dz
    cau = []
    for x in range(-23, 24):
        for z in range(-21, 22):
            t = ((x - b[0]) * dx + (z - b[1]) * dz) / dai_cau
            if 0 <= t <= 1 and abs((x - b[0]) * dz - (z - b[1]) * dx) / math.sqrt(dai_cau) <= 1.6 and vuong(x, z, *a) > 3:
                k.dat((x, san, z), "san")
                k.khoet((x, san + 1, z), (x, san + 3, z))
                cau.append((round(t * 100), x, z))
    for moc in (38, 62):  # trụ đỡ cầu
        _, x, z = min(cau, key=lambda c: (abs(c[0] - moc), c[1]))
        k.hop((x, 1, z), (x, san - 1, z), "cot")
    den_treo(k, a[0], 4, a[1])
    den_treo(k, a[0], san + 4, a[1])
    k.ruong((a[0] - 4, 1, a[1] + 4), ts["hang"] - 1, "east")
    k.ruong((a[0] - 3, san + 1, a[1] + 3), ts["hang"], "east")
    # đền thấp: thang nam lên đỉnh, hầm kho mở cửa nam cạnh thang
    phong(k, b[0] - 3, b[0] + 6, b[1] - 3, b[1] + 3)
    phong(k, b[0] + 4, b[0] + 6, b[1] + 4, b[1] + R - 1, tran=False)
    khung_cua(k, b[0] + 5, b[1] + R - 2, True)
    den_treo(k, b[0], 4, b[1])
    k.ruong((b[0] + 3, 1, b[1] - 3), 1, "west")
    thang_ngoai(k, b[0] - 1, b[1] + 13, "north", san)
    be(k, b[0] + 3, san + 1, b[1] - 3)
    be(k, 12, 1, 12)
    be(k, a[0], 1, a[1])
    den_dung(k, a[0], n * cao + 1, a[1])
    for x, z in ((b[0] - 5, b[1] - 5), (b[0] + 5, b[1] - 5), (b[0] + 5, b[1] + 5)):
        den_dung(k, x, san + 1, z)
    for x, z in ((5, 6), (-6, -10), (14, 16)):
        k.hop((x, 1, z), (x + 2, 2, z), "tuong")
    for x, z in ((9, 20), (15, 20), (21, 12)):
        den_dung(k, x, 1, z)
    k.moc("cua", (12, 1, 20))


def san_kin(k, ts, vung):
    R, n, cao = ts["ban_kinh"], ts["so_bac"], ts["cao_bac"]
    tx, tz = 0, -14
    H = {}
    for x in range(-R, R + 1):
        for z in range(-R - 1, R + 2):
            d = vuong(x, z)
            h = 0 if d <= 11 or d > R else min(n, (R - d) * n // 11 + 1) * cao
            e = vuong(x, z, tx, tz)
            if e <= 9:
                h = 21 if e <= 1 else max(h, min(6, (9 - e) * 2 // 3 + 1) * cao)
            H[x, z] = h
    khoi_dac(k, H, cao, 18)
    lam_cu(k, "west", vung)
    phong(k, -2, 2, 12, R + 1, tran=False)
    khung_cua(k, 0, R, True)
    # tháp chuông: hai tầng phòng, cửa nhìn ra sân
    phong(k, -3, 3, -17, -11)
    phong(k, -1, 1, -10, -5)
    khung_cua(k, 0, -6, True)
    phong(k, -3, 3, -17, -11, y=5)
    k.thang((-3, 1, -12), "north", 4, rong=2)
    den_treo(k, 0, 4, -14)
    den_treo(k, 1, 8, -14)
    k.ruong((3, 1, -17), ts["hang"] - 1, "south")
    k.ruong((0, 5, -17), ts["hang"], "south")
    k.dat((0, 22, -14), "bell[attachment=floor,facing=south]")
    # lên mặt thành bằng thang đông, trên đó có rương canh
    thang_ngoai(k, 4, -1, "east", n * cao)
    k.ruong((13, n * cao + 1, 8), 1, "west")
    for x, z in ((-7, -3), (7, -4), (-7, 7), (7, 7)):
        be(k, x, 1, z)
    for x, z in ((-4, 4), (4, 4), (-8, 2), (9, 3)):  # trụ gãy để núp
        k.hop((x, 1, z), (x, 2, z), "cot")
        k.dat((x + 1, 1, z), "tuong")
    for x, z in ((-12, -1), (12, -12), (-12, 12), (12, 12), (-20, 20), (20, 20), (-20, -20), (20, -20)):
        den_dung(k, x, H[x, z] + 1, z)
    for x in (-3, 3):
        den_dung(k, x, 1, -4)
    k.moc("cua", (0, 1, R + 1))


DANG = {"cut": vuong_cut, "bon_thap": bon_thap, "dai": dai, "goc_sup": goc_sup, "banh_rang": banh_rang, "doi_dinh": doi_dinh, "san_kin": san_kin}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](k, ts, vung)
    k.don_vun()
    return k
