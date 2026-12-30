"""o14 Thuyền Ma: thân tàu nghiêng có boong và khoang. Bảy biến thể là bảy cảnh khác nhau của cùng một con tàu:
mắc cạn, gãy đôi, treo trên cột mây, lật úp, chúi mũi dưới cồn cát, trơ khung sườn, kẹt giữa vòng băng.

Thân tàu tính theo toạ độ riêng (u dọc sống tàu, mũi ở u dương; v ngang mạn) rồi đổ từng cột khối của thế giới, nên xoay góc nào vỏ cũng kín.
Độ nghiêng (ngang) và độ chúi (dọc) là phép trượt theo chiều cao: boong thành bậc một khối, vẫn đi bộ được."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon

# dang: cảnh. dai, rong (nửa bề ngang), sau (độ sâu khoang); nghieng, doc: khối cao thêm trên mỗi khối ngang mạn, dọc sống; cot: số cột buồm;
# gay: gãy đôi; so_be: số bệ mốc; hang: hạng rương tốt nhất.
BIEN_THE = [
    {"dang": "can", "dai": 40, "rong": 8, "sau": 6, "nghieng": 0.22, "doc": 0.0, "cot": 2, "gay": 0, "so_be": 4, "hang": 2},
    {"dang": "gay", "dai": 44, "rong": 6, "sau": 6, "nghieng": 0.3, "doc": 0.1, "cot": 1, "gay": 1, "so_be": 4, "hang": 3},
    {"dang": "bay", "dai": 34, "rong": 6, "sau": 5, "nghieng": 0.0, "doc": 0.0, "cot": 3, "gay": 0, "so_be": 3, "hang": 3},
    {"dang": "up", "dai": 42, "rong": 10, "sau": 9, "nghieng": 0.0, "doc": 0.0, "cot": 0, "gay": 0, "so_be": 5, "hang": 3},
    {"dang": "chui", "dai": 30, "rong": 7, "sau": 6, "nghieng": 0.1, "doc": 0.95, "cot": 0, "gay": 0, "so_be": 1, "hang": 4},
    {"dang": "suon", "dai": 40, "rong": 8, "sau": 12, "nghieng": 0.0, "doc": 0.0, "cot": 1, "gay": 0, "so_be": 3, "hang": 2},
    {"dang": "bang", "dai": 30, "rong": 5, "sau": 6, "nghieng": 0.35, "doc": 0.25, "cot": 2, "gay": 0, "so_be": 4, "hang": 3},
]

# gỗ đóng vỏ, sống tàu, mặt boong, bậc, lan can theo vùng
GO = {
    "bai_trieu": ("spruce_planks 5, dark_oak_planks 3, mud_bricks 1", "stripped_spruce_log", "stripped_spruce_wood 2, spruce_planks 3", "spruce_stairs", "spruce_fence"),
    "phe_tich": ("dark_oak_planks 5, spruce_planks 2, mossy_stone_bricks 1", "dark_oak_log", "spruce_planks 3, dark_oak_planks 2", "dark_oak_stairs", "dark_oak_fence"),
    "bau_troi": ("pale_oak_planks 5, calcite 2, waxed_oxidized_cut_copper 1", "stripped_pale_oak_log", "pale_oak_planks 3, birch_planks 2", "pale_oak_stairs", "pale_oak_fence"),
    "long_dat": ("dark_oak_planks 4, deepslate_tiles 2, cobbled_deepslate 1", "stripped_dark_oak_log", "dark_oak_planks 3, spruce_planks 1", "dark_oak_stairs", "dark_oak_fence"),
    "sa_mac": ("spruce_planks 4, stripped_spruce_wood 2, cut_sandstone 1", "stripped_spruce_log", "spruce_planks 3, oak_planks 2", "spruce_stairs", "spruce_fence"),
    "nghia_dia": ("dark_oak_planks 4, pale_oak_planks 1, spruce_planks 2", "stripped_dark_oak_log", "spruce_planks 2, dark_oak_planks 3", "dark_oak_stairs", "dark_oak_fence"),
    "nui_bang": ("spruce_planks 5, dark_oak_planks 3, packed_ice 1", "spruce_log", "spruce_planks 3, stripped_spruce_wood 2", "spruce_stairs", "spruce_fence"),
}


class Go:
    """Bảng gỗ của vùng: chọn khối theo chỗ, không đổi theo thứ tự vẽ."""

    def __init__(self, k, vung):
        self.k = k
        vo, self.song, boong, self.bac, self.rao = GO[vung]
        self.vo, self.boong = self._doc(vo), self._doc(boong)

    @staticmethod
    def _doc(chu):
        ds = [(m.split()[0], int(m.split()[1])) for m in chu.split(",")]
        return [t for t, n in ds for _ in range(n)]

    def chon(self, ds, p):
        return ds[int(self.k.hat(p[0] // 3, p[1], p[2] // 2, 3) * 0.6 * len(ds) + self.k.hat(*p, 4) * 0.4 * len(ds))]


class Than:
    """Phần thuần toán của thân tàu: ô (x, z) của thế giới nằm ở đâu trên tàu, vỏ cao từ đâu tới đâu."""

    def __init__(self, cx, cz, goc, dai, rong, sau, nen, nghieng=0.0, doc=0.0, tu=-1.0, den=1.0, lau=True):
        a = math.radians(goc)
        self.s, self.c = math.sin(a), math.cos(a)
        self.cx, self.cz, self.nua, self.rong, self.sau, self.nen = cx, cz, dai / 2, rong, sau, nen
        self.nghieng, self.doc, self.tu, self.den, self.lau = nghieng, doc, tu, den, lau

    def uv(self, x, z):
        dx, dz = x - self.cx, z - self.cz
        return dx * self.s - dz * self.c, dx * self.c + dz * self.s

    def o(self, u, v):
        """Ô thế giới gần điểm (u, v)."""
        return round(self.cx + u * self.s + v * self.c), round(self.cz - u * self.c + v * self.s)

    def nua_rong(self, u):
        t = u / self.nua
        if not self.tu - 0.02 <= t <= self.den + 0.02:
            return -1.0
        if t > 0:
            return self.rong * max(0.0, 1 - min(1.0, t) ** 2.4) + 0.4
        return self.rong * (1 - 0.38 * min(1.0, -t) ** 3) + 0.3

    def trong(self, x, z):
        u, v = self.uv(x, z)
        return abs(v) <= self.nua_rong(u)

    def bien(self, x, z):
        """Cột thuộc vách mạn. Mặt gãy (tu > -1 hoặc den < 1) để hở để đi vào khoang."""
        u, v = self.uv(x, z)
        gan_gay = self.tu > -1 and u < self.tu * self.nua + 1.5 or self.den < 1 and u > self.den * self.nua - 1.5
        if gan_gay and abs(v) < self.nua_rong(u) - 1.2:
            return False
        return any(not self.trong(x + dx, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))

    def lech(self, x, z):
        u, v = self.uv(x, z)
        return round(u * self.doc + v * self.nghieng)

    def day(self, x, z):
        """Lớp sàn khoang: sống ở giữa thấp nhất, mạn và hai đầu cong lên."""
        u, v = self.uv(x, z)
        w = max(1.0, self.nua_rong(u))
        cong = max(0.0, abs(u / self.nua) - 0.55) ** 2 * 14 + min(1.0, abs(v) / w) ** 3 * (self.sau - 3)
        return self.nen + min(self.sau - 3, round(cong)) + self.lech(x, z)

    def boong(self, x, z):
        u, _ = self.uv(x, z)
        t = u / self.nua
        them = (2 if t < -0.62 else 1 if t < -0.55 else 2 if t > 0.66 else 1 if t > 0.6 else 0) if self.lau else 0
        return self.nen + self.sau + them + self.lech(x, z)

    def cot_o(self):
        n = int(self.nua + self.rong) + 2
        for x in range(int(self.cx) - n, int(self.cx) + n + 1):
            for z in range(int(self.cz) - n, int(self.cz) + n + 1):
                if self.trong(x, z):
                    yield x, z


def do_than(k, g, t, thung=0.0, boong=True, lan_can=True):
    """Đổ vỏ, sàn khoang, boong và lan can cho một thân tàu. thung: tỉ lệ ván mạn đã mục (chỉ trên mớn, không đụng sàn)."""
    for x, z in t.cot_o():
        bien = t.bien(x, z)
        d, tren = t.day(x, z), t.boong(x, z)
        thap = min([d] + [t.day(x + i, z + j) for i in (-1, 0, 1) for j in (-1, 0, 1) if t.trong(x + i, z + j)])
        if tren < 0:
            continue
        ke = min([tren] + [t.boong(x + i, z + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)) if t.trong(x + i, z + j)])  # chỗ boong đổi bậc: đóng ván đứng
        for y in range(max(0, thap), tren + 1):
            p = (x, y, z)
            if bien:
                mac = thung and d + 1 < y < tren - 1 and k.hat(x // 2, y // 2, z // 2, 91) < thung
                if mac:
                    k.khi(p)
                else:
                    k.dat(p, g.song if y == tren else g.chon(g.vo, p))
            elif y <= max(0, d):
                k.dat(p, g.chon(g.vo, p))
            elif boong and (y == tren or y >= ke > d + 2):
                k.dat(p, g.chon(g.boong, p))
            else:
                k.khi(p)
        if boong:  # khoảng trời trên boong: ghi không khí thật thì mới đi lại được
            for y in range(max(0, tren) + 1, tren + 4):
                if not k.co((x, y, z)):
                    k.khi((x, y, z))
        if bien and lan_can:
            u, _ = t.uv(x, z)
            if k.hat(x, z, 92) > 0.18:
                k.dat((x, tren + 1, z), g.rao)
                if int(u) % 7 == 0 and k.hat(x, z, 93) < 0.6:
                    k.den((x, tren + 2, z))


def cot_buom(k, g, x, z, y0, cao, nghieng=(0.0, 0.0), xa=(), ngang=(1, 0), buom="white_wool", rach=0.35, choi=True):
    """Cột buồm từ y0 cao lên; xa: (độ cao tính từ chân, nửa bề dài) của từng xà, dưới xà là buồm rách."""
    px, pz = x, z
    for i in range(cao):
        y = y0 + i
        nx, nz = x + round(i * nghieng[0]), z + round(i * nghieng[1])
        k.dat((px, y, pz), g.song)
        if (nx, nz) != (px, pz):
            k.dat((nx, y, pz), g.song)
            k.dat((nx, y, nz), g.song)
        px, pz = nx, nz
    for h, nua in xa:
        bx, bz = x + round(h * nghieng[0]), z + round(h * nghieng[1])
        for i in range(-nua, nua + 1):
            qx, qz = bx + ngang[0] * i, bz + ngang[1] * i
            k.dat((qx, y0 + h, qz), g.song)
            if not buom or abs(i) == nua or i == 0:
                continue
            dai = int(3 + 4 * k.hat(qx, qz, h, 71))
            for j in range(1, min(dai, h - 4) + 1):
                if k.hat(qx, j, qz, 72) < rach * j / dai:
                    break  # rách từ chỗ này xuống, phần trên còn treo vào xà
                if not k.co((qx, y0 + h - j, qz)):
                    k.dat((qx, y0 + h - j, qz), buom)
    if choi:
        for h in (cao,):
            k.den((px, y0 + h, pz))


def thang_day(k, g, x, z, y0, y1, mat="south"):
    """Thang bám cột từ sàn y0 (khối) lên tới mặt boong y1 (khối): khoét lỗ boong để chui lên."""
    dx, _, dz = HUONG[mat]
    for y in range(y0, y1 + 2):
        k.dat((x, y, z), g.song)
    for y in range(y0 + 1, y1 + 2):
        k.dat((x + dx, y, z + dz), f"ladder[facing={mat}]")
    k.khi((x + dx, y1 + 2, z + dz))
    k.khi((x + 2 * dx, y1 + 1, z + 2 * dz))
    k.khi((x + 2 * dx, y1 + 2, z + 2 * dz))


def loi_vao(k, g, p, huong, xa, rong=3):
    """Phá vách từ ô chân p (trong khoang) đi ra theo huong: xuống bậc tới mặt đất rồi lát ván thêm cho tới xa khối. Đặt mốc cửa ở cuối."""
    dx, _, dz = HUONG[huong]
    nua = rong // 2
    y = p[1]
    for i in range(1, xa + 1):
        ha = y > 1
        if ha:
            y -= 1
        for v in range(-nua, nua + 1):
            x, z = p[0] + dx * i - dz * v, p[2] + dz * i + dx * v
            for h in range(0, y):
                k.dat((x, h, z), g.chon(g.vo, (x, h, z)))
            if ha:
                k.dat((x, y, z), f"{g.bac}[facing={NGUOC[huong]},half=bottom]")
                k.khoet((x, y + 1, z), (x, y + 4, z))
            else:
                k.khoet((x, 1, z), (x, 3, z))
                k.dat((x, 0, z), g.chon(g.boong, (x, 0, z)))
    k.moc("cua", (p[0] + dx * xa, 1, p[2] + dz * xa))
    for v in (-nua - 1, nua + 1):
        x, z = p[0] + dx * xa - dz * v, p[2] + dz * xa + dx * v
        k.dat((x, 0, z), g.song)
        k.dat((x, 1, z), g.rao)
        k.den((x, 2, z))


def den_khoang(k, t, us, v=0):
    """Đèn treo dưới boong dọc khoang."""
    for u in us:
        x, z = t.o(u, v)
        tren = t.boong(x, z)
        if k.co((x, tren, z)) and not k.co((x, tren - 1, z)):
            k.den((x, tren, z), xich=1)


def ruong_khoang(k, g, t, u, v, hang, mat):
    """Rương trên sàn khoang tại (u, v), kê thùng gỗ hai bên."""
    x, z = t.o(u, v)
    y = max(0, t.day(x, z)) + 1
    k.dat((x, y - 1, z), g.chon(g.vo, (x, y - 1, z)))
    k.ruong((x, y, z), hang, mat)


def be_boong(k, t, u, v):
    """Mốc bệ trên mặt boong."""
    x, z = t.o(u, v)
    y = t.boong(x, z)
    k.dat((x, y, z), "nhan")
    k.moc("be", (x, y + 1, z))
    k.khoet((x, y + 3, z), (x, y + 4, z))


def nen_tron(k, cx, cz, r, gi="san", y=0):
    k.dia((cx, y, cz), r, gi)
    for yy in range(y + 1, y + 4):
        for x in range(-int(r), int(r) + 1):
            for z in range(-int(r), int(r) + 1):
                if x * x + z * z <= r * r:
                    k.khi((cx + x, yy, cz + z))


# ---------------------------------------------------------------- bảy cảnh
def can(k, g, ts):
    """Mắc cạn trên bãi bùn, nghiêng sang đông; khoang vào từ đuôi, leo cột chính lên boong rộng làm sân."""
    t = Than(0, 0, 0, ts["dai"], ts["rong"], ts["sau"], 1, ts["nghieng"], ts["doc"])
    for x in range(-12, 13):
        for z in range(-22, 25):
            if (x / 12.5) ** 2 + (z / 24) ** 2 <= 1 + (k.hat(x // 3, z // 3, 5) - 0.5) * 0.35:
                k.dat((x, 0, z), "san")
    do_than(k, g, t, thung=0.05)
    xa = [((13, 7), (20, 5)), ((11, 6), (16, 4))]
    for i, u in enumerate((-6, 9)):
        x, z = t.o(u, 0)
        cot_buom(k, g, x, z, max(0, t.day(x, z)), 30 - 6 * i, (0.09, 0.0), xa[i])
    x, z = t.o(-6, 0)
    thang_day(k, g, x, z, max(0, t.day(x, z)), t.boong(x, z))
    x, z = t.o(-ts["dai"] / 2 + 2, 0)
    loi_vao(k, g, (x, max(0, t.day(x, z)) + 1, z), "south", 9)
    for u in (-12, 2, 14):
        den_khoang(k, t, (u,))
    ruong_khoang(k, g, t, 14, 0, ts["hang"], "south")
    ruong_khoang(k, g, t, -10, -5, 1, "east")
    for u, v in ((-2, -4), (-2, 4), (4, -4), (4, 4))[: ts["so_be"]]:
        be_boong(k, t, u, v)
    for x, z in ((-11, -8), (-10, 6), (11, -14), (10, 17), (-9, 18)):  # cọc neo gãy
        cao = 2 + int(k.hat(x, z, 6) * 3)
        k.cot(x, z, 0, cao)


def gay(k, g, ts):
    """Gãy đôi: nửa mũi nằm dọc, nửa đuôi xoay ngang, giữa hai nửa là sân đất đầy ván vỡ."""
    nua = ts["dai"]
    nen_tron(k, 0, 0, 22.5)
    mui = Than(-11, -8, 8, nua, ts["rong"], ts["sau"], 0, -ts["nghieng"], ts["doc"], tu=-0.1, den=1.0)
    duoi = Than(2, 13, 92, nua, ts["rong"], ts["sau"], 0, ts["nghieng"], 0.0, tu=-1.0, den=0.0)
    do_than(k, g, mui, thung=0.12)
    do_than(k, g, duoi, thung=0.1)
    # cột còn đứng ở nửa đuôi, cột kia đổ vắt ngang sân
    x, z = duoi.o(-8, 0)
    cot_buom(k, g, x, z, max(0, duoi.day(x, z)), 27, (0.0, -0.06), ((14, 6), (21, 4)), ngang=(0, 1))
    thang_day(k, g, x, z, max(0, duoi.day(x, z)), duoi.boong(x, z), "east")
    for i in range(-10, 15):
        px, pz = 4 + i // 2, -i
        if i < 6:
            k.dat((px, 1, pz), f"{g.song}[axis=z]")
            k.dat((px, 1, pz - 1), f"{g.song}[axis=z]")
    # lối vào khoang đuôi từ chỗ gãy, khoang mũi mở sẵn về phía đuôi
    x, z = duoi.o(-2, 0)
    ruong_khoang(k, g, duoi, -18, 0, ts["hang"], "east")
    den_khoang(k, duoi, (-4, -14))
    x, z = mui.o(5, 0)
    den_khoang(k, mui, (3, 11))
    ruong_khoang(k, g, mui, 14, 0, 1, "south")
    k.moc("cua", (20, 1, 0))
    for px, pz in ((8, -3), (12, -9), (9, 4), (14, 2))[: ts["so_be"]]:
        k.dat((px, 0, pz), "sang")
        k.moc("be", (px, 1, pz))
    for i in range(26):  # ván vỡ, chỗ núp thấp
        px, pz = round(-6 + 20 * k.hat(i, 11)), round(-14 + 22 * k.hat(i, 12))
        if any(abs(px - a) + abs(pz - b) < 4 for a, b in ((8, -3), (12, -9), (9, 4), (14, 2), (20, 0))) or mui.trong(px, pz) or duoi.trong(px, pz):
            continue
        k.dat((px, 1, pz), g.chon(g.vo, (px, 1, pz)) if k.hat(i, 13) < 0.7 else "trang_tri")
        if k.hat(i, 14) < 0.35:
            k.dat((px, 2, pz), g.rao)


def bay(k, g, ts):
    """Tàu đậu trên đầu một cột đá mây rỗng: trèo trong ruột cột lên khoang, lên boong."""
    nen = 19
    t = Than(0, 0, 0, ts["dai"], ts["rong"], ts["sau"], nen)
    # cột mây: phình ở chân, thắt ở giữa, loe đỡ sống tàu
    for y in range(0, nen + 1):
        r = 6.5 - 3.0 * math.sin(math.pi * y / (nen + 2)) + (1.5 if y > nen - 4 else 0)
        for x in range(-9, 10):
            for z in range(-9, 10):
                d = math.hypot(x, z - 3) + (k.hat(x, y, z, 7) - 0.5) * 1.2
                if d <= r:
                    k.dat((x, y, z), "tuong")
        k.khoet((-1, y, 2), (1, y, 4)) if 0 < y else None
    do_than(k, g, t)
    # thang trong ruột cột, bám một trụ đặc
    for y in range(0, nen + 2):
        k.dat((0, y, 1), "cot")
    for y in range(1, nen + 2):
        k.dat((0, y, 2), "ladder[facing=south]")
    k.khoet((0, nen + 2, 2), (0, nen + 3, 2))
    k.khoet((-1, nen + 1, 3), (1, nen + 3, 4))
    for y in range(3, nen - 1, 5):
        k.dat((-2, y, 3), "sang")
    k.khoet((-1, 1, 5), (1, 3, 17))
    for z in range(5, 18):
        for x in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    k.moc("cua", (0, 1, 17))
    for x in (-2, 2):
        k.dat((x, 0, 17), "cot")
        k.dat((x, 1, 17), "rao")
        k.den((x, 2, 17))
    # ba cột buồm lớn
    for u, cao, xa in ((-8, 20, ((11, 6), (16, 4))), (2, 27, ((13, 8), (20, 6))), (11, 17, ((10, 5),))):
        x, z = t.o(u, 0)
        cot_buom(k, g, x, z, max(0, t.day(x, z)), cao + ts["sau"], (0.0, 0.0), [(h + ts["sau"], n) for h, n in xa])
    x, z = t.o(-4, 0)
    thang_day(k, g, x, z, t.day(x, z), t.boong(x, z))
    for i in range(1, 8):  # mũi nhọn đâm ra trước
        k.dat((0, nen + ts["sau"] + 2 + i // 3, -17 - i), g.song)
        k.dat((0, nen + ts["sau"] + 2 + (i - 1) // 3, -17 - i), g.song)
    den_khoang(k, t, (-12, -6, 6, 11))
    ruong_khoang(k, g, t, -13, 0, ts["hang"], "north")
    ruong_khoang(k, g, t, 12, 0, 2, "south")
    for u, v in ((-2, -3), (-2, 3), (6, 0))[: ts["so_be"]]:
        be_boong(k, t, u, v)


def up(k, g, ts):
    """Lật úp: đáy tàu thành mái vòm, sống tàu chạy trên đỉnh; người ta đi dưới bụng tàu."""
    t = Than(0, 0, 0, ts["dai"], ts["rong"], ts["sau"], 0, lau=False)

    def mai(x, z):
        u, v = t.uv(x, z)
        w = max(1.0, t.nua_rong(u))
        cao = 4 + (ts["sau"] - 3) * math.sqrt(max(0.0, 1 - min(1.0, abs(v) / w) ** 2))
        return round(cao - max(0.0, abs(u / t.nua) - 0.6) * 8)

    ds = list(t.cot_o())
    for x, z in ds:
        h = max(3, mai(x, z))
        bien = t.bien(x, z)
        thap = min([h] + [max(3, mai(x + i, z + j)) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)) if t.trong(x + i, z + j)])
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            if bien or y >= thap:
                k.dat((x, y, z), g.chon(g.vo, (x, y, z)))
            else:
                k.khi((x, y, z))
    for z in range(-18, 21):  # sống tàu và bánh lái chĩa lên trời
        h = mai(0, z)
        if t.trong(0, z):
            k.dat((0, h + 1, z), f"{g.song}[axis=z]")
            if z % 6 == 0:
                k.dat((0, h + 2, z), g.rao)
    for y in range(1, 15):
        k.dat((0, y, 21), g.song)
        if y > 8:
            k.dat((0, y, 22), g.song)
    # sườn trong: đai gỗ áp vách, chỗ núp sau từng đai
    for z in (-13, -6, 1, 8, 15):
        for x, zz in ds:
            if zz != z:
                continue
            if t.bien(x, z + 1) or t.bien(x + 1, z) or t.bien(x - 1, z):
                for y in range(1, max(3, mai(x, z))):
                    if not k.co((x, y, z)):
                        k.dat((x, y, z), g.song)
        h = max(3, mai(0, z)) - 1
        if h > 4:
            k.den((0, h + 1, z), xich=2)
    # lỗ thủng trên bụng cho sáng lọt xuống
    for cx, cz in ((4, -4), (-4, 10), (3, 14)):
        for x in range(cx - 1, cx + 2):
            for z in range(cz - 1, cz + 2):
                if abs(x - cx) + abs(z - cz) < 2 or k.hat(x, z, 8) < 0.4:
                    for y in range(ts["sau"] - 4, ts["sau"] + 3):
                        if y >= max(3, mai(x, z)) - 1:
                            k.khi((x, y, z))
    # hai cửa: đuôi (chính) và mạn tây (lối tắt)
    k.khoet((-1, 1, 15), (1, 3, 23))
    for z in range(19, 24):
        for x in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    k.khoet((-12, 1, -1), (-7, 3, 1))
    for x in range(-11, -8):
        for z in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    k.moc("cua", (0, 1, 23))
    k.moc("cua", (-11, 1, 0))
    for x, z in ((-5, -10), (5, -3), (-5, 4), (5, 11), (0, -16))[: ts["so_be"]]:
        k.dat((x, 0, z), "sang")
        k.moc("be", (x, 1, z))
    k.ruong((0, 1, -18), ts["hang"], "south")
    k.ruong((7, 1, 4), 1, "west")
    for x, z in ((-6, -3), (6, -12), (-4, 16), (4, 6)):
        k.dat((x, 1, z), "trang_tri")
        k.dat((x + 1, 1, z), "trang_tri")
    for i in range(14):  # cột buồm gãy nằm chỏng chơ ngoài mạn đông
        k.dat((12 + i // 5, 1, -14 + i), f"{g.song}[axis=z]")
        k.dat((12 + i // 5, 0, -14 + i), "san")


def chui(k, g, ts):
    """Mũi tàu chĩa lên trời từ một cồn đá cát; phần đuôi chìm thành hầm kín dưới cồn."""
    t = Than(0, -6, 0, ts["dai"], ts["rong"], ts["sau"], 2, ts["nghieng"], ts["doc"], tu=-0.35, lau=False)
    do_than(k, g, t, thung=0.04)
    for x in range(-22, 23):
        for z in range(-20, 26):
            d = math.hypot(x / 1.0, (z - 6) * 0.92)
            h = round(9 * max(0.0, 1 - (d / 19.5) ** 2) + (k.hat(x // 4, z // 4, 9) - 0.5) * 1.6)
            if d > 19.5:
                continue
            k.dat((x, 0, z), "san")
            for y in range(1, h + 1):
                if not k.co((x, y, z)):
                    k.dat((x, y, z), "tuong")
    # hầm khoang dưới cồn: bát giác bán kính 8, trần ván có sườn gỗ
    for x in range(-9, 10):
        for z in range(-2, 17):
            if max(abs(x), abs(z - 7), (abs(x) + abs(z - 7)) * 0.72) <= 8.6:
                k.dat((x, 0, z), g.chon(g.boong, (x, 0, z)))
                k.khoet((x, 1, z), (x, 5, z))
                k.dat((x, 6, z), g.song if z % 4 == 1 else g.chon(g.vo, (x, 6, z)))
    for x, z in ((-6, 3), (6, 3), (-6, 11), (6, 11)):
        k.cot(x, z, 1, 5, g.song)
        k.den((x - (1 if x > 0 else -1), 6, z), xich=1)
    k.den((0, 6, 7), xich=1)
    # lối vào phía nam xuyên cồn, khe thoát phụ phía đông
    k.khoet((-1, 1, 15), (1, 3, 27))
    for z in range(15, 28):
        for x in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    for x in (-2, 2):
        k.dat((x, 0, 27), "cot")
        k.dat((x, 1, 27), "rao")
        k.den((x, 2, 27))
    k.khoet((8, 1, 6), (21, 2, 7))
    for x in range(9, 22):
        k.dat((x, 0, 6), "san")
        k.dat((x, 0, 7), "san")
    k.moc("cua", (0, 1, 27))
    k.moc("be", (0, 1, 7))
    k.ruong((0, 1, -1), ts["hang"], "south")
    k.ruong((-8, 1, 7), 2, "east")
    for x, z in ((-4, 1), (4, 13), (-4, 13)):
        k.dat((x, 1, z), "trang_tri")
    for i in range(12):  # lan can mũi và cần buồm chĩa tiếp lên
        y = round((i + ts["dai"] / 2 - 4) * ts["doc"]) + 2 + ts["sau"]
        k.dat((0, y + 1, -6 - ts["dai"] // 2 + 4 - i), g.song)
        k.dat((0, y, -6 - ts["dai"] // 2 + 4 - i), g.song)
    for x, z in ((-13, 14), (12, -3), (-10, -10)):  # xà gãy cắm trên cồn
        for y in range(1, 12):
            if y < 7 + int(k.hat(x, z, 10) * 4):
                k.dat((x, y, z), g.song)


def suon(k, g, ts):
    """Chỉ còn bộ xương: sống tàu, vòng sườn cong chĩa lên, đài đuôi đổ nát và một cột buồm cao."""
    goc = 40
    t = Than(0, 0, goc, ts["dai"], ts["rong"], 6, 0, lau=False)
    nen_tron(k, 0, 0, 21.5)
    for u in range(-20, 21):
        x, z = t.o(u, 0)
        k.dat((x, 1, z), g.song)
        x2, z2 = t.o(u + 0.5, 0)
        k.dat((x2, 1, z2), g.song)
    for i, u in enumerate((-11, -5, 1, 7, 13)):
        w = max(2.0, t.nua_rong(u))
        gay_ = k.hat(i, 15)
        for ben in (-1, 1):
            cao = ts["sau"] if (gay_ > 0.3 or ben < 0) else ts["sau"] - 5
            truoc = None
            for j in range(0, 61):
                a = j / 60 * math.pi / 2
                v = ben * w * math.sin(a * 1.0) * (1 if a < 1.3 else 1 - (a - 1.3) * 0.25)
                y = 1 + round(ts["sau"] * (1 - math.cos(a)))
                if y > cao:
                    break
                x, z = t.o(u, v)
                p = (x, y, z)
                if truoc and truoc != p:
                    k.dat((truoc[0], y, truoc[2]), g.song)
                    k.dat((x, y, truoc[2]), g.song)
                k.dat(p, g.song)
                truoc = p
            if truoc and ben < 0 and i % 2 == 0:
                k.den((truoc[0], truoc[1] + 1, truoc[2]))
    # đài đuôi: khối đặc cao, trong có phòng rương
    duoi = Than(*t.o(-16, 0), goc, 9, 6, 8, 0, lau=False, tu=-1.0, den=1.0)
    for u in range(-21, -13):
        for v in range(-6, 7):
            for du in (0, 0.5):
                x, z = t.o(u + du, v)
                trong = -19 <= u <= -15 and abs(v) <= 3
                sau_lai = u < -19  # vách lái còn cao, hai mạn vỡ lởm chởm, sàn trên sụt
                cao = 11 - (abs(v) > 3) if sau_lai else 7 + int(k.hat(u, v // 2, 16) * 4) if abs(v) > 3 else 6 + int(k.hat(u, v, 16) * 2)
                for y in range(1, cao + 1):
                    if sau_lai and y == 8 and v in (-4, -1, 2, 5):
                        k.khi((x, y, z))  # hàng cửa sổ lái
                    elif not trong or y >= 5:
                        k.dat((x, y, z), g.song if y == 6 else g.chon(g.vo, (x, y, z)))
                if sau_lai and du == 0:
                    k.dat((x, cao + 1, z), g.rao)
                    if abs(v) == 6:
                        k.den((x, cao + 2, z))
    for u in range(-20, -14):
        for v in range(-3, 4):
            x, z = t.o(u, v)
            k.khoet((x, 1, z), (x, 4, z))
    for u in range(-15, -11):
        for v in (-1, 0, 1):
            x, z = t.o(u, v)
            k.khoet((x, 1, z), (x, 3, z))
            if u > -14:
                k.dat((x, 0, z), "san")
    for v in (-1, 0, 1):
        x, z = t.o(-16, v)
        k.khoet((x, 1, z), (x, 3, z))
    x, z = t.o(-17, 0)
    k.den((x, 5, z), xich=1)
    x, z = t.o(-19, 0)
    k.ruong((x, 1, z), ts["hang"], "north")
    # cột buồm giữa
    x, z = t.o(-2, 0)
    cot_buom(k, g, x, z, 2, 27, (0.04, 0.0), ((15, 7), (22, 5)), rach=0.6)
    x, z = t.o(10, 0)
    k.ruong((x, 2, z), 1, "west")
    for u, v in ((-7, 3), (4, -3), (10, 3))[: ts["so_be"]]:
        x, z = t.o(u, v)
        k.dat((x, 0, z), "sang")
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 20))
    k.moc("cua", (19, 1, 0))
    for i in range(34):  # bia mộ
        a = i / 34 * math.tau + k.hat(i, 17) * 0.2
        r = 16 + k.hat(i, 18) * 4
        x, z = round(r * math.cos(a)), round(r * math.sin(a))
        if t.uv(x, z)[1] ** 2 > 60 and abs(x) > 3 and abs(z) > 3:
            k.dat((x, 1, z), "trang_tri")
            if k.hat(i, 19) < 0.5:
                k.dat((x, 2, z), "rao")


def bang(k, g, ts):
    """Kẹt giữa vòng băng: tàu nghiêng nằm nửa tây, nửa đông là sân băng cho trận đấu, gai băng vây quanh."""
    nen_tron(k, 0, 0, 22.5)
    for x in range(-22, 23):
        for z in range(-22, 23):
            if x * x + z * z <= 500 and k.hat(x // 3, z // 3, 23) < 0.25:
                k.dat((x, 0, z), "packed_ice")
    t = Than(-10, -1, 0, ts["dai"], ts["rong"], ts["sau"], 0, ts["nghieng"] * -1, ts["doc"])
    do_than(k, g, t, thung=0.06)
    for i in range(20):
        a = i / 20 * math.tau
        if abs(a - math.pi / 2) < 0.3:
            continue  # cửa nam
        r = 20.5 + (k.hat(i, 24) - 0.5) * 2
        cx, cz = round(r * math.cos(a)), round(r * math.sin(a))
        cao = int(5 + 17 * k.hat(i, 25) ** 1.6 + (9 if i % 5 == 3 else 0))
        rr = 1.6 + cao * 0.08
        for y in range(1, cao + 1):
            rb = rr * (1 - y / (cao + 1))
            for x in range(-4, 5):
                for z in range(-4, 5):
                    if x * x + z * z <= rb * rb + 0.3:
                        q = (cx + x, y, cz + z)
                        k.dat(q, "packed_ice" if k.hat(*q, 26) < 0.65 else "blue_ice" if y > cao * 0.6 else "snow_block")
    for i, u in enumerate((-4, 8)):
        x, z = t.o(u, 0)
        cot_buom(k, g, x, z, max(0, t.day(x, z)), 25 - 7 * i, (-0.1, 0.0), ((13 - 3 * i, 5),), buom="light_blue_wool", rach=0.5)
    x, z = t.o(-4, 0)
    thang_day(k, g, x, z, max(0, t.day(x, z)), t.boong(x, z), "east")
    # cửa khoang nhìn ra sân: bậc từ mặt băng lên sàn khoang
    x, z = t.o(3, 2)
    y = max(0, t.day(x, z)) + 1
    for i in range(0, 8):
        h = max(0, y - 1 - max(0, i - 2))
        for dz in (0, 1):
            qx = x + i
            if not t.trong(qx, z + dz):
                for yy in range(0, h):
                    k.dat((qx, yy, z + dz), g.chon(g.vo, (qx, yy, z + dz)))
                if h:
                    k.dat((qx, h, z + dz), f"{g.bac}[facing=west,half=bottom]")
            k.khoet((qx, h + 1, z + dz), (qx, h + 3, z + dz))
    den_khoang(k, t, (-8, 2, 9))
    ruong_khoang(k, g, t, -11, 0, ts["hang"], "north")
    ruong_khoang(k, g, t, 9, 0, 1, "south")
    k.moc("cua", (0, 1, 20))
    k.khoet((-2, 1, 17), (2, 3, 22))
    for x in (-3, 3):
        k.dat((x, 1, 20), "rao")
        k.den((x, 2, 20))
    for x, z in ((3, -8), (13, -8), (3, 8), (13, 8))[: ts["so_be"]]:
        k.dat((x, 0, z), "nhan")
        k.moc("be", (x, 1, z))
    for x, z in ((8, -13), (15, 1), (7, 13)):  # tảng tuyết đủ che một người
        k.hop((x, 1, z), (x + 1, 2, z), "snow_block")


CANH = {"can": can, "gay": gay, "bay": bay, "up": up, "chui": chui, "suon": suon, "bang": bang}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    CANH[ts["dang"]](k, Go(k, vung), ts)
    k.don_vun()
    return k
