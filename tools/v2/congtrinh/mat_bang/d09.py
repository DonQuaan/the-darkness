"""d09 Nhà Nguyện Chìm: nhà nguyện lún xuống đất, mái chỉ còn nhô khỏi mặt cỏ, tháp chuông vẫn đứng. Sàn chính là tầng chìm.

Tham số:
  so_do     sơ đồ hình bao, thứ đổi dáng: truc (một gian dọc, tháp góc), chu_thap (hình thập, tháp đôi trước mặt), tron (nhà tròn, tháp giữa),
            chu_l (hai gian vuông góc, tháp cuối), san_mo (sân nghĩa trang tường quây, nhà nguyện nhỏ, tháp góc sân), hai_dau (gian hẹp, tháp hai đầu),
            nut_doi (hai nửa nhà lệch nhau, tháp kẹp giữa)
  do_chim   sàn nằm sâu mấy khối dưới mặt đất
  so_gian   số gian dọc (mỗi gian dài 4, có trụ ốp ở mỗi mép gian)
  thap      1 tháp đơn, 2 tháp đôi; cao_thap: đỉnh thân tháp tính từ mặt đất
  rong      nửa bề rộng gian chính (với sơ đồ tron: bán kính)
  hang      hạng rương tốt nhất, trùng "hang_ruong" trong JSON
y = 0 là mặt đất, +z là nam (phía cửa)."""
import math

from nen import HUONG, NGANG, Khuon

BIEN_THE = [
    {"so_do": "truc", "do_chim": 4, "so_gian": 5, "thap": 1, "cao_thap": 24, "rong": 5, "hang": 2},
    {"so_do": "chu_thap", "do_chim": 3, "so_gian": 6, "thap": 2, "cao_thap": 19, "rong": 4, "hang": 3},
    {"so_do": "tron", "do_chim": 8, "so_gian": 8, "thap": 1, "cao_thap": 24, "rong": 13, "hang": 3},
    {"so_do": "chu_l", "do_chim": 6, "so_gian": 6, "thap": 1, "cao_thap": 15, "rong": 4, "hang": 2},
    {"so_do": "san_mo", "do_chim": 4, "so_gian": 3, "thap": 1, "cao_thap": 20, "rong": 4, "hang": 2},
    {"so_do": "hai_dau", "do_chim": 5, "so_gian": 6, "thap": 2, "cao_thap": 29, "rong": 3, "hang": 4},
    {"so_do": "nut_doi", "do_chim": 6, "so_gian": 4, "thap": 1, "cao_thap": 33, "rong": 5, "hang": 3},
]

MAI_HIEN = 3  # chân mái cao 3 trên mặt đất: mái nhà nguyện lút gần tới cỏ


