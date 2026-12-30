"""d04 Mộ Vô Danh: gò đất đá ôm một mê đạo nhỏ, cửa đá quay về nam, một chỗ sập bên hông làm lối tắt.

Cách làm, theo thứ tự trong dung():
  A. Hình gò là một hàm độ cao (x, z) -> cao, mỗi "hinh" một dáng.
  B. Đổ khối theo hàm ấy.            C. Khoét mê đạo trong lòng gò (lưới ô 2x2, vách dày 1), mộ thất, cửa và lỗ sập.
  D. Làm cũ lớp vỏ ngoài.            E. Đồ mảnh: cửa đá, đá dựng, đèn, rương, mốc."""
import math

from nen import HUONG, NGUOC, VAI, Khuon, huong_gan

# hinh: dáng gò. me: sơ đồ mê đạo. phong: ô góc tây bắc của mộ thất (cỡ phong_co ô mỗi chiều). sap: (hướng, hàng ô) của lỗ sập.
# so_be, so_bia: số mốc. ruong: số rương; hang: hạng rương tốt nhất, trùng "hang_ruong" trong JSON. phu: vai khối phủ ngoài gò.
BIEN_THE = [
    {"hinh": "tron", "me": "vong", "co": 18, "cao": 9, "phong": [-1, -1], "phong_co": 2, "sap": ["west", 1], "so_be": 5, "so_bia": 0, "ruong": 2, "hang": 2, "phu": "tuong"},
    {"hinh": "vuong", "me": "ngang", "co": 17, "cao": 21, "phong": [-1, -3], "phong_co": 2, "sap": ["east", 0], "so_be": 4, "so_bia": 0, "ruong": 2, "hang": 2, "phu": "san"},
    {"hinh": "dai", "me": "xuong_ca", "co": 23, "cao": 9, "phong": [-6, -1], "phong_co": 2, "sap": ["east", 0], "so_be": 6, "so_bia": 0, "ruong": 3, "hang": 3, "phu": "tuong"},
    {"hinh": "vong", "me": "vong", "co": 21, "cao": 9, "phong": [-1, -6], "phong_co": 2, "sap": ["west", 0], "so_be": 0, "so_bia": 3, "ruong": 2, "hang": 2, "phu": "mai"},
    {"hinh": "kep", "me": "roi", "co": 22, "cao": 15, "phong": [-4, -3], "phong_co": 2, "sap": ["east", 2], "so_be": 0, "so_bia": 4, "ruong": 3, "hang": 3, "phu": "mai"},
    {"hinh": "chu_thap", "me": "toa", "co": 21, "cao": 7, "phong": [-1, -1], "phong_co": 2, "sap": ["west", 0], "so_be": 1, "so_bia": 0, "ruong": 4, "hang": 4, "phu": "san"},
    {"hinh": "cum", "me": "doc", "co": 12, "cao": 19, "phong": [-1, -1], "phong_co": 2, "sap": ["west", 1], "so_be": 3, "so_bia": 0, "ruong": 2, "hang": 2, "phu": "mai"},
]
TRAN = 4                      # lớp trần mê đạo: hành lang cao 3, đèn treo ở lớp 3
VE_TINH = (25, 155, 205, 270, 335)  # hướng các gò con của dáng cụm, chừa hướng cửa (90 độ)


