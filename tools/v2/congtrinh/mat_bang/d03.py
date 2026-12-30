"""d03 Cầu Dẫn Nước: dãy vòm đỡ một máng nước, người đi thẳng trên cao. Lên bằng dốc gạch ở đầu cầu hoặc ở chỗ đứt, lối tắt là thang bám chân trụ.

Cách làm: mỗi nhánh cầu là một đường gấp khúc trên mặt bằng; mỗi ô (x, z) được hỏi "cách đường bao xa (d), đã đi dọc bao nhiêu (s)".
d quyết định lòng máng, lối đi, gờ; s quyết định trụ, vòm, chỗ đứt, dốc lên. Nhờ vậy cầu thẳng, cầu gãy góc hay cầu vòng tròn đều dùng chung một phép vẽ."""
import math

from nen import HUONG, NGANG, NGUOC, KHI, Khuon, cong, huong_gan, loai

#   hinh     sơ đồ: thang, chu_l, vong, chu_thap, ziczac, song_song, chu_u
#   co       nửa bề ngang của sơ đồ (vòng tròn thì là bán kính)
#   cao      mặt cầu (lớp lát); ha: nhánh, đoạn sau thấp hơn đoạn trước mấy khối (bậc thác)
#   tang     một hay hai tầng vòm; so_vom: số vòm trên mỗi nhánh
#   dut      chỗ đứt: [nhánh, vị trí đầu theo phần chiều dài, dài mấy khối, dốc lên từ đầu nào: "dau" | "cuoi" | "khong"]
#   thap     tháp nước: [x, z, nửa cạnh, chiều cao]; so_be: số mốc việc
BIEN_THE = [
    {"hinh": "thang", "co": 27, "cao": 13, "ha": 0, "tang": 2, "so_vom": 6, "dut": [[0, 0.38, 10, "dau"]], "thap": [], "so_be": 5},
    {"hinh": "chu_l", "co": 17, "cao": 10, "ha": 0, "tang": 1, "so_vom": 7, "dut": [[0, 0.74, 7, "khong"]], "thap": [[-17, 17, 4, 24]], "so_be": 4},
    {"hinh": "vong", "co": 18, "cao": 9, "ha": 0, "tang": 1, "so_vom": 12, "dut": [[0, 0.02, 12, "cuoi"], [0, 0.56, 11, "cuoi"]], "thap": [[0, 0, 2, 26]], "so_be": 5},
    {"hinh": "chu_thap", "co": 21, "cao": 8, "ha": 0, "tang": 1, "so_vom": 5, "dut": [[1, 0.0, 8, "cuoi"]], "thap": [[0, 0, 5, 17]], "so_be": 3},
    {"hinh": "ziczac", "co": 21, "cao": 12, "ha": 1, "tang": 1, "so_vom": 11, "dut": [[0, 0.64, 6, "khong"]], "thap": [], "so_be": 3},
    {"hinh": "song_song", "co": 20, "cao": 11, "ha": 0, "tang": 2, "so_vom": 5, "dut": [[0, 0.7, 7, "khong"]], "thap": [[0, 0, 4, 28]], "so_be": 1},
    {"hinh": "chu_u", "co": 17, "cao": 15, "ha": 0, "tang": 2, "so_vom": 9, "dut": [[0, 0.62, 16, "dau"]], "thap": [[-17, -17, 3, 22], [-17, 17, 3, 22]], "so_be": 3},
]


def so_do(ten, c):
    """Các nhánh cầu, mỗi nhánh một dãy điểm (x, z)."""
    if ten == "thang":
        return [[(-c, 0), (c, 0)]]
    if ten == "chu_l":
        return [[(-c, -c), (-c, c), (c, c)]]
    if ten == "vong":
        return [[(c * math.cos(math.radians(g)), c * math.sin(math.radians(g))) for g in range(90, 451, 6)]]
    if ten == "chu_thap":
        return [[(-c, 0), (c, 0)], [(0, -c), (0, c)]]
    if ten == "ziczac":
        a, b = c // 3, round(c * 0.65)
        return [[(-c, -b), (-a, -b), (-a, b), (a, b), (a, -b), (c, -b)]]
    if ten == "song_song":
        return [[(-c, -9), (c, -9)], [(-c, 9), (c, 9)], [(0, -9), (0, 9)]]
    return [[(-c, -c), (-c, c), (c, c), (c, -c)]]


