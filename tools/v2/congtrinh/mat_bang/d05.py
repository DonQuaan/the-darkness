"""d05 Đầu Tượng Đổ: cái đầu khổng lồ của một pho tượng đổ, đi vào được. Ruột đầu là phòng.

Cách làm: cả đầu là MỘT khối đặc mô tả bằng hàm toạ độ cục bộ (u ngang tai, v cằm lên đỉnh, w gáy ra mặt); xoay theo hướng nằm,
hạ xuống đất, gọt vỏ dày hai khối rồi khoét ruột. Biến thể khác nhau vì hướng nằm, phần còn lại và mũ đổi hẳn hình bao lẫn bản đồ độ cao:
  huong   "dung" đứng cổ, "ngua" nằm ngửa, "nghieng" nằm tựa tai
  con     "nguyen" cả đầu, "tach" bổ đôi hai nửa rời nhau, "ham" chỉ còn hàm dưới và một mảnh sọ lăn cạnh,
          "rung_non" đầu trần còn chiếc nón khổng lồ rơi bên cạnh, úp thành một gian nữa
  mu      "gai" vương miện tia, "tru" mũ trụ cao, "khien" mũ chiến có mào, "sung" hai sừng, "non" nón vành rộng, "khong" đầu trần
  chim    số khối đầu lún xuống đất; a, b, c: nửa rộng, nửa cao, nửa sâu của sọ
"""
import math

from nen import HUONG, NGANG, Khuon, cong

BIEN_THE = [
    {"huong": "dung", "con": "nguyen", "mu": "khien", "chim": 3, "a": 10, "b": 13, "c": 10},
    {"huong": "ngua", "con": "nguyen", "mu": "gai", "chim": 4, "a": 11, "b": 13, "c": 11},
    {"huong": "nghieng", "con": "nguyen", "mu": "tru", "chim": 4, "a": 10, "b": 11, "c": 10},
    {"huong": "dung", "con": "tach", "mu": "khong", "chim": 2, "a": 11, "b": 12, "c": 11},
    {"huong": "dung", "con": "ham", "mu": "khien", "chim": 2, "a": 10, "b": 14, "c": 10},
    {"huong": "dung", "con": "nguyen", "mu": "sung", "chim": 12, "a": 12, "b": 14, "c": 11},
    {"huong": "dung", "con": "rung_non", "mu": "non", "chim": 7, "a": 9, "b": 12, "c": 9},
]


# ---------------------------------------------------------------- hình đầu (thuần toán, toạ độ cục bộ)
def mat_truoc(ts, u, v):
    """Độ sâu w của mặt phẳng khuôn mặt tại (u, v): sọ phẳng ở 0,82 c để mắt, mũi đọc rõ."""
    a, b, c = ts["a"], ts["b"], ts["c"]
    t = 1 - (u / a) ** 2 - (v / b) ** 2
    return min(0.82 * c, c * math.sqrt(max(0.0, t)))


def trong_so(ts, u, v, w):
    """(u, v, w) có thuộc sọ, cổ, tai, mũi, mày, môi không. Trả vai khối ("tuong", "cot") hoặc None."""
    a, b, c = ts["a"], ts["b"], ts["c"]
    ham = 1 - 0.32 * min(1.0, max(0.0, -v / b)) ** 2  # hàm hẹp dần về cằm
    mat = mat_truoc(ts, u / ham, v)
    if (u / (a * ham)) ** 2 + (v / b) ** 2 + (w / c) ** 2 <= 1 and w <= 0.82 * c:
        return "tuong"
    if -b - 5 <= v <= -b * 0.55 and u * u + (w + 0.15 * c) ** 2 <= (0.52 * a) ** 2:
        return "tuong"
    if abs(u) <= 0.82 * a and 0.17 * b <= v <= 0.30 * b and w > 0 and mat - 1 < w <= mat + 1.6 - 0.8 * (abs(u) < 1):
        return "cot"  # lông mày
    if -0.24 * b <= v <= 0.17 * b and w > 0:
        nho = (0.17 * b - v) / (0.41 * b)  # 0 ở sống mũi, 1 ở đầu mũi
        if abs(u) <= 1.0 + 1.6 * nho * nho and mat - 1 < w <= mat + 1 + 3.6 * nho:
            return "cot"
    for tam in (-0.40, -0.52):
        if abs(u) <= (0.42 if tam < -0.45 else 0.48) * a and abs(v - tam * b) <= 0.9 and w > 0 and mat - 1 < w <= mat + 1.4:
            return "cot"  # hai môi
    if a * ham - 1 <= abs(u) <= a + 1.6 and -0.24 * b <= v <= 0.18 * b and -0.30 * c <= w <= 0.08 * c and abs(u) > a * 0.8:
        return "tuong"  # tai
    return None


