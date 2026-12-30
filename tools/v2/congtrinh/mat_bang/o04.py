"""o04 Giếng Ngược: hố tròn có lối xoắn men thành, đảo giữa lòng giếng và cầu nối ra đảo.

Phần chung (vỏ giếng, lối xoắn, đảo, cầu, thang tắt, đèn, rương, mốc) giống nhau; bảy biến thể khác nhau ở hình miệng giếng,
độ sâu (hay chiều cao, với giếng dựng nổi) và thứ mọc trên miệng: càng cong, vòm rễ, giàn cần trục, thân trụ nổi, giá chuông,
tường chắn sóng, mái vòm vỡ. Góc tính bằng độ: 0 là đông (+x), 90 là nam (+z). Lối vào luôn ở nam."""
import math

from nen import HUONG, NGUOC, Khuon, cong, huong_gan

#   ban_kinh  bán kính lòng giếng theo trục nam bắc; ngang: bán kính theo trục đông tây (khác ban_kinh là miệng bầu dục)
#   dinh, day lớp khối của đầu và cuối lối xoắn (âm là chìm dưới đất)
#   so_vong   số vòng xoắn; so_cau: số cầu; dao, cao_dao: bán kính và lớp mặt đảo giữa
#   mieng     thứ dựng trên miệng giếng; so_be: số mốc "be"; hang: hạng rương tốt nhất
BIEN_THE = [
    {"ban_kinh": 21, "ngang": 21, "dinh": 0, "day": -13, "so_vong": 1.5, "so_cau": 4, "dao": 11, "cao_dao": -9, "mieng": "cang", "so_be": 4, "hang": 3},
    {"ban_kinh": 14, "ngang": 22, "dinh": 0, "day": -10, "so_vong": 1.25, "so_cau": 2, "dao": 7, "cao_dao": -8, "mieng": "vom_re", "so_be": 4, "hang": 2},
    {"ban_kinh": 15, "ngang": 15, "dinh": 0, "day": -18, "so_vong": 2.5, "so_cau": 3, "dao": 4, "cao_dao": -9, "mieng": "can_truc", "so_be": 3, "hang": 2},
    {"ban_kinh": 13, "ngang": 13, "dinh": 17, "day": 0, "so_vong": 2.0, "so_cau": 1, "dao": 3, "cao_dao": 9, "mieng": "than_noi", "so_be": 4, "hang": 3},
    {"ban_kinh": 10, "ngang": 10, "dinh": 0, "day": -28, "so_vong": 4.0, "so_cau": 2, "dao": 3, "cao_dao": -27, "mieng": "gia_chuong", "so_be": 1, "hang": 4},
    {"ban_kinh": 21, "ngang": 21, "dinh": 0, "day": -8, "so_vong": 1.0, "so_cau": 1, "dao": 4, "cao_dao": -5, "mieng": "de_song", "so_be": 3, "hang": 2},
    {"ban_kinh": 18, "ngang": 18, "dinh": 0, "day": -7, "so_vong": 1.0, "so_cau": 2, "dao": 8, "cao_dao": -5, "mieng": "vom_vo", "so_be": 4, "hang": 3},
]
RONG = 3.0  # bề rộng lối xoắn
VO = 1.6    # bề dày vỏ giếng
HO_BOSS, SAU_HO = 8.2, 6  # hồ trong lòng đảo của giếng "cang": bán kính, số lớp nước (con bơi to nhất cao 4,6 khối phải chìm hẳn)


def goc_cua(x, z):
    return math.degrees(math.atan2(z, x)) % 360


def lech(a, b):
    return abs((a - b + 180) % 360 - 180)


def muc_xoan(ts, goc, vong):
    """Lớp khối của lối xoắn tại góc goc ở vòng thứ vong (0 là vòng trên cùng); None khi lối đã xuống tới đáy trước đó."""
    t = (((goc - 90) % 360) / 360 + vong) / ts["so_vong"]
    if t > 1 + 1e-9:
        return None
    return round(ts["dinh"] - t * (ts["dinh"] - ts["day"]))


