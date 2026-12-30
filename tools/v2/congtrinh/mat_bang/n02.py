"""n02 Mắt Đất: hố mở hình con mắt, mi đá dựng quanh miệng hố, lối xoắn ôm vách đi xuống con ngươi.

Cách dựng theo thứ tự trong dung():
  A. Hình bao của miệng mắt (tròn, hạnh nhân, hai tròng, bát giác): một hàm khoảng cách tới mép hố.
  B. Vỏ đá quanh hố, đáy hố, ruột khoét thật.       C. Mi đá theo kiểu của biến thể (đây là thứ nhìn thấy từ xa).
  D. Làm cũ.            E. Lối xoắn, hốc nấp, thang tắt, con ngươi, đèn, rương, mốc, lối vào."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong, huong_gan

#   dang      hình bao miệng mắt: tron | hanh_nhan | doi | bat_giac
#   mi        kiểu mi đá: mot (một mi trùm từ phía bắc) | rang (vành răng thấp, con ngươi dựng giữa hố) | go (hai gờ mi kèm lông mi toả ra)
#             | song_mui (sống mũi vắt qua hai tròng, hai cung mày) | non (miệng núi dựng cao) | vom (mi khép thành vòm, chừa khe) | gai (tường thấp, tám gai cong)
#   ban_kinh  bán kính hố (hạnh nhân: nửa chiều dài); rong: nửa bề ngang của mắt hạnh nhân; lech: hai tròng cách tâm chừng ấy
#   sau       hố sâu mấy khối; vong: lối xoắn đi mấy vòng; cao_mi: mi đá cao mấy khối; khep: mi khép bao nhiêu (0 tới 1)
BIEN_THE = [
    {"dang": "tron", "mi": "mot", "ban_kinh": 13, "rong": 0, "lech": 0, "sau": 8, "vong": 0.83, "cao_mi": 22, "khep": 0.55, "so_be": 1, "hang": 3},
    {"dang": "tron", "mi": "rang", "ban_kinh": 11, "rong": 0, "lech": 0, "sau": 18, "vong": 1.7, "cao_mi": 7, "khep": 0.0, "so_be": 1, "hang": 4},
    {"dang": "hanh_nhan", "mi": "go", "ban_kinh": 18, "rong": 10, "lech": 0, "sau": 9, "vong": 0.83, "cao_mi": 9, "khep": 0.45, "so_be": 1, "hang": 3},
    {"dang": "doi", "mi": "song_mui", "ban_kinh": 10, "rong": 0, "lech": 9, "sau": 9, "vong": 0.83, "cao_mi": 15, "khep": 0.3, "so_be": 3, "hang": 2},
    {"dang": "tron", "mi": "non", "ban_kinh": 9, "rong": 0, "lech": 0, "sau": 6, "vong": 0.83, "cao_mi": 17, "khep": 0.2, "so_be": 3, "hang": 2},
    {"dang": "tron", "mi": "vom", "ban_kinh": 17, "rong": 0, "lech": 0, "sau": 8, "vong": 0.83, "cao_mi": 14, "khep": 0.7, "so_be": 4, "hang": 3},
    {"dang": "bat_giac", "mi": "gai", "ban_kinh": 13, "rong": 0, "lech": 0, "sau": 5, "vong": 0.83, "cao_mi": 24, "khep": 0.6, "so_be": 4, "hang": 2},
]
RONG_LOI = 3.2  # bề ngang lối xoắn


class Mat:
    """Phần thuần toán: hình bao miệng mắt, lối xoắn, hốc."""

    def __init__(self, ts):
        self.ts = ts
        self.R, self.D = ts["ban_kinh"], ts["sau"]
        self.vanh = 12 if ts["mi"] == "non" else 4
        self.cua_x = -ts["lech"] if ts["dang"] == "doi" else 0
        z = 0
        while self.s(self.cua_x, z + 1) <= 0:
            z += 1
        self.mep_nam = z
        self.goc_cua = math.degrees(math.atan2(z, self.cua_x))

    def s(self, x, z):
        """Khoảng cách từ (x, z) ra ngoài mép hố; âm là đang ở trong hố."""
        dang = self.ts["dang"]
        if dang == "hanh_nhan":
            a, b = self.R, self.ts["rong"]
            to = (a * a + b * b) / (2 * b)
            return max(math.hypot(x, z - (to - b)), math.hypot(x, z + (to - b))) - to
        if dang == "doi":
            return min(math.hypot(x - self.ts["lech"], z), math.hypot(x + self.ts["lech"], z)) - self.R
        if dang == "bat_giac":
            return max(abs(x), abs(z), (abs(x) + abs(z)) * 0.7071) - self.R
        return math.hypot(x, z) - self.R

    def lop_loi(self, x, z):
        """Các độ cao mà lối xoắn đi qua cột (x, z). Bắt đầu ở cửa (y = 0), đi theo chiều tăng góc, tới đáy là -sau."""
        span = 360 * self.ts["vong"]
        rel = (math.degrees(math.atan2(z, x)) - self.goc_cua) % 360
        if rel > 348:
            rel -= 360
        ra = []
        while rel <= span:
            y = -round(max(0.0, rel - 14) / (span - 14) * self.D)
            if y > -self.D:
                ra.append(y)
            rel += 360
        return ra

    def mep(self, goc):
        """Điểm trên mép hố theo hướng goc (độ) từ tâm."""
        c, s = math.cos(math.radians(goc)), math.sin(math.radians(goc))
        t = 40.0
        while t > 0 and self.s(c * t, s * t) > 0:
            t -= 0.25
        return c * t, s * t, c, s

    def thoang(self, goc):
        """Hốc ở chân vách theo hướng này có bị lối xoắn chắn miệng không."""
        x, z, c, s = self.mep(goc)
        for d in (-14, -7, 0, 7, 14):
            px, pz, _, _ = self.mep(goc + d)
            if any(y - 1 <= -self.D + 3 for y in self.lop_loi(round(px * 0.93), round(pz * 0.93))):
                return False
        return True


def cot_mi(k, cao, gi="tuong", nhan_mep=None, chan=()):
    """Đổ một tấm đá mỏng theo mặt cong cao[(x, z)] -> y, dày đủ để ô nọ dính mặt ô kia. chan: những cột đổ đặc xuống tận đất làm gốc."""
    for (x, z), y in cao.items():
        ke = [cao[p] for p in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)) if p in cao]
        day = 1 if (x, z) in chan else max(1, min(min(ke, default=y), y - 1))
        for yy in range(day, y + 1):
            k.dat((x, yy, z), gi)
        if nhan_mep and len(ke) < 4:
            k.dat((x, y, z), nhan_mep)


def gai(k, goc_x, goc_z, y0, dx, dz, cao, ra, than="cot"):
    """Một cái lông mi: mọc lên và ngả dần theo (dx, dz), từng bước dính mặt nhau, to ở gốc."""
    x, z = goc_x, goc_z
    for i in range(cao):
        t = (i + 1) / cao
        nx, nz = round(goc_x + dx * ra * t * t), round(goc_z + dz * ra * t * t)
        y = y0 + i
        k.dat((x, y, z), than)
        while x != nx:
            x += 1 if nx > x else -1
            k.dat((x, y, z), than)
        while z != nz:
            z += 1 if nz > z else -1
            k.dat((x, y, z), than)
        if t < 0.4:
            for h in NGANG:
                k.dat((x + HUONG[h][0], y, z + HUONG[h][2]), "tuong")
    k.dat((x, y0 + cao, z), "nhan")


def mi_da(k, m):
    """Phần nhô trên mặt đất: thứ để nhận ra công trình từ xa."""
    ts, R, D = m.ts, m.R, m.D
    mi, H, khep = ts["mi"], ts["cao_mi"], ts["khep"]
    if mi == "mot":  # một mi mắt lớn mở từ bờ bắc, vươn ra trùm nửa hố
        rx, zb = R + 3, -(R + 4)
        cao = {}
        for x in range(-rx, rx + 1):
            f = math.sqrt(max(0.0, 1 - (x / (rx + 0.5)) ** 2))
            moi = zb + khep * 2 * R * f + 3
            for z in range(zb, math.floor(moi) + 1):
                if m.s(x, z) > m.vanh + 1:
                    continue
                y = round(H * f ** 0.7 * math.sin(math.pi / 2 * min(1.0, (z - zb) / max(1.0, moi - zb))) ** 0.8)
                if y > 0:
                    cao[x, z] = y
        goc = {(x, z) for x, z in cao if (x, z - 1) not in cao}
        cot_mi(k, cao, "tuong", "nhan", goc)
        for x in range(-rx + 3, rx - 2, 4):  # lông mi chĩa lên ở mép mi
            zs = [z for (px, z) in cao if px == x]
            if zs:
                z = max(zs)
                gai(k, x, z, cao[x, z] + 1, x / rx, 0.6, 4, 2)
        for x in (-R - 2, -R + 3, R - 3, R + 2):  # gân mi chống xuống bờ
            for (px, z), y in cao.items():
                if px == x and (z - zb) == 3:
                    for yy in range(1, y):
                        k.dat((x, yy, z), "cot")
    elif mi == "rang":  # vành răng đá thấp quanh miệng giếng
        for i in range(12):
            g = math.radians(30 * i + 15)
            x, z = round(math.cos(g) * (R + 2.5)), round(math.sin(g) * (R + 2.5))
            c = H if i % 2 else max(2, H - 2)
            for y in range(1, c + 1):
                k.dat((x, y, z), "cot")
                if y <= 1:  # chân răng chỉ loe một lớp, người đi trên bờ vẫn lách qua được
                    for h in NGANG:
                        k.dat((x + HUONG[h][0], y, z + HUONG[h][2]), "tuong")
    elif mi == "go":  # hai gờ mi ôm mắt hạnh nhân: mi trên cao, mi dưới khép thấp, đuôi mắt kéo dài
        for x in range(-R - 2, R + 3):
            f = math.sqrt(max(0.0, 1 - (x / (R + 3)) ** 2))
            for z in range(-ts["rong"] - 6, ts["rong"] + 7):
                s = m.s(x, z)
                if not 0 < s <= 4:
                    continue
                cao_mi = H if z < 0 else max(2, round(H * khep))
                y = round(cao_mi * f * max(0.0, 1 - abs(s - 2.2) / 2.4))
                for yy in range(1, y + 1):
                    k.dat((x, yy, z), "cot" if yy == y else "tuong")
        for x in (-13, -7, 0, 7, 13):
            z = -1
            while m.s(x, z) <= 2.2:
                z -= 1
            f = math.sqrt(max(0.0, 1 - (x / (R + 3)) ** 2))
            gai(k, x, z, max(1, round(H * f * 0.8)), x / R * 0.7, -1, 9 if x == 0 else 7, 5)
        for dau in (-1, 1):  # đuôi mắt: nêm đá vút lên ở hai khoé
            for i in range(1, 5):
                for y in range(1, 2 + i):
                    k.dat((dau * (R + i), y, 0), "cot" if y == 1 + i else "tuong")
    elif mi == "song_mui":  # sống mũi vắt cầu qua eo hai tròng, cung mày dựng ở bờ bắc mỗi tròng
        neo = math.floor(math.sqrt(R * R - ts["lech"] ** 2)) + 4
        cao = {}
        for x in (-1, 0, 1):
            for z in range(-neo, neo + 1):
                cao[x, z] = max(1, round((H - abs(x)) * math.sqrt(max(0.0, 1 - (z / (neo + 0.6)) ** 2))))
        cot_mi(k, cao, "tuong")
        for z in range(-neo + 2, neo - 1, 3):
            k.dat((0, cao[0, z] + 1, z), "nhan")
        for tam in (-ts["lech"], ts["lech"]):
            for g in range(200, 341, 2):
                c, s = math.cos(math.radians(g)), math.sin(math.radians(g))
                day = math.sin(math.radians((g - 200) / 140 * 180))
                for t in (R + 1.6, R + 2.6):
                    x, z = round(tam + c * t), round(s * t)
                    for y in range(1, 3 + round(6 * day)):
                        k.dat((x, y, z), "tuong" if y < 2 + round(6 * day) else "cot")
    elif mi == "non":  # miệng núi: tường hố dựng cao thành nón đá, mẻ một phía
        n = R + m.vanh
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                s = m.s(x, z)
                if not 0 < s <= m.vanh:
                    continue
                h = H - 2 if s <= 1.5 else H if s <= 3 else H * (1 - (s - 3) / (m.vanh - 2))
                me = abs((math.degrees(math.atan2(z, x)) - 200 + 180) % 360 - 180)
                if me < 40:  # chỗ mẻ
                    h *= khep + (1 - khep) * me / 40
                h = max(0, round(h + k.hat(x // 2, z // 2, 81) * 2 - 1))
                for y in range(1, h + 1):
                    k.dat((x, y, z), "packed_ice" if y > H * 0.7 and y > h - 3 else "tuong")  # vành mi đóng băng, sẫm hơn thân nón
        for i in range(5):
            g = math.radians(72 * i - 40)
            x, z = round(math.cos(g) * (R + 2.5)), round(math.sin(g) * (R + 2.5))
            gai(k, x, z, H - 1, math.cos(g), math.sin(g), 5 + i % 3, 2, "blue_ice")
    elif mi == "vom":  # hai mi khép dở: những vỉa đá cong từ bắc và nam vươn lên, đầu vỉa nối thành hai bờ mi, giữa chừa khe mắt
        rn = R + 3
        cao, bo = {}, {}
        for x in range(-R, R + 1):
            khe = max(1.0, (1 - khep) * R * (1 - (x / R) ** 2) + 1)
            vom = H * math.sqrt(max(0.0, 1 - (x / (rn + 1.0)) ** 2))
            zn = math.floor(math.sqrt(rn * rn - x * x))
            for dau in (-1, 1):
                for i in range(math.ceil(khe), zn + 1):
                    y = max(1, round(vom * math.sqrt(max(0.0, 1 - (i / (zn + 0.5)) ** 2))))
                    if (x + R) % 6 < 2:  # thân vỉa
                        cao[x, dau * i] = y
                    if i == math.ceil(khe):
                        bo[x, dau * i] = y
        cot_mi(k, cao, "mai", None, {p for p in cao if abs(p[1]) == max(abs(z) for x, z in cao if x == p[0])})
        cot_mi(k, bo, "tuong", "nhan")
        for x, z in cao:
            if (x + R) % 6 == 0 and z % 4 == 0:
                k.dat((x, cao[x, z] + 1, z), "cot")
    else:  # gai: tường thành thấp và tám lông mi đá cong vào giữa
        n = R + 4
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                if 1 < m.s(x, z) <= 3:
                    for y in range(1, 6):
                        k.dat((x, y, z), "cot" if y == 5 else "tuong")
                    if (x + z) % 4 == 0:
                        k.dat((x, 6, z), "nhan")
        for i in range(8):
            g = math.radians(45 * i + 22.5)
            x, z = round(math.cos(g) * (R + 3)), round(math.sin(g) * (R + 3))
            gai(k, x, z, 1, -math.cos(g), -math.sin(g), H - (i % 2) * 7, round((R + 3) * khep))


def do_de_lai(k, m, loi, ngoai):
    """Đồ vật người trước bỏ lại, đúng thứ mà "su" trong JSON nhắc tới. Đặt sau cùng, chỉ vào ô còn trống trên sàn đặc, né mốc việc."""
    ts, D = m.ts, m.D
    moc = [p for ds in k.mocs.values() for p in ds]

    def trong(x, y, z):
        return not k.co((x, y, z)) and k.dac((x, y - 1, z)) and (x, y - 1, z) not in loi and all(abs(x - a) + abs(z - c) > 2 for a, _, c in moc)

    def gan(x, y, z, khoi):
        """Đặt khoi ở ô trống gần (x, z) nhất."""
        for dx, dz in sorted(((dx, dz) for dx in range(-4, 5) for dz in range(-4, 5)), key=lambda t: (abs(t[0]) + abs(t[1]), t)):
            if trong(x + dx, y, z + dz):
                k.dat((x + dx, y, z + dz), khoi)
                return (x + dx, z + dz)
        return None

    day, rm = -D + 1, round(m.R * 0.45)
    if ts["mi"] == "mot":  # ghế xếp ngửa lên trời và quyển sổ
        gan(-2, day, -rm, "spruce_stairs[facing=north,half=bottom]")
        gan(0, day, -rm, "lectern[facing=south]")
    elif ts["mi"] == "rang":  # dây thừng buộc đầu cầu, vỏ đèn cạn dầu quay về trụ
        gan(-1, 1, -m.R - 2, "spruce_fence")
        for x in (-3, -1, 1, 3):
            gan(x, day, rm, "flower_pot")
    elif ts["mi"] == "go":  # vò nước úp dưới hốc
        gan(-rm - 3, day, 0, "decorated_pot")
    elif ts["mi"] == "song_mui":  # hai hàng bát đối nhau qua sống đá, bên tây thiếu một chiếc
        for ben in (-1, 1):
            for i, z in enumerate((-4, -2, 2, 4)):
                if not (ben < 0 and i == 2):
                    gan(ben * 3, day, z, "flower_pot")
    elif ts["mi"] == "non":  # hai gậy chống cắm ở cửa hầm
        for x in (m.cua_x - 3, m.cua_x + 3):
            gan(x, 1, ngoai, "spruce_fence")
    elif ts["mi"] == "vom":  # chồng nêm đá nằm ngay dưới khe mắt
        for x in (-5, -4, -3, 3):
            gan(x, day, 0, "end_stone_brick_slab[type=bottom]")
    else:  # bảng gỗ mục
        gan(2, day, m.mep_nam - 5, "lectern[facing=south]")


def dung(ts, vung, r):
    k = Khuon(vung, r)
    m = Mat(ts)
    R, D, V = m.R, m.D, m.vanh
    n = R + ts["lech"] + V + 1
    o_vung = [(x, z, m.s(x, z)) for x in range(-n, n + 1) for z in range(-n, n + 1)]

    # B. Vỏ đá, đáy hố, ruột hố. Phần trên mặt đất dọn sạch để đồi, cây không lấp mắt.
    vanh_vo = min(V, 4)
    tran = max(4, ts["cao_mi"] if ts["mi"] == "vom" else 4)
    for x, z, s in o_vung:
        if s <= 0:
            k.dat((x, -D, z), "san")
            for y in range(-D + 1, tran + 1):
                k.khi((x, y, z))
        elif s <= V:
            for y in range(-D if s <= vanh_vo else 0, 0):
                k.dat((x, y, z), "tuong")
            k.dat((x, 0, z), "cot" if s <= 1 else "san")
            for y in range(1, tran + 1 if s <= vanh_vo else 4):
                k.khi((x, y, z))

    mi_da(k, m)

    # D. Làm cũ, gió thổi từ tây.
    k.giu((m.cua_x - 3, -D, m.mep_nam - 4), (m.cua_x + 3, 5, m.mep_nam + V + 2))
    k.lam_cu("west", 0.3, 0.35)

    # E1. Lối xoắn ôm vách, dày hai khối, bậc thang ở mỗi chỗ đổi độ cao.
    loi = {}
    for x, z, s in o_vung:
        if -RONG_LOI < s <= 0:
            for y in m.lop_loi(x, z):
                loi[x, y, z] = True
    ten_bac = k.chon("bac", (0, 0, 0))
    for x, y, z in loi:
        k.dat((x, y, z), "san")
        if y - 1 > -D:
            k.dat((x, y - 1, z), "tuong")
        for yy in range(y + 1, y + 4):
            if (x, yy, z) not in loi and (x, yy + 1, z) not in loi:
                k.khi((x, yy, z))
    for x, y, z in loi:
        g = math.atan2(z, x)
        huong = huong_gan(math.sin(g), -math.cos(g))
        dx, _, dz = HUONG[huong]
        if (x + dx, y + 1, z + dz) in loi:
            k.dat((x, y, z), f"{ten_bac}[facing={huong},half=bottom]")

    # E2. Đèn chìm trong vách đi theo lối xuống: nhìn từ miệng hố thấy chuỗi sáng dẫn tới đáy.
    for x, z, s in o_vung:
        if 0 < s <= 1:
            g = math.degrees(math.atan2(z, x))
            for y in m.lop_loi(round(x * 0.9), round(z * 0.9)):
                if y + 2 <= 0 and int(g // 6) % 4 == 0 and int((g - 1.5) // 6) % 4 == 0:
                    k.dat((x, y + 2, z), "sang")

    # E3. Hốc nấp ở chân vách; mỗi hốc một ngọn đèn treo, rương nằm trong những hốc xa cửa nhất.
    hoc = []
    for g in sorted(range(0, 360, 4), key=lambda g: -abs((g - m.goc_cua + 180) % 360 - 180)):
        lech = lambda a: abs((g - a + 180) % 360 - 180)
        if len(hoc) < 3 and lech(m.goc_cua) > 20 and all(lech(a) >= 55 for a in hoc) and m.thoang(g):
            hoc.append(g)
    cho_ruong = []
    for g in hoc:
        x0, z0, c, s = m.mep(g)
        o = []
        for x, z, sx in o_vung:
            u, v = (x - x0) * c + (z - z0) * s, (z - z0) * c - (x - x0) * s
            if -1.5 < u <= 3.6 and abs(v) <= 1.7 and sx <= 3.2:
                if sx > 0:
                    o.append((u, -abs(v), x, z))
                    k.dat((x, -D, z), "san")
                for y in range(-D + 1, -D + 4):
                    k.khi((x, y, z))
        if o:
            _, _, x, z = max(o)
            if -D + 4 <= 0:
                k.den((x, -D + 4, z), xich=1)
            cho_ruong.append((x, z, huong_gan(-c, -s)))
    so_ruong = 0
    for x, z, mat in cho_ruong[:2]:
        k.ruong((x, -D + 1, z), ts["hang"] if so_ruong == 0 else max(1, ts["hang"] - 1), mat)
        so_ruong += 1

    # E4. Con ngươi: vòng lát quanh tâm mỗi tròng, chấm sáng giữa.
    tam = [(-ts["lech"], 0), (ts["lech"], 0)] if ts["dang"] == "doi" else [(0, 0)]
    r_ngu = max(3, min(5, R // 3))
    for cx, cz in tam:
        for x in range(-r_ngu, r_ngu + 1):
            for z in range(-r_ngu, r_ngu + 1):
                d = math.hypot(x, z)
                if d <= r_ngu + 0.3 and (cx + x, -D + 1, cz + z) not in loi:
                    k.dat((cx + x, -D, cz + z), "nhan" if d > r_ngu - 1 else "sang" if d < 1.2 else "mai")

    # E5. Mốc việc.
    if ts["so_be"] == 1 and ts["mi"] != "rang":
        k.moc("be", (0, -D + 1, 0))
    elif ts["so_be"] == 1:
        k.moc("be", (0, -D + 1, 5))
    elif ts["dang"] == "doi":
        for p in ((-ts["lech"], 0), (ts["lech"], 0), (0, 0)):
            k.moc("be", (p[0], -D + 1, p[1]))
    else:
        rb = (R - 4) * 0.75 if ts["mi"] != "gai" else R * 0.5
        for i in range(ts["so_be"]):
            g = math.radians(360 * i / ts["so_be"] + (45 if ts["so_be"] == 4 else 270))
            x, z = round(math.cos(g) * rb), round(math.sin(g) * rb)
            k.dat((x, -D, z), "nhan")
            k.moc("be", (x, -D + 1, z))
    # mảng đá đổ trên đáy hố làm chỗ nấp
    for i, g in enumerate((20, 150, 265)):
        t = R * 0.45
        x = round(math.cos(math.radians(g)) * t) + (ts["lech"] if i != 1 else -ts["lech"])
        z = round(math.sin(math.radians(g)) * t)
        if ts["mi"] == "rang":
            continue
        for v in (-1, 0, 1):
            q = (x + v, -D + 1, z) if g != 150 else (x, -D + 1, z + v)
            if m.s(q[0], q[2]) < -RONG_LOI and all(abs(q[0] - p[0]) + abs(q[2] - p[2]) > 2 for p in k.mocs["be"]):
                k.hop(q, (q[0], q[1] + (v < 1), q[2]), "tuong")

    # E6. Con ngươi dựng giữa giếng sâu, cầu đá một lối từ bờ bắc ra kho trên đỉnh.
    if ts["mi"] == "rang":
        for y in range(-D + 1, 1):
            k.dia((0, y, 0), 2.6, "cot" if y % 6 == 0 else "tuong")
        for y in range(1, 14):  # cột con ngươi vươn cao, đầu cột sáng: thứ thấy được từ xa
            k.dat((0, y, 2), "cot" if y < 12 else "sang")
        for z in range(-R - 1, -2):
            for x in (0, 1):
                k.dat((x, 0, z), "san")
                for y in range(1, 4):
                    k.khi((x, y, z))
        k.ruong((0, 1, 1), ts["hang"] - 1, "north")

    # E7. Thang tắt từ đáy lên bờ, đặt trong khoảng vách không có lối xoắn.
    if ts["vong"] < 1:
        for dz in range(0, R):
            z = m.mep_nam - 2 - dz
            x = 0
            while m.s(x + 1, z) <= 0:
                x += 1
            rel = (math.degrees(math.atan2(z, x)) - m.goc_cua) % 360
            if 360 * ts["vong"] + 6 < rel < 340 and not m.lop_loi(x, z) and all(k.dac((x + 1, y, z)) for y in range(-D + 1, 1)):
                k.thang_leo((x, -D + 1, z), D, "west")
                k.khoet((x, 1, z), (x, 3, z))
                break

    # E8. Đèn cọc trên bờ: viền miệng mắt sáng lên trong đêm, chừa lối vào và chỗ cầu.
    if ts["mi"] not in ("non", "vom", "gai"):
        bo = sorted(((x, z) for x, z, s in o_vung if 0 < s <= 1), key=lambda p: math.atan2(p[1], p[0]))
        dat_roi = []
        for x, z in bo:
            if (abs(x - m.cua_x) <= 3 and z > 0) or (ts["mi"] == "rang" and -1 <= x <= 2 and z < 0):
                continue
            if all(abs(x - a) + abs(z - b) >= 6 for a, b in dat_roi) and not k.co((x, 1, z)) and k.dac((x, 0, z)):
                dat_roi.append((x, z))
                k.dat((x, 1, z), "rao")
                k.den((x, 2, z))
    else:
        for i in range(8):
            x0, z0, c, s = m.mep(45 * i + 10)
            x, z = round(x0 + c * 1), round(z0 + s * 1)
            if k.dac((x, 0, z)) and not (abs(x - m.cua_x) <= 3 and z > 0) and not k.co((x, 1, z)):
                k.den((x, 1, z))

    # E9. Lối vào phía nam: từ mép ngoài cùng của công trình thẳng tới đầu lối xoắn.
    ngoai = max(p[2] for p, khoi in k.o.items() if khoi[0] != "minecraft:air")
    for x in range(m.cua_x - 1, m.cua_x + 2):
        for z in range(m.mep_nam, ngoai + 1):
            if m.s(x, z) > 0:
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, 3, z))
    for x in (m.cua_x - 2, m.cua_x + 2):  # hai cột đèn đánh dấu cửa
        for y in range(1, 4):
            k.dat((x, y, ngoai), "cot")
        k.dat((x, 0, ngoai), "san")
        k.den((x, 4, ngoai))
    k.moc("cua", (m.cua_x, 1, ngoai))
    do_de_lai(k, m, loi, ngoai)
    k.don_vun()
    return k
