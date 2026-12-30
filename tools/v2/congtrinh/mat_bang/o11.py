"""o11 Vòm Hồn: mái vòm nứt quanh một lõi duy nhất.

Bảy biến thể khác nhau ở SƠ ĐỒ của vòm:
  nguyen  vòm liền, một vết nứt lớn xẻ từ chân lên đỉnh (lối tắt)      tach   vòm bửa đôi, hai nửa trượt lệch, lõi là khe giữa
  suon    chỉ còn bộ sườn và vành đỉnh, mảnh vỡ treo giữa trời          ong    vòm ống dài, mái sập từng khúc
  trung   vỏ trứng cao đỉnh vỡ xiên, sáu chân chống toả ra              chum   một vòm lớn, bốn vòm con bốn phía
  lat     vành vòm cụt, nắp vòm rơi nằm nghiêng bên cạnh

  ban_kinh  bán kính vòm chính (vòm ống: nửa bề ngang)     cao     chiều cao đỉnh
  so_cua    số cửa vòm, luôn mở hướng nam trước            manh_vo số mảng vỡ (đống gạch, mảnh treo, khúc sập)
  hang      hạng rương tốt nhất, trùng "hang_ruong" trong JSON
"""
import math

from nen import HUONG, NGUOC, Khuon, huong_gan

BIEN_THE = [
    {"dang": "nguyen", "ban_kinh": 18, "cao": 18, "so_cua": 4, "manh_vo": 6, "hang": 2},
    {"dang": "tach", "ban_kinh": 15, "cao": 17, "so_cua": 1, "manh_vo": 8, "hang": 3},
    {"dang": "suon", "ban_kinh": 20, "cao": 22, "so_cua": 4, "manh_vo": 9, "hang": 3},
    {"dang": "ong", "ban_kinh": 10, "cao": 13, "so_cua": 4, "manh_vo": 3, "hang": 2},
    {"dang": "trung", "ban_kinh": 10, "cao": 29, "so_cua": 2, "manh_vo": 5, "hang": 4},
    {"dang": "chum", "ban_kinh": 11, "cao": 14, "so_cua": 3, "manh_vo": 4, "hang": 2},
    {"dang": "lat", "ban_kinh": 15, "cao": 16, "so_cua": 2, "manh_vo": 7, "hang": 4},
]
CUA = ("south", "north", "east", "west")


def lech(a, b):
    """Góc lệch nhỏ nhất giữa hai hướng, độ."""
    return abs((a - b + 180) % 360 - 180)


def trong_vom(x, y, z, a, h):
    """Điểm nằm trong nửa elipxoit bán trục ngang a, đứng h."""
    return (x * x + z * z) / (a * a) + (y * y) / (h * h) <= 1


def trong_nut(x, y, z, huong, rong, h, lac):
    """Vết nứt theo hướng huong (độ): hẹp ở chân, loe dần lên đỉnh, mép zích zắc theo lac."""
    goc = math.degrees(math.atan2(z, x))
    if lech(goc, huong) > 90:
        return False
    cung = math.radians(lech(goc, huong + lac)) * math.hypot(x, z)
    return cung < 1.3 + rong * y / h


def vo_vom(k, cx, cz, a, h, bo=lambda x, y, z: False, day=1.8, lat_san=True):
    """Vỏ vòm tâm (cx, cz). bo(x, y, z) theo toạ độ tương đối: ô vỏ bị mất. Ruột và chỗ mất ghi không khí thật."""
    n = math.ceil(a)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            if x * x + z * z > a * a:
                continue
            p0 = (cx + x, 0, cz + z)
            if lat_san and not k.co(p0):
                k.dat(p0, "san")
            goc = math.degrees(math.atan2(z, x)) % 45
            suon = min(goc, 45 - goc) * math.radians(1) * math.hypot(x, z) < 0.8
            for y in range(1, math.ceil(h) + 1):
                if not trong_vom(x, y, z, a, h):
                    continue
                p = (cx + x, y, cz + z)
                if trong_vom(x, y, z, a - day, h - day) or bo(x, y, z):
                    if not k.co(p):
                        k.khi(p)
                else:
                    k.dat(p, "cot" if suon or y <= 1 else "mai" if y > h * 0.45 else "tuong")


