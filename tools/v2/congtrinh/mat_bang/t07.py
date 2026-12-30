"""t07 Bến Cướp: cầu tàu và nhà sàn trên nước, mỗi biến thể một sơ đồ cầu (đinh, khuỷu, lược, móng ngựa, tròn, gấp khúc, chữ thập).

Tham số: so_do (chọn sơ đồ), kho (số nhà kho), cao_san (mặt sàn cao mấy khối), cao_thap (chiều cao điểm nhấn).
Lối vào luôn ở nam: thang ba làn lên sàn. Lối tắt là thang dây dưới nước, chỗ núp là chồng thùng và nhà kho."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong

BIEN_THE = [
    {"so_do": "T", "kho": 2, "cao_san": 3, "cao_thap": 13},
    {"so_do": "L", "kho": 3, "cao_san": 3, "cao_thap": 25},
    {"so_do": "F", "kho": 2, "cao_san": 4, "cao_thap": 22},
    {"so_do": "U", "kho": 4, "cao_san": 3, "cao_thap": 16},
    {"so_do": "O", "kho": 2, "cao_san": 3, "cao_thap": 21},
    {"so_do": "Z", "kho": 1, "cao_san": 3, "cao_thap": 19},
    {"so_do": "+", "kho": 2, "cao_san": 3, "cao_thap": 34},
]


def chu_nhat(x0, z0, x1, z1):
    return {(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)}


def tron(cx, cz, r):
    n = math.ceil(r)
    return {(cx + x, cz + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r}


class Ben:
    """Bến trên nước: gom các ô sàn trước, đổ một lượt, rồi đặt nhà và đồ mảnh lên."""

    def __init__(self, k, H, mat="water"):
        self.k, self.H, self.mat = k, H, mat
        self.san = {}      # (x, z) -> cao mặt sàn
        self.tru = set()   # ô sàn không được dựng lan can (cửa, đầu thang, mốc)
        self.bac = {}      # (x, z) -> hướng đi lên của bậc nằm trong sàn

    def them(self, o, cao=None):
        for p in o:
            self.san[p] = self.H if cao is None else cao

    def do(self):
        """Nước, khoảng trống, dầm sàn và cột chống."""
        k = self.k
        vung_nuoc = {}
        # mặt nước rộng ra hai ô, sàn quá rộng thì một ô để cả bến vẫn gọn trong một mảnh 48 khối
        le = 2 if max(max(c) - min(c) for c in zip(*self.san)) <= 40 else 1
        for (x, z), h in self.san.items():
            for dx in range(-le, le + 1):
                for dz in range(-le, le + 1):
                    q = (x + dx, z + dz)
                    vung_nuoc[q] = max(vung_nuoc.get(q, 0), h)
        for (x, z), h in vung_nuoc.items():
            if self.mat == "may":
                k.dat((x, 0, z), "white_wool" if k.hat(x // 3, z // 3, 11) < 0.5 else "calcite")
            else:
                k.dat((x, 0, z), self.mat)
            k.khoet((x, 1, z), (x, h + 4, z))
        for (x, z), h in self.san.items():
            vien = any((x + dx, z + dz) not in self.san for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            k.dat((x, h, z), "cot" if vien else "san")
            k.giu((x, h, z), (x, h, z))
            if (vien and (x + z) % 4 == 0) or (x % 5 == 0 and z % 5 == 0):
                k.cot(x, z, 0, h - 1)

    def loi_vao(self, cx, z):
        """Thang ba làn lên mép nam của sàn (ô z), cửa nằm dưới chân thang."""
        k, H = self.k, self.H
        k.hop((cx - 1, 0, z + 1), (cx + 1, 0, z + H + 1), "san")
        k.thang((cx - 1, 1, z + H), "north", H, rong=3)
        k.khoet((cx - 1, 1, z + H + 1), (cx + 1, H + 1, z + H + 1))
        k.moc("cua", (cx, 1, z + H + 1))
        self.tru.update((cx + d, z) for d in (-1, 0, 1))
        for d in (-2, 2):
            k.cot(cx + d, z + H + 1, 0, 2)
            k.den((cx + d, 3, z + H + 1))

    def thang_day(self, x, z, mat):
        """Lối tắt: thang dây từ mặt nước lên mép sàn ở ô (x, z), quay ra phía mat."""
        k, h = self.k, self.san[x, z]
        k.cot(x, z, 0, h)
        dx, _, dz = HUONG[mat]
        k.thang_leo((x + dx, 1, z + dz), h, mat)
        self.tru.add((x, z))
        if self.mat == "magma_block":  # đá lót chân thang để đứng đợi mà không bỏng
            for s in (1, 2):
                for v in (-1, 0, 1):
                    k.dat((x + dx * s - dz * v, 0, z + dz * s + dx * v), "san")

    def giu_nuoc(self):
        """Lót đáy và đắp bờ quanh mặt nước, để nước không chảy ra khỏi bến."""
        k = self.k
        for x, y, z in sorted(p for p, kh in k.o.items() if kh[0] == "minecraft:water"):
            if (x, -1, z) not in k.o:
                k.dat((x, -1, z), "san")
            for q in ((x + 1, 0, z), (x - 1, 0, z), (x, 0, z + 1), (x, 0, z - 1)):
                if q not in k.o:
                    k.dat(q, "tuong")
                    k.dat((q[0], -1, q[2]), "san")

    def lan_can(self):
        k = self.k
        for (x, z), h in sorted(self.san.items()):
            if (x, z) in self.tru or (x, z) in self.bac or k.co((x, h + 1, z)) or k.o.get((x, h + 1, z)) is None:
                continue
            if all(q in self.san for q in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1))):
                continue
            if k.hat(x, z, 61) < 0.62:
                k.dat((x, h + 1, z), "rao")
                if (x * 3 + z) % 11 == 0:
                    k.den((x, h + 2, z))

    def thung(self, x, z, cao=2):
        """Chồng thùng hàng: chỗ núp."""
        h = self.san[x, z]
        self.k.dat((x, h + 1, z), "hay_block")
        if cao > 1:
            self.k.dat((x, h + 2, z), "trang_tri")

    def den_cot(self, x, z, cao=3):
        h = self.san[x, z]
        self.k.cot(x, z, h + 1, h + cao)
        self.k.den((x, h + cao + 1, z))

    def be(self, x, z):
        h = self.san[x, z]
        self.tru.add((x, z))
        self.k.moc("be", (x, h + 1, z))


def nha(ben, x0, z0, x1, z1, mat, truc="x", cao=4):
    """Nhà sàn: vách, cột góc, mái dốc, cửa ở phía mat, đèn treo giữa. Trả chỗ đặt rương sát vách sau."""
    k = ben.k
    h = ben.san[x0, z0]
    y0, y1 = h + 1, h + cao
    k.hop((x0, y0, z0), (x1, y1, z1), "tuong")
    k.khoet((x0 + 1, y0, z0 + 1), (x1 - 1, y1, z1 - 1))
    for x in (x0, x1):
        for z in (z0, z1):
            k.cot(x, z, h, y1)
    cx, cz = (x0 + x1) // 2, (z0 + z1) // 2
    giua = {"north": (cx, z0), "south": (cx, z1), "west": (x0, cz), "east": (x1, cz)}
    for huong, (x, z) in giua.items():
        if huong != mat:
            k.dat((x, y0 + 1, z), "song")
    k.mai_doc((x0, 0, z0), (x1, 0, z1), y1 + 1, truc)
    dx, _, dz = HUONG[mat]
    x, z = giua[mat]
    k.khoet((x, y0, z), (x, y0 + 1, z))
    for v in (-1, 1):
        k.den((x + dx + dz * v, y0, z + dz + dx * v))
    for s in (0, 1):
        ben.tru.update(((x + dx * s, z + dz * s), (x, z)))
    if x1 - x0 >= z1 - z0:
        k.hop((cx, y1, z0 + 1), (cx, y1, z1 - 1), "cot")
    else:
        k.hop((x0 + 1, y1, cz), (x1 - 1, y1, cz), "cot")
    k.den((cx, y1, cz), xich=1)
    bx, bz = {"north": (cx, z1 - 1), "south": (cx, z0 + 1), "west": (x1 - 1, cz), "east": (x0 + 1, cz)}[mat]
    return (bx, y0, bz)


def vong_canh(ben, cx, cz, cao):
    """Chòi canh bốn chân, sàn trên cao, mái nhọn, thang leo ở cột giữa."""
    k, h = ben.k, ben.san[cx, cz]
    dinh = h + cao
    for x in (cx - 2, cx + 2):
        for z in (cz - 2, cz + 2):
            k.cot(x, z, h + 1, dinh + 3)
    for y in range(h + 6, dinh - 2, 6):
        for d in range(-1, 2):
            for p in ((cx + d, y, cz - 2), (cx + d, y, cz + 2), (cx - 2, y, cz + d), (cx + 2, y, cz + d)):
                k.dat(p, "rao")
    k.hop((cx - 2, dinh, cz - 2), (cx + 2, dinh, cz + 2), "san")
    k.cot(cx, cz, h + 1, dinh - 1)
    k.thang_leo((cx, h + 1, cz + 1), cao, "south")
    k.khoet((cx, dinh + 1, cz + 1), (cx, dinh + 2, cz + 1))
    for d in range(-1, 2):
        for p in ((cx + d, dinh + 1, cz - 2), (cx - 2, dinh + 1, cz + d), (cx + 2, dinh + 1, cz + d)):
            k.dat(p, "rao")
    k.hop((cx - 2, dinh + 4, cz - 2), (cx + 2, dinh + 4, cz + 2), "mai")
    k.mai_non((cx, dinh + 5, cz), 2.6, 3)
    k.den((cx, dinh + 4, cz), xich=2)
    ben.tru.update(((cx + d, cz + 1) for d in (-1, 0, 1)))


def cot_buom(ben, x, z, cao, buom=True):
    """Cột buồm có xà ngang, buồm rách."""
    k, h = ben.k, ben.san[x, z]
    k.cot(x, z, h + 1, h + cao)
    for y in (h + cao - 2, h + cao - 8):
        if y > h + 3:
            k.hop((x - 4, y, z), (x - 1, y, z), "rao")
            k.hop((x + 1, y, z), (x + 4, y, z), "rao")
            if buom:
                for dx in range(-3, 4):
                    sau = 3 if y > h + 8 else 2
                    for dy in range(1, sau + 1):
                        if dx and (dy < sau or k.hat(x + dx, y, 77) < 0.5):
                            k.dat((x + dx, y - dy, z), "white_wool")
    k.den((x, h + cao + 1, z))


# ---------------------------------------------------------------- bảy sơ đồ
def so_do_dinh(ben, ts):
    """Chữ T: cầu dài từ bờ, đầu cầu chắn ngang, hai nhà kho hai đầu."""
    k, H = ben.k, ben.H
    ben.them(chu_nhat(-2, -12, 2, 18))
    ben.them(chu_nhat(-13, -18, 13, -12))
    ben.them(chu_nhat(-21, -21, -13, -10))
    ben.them(chu_nhat(13, -20, 20, -11))
    ben.them(chu_nhat(3, 3, 7, 7))
    ben.do()
    a = nha(ben, -21, -20, -14, -12, "east", "x")
    b = nha(ben, 14, -19, 20, -13, "west", "x", 3)
    k.ruong(a, 3, "east")
    k.ruong(b, 1, "west")
    cot_buom(ben, 0, -17, ts["cao_thap"], buom=False)
    k.lam_cu("west", 0.3, 0.6)
    ben.loi_vao(0, 18)
    ben.thang_day(2, -2, "east")
    k.ruong((6, H + 1, 5), 2, "west")
    for x, z in ((7, 4), (7, 6), (-2, 6), (2, 12), (-7, -18), (8, -12)):
        ben.thung(x, z)
    ben.be(-7, -15)
    ben.be(8, -15)
    ben.be(0, -4)


def so_do_khuyu(ben, ts):
    """Chữ L: cầu dọc rồi rẽ ngang, cần cẩu ở góc, ba kho quay lưng ra biển."""
    k, H = ben.k, ben.H
    ben.them(chu_nhat(-19, -18, -13, 16))
    ben.them(chu_nhat(-12, -18, 20, -13))
    cac = [(-9, -3), (1, 7), (13, 19)][:ts["kho"]]
    for x0, x1 in cac:
        ben.them(chu_nhat(x0, -12, x1 + 1, -4))
    ben.do()
    rs = []
    for i, (x0, x1) in enumerate(cac):
        rs.append(nha(ben, x0, -11, x1 + 1, -5, "north", "z", 3 + (i == 1)))
    for p, hang in zip(rs, (2, 3, 1)):
        k.ruong(p, hang, "north")
    T = ts["cao_thap"]
    k.hop((-19, 0, -18), (-17, T, -16), "cot")
    for y in range(H + 4, T - 2, 4):
        k.hop((-19, y, -18), (-17, y, -16), "tuong")
        k.dat((-16, y, -17), "sang")
    k.hop((-16, T - 1, -17), (2, T - 1, -17), "tuong")
    k.hop((-18, T + 1, -17), (-18, T + 3, -17), "cot")
    for i in range(1, 9):
        k.dat((-18 + i * 2, T + 3 - i * 3 // 8, -17), "rao")
    for y in range(T - 8, T - 1):
        k.dat((1, y, -17), "iron_chain[axis=y]")
    k.hop((0, T - 10, -18), (2, T - 9, -16), "nhan")
    k.den((-6, T - 1, -17), xich=2)
    k.lam_cu("north", 0.3, 0.2)
    ben.loi_vao(-16, 16)
    ben.thang_day(-13, 4, "east")
    for x, z in ((-19, 2), (-18, 2), (-13, -4), (-4, -18), (10, -13), (11, -13)):
        ben.thung(x, z)
    ben.den_cot(20, -18)
    ben.be(-16, 6)
    ben.be(-14, -14)
    ben.be(9, -16)


def so_do_luoc(ben, ts):
    """Chữ F: thân cầu phía tây, hai nhánh chìa sang đông, chòi canh cao ở đầu bắc, nổi trên dung nham nguội."""
    k, H = ben.k, ben.H
    ben.them(chu_nhat(-16, -16, -11, 14))
    ben.them(chu_nhat(-10, -16, 13, -11))
    ben.them(chu_nhat(-10, -2, 8, 3))
    ben.them(chu_nhat(14, -19, 22, -9))
    ben.them(chu_nhat(9, -4, 16, 5))
    ben.them(chu_nhat(-19, -25, -9, -17))
    ben.do()
    a = nha(ben, 15, -18, 22, -10, "west", "x")
    b = nha(ben, 10, -3, 16, 4, "west", "x", 3)
    k.ruong(a, 3, "west")
    k.ruong(b, 2, "west")
    vong_canh(ben, -14, -21, ts["cao_thap"])
    k.lam_cu("east", 0.4, 0.2)
    ben.loi_vao(-14, 14)
    ben.thang_day(-11, 9, "east")
    k.ruong((-18, H + 1, -24), 2, "south")
    for x, z in ((-16, -2), (-15, -2), (-11, -8), (-2, -16), (3, -11), (-4, 3), (2, -2), (-10, -23)):
        ben.thung(x, z)
    ben.den_cot(-16, 6)
    ben.be(-13, -13)
    ben.be(4, -13)
    ben.be(0, 0)


def so_do_mong_ngua(ben, ts):
    """Chữ U: ba mặt cầu ôm lấy vũng đậu, giữa vũng là thuyền cướp, cổng bến treo trống."""
    k, H = ben.k, ben.H
    ben.them(chu_nhat(-21, -15, -12, 18))
    ben.them(chu_nhat(12, -15, 21, 18))
    ben.them(chu_nhat(-11, 13, 11, 18))
    thuyen = {(x, z) for x, z in chu_nhat(-5, -13, 5, 5) if abs(x) <= min(5, 1 + (z + 13) // 2)}
    ben.them(thuyen)
    ben.them(chu_nhat(-1, 6, 1, 12))
    ben.do()
    cac = [(-21, -13, "east"), (15, -13, "west"), (-21, 0, "east"), (15, 0, "west")][:ts["kho"]]
    rs = [(nha(ben, x, z, x + 6, z + 6, m, "z", 3 + (i % 2)), m) for i, (x, z, m) in enumerate(cac)]
    for (p, m), hang in zip(rs, (3, 2, 2)):
        k.ruong(p, hang, m)
    # mạn thuyền và khoang lái
    for x, z in sorted(thuyen):
        if z < 5 and any((x + d, z) not in thuyen or (x, z + e) not in thuyen for d, e in ((1, -1), (-1, -1))):
            k.cot(x, z, 1, H + 1, "tuong")
            k.dat((x, H + 2, z), "rao")
    ben.tru.update(thuyen)
    k.hop((-3, H + 1, -5), (3, H + 3, -1), "tuong")
    k.khoet((-2, H + 1, -4), (2, H + 3, -2))
    k.khoet((0, H + 1, -1), (0, H + 2, -1))
    k.hop((-3, H + 4, -5), (3, H + 4, -1), "mai")
    k.den((0, H + 4, -3), xich=1)
    T = ts["cao_thap"]
    cot_buom(ben, 0, -9, T)
    for x in (-6, 6):
        k.cot(x, 18, 0, H + T - 5)
        k.den((x, H + T - 4, 18))
    k.hop((-6, H + T - 6, 18), (6, H + T - 6, 18), "tuong")
    k.hop((-4, H + T - 5, 18), (4, H + T - 5, 18), "mai")
    k.dat((0, H + T - 7, 18), "iron_chain[axis=y]")
    k.hop((-1, H + T - 9, 18), (1, H + T - 8, 18), "nhan")
    k.lam_cu("north", 0.3, 0.3)
    ben.loi_vao(0, 18)
    ben.thang_day(-12, 5, "east")
    k.ruong((2, H + 1, -4), 1, "south")
    for x, z in ((-12, -9), (12, -9), (-12, 11), (12, 11), (-9, 13), (9, 13), (-3, 3)):
        ben.thung(x, z)
    ben.be(-13, -3)
    ben.be(13, -3)
    ben.be(-6, 15)


def so_do_tron(ben, ts):
    """Sàn tròn rộng làm sân đấu, lũy cọc nửa phía bắc, cột buồm đắm và hai kho ở mạn ngoài."""
    k, H = ben.k, ben.H
    ben.them(tron(0, 0, 15.5))
    ben.them(chu_nhat(-22, -4, -15, 4))
    ben.them(chu_nhat(9, -18, 18, -9))
    ben.do()
    a = nha(ben, -22, -4, -16, 3, "east", "x")
    b = nha(ben, 11, -18, 18, -12, "south", "x", 3)
    k.ruong(a, 3, "east")
    k.ruong(b, 2, "south")
    for x, z in sorted(tron(0, 0, 15.5) - tron(0, 0, 14.2)):
        g = math.degrees(math.atan2(z, x)) % 360
        if 195 <= g <= 300 and int(g // 15) % 2 == 0:
            k.cot(x, z, H + 1, H + 4 + (x + z) % 3, "cot")
            ben.tru.add((x, z))
    cot_buom(ben, -3, -13, ts["cao_thap"])
    cot_buom(ben, -13, -7, ts["cao_thap"] - 8, buom=False)
    k.lam_cu(("west", "north"), 0.45, 0.6)
    ben.loi_vao(0, 15)
    ben.thang_day(14, 6, "east")
    for x, z in ((12, 0), (12, 1), (-12, 7), (6, 12), (7, 12), (-6, -12)):
        ben.thung(x, z)
    for x, z in ((12, 9), (-12, 9), (15, -3)):
        ben.den_cot(x, z)
    for x, z in ((-8, -8), (8, -8), (8, 8), (-8, 8)):
        k.dat((x, H, z), "nhan")
        ben.be(x, z)


def so_do_gap_khuc(ben, ts):
    """Cầu gãy gấp khúc: phải đi vòng ba khúc mới tới sàn trong cùng, ngọn đèn biển đã sập mái."""
    k, H = ben.k, ben.H
    ben.them(chu_nhat(-16, 3, -12, 17))
    ben.them(chu_nhat(-11, 3, 14, 7))
    ben.them(chu_nhat(10, -13, 14, 2))
    ben.them(chu_nhat(-7, -18, 14, -14))
    ben.them(tron(-13, -16, 6.5))
    ben.them(chu_nhat(15, -20, 23, -12))
    ben.them(chu_nhat(-9, 8, -3, 14))
    ben.do()
    a = nha(ben, -9, 8, -3, 14, "north", "z", 3)
    k.ruong(a, 2, "north")
    T = ts["cao_thap"]
    k.tru((19, H + 1, -16), 3.6, T, "tuong", day=1)
    for y in range(H + 6, H + T - 2, 5):
        k.tru((19, y, -16), 3.6, 1, "cot", day=1, ruot=False)
        k.khoet((19, y + 2, -13), (19, y + 3, -13))
    for x in range(15, 24):
        for z in range(-20, -11):
            for y in range(H + T - 6, H + T + 1):
                if y > H + T - 6 + (x - 15) * 0.6 + k.hat(x, z, 81) * 2:
                    k.khi((x, y, z))
    k.khoet((15, H + 1, -16), (16, H + 2, -16))
    k.dat((19, H + 6, -16), "sang")
    k.cot(19, -16, H + 1, H + 5)
    for x, z, c in ((0, 12, 4), (3, 15, 2), (0, 17, 1), (4, 11, 5), (5, -5, 3), (5, -9, 6), (-2, -7, 2)):
        k.cot(x, z, 0, c)
    k.hop((3, 1, -5), (5, 1, -5), "phien")
    k.lam_cu(("west", "south"), 0.6, 0.7)
    ben.loi_vao(-14, 17)
    ben.thang_day(12, 7, "south")
    k.ruong((21, H + 1, -16), 3, "west")
    for x, z in ((-12, 9), (-1, 3), (14, -5), (13, -5), (2, -18), (-11, -20), (-18, -15), (-11, -12)):
        ben.thung(x, z)
    ben.den_cot(-16, -19)
    ben.den_cot(-9, -19)
    ben.den_cot(14, 7)
    ben.be(-13, -16)


def so_do_chu_thap(ben, ts):
    """Bến gió chữ thập: bốn tay cầu lên bốn độ cao quanh cột neo mang khinh khí cầu."""
    k, H = ben.k, ben.H
    ben.them(chu_nhat(-5, -5, 5, 5))
    dinh = {"north": H + 2, "east": H + 4, "west": H + 6, "south": H}
    for huong, cao in dinh.items():
        dx, _, dz = HUONG[huong]
        truoc = H
        for t in range(6, 14):
            h = min(cao, H + t - 5)
            for v in range(-2, 3):
                p = (dx * t - dz * v, dz * t + dx * v)
                ben.san[p] = h
                if h > truoc:
                    ben.bac[p] = huong
            truoc = h
        ben.them({(dx * t - dz * v, dz * t + dx * v) for t in range(14, 22) for v in range(-4, 5)}, cao)
    ben.do()
    ten = k.chon("bac", (0, 0, 0))
    for (x, z), huong in ben.bac.items():
        h = ben.san[x, z]
        k.dat((x, h - 1, z), "tuong")
        k.dat((x, h, z), f"{ten}[facing={huong},half=bottom]")
    a = nha(ben, 17, -4, 21, 4, "west", "z", 3)
    b = nha(ben, -21, -4, -17, 4, "east", "z", 3)
    k.ruong(a, 3, "west")
    k.ruong(b, 2, "east")
    T = ts["cao_thap"]
    k.hop((-1, 0, -1), (1, H + T - 8, 1), "cot")
    for y in range(H + 6, H + T - 10, 6):
        k.hop((-3, y, 0), (3, y, 0), "tuong")
        k.hop((0, y, -3), (0, y, 3), "tuong")
        for x, z in ((-3, 0), (3, 0), (0, -3), (0, 3)):
            k.den((x, y, z), xich=1)
    tam = H + T - 2
    for x in range(-7, 8):
        for y in range(-6, 8):
            for z in range(-7, 8):
                if (x / 6.6) ** 2 + (y / 6.2) ** 2 + (z / 6.6) ** 2 <= 1:
                    k.dat((x, tam + y, z), "red_wool" if (x + 20) % 5 == 0 or (z + 20) % 5 == 0 else "white_wool")
    for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        for y in range(H + T - 10, H + T - 4):
            k.dat((x, y, z), "iron_chain[axis=y]")
        k.hop((min(x, 0), H + T - 10, z), (max(x, 0), H + T - 10, z), "rao")
        k.hop((0, H + T - 10, min(z, 0)), (0, H + T - 10, max(z, 0)), "rao")
    k.lam_cu("east", 0.25, 0.1)
    ben.loi_vao(0, 21)
    ben.thang_day(5, -3, "east")
    for x, z in ((-5, 3), (5, 3), (-3, -5), (-3, -15), (15, -3), (-15, 3), (-3, 17)):
        ben.thung(x, z)
    ben.den_cot(4, -21)
    ben.den_cot(-4, -21)
    for x, z in ((0, -18), (15, 0), (-15, 0), (3, 17)):
        k.dat((x, ben.san[x, z], z), "nhan")
        ben.be(x, z)


SO_DO = {"T": so_do_dinh, "L": so_do_khuyu, "F": so_do_luoc, "U": so_do_mong_ngua, "O": so_do_tron, "Z": so_do_gap_khuc, "+": so_do_chu_thap}
NEN_BEN = {"nether": "magma_block", "bau_troi": "may"}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    ben = Ben(k, ts["cao_san"], NEN_BEN.get(vung, "water"))
    SO_DO[ts["so_do"]](ben, ts)
    ben.lan_can()
    ben.giu_nuoc()
    return k
