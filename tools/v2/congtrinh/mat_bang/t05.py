"""t05 Chuồng Thú Dữ: những ô chuồng quây vòng quanh một lòng sân, bảy sơ đồ khác nhau.

so_do chọn sơ đồ (đây là thứ đổi dáng):
  ngu     năm bể tròn lợp lồng vòm quanh một cột đèn cao        (t05_1)
  mong    dãy chuồng hình móng ngựa hở về nam, chòi canh giữa sân (t05_2)
  vuong   khối vuông mái bằng, bốn tháp góc, cần trục giữa sân   (t05_3)
  sao     bốn dãy lồng toả ra từ một tháp giữa                   (t05_4)
  dau     trường thuần thú tròn, vách quạt cao, hai tháp cổng    (t05_5)
  xoan    hành lang xoắn ốc, tường cao dần vào tâm               (t05_6)
  doi     hai vòng chuồng đổ nát dính nhau                       (t05_7)
so_o là số ô chuồng, mai là "kin" (mái kín), "vom" (lồng vòm) hay "ho" (hở trời).

Mỗi sơ đồ chỉ tô một bản đồ ô (tường, song, lòng chuồng) rồi dùng chung phần dựng ở ve_o()."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, huong_gan

BIEN_THE = [
    {"so_do": "ngu", "so_o": 5, "mai": "vom", "ban_kinh": 15, "cao_tuong": 4, "hang": 2},
    {"so_do": "mong", "so_o": 6, "mai": "ho", "ban_kinh": 21, "cao_tuong": 7, "hang": 3},
    {"so_do": "vuong", "so_o": 8, "mai": "kin", "ban_kinh": 19, "cao_tuong": 5, "hang": 2},
    {"so_do": "sao", "so_o": 16, "mai": "kin", "ban_kinh": 23, "cao_tuong": 5, "hang": 3},
    {"so_do": "dau", "so_o": 12, "mai": "ho", "ban_kinh": 22, "cao_tuong": 4, "hang": 3},
    {"so_do": "xoan", "so_o": 7, "mai": "ho", "ban_kinh": 22, "cao_tuong": 10, "hang": 4},
    {"so_do": "doi", "so_o": 10, "mai": "ho", "ban_kinh": 11, "cao_tuong": 5, "hang": 2},
]
CAP = {"trong": 0, "song": 1, "tuong": 2}  # ô trùng nhau thì giữ loại chắc hơn


class Ban:
    """Bản đồ mặt bằng: nền những ô nào, ô nào là tường, song, lòng chuồng."""

    def __init__(self):
        self.nen, self.o = set(), {}
        self.cua_o = set()  # ô cửa chuồng: bỏ trống ba khối dưới

    def lot(self, x, z):
        self.nen.add((x, z))

    def dia(self, cx, cz, r):
        for x in range(math.floor(cx - r), math.ceil(cx + r) + 1):
            for z in range(math.floor(cz - r), math.ceil(cz + r) + 1):
                if math.hypot(x - cx, z - cz) <= r:
                    self.lot(x, z)

    def dat(self, p, loai, cao, chuong):
        self.lot(*p)
        cu = self.o.get(p)
        if cu is None or CAP[loai] > CAP[cu[0]]:
            self.o[p] = (loai, cao, chuong)


def quat(b, tam, r1, r2, goc0, goc1, n, cao, so_dau=0):
    """Dãy n ô chuồng hình quạt quanh tam, từ góc goc0 tới goc1 (độ, 90 là nam). Song ở mặt trong, tường ở lưng và hai bên.
    Trả về [(số ô, góc giữa)]."""
    cx, cz = tam
    buoc = (goc1 - goc0) / n
    ra = [(so_dau + i, goc0 + buoc * (i + 0.5)) for i in range(n)]
    for x in range(math.floor(cx - r2), math.ceil(cx + r2) + 1):
        for z in range(math.floor(cz - r2), math.ceil(cz + r2) + 1):
            d = math.hypot(x - cx, z - cz)
            if not r1 - 0.5 <= d <= r2 + 0.3:
                continue
            g = (math.degrees(math.atan2(z - cz, x - cx)) - goc0) % 360
            if g > goc1 - goc0:
                if goc1 - goc0 >= 360 or min(g - (goc1 - goc0), 360 - g) * math.radians(1) * d > 0.6:
                    continue
                g = 0.0 if 360 - g < g - (goc1 - goc0) else goc1 - goc0 - 0.01
            i = min(n - 1, int(g / buoc))
            mep = min(g - i * buoc, (i + 1) * buoc - g) * math.radians(1) * d
            giua = abs(g - (i + 0.5) * buoc) * math.radians(1) * d
            if d > r2 - 1.0 or mep < 0.72:
                b.dat((x, z), "tuong", cao, so_dau + i)
            elif d < r1 + 0.7:
                b.dat((x, z), "song", cao, so_dau + i)
                if giua < 1.6:
                    b.cua_o.add((x, z))
            else:
                b.dat((x, z), "trong", cao, so_dau + i)
    return ra


def hop_chuong(b, x0, x1, z0, z1, truoc, cao, so):
    """Ô chuồng chữ nhật, mặt song quay về hướng truoc, cửa rộng 3 ở giữa mặt ấy."""
    mx, mz = (x0 + x1) // 2, (z0 + z1) // 2
    canh = {"north": lambda x, z: z == z0, "south": lambda x, z: z == z1, "west": lambda x, z: x == x0, "east": lambda x, z: x == x1}[truoc]
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x in (x0, x1) or z in (z0, z1):
                goc = x in (x0, x1) and z in (z0, z1)
                if canh(x, z) and not goc:
                    b.dat((x, z), "song", cao, so)
                    if (abs(x - mx) <= 1 and truoc in ("north", "south")) or (abs(z - mz) <= 1 and truoc in ("east", "west")):
                        b.cua_o.add((x, z))
                else:
                    b.dat((x, z), "tuong", cao, so)
            else:
                b.dat((x, z), "trong", cao, so)


def ve_o(k, b, cao_khi, kin):
    """Đổ nền, khoét khí, dựng tường và song theo bản đồ; kin thì lợp mái phẳng trên từng ô."""
    for x, z in sorted(b.nen):
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, cao_khi, z))
    for (x, z), (loai, cao, _) in sorted(b.o.items()):
        if loai == "tuong":
            for y in range(1, cao + 1):
                k.dat((x, y, z), "tuong")
        elif loai == "song":
            for y in range(1, cao + 1):
                if y > 3 or (x, z) not in b.cua_o:
                    k.dat((x, y, z), "song")
            k.dat((x, cao + 1, z), "cot")
            k.giu((x, 1, z), (x, cao + 1, z))
        if kin:
            k.dat((x, cao + 1, z), "mai")


def lot_o(k, b, kin):
    """Đồ trong lòng chuồng: rơm, xương, máng nước sát vách, đèn."""
    theo = {}
    for p, (loai, cao, so) in b.o.items():
        if loai == "trong":
            theo.setdefault(so, []).append((p, cao))
    for so, ds in sorted(theo.items()):
        ds.sort()
        cx = sum(p[0] for p, _ in ds) / len(ds)
        cz = sum(p[1] for p, _ in ds) / len(ds)
        sat = [p for p, _ in ds if any(b.o.get((p[0] + HUONG[h][0], p[1] + HUONG[h][2]), ("",))[0] == "tuong" for h in NGANG)]
        sat.sort(key=lambda p: k.hat(p[0], p[1], 3))
        for i, (x, z) in enumerate(sat[:5]):
            if not k.o.get((x, 1, z)) == ("minecraft:air", {}):
                continue
            k.dat((x, 1, z), ("hay_block", "cauldron", "bone_block[axis=x]", "hay_block", "trang_tri")[i])
        giua = min(ds, key=lambda t: (t[0][0] - cx) ** 2 + (t[0][1] - cz) ** 2)
        (x, z), cao = giua
        if kin:
            k.den((x, cao + 1, z), xich=1)
        else:
            k.dat((x, 0, z), "sang")


def den_dinh(k, b, buoc):
    """Đèn đứng trên đầu tường, cách quãng: từ xa đọc ra vòng chuồng."""
    ds = sorted((p for p, v in b.o.items() if v[0] == "tuong"), key=lambda p: (math.atan2(p[1], p[0]), p))
    for i, (x, z) in enumerate(ds):
        if i % buoc:
            continue
        cao = b.o[x, z][1]
        if k.dac((x, cao, z)) and not k.co((x, cao + 1, z)):
            k.den((x, cao + 1, z))


def be_moc(k, x, z):
    """Bệ lát dấu trên nền (không kê cao), mốc ở ô trống ngay trên."""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            k.dat((x + dx, 0, z + dz), "nhan")
    k.moc("be", (x, 1, z))


def vach_nup(k, x, z, doc):
    for v in (-1, 0, 1):
        x1, z1 = (x, z + v) if doc else (x + v, z)
        k.hop((x1, 1, z1), (x1, 2 if v < 1 else 1, z1), "tuong")


def thung(k, x0, z0, x1, z1):
    """Đường lát dẫn mắt."""
    n = max(abs(x1 - x0), abs(z1 - z0))
    for i in range(n + 1):
        k.dat((round(x0 + (x1 - x0) * i / n), 0, round(z0 + (z1 - z0) * i / n)), "cot")


def vo_lung(k, b, p, rong, cao=3):
    """Phá một mảng tường lưng làm lối tắt."""
    cx, cz = p
    for x in range(cx - rong, cx + rong + 1):
        for z in range(cz - rong, cz + rong + 1):
            if b.o.get((x, z), ("",))[0] in ("tuong", "song"):
                for y in range(1, cao + 1):
                    k.khi((x, y, z))
                k.dat((x, 0, z), "cot")
                if k.hat(x, z, 77) < 0.3:
                    k.dat((x, 1, z), k.chon("phien", (x, 1, z)) + "[type=bottom]")


# ---------------------------------------------------------------- các sơ đồ
def ngu(k, ts):
    b, R, cao = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    b.dia(0, 0, R + 1)
    tam = []
    for i in range(ts["so_o"]):
        g = math.radians(270 + 360 * i / ts["so_o"])
        cx, cz = round(R * math.cos(g)), round(R * math.sin(g))
        tam.append((cx, cz))
        b.dia(cx, cz, 7.3)
        for x in range(cx - 7, cx + 8):
            for z in range(cz - 7, cz + 8):
                d = math.hypot(x - cx, z - cz)
                if d > 6.5:
                    continue
                # cửa quay vào cột đèn giữa sân
                huong = ((x - cx) * -cx + (z - cz) * -cz) / (math.hypot(cx, cz) or 1)
                ngang = abs((x - cx) * -cz - (z - cz) * -cx) / (math.hypot(cx, cz) or 1)
                if d > 5.2:
                    truoc = huong > 1.5
                    b.dat((x, z), "song" if truoc else "tuong", cao, i)
                    if truoc and ngang < 1.8:
                        b.cua_o.add((x, z))
                else:
                    b.dat((x, z), "trong", cao, i)
    ve_o(k, b, 9, False)
    for cx, cz in tam:  # lồng vòm: sườn đá toả từ đỉnh, giữa các sườn là song
        for x in range(cx - 7, cx + 8):
            for z in range(cz - 7, cz + 8):
                d = math.hypot(x - cx, z - cz)
                if d > 6.5:
                    continue
                y = cao + 1 + round(5 * math.sqrt(max(0.0, 1 - (d / 6.6) ** 2)))
                suon = d < 2 or abs(x - cx) == 0 or abs(z - cz) == 0 or abs(abs(x - cx) - abs(z - cz)) == 0 or d > 5.2
                duoi = y if d >= 5.2 else y - 1
                for yy in range(cao + 1 if d > 5.2 else duoi, y + 1):
                    k.dat((x, yy, z), "mai" if suon else "song")
                    k.giu((x, yy, z), (x, yy, z))
        k.den((cx, cao + 6, cz), xich=2)
    lot_o(k, b, False)
    # cột đèn giữa sân: bốn chân, thân đặc vút cao
    for dx, dz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        k.cot(dx, dz, 1, 6, "cot")
    k.hop((-3, 7, -3), (3, 7, 3), "tuong")
    k.tru((0, 8, 0), 2.2, 10, "tuong")
    k.tru((0, 1, 0), 1.2, 7, "cot")
    k.dia((0, 18, 0), 3.5, "nhan")
    for dx, dz in ((-2, 0), (2, 0), (0, -2), (0, 2)):
        k.cot(dx, dz, 19, 21, "song")
    k.hop((-1, 19, -1), (1, 21, 1), "sang")
    k.mai_non((0, 22, 0), 3.4, 5)
    for x, z in ((-4, 6), (5, 5), (-7, -2)):
        vach_nup(k, x, z, abs(x) > abs(z))
    for x, z in ((0, 9), (-8, 3), (8, 3)):
        be_moc(k, x, z)
    thung(k, 0, R, 0, 4)
    vo_lung(k, b, (tam[0][0], tam[0][1] - 6), 1)  # bể bắc: vách sau bị phá, lối tắt
    k.ruong((tam[0][0] - 3, 1, tam[0][1] - 2), ts["hang"], "south")
    k.ruong((tam[2][0] + 2, 1, tam[2][1] + 3), ts["hang"] - 1, "west")
    k.moc("cua", (0, 1, R + 1))


def mong(k, ts):
    b, R, cao = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    r1 = R - 8
    goc0, goc1 = 135, 405
    b.dia(0, 0, R + 0.5)
    o = quat(b, (0, 0), r1, R - 1, goc0, goc1, ts["so_o"], cao)
    ve_o(k, b, cao + 3, False)
    # tường lưng cao vổng ở ô cuối phía bắc, thấp dần về hai đầu móng
    for (x, z), (loai, _, _) in b.o.items():
        if loai == "tuong" and math.hypot(x, z) > R - 2.0:
            lech = abs((math.degrees(math.atan2(z, x)) - 270 + 180) % 360 - 180)
            them = max(0, round(5 * (1 - lech / 130)))
            for y in range(cao + 1, cao + 1 + them):
                k.dat((x, y, z), "tuong")
            if round(math.degrees(math.atan2(z, x))) % 9 < 3:
                k.dat((x, cao + 1 + them, z), "cot")
    k.lam_cu("north", 0.25, 0.6)
    lot_o(k, b, False)
    den_dinh(k, b, 11)
    # chòi canh: bốn cọc đước, sàn ở lớp 10, mái nhọn; thang ở cọc giữa phía nam
    for dx, dz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        k.cot(dx, dz, 1, 14, "cot")
    k.hop((-3, 9, -3), (3, 9, 3), "mai")
    k.khoet((-3, 10, -3), (3, 13, 3))
    for dx, dz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        k.cot(dx, dz, 10, 14, "cot")
    for x in range(-3, 4):
        for z in range(-3, 4):
            if max(abs(x), abs(z)) == 3 and not (abs(x) == 3 and abs(z) == 3):
                k.dat((x, 10, z), "rao")
    k.cot(0, 0, 1, 10, "cot")
    k.thang_leo((0, 1, 1), 10, "south")
    k.khi((0, 11, 1))
    k.mai_non((0, 15, 0), 5.0, 6)
    k.hop((-3, 14, -3), (3, 14, 3), "mai")
    k.den((-2, 14, -2), xich=2)
    k.den((2, 14, 2), xich=2)
    k.ruong((0, 10, -2), ts["hang"], "south")
    for i, g in ((0, o[1][1]), (1, o[4][1])):
        x, z = round((R - 3.5) * math.cos(math.radians(g))), round((R - 3.5) * math.sin(math.radians(g)))
        k.ruong((x, 1, z), ts["hang"] - 1 - i, huong_gan(-x, -z))
    g = math.radians(o[3][1])
    vo_lung(k, b, (round((R - 1.5) * math.cos(g)), round((R - 1.5) * math.sin(g))), 1)
    for x, z in ((-8, 6), (8, 6), (-6, -5), (7, -4)):
        vach_nup(k, x, z, abs(x) > abs(z))
    for x, z in ((0, 8), (-8, -1), (8, -1)):
        be_moc(k, x, z)
    thung(k, 0, R, 0, 3)
    k.moc("cua", (0, 1, R - 1))


def vuong(k, ts):
    b, R, cao = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            b.lot(x, z)
    so = 0
    doc = R - 6
    for a, z in ((-R + 3, -3), (3, R - 3)):  # hai ô mỗi cạnh, chừa lối rộng 5 ở giữa
        hop_chuong(b, a, z, -R, -doc, "south", cao, so)
        hop_chuong(b, a, z, doc, R, "north", cao, so + 1)
        hop_chuong(b, -R, -doc, a, z, "east", cao, so + 2)
        hop_chuong(b, doc, R, a, z, "west", cao, so + 3)
        so += 4
    ve_o(k, b, 9, True)
    k.lam_cu("east", 0.15, 0.2)
    lot_o(k, b, True)
    for (x, z), v in b.o.items():  # lan can lối đi trên mái
        if max(abs(x), abs(z)) == R and k.dac((x, cao + 1, z)):
            k.dat((x, cao + 2, z), "rao")
    for sx in (-1, 1):
        for sz in (-1, 1):  # tháp góc làm ống khói, bậc thu dần
            cx, cz = sx * (R - 2), sz * (R - 2)
            k.hop((cx - 2, 1, cz - 2), (cx + 2, 11, cz + 2), "tuong")
            k.hop((cx - 2, 12, cz - 2), (cx + 2, 12, cz + 2), "nhan")
            k.hop((cx - 1, 13, cz - 1), (cx + 1, 17, cz + 1), "tuong")
            k.hop((cx - 1, 18, cz - 1), (cx + 1, 18, cz + 1), "cot")
            k.den((cx, 19, cz))
    # cần trục: cột ở giữa, tay vươn về đông, xích buông
    k.hop((-1, 1, -1), (1, 3, 1), "tuong")
    k.hop((0, 4, 0), (0, 15, 0), "cot")
    k.hop((-5, 15, 0), (10, 15, 0), "nhan")
    k.hop((-5, 13, -1), (-4, 14, 1), "tuong")
    for y in range(8, 15):
        k.dat((9, y, 0), "iron_chain[axis=y]")
    k.dat((9, 7, 0), "waxed_copper_grate")
    k.den((0, 16, 0))
    for x, z, d in ((-7, -6, False), (7, 6, False), (-6, 7, True), (6, -7, True)):
        vach_nup(k, x, z, d)
    for x, z in ((-8, 0), (8, 0), (0, -8)):
        be_moc(k, x, z)
    thung(k, 0, R, 0, 2)
    thung(k, -R, 0, -2, 0)
    k.ruong((-R + 1, 1, -R + 9), ts["hang"], "east")
    k.ruong((R - 9, 1, R - 1), ts["hang"] - 1, "north")
    k.moc("cua", (0, 1, R))


def sao(k, ts):
    b, R, cao = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    nhanh = ("south", "west", "north", "east")

    def xoay(u, v, i):  # u đi ra ngoài theo nhánh, v đi ngang
        return ((-v, u), (-u, -v), (v, -u), (u, v))[i]

    for u in range(-R, R + 1):
        for v in range(-R, R + 1):
            if max(abs(u), abs(v)) <= 7:
                b.lot(u, v)
    so = 0
    for i, huong in enumerate(nhanh):
        for u in range(5, R + 1):
            for v in range(-7, 8):
                b.lot(*xoay(u, v, i))
        for a, z in ((8, 15), (15, R - 1)):
            for benv in ((-7, -3), (3, 7)):
                p, q = xoay(a, benv[0], i), xoay(z, benv[1], i)
                truoc = huong_gan(*xoay(0, 1 if benv[0] < 0 else -1, i))
                hop_chuong(b, min(p[0], q[0]), max(p[0], q[0]), min(p[1], q[1]), max(p[1], q[1]), truoc, cao if a == 8 else cao - 1, so)
                so += 1
    ve_o(k, b, 9, True)
    k.lam_cu("west", 0.2, 0.0)
    lot_o(k, b, True)
    for i in range(4):
        for v in (-3, 3):  # trụ đầu nhánh có lửa hồn
            x, z = xoay(R, v, i)
            k.cot(x, z, 1, 9, "cot")
            k.den((x, 10, z))
        k.hop(xoay(R, -2, i)[:1] + (8,) + xoay(R, -2, i)[1:], xoay(R, 2, i)[:1] + (8,) + xoay(R, 2, i)[1:], "cot")  # xà cổng nối hai trụ
        x, z = xoay(R, 0, i)
        k.den((x, 8, z), xich=2)
    # tháp giữa rỗng, bốn cửa, chóp cao
    k.phong((-5, 0, -5), (5, 14, 5))
    for dx, dz in ((-5, -5), (5, -5), (-5, 5), (5, 5)):
        k.cot(dx, dz, 1, 18, "cot")
        k.den((dx, 19, dz))
    for h in NGANG:
        hx, _, hz = HUONG[h]
        for v in (-1, 0, 1):
            x, z = hx * 5 + abs(hz) * v, hz * 5 + abs(hx) * v
            k.khoet((x, 1, z), (x, 3 if v else 4, z))
            k.khoet((x, 9, z), (x, 11, z))
            k.dat((x, 9, z), "song")
    k.hop((-4, 15, -4), (4, 17, 4), "tuong")
    k.hop((-2, 18, -2), (2, 22, 2), "mai")
    k.mai_non((0, 23, 0), 2.5, 6)
    k.den((0, 14, 0), xich=5)
    k.ruong((3, 1, -3), ts["hang"], "south")
    x, z = xoay(R - 3, -5, 2)
    k.ruong((x, 1, z), ts["hang"] - 1, "east")
    x, z = xoay(R - 3, 5, 3)
    k.ruong((x, 1, z), ts["hang"] - 2, "north")
    for i in (1, 3):  # vách sau của hai ô vỡ, lách ra khoảng giữa hai nhánh
        vo_lung(k, b, xoay(11, 7, i), 1)
        vo_lung(k, b, xoay(19, -7, i), 1)
    for i in (1, 2, 3):
        x, z = xoay(15, 0, i)
        be_moc(k, x, z)
        x, z = xoay(11, 1, i)
        vach_nup(k, x, z, i != 2)
    for i in range(4):
        thung(k, *xoay(R, 0, i), *xoay(6, 0, i))
    k.moc("cua", (0, 1, R))


def dau(k, ts):
    b, R, cao = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    b.dia(0, 0, R + 0.5)
    o = quat(b, (0, 0), 13, R - 1, 105, 435, ts["so_o"], cao)
    ve_o(k, b, 9, False)
    # vách quạt giữa các ô vươn cao dần ra ngoài: nhìn từ xa như răng bánh xe
    buoc = 330 / ts["so_o"]
    for (x, z), (loai, _, _) in b.o.items():
        if loai != "tuong":
            continue
        d, g = math.hypot(x, z), (math.degrees(math.atan2(z, x)) - 105) % 360
        if min(g % buoc, buoc - g % buoc) * math.radians(1) * d < 0.72 and d > 14.5:
            for y in range(cao + 1, cao + 1 + int((d - 14.5) * 1.3)):
                k.dat((x, y, z), "cot" if d > R - 2.2 else "tuong")
    k.lam_cu("north", 0.2, 0.3)
    lot_o(k, b, False)
    den_dinh(k, b, 13)
    for sx in (-1, 1):  # hai tháp cổng nam
        x = sx * 7
        k.tru((x, 1, R - 3), 2.6, 15, "tuong")
        for y in (9, 10):
            k.khoet((x, y, R - 6), (x, y, R - 3))
            k.dat((x, y, R - 3), "sang")
        k.mai_non((x, 16, R - 3), 3.6, 6)
    # giá chuông phía bắc: hai trụ và xà ngang
    for x in (-6, 6):
        k.hop((x - 1, 1, -R + 1), (x + 1, 13, -R + 3), "tuong")
        k.den((x, 14, -R + 2))
    k.hop((-5, 12, -R + 2), (5, 12, -R + 2), "cot")
    for y in (10, 11):
        k.dat((0, y, -R + 2), "iron_chain[axis=y]")
    k.dat((0, 9, -R + 2), "waxed_copper_block")
    for x, z in ((-7, -7), (7, -7), (-7, 7), (7, 7)):
        be_moc(k, x, z)
    for x, z, d in ((-9, 0, True), (9, 0, True), (0, -9, False)):
        vach_nup(k, x, z, d)
    for x in (-2, 2):  # ô trống phía nam là lối vào
        thung(k, x, R, x, 9)
    for j, i in enumerate((5, 2, 9)):
        g = math.radians(o[i][1])
        x, z = round((R - 3.5) * math.cos(g)), round((R - 3.5) * math.sin(g))
        k.ruong((x, 1, z), ts["hang"] - j, huong_gan(-x, -z))
    for i in (3, 8):
        g = math.radians(o[i][1])
        vo_lung(k, b, (round((R - 1.5) * math.cos(g)), round((R - 1.5) * math.sin(g))), 1)
    k.moc("cua", (0, 1, R))


def xoan(k, ts):
    b, R, dinh = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    r0, p, vong = 6.0, (R - 6.0) / 2.25, 2.25
    b.dia(0, 0, R + 1)
    for x in range(-R - 1, R + 2):
        for z in range(-R - 1, R + 2):
            d, f = math.hypot(x, z), math.atan2(z, x) / (2 * math.pi) % 1
            for n in range(3):
                t = f + n
                if t <= vong and abs(d - (r0 + p * t)) <= 0.75:
                    b.dat((x, z), "tuong", max(4, round(dinh - 2.8 * t)), 100)
    # ô chuồng: hai vách ngắn nhô từ tường ngoài vào hành lang, nối bằng song
    for i in range(ts["so_o"]):
        t = 0.12 + 1.9 * (i / (ts["so_o"] - 1)) ** 0.85
        g = 2 * math.pi * (t % 1)
        rt = r0 + p * t
        if t + 1 > vong + 0.02 and t < 1.25:
            continue
        dai = 3
        for s in range(1, dai + 1):
            q = (round((rt + s) * math.cos(g)), round((rt + s) * math.sin(g)))
            if math.hypot(*q) <= R + 0.5:
                b.dat(q, "song", max(4, round(dinh - 2.8 * t)) - 1, i)
    ve_o(k, b, dinh + 2, False)
    k.lam_cu("west", 0.2, 0.6)
    den_dinh(k, b, 9)
    # lòng xoắn: bốn cột chầu, lọng mái cao trên cột
    for dx, dz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        k.cot(dx, dz, 1, 12, "cot")
    k.hop((-3, 13, -3), (3, 13, 3), "mai")
    k.mai_non((0, 14, 0), 4.2, 7)
    k.den((0, 13, 0), xich=5)
    k.dia((0, 0, 0), 3.5, "nhan")
    k.dat((0, 0, 0), "sang")
    k.moc("be", (0, 1, 0))
    k.ruong((0, 1, -3), ts["hang"], "south")
    # đèn chôn dưới lối đi dẫn từ cửa vào tâm
    n = 90
    for i in range(n):
        t = 1.75 * i / n
        d = r0 + p * (t + 0.5)
        if i % 5 == 0:
            g = 2 * math.pi * ((t + 0.0) % 1)
            x, z = round(d * math.cos(g)), round(d * math.sin(g))
            if not k.co((x, 1, z)) and (x, z) in b.nen:
                k.dat((x, 0, z), "sang")
    # rương phụ trong hốc ngoài và một lối tắt qua hai vòng tường
    for j, (t, h) in enumerate(((0.62, ts["hang"] - 1), (1.05, ts["hang"] - 2))):
        g = 2 * math.pi * (t % 1)
        d = r0 + p * (t + 1) - 1.8
        x, z = round(d * math.cos(g)), round(d * math.sin(g))
        k.ruong((x, 1, z), h, huong_gan(-x, -z))
    g = 2 * math.pi * 0.72
    d = r0 + p * 0.72
    vo_lung(k, b, (round(d * math.cos(g)), round(d * math.sin(g))), 1)
    thung(k, -4, R + 1, -4, 17)
    k.moc("cua", (-4, 1, R + 1))


def doi(k, ts):
    b, R, cao = Ban(), ts["ban_kinh"], ts["cao_tuong"]
    cach = R
    trai, phai = (-cach, 0), (cach, 0)
    for c in (trai, phai):
        b.dia(c[0], c[1], R + 0.5)
    o = quat(b, trai, R - 4.5, R, 45, 315, ts["so_o"] // 2, cao)
    o += quat(b, phai, R - 4.5, R, 225, 495, ts["so_o"] // 2, cao, ts["so_o"] // 2)
    ve_o(k, b, cao + 3, False)
    # đổ nát: từng ô sụp một kiểu, ô giữ cao, ô chỉ còn chân tường
    for (x, z), (loai, _, so) in sorted(b.o.items()):
        giu = (cao, 2, 4, 1, cao, 3, cao, 1, 2, 4)[so % 10]
        for y in range(giu + 1 + int(k.hat(x // 2, z // 2, 9) * 2), cao + 2):
            k.khi((x, y, z))
    k.lam_cu(("west", "north"), 0.45, 0.8)
    k.don_vun(80)
    lot_o(k, b, False)
    den_dinh(k, b, 8)
    # chân tháp người cho ăn đứng giữa vòng tây, gãy vát
    x0 = -cach
    for x in range(x0 - 2, x0 + 3):
        for z in range(-2, 3):
            vien = max(abs(x - x0), abs(z)) == 2
            for y in range(1, 15 - (x - x0 + 2) * 2 if vien else 1):
                k.dat((x, y, z), "tuong")
    k.khoet((x0, 1, 2), (x0, 2, 2))
    k.khoet((x0 - 1, 1, -1), (x0 + 1, 3, 1))
    k.ruong((x0, 1, -1), ts["hang"], "south")
    k.dong_vun((cach + 2, 1, -2), 3.2, 3)
    for j, i in enumerate((6, 9)):
        c = phai
        g = math.radians(o[i][1])
        x, z = c[0] + round((R - 2) * math.cos(g)), c[1] + round((R - 2) * math.sin(g))
        k.ruong((x, 1, z), ts["hang"] - 1, huong_gan(c[0] - x, c[1] - z))
    vo_lung(k, b, (-cach, -R), 1)
    vo_lung(k, b, (cach, R), 1)
    for x, z in ((-cach - 4, 3), (-cach + 2, -4), (0, 0), (cach - 2, 4), (cach + 4, 1)):
        be_moc(k, x, z)
    thung(k, -cach + 3, 0, cach - 3, 0)
    thung(k, 0, R, 0, 1)
    for x in range(-2, 3):
        for z in range(1, R + 1):
            b.lot(x, z)
            if not k.co((x, 0, z)):
                k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 4, z))
    k.moc("cua", (0, 1, R))


SO_DO = {"ngu": ngu, "mong": mong, "vuong": vuong, "sao": sao, "dau": dau, "xoan": xoan, "doi": doi}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["so_do"]](k, ts)
    return k
