"""d08 Hầm Chép Sử: cửa xuống, hành lang nửa chìm, hốc chép sử hai bên. Mỗi biến thể là một SƠ ĐỒ riêng (xoắn, chùm ba nhánh, ngoằn ngoèo,
răng lược, vòng tám cạnh, lối thẳng dẫn vào tháp chuông, chữ U) cộng một khối cao riêng để nhận ra từ xa.

Cách dựng: sơ đồ là một tập CỘT RUỘT (x, z) -> (lớp sàn, lớp khí cao nhất, có trần không). Tường là tám ô kề của ruột, tự mọc đủ cao để kín,
nên đổi sơ đồ không bao giờ để hở. Sàn hành lang ở y = -3, người đi ở y = -2, mái nhô khỏi mặt đất hai lớp: nhìn từ xa đọc được đường hầm."""
from nen import HUONG, NGUOC, Khuon

DAY = -3  # lớp sàn hành lang
TRAN = 0  # lớp khí cao nhất của hành lang

# so_do: hình bao; khuc_gay: số lần hành lang đổi hướng (răng lược: số răng); hoc: số hốc chép sử; hang: hạng rương tốt nhất, trùng "hang_ruong".
BIEN_THE = [
    {"so_do": "xoan", "khuc_gay": 7, "hoc": 4, "thap": 16, "hang": 2},
    {"so_do": "chum", "khuc_gay": 2, "hoc": 4, "thap": 0, "hang": 2},
    {"so_do": "ngoan_ngoeo", "khuc_gay": 10, "hoc": 5, "thap": 11, "hang": 3},
    {"so_do": "luoc", "khuc_gay": 4, "hoc": 6, "thap": 13, "hang": 2},
    {"so_do": "vong", "khuc_gay": 8, "hoc": 4, "thap": 10, "hang": 2},
    {"so_do": "thap_chuong", "khuc_gay": 0, "hoc": 6, "thap": 23, "hang": 3},
    {"so_do": "chu_u", "khuc_gay": 2, "hoc": 4, "thap": 9, "hang": 3},
]


def doan(a, b):
    """Các ô tâm trên đoạn thẳng (hoặc chéo 45 độ) từ a tới b, kể cả hai đầu."""
    n = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
    return [(a[0] + round((b[0] - a[0]) * i / n), a[1] + round((b[1] - a[1]) * i / n)) for i in range(n + 1)]


class SoDo:
    """Phần thuần toán: cột ruột và đường tâm của hành lang, chưa đụng tới khối."""

    def __init__(self):
        self.ruot = {}  # (x, z) -> (lớp sàn, lớp khí cao nhất, có trần)
        self.tam = []   # các ô đường tâm, theo thứ tự đi
        self.goc = []   # chỗ hành lang đổi hướng
        self.hoc = []   # (x, z, hướng ra hốc) ứng viên, theo thứ tự ưu tiên

    def o(self, x, z, cao=TRAN, san=DAY, tran=True):
        cu = self.ruot.get((x, z))
        if cu:
            cao, tran, san = max(cao, cu[1]), tran and cu[2], min(san, cu[0])
        self.ruot[(x, z)] = (san, cao, tran)

    def loi(self, diem, goc=True):
        """Hành lang rộng ba ô qua các điểm."""
        for a, b in zip(diem, diem[1:]):
            for x, z in doan(a, b):
                self.tam.append((x, z))
                for dx in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        self.o(x + dx, z + dz)
        if goc:
            self.goc += diem[1:-1]

    def phong(self, x0, z0, x1, z1, cao, tran=True):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                self.o(x, z, cao, tran=tran)

    def tron(self, cx, cz, r, cao, tran=True):
        for x in range(-int(r), int(r) + 1):
            for z in range(-int(r), int(r) + 1):
                if x * x + z * z <= r * r:
                    self.o(cx + x, cz + z, cao, tran=tran)

    def tat(self, a, b, cao=-1):
        """Lối tắt hẹp một ô: chỗ tường đổ, chui qua được."""
        for x, z in doan(a, b):
            if (x, z) not in self.ruot:
                self.o(x, z, cao)


