"""d01 Vòng Đá Đứng: trụ đá xếp vòng quanh một lõi mở.

Bảy biến thể là bảy SƠ ĐỒ khác nhau (tham số so_do), nên nhìn từ xa là bảy dáng:
  tron   vòng trụ có xà ngang ôm một móng ngựa trụ cao          xoan   một dải trụ cuộn xoắn, càng vào trong càng cao
  khuyet nửa vành trụ nhọn đứng trên thềm cao                    tam    một cột kim khổng lồ giữa vòng đá lùn, bốn lối chữ thập
  doi    hai vòng lồng nhau, một cao thanh một lùn mập           toa    trụ đổ toả hình sao, vài trụ còn đứng
  banh   ba vòng tường lồng nhau, ngoài cùng có răng
  vong   số vòng (hay số lượt xoắn); tru   số trụ mỗi vòng; do   chỉ số trụ đã đổ; hang   hạng rương tốt nhất."""
import math

from nen import HUONG, Khuon, huong_gan

BIEN_THE = [
    {"so_do": "tron", "vong": 2, "tru": 16, "do": [2, 3, 9, 13], "ban_kinh": 18, "cao": 9, "hang": 3},
    {"so_do": "xoan", "vong": 2, "tru": 30, "do": [7, 19], "ban_kinh": 21, "cao": 15, "hang": 2},
    {"so_do": "khuyet", "vong": 2, "tru": 9, "do": [1], "ban_kinh": 22, "cao": 22, "hang": 3},
    {"so_do": "tam", "vong": 1, "tru": 24, "do": [4, 5, 16], "ban_kinh": 21, "cao": 31, "hang": 4},
    {"so_do": "doi", "vong": 2, "tru": 10, "do": [3, 16], "ban_kinh": 12, "cao": 14, "hang": 3},
    {"so_do": "toa", "vong": 1, "tru": 8, "do": [0, 1, 3, 4, 5, 7], "ban_kinh": 22, "cao": 17, "hang": 3},
    {"so_do": "banh", "vong": 3, "tru": 12, "do": [5], "ban_kinh": 21, "cao": 12, "hang": 2},
]


def cuc(goc, r, tam=(0, 0)):
    """Toạ độ ô ở góc `goc` độ (0 là đông, 90 là nam) và cách tâm r."""
    return tam[0] + round(math.cos(math.radians(goc)) * r), tam[1] + round(math.sin(math.radians(goc)) * r)


def lech(a, b):
    return abs((a - b + 180) % 360 - 180)


# ---------------------------------------------------------------- viên gạch dựng hình
def nen_da(k, o, cao_khi, vong=()):
    """Lát nền y = 0 trên tập ô o, ghi không khí thật phía trên. vong: (tâm, bán kính) các vòng lát đậm dẫn mắt."""
    for x, z in sorted(o):
        k.dat((x, 0, z), "san")
        if any(abs(math.hypot(x - a, z - b) - r) < 0.6 for (a, b), r in vong):
            k.dat((x, 0, z), "nhan" if (x + z) % 5 == 0 else "tuong")
        k.khoet((x, 1, z), (x, cao_khi, z))