def cao_go(ts, x, z):
    """Mặt trên của gò tại (x, z); 0 là ngoài gò. Tâm đặt giữa hai cột x = 0 và 1 cho mê đạo cân."""
    u, v, R, H = x - 0.5, z - 0.5, ts["co"], ts["cao"]
    d = math.hypot(u, v)
    hinh = ts["hinh"]
    if hinh == "tron":
        return 0 if d > R else max(1, round(H * math.sqrt(max(0, 1 - (d / R) ** 2)) + 1.2))
    if hinh == "vuong":
        if max(abs(u), abs(v)) > R:
            return 0
        a = max(u, v) + R  # bốn bậc cùng dồn về góc tây bắc: nhìn từ đông nam là một cầu thang khổng lồ
        return H if a <= 11 else 15 if a <= 19 else 10 if a <= 27 else 5
    if hinh == "dai":  # gò dài: đầu tây cao và to, đầu đông thấp và thon
        t = (u + R) / (2 * R)
        rong = 12.5 - 4.5 * t
        e = (u / R) ** 2 + (v / rong) ** 2
        return 0 if e > 1 else max(1, round((H - 3 * t) * (1 - e) ** 0.3 + 1.4))
    if hinh == "vong":  # vành đất quanh sân trũng
        trong = 8.0
        if d > R or d < trong:
            return 0
        a = (d - trong) / (R - trong)
        return max(1, round(H * math.sin(math.pi * (0.12 + 0.76 * a)) ** 0.6))
    if hinh == "kep":  # hai gò lệch nhau, gò tây cao, gò đông thấp, nối bằng cổ đất
        def vom(cx, cz, r, h):
            q = math.hypot(u - cx, v - cz) / r
            return 0 if q > 1 else h * math.sqrt(1 - q * q) + 1.5
        co_dat = 6 if -9 <= u <= 13 and abs(v - 0.45 * u) < 4.5 else 0
        return round(max(vom(-8.5, -3, 13.5, H), vom(12, 6, 10.5, H * 0.6), co_dat))
    if hinh == "chu_thap":  # nền thấp hình chữ thập, lõi nhô một bậc
        if min(abs(u), abs(v)) > 7 or max(abs(u), abs(v)) > R:
            return 0
        return H + 3 if max(abs(u), abs(v)) <= 6 else H - (1 if max(abs(u), abs(v)) > R - 3 else 0)
    # cum: một gò nhọn ở giữa và vòng gò con
    ra = 0 if d > R else round((H - 5) * max(0, 1 - d / R) ** 0.8 + 6)
    for g in VE_TINH:
        q = math.hypot(u - 18 * math.cos(math.radians(g)), v - 18 * math.sin(math.radians(g))) / 4.8
        if q <= 1:
            ra = max(ra, round(6 * math.sqrt(1 - q * q) + 1))
    return ra


def o_me(c):
    """Bốn cột khối của một ô mê đạo."""
    return [(3 * c[0] + a, 3 * c[1] + b) for a in (0, 1) for b in (0, 1)]


def khe(a, b):
    """Hai cột khối của vách ngăn giữa hai ô kề nhau."""
    (i, j), (p, q) = sorted((a, b))
    return [(3 * i + 2, 3 * j + t) for t in (0, 1)] if p > i else [(3 * i + t, 3 * j + 2) for t in (0, 1)]