def so_do(ts):
    """Sơ đồ của một biến thể -> (SoDo, điểm chân cầu thang)."""
    s, ten, n = SoDo(), ts["so_do"], ts["khuc_gay"]
    if ten == "xoan":
        d = [(-14, 14), (-14, -14), (14, -14), (14, 10), (-8, 10), (-8, -8), (8, -8), (8, 4), (0, 4)][:n + 2]
        s.loi(d)
        s.phong(-4, -4, 4, 2, 1)
        s.tat((-12, 0), (-10, 0))
        s.hoc = [(-14, 6, "west"), (0, -14, "north"), (14, -4, "east"), (-14, -6, "west"), (6, -14, "north")]
        dau = d[0]
    elif ten == "chum":
        s.loi([(0, 14), (0, 0), (0, -16)], goc=False)
        s.loi([(0, 0), (-16, 0)], goc=False)
        s.loi([(0, 0), (16, 0)], goc=False)
        s.loi([(13, 0), (13, -13), (0, -13)][:n + 1])
        s.tron(0, 0, 6, 2, tran=False)
        for x, z in ((0, -17), (-17, 0), (17, 0)):
            s.tron(x, z, 3.5, 1)
        s.hoc = [(-10, 0, "north"), (-10, 0, "south"), (0, 10, "west"), (8, 0, "south"), (0, 10, "east")]
        dau = (0, 14)
    elif ten == "ngoan_ngoeo":
        d = [(8, 17)]
        x, z = 8, 17
        for i in range(n + 1):
            if i % 2 == 0:
                x = -x
            else:
                z -= 7
            d.append((x, z))
        s.loi(d)
        s.tat((0, 12), (0, 8))
        s.tat((-4, -2), (-4, -6))
        s.hoc = [(-8, 14, "west"), (8, 7, "east"), (-8, 0, "west"), (8, -7, "east"), (-8, -14, "west"), (0, -18, "north")]
        dau = d[0]
    elif ten == "luoc":
        s.loi([(-12, 17), (-12, -18)], goc=False)
        for i in range(n):
            z, dai = -18 + 10 * i, (16, 10, 20, 13)[i]
            s.loi([(-12, z), (-12 + dai, z)], goc=False)
            s.goc.append((-12, z))
        s.hoc = [(-12, 7, "west"), (-12, -3, "west"), (-5, -18, "south"), (-4, -8, "south"), (-2, 2, "north"), (-6, 12, "south"), (-12, -13, "west")]
        dau = (-12, 17)
    elif ten == "vong":
        d = [(0, 16), (-7, 16), (-15, 8), (-15, -6), (-7, -14), (7, -14), (15, -6), (15, 8), (7, 16), (0, 16)]
        s.loi(d)
        s.phong(-9, -8, 9, 10, 0, tran=False)
        s.tat((-13, 1), (-10, 1))
        s.tat((13, 1), (10, 1))
        s.hoc = [(-15, -3, "west"), (15, -3, "east"), (0, -14, "north"), (-15, 5, "west"), (15, 5, "east")]
        dau = (0, 16)
    elif ten == "thap_chuong":
        s.loi([(0, 17), (0, -9)], goc=False)
        s.tron(0, -15, 6.5, 8)
        s.hoc = [(0, z, h) for z in (10, 3, -4) for h in ("west", "east")]
        dau = (0, 17)
    else:  # chu_u
        s.loi([(-14, 14), (-14, -14), (14, -14), (14, 14)])
        s.phong(-9, -9, 9, 15, 0, tran=False)
        s.tat((-12, 4), (-10, 4))
        s.tat((12, 4), (10, 4))
        s.tat((0, -12), (0, -10))
        s.hoc = [(-14, -5, "west"), (14, -5, "east"), (-7, -14, "north"), (7, -14, "north"), (-14, 5, "west")]
        dau = (-14, 14)
    s.hoc = s.hoc[:ts["hoc"]]
    return s, dau


