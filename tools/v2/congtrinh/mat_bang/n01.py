"""n01 Gai Đêm: chùm gai đá mọc quanh một lõi, đầu gai có đốm sáng nên đêm xuống vẫn đếm được.

Bảy biến thể khác nhau ở SƠ ĐỒ mọc gai (tham số "dang"):
  toa   gai toả ra bốn phía như cầu gai, lõi vòm thấp ở giữa
  chum  vài gai rất cao chụm đầu lại thành lồng, lõi là bệ đá dưới lồng
  song  gai xếp thành một hàng như sống lưng, hầm chạy dọc dưới chân
  vanh  vành tường tròn đội vương miện gai móc vào trong, lõi là sân trũng
  tru   một gai khổng lồ rỗng ruột, quanh nó là cọc nhỏ
  liem  gai xếp hình lưỡi liềm ôm sân rộng
  xoan  gai cao dần theo đường xoắn ốc dẫn vào giữa
so_gai: số gai lớn; xa: gai vươn xa tâm bao nhiêu; cao: đỉnh gai cao nhất; loi: bán kính lõi (0 là lõi lộ trời); hang: rương tốt nhất."""
import math

from nen import HUONG, Khuon, huong_gan

BIEN_THE = [
    {"dang": "toa", "so_gai": 7, "xa": 22, "cao": 15, "loi": 9, "hang": 3},
    {"dang": "chum", "so_gai": 5, "xa": 15, "cao": 40, "loi": 0, "hang": 4},
    {"dang": "song", "so_gai": 7, "xa": 22, "cao": 30, "loi": 4, "hang": 3},
    {"dang": "vanh", "so_gai": 14, "xa": 16, "cao": 17, "loi": 0, "hang": 2},
    {"dang": "tru", "so_gai": 6, "xa": 19, "cao": 45, "loi": 9, "hang": 3},
    {"dang": "liem", "so_gai": 7, "xa": 22, "cao": 25, "loi": 0, "hang": 3},
    {"dang": "xoan", "so_gai": 8, "xa": 20, "cao": 30, "loi": 0, "hang": 2},
]


# ---------------------------------------------------------------- hình thuần
def cuc(goc, t):
    """Điểm cách tâm t ô theo hướng goc (độ): 0 đông, 90 nam, 270 bắc."""
    return t * math.cos(math.radians(goc)), t * math.sin(math.radians(goc))


def duong_cong(a, m, b, buoc=0.35):
    """Các điểm trên đường cong đi từ a tới b, bị kéo về m (Bezier bậc hai), kèm t từ 0 tới 1."""
    n = max(2, int((math.dist(a, m) + math.dist(m, b)) / buoc))
    for i in range(n + 1):
        t = i / n
        yield t, tuple((1 - t) ** 2 * a[j] + 2 * t * (1 - t) * m[j] + t * t * b[j] for j in range(3))


def noi_o(a, b):
    """Đường ô nối mặt liền nhau từ a tới b, để ngọn gai nghiêng không bị đứt."""
    p = list(a)
    ra = []
    while tuple(p) != b:
        j = max(range(3), key=lambda i: abs(b[i] - p[i]))
        p[j] += 1 if b[j] > p[j] else -1
        ra.append(tuple(p))
    return ra


# ---------------------------------------------------------------- khối
def gai(k, a, m, b, r0, mat_sang=True, thon=0.85):
    """Một gai: gốc a, điểm uốn m, ngọn b, bán kính gốc r0; thon > 1 thì loe chân, nhọn thân. Gai to thì ngoài là "tuong", lưng gân "cot", ngọn "mai"."""
    truoc = None
    for t, c in duong_cong(a, m, b):
        r = r0 * (1 - t) ** thon + 0.2
        vai = "mai" if t > 0.72 else "tuong"
        g = tuple(round(v) for v in c)
        if truoc and g != truoc:
            for q in noi_o(truoc, g):
                if q[1] >= 0:
                    k.dat(q, vai)
        truoc = g
        n = math.ceil(r)
        for x in range(g[0] - n, g[0] + n + 1):
            for y in range(max(0, g[1] - n), g[1] + n + 1):
                for z in range(g[2] - n, g[2] + n + 1):
                    if math.dist((x, y, z), c) <= r:
                        k.dat((x, y, z), "cot" if r > 1.6 and (x * 3 + z * 5) % 11 == 0 else vai)
    k.dat(truoc, "nhan")
    if mat_sang:
        for t, c in duong_cong(a, m, b):
            if t >= 0.8:
                k.dat(tuple(round(v) for v in c), "sang")
                break