class Nguyen:
    """Gom các khối nhà lại rồi mới khoét: vỏ của mọi gian vẽ trước, ruột khoét sau, nên hai gian chồng nhau thông suốt."""

    def __init__(self, k, sau):
        self.k, self.D = k, sau
        self.san = -sau          # lớp sàn
        self.chan = -sau + 1     # lớp người đứng
        self.ruot = []           # hộp ruột cần khoét

    # ---- gian chữ nhật
    def gian(self, x0, x1, z0, z1, truc="z", mai=True, hien=MAI_HIEN):
        k, y0 = self.k, self.san
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                k.dat((x, y0, z), "san")
                if x in (x0, x1) or z in (z0, z1):
                    for y in range(y0 + 1, hien):
                        k.dat((x, y, z), "tuong")
        self.ruot.append((x0 + 1, x1 - 1, z0 + 1, z1 - 1, hien - 1))
        if mai:
            k.mai_doc((x0, 0, z0), (x1, 0, z1), hien, truc)
        # trụ ốp mỗi 4 ô và cửa sổ chấn song giữa hai trụ, ở phần tường nhô khỏi đất
        dai = (z0, z1) if truc == "z" else (x0, x1)
        for d in range(dai[0], dai[1] + 1):
            pha = (d - dai[0]) % 4
            for canh, ra in (((x0, -1), (x1, 1)) if truc == "z" else ((z0, -1), (z1, 1))):
                o = (lambda c, y: (c, y, d)) if truc == "z" else (lambda c, y: (d, y, c))
                if pha == 0:
                    for y in range(0, hien):
                        k.dat(o(canh + ra, y), "cot")
                    k.dat(o(canh + ra, hien), "phien[type=bottom]" if "[" in k.chon("phien", (0, 0, 0)) else k.chon("phien", (0, 0, 0)) + "[type=bottom]")
                    for y in range(y0 + 1, hien):
                        k.dat(o(canh, y), "cot")
                elif pha == 2:
                    for y in (1, 2):
                        k.dat(o(canh, y), "song")

    def tru_tron(self, R):
        """Nhà tròn: tường vành, sàn, vòm dẹt; trụ ốp chia đều."""
        k, y0 = self.k, self.san
        n = math.ceil(R)
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                d = math.hypot(x, z)
                if d > R + 0.3:
                    continue
                k.dat((x, y0, z), "san")
                if d > R - 1.1:
                    for y in range(y0 + 1, MAI_HIEN):
                        k.dat((x, y, z), "tuong")
        k.vom((0, MAI_HIEN, 0), R + 0.3, "mai", 1.7, True, 0.55)
        for i in range(8):
            g = math.radians(22.5 + 45 * i)
            c, s = math.cos(g), math.sin(g)
            for y in range(0, MAI_HIEN + 2):
                k.dat((round(c * (R + 1)), y, round(s * (R + 1))), "cot")
            k.den((round(c * (R + 1)), MAI_HIEN + 2, round(s * (R + 1))))
        self.ruot_tron = R - 1.1

    def khoet_ruot(self):
        for x0, x1, z0, z1, y1 in self.ruot:
            self.k.khoet((x0, self.chan, z0), (x1, y1, z1))
        if getattr(self, "ruot_tron", None):
            n = math.ceil(self.ruot_tron)
            for x in range(-n, n + 1):
                for z in range(-n, n + 1):
                    if math.hypot(x, z) <= self.ruot_tron:
                        self.k.khoet((x, self.chan, z), (x, MAI_HIEN - 1, z))

    # ---- tháp chuông
    def thap(self, cx, cz, r, cao, cut=False):
        """Thân tháp vuông nửa cạnh r từ sàn chìm tới cao; chóp nhọn (cut: đỉnh gãy). Trả độ cao sàn gác chuông."""
        k, y0 = self.k, self.san
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                bien = abs(x - cx) == r or abs(z - cz) == r
                k.dat((x, y0, z), "san")
                for y in range(y0 + 1, cao + 1):
                    if not bien:
                        k.khi((x, y, z))
                    else:
                        goc = abs(x - cx) == r and abs(z - cz) == r
                        k.dat((x, y, z), "cot" if goc else "tuong")
        for y in (MAI_HIEN + 1, cao - 5):  # hai đai ngang chia thân tháp
            for x in range(cx - r - 1, cx + r + 2):
                for z in range(cz - r - 1, cz + r + 2):
                    if max(abs(x - cx), abs(z - cz)) == r + 1:
                        k.dat((x, y, z), k.chon("phien", (x, y, z)) + "[type=top]")
        gac = cao - 4
        for h in NGANG:  # cửa gác chuông bốn phía
            dx, _, dz = HUONG[h]
            for v in range(-(r - 1), r):
                q = (cx + dx * r - dz * v, gac + 1, cz + dz * r + dx * v)
                if abs(v) < r - 1 or r < 3:
                    k.khoet(q, (q[0], gac + 3, q[2]))
                else:
                    k.khoet(q, (q[0], gac + 2, q[2]))
        for x in range(cx - r + 1, cx + r):
            for z in range(cz - r + 1, cz + r):
                k.dat((x, gac, z), "tuong")
                k.dat((x, 0, z), "tuong")
        if cut:
            for x in range(cx - r, cx + r + 1):
                for z in range(cz - r, cz + r + 1):
                    if abs(x - cx) == r or abs(z - cz) == r:
                        h = int(k.hat(x, z, 11) * 3) - (2 if x < cx else 0)
                        for y in range(cao + 1, cao + 1 + max(0, h)):
                            k.dat((x, y, z), "tuong")
        else:
            for i in range(r + 2):
                n = r + 1 - i
                for x in range(cx - n, cx + n + 1):
                    for z in range(cz - n, cz + n + 1):
                        k.dat((x, cao + 1 + i * 2, z), "mai")
                        if i < r + 1 and max(abs(x - cx), abs(z - cz)) < n:
                            k.dat((x, cao + 2 + i * 2, z), "mai")
            for y in range(cao + 2 * r + 4, cao + 2 * r + 7):
                k.dat((cx, y, cz), "rao")
        return gac

    def thang_thap(self, cx, cz, r, gac, ben=1):
        """Thang leo ở góc bắc (ben=1 phía đông, -1 phía tây) của lòng tháp (tránh mọi cửa giữa vách), từ sàn chìm lên gác chuông. Vách sau thang được dựng lại cho liền."""
        x, z = cx + (r - 1) * ben, cz - r + 1
        for y in range(self.chan, gac + 2):
            self.k.dat((x, y, z - 1), "cot")
            self.k.dat((x, y, z), "ladder[facing=south]")

    def cua_thap(self, cx, cz, r, huong, day=None, cao=2):
        """Khoét cửa giữa một vách tháp, ngưỡng ở lớp day (mặc định: sàn chìm)."""
        dx, _, dz = HUONG[huong]
        y = self.chan if day is None else day
        q = (cx + dx * r, y, cz + dz * r)
        self.k.khoet(q, (q[0], y + cao - 1, q[2]))
        return q

    # ---- lối xuống từ mặt đất
    def bac_xuong(self, x, z_tuong, toi_z):
        """Bậc rộng 3 từ sàn chìm đi lên về phía nam, xuyên tường nam ở z_tuong; thềm mặt đất kéo tới toi_z."""
        k, D = self.k, self.D
        for i in range(D):
            z = z_tuong + i
            for v in (-2, 2):
                for y in range(self.san, 2):
                    k.dat((x + v, y, z), "cot" if i in (0, D - 1) else "tuong")
            k.dat((x + 2, 2, z), "rao")
            k.dat((x - 2, 2, z), "rao")
        for v in (-1, 0, 1):
            k.dat((x + v, self.san, z_tuong), "san")
            k.dat((x + v, self.san, z_tuong - 1), "san")
            k.khoet((x + v, self.chan, z_tuong - 1), (x + v, self.chan + 2, z_tuong - 1))
        k.thang((x + 1, self.chan, z_tuong), "south", D, 3)
        for z in range(z_tuong + D, toi_z + 1):
            for v in (-2, -1, 0, 1, 2):
                k.dat((x + v, 0, z), "san")
            k.khoet((x - 1, 1, z), (x + 1, 3, z))
        for v in (-2, 2):
            k.dat((x + v, 1, z_tuong + D), "cot")
            k.den((x + v, 2, z_tuong + D))


