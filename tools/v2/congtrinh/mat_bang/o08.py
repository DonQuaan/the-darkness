"""o08 Xương Rồng Nằm: bộ xương rồng khổng lồ, sống lưng uốn, sườn cắm xuống đất làm hành lang, hộp sọ là phòng.

Mỗi biến thể là một thế nằm khác hẳn (tham số "dang"), không phải cùng một bộ xương to nhỏ khác nhau:
  chu_s       sống uốn chữ S, lưng gồ ba nhịp            khoanh     cuộn tròn, đầu ngậm đuôi, sân nằm giữa vòng
  gian_dai    sống thẳng cao, sườn thành gian dài         gay_khuc   ba khúc gãy lệch nhau, nửa vùi
  dung_co     cổ xoắn dựng lên trời, leo theo lưng        dang_canh  hai cánh chống xuống đất
  dau_lau     chỉ còn cái đầu lâu khổng lồ, miệng là sân
Sống lưng là một đường điểm (x, y, z); sườn, gai, sàn, đèn và lối đi đều suy từ đường ấy.
  do_cong     biên độ uốn (khối) hoặc số độ cuộn        so_suon    số đôi sườn
  huong_dau   hướng đầu quay về: north, east, south, west"""
import math

from nen import HUONG, NGANG, NGUOC, PHAI, Khuon

BIEN_THE = [
    {"dang": "chu_s", "do_cong": 11, "so_suon": 9, "huong_dau": "south", "cao": 12, "rong": 7, "so_be": 4, "hang": 3},
    {"dang": "khoanh", "do_cong": 312, "so_suon": 15, "huong_dau": "south", "cao": 9, "rong": 4, "so_be": 4, "hang": 3},
    {"dang": "gian_dai", "do_cong": 0, "so_suon": 8, "huong_dau": "south", "cao": 19, "rong": 8, "so_be": 3, "hang": 2},
    {"dang": "gay_khuc", "do_cong": 9, "so_suon": 12, "huong_dau": "north", "cao": 7, "rong": 6, "so_be": 5, "hang": 2},
    {"dang": "dung_co", "do_cong": 345, "so_suon": 8, "huong_dau": "south", "cao": 28, "rong": 7, "so_be": 1, "hang": 4},
    {"dang": "dang_canh", "do_cong": 3, "so_suon": 6, "huong_dau": "south", "cao": 13, "rong": 5, "so_be": 3, "hang": 2},
    {"dang": "dau_lau", "do_cong": 0, "so_suon": 3, "huong_dau": "south", "cao": 26, "rong": 12, "so_be": 4, "hang": 3},
]

# Xương của từng vùng: khối chính, khối pha, khối khớp. Lấy trong bảng màu của vùng, sáng hơn nền để nhìn xa ra dáng.
XUONG = {
    "co_may": ("waxed_exposed_cut_copper", "waxed_weathered_cut_copper", "iron_block"),
    "nether": ("bone_block", "bone_block", "gilded_blackstone"),
    "san_chuong": ("stripped_dark_oak_wood", "cinnabar_bricks", "waxed_weathered_cut_copper"),
    "bai_trieu": ("bone_block", "mossy_stone_bricks", "stripped_spruce_wood"),
    "phe_tich": ("bone_block", "stone_bricks", "polished_andesite"),
    "bau_troi": ("calcite", "quartz_bricks", "waxed_oxidized_cut_copper"),
    "long_dat": ("bone_block", "tuff_bricks", "polished_basalt"),
}
TRAN = 23  # nửa cạnh lớn nhất: cả khuôn nằm gọn một mảnh 47 x 47


def noi(a, b):
    """Dãy ô đi từ a tới b, hai ô liền nhau luôn chung một mặt (xương không được chỉ chạm nhau bằng cạnh)."""
    p = [round(v) for v in a]
    q = [round(v) for v in b]
    ra = [tuple(p)]
    n = max(abs(q[i] - p[i]) for i in range(3)) * 3
    for t in range(1, n + 1):
        muc = [round(a[i] + (b[i] - a[i]) * t / n) for i in range(3)] if t < n else q
        for i in (1, 0, 2):
            while p[i] != muc[i]:
                p[i] += 1 if muc[i] > p[i] else -1
                ra.append(tuple(p))
    return ra


def duong(diem):
    """Đường gấp khúc qua các điểm thực -> dãy điểm cách nhau chừng nửa khối."""
    ra = []
    for a, b in zip(diem, diem[1:]):
        n = max(1, int(math.dist(a, b) * 2))
        ra += [tuple(a[i] + (b[i] - a[i]) * t / n for i in range(3)) for t in range(n)]
    ra.append(tuple(diem[-1]))
    return ra


def tiep(ds, i):
    """Véc-tơ ngang đơn vị dọc sống lưng tại điểm thứ i."""
    a, b = ds[max(0, i - 3)], ds[min(len(ds) - 1, i + 3)]
    dx, dz = b[0] - a[0], b[2] - a[2]
    d = math.hypot(dx, dz) or 1
    return dx / d, dz / d


