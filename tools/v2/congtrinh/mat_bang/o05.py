"""o05 Lò Nung Cổ: thân lò và ống khói. Phòng chính là buồng đốt hoặc sân nung ở tâm, cánh là kho, hốc, lều phơi.

bo_tri đổi hẳn sơ đồ, không chỉ đổi cỡ:
  bon_goc  bốn ống cao ở bốn góc sân, nối nhau bằng cuốn đá
  chom     một chỏm vòm bẹt rất rộng, bốn ống đâm xuyên qua vai vòm, ba cánh ngắn
  rong     lò rồng: đường hầm dài leo dần lên dốc, ống khói ở đầu cao
  to_ong   ba lò tổ ong quanh một sân, mỗi lò một ống phía lưng
  chai     một lò hình cổ chai khổng lồ, hai cánh chái và trụ chống
  vong     lò vòng khuyết một cung, một ống rất cao giữa sân
  xuong    nhà xưởng dài với hàng ống sau lưng, sân nung phía trước, một ống đổ
so_ong: số ống khói; cao_ong: chiều cao ống chính; ban_kinh: nửa bề rộng thân lò; hang: hạng rương tốt nhất."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, huong_gan

BIEN_THE = [
    {"bo_tri": "bon_goc", "so_ong": 4, "cao_ong": 30, "ban_kinh": 17, "hang": 3},
    {"bo_tri": "chom", "so_ong": 4, "cao_ong": 19, "ban_kinh": 18, "hang": 3},
    {"bo_tri": "rong", "so_ong": 2, "cao_ong": 15, "ban_kinh": 5, "hang": 2},
    {"bo_tri": "to_ong", "so_ong": 3, "cao_ong": 22, "ban_kinh": 8, "hang": 2},
    {"bo_tri": "chai", "so_ong": 1, "cao_ong": 40, "ban_kinh": 12, "hang": 4},
    {"bo_tri": "vong", "so_ong": 1, "cao_ong": 38, "ban_kinh": 21, "hang": 3},
    {"bo_tri": "xuong", "so_ong": 5, "cao_ong": 28, "ban_kinh": 22, "hang": 3},
]


# ---------------------------------------------------------------- mảng dùng chung
def tron(cx, cz, r):
    """Các ô (x, z) trong hình tròn."""
    n = math.ceil(r)
    return {(cx + x, cz + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r}


def chu_nhat(x0, x1, z0, z1):
    return {(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)}


def nen(k, o, cao):
    """Lát sàn ở y = 0 và ghi không khí thật bên trên."""
    for x, z in o:
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, cao, z))


def ong(k, cx, cz, r, cao, gay=False):
    """Ống khói rỗng: đai đồng mỗi sáu lớp, miệng loe, đốm lửa gần đỉnh. gay: đỉnh vỡ nham nhở."""
    n = math.ceil(r) + 1
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = math.hypot(x, z)
            if d > r:
                continue
            dinh = cao - int(k.hat(cx + x, cz + z, 71) * 5) if gay else cao
            for y in range(1, dinh + 1):
                if d > r - 1.35:
                    k.dat((cx + x, y, cz + z), "cot" if y % 6 == 0 or y == cao else "tuong")
                else:
                    k.khi((cx + x, y, cz + z))
            k.dat((cx + x, 0, cz + z), "tuong")
    k.dat((cx, 0, cz), "sang")
    if not gay:
        for x, z in tron(cx, cz, r + 0.9) - tron(cx, cz, r - 0.2):
            k.dat((x, cao - 1, z), "mai")
    for h in NGANG:  # ô sáng gần miệng ống: tối trời vẫn đếm được ống từ xa
        dx, _, dz = HUONG[h]
        t = int(r)
        k.dat((cx + dx * t, cao - 3 - (5 if gay else 0), cz + dz * t), "sang")


def cua_lo(k, cx, cz, r, huong):
    """Miệng đốt ở chân ống, quay theo huong."""
    dx, _, dz = HUONG[huong]
    for s in range(1, math.ceil(r) + 1):
        for y in (1, 2):
            k.khoet((cx + dx * s, y, cz + dz * s), (cx + dx * s, y, cz + dz * s))


def be(k, x, y, z):
    """Bệ kê: khối nhấn ở y, mốc nằm ở ô trống ngay trên."""
    k.dat((x, y, z), "nhan")
    k.moc("be", (x, y + 1, z))


def chong_gach(k, x, y, z, cao=2):
    """Chồng gạch mộc đang phơi: chỗ núp."""
    for i in range(cao):
        k.dat((x, y + i, z), "trang_tri" if i else "tuong")


# ---------------------------------------------------------------- bảy sơ đồ
def bon_goc(k, ts):
    R, H, c = ts["ban_kinh"], ts["cao_ong"], 12
    san = tron(0, 0, R + 0.5) | chu_nhat(-3, 3, R - 2, R + 3)
    for sx in (-1, 1):
        for sz in (-1, 1):
            san |= tron(sx * c, sz * c, 4)
    nen(k, san, 9)
    for x, z in san:
        d = math.hypot(x, z)
        if abs(d - 6) < 0.6 or abs(d - 11) < 0.5:
            k.dat((x, 0, z), "nhan")
    k.dat((0, 0, 0), "sang")
    for sx in (-1, 1):
        for sz in (-1, 1):
            ong(k, sx * c, sz * c, 3.2, H if sz < 0 else H - 5)
            cua_lo(k, sx * c, sz * c, 3.2, "west" if sx > 0 else "east")
    # cuốn đá nối từng cặp ống
    for truc, dau in (("x", -c), ("x", c), ("z", -c), ("z", c)):
        truoc = 11
        for t in range(-9, 10):
            y = 11 + round(6 * math.sqrt(max(0, 1 - (t / 10) ** 2)))
            thap, cao = min(y, truoc), max(y, truoc) + 1
            for v in (0, 1):
                w = dau + (v if dau < 0 else -v)
                for yy in range(thap, cao + 1):
                    k.dat((t, yy, w) if truc == "x" else (w, yy, t), "mai" if yy == cao else "tuong")
            truoc = y
        k.den((0, 17, dau) if truc == "x" else (dau, 17, 0), xich=4)
        k.giu((-1, 17, dau), (1, 18, dau)) if truc == "x" else k.giu((dau, 17, -1), (dau, 18, 1))  # đoạn cuốn đang đỡ đèn không được mòn
    # tường thấp giữa các ống: chừa lối ở giữa mỗi cạnh
    for dau in (-13, 13):
        for t in range(-9, 10):
            if abs(t) >= 3:
                k.hop((t, 1, dau), (t, 2 + (abs(t) > 6), dau), "tuong")
                k.hop((dau, 1, t), (dau, 2 + (abs(t) > 6), t), "tuong")
    # hai lều phơi ở cánh đông, tây: mái bằng trên bốn trụ
    for s in (-1, 1):
        for x in (8, 11):
            for z in (-5, 5):
                k.cot(s * x, z, 1, 3)
        k.hop((s * 8, 4, -5), (s * 11, 4, 5), "mai")
        k.den((s * 9, 4, 0), xich=1)
        for z in (-3, 3):
            chong_gach(k, s * 8, 1, z)
    k.ruong((-11, 1, 0), 3, "east")
    k.ruong((11, 1, 0), 2, "west")
    for x, z in ((0, -10), (-10, 3), (10, -3), (0, 10)):
        be(k, x, 1, z)
    for x in (-3, 3):
        k.cot(x, R + 1, 1, 3)
        k.den((x, 4, R + 1))
    k.moc("cua", (0, 1, R + 2))
    k.lam_cu("west", 0.3, 0.2)


def chom(k, ts):
    R, H = ts["ban_kinh"], ts["cao_ong"]
    canh = chu_nhat(-3, 3, R - 2, R + 5) | chu_nhat(-R - 5, -R + 2, -3, 3) | chu_nhat(R - 2, R + 5, -3, 3)
    nen(k, tron(0, 0, R + 0.4) | canh, 6)
    k.vom((0, 1, 0), R, gi="mai", day=1.8, cao=0.62)
    for x, z in tron(0, 0, R + 0.4):
        d = math.hypot(x, z)
        if d > R - 1.8:
            k.hop((x, 1, z), (x, 2, z), "tuong")
        elif abs(d - 7) < 0.6:
            k.dat((x, 0, z), "nhan")
    top = 1 + int(R * 0.62)
    for x, z in tron(0, 0, 4.5):  # miệng trời ở đỉnh chỏm
        k.khoet((x, top - 2, z), (x, top + 1, z))
    for x, z in tron(0, 0, 5.8) - tron(0, 0, 4.5):
        d = math.hypot(x, z)
        y = 1 + int(0.62 * math.sqrt(max(0, R * R - d * d)))
        k.hop((x, y - 1, z), (x, y + 1, z), "cot")
    for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (-1, 1), (1, 1))):
        ong(k, sx * 9, sz * 9, 2.6, H - (i % 2) * 2)
        cua_lo(k, sx * 9, sz * 9, 2.6, "east" if sx < 0 else "west")
    # ba cánh: hầm cuốn ngắn; cánh nam và tây thông ra ngoài, cánh đông là kho kín
    for huong, mo in (("south", True), ("west", True), ("east", False)):
        dx, _, dz = HUONG[huong]
        for s in range(R - 3, R + 6):
            for v in range(-3, 4):
                x, z = dx * s - dz * v, dz * s + dx * v
                cao = 6 if abs(v) <= 1 else 5
                if abs(v) == 3 or (s == R + 5 and not mo):
                    k.hop((x, 1, z), (x, cao - 1, z), "tuong")
                else:
                    k.khoet((x, 1, z), (x, cao - 2, z))
                k.dat((x, cao - 1, z), "mai")
                if abs(v) <= 2:
                    k.dat((x, cao, z), "mai")
        k.den((dx * (R + 2), 5, dz * (R + 2)), xich=1)
    k.ruong((R + 4, 1, 0), 3, "west")
    k.ruong((-R + 2, 1, 4), 2, "east")
    for x, z in ((0, -11), (11, 0), (0, 10), (-10, -1)):
        be(k, x, 1, z)
    for x, z in ((-5, -13), (5, -13), (-13, 6), (13, 6), (-6, 12), (6, 12)):
        chong_gach(k, x, 1, z)
    for g in range(0, 360, 30):  # vòng sáng chìm sát chân vòm: đứng giữa tối vẫn thấy rìa buồng đốt
        k.dat((round(14.5 * math.cos(math.radians(g))), 0, round(14.5 * math.sin(math.radians(g)))), "sang")
    k.moc("cua", (0, 1, R + 4))
    k.lam_cu("north", 0.25, 0.1)


def rong(k, ts):
    W, H = ts["ban_kinh"], ts["cao_ong"]
    san = lambda z: max(0, min(8, (16 - z) // 4))
    nen(k, chu_nhat(-W - 1, W + 1, 19, 23) | chu_nhat(-W - 9, -W - 1, -2, 23) | chu_nhat(W + 1, W + 3, -2, 23), 6)
    for z in range(-20, 21):
        f = san(z)
        suon = z % 6 == 0
        for x in range(-W, W + 1):
            a = abs(x)
            k.hop((x, 0, z), (x, f, z), "tuong")
            if a < W:
                k.dat((x, f, z), "san")
                if san(z + 1) < f:
                    k.dat((x, f, z), f"{k.chon('bac', (0, 0, 0))}[facing=north,half=bottom]")
                k.khoet((x, f + 1, z), (x, f + (4 if a <= W - 2 else 3), z))
            else:
                k.hop((x, f + 1, z), (x, f + 4, z), "tuong")
            if a == W - 1:
                k.hop((x, f + 4, z), (x, f + 5, z), "mai")
            elif a < W - 1:
                k.dat((x, f + 5, z), "mai")
        k.dat((0, f + 6, z), "cot")
        if suon:
            for x in (-W - 1, W + 1):
                if not (x > 0 and -4 <= z <= 12):
                    k.hop((x, 0, z), (x, f + 3, z), "cot")
                    k.dat((x, f + 4, z), "mai")
        if z % 6 == 3:
            k.den((0, f + 5, z), xich=1)
            for x in (-W, W):
                k.khoet((x, f + 2, z), (x, f + 2, z))
    # hai đầu hồi
    for x in range(-W, W + 1):
        k.hop((x, 1, -21), (x, 14, -21), "tuong")
        k.hop((x, 1, 20), (x, 6, 20), "tuong")
    for x in range(-2, 3):
        k.khoet((x, 1, 20), (x, 4 - (abs(x) == 2), 20))
        k.dat((x, 0, 20), "san")
    for s in (-1, 1):
        ong(k, s * (W - 1), -21, 2.4, 8 + H - (0 if s < 0 else 4))
    # cửa hông đông: thang ngoài leo thẳng lên khoang giữa
    for z, y in ((11, 1), (10, 1), (9, 1), (8, 2), (7, 2), (6, 3), (5, 3), (4, 3), (3, 3), (2, 3)):
        for x in (W + 1, W + 2):
            k.hop((x, 0, z), (x, y, z), "tuong")
            k.khoet((x, y + 1, z), (x, y + 3, z))
    for z in (2, 3, 4):
        k.khoet((W, san(z) + 1, z), (W, san(z) + 3, z))
    # cánh tây: lều phơi gạch sát chân lò, có cửa nhìn vào sân trước
    for x in (-W - 8, -W - 2):
        for z in (0, 6, 12):
            k.cot(x, z, 1, 3)
    k.hop((-W - 8, 4, 0), (-W - 2, 4, 12), "mai")
    k.hop((-W - 8, 1, 0), (-W - 2, 3, 0), "tuong")
    for z in (3, 9):
        chong_gach(k, -W - 7, 1, z)
        chong_gach(k, -W - 3, 1, z, 1)
        k.den((-W - 5, 4, z), xich=1)
    k.ruong((-W - 5, 1, 1), 1, "south")
    k.ruong((0, san(-19) + 1, -19), 2, "south")
    for x, z in ((-2, 16), (2, 1), (-2, -13)):
        be(k, x, san(z) + 1, z)
    for x, z in ((2, 9), (-3, -4)):
        chong_gach(k, x, san(z) + 1, z)
    k.moc("cua", (0, 1, 22))
    k.lam_cu("east", 0.2, 0.15)


def to_ong(k, ts):
    R, H = ts["ban_kinh"], ts["cao_ong"]
    lo = ((-13, 0, "east", H - 4), (0, -13, "south", H + 5), (13, 0, "west", H - 8))
    sanh = tron(0, 2, 11) | chu_nhat(-3, 3, 9, 19)
    for x, z, *_ in lo:
        sanh |= tron(x, z, R + 0.5)
    nen(k, sanh, 7)
    for x, z, huong, cao in lo:
        dx, _, dz = HUONG[huong]
        k.vom((x, 1, z), R, gi="mai", day=1.7, cao=1.15)
        for a, b in tron(x, z, R) - tron(x, z, R - 1.7):
            k.hop((a, 1, b), (a, 3, b), "tuong")
        for a, b in tron(x, z, R + 0.6) - tron(x, z, R - 0.4):
            k.dat((a, 3, b), "cot")
        ong(k, x - dx * (R - 1), z - dz * (R - 1), 2.4, cao)
        for s in range(R - 3, R + 2):  # miệng lò nhìn ra sân
            for v in (-2, -1, 0, 1, 2):
                a, b = x + dx * s - dz * v, z + dz * s + dx * v
                k.khoet((a, 1, b), (a, 3 if abs(v) == 2 else 4, b))
                k.dat((a, 0, b), "san")
        for v in (-3, 3):
            k.cot(x + dx * R - dz * v, z + dz * R + dx * v, 1, 4)
            k.den((x + dx * R - dz * v, 5, z + dz * R + dx * v))
        k.den((x, 1 + int((R - 1.7) * 1.15) + 1, z), xich=3)
        be(k, x - dx * 2, 1, z - dz * 2)
    for x, z in ((-6, 9), (6, 9)):
        be(k, x, 1, z)
    # bình gốm chờ hạ xuống huyệt, xếp dọc chân lò
    for x, z in ((-18, -2), (-18, -1), (-16, 4), (-4, -16), (-3, -17), (4, -16), (17, 3), (16, 4), (18, -2)):
        k.dat((x, 1, z), "decorated_pot[facing=south]", {"id": "minecraft:decorated_pot"})
    # tường rào sân, hai chỗ đổ làm lối tắt
    for x in range(-12, 13):
        if abs(x) >= 3 and abs(x) not in (9, 10):
            k.hop((x, 1, 11), (x, 2, 11), "tuong")
            k.dat((x, 0, 11), "san")
    for x in (-3, 3):
        k.cot(x, 17, 1, 4)
        k.hop((x, 5, 17), (x, 5, 17), "nhan")
        k.den((x, 6, 17))
    for x in range(-2, 3):
        k.dat((x, 5, 17), "cot")
    k.ruong((0, 1, -18), 2, "south")
    k.ruong((-18, 1, 2), 1, "east")
    chong_gach(k, -4, 1, 1)
    chong_gach(k, 4, 1, -1)
    k.moc("cua", (0, 1, 19))
    k.lam_cu(("north", "west"), 0.3, 0.3)


def chai(k, ts):
    R, H = ts["ban_kinh"], ts["cao_ong"]

    def r_o(y):
        if y <= 9:
            return R + 0.3
        if y <= 24:
            t = (y - 9) / 15
            return R + 0.3 - (R - 5) * (3 * t * t - 2 * t * t * t)
        return 5.3 if y < H - 4 else 5.3 - (y - H + 4) * 0.1

    ngoai = chu_nhat(-R - 7, -R + 2, -4, 4) | chu_nhat(R - 2, R + 7, -4, 4)
    cua = chu_nhat(-2, 2, R - 2, R + 4) | chu_nhat(-2, 2, -R - 4, -R + 2)
    nen(k, tron(0, 0, R + 0.4) | ngoai | cua, 7)
    for y in range(1, H + 1):
        ro = r_o(y)
        trong = r_o(min(H, y + 1)) - 1.8
        for x, z in tron(0, 0, ro):
            if math.hypot(x, z) > trong:
                k.dat((x, y, z), "cot" if y in (9, 10, 24, H) else "tuong")
            else:
                k.khi((x, y, z))
    for x, z in tron(0, 0, 6.6) - tron(0, 0, 5.4):
        k.dat((x, H - 1, z), "mai")
    # tám trụ chống ngoài thân
    for i in range(8):
        g = math.radians(22.5 + 45 * i)
        for t, cao in ((R + 1, 10), (R + 2, 7), (R + 3, 4)):
            x, z = round(math.cos(g) * t), round(math.sin(g) * t)
            for a, b in ((x, z), (x - (1 if x > 0 else -1), z), (x, z - (1 if z > 0 else -1))):
                k.hop((a, 0, b), (a, cao, b), "mai")
    # ô sáng chạy quanh thân
    for y, buoc in ((4, 45), (16, 60), (30, 90)):
        t = r_o(y) - 1
        for g in range(0, 360, buoc):
            x, z = round(math.cos(math.radians(g)) * t), round(math.sin(math.radians(g)) * t)
            k.dat((x, y, z), "sang")
    # cửa trước và cửa sau
    for z0, z1 in ((R - 3, R + 2), (-R - 2, -R + 3)):
        for z in range(z0, z1 + 1):
            for x in (-2, -1, 0, 1, 2):
                k.khoet((x, 1, z), (x, 4 if abs(x) < 2 else 3, z))
                k.dat((x, 0, z), "san")
    # hai cánh chái: kho củi dựa lưng vào thân lò
    for s in (-1, 1):
        for x in range(R - 1, R + 8):
            cao = 7 - (x - R + 1) // 3
            for z in range(-4, 5):
                if abs(z) == 4 or x == R + 7:
                    k.hop((s * x, 1, z), (s * x, cao - 1, z), "cot" if abs(z) == 4 and x == R + 7 else "tuong")
                else:
                    k.khoet((s * x, 1, z), (s * x, cao - 1, z))
                k.dat((s * x, cao, z), "mai")
                if (x - R + 1) % 3 == 2:
                    k.dat((s * x, cao - 1, z), "mai")
        for x in range(R - 3, R + 1):
            k.khoet((s * x, 1, -1), (s * x, 3, 1))
        k.den((s * (R + 3), 6, 0), xich=1)
        chong_gach(k, s * (R + 2), 1, 2)
        chong_gach(k, s * (R + 4), 1, -2)
    k.ruong((-R - 6, 1, 0), 4, "east")
    k.ruong((R + 6, 1, 0), 3, "west")
    for x, z in tron(0, 0, 4.4) - tron(0, 0, 3.4):
        k.dat((x, 0, z), "nhan")
    k.dat((0, 0, 0), "sang")
    for x, z in ((-7, -5), (7, -5), (-7, 5), (7, 5)):
        chong_gach(k, x, 1, z, 3)
        k.den((x, 4, z))
    k.moc("be", (0, 1, 0))
    k.moc("cua", (0, 1, R + 3))
    k.lam_cu("north", 0.2, 0.1)


def vong(k, ts):
    R, H = ts["ban_kinh"], ts["cao_ong"]
    r0 = R - 9
    nen(k, tron(0, 0, R + 0.4) | chu_nhat(-2, 2, R, R + 2), 7)
    khuyet = lambda x, z: abs((math.degrees(math.atan2(z, x)) - 315 + 180) % 360 - 180)
    goc = lambda x, z, moi, nua: abs((math.degrees(math.atan2(z, x)) + moi / 2) % moi - moi / 2) * math.radians(1) * math.hypot(x, z) <= nua
    for x, z in tron(0, 0, R + 0.4) - tron(0, 0, r0):
        d, lech = math.hypot(x, z), khuyet(x, z)
        ngoai, trong = d > R - 1.4, d <= r0 + 1.4
        if lech < 34:  # cung đã sập: còn chân tường lởm chởm
            if (ngoai or trong) and lech > 16:
                k.hop((x, 1, z), (x, 1 + int(k.hat(x, z, 81) * 3), z), "tuong")
            elif k.hat(x, z, 82) < 0.08:
                k.dat((x, 1, z), "trang_tri")
            continue
        if ngoai or trong:
            k.hop((x, 1, z), (x, 5, z), "tuong")
            if goc(x, z, 30 if ngoai else 45, 1.5):
                k.khoet((x, 1, z), (x, 3, z))
            elif ngoai and goc(x - 0, z, 30, 2.6):
                k.hop((x, 1, z), (x, 5, z), "cot")
        k.dat((x, 6, z), "mai")
        if r0 + 2.6 < d <= R - 2.6:
            k.dat((x, 7, z), "mai")
        elif ngoai:
            k.dat((x, 7, z), "cot" if goc(x, z, 15, 0.8) else "mai")
    for g in (90, 180, 270, 30, 135, 225):
        t = (R + r0) / 2
        k.den((round(math.cos(math.radians(g)) * t), 6, round(math.sin(math.radians(g)) * t)), xich=1)
    ong(k, 0, 0, 4.3, H)
    cua_lo(k, 0, 0, 4.3, "south")
    # ba máng khói trên cao nối vòng lò vào ống giữa
    for huong in ("west", "north", "south"):
        dx, _, dz = HUONG[huong]
        for s in range(4, r0 + 3):
            for v in (-1, 0, 1):
                a, b = dx * s - dz * v, dz * s + dx * v
                k.hop((a, 7, b), (a, 7 + (v != 0), b), "cot" if v else "tuong")
    for x, z in ((-6, 5), (6, 5), (0, -8)):
        be(k, x, 1, z)
    t = (R + r0) // 2
    k.ruong((-t, 1, 0), 3, "east")
    k.ruong((0, 1, -t), 2, "south")
    for g in (60, 120, 205, 250):
        x, z = round(math.cos(math.radians(g)) * t), round(math.sin(math.radians(g)) * t)
        chong_gach(k, x, 1, z)
    k.moc("cua", (0, 1, R + 1))
    k.lam_cu("east", 0.25, 0.1)


def xuong(k, ts):
    W, H = ts["ban_kinh"], ts["cao_ong"]
    nen(k, chu_nhat(-W, W, -20, -8) | chu_nhat(-W + 2, W - 2, -8, 19) | chu_nhat(-3, 3, 19, 23), 7)
    # xưởng: tường sau kín, mặt trước là dãy cửa cuốn
    for x in range(-W, W + 1):
        for z in range(-19, -7):
            if x in (-W, W) or z == -19:
                k.hop((x, 1, z), (x, 6, z), "tuong")
            elif z == -8:
                k.hop((x, 1, z), (x, 6, z), "tuong")
                pha = (x + W) % 8
                if pha == 0:
                    k.hop((x, 1, z), (x, 6, z), "cot")
                elif 2 <= pha <= 6:
                    k.khoet((x, 1, z), (x, 4 if 3 <= pha <= 5 else 3, z))
            else:
                k.khoet((x, 1, z), (x, 6, z))
    k.mai_doc((-W, 0, -20), (W, 0, -7), 7, truc="x")
    # hàng ống sau lưng, cao thấp so le
    for i in range(ts["so_ong"]):
        x = -18 + 9 * i
        ong(k, x, -20, 2.6, H - (0, 9, 3, 11, 6)[i])
        cua_lo(k, x, -20, 2.6, "south")
    for x in (-14, -5, 4, 13):
        k.den((x, 10, -11), xich=3)
        k.giu((x, 10, -11), (x, 11, -11))
        chong_gach(k, x, 1, -15)
    # kè thấp quanh sân nung, khuyết hai bên làm lối tắt
    for z in range(-7, 20):
        for x in (-W + 2, W - 2):
            if z not in (2, 3, 4):
                k.hop((x, 1, z), (x, 2, z), "tuong")
                if z % 6 == 0:
                    k.cot(x, z, 1, 4)
                    k.den((x, 5, z))
    for x in range(-W + 2, W - 1):
        if abs(x) >= 4:
            k.hop((x, 1, 19), (x, 2, 19), "tuong")
    for x in (-4, 4):
        k.cot(x, 19, 1, 5)
        k.den((x, 6, 19))
    # ống đổ nằm ngang sân, chui qua được
    for z in (-2, -1, 0, 1, 2, 3, 4, 7, 8, 9, 10, 11, 12):  # gãy đôi ở giữa: khe hở là lối tắt
        for v in range(-3, 4):
            for y in range(0, 6):
                d = math.hypot(v, y - 2)
                if d > 2.9:
                    continue
                if d > 1.45:
                    if z < 12 or k.hat(v, y, 91) < 0.6:
                        k.dat((14 + v, y, z), "cot" if z % 5 == 0 or z == -2 else "tuong")
                elif y:
                    k.khi((14 + v, y, z))
        k.dat((14, 0, z), "san")
    for v in range(-4, 5):  # miệng loe của ống: nhìn là biết ống khói đổ chứ không phải đường hầm
        for y in range(0, 7):
            if 2.9 < math.hypot(v, y - 2) <= 3.9:
                k.dat((14 + v, y, -2), "mai")
    for x, z in ((12, 5), (13, 5), (17, 6), (16, 5), (11, 6)):
        k.dat((x, 1, z), "tuong")
    for x, z in tron(16, 16, 2.4):
        if k.hat(x, z, 92) < 0.7:
            k.hop((x, 1, z), (x, 1 + int(k.hat(x, z, 93) * 2), z), "tuong")
    for x, z in tron(0, 5, 7.6) - tron(0, 5, 6.6):
        k.dat((x, 0, z), "nhan")
    k.dat((0, 0, 5), "sang")
    for x, z in ((-10, -2), (8, -2), (-10, 12), (7, 12)):
        be(k, x, 1, z)
    for x, z in ((-15, 4), (-14, 4), (-4, -2), (5, 15), (-6, 15)):
        chong_gach(k, x, 1, z)
    k.ruong((-W + 2, 1, -14), 3, "east")
    k.ruong((W - 2, 1, -14), 2, "west")
    k.moc("cua", (0, 1, 21))
    k.lam_cu("south", 0.25, 0.3)


SO_DO = {f.__name__: f for f in (bon_goc, chom, rong, to_ong, chai, vong, xuong)}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["bo_tri"]](k, ts)
    return k