def cua_vom(k, cx, cz, huong, tu, den, rong=1, cao=4):
    """Cửa vòm xuyên vỏ theo một hướng chính, từ khoảng cách tu tới den kể từ tâm, có khung viền và đá khoá."""
    dx, _, dz = HUONG[huong]
    for t in range(tu, den + 1):
        for v in range(-rong - 1, rong + 2):
            x, z = cx + dx * t - dz * v, cz + dz * t + dx * v
            if abs(v) <= rong:
                k.dat((x, 0, z), "san")
                for y in range(1, cao + 1):
                    if y < cao or abs(v) < rong:
                        k.khi((x, y, z))
                    elif t >= den - 2:
                        k.dat((x, y, z), "cot")
            elif t >= den - 2:
                for y in range(1, cao + 1):
                    k.dat((x, y, z), "cot")
        if t >= den - 2:
            for v in range(-rong, rong + 1):
                k.dat((cx + dx * t - dz * v, cao + 1, cz + dz * t + dx * v), "nhan" if v == 0 else "cot")


def den_treo(k, x, z, thap=5, tran=40):
    """Đèn treo xích từ khối trần đầu tiên phía trên (x, z), đáy đèn ở cao độ thap. Không có trần thì dựng cột đèn đứng."""
    for y in range(thap + 1, tran):
        if k.co((x, y, z)):
            k.den((x, y, z), xich=y - thap)
            return
    cot_den(k, x, z)


def cot_den(k, x, z, cao=3):
    for y in range(1, cao + 1):
        k.dat((x, y, z), "cot" if y == 1 else "rao")
    k.den((x, cao + 1, z))


def vong_san(k, cx, cz, r):
    """Lõi: hai vòng lát đồng tâm, tám tia dẫn mắt và ánh sáng chìm ở giữa."""
    n = math.ceil(r)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = math.hypot(x, z)
            if d <= r and (abs(d - r) < 0.8 or abs(d - r * 0.5) < 0.6 or (d < r and (x == 0 or z == 0 or abs(x) == abs(z)))):
                k.dat((cx + x, 0, cz + z), "cot" if d > r - 0.8 else "nhan")
    k.dat((cx, 0, cz), "sang")


def manh_nui(k, x, z, i):
    """Một góc nắp vòm rơi cắm nghiêng: đủ cao để nấp sau lưng."""
    ngang = i % 2 == 0
    for v in range(-2, 3):
        cao = 3 - abs(v) + (1 if k.hat(x + v, z, 81) > 0.5 else 0)
        for y in range(1, max(2, cao) + 1):
            q = (x + v, y, z) if ngang else (x, y, z + v)
            k.dat(q, "mai")
        k.dat((x + v, 1, z + 1) if ngang else (x + 1, 1, z + v), "trang_tri" if v % 2 else "phien")


def moc_be(k, ds):
    """Đế lát dưới mỗi mốc bệ; ô mốc và ô trên nó để trống."""
    for x, z in ds:
        for u in (-1, 0, 1):
            for v in (-1, 0, 1):
                k.khoet((x + u, 1, z + v), (x + u, 2, z + v))
                k.dat((x + u, 0, z + v), "nhan" if u == 0 and v == 0 else "cot")
        k.moc("be", (x, 1, z))


def hom(k, x, z, hang, mat, ke=True):
    """Rương tựa lưng vào một bệ thờ nhỏ có đèn, mặt quay về phía mat."""
    dx, _, dz = HUONG[NGUOC[mat]]
    px, pz = x + HUONG[mat][0], z + HUONG[mat][2]
    k.khoet((px, 1, pz), (px, 2, pz))
    k.dat((x, 0, z), "nhan")
    k.ruong((x, 1, z), hang, mat)
    if ke:
        k.dat((x + dx, 0, z + dz), "cot")
        k.dat((x + dx, 1, z + dz), "cot")
        k.dat((x + dx, 2, z + dz), "nhan")
        k.den((x + dx, 3, z + dz))


