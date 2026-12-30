"""o12 Mỏ Tim Đá: miệng mỏ, giàn tời, hầm toả theo cây nhánh.

Mỗi biến thể là một SƠ ĐỒ riêng (tham số "dang"), không phải một cái to nhỏ khác nhau:
  giat_cap  hố vuông giật cấp xuống sân, giàn chữ A dựng trên mép bắc
  mong_ngua bãi đá thải ôm sân hình móng ngựa, hầm đục trong thân đê, cần trục ở đầu một nhánh
  doi_sup   một quả đồi lệch có hố sụt, hầm hai tầng trong lòng đồi
  cau_goong cầu goòng dài trên cột, tháp đầu cầu, sàn đèn hai tầng
  mieng_vuc vành đá răng cưa quanh giếng sâu, bậc xoắn xuống đáy
  hoa_thi   rãnh đào toả sao từ một tháp giữa, mỗi đầu rãnh một giếng tời nhỏ
  song_thap hai tháp giàn nối nhau bằng cầu cổng, sân rộng, hầm mộ dưới chân tháp
Toạ độ: x đông, z nam, y = 0 là lớp mặt đất. "Chân" là ô người đứng; khối sàn nằm ngay dưới chân."""
import math

from nen import HUONG, KHI, NGANG, NGUOC, Khuon, cong, huong_gan

BIEN_THE = [
    {"dang": "giat_cap", "nhanh": 3, "tang": 3, "gian": "chu_a", "cao": 24},
    {"dang": "mong_ngua", "nhanh": 3, "tang": 1, "gian": "can_truc", "cao": 19},
    {"dang": "doi_sup", "nhanh": 4, "tang": 2, "gian": "gay", "cao": 15},
    {"dang": "cau_goong", "nhanh": 2, "tang": 2, "gian": "cau", "cao": 24},
    {"dang": "mieng_vuc", "nhanh": 4, "tang": 1, "gian": "xich", "cao": 11},
    {"dang": "hoa_thi", "nhanh": 5, "tang": 1, "gian": "tay_quay", "cao": 13},
    {"dang": "song_thap", "nhanh": 3, "tang": 2, "gian": "song", "cao": 30},
]

XEP = {"east": (1, 0), "south": (0, 1), "west": (-1, 0), "north": (0, -1)}


# ---------------------------------------------------------------- hàm thuần
def vong_tron(r, trong=-1.0):
    """Các ô (x, z) có trong < khoảng cách <= r."""
    n = math.ceil(r)
    return [(x, z) for x in range(-n, n + 1) for z in range(-n, n + 1) if trong < math.hypot(x, z) <= r]


def doan(a, b):
    """Các ô trên đoạn thẳng a..b, liền nhau theo mặt (bậc thang từng ô một)."""
    ra = [tuple(a)]
    n = max(abs(b[i] - a[i]) for i in range(3))
    for s in range(1, n + 1):
        moi = tuple(round(a[i] + (b[i] - a[i]) * s / n) for i in range(3))
        cu = list(ra[-1])
        for i in (1, 0, 2):
            if cu[i] != moi[i]:
                cu[i] = moi[i]
                ra.append(tuple(cu))
    return ra


def khoi_hop(x0, x1, y0, y1, z0, z1):
    return {(x, y, z) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1) for z in range(z0, z1 + 1)}


def doc_truc(a, huong, i, v):
    """Ô cách a đúng i bước theo hướng và v bước sang bên."""
    dx, dz = XEP[huong]
    return a[0] + dx * i - dz * v, a[1] + dz * i + dx * v


# ---------------------------------------------------------------- hầm
class Ham:
    """Gom mọi ô rỗng của hầm rồi khoét một lượt và bọc vỏ: nhánh giao nhau không bị vỏ nhánh sau bịt miệng nhánh trước."""

    def __init__(self):
        self.rong, self.khung, self.den, self.ray = set(), [], [], []

    def phong(self, x0, x1, z0, z1, chan, cao=3):
        self.rong |= khoi_hop(x0, x1, chan, chan + cao - 1, z0, z1)

    def nhanh(self, x, z, huong, dai, chan, ray=True):
        """Một nhánh rộng 3 cao 3 đi từ (x, z); cứ bốn bước một khung gỗ, một đèn treo."""
        for i in range(dai):
            for v in (-1, 0, 1):
                a, b = doc_truc((x, z), huong, i, v)
                self.rong |= {(a, y, b) for y in range(chan, chan + 3)}
            if i % 4 == 2:
                self.khung.append((x, z, huong, i, chan))
            if i % 8 == 3:
                self.den.append((*doc_truc((x, z), huong, i, 0), chan))
            if ray:
                self.ray.append((*doc_truc((x, z), huong, i, 0), chan, huong))
        return doc_truc((x, z), huong, dai - 1, 0)

    def doc(self, k, x, z, huong, so, chan, rong=1):
        """Dốc bậc đi xuống `so` bậc từ chân `chan`. Trả (x, z, chân) ở cuối dốc."""
        bac = []
        for i in range(1, so + 1):
            for v in range(-rong, rong + 1):
                a, b = doc_truc((x, z), huong, i, v)
                f = chan - i
                self.rong |= {(a, y, b) for y in range(f, f + 4)}
                bac.append((a, f - 1, b))
        for p in bac:
            k.dat(p, f"{k.chon('bac', p)}[facing={NGUOC[huong]},half=bottom]")
        return (*doc_truc((x, z), huong, so, 0), chan - so)

    def khoet(self, k, tran_den=0):
        """Khoét và bọc. Chỉ bọc từ lớp `tran_den` trở xuống: phần trên mặt đất do khối đặc của công trình lo."""
        for p in sorted(self.rong):
            k.khi(p)
        for x, y, z in sorted(self.rong):
            for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, 1, 0), (0, -1, 0), (1, 0, 1), (1, 0, -1), (-1, 0, 1), (-1, 0, -1)):
                q = (x + dx, y + dy, z + dz)
                if q in self.rong or q[1] > tran_den or q in k.o:
                    continue
                k.dat(q, "san" if dy < 0 else "mai" if dy > 0 else "tuong")

    def trang_tri(self, k):
        """Khung gỗ, đường ray, đèn. Gọi sau làm cũ."""
        for x, z, huong, i, chan in self.khung:
            for v, mat in ((-2, None), (2, None)):
                a, b = doc_truc((x, z), huong, i, v)
                for y in range(chan, chan + 3):
                    if k.co((a, y, b)):
                        k.dat((a, y, b), "cot")
            dx, dz = XEP[huong]
            ngang = huong_gan(-dz, dx)
            for v, quay in ((-1, NGUOC[ngang]), (1, ngang)):
                a, b = doc_truc((x, z), huong, i, v)
                if k.dac((a, chan + 3, b)) or k.dac(doc_truc3(x, z, huong, i, 2 * v, chan + 2)):
                    k.dat((a, chan + 2, b), f"{k.chon('bac', (a, chan, b))}[facing={quay},half=top]")
        for x, z, chan, huong in self.ray:
            if k.o.get((x, chan, z)) == KHI and k.dac((x, chan - 1, z)) and (x * 3 + z * 5) % 11:
                k.dat((x, chan, z), f"rail[shape={'east_west' if huong in ('east', 'west') else 'north_south'}]")
        for x, z, chan in self.den:
            if k.dac((x, chan + 3, z)) and k.o.get((x, chan + 2, z)) == KHI:
                k.den((x, chan + 3, z), xich=1)