class Duong:
    """Phần thuần toán của một nhánh: chiếu điểm lên đường, lấy điểm theo quãng đường."""

    def __init__(self, diem):
        self.doan, s = [], 0.0
        for a, b in zip(diem, diem[1:]):
            d = math.dist(a, b)
            self.doan.append((s, d, a, ((b[0] - a[0]) / d, (b[1] - a[1]) / d)))
            s += d
        self.dai = s

    def gan(self, x, z):
        """(cách đường bao xa, quãng s của điểm gần nhất, số đoạn)."""
        tot = None
        for i, (s0, d, a, u) in enumerate(self.doan):
            t = max(0.0, min(d, (x - a[0]) * u[0] + (z - a[1]) * u[1]))
            cach = math.hypot(x - a[0] - u[0] * t, z - a[1] - u[1] * t)
            if tot is None or cach < tot[0] - 1e-9:
                tot = (cach, s0 + t, i)
        return tot

    def tai(self, s):
        """(điểm, hướng đi) tại quãng s."""
        for s0, d, a, u in self.doan:
            if s <= s0 + d + 1e-9:
                break
        t = max(0.0, min(d, s - s0))
        return (a[0] + u[0] * t, a[1] + u[1] * t), u

    def o(self, s, v=0):
        """Ô (x, z) tại quãng s, lệch ngang v (dương là bên phải theo chiều đi)."""
        (x, z), (ux, uz) = self.tai(s)
        return round(x - uz * v), round(z + ux * v)