def o_hoc(x, z, huong):
    """Hai ô ruột của một hốc, từ mép hành lang vào sâu."""
    dx, _, dz = HUONG[huong]
    return [(x + dx * i, z + dz * i) for i in (2, 3)]


def dung(ts, vung, r):
    k = Khuon(vung, r)
    s, (sx, sz) = so_do(ts)
    cua = (sx, sz + 4)
    for x, z, h in s.hoc:
        for i, (a, b) in enumerate(o_hoc(x, z, h)):
            s.o(a, b, -1)
    # cầu thang: ba bậc từ mặt đất xuống, rộng ba ô; trần nhà cửa cao để nhảy lên được
    for i in range(1, 5):
        san = DAY + i - 1 if i < 4 else 0
        for v in (-1, 0, 1):
            s.ruot[(sx + v, sz + i)] = (min(0, san), 3, True)
    dung_vo(k, s, cua)

    tren_mai(k, s, ts)
    k.giu((sx - 3, DAY, sz - 1), (sx + 3, 8, cua[1]))
    k.lam_cu("west", muc=0.3, reu=0.6)

    ten_bac = k.chon("bac", (0, 0, 0))
    for i, y in ((1, -2), (2, -1), (3, 0)):
        for v in (-1, 0, 1):
            k.dat((sx + v, y, sz + i), f"{ten_bac}[facing=south,half=bottom]")
    # nhà cửa: hai trụ và xà ngang, đèn hai bên, là cái đầu tiên mắt người bắt được
    for v in (-2, 2):
        k.cot(sx + v, cua[1], DAY, 5)
        k.den((sx + v, 6, cua[1]))
    k.hop((sx - 1, 4, cua[1]), (sx + 1, 4, cua[1]), "nhan")

    den_loi(k, s)
    do_hoc(k, s, ts)
    viec(k, s, ts)
    k.moc("cua", (sx, 1, cua[1]))
    return k


def dung_vo(k, s, cua):
    """Đổ sàn, khoét ruột, lợp trần, dựng tường quanh."""
    tuong = {}
    for (x, z), (san, cao, tran) in s.ruot.items():
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                q = (x + dx, z + dz)
                if q not in s.ruot and q[1] <= cua[1]:
                    tuong[q] = max(tuong.get(q, -9), cao + 1)
    for (x, z), dinh in sorted(tuong.items()):
        for y in range(DAY, dinh + 1):
            k.dat((x, y, z), "mai" if y == dinh and y > 0 else "tuong")
    for (x, z), (san, cao, tran) in sorted(s.ruot.items()):
        for y in range(DAY, san):
            k.dat((x, y, z), "tuong")
        k.dat((x, san, z), "san")
        k.khoet((x, san + 1, z), (x, cao, z))
        if tran:
            k.dat((x, cao + 1, z), "mai")
            ke = max(s.ruot.get((x + dx, z + dz), (0, cao, 0))[1] for dx in (-1, 0, 1) for dz in (-1, 0, 1))
            for y in range(cao + 2, ke + 2):  # ô thấp kề phòng cao: bịt khe phía trên
                k.dat((x, y, z), "tuong")
            k.giu((x, cao + 1, z), (x, cao + 1, z))


def den_loi(k, s):
    """Đèn treo cách đều dọc đường tâm: đi theo đèn là không lạc."""
    da = []
    for x, z in s.tam:
        cot = s.ruot.get((x, z))
        if cot and cot[2] and cot[1] == TRAN and all(abs(x - a) + abs(z - b) >= 7 for a, b in da) and k.dac((x, TRAN + 1, z)):
            da.append((x, z))
            k.den((x, TRAN + 1, z), xich=1)