class Rong:
    """Bộ vẽ chung: nền, sống, sườn, đầu."""

    def __init__(self, k, vung):
        self.k, self.vung = k, vung
        self.chinh, self.pha, self.khop = XUONG[vung]
        self.san = set()  # ô (x, z) đã lát nền

    # ---- khối
    def xuong(self, p):
        if abs(p[0]) <= TRAN and abs(p[2]) <= TRAN and p[1] >= 0:
            u = self.k.hat(p[0] // 2, p[1] // 2, p[2] // 2, 81)
            self.k.dat(p, self.chinh if u < 0.86 else self.pha)

    def vet(self, a, b):
        for p in noi(a, b):
            self.xuong(p)

    def cuc(self, tam, r):
        n = math.ceil(r)
        x0, y0, z0 = (round(v) for v in tam)
        for x in range(-n, n + 1):
            for y in range(-n, n + 1):
                for z in range(-n, n + 1):
                    if x * x + y * y + z * z <= r * r:
                        self.xuong((x0 + x, y0 + y, z0 + z))

    # ---- nền
    def nen(self, cho, r, khi=5):
        """Lát nền quanh một điểm (x, z) và khoét khí thật phía trên để sườn đồi không chen vào."""
        cx, cz = round(cho[0]), round(cho[1])
        n = math.ceil(r)
        for x in range(cx - n, cx + n + 1):
            for z in range(cz - n, cz + n + 1):
                if abs(x) > TRAN or abs(z) > TRAN or (x - cx) ** 2 + (z - cz) ** 2 > r * r + self.k.hat(x, z, 82) * 4 - 2:
                    continue
                if (x, z) not in self.san:
                    self.san.add((x, z))
                    self.k.dat((x, 0, z), "san")
                for y in range(1, khi + 1):
                    if (x, y, z) not in self.k.o:
                        self.k.khi((x, y, z))

    def loi_di(self, diem, rong=1):
        """Vệt lát dẫn mắt trên nền, khoét thông hai khối phía trên."""
        for x, _, z in duong([(a, 0, b) for a, b in diem]):
            for dx in range(-rong, rong + 1):
                for dz in range(-rong, rong + 1):
                    c = (round(x) + dx, round(z) + dz)
                    if abs(c[0]) > TRAN or abs(c[1]) > TRAN:
                        continue
                    self.san.add(c)
                    self.k.dat((c[0], 0, c[1]), "cot" if not dx and not dz and self.k.hat(c[0], c[1], 83) < 0.6 else "san")
                    self.k.khoet((c[0], 1, c[1]), (c[0], 3, c[1]))

    # ---- thân
    def song(self, ds, r=1.3, gai=2, cach=5):
        """Sống lưng: ống xương theo ds, cứ mỗi cach khối một đốt phình có gai dựng."""
        di, moc = 0.0, 0.0
        for i, p in enumerate(ds):
            di += math.dist(p, ds[i - 1]) if i else 0
            self.cuc(p, r)
            if i:
                self.vet(ds[i - 1], p)
            if di >= moc:
                moc += cach
                tx, tz = tiep(ds, i)
                q = (round(p[0]), round(p[1] + r), round(p[2]))
                for y in range(gai + 1):
                    self.xuong((q[0], q[1] + y, q[2]))
                if gai >= 2:
                    self.vet((q[0], q[1] + gai, q[2]), (q[0] - tx * 1.6, q[1] + gai + 1, q[2] - tz * 1.6))
                for s in (-1, 1):
                    self.xuong((round(p[0] - s * tz * (r + 0.6)), round(p[1]), round(p[2] + s * tx * (r + 0.6))))

    def suon(self, goc, n, rong, muc=1.0, phinh=1.0):
        """Một sườn: từ đốt goc cong ra theo véc-tơ ngang n rồi cắm xuống đất; muc < 1 là sườn gãy, chỉ còn phần trên."""
        x, y, z = goc
        truoc = goc
        for i in range(1, 13):
            a = i / 12
            if a > muc:
                break
            g = a * math.pi / 2
            ra = rong * math.sin(g) * phinh
            p = (x + n[0] * ra, y * math.cos(g) ** 0.85 if a < 1 else 0, z + n[1] * ra)
            self.vet(truoc, p)
            truoc = p
        if muc < 1:  # nửa gãy nằm lại trên đất
            cx, cz = x + n[0] * (rong + 0.5), z + n[1] * (rong + 0.5)
            self.vet((cx, 1, cz), (cx - n[1] * 2.5, 1, cz + n[0] * 2.5))
        else:
            self.cuc((truoc[0], 0.6, truoc[2]), 1.0)

    def cac_suon(self, ds, so, rong, hai_ben=(-1, 1), gay=0.2, hinh=None, tu=0.06, den=0.94):
        """so đôi sườn rải đều trên ds. hinh(t) co giãn bề rộng theo vị trí dọc thân."""
        for j in range(so):
            t = tu + (den - tu) * (j + 0.5) / so
            i = min(len(ds) - 1, int(t * len(ds)))
            tx, tz = tiep(ds, i)
            w = rong * (hinh(t) if hinh else 0.62 + 0.38 * math.sin(math.pi * t))
            for s in hai_ben:
                muc = 0.42 if self.k.hat(j, s, 84) < gay else 1.0
                self.suon(ds[i], (-tz * s, tx * s), w, muc)

    def treo_den(self, ds, cach=9, thap=4, tu=0.1):
        """Đèn treo dưới sống lưng, cách đều: đi theo đèn là tới đầu."""
        for i in range(int(len(ds) * tu), len(ds), cach * 2):
            x, y, z = (round(v) for v in ds[i])
            day = y
            while (x, day - 1, z) in self.k.o and self.k.co((x, day - 1, z)):
                day -= 1
            if day - thap >= 2 and all(not self.k.co((x, h, z)) for h in range(thap, day)):
                self.k.den((x, day, z), xich=day - thap)

    # ---- đầu lâu
    def dau(self, goc, huong, dai, rong, cao, ham=4, sung=True):
        """Hộp sọ. goc (x, z) là giữa gáy, mõm chĩa theo huong. Vòm sọ rỗng từ lớp ham trở lên; dưới đó là miệng há, đi vào được.
        Trả hàm đổi (tới, ngang, cao) sang toạ độ thật."""
        fx, _, fz = HUONG[huong]
        px, _, pz = HUONG[PHAI[huong]]
        dat = lambda u, v, y: (goc[0] + fx * u + px * v, y, goc[1] + fz * u + pz * v)

        def nua(u, y):
            """Nửa bề rộng sọ ở khoảng cách u từ gáy, cao y; âm là ngoài sọ."""
            if not (0 <= u <= dai and ham <= y <= cao):
                return -1.0
            a = u / dai
            dinh = cao - (cao - ham - 3) * max(0.0, (a - 0.35) / 0.65) ** 0.8  # trán cao, mõm thấp
            if a < 0.2:
                dinh -= (cao - ham) * 0.35 * (1 - a / 0.2) ** 2  # gáy vát
            if y > dinh:
                return -1.0
            w = rong * (1 - 0.48 * max(0.0, (a - 0.4) / 0.6))
            r = (y - ham) / max(1.0, dinh - ham)
            return w * math.sqrt(max(0.0, 1 - max(0.0, r - 0.35) ** 2 * 1.9))

        def trong(u, v, y):
            return abs(v) <= nua(u, y)

        for u in range(dai + 1):
            for y in range(ham, cao + 1):
                for v in range(-rong - 1, rong + 2):
                    if not trong(u, v, y):
                        continue
                    # xét cả ô kề theo cạnh: chỉ xét sáu mặt thì vỏ cong chỉ chạm nhau bằng cạnh, mảng đỉnh sọ rời ra
                    ke = [(u + a, v + b, y + c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if 0 < abs(a) + abs(b) + abs(c) < 3]
                    if all(trong(*q) for q in ke):
                        self.k.khi(dat(u, v, y))
                    elif not (u == 0 and y == ham and abs(v) < 3):
                        self.xuong(dat(u, v, y))
        # hốc mắt: lỗ to hai bên, viền gờ mày, trong sâu có đốm sáng
        mu, my, r = dai * 0.4, ham + (cao - ham) * 0.45, max(1.8, (cao - ham) * 0.25)
        for s in (-1, 1):
            for u in range(dai + 1):
                for y in range(ham + 1, cao):
                    d = math.hypot(u - mu, (y - my) * 1.15)
                    w = int(nua(u, y))
                    if d <= r and w > 1:
                        for v in (w, w - 1):
                            self.k.khi(dat(u, s * v, y))
                        self.k.dat(dat(u, s * (w - 2), y), "polished_blackstone")  # đáy hốc tối, nhìn xa mới ra con mắt
                    elif r < d <= r + 1.3 and y > my and w > 1:
                        self.xuong(dat(u, s * (w + 1), y))
            w = int(nua(int(mu), int(my)))
            if w > 2:
                self.vet(dat(int(mu), s * (w - 1), int(my) - math.ceil(r)), dat(int(mu), s * (w - 3), int(my) - math.ceil(r)))
                self.k.dat(dat(int(mu), s * (w - 3), int(my) - math.ceil(r) + 1), "sang")
        # hàm trên có răng chĩa xuống, hàm dưới là hai thanh nằm đất có răng chĩa lên
        for u in range(int(dai * 0.35), dai + 1):
            w = int(nua(u, ham))
            for s in (-1, 1):
                if (dai - u) % 3 == 0 and w > 0:
                    for y in range(ham - (3 if u > dai - 4 else 2 if ham > 4 else 1), ham):
                        self.xuong(dat(u, s * w, y))
        for u in range(-1, dai):
            w = int(nua(max(0, u), ham)) + 1
            for s in (-1, 1):
                self.k.khoet(dat(u, s * w, 1), dat(u, s * w, 1))
                self.xuong(dat(u, s * w, 0))
                self.xuong(dat(u, s * w, 1))
                self.vet(dat(u, s * w, 1), dat(u + 1, s * (int(nua(max(0, u + 1), ham)) + 1), 1))
                if u % 3 == 1:
                    self.xuong(dat(u, s * w, 2))
        # hai khớp hàm đỡ cả cái sọ, thêm hai trụ dưới gò má
        for u in (1, int(dai * 0.45)):
            w = int(nua(u, ham))
            for s in (-1, 1):
                for y in range(1, ham + 1):
                    for du in (0, 1):
                        self.xuong(dat(u + du, s * w, y))
        # lỗ mũi trên mõm
        for s in (-1, 1):
            for u in (dai, dai - 1, dai - 2):
                for y in (ham + 2, ham + 3):
                    if 2 <= nua(u, y):
                        self.k.khi(dat(u, s * 2, y))
        if sung:
            h = cao - ham
            for s in (-1, 1):
                goc_y = cao - max(2, h // 4)
                a = dat(3, s * max(1, int(nua(3, goc_y))), goc_y)  # gốc sừng nằm ngay trong vỏ sọ
                b = dat(-3, s * (rong + 1), cao + h // 4)
                c = dat(-8, s * (rong + 2), cao + h // 4 + max(3, h // 3))
                for p in (*noi(a, b), *noi(b, c)):
                    self.xuong(p)
                for p in noi((a[0], a[1] - 1, a[2]), (b[0], b[1] - 1, b[2])):
                    self.xuong(p)
        return dat

    def duoi(self, ds, n=8):
        """Chót đuôi: đốt nhỏ dần nằm sát đất, có ngạnh."""
        x, y, z = ds[0]
        tx, tz = tiep(ds, 0)
        dich = (x - tx * n, 0.8, z - tz * n)
        for p in duong([(x, y, z), dich]):
            self.xuong(tuple(round(v) for v in p))
        self.vet((x, y, z), dich)
        for s in (-1, 1):
            self.vet((dich[0] + tx * 2, 1, dich[2] + tz * 2), (dich[0] + tx * 2 - tz * s * 3, 1, dich[2] + tz * 2 + tx * s * 3))


# ---------------------------------------------------------------- phòng nhánh, bệ, chỗ núp
def nhanh(k, ro, cho, mo, hang, tu=None):
    """Phòng nhánh: hốc 5 x 4 tường đổ, mái nửa khối, miệng quay về hướng mo, rương sát vách trong. tu: điểm (x, z) trên lối chính để lát đường nhánh."""
    cx, cz = cho
    fx, _, fz = HUONG[mo]
    px, _, pz = HUONG[PHAI[mo]]
    o = lambda u, v, y: (cx + fx * u + px * v, y, cz + fz * u + pz * v)
    for u in range(-2, 3):
        for v in range(-3, 4):
            x, _, z = o(u, v, 0)
            ro.nen((x, z), 1, 4)
    if tu:
        ro.loi_di([tu, (cx + fx * 2, cz + fz * 2)])
    for u in range(-2, 2):
        for v in range(-2, 3):
            vach = u == -2 or abs(v) == 2
            for y in range(1, 4):
                if vach:
                    k.dat(o(u, v, y), "cot" if abs(v) == 2 and u in (-2, 1) else "tuong")
                else:
                    k.khi(o(u, v, y))
            k.dat(o(u, v, 4), "mai" if vach else "phien" if k.hat(*o(u, v, 4), 85) < 0.3 else "mai")
    k.khoet(o(0, 2, 2), o(0, 2, 2))  # ô cửa sổ để thấy đèn trong hốc từ ngoài
    for u in (2, 3):
        k.khoet(o(u, -1, 1), o(u, 1, 3))
    k.giu(o(-2, -2, 0), o(1, 2, 4))
    k.ruong(o(-1, 0, 1), hang, mo)
    k.dat(o(-1, -1, 1), "trang_tri")
    k.dat(o(0, 1, 4), "mai")  # đèn treo cần khối đặc phía trên, không treo được vào nửa khối
    k.den(o(0, 1, 4), xich=1)


def be(k, cho):
    """Bệ đặt mốc: nền nhấn chìm vào đất, bốn khối viền, ô mốc trống."""
    x, z = cho
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) + abs(dz) <= 2:
                k.dat((x + dx, 0, z + dz), "nhan" if abs(dx) + abs(dz) != 1 else "cot")
                k.khoet((x + dx, 1, z + dz), (x + dx, 3, z + dz))
    k.dat((x, 0, z), "sang")
    k.moc("be", (x, 1, z))


def nup(k, cho, doc=False):
    """Chỗ núp: mảng đốt xương đổ, cao hai khối, đủ che một người."""
    x, z = cho
    for v in (-1, 0, 1):
        q = (x, 1, z + v) if doc else (x + v, 1, z)
        if k.o.get(q) == ("minecraft:air", {}) and k.dac((q[0], 0, q[2])):
            k.hop(q, (q[0], 1 + (v < 1), q[2]), "tuong")


def coc_den(k, cho, cao=3):
    x, z = cho
    if k.co((x, 1, z)) or not k.dac((x, 0, z)):
        return
    for y in range(1, cao):
        k.dat((x, y, z), "rao")
    k.den((x, cao, z))


def cua(k, x, zmin):
    """Lối vào từ mép nam của khuôn: lát từ zmin ra tới mép, đặt mốc cửa, hai cọc đèn hai bên."""
    zmax = max(p[2] for p in k.o)
    for z in range(zmin, zmax + 1):
        for v in (-1, 0, 1):
            k.dat((x + v, 0, z), "san")
            k.khoet((x + v, 1, z), (x + v, 3, z))
    k.moc("cua", (x, 1, zmax))
    for v in (-2, 2):
        k.dat((x + v, 0, zmax - 1), "san")
        k.khoet((x + v, 1, zmax - 1), (x + v, 3, zmax - 1))
        coc_den(k, (x + v, zmax - 1))


# ---------------------------------------------------------------- bảy thế nằm
def chu_s(k, ro, ts):
    a, cao, w = ts["do_cong"], ts["cao"], ts["rong"]
    ds = []
    for i in range(121):
        t = i / 120
        ds.append((a * math.sin(t * math.pi * 2), 5 + (cao - 5) * abs(math.sin(t * math.pi * 2.5)) + 2 * t, -18 + 26 * t))
    for p in ds[::4]:
        ro.nen((p[0], p[2]), w + 3, 8)
    ro.nen((0, 14), 11, 8)
    ro.loi_di([(p[0], p[2]) for p in ds[::6]] + [(0, 8), (0, 14)])
    ro.song(ds)
    ro.cac_suon(ds, ts["so_suon"], w, den=0.9)
    ro.duoi(ds, 4)
    ro.vet(ds[-1], (0, 9, 9))
    ro.cuc((0, 9, 9), 1.6)
    ro.dau((0, 9), ts["huong_dau"], 12, 6, 15)
    ro.treo_den(ds)
    nhanh(k, ro, (-15, 4), "east", ts["hang"], (-7, 4))
    nhanh(k, ro, (16, -14), "west", ts["hang"] - 1, (10, -10))
    for c in ((0, 16), (-7, 14), (7, 14), (10, -11)):
        be(k, c)
    for c, d in (((-5, 6), True), ((5, -2), True), ((-9, -9), False), ((10, 8), False)):
        nup(k, c, d)
    cua(k, 0, 18)


def khoanh(k, ro, ts):
    cao, w, goc = ts["cao"], ts["rong"], ts["do_cong"]
    R = 16.0
    # cuộn từ đuôi (phía tây nam) vòng lên bắc, đầu quay về cửa ở phía nam
    ds = []
    for i in range(201):
        t = i / 200
        g = math.radians(100 + goc * t)
        ds.append((R * math.cos(g), 1.5 + (cao - 1.5) * min(1.0, t * 1.6) + 2 * max(0.0, math.sin(t * math.pi * 3)) * t, R * math.sin(g)))
    for p in ds[::5]:
        ro.nen((p[0], p[2]), w + 4, 9)
    ro.nen((0, 0), 16, 9)
    ro.song(ds, 1.4, 3, 6)
    ro.cac_suon(ds, ts["so_suon"], w, hai_ben=(-1,), gay=0.0, tu=0.14, den=0.97, hinh=lambda t: 0.6 + 0.4 * t)
    ro.cac_suon(ds, ts["so_suon"], 2.6, hai_ben=(1,), gay=0.45, tu=0.14, den=0.97)
    x, y, z = ds[-1]
    ro.vet((x, y, z), (x - 2, 6, z + 2))
    ro.dau((round(x) - 2, round(z) + 1), ts["huong_dau"], 10, 5, 13, ham=4)
    ro.treo_den(ds, 10, 4, 0.35)
    ro.loi_di([(0, 20), (0, 0)])
    # hốc kho nằm trong lòng khoanh, lối tắt là khe giữa các sườn
    nhanh(k, ro, (-6, -5), "south", ts["hang"], (0, 0))
    nhanh(k, ro, (7, -4), "west", ts["hang"] - 1, (0, 0))
    for c in ((0, 8), (9, 4), (0, -10), (-9, 4)):
        be(k, c)
    for c, d in (((5, 5), False), ((-5, 6), True), ((3, -9), True)):
        nup(k, c, d)
    for c in ((3, 14), (-3, 10)):
        coc_den(k, c)
    cua(k, 0, 12)


def gian_dai(k, ro, ts):
    cao, w = ts["cao"], ts["rong"]
    ds = duong([(0, 6, -19), (0, cao - 3, -12), (0, cao, -2), (0, cao - 1, 5), (0, cao - 6, 9)])
    for z in range(-22, 19, 3):
        ro.nen((0, z), w + 3, 9)
    ro.loi_di([(0, -20), (0, 20)])
    ro.song(ds, 1.5, 3, 4)
    ro.cac_suon(ds, ts["so_suon"], w, gay=0.12, tu=0.08, den=0.92, hinh=lambda t: 1.0 if 0.25 < t < 0.8 else 0.75)
    ro.duoi(ds, 4)
    ro.vet(ds[-1], (0, 12, 10))
    ro.cuc((0, 12, 10), 2)
    ro.dau((0, 10), ts["huong_dau"], 11, 5, 14, ham=5, sung=True)
    ro.treo_den(ds, 8, 6, 0.12)
    nhanh(k, ro, (-15, -4), "east", ts["hang"], (0, -4))
    nhanh(k, ro, (15, 3), "west", 1, (0, 3))
    for c in ((0, -12), (-4, 0), (4, 6)):
        be(k, c)
    for c, d in (((3, -7), True), ((-3, -16), False), ((-4, 8), True)):
        nup(k, c, d)
    cua(k, 0, 16)


def gay_khuc(k, ro, ts):
    a, cao, w = ts["do_cong"], ts["cao"], ts["rong"]
    khuc = [  # khúc ngực (bắc), khúc hông (giữa, lệch đông), khúc đuôi (nam, lệch tây)
        duong([(-a, 4, -12), (-a - 1, cao + 2, -6), (-a + 1, cao, 0)]),
        duong([(a - 4, 3, -3), (a + 1, cao, 3), (a + 6, 3, 7)]),
        duong([(-a + 3, 2, 8), (-a + 6, cao - 2, 13), (-a + 12, 2, 17)]),
    ]
    so = (ts["so_suon"] // 2 - 1, ts["so_suon"] // 3, ts["so_suon"] // 4)
    for ds, n, rong in zip(khuc, so, (w, w - 1, w - 2)):
        for p in ds[::4]:
            ro.nen((p[0], p[2]), rong + 3, 6)
        ro.song(ds, 1.2, 2, 4)
        ro.cac_suon(ds, n, rong, gay=0.3, tu=0.02, den=0.98, hinh=lambda t: 1.0)
    for c in ((0, -15), (0, 0), (12, -9), (-9, 4), (8, 16)):
        ro.nen(c, 7, 6)
    ro.loi_di([(0, 20), (2, 11), (0, 2), (-a, -2), (-a, -10), (-3, -17)])
    ro.loi_di([(0, 2), (a, 4), (13, -8)])
    ro.duoi(khuc[2], 5)
    # đầu lâu lăn riêng ra một bên, nằm sát đất, mõm quay đi
    ro.dau((10, -9), ts["huong_dau"], 11, 5, 11, ham=3, sung=True)
    for x, z in ((0, -8), (2, -10), (4, 8), (-3, 6)):
        ro.cuc((x, 0.6, z), 1.3)
    nhanh(k, ro, (-17, 8), "east", ts["hang"], (-a, 2))
    nhanh(k, ro, (16, -1), "south", 1, (a + 3, 5))
    for c in ((-a, -7), (a, 3), (-3, 13), (-1, -16), (15, -13)):
        be(k, c)
    for c, d in (((-3, -4), True), ((4, 1), False), ((5, 17), True)):
        nup(k, c, d)
    for c in ((-3, 0), (3, 9), (-5, -14)):
        coc_den(k, c, 2)
    cua(k, 0, 18)


def dung_co(k, ro, ts):
    """Lưng xoắn một vòng từ đất lên, mỗi ô dọc lên nhiều nhất một khối nên đi bộ được tới đỉnh; đầu lâu nhỏ ngoảnh từ trên cao."""
    cao, w, goc = ts["cao"], ts["rong"], ts["do_cong"]
    R = 11.0
    ro.nen((0, 0), 20, 6)
    buoc = int(math.radians(goc) * R * 2)
    ds = []
    for i in range(buoc + 1):
        t = i / buoc
        g = math.radians(100 + goc * t)
        ds.append((R * math.cos(g), (cao - 5) * t, R * math.sin(g)))
    san_lung = {}
    for p in ds:
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                c = (round(p[0] + dx), round(p[2] + dz))
                if (c[0] - p[0]) ** 2 + (c[1] - p[2]) ** 2 <= 3.4:
                    san_lung.setdefault(c, []).append(int(p[1]))
    mat = {c: min(v) for c, v in san_lung.items()}
    for (x, z), y in mat.items():
        for h in range(max(0, y - 1), y + 1):
            ro.xuong((x, h, z))
        if y <= 4:
            for h in range(0, y):
                ro.xuong((x, h, z))
    for (x, z), y in mat.items():
        k.khoet((x, y + 1, z), (x, y + 4, z))
    # sườn chống ra ngoài, gai lan can dọc mép ngoài
    for j in range(ts["so_suon"]):
        t = 0.2 + 0.78 * (j + 0.5) / ts["so_suon"]
        g = math.radians(100 + goc * t)
        c, s = math.cos(g), math.sin(g)
        y = (cao - 5) * t
        ro.suon(((R + 1.5) * c, y - 1, (R + 1.5) * s), (c, s), w)
        dinh = ((R + 2.4) * c, y, (R + 2.4) * s)
        ro.vet(((R + 1.5) * c, y - 1, (R + 1.5) * s), dinh)
        ro.vet(dinh, (dinh[0], dinh[1] + 3, dinh[2]))
    # cổ vươn tiếp ra khỏi đỉnh rồi ngoảnh đầu
    x, y, z = ds[-1]
    ro.vet((x, y - 1, z), (x - 1, y + 2, z - 2))
    ro.vet((x - 1, y - 1, z), (x - 2, y + 2, z - 2))
    dau_cao(k, ro, ds[-1], ts["huong_dau"])
    # đài giữ chỗ ở lòng vòng xoắn, rương hạng cao trên đỉnh
    be(k, (0, 0))
    for c, d in (((-4, -3), True), ((4, -3), True), ((0, -6), False)):
        nup(k, c, d)
    nhanh(k, ro, (19, 0), "west", ts["hang"] - 2, (13, 0))
    for c in ((-5, 4), (5, 4), (-4, -6), (4, -6)):
        coc_den(k, c)
    buoc_cuoi = ds[-6]
    rx, rz = round(buoc_cuoi[0]), round(buoc_cuoi[2])
    k.ruong((rx, mat[rx, rz] + 1, rz), ts["hang"], "west")
    for i in range(20, len(ds) - 20, 22):
        x, y, z = ds[i]
        c = 1 - 1.9 / R
        q = (round(x * c), int(y) + 1, round(z * c))
        if not k.co(q) and k.dac((q[0], q[1] - 1, q[2])):
            k.den(q)
    cua(k, 0, 12)


def dau_cao(k, ro, goc, huong):
    """Cái đầu trên đỉnh cổ: khối sọ đặc nhỏ há mõm, mắt sáng, hai sừng; chỉ để nhìn từ xa nên không rỗng."""
    fx, _, fz = HUONG[huong]
    px, _, pz = HUONG[PHAI[huong]]
    x0, y0, z0 = round(goc[0]) - 1, round(goc[1]) + 3, round(goc[2]) - 3
    o = lambda u, v, y: (x0 + fx * u + px * v, y0 + y, z0 + fz * u + pz * v)
    for u in range(-2, 8):
        nua = 3 if u < 3 else 2
        for v in range(-nua, nua + 1):
            for y in range(0, 5 if u < 3 else 3):
                if not (abs(v) == nua and y in (0, 4)):
                    ro.xuong(o(u, v, y))
            if u >= 1 and u <= 6 and abs(v) < nua:
                ro.xuong(o(u, v, -3 if u > 3 else -2))
        if u in (3, 5, 7):
            for v in (-2, 2):
                ro.xuong(o(u, v, -1))
    ro.vet(o(-1, 0, 0), o(1, 0, -2))
    for s in (-1, 1):
        k.dat(o(2, s * 3, 3), "sang")
        ro.vet(o(0, s * 2, 4), o(-3, s * 4, 7))
        ro.vet(o(-3, s * 4, 7), o(-6, s * 4, 10))


def dang_canh(k, ro, ts):
    a, cao, w = ts["do_cong"], ts["cao"], ts["rong"]
    ds = duong([(0, 3, -16), (a, 6, -9), (0, cao - 4, -3), (-a, cao - 2, 3), (0, cao - 1, 8), (0, cao - 3, 10)])
    for z in range(-18, 15, 3):
        ro.nen((0, z), w + 4, 9)
    for s in (-1, 1):
        for x, z, r in ((10, 0, 8), (17, 0, 7), (19, -8, 5), (19, 9, 5), (14, -13, 5), (13, 11, 5)):
            ro.nen((s * x, z), r, 9)
    ro.loi_di([(0, 20), (0, -12)])
    ro.loi_di([(-19, 0), (19, 0)])
    ro.song(ds, 1.4, 2, 4)
    ro.cac_suon(ds, ts["so_suon"], w, gay=0.0, tu=0.22, den=0.92, hinh=lambda t: 1.0)
    ro.duoi(ds, 5)
    for s in (-1, 1):
        vai, khuyu, co = (s * 1, cao - 2, 3), (s * 11, cao + 13, -1), (s * 18, cao + 7, -3)
        for d in ((0, 0, 0), (0, -1, 0), (0, 0, 1)):
            p = [tuple(q[i] + d[i] for i in range(3)) for q in (vai, khuyu, co)]
            ro.vet(p[0], p[1])
            ro.vet(p[1], p[2])
        ro.cuc(khuyu, 1.6)
        ro.cuc(co, 1.6)
        ngon = [(s * 22, 0, -11), (s * 23, 0, 2), (s * 20, 0, 12), (s * 13, 0, 17)]
        giua = [(s * 22, cao + 1, -8), (s * 23, cao + 2, 1), (s * 20, cao, 7), (s * 13, cao - 1, 10)]
        for g, n in zip(giua, ngon):
            ro.vet(co, g)
            ro.vet(g, n)
            ro.cuc((n[0], 0.5, n[2]), 1.0)
        # màng cánh rách còn lại giữa các ngón
        for (g1, g2) in zip(giua, giua[1:]):
            for i in range(0, 25):
                t = i / 24
                m = tuple(g1[j] + (g2[j] - g1[j]) * t for j in range(3))
                sau = 3 + int(5 * abs(math.sin(math.pi * t))) if k.hat(int(m[0]), int(m[2]), 86) < 0.85 else 0
                trang = tuple(co[j] * 0.35 + m[j] * 0.65 for j in range(3))
                for p in noi(trang, m):
                    if abs(p[0]) <= TRAN and k.hat(p[0] // 3, p[2] // 3, 87) < 0.82:
                        k.dat(p, "white_wool" if k.hat(*p, 88) < 0.8 else "light_gray_wool")
                for p in noi(m, (m[0], m[1] - sau, m[2])):
                    k.dat(p, "white_wool")
    ro.vet(ds[-1], (0, cao - 4, 11))
    ro.dau((0, 10), ts["huong_dau"], 9, 4, cao + 3, ham=cao - 6, sung=True)
    for u in (1, 2):
        ro.vet((0, cao - 4, 8 + u), (0, cao - 6, 9 + u))
    ro.treo_den(ds, 7, 5, 0.3)
    nhanh(k, ro, (-15, -5), "south", ts["hang"], (-11, 0))
    nhanh(k, ro, (15, -5), "south", 1, (11, 0))
    for c in ((0, 4), (-11, 2), (11, 2)):
        be(k, c)
    for c, d in (((-6, 6), True), ((6, 6), True), ((-6, -5), False), ((6, -8), False)):
        nup(k, c, d)
    for c in ((-19, 3), (19, 3), (-3, 16)):
        coc_den(k, c)
    cua(k, 0, 18)


def dau_lau(k, ro, ts):
    cao, w = ts["cao"], ts["rong"]
    ro.nen((0, 3), 19, 10)
    ro.nen((0, 14), 11, 10)
    ro.nen((0, -15), 9, 7)
    ro.loi_di([(0, 22), (0, -12)])
    # cổ cụt phía sau: vài đốt và sườn cắm quanh
    ds = duong([(0, 2, -20), (0, 7, -16), (0, 11, -12), (0, 11, -9)])
    ro.song(ds, 1.8, 3, 4)
    ro.cac_suon(ds, ts["so_suon"], 7, gay=0.0, tu=0.05, den=0.9, hinh=lambda t: 1.0)
    dat = ro.dau((0, -10), ts["huong_dau"], 30, w, cao, ham=8, sung=True)
    # răng nanh khổng lồ làm trụ che trong miệng
    for s in (-1, 1):
        for u, r in ((12, 1.5), (22, 1.2)):
            x, _, z = dat(u, s * 7, 0)
            for y in range(1, 9):
                ro.cuc((x, y, z), r if y in (1, 2, 7, 8) else 0.9)
    for u in (6, 16, 25):
        x, _, z = dat(u, 0, 0)
        if k.co((x, 8, z)):
            k.den((x, 8, z), xich=3)
    nhanh(k, ro, (-18, 8), "east", ts["hang"], (-7, 8))
    nhanh(k, ro, (18, -5), "west", ts["hang"] - 1, (7, -5))
    for c in ((-4, -4), (4, -4), (-4, 10), (4, 10)):
        be(k, c)
    for c, d in (((0, -7), False), ((-7, 3), True), ((7, 3), True)):
        nup(k, c, d)
    for c in ((-6, 18), (6, 18)):
        coc_den(k, c, 4)
    cua(k, 0, 17)


DANG = {"chu_s": chu_s, "khoanh": khoanh, "gian_dai": gian_dai, "gay_khuc": gay_khuc, "dung_co": dung_co, "dang_canh": dang_canh, "dau_lau": dau_lau}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    ro = Rong(k, vung)
    DANG[ts["dang"]](k, ro, ts)
    k.don_vun()
    return k
