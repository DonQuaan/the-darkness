"""y03 Vườn Treo: những tầng vườn chồng lên nhau. Mỗi tầng là một sàn đỡ trên cột hoặc tường, bên dưới là một phòng thoáng.

Bảy biến thể là bảy sơ đồ khác nhau (tham số so_do), không phải một hình đổi cỡ:
  ruong    dải ruộng bậc thang dài, mỗi bậc lệch sang một bên          thap_lech  tháp bậc vuông, mỗi tầng trôi về một góc
  may      bốn mâm vuông quanh một trụ giữa, cao dần theo vòng          gieng      giếng vườn chìm, ba vành lùi xuống
  song     hai chồng tầng đứng đối nhau, nối bằng cầu treo              xoan       vòng tám ô leo xoắn quanh một cột bia
  chu_u    ba cánh ôm sân, cánh sau cao hơn cánh trước"""
import math

from nen import HUONG, NGANG, NGUOC, Khuon

BIEN_THE = [
    {"so_do": "ruong", "so_tang": 3, "lech": 4, "cao_tang": 5},
    {"so_do": "thap_lech", "so_tang": 4, "lech": 6, "cao_tang": 6},
    {"so_do": "may", "so_tang": 4, "lech": 10, "cao_tang": 5},
    {"so_do": "gieng", "so_tang": 3, "lech": 0, "cao_tang": 4},
    {"so_do": "song", "so_tang": 4, "lech": 5, "cao_tang": 5},
    {"so_do": "xoan", "so_tang": 8, "lech": 11, "cao_tang": 3},
    {"so_do": "chu_u", "so_tang": 3, "lech": 0, "cao_tang": 5},
]

# vùng -> (lá trồng trong bồn, lá thứ hai, kiểu rủ từ mép tầng)
CAY = {
    "bai_trieu": ("mangrove_leaves", "moss_block", "day_leo"),
    "phe_tich": ("azalea_leaves", "flowering_azalea_leaves", "day_leo"),
    "bau_troi": ("cherry_leaves", "flowering_azalea_leaves", "day_leo"),
    "long_dat": ("azalea_leaves", "moss_block", "day_qua"),
    "sa_mac": ("acacia_leaves", "terracotta", "xich"),
    "nghia_dia": ("pale_oak_leaves", "pale_moss_block", "reu_rut"),
    "nui_bang": ("spruce_leaves", "snow_block", "xich"),
}


def o_chu_nhat(x0, x1, z0, z1):
    return {(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)}


def o_vanh(r0, r1):
    """Các ô có khoảng cách tới tâm trong (r0, r1]."""
    n = int(r1) + 1
    return {(x, z) for x in range(-n, n + 1) for z in range(-n, n + 1) if r0 < math.hypot(x, z) <= r1}


def tren_bien(o, p):
    return any((p[0] + HUONG[h][0], p[1] + HUONG[h][2]) not in o for h in NGANG)