def noi_me(ts, o, r, phong):
    """Cây khung trên lưới ô; thứ tự ưu tiên cạnh quyết định sơ đồ. Trả tập cạnh đã mở."""
    cha = {c: c for c in o}

    def goc(c):
        while cha[c] != c:
            cha[c] = cha[cha[c]]
            c = cha[c]
        return c

    canh = [(c, k) for c in sorted(o) for k in ((c[0] + 1, c[1]), (c[0], c[1] + 1)) if k in o]
    vong = lambda c: max(abs(c[0] + 0.5 - 0.5), abs(c[1] + 0.5 - 0.5)) // 1.5

    def uu_tien(e):
        a, b = e
        x = r.random()
        ngang = a[1] == b[1]
        if a in phong and b in phong:
            return -1.0
        me = ts["me"]
        if me == "vong":  # hành lang đồng tâm, mỗi vòng thông vòng kế ít chỗ
            return x if vong(a) == vong(b) else 1 + x
        if me == "ngang":  # hành lang chạy ngang như ruột gà
            return x if ngang else 1 + x
        if me == "doc":
            return 1 + x if ngang else x
        if me == "xuong_ca":  # một sống giữa, các nhánh cụt hai bên
            if ngang and a[1] == 0:
                return 0.0
            return 1 + x if ngang else x
        if me == "toa":  # nhánh toả từ tâm ra bốn cánh
            huong_tam = abs(a[0] - b[0]) * (abs(a[0]) >= abs(a[1])) + abs(a[1] - b[1]) * (abs(a[1]) > abs(a[0]))
            return x if huong_tam else 1 + x
        return x

    ra = set()
    them = []
    for a, b in sorted(canh, key=uu_tien):
        if goc(a) != goc(b):
            cha[goc(a)] = goc(b)
            ra.add((a, b))
        elif a in phong and b in phong:
            ra.add((a, b))
        else:
            them.append((a, b))
    ra.update(r.sample(them, min(len(them), max(2, len(o) // 14))))  # vài vòng lặp làm lối tắt
    return ra


def rai(ung, so, da=()):
    """Chọn `so` ô cách nhau xa nhất, tránh các ô trong da."""
    ung = sorted(c for c in ung if c not in da)
    ra, moc = [], list(da)
    while ung and len(ra) < so:
        c = max(ung, key=lambda c: (min((math.dist(c, m) for m in moc), default=abs(c[0]) + abs(c[1])), c))
        ung.remove(c)
        ra.append(c)
        moc.append(c)
    return ra


def dung(ts, vung, r):
    k = Khuon(vung, r)
    cot = {}
    for x in range(-30, 31):
        for z in range(-30, 31):
            h = cao_go(ts, x, z)
            if h:
                cot[x, z] = h
    zcuoi = max(z for _, z in cot)

    # B. Nền và thân gò. Chân gò kè đá, phần trên phủ theo vai "phu"; trên mỗi cột ghi ba lớp không khí để sườn đồi không lấn hình.
    for (x, z), h in cot.items():
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            vai = "tuong" if y <= 2 or y < h - 1 else ts["phu"]
            if ts["hinh"] == "vuong" and y == h and min(cot.get((x + 1, z), 0), cot.get((x, z + 1), 0), cot.get((x - 1, z), 0), cot.get((x, z - 1), 0)) < h:
                vai = "cot"  # gờ gỗ ở mép bậc: từ xa đếm được đủ bốn bậc
            k.dat((x, y, z), vai)
        k.khoet((x, h + 1, z), (x, h + 3, z))

    # C. Ô mê đạo: ô và một lớp vách quanh nó phải nằm dưới trần gò.
    o = set()
    for i in range(-11, 11):
        for j in range(-11, 11):
            if all(cot.get((3 * i + a, 3 * j + b), 0) >= TRAN + 1 for a in range(-1, 3) for b in range(-1, 3)):
                o.add((i, j))
    pi, pj = ts["phong"]
    phong = {(pi + a, pj + b) for a in range(ts["phong_co"]) for b in range(ts["phong_co"])}
    o |= {c for c in phong if all(p in cot for p in o_me(c))}
    mo = noi_me(ts, o, r, phong)
    goc = max((c for c in o if c[0] == 0), key=lambda c: c[1])

    # chỉ giữ phần liền với ô cửa: hình gò có chỗ thắt thì phần rời bỏ đặc
    ke = {c: [] for c in o}
    for a, b in mo:
        ke[a].append(b)
        ke[b].append(a)
    truoc, hang = {goc: None}, [goc]
    for c in hang:
        for n in ke[c]:
            if n not in truoc:
                truoc[n] = c
                hang.append(n)
    o = set(truoc)
    mo = {(a, b) for a, b in mo if a in o}
    for c in o:
        for x, z in o_me(c):
            k.khoet((x, 1, z), (x, TRAN - 1, z))
    for a, b in mo:
        for x, z in khe(a, b):
            k.khoet((x, 1, z), (x, TRAN - 1, z))
    that = phong & o
    xs = [3 * i + t for i, _ in that for t in (0, 1)]
    zs = [3 * j + t for _, j in that for t in (0, 1)]
    for x in range(min(xs), max(xs) + 1):  # mộ thất: phá cả cột vách ở giữa
        for z in range(min(zs), max(zs) + 1):
            k.khoet((x, 1, z), (x, TRAN - 1, z))
            k.dat((x, 0, z), "nhan" if (x + z) % 3 == 0 else "san")

    # lối vào phía nam
    zgoc = 3 * goc[1] + 1
    zmat = max(z for z in range(zgoc, zcuoi + 1) if all(cot.get((x, z), 0) >= TRAN for x in (-1, 0, 1, 2)) or z == zgoc)
    for z in range(zgoc + 1, zcuoi + 1):
        for x in (0, 1):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, TRAN - 1, z))
            if z > zmat:
                k.khoet((x, TRAN, z), (x, TRAN + 3, z))
        for x in (-1, 2):
            k.dat((x, 0, z), "san")
            for y in range(1, 3 if z > zmat else TRAN + 1):
                k.dat((x, y, z), "cot" if (zcuoi - z) % 3 == 0 else "tuong")

    # lỗ sập bên hông: đi thẳng từ ngoài vào giữa mê đạo
    huong, hang_o = ts["sap"]
    dau = 1 if huong == "east" else -1
    ds = [c for c in o if c[1] == hang_o]
    if not ds:
        raise ValueError(f"hàng {hang_o} không có ô mê đạo nào")
    mep = max(ds, key=lambda c: c[0] * dau)
    x = 3 * mep[0] + (1 if dau > 0 else 0)
    zz = (3 * hang_o, 3 * hang_o + 1)
    x += dau
    while any((x, z) in cot for z in zz):
        for z in zz:
            if (x, z) in cot:
                cao_lo = TRAN - 1 if k.hat(x, z, 11) < 0.6 else TRAN
                k.khoet((x, 1, z), (x, cao_lo, z))
                k.dat((x, 0, z), "san")
        x += dau
    xmieng = x - dau

    # D. Làm cũ lớp vỏ; lõi từ trần trở xuống giữ nguyên để không lộ mê đạo.
    for (x, z) in cot:
        k.giu((x, 0, z), (x, TRAN, z))
    k.giu((-3, 0, zgoc), (4, TRAN + 4, zcuoi))
    k.lam_cu(("west", "north"), 0.35, 0.55)

    # E. Cửa đá: hai trụ, đà ngang dày, đèn đứng hai đầu đà.
    for x in (-2, -1, 2, 3):
        for y in range(1, TRAN + 1):
            if x in (-2, 3) or (x, y, zmat) not in k.o or not k.co((x, y, zmat)):
                k.dat((x, y, zmat), "cot")
        k.dat((x, 0, zmat), "san")
    for x in range(-2, 4):
        k.dat((x, TRAN, zmat), "nhan" if x in (0, 1) else "cot")
        k.khoet((x, TRAN + 1, zmat), (x, TRAN + 2, zmat))
    for x in (-2, 3):
        k.dat((x, TRAN + 1, zmat), "cot")
        k.den((x, TRAN + 2, zmat))
    for x in (0, 1):
        k.dat((x, TRAN + 1, zmat), "nhan")

    def dinh(x, z):
        y = max(cot.get((x, z), 0), 0) + 3
        while y > 0 and not k.co((x, y, z)):
            y -= 1
        return y

    def da_dung(x, z, cao, den=False):
        if (x, z) not in cot:
            return
        y0 = dinh(x, z)
        for y in range(y0 + 1, y0 + cao + 1):
            k.dat((x, y, z), "cot")
        k.dat((x, y0 + cao + 1, z), "nhan")
        if den:
            k.den((x, y0 + cao + 2, z))

    R = ts["co"]
    hinh = ts["hinh"]
    if hinh == "tron":  # vòng tám trụ khổng lồ đứng quanh vai gò, dầm nối thành vành, giữa treo quả chuông câm
        dinh_tru = 21
        tru = [(round(0.5 + (R - 1.5) * math.cos(math.radians(22.5 + 45 * i))), round(0.5 + (R - 1.5) * math.sin(math.radians(22.5 + 45 * i)))) for i in range(8)]
        for i, (x, z) in enumerate(tru):
            for a in (-1, 0, 1):
                for b in (-1, 0, 1):
                    if (x + a, z + b) not in cot:
                        k.dat((x + a, 0, z + b), "san")
                    for y in range(1, dinh_tru):
                        if y < 12 or abs(a) + abs(b) < 2:
                            k.dat((x + a, y, z + b), "cot" if abs(a) + abs(b) == 2 or y % 7 == 0 else "tuong")
                    k.dat((x + a, dinh_tru + 2, z + b), "mai")
            k.dat((x, dinh_tru + 3, z), "nhan")
            k.den((x, dinh_tru + 4, z))
            x1, z1 = tru[(i + 1) % 8]
            for t in range(41):  # dầm vành
                p, q = round(x + (x1 - x) * t / 40), round(z + (z1 - z) * t / 40)
                for y in (dinh_tru, dinh_tru + 1):
                    k.dat((p, y, q), "mai")
                    k.dat((p + 1, y, q), "mai")
        for i in range(4):  # bốn dầm bắc chéo qua đỉnh, chỗ gặp nhau đeo chuông
            (x, z), (x1, z1) = tru[i], tru[i + 4]
            for t in range(81):
                p, q = round(x + (x1 - x) * t / 80), round(z + (z1 - z) * t / 80)
                k.dat((p, dinh_tru + 1, q), "cot")
                k.dat((p, dinh_tru + 2, q), "mai")
                k.dat((p + 1, dinh_tru + 1, q), "cot")
        k.dia((0, dinh_tru + 2, 0), 3.5, "nhan")
        k.dia((0, dinh_tru + 3, 0), 2.3, "mai")
        k.dat((0, dinh_tru + 4, 0), "nhan")
        k.den((0, dinh_tru + 5, 0))
        for y, r_ngoai in zip(range(dinh_tru, 11, -1), (1.5, 2.5, 3.3, 3.6, 3.9, 4.1, 4.4, 5.2, 5.9)):  # thân chuông loe miệng, ruột rỗng
            for x in range(-6, 7):
                for z in range(-6, 7):
                    d = math.hypot(x, z)
                    if d <= r_ngoai and (d > r_ngoai - 1.5 or y >= dinh_tru - 1):
                        k.dat((x, y, z), "waxed_exposed_cut_copper" if y in (13, 17) else "waxed_cut_copper")
        for y in range(14, dinh_tru - 1):  # lưỡi chuông quấn giẻ
            k.dat((0, y, 0), "iron_chain[axis=y]" if y > 16 else "white_wool")
    elif hinh == "vuong":  # bốn cọc buộc thuyền ở bốn góc, miếu nhỏ trên bậc cao nhất
        for x in (-R + 3, R - 2):
            for z in (-R + 3, R - 2):
                da_dung(x, z, 9, True)
        y, m = ts["cao"], -R + 7
        for x in (m - 3, m + 4):
            for z in (m - 3, m + 4):
                k.cot(x, z, y + 1, y + 5)
        for x in range(m - 2, m + 4):
            k.dat((x, y + 1, m - 3), "tuong")
            k.dat((x, y + 2, m - 3), "tuong")
        for x in range(m - 3, m + 5):
            for z in range(m - 3, m + 5):
                k.khoet((x, y + 1, z), (x, y + 5, z)) if (x, y + 1, z) not in k.o else None
        k.mai_doc((m - 5, 0, m - 5), (m + 6, 0, m + 6), y + 6, "x")
        for x in (m - 3, m + 4):  # hai xà ngang đỡ mái
            for z in range(m - 4, m + 6):
                k.dat((x, y + 6, z), "cot")
    elif hinh == "dai":  # hàng phiến đá khổng lồ dựng dọc sống gò như vây lưng, cao dần về đầu tây
        for i, x in enumerate(range(-R + 3, R - 2, 5)):
            cao_da = 21 - round(i * 1.9)
            nua = 5 if i < 3 else 4 if i < 6 else 3 if i < 8 else 2
            for v in range(-nua, nua + 1):
                y0 = dinh(x, v)
                for a in (0, 1):
                    dinh_da = cot.get((x, 0), 0) + cao_da - max(0, abs(v) - nua + 2) * 2 - (k.hat(x, v, 61) < 0.3)
                    for y in range(min(y0, dinh(x + a, v)) + 1, dinh_da + 1):
                        k.dat((x + a, y, v), "nhan" if y == dinh_da - 3 and abs(v) < nua - 1 and i < 8 else "cot" if abs(v) == nua else "tuong")
    elif hinh == "vong":  # tháp đá giữa sân trũng
        for x in range(-4, 6):
            for z in range(-4, 6):
                d = math.hypot(x - 0.5, z - 0.5)
                if d <= 4.6:
                    k.dat((x, 0, z), "nhan")
                    k.dat((x, 1, z), "san" if d > 3 else "tuong")
        for y in range(2, 26):
            w = 2 if y < 10 else 1 if y < 20 else 0
            for x in range(-w, w + 2) if w else (0, 1):
                for z in range(-w, w + 2) if w else (0, 1):
                    k.dat((x, y, z), "cot" if (x in (-w, w + 1) and z in (-w, w + 1)) or y % 7 == 0 else "tuong")
        k.dat((0, 26, 0), "nhan")
        k.dat((0, 27, 0), "sang")
        for x, z in ((-7, 1), (7, 1), (1, -7), (-5, -5), (6, -5)):
            k.dat((x, 0, z), "sang")
    elif hinh == "kep":  # một trụ trên đỉnh mỗi gò
        da_dung(-8, -3, 6, True)
        da_dung(12, 6, 3, True)
        for g in range(0, 360, 60):
            da_dung(round(-8 + 8 * math.cos(math.radians(g))), round(-2.5 + 8 * math.sin(math.radians(g))), 1)
    elif hinh == "chu_thap":  # tháp canh ở đầu ba cánh và chóp giữa
        for bx, bz in ((-R + 1, -2), (-R + 1, 3), (R - 1, -2), (R - 1, 3), (-2, -R + 1), (3, -R + 1)):
            da_dung(bx, bz, 9, True)
        for x in range(-2, 4):
            for z in range(-2, 4):
                for y in range(ts["cao"] + 4, ts["cao"] + 4 + max(1, 4 - int(max(abs(x - 0.5), abs(z - 0.5))) * 2)):
                    k.dat((x, y, z), "mai")
    else:  # cụm: gò con nào cũng có bia đầu mộ, đỉnh gò chính có đá nhọn
        for g in VE_TINH:
            da_dung(round(0.5 + 18 * math.cos(math.radians(g))), round(0.5 + 18 * math.sin(math.radians(g))), 2)
        da_dung(0, 0, 5, True)

    # đường sống nối gò con với gò chính để không mảnh nào đứng rời
    if hinh == "cum":
        for g in VE_TINH:
            for t in range(R - 2, 15):
                x, z = round(0.5 + t * math.cos(math.radians(g))), round(0.5 + t * math.sin(math.radians(g)))
                for q in ((x, z), (x + 1, z)):
                    if q not in cot:
                        k.dat((q[0], 0, q[1]), "san")
                        k.dat((q[0], 1, q[1]), "tuong")

    # miệng lỗ sập: đèn hồn đứng hai bên để thấy từ ngoài
    for z in (zz[0] - 1, zz[1] + 1):
        x = xmieng
        while (x, z) not in cot and x != 0:
            x -= dau
        da_dung(x, z, 1, True)

    # Mốc và rương: ưu tiên ngõ cụt, rải xa nhau.
    bac = {c: sum(c in e for e in mo) for c in o}
    cut = [c for c in o if bac[c] == 1 and c != goc and c not in that and c != mep]
    tru = {goc, mep} | that
    xa = cut if len(cut) >= ts["so_be"] + ts["so_bia"] + ts["ruong"] else [c for c in o if c not in tru]
    nhom = ts["so_be"] if ts["so_be"] >= 4 else ts["so_bia"]
    diem = rai(xa, nhom)
    cho_ruong = rai(xa, ts["ruong"] - 1, [goc, *diem])[:ts["ruong"] - 1]

    # đèn: dày trên đường từ cửa tới mộ thất, thưa ở nhánh khác
    duong = []
    c = min(that, key=lambda c: abs(c[0] - goc[0]) + abs(c[1] - goc[1]))
    while c is not None:
        duong.append(c)
        c = truoc[c]
    den_o = set(duong[::-1][::2]) | {c for c in o - set(duong) - that if k.hat(c[0], c[1], 71) < 0.16}
    for c in sorted(den_o - that):
        k.den((3 * c[0] + 1, TRAN, 3 * c[1]), xich=1)
    for x, z in ((min(xs), min(zs)), (max(xs), min(zs)), (min(xs), max(zs)), (max(xs), max(zs))):
        k.den((x, TRAN, z), xich=1)
    for z in range(zgoc + 2, zmat, 4):
        k.den((0, TRAN, z), xich=1)

    # quan tài đá giữa mộ thất
    cx, cz = (min(xs) + max(xs)) // 2, (min(zs) + max(zs)) // 2
    for t in (-1, 0, 1):
        k.dat((cx + t, 1, min(zs)), "nhan")
        k.dat((cx + t, 2, min(zs)), f"{VAI[vung]['phien']}[type=bottom]")

    # rương đầu nằm ở mộ thất, cạnh quan tài
    k.ruong((min(xs), 1, min(zs)), ts["hang"], "south")
    for i, c in enumerate(cho_ruong):
        n = sorted(ke[c])[0]
        mat = huong_gan(n[0] - c[0], n[1] - c[1])
        sau = HUONG[NGUOC[mat]]
        x, z = 3 * c[0] + (1 if sau[0] > 0 else 0), 3 * c[1] + (1 if sau[2] > 0 else 0)
        k.ruong((x, 1, z), max(1, ts["hang"] - 1 - i), mat)

    ten_moc = "be" if ts["so_be"] >= 4 else "bia"
    for c in diem:
        x, z = 3 * c[0], 3 * c[1]
        if not k.co((x, 1, z)):
            k.dat((x, 0, z), "sang")
            k.moc(ten_moc, (x, 1, z))
        else:
            k.dat((x + 1, 0, z + 1), "sang")
            k.moc(ten_moc, (x + 1, 1, z + 1))

    if 0 < ts["so_be"] < 4:  # ổ quái, chỗ hiểm: mốc nằm trong mộ thất
        cho = [(cx, cz + 1), (max(xs), cz), (min(xs), cz)][: ts["so_be"]]
        for x, z in cho:
            k.dat((x, 0, z), "sang")
            k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, zcuoi))
    return k