def doc_truc3(x, z, huong, i, v, y):
    a, b = doc_truc((x, z), huong, i, v)
    return a, y, b


# ---------------------------------------------------------------- đồ lớn
def nen_dat(k, ds, y=0, gi="san"):
    for x, z in ds:
        k.dat((x, y, z), gi)


def thong(k, ds, cao, day=1):
    """Ghi không khí thật trên các cột để sườn đồi, cây không chen vào."""
    for x, z in ds:
        for y in range(day, cao + 1):
            if not k.co((x, y, z)):
                k.khi((x, y, z))


def xa(k, a, b, gi="cot"):
    for p in doan(a, b):
        k.dat(p, gi)


def banh_xe(k, x, y, z, r, truc="x", gi="nhan"):
    """Bánh ròng rọc đứng: vành tròn liền mặt, bốn nan, ổ giữa."""
    p = lambda u, v: (x + u, y + v, z) if truc == "x" else (x, y + v, z + u)
    vanh = [(round(r * math.cos(math.pi * i / 8)), round(r * math.sin(math.pi * i / 8)), 0) for i in range(17)]
    for a, b in zip(vanh, vanh[1:]):
        for u, v, _ in doan(a, b):
            k.dat(p(u, v), gi)
    for u, v in ((r, 0), (-r, 0), (0, r), (0, -r)):
        for a, b, _ in doan((0, 0, 0), (u, v, 0))[:-1]:
            k.dat(p(a, b), "cot")


def day_xich(k, x, z, y0, y1):
    """Dây cáp từ y1 (dưới khối đang có) buông xuống tới y0."""
    for y in range(y1, y0 - 1, -1):
        if k.co((x, y, z)):
            continue
        k.dat((x, y, z), "iron_chain[axis=y]")


def gian_a(k, x, z, chan, cao, rong, day=3, banh=3, truc="x"):
    """Giàn bốn chân choãi, giằng mỗi 6 lớp, trên đỉnh một bánh ròng rọc."""
    def p(u, y, v):
        return (x + u, y, z + v) if truc == "x" else (x + v, y, z + u)
    dinh = chan + cao
    truoc = {s: rong for s in (-1, 1)}
    for y in range(chan, dinh + 1):
        t = (y - chan) / cao
        lech = round(rong - (rong - 2) * t)
        for s in (-1, 1):
            for w in (-day, day):
                k.dat(p(s * lech, y, w), "cot")
                if truoc[s] != lech:
                    k.dat(p(s * truoc[s], y, w), "cot")
            truoc[s] = lech
        if (y - chan) % 6 == 5 or y == dinh:
            for w in (-day, day):
                xa(k, p(-lech, y, w), p(lech, y, w), "phien" if y < dinh else "cot")
            for u in (-lech, lech):
                xa(k, p(u, y, -day), p(u, y, day), "cot")
    xa(k, p(0, dinh, -day), p(0, dinh, day), "cot")
    xa(k, p(-2, dinh, 0), p(2, dinh, 0), "cot")
    bx, by, bz = p(0, dinh + banh + 1, 0)
    banh_xe(k, bx, by, bz, banh, truc)


def tru_go(k, x, z, y0, y1):
    k.cot(x, z, y0, y1, "cot")


def cot_den(k, x, z, chan, cao=2):
    for y in range(chan, chan + cao):
        k.dat((x, y, z), "rao")
    k.den((x, chan + cao, z))


def be_da(k, x, z, chan, vat=None):
    """Bệ có bậc bốn phía, mốc nằm trên đỉnh."""
    k.dat((x, chan, z), vat or "nhan")
    ten = k.chon("bac", (x, chan, z))
    for m in NGANG:
        q = cong((x, chan, z), HUONG[m])
        k.dat(q, f"{ten}[facing={NGUOC[m]},half=bottom]")
    k.moc("be", (x, chan + 1, z))