class Gieng:
    def __init__(self, ts, k):
        self.ts, self.k = ts, k
        self.R, self.rx, self.T, self.B = ts["ban_kinh"], ts["ngang"], ts["dinh"], ts["day"]
        n = self.rx + 3
        m = self.R + 3
        self.o2 = [(x, z) for x in range(-n, n + 1) for z in range(-m, m + 1)]
        self.cau_goc = []  # (góc, lớp đầu cầu)

    def d(self, x, z):
        return math.hypot(x * self.R / self.rx, z)

    def trong(self, x, z):
        return self.d(x, z) <= self.R + 0.2

    def vo(self, x, z):
        return self.R + 0.2 < self.d(x, z) <= self.R + VO

    def tren_loi(self, x, z):
        return self.R - RONG < self.d(x, z) <= self.R + 0.2

    def o_cuc(self, goc, r):
        """Ô ở góc goc, cách tâm r tính theo trục nam bắc (bầu dục thì tự giãn theo trục đông tây)."""
        g = math.radians(goc)
        return round(math.cos(g) * r * self.rx / self.R), round(math.sin(g) * r)

    # ---------------------------------------------------------------- phần chung
    def vo_va_day(self, tren_mieng):
        k, B = self.k, self.B
        cao_vo = max(0, self.T)
        for x, z in self.o2:
            if self.trong(x, z):
                d = self.d(x, z)
                k.dat((x, B, z), "cot" if abs(d - (self.R - RONG - 1.5)) < 0.55 else "san")
                for y in range(B + 1, cao_vo + tren_mieng + 1):
                    k.khi((x, y, z))
            elif self.vo(x, z):
                for y in range(B, cao_vo + 1):
                    k.dat((x, y, z), "tuong")
        # đai cột và gờ ngang trên vách: nhìn từ miệng xuống đếm được tầng
        for x, z in self.o2:
            if self.vo(x, z) and goc_cua(x, z) % 30 < 7:
                for y in range(B + 1, cao_vo + 1):
                    k.dat((x, y, z), "cot")

    def loi_xoan(self):
        k = self.k
        for x, z in self.o2:
            if not self.tren_loi(x, z):
                continue
            g = goc_cua(x, z)
            for n in range(math.ceil(self.ts["so_vong"])):
                y = muc_xoan(self.ts, g, n)
                if y is None or y <= self.B:
                    continue
                k.dat((x, y, z), "san")
                if self.d(x, z) > self.R - 1.2:  # sống đỡ sát vách cho lối đi đỡ mỏng
                    if y - 1 > self.B:
                        k.dat((x, y - 1, z), "tuong")
                for t in range(1, 4):
                    k.khi((x, y + t, z))

    def dao(self):
        k, ts = self.k, self.ts
        r, yd = ts["dao"], ts["cao_dao"]
        ho = HO_BOSS if ts["mieng"] == "cang" else 0
        for x, z in self.o2:
            d = math.hypot(x, z)
            if d > r + 0.3:
                continue
            if ho:  # đảo rỗng lòng: hồ sâu sáu khối cho chủ vùng bơi, đáy ăn xuống dưới nền giếng, gờ nông sát bờ để leo lên, vành khô quanh hồ
                for y in range(yd - SAU_HO if d <= ho + 1.3 else self.B + 1, yd + 1):
                    nuoc = d <= ho - 1 and y > yd - SAU_HO or d <= ho and y == yd
                    k.dat((x, y, z), "water" if nuoc else "tuong" if y < yd or d <= ho + 1 else "san")
                k.khoet((x, yd + 1, z), (x, yd + 4, z))
                continue
            for y in range(self.B + 1, yd + 1):
                loe = r - 2.2 if self.B + 1 < y < yd - 1 and r > 4 else r + 0.3  # thân thắt lại, mặt đảo xoè ra
                if d <= loe:
                    k.dat((x, y, z), "san" if y == yd else "tuong")
            if abs(d - r * 0.55) < 0.5:
                k.dat((x, yd, z), "cot")
            for y in range(yd + 1, yd + 5):
                k.khi((x, y, z))

    def cau(self, goc):
        """Cầu thẳng từ mép đảo ra lối xoắn ở hướng goc; chọn vòng có lớp gần mặt đảo nhất rồi thoải dần."""
        k, ts = self.k, self.ts
        yd = ts["cao_dao"]
        muc = [y for n in range(math.ceil(ts["so_vong"])) for y in [muc_xoan(ts, goc, n)] if y is not None]
        yl = min(muc, key=lambda y: abs(y - yd))
        g = math.radians(goc)
        ex, ez = math.cos(g) * self.rx / self.R, math.sin(g)
        r0, r1 = ts["dao"] - 0.5, self.R - RONG + 0.8
        dai = max(1.0, r1 - r0)
        for i in range(int(dai * 4 * self.rx / self.R) + 1):
            t = min(1.0, i / (dai * 4 * self.rx / self.R))
            r = r0 + dai * t
            y = round(yd + (yl - yd) * t)
            for v in (-1, 0, 1):
                x, z = round(ex * r - math.sin(g) * v), round(ez * r + math.cos(g) * v)
                k.dat((x, y, z), "san")
                for h in range(1, 4):
                    k.khi((x, y + h, z))
        self.cau_goc.append((goc, yl))

    def cau_ngang(self, goc):
        """Cầu bắc thẳng qua lòng giếng, nối hai chỗ đối diện của lối xoắn."""
        k, ts = self.k, self.ts
        a = [y for n in range(math.ceil(ts["so_vong"])) for y in [muc_xoan(ts, goc, n)] if y is not None]
        b = [y for n in range(math.ceil(ts["so_vong"])) for y in [muc_xoan(ts, goc + 180, n)] if y is not None]
        ya, yb = min(((p, q) for p in a for q in b if self.B + 6 < p < -2), key=lambda pq: abs(pq[0] - pq[1]))
        g = math.radians(goc)
        r1 = self.R - RONG + 0.8
        for i in range(int(r1 * 8) + 1):
            r = r1 - i / 4
            y = round(ya + (yb - ya) * (i / 4) / (2 * r1))
            for v in (-1, 0, 1):
                x, z = round(math.cos(g) * r - math.sin(g) * v), round(math.sin(g) * r + math.cos(g) * v)
                k.dat((x, y, z), "san")
                for h in range(1, 4):
                    k.khi((x, y + h, z))
        self.cau_goc += [(goc, ya), ((goc + 180) % 360, yb)]

    def loi_vao(self):
        """Thềm cửa phía nam ở mặt đất, hai trụ đèn hai bên cho biết đường vào."""
        k, R = self.k, self.R
        for z in range(R - 1, R + 4):
            for x in (-2, -1, 0, 1, 2):
                if abs(x) < 2:
                    k.dat((x, 0, z), "san")
                    k.khoet((x, 1, z), (x, 3, z))
                elif z > R:
                    k.dat((x, 0, z), "tuong")
        for x in (-2, 2):
            for y in range(1, 5):
                k.dat((x, y, R + 2), "cot")
            k.den((x, 5, R + 2))

    def thang_tat(self):
        """Thang dây sát vách tây: từ đáy lên tầng lối xoắn thấp nhất ở đó, đi tắt một vòng."""
        k = self.k
        x = min(p[0] for p in self.o2 if p[1] == 0 and self.trong(*p))
        muc = [y for n in range(math.ceil(self.ts["so_vong"])) for y in [muc_xoan(self.ts, 180, n)] if y is not None and y > self.B + 3]
        if not muc:
            return
        L = min(muc)
        for y in range(self.B, L + 2):
            k.dat((x - 1, y, 0), "cot")
        for y in range(self.B + 1, L + 2):
            k.dat((x, y, 0), "ladder[facing=east]")
        k.khi((x, L + 2, 0))

    def den_loi(self):
        """Cọc đèn mép trong lối xoắn, cách đều: chuỗi sáng đi xuống là đường đi."""
        k, ts = self.k, self.ts
        buoc = 9.0 / max(1.0, self.R - RONG) * 57.3
        goc = 130.0
        while goc < 90 + 360 * ts["so_vong"] - 20:
            vong = int((goc - 90) // 360)
            y = muc_xoan(ts, goc % 360, vong)
            x, z = self.o_cuc(goc % 360, self.R - RONG - 0.3)
            goc += buoc
            if y is None or y <= self.B + 1 or self.tren_loi(x, z) or not any(self.tren_loi(x + a, z + b) and k.dac((x + a, y, z + b)) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                continue
            if any(lech(goc - buoc, g) < 16 and abs(y - yc) <= 3 for g, yc in self.cau_goc):
                continue
            k.dat((x, y, z), "tuong")
            k.dat((x, y + 1, z), "rao")
            k.den((x, y + 2, z))
        for g in range(45, 360, 90):  # đèn chìm ở đáy, soi chân vách
            x, z = self.o_cuc(g, self.R - 1.0)
            if self.trong(x, z):
                k.dat((x, self.B, z), "sang")

    def cho_nup(self):
        """Vài mảng tường thấp ở đáy để nấp đòn bắn thẳng, kèm gạch đổ."""
        k = self.k
        if self.R - RONG - self.ts["dao"] < 4:
            return
        for i, g in enumerate((20, 160, 250, 320)):
            x, z = self.o_cuc(g, (self.ts["dao"] + self.R - RONG) / 2 + 0.5)
            doc = abs(math.cos(math.radians(g))) > 0.7
            for v in (-1, 0, 1):
                q = (x, self.B + 1, z + v) if doc else (x + v, self.B + 1, z)
                if not k.co(q):
                    for y in range(1, 2 + (v != i % 3 - 1)):
                        k.dat((q[0], self.B + y, q[2]), "tuong")

    def ruong_tren_loi(self, goc, vong, hang):
        """Rương kê sát vách trên lối xoắn, quay mặt vào giữa giếng."""
        y = muc_xoan(self.ts, goc, vong)
        for r in (self.R - 0.3, self.R - 0.8, self.R - 1.3):
            x, z = self.o_cuc(goc, r)
            if y is not None and self.tren_loi(x, z) and self.k.dac((x, y, z)):
                return self.k.ruong((x, y + 1, z), hang, huong_gan(-x, -z))
        raise ValueError(f"không có chỗ đặt rương trên lối ở góc {goc} vòng {vong}")

    def ruong_day(self, goc, hang, r=None):
        x, z = self.o_cuc(goc, self.R - 1.0 if r is None else r)
        self.k.dat((x, self.B, z), "nhan")
        self.k.ruong((x, self.B + 1, z), hang, huong_gan(-x, -z))

    def be_tren_dao(self, so=4, lui=2.5):
        yd, r = self.ts["cao_dao"], self.ts["dao"] - lui
        ds = []
        for i in range(so):
            g = math.radians(45 + 360 * i / so)
            x, z = round(math.cos(g) * r), round(math.sin(g) * r)
            self.k.dat((x, yd, z), "nhan")
            ds.append((x, yd + 1, z))
        return ds

    # ---------------------------------------------------------------- thứ mọc trên miệng
    def vien(self, buoc=40):
        """Lan can miệng giếng đứt quãng, chừa lối vào phía nam."""
        k = self.k
        for x, z in self.o2:
            if not self.vo(x, z):
                continue
            g = goc_cua(x, z)
            if lech(g, 90) < 16 or k.hat(x // 2, z // 2, 71) < 0.12:
                continue
            k.dat((x, 1, z), "cot" if g % buoc < 8 else "rao")
            if g % buoc < 4:
                k.den((x, 2, z))

    def m_cang(self):
        """Bốn càng đá cong vươn từ miệng giếng vào giữa, đầu càng treo đèn."""
        k, R = self.k, self.R
        self.vien()
        for goc in (45, 135, 225, 315):
            truoc = None
            for i in range(61):
                t = i / 60
                r = R + 0.9 - 9 * t * t
                y = round(16 * math.sin(t * math.pi * 0.6))
                be = 2 if t < 0.3 else 1 if t < 0.7 else 0
                x, z = self.o_cuc(goc, r)
                p = list(truoc or (x, 0, z))
                while True:
                    for a in range(-be, be + 1):
                        for b in range(-be, be + 1):
                            if abs(a) + abs(b) <= be:
                                k.dat((p[0] + a, p[1], p[2] + b), "cot" if be == 0 else "tuong")
                                k.giu_o.add((p[0] + a, p[1], p[2] + b))
                    j = next((j for j, c in enumerate((x, y, z)) if p[j] != c), None)
                    if j is None:
                        break
                    p[j] += 1 if (x, y, z)[j] > p[j] else -1
                truoc = (x, y, z)
            x, y, z = truoc
            k.dat((x, y - 1, z), "iron_chain[axis=y]")
            k.dat((x, y - 2, z), "iron_chain[axis=y]")
            k.dat((x, y - 3, z), "soul_lantern[hanging=true]")

    def m_vom_re(self):
        """Ba vòm rễ lớn bắc ngang miệng giếng bầu dục, rễ con buông xuống."""
        k, R = self.k, self.R
        for x0, cao in ((-12, 9), (0, 14), (11, 11)):
            nua = int(R * math.sqrt(max(0.0, 1 - (x0 / self.rx) ** 2))) + 1
            truoc = 0
            for z in range(-nua, nua + 1):
                y = round(cao * math.sqrt(max(0.0, 1 - (z / (nua + 0.3)) ** 2)))
                xe = x0 + round(1.6 * math.sin(z / 4 + x0))
                for yy in range(min(y, truoc), max(y, truoc) + 1):
                    k.dat((xe, yy, z), "cot")
                    k.dat((xe + 1, yy, z), "cot" if abs(z) > nua - 4 else "trang_tri" if k.hat(xe, yy, z) < 0.3 else "cot")
                truoc = y
                if z % 5 == 2 and y > 4:
                    for t in range(1, 1 + int(k.hat(xe, z, 73) * 4)):
                        k.dat((xe, y - t, z), "iron_chain[axis=y]")
                if z % 7 == 0 and abs(z) < nua - 3:
                    k.den((xe + 1, y, z), xich=2)
            for z in (-nua, nua):
                k.tru((x0, 0, z), 2.2, 3, "cot")
        for x, z in self.o2:
            if self.vo(x, z) and lech(goc_cua(x, z), 90) > 14 and k.hat(x // 2, z // 2, 74) < 0.45:
                k.dat((x, 1, z), "trang_tri")
        for x in (-1, 0, 1):
            for z in range(R - 1, R + 4):
                k.khoet((x, 1, z), (x, 3, z))

    def m_can_truc(self):
        """Sàn máy vuông quanh miệng, bốn trụ cần trục và khung dầm, ròng rọc thả xích xuống lòng."""
        k, R = self.k, self.R
        n = R + 3
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                if self.d(x, z) > R + VO:
                    k.dat((x, 0, z), "cot" if max(abs(x), abs(z)) == n else "san")
        self.vien(45)
        h = 21
        for sx in (-1, 1):
            for sz in (-1, 1):
                cx, cz = sx * (R - 1), sz * (R - 1)
                for a in (-1, 1):
                    for b in (-1, 1):
                        for y in range(1, h + 1):
                            k.dat((cx + a, y, cz + b), "cot")
                for y in (7, 14, h):
                    k.hop((cx - 1, y, cz - 1), (cx + 1, y, cz + 1), "mai")
                k.den((cx, h + 1, cz))
        e = R - 1
        for v in range(-e, e + 1):
            for p in ((v, -e), (v, e), (-e, v), (e, v)):
                k.dat((p[0], h, p[1]), "tuong")
            k.dat((v, h, 0), "mai")
            k.dat((v, h, 1), "mai")
        for x in (-8, 0, 8):
            k.hop((x - 1, h - 2, 0), (x + 1, h - 1, 1), "tuong")
            day = h - 2 - (12 if x == 0 else 7)
            for y in range(day, h - 2):
                k.dat((x, y, 0), "iron_chain[axis=y]")
            k.den((x, day, 0), xich=1)
        k.giu((-e, h - 2, -e), (e, h, e))  # khung dầm không mòn: mất một đoạn là trông như gãy rời

    def m_than_noi(self):
        """Giếng dựng nổi trên mặt đất: thân trụ có trụ ốp bậc cấp, đỉnh răng cưa."""
        k, R, T = self.k, self.R, self.T
        for x, z in self.o2:
            g = goc_cua(x, z)
            if self.vo(x, z):
                k.dat((x, T + 1, z), "tuong" if g % 24 < 12 else "rao")
                if g % 24 < 12:
                    k.dat((x, T + 2, z), "cot" if g % 48 < 12 else "phien")
                for tang in range(4, T - 3, 6):  # cửa sổ hẹp
                    if 12 < g % 45 < 20:
                        k.khoet((x, tang, z), (x, tang + 2, z))
                        k.dat((x, tang, z), "song")
        for goc in (0, 180, 225, 315):
            for i in range(1, 7):
                x, z = self.o_cuc(goc, R + 1 + i)
                for a in (-1, 0, 1):
                    q = (x, z + a) if goc in (0, 180) else (x + (a if a else 0), z - (a if goc == 225 else -a))
                    for y in range(0, T - 2 - i * 2):
                        k.dat((q[0], y, q[1]), "cot" if a == 0 else "tuong")
        # cửa dưới chân thân, thềm ra tới mép khuôn
        for x in (-1, 0, 1):
            for z in range(R - 1, R + 4):
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, 3 if x == 0 else 2, z))
        for x in (-2, 2):
            for y in range(1, 6):
                k.dat((x, y, R + 2), "cot")
                k.dat((x, y, R + 1), "tuong")
            k.den((x, 6, R + 2))
        for x in (-1, 0, 1):
            k.dat((x, 4, R + 1), "cot")

    def m_gia_chuong(self):
        """Giá chuông hai trụ cao bắc qua miệng giếng hẹp, chuông treo giữa."""
        k, R = self.k, self.R
        self.vien(60)
        for s in (-1, 1):
            x0 = s * (R + 3)
            k.hop((x0 - 1, 0, -2), (x0 + 1, 2, 2), "tuong")
            k.hop((x0, 3, -1), (x0, 15, 1), "cot")
            for i in range(1, 4):  # chống xiên
                k.hop((x0 + s, 6 - i, 0), (x0 + s, 6 - i, 0), "tuong")
            k.hop((s * (R + 1), 0, -1), (s * (R + 3), 0, 1), "san")
        k.hop((-R - 4, 16, -1), (R + 4, 16, 1), "tuong")
        k.hop((-R - 5, 17, -2), (R + 5, 17, 2), "phien")
        k.hop((-R + 2, 18, 0), (R - 2, 18, 0), "mai")
        k.hop((-1, 13, -1), (1, 15, 1), "waxed_copper_block")
        for x, z in ((-2, 0), (2, 0), (0, -2), (0, 2)):
            k.dat((x, 13, z), "waxed_cut_copper_slab[type=top]")
        k.dat((0, 12, 0), "iron_chain[axis=y]")
        k.dat((0, 11, 0), "bell[attachment=ceiling,facing=north]", {"id": "minecraft:bell"})
        for x in (-6, 6):
            k.den((x, 16, 0), xich=3)

    def m_de_song(self):
        """Đê chắn sóng hình lưỡi liềm ôm nửa bắc; lòng giếng là các bậc thềm thoai thoải như bãi nước rút."""
        k, R = self.k, self.R
        for x, z in self.o2:
            d = self.d(x, z)
            if d <= R - RONG and d > self.ts["dao"] + 3:
                cao = max(0, int((d - (self.ts["dao"] + 3)) / 3.4))
                for y in range(1, cao + 1):
                    k.dat((x, self.B + y, z), "san" if y == cao else "tuong")
            g = goc_cua(x, z)
            if R - 0.2 < d <= R + 2.5 and lech(g, 270) < 105:
                cao = round(3 + 13 * math.cos(math.radians(lech(g, 270) * 0.85)) ** 2) - (2 if g % 14 < 5 else 0)
                for y in range(0, cao + 1):
                    k.dat((x, y, z), "cot" if g % 21 < 4 else "tuong")
                if g % 21 < 3 and d > R + 1:
                    k.den((x, cao + 1, z))
        for x, z in self.o2:
            if self.vo(x, z) and 30 < goc_cua(x, z) < 150 and lech(goc_cua(x, z), 90) > 14 and k.hat(x, z, 75) < 0.5:
                k.dat((x, 1, z), "trang_tri")

    def m_vom_vo(self):
        """Mái vòm đá úp trên giếng, sụp mất góc đông nam; còn gân và vài mảng ngói."""
        k, R = self.k, self.R
        ro, cao = R + 1.2, 0.85
        n = int(ro) + 1
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                for y in range(1, int(ro * cao) + 2):
                    s = math.sqrt(x * x + z * z + (y / cao) ** 2)
                    if not ro - 1.5 < s <= ro:
                        continue
                    g = goc_cua(x, z)
                    if lech(g, 90) < 14 and y < 5:
                        continue
                    gan = min(lech(g, a) * math.radians(1) * math.hypot(x, z) for a in range(0, 360, 45)) < 1.0
                    vo = lech(g, 40) < 75 - y * 2 + k.hat(x // 3, z // 3, 76) * 30
                    if vo and not (y < 4):
                        continue
                    if gan or y < 4 and k.hat(x // 2, z // 2, 77) > 0.3:
                        k.dat((x, y, z), "cot")
                    elif not vo and k.hat(x // 3, y // 3, z // 3, 78) > 0.28:
                        k.dat((x, y, z), "mai")
        dinh = max(y for (x, y, z), v in k.o.items() if (x, z) == (0, 0) and k.co((x, y, z)) and y > 0) if k.co((0, int(ro * cao), 0)) else 0
        if dinh:
            k.den((0, dinh, 0), xich=4)
        # đống đổ dưới chỗ sập
        x, z = self.o_cuc(40, R - 5)
        k.dong_vun((x, self.B + 1, z), 4.5, 3, "tuong")


def dung(ts, vung, r):
    k = Khuon(vung, r)
    g = Gieng(ts, k)
    mieng, R, B, H = ts["mieng"], g.R, g.B, ts["hang"]
    g.vo_va_day(3)
    if mieng == "de_song":
        g.m_de_song()
    g.loi_xoan()
    g.dao()
    if mieng == "cang":
        for a in (20, 160, 200, 340):
            g.cau(a)
    elif mieng == "vom_re":
        for a in (180, 0):
            g.cau(a)
    elif mieng == "can_truc":
        for a in (30, 150, 270):
            g.cau(a)
    elif mieng == "than_noi":
        g.cau(270)
    elif mieng == "gia_chuong":
        for a in (20, 110):
            g.cau_ngang(a)
    elif mieng == "de_song":
        g.cau(270)
    else:
        for a in (180, 270):
            g.cau(a)
    if mieng != "than_noi":
        g.loi_vao()
    getattr(g, "m_" + mieng)()
    g.cho_nup() if mieng in ("cang", "vom_re", "can_truc") else None

    k.lam_cu("east" if mieng == "vom_vo" else "north", 0.3, 0.6 if vung in ("phe_tich", "bai_trieu", "rung_dam") else 0.25)
    g.thang_tat()
    g.den_loi()
    be = []
    yd = ts["cao_dao"]

    if mieng == "cang":
        g.ruong_day(270, H)
        g.ruong_tren_loi(315, 0, H - 1)
        g.ruong_day(130, H - 1)
        k.dat((-9, B + 1, 10), "prismarine_brick_stairs[facing=south,half=bottom]")  # chiếc ghế chờ tàu dưới chân đảo
        be = g.be_tren_dao(lui=1.0)
        for a in range(0, 360, 45):  # đèn chìm dưới đáy hồ
            k.dat((round(math.cos(math.radians(a)) * 6), ts["cao_dao"] - SAU_HO, round(math.sin(math.radians(a)) * 6)), "sang")
        k.mocs["boss"] = [(0, ts["cao_dao"] - SAU_HO + 1, 0)]
    elif mieng == "vom_re":
        g.ruong_day(270, H)
        g.ruong_tren_loi(225, 0, H - 1)
        be = g.be_tren_dao()
    elif mieng == "can_truc":
        k.dat((0, yd, 0), "sang")
        k.ruong((0, yd + 1, 0), H, "south")
        g.ruong_tren_loi(340, 1, H - 1)
        for a in (90, 210, 330):
            x, z = g.o_cuc(a, R - 6)
            be.append((x, B + 1, z))
    elif mieng == "than_noi":
        g.ruong_day(270, H)
        g.ruong_tren_loi(200, 0, H - 1)
        x, z = g.o_cuc(0, R - 1.2)
        be = [(0, B + 1, -6), (0, yd + 1, 0), (x, muc_xoan(ts, 0, 1) + 1, z)]
        x, z = g.o_cuc(270, R - 1.2)
        be.append((x, muc_xoan(ts, 270, 0) + 1, z))
    elif mieng == "gia_chuong":
        g.ruong_day(270, H, R - 1.0)
        g.ruong_day(140, H - 1, R - 1.0)
        g.ruong_tren_loi(315, 1, H - 2)
        be = [(0, yd + 1, 0)]
        k.dat((0, yd, 0), "sang")
    elif mieng == "de_song":
        k.dat((0, yd, 0), "sang")
        k.ruong((0, yd + 1, 0), H, "south")
        g.ruong_day(270, H - 1)
        for a in (30, 150, 270):
            x, z = g.o_cuc(a, ts["dao"] + 2)
            be.append((x, B + 1, z))
    else:
        g.ruong_day(270, H)
        g.ruong_tren_loi(315, 0, H - 1)
        g.ruong_day(140, H - 2)
        be = g.be_tren_dao()

    if mieng in ("cang", "vom_re", "vom_vo"):  # thang từ đáy lên mặt đảo: rơi xuống vẫn quay lại trận được
        r0 = ts["dao"]
        for y in range(B + 1, yd + 2):
            k.dat((0, y, r0), "tuong" if y <= yd else "air")
            k.dat((0, y, r0 + 1), "ladder[facing=south]" if y <= yd else "air")
        k.dat((0, yd, r0 + 1), "ladder[facing=south]")
    k.don_vun()
    for p in be:
        k.moc("be", p)
    k.moc("cua", (0, 1, R + 3))
    return k