def nen_quanh(k, o_nha, ra=2):
    """Thềm lát vỡ quanh chân nhà ở mặt đất, thưa dần ra ngoài: nhìn từ xa thấy nhà lún giữa một khoảng nền."""
    for x, z in o_nha:
        for dx in range(-ra, ra + 1):
            for dz in range(-ra, ra + 1):
                p = (x + dx, 0, z + dz)
                if p not in k.o and k.hat(p[0], p[2], 81) < 0.75 - 0.2 * max(abs(dx), abs(dz)):
                    k.dat(p, "san")


def chan(k, p, gi):
    """Đặt khối chỉ khi ô đang trống (không đè tường, đèn)."""
    if not k.co(p):
        k.dat(p, gi)


def cot_trong(k, ng, x, z, y1):
    for y in range(ng.chan, y1 + 1):
        k.dat((x, y, z), "cot")


def den_san(k, ng, ds):
    """Ô sáng chìm trong sàn, dẫn mắt từ cửa tới cung thánh."""
    for x, z in ds:
        k.dat((x, ng.san, z), "sang")


def xa_den(k, ng, x0, x1, z):
    """Xà ngang dưới mái, treo đèn giữa."""
    for x in range(x0 + 1, x1):
        k.dat((x, MAI_HIEN - 1, z), "cot")
    k.den(((x0 + x1) // 2, MAI_HIEN - 1, z), xich=2)


def ban_tho(k, ng, x, z, mat="south"):
    """Bàn thờ: bục khối nhấn, hai cọc đèn hai bên."""
    y = ng.chan
    for v in (-1, 0, 1):
        k.dat((x + v, y, z), "nhan")
    for v in (-2, 2):
        cot_trong(k, ng, x + v, z, y + 1)
        k.den((x + v, y + 2, z))
    k.den((x, y + 1, z))


def ghe(k, ng, x0, x1, zs):
    """Hàng ghế cầu nguyện quay lên bắc: chỗ núp cao một khối, vỡ vài chỗ."""
    bac = k.chon("bac", (0, 0, 0))
    for z in zs:
        for x in range(x0, x1 + 1):
            if k.hat(x, z, 91) > 0.2:
                chan(k, (x, ng.chan, z), f"{bac}[facing=south,half=bottom]")


def nghia_trang(k, ds):
    """Mộ đá: một tấm đứng, một nấm thấp phía trước."""
    for i, (x, z) in enumerate(ds):
        k.dat((x, 0, z), "san")
        k.dat((x, 1, z), "rao" if i % 3 else "nhan")
        k.dat((x, 0, z + 1), "trang_tri" if k.hat(x, z, 93) < 0.3 else "san")


def lam_cu(k, huong, muc, reu):
    k.lam_cu(huong, muc, reu)


# ---------------------------------------------------------------- bảy sơ đồ
def truc(k, ng, ts):
    a, n = ts["rong"], ts["so_gian"]
    z0, z1 = -(n * 2), n * 2
    ng.gian(-a, a, z0, z1)
    tx, tz = -a - 3, z1 - 4
    gac = ng.thap(tx, tz, 3, ts["cao_thap"])
    ng.khoet_ruot()
    ng.cua_thap(tx, tz, 3, "east")
    k.khoet((tx + 4, ng.chan, tz), (tx + 4, ng.chan + 1, tz))  # thủng cả trụ ốp và tường gian
    ng.cua_thap(tx, tz, 3, "south", day=1)
    ng.bac_xuong(0, z1, z1 + ng.D + 1)
    nen_quanh(k, [(x, z) for x in (-a - 1, a + 1) for z in range(z0, z1 + 1)])
    lam_cu(k, ("east", "north"), 0.55, 0.65)
    ng.thang_thap(tx, tz, 3, gac)
    for z in range(z0 + 4, z1 - 3, 4):
        for x in (-a + 2, a - 2):
            cot_trong(k, ng, x, z, MAI_HIEN - 2)
        xa_den(k, ng, -a, a, z)
    den_san(k, ng, [(0, z) for z in range(z0 + 5, z1, 4)])
    ghe(k, ng, -a + 1, -2, (0, 2, 4))
    ghe(k, ng, 2, a - 1, (0, 2, 4))
    ban_tho(k, ng, 0, z0 + 2)
    for p in ((-2, z0 + 5), (2, z0 + 5), (-a + 1, -2), (a - 1, -2), (0, 0)):
        k.moc("be", (p[0], ng.chan, p[1]))
    k.ruong((a - 1, ng.chan, z0 + 1), ts["hang"], "south")
    k.ruong((tx + 2, gac + 1, tz + 2), 1, "north")
    k.moc("cua", (0, 1, z1 + ng.D + 1))


def chu_thap(k, ng, ts):
    a, n = ts["rong"], ts["so_gian"]
    z0, z1 = -(n * 2) - 4, n * 2 - 2
    ng.gian(-a, a, z0, z1)
    ng.gian(-13, 13, -10, -2, truc="x")
    gac = []
    for tx in (-a - 3, a + 3):
        gac.append(ng.thap(tx, z1, 3, ts["cao_thap"]))
    ng.khoet_ruot()
    for tx, vao, ra in ((-a - 3, "east", "west"), (a + 3, "west", "east")):
        ng.cua_thap(tx, z1, 3, vao)
        ng.cua_thap(tx, z1, 3, "north")
        dx = HUONG[vao][0]
        k.khoet((tx + 4 * dx, ng.chan, z1), (tx + 4 * dx, ng.chan + 1, z1))
    ng.cua_thap(a + 3, z1, 3, "east", day=1)  # lối tắt ra ngoài qua tháp đông
    ng.bac_xuong(0, z1, z1 + ng.D + 2)
    nen_quanh(k, [(x, z) for x in (-14, 14) for z in range(-10, -1)] + [(x, z0 - 1) for x in range(-a, a + 1)], 2)
    lam_cu(k, ("west",), 0.5, 0.2)
    ng.thang_thap(-a - 3, z1, 3, gac[0])
    ng.thang_thap(a + 3, z1, 3, gac[1])
    for z in (z0 + 6, -10, -2, 3, 7):
        for x in (-a + 1, a - 1):
            cot_trong(k, ng, x, z, MAI_HIEN - 2)
    for z in (z0 + 4, 5):
        xa_den(k, ng, -a, a, z)
    den_san(k, ng, [(0, z) for z in range(z0 + 5, z1, 4)] + [(x, -6) for x in (-10, -6, 6, 10)])
    ghe(k, ng, -a + 1, -2, (2, 4, 6))
    ghe(k, ng, 2, a - 1, (2, 4, 6))
    ban_tho(k, ng, 0, z0 + 2)
    for p in ((-11, -6), (11, -6), (0, z0 + 5), (-2, -6), (2, 1)):
        k.moc("be", (p[0], ng.chan, p[1]))
    k.ruong((-12, ng.chan, -9), ts["hang"], "east")
    k.ruong((12, ng.chan, -3), 2, "west")
    k.ruong((-a - 5, gac[0] + 1, z1 + 2), 1, "north")
    k.moc("cua", (0, 1, z1 + ng.D + 2))


def tron(k, ng, ts):
    R, D = ts["rong"], ts["do_chim"]
    ng.tru_tron(R)
    gac = ng.thap(0, 0, 3, ts["cao_thap"])
    ng.khoet_ruot()
    for h in NGANG:
        ng.cua_thap(0, 0, 3, h, cao=3)
    ng.bac_xuong(0, R, R + D + 1)
    nen_quanh(k, [(round(math.cos(g / 10) * (R + 1)), round(math.sin(g / 10) * (R + 1))) for g in range(63)], 2)
    lam_cu(k, "north", 0.35, 0.3)
    ng.thang_thap(0, 0, 3, gac)
    for i in range(8):  # vòng cột quanh tháp: chỗ núp, và đèn treo cách một cột
        g = math.radians(45 * i + 22.5)
        x, z = round(math.cos(g) * 8), round(math.sin(g) * 8)
        for y in range(ng.chan, MAI_HIEN + 6):
            if y >= MAI_HIEN and k.co((x, y, z)):
                break
            k.dat((x, y, z), "cot")
        if i % 2 == 0:
            k.dat((x, ng.chan + 3, z + 1), "rao")
            k.den((x, ng.chan + 4, z + 1))
    den_san(k, ng, [(round(math.cos(math.radians(g)) * 5.5), round(math.sin(math.radians(g)) * 5.5)) for g in range(0, 360, 30)])
    for i in range(5):
        g = math.radians(270 + 72 * i)
        k.moc("be", (round(math.cos(g) * 10), ng.chan, round(math.sin(g) * 10)))
    ban_tho(k, ng, 0, -R + 2)
    k.ruong((-R + 2, ng.chan, 0), ts["hang"], "east")
    k.ruong((2, gac + 1, 2), 1, "north")
    k.moc("cua", (0, 1, R + D + 1))


def chu_l(k, ng, ts):
    a, D = ts["rong"], ts["do_chim"]
    w = 2 * a
    ng.gian(-14, 12, -14, -14 + w, truc="x")
    ng.gian(-14, -14 + w, -14, 10, truc="z")
    tx, tz = 15, -10
    gac = ng.thap(tx, tz, 3, ts["cao_thap"], cut=True)
    ng.khoet_ruot()
    ng.cua_thap(tx, tz, 3, "west")
    k.khoet((11, ng.chan, tz), (11, ng.chan + 1, tz))
    ng.cua_thap(tx, tz, 3, "south", day=1)
    ng.bac_xuong(-10, 10, 10 + D + 1)
    nen_quanh(k, [(x, -15) for x in range(-14, 13)] + [(-15, z) for z in range(-14, 11)], 2)
    for i in range(3):  # cồn cát ùa vào góc trong chữ L
        k.dong_vun((-3 + i * 4, 0, -3 + (i % 2)), 3.2, 3 - i * 0.6, "tuong")
    lam_cu(k, ("west", "south"), 0.6, 0.15)
    ng.thang_thap(tx, tz, 3, gac)
    for x in (-3, 3):
        xa = x
        for z in range(-13, -14 + w):
            k.dat((xa, MAI_HIEN - 1, z), "cot")
        k.den((xa, MAI_HIEN - 1, -10), xich=2)
    for z in (-2, 4):
        xa_den(k, ng, -14, -14 + w, z)
    for x in range(-2, 10, 4):
        cot_trong(k, ng, x, -12, MAI_HIEN - 2)
        cot_trong(k, ng, x, -8, MAI_HIEN - 2)
    den_san(k, ng, [(x, -10) for x in range(-10, 11, 4)] + [(-10, z) for z in range(-6, 9, 4)])
    ghe(k, ng, -13, -12, (-2, 0, 2, 4))
    ghe(k, ng, -8, -7, (-2, 0, 2, 4))
    ban_tho(k, ng, 9, -12)
    for p in ((-12, -12), (10, -9)):
        k.moc("bia", (p[0], ng.chan, p[1]))
    k.ruong((-13, ng.chan, -13 + w - 2), ts["hang"], "east")
    k.ruong((tx + 2, gac + 1, tz + 2), 1, "north")
    k.moc("cua", (-10, 1, 10 + D + 1))


def san_mo(k, ng, ts):
    a, n, D = ts["rong"], ts["so_gian"], ts["do_chim"]
    z0, z1 = -10, -10 + n * 4
    for x in range(-18, 19):
        for z in range(-18, 19):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
    for x in range(-18, 19):  # tường quây sân, chỗ đổ chỗ còn
        for z in range(-18, 19):
            if max(abs(x), abs(z)) == 18 and not (z == 18 and abs(x) <= 2):
                cao = 1 if k.hat(x // 4, z // 4, 95) < 0.25 else 3
                for y in range(1, cao + 1):
                    k.dat((x, y, z), "tuong")
                if (x + z) % 6 == 0 and cao == 3:
                    k.dat((x, 4, z), "rao")
    for x in (-3, 3):
        for y in range(1, 5):
            k.dat((x, y, 18), "cot")
        k.den((x, 5, 18))
    ng.gian(-a, a, z0, z1)
    tx, tz = 12, -12
    gac = ng.thap(tx, tz, 3, ts["cao_thap"])
    ng.gian(a, tx - 3, tz + 1, tz + 5, truc="x", mai=False, hien=0)  # hành lang ngầm sang tháp
    for x in range(a, tx - 2):
        for z in range(tz + 1, tz + 6):
            k.dat((x, 0, z), "san")
    ng.khoet_ruot()
    k.khoet((a, ng.chan, tz + 3), (tx - 3, ng.chan + 2, tz + 3))
    k.khoet((tx - 3, ng.chan, tz + 3), (tx - 2, ng.chan + 1, tz + 3))
    ng.cua_thap(tx, tz, 3, "south", day=1)
    ng.bac_xuong(0, z1, z1 + D + 1)
    lam_cu(k, "west", 0.4, 0.45)
    ng.thang_thap(tx, tz, 3, gac)
    nghia_trang(k, [(x, z) for x in (-14, -10, 10, 14) for z in (-2, 3, 8, 13) if k.hat(x, z, 94) > 0.15] + [(x, -15) for x in (-13, -9, -5, 0, 5)]
                + [(x, z) for x in (-14, -10) for z in (-11, -7)])
    for x, z in ((-7, 14), (7, 14), (-16, -16), (16, 16)):
        k.dat((x, 1, z), "rao")
        k.dat((x, 2, z), "rao")
        k.den((x, 3, z))
    for z in (z0 + 4, z0 + 8):
        xa_den(k, ng, -a, a, z)
    k.den((a + 3, -1, tz + 3), xich=1) if k.co((a + 3, -1, tz + 3)) else k.den((a + 3, ng.chan, tz + 2))
    den_san(k, ng, [(0, z) for z in range(z0 + 3, z1, 3)] + [(x, tz + 3) for x in (a + 2, a + 4)])
    ghe(k, ng, -a + 1, -2, (-4, -2, 0))
    ghe(k, ng, 2, a - 1, (-4, -2, 0))
    ban_tho(k, ng, 0, z0 + 2)
    for p in ((-2, z0 + 1), (2, z0 + 4)):
        k.moc("bia", (p[0], ng.chan, p[1]))
    k.ruong((-a + 1, ng.chan, z0 + 1), ts["hang"], "south")
    k.ruong((tx + 2, gac + 1, tz + 2), 1, "north")
    k.moc("cua", (0, 1, 18))


def hai_dau(k, ng, ts):
    a, n = ts["rong"], ts["so_gian"]
    z0, z1 = -(n * 2), n * 2
    ng.gian(-a, a, z0, z1)
    bac = ng.thap(0, z0 - 3, 3, ts["cao_thap"])
    nam = ng.thap(0, z1 + 3, 3, ts["cao_thap"] - 12, cut=True)
    ng.khoet_ruot()
    ng.cua_thap(0, z0 - 3, 3, "south", cao=3)
    ng.cua_thap(0, z1 + 3, 3, "north", cao=3)
    ng.cua_thap(0, z1 + 3, 3, "south", day=1)
    for x in (-a - 1, a + 1):  # vai tuyết đắp ngoài tường
        for z in range(z0 + 2, z1 - 1):
            if k.hat(x, z, 97) < 0.5 and not k.co((x, 0, z)):
                k.dat((x, 0, z), "tuong")
    for v in range(-2, 3):
        for z in (z1 + 7, z1 + 8):
            k.dat((v, 0, z), "san")
            k.khoet((v, 1, z), (v, 2, z))
    for x in (-2, 2):
        k.dat((x, 1, z1 + 7), "cot")
        k.den((x, 2, z1 + 7))
    nen_quanh(k, [(x, z) for x in (-a - 1, a + 1) for z in range(z0, z1 + 1)])
    lam_cu(k, "north", 0.5, 0.0)
    ng.thang_thap(0, z0 - 3, 3, bac)
    ng.thang_thap(0, z1 + 3, 3, nam)
    for i, z in enumerate(range(z0 + 4, z1 - 3, 4)):  # cột so le: chạy thì phải lách, đứng thì có chỗ nấp
        x = -a + 1 if i % 2 else a - 1
        cot_trong(k, ng, x, z, MAI_HIEN - 2)
        xa_den(k, ng, -a, a, z)
    den_san(k, ng, [(0, z) for z in range(z0 + 2, z1, 4)])
    ghe(k, ng, -a + 1, -1, (4, 7))
    for v in (-1, 0, 1):  # bàn thờ kê sát vách bắc trong lòng tháp, chừa góc thang
        k.dat((v, ng.chan, z0 - 5), "nhan")
    k.den((0, ng.chan + 1, z0 - 5))
    k.den((-2, ng.chan, z0 - 5))
    k.moc("be", (0, ng.chan, z0 + 3))
    k.ruong((-2, ng.chan, z0 - 3), ts["hang"], "east")
    k.ruong((2, bac + 1, z0 - 1), 2, "north")
    k.ruong((-2, nam + 1, z1 + 5), 1, "north")
    k.moc("cua", (0, 1, z1 + 8))


def nut_doi(k, ng, ts):
    a, n, D = ts["rong"], ts["so_gian"], ts["do_chim"]
    dai = n * 4
    ng.gian(-2 * a - 1, -1, 3, 3 + dai)        # nửa nam lệch tây
    ng.gian(1, 2 * a + 1, -3 - dai, -3)        # nửa bắc lệch đông
    gac = ng.thap(0, 0, 3, ts["cao_thap"])
    ng.khoet_ruot()
    k.khoet((-2, ng.chan, 3), (-2, ng.chan + 2, 3))
    k.khoet((2, ng.chan, -3), (2, ng.chan + 2, -3))
    ng.cua_thap(0, 0, 3, "west", day=1)
    cx = -a - 1
    ng.bac_xuong(cx, 3 + dai, 3 + dai + D + 1)
    nen_quanh(k, [(x, z) for x in (-2 * a - 2,) for z in range(3, 4 + dai)] + [(2 * a + 2, z) for z in range(-3 - dai, -2)], 2)
    lam_cu(k, ("east", "north"), 0.5, 0.0)
    ng.thang_thap(0, 0, 3, gac, -1)
    for x, z, h in ((6, 6, 11), (10, 2, 6), (-6, -6, 8), (-10, -2, 4)):  # cọc đá trơ ra trong khe nứt
        for y in range(0, h):
            k.dat((x, y, z), "cot")
        k.dat((x, h, z), "nhan")
        k.den((x, h + 1, z))
    for z in (9, 15):
        xa_den(k, ng, -2 * a - 1, -1, z)
        xa_den(k, ng, 1, 2 * a + 1, -z)
    for z in (7, 13):
        for x in (-2 * a + 1, -3):
            cot_trong(k, ng, x, z, MAI_HIEN - 2)
        for x in (3, 2 * a - 1):
            cot_trong(k, ng, x, -z, MAI_HIEN - 2)
    den_san(k, ng, [(cx, z) for z in range(6, 3 + dai, 4)] + [(-cx, -z) for z in range(6, 3 + dai, 4)] + [(0, 0)])
    ban_tho(k, ng, -cx, -1 - dai)
    for p in ((-cx, -10), (cx, 10), (-cx, -14)):
        k.moc("be", (p[0], ng.chan, p[1]))
    k.ruong((2, ng.chan, -2 - dai), ts["hang"], "south")
    k.ruong((-2 * a, ng.chan, 4), 2, "east")
    k.ruong((2, gac + 1, 2), 1, "north")
    k.moc("cua", (cx, 1, 3 + dai + D + 1))


SO_DO = {"truc": truc, "chu_thap": chu_thap, "tron": tron, "chu_l": chu_l, "san_mo": san_mo, "hai_dau": hai_dau, "nut_doi": nut_doi}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    ng = Nguyen(k, ts["do_chim"])
    SO_DO[ts["so_do"]](k, ng, ts)
    return k