def nganh(k, a, m, b, t_ds, dai):
    """Ngạnh nhỏ đâm chéo từ thân gai, xen kẽ trái phải: nhìn xa ra bụi gai chứ không ra cột đá."""
    diem = list(duong_cong(a, m, b))
    for i, t in enumerate(t_ds):
        _, c = diem[int(t * (len(diem) - 1))]
        g = math.atan2(b[2] - a[2], b[0] - a[0]) + math.pi / 2 * (1 if i % 2 else -1)
        dx, dz = math.cos(g) * dai, math.sin(g) * dai
        goc = tuple(round(v) for v in c)
        ngon = (goc[0] + dx, goc[1] + dai * 0.8, goc[2] + dz)
        gai(k, goc, (goc[0] + dx * 0.7, goc[1] + 0.5, goc[2] + dz * 0.7), ngon, 1.1, mat_sang=False)


def nen_dat(k, rx, rz, cao_khi=4):
    """Nền bầu dục mép lởm chởm ở y = 0, trên nó khoét không khí thật để sườn đồi không chen vào."""
    o = []
    for x in range(-rx, rx + 1):
        for z in range(-rz, rz + 1):
            d = math.hypot(x / rx, z / rz)
            if d <= 0.93 + 0.07 * k.hat(x // 2, z // 2, 11):
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, cao_khi, z))
                o.append((x, z))
    return o


def vong_lat(k, r, vai="cot"):
    """Vòng lát sáng màu trên nền, dẫn mắt vào giữa."""
    n = math.ceil(r + 1)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            if abs(math.hypot(x, z) - r) < 0.55:
                k.dat((x, 0, z), vai)


def vom_loi(k, cx, cz, r, cao, cua):
    """Lõi: phòng tròn mái vòm dẹt; cua là các hướng khoét cửa (phía ngoài của cửa)."""
    k.tru((cx, 1, cz), r, cao, "tuong", day=1.3)
    k.vom((cx, cao + 1, cz), r, "mai", day=1.8, cao=0.65)  # dày hơn 1,6 thì đỉnh vòm dẹt mới kín
    k.dia((cx, 0, cz), r, "san")
    for h in cua:
        dx, _, dz = HUONG[h]
        k.cong_vom((cx + dx * r, 1, cz + dz * r), {"north": "south", "south": "north", "east": "west", "west": "east"}[h], 3, 3, 3)


def be_da(k, x, y, z):
    """Bệ kê dưới một điểm việc."""
    k.dat((x, y, z), "nhan")
    k.moc("be", (x, y + 1, z))


def coc_den(k, x, z):
    k.dat((x, 1, z), "rao")
    k.den((x, 2, z))


def duong_vao(k, tu_z):
    """Lối lát từ lõi ra mép nam, hai hàng cọc đèn; trả mốc cửa ở đúng mép khuôn."""
    mep = max(p[2] for p in k.o)
    for z in range(tu_z, mep + 1):
        for x in (-1, 0, 1):
            k.dat((x, 0, z), "cot" if x == 0 and z % 3 == 0 else "san")
            k.khoet((x, 1, z), (x, 3, z))
    for z in range(mep - 1, tu_z, -5):
        for x in (-2, 2):
            k.dat((x, 0, z), "san")
            coc_den(k, x, z)
    k.moc("cua", (0, 1, mep))


def mang_nup(k, x, z, doc):
    """Mảng đá đổ che được một người."""
    for v in (-1, 0, 1):
        q = (x, 1, z + v) if doc else (x + v, 1, z)
        k.dat((q[0], 0, q[2]), "san")
        k.hop(q, (q[0], 1 + (v < 1), q[2]), "tuong")