class Cau:
    def __init__(self, ts, k):
        self.ts, self.k = ts, k
        self.nhanh = [Duong(d) for d in so_do(ts["hinh"], ts["co"])]

    def cao(self, i, doan):
        return self.ts["cao"] - self.ts["ha"] * (i + doan // 2)

    def mo_dau(self, i):
        """(đầu s=0 có dốc xuống đất không, đầu cuối có không). Đầu nối vào nhánh khác hoặc đụng tháp thì không."""
        h = self.ts["hinh"]
        if h == "vong":
            return False, False
        if h == "song_song":
            return (True, False) if i == 0 else (False, True) if i == 1 else (False, False)
        if h in ("chu_l", "chu_u"):
            return False, True
        return True, True

    def nhip_tru(self, i):
        return self.nhanh[i].dai / self.ts["so_vom"]

    def cach_tru(self, i, s):
        n = self.nhip_tru(i)
        return abs(s - round(s / n) * n)

    def mat(self, i, s, doan):
        """(cao mặt đi tại quãng s, loại): "cau" còn lành, "doc" dốc gạch, "dut" đã sập."""
        d, h = self.nhanh[i], self.cao(i, doan)
        dau, cuoi = self.mo_dau(i)
        if dau and s < h:
            return max(0, round(s)), "doc"
        if cuoi and s > d.dai - h:
            return max(0, round(d.dai - s)), "doc"
        for j, vi, dai, ben in self.ts["dut"]:
            a = vi * d.dai
            if j == i and a < s < a + dai:
                t = h - round(s - a if ben == "dau" else a + dai - s)
                return (t, "doc") if ben != "khong" and t > 0 else (0, "dut")
        return h, "cau"


def cot_cau(k, c, x, z, cach, i, s, doan):
    """Dựng một cột ô của cây cầu theo vị trí (cách đường, quãng s)."""
    ts, h = c.ts, c.cao(i, doan)
    top, kieu = c.mat(i, s, doan)
    n, tru = c.nhip_tru(i), c.cach_tru(i, s) <= 1.3
    if kieu == "dut":
        if tru and cach <= 2.2:  # chân trụ còn đứng trơ sau khi mặt cầu sập
            for y in range(1, 2 + int(k.hat(round(s / n), i, 81) * h * 0.6) + int(k.hat(x, z, 82) * 2)):
                k.dat((x, y, z), "tuong")
        elif cach <= 3 and k.hat(x // 2, z // 2, 83) < 0.45:
            for y in range(1, 2 + int(k.hat(x, z, 84) * 2)):
                k.dat((x, y, z), "trang_tri" if k.hat(x, y, z, 85) < 0.25 else "tuong")
        return
    if kieu == "doc":
        if cach <= 2.2:
            for y in range(1, top + 1):
                k.dat((x, y, z), "cot" if cach > 1.7 else "tuong")
            if top:
                k.dat((x, top, z), "san")
        return
    nua = n / 2 - 1.3
    lech = abs(s % n - n / 2)
    tang = [(0, h, n)] if ts["tang"] == 1 else [(0, round(h * 0.55), n), (round(h * 0.55), h, n / 2)]
    for so, (day, tran, buoc) in enumerate(tang):
        ban = max(0.6, buoc / 2 - (1.3 if so == 0 else 0.8))
        giua = abs(s % buoc - buoc / 2)
        beo = 2.7 if so == 0 else 1.8  # tầng trên hẹp hơn, chừa gờ đi bộ trên đỉnh tầng dưới
        if cach > beo:
            continue
        vom = min(ban, max(1, tran - day - 3))
        for y in range(day + 1, tran):
            mo = giua < ban and y <= tran - 2 - vom + vom * math.sqrt(1 - (giua / ban) ** 2)
            if not mo:
                k.dat((x, y, z), "cot" if so == 0 and buoc / 2 - giua < 0.7 and cach > 1.7 else "tuong")
    if ts["tang"] == 2 and cach <= 2.7:
        k.dat((x, round(h * 0.55), z), "cot" if cach > 1.8 else "san")
    if cach <= 2.7:
        k.dat((x, h - 1, z), "tuong")
        if cach > 1.7:
            k.dat((x, h, z), "cot")
            k.dat((x, h + 1, z), "rao")
        else:
            k.dat((x, h, z), "san")
            if cach < 0.6:
                k.khi((x, h, z))
    elif cach <= 3.7 and c.cach_tru(i, s) <= 0.8 and lech >= nua:  # trụ ốp
        cao = max(2, round(h * 0.38))
        for y in range(1, cao):
            k.dat((x, y, z), "tuong")
        k.dat((x, cao, z), "phien")


def thap_nuoc(k, ts, vung, dx, dz, r, cao):
    """Tháp nước vuông: phòng dưới đất, phòng ngang mặt cầu, thang leo suốt, đỉnh có lỗ châu mai."""
    h = ts["cao"]
    for y in range(0, cao + 1):
        for x in range(dx - r, dx + r + 1):
            for z in range(dz - r, dz + r + 1):
                vien = x in (dx - r, dx + r) or z in (dz - r, dz + r)
                goc = x in (dx - r, dx + r) and z in (dz - r, dz + r)
                if y in (0, h, cao):
                    k.dat((x, y, z), "cot" if vien else "san")
                elif vien:
                    k.dat((x, y, z), "cot" if goc else "tuong")
                else:
                    k.khi((x, y, z))
    for m in NGANG:  # cửa dưới đất và cửa ra mặt cầu, bốn phía; khe đèn phía trên
        mx, _, mz = HUONG[m]
        for y0 in (1, h + 1):
            for v in (-1, 0, 1) if r >= 3 else (0,):
                for y in range(y0, y0 + 3):
                    k.khoet((dx + mx * r - mz * v, y, dz + mz * r + mx * v), (dx + mx * r - mz * v, y, dz + mz * r + mx * v))
        for y in range(h + 6, cao - 2, 5):
            k.khoet((dx + mx * r, y, dz + mz * r), (dx + mx * r, y + 1, dz + mz * r))
        k.dat((dx + mx * r, min(cao - 1, h + 5), dz + mz * r), "sang")
    for x in range(dx - r, dx + r + 1):
        for z in range(dz - r, dz + r + 1):
            if (x in (dx - r, dx + r) or z in (dz - r, dz + r)) and (x + z) % 2 == 0:
                k.dat((x, cao + 1, z), "tuong")
    if vung == "bien_sau":  # bể chứa phình ra ở đỉnh, một góc đã vỡ
        R = r + 1
        for x in range(-R, R + 1):
            for z in range(-R, R + 1):
                if max(abs(x), abs(z)) != R or (x > 1 and z > 1):
                    continue
                if (x + z) % 2:  # răng đỡ dưới đáy bể
                    k.dat((dx + x, cao - 5, dz + z), "tuong")
                for y in range(cao - 4, cao + 2):
                    k.dat((dx + x, y, dz + z), "cot" if y in (cao - 4, cao) else "tuong")
                if (x + z) % 2 == 0:
                    k.dat((dx + x, cao + 2, dz + z), "rao")
    elif vung == "nui_bang":
        k.mai_non((dx, cao + 1, dz), r - 0.5, 6, "mai")
    elif vung == "co_may":
        k.vom((dx, cao + 1, dz), r - 0.5, "mai", day=1.0, ruot=True, cao=1.2)
        k.dat((dx, cao + 1 + math.ceil((r - 0.5) * 1.2), dz), "nhan")
    elif vung == "the_end":
        for y in range(cao + 1, cao + 6):
            k.dat((dx, y, dz), "cot")
        k.den((dx, cao + 6, dz))
    # cột thang ở góc trong, xuyên sàn mặt cầu
    tx, tz = dx - r + 1, dz - r + 1
    for y in range(1, h + 1):
        k.dat((tx - 1, y, tz), "tuong")
    k.thang_leo((tx, 1, tz), h, "east")
    k.khoet((tx, h + 1, tz), (tx, h + 2, tz))
    k.den((dx, h, dz), xich=1)
    k.den((dx, cao, dz), xich=1)


def dung(ts, vung, r):
    k = Khuon(vung, r)
    c = Cau(ts, k)
    X = max(abs(p) for d in c.nhanh for _, l, a, u in d.doan for p in (a[0], a[0] + u[0] * l, a[1], a[1] + u[1] * l))
    X = int(round(X)) + 5

    # A. Mỗi ô nhận vị trí theo nhánh gần nhất.
    o = {}
    for x in range(-X, X + 1):
        for z in range(-X, X + 1):
            cach, i, s, doan = min((g[0], i, g[1], g[2]) for i, g in enumerate(d.gan(x, z) for d in c.nhanh))
            if cach <= 4.5:
                o[x, z] = (cach, i, s, doan)

    # B. Dọn khoảng trời quanh cầu rồi mới dựng: vòm, lối dưới chân cầu là không khí thật. Nền lát y = 0.
    for (x, z), (cach, i, s, doan) in o.items():
        k.dat((x, 0, z), "san" if cach <= 3 or k.hat(x // 2, z // 2, 86) < 0.55 else "trang_tri" if vung == "rung_dam" and k.hat(x, z, 87) < 0.2 else "tuong")
        k.khoet((x, 1, z), (x, max(5, c.cao(i, doan) + 4), z))
    # sân trong của cầu khép góc: lát và dọn để đi thẳng qua giữa sân
    if ts["hinh"] in ("vong", "chu_u"):
        co = ts["co"]
        for x in range(-co, co + 1):
            for z in range(-co, co + 1):
                if (x, z) not in o and (ts["hinh"] == "chu_u" or math.hypot(x, z) <= co):
                    duong = abs(x) <= 1 or abs(z) <= 1
                    k.dat((x, 0, z), "san" if duong or k.hat(x // 2, z // 2, 89) < 0.6 else "tuong")
                    k.khoet((x, 1, z), (x, 4, z))
    for (x, z), (cach, i, s, doan) in o.items():
        cot_cau(k, c, x, z, cach, i, s, doan)

    # C. Làm cũ: chỉ gờ, trụ, mái; mặt đi giữ nguyên cho dễ đọc.
    for p, v in list(k.vai.items()):
        if v == "san":
            k.giu(p, p)
    k.lam_cu("west" if vung != "nether" else ("north", "east"), 0.3, 0.7 if vung in ("rung_dam", "bien_sau") else 0.3)

    # D. Dốc gạch thành bậc thang thật.
    ten_bac = k.chon("bac", (0, 0, 0))
    for (x, z), (cach, i, s, doan) in o.items():
        top, kieu = c.mat(i, s, doan)
        if kieu != "doc" or cach > 1.7 or top < 1:
            continue
        u = c.nhanh[i].tai(s)[1]
        len_ = 1 if c.mat(i, s + 1, doan)[0] > c.mat(i, max(0, s - 1), doan)[0] else -1
        k.dat((x, top, z), f"{ten_bac}[facing={huong_gan(u[0] * len_, u[1] * len_)},half=bottom]")
        k.khoet((x, top + 1, z), (x, top + 3, z))

    # E. Tháp nước.
    for dx, dz, nr, cao in ts["thap"]:
        thap_nuoc(k, ts, vung, dx, dz, nr, cao)

    trong_thap = lambda x, z: any(abs(x - t[0]) <= t[2] + 1 and abs(z - t[1]) <= t[2] + 1 for t in ts["thap"])

    # F. Đèn: cọc trên gờ cách quãng, và đèn treo giữa đỉnh vòm để ban đêm đếm được nhịp cầu.
    for i, d in enumerate(c.nhanh):
        s, ben = 4.0, 1
        while s < d.dai - 2:
            x, z = d.o(s, 2 * ben)
            doan = d.gan(x, z)[2]
            h = c.cao(i, doan)
            if c.mat(i, s, doan)[1] == "cau" and not trong_thap(x, z) and k.co((x, h, z)):
                k.dat((x, h + 1, z), "cot")
                k.den((x, h + 2, z))
            s, ben = s + 7, -ben
        n = c.nhip_tru(i)
        for j in range(ts["so_vom"]):
            s = (j + 0.5) * n
            x, z = d.o(s)
            doan = d.gan(x, z)[2]
            tran = round(c.cao(i, doan) * 0.55) if ts["tang"] == 2 else c.cao(i, doan)
            if c.mat(i, s, doan)[1] != "cau" or trong_thap(x, z):
                continue
            y = next((y for y in range(2, tran + 1) if k.dac((x, y, z))), None)
            if y and y >= 4:
                k.den((x, y, z), xich=1)

    # G. Nước còn đọng trong máng: chỉ đổ vào ô không thể tràn.
    nuoc = set()
    for (x, z), (cach, i, s, doan) in o.items():
        h = c.cao(i, doan)
        if cach < 0.6 and c.mat(i, s, doan)[1] == "cau" and not trong_thap(x, z) and k.o.get((x, h, z)) == KHI and k.hat(round(s / c.nhip_tru(i)), i, 88) < 0.65:
            nuoc.add((x, h, z))
    while True:
        ho = {p for p in nuoc if any(q not in nuoc and (not k.co(q) or loai(k.o[q]) != "dac") for q in (cong(p, HUONG[m]) for m in (*NGANG, "down")))}
        if not ho:
            break
        nuoc -= ho
    for p in nuoc:
        k.dat(p, "water")

    # H. Lối tắt: thang bám mặt ngoài trụ, leo thẳng lên lối đi.
    for i, d in enumerate(c.nhanh):
        n = c.nhip_tru(i)
        for j in range(ts["so_vom"] // 2, ts["so_vom"] + 1):
            if _thang_tru(k, c, o, i, j * n, trong_thap):
                break

    viec(k, c, vung, o)
    k.don_vun()
    return k


def _thang_tru(k, c, o, i, s, trong_thap):
    d = c.nhanh[i]
    if not 2 < s < d.dai - 2:
        return False
    for ben in (1, -1):
        x, z = d.o(s, 2 * ben)
        ngoai = d.o(s, 3 * ben)
        h = c.cao(i, d.gan(x, z)[2])
        m = (ngoai[0] - x, ngoai[1] - z)
        if abs(m[0]) + abs(m[1]) != 1 or trong_thap(*ngoai) or o.get(ngoai, (0,))[0] <= 2.7 or c.mat(i, s, d.gan(x, z)[2])[1] != "cau":
            continue
        for y in range(1, h + 1):
            k.dat((x, y, z), "cot")
        k.thang_leo((ngoai[0], 1, ngoai[1]), h, huong_gan(*m))
        k.khoet((ngoai[0], h + 1, ngoai[1]), (ngoai[0], h + 2, ngoai[1]))
        k.khoet((x, h + 1, z), (x, h + 2, z))
        return True
    return False


def _cho_dung(k, x, y, z):
    """Ô (x, y, z) trống và đứng lên khối đặc."""
    return k.o.get((x, y, z)) == KHI and k.dac((x, y - 1, z)) and not k.o[x, y - 1, z][0].endswith("chest") and k.o.get((x, y + 1, z)) == KHI


def _tren_cau(k, c, i, phan, v=1):
    """Ô đứng được trên lối đi, gần quãng phan (0..1) của nhánh i nhất."""
    d = c.nhanh[i]
    for lech in sorted(range(-20, 21), key=abs):
        s = max(0.0, min(d.dai, phan * d.dai + lech * 0.5))
        for ngang in (v, -v):
            x, z = d.o(s, ngang)
            doan = d.gan(x, z)[2]
            h = c.cao(i, doan)
            if c.mat(i, s, doan)[1] == "cau" and _cho_dung(k, x, h + 1, z):
                return x, h + 1, z
    raise ValueError(f"không còn chỗ đứng trên nhánh {i} quanh {phan}")


def viec(k, c, vung, o):
    """Rương, mốc việc, bia, cửa."""
    ts, h = c.ts, c.ts["cao"]
    hinh = ts["hinh"]

    def ruong(p, hang):
        x, y, z = p
        mat = next((m for m in NGANG if k.o.get(cong(p, HUONG[m])) == KHI), "south")
        k.ruong(p, hang, mat)
        if not k.dac((x, y - 1, z)):
            k.dat((x, y - 1, z), "san")

    def be(p):
        k.dat((p[0], p[1] - 1, p[2]), "nhan")
        k.moc("be", p)

    if hinh == "thang":
        for phan in (0.28, 0.35, 0.62, 0.72):
            be(_tren_cau(k, c, 0, phan))
        be((0, 1, 4))
        ruong(_tren_cau(k, c, 0, 0.68), 3)
        ruong((11, 1, -4), 2)
    elif hinh == "chu_l":
        dx, dz = ts["thap"][0][0], ts["thap"][0][1]
        for phan in (0.18, 0.32, 0.55):
            be(_tren_cau(k, c, 0, phan))
        be((dx + 2, 1, dz - 2))
        ruong((dx - 2, h + 1, dz + 2), 3)
        ruong((dx + 2, 1, dz + 2), 1)
    elif hinh == "vong":
        for phan in (0.2, 0.36, 0.72, 0.87):
            be(_tren_cau(k, c, 0, phan))
        be((0, 1, 6))
        ruong(_tren_cau(k, c, 0, 0.46), 4)
        ruong((0, 1, -1), 2)
    elif hinh == "chu_thap":
        for i, phan in ((0, 0.14), (0, 0.86), (1, 0.8)):
            p = _tren_cau(k, c, i, phan)
            k.moc("bia", p)
        ruong((3, 1, 3), 2)
        ruong((3, h + 1, -3), 3)
    elif hinh == "ziczac":
        for phan in (0.2, 0.48, 0.82):
            k.moc("bia", _tren_cau(k, c, 0, phan))
        ruong(_tren_cau(k, c, 0, 0.57), 2)
        ruong(_tren_cau(k, c, 0, 0.92), 1)
    elif hinh == "song_song":
        dx, dz = ts["thap"][0][:2]
        k.dat((dx, 0, dz), "sang")
        be((dx + 2, h + 1, dz + 2))
        ruong((dx + 2, 1, dz - 2), 4)
        ruong(_tren_cau(k, c, 1, 0.28), 2)
        ruong(_tren_cau(k, c, 0, 0.55), 3)
    else:
        for p in ((-6, 1, 0), (6, 1, 0), (0, 1, -8)):
            x, _, z = p
            k.dia((x, 0, z), 2.5, "nhan")
            k.khoet((x - 2, 1, z - 2), (x + 2, 3, z + 2))
            k.moc("be", p)
        for x, z in ((-3, 4), (3, 4), (-3, -4), (3, -4)):  # tường đổ giữa sân để núp
            k.hop((x - 1, 1, z), (x + 1, 2, z), "tuong")
        ruong((ts["thap"][0][0] + 1, 1, ts["thap"][0][1] + 1), 2)
        ruong(_tren_cau(k, c, 0, 0.9), 3)

    # cửa: ô đứng được sát mép khuôn, ưu tiên phía nam
    lo, co = k.goc()
    ra = []
    for (x, z) in o:
        mep = min(x - lo[0], z - lo[2], lo[0] + co[0] - 1 - x, lo[2] + co[2] - 1 - z)
        if mep <= 2 and _cho_dung(k, x, 1, z):
            ra.append((-z, abs(x), mep, x))
    z, _, _, x = min(ra)
    k.moc("cua", (x, 1, -z))
    k.den((x + 2 if _cho_dung(k, x + 2, 1, -z) else x - 2, 1, -z))
