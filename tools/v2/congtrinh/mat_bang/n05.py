"""n05 Hang Rễ: khối hình là rễ đùn cong; đường đi rẽ nhánh như cành cây, rễ to thì chui xuyên được.

Mỗi biến thể một SƠ ĐỒ khác hẳn (tham số "dang"): tán vòm quanh gốc đổ, xương sườn dài, vương miện vuốt rỗng giữa,
xoắn ốc, ba cụm cây chân đước, sân vuông bốn gốc bắt chéo, quạt rễ toả từ một thân. Thứ tự vẽ: sàn và khí -> rễ ->
khoét đường -> rương, đèn, mốc."""
import math

from nen import Khuon

# dang: sơ đồ; so_re: số rễ chính (cụm với "ba_cum", chân mỗi cụm cố định); noi_vom: các rễ có nối nhau trên đầu không;
# ban_kinh: tầm vươn từ tâm; cao: độ cao đỉnh rễ; so_be: số mốc "be"; hang: hạng rương tốt nhất (trùng "hang_ruong").
BIEN_THE = [
    {"dang": "tan_vom", "so_re": 6, "noi_vom": True, "ban_kinh": 22, "cao": 15, "so_be": 1, "hang": 3},
    {"dang": "suon_dai", "so_re": 10, "noi_vom": True, "ban_kinh": 22, "cao": 11, "so_be": 1, "hang": 3},
    {"dang": "vuong_mien", "so_re": 9, "noi_vom": False, "ban_kinh": 22, "cao": 18, "so_be": 1, "hang": 4},
    {"dang": "xoan_oc", "so_re": 1, "noi_vom": False, "ban_kinh": 21, "cao": 17, "so_be": 3, "hang": 2},
    {"dang": "ba_cum", "so_re": 3, "noi_vom": True, "ban_kinh": 22, "cao": 14, "so_be": 3, "hang": 2},
    {"dang": "bat_cheo", "so_re": 8, "noi_vom": True, "ban_kinh": 21, "cao": 19, "so_be": 4, "hang": 3},
    {"dang": "quat", "so_re": 5, "noi_vom": False, "ban_kinh": 22, "cao": 23, "so_be": 5, "hang": 2},
]

# Vỏ rễ theo vùng: khối chính, khối đốm, khối phủ mặt trên. Toàn khối toàn thân hoặc đồng đã bọc sáp, không mục, không cháy lan.
VO = {
    "rung_dam": ("mangrove_wood", "muddy_mangrove_roots", "moss_block"),
    "co_may": ("waxed_weathered_copper", "waxed_exposed_copper", "waxed_oxidized_copper"),
    "nether": ("crimson_hyphae", "nether_wart_block", "stripped_crimson_hyphae"),
    "san_chuong": ("dark_oak_wood", "stripped_dark_oak_wood", "waxed_weathered_cut_copper"),
    "bai_trieu": ("spruce_wood", "stripped_spruce_wood", "moss_block"),
    "phe_tich": ("dark_oak_wood", "mossy_cobblestone", "moss_block"),
    "bau_troi": ("stripped_pale_oak_wood", "pale_oak_wood", "calcite"),
}
NEN_CAO = 5  # không khí thật trên mặt sàn: cây cỏ của thế giới không chen vào lối đi


def vong(do, ban_kinh, tam=(0, 0)):
    g = math.radians(do)
    return tam[0] + math.cos(g) * ban_kinh, tam[1] + math.sin(g) * ban_kinh


