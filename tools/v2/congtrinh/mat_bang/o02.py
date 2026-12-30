"""o02 Tổ Kén Treo: cụm cầu treo giăng giữa các trụ rỗng, kén tơ lủng lẳng bên dưới.

Trụ là trục đứng: cửa ở chân, thang leo bên trong, mỗi tầng cầu có chiếu nghỉ. Kén có hai loại: kén phòng nằm ngay trên cầu (vào được, có rương)
và kén treo (khối tơ lủng lẳng dưới cầu, dưới xà). Kén rơi trên mặt đất là chỗ núp.

Biến thể khác nhau vì SƠ ĐỒ: vành ngũ giác, hai cầu chéo, cây một thân, một hàng bậc thang, tháp tam giác cao, vòng cung khuyết, lưới sàn thấp."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong, huong_gan

#   bo_cuc   sơ đồ; so_tru số trụ; so_ken số kén treo; cao_tru chiều cao trụ (thấp nhất); ban_kinh độ rộng sơ đồ
#   so_be    số bệ đặt mốc "be"; hang: hạng rương tốt nhất, trùng "hang_ruong"
BIEN_THE = [
    {"bo_cuc": "vong", "so_tru": 5, "so_ken": 5, "cao_tru": 26, "ban_kinh": 17, "so_be": 4, "hang": 3},
    {"bo_cuc": "cheo", "so_tru": 4, "so_ken": 8, "cao_tru": 22, "ban_kinh": 17, "so_be": 4, "hang": 3},
    {"bo_cuc": "cay", "so_tru": 1, "so_ken": 9, "cao_tru": 36, "ban_kinh": 18, "so_be": 3, "hang": 2},
    {"bo_cuc": "hang", "so_tru": 4, "so_ken": 6, "cao_tru": 17, "ban_kinh": 19, "so_be": 5, "hang": 2},
    {"bo_cuc": "thap", "so_tru": 3, "so_ken": 7, "cao_tru": 42, "ban_kinh": 11, "so_be": 1, "hang": 4},
    {"bo_cuc": "cung", "so_tru": 5, "so_ken": 6, "cao_tru": 13, "ban_kinh": 18, "so_be": 3, "hang": 1},
    {"bo_cuc": "luoi", "so_tru": 6, "so_ken": 12, "cao_tru": 14, "ban_kinh": 16, "so_be": 4, "hang": 3},
]


def vong_tron(goc, r):
    return round(math.cos(math.radians(goc)) * r), round(math.sin(math.radians(goc)) * r)


def so_do(ts):
    """Phần thuần toán: trụ, cầu, xà, kén phòng, chỗ đặt kén treo, bệ. Không đụng tới khối."""
    R, h, n = ts["ban_kinh"], ts["cao_tru"], ts["so_tru"]
    d = {"tru": [], "cau": [], "xa": [], "phong": [], "treo": [], "be": [], "san": [], "roi": []}
    tru, cau, xa, phong, treo, be, san = (d[k] for k in ("tru", "cau", "xa", "phong", "treo", "be", "san"))

    def giua(a, b, t=0.5):
        return round(a[0] + (b[0] - a[0]) * t), round(a[1] + (b[1] - a[1]) * t)

    bo = ts["bo_cuc"]
    if bo == "vong":
        P = [vong_tron(-90 + 360 * i / n, R) for i in range(n)]
        tru += [(p, h + (4 if i % 2 else 0), 2.9) for i, p in enumerate(P)]
        for i in range(n):
            cau.append((P[i], P[(i + 1) % n], 12, 12, 1))
            treo.append((giua(P[i], P[(i + 1) % n]), 11, 5, 2.6))
            xa.append((P[i], (0, 0), h - 2))
        cau += [(P[0], (0, 0), 12, 12, 0), (P[2], (0, 0), 12, 12, 0)]
        phong.append(((0, 0), 12, 6))
        san.append(((0, 0), R + 1.5))
        be += [(*vong_tron(45 + 90 * i, 8), 0) for i in range(4)]
        d["roi"] += [(-11, 6), (9, -10)]
    elif bo == "cheo":
        P = [(-R + 2, -R + 2), (R - 2, -R + 2), (R - 2, R - 2), (-R + 2, R - 2)]
        tru += [(p, h, 2.9) for p in P]
        cau += [(P[0], P[2], 10, 10, 0), (P[1], P[3], 10, 10, 0)]
        for i in range(4):
            a, b = P[i], P[(i + 1) % 4]
            xa.append((a, b, h - 1))
            treo += [(giua(a, b, t), h - 2, 6 + 5 * (j % 2), 2.6) for j, t in enumerate((0.33, 0.67))]
        phong.append(((0, 0), 10, 5))
        for i in range(4):
            phong.append((giua((0, 0), P[i], 0.55), 10, 3))
        san.append(((0, 0), R + 1.5))
        be += [(0, -10, 0), (10, 0, 0), (0, 10, 0), (-10, 0, 0)]
        d["roi"] += [(-13, 0), (13, 0)]
    elif bo == "cay":
        tru.append(((0, 0), h, 5.2))
        tang = (10, 15, 20, 12, 17)
        for i in range(5):
            q = vong_tron(-54 + 72 * i, R)
            y = tang[i]
            cau.append(((0, 0), q, y, y, 0))
            phong.append((q, y, 4))
            xa.append(((0, 0), q, y + 12))
            treo.append((giua((0, 0), q, 0.55), y + 11, 4, 2.2))
        treo += [(vong_tron(18 + 72 * i, 9), 0, 0, 0) for i in range(4)]
        for i in range(4):
            g = 18 + 72 * i
            xa.append(((0, 0), vong_tron(g, 10), h - 4 - 3 * (i % 2)))
            treo[-4 + i] = (vong_tron(g, 9), h - 5 - 3 * (i % 2), 7, 2.6)
        san.append(((0, 0), 12.5))
        be += [(*vong_tron(90, 9), 0), (*vong_tron(234, 9), 0), (*vong_tron(342, 9), 0)]
        d["roi"] += [(8, 6), (-9, -4)]
    elif bo == "hang":
        P = [(-19, 0), (-6, 0), (6, 0), (19, 0)]
        cao = [h, h + 7, h + 13, h + 20]
        tru += [(p, c, 2.9) for p, c in zip(P, cao)]
        for i in range(3):
            y = 9 + 7 * i
            cau.append((P[i], P[i + 1], y, y, 1))
            phong.append((giua(P[i], P[i + 1]), y, 4))
            xa.append((P[i], P[i + 1], cao[i] - 1))
            treo += [(giua(P[i], P[i + 1], t), y - 1, 2 + 2 * j, 2.2) for j, t in enumerate((0.3, 0.7))]
        for x in (-19, -6, 6, 19):
            san.append(((x, 0), 4.5))
        for x in (-12, 0, 12):
            san.append(((x, 0), 7.0))
        be += [(-12, 4, 0), (0, -4, 0), (12, 4, 0), (-12, 2, 9), (12, -2, 23)]
        d["roi"] += [(-3, 4), (10, -4)]
    elif bo == "thap":
        P = [vong_tron(150 + 120 * i, R) for i in range(n)]
        tru += [(p, h - 3 * i, 2.9) for i, p in enumerate(P)]
        for i, y in enumerate((9, 18, 27)):
            a, b = P[i % 3], P[(i + 1) % 3]
            cau.append((a, b, y, y, 1))
            treo += [(giua(a, b, t), y - 1, 3 + i, 2.3) for t in (0.3, 0.7)]
        cau.append((P[0], (0, 0), 33, 33, 0))
        phong.append(((0, 0), 33, 5))
        for i in range(n):
            xa.append((P[i], (0, 0), h - 3 * n - 1 + 3))
        treo.append(((0, 0), 30, 9, 3.2))
        san.append(((0, 0), R + 4.5))
        be.append((0, 0, 33))
        d["roi"] += [(3, 3)]
    elif bo == "cung":
        P = [vong_tron(165 + 52.5 * i, R) for i in range(n)]
        cao = [h + 17, h + 12, h + 6, h + 3, h]
        tru += [(p, c, 2.9) for p, c in zip(P, cao)]
        for i in range(n - 1):
            y = (16, 12, 9, 7)[i]
            cau.append((P[i], P[i + 1], y, y, 1))
            q = giua(P[i], P[i + 1])
            treo.append((q, y - 1, 3, 2.4))
            xa.append((P[i], P[i + 1], cao[i + 1] - 1))
        phong.append((giua(P[1], P[2]), 12, 4))
        treo += [(giua(P[i], P[i + 1], 0.25), 0, 0, 0) for i in (0, 2)]
        treo = treo[:-2]
        for i, t, dai, rk in ((0, 0.25, 6, 2.6), (2, 0.75, 4, 2.2)):  # tay xà chìa ra ngoài vòng cung, kén không đè lối đi
            goc = giua(P[i], P[i + 1], t)
            xa_ra = 1 + 5 / math.hypot(*goc)
            q = round(goc[0] * xa_ra), round(goc[1] * xa_ra)
            xa.append((goc, q, cao[i + 1] - 1))
            treo.append((q, cao[i + 1] - 2, dai, rk))
        san.append(((0, 0), R + 2.5))
        be += [(0, -7, 0), (-7, 3, 0), (7, 3, 0)]
        d["roi"] += [(6, -2), (-5, -5)]
    else:  # luoi
        xs, zs = (-R, 0, R), (-10, 10)
        P = [(x, z) for z in zs for x in xs]
        tru += [(p, h + (3 if p[0] == 0 else 0), 2.9) for p in P]
        for z in zs:
            for i in range(2):
                a, b = (xs[i], z), (xs[i + 1], z)
                cau.append((a, b, 7, 7, 1))
                treo += [(giua(a, b, t), 6, 1 + j, 2.0) for j, t in enumerate((0.3, 0.7))]
        for x in xs:
            cau.append(((x, -10), (x, 10), 7, 7, 0))
            phong.append(((x, 0), 7, 4))
            xa.append(((x, -10), (x, 10), 13))
        for x in (-8, 8):  # xà giữa hai ô lưới: kén treo trên khoảng sân trống, không đè lên mặt cầu
            xa.append(((x, -10), (x, 10), 13))
            treo += [((x, z), 12, 2, 2.0) for z in (-4, 4)]
        for z in zs:
            xa.append(((-R, z), (R, z), 13))
        san.append(((0, 0), R + 5.5))
        be += [(-8, -3, 0), (8, -3, 0), (-8, 3, 0), (8, 3, 0)]
        d["roi"] += [(-8, 15), (9, -15)]
    d["treo"] = treo[:ts["so_ken"]]
    return d


def doan(a, b, nua):
    """Các ô cách đoạn thẳng a-b không quá nua -> {(x, z): (khoảng cách, vị trí 0..1)}."""
    ax, az = a
    bx, bz = b
    dx, dz = bx - ax, bz - az
    l2 = dx * dx + dz * dz or 1
    m = math.ceil(nua)
    ra = {}
    for x in range(min(ax, bx) - m, max(ax, bx) + m + 1):
        for z in range(min(az, bz) - m, max(az, bz) + m + 1):
            t = max(0.0, min(1.0, ((x - ax) * dx + (z - az) * dz) / l2))
            d = math.hypot(x - ax - t * dx, z - az - t * dz)
            if d <= nua:
                ra[x, z] = (d, t)
    return ra


def thoang(k, a, b):
    """Ghi không khí vào mọi ô CHƯA vẽ trong hộp, không đụng khối đã có."""
    for p in k.o_hop(a, b):
        if p not in k.o:
            k.khi(p)


def vo_ken(k, tam, rx, ry, rong=True):
    """Vỏ kén hình giọt: thắt ở đáy, quấn đai tơ cách ba lớp, vài đốm sáng."""
    cx, cy, cz = tam
    n = math.ceil(rx)
    ban_kinh = lambda dy: rx * math.sqrt(max(0.0, 1 - (dy / (ry + 0.35)) ** 2)) * (1 - 0.2 * max(0.0, -dy / (ry + 0.35)))
    for dy in range(-ry, ry + 1):
        r = ban_kinh(dy)
        # hai đầu kén khép dần: mỗi lớp phải chìa vào trong đủ để dính với chỏm kế tiếp; quãng giữa là chỗ người đứng nên giữ vỏ mỏng
        trong = min(r - 1.25, ban_kinh(dy + (1 if dy > 0 else -1)) - 1.0) if dy > 0 or dy < (-2 if rong else 0) else r - 1.25
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                d = math.hypot(x, z)
                if d > r:
                    continue
                p = (cx + x, cy + dy, cz + z)
                vo = d > trong or abs(dy) == ry
                if not vo:
                    if rong:
                        k.khi(p)
                    continue
                u = k.hat(*p, 81)
                if dy % 3 == 0:
                    k.dat(p, "cot")
                elif u < 0.07:
                    k.dat(p, "sang")
                    k.giu_o.add(p)
                else:
                    k.dat(p, "tuong")


def dung(ts, vung, r):
    k = Khuon(vung, r)
    d = so_do(ts)
    tru, cau, xa, phong, treo, be = (d[x] for x in ("tru", "cau", "xa", "phong", "treo", "be"))

    # A. Nền đất: từng đĩa lát, vành ngoài viền tối để nhìn từ trên đọc ra hình tổ.
    nen = set()
    for (cx, cz), rr in d["san"]:
        n = math.ceil(rr)
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                q = math.hypot(x, z)
                if q <= rr:
                    nen.add((cx + x, cz + z))
                    k.dat((cx + x, 0, cz + z), "cot" if rr - 1.2 < q or abs(q - rr * 0.55) < 0.5 else "san")

    # B. Trụ rỗng: thân tròn, đai nhô ra, khe sáng, chỏm đèn.
    for i, ((x, z), h, rr) in enumerate(tru):
        k.tru((x, 0, z), rr, h, "tuong", day=2 if rr < 4 else 3, ruot=True)
        k.dia((x, 0, z), rr - 1, "san")
        for y in range(6, h - 1, 8):
            for dx in range(-7, 8):
                for dz in range(-7, 8):
                    if rr < math.hypot(dx, dz) <= rr + 0.9:
                        k.dat((x + dx, y, z + dz), "cot")
        k.dia((x, h, z), rr + 0.9, "mai")
        k.mai_non((x, h + 1, z), rr - 0.4, 3 if rr < 4 else 5)
        for m in NGANG:
            v = HUONG[m]
            kc = int(rr)
            for y in range(4, h - 2, 7):
                p = (x + v[0] * kc, y + (i % 3), z + v[2] * kc)
                if k.co(p):
                    k.dat(p, "sang")
                    k.giu_o.add(p)
        for y in range(h - 1, h):
            k.dia((x, y, z), rr, "nhan")

    # C. Xà treo kén.
    for a, b, y in xa:
        day = doan(a, b, 0.75)
        deo = any(q in day for q, *_ in treo)  # xà đang đeo kén thì không được mòn, mòn đứt đoạn là kén mất chỗ treo
        for x, z in day:
            k.dat((x, y, z), "cot")
            if deo:
                k.giu_o.add((x, y, z))

    # D. Kén phòng nằm trên cầu, có sàn riêng.
    for (x, z), fy, rx in phong:
        vo_ken(k, (x, fy + 2, z), rx, 5 if rx > 3 else 4)
        for dx in range(-rx, rx + 1):
            for dz in range(-rx, rx + 1):
                if math.hypot(dx, dz) <= rx - 0.6:
                    k.dat((x + dx, fy, z + dz), "san")

    # E. Cầu treo võng: mặt ván, mép có cọc. Chỗ lên xuống một bậc thì lót thêm một lớp để mặt cầu không đứt.
    mat = {}
    for a, b, ya, yb, vong in cau:
        dai = math.hypot(b[0] - a[0], b[1] - a[1])
        if any(q in doan(a, b, 0.75) for q, *_ in phong):
            vong = 0  # cầu đi xuyên kén phòng thì phẳng, không thì hụt khỏi sàn kén
        for o, (q, t) in doan(a, b, 2.0).items():
            y = round(ya + (yb - ya) * t - vong * math.sin(math.pi * t) * (dai > 10))
            mat.setdefault((o, ya), (y, q, t))
            if q <= mat[o, ya][1]:
                mat[o, ya] = (y, q, t)
    loi_di = {}
    for (o, _), (y, q, t) in mat.items():
        x, z = o
        if q <= 1.25:
            loi_di[x, y, z] = o
    sat = set(loi_di)
    for x, y, z in sorted(sat):
        k.dat((x, y, z), "san")
        k.giu_o.add((x, y, z))
        if any((x + dx, y - 1, z + dz) in sat for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            k.dat((x, y - 1, z), "cot")
    mep = []
    for (o, _), (y, q, t) in mat.items():
        x, z = o
        if 1.25 < q <= 2.0 and (x, y, z) not in sat:
            mep.append((x, y, z, t))
            k.dat((x, y, z), "cot")
            k.giu_o.add((x, y, z))
    for x, y, z, _ in mep:  # tay vịn
        if (x, y + 1, z) not in sat:
            k.dat((x, y + 1, z), "rao")
    for x, y, z in sorted(sat):  # khoảng đầu người: xuyên qua vỏ kén, vỏ trụ, xà thấp
        for dy in (1, 2, 3):
            p = (x, y + dy, z)
            if p not in sat and (x, y + dy - 1, z) not in loi_di.keys() - sat:
                if p not in sat:
                    k.khi(p)

    # F. Kén rơi dưới đất: nửa vỏ vỡ, núp được.
    for i, (x, z) in enumerate(d["roi"]):
        vo_ken(k, (x, 2, z), 3, 3)
        mo = huong_gan(-x, -z)
        v = HUONG[mo]
        for s in range(1, 4):
            for w in (-1, 0, 1):
                for y in (1, 2, 3):
                    k.khi((x + v[0] * s - v[2] * w, y, z + v[2] * s + v[0] * w))
        k.dat((x, 0, z), "san")
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                k.dat((x + dx, 0, z + dz), "san")
                nen.add((x + dx, z + dz))
        nen.update((x + v[0] * s, z + v[2] * s) for s in range(4))

    # G. Cửa chân trụ, đường lát tới từng cửa.
    cua_tru = []
    for (x, z), h, rr in tru:
        ke = [(b[0] - x, b[1] - z) if (x, z) == a else (a[0] - x, a[1] - z) for a, b, *_ in cau if (x, z) in (a, b)]
        huong_cau = {huong_gan(*v) for v in ke}
        ve_tam = huong_gan(-x, -z) if (x or z) else "south"
        cua_tru.append(ve_tam)
        v = HUONG[ve_tam]
        for s in range(0, int(rr) + 3):
            for w in (-1, 0, 1):
                px, pz = x + v[0] * s - v[2] * w, z + v[2] * s + v[0] * w
                k.dat((px, 0, pz), "san")
                nen.add((px, pz))
                for y in (1, 2, 3):
                    if s >= 2 or w == 0:
                        k.khi((px, y, pz))
    for x, z in nen:
        thoang(k, (x, 1, z), (x, 3, z))

    k.lam_cu(("west", "north"), 0.3, 0.35 if vung in ("rung_dam", "bai_trieu") else 0.15)

    # H. Thang trong trụ, chiếu nghỉ mỗi tầng cầu.
    for i, ((x, z), h, rr) in enumerate(tru):
        tang = sorted({y for a, b, ya, yb, _ in cau for y, dau in ((ya, a), (yb, b)) if dau == (x, z)})
        if not tang:
            continue
        ban = {huong_gan(*((b[0] - x, b[1] - z) if (x, z) == a else (a[0] - x, a[1] - z))) for a, b, *_ in cau if (x, z) in (a, b)}
        ban.add(cua_tru[i])
        canh = next(m for m in ("north", "west", "east", "south") if m not in ban) if len(ban) < 4 else "north"
        v = HUONG[canh]
        trong = int(rr) - 1 if rr < 4 else 2
        lx, lz = x + v[0] * trong, z + v[2] * trong
        top = tang[-1]
        for y in tang:
            for dx in range(-trong, trong + 1):
                for dz in range(-trong, trong + 1):
                    if math.hypot(dx, dz) <= rr - 2 + 0.6:
                        k.dat((x + dx, y, z + dz), "san")
        for y in range(1, top + 2):
            k.dat((lx + v[0], y, lz + v[2]), "tuong")
            k.dat((lx, y, lz), f"ladder[facing={NGUOC[canh]}]")
        k.khi((lx, top + 2, lz))
        for y in tang + [0]:
            px, pz = x - (v[0] - v[2]) * trong, z - (v[2] + v[0]) * trong  # góc chéo, khỏi chắn lối
            if k.dac((px, y, pz)) and (px, pz) != (lx, lz):
                k.den((px, y + 1, pz))

    # I. Xích và kén treo.
    def noc(x, y, z, toi=30):
        """Khối đầu tiên phía trên (x, y, z), None nếu trời trống."""
        for yy in range(y, y + toi):
            if k.co((x, yy, z)):
                return yy
        return None

    def cho_treo(x, z, t, dai, rk):
        """Kiểu kén đầu tiên (rút ngắn dây, rồi thu nhỏ) không đè lên lối đi; None nếu hết cách."""
        for r_kn in (rk, 2.0):
            ry = 3 if r_kn >= 2.5 else 2
            for d in range(max(1, dai), 0, -1):
                cy = max(t - 1 - d - ry, ry + 1)
                if not any((x + dx, yy, z + dz) in sat for dx in (-2, 0, 2) for dz in (-2, 0, 2) for yy in range(cy - ry - 2, cy + ry + 1)):
                    return r_kn, ry, cy
        return None

    for (x, z), tren, dai, rk in treo:
        t = noc(x, tren, z, 12)
        cho = t and cho_treo(x, z, t, dai, rk)
        if not cho:
            continue
        rk, ry, cy = cho
        dinh = cy + ry
        for y in range(dinh + 1, t):
            k.dat((x, y, z), "iron_chain[axis=y]")
        vo_ken(k, (x, cy, z), rk, ry, rong=False)
        if (x, cy - ry - 1, z) not in k.o and cy - ry - 1 > 0:
            k.dat((x, cy - ry - 1, z), "cobweb")
    for (x, z), fy, rx in phong:  # dây treo kén phòng lên xà
        dinh = fy + 2 + (5 if rx > 3 else 4)
        t = noc(x, dinh + 1, z)
        if t:
            for y in range(dinh + 1, t):
                k.dat((x, y, z), "iron_chain[axis=y]")
        if k.co((x, dinh, z)):
            k.den((x, dinh, z), xich=2 if rx > 3 else 1)

    # J. Tơ nhện bám ngoài vỏ, không chặn lối.
    for p, v in sorted(list(k.vai.items())):
        if v in ("tuong", "cot") and p[1] > 4 and k.hat(*p, 91) < 0.035:
            for m in NGANG:
                q = cong(p, HUONG[m])
                if q not in k.o:
                    k.dat(q, "cobweb")
                    break

    # K. Đèn dọc cầu: cọc đèn thấp cách quãng dẫn mắt lên.
    for j, (x, y, z, t) in enumerate(sorted(mep, key=lambda m: (m[1], m[0], m[2]))):
        if j % 7 == 0 and k.o.get((x, y + 1, z), ("", {}))[0].endswith("_wall"):
            p = (x, y + 2, z)
            if p not in k.o or k.o[p][0] == "minecraft:air":
                k.den(p)

    # L. Rương: trong kén phòng cao nhất là rương quý; thêm một rương trong kén rơi.
    cao_nhat = sorted(phong, key=lambda q: (-q[1], -q[2]))
    (x, z), fy, rx = cao_nhat[0]
    lech = next((dx, dz) for dx in (0, 1, -1, 2, -2, 3, -3) for dz in (2, -2, 3, -3, 0, 1, -1)
                if k.dac((x + dx, fy, z + dz)) and (x + dx, fy, z + dz) not in sat
                and any((x + dx + ex, fy, z + dz + ez) in sat for ex, ez in ((1, 0), (-1, 0), (0, 1), (0, -1))))
    k.ruong((x + lech[0], fy + 1, z + lech[1]), ts["hang"], huong_gan(-lech[0], -lech[1]))
    k.dat((x + lech[0], fy, z + lech[1]), "nhan")
    rx0, rz0 = d["roi"][0]
    mo = huong_gan(-rx0, -rz0)
    k.ruong((rx0, 1, rz0), max(1, ts["hang"] - 1), mo)

    # M. Bệ: bệ đất nổi trên một khối kê, bệ trên cao nằm thẳng trên mặt ván.
    for x, z, y in be:
        if y == 0:
            k.dat((x, 0, z), "nhan")
            k.moc("be", (x, 1, z))
            for m in NGANG:
                q = cong((x, 0, z), HUONG[m])
                k.dat(q, "cot")
        else:
            o = next(q for q in [(x, z), (x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1), (x + 2, z), (x, z + 2), (x - 2, z), (x, z - 2)]
                     if k.dac((q[0], y, q[1])) and not k.co((q[0], y + 1, q[1])))
            k.moc("be", (o[0], y + 1, o[1]))

    # N. Cửa chính ở mép nam, có lối lát dẫn vào và hai trụ đèn.
    z1 = max(p[2] for p in k.o) + 1
    ax, az = max(nen, key=lambda q: (q[1], -abs(q[0])))
    for z in range(az - 1, z1 + 1):
        for x in (ax - 1, ax, ax + 1):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
    for x in (ax - 2, ax + 2):
        k.cot(x, z1, 0, 3, "cot")
        k.den((x, 4, z1))
    k.moc("cua", (ax, 1, z1))
    k.don_vun()  # mảnh vỏ, tơ, xích không còn chỗ bám
    return k