def mu_tai(ts, u, v, w):
    """Phần mũ tại (u, v, w) -> vai khối hoặc None."""
    a, b, c, mu = ts["a"], ts["b"], ts["c"], ts["mu"]
    r = math.hypot(u / a, w / c)
    if mu == "khien":
        if v > 0.34 * b and (u / (a + 1.3)) ** 2 + (v / (b + 1.3)) ** 2 + (w / (c + 1.3)) ** 2 <= 1:
            return "mai"
        if abs(u) <= 1.2 and w <= 0.6 * c and v > 0 and (v / (b + 6)) ** 2 + (w / (c + 4)) ** 2 <= 1:
            return "nhan" if v > b + 3 else "mai"  # mào chạy dọc đỉnh
        if 0.32 * b <= v <= 0.44 * b and r <= 1.28:
            return "cot"
    elif mu == "gai":
        if 0.46 * b <= v <= 0.66 * b and r <= 1.02:
            return "cot"
        goc = math.atan2(w, u)
        for i in range(8):
            g = i * math.pi / 4 + math.pi / 8
            cao = v - 0.56 * b
            if 0 <= cao <= 11:
                xa = 0.88 + 0.55 * cao / 11
                du, dw = u - math.cos(g) * a * xa, w - math.sin(g) * c * xa
                if du * du + dw * dw <= (2.0 - 1.4 * cao / 11) ** 2 and abs(math.atan2(math.sin(goc - g), math.cos(goc - g))) < 0.7:
                    return "mai" if cao < 8 else "nhan"
    elif mu == "tru":
        if 0.52 * b <= v <= b + 9 and r <= (0.90 if v < b + 7 else 1.05):
            return "cot" if v < 0.66 * b or v >= b + 7 else "mai"
    elif mu == "sung":
        for s in (-1, 1):
            t = (v - 0.45 * b) / (0.55 * b + 9)
            if 0 <= t <= 1:
                cu = s * (a * 0.75 + 7.5 * math.sin(t * math.pi * 0.75))
                if (u - cu) ** 2 + w * w <= (3.0 - 2.1 * t) ** 2:
                    return "nhan" if t > 0.8 else "mai"
        if 0.55 * b <= v <= 0.68 * b and r <= 1.06:
            return "cot"
    elif mu == "non":
        bk = math.hypot(u, w)
        if 0.44 * b <= v < 0.56 * b and bk <= a + 5:
            return "mai" if bk < a + 4 else "cot"
        if 0.56 * b <= v <= b + 6 and bk <= (a + 2) * (1 - (v - 0.56 * b) / (b + 6 - 0.56 * b)) + 1:
            return "nhan" if v > b + 3 else "mai"
    return None


def vai_dau(ts, u, v, w):
    """Vai khối của cả đầu lẫn mũ, None là trống."""
    return mu_tai(ts, u, v, w) or trong_so(ts, u, v, w)


XOAY = {  # thế giới (x, y, z) -> cục bộ (u, v, w)
    "dung": lambda x, y, z: (x, y, z),
    "ngua": lambda x, y, z: (x, -z, y),
    "nghieng": lambda x, y, z: (y, -x, z),
}


def voxel(ts, cat=None):
    """{(x, y, z) thế giới: vai} của đầu đã hạ xuống: đáy lún `chim` khối dưới lớp y = 1. cat(u, v, w) lọc theo phần còn lại."""
    xoay = XOAY[ts["huong"]]
    ra = {}
    for x in range(-30, 31):
        for y in range(-30, 31):
            for z in range(-30, 31):
                u, v, w = xoay(x, y, z)
                vai = vai_dau(ts, u, v, w)
                if vai:
                    ra[x, y, z] = vai
    day = min(p[1] for p in ra if trong_so(ts, *xoay(*p)))  # đo đáy theo đầu: tia vương miện chĩa xuống được cắm vào đất
    doi = 1 - ts["chim"] - day
    dau = {(x, y + doi, z): vai for (x, y, z), vai in ra.items()}
    ruot = {p for p in dau if p[1] >= 1 and all((p[0] + i, p[1] + j, p[2] + k) in dau or p[1] + j < 1
                                               for i, j, k in ((2, 0, 0), (-2, 0, 0), (0, 2, 0), (0, -2, 0), (0, 0, 2), (0, 0, -2),
                                                               (1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1),
                                                               (1, 0, 1), (-1, 0, 1), (1, 0, -1), (-1, 0, -1)))}
    cuc = lambda p: xoay(p[0], p[1] - doi, p[2])
    if cat:
        dau = {p: v for p, v in dau.items() if cat(*cuc(p))}
    return dau, ruot, doi