def loi_ra(k, x):
    """Lối lát từ cửa nam ra tới mép khuôn, đặt mốc cửa."""
    mep = max(p[2] for p, v in k.o.items() if v[0] != "minecraft:air")
    z = mep
    while z > 0 and not k.co((x, 1, z - 1)):
        z -= 1
    for q in range(z - 2, mep + 1):
        for v in (-1, 0, 1):
            if not k.co((x + v, 0, q)):
                k.dat((x + v, 0, q), "san")
            if not k.co((x + v, 1, q)):
                k.khoet((x + v, 1, q), (x + v, 2, q))
    k.moc("cua", (x, 1, mep))


# ---------------------------------------------------------------- bảy sơ đồ
def nguyen(k, ts):
    R, H = ts["ban_kinh"], ts["cao"]
    lac = lambda y: (k.hat(y // 2, 11) - 0.5) * 16
    vo_vom(k, 0, 0, R, H, lambda x, y, z: trong_nut(x, y, z, 215, 7, H, lac(y)) or x * x + z * z < 10 and y > H - 4)
    for huong in CUA[:ts["so_cua"]]:
        cua_vom(k, 0, 0, huong, R - 4, R + 2, 2, 5)
    k.lam_cu("west", 0.22, 0.45)
    vong_san(k, 0, 0, 9)
    moc_be(k, [(6, 6), (-6, 6), (-6, -6), (6, -6)])
    for i, g in enumerate((20, 65, 120, 160, 250, 335)[:ts["manh_vo"]]):
        manh_nui(k, round((R - 6) * math.cos(math.radians(g))), round((R - 6) * math.sin(math.radians(g))), i)
    for g in (45, 135, 225, 315):
        den_treo(k, round(10 * math.cos(math.radians(g))), round(10 * math.sin(math.radians(g))))
    hom(k, -12, -7, ts["hang"], "east")
    hom(k, 13, -4, 1, "west")
    for i in range(12):  # hàng bia mộ ngoài chân vòm
        g = 15 + 30 * i
        x, z = round((R + 3) * math.cos(math.radians(g))), round((R + 3) * math.sin(math.radians(g)))
        if min(abs(x), abs(z)) > 3:
            k.dat((x, 0, z), "san")
            k.dat((x, 1, z), "trang_tri")
            if i % 3 == 0:
                k.dat((x, 1, z), "cot")
                k.dat((x, 2, z), "rao")
                k.den((x, 3, z))


def tach(k, ts):
    R, H = ts["ban_kinh"], ts["cao"]
    khe = 4
    for phia, cx, cz in ((-1, -khe, 4), (1, khe, -5)):
        vo_vom(k, cx, cz, R, H, lambda x, y, z: x * phia < 0, lat_san=False)
        for x in range(0, R + 1):
            for z in range(-R, R + 1):
                if x * x + z * z <= R * R:
                    p = (cx + phia * x, 0, cz + z)
                    if not k.co(p):
                        k.dat(p, "san")
        for z in range(-R, R + 1):  # mép gãy: viền cột chạy theo đường vỏ
            for y in range(1, H + 1):
                if trong_vom(0, y, z, R, H) and not trong_vom(0, y, z, R - 1.8, H - 1.8):
                    k.dat((cx, y, cz + z), "cot" if (y + z) % 4 else "nhan")
    for z in range(-20, 20):  # đáy khe lát sáng, băng vỡ tụ hai bên
        for x in range(-khe + 1, khe):
            k.dat((x, 0, z), "nhan" if abs(x) == 2 and z % 3 == 0 else "san")
            for y in range(1, 4):
                if not k.co((x, y, z)):
                    k.khi((x, y, z))
        if z % 7 == 2:
            k.dat((0, 0, z), "sang")
    k.lam_cu("north", 0.2, 0.1)
    vong_san(k, 0, 0, 6)
    moc_be(k, [(0, 8), (0, -8), (8, -5), (-8, 4)])
    for i, (x, z) in enumerate(((-3, -15), (3, 14), (-3, -9), (3, 8), (10, -12), (-11, 10), (-10, -3), (11, 2))[:ts["manh_vo"]]):
        cao = 9 - i % 4 * 2
        k.cot(x, z, 1, cao, "blue_ice" if i % 2 else "packed_ice")
        k.cot(x + (1 if x > 0 else -1), z, 1, cao // 2, "packed_ice")
        k.cot(x, z + 1, 1, max(1, cao - 4), "packed_ice")
    cua_vom(k, 0, 0, "south", 14, 17, 2, 4)
    for x, z in ((-10, 6), (10, -7), (-9, -1), (9, -12)):
        den_treo(k, x, z)
    for z in (-13, 12):
        cot_den(k, 0, z - 1 if z < 0 else z)
    hom(k, -15, 3, ts["hang"], "east")
    hom(k, 15, -6, 2, "west")


def suon(k, ts):
    R, H = ts["ban_kinh"], ts["cao"]
    gay = {1: 0.55, 4: 0.4, 6: 0.7}  # sườn gãy ngang: chỉ số sườn -> phần chiều cao còn lại
    n = math.ceil(R)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = math.hypot(x, z)
            if d > R:
                continue
            k.dat((x, 0, z), "san")
            goc = (math.degrees(math.atan2(z, x)) - 22.5) % 360
            i = int((goc + 22.5) // 45) % 8
            tren_suon = d >= 7 and lech(goc, i * 45) * math.radians(1) * d < 1.2
            for y in range(1, H + 1):
                if not trong_vom(x, y, z, R, H):
                    continue
                if trong_vom(x, y, z, R - 2.4, H - 2.4):
                    k.khi((x, y, z))
                elif tren_suon and y <= H * gay.get(i, 1):
                    k.dat((x, y, z), "nhan" if y % 6 == 0 else "cot")
                elif 7 <= d <= 8.4 or y == 11 and i not in gay:
                    k.dat((x, y, z), "mai")
                elif y <= 2 and not tren_suon:
                    k.dat((x, y, z), "tuong")
                else:
                    k.khi((x, y, z))
    for huong in CUA[:ts["so_cua"]]:
        cua_vom(k, 0, 0, huong, R - 4, R + 1, 1, 4)
    k.lam_cu("east", 0.15, 0.0)
    for i in range(ts["manh_vo"]):  # mảnh mái còn treo trong gió
        g = math.radians(i * 137 % 360)
        r = 8 + i % 3 * 4
        y = round(H * math.sqrt(max(0.05, 1 - (r / R) ** 2))) - 1 - i % 4
        x, z = round(r * math.cos(g)), round(r * math.sin(g))
        a, b = (x, y, z), (x + 1, y + 1, z + 1)
        for q in Khuon.o_hop(a, b):
            if not k.co(q) and (q[1] == y or (q[0] + q[2]) % 2 == 0):
                k.dat(q, "mai")
        k.co_y_treo(a, b, "mảnh vòm treo giữa hư không")
    vong_san(k, 0, 0, 10)
    moc_be(k, [(0, -10), (9, 5), (-9, 5)])
    for i, (x, z) in enumerate(((7, -7), (-7, -7), (12, -2), (-12, -2), (5, 11), (-5, 11), (3, -15), (-3, 15), (15, 6))[:ts["manh_vo"]]):
        k.hop((x, 1, z), (x + (i % 2), 2 + i % 3, z + 1 - i % 2), "cot" if i % 3 else "tuong")
    for x, z in ((4, 4), (-4, 4), (4, -4), (-4, -4), (0, 15)):
        cot_den(k, x + (1 if not x else 0) * 3, z, 4)
    hom(k, 0, -15, ts["hang"], "south")
    hom(k, -14, 6, 2, "east")
    hom(k, 14, -7, 1, "west")


def ong(k, ts):
    a, h, L = ts["ban_kinh"], ts["cao"], 21
    sap = [(-14, -10), (-2, 3), (11, 14)][:ts["manh_vo"]]
    for z in range(-L, L + 1):
        for x in range(-a, a + 1):
            k.dat((x, 0, z), "san")
            for y in range(1, h + 1):
                if (x * x) / (a * a) + (y * y) / (h * h) > 1:
                    continue
                trong = (x * x) / ((a - 1.8) ** 2) + (y * y) / ((h - 1.8) ** 2) <= 1
                vo_sap = any(u <= z <= v for u, v in sap) and y > 3 + k.hat(x, z, 91) * 4 + abs(x + 3) * 0.3
                dau = abs(z) == L
                if vo_sap or trong and not dau:
                    k.khi((x, y, z))
                elif dau:
                    k.dat((x, y, z), "cot" if x % 4 == 0 else "tuong")
                else:
                    k.dat((x, y, z), "cot" if z % 7 == 0 or y == 1 else "mai" if y > h * 0.55 else "tuong")
        if z % 7 == 0 and abs(z) < L:  # trụ ốp ngoài từng nhịp
            for s in (-1, 1):
                k.cot(s * (a + 1), z, 0, 5)
                k.dat((s * (a + 1), 6, z), "nhan")
                k.cot(s * (a + 2), z, 0, 2, "tuong")
    for z in (-L, L):  # cửa sổ tròn hai đầu hồi
        for x in range(-2, 3):
            for y in range(h - 6, h - 2):
                if x * x + (y - h + 4) ** 2 <= 4:
                    k.dat((x, y, z), "song")
    cua_vom(k, 0, 0, "south", L - 1, L + 1, 2, 5)
    cua_vom(k, 0, 0, "north", L - 1, L + 1, 1, 4)
    for huong in ("east", "west"):
        cua_vom(k, 0, 7 if huong == "east" else -7, huong, a - 4, a, 1, 4)
    k.lam_cu("west", 0.2, 0.55)
    for z in range(-17, 18):
        k.dat((0, 0, z), "sang" if z % 6 == 0 else "nhan")
        k.dat((-3, 0, z), "cot")
        k.dat((3, 0, z), "cot")
    moc_be(k, [(-5, 12), (5, 5), (-5, -2), (5, -9), (0, -15)])
    for z in (-16, -12, -5, 2, 9, 16):
        for x in (-7, 7):
            if k.hat(x, z, 92) < 0.3:
                k.hop((x, 1, z), (x, 2, z), "cot")
                k.dat((x, 1, z + 1), "trang_tri")
            else:
                k.cot(x, z, 1, 4)
                k.dat((x, 5, z), "nhan")
    for z in (-17, -8, 8, 17):
        den_treo(k, 0, z, 6, h + 1)
    for i, z in enumerate((-11, 1, 13)[:ts["manh_vo"]]):
        manh_nui(k, 3 if i % 2 else -3, z, i)
    hom(k, 0, -19, ts["hang"], "south", ke=False)
    k.den((-2, 1, -19))
    k.den((2, 1, -19))
    hom(k, 7, -12, 1, "west", ke=False)


def trung(k, ts):
    a, H = ts["ban_kinh"], ts["cao"]
    vo_vom(k, 0, 0, a, H, lambda x, y, z: y > H * 0.66 + x * 0.75 + (k.hat(x // 2, z // 2, 71) - 0.5) * 4)
    for i in range(6):  # chân chống: cung từ đất xa tâm tì vào sườn vỏ
        g = math.radians(60 * i)
        c, s = math.cos(g), math.sin(g)
        truoc = 0
        for n in range(0, 25):
            r = a - 1 + n * 0.5
            y = round(15 * math.sqrt(max(0.0, 1 - ((r - a + 1) / 12) ** 2)))
            for v in (0, 1):
                x, z = round(r * c - v * s), round(r * s + v * c)
                for q in range(max(1, y - 4), max(y, truoc) + 1):
                    k.dat((x, q, z), "cot" if q >= y else "tuong")
                if n >= 22:
                    k.cot(x, z, 0, 4, "tuong")
                    k.dat((x, 5, z), "nhan")
            truoc = y
    for huong in CUA[:ts["so_cua"]]:
        cua_vom(k, 0, 0, huong, a - 4, a + 2, 1, 5)
    for x, z, y in ((10, 0, 9), (-10, 0, 9), (0, -10, 12)):  # khe ngắm trên vỏ
        for q in Khuon.o_hop((x - (x > 0) * 2, y, z - 0), (x + (x < 0) * 2, y + 2, z + (z < 0) * 2)):
            k.khi(q)
    k.lam_cu("east", 0.2, 0.6)
    for x in range(-7, 8):
        for z in range(-7, 8):
            d = math.hypot(x, z)
            if 2.5 < d <= 3.5:
                k.dat((x, 0, z), "nhan")
            elif 5.5 < d <= 6.5:
                k.dat((x, 0, z), "cot")
    k.dat((0, 0, 0), "sang")
    k.moc("be", (0, 1, 0))
    for i, (x, z) in enumerate(((5, 4), (-5, 4), (5, -4), (-5, -4), (0, -6))[:ts["manh_vo"]]):  # rễ và cột đổ quanh vòng giữ để nấp
        k.cot(x, z, 1, 2 + i % 2, "muddy_mangrove_roots")
        k.dat((x + (1 if x < 0 else -1), 1, z), "mossy_cobblestone")
    for x, z in ((4, 0), (-4, 0), (0, -4)):
        den_treo(k, x, z, 7, H + 1)
    den_treo(k, 0, 5, 6, H + 1)
    hom(k, -7, 0, ts["hang"], "east", ke=False)
    k.cot(-7, 1, 1, 2)
    k.den((-7, 3, 1))
    hom(k, 2, -7, 2, "south", ke=False)
    k.den((3, 1, -7))


def chum(k, ts):
    a, H = ts["ban_kinh"], ts["cao"]
    b, d = 7, 15
    con = ((0, d), (0, -d), (d, 0), (-d, 0))
    for cx, cz in con:
        vo_vom(k, cx, cz, b, 9, lambda x, y, z: y > 6 and x * x + z * z < 6)
    vo_vom(k, 0, 0, a, H, lambda x, y, z: x > 1 and z < -1 and y > H * 0.55 + k.hat(x, z, 73) * 3)
    for i, (cx, cz) in enumerate(con):  # ống khói trên mỗi vòm con, cao thấp khác nhau
        cao = (11, 17, 13, 15)[i]
        for u, v in ((3, 3), (-3, -3))[i % 2:i % 2 + 1]:
            for p in Khuon.o_hop((cx + u, 1, cz + v), (cx + u - (u > 0) + (u < 0), cao, cz + v - (v > 0) + (v < 0))):
                k.dat(p, "waxed_exposed_cut_copper" if p[1] >= cao - 1 else "tuff_bricks")
    for huong in CUA:  # cửa thông từ lõi sang bốn vòm con
        cua_vom(k, 0, 0, huong, a - 4, d - 3, 2, 5)
    for huong, (cx, cz) in zip(("south", "west", "east")[:ts["so_cua"]], (con[0], con[3], con[2])):
        cua_vom(k, cx, cz, huong, b - 3, b + 1, 1, 4)
    k.lam_cu("north", 0.18, 0.1)
    vong_san(k, 0, 0, 8)
    for x in range(-a + 2, a - 1):
        for z in (-4, 4):
            if abs(x) > 2:
                k.dat((x, 0, z), "waxed_copper_grate")
    moc_be(k, [(0, -5), (5, 3), (-5, 3)])
    for i, (x, z) in enumerate(((6, -5), (-6, -5), (6, 6), (-6, 6))[:ts["manh_vo"]]):
        k.hop((x, 1, z), (x + 1 - i % 2, 2, z + i % 2), "tuong")
        k.dat((x, 3, z), "waxed_chiseled_copper")
    for cx, cz in con:
        den_treo(k, cx, cz - 1 if cz >= 0 else cz + 1, 5, 12)
    for x, z in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
        den_treo(k, x * 2, z, 7, H + 1)
    hom(k, -1, -19, ts["hang"], "south")
    hom(k, -19, -1, 1, "east")
    hom(k, 19, 1, 1, "west")


def lat(k, ts):
    R, H = ts["ban_kinh"], ts["cao"]
    cx = 7

    def mat(x, y, z):
        g = math.degrees(math.atan2(z, x))
        if y <= 14 and min(lech(g, 245), lech(g, 155)) * math.radians(1) * math.hypot(x, z) < 1.4:
            return False
        return y > 6 + 4 * max(0.0, math.cos(math.radians(g + 30))) + (k.hat(int(g // 17), 75) - 0.5) * 5

    vo_vom(k, cx, 0, R, H, mat)
    for huong in ("south", "east")[:ts["so_cua"]]:
        cua_vom(k, cx, 0, huong, R - 4, R + 1, 2, 5)
    cua_vom(k, cx, 0, "west", R - 4, R + 1, 1, 4)
    # nắp vòm rơi: chỏm rỗng úp nghiêng, mép đông cắm xuống đất, mép tây kênh lên thành chỗ chui vào
    nx, nz, r = -14, -5, 10
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            d2 = (x * x + z * z) / (r * r)
            if d2 > 1:
                continue
            nhac = round((r - x) * 0.5)
            tren = round(7 * math.sqrt(1 - d2)) + nhac
            day = round(7 * math.sqrt(max(0.0, 1 - (x * x + z * z) / ((r - 2) ** 2)))) + nhac - 1 if d2 < 0.64 else nhac - 1
            k.dat((nx + x, 0, nz + z), "san")
            for y in range(1, max(1, tren) + 1):
                if y > day:
                    k.dat((nx + x, y, nz + z), "cot" if d2 > 0.82 or x == 0 or z == 0 else "mai")
                elif not k.co((nx + x, y, nz + z)):
                    k.khi((nx + x, y, nz + z))
    cua_vom(k, cx, 0, "west", R - 5, R + 6, 1, 3)  # đục lại lối chui qua mép nắp đang cắm xuống đất
    k.lam_cu("east", 0.15, 0.1)
    vong_san(k, cx, 0, 9)
    moc_be(k, [(cx + 6, 6), (cx - 6, 6), (cx - 6, -6), (cx + 6, -6)])
    for i, (x, z) in enumerate(((cx + 10, 0), (cx, -10), (cx + 3, 10), (-6, 7), (-10, 10), (cx - 10, 2), (-18, 8))[:ts["manh_vo"]]):
        manh_nui(k, x, z, i)
    for x, z in ((cx + 9, 9), (cx - 9, 9), (cx + 9, -9), (cx - 9, -9)):
        cot_den(k, x, z, 4)
    for x, z in ((cx - 3, 13), (cx + 4, -12)):
        k.dat((x, 0, z), "magma_block")
        k.dat((x, 0, z - 1 if z < 0 else z), "sang")
    den_treo(k, nx, nz, 4, 20)
    hom(k, nx + 3, nz - 2, ts["hang"], "west", ke=False)
    k.den((nx + 3, 1, nz))
    hom(k, cx + 12, -3, 2, "west", ke=False)
    k.den((cx + 12, 1, -5))


SO_DO = {"nguyen": nguyen, "tach": tach, "suon": suon, "ong": ong, "trung": trung, "chum": chum, "lat": lat}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["dang"]](k, ts)
    loi_ra(k, 7 if ts["dang"] == "lat" else 0)
    k.don_vun()
    return k