# ---------------------------------------------------------------- bảy sơ đồ
def toa(k, ts):
    n, R, H, r = ts["so_gai"], ts["xa"], ts["cao"], ts["loi"]
    nen_dat(k, R - 3, R - 3)
    vong_lat(k, r + 3)
    for i in range(n):  # gai dài, ngắn xen nhau; ngọn chĩa xa và thấp để từ xa thấy từng cái một
        g = 90 + 360 * (i + 0.5) / n
        dai = i % 2 == 0
        x0, z0 = cuc(g, r - 1)
        x1, z1 = cuc(g, R if dai else R - 5)
        mx, mz = cuc(g, R * 0.55)
        a, m, b = (round(x0), 2, round(z0)), (mx, H * (0.75 if dai else 1.1), mz), (x1, H * (0.45 if dai else 0.9), z1)
        gai(k, a, m, b, 2.7, thon=1.2)
        if dai:
            nganh(k, a, m, b, (0.55,), 3)
    vom_loi(k, 0, 0, r, 5, ("south", "north"))
    for i in range(5):  # chùm gai dựng đứng trên nóc: dáng cầu gai
        x, z = cuc(270 + 72 * i, 3 if i else 0)
        a = (round(x * 0.8), 10 if i else 11, round(z * 0.8))  # gốc nằm trong lớp mái vòm
        gai(k, a, (x, 15, z), (x * 2.2, H + (8 if not i else 3), z * 2.2), 1.3)
    k.lam_cu("west", 0.2, 0.3)
    be_da(k, 0, 1, 0)
    for x, z in ((-4, 0), (4, 0)):
        k.dat((x, 1, z), "trang_tri")
        k.dat((x, 2, z), "trang_tri")
    k.ruong((0, 1, -r + 3), ts["hang"], "south")
    for x in (-2, 2):
        k.dat((x, 1, -r + 3), "nhan")
        k.den((x, 2, -r + 3))
    k.den((2, 1, 3))
    k.den((-2, 1, 3))
    x, z = cuc(90 + 360 * 4 / n + 360 / n / 2, r + 5)  # rương phụ giấu giữa hai gai
    x, z = round(x), round(z)
    k.khoet((x, 1, z), (x, 3, z))
    k.ruong((x, 1, z), ts["hang"] - 1, huong_gan(-x, -z))
    for g in (25, 155):
        x, z = cuc(g, r + 4)
        mang_nup(k, round(x), round(z), True)
    duong_vao(k, r - 1)


def chum(k, ts):
    n, R, H = ts["so_gai"], ts["xa"], ts["cao"]
    nen_dat(k, R + 4, R + 4)
    vong_lat(k, 8)
    for i in range(n):
        g = 270 + 360 * i / n
        x0, z0 = cuc(g, R)
        mx, mz = cuc(g + 14, R * 1.18)
        x1, z1 = cuc(g + 40, 2.0)
        a, m, b = (round(x0), 0, round(z0)), (mx, H * 0.68, mz), (x1, H - 3 * (i % 2), z1)
        gai(k, a, m, b, 3.4)
        nganh(k, a, m, b, (0.3, 0.5, 0.68), 4)
    # lõi: bệ tròn cao một bậc dưới đỉnh lồng, bậc bốn phía
    ten_bac = k.chon("bac", (0, 0, 0))
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = math.hypot(x, z)
            if d <= 4.5:
                k.dat((x, 1, z), "san")
                k.khoet((x, 2, z), (x, 5, z))
            elif d <= 5.6:
                k.dat((x, 1, z), f"{ten_bac}[facing={huong_gan(-x, -z)},half=bottom]")
    k.dia((0, 1, 0), 1.5, "nhan")
    k.dat((0, 1, 0), "sang")
    k.lam_cu("north", 0.2, 0.7)
    k.moc("be", (0, 2, 0))
    for i in range(n):  # rễ đèn: mỗi chân gai một ngọn, soi lối đi giữa các gai
        x, z = cuc(270 + 360 * i / n, R - 6)
        k.dat((round(x), 0, round(z)), "san")
        coc_den(k, round(x), round(z))
    for hang, g in ((ts["hang"], 270), (2, 198)):  # rương nằm trong hốc ở chân gai
        x, z = cuc(g, R - 4)
        x, z = round(x), round(z)
        k.khoet((x - 1, 1, z - 1), (x + 1, 3, z + 1))
        for dx in (-1, 0, 1):
            k.dat((x + dx, 0, z), "san")
            k.dat((x + dx, 4, z - 1), "mai")
            k.dat((x + dx, 4, z), "mai")
        k.ruong((x, 1, z), hang, huong_gan(-x, -z))
        k.den((x + 1, 4, z), xich=1)
    for x in (-9, 9):
        mang_nup(k, x, 2, True)
    duong_vao(k, 6)