def dong_da(k, x, z, chan, r, cao, gi="trang_tri"):
    for a, b in vong_tron(r):
        h = round(cao * (1 - math.hypot(a, b) / (r + 1)) + k.hat(x + a, z + b, 11) * 0.8 - 0.4)
        for y in range(h):
            k.dat((x + a, chan + y, z + b), gi)


# ---------------------------------------------------------------- 1. hố giật cấp
def giat_cap(k, ts):
    R, sau = 17, 6  # nửa cạnh miệng hố; sâu 6, ba cấp mỗi cấp 2
    nghiem = lambda x, z: max(abs(x), abs(z))
    for x in range(-R - 3, R + 4):
        for z in range(-R - 3, R + 4):
            d = nghiem(x, z)
            if d > R and abs(x) + abs(z) > 2 * R + 2:
                continue  # vát góc
            mat = -sau if d <= 9 else -4 if d <= 12 else -2 if d <= 15 else 0
            for y in range(-sau - 1, mat):
                if d <= R:
                    k.dat((x, y, z), "tuong")
            k.dat((x, mat, z), "san")
            if d <= 9 and (d in (3, 8) and (x + z) % 2 == 0):
                k.dat((x, mat, z), "nhan")
            if d <= R:
                k.khoet((x, mat + 1, z), (x, 5, z))
    ham = Ham()
    chan = -sau + 1
    # ba nhánh từ đáy hố, mỗi nhánh một buồng cuối
    for huong, dai in (("west", 13), ("east", 13), ("north", 13)):
        dx, dz = XEP[huong]
        cx, cz = ham.nhanh(dx * 10, dz * 10, huong, dai, chan)
        ham.phong(cx - 3, cx + 3, cz - 3, cz + 3, chan, 4)
    # ngách vòng nối nhánh tây với nhánh bắc: lối tắt và chỗ núp
    ham.nhanh(-16, -1, "north", 15, chan, ray=False)
    ham.nhanh(-16, -15, "east", 17, chan, ray=False)
    ham.khoet(k, tran_den=0)
    # dốc bậc từ mép nam xuống đáy, mỗi cấp hai bậc
    ten = k.chon("bac", (0, 0, 0))
    for i in range(sau):
        z = R - i
        for x in (-2, -1, 0, 1, 2):
            for y in range(-sau, -i - 1):
                k.dat((x, y, z), "tuong")
            k.dat((x, -i - 1 + 1, z), f"{ten}[facing=south,half=bottom]") if i else k.dat((x, 0, z), "san")
            k.khoet((x, -i + 1, z), (x, 5, z))
    for z in range(R + 1, R + 4):
        k.khoet((-2, 1, z), (2, 4, z))
    k.lam_cu("north", 0.3, 0.2)
    ham.trang_tri(k)
    gian_a(k, 0, -R - 1 + 3, -sau + 1 + 0, ts["cao"], 9, day=3, banh=3)
    day_xich(k, 0, -R + 2, chan + 3, -sau + ts["cao"] + 1)
    # nhà tời ở bờ đông, ngoài miệng hố: mái dốc, trống cuốn cáp, rương kho
    for x in range(18, 25):
        for z in range(-10, 3):
            k.dat((x, 0, z), "san")
            thong(k, [(x, z)], 4)
    for x in (19, 23):
        for z in (-9, 1):
            tru_go(k, x, z, 1, 3)
    k.mai_doc((18, 0, -10), (24, 0, 2), 4, truc="z")
    for z in range(-7, 0):
        k.dat((23, 1, z), "tuong")
    banh_xe(k, 21, 3, -9, 2, "x")
    k.dat((21, 1, -9), "cot")
    k.ruong((22, 1, -3), 2, "west")
    # rương ở cuối ba nhánh
    k.ruong((-25, chan, 0), 3, "east")
    k.ruong((0, chan, -25), 2, "south")
    for i, (x, z) in enumerate(((-6, -6), (6, -6), (6, 6), (-6, 6))):
        be_da(k, x, z, chan)
    for x, z in ((-9, -9), (9, -9), (9, 9), (-9, 9)):
        cot_den(k, x, z, chan, 3)
    for x, z in ((-13, 13), (13, 13), (-16, -16), (16, -16)):
        cot_den(k, x, z, -3 if max(abs(x), abs(z)) == 13 else 1, 2)
    dong_da(k, 6, -2 - 7, chan, 2, 2.2)
    for x in (-3, 3):
        cot_den(k, x, R + 2, 1, 2)
    k.dat((-5, chan, -9), "bell[attachment=floor,facing=east]")  # chuông báo ca rơi dưới chân giàn
    k.moc("cua", (0, 1, R + 3))