def do_hoc(k, s, ts):
    """Kệ sách cuối hốc, đèn trên kệ; rương đặt ở hốc xa cửa nhất và một hốc giữa đường."""
    xa = sorted(range(len(s.hoc)), key=lambda i: s.hoc[i][1])
    ruong = {xa[0]: ts["hang"]}
    if len(xa) > 2:
        ruong[xa[len(xa) // 2]] = ts["hang"] - 1
    for i, (x, z, h) in enumerate(s.hoc):
        gan, sau = o_hoc(x, z, h)
        if i in ruong:
            k.ruong((sau[0], DAY + 1, sau[1]), ruong[i], NGUOC[h])
        else:  # kệ sách dựng trong lòng hốc, không ăn vào tường: nhìn từ ngoài vẫn là tường đá
            k.dat((sau[0], DAY + 1, sau[1]), "bookshelf")
            k.den((sau[0], DAY + 2, sau[1]))


def tru_dac(k, x, z, y0, y1, nua, gi="tuong"):
    k.hop((x - nua, y0, z - nua), (x + nua, y1, z + nua), gi)


def tren_mai(k, s, ts):
    """Khối cao trên mái: mỗi sơ đồ một dáng riêng, cộng sống mái chạy theo đường hầm."""
    ten, cao = ts["so_do"], ts["thap"]
    for x, z in s.tam:
        cot = s.ruot.get((x, z))
        if cot and cot[2] and cot[1] == TRAN:
            k.dat((x, TRAN + 2, z), "phien")
    if ten == "xoan":  # bia nhọn giữa vòng xoắn
        tru_dac(k, 0, -1, 3, 4, 2, "tuong")
        tru_dac(k, 0, -1, 5, cao - 6, 1, "tuong")
        k.cot(0, -1, cao - 5, cao)
        k.dat((0, cao + 1, -1), "sang")
        for x, z in ((-2, -3), (2, -3), (-2, 1), (2, 1)):
            k.cot(x, z, 5, 6)
    elif ten == "chum":  # vòm lớn giữa, ba chỏm nhỏ ở đầu nhánh
        k.vom((0, 3, 0), 7.4, "mai")
        k.dat((0, 11, 0), "sang")
        k.cot(0, 0, 12, 13, "rao")
        k.den((0, 10, 0), xich=1)
        for x, z in ((0, -17), (-17, 0), (17, 0)):
            k.vom((x, 3, z), 3.6, "mai", ruot=False)
            k.dat((x, 7, z), "nhan")
    elif ten == "ngoan_ngoeo":  # vòm rễ bắc qua các khúc quanh, cổ thụ ở cuối hầm
        for i, (x, z) in enumerate(s.goc):
            if i % 3:
                continue
            for v in (-2, 2):
                k.cot(x + v, z, TRAN + 2, 4)
            k.hop((x - 1, 4, z), (x + 1, 4, z), "cot")
        x, z = s.tam[-1]
        k.cot(x, z, 2, cao)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            k.cot(x + dx, z + dz, 2, 4)
        k.vom((x, cao - 2, z), 4.5, "mangrove_leaves", ruot=False)
        k.hop((x - 3, cao - 2, z), (x + 3, cao - 2, z), "cot")
        k.hop((x, cao - 2, z - 3), (x, cao - 2, z + 3), "cot")
    elif ten == "luoc":  # ống khói đồng cao thấp ở đầu mỗi răng
        for i in range(ts["khuc_gay"]):
            x, z, h = -12 + (16, 10, 20, 13)[i], -18 + 10 * i, (cao, cao - 5, cao - 2, cao - 7)[i]
            tru_dac(k, x, z, 2, 3, 1)
            k.cot(x, z, 4, h, "tuong")
            k.dat((x, h + 1, z), "nhan")
            k.den((x, h + 2, z))
        k.cot(-12, -18, 2, 5)
    elif ten == "vong":  # bia đá cao giữa sân lộ thiên, tám cọc nhọn trên vành
        k.hop((-2, DAY + 1, -1), (2, cao - 3, -1), "tuong")
        k.hop((-1, cao - 2, -1), (1, cao - 1, -1), "tuong")
        k.dat((0, cao, -1), "sang")
        for x, z in s.goc:
            k.cot(x, z, TRAN + 2, 6)
            k.den((x, 7, z))
    elif ten == "thap_chuong":  # gác chuông trên phòng tròn, trụ chống dọc lối thẳng
        cz = -15
        for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
            k.cot(x, cz + z, 10, cao - 8)
        k.tru((0, cao - 7, cz), 6.2, 1, "tuong")
        k.hop((-4, cao - 6, cz), (4, cao - 6, cz), "cot")
        k.dat((0, cao - 7, cz), "sang")
        k.dat((0, cao - 3, cz), "bell[attachment=ceiling,facing=north]", {"id": "minecraft:bell"})
        for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
            k.cot(x, cz + z, cao - 6, cao - 2)
        k.tru((0, cao - 2, cz), 6.2, 1, "mai")
        k.mai_non((0, cao - 1, cz), 5.5, 7)
        for y in (3, 4):  # cửa sổ chấn song ở ba mặt tháp: ánh đèn trong lòng tháp hắt ra, đêm cũng thấy
            for x, z in ((-7, cz), (7, cz), (0, cz - 7)):
                if k.co((x, y, z)):
                    k.dat((x, y, z), "iron_bars")
        for x, z in ((-5, cz), (5, cz), (0, cz - 5)):
            k.den((x, 9, z), xich=1)
        for z in (13, 6, -1):
            for v in (-3, 3):
                k.cot(v, z, DAY, 4)
                k.dat((v, 5, z), "rao")
    else:  # hai tháp canh ở đầu chữ U, lan can quanh sân
        for x in (-14, 14):
            z = 14 if x > 0 else -14
            tru_dac(k, x, z, 2, 3, 2)
            tru_dac(k, x, z, 4, cao - 2, 1)
            k.tru((x, cao - 1, z), 2.9, 1, "mai")
            k.den((x, cao, z))
        tru_dac(k, 14, -14, 2, 5, 1)
        k.den((14, 6, -14))
        for x in range(-10, 11):
            if x % 3:
                k.dat((x, 2, -10), "rao")


def viec(k, s, ts):
    """Điểm việc của từng kiểu, đặt ở ô đi bộ tới được; bệ, bia rải theo đường đi."""
    y, ten = DAY + 1, ts["so_do"]
    be, bia = {
        "xoan": ([(-15, -15), (15, -15), (15, 11), (-9, -9), (3, -3)], []),
        "chum": ([(0, -19), (-19, 0), (19, 0), (3, 3)], []),
        "ngoan_ngoeo": ([(-9, 18), (9, 9), (-9, 2), (9, -5), (-9, -12)], []),
        "luoc": ([], [(3, -19), (-3, -9), (7, 1), (0, 11)]),
        "vong": ([], [(0, 1), (0, -15), (-16, 0), (16, 0)]),
        "thap_chuong": ([(0, -18)], []),
        "chu_u": ([(0, -2), (-6, 9), (6, 9)], []),
    }[ten]
    for x, z in be:
        k.moc("be", (x, y, z))
    for x, z in bia:
        k.moc("bia", (x, y, z))
    if ten == "thap_chuong":  # bục chờ trong lòng tháp và hai tảng đổ để nấp
        for x in (-3, 3):
            k.hop((x, y, -13), (x, y + 1, -13), "nhan")
            k.den((x, y + 2, -13))
    elif ten == "vong" or ten == "chu_u":  # sân lộ thiên: cột thấp để nấp, đèn góc
        for x, z in ((-5, 5), (5, 5), (-5, -5), (5, -5)) if ten == "vong" else ((-5, -5), (5, -5), (-4, 4), (4, 4)):
            if not k.co((x, y, z)):
                k.hop((x, y, z), (x, y + 1, z), "trang_tri" if ten == "chu_u" else "tuong")
        for x, z in ((-9, -8), (9, -8), (-9, 10), (9, 10)):
            if not k.co((x, y, z)):
                k.dat((x, y, z), "nhan")
                k.den((x, y + 1, z))
    elif ten == "chum":
        for x, z in ((-3, -3), (3, -3), (-3, 3)):
            k.cot(x, z, y, 3)
            k.den((x, 4, z))