def song(k, ts):
    n, R, H, r = ts["so_gai"], ts["xa"], ts["cao"], ts["loi"]
    nen_dat(k, R + 1, 15)
    for i in range(n):
        x = round(-R + 5 + (2 * R - 10) * i / (n - 1))
        cao = H - abs(i - (n - 1) * 0.65) * 5.5
        a, m, b = (x, 0, -r - 7), (x + 1, cao * 0.85, -r - 6), (x + 8, cao, -r - 11 - (i % 2) * 2)
        gai(k, a, m, b, 2.7)
        nganh(k, a, m, b, (0.45, 0.66), 3)
    # lõi: hầm dài chạy dọc sống gai, ba cửa nam, hai đầu hồi hở làm lối tắt
    x0, x1 = -R + 5, R - 7
    k.phong((x0, 0, -r), (x1, 6, r), "tuong", "san", "mai")
    for x in range(x0, x1 + 1, 6):  # sườn đá nổi trên nóc, nối hầm với hàng gai
        k.hop((x, 7, -r - 6), (x, 7, r), "cot")
        k.hop((x, 1, -r - 6), (x, 6, -r - 6), "cot")
    for x in range(x0 + 4, x1 - 2, 8):
        k.khoet((x - 1, 1, r), (x + 1, 3, r))
    for x in (x0, x1):
        k.khoet((x, 1, -1), (x, 3, 1))
    for x in range(x0 + 2, x1, 6):
        k.cot(x, -r + 1, 1, 5)
        k.cot(x, r - 1, 1, 5)
    for x in range(x0 + 1, x1, 2):
        k.dat((x, 0, 0), "cot")
    k.lam_cu("east", 0.2, 0.2)
    for x in range(x0 + 5, x1 - 1, 7):
        k.den((x, 6, 0), xich=2)
    be_da(k, -1, 1, 0)
    k.ruong((x0 + 1, 1, -2), ts["hang"], "east")
    k.ruong((x1 - 1, 1, 2), 2, "west")
    k.ruong((8, 1, -r + 1), 1, "south")
    for x in (-10, 10):
        mang_nup(k, x, 8, False)
    duong_vao(k, r)


