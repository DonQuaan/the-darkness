"""t02 Tháp Canh Gãy: thân tháp rỗng đi được (thang xoắn ôm tường, sàn từng tầng), tường thấp bao quanh, đỉnh gãy.

Bảy biến thể đổi SƠ ĐỒ: tháp gãy có chóp bay, pháo đài vuông, tháp đổ nằm ngang, hai tháp nối cầu, vòng sân có tháp chọc trời,
tháp chuông loe đỉnh, tháp bổ đôi giữa tường cung.
Thân tháp: tường dày 1 hoặc 2, vòng bậc rộng 2 ô áp tường (mỗi nửa khối một nấc), lõi có cột giữa để đỡ sàn và thang leo tắt.
Riêng tháp bổ đôi không có thang xoắn: hai nửa đứng hở mặt vào nhau, mỗi nửa leo bằng thang áp tường."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong, huong_gan

# Góc tính bằng độ: 0 là đông (+x), 90 là nam (+z), 270 là bắc. Cửa chính luôn ở nam.
#   thap      mỗi tháp [x, z, bán kính, cao]      hinh: "tron", "vuong", "luc_giac" (hình của thân tháp)
#   vat       đỉnh gãy vát chừng ấy khối, huong_gay là phía thấp nhất      xe: bề rộng khe bổ đôi thân tháp từ nam sang bắc (khối), hai nửa leo bằng thang, nửa phía huong_gay thấp hơn
#   loe       sàn đỉnh loe ra ngoài thân mấy khối (tháp chuông)             troi: chóp gãy bay cách đỉnh mấy khối
#   quay      bán kính tường thấp bao quanh (0 là không), quay_cao, quay_hinh, quay_ho (cung sập, độ), quay_thap (cao tháp góc)
#   nga       chiều dài khúc thân đổ nằm ngang về phía đông      cau: cao của cầu nối hai tháp đầu (0 là không)
#   so_be     số mốc "be"      hang: hạng rương tốt nhất
MAU_TS = dict(hinh="tron", vat=6, huong_gay=330, xe=0, loe=0, troi=0, quay=0, quay_cao=0, quay_hinh="tron", quay_ho=0, quay_thap=0, nga=0, cau=0)


def _ts(thap, so_be, hang, **khac):
    return {**MAU_TS, "thap": thap, "so_be": so_be, "hang": hang, **khac}


BIEN_THE = [
    _ts([[0, 0, 7, 30]], 3, 3, vat=10, huong_gay=20, troi=7),
    _ts([[0, 0, 9, 24]], 3, 2, hinh="vuong", vat=7, huong_gay=300, quay=19, quay_cao=3, quay_hinh="vuong", quay_ho=40, quay_thap=9),
    _ts([[-9, 0, 7, 19]], 3, 2, hinh="luc_giac", vat=8, huong_gay=0, nga=22),
    _ts([[-10, 0, 6, 36], [11, -3, 5, 22]], 3, 3, vat=4, huong_gay=240, cau=15),
    _ts([[0, -17, 6, 38]], 4, 3, vat=12, huong_gay=180, quay=21, quay_cao=6, quay_ho=50, quay_thap=11),
    _ts([[0, 0, 5, 33]], 1, 4, hinh="vuong", vat=0, loe=5),
    _ts([[0, -3, 10, 27]], 4, 2, vat=10, huong_gay=0, xe=5, quay=19, quay_cao=4, quay_hinh="luc_giac", quay_ho=110),
]


def lech(a, b):
    """Góc lệch nhỏ nhất giữa hai hướng, độ."""
    return abs((a - b + 180) % 360 - 180)


def goc(x, z):
    return math.degrees(math.atan2(z, x)) % 360


def cach(hinh, x, z):
    """Khoảng cách từ tâm theo hình bao."""
    if hinh == "vuong":
        return max(abs(x), abs(z))
    if hinh == "luc_giac":
        return max(abs(x) * 0.866 + abs(z) * 0.5, abs(z))
    return math.hypot(x, z)


class Thap:
    """Phần thuần toán của một thân tháp: ô nào là tường, bậc nằm ở nấc nào, sàn chỗ nào."""

    def __init__(self, ts, so, k):
        self.ts, self.k = ts, k
        self.x, self.z, self.R, self.H = so
        self.day = 2 if self.R >= 8 else 1
        self.ri = self.R - self.day
        self.nac_vong = max(16, 2 * round(math.pi * (self.ri - 1.2)))  # số nấc nửa khối một vòng
        self.dinh = self.H - ts["vat"] - 3  # sàn trên cùng
        h = ts["hinh"]
        self.trong = [(x, z) for x in range(-self.R - 1, self.R + 2) for z in range(-self.R - 1, self.R + 2) if cach(h, x, z) <= self.R + 0.35]
        self.ruot = {p for p in self.trong if cach(h, *p) <= self.ri + 0.35}
        self.vong = {p for p in self.ruot if cach(h, *p) > self.ri - 2 + 0.35}

    def nac(self, x, z):
        """Các nấc (nửa khối) đặt bậc tại ô vòng này, từ thấp lên tới sàn trên cùng."""
        dau = int((goc(x, z) - 120) % 360 / 360 * self.nac_vong)
        return [n for n in range(dau, 2 * self.dinh + 1, self.nac_vong) if n > 0]

    def dinh_tuong(self, x, z):
        """Mặt trên của tường ở ô (x, z): gãy vát, lởm chởm, và toạc ở cung bị bổ."""
        ts = self.ts
        ngoai = 0.5 + 0.5 * math.cos(math.radians(lech(goc(x, z), ts["huong_gay"])))
        h = self.H - round(ts["vat"] * ngoai) - int(self.k.hat(self.x + x // 2, self.z + z // 2, 3) * 3)
        return max(1, h)


def san_co(t, f):
    """Ô ruột được lát sàn ở cao f: chừa giếng cho bậc nằm ngay dưới sàn."""
    return [p for p in t.ruot if not (p in t.vong and any(2 * f - 7 < n < 2 * f for n in t.nac(*p)))]


def ve_thap(k, t, cac_san):
    ts, X, Z = t.ts, t.x, t.z
    cao_ruot = t.H + 2
    for x, z in t.trong:
        k.dat((X + x, 0, Z + z), "san")
    for x, z in t.ruot:
        k.khoet((X + x, 1, Z + z), (X + x, cao_ruot, Z + z))
    for x, z in t.trong:
        if (x, z) in t.ruot:
            continue
        top = t.dinh_tuong(x, z)
        for y in range(1, top + 1):
            k.dat((X + x, y, Z + z), "cot" if (abs(x) == abs(z) or ts["hinh"] == "vuong" and abs(x) >= t.R - 1 and abs(z) >= t.R - 1) else "tuong")
        if top > 8 and y % 6 == 0:
            k.dat((X + x, y, Z + z), "nhan")
    # gờ ngang ngăn tầng: từ xa đọc được tháp cao mấy tầng
    for x, z in t.trong:
        if (x, z) in t.ruot:
            continue
        for y in range(8, t.dinh_tuong(x, z), 8):
            k.dat((X + x, y, Z + z), "cot")
    # cửa sổ khe ở bốn phía, lệch nhau theo tầng
    for i, y in enumerate(range(6, t.dinh - 1, 6)):
        for h in NGANG:
            if (h == "south" and y < 9) or (i + NGANG.index(h)) % 2:
                continue
            dx, _, dz = HUONG[h]
            for s in range(t.ri, t.R + 1):
                p = (dx * s, dz * s)
                if p in t.ruot or p not in t.trong:
                    continue
                k.khoet((X + p[0], y, Z + p[1]), (X + p[0], y + 1, Z + p[1]))
    # sàn từng tầng
    for f in cac_san:
        for x, z in san_co(t, f):
            k.dat((X + x, f, Z + z), "san")
    # thang xoắn
    for x, z in sorted(t.vong):
        for n in t.nac(x, z):
            y = n // 2 if n % 2 == 0 else (n + 1) // 2
            k.dat((X + x, y, Z + z), "san" if n % 2 == 0 else k.chon("phien", (x, y, z)) + "[type=bottom]")
            k.khoet((X + x, y + 1, Z + z), (X + x, y + 3, Z + z))
    # cột giữa và thang leo tắt lên tầng đầu
    for y in range(1, t.dinh):
        k.dat((X, y, Z), "cot")
    if cac_san:
        k.thang_leo((X, 1, Z + 1), cac_san[0], "south")
        k.khoet((X, cac_san[0] + 1, Z + 1), (X, cac_san[0] + 2, Z + 1))
    k.giu((X - t.ri - 1, 0, Z - t.ri - 1), (X + t.ri + 1, t.dinh + 3, Z + t.ri + 1))


def cua_thap(k, t):
    """Cửa vòm phía nam xuyên tường."""
    for x in (-1, 0, 1):
        for z in range(t.ri - 1, t.R + 2):
            if (x, z) not in t.trong or (x, z) in t.vong and any(n < 7 for n in t.nac(x, z)):
                continue
            k.khoet((t.x + x, 1, t.z + z), (t.x + x, 3 if x == 0 else 2, t.z + z))
            k.dat((t.x + x, 0, t.z + z), "san")
    for x in (-2, 2):
        k.dat((t.x + x, 3, t.z + t.R), "nhan")
    k.den((t.x + 2, 2, t.z + t.R + 1))
    k.dat((t.x + 2, 1, t.z + t.R + 1), "cot")


def den_tang(k, t, cac_san):
    """Đèn treo dưới mỗi sàn và đèn trên đỉnh cột: ánh sáng dẫn mắt lên."""
    for f in cac_san:
        for dx, dz in ((0, -1), (-1, 0), (1, 0)):
            p = (t.x + dx, f, t.z + dz)
            if k.dac(p) and not k.co((p[0], f - 1, p[2])) and not k.co((p[0], f - 2, p[2])):
                k.den(p, xich=1)
                break
    if t.ts["xe"] == 0:  # tháp bổ đôi tự treo đèn của nó
        for x, z in sorted(t.vong):
            if any(n % 9 == 4 for n in t.nac(x, z)) and abs(x) != abs(z):
                for n in t.nac(x, z):
                    if n % 9 == 4:
                        q = (t.x + x, n // 2 + 3, t.z + z)
                        ra = huong_gan(x, z)
                        w = cong(q, HUONG[ra])
                        if k.dac(w):
                            k.dat(w, "sang")


def tuong_quay(k, ts, cac_thap):
    """Sân lát, tường thấp có răng, cổng nam, cung sập thành đống đá, bốn tháp góc."""
    Q, cao, h = ts["quay"], ts["quay_cao"], ts["quay_hinh"]
    n = Q + 1
    ban = {(t.x + x, t.z + z) for t in cac_thap for x, z in t.trong}
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = cach(h, x, z)
            if d > Q + 0.35 or (x, z) in ban:
                continue
            k.dat((x, 0, z), "cot" if abs(d - Q * 0.5) < 0.6 or abs(x) <= 1 and z > 0 else "san")
            k.khoet((x, 1, z), (x, cao + 3, z))
            if d <= Q - 1 + 0.35:
                continue
            top = cao + ((x + z) % 3 == 0)
            if ts["quay_ho"] and lech(goc(x, z), ts["huong_gay"] + 30) < ts["quay_ho"] / 2:
                top = int(k.hat(x, z, 9) * 1.7)
            for y in range(1, top + 1):
                k.dat((x, y, z), "tuong")
    for x in (-3, 3):
        for y in range(1, cao + 3):
            k.dat((x, y, Q), "cot")
        k.den((x, cao + 3, Q))
    k.khoet((-2, 1, Q - 1), (2, cao + 3, Q))
    if ts["quay_thap"]:
        r = 0.72 if h == "tron" else 1.0
        for i, (dx, dz) in enumerate(((1, 1), (-1, 1), (-1, -1), (1, -1))):
            x, z = round(dx * (Q - 1) * r), round(dz * (Q - 1) * r)
            c = ts["quay_thap"] - (0, 0, 4, 0)[i]
            k.tru((x, 1, z), 2.3, c, "tuong")
            k.dia((x, c + 1, z), 2.8, "cot")
            k.den((x, c + 2, z))


def be_quanh(k, ts, n, ban_kinh, tam):
    """n bệ đặt mốc "be" trên vòng bán kính ban_kinh quanh tam, chừa trục cửa."""
    ten = k.chon("bac", (0, 0, 0))
    for i in range(n):
        g = math.radians(45 + 90 * i) if n == 4 else math.radians((150, 270, 30)[i])
        x, z = tam[0] + round(math.cos(g) * ban_kinh), tam[1] + round(math.sin(g) * ban_kinh)
        k.dat((x, 0, z), "san")
        k.dat((x, 1, z), "nhan")
        for m in NGANG:
            q = cong((x, 1, z), HUONG[m])
            k.dat((q[0], 0, q[2]), "san")
            k.dat(q, f"{ten}[facing={NGUOC[m]},half=bottom]")
            k.khoet((q[0], 2, q[2]), (q[0], 3, q[2]))
        k.khoet((x, 2, z), (x, 4, z))
        k.moc("be", (x, 2, z))


def nen_quanh(k, t, them):
    """Vành đất lát quanh chân tháp khi không có tường bao."""
    n = t.R + them
    ban = {(t.x + x, t.z + z) for x, z in t.trong}
    for x in range(-n - 1, n + 2):
        for z in range(-n - 1, n + 2):
            d = math.hypot(x, z)
            p = (t.x + x, t.z + z)
            if d > n + 0.35 or p in ban:
                continue
            if d > n - 1 and k.hat(p[0], p[1], 8) < 0.35:
                continue
            k.dat((p[0], 0, p[1]), "san")
            k.khoet((p[0], 1, p[1]), (p[0], 4, p[1]))


def khuc_do(k, ts, t):
    """Khúc thân đổ nằm ngang về phía đông: đường hầm có sàn, vỏ nứt, gờ tầng quay đứng."""
    r = max(5, t.R - 1)
    x0, dai, yc = t.x + t.R + 3, ts["nga"], r - 2
    for i in range(dai):
        for z in range(-r - 1, r + 2):
            for y in range(0, yc + r + 2):
                d = math.hypot(z, y - yc)
                p = (x0 + i, y, t.z + z)
                if d > r + 0.35:
                    continue
                if y == 0:
                    k.dat(p, "san")
                elif d > r - 1.25:
                    vo = i in (0, dai - 1) and k.hat(y, z, 11) < 0.35 or y > yc + 1 and k.hat((x0 + i) // 3, y // 2, z // 2, 12) < 0.2
                    if vo:
                        k.khi(p)
                    else:
                        k.dat(p, "cot" if i % 7 == 3 else "tuong")
                else:
                    k.khi(p)
        for z in range(-r - 2, r + 3):
            k.dat((x0 + i, 0, t.z + z), "san")
            if abs(z) > r:
                k.khoet((x0 + i, 1, t.z + z), (x0 + i, 3, t.z + z))
    # hông nam vỡ một lỗ làm lối tắt ra sân
    m = x0 + dai // 2
    for x in (m - 1, m, m + 1):
        for z in range(t.z + 1, t.z + r + 1):
            k.khoet((x, 1, z), (x, 3 if x == m else 2, z))
            k.dat((x, 0, z), "san")
    for i in range(3, dai - 3, 6):
        k.dat((x0 + i, yc + r, t.z), "sang")
    for x in (x0 - 3, x0 - 2, x0 - 1):
        for z in range(t.z - 4, t.z + 5):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 4, z))
    for i in (5, dai - 6):  # đá rơi trong hầm, che được một người
        k.dat((x0 + i, 1, t.z - 2), "trang_tri")
        k.dat((x0 + i, 2, t.z - 2), "tuong")
        k.dat((x0 + i + 1, 1, t.z - 2), "tuong")
    k.giu((x0, 0, t.z - r), (x0 + dai, yc + r + 1, t.z + r))
    return x0 + dai - 3


def noi_cau(k, ts, a, b):
    """Cầu ván rộng 3 nối tầng cầu của hai tháp, giữa cầu gãy lan can."""
    y = ts["cau"]
    n = 4 * (abs(b.x - a.x) + abs(b.z - a.z))
    da = set()
    for i in range(n + 1):
        x = a.x + (b.x - a.x) * i / n
        z = a.z + (b.z - a.z) * i / n
        for v in (-1, 0, 1):
            p = (round(x), y, round(z) + v)
            if p in da:
                continue
            da.add(p)
    for p in sorted(da):
        if any((p[0] - t.x, p[2] - t.z) in t.ruot for t in (a, b)):
            continue
        k.dat(p, "san")
        k.khoet((p[0], y + 1, p[2]), (p[0], y + 3, p[2]))
    for p in sorted(da):
        trong_thap = any((p[0] - t.x, p[2] - t.z) in t.trong for t in (a, b))
        for dz in (-1, 1):
            q = (p[0], y, p[2] + dz)
            if q not in da and not trong_thap and k.hat(q[0], q[2], 13) < 0.7:
                k.dat((p[0], y + 1, p[2]), "rao")
    # vòm đỡ dưới gầm cầu
    xs = sorted(p[0] for p in da)
    giua = (xs[0] + xs[-1]) / 2
    for p in sorted(da):
        h = int(max(0, abs(p[0] - giua) - 3) // 1.5)
        for j in range(1, h + 1):
            if not any((p[0] - t.x, p[2] - t.z) in t.trong for t in (a, b)):
                k.dat((p[0], y - j, p[2]), "cot" if j == 1 else "tuong")


def chop_bay(k, ts, t):
    """Đỉnh tháp đã rời ra mà không rơi: vòng tường cụt, mái nón, vài mảnh vụn xoay quanh."""
    y = t.H + ts["troi"]
    x, z = t.x + 2, t.z - 1
    r = t.R - 1.5
    for i in range(4):
        for dx in range(-t.R, t.R + 1):
            for dz in range(-t.R, t.R + 1):
                if r - 1.3 < math.hypot(dx, dz) <= r and i >= int(k.hat(dx // 2, dz // 2, 14) * 3):
                    k.dat((x + dx, y + i, z + dz), "tuong")
    k.dia((x, y + 4, z), r + 0.8, "cot")
    k.mai_non((x, y + 5, z), r + 0.3, 6)
    k.dat((x, y + 3, z), "sang")
    k.co_y_treo((x - t.R, y - 3, z - t.R), (x + t.R, y + 12, z + t.R), "chóp tháp lơ lửng trong hư không")
    for i, (dx, dy, dz) in enumerate(((-8, -3, 3), (6, -6, -7), (7, 1, 5))):
        p = (t.x + dx, t.H + dy, t.z + dz)
        k.hop(p, (p[0] + 1, p[1] + (i != 1), p[2] + 1), "trang_tri" if i == 2 else "tuong")
        k.co_y_treo(p, (p[0] + 1, p[1] + 1, p[2] + 1), "mảnh vụn bay")


def dinh_loe(k, ts, t):
    """Sàn đỉnh loe ra, cột góc, vòm mở bốn phía, mái nhọn và quả chuông."""
    r = t.R + ts["loe"]
    y = t.dinh
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            p = (t.x + x, y, t.z + z)
            if (x, z) in t.ruot:
                continue
            k.dat(p, "san")
            k.khoet((p[0], y + 1, p[2]), (p[0], y + 5, p[2]))
            if max(abs(x), abs(z)) == r:
                k.dat((p[0], y + 1, p[2]), "rao")
                if abs(x) in (r, 0) and abs(z) in (r, 0) or abs(x) == abs(z):
                    for j in range(1, 6):
                        k.dat((p[0], y + j, p[2]), "cot")
    for d in range(1, ts["loe"] + 1):  # giá đỡ vát dưới sàn loe
        e = t.R + d
        for x in range(-e, e + 1):
            for z in range(-e, e + 1):
                if max(abs(x), abs(z)) == e:
                    y0 = y - ts["loe"] + d - 1
                    for j in range(y0, min(y, y0 + 2)):
                        k.dat((t.x + x, j, t.z + z), "cot" if abs(x) == abs(z) else "tuong")
    for i, rr in enumerate(range(r, -1, -1)):
        for x in range(-rr, rr + 1):
            for z in range(-rr, rr + 1):
                if max(abs(x), abs(z)) >= rr - 1:
                    k.dat((t.x + x, y + 6 + i, t.z + z), "mai")
    k.giu((t.x - r, y - ts["loe"], t.z - r), (t.x + r, y + r + 8, t.z + r))
    for x, z in ((-r + 1, 0), (r - 1, 0), (0, -r + 1), (0, r - 1)):
        k.den((t.x + x, y + 6, t.z + z), xich=1)
    k.dat((t.x + 2, y + 5, t.z - 2), "bell[attachment=ceiling,facing=north]")
    for i in range(y + 6, y + 6 + r + 1):
        if not k.co((t.x + 2, i, t.z - 2)):
            k.dat((t.x + 2, i, t.z - 2), "iron_chain[axis=y]")
        else:
            break


def bo_doi(k, ts, t):
    """Thân tháp chẻ làm hai nửa đứng đối mặt: khe giữa đi xuyên được, mỗi nửa một thang leo và sàn riêng, một thanh xà còn bắc ngang."""
    nua = ts["xe"] // 2
    X, Z = t.x, t.z
    for x, z in t.trong:
        k.dat((X + x, 0, Z + z), "san")
        k.khoet((X + x, 1, Z + z), (X + x, t.H + 2, Z + z))
    cac_tang = {-1: (9, t.dinh), 1: (9,)}
    for x, z in t.trong:
        if abs(x) <= nua:
            continue
        if (x, z) not in t.ruot:
            top = t.dinh_tuong(x, z)
            for y in range(1, top + 1):
                k.dat((X + x, y, Z + z), "cot" if abs(x) == nua + 1 or y % 9 == 0 else "tuong")
        else:
            for f in cac_tang[1 if x > 0 else -1]:
                k.dat((X + x, f, Z + z), "san")
    for ben, tang in cac_tang.items():
        x = X + ben * t.ri  # thang áp vào tường ngoài của nửa tháp
        k.dat((x + ben, 1, Z), "tuong")
        k.thang_leo((x, 1, Z), tang[-1], "east" if ben < 0 else "west")
        k.khoet((x, tang[-1] + 1, Z), (x, tang[-1] + 2, Z))
        for f in tang:
            k.den((X + ben * (nua + 3), f, Z - 3), xich=1)
        k.den((X + ben * (nua + 2), 1, Z + 3))
        for y in (13, 14, 20, 21):  # ô cửa sổ nhìn ra ngoài
            for s in (t.ri + 1, t.R):
                if y < t.dinh_tuong(ben * s, 2) - 2:
                    k.khoet((X + ben * s, y, Z + 2), (X + ben * s, y, Z + 2))
    for x in range(-nua - 1, nua + 2):  # xà còn lại nối hai nửa ở tầng một
        k.dat((X + x, 9, Z - 4), "cot")
    k.giu((X - t.R, 0, Z - t.R), (X + t.R, t.dinh + 2, Z + t.R))


def ruong_dinh(k, t, hang):
    """Rương trên sàn cao nhất: chọn ô sàn thật (không phải giếng thang) xa giếng về phía bắc."""
    f = t.dinh
    o = [(x, z) for x, z in san_co(t, f) if k.dac((t.x + x, f, t.z + z)) and (x, z) not in ((0, 0), (0, 1))
         and all(not k.co((t.x + x, f + j, t.z + z)) for j in (1, 2))]
    x, z = min(o, key=lambda p: (p[1] + abs(p[0]) * 0.3, p))
    k.ruong((t.x + x, f + 1, t.z + z), hang, "south")


def dung(ts, vung, r):
    k = Khuon(vung, r)
    cac_thap = [Thap(ts, so, k) for so in ts["thap"]]
    chinh = cac_thap[0]

    if ts["quay"]:
        tuong_quay(k, ts, cac_thap)
    else:
        for t in cac_thap:
            nen_quanh(k, t, 4)

    san_cua = []
    for i, t in enumerate(cac_thap if not ts["xe"] else []):
        ds = list(range(8, t.dinh - 5, 8))
        if ts["cau"]:
            ds = [f for f in ds if abs(f - ts["cau"]) >= 6] + [ts["cau"]]
        ds = sorted(set(ds + [t.dinh]))
        san_cua.append(ds)
        ve_thap(k, t, ds)

    cuoi_khuc = khuc_do(k, ts, chinh) if ts["nga"] else None
    if ts["cau"]:
        noi_cau(k, ts, cac_thap[0], cac_thap[1])

    if ts["xe"]:
        bo_doi(k, ts, chinh)
    for t, ds in zip(cac_thap, san_cua):
        cua_thap(k, t)
        den_tang(k, t, ds)
    if ts["loe"]:
        dinh_loe(k, ts, chinh)
    if ts["troi"]:
        chop_bay(k, ts, chinh)

    gio = huong_gan(math.cos(math.radians(ts["huong_gay"])), math.sin(math.radians(ts["huong_gay"])))
    k.lam_cu(gio, 0.35, 0.6 if vung in ("rung_dam", "bai_trieu") else 0.15)

    # đống đá rơi dưới phía gãy
    for t in cac_thap:
        if ts["vat"] >= 4 and not ts["quay"]:
            a = math.radians(ts["huong_gay"])
            tam = (t.x + round(math.cos(a) * (t.R + 2)), 1, t.z + round(math.sin(a) * (t.R + 2)))
            if not (ts["nga"] and t is chinh) and tam[2] <= t.z:
                k.dong_vun(tam, 2.6, 3)

    # mốc
    n = ts["so_be"]
    if ts["loe"]:
        y = chinh.dinh
        k.dat((chinh.x, y, chinh.z - 3), "sang")
        k.moc("be", (chinh.x, y + 1, chinh.z - 3))
    elif ts["quay"]:
        if ts["thap"][0][1] < -12:
            be_quanh(k, ts, n, 12, (0, 3))
        else:
            be_quanh(k, ts, n, chinh.R + 6 if ts["xe"] == 0 else 13, (chinh.x, chinh.z if ts["xe"] == 0 else 0))
    else:
        for i in range(n):
            g = math.radians((150, 250, 40)[i])
            x, z = chinh.x + round(math.cos(g) * (chinh.R + 1.6)), chinh.z + round(math.sin(g) * (chinh.R + 1.6))
            k.dat((x, 0, z), "nhan")
            k.moc("be", (x, 1, z))

    # rương: tốt nhất ở tầng trên cùng (công leo), cái phụ ở tầng trệt hay cuối khúc đổ
    if ts["xe"]:
        k.ruong((chinh.x - 4, chinh.dinh + 1, chinh.z - 4), ts["hang"], "south")
        k.ruong((chinh.x + 4, 1, chinh.z - 4), ts["hang"] - 1, "south")
    else:
        ruong_dinh(k, chinh, ts["hang"])
        k.ruong((chinh.x, 1, chinh.z - chinh.ri + 1), max(1, ts["hang"] - 1), "south")
    if cuoi_khuc is not None:
        k.ruong((cuoi_khuc, 1, chinh.z), ts["hang"], "west")
    if len(cac_thap) > 1:
        t = cac_thap[1]
        ruong_dinh(k, t, ts["hang"] - 1)
    for t, ds in zip(cac_thap, san_cua):  # chỗ núp trong tầng trệt và đèn chân cột
        k.den((t.x - 1, 1, t.z))

    # mảng tường đổ ngoài sân, đủ che một người
    if ts["quay"]:
        for i in range(6):
            g = math.radians(15 + 60 * i)
            x, z = round(math.cos(g) * ts["quay"] * 0.72), round(math.sin(g) * ts["quay"] * 0.72)
            if any((x - t.x) ** 2 + (z - t.z) ** 2 <= (t.R + 3) ** 2 for t in cac_thap):
                continue
            for v in (-1, 0, 1):
                p = (x + v, 1, z) if abs(math.sin(g)) > 0.7 else (x, 1, z + v)
                if not k.co(p) and k.co((p[0], 0, p[2])):
                    k.hop(p, (p[0], 1 + (v < 1), p[2]), "tuong")

    if ts["quay"]:
        k.moc("cua", (0, 1, ts["quay"]))
    else:
        z = chinh.z + chinh.R + 3
        k.dat((chinh.x, 0, z), "san")
        k.moc("cua", (chinh.x, 1, z))
    return k