def dia_o(tam, r):
    n = int(r) + 1
    return {(tam[0] + x, tam[1] + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r}


def day_o(a, b, nua):
    """Các ô của dải thẳng từ a tới b, nửa bề rộng nua."""
    n = max(1, int(math.dist(a, b) * 2))
    ra = set()
    for i in range(n + 1):
        x, z = a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n
        ra |= {(round(x) + u, round(z) + v) for u in range(-nua, nua + 1) for v in range(-nua, nua + 1)}
    return ra


def tru_da(k, x, z, cao, r=1.5, day=1):
    """Một trụ đá: đế và cổ trụ bằng khối viền, thân trộn. day là lớp thấp nhất."""
    o = sorted(dia_o((x, z), r))
    for a, b in o:
        for y in range(day, day + cao):
            k.dat((a, y, b), "cot" if y in (day, day + cao - 2) or r < 1 else "tuong")
    for a, b in o:
        k.dat((a, day + cao, b), "cot")  # đầu trụ nguyên khối để xà ngang tựa khít


def gay(k, x, z, r=1.5, day=1):
    """Gốc trụ đã gãy: lởm chởm cao một tới ba khối."""
    for a, b in sorted(dia_o((x, z), r)):
        for y in range(day, day + 1 + int(k.hat(a, b, 81) * 2.4)):
            k.dat((a, y, b), "tuong")


def nga(k, dau, goc, dai, r=1.5, day=1):
    """Thân trụ đổ nằm dài từ dau theo góc goc, đứt thành khúc: khe giữa hai khúc là chỗ lách qua."""
    c, s = math.cos(math.radians(goc)), math.sin(math.radians(goc))
    for i in range(int(dai * 2) + 1):
        t = i / 2
        if int(t) % 6 == 4:
            continue
        x, z = round(dau[0] + c * t), round(dau[1] + s * t)
        for a, b in sorted(dia_o((x, z), r - 0.4)):
            if k.co((a, day - 1, b)):
                k.dat((a, day, b), "cot" if int(t) % 6 in (0, 3) else "tuong")
                if abs(a - x) + abs(b - z) <= 1:
                    k.dat((a, day + 1, b), "tuong")


def xa(k, a, b, y):
    """Xà ngang đặt trên hai đầu trụ."""
    n = max(1, int(math.dist(a, b) * 2))
    for i in range(n + 1):
        x, z = round(a[0] + (b[0] - a[0]) * i / n), round(a[1] + (b[1] - a[1]) * i / n)
        k.dat((x, y, z), "mai")
        k.giu((x, y, z), (x, y, z))


def coc_den(k, x, z, y=1):
    k.dat((x, y, z), "rao")
    k.den((x, y + 1, z))


def hoc(k, x, z, mat, hang, y=1):
    """Hốc đá nhỏ che một rương: ba vách, mái phẳng, miệng quay về mat, đèn treo ngay cửa."""
    dx, _, dz = HUONG[mat]
    for u in (-1, 0, 1):
        for v in (-1, 0, 1):
            a, b = x + u, z + v
            for h in range(y, y + 3):
                if u * dx + v * dz == 1 or (u, v) == (0, 0):
                    k.khi((a, h, b))
                else:
                    k.dat((a, h, b), "tuong")
            k.dat((a, y + 3, b), "mai")
            if not k.co((a, y - 1, b)):
                k.dat((a, y - 1, b), "san")
    k.khoet((x + dx * 2, y, z + dz * 2), (x + dx * 2, y + 2, z + dz * 2))
    k.den((x + dx, y + 3, z + dz), xich=1)
    k.ruong((x, y, z), hang, mat)
    k.giu((x - 1, y - 1, z - 1), (x + 1, y + 3, z + 1))


def be_da(k, x, z, y=1):
    """Bệ đặt đèn: ô nhấn trong nền, mốc ở ô trống ngay trên."""
    k.dat((x, y - 1, z), "nhan")
    k.moc("be", (x, y, z))


# ---------------------------------------------------------------- bảy sơ đồ
def tron(k, ts):
    R, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    o = dia_o((0, 0), R + 4.3)
    nen_da(k, o, H + 8, [((0, 0), R), ((0, 0), 5.5), ((0, 0), 13)])
    goc = [90 + 360 * (i + 0.5) / n for i in range(n)]
    vt = [cuc(g, R) for g in goc]
    for i, (x, z) in enumerate(vt):
        if i in ts["do"]:
            gay(k, x, z)
            nga(k, cuc(goc[i], R - 2), goc[i] + 74, 8)
        else:
            tru_da(k, x, z, H)
    for i in range(n):
        j = (i + 1) % n
        if i not in ts["do"] and j not in ts["do"] and i != n - 1 and i % 5 != 3:
            xa(k, vt[i], vt[j], H + 2)
    # móng ngựa: năm cặp trụ cao mở miệng về nam, cặp giữa cao nhất
    for m, g in enumerate((162, 216, 270, 324, 18)):
        cao = H + (3, 5, 8, 5, 3)[m]
        a, b = cuc(g - 9, 10), cuc(g + 9, 10)
        tru_da(k, *a, cao, 1.0)
        tru_da(k, *b, cao, 1.0)
        xa(k, a, b, cao + 1)
        xa(k, a, b, cao + 2)
    hoc(k, 0, -14, "south", ts["hang"])
    hoc(k, -13, 3, "east", ts["hang"] - 1)
    for g in (45, 135, 225, 315):
        be_da(k, *cuc(g, 5.6))
    k.dia((0, 0, 0), 2.5, "nhan")
    k.dat((0, 0, 0), "sang")
    for z in (8, 14, R + 2):
        coc_den(k, -3, z)
        coc_den(k, 3, z)
    return R + 4


def xoan(k, ts):
    R, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    nen_da(k, dia_o((0, 0), R + 2.3), H + 6, [((0, 0), 4.5)])
    # đường xoắn từ ngoài vào: góc tăng dần, bước mỗi trụ ngắn đều nhau
    g, vt = 115.0, []
    for i in range(n):
        r = R - (R - 6.5) * i / (n - 1)
        vt.append((cuc(g, r), g % 360, r))
        g += math.degrees(4.4 / r)
    for i, ((x, z), a, r) in enumerate(vt):
        cao = 3 + round((H - 3) * (i / (n - 1)) ** 1.4)
        if lech(a, 90) < 12:
            continue
        if i in ts["do"]:
            gay(k, x, z, 1.0)
            nga(k, (x, z), a, 6)
        else:
            tru_da(k, x, z, cao, 1.0)
        if i + 1 < n:
            (bx, bz), a2, _ = vt[i + 1]
            if lech(a2, 90) >= 16 and i % 7 != 5:
                for p, q in sorted(day_o((x, z), (bx, bz), 0)):
                    if not k.co((p, 1, q)):
                        k.hop((p, 1, q), (p, 2, q), "tuong")
    for i in (4, 10, 17, 23, 28):
        (x, z), a, r = vt[i]
        be_da(k, *cuc(a, r - 3.3))
    hoc(k, 0, -2, "south", ts["hang"])
    hoc(k, *cuc(200, 15), huong_gan(1, 0), 1)
    for z in (5, 11, 17, R + 1):
        coc_den(k, -2, z)
        coc_den(k, 2, z)
    return R + 2


def khuyet(k, ts):
    R, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    T = (0, 8)
    o = {p for p in dia_o(T, R + 1.3) if p[1] <= 12}
    nen_da(k, o, H + 8, [(T, 8)])
    them = {p for p in o if math.dist(p, T) >= 13 and p[1] <= 4}
    for x, z in sorted(them):
        k.hop((x, 1, z), (x, 2, z), "tuong")
        k.dat((x, 2, z), "san")
    ten = k.chon("bac", (0, 0, 0))
    for loi, huong in ((-12, "north"), (0, "north"), (12, "north")):
        z0 = max(z for x, z in them if x == loi)
        for dx in (-1, 0, 1):
            k.khoet((loi + dx, 1, z0 - 1), (loi + dx, 5, z0 + 3))
            k.hop((loi + dx, 1, z0 - 1), (loi + dx, 1, z0 - 1), "tuong")
            k.dat((loi + dx, 2, z0 - 1), f"{ten}[facing={huong},half=bottom]")
            k.dat((loi + dx, 1, z0), f"{ten}[facing={huong},half=bottom]")
    # hàng ngoài: trụ nhọn cao dần vào giữa vành; hàng trong lùn hơn, so le
    for i in range(n):
        g = 188 + 164 * i / (n - 1)
        cao = round(H - (H - 9) * abs(i - (n - 1) / 2) / ((n - 1) / 2))
        x, z = cuc(g, 20, T)
        if i in ts["do"]:
            gay(k, x, z, 1.5, 3)
            nga(k, cuc(g, 19, T), g + 100, 9, 1.5, 3)
            continue
        tru_da(k, x, z, cao, 1.5, 3)
        tru_da(k, x, z, 3, 0.5, 3 + cao)
    for i in range(n - 1):
        x, z = cuc(188 + 164 * (i + 0.5) / (n - 1), 15, T)
        if abs(x) > 2 and abs(abs(x) - 12) > 2:
            tru_da(k, x, z, 3 + (i % 3), 1.0, 3)
    hoc(k, 0, -8, "south", ts["hang"], 3)
    be_da(k, *cuc(220, 15.5, T), 3)
    be_da(k, *cuc(320, 15.5, T), 3)
    be_da(k, -7, 5)
    be_da(k, 7, 5)
    k.dia((0, 0, 4), 3.5, "nhan")
    k.dat((0, 0, 4), "sang")
    hoc(k, -18, 8, "east", 1)
    for x in (-10, -4, 4, 10):
        coc_den(k, x, 10)
    return 12


def tam(k, ts):
    R, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    o = dia_o((0, 0), 9.3) | {p for p in dia_o((0, 0), R + 2.3) if math.hypot(*p) >= R - 3.3}
    for g in (0, 90, 180, 270):
        o |= day_o((0, 0), cuc(g, R), 2)
    o |= day_o((0, R), (0, R + 2), 2)
    nen_da(k, o, H + 6, [((0, 0), R - 2), ((0, 0), 7)])
    # cột kim: chân rỗng bốn cửa (lõi mở), trên thon dần thành ba đốt
    for nua, y0, y1 in ((4, 1, 9), (3, 10, 17), (2, 18, 24), (1, 25, H)):
        for x in range(-nua, nua + 1):
            for z in range(-nua, nua + 1):
                for y in range(y0, y1 + 1):
                    k.dat((x, y, z), "cot" if (abs(x) == nua and abs(z) == nua) or y == y1 else "tuong")
    k.khoet((-2, 1, -2), (2, 6, 2))
    k.khoet((-1, 1, -4), (1, 4, 4))
    k.khoet((-4, 1, -1), (4, 4, 1))
    k.den((0, 7, 0), xich=2)
    k.dat((0, H + 1, 0), "sang")
    k.den((0, H + 2, 0))
    for i in range(n):
        g = 360 * (i + 0.5) / n
        x, z = cuc(g, R)
        if min(lech(g, t) for t in (0, 90, 180, 270)) < 6:
            continue
        if i in ts["do"]:
            nga(k, cuc(g, R - 1), g + 180, 7, 1.0)
        else:
            tru_da(k, x, z, 2 + (i % 3) * 2, 1.0)
    for g in (0, 180, 270):
        x, z = cuc(g, R - 1)
        k.moc("bia", (x, 1, z))
        k.dat((x, 0, z), "nhan")
    k.moc("bia", (0, 1, -2))
    hoc(k, -2, -15, "east", ts["hang"])
    hoc(k, 2, -9, "west", 2)
    for g in (0, 90, 180, 270):
        for r in (10, 15):
            x, z = cuc(g, r)
            coc_den(k, x + (2 if g in (90, 270) else 0), z + (2 if g in (0, 180) else 0))
    return R + 2


def doi(k, ts):
    r, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    A, B = (-9, 0), (9, 0)
    o = dia_o(A, r + 2.3) | dia_o(B, r + 2.3) | day_o((0, 8), (0, r + 3), 2)
    nen_da(k, o, H + 8, [(A, r - 4), (B, r - 4)])
    for m, tam_v in enumerate((A, B)):
        vt = [cuc(360 * i / n + (0 if m else 180 / n), r, tam_v) for i in range(n)]
        dung = []
        for i, (x, z) in enumerate(vt):
            trong = math.dist((x, z), B if m == 0 else A) < r - 1.5  # phần lẫn vào vòng bên để trống làm lòng chung
            if i + m * n in ts["do"]:
                gay(k, x, z, 1.0)
                nga(k, (x, z), 360 * i / n + 80, 7, 1.0)
            elif not trong:
                cao = H - (i % 3) * 3 if m == 0 else 5
                tru_da(k, x, z, cao, 1.0 if m == 0 else 1.5)
                dung.append(i)
        if m:
            for i in dung:
                if (i + 1) % n in dung:
                    xa(k, vt[i], vt[(i + 1) % n], 7)
    # thềm giữa hai vòng
    for x, z in sorted(dia_o((0, 0), 3.3)):
        k.dat((x, 1, z), "phien")
    k.dat((0, 1, 0), "sang")
    for p in ((-13, 0), (13, 0), (0, -6), (0, 6)):
        k.dat((p[0], 0, p[1]), "nhan")
        k.moc("bia", (p[0], 1, p[1]))
    hoc(k, -12, -6, "south", ts["hang"])
    hoc(k, 12, 6, "north", 2)
    for z in (9, 13):
        coc_den(k, -2, z)
        coc_den(k, 2, z)
    for p in ((-9, 0), (9, 0)):
        coc_den(k, *p)
    return r + 3


def toa(k, ts):
    R, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    goc = [270 + 360 * i / n for i in range(n)]
    o = dia_o((0, 0), 9.3) | day_o((0, 0), (0, R), 2)
    for g in goc:
        o |= day_o((0, 0), cuc(g, R - 1), 2)
    dung = [(292, 14, H), (158, 13, H - 6), (22, 12, H - 3)]
    for g, r, _ in dung:
        o |= dia_o(cuc(g, r), 3.3)
    nen_da(k, o, H + 5, [((0, 0), 4.5)])
    for i, g in enumerate(goc):
        if lech(g, 90) < 10:
            continue
        x, z = cuc(g, 8)
        if i in ts["do"]:
            gay(k, x, z)
            nga(k, cuc(g, 10), g, R - 11)
        else:
            tru_da(k, x, z, 6)
            tru_da(k, *cuc(g, R - 3), 4)
    for g, r, cao in dung:
        tru_da(k, *cuc(g, r), cao)
    be_da(k, 0, 0)
    for g in (45, 135, 225, 315):
        coc_den(k, *cuc(g, 5))
    hoc(k, 0, -4, "south", ts["hang"])
    hoc(k, *cuc(202, 10), "east", 2)
    for z in (9, 15, R):
        coc_den(k, -2, z)
        coc_den(k, 2, z)
    return R


def banh(k, ts):
    R, H, n = ts["ban_kinh"], ts["cao"], ts["tru"]
    o = dia_o((0, 0), R + 2.6) | day_o((0, R), (0, R + 2), 2)
    nen_da(k, o, H + 7, [((0, 0), 4.5), ((0, 0), 10.5), ((0, 0), 17)])
    for x, z in sorted(o):
        d, g = math.hypot(x, z), math.degrees(math.atan2(z, x)) % 360
        rang = min(lech(g, 360 * i / n + 15) for i in range(n))
        if R - 0.8 < d <= R + 0.8 and lech(g, 90) > 9 and lech(g, 270) > 4:
            k.hop((x, 1, z), (x, 3, z), "tuong")
            k.dat((x, 4, z), "phien")
        elif R + 0.8 < d <= R + 2.6 and rang < 5.5 and lech(g, 90) > 12:
            k.hop((x, 1, z), (x, 6, z), "tuong")
            k.dat((x, 6, z), "cot")
        elif 13.0 < d <= 14.6 and min(lech(g, 10), lech(g, 170)) > 13:
            k.hop((x, 1, z), (x, 7, z), "tuong")
            if int(g / 9) % 2:
                k.dat((x, 8, z), "cot")
            if min(lech(g, 270), lech(g, 40), lech(g, 140)) < 5:
                k.khoet((x, 3, z), (x, 5, z))
    vt = [cuc(60 * i, 8) for i in range(6)]
    for i, (x, z) in enumerate(vt):
        if i == ts["do"]:
            gay(k, x, z, 1.0)
        else:
            tru_da(k, x, z, H, 1.0)
    for i in range(6):
        if ts["do"] not in (i, (i + 1) % 6) and i != 1:
            xa(k, vt[i], vt[(i + 1) % 6], H + 2)
    for g in (90, 210, 330):
        be_da(k, *cuc(g, 4))
    k.dat((0, 0, 0), "sang")
    hoc(k, -18, 0, "east", ts["hang"])
    hoc(k, 0, -18, "south", 1)
    for z in (11, 17, R + 2):
        coc_den(k, -3, z)
        coc_den(k, 3, z)
    for g in (25, 155, 270):
        coc_den(k, *cuc(g, 17))
    return R + 2


SO_DO = {"tron": tron, "xoan": xoan, "khuyet": khuyet, "tam": tam, "doi": doi, "toa": toa, "banh": banh}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    mep = SO_DO[ts["so_do"]](k, ts)
    k.moc("cua", (0, 1, mep))
    k.lam_cu("west", 0.3, 0.6 if vung in ("rung_dam", "bien_sau") else 0.2)
    return k