def vanh(k, ts):
    n, R, H = ts["so_gai"], ts["xa"], ts["cao"]
    nen_dat(k, R + 4, R + 4, 6)
    for x in range(-R - 2, R + 3):  # vành tường dày, đỉnh nhấp nhô
        for z in range(-R - 2, R + 3):
            d = math.hypot(x, z)
            if R - 2.2 < d <= R + 1.2:
                for y in range(1, 7 + (d < R) - int(k.hat(x // 3, z // 3, 12) * 2)):
                    k.dat((x, y, z), "tuong")
    for i in range(n):
        g = 90 + 360 * (i + 0.5) / n
        cao = H if i % 2 == 0 else H - 5
        x0, z0 = cuc(g, R - 0.5)
        mx, mz = cuc(g, R + 4)
        x1, z1 = cuc(g, R - (7 if i % 2 == 0 else 4))
        gai(k, (round(x0), 4, round(z0)), (mx, cao, mz), (x1, cao - 1, z1), 2.1)
    # lối vào nam và cửa sau phía bắc làm đường thoát
    for z in range(R - 4, R + 4):
        k.khoet((-1, 1, z), (1, 4, z))
        for x in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    for z in range(-R - 3, -R + 4):
        k.khoet((0, 1, z), (1, 3, z))
        for x in (0, 1):
            k.dat((x, 0, z), "san")
    # lõi: giếng lửa giữa sân, ba bệ gọi quái quanh nó
    vong_lat(k, 9)
    vong_lat(k, 4, "nhan")
    k.lam_cu("east", 0.25, 0.1)
    k.dat((0, 0, 0), "sang")
    for x, z in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        k.dat((x, 0, z), "sang")
    for g in (270, 30, 150):
        x, z = cuc(g, 7)
        be_da(k, round(x), 1, round(z))
    for g in (45, 135, 225, 315):
        x, z = cuc(g, R - 6)
        mang_nup(k, round(x), round(z), g in (45, 225))
    for g in (0, 180, 240, 300):
        x, z = cuc(g, R - 3.6)
        coc_den(k, round(x), round(z))
    for g, hang in ((205, ts["hang"]), (335, 1)):
        x, z = cuc(g, R - 2)
        x, z = round(x), round(z)
        k.khoet((x, 1, z), (x, 3, z))
        k.khoet((x + (1 if x < 0 else -1), 1, z), (x + (1 if x < 0 else -1), 3, z))
        k.dat((x, 0, z), "nhan")
        k.ruong((x, 1, z), hang, huong_gan(-x, -z))
    duong_vao(k, R - 4)


def tru(k, ts):
    n, R, H, r = ts["so_gai"], ts["xa"], ts["cao"], ts["loi"]
    nen_dat(k, R + 2, R + 2)
    vong_lat(k, r + 5)
    gai(k, (0, 0, 0), (0, H * 0.5, 0), (3, H, -2), r + 2, thon=1.35)
    for y, ban in ((13, 10), (24, 8)):  # hai tầng ngạnh lớn
        for i in range(4):
            g = 45 + 90 * i + (45 if y > 13 else 0)
            x0, z0 = cuc(g, 4)
            x1, z1 = cuc(g, ban + 5)
            gai(k, (round(x0), y, round(z0)), (x1 * 0.85, y, z1 * 0.85), (x1, y + 7, z1), 2.0)
    for i in range(n):
        g = 90 + 360 * (i + 0.5) / n
        x0, z0 = cuc(g, R)
        x1, z1 = cuc(g, R + 2)
        gai(k, (round(x0), 0, round(z0)), (x0, 7, z0), (x1, 12 - 3 * (i % 2), z1), 1.8)
    # lõi khoét trong chân gai lớn: phòng tròn trần cao, hai cửa
    k.tru((0, 1, 0), r - 1.5, 7, "tuong", day=0.01)
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            if math.hypot(x, z) <= r - 2:
                k.khoet((x, 1, z), (x, 7, z))
                k.dat((x, 0, z), "san")
                k.dat((x, 8, z), "mai")
    for z in range(r - 4, r + 4):
        k.khoet((-1, 1, z), (1, 3, z))
        for x in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    for x in range(r - 4, r + 4):  # cửa phụ phía đông: lối tắt ra khi bị dồn
        k.khoet((x, 1, -1), (x, 3, 0))
        k.dat((x, 0, -1), "san")
        k.dat((x, 0, 0), "san")
    for g in (45, 135, 225, 315):
        x, z = cuc(g, r - 3.5)
        k.cot(round(x), round(z), 1, 7)
    k.lam_cu("north", 0.15, 0.1)
    k.dia((0, 0, 0), 1.5, "nhan")
    k.den((0, 8, 0), xich=3)
    for x, z in ((-3, 0), (0, -3), (3, 2)):
        k.den((x, 8, z), xich=2)
    k.dat((0, 0, 0), "sang")
    for x, z in ((0, 0), (-4, 1), (3, -3)):
        if x or z:
            be_da(k, x, 1, z)
        else:
            k.moc("be", (0, 1, 0))
    k.ruong((0, 1, -r + 3), ts["hang"], "south")
    k.ruong((-r + 3, 1, -1), 2, "east")
    for x in (-13, 13):
        mang_nup(k, x, 7, True)
    duong_vao(k, r - 2)


def liem(k, ts):
    n, R, H = ts["so_gai"], ts["xa"], ts["cao"]
    nen_dat(k, R, R - 1, 7)
    for x in range(-R, R + 1):  # sống đá hình liềm, cao dần về phía bắc
        for z in range(-R, 7):
            d = math.hypot(x, z)
            trong = math.hypot(x, z - 5)  # tâm lệch: hai mũi liềm mỏng, lưng dày
            if d <= R - 1 and trong > R - 4:
                c = 1 + int(min(5.0, (trong - R + 4) * 1.3))
                for y in range(1, c + 1):
                    k.dat((x, y, z), "san" if y == c else "tuong")
    for i in range(n):
        g = 165 + 210 * i / (n - 1)
        giua = 1 - abs(i - (n - 1) / 2) / ((n - 1) / 2)
        cao = 9 + (H - 9) * giua
        x0, z0 = cuc(g, R - 4)
        mx, mz = cuc(g, R + 1)
        x1, z1 = cuc(g + (8 if g < 270 else -8), R - 11)
        a, m, b = (round(x0), 1, round(z0)), (mx, cao * 1.05, mz), (x1, cao * 0.9, z1)
        gai(k, a, m, b, 2.2 + giua)
        nganh(k, a, m, b, (0.4,), 2 + round(giua * 2))
    vong_lat(k, 9)
    vong_lat(k, 3, "nhan")
    k.lam_cu(("west", "south"), 0.3, 0.6)
    k.dat((0, 0, 0), "sang")
    for x, z in ((-9, -5), (9, -5), (9, 9), (-9, 9)):
        k.khoet((x, 1, z), (x, 3, z))
        k.dat((x, 0, z), "san")
        be_da(k, x, 1, z)
    for x, z, doc in ((-14, 1, True), (14, 1, True), (-4, -10, False), (5, 13, False)):
        mang_nup(k, x, z, doc)
        k.khoet((x + (2 if doc else 0), 1, z + (0 if doc else 2)), (x + (2 if doc else 0), 3, z + (0 if doc else 2)))
    for x, z in ((-13, 9), (13, 9), (0, -11)):
        coc_den(k, x, z)
    # hốc kho ở lưng liềm: đi xuyên từ sân vào
    z_hoc = -R + 6
    for x in range(-2, 3):
        for z in range(z_hoc - 2, z_hoc + 4):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
            if z <= z_hoc:
                k.dat((x, 4, z), "mai")
    k.ruong((0, 1, z_hoc - 2), ts["hang"], "south")
    k.den((-2, 4, z_hoc), xich=1)
    k.den((2, 4, z_hoc), xich=1)
    x, z = -R + 7, 4
    k.khoet((x, 1, z), (x, 4, z))
    k.dat((x, 0, z), "nhan")
    k.ruong((x, 1, z), 2, "east")
    duong_vao(k, 10)


def xoan(k, ts):
    n, R, H = ts["so_gai"], ts["xa"], ts["cao"]
    nen_dat(k, R + 2, R + 2)
    buoc = 450 / n
    diem = []
    for i in range(n):
        g = 135 + buoc * i
        t = R - (R - 7) * i / (n - 1)
        x, z = cuc(g, t)
        cao = 7 + (H - 7) * i / (n - 1)
        diem.append((g, t, x, z, cao))
    for i in range(n - 1):  # tường đổ nối chân gai theo đường xoắn, chừa khe làm lối tắt
        g0, t0 = diem[i][:2]
        for s in range(1, 40):
            if i % 3 == 1 and 14 < s < 26:
                continue
            x, z = cuc(g0 + buoc * s / 40, t0 + (diem[i + 1][1] - t0) * s / 40)
            x, z = round(x), round(z)
            cao = 2 + (k.hat(x, z, 13) < 0.55) + (i > 3)
            for y in range(1, cao + 1):
                k.dat((x, y, z), "tuong")
    for i, (g, t, x, z, cao) in enumerate(diem):
        tx, tz = cuc(g + 30, t)
        a, m, b = (round(x), 0, round(z)), (x, cao * 0.8, z), (tx * 0.88, cao, tz * 0.88)
        gai(k, a, m, b, 1.6 + 1.6 * i / (n - 1), mat_sang=i % 2 == 0)
        if i >= n // 2:
            nganh(k, a, m, b, (0.5,), 3)
    for x in (-1, 0, 1):  # lối vào cắt qua vòng tường ngoài
        for z in range(5, R + 3):
            k.khoet((x, 1, z), (x, 3, z))
            k.dat((x, 0, z), "san")
    k.lam_cu(("east", "north"), 0.5, 0.8)
    vong_lat(k, 4)
    k.dia((0, 0, -1), 1.5, "nhan")
    k.dat((0, 0, 0), "sang")
    # năm đèn: bốn quanh lõi và một ở vòng ngoài, muốn tới hết phải đi theo đường xoắn
    for x, z in ((-4, -2), (4, -2), (-3, 3), (3, 3), (12, -3)):
        k.khoet((x - 1, 1, z), (x + 1, 3, z))
        for dx in (-1, 0, 1):
            k.dat((x + dx, 0, z), "san")
        be_da(k, x, 1, z)
    k.hop((-1, 1, -4), (1, 1, -4), "tuong")
    k.ruong((0, 1, -3), ts["hang"], "south")
    coc_den(k, -2, -3)
    coc_den(k, 2, -3)
    x, z = cuc(200, 11)
    x, z = round(x), round(z)
    k.khoet((x - 1, 1, z - 1), (x + 1, 3, z + 1))
    for dx in (-1, 0, 1):
        k.dat((x + dx, 0, z), "san")
    k.ruong((x, 1, z), 1, huong_gan(-x, -z))
    duong_vao(k, 7)


SO_DO = {"toa": toa, "chum": chum, "song": song, "vanh": vanh, "tru": tru, "liem": liem, "xoan": xoan}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["dang"]](k, ts)
    return k