class Vuon:
    """Khuôn cộng thêm sổ sàn: nơi nào là sàn tầng nào, chỗ nào phải để trống cho người đi."""

    def __init__(self, vung, r):
        self.k, self.vung = Khuon(vung, r), vung
        self.sans = []           # (tập ô, y)
        self.chua = set()        # (x, y sàn, z) không đặt bồn, lan can
        self.neo = set()         # ô không được làm cũ

    # ---- khối lớn
    def lat(self, o, y=0, gi="san"):
        for x, z in o:
            self.k.dat((x, y, z), gi)

    def cot_do(self, x, z, y, gi="cot"):
        """Cột chống từ ngay dưới sàn y xuống tới khối đỡ đầu tiên, sâu nhất là lớp mặt đất."""
        for yy in range(y - 1, -1, -1):
            if self.k.co((x, yy, z)):
                break
            self.k.dat((x, yy, z), gi)

    def san(self, o, y, kin=(), cach=4, cot=True):
        """Một tầng: sàn ở lớp y, viền cột, cột chống cách quãng; phía trong kin thì xây tường kín cả tầng."""
        self.sans.append((o, y))
        for p in o:
            self.k.dat((p[0], y, p[1]), "cot" if tren_bien(o, p) else "san")
        if not cot:
            return
        for x, z in sorted(o):
            ngoai = [h for h in NGANG if (x + HUONG[h][0], z + HUONG[h][2]) not in o]
            if not ngoai:
                continue
            goc = len(ngoai) > 1
            moc = x % cach == 0 if set(ngoai) & {"north", "south"} else z % cach == 0
            if goc or moc:
                self.cot_do(x, z, y)
            elif set(ngoai) & set(kin):
                self.cot_do(x, z, y, "tuong")

    # ---- đường đi
    def giu_cho(self, x, y, z, r=1):
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                self.chua.add((x + dx, y, z + dz))

    def thang(self, x, y, z, huong, so, rong=1):
        """Cầu thang từ sàn y lên sàn y + so, bậc đầu ở (x, y + 1, z)."""
        dx, _, dz = HUONG[huong]
        self.k.thang((x, y + 1, z), huong, so, rong)
        for i in range(-1, so + 1):
            for v in range(rong):
                px, pz = x + dx * i - dz * v, z + dz * i + dx * v
                self.chua.update((px, yy, pz) for yy in (y, y + so))
                self.neo.update((px, yy, pz) for yy in range(y, y + so + 2))
                if i in (-1, so - 1, so):
                    self.giu_cho(px, y, pz)
                    self.giu_cho(px, y + so, pz)

    def thang_tat(self, x, z, y0, y1, mat):
        """Thang leo tắt ở ô (x, z), lưng tựa một cột dựng ở ô phía sau."""
        bx, _, bz = HUONG[NGUOC[mat]]
        for y in range(y0 + 1, y1 + 1):
            self.k.dat((x + bx, y, z + bz), "cot")
            self.neo.add((x + bx, y, z + bz))
        self.k.thang_leo((x, y0 + 1, z), y1 - y0, mat)
        self.chua.update({(x + bx, y1, z + bz), (x, y1, z), (x, y0, z)})

    def khoang_khi(self):
        """Ghi không khí thật vào mọi phòng và khoảng trời ngay trên công trình, để đất đá, cây cối không chen vào."""
        cot = {}
        for x, y, z in self.k.o:
            a, b = cot.get((x, z), (y, y))
            cot[x, z] = (min(a, y), max(b, y))
        for (x, z), (thap, cao) in cot.items():
            for y in range(thap + 1, max(cao + 3, 4) + 1):
                if (x, y, z) not in self.k.o:
                    self.k.khi((x, y, z))

    # ---- đồ mảnh
    def lam_cu(self, huong, muc, reu):
        for p in self.neo:
            self.k.giu(p, p)
        self.k.lam_cu(huong, muc, reu)

    def trang_tri(self):
        """Bồn lá và tường thấp quanh mép tầng, dây rủ xuống dưới, đèn treo trong phòng."""
        k = self.k
        la, la2, ru = CAY[self.vung]
        chung = {}
        for o, y in self.sans:
            chung.setdefault(y, set()).update(o)
        for o, y in self.sans:
            for x, z in sorted(o):
                if not tren_bien(chung[y], (x, z)):
                    if x % 5 == 2 and z % 5 == 2 and k.dac((x, y, z)) and not k.co((x, y - 1, z)) and not k.co((x, y - 2, z)) and not k.co((x, y - 3, z)) and y > 1:
                        k.den((x, y, z), xich=1)
                    continue
                u = k.hat(x, y, z, 71)
                if k.dac((x, y, z)) and not k.co((x, y + 1, z)) and (x, y, z) not in self.chua:
                    if (x * 3 + z) % 9 == 0:
                        k.dat((x, y + 1, z), "rao")
                        k.den((x, y + 2, z))
                    elif u < 0.38:
                        k.dat((x, y + 1, z), la if k.hat(x // 2, y, z // 2, 72) < 0.7 else la2)
                    elif u < 0.68:
                        k.dat((x, y + 1, z), "rao")
                if y > 2 and k.hat(x, y, z, 73) < 0.4:
                    self.ru(x, y, z, ru, 1 + int(k.hat(x, y, z, 74) * 3))

    def ru(self, x, y, z, kieu, dai):
        """Một sợi rủ ngay dưới ô (x, y, z), mỗi ô phải đang trống và có khối đặc phía trên sợi."""
        k = self.k
        if not k.dac((x, y, z)):
            return
        if kieu == "reu_rut":
            dai = 1
        o = []
        for i in range(1, dai + 1):
            p = (x, y - i, z)
            if y - i < 1 or k.co(p) or (x, y - i, z) in self.neo:
                break
            o.append(p)
        for i, p in enumerate(o):
            if kieu in ("day_leo", "day_qua"):
                qua = "true" if kieu == "day_qua" and k.hat(*p, 75) < 0.5 else "false"
                k.dat(p, f"cave_vines[berries={qua}]" if i == len(o) - 1 else f"cave_vines_plant[berries={qua}]")
            elif kieu == "xich":
                k.dat(p, "iron_chain[axis=y]")
            else:
                k.dat(p, "pale_hanging_moss[tip=true]")

    def cua(self, x, z, y=1):
        self.k.moc("cua", (x, y, z))

    def be(self, x, y, z, ten="be"):
        """Mốc đứng trên sàn lớp y; kê một phiến đá nhấn bên dưới để nhìn ra chỗ bấm."""
        self.k.dat((x, y, z), "nhan")
        self.chua.add((x, y, z))
        self.k.moc(ten, (x, y + 1, z))


# ---------------------------------------------------------------- 1. ruộng bậc thang ven triều
def ruong(v, ts, hang):
    n, lech, ct = ts["so_tang"], ts["lech"], ts["cao_tang"]
    lechs = [(-lech // 2, lech // 2, -lech // 2, lech // 2)[i] for i in range(n)]
    v.lat(o_chu_nhat(-2, 2, 10, 20))
    for i in range(n):
        ox, z1 = lechs[i], 9 - 10 * i
        v.san(o_chu_nhat(ox - 7, ox + 7, z1 - 9, z1), ct * (i + 1), kin=("west",) if i % 2 == 0 else ("east",))
        v.lat(o_chu_nhat(ox - 6, ox + 6, z1 - 8, z1 - 1))
    v.thang(-2, 0, 14, "north", ct, 2)
    for i in range(n - 1):
        z1 = 9 - 10 * i
        x = lechs[i] + (3 if lechs[i + 1] > lechs[i] else -4)
        v.thang(x, ct * (i + 1), z1 - 5, "north", ct, 2)
    v.thang_tat(lechs[0] + 8, 2, 0, ct, "east")
    v.lam_cu("south", 0.35, 0.6)
    top = ct * n
    zt = 9 - 10 * (n - 1) - 9
    # giàn gỗ trên đỉnh: cái mái nhìn từ xa là nhận ra
    xt = lechs[n - 1]
    for x in (xt - 5, xt + 5):
        for z in (zt + 2, zt + 6):
            v.k.cot(x, z, top + 1, top + 4)
    for x in range(xt - 6, xt + 7):
        v.k.dat((x, top + 5, zt + 2), "mai")
        v.k.dat((x, top + 5, zt + 6), "mai")
    for x in range(xt - 5, xt + 6, 2):
        for z in range(zt + 3, zt + 6):
            v.k.dat((x, top + 5, z), "oak_leaves" if x % 4 else "spruce_slab[type=bottom]")
    v.trang_tri()
    v.be(lechs[0] - 4, ct, 3)
    v.be(lechs[1] + 3, ct * 2, -6)
    v.k.ruong((xt - 3, top + 1, zt + 1), hang, "south")
    v.k.ruong((lechs[0] - 5, 1, 2), max(1, hang - 1), "east")
    v.cua(0, 19)


# ---------------------------------------------------------------- 2. tháp bậc trôi về đông bắc
def thap_lech(v, ts, hang):
    n, lech, ct = ts["so_tang"], ts["lech"], ts["cao_tang"]
    v.lat(o_chu_nhat(-19, 17, -18, 18))
    v.lat(o_chu_nhat(-13, -7, 18, 26))
    tang = []
    for i in range(n):  # mỗi tầng trôi hẳn sang đông bắc, nửa trên không, đứng nhờ hàng cột cao
        h = 11 - 2 * i
        cx, cz = -8 + lech * i, 6 - lech * i
        v.san(o_chu_nhat(cx - h, cx + h, cz - h, cz + h), ct * (i + 1), kin=("north", "east") if i == 0 else (), cach=4)
        tang.append((cx, cz, h))
    for i, (cx, cz, h) in enumerate(tang):
        y = ct * i
        v.thang(cx - 2, y, cz + h + ct, "north", ct, 2)
    # tường ruột mỗi tầng chia phòng và che chỗ núp
    for i, (cx, cz, h) in enumerate(tang[:-1]):
        for x in range(cx - h + 2, cx - 3):
            for y in range(ct * i + 1, ct * (i + 1)):
                v.k.dat((x, y, cz - 1), "tuong")
    v.thang_tat(-18, 1, 0, ct, "west")
    v.lam_cu(("west", "south"), 0.5, 0.65)
    cx, cz, h = tang[-1]
    top = ct * n
    for x, z in ((cx - 3, cz - 3), (cx + 3, cz - 3)):
        v.k.cot(x, z, top + 1, top + 5, "cot")
        v.k.den((x, top + 6, z))
    v.k.cot(cx - 3, cz + 3, top + 1, top + 2, "cot")
    v.trang_tri()
    v.be(tang[0][0] - 8, ct, tang[0][1] + 7)
    v.be(tang[1][0] - 6, ct * 2, tang[1][1] + 4)
    v.k.ruong((cx, top + 1, cz - 2), hang, "south")
    v.k.ruong((-16, 1, -2), max(1, hang - 1), "east")
    v.cua(-10, 26)


# ---------------------------------------------------------------- 3. bốn mâm vườn quanh trụ mây
def may(v, ts, hang):
    n, d, ct = ts["so_tang"], ts["lech"], ts["cao_tang"]
    tam = [(d, d), (-d, d), (-d, -d), (d, -d)][:n]
    v.lat(o_vanh(-1, 4.5))
    v.lat(o_chu_nhat(d - 2, d + 2, d + 6, d + 14))
    for i, (cx, cz) in enumerate(tam):
        y = ct * (i + 1)
        o = o_chu_nhat(cx - 5, cx + 5, cz - 5, cz + 5) - {(cx + a, cz + b) for a in (-5, 5) for b in (-5, 5)}
        v.san(o, y, cot=False)
        v.cot_do(cx, cz, y)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for s in range(1, 5):
                p = (cx + dx * s, y - 1, cz + dz * s)
                v.k.dat(p, "tuong" if s < 3 else v.k.chon("phien", p) + "[type=top]")
            v.k.dat((cx + dx, y - 2, cz + dz), "tuong")
    # thang sau cùng: mâm trước sang mâm sau qua một nhịp cầu
    v.thang(d - 1, 0, d + 10, "north", ct, 2)
    for i in range(n - 1):
        y = ct * (i + 1)
        (ax, az), (bx, bz) = tam[i], tam[i + 1]
        huong = "west" if bx < ax else "east" if bx > ax else "north" if bz < az else "south"
        ux, _, uz = HUONG[huong]
        for s in range(6, 10):
            for v_ in (0, 1):
                p = (ax + ux * s - uz * v_, y, az + uz * s + ux * v_)
                v.k.dat(p, "san")
                v.neo.add(p)
                v.chua.add(p)
            v.k.dat((ax + ux * s + uz * 1, y, az + uz * s - ux * 1), "cot")
            v.k.dat((ax + ux * s - uz * 2, y, az + uz * s + ux * 2), "cot")
        v.thang(ax + ux * 10, y, az + uz * 10, huong, ct, 2)
    cao = ct * n + 9
    v.k.tru((0, 1, 0), 2.6, cao, "tuong")
    for y in range(4, cao - 2, 5):
        for huong in NGANG:
            q = (HUONG[huong][0] * 2, y, HUONG[huong][2] * 2)
            v.k.dat(q, "sang")
    v.lam_cu("east", 0.25, 0.2)
    v.k.dia((0, cao + 1, 0), 6.5, "mai")
    v.k.dia((0, cao + 2, 0), 4.5, "mai")
    v.k.mai_non((0, cao + 3, 0), 3.5, 5)
    for i, (dx, dz) in enumerate(((6, 0), (-6, 0), (0, 6), (0, -6), (4, 4), (-4, -4), (4, -4), (-4, 4))):
        v.ru(dx, cao + 1, dz, "xich", 3 + i % 3)
    for dx, dz in ((3, 5), (-3, -5), (5, -3), (-5, 3)):
        v.k.den((dx, cao + 1, dz), xich=4)
    v.trang_tri()
    v.be(tam[0][0] + 2, ct, tam[0][1] - 2)
    v.be(tam[2][0] - 2, ct * 3, tam[2][1] - 2)
    v.k.ruong((tam[-1][0] + 3, ct * n + 1, tam[-1][1] - 3), hang, "west")
    v.k.ruong((tam[1][0] - 3, ct * 2 + 1, tam[1][1] + 3), max(1, hang - 1), "east")
    v.cua(d, d + 13)


# ---------------------------------------------------------------- 4. giếng vườn chìm
def gieng(v, ts, hang):
    n, ct = ts["so_tang"], ts["cao_tang"]
    sau = ct * (n - 1)
    v.sans.append((o_vanh(14.5, 20.5), 0))
    for x, z in o_vanh(14.5, 20.5):
        v.k.dat((x, 0, z), "cot" if math.hypot(x, z) <= 15.6 else "san")
    for x, z in o_vanh(9.5, 19.5):
        v.k.dat((x, -ct, z), "cot" if math.hypot(x, z) <= 10.6 else "san")
    v.sans.append((o_vanh(9.5, 14.5), -ct))
    v.lat(o_vanh(-1, 14.5), -sau)
    # tường chắn đất quanh hai tầng hầm
    for y in range(-ct + 1, 0):
        for x, z in o_vanh(18.5, 20.5):
            v.k.dat((x, y, z), "tuong")
    for y in range(-sau + 1, -ct):
        for x, z in o_vanh(13.5, 15.5):
            v.k.dat((x, y, z), "tuong")
    for x, z in o_vanh(9.5, 10.6):
        if abs(math.degrees(math.atan2(z, x)) % 45 - 22) < 7:
            v.cot_do(x, z, -ct)
    for x, z in o_vanh(14.5, 15.6):
        if abs(math.degrees(math.atan2(z, x)) % 30 - 15) < 5:
            for y in range(-ct + 1, 0):
                v.k.dat((x, y, z), "cot")
    v.thang(-1, -sau, 6, "south", ct, 3)
    v.thang(-1, -ct, -11, "north", ct, 3)
    v.thang_tat(14, 0, -ct, 0, "west")
    v.lam_cu("north", 0.3, 0.45)
    # vương miện trên miệng giếng: cột và vành giàn
    for i in range(8):
        a = math.radians(22.5 + 45 * i)
        x, z = round(17.5 * math.cos(a)), round(17.5 * math.sin(a))
        v.k.cot(x, z, 1, 7)
        v.k.den((x, 8, z)) if i % 2 else v.k.dat((x, 8, z), "nhan")
    for x, z in o_vanh(16.6, 18.4):
        v.k.dat((x, 7, z), "mai")
    for x, z in sorted(o_vanh(16.6, 18.4)):
        if v.k.hat(x, z, 82) < 0.35:
            v.ru(x, 7, z, "day_qua", 1 + int(v.k.hat(x, z, 83) * 3))
    v.trang_tri()
    # giữa đáy: gốc cây phát sáng
    v.k.dia((0, -sau, 0), 3.5, "moss_block")
    for y in range(-sau + 1, -sau + 6):
        v.k.dat((0, y, 0), "oak_log[axis=y]")
    for dy, r in ((4, 2.5), (5, 3.2), (6, 2.2)):
        for x, z in o_vanh(0.5, r):
            v.k.dat((x, -sau + dy, z), "flowering_azalea_leaves" if v.k.hat(x, dy, z, 84) < 0.3 else "azalea_leaves")
    v.k.dat((0, -sau + 6, 0), "sang")
    v.be(-7, -sau, 0)
    v.be(7, -sau, 0)
    v.k.ruong((0, -sau + 1, -13), hang, "south")
    v.k.ruong((-17, -ct + 1, 0), max(1, hang - 1), "east")
    v.cua(0, 19)


# ---------------------------------------------------------------- 5. hai chồng tầng nối cầu
def song(v, ts, hang):
    n, lech, ct = ts["so_tang"], ts["lech"], ts["cao_tang"]
    v.lat(o_chu_nhat(-22, 22, -2, 2))
    chong = []
    for ben, (cx, cz, so) in enumerate(((-14, lech, n - 1), (14, -lech, n))):
        v.lat(o_chu_nhat(cx - 8, cx + 8, cz - 8, cz + 9))
        ds = []
        for i in range(so):
            h = 7 - i
            v.san(o_chu_nhat(cx - h, cx + h, cz - h, cz + h), ct * (i + 1), kin=("north",), cach=5)
            ds.append(h)
        for i, h in enumerate(ds):
            # nhịp chẵn nằm nửa tây, nhịp lẻ nửa đông, nên bậc trên không chặn chỗ bước ra của bậc dưới
            x = cx - 5 if i % 2 == 0 else cx + 5
            v.thang(x, ct * i, cz + h + 1, "east" if i % 2 == 0 else "west", ct)
            v.giu_cho(x - 1 if i % 2 == 0 else x + 1, ct * i, cz + h, 2)  # chỗ bước lên thang không dựng lan can
        chong.append((cx, cz, ds))
    # cầu treo ở tầng hai, gấp khúc theo độ lệch của hai chồng
    y = ct * 2
    (ax, az, _), (bx, bz, _) = chong
    duong = [(x, az - 1) for x in range(ax + 7, 1)] + [(0, z) for z in range(bz - 1, az)] + [(x, bz - 1) for x in range(0, bx - 5)]
    o = {(x + a, z + b) for x, z in duong for a in (0, 1) for b in (-1, 0, 1)}
    for x, z in o:
        v.k.dat((x, y, z), "cot" if tren_bien(o, (x, z)) else "san")
        v.k.khoet((x, y + 1, z), (x, y + 3, z))
        v.neo.add((x, y, z))
    v.sans.append((o, y))
    v.thang_tat(-6, lech + 1, 0, ct, "east")
    v.lam_cu("south", 0.45, 0.1)
    for cx, cz, ds in chong:
        top = ct * len(ds)
        v.k.cot(cx, cz - 2, top + 1, top + 4, "cot")
        v.k.dia((cx, top + 5, cz - 2), 3.5, "mai")
        v.k.dia((cx, top + 6, cz - 2), 2.2, "mai")
        v.k.dat((cx, top + 7, cz - 2), "cot")
    v.trang_tri()
    for x in (-1, 0, 1):
        v.cot_do(x, 0, y)
    v.be(chong[0][0] + 2, ct, chong[0][1] - 2)
    v.be(chong[1][0] - 2, ct, chong[1][1] - 2)
    v.k.ruong((chong[1][0] + 2, ct * n + 1, chong[1][1] - 2), hang, "south")
    v.k.ruong((chong[0][0] - 2, ct * (n - 1) + 1, chong[0][1] - 2), max(1, hang - 1), "south")
    v.cua(-14, lech + 9)


# ---------------------------------------------------------------- 6. vòng xoắn quanh cột bia
def xoan(v, ts, hang):
    n, canh, ct = ts["so_tang"], ts["lech"], ts["cao_tang"]
    nua = canh // 2
    vong = [(0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1), (1, 0), (1, 1)][:n]
    v.lat(o_chu_nhat(-16, 16, -16, 16))
    v.lat(o_chu_nhat(-2, 2, 17, 21))
    for i, (a, b) in enumerate(vong):
        cx, cz = a * canh, b * canh
        kin = [h for h, dk in (("north", b == 1), ("south", b == -1), ("east", a == -1), ("west", a == 1)) if dk]
        v.san(o_chu_nhat(cx - nua, cx + nua, cz - nua, cz + nua), ct * (i + 1), kin=kin, cach=5)
    # cửa vòm thấp xuyên các tường ngăn ở tầng đất, để đi vòng được dưới vườn
    for a in (-canh, 0, canh):
        for d in range(nua - 1, nua + 3):
            for s in (-1, 1):
                v.k.khoet((s * d, 1, a - 1), (s * d, 2, a + 1))
                v.k.khoet((a - 1, 1, s * d), (a + 1, 2, s * d))
    v.thang(2, 0, 19, "north", ct, 2)
    for i in range(n - 1):
        (a, b), (c, d) = vong[i], vong[i + 1]
        huong = "west" if c < a else "east" if c > a else "north" if d < b else "south"
        ux, _, uz = HUONG[huong]
        cx, cz = a * canh, b * canh
        x = cx + ux * (nua - ct + 1)
        z = cz + uz * (nua - ct + 1)
        v.thang(x, ct * (i + 1), z, huong, ct, 2)
        v.giu_cho(cx + ux * (nua + 1), ct * (i + 2), cz + uz * (nua + 1), 2)
    v.lam_cu(("west", "north"), 0.45, 0.35)
    cao = ct * n + 8
    v.k.tru((0, 1, 0), 2.6, cao - 3, "tuong")
    for y in range(cao - 2, cao + 3):
        v.k.dia((0, y, 0), 1.5, "nhan" if y == cao + 2 else "cot")
    v.k.den((0, cao + 3, 0))
    for y in range(5, cao - 4, 6):
        for h in NGANG:
            v.k.dat((HUONG[h][0] * 2, y, HUONG[h][2] * 2), "sang")
    v.trang_tri()
    # bia kể chuyện, lên dần theo đường xoắn
    for i, (dx, dz) in ((1, (-2, 2)), (3, (-2, -2)), (5, (2, -2)), (7, (2, 2))):
        a, b = vong[i]
        v.be(a * canh + dx, ct * (i + 1), b * canh + dz, "bia")
    a, b = vong[-1]
    v.k.ruong((a * canh + 3, ct * n + 1, b * canh - 3), hang, "west")
    v.k.ruong((-canh - 2, 1, -canh - 2), max(1, hang - 1), "south")
    v.cua(2, 21)


# ---------------------------------------------------------------- 7. ba cánh ôm sân trên núi
def chu_u(v, ts, hang):
    ct = ts["cao_tang"]
    v.lat(o_chu_nhat(-19, 19, -19, 24))
    v.san(o_chu_nhat(-19, -9, -6, 15), ct, kin=("west",))
    v.san(o_chu_nhat(-19, 19, -19, -7), ct * 2, kin=("north",))
    v.san(o_chu_nhat(9, 19, -6, 15), ct * 2, kin=("east",))
    v.san(o_chu_nhat(11, 19, -6, 9), ct * 3, kin=("east",))
    v.san(o_chu_nhat(-8, 8, -19, -13), ct * 3, kin=("north",))
    v.thang(-13, 0, 20, "north", ct, 2)
    v.thang(-13, ct, -2, "north", ct, 2)
    v.thang(13, ct * 2, 14, "north", ct, 2)
    v.thang(-13, ct * 2, -17, "east", ct, 2)
    v.thang_tat(-8, 6, 0, ct, "east")
    v.lam_cu("north", 0.3, 0.15)
    for x in (-6, 0, 6):
        v.k.cot(x, -18, ct * 3 + 1, ct * 3 + 6)
        v.k.cot(x, -15, ct * 3 + 1, ct * 3 + 6)
    v.k.mai_doc((-8, 0, -19), (8, 0, -14), ct * 3 + 6, "x", bac="spruce_stairs")
    v.trang_tri()
    # tuyết đọng loang lổ trên sân, né mốc và lối lên thang
    for x in range(-19, 20):
        for z in range(-19, 25):
            if v.k.dac((x, 0, z)) and not v.k.co((x, 1, z)) and (x, 0, z) not in v.chua and v.k.hat(x // 3, z // 3, 91) < 0.3 and v.k.hat(x, z, 92) < 0.7:
                v.k.dat((x, 1, z), f"snow[layers={1 + int(v.k.hat(x, z, 93) * 2)}]")
    # suối đá giữa sân, hai bờ là chỗ nấp
    for z in range(-4, 12):
        if z % 6 != 0:
            v.k.dat((-4, 1, z), "rao")
            v.k.dat((4, 1, z), "rao")
    v.be(0, 0, 2)
    v.be(-16, ct, 9)
    v.be(0, ct * 2, -10)
    v.be(15, ct * 3, 5)
    v.be(14, 0, 3)
    v.k.ruong((3, ct * 3 + 1, -18), hang, "south")
    v.k.ruong((17, ct * 2 + 1, 13), max(1, hang - 1), "west")
    v.cua(0, 24)


SO_DO = {"ruong": ruong, "thap_lech": thap_lech, "may": may, "gieng": gieng, "song": song, "xoan": xoan, "chu_u": chu_u}
HANG = {"ruong": 2, "thap_lech": 2, "may": 3, "gieng": 3, "song": 2, "xoan": 2, "chu_u": 4}


def dung(ts, vung, r):
    v = Vuon(vung, r)
    SO_DO[ts["so_do"]](v, ts, HANG[ts["so_do"]])
    v.khoang_khi()
    return v.k