# ---------------------------------------------------------------- ghép thành khuôn
def lay_cho(o_san, da_chon, so, cach=4):
    """Chọn so ô cách xa nhau nhất (và xa da_chon) trong o_san."""
    ra = []
    for _ in range(so):
        tot = max(o_san, key=lambda p: (min([math.dist(p, q) for q in da_chon + ra] + [99]), -p[0], -p[1]), default=None)
        if tot is None or min([math.dist(tot, q) for q in da_chon + ra] + [99]) < cach:
            break
        ra.append(tot)
    return ra


def manh_dau(ts):
    """Các khối đầu trên mặt đất -> (khối {ô: vai}, ruột {ô}, độ dời y của phần đầu chính, lối nối sang mảnh phụ (x cuối, z) hoặc None)."""
    a, b = ts["a"], ts["b"]
    if ts["con"] == "nguyen":
        return (*voxel(ts), None)
    if ts["con"] == "rung_non":
        dau, ruot, doi = voxel(dict(ts, mu="khong"))
        non, ruot_non, _ = voxel(dict(ts, chim=0), lambda u, v, w: v >= 0.44 * b and mu_tai(ts, u, v, w) is not None)
        day = min(p[1] for p in non)
        x0 = 2 * a + 4
        for (x, y, z), vai in non.items():
            dau.setdefault((x + x0, y - day + 1, z), vai)
        nap = {p for p in dau if p[0] > a + 1 and p[1] >= 1}
        rg = {(x, y, z) for x, y, z in nap if math.hypot(x - x0, z) < a + 2.5 - (y * (a + 2) / 10) and all((x + i, max(1, y + j), z + l) in dau
              for i, j, l in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1)))}
        return dau, ruot | rg, doi, (x0, 0)
    if ts["con"] == "tach":
        ca, ruot, doi = voxel(ts)
        dau, rg = {}, set()
        for s in (-1, 1):
            for p, vai in ca.items():
                if p[0] * s >= 0:
                    q = (p[0] + s * 6, p[1], p[2] + s * 3)  # hai nửa trượt lệch nhau, hở ra một lối giữa
                    dau[q] = vai
                    if p in ruot and abs(p[0]) > 0:
                        rg.add(q)
        return dau, rg, doi, None
    ham, ruot, doi = voxel(ts, lambda u, v, w: v <= 0.05 * b + (1.5 if (int(u) // 3 + int(w) // 4) % 2 else 0))
    so = dict(ts, chim=0, con="nguyen")
    nap, _, _ = voxel(so, lambda u, v, w: v >= 0.22 * b)
    day = min(p[1] for p in nap)
    for p, vai in nap.items():  # chỏm sọ lăn sang đông, ngửa phẳng trên đất
        ham.setdefault((p[0] + 2 * a + 5, p[1] - day - 1, p[2] - 3), vai)
    nap_ruot = {p for p in ham if p[0] > a + 3 and p[1] >= 1 and all(cong(p, HUONG[h]) in ham or cong(p, HUONG[h])[1] < 1 for h in (*NGANG, "up"))}
    return ham, ruot | nap_ruot, doi, (2 * a + 5, -3)


def dung(ts, vung, r):
    k = Khuon(vung, r)
    dau, ruot, doi, noi = manh_dau(ts)
    a, b, c = ts["a"], ts["b"], ts["c"]

    # A. Nền lát gạch vụn dưới bóng đầu, rồi khối đặc.
    bong = {(x, z) for x, y, z in dau if y <= 2}
    nen_o = {(x + i, z + j) for x, z in bong for i in range(-2, 3) for j in range(-2, 3) if i * i + j * j <= 5}
    for x, z in sorted(nen_o):
        k.dat((x, 0, z), "san")
    for p, vai in sorted(dau.items()):
        if p[1] >= 1:
            k.dat(p, vai)
    for x, y, z in sorted(ruot):
        k.khi((x, y, z))
        if y == 1:
            k.dat((x, 0, z), "san")

    # B. Mặt: hốc mắt sâu có con ngươi sáng, rãnh miệng. Chỉ khoét lớp ngoài nên ruột không bị thủng.
    xoay = XOAY[ts["huong"]]
    for x in range(-30, 31):
        for y in range(1, 45):
            for z in range(-30, 31):
                if not k.co((x, y, z)):
                    continue
                u, v, w = xoay(x, y - doi, z)
                if w < 0.3 * c:
                    continue
                mat = mat_truoc(ts, u, v)
                e = ((abs(u) - 0.40 * a) / (0.22 * a)) ** 2 + ((v - 0.06 * b) / (0.10 * b)) ** 2
                if e <= 1 and w > mat - 1.6:
                    k.khi((x, y, z))
                elif e <= 1 and w > mat - 3.2:
                    k.dat((x, y, z), "sang" if e < 0.2 else "cot")
                elif abs(u) <= 0.40 * a and abs(v + 0.46 * b) < 0.7 and w > mat - 1.2:
                    k.khi((x, y, z))

    # C. Đường vào: hầm thẳng từ mép nam vào giữa ruột, qua cổ, miệng hay khe vỡ. Lối tắt ở sườn tây.
    san_ruot = sorted({(x, z) for x, y, z in ruot if y == 1 and all((x, j, z) in ruot for j in (2, 3))})
    giua_x = 0
    cuoi_z = max(z for x, _, z in k.o) + 1
    tam_z = round(sum(z for _, z in san_ruot) / len(san_ruot))
    loi = set()
    for x in range(giua_x - 1, giua_x + 2):
        for z in range(tam_z, cuoi_z + 1):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
            loi.add((x, z))
    if ts["con"] == "tach":
        for x in range(-7, 8):
            for z in range(tam_z - 2, tam_z + 3):
                if (x, z) not in loi:
                    k.dat((x, 0, z), "san")
                    k.khoet((x, 1, z), (x, 3, z))
                    loi.add((x, z))
    tay = min((p for p in san_ruot if abs(p[1] - tam_z) <= 2), default=min(san_ruot))
    for x in range(tay[0] - 8, tay[0] + 1):
        for z in (tay[1], tay[1] + 1):
            k.khoet((x, 1, z), (x, 2, z))
            k.dat((x, 0, z), "san")
            loi.add((x, z))

    if noi:  # cửa nối từ ruột đầu sang mảnh nằm cạnh
        for x in range(3, noi[0] + 1):
            for z in (noi[1], noi[1] + 1):
                k.khoet((x, 1, z), (x, 2, z))
                k.dat((x, 0, z), "san")
                loi.add((x, z))

    # D. Làm cũ: gió quất từ phía tây bắc, rêu mọc phía khuất. Đường vào không bị gặm.
    for x, z in loi:
        k.giu((x, 0, z), (x, 4, z))
    k.lam_cu(("west", "north"), 0.3, 0.7 if vung in ("rung_dam", "bien_sau") else 0.3)

    # E. Đồ mảnh. Gác lửng ở nửa trong (chỉ khi ruột đủ cao), cầu thang lên, rương, mốc, đèn.
    cao_ruot = max(y for _, y, _ in ruot)
    gac, chan_thang = [], set()
    if ts["huong"] == "dung" and ts["con"] == "nguyen" and cao_ruot >= 10:
        y_gac = 5
        tx = 3
        dinh_z = tam_z - 1
        for x, y, z in ruot:
            if y == y_gac and z < dinh_z - 1 and abs(x) < a:
                k.dat((x, y, z), "san")
                gac.append((x, z))
        for x in (tx, tx + 1):
            for i in range(y_gac):
                z = dinh_z + y_gac - 2 - i
                for y in range(1, i + 1):
                    k.dat((x, y, z), "tuong")
                k.dat((x, i + 1, z), f"{k.chon('bac', (x, i, z))}[facing=north,half=bottom]")
                k.khoet((x, i + 2, z), (x, i + 4, z))
                chan_thang.add((x, z))
            for z in range(dinh_z - 3, dinh_z):  # chiếu nghỉ nối bậc cuối vào gác
                k.dat((x, y_gac, z), "san")
                k.khoet((x, y_gac + 1, z), (x, y_gac + 3, z))
                gac.append((x, z))
        chan_thang |= {(tx, dinh_z + y_gac - 1), (tx + 1, dinh_z + y_gac - 1)}

    o_trong = [p for p in san_ruot if p not in loi and p not in chan_thang and k.o.get((p[0], 1, p[1])) == ("minecraft:air", {})
               and k.o.get((p[0], 2, p[1])) == ("minecraft:air", {}) and k.dac((p[0], 0, p[1]))]
    cua = (giua_x, cuoi_z)
    so_be = {"nui_bang": 4, "the_end": 5, "bien_sau": 4}.get(vung, 1)
    if vung == "nether":  # vòng sáng phải giữ nằm giữa ruột, đủ chỗ đứng và đánh quanh đèn
        bes = [min(o_trong, key=lambda p: (math.dist(p, (0, tam_z)), p))]
    else:
        bes = lay_cho(o_trong, [cua], so_be, 3)
    for x, z in bes:
        k.dat((x, 0, z), "nhan")
        k.moc("be", (x, 1, z))
    bia = []
    if vung in ("rung_dam", "co_may"):
        bia = lay_cho(o_trong, [cua] + bes, 1, 2)
        for x, z in bia:
            k.dat((x, 0, z), "sang")
            k.moc("bia", (x, 1, z))

    # Rương: chỗ khuất nhất trong ruột, thêm một ở trên gác (hoặc góc khuất thứ hai).
    da = [cua] + bes + bia
    hang = {"nui_bang": (2, 3), "the_end": (3, 4), "bien_sau": (2, 3), "rung_dam": (1, 2), "co_may": (2, 2), "nether": (3, 4), "san_chuong": (1, 3)}[vung]
    cho = lay_cho(o_trong, da, 1, 2)
    for x, z in cho:
        mat_r = next((h for h in ("south", "east", "west", "north") if (x + HUONG[h][0], z + HUONG[h][2]) in set(san_ruot)), "south")
        k.ruong((x, 1, z), hang[0], mat_r)
    da += cho
    o_gac = [p for p in gac if k.o.get((p[0], 6, p[1])) == ("minecraft:air", {}) and k.o.get((p[0], 7, p[1])) == ("minecraft:air", {}) and p[0] < 2 and p[1] < tam_z - 3]
    if o_gac:
        x, z = min(o_gac, key=lambda p: (p[1], abs(p[0] + 2)))
        k.ruong((x, 6, z), hang[1], "south")
    else:
        for x, z in lay_cho(o_trong, da, 1, 2):
            k.ruong((x, 1, z), hang[1], "south")
            da.append((x, z))

    # Chỗ núp: vài cột đá gãy cao hai khối, không lấp lối và không đè mốc.
    for x, z in lay_cho([p for p in o_trong if min(math.dist(p, q) for q in da) >= 3], da, 4, 4):
        k.cot(x, z, 1, 2, "trang_tri" if (x + z) % 2 else "cot")

    # Đèn treo dẫn từ cửa vào sâu, đèn sàn hai bên cửa. Treo khi trần đủ cao để đầu người không chạm.
    o_den = lay_cho(san_ruot, [], 7, 5)
    for x, z in o_den:
        tran = next((y for y in range(3, cao_ruot + 4) if k.co((x, y, z))), None)
        if tran and tran >= 5 and k.dac((x, tran, z)):
            k.den((x, tran, z), xich=min(tran - 4, 4))
    for s in (-2, 2):
        z = cuoi_z - 1
        k.dat((giua_x + s, 0, z), "san")
        k.khi((giua_x + s, 2, z))
        k.dat((giua_x + s, 1, z), "rao")
        k.den((giua_x + s, 2, z))

    # Gạch vỡ rải quanh chân: đống lớn lệch một bên cho dáng không đối xứng.
    xs = [x for x, _ in bong]
    for x, z, rr, h in ((min(xs) - 3, tam_z + 5, 2.6, 2.2), (max(xs) + 3, tam_z - 6, 2.0, 1.8)):
        if not any((x + i, z + j) in loi for i in range(-3, 4) for j in range(-3, 4)):
            for i in range(-3, 4):
                for j in range(-3, 4):
                    if i * i + j * j <= rr * rr:
                        k.dat((x + i, 0, z + j), "san")
            for i in range(-3, 4):
                for j in range(-3, 4):
                    cao = round(h * (1 - math.hypot(i, j) / rr) + k.hat(x + i, z + j, 81) * 0.8 - 0.3)
                    for y in range(1, cao + 1):
                        if not k.co((x + i, y, z + j)):
                            k.dat((x + i, y, z + j), "tuong")

    k.don_vun(120)
    k.moc("cua", (giua_x, 1, cuoi_z))
    return k