def dia(cx, cz, r):
    n = math.ceil(r)
    return {(round(cx) + x, round(cz) + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r}


def bezier(diem, t):
    ds = list(diem)
    while len(ds) > 1:
        ds = [tuple(a + (b - a) * t for a, b in zip(p, q)) for p, q in zip(ds, ds[1:])]
    return ds[0]


class Hang:
    def __init__(self, vung, r):
        self.k = Khuon(vung, r)
        self.vung = vung
        self.nen = set()

    def vo(self, p):
        chinh, dom, _ = VO[self.vung]
        x, y, z = p
        return dom if self.k.hat(x // 2, y // 3, z // 2, 11) < 0.22 else chinh

    def san(self, o):
        """Lát sàn y = 0 và ghi không khí thật bên trên cho các ô (x, z) chưa lát."""
        for x, z in sorted(set(o) - self.nen):
            self.k.dat((x, 0, z), "san")
            self.k.khoet((x, 1, z), (x, NEN_CAO, z))
            self.nen.add((x, z))

    def cau(self, tam, r):
        cx, cy, cz = tam
        n = math.ceil(r)
        for x in range(round(cx) - n, round(cx) + n + 1):
            for y in range(max(0, round(cy) - n), round(cy) + n + 1):
                for z in range(round(cz) - n, round(cz) + n + 1):
                    if (x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2 <= r * r:
                        self.k.dat((x, y, z), self.vo((x, y, z)))

    def re(self, diem, r0, r1):
        """Một rễ: đường cong Bezier qua các điểm điều khiển (x, y, z), gốc to r0, ngọn r1."""
        dai = sum(math.dist(a, b) for a, b in zip(diem, diem[1:]))
        buoc = max(2, int(dai * 3))
        for i in range(buoc + 1):
            t = i / buoc
            self.cau(bezier(diem, t), r0 + (r1 - r0) * t)

    def than(self, x, z, ban_kinh, cao, day=0.0):
        """Gốc cây đứng, đỉnh gãy lởm chởm; day > 0 thì ruột rỗng."""
        n = math.ceil(ban_kinh) + 1
        for dx in range(-n, n + 1):
            for dz in range(-n, n + 1):
                d = math.hypot(dx, dz)
                g = math.atan2(dz, dx)
                meo = ban_kinh + 0.6 * math.sin(g * 5 + x + z)  # múi vỏ
                if d > meo:
                    continue
                dinh = cao - int(self.k.hat((x + dx) // 2, (z + dz) // 2, 13) * 4)
                for y in range(0, dinh):
                    p = (x + dx, y, z + dz)
                    if y and day and d <= ban_kinh - day:
                        self.k.khi(p)
                    else:
                        self.k.dat(p, "san" if y == 0 else self.vo(p))
                self.nen.add((x + dx, z + dz))

    def phu_dinh(self, ti_le):
        """Rêu, vôi, đồng rỉ đóng trên lưng rễ."""
        chinh, dom, tren = VO[self.vung]
        ten = {"minecraft:" + chinh, "minecraft:" + dom}
        for p, khoi in sorted(self.k.o.items()):
            x, y, z = p
            if y > 1 and khoi[0] in ten and not self.k.co((x, y + 1, z)) and self.k.hat(x // 3, y // 2, z // 3, 17) < ti_le:
                self.k.dat(p, tren)

    def duong(self, diem, nua=1, cao=3, sang=5):
        """Khoét lối đi rộng 2*nua+1, cao `cao` qua các điểm (x, z); giữa lối cứ vài ô có một khối sáng chìm trong sàn."""
        dem = 0
        for (x0, z0), (x1, z1) in zip(diem, diem[1:]):
            n = max(1, int(math.hypot(x1 - x0, z1 - z0) * 2))
            for i in range(n + 1):
                x, z = round(x0 + (x1 - x0) * i / n), round(z0 + (z1 - z0) * i / n)
                for dx in range(-nua, nua + 1):
                    for dz in range(-nua, nua + 1):
                        self.san([(x + dx, z + dz)])
                        self.k.khoet((x + dx, 1, z + dz), (x + dx, cao, z + dz))
                        if not self.k.dac((x + dx, 0, z + dz)):
                            self.k.dat((x + dx, 0, z + dz), "san")
                dem += 1
                if sang and dem % (sang * 2) == 1:
                    self.k.dat((x, 0, z), "sang")

    def treo(self, x, z, tu=4, toi=26):
        """Đèn treo dưới khối đầu tiên gặp được phía trên (x, z); không có gì để treo thì thôi."""
        x, z = round(x), round(z)
        for y in range(tu, toi):
            if self.k.dac((x, y, z)):
                if not self.k.co((x, y - 1, z)):
                    self.k.den((x, y, z), xich=1)
                return

    def cot_den(self, x, z):
        x, z = round(x), round(z)
        self.san([(x, z)])
        self.k.dat((x, 1, z), "rao")
        self.k.den((x, 2, z))

    def ruong(self, x, z, hang, mat):
        x, z = round(x), round(z)
        self.san([(x, z)])
        self.k.khoet((x, 1, z), (x, 2, z))
        self.k.dat((x, 0, z), "nhan")
        self.k.ruong((x, 1, z), hang, mat)

    def be(self, x, z):
        x, z = round(x), round(z)
        self.san([(x, z)])
        self.k.dat((x, 0, z), "nhan")
        self.k.moc("be", (x, 1, z))


# ---------------------------------------------------------------- 1. gốc đổ rỗng, sáu rễ vồng ra từ miệng gốc
def tan_vom(h, ts):
    R, n, cao = ts["ban_kinh"], ts["so_re"], ts["cao"]
    h.san(dia(0, 0, R + 0.3))
    h.than(0, 0, 10.5, 11, day=2.5)
    for i in range(n):
        g = 360 * i / n + 30
        (ax, az), (bx, bz), (cx, cz), (dx, dz) = vong(g, 9), vong(g + 6, 12), vong(g + 14, 21), vong(g + 10, R - 1)
        h.re([(ax, 9, az), (bx, cao + 4, bz), (cx, cao - 2, cz), (dx, 0, dz)], 2.4, 1.5)
        if ts["noi_vom"]:
            h.re([(bx, 10, bz), (0, cao + 3 + (i % 2) * 2, 0)], 1.2, 1.0)
    h.phu_dinh(0.5)
    h.duong([(0, R), (0, 0)])
    h.duong([(0, 0), (-12, -7)])      # lối tắt sau lưng
    h.duong([(0, 0), (13, -4)])
    h.ruong(*vong(270, 6), ts["hang"], "south")
    h.ruong(*vong(150 + 60, 17), 2, "east")
    for g in (0, 60, 120, 180, 240, 300):
        h.treo(*vong(g + 30 + 8, 15))
        if g % 120 == 0:
            h.cot_den(*vong(g + 50, 6.5))
    h.treo(1, 1)
    h.be(0, 0)
    h.k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 2. một rễ sống lưng chạy dọc, sườn rễ cắm hai bên
def suon_dai(h, ts):
    R, n, cao = ts["ban_kinh"], ts["so_re"] // 2, ts["cao"]
    h.san((x, z) for x in range(-R, R + 1) for z in range(-10, 11) if abs(z) <= 10 - max(0, abs(x) - 16) * 0.8)
    h.re([(-R, 0, 0), (-18, cao + 3, 0), (-4, cao - 2, -3), (8, cao + 2, 3), (R - 3, cao, 0), (R - 1, 0, 0)], 2.3, 2.0)
    for i in range(n):
        x = -14 + i * 28 / (n - 1)
        cong = cao - 1 + (2 if i % 2 == 0 else 0)
        for phia in (-1, 1):
            h.re([(x, cao - 1, 0), (x + 1, cong + 3, phia * 8), (x + 3, cao - 4, phia * 12), (x + 2, 0, phia * 9)], 1.6, 1.3)
    h.phu_dinh(0.35)
    h.duong([(-R, 0), (R - 6, 0)])
    h.duong([(-5, 0), (-5, 8)], nua=1)
    h.duong([(6, 0), (6, -8)], nua=1)
    for x, phia in ((-10, -1), (10, 1)):  # vách chắn thấp để núp
        for dx in range(-1, 2):
            h.k.hop((x + dx, 1, phia * 4), (x + dx, 1 if dx else 2, phia * 4), "tuong")
    h.ruong(R - 6, 0, ts["hang"], "west")
    h.ruong(-5, 8, 2, "north")
    h.ruong(6, -8, 1, "south")
    for x in (-15, -8, -1, 6, 13):
        h.treo(x, 0, tu=5)
    for x, z in ((-19, -3), (-19, 3), (-2, 6), (3, -6)):
        h.cot_den(x, z)
    h.be(0, 0)
    h.k.moc("cua", (-R, 1, 0))


# ---------------------------------------------------------------- 3. vành vuốt rễ cong ra rồi ngoặc vào, giữa trống
def vuong_mien(h, ts):
    R, n, cao = ts["ban_kinh"], ts["so_re"], ts["cao"]
    h.san(dia(0, 0, 17.3))
    for i in range(n):
        g = 360 * (i + 0.5) / n + 90
        dinh = cao - (0, 5, 2, 7, 1)[i % 5]
        (ax, az), (bx, bz), (cx, cz), (dx, dz) = vong(g, 13), vong(g + 3, R - 2), vong(g + 10, R), vong(g + 16, 15)
        h.re([(ax, 0, az), (bx, 2, bz), (cx, dinh, cz), (dx, dinh - 1, dz)], 2.6, 0.9)
    for do in range(0, 360, 3):  # gờ rễ thấp nối các gốc vuốt, chừa hai khe
        if abs((do - 90 + 180) % 360 - 180) > 12 and abs((do - 290 + 180) % 360 - 180) > 10:
            x, z = vong(do, 14.5)
            h.cau((x, 1 + math.sin(math.radians(do * n)) * 0.8, z), 1.2)
    h.phu_dinh(0.25)
    h.duong([(0, 17), (0, 0)])
    h.duong([(0, 0), vong(290, 16)])
    for do in range(0, 360, 10):
        x, z = vong(do, 6)
        h.k.dat((round(x), 0, round(z)), "sang" if do % 40 == 0 else "cot")
    for do in (180, 0):  # hai ụ rễ để né đòn bắn thẳng
        x, z = vong(do, 8)
        h.cau((x, 0.5, z), 2.0)
    h.ruong(*vong(235, 11), ts["hang"], "south")
    h.ruong(*vong(35, 11), 3, "west")
    for do in (50, 130, 210, 270, 340):
        h.cot_den(*vong(do, 11.5))
    h.be(0, 0)
    h.k.moc("cua", (0, 1, 17))


# ---------------------------------------------------------------- 4. một rễ khổng lồ cuộn xoắn vào tháp gốc ở giữa
def xoan_oc(h, ts):
    R, cao = ts["ban_kinh"], ts["cao"]
    vong_quay = 1.7
    h.san(dia(0, 0, R + 1.3))

    def diem(t):
        x, z = vong(100 + 360 * vong_quay * t, R - 1 - (R - 6) * t)
        return x, 1 + (cao - 7) * t ** 1.5, z

    truoc = diem(0)
    for i in range(1, 41):
        sau = diem(i / 40)
        h.re([truoc, sau], 2.7 - 1.0 * (i - 1) / 40, 2.7 - 1.0 * i / 40)
        truoc = sau
    for i in range(3, 41, 5):  # rễ chống xuống đất cho đoạn đã nhấc khỏi sàn
        x, y, z = diem(i / 40)
        if y > 3:
            h.re([(x, y, z), (x * 1.08, y * 0.5, z * 1.08), (x * 1.04, 0, z * 1.04)], 1.2, 1.4)
    h.than(0, 0, 3.6, cao)
    for g in (20, 140, 260):
        x, z = vong(g, 7)
        h.re([(0, cao - 5, 0), (x, cao - 2, z), (x * 1.3, cao - 8, z * 1.3)], 1.4, 0.9)
    h.phu_dinh(0.3)
    cac_be = [vong(200, 13), vong(330, 11.5), vong(75, 9)]
    h.duong([(0, R + 1), vong(115, 16), cac_be[0]])
    h.duong([cac_be[0], vong(265, 12), cac_be[1]])
    h.duong([cac_be[1], vong(20, 10.5), cac_be[2]])
    h.duong([cac_be[2], vong(90, 16), (0, R - 2)])  # khe xuyên rễ: đi tắt thẳng ra cửa
    h.duong([cac_be[2], vong(140, 8)], sang=0)
    h.duong([vong(265, 12), vong(281, 16)], sang=0)
    h.ruong(*vong(140, 7), ts["hang"], "south")
    h.ruong(*vong(285, 17), 1, "south")
    for x, z in cac_be:
        h.cot_den(x * 1.2, z * 1.2)
    for t in (0.55, 0.7, 0.85):
        x, _, z = diem(t)
        h.treo(x, z)
    for x, z in cac_be:
        h.be(x, z)
    h.k.moc("cua", (0, 1, R + 1))


# ---------------------------------------------------------------- 5. ba cụm cây chân đước, rễ bắc cầu trên đầu
def ba_cum(h, ts):
    R, n, cao = ts["ban_kinh"], ts["so_re"], ts["cao"]
    tam = [vong(90 + 360 * i / n, R - 9) for i in range(n)]
    for i, (cx, cz) in enumerate(tam):
        h.san(dia(cx, cz, 9.3))
        for c in range(6):
            (ax, az), (bx, bz) = vong(60 * c + 30, 2.5, (cx, cz)), vong(60 * c + 30, 7.5, (cx, cz))
            h.re([(ax, 9, az), (bx, 9, bz), (bx, 0, bz)], 1.5, 1.2)
        for y in range(8, cao - (0, 2, 4)[i % 3] + 1):
            for x, z in dia(cx, cz, 3.8 if y < 11 else 3.0):
                h.k.dat((x, y, z), h.vo((x, y, z)))
    if ts["noi_vom"]:
        for i in range(n):
            (ax, az), (bx, bz) = tam[i], tam[(i + 1) % n]
            h.re([(ax, 11, az), ((ax + bx) / 2, cao + 5, (az + bz) / 2), (bx, 11, bz)], 1.4, 1.4)
    h.phu_dinh(0.45)
    (nx, nz), (bx, bz), (dx, dz) = tam
    h.duong([(nx, R), (nx, nz), (bx, bz), (dx, dz), (nx, nz)])
    for x, z in tam:
        h.treo(x + 2, z + 2)
        h.treo(x - 2, z - 2)
    h.ruong(bx - 3, bz - 3, ts["hang"], "south")
    h.ruong(dx + 3, dz - 3, ts["hang"], "south")
    h.ruong(nx + 4, nz + 2, 1, "west")
    for x, z in tam:
        h.cot_den(x * 0.55, z * 0.55)
        h.be(x, z)
    h.k.moc("cua", (round(nx), 1, R))


# ---------------------------------------------------------------- 6. sân vuông, bốn gốc rỗng, rễ bắt chéo trên đầu
def bat_cheo(h, ts):
    R, cao = ts["ban_kinh"], ts["cao"]
    h.san((x, z) for x in range(-R, R + 1) for z in range(-R, R + 1))
    goc = [(16, 16), (-16, 16), (-16, -16), (16, -16)]
    for i, (x, z) in enumerate(goc):
        h.than(x, z, 4.6, 14 - (i % 2) * 3, day=1.8)
    for i, (x, z) in enumerate(goc):
        # rễ chéo đi vào giữa từ mỗi gốc; nối đỉnh thì hai cặp đối diện gặp nhau trên đầu boss
        if ts["noi_vom"]:
            h.re([(x * 0.8, 9, z * 0.8), (x * 0.45, cao + 1, z * 0.45), (0, cao - (i % 2) * 4, 0)], 2.0, 1.4)
        ax, az = goc[(i + 1) % 4]
        dinh = 4 if (z, az) == (16, 16) else 8 + (i % 2) * 2
        h.re([(x, 7, z), ((x + ax) / 2 * 1.15, dinh + 3, (z + az) / 2 * 1.15), (ax, 7, az)], 1.5, 1.5)
    for x, z in goc:  # chân rễ bò ra bốn góc
        h.re([(x, 6, z), (x * 1.18, 3, z * 1.05), (x * 1.3, 0, z * 1.2)], 1.6, 1.0)
        h.re([(x, 6, z), (x * 1.05, 3, z * 1.18), (x * 1.2, 0, z * 1.3)], 1.6, 1.0)
    h.phu_dinh(0.55)
    h.duong([(0, R), (0, 12)], nua=2, cao=4)
    for x, z in goc:  # cửa gốc quay vào sân: chỗ núp
        h.duong([(x * 0.55, z * 0.55), (x, z)], sang=0)
    for do in range(0, 360, 6):
        x, z = vong(do, 12)
        h.k.dat((round(x), 0, round(z)), "sang" if do % 30 == 0 else "cot")
    h.ruong(-17, -17, ts["hang"], "south")
    h.ruong(17, -17, ts["hang"], "south")
    h.ruong(-17, 17, 2, "east")
    h.ruong(17, 17, 2, "west")
    for x, z in goc:
        h.cot_den(x * 0.62 + (3 if x < 0 else -3), z * 0.62)
    for x, z in ((0, 0), (5, 5), (-5, -5), (5, -5), (-5, 5)):
        h.treo(x, z, tu=8)
    for x, z in ((9, 0), (-9, 0), (0, 9), (0, -9)):
        h.be(x, z)
    h.k.moc("cua", (0, 1, R))


# ---------------------------------------------------------------- 7. một thân cao ở mép bắc, năm rễ dài ngắn toả như quạt
def quat(h, ts):
    R, n, cao = ts["ban_kinh"], ts["so_re"], ts["cao"]
    goc = (0, -16)
    dai = (19, 29, 35, 23, 21)
    h.san(dia(goc[0], goc[1], 8.3))

    def tam_voi(do):  # mép nền quạt: nối đầu rễ này sang đầu rễ kế
        i = min(n - 2, int((do - 20) / (140 / (n - 1))))
        t = (do - 20) / (140 / (n - 1)) - i
        return dai[i] + (dai[i + 1] - dai[i]) * t + 1.5

    for x in range(-R, R + 1):
        for z in range(goc[1], R + 1):
            do = math.degrees(math.atan2(z - goc[1], x))
            d = math.hypot(x, z - goc[1])
            if 16 <= do <= 164 and d <= tam_voi(max(20, min(160, do))) + (h.k.hat(x // 2, z // 2, 23) - 0.5) * 2.5:
                h.san([(x, z)])
    h.than(goc[0], goc[1], 6.5, cao, day=2.2)
    be = []
    for i in range(n):
        g = 20 + 140 * i / (n - 1)
        L = dai[i]
        (ax, az), (bx, bz), (cx, cz), tip = vong(g, 4, goc), vong(g - 5, L * 0.35, goc), vong(g + 5, L * 0.7, goc), vong(g, L, goc)
        h.re([(ax, 12, az), (bx, 8 + L * 0.3, bz), (cx, L * 0.25, cz), (tip[0], 0, tip[1])], 2.4, 1.0)
        be.append(vong(g + 9, L - 1, goc))
    for x in (-9, 9):  # hai rễ nhỏ bò ngược về sau thân
        h.re([(x * 0.4, 8, goc[1]), (x, 5, goc[1] - 4), (x * 1.3, 0, goc[1] - 5)], 1.8, 1.0)
    h.phu_dinh(0.4)
    h.duong([(0, R), (0, -4), goc])
    for x, z in be:
        h.duong([(0, -5), (x, z)])
    h.duong([goc, (0, -22)], sang=0)
    h.ruong(0, -19, ts["hang"], "south")
    h.duong([be[1], (be[1][0] + 2, be[1][1] - 2)], sang=0)
    h.ruong(be[1][0] + 2, be[1][1] - 3, 1, "south")
    h.cot_den(be[1][0] + 2, be[1][1] - 4)  # đèn soi chỗ rương khuất
    h.treo(0, -16)
    for x, z in be:
        h.cot_den(x + (2 if x > 0 else -2), z)
        h.treo(x * 0.5, -5 + (z + 5) * 0.5)
    for x, z in be:
        h.be(x, z)
    h.k.moc("cua", (0, 1, R))


DANG = {f.__name__: f for f in (tan_vom, suon_dai, vuong_mien, xoan_oc, ba_cum, bat_cheo, quat)}


def dung(ts, vung, r):
    h = Hang(vung, r)
    DANG[ts["dang"]](h, ts)
    h.k.don_vun()
    return h.k