# ---------------------------------------------------------------- 2. móng ngựa
def mong_ngua(k, ts):
    trong, ngoai, dai = 10, 20, 9  # sân bán kính 10, đê dày 10, hai nhánh kéo về nam

    def cach(x, z):
        return math.hypot(x, min(z, 0)) if z <= dai else math.hypot(abs(x), z - dai) + (trong if abs(x) >= trong else 99)

    cao = {}
    for x in range(-ngoai - 1, ngoai + 2):
        for z in range(-ngoai - 1, dai + 6):
            d = math.hypot(x, z) if z <= 0 else abs(x)
            if d > ngoai + 0.3 or z > dai + 5:
                continue
            if d <= trong:
                if z <= dai + 5:
                    k.dat((x, 0, z), "san")
                    k.khoet((x, 1, z), (x, 7, z))
                continue
            giua = (trong + ngoai) / 2
            h = 9 - abs(d - giua) * 0.9
            if z > dai:
                h -= (z - dai) * 1.7
            h += k.hat(x // 2, z // 2, 5) * 1.2
            if d - trong < 1.5:
                h = min(h, 5)
            cao[x, z] = max(1, round(h))
    for (x, z), h in cao.items():
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            k.dat((x, y, z), "san" if y == h else "tuong")
    # hầm trong thân đê: cửa lò phía bắc sân, chạy vòng cung, hai miệng ra ở hông
    ham = Ham()
    ham.phong(-1, 1, -16, -10, 1)
    ham.phong(-9, 9, -16, -14, 1)
    ham.phong(-16, -8, -10, -8, 1)
    ham.phong(-11, -8, -14, -9, 1)
    ham.phong(8, 16, -10, -8, 1)
    ham.phong(8, 11, -14, -9, 1)
    ham.phong(-16, -14, -8, 2, 1)
    ham.phong(14, 16, -8, 2, 1)
    ham.phong(-14, -10, 0, 2, 1)  # lối tắt ra sân phía tây
    ham.phong(10, 14, -2, 0, 1)
    ham.phong(-3, 3, -19, -16, 1, 4)
    ham.khoet(k, tran_den=0)
    for x in (-2, 2):
        for y in range(1, 4):
            k.dat((x, y, -10), "cot")
    xa(k, (-2, 4, -10), (2, 4, -10))
    for x, z in ((-6, -15), (6, -15), (-15, -5), (15, -5), (0, -12), (-12, -9), (12, -9)):
        if k.co((x, 4, z)) and k.o.get((x, 3, z)) == KHI:
            k.den((x, 4, z), xich=1)
    # thang dốc lên mặt đê: đường tắt nhìn xuống sân
    ten = k.chon("bac", (0, 0, 0))
    for s in (-1, 1):
        h = 1
        for z in range(dai + 4, -5, -1):
            x = s * 15
            muc = min(8, h)
            for v in (0, s):
                for y in range(1, muc):
                    k.dat((x + v, y, z), "tuong")
                k.dat((x + v, muc, z), f"{ten}[facing=north,half=bottom]")
                k.khoet((x + v, muc + 1, z), (x + v, muc + 3, z))
            h += 1
    k.lam_cu("south", 0.35, 0.6)
    for x, z in ((-15, -5), (15, -5)):
        if k.o.get((x, 3, z)) == KHI and k.co((x, 4, z)):
            k.den((x, 4, z), xich=1)
    # cần trục ở đầu nhánh đông: cột cao, tay với ra giữa sân, gầu treo
    cx, cz, H = 13, 6, ts["cao"]
    for x in (cx, cx + 1):
        for z in (cz, cz + 1):
            tru_go(k, x, z, 1, H)
    xa(k, (cx, H, cz), (2, H, -2))
    xa(k, (cx, H - 6, cz), (6, H - 1, 1), "phien")
    xa(k, (cx, H, cz), (19, H, 11))
    k.hop((18, H - 3, 10), (19, H - 1, 11), "tuong")
    k.dat((cx, H + 1, cz), "nhan")
    k.den((cx, H + 2, cz))
    day_xich(k, 2, -2, H - 8, H - 1)
    k.hop((1, H - 10, -3), (3, H - 9, -1), "trang_tri")
    k.co_y_treo((1, H - 10, -3), (3, H - 1, -1), "gầu treo trên cáp")
    k.ruong((0, 1, -18), 3, "south")
    k.ruong((-15, 1, -3), 2, "east")
    k.ruong((15, 1, -1), 1, "west")
    for x, z in ((-6, -4), (6, -4), (6, 6), (-6, 6)):
        be_da(k, x, z, 1)
    for x in (-10, 10):
        cot_den(k, x, dai + 4, 1, 3)
    for a, b in ((-4, -8), (4, -8)):
        dong_da(k, a, b, 1, 2, 2.4)
    k.moc("cua", (0, 1, dai + 4))


# ---------------------------------------------------------------- 3. đồi sụp
def doi_sup(k, ts):
    def h_doi(x, z):
        d = math.hypot((x + 3) / 21, (z + 1) / 16)
        if d > 1:
            return 0
        h = 15 * (1 - d ** 1.8) + 1 + k.hat(x // 3, z // 3, 7) * 1.6
        sut = math.hypot(x - 8, z + 3)
        if sut < 8:
            h = min(h, 1 + max(0, sut - 4) * 2.2)
        return max(1, round(h))

    o = {(x, z): h_doi(x, z) for x in range(-25, 20) for z in range(-18, 20)}
    o = {p: h for p, h in o.items() if h}
    for (x, z), h in o.items():
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            k.dat((x, y, z), "san" if y == h else "tuong")
    ham = Ham()
    ham.nhanh(-4, 17, "north", 17, 1)
    ham.phong(-8, 0, -3, 3, 1, 4)
    ham.nhanh(-9, 0, "west", 10, 1)
    ham.phong(-20, -16, -3, 3, 1)
    ham.nhanh(-4, -4, "north", 8, 1)
    ham.phong(-7, -1, -13, -11, 1)
    ham.nhanh(1, -1, "east", 14, 1)  # thông ra đáy hố sụt: lối tắt
    ham.nhanh(-13, 1, "south", 10, 1, ray=False)
    ham.khoet(k, tran_den=0)
    # tầng hai: thang từ buồng giữa lên hành lang trên, ra đỉnh đồi
    ten = k.chon("bac", (0, 0, 0))
    for i in range(1, 6):
        for v in (0, 1):
            k.dat((-8 + i - 1, i, 3 - v), f"{ten}[facing=east,half=bottom]")
            for y in range(1, i):
                k.dat((-8 + i - 1, y, 3 - v), "tuong")
            k.khoet((-8 + i - 1, i + 1, 3 - v), (-8 + i - 1, i + 3, 3 - v))
    for x in range(-3, 3):
        for z in (2, 3):
            k.dat((x, 5, z), "san")
            k.khoet((x, 6, z), (x, 8, z))
    for i in range(1, 12):
        y = 5 + i
        for v in (0, 1):
            x, z = 1 + v, 2 - i
            for yy in range(max(1, y - 2), y):
                if not k.co((x, yy, z)) and yy > 3:
                    k.dat((x, yy, z), "tuong")
            k.dat((x, y, z), f"{ten}[facing=north,half=bottom]")
            k.khoet((x, y + 1, z), (x, y + 3, z))
        if y >= h_doi(1, 2 - i):
            break
    for (x, z) in [(8 + a, -3 + b) for a, b in vong_tron(7.5)]:
        h = o.get((x, z), 0)
        if not h:
            k.dat((x, 0, z), "san")
        thong(k, [(x, z)], h + 4, h + 1)
    k.lam_cu(("east", "south"), 0.55, 0.65)
    ham.trang_tri(k)
    # giàn gãy trên đỉnh: hai cột chính dày đôi còn đứng, hai cột sau cụt, nửa bánh xe còn mắc trên xà, bánh kia lăn xuống hố
    dinh = h_doi(-11, -2) + 8
    for x, z, t in ((-15, -4, dinh), (-7, -4, dinh), (-15, 2, dinh - 5), (-7, 2, h_doi(-7, 2) + 2)):
        for dx in (0, 1):
            k.cot(x + dx, z, h_doi(x + dx, z), t, "cot")
    for y in (dinh, dinh - 4):
        xa(k, (-15, y, -4), (-6, y, -4))
    xa(k, (-15, dinh - 5, 2), (-15, dinh - 5, -4))
    xa(k, (-14, dinh - 9, -4), (-7, dinh - 1, -4))
    banh_xe(k, -11, dinh + 4, -4, 3, "x")
    banh_xe(k, 8, 5, -3, 3, "z")
    k.dat((8, 1, -3), "cot")
    k.ruong((-19, 1, 0), 3, "east")
    k.ruong((-6, 1, -13), 2, "south")
    k.ruong((8, 2, -1), 1, "south")
    k.dat((8, 1, -1), "trang_tri")
    for a, b in ((-8, -2), (0, 2)):
        dong_da(k, a, b, 1, 1.5, 2.3)
    nen_dat(k, [(x, z) for x in (-7, -1) for z in (18,)])
    for x in (-7, -1):
        cot_den(k, x, 18, 1, 2)
    k.moc("be", (-4, 1, 0))
    k.moc("be", (-18, 1, -1))
    k.moc("be", (8, 2, 1))
    nen_dat(k, [(-4 + v, z) for v in (-2, -1, 0, 1, 2) for z in range(15, 20)])
    thong(k, [(-4 + v, z) for v in (-1, 0, 1) for z in range(17, 20)], 4)
    k.moc("cua", (-4, 1, 19))


# ---------------------------------------------------------------- 4. cầu goòng
def cau_goong(k, ts):
    H, san1, san2 = ts["cao"], 7, 13
    for x in range(-22, 23):
        for z in range(-5, 6):
            if abs(z) <= 3 or x < -12 or 12 < x:
                k.dat((x, 0, z), "san")
                thong(k, [(x, z)], 3)
    # trụ cầu từng đôi, giằng chữ X
    for x in range(-12, 13, 8):
        for z in (-3, 3):
            tru_go(k, x, z, 1, san1 - 1)
        xa(k, (x, 4, -3), (x, 4, 3), "phien")
        xa(k, (x, san1 - 1, -3), (x, san1 - 1, 3))
    for x in range(-16, 19):
        for z in range(-3, 4):
            k.dat((x, san1, z), "san" if abs(z) < 3 else "cot")
        k.khoet((x, san1 + 1, -2), (x, san1 + 3, 2))
        for z in (-3, 3):
            if x % 3:
                k.dat((x, san1 + 1, z), "rao")
    for x in range(-13, 16):
        k.dat((x, san1 + 1, 0), "rail[shape=east_west]")
    # tháp đầu tây: bốn cột cao, sàn hai tầng, bánh xe trên đỉnh
    for x in (-21, -15):
        for z in (-4, 4):
            tru_go(k, x, z, 1, H)
    for y in (san2, H):
        for z in (-4, 4):
            xa(k, (-21, y, z), (-15, y, z))
        for x in (-21, -15):
            xa(k, (x, y, -4), (x, y, 4))
    for x in range(-20, -15):
        for z in range(-3, 4):
            k.dat((x, san1, z), "san")
            k.dat((x, san2, z), "san")
            k.khoet((x, san1 + 1, z), (x, san1 + 3, z))
            k.khoet((x, san2 + 1, z), (x, san2 + 3, z))
    k.mai_doc((-22, 0, -5), (-14, 0, 5), H + 1, truc="z")
    banh_xe(k, -12, H - 3, 0, 3, "x")
    xa(k, (-15, H, 0), (-13, H, 0))
    k.dat((-12, H, 0), "cot")
    day_xich(k, -9, 0, san1 + 5, H - 3)
    k.co_y_treo((-12, san1 + 5, -1), (-8, H, 1), "cáp tời")
    # tháp nhỏ đầu đông: chòi gác có mái
    for x in (16, 21):
        for z in (-3, 3):
            tru_go(k, x, z, 1, san1 + 5)
    for x in range(16, 22):
        for z in range(-3, 4):
            k.dat((x, san1, z), "san")
    k.khoet((17, san1 + 1, -2), (20, san1 + 4, 2))
    k.vom((19, san1 + 6, 0), 4.4, "mai", 1.5, True, 0.8)
    # hai dây cáp chính võng từ đỉnh tháp xuống chòi đông, thanh giằng ngang nối đôi cáp, ba toa goòng treo lủng lẳng
    def cao_cap(x):
        t = (x + 15) / 31
        return round(H + (san1 + 6 - H) * t + 3.2 * math.sin(math.pi * t))
    for x in range(-15, 17):
        y = cao_cap(x)
        for z in (-3, 3):
            k.dat((x, y, z), "cot")
            k.hop((x, min(y - 1, cao_cap(min(x + 1, 16))), z), (x, y - 1, z), "mai")
        if x % 4 == 0:
            for z in range(-2, 3):
                k.dat((x, y, z), "cot")
        if x % 8 == 4:
            k.dat((x, y + 1, -3), "nhan")
            k.dat((x, y + 1, 3), "nhan")
    for x, day_toa in ((-4, 13), (4, 12), (12, 12)):
        y = cao_cap(x)
        if y - 1 <= day_toa + 2:
            continue
        for yy in range(day_toa + 3, y):
            k.dat((x, yy, 0), "iron_chain[axis=y]")
        k.hop((x - 1, day_toa, -1), (x + 1, day_toa + 1, 1), "mai")
        k.hop((x - 1, day_toa + 1, 0), (x + 1, day_toa + 1, 0), "raw_copper_block")
        k.dat((x, day_toa + 2, 0), "nhan")
    # bậc thang: mặt đất lên sàn một (đầu đông), sàn một lên sàn hai (tháp tây)
    ten = k.chon("bac", (0, 0, 0))
    for i in range(1, san1 + 1):
        x = 4 + i
        for z in (4, 5):
            for y in range(1, i):
                k.dat((x, y, z), "tuong")
            k.dat((x, i, z), f"{ten}[facing=east,half=bottom]")
            k.khoet((x, i + 1, z), (x, i + 3, z))
    for x in range(12, 16):
        for z in (4, 5):
            k.dat((x, san1, z), "san")
            k.khoet((x, san1 + 1, z), (x, san1 + 3, z))
    for x in (12, 13, 14):
        k.khoet((x, san1 + 1, 3), (x, san1 + 2, 3))
    for i in range(1, san2 - san1 + 1):
        x = -9 - i
        for z in (-2, -1):
            k.dat((x, san1 + i, z), f"{ten}[facing=west,half=bottom]")
            for y in range(san1 + 1, san1 + i):
                k.dat((x, y, z), "tuong")
            k.khoet((x, san1 + i + 1, z), (x, san1 + i + 3, z))
    k.lam_cu("east", 0.3, 0.1)
    for x, z in ((-20, 3), (-16, -3), (20, 2), (17, -2)):
        cot_den(k, x, z, san1 + 1, 2)
    for x, z in ((-18, -5), (0, -4), (18, -5)):
        k.dat((x, 0, z), "san")
        cot_den(k, x, z, 1, 2)
    k.ruong((-19, san2 + 1, 0), 3, "east")
    k.ruong((20, san1 + 1, 0), 2, "west")
    k.ruong((-18, 1, -2), 1, "east")
    # năm ngọn đèn: mỗi ngọn một đống quặng khác nhau để nhận chỗ
    for x, chan, z, vat in ((-4, 1, 0, "raw_copper_block"), (12, 1, -1, "raw_iron_block"), (2, san1 + 1, -2, "amethyst_block"),
                            (-19, san1 + 1, -2, "raw_gold_block"), (-19, san2 + 1, 2, "coal_block")):
        k.dat((x - 1, chan, z), vat)
        k.moc("be", (x, chan, z))
    for x, z in ((-8, -1), (6, 0)):
        dong_da(k, x, z, 1, 1.5, 2.4)
    k.moc("cua", (22, 1, 0))


# ---------------------------------------------------------------- 5. miệng vực
def mieng_vuc(k, ts):
    sau, R = 10, 9  # giếng sâu 10, bán kính lòng 9
    for x, z in vong_tron(18.3):
        d = math.hypot(x, z)
        g = math.degrees(math.atan2(z, x)) % 360
        if d <= R:
            for y in range(-sau + 1, 4):
                k.khi((x, y, z))
            k.dat((x, -sau, z), "san")
            if abs(d - 4) < 0.6:
                k.dat((x, -sau, z), "nhan")
            continue
        for y in range(-sau, 1):
            if d <= R + 4:
                k.dat((x, y, z), "tuong")
        rang = 1 - abs(((g / 51.43) % 1) - 0.5) * 2  # bảy răng
        h = (ts["cao"] - abs(d - 12.5) * 1.5) * (0.35 + 0.65 * rang ** 1.6)
        if d > 16:
            h = min(h, 2)
        ham_tren = min(g, 360 - g, abs(g - 180))  # hai hàm đá đông tây há lên trời, mép lởm chởm như răng
        if ham_tren < 58 and 12.2 < d <= 16.8:
            h = max(h, 9 + 17 * math.cos(math.radians(ham_tren * 90 / 58)) - abs(d - 14) * 1.6 - (4 if int(ham_tren // 5) % 2 else 0))
        h = max(0, round(h + k.hat(x // 2, z // 2, 3) - 0.5))
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            k.dat((x, y, z), "tuong" if y < h else "cot")
    ham = Ham()
    chan = -sau + 1
    for huong in NGANG:
        dx, dz = XEP[huong]
        cx, cz = ham.nhanh(dx * R, dz * R, huong, 8, chan)
        ham.phong(cx - 2, cx + 2, cz - 2, cz + 2, chan)
    ham.khoet(k, tran_den=0)
    # bậc xoắn bám thành giếng: từ mép nam đi ngược chiều kim đồng hồ xuống đáy
    o_vong = [(x, z) for x, z in vong_tron(R + 0.3, R - 2.6)]
    goc = lambda x, z: (90 - math.degrees(math.atan2(z, x))) % 360
    for x, z in o_vong:
        g = goc(x, z)
        muc = -min(sau - 1, max(0, int((g - 8) / 25)))
        if 8 + 25 * (sau - 1) + 18 < g < 352:
            continue
        for y in range(muc, 4):
            k.khi((x, y, z))
        k.dat((x, muc, z), "san")
        k.dat((x, muc - 1, z), "tuong")
    # cửa: khe xẻ qua vành đá phía nam
    for z in range(R - 1, 20):
        for x in (-2, -1, 0, 1, 2):
            if abs(x) == 2:
                for y in range(1, 3):
                    if z > R + 1:
                        k.dat((x, y, z), "tuong")
                continue
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 4, z))
    k.lam_cu("west", 0.3, 0.15)
    ham.trang_tri(k)
    # cáp chăng ngang miệng giếng, buông đèn xuống đáy
    xa(k, (-13, 17, 0), (13, 17, 0), "cot")
    for x in (-10, 10):  # nách chống dưới đầu dầm
        xa(k, (x, 16, 0), (x + (3 if x > 0 else -3), 13, 0), "cot")
    for x in (-4, 4):
        day_xich(k, x, 0, -3, 16)
        k.den((x, -3, 0), xich=1)
        k.co_y_treo((x, -5, 0), (x, 16, 0), "đèn thả giếng")
    k.ruong((-19, chan, 0), 4, "east")
    k.ruong((19, chan, 0), 2, "west")
    k.ruong((0, chan, -19), 3, "south")
    k.moc("be", (0, chan, 0))
    for x, z in ((-3, -3), (3, 3), (3, -3)):
        dong_da(k, x, z, chan, 1.2, 2.3)
    for x, z in ((-6, 0), (6, 0), (0, -6)):
        cot_den(k, x, z, chan, 2)
    for x in (-2, 2):
        cot_den(k, x, 19, 1, 2)
    k.moc("cua", (0, 1, 19))


# ---------------------------------------------------------------- 6. hoa thị
def hoa_thi(k, ts):
    n, dai = ts["nhanh"], 21
    canh = [math.radians(-90 + 360 * i / n) for i in range(n)]

    def gan(x, z):
        """(khoảng cách tới trục cánh gần nhất, quãng đường dọc cánh ấy)."""
        ra = (99, 0)
        for g in canh:
            u, v = x * math.cos(g) + z * math.sin(g), -x * math.sin(g) + z * math.cos(g)
            if 0 <= u <= dai:
                ra = min(ra, (abs(v), u))
        return ra

    o = {}
    for x in range(-25, 26):
        for z in range(-25, 26):
            d = math.hypot(x, z)
            v, u = gan(x, z)
            dau = min(math.hypot(x - dai * math.cos(g), z - dai * math.sin(g)) for g in canh)
            if d <= 8 or v <= 2.2 or dau <= 4:
                o[x, z] = -3
            elif v <= 4.6 or d <= 10 or dau <= 6:
                o[x, z] = 2 + (k.hat(x // 3, z // 3, 9) > 0.55)
    for (x, z), c in o.items():
        if c < 0:
            k.dat((x, c, z), "san")
            for y in range(c + 1, 5):
                k.khi((x, y, z))
        else:
            for y in range(-3, c + 1):
                k.dat((x, y, z), "san" if y == c else "tuong")
    chan = -2
    # tháp giữa: chòi gỗ bốn chân, mái nón
    H = ts["cao"]
    for x in (-3, 3):
        for z in (-3, 3):
            tru_go(k, x, z, chan, H)
    for y in (4, H):
        for x in range(-3, 4):
            for z in range(-3, 4):
                if y == H or max(abs(x), abs(z)) == 3:
                    k.dat((x, y, z), "cot")
    k.mai_non((0, H + 1, 0), 5.2, 6)
    # giếng tời ở đầu mỗi cánh
    dau = []
    for i, g in enumerate(canh):
        cx, cz = round(dai * math.cos(g)), round(dai * math.sin(g))
        dau.append((cx, cz))
        doc = huong_gan(math.cos(g), math.sin(g))
        px, pz = -XEP[doc][1], XEP[doc][0]
        for s in (-3, 3):
            tru_go(k, cx + px * s, cz + pz * s, chan, 5 + (i % 2))
        xa(k, (cx - 3 * px, 5 + (i % 2), cz - 3 * pz), (cx + 3 * px, 5 + (i % 2), cz + 3 * pz))
        banh_xe(k, cx, 6 + (i % 2) + 1, cz, 2, "x" if pz == 0 else "z")
        day_xich(k, cx, cz, 2, 5 + (i % 2) - 1)
    # dốc lên bờ ở cánh phía đông bắc: lối tắt lên nóc bờ đá
    ten = k.chon("bac", (0, 0, 0))
    for i in range(5):
        for z in (-1, 0):
            x, y = 6 + i, chan + i
            for yy in range(chan, y):
                k.dat((x, yy, z + 9), "tuong")
            k.dat((x, y, z + 9), f"{ten}[facing=east,half=bottom]")
            k.khoet((x, y + 1, z + 9), (x, y + 3, z + 9))
    # cửa: dốc từ mép nam đi xuống
    ham = Ham()
    z0 = max(z for x, z in o) + 1
    for z in range(9, z0 + 1):
        muc = min(0, max(-3, z - 13))
        for x in (-2, -1, 0, 1, 2):
            for y in range(-3, muc + 1):
                k.dat((x, y, z), "tuong")
            k.dat((x, muc, z), "san" if muc in (-3, 0) else f"{ten}[facing=south,half=bottom]")
            k.khoet((x, muc + 1, z), (x, muc + 4, z))
    k.lam_cu("west", 0.45, 0.1)
    for i, (cx, cz) in enumerate(dau):
        g = canh[i]
        mat = huong_gan(-math.cos(g), -math.sin(g))
        x, z = round((dai + 2) * math.cos(g)), round((dai + 2) * math.sin(g))
        if i in (0, 1, 4):
            k.ruong((x, chan, z), (3, 2, 1)[(0, 1, 4).index(i)], mat)
        else:
            dong_da(k, x, z, chan, 1.5, 2.4, "trang_tri")
        u, v = round(12 * math.cos(g) - 1.5 * math.sin(g)), round(12 * math.sin(g) + 1.5 * math.cos(g))
        cot_den(k, u, v, chan, 3)
    k.dat((dau[4][0], chan, dau[4][1] - 1), "decorated_pot")  # bình nước cạnh tời thứ năm
    for x, z in ((-4, -5), (4, -5), (-5, 3), (5, 3)):
        dong_da(k, x, z, chan, 1.2, 2.2)
    k.moc("be", (0, chan, 0))
    k.moc("be", (dau[1][0], chan, dau[1][1] + 1))
    k.moc("be", (dau[4][0], chan, dau[4][1] + 1))
    k.den((0, 4, 3), xich=2)
    k.moc("cua", (0, 1, z0))


# ---------------------------------------------------------------- 7. song tháp
def song_thap(k, ts):
    H, sau = ts["cao"], 6
    for x in range(-21, 22):
        for z in range(-19, 19):
            if abs(x) + max(0, z - 8) * 2 > 21:
                continue
            k.dat((x, 0, z), "san")
            thong(k, [(x, z)], 6 if max(abs(x), abs(z)) <= 11 else 4)
            if max(abs(x), abs(z)) == 8 and (x + z) % 2 == 0:
                k.dat((x, 0, z), "nhan")
    # bãi đá thải chữ L: tây và nam-tây, giật ba bậc
    for x in range(-21, -12):
        for z in range(-8, 14):
            if abs(x) + max(0, z - 8) * 2 > 21:
                continue
            h = min(6, 2 * (-12 - x) // 2 + 1, max(1, 13 - z))
            for y in range(1, h + 1):
                k.dat((x, y, z), "tuong" if y < h else "trang_tri")
    # hai tháp
    for cx in (-12, 12):
        gian_a(k, cx, -13, 1, H - (cx > 0) * 5, 6, day=4, banh=3)
        day_xich(k, cx, -13, 6, H - 4 - (cx > 0) * 5)
        k.co_y_treo((cx, 2, -13), (cx, H, -13), "cáp tời")
    # cầu cổng nối hai tháp, gác lên đúng tầng giằng của giàn
    y = 12
    for x in range(-8, 9):
        for z in (-14, -13, -12):
            k.dat((x, y, z), "san" if z == -13 else "cot")
        k.dat((x, y + 1, -14), "rao")
        k.dat((x, y + 1, -12), "rao")
    for s in (-1, 1):
        xa(k, (s * 8, y - 5, -13), (s * 2, y - 1, -13), "cot")
        xa(k, (s * 8, y - 5, -13), (s * 10, y - 5, -13), "cot")
    ham = Ham()
    chan = -sau + 1
    ham.doc(k, -12, -6, "north", sau, 1)
    ham.doc(k, 12, -6, "north", sau, 1)
    ham.phong(-15, -9, -17, -13, chan, 4)
    ham.phong(9, 15, -17, -13, chan, 4)
    ham.nhanh(-8, -15, "east", 17, chan)  # hầm nối hai chân tháp: lối tắt
    ham.nhanh(0, -16, "north", 1, chan)
    ham.phong(-3, 3, -18, -17, chan)
    ham.nhanh(-12, -12, "south", 9, chan, ray=False)
    ham.phong(-16, -8, -3, 1, chan)
    ham.khoet(k, tran_den=0)
    for cx in (-12, 12):
        for v in (-1, 0, 1):
            k.khoet((cx + v, 1, -11), (cx + v, 3, -7))
    k.lam_cu("north", 0.35, 0.4)
    ham.trang_tri(k)
    k.ruong((-14, chan, 1), 2, "north")
    k.ruong((0, chan, -18), 3, "south")
    k.ruong((14, chan, -16), 1, "west")
    for x, z in ((-6, -5), (6, -5), (6, 7), (-6, 7)):
        be_da(k, x, z, 1)
    for x, z in ((-10, 9), (10, 9), (10, -9), (-10, -9)):
        cot_den(k, x, z, 1, 3)
    for x, z in ((15, -2), (16, 6)):
        dong_da(k, x, z, 1, 3, 3.2)
    for x in (-14, -10):
        cot_den(k, x, -1, chan, 1)
    for x in (-3, 3):
        cot_den(k, x, 17, 1, 2)
    k.moc("cua", (0, 1, 18))


DANG = {"giat_cap": giat_cap, "mong_ngua": mong_ngua, "doi_sup": doi_sup, "cau_goong": cau_goong,
        "mieng_vuc": mieng_vuc, "hoa_thi": hoa_thi, "song_thap": song_thap}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](k, ts)
    return k
