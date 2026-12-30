"""o07 Bể Triều: hồ vòng chia ngăn quanh một đảo giữa. Bảy sơ đồ khác hẳn nhau về hình bao: vương miện tám cạnh, giếng bậc vuông, máng dài có tháp đầu hồi,
tháp kim giữa vành, máng treo hình chữ C, cụm hoa năm bể và tường xoắn leo dần.

Quy ước nước: mặt nước luôn ngang lớp mặt đất y = 0 (người rơi xuống là bơi lên bờ được), đáy ở y = -sau. Mọi ô kề nước được giữ khỏi làm cũ."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong, huong_gan

# dang: sơ đồ; ban_kinh: nửa bề ngang; so_ngan: số ngăn nước; dao: bán kính đảo giữa (0 là không); sau: độ sâu đáy bể; cao_vanh: độ cao khối cao nhất của vành;
# hang: hạng rương tốt nhất, trùng "hang_ruong" trong JSON
BIEN_THE = [
    {"dang": "vuong_mien", "ban_kinh": 20, "so_ngan": 6, "dao": 10, "sau": 3, "cao_vanh": 12, "hang": 3},
    {"dang": "gieng_bac", "ban_kinh": 21, "so_ngan": 4, "dao": 2, "sau": 2, "cao_vanh": 9, "hang": 3},
    {"dang": "mang_dai", "ban_kinh": 22, "so_ngan": 3, "dao": 0, "sau": 2, "cao_vanh": 20, "hang": 2},
    {"dang": "thap_kim", "ban_kinh": 17, "so_ngan": 4, "dao": 6, "sau": 3, "cao_vanh": 27, "hang": 2},
    {"dang": "mang_treo", "ban_kinh": 19, "so_ngan": 5, "dao": 5, "sau": 1, "cao_vanh": 11, "hang": 4},
    {"dang": "nam_canh", "ban_kinh": 22, "so_ngan": 6, "dao": 6, "sau": 2, "cao_vanh": 7, "hang": 2},
    {"dang": "tuong_xoan", "ban_kinh": 20, "so_ngan": 3, "dao": 8, "sau": 3, "cao_vanh": 16, "hang": 3},
]


def goc(x, z):
    """Góc theo độ: 0 là đông, 90 là nam."""
    return math.degrees(math.atan2(z, x)) % 360


def lech(a, b):
    return abs((a - b + 180) % 360 - 180)


def tren_dap(x, z, goc_dap, rong=1.4):
    """Ô (x, z) có nằm trên con đập xuyên tâm theo hướng goc_dap không."""
    c, s = math.cos(math.radians(goc_dap)), math.sin(math.radians(goc_dap))
    return x * c + z * s > 0 and abs(z * c - x * s) <= rong


class Ho:
    """Vẽ theo cột: mỗi ô mặt bằng là một cột đất đặc hay một cột nước, trên đầu là không khí thật tới `troi`."""

    def __init__(self, k, sau, troi=9):
        self.k, self.sau, self.troi, self.nuoc_o = k, sau, troi, []

    def dat(self, x, z, cao=0, mat="san", than="tuong"):
        for y in range(-self.sau, cao + 1):
            self.k.dat((x, y, z), mat if y == cao else than)
        for y in range(cao + 1, max(self.troi, cao) + 1):
            self.k.khi((x, y, z))

    def nuoc(self, x, z, sang=False):
        self.k.dat((x, -self.sau, z), "sang" if sang else "san")
        for y in range(1 - self.sau, 1):
            self.k.dat((x, y, z), "water[level=0]")
            self.nuoc_o.append((x, y, z))
        for y in range(1, self.troi + 1):
            self.k.khi((x, y, z))

    def giu_nuoc(self):
        for p in self.nuoc_o:
            for h in HUONG.values():
                self.k.giu_o.add(cong(p, h))


def den_coc(k, x, z, y, cao=2, gi="rao"):
    """Cọc thấp đội đèn, đứng trên mặt ở y."""
    for i in range(1, cao + 1):
        k.dat((x, y + i, z), gi)
    k.den((x, y + cao + 1, z))


def tren_cung(rmin, rmax):
    n = math.ceil(rmax)
    return [(x, z) for x in range(-n, n + 1) for z in range(-n, n + 1) if rmin < math.hypot(x, z) <= rmax]


# ---------------------------------------------------------------- 1. vương miện: vành tám cạnh, sáu trụ cao
def vuong_mien(ts, k):
    R, dao, cao = ts["ban_kinh"], ts["dao"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"])
    d = lambda x, z: max(abs(x), abs(z), (abs(x) + abs(z)) * 0.7071)
    dap = [90 + 360 / ts["so_ngan"] * i for i in range(ts["so_ngan"])]
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            r = d(x, z)
            if r > R + 0.3:
                continue
            if r > R - 2:
                ho.dat(x, z, 5, "cot" if r > R - 1 else "tuong")
                if r > R - 1 and (x + z) % 3 == 0:
                    k.dat((x, 6, z), "rao")
            elif r > R - 4 or r <= dao or any(tren_dap(x, z, g) for g in dap):
                ho.dat(x, z, 0, "nhan" if dao - 1 < r <= dao else "san")
            else:
                ho.nuoc(x, z, sang=(x * 3 + z * 5) % 17 == 0)
    tru = []
    for i in range(6):
        g = math.radians(120 + 60 * i)
        x, z = round(math.cos(g) * (R - 1)), round(math.sin(g) * (R - 1))
        h = cao - (0, 2, 0, 4, 0, 1)[i]
        k.tru((x, -ts["sau"], z), 3.2, h + ts["sau"] + 1, "tuong")
        k.dia((x, h + 1, z), 3.5, "cot")
        k.mai_non((x, h + 2, z), 2.2, 4)
        k.dat((x, h + 6, z), "rao")
        tru.append((x, z, math.degrees(g)))
    k.khoet((-2, 1, R - 3), (2, 4, R))
    for x in (-3, 3):
        k.hop((x, 1, R), (x, 7, R), "cot")
        k.den((x, 8, R))
    k.hop((-2, 6, R), (2, 6, R), "nhan")
    k.hop((-2, 5, R), (2, 5, R), "tuong")
    # hai trụ rỗng làm chỗ núp giữ rương, cửa quay vào đường đi
    rong = [tru[0], tru[2]]
    for x, z, g in rong:
        for p in k.o_hop((x - 1, 1, z - 1), (x + 1, 4, z + 1)):
            k.khi(p)
        ux, uz = -math.cos(math.radians(g)), -math.sin(math.radians(g))
        for t in range(1, 6):
            px, pz = round(x + ux * t), round(z + uz * t)
            k.khoet((px, 1, pz), (px, 3, pz))
            k.khoet((px + (1 if abs(uz) > abs(ux) else 0), 1, pz + (0 if abs(uz) > abs(ux) else 1)), (px + (1 if abs(uz) > abs(ux) else 0), 3, pz + (0 if abs(uz) > abs(ux) else 1)))
    ho.giu_nuoc()
    k.giu((-4, 0, R - 4), (4, 9, R))
    k.lam_cu("north", 0.35, 0.3)
    for i, (x, z, g) in enumerate(rong):
        ux, uz = -math.cos(math.radians(g)), -math.sin(math.radians(g))
        bx, bz = round(x - ux), round(z - uz)
        k.ruong((bx, 1, bz), ts["hang"] - i, huong_gan(ux, uz))
        k.den((x, 5, z), xich=1)
    for i in range(6):
        g = math.radians(120 + 60 * i)
        x, z = round(math.cos(g) * (R - 4.6)), round(math.sin(g) * (R - 4.6))
        if abs(x) <= 1 and z > 0:
            continue
        den_coc(k, round(math.cos(g) * (dao - 1)), round(math.sin(g) * (dao - 1)), 0, 1)
    # tường che giữa đảo: bốn mảng cao hai khối để núp đòn
    for g in (0, 180, 270):
        x, z = round(math.cos(math.radians(g)) * 6), round(math.sin(math.radians(g)) * 6)
        for v in (-1, 0, 1):
            q = (x, 1, z + v) if g in (0, 180) else (x + v, 1, z)
            k.hop(q, (q[0], 1 + (v != 1), q[2]), "tuong")
    k.dia((0, 0, 0), 2.5, "nhan")
    k.dat((0, 0, 0), "sang")
    for x, z in ((5, 5), (-5, 5), (-5, -5), (5, -5)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 2. giếng bậc: vuông, bậc đổ vào lòng, bốn lầu góc
def gieng_bac(ts, k):
    R, cao = ts["ban_kinh"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"], 11)
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            d = max(abs(x), abs(z))
            if d <= 10:
                if 3 <= abs(x) <= 8 and 3 <= abs(z) <= 8:
                    ho.nuoc(x, z, sang=abs(x) == 6 and abs(z) == 6)
                else:
                    ho.dat(x, z, 0, "nhan" if d == 10 or min(abs(x), abs(z)) == 2 else "san")
            else:
                ho.dat(x, z, min(cao, d - 10), "san" if d <= R - 2 else "cot")
    for x in range(-R, R + 1):
        for p in ((x, cao + 1, -R), (x, cao + 1, R), (-R, cao + 1, x), (R, cao + 1, x)):
            if x % 2 == 0:
                k.dat(p, "rao")
    lau = []
    for sx in (-1, 1):
        for sz in (-1, 1):
            cx, cz = sx * (R - 2), sz * (R - 2)
            h = cao + (8 if sz < 0 else 5)
            for x in (cx - 2, cx + 2):
                for z in (cz - 2, cz + 2):
                    k.hop((x, cao + 1, z), (x, h, z), "cot")
            k.hop((cx - 2, h + 1, cz - 2), (cx + 2, h + 1, cz + 2), "tuong")
            for i in range(3):
                k.hop((cx - 2 + i, h + 2 + i, cz - 2 + i), (cx + 2 - i, h + 2 + i, cz + 2 - i), "mai")
            lau.append((cx, cz, h))
    k.khoet((-1, 1, 11), (1, 4, R))
    for x in (-2, 2):
        k.hop((x, 1, R), (x, cao + 3, R), "cot")
        k.den((x, cao + 4, R))
    k.khoet((-2, cao + 1, R - 3), (2, cao + 3, R - 3))
    # hành lang ngầm dưới bậc phía đông và tây: đường tắt, chỗ núp
    for s in (-1, 1):
        k.khoet((s * 15, 1, -9), (s * 16, 3, 9))
        k.khoet((s * 11, 1, -1), (s * 14, 3, 1))
        for z in (-6, 0, 6):
            k.dat((s * 17, 2, z), "sang")
    for t in range(-R + 6, R - 5):
        for x, z, dx, dz in ((t, R, 0, -1), (t, -R, 0, 1), (R, t, -1, 0), (-R, t, 1, 0)):
            if z == R and abs(x) <= 4:
                continue
            if t % 6 in (2, 3, 4):  # vòm mù sâu một khối, đáy có lanh tô: nhìn xa thấy nhịp bóng đổ
                for y in range(2, cao - 1 if t % 6 == 3 else cao - 2):
                    k.khi((x, y, z))
            elif t % 6 == 0:
                for y in range(1, cao + 1):
                    k.dat((x, y, z), "cot")
                k.dat((x, cao + 2, z), "nhan")
    ho.giu_nuoc()
    k.giu((-3, 0, 10), (3, cao + 5, R))
    k.lam_cu("west", 0.3, 0.2)
    ten = k.chon("bac", (0, 0, 0))
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            d = max(abs(x), abs(z))
            h = min(cao, d - 10)
            if 10 < d <= R - 2 and abs(x) != abs(z) and not (abs(x) <= 2 and z > 0) and k.co((x, h, z)) and not k.co((x, h + 1, z)):
                k.dat((x, h, z), f"{ten}[facing={huong_gan(x if abs(x) > abs(z) else 0, z if abs(z) >= abs(x) else 0)},half=bottom]")
    for sx in (-1, 1):
        for x, z in ((sx * 9, 9), (sx * 9, -9)):
            den_coc(k, x, z, 0, 2)
    k.ruong((15, 1, -9), ts["hang"], "south")
    k.ruong((-16, 1, 9), ts["hang"] - 1, "north")
    k.ruong((-(R - 2), cao + 1, -(R - 2)), ts["hang"] - 1, "south")
    for cx, cz, h in lau:
        k.den((cx, h + 1, cz), xich=1)
    k.dia((0, 0, 0), 2.5, "nhan")
    k.dat((0, 0, 0), "sang")
    for x, z in ((0, 7), (7, 0), (0, -7), (-7, 0)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 3. máng dài: ba bể nối hàng, tháp một đầu, dãy cột vòm
def mang_dai(ts, k):
    R, cao = ts["ban_kinh"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"], 10)
    d = lambda x, z: math.hypot(max(0, abs(x) - (R - 10)), z)
    for x in range(-R, R + 1):
        for z in range(-10, 11):
            r = d(x, z)
            if r > 10.3:
                continue
            if r > 9:
                ho.dat(x, z, 2 if (x // 3) % 2 else 3, "cot")
            elif r > 6.5 or 5 <= abs(x) <= 7:
                ho.dat(x, z, 0)
            elif abs(x) < 5:
                ho.dat(x, z, -ts["sau"], "trang_tri" if (x * 7 + z * 3) % 11 == 0 else "san")
            else:
                ho.nuoc(x, z, sang=z == 0 and x % 4 == 0)
    # dãy cột đỡ máng dẫn phía bắc
    for x in range(-12, 17, 4):
        k.hop((x, 1, -9), (x, 6, -9), "cot")
        k.hop((x - 1, 6, -9), (x + 1, 6, -9), "tuong")
    k.hop((-14, 7, -9), (17, 7, -9), "tuong")
    for x in range(-13, 17, 2):
        k.dat((x, 8, -9), "rao")
    # tháp đầu tây: đáy rỗng làm phòng, lầu chuông thủng bốn phía
    cx = -(R - 4)
    for y in range(-ts["sau"], cao + 1):
        for x in range(cx - 4, cx + 5):
            for z in range(-4, 5):
                vien = abs(x - cx) == 4 or abs(z) == 4
                if y <= 0:
                    k.dat((x, y, z), "san" if y == 0 else "tuong")
                elif vien:
                    k.dat((x, y, z), "cot" if abs(x - cx) == 4 and abs(z) == 4 else "tuong")
                elif y == 6 or y == cao - 6:
                    k.dat((x, y, z), "mai")
                else:
                    k.khi((x, y, z))
    for i in range(5):
        k.hop((cx - 4 + i, cao + 1 + i, -4 + i), (cx + 4 - i, cao + 1 + i, 4 - i), "mai")
    k.khoet((cx + 4, 1, -1), (cx + 4, 3, 1))
    y0 = cao - 5  # lầu chuông thủng bốn phía
    k.khoet((cx - 1, y0, -4), (cx + 1, y0 + 3, -4))
    k.khoet((cx - 1, y0, 4), (cx + 1, y0 + 3, 4))
    k.khoet((cx - 4, y0, -1), (cx - 4, y0 + 3, 1))
    k.khoet((cx + 4, y0, -1), (cx + 4, y0 + 3, 1))
    for y in (9, 11):
        k.khoet((cx + 4, y, 0), (cx + 4, y, 0))
    k.khoet((-1, 1, 8), (1, 4, 10))
    for x in (-2, 2):
        k.hop((x, 1, 10), (x, 5, 10), "cot")
        k.den((x, 6, 10))
    ho.giu_nuoc()
    k.giu((-3, 0, 6), (3, 7, 10))
    k.lam_cu("east", 0.5, 0.5)
    ten = k.chon("bac", (0, 0, 0))
    # bậc ra vào bể cạn ở hai góc chéo
    for x, z, mat in ((-4, 4, "south"), (4, -4, "north")):
        k.dat((x, -1, z), f"{ten}[facing={mat},half=bottom]")
    for x in (-19, -15, -11, 11, 15, 19):
        if x > cx + 5:
            den_coc(k, x, 8, 0, 1)
    for x, z in ((-6, -8), (6, -8), (6, 8)):
        den_coc(k, x, z, 0, 2)
    k.ruong((cx - 3, 1, 0), ts["hang"], "east")
    k.ruong((0, -1, -5), ts["hang"] - 1, "south")
    k.den((cx, 6, 0), xich=1)
    k.den((cx, cao - 6, 0), xich=2)
    k.dat((cx, cao - 5, 0), "nhan")
    k.dat((cx, cao - 4, 0), "sang")
    for x, z in ((0, 3), (R - 5, 8), (-12, 8)):
        k.moc("be", (x, -1 if x == 0 else 1, z))
    k.moc("cua", (0, 1, 10))


# ---------------------------------------------------------------- 4. tháp kim: vành thấp, một kim đá cao vút giữa đảo
def thap_kim(ts, k):
    R, dao, cao = ts["ban_kinh"], ts["dao"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"], 8)
    for x, z in [(0, 0)] + tren_cung(0, R + 0.3):
        r = math.hypot(x, z)
        if r > R - 2:
            ho.dat(x, z, 1 if goc(x, z) % 30 > 8 else 2, "cot")
        elif r > R - 5 or r <= dao or any(tren_dap(x, z, g, 1.0) for g in (0, 90, 180, 270)):
            ho.dat(x, z, 0)
        else:
            ho.nuoc(x, z, sang=(x * 5 + z * 3) % 13 == 0)
    # kim đá: phòng rỗng ở chân, thân thuôn dần, vòng gờ đánh mức nước
    k.tru((0, 1, 0), 4.4, 6, "tuong", day=1.4)
    k.dia((0, 7, 0), 5.3, "cot")
    y = 8
    for r, h in ((3.4, 7), (2.5, 6), (1.6, 5)):
        k.tru((0, y, 0), r, h, "tuong")
        y += h
        k.dia((0, y, 0), r + 0.9, "nhan")
        y += 1
    k.hop((0, y, 0), (0, cao, 0), "cot")
    k.dat((0, cao + 1, 0), "sang")
    k.khoet((-1, 1, 3), (1, 3, 5))
    for yy, r in ((10, 3), (18, 2)):
        for h in NGANG:
            k.dat((HUONG[h][0] * r, yy, HUONG[h][2] * r), "sang")
    k.khoet((-1, 1, R - 2), (1, 3, R))
    cho = []
    for g in (45, 135, 225, 315):
        x, z = round(math.cos(math.radians(g)) * (R - 3.5)), round(math.sin(math.radians(g)) * (R - 3.5))
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                k.dat((x + a, 1, z + b), "nhan")
                k.khoet((x + a, 2, z + b), (x + a, 4, z + b))
        cho.append((x, z))
    ho.giu_nuoc()
    k.giu((-5, 0, -5), (5, 8, R))
    k.lam_cu("north", 0.3, 0.1)
    for g in (20, 160, 250, 290):
        x, z = round(math.cos(math.radians(g)) * (R - 1)), round(math.sin(math.radians(g)) * (R - 1))
        den_coc(k, x, z, 2 if k.co((x, 2, z)) else 1, 3, "song")
    for x in (-2, 2):
        den_coc(k, x, R - 3, 0, 2)
    for x, z in cho:
        sx, sz = (1 if x > 0 else -1), (1 if z > 0 else -1)
        den_coc(k, x + sx, z + sz, 1, 3, "rao")
    k.ruong((0, 1, -3), ts["hang"], "south")
    k.den((0, 7, 0), xich=1)
    x, z = cho[2]
    k.ruong((x - 1, 2, z + 1), ts["hang"] - 1, "south")
    for x, z in cho:
        k.moc("be", (x, 2, z))
    k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 5. máng treo: vòng cung hở trên chân cột, giữa có bãi giữ chỗ
def mang_treo(ts, k):
    R, dao, cao = ts["ban_kinh"], ts["dao"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"], 6)
    san = cao - 2  # lớp sàn máng
    ho_goc, nua = 320, 34
    for x, z in [(0, 0)] + tren_cung(0, R + 0.3):
        r = math.hypot(x, z)
        if dao + 3 < r <= dao + 5 and not any(tren_dap(x, z, g, 1.6) for g in (90, 180, 320)):
            ho.nuoc(x, z, sang=(x + z) % 5 == 0)
        else:
            ho.dat(x, z, 0, "nhan" if r <= dao else "san")
            for y in range(7, cao + 5):
                k.khi((x, y, z))
    vong = tren_cung(R - 7, R + 0.3)
    dap = [320 + nua + (360 - 2 * nua) * (i + 1) / ts["so_ngan"] for i in range(ts["so_ngan"] - 1)]
    for x, z in vong:
        r, g = math.hypot(x, z), goc(x, z)
        if lech(g, ho_goc) < nua:
            continue
        k.dat((x, san - 1, z), "mai")
        if R - 5 < r <= R - 2 and not any(lech(g, t) < 4 for t in dap) and lech(g, ho_goc) > nua + 6:
            k.dat((x, san, z), "water[level=0]")
            ho.nuoc_o.append((x, san, z))
        else:
            k.dat((x, san, z), "nhan" if r > R - 1 or r <= R - 6 else "san")
        if r > R - 0.9 or r <= R - 6:
            k.dat((x, san + 1, z), "cot")
            if (x + z) % 3 == 0:
                k.dat((x, san + 2, z), "rao")
    for i in range(8):
        g = 320 + nua + 8 + (360 - 2 * nua - 16) * i / 7
        x, z = round(math.cos(math.radians(g)) * (R - 3.5)), round(math.sin(math.radians(g)) * (R - 3.5))
        k.hop((x - 1, 1, z - 1), (x + 1, 1, z + 1), "nhan")
        k.hop((x, 2, z - 1), (x, san - 2, z + 1), "cot")
        k.hop((x - 1, 2, z), (x + 1, san - 2, z), "cot")
        k.hop((x - 1, san - 2, z - 1), (x + 1, san - 2, z + 1), "tuong")
    # thang đá đi từ bãi giữa lên máng phía tây, mở cửa vào lan can trong
    ten = k.chon("bac", (0, 0, 0))
    dau = R - 6 - san
    for i in range(san):
        x = -(dau + i)
        for z in (-1, 0, 1):
            if i:
                k.hop((x, 1, z), (x, i, z), "tuong")
            k.dat((x, i + 1, z), f"{ten}[facing=west,half=bottom]")
            k.khoet((x, i + 2, z), (x, i + 4, z))
    k.khoet((-(R - 6), san + 1, -1), (-(R - 6), san + 3, 1))
    ho.giu_nuoc()
    k.giu((-R, 0, -3), (0, cao + 2, 3))
    k.lam_cu("east", 0.35, 0.1)
    # rêu tinh thể rủ dưới bụng máng: dẫn mắt lên chỗ có rương
    for i in range(14):
        g = 320 + nua + 6 + (360 - 2 * nua - 12) * i / 13
        x, z = round(math.cos(math.radians(g)) * (R - 6.5)), round(math.sin(math.radians(g)) * (R - 6.5))
        if k.co((x, san - 1, z)) and not k.co((x, san - 2, z)) and abs(z) > 2:
            k.den((x, san - 1, z), xich=1 + i % 3)
    for g in (45, 135, 225, 315):
        x, z = round(math.cos(math.radians(g)) * (dao + 1)), round(math.sin(math.radians(g)) * (dao + 1))
        h = {45: 4, 135: 5, 225: 7, 315: 3}[g]
        k.hop((x, 1, z), (x, h, z), "cot")
        k.dat((x, h + 1, z), "sang")
    dau_mut = []
    for g in (ho_goc + nua + 3, ho_goc - nua - 3):
        x, z = round(math.cos(math.radians(g)) * (R - 3.5)), round(math.sin(math.radians(g)) * (R - 3.5))
        k.khoet((x, san + 1, z), (x, san + 3, z))
        dau_mut.append((x, z))
    for i, (x, z) in enumerate(dau_mut):
        k.ruong((x, san + 1, z), ts["hang"] - i * 2, huong_gan(-x, -z))
    for g in (100, 200):
        x, z = round(math.cos(math.radians(g)) * (R - 0.4)), round(math.sin(math.radians(g)) * (R - 0.4))
        if k.co((x, san + 1, z)):
            k.den((x, san + 2, z))
    for x in (-2, 2):
        den_coc(k, x, R - 1, 0, 2)
    k.dia((0, 0, 0), 2.5, "nhan")
    k.dat((0, 0, 0), "sang")
    k.moc("be", (0, 1, 0))
    k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 6. năm cánh: năm bể tròn quây quanh sân hoa
def nam_canh(ts, k):
    R, dao, cao = ts["ban_kinh"], ts["dao"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"], 9)
    tam = [(round(math.cos(math.radians(270 + 72 * i)) * (R - 8)), round(math.sin(math.radians(270 + 72 * i)) * (R - 8)), 270 + 72 * i) for i in range(5)]
    o = {}
    for x, z in [(0, 0)] + tren_cung(0, R + 2):
        gan = min(math.hypot(x - a, z - b) for a, b, _ in tam)
        r = math.hypot(x, z)
        if gan <= 8.3:
            o[x, z] = "tuong" if gan > 6.3 else "nuoc" if gan > 2.2 else "dao"
        elif r <= R - 8:
            o[x, z] = "san"
    for x in range(-2, 3):
        for z in range(R - 9, R + 1):
            o[x, z] = "san"
    for a, b, g in tam:  # cửa mỗi cánh quay vào sân
        for x, z in list(o):
            u = (x - a) * -math.cos(math.radians(g)) + (z - b) * -math.sin(math.radians(g))
            v = (z - b) * -math.cos(math.radians(g)) - (x - a) * -math.sin(math.radians(g))
            if 1.5 < u <= 8.6 and abs(v) <= 1.2 and math.hypot(x - a, z - b) <= 8.3:
                o[x, z] = "san"
    for (x, z), loai_o in o.items():
        r = math.hypot(x, z)
        if loai_o == "tuong":
            i = min(range(5), key=lambda i: math.hypot(x - tam[i][0], z - tam[i][1]))
            h = cao - (0, 2, 3, 3, 2)[i]
            ho.dat(x, z, h, "cot")
            if (x + z) % 4 == 0:
                k.dat((x, h + 1, z), "rao")
        elif loai_o == "nuoc":
            ho.nuoc(x, z, sang=(x * 3 + z) % 11 == 0)
        else:
            ho.dat(x, z, 0, "nhan" if r <= dao and r > dao - 1 else "san")
    for a, b, g in tam:
        k.tru((a, 1, b), 0.5, 3, "cot")
        k.den((a, 4, b))
    for x in (-3, 3):
        ho.dat(x, R - 1, 0, "san")
        k.hop((x, 1, R - 1), (x, 6, R - 1), "cot")
    k.hop((-3, 6, R - 1), (3, 6, R - 1), "nhan")
    k.hop((-1, 7, R - 1), (1, 7, R - 1), "cot")
    for x in (-2, 2):
        k.den((x, 6, R - 1), xich=1)
    ho.giu_nuoc()
    k.giu((-3, 0, R - 10), (3, 7, R))
    k.lam_cu("west", 0.45, 0.45)
    for i in (1, 4):
        a, b, g = tam[i]
        k.ruong((a, 1, b + 1), ts["hang"] - (i == 4), "south")
    a, b, g = tam[0]
    k.ruong((a, 1, b - 1), ts["hang"] - 1, "north")
    for x, z in ((4, 4), (-4, 4), (4, -4), (-4, -4)):
        den_coc(k, x, z, 0, 2)
    # hai mảng tường thấp giữa sân làm chỗ núp
    for x in (-3, 3):
        k.hop((x, 1, -1), (x, 2, 1), "tuong")
    for x, z in ((0, 0), (0, 6), (0, -6)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 7. tường xoắn: bờ đá cao dần một vòng, đi được lên đỉnh
def tuong_xoan(ts, k):
    R, dao, cao = ts["ban_kinh"], ts["dao"], ts["cao_vanh"]
    ho = Ho(k, ts["sau"], cao + 3)
    h_o = lambda x, z: 1 + round((cao - 2) * ((goc(x, z) - 100) % 360) / 360)
    dap = (90, 210, 330)
    for x, z in [(0, 0)] + tren_cung(0, R + 0.3):
        r = math.hypot(x, z)
        if r > R - 3:
            h = h_o(x, z)
            ngoai = r > R - 1
            ho.dat(x, z, h + 1 if ngoai else h, "cot" if ngoai else "san")
        elif r > R - 5 or r <= dao or any(tren_dap(x, z, g) for g in dap):
            ho.dat(x, z, 0)
        else:
            ho.nuoc(x, z, sang=(x * 7 + z * 3) % 19 == 0)
    # cửa cống: đường hầm xuyên đầu cao của vòng xoắn, hai trụ canh
    k.khoet((-1, 1, R - 4), (1, 4, R))
    for x in (-4, -3, 3, 4):
        for z in (R - 2, R - 1, R):
            if math.hypot(x, z) <= R + 0.6:
                k.hop((x, 1, z), (x, cao + 3, z), "tuong")
    for x in (-4, 4):
        k.hop((x, cao + 4, R - 2), (x, cao + 5, R - 2), "cot")
    for x in (-3, 3):
        k.den((x, cao + 4, R - 1))
    for y in (7, 11):
        k.hop((-2, y, R - 1), (2, y, R - 1), "cot")
    # hốc dưới đoạn tường cao: chỗ núp giữ rương
    for x, z in tren_cung(R - 3, R - 1):
        if 30 <= goc(x, z) <= 62:
            k.khoet((x, 1, z), (x, 3, z))
    k.khoet((-2, cao - 1, R - 3), (-2, cao + 2, R - 3))
    for g in range(120, 441, 24):  # gân đá chạy dọc mặt trong, mỗi gân một ô sáng, càng lên cao càng nhiều tầng
        x, z = round(math.cos(math.radians(g)) * (R - 3.4)), round(math.sin(math.radians(g)) * (R - 3.4))
        h = h_o(x, z)
        if h < 4 or 30 <= g % 360 <= 110:
            continue
        for y in range(1, h):
            k.dat((x, y, z), "sang" if y % 5 == 3 else "cot")
    ho.giu_nuoc()
    for x, z in tren_cung(R - 3.6, R + 0.3):
        k.giu((x, 0, z), (x, cao + 6, z))
    k.lam_cu("north", 0.4, 0.6)
    for g in (130, 180, 230, 280, 330, 15):
        x, z = round(math.cos(math.radians(g)) * (R - 0.5)), round(math.sin(math.radians(g)) * (R - 0.5))
        h = h_o(x, z) + 1
        if k.co((x, h, z)):
            k.den((x, h + 1, z))
    gx, gz = round(math.cos(math.radians(42)) * (R - 1.6)), round(math.sin(math.radians(42)) * (R - 1.6))
    k.ruong((gx, 1, gz), ts["hang"] - 1, "west")
    x, z = round(math.cos(math.radians(75)) * (R - 2)), round(math.sin(math.radians(75)) * (R - 2))  # rương tốt nhất trên đỉnh tường: phải leo hết vòng
    k.ruong((x, h_o(x, z) + 1, z), ts["hang"], "east")
    for g in (30, 150, 270):
        x, z = round(math.cos(math.radians(g)) * 6), round(math.sin(math.radians(g)) * 6)
        k.hop((x - 1, 1, z), (x, 2, z), "tuong")
        k.dat((x + 1, 1, z), "tuong")
    for x, z in ((3, 3), (-3, 3), (-3, -3), (3, -3)):
        k.moc("be", (x, 1, z))
    k.dat((0, 0, 0), "sang")
    k.moc("cua", (0, 1, R))


DANG = {f.__name__: f for f in (vuong_mien, gieng_bac, mang_dai, thap_kim, mang_treo, nam_canh, tuong_xoan)}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](ts, k)
    return k
