"""o01 Đấu Trường Sụp: vành khán đài ôm lòng sân lõm, hốc quanh chân khán đài, một cung đã sập thành dốc gạch.

ĐÂY LÀ MẪU cho 39 mặt bằng khác. Cách làm, theo đúng thứ tự trong dung():
  A. Nghĩ hình bằng MỘT hàm độ cao (x, z) -> cao trước đã. Bộ kiểm đo đúng bản đồ độ cao ấy, nên chỉnh BIEN_THE ở bước này là rẻ nhất.
  B. Đổ khối đặc theo hàm ấy.           C. Khoét phòng, cửa, lối đi (khoet ghi không khí thật).
  D. Làm cũ có hướng.                    E. Đồ mảnh: bậc, tường thấp, đèn, rương, mốc. Vẽ sau cùng để không bị làm cũ gặm mất.
Biến thể khác nhau vì tham số đổi SƠ ĐỒ (hình bao, bậc, cung sập, tháp, tường ngoài), không phải vì to nhỏ hay đổi khối."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong, huong_gan

# Góc tính bằng độ: 0 là đông (+x), 90 là nam (+z), 180 là tây, 270 là bắc. Cửa chính luôn ở nam.
#   ban_kinh      từ tâm (hoặc từ trục giữa, xem dai) ra mặt ngoài tường
#   long_san      bán kính lòng sân
#   bac_khan_dai  số bậc ngồi; cao_bac: mỗi bậc cao mấy khối
#   tuong         tường ngoài cao hơn bậc trên cùng mấy khối
#   cung_sap      bề rộng cung bị sập, độ; huong_sap: các hướng tâm của cung sập (hai hướng = sập hai phía)
#   hinh          "tron" hoặc "bat_giac"; dai: kéo sân thành đường đua, dài thêm mỗi đầu chừng ấy khối
#   hoc           số hốc quanh lòng sân; thap, cao_thap: số tháp trên vành và chiều cao
#   so_be         số bệ đặt mốc "be": san_boss 4 (giữa sân để trống cho boss), o_quai 3, di_tich 5, hiem 1 (vòng giữ chỗ ngay tâm sân)
#   hang          hạng rương tốt nhất, trùng "hang_ruong" trong JSON
BIEN_THE = [
    {"ban_kinh": 22, "long_san": 13, "bac_khan_dai": 3, "cao_bac": 1, "tuong": 1, "cung_sap": 150, "huong_sap": [200], "hinh": "tron", "dai": 0, "hoc": 4, "thap": 2, "cao_thap": 17, "so_be": 4, "hang": 2},
    {"ban_kinh": 22, "long_san": 11, "bac_khan_dai": 5, "cao_bac": 2, "tuong": 6, "cung_sap": 80, "huong_sap": [330], "hinh": "tron", "dai": 0, "hoc": 6, "thap": 0, "cao_thap": 0, "so_be": 4, "hang": 3},
    {"ban_kinh": 17, "long_san": 11, "bac_khan_dai": 1, "cao_bac": 1, "tuong": 0, "cung_sap": 40, "huong_sap": [180], "hinh": "tron", "dai": 0, "hoc": 5, "thap": 8, "cao_thap": 26, "so_be": 3, "hang": 2},
    {"ban_kinh": 21, "long_san": 6, "bac_khan_dai": 7, "cao_bac": 1, "tuong": 0, "cung_sap": 50, "huong_sap": [0], "hinh": "bat_giac", "dai": 0, "hoc": 4, "thap": 0, "cao_thap": 0, "so_be": 5, "hang": 2},
    {"ban_kinh": 13, "long_san": 6, "bac_khan_dai": 2, "cao_bac": 2, "tuong": 3, "cung_sap": 70, "huong_sap": [215], "hinh": "tron", "dai": 9, "hoc": 4, "thap": 0, "cao_thap": 0, "so_be": 1, "hang": 3},
    {"ban_kinh": 14, "long_san": 8, "bac_khan_dai": 2, "cao_bac": 1, "tuong": 13, "cung_sap": 60, "huong_sap": [300], "hinh": "bat_giac", "dai": 0, "hoc": 5, "thap": 0, "cao_thap": 0, "so_be": 3, "hang": 1},
    {"ban_kinh": 22, "long_san": 12, "bac_khan_dai": 4, "cao_bac": 2, "tuong": 1, "cung_sap": 85, "huong_sap": [0, 180], "hinh": "tron", "dai": 0, "hoc": 4, "thap": 4, "cao_thap": 24, "so_be": 4, "hang": 3},
]
BUC = 4  # mặt bậc đầu tiên cao 4: hốc và cửa bên dưới có trần cao 3


def lech(a, b):
    """Góc lệch nhỏ nhất giữa hai hướng, độ."""
    return abs((a - b + 180) % 360 - 180)


class Hinh:
    """Phần thuần toán: mọi câu hỏi "ở (x, z) cao bao nhiêu" trả lời ở đây, chưa đụng tới khối."""

    def __init__(self, ts, k):
        self.ts, self.k = ts, k
        self.R, self.r0, self.n, self.cb = ts["ban_kinh"], ts["long_san"], ts["bac_khan_dai"], ts["cao_bac"]
        self.rong_bac = (self.R - self.r0 - 1.5) / self.n
        self.dinh = BUC + (self.n - 1) * self.cb  # mặt bậc trên cùng

    def d(self, x, z):
        """Khoảng cách theo hình bao: tròn, bát giác, hay đường đua."""
        x = max(0, abs(x) - self.ts["dai"])
        if self.ts["hinh"] == "bat_giac":
            return max(x, abs(z), (x + abs(z)) * 0.7071)
        return math.hypot(x, z)

    def sap(self, x, z):
        """0 là lành, 1 là sập hẳn; mép cung lởm chởm nhờ số ngẫu nhiên theo mảng."""
        nua = self.ts["cung_sap"] / 2
        g = math.degrees(math.atan2(z, x))
        g += (self.k.hat(x // 3, z // 3, 51) - 0.5) * 10
        return max(0.0, min(1.0, max((nua - lech(g, h)) / (nua * 0.55) for h in self.ts["huong_sap"])))

    def bac(self, x, z):
        """Mặt khán đài lúc còn lành; None nếu ngoài vành hay trong lòng sân."""
        d = self.d(x, z)
        if d <= self.r0 or d > self.R + 0.3:
            return None
        if d > self.R - 1.5:
            return self.dinh + self.ts["tuong"]
        return BUC + min(self.n - 1, int((d - self.r0) / self.rong_bac)) * self.cb

    def cao(self, x, z):
        """Mặt trên của khối đặc sau khi sập. Chỗ sập hẳn còn gò gạch cao 0 tới 2, chừa lối phẳng ở giữa cung."""
        h = self.bac(x, z)
        if h is None:
            return 0
        s = self.sap(x, z)
        if s <= 0:
            return h
        g = math.degrees(math.atan2(z, x))
        if min(lech(g, t) for t in self.ts["huong_sap"]) * math.radians(1) * math.hypot(x, z) < 1.8:
            return 0  # lối tắt: đi thẳng từ ngoài vào qua chỗ sập
        return max(0, round((1 - s) ** 1.3 * (h + 0.5) + self.k.hat(x, z, 52) * 1.4 - 0.4))

    def tia(self, goc):
        """Theo hướng goc từ tâm, điểm đầu tiên chạm chân khán đài, kèm véc-tơ đi ra ngoài."""
        c, s = math.cos(math.radians(goc)), math.sin(math.radians(goc))
        t = 0.0
        while self.d(c * t, s * t) <= self.r0:
            t += 0.25
        x, z = c * t, s * t
        ux, uz = self.d(x + .5, z) - self.d(x - .5, z), self.d(x, z + .5) - self.d(x, z - .5)
        dai = math.hypot(ux, uz)
        return x, z, ux / dai, uz / dai


def dung(ts, vung, r):
    k = Khuon(vung, r)
    h = Hinh(ts, k)
    X, Z = h.R + ts["dai"] + 1, h.R + 1
    o_san = [(x, z) for x in range(-X, X + 1) for z in range(-Z, Z + 1) if h.d(x, z) <= h.R + 0.3]

    # A. Bản đồ độ cao, gộp cả tháp. Tháp đứng cách đều trên vành, chừa cung sập và cửa; vài tháp gãy ngang cho dáng lệch.
    cao = {p: h.cao(*p) for p in o_san}
    thap = []
    for i in range(ts["thap"]):
        g = 360 * (i + 0.5) / ts["thap"]  # lệch nửa nhịp để không tháp nào đứng ngay trục cửa và lối bậc
        if ts["thap"] == 2:
            g = (ts["huong_sap"][0] + (1 if i else -1) * (ts["cung_sap"] / 2 + 14)) % 360  # hai tháp canh hai mép chỗ sập
        t = h.R - 2.5
        thap.append((round(math.cos(math.radians(g)) * t), round(math.sin(math.radians(g)) * t), ts["cao_thap"] - (0, 7, 2, 11)[i % 4] * (ts["thap"] > 2)))

    # B. Đổ khối đặc. Nền y = 0 lát cả vành; phần thân dùng vai "tuong", mặt bậc dùng "san" để người chơi đọc ra chỗ đi được.
    for (x, z), c in cao.items():
        k.dat((x, 0, z), "san")
        if h.d(x, z) <= h.r0 and (abs(h.d(x, z) - h.r0 * 0.55) < 0.5 or abs(h.d(x, z) - h.r0) < 0.8):
            k.dat((x, 0, z), "cot" if vung in ("phe_tich", "sa_mac") else "tuong")  # vòng lát dẫn mắt vào giữa sân
        for y in range(1, c + 1):
            k.dat((x, y, z), "san" if y == c <= h.dinh and h.d(x, z) < h.R - 1.5 and not h.sap(x, z) else "tuong")
    dinh_khi = h.dinh + max(3, ts["tuong"])  # tới ngang đầu tường: giếng tường cao mà mọc trên sườn đồi thì đất không treo lơ lửng trong ruột
    for (x, z), c in cao.items():  # khí thật trên lòng sân và khán đài: sườn đồi, cây không chen vào được
        k.khoet((x, c + 1, z), (x, max(dinh_khi, c + 1), z))

    # Tường ngoài: trụ ốp nhô ra và hàng cửa vòm ở phần cao hơn bậc cuối. Có bóng đổ thì từ xa mới thấy là đấu trường chứ không phải bức tường.
    vong = max(8, round(2 * math.pi * h.R / 6))
    for (x, z), c in cao.items():
        if h.d(x, z) <= h.R - 1.5 or c < h.dinh:
            continue
        pha = (math.degrees(math.atan2(z, x)) % 360) / 360 * vong % 1 if not ts["dai"] else ((x + z) % 6) / 6
        if pha < 0.2:
            for y in range(1, c + 1):
                k.dat((x, y, z), "cot")
            if ts["tuong"] >= 2 and not h.sap(x, z):
                k.dat((x, c + 1, z), "nhan")
        elif ts["tuong"] >= 4 and 0.38 < pha < 0.85:
            for tang in range(h.dinh + 2, c - 2, 5):
                k.khoet((x, tang, z), (x, tang + 2, z))
        if 0.38 < pha < 0.85 and h.d(x, z) > h.R - 0.6 and not h.sap(x, z):  # vòm mù khoét sâu một khối ở phần thân đặc bên dưới
            for tang in range(2, min(h.dinh, c - 1) - 2, 5):
                k.khoet((x, tang, z), (x, tang + 2, z))
        if h.d(x, z) > h.R - 0.6 and h.dinh + 1 < c:  # gờ ngang ngăn phần thân với phần tường cao
            k.dat((x, h.dinh + 1, z), "cot")

    # Tháp: thân tròn đặc, khe đèn bốn phía; tháp số chẵn còn chóp, tháp số lẻ đã cụt.
    for i, (x, z, c) in enumerate(thap):
        k.tru((x, 1, z), 2.6, c, "tuong")
        for y in range(h.dinh + 4, c - 2, 6):  # khe sáng bốn phía
            for huong in NGANG:
                q = (x + HUONG[huong][0] * 2, y, z + HUONG[huong][2] * 2)
                k.khoet(q, (q[0], y + 1, q[2]))
                k.dat((q[0] - HUONG[huong][0], y, q[2] - HUONG[huong][2]), "sang")
        if i % 2 == 0:
            k.dia((x, c + 1, z), 3.3, "cot" if vung == "bau_troi" else "mai")
            k.mai_non((x, c + 2, z), 2.7, 5)

    # C. Lối vào phía nam xuyên qua khán đài, rồi lối bậc lên khán đài ở hướng đối diện (hướng nào không sập).
    for x in (-2, -1, 0, 1, 2):
        for z in range(h.r0 - 1, h.R + 1):
            if h.d(x, z) <= h.R + 0.3:
                if abs(x) == 2:
                    for y in range(1, 5):
                        k.dat((x, y, z), "cot" if z in (h.r0 + 1, h.R) else "tuong")
                else:
                    k.khoet((x, 1, z), (x, 3, z))
                    k.dat((x, 4, z), "tuong")
                    k.dat((x, 0, z), "san")
    ngoai = h.R
    loi = next(n for n in ("north", "east", "west") if min(lech({"north": 270, "east": 0, "west": 180}[n], t) for t in ts["huong_sap"]) > ts["cung_sap"] / 2 + 8)
    dx, _, dz = HUONG[loi]
    dau = h.r0 + (ts["dai"] if dx else 0)
    bac_loi, truoc = [], 0
    for t in range(1, h.R - h.r0 - 1):
        for v in (-1, 0, 1):
            x, z = dx * (dau + t) + dz * v, dz * (dau + t) + dx * v
            moi = min(truoc + 1, cao[x, z] if v else max(cao[x, z], 1))
            if v == -1:
                c = min(truoc + 1, cao[dx * (dau + t), dz * (dau + t)])  # mỗi bước lên nhiều nhất một khối
            for y in range(1, c + 1):
                k.dat((x, y, z), "tuong")
            k.khoet((x, c + 1, z), (x, c + 4, z))
            if c > truoc:
                bac_loi.append((x, c, z))
        truoc = c
    cuoi = (dx * (dau + t), truoc, dz * (dau + t))

    # Hốc: phòng nhỏ khoét vào chân khán đài, miệng nhìn ra sân. Rải đều, tránh cửa nam, lối bậc và cung sập.
    cam = [(90, 24), ({"north": 270, "east": 0, "west": 180}[loi], 24)] + [(t, ts["cung_sap"] / 2 + 6) for t in ts["huong_sap"]]
    tot = [g for g in range(0, 360, 3) if all(lech(g, t) > w for t, w in cam)]
    hoc = []
    for i in range(ts["hoc"]):
        g = tot[min(len(tot) - 1, int((i + 0.5) * len(tot) / ts["hoc"]))]
        if all(lech(g, x[0]) >= 22 for x in hoc):
            hoc.append((g, *h.tia(g)))
    ruot = {}
    for g, x0, z0, ux, uz in hoc:
        for (x, z), c in cao.items():
            u, v = (x - x0) * ux + (z - z0) * uz, (z - z0) * ux - (x - x0) * uz
            if -1 < u <= 4.2 and abs(v) <= 1.3 and h.d(x, z) > h.r0 - 1 and c >= BUC and h.d(x, z) < h.R - 1.5:
                ruot.setdefault(g, []).append((x, z, u, v))
                k.khoet((x, 1, z), (x, 3, z))

    # D. Làm cũ: gió quất từ phía cung sập, rêu mọc phía khuất.
    gio = huong_gan(math.cos(math.radians(ts["huong_sap"][0])), math.sin(math.radians(ts["huong_sap"][0])))
    for q in bac_loi:
        k.giu(q, q)
    k.giu((-3, 0, h.r0 - 1), (3, 5, h.R))
    k.lam_cu(gio, 0.55 if vung in ("phe_tich", "sa_mac", "bai_trieu") else 0.4, 0.6 if vung in ("phe_tich", "bai_trieu") else 0.25)

    # E. Đồ mảnh. Mép trong mỗi bậc ngồi là cầu thang quay lưng ra ngoài: vừa ra dáng ghế, vừa bước lên được.
    ten_bac = k.chon("bac", (0, 0, 0))
    for (x, z), c in cao.items():
        if not (h.r0 + 1 < h.d(x, z) < h.R - 1.5) or c < BUC or h.sap(x, z) or not k.dac((x, c, z)) or k.co((x, c + 1, z)):
            continue
        ra = huong_gan(x - max(-ts["dai"], min(ts["dai"], x)), z)
        trong = cong((x, c, z), HUONG[NGUOC[ra]])
        if (x, c, z) not in k.giu_o and k.o.get(trong) == ("minecraft:air", {}) and k.dac((x, c - 1, z)):
            k.dat((x, c, z), f"{ten_bac}[facing={ra},half=bottom]")
    for q in bac_loi:
        k.dat(q, f"{ten_bac}[facing={loi},half=bottom]")

    # Lan can trên bục đầu tiên, cách quãng; cứ vài ô một ngọn đèn: vòng sáng này cho biết lòng sân ở đâu khi trời tối.
    lan_can = [p for p in cao if h.r0 < h.d(*p) <= h.r0 + 1 and cao[p] == BUC and k.dac((p[0], BUC, p[1])) and not k.co((p[0], BUC + 1, p[1])) and abs(p[0] * dz + p[1] * dx) > 2]
    lan_can.sort(key=lambda p: math.atan2(p[1], p[0]))
    for i, (x, z) in enumerate(lan_can):
        if k.hat(x, z, 61) < 0.12:
            continue
        k.dat((x, BUC + 1, z), "rao")
        if i % 9 == 4:
            k.den((x, BUC + 2, z))
    for z in range(h.r0 + 2, h.R - 1, 4):
        k.den((0, 4, z), xich=1)

    # Hốc: xen kẽ hốc để rương và hốc kho. Hốc nào cũng có đèn treo để nhìn từ giữa sân là đếm được.
    # Rương: một trong hốc xa cửa nhất, một trên chỗ ngồi danh dự ở cuối lối bậc.
    rieng = sorted(ruot, key=lambda g: -lech(g, 90))
    for i, g in enumerate(rieng):
        o = sorted(ruot[g], key=lambda t: (-t[2], abs(t[3])))
        _, _, _, ux, uz = next(t for t in hoc if t[0] == g)
        x, z = o[0][:2]
        k.den((min(o, key=lambda t: abs(t[2] - 2) + abs(t[3]))[0], 4, min(o, key=lambda t: abs(t[2] - 2) + abs(t[3]))[1]), xich=1)
        if i == 0:
            k.ruong((x, 1, z), ts["hang"], huong_gan(-ux, -uz))
        else:
            for x, z, u, v in o:
                if u > 2.6 and k.hat(x, z, 62) < 0.7:
                    k.dat((x, 1, z), "trang_tri")
                elif u < 0.6 and abs(v) > 0.8:  # chấn song gãy còn lại hai bên miệng hốc
                    k.hop((x, 1, z), (x, 3, z), "song")
    cx, cy, cz = cuoi
    k.dat((cx, cy + 1, cz), f"{ten_bac}[facing={loi},half=bottom]")  # ghế danh dự nhìn thẳng xuống sân
    for v in (-1, 1):
        k.dat((cx + dz * v, cy + 1, cz + dx * v), "nhan")
        k.den((cx + dz * v, cy + 2, cz + dx * v))
    cx, cz = cx - dx, cz - dz
    if ts["hang"] > 1:
        k.ruong((cx + dz, k_mat(k, cx + dz, cz + dx), cz + dx), ts["hang"] - 1, NGUOC[loi])

    # Chỗ núp: vài mảng tường đổ cao hai khối nằm rìa sân, đủ che một người khỏi đòn bắn thẳng.
    for i in range(6):
        g = 22 + 60 * i
        if min(lech(g, t) for t in (90, {"north": 270, "east": 0, "west": 180}[loi])) < 25 or k.hat(i, 71) < 0.35 or h.r0 < 8:
            continue
        x, z = round(math.cos(math.radians(g)) * h.r0 * 0.8), round(math.sin(math.radians(g)) * h.r0 * 0.8)
        doc = abs(math.cos(math.radians(g))) > 0.7
        for v in (-1, 0, 1):
            q = (x, 1, z + v) if doc else (x + v, 1, z)
            if not k.co(q):
                k.hop(q, (q[0], 1 + (v < 1), q[2]), "tuong")

    # Bệ trong sân: dựng khối kê ở y = 1, mốc nằm ở ô TRỐNG ngay trên nó; mã trong game sẽ tự dựng đèn lên mốc.
    n = ts["so_be"]
    for i in range(n if n > 1 else 0):
        g = math.radians((45 if n == 4 else 270) + 360 * i / n)
        x = round(math.cos(g) * (h.r0 * 0.68 + ts["dai"]))
        z = round(math.sin(g) * h.r0 * 0.68)
        k.dat((x, 1, z), "nhan")
        for m in NGANG:
            k.dat(cong((x, 1, z), HUONG[m]), f"{ten_bac}[facing={NGUOC[m]},half=bottom]")
        k.moc("be", (x, 2, z))
    if n == 1:
        k.dia((0, 0, 0), 2.5, "nhan")
        k.dat((0, 0, 0), "sang")
        k.moc("be", (0, 1, 0))
    k.moc("cua", (0, 1, ngoai))
    return k


def k_mat(k, x, z):
    """Ô trống đầu tiên tính từ trên xuống tại (x, z)."""
    y = max(p[1] for p in k.o)
    while not k.co((x, y, z)):
        y -= 1
    return y + 1

