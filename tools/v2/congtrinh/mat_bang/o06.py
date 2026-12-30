"""o06 Đài Sấm: bệ cao hứng sét, cột ở các góc, bậc ngoài dẫn lên mặt đài, ruột đài là hầm có thang leo tắt.

Bảy biến thể khác nhau ở SƠ ĐỒ: hình bao của đài (vuông, bát giác, tam giác, chữ nhật, tròn, chữ thập, ngũ giác), số cột 3 tới 8,
kiểu đầu cột (chạc, vành, chụm, xà chuông, gãy, đổ, chóp), bậc một phía hay bốn phía, đài đặc, đài giật tầng hay đài đứng trên thân."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, huong_gan

#   hinh     hình bao mặt đài          r       bán kính mặt đài (tam giác: tới đỉnh; chữ nhật, chữ thập: nửa chiều dài)
#   cao      mặt đài cao mấy khối      tang    số tầng giật; than: bán kính thân đỡ dưới mặt đài (0: đài đặc tới đất)
#   bac      số phía có bậc (1: phía nam; 4: cả bốn phía)
#   so_cot   số cột                    cao_cot chiều cao cột tính từ mặt đài; dinh: kiểu đầu cột
#   so_be    số mốc "be"               hang    hạng rương tốt nhất
BIEN_THE = [
    {"hinh": "vuong", "r": 11, "cao": 9, "tang": 3, "than": 0, "bac": 4, "so_cot": 4, "cao_cot": 11, "dinh": "chac", "so_be": 4, "hang": 3},
    {"hinh": "bat_giac", "r": 16, "cao": 6, "tang": 1, "than": 0, "bac": 1, "so_cot": 8, "cao_cot": 11, "dinh": "vanh", "so_be": 4, "hang": 3},
    {"hinh": "tam_giac", "r": 22, "cao": 7, "tang": 1, "than": 0, "bac": 1, "so_cot": 3, "cao_cot": 28, "dinh": "chum", "so_be": 3, "hang": 2},
    {"hinh": "chu_nhat", "r": 17, "cao": 5, "tang": 1, "than": 0, "bac": 4, "so_cot": 6, "cao_cot": 9, "dinh": "xa", "so_be": 5, "hang": 2},
    {"hinh": "tron", "r": 9, "cao": 13, "tang": 1, "than": 6, "bac": 1, "so_cot": 5, "cao_cot": 14, "dinh": "gay", "so_be": 1, "hang": 4},
    {"hinh": "chu_thap", "r": 17, "cao": 5, "tang": 1, "than": 0, "bac": 4, "so_cot": 7, "cao_cot": 17, "dinh": "do", "so_be": 3, "hang": 2},
    {"hinh": "ngu_giac", "r": 14, "cao": 11, "tang": 2, "than": 0, "bac": 1, "so_cot": 5, "cao_cot": 23, "dinh": "chop", "so_be": 4, "hang": 4},
]
RONG_BAC = 2  # bậc rộng 5 ô: từ tâm bậc ra mỗi bên 2
PHIA = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}


def trong(hinh, x, z, r):
    """Ô (x, z) có nằm trong hình bao bán kính r không. Thuần toán."""
    if r <= 0:
        return False
    ax, az = abs(x), abs(z)
    if hinh == "vuong":
        return max(ax, az) <= r
    if hinh == "bat_giac":
        return max(ax, az, (ax + az) * 0.7071) <= r + 0.2
    if hinh == "tam_giac":  # một đỉnh quay về bắc, cạnh đáy ở nam
        return z <= r * 0.5 and 0.866 * ax - 0.5 * z <= r * 0.5 + 0.2
    if hinh == "chu_nhat":
        return ax <= r and az <= round(r * 0.47)
    if hinh == "chu_thap":
        ngang = round(r * 0.36)
        return (ax <= ngang and az <= r) or (az <= ngang and ax <= r)
    if hinh == "ngu_giac":  # cạnh đáy ở nam
        return all(x * math.cos(a) + z * math.sin(a) <= r * 0.809 + 0.3 for a in (math.radians(90 + 72 * i) for i in range(5)))
    return math.hypot(x, z) <= r + 0.3


def mep(hinh, r, phia):
    """Đi từ tâm theo một phía, ô cuối cùng còn trên mặt đài."""
    dx, dz = PHIA[phia]
    t = 0
    while trong(hinh, dx * (t + 1), dz * (t + 1), r):
        t += 1
    return t


def cho_cot(ts):
    """Chân các cột, đều nằm ở góc của hình bao và tránh đường bậc."""
    hinh, r, n = ts["hinh"], ts["r"], ts["so_cot"]
    if hinh == "chu_nhat":
        z = round(r * 0.47) - 1
        return [(x, s * z) for x in (-(r - 2), -6, r - 2) for s in (-1, 1)] if n == 6 else []
    if hinh == "chu_thap":
        a, b = round(r * 0.36) - 1, r - 2
        return [(-a, -b), (a, -b), (b, -a), (b, a), (a, b), (-a, b), (-b, a), (-b, -a)][:n]
    goc = {"vuong": 45, "bat_giac": 22.5, "tam_giac": 270, "tron": 234, "ngu_giac": 270 + 0}[hinh]
    if hinh == "vuong":
        t = (r - 2) * math.sqrt(2)
    else:
        t = {"bat_giac": r - 1.5, "tam_giac": r - 4, "tron": r - 1.5, "ngu_giac": r - 2}[hinh]
    return [(round(math.cos(math.radians(goc + 360 * i / n)) * t), round(math.sin(math.radians(goc + 360 * i / n)) * t)) for i in range(n)]


def doan(a, b):
    """Đường ô nối hai điểm ngang, ô sau luôn kề mặt ô trước."""
    (x, z), (x1, z1) = a, b
    ra = [(x, z)]
    nx, nz = abs(x1 - x), abs(z1 - z)
    ix = iz = 0
    while ix < nx or iz < nz:
        if iz >= nz or ix < nx and (ix + 0.5) / nx <= (iz + 0.5) / nz:
            x += 1 if x1 > x else -1
            ix += 1
        else:
            z += 1 if z1 > z else -1
            iz += 1
        ra.append((x, z))
    return ra


def than_cot(k, x, z, y0, y1, to=1):
    """Cột vuông (2to+1) có đai nhấn mỗi 5 lớp; to = 1 thì bốn cạnh đứng là gỗ hoặc đá cột, giữa là tường."""
    for y in range(y0, y1 + 1):
        dai = (y - y0) % 6 == 5
        for dx in range(-to, to + 1):
            for dz in range(-to, to + 1):
                goc = abs(dx) == to and abs(dz) == to
                k.dat((x + dx, y, z + dz), "nhan" if dai else "cot" if goc else "tuong")


def cot_thu_loi(k, p, so=1):
    """Cột thu lôi đồng dựng trên đỉnh, p là ô đầu tiên bên trên khối đỡ."""
    for i in range(so):
        k.dat((p[0], p[1] + i, p[2]), "waxed_lightning_rod[facing=up]" if i == so - 1 else "iron_chain[axis=y]")


def dau_cot(k, ts, cot):
    """Dựng cột và phần nối trên đầu cột theo kiểu "dinh". -> đỉnh của từng cột."""
    H, h, kieu = ts["cao"], ts["cao_cot"], ts["dinh"]
    dinh = []
    if kieu == "chum":  # ba chân cong dần vào tâm, gặp nhau thành mũi nhọn
        ngon = H + h
        for x, z in cot:
            for y in range(1, ngon + 1):
                t = max(0, y - H - 2) / max(1, h - 2)
                cx, cz = round(x * (1 - t ** 1.7)), round(z * (1 - t ** 1.7))
                to = 2 if y <= H + 3 else 1
                for dx in range(-to, to + 1):
                    for dz in range(-to, to + 1):
                        if abs(dx) + abs(dz) <= to:
                            k.dat((cx + dx, y, cz + dz), "nhan" if y % 7 == 0 else "cot")
        for y in range(ngon - 2, ngon + 4):
            k.dat((0, y, 0), "nhan" if y > ngon else "cot")
        cot_thu_loi(k, (0, ngon + 4, 0), 4)
        for y in range(H + h - 9, H + h - 6):
            k.dat((0, y, 0), "sang" if y == H + h - 9 else "iron_chain[axis=y]")
        for y in range(H + h - 6, ngon - 2):
            k.dat((0, y, 0), "iron_chain[axis=y]")
        return []
    for i, (x, z) in enumerate(cot):
        cao = h
        if kieu == "gay":
            cao = (h, h - 9, h - 3, h - 11, h - 6)[i % 5]
        elif kieu == "do":
            cao = (h, 3, h - 6, h - 2, 5, h - 9, 2)[i % 7]
        y1 = H + cao
        than_cot(k, x, z, 1, y1, 0 if kieu == "xa" else 1)
        dinh.append((x, y1, z))
        if kieu == "chac":  # đầu cột xoè hai sừng, giữa là cột thu lôi
            k.hop((x - 2, y1 + 1, z - 2), (x + 2, y1 + 1, z + 2), "cot")
            sx, sz = (1 if x > 0 else -1), (1 if z > 0 else -1)
            for dx, dz in ((sx, -sz), (-sx, sz)):
                k.hop((x + 2 * dx, y1 + 2, z + 2 * dz), (x + 2 * dx, y1 + 4, z + 2 * dz), "cot")
                cot_thu_loi(k, (x + 2 * dx, y1 + 5, z + 2 * dz))
            k.dat((x, y1 + 2, z), "sang")
            cot_thu_loi(k, (x, y1 + 3, z), 4)
        elif kieu == "vanh":
            k.hop((x - 1, y1 + 1, z - 1), (x + 1, y1 + 2, z + 1), "nhan")
            cot_thu_loi(k, (x, y1 + 3, z), 2)
        elif kieu == "xa":
            k.dat((x, y1 + 1, z), "nhan")
            k.den((x, y1 + 2, z))
        elif kieu == "gay":
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    if k.hat(x + dx, z + dz, 81) < 0.5:
                        k.dat((x + dx, y1 + 1, z + dz), "tuong")
            if cao == h:
                k.hop((x, y1 + 1, z), (x, y1 + 2, z), "nhan")
                cot_thu_loi(k, (x, y1 + 3, z), 3)
        elif kieu == "do" and cao > 8:
            k.hop((x - 2, y1 + 1, z - 2), (x + 2, y1 + 1, z + 2), "nhan")
            cot_thu_loi(k, (x, y1 + 2, z), 2 if cao < h else 4)
        elif kieu == "chop":  # chóp đồng nhọn dần
            k.hop((x - 2, y1 + 1, z - 2), (x + 2, y1 + 1, z + 2), "cot")
            k.mai_non((x, y1 + 2, z), 2.6, 7)
            cot_thu_loi(k, (x, y1 + 9, z), 3)
    if kieu == "vanh":  # vành đồng liền trên đầu tám cột, treo đèn giữa mỗi nhịp
        y = H + h + 1
        for i, a in enumerate(cot):
            b = cot[(i + 1) % len(cot)]
            d = doan(a, b)
            for x, z in d:
                k.dat((x, y, z), "mai")
                k.dat((x, y + 1, z), "cot")
                k.giu_o.add((x, y, z))
                k.giu_o.add((x, y + 1, z))
            x, z = d[len(d) // 2]
            k.den((x, y, z), xich=3)
    if kieu == "xa":  # hai xà dọc, ba xà ngang đeo chuông
        y = H + h + 1
        for s in (-1, 1):
            hang = sorted(p for p in cot if p[1] * s > 0)
            z = hang[0][1]
            k.hop((hang[0][0], y, z), (hang[-1][0], y, z), "cot")
            k.hop((hang[0][0] + 2, y + 1, z), (hang[-1][0] - 2, y + 1, z), "mai")
        z = cot_z = max(p[1] for p in cot)
        for x in sorted({p[0] for p in cot}):
            k.hop((x, y, -cot_z), (x, y, z), "cot")
            k.dat((x, y - 1, 0), "bell[attachment=ceiling,facing=north]")
    return dinh


def mat_dai(k, ts, o_dai):
    """Đổ khối đài theo tầng hoặc theo thân đỡ, rồi ghi không khí trên mặt đài và quanh chân."""
    hinh, r, H, tang, than = ts["hinh"], ts["r"], ts["cao"], ts["tang"], ts["than"]
    cao_tang = H // tang

    def ban_kinh(y):
        if than:
            return r - max(0, H - 1 - y) if H - y <= 3 else than
        return r + 2 * (tang - 1 - min(tang - 1, max(0, y - 1) // max(1, cao_tang)))

    R = ban_kinh(1) if not than else r
    for x in range(-R - 2, R + 3):
        for z in range(-R - 2, R + 3):
            if any(trong(hinh, x + a, z + b, R) for a in (-2, 0, 2) for b in (-2, 0, 2)):
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, H + 5, z))
    for y in range(1, H + 1):
        rr = ban_kinh(y)
        for x in range(-rr - 1, rr + 2):
            for z in range(-rr - 1, rr + 2):
                if not trong(hinh, x, z, rr):
                    continue
                vien = not all(trong(hinh, x + a, z + b, rr) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                len_tang = y == H or ban_kinh(y + 1) < rr and not than
                k.dat((x, y, z), "cot" if vien and (len_tang or y == 1) else "san" if len_tang else "tuong")
                if y == H:
                    o_dai.add((x, z))
    return ban_kinh


def hoa_van(k, ts, o_dai):
    """Vòng lát và dải sáng trên mặt đài dẫn mắt từ bậc vào giữa."""
    H, hinh, r = ts["cao"], ts["hinh"], ts["r"]
    for x, z in o_dai:
        if trong(hinh, x, z, r * 0.55) and not trong(hinh, x, z, r * 0.55 - 1):
            k.dat((x, H, z), "nhan")
    for z in range(2, mep(hinh, r, "south"), 3):
        k.dat((0, H, z), "sang")
    for x, z in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
        k.dat((x, H, z), "sang" if (x, z) == (0, 0) else "nhan")


def bac_ngoai(k, ts, ban_kinh):
    """Bậc rộng 5 ô từ đất lên mặt đài. -> ô ngưỡng cửa ở chân bậc phía nam."""
    hinh, r, H = ts["hinh"], ts["r"], ts["cao"]
    phia = ("south",) if ts["bac"] == 1 else ("south", "north", "east", "west")
    cua = None
    for h in phia:
        dx, dz = PHIA[h]
        e = mep(hinh, r, h)
        vao = NGUOC[h]
        ix, _, iz = HUONG[vao]
        # thang() trải bề rộng theo (-iz, ix), nên lùi ô đầu về mép bên kia cho bậc cân giữa trục
        x0, z0 = dx * (e + H) + iz * RONG_BAC, dz * (e + H) - ix * RONG_BAC
        for t in range(e + 1, e + H + 2):
            for v in range(-RONG_BAC - 1, RONG_BAC + 2):
                x, z = dx * t + dz * v, dz * t + dx * v
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, H + 4, z))
        k.thang((x0, 1, z0), vao, H, 2 * RONG_BAC + 1)
        for i in range(H):  # tay vịn hai bên, cứ bốn bậc một đèn
            t = e + H - i
            for v in (-RONG_BAC - 1, RONG_BAC + 1):
                x, z = dx * t + dz * v, dz * t + dx * v
                k.hop((x, 1, z), (x, i + 1, z), "tuong")
                k.dat((x, i + 2, z), "rao")
                if i % 4 == 0:
                    k.den((x, i + 3, z))
        k.giu((dx * (e + 1) - abs(dz) * 3, 0, dz * (e + 1) - abs(dx) * 3), (dx * (e + H + 1) + abs(dz) * 3, H + 2, dz * (e + H + 1) + abs(dx) * 3))
        if h == "south":
            cua = (0, 1, e + H + 1)
    return cua


def ham(k, ts, ban_kinh):
    """Hầm trong ruột đài: cửa vòm ở mặt đất, thang leo tắt lên mặt đài, đèn treo, đồ cất. -> (bán kính hầm, ô chân thang)."""
    hinh, r, H, than = ts["hinh"], ts["r"], ts["cao"], ts["than"]
    rh = than - 2 if than else {"tam_giac": r - 6, "chu_thap": r - 3}.get(hinh, r - 3)
    tran = min(H - 2, 5)  # trần hầm cao nhất 5 ô, phần trên để đặc
    o_ham = [(x, z) for x in range(-r - 6, r + 7) for z in range(-r - 6, r + 7)
             if trong(hinh, x, z, rh) and (hinh != "chu_thap" or all(trong(hinh, x + a, z + b, r) for a in (-2, 2) for b in (-2, 2)))]
    for x, z in o_ham:
        k.khoet((x, 1, z), (x, tran, z))
    co = set(o_ham)
    # cửa vòm: phía không có bậc thì mở giữa, phía có bậc thì mở lệch sang hai bên
    phia = ("north", "east", "west") if ts["bac"] == 1 else NGANG
    for h in phia:
        dx, dz = PHIA[h]
        lech = 0 if ts["bac"] == 1 else RONG_BAC + 3
        for v in {-lech, lech}:
            trong_ham = [t for t in range(0, r + 8) if (dx * t + dz * v, dz * t + dx * v) in co]
            if not trong_ham:
                continue
            t = max(trong_ham) + 1
            while t <= r + 8 and any(k.co((dx * t + dz * w, 1, dz * t + dx * w)) for w in (-1, 0, 1)):
                for w in (-1, 0, 1):
                    k.khoet((dx * t + dz * w, 1, dz * t + dx * w), (dx * t + dz * w, 3 if w == 0 else 2, dz * t + dx * w))
                t += 1
    # thang leo tắt: trụ đá làm lưng, thang quay mặt nam, chui lên mặt đài
    zl = -max(2, min(rh - 1, 5))
    k.hop((3, 1, zl - 1), (3, H, zl - 1), "cot")
    k.khoet((3, H + 1, zl), (3, H + 3, zl))
    k.thang_leo((3, 1, zl), H, "south")
    for x, z in ((-2, 2), (2, -2), (-2, -2)):
        if (x, z) in co:
            k.den((x, tran + 1, z), xich=1)
    # đồ cất nằm sát vách: thùng, khối đổ, đủ để núp
    n = 0
    for x, z in sorted(co, key=lambda p: k.hat(p[0], p[1], 82)):
        sat = sum((x + a, z + b) not in co for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if sat >= 1 and abs(x) > 2 and abs(z) > 2 and k.co((x, 0, z)) and n < 7 and all(k.co((x + a, 1, z + b)) or (x + a, z + b) in co for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            k.dat((x, 1, z), "trang_tri")
            n += 1
    return rh


def o_be(ts):
    """Chỗ đặt mốc "be" trên mặt đài."""
    hinh, r, n = ts["hinh"], ts["r"], ts["so_be"]
    if n == 1:
        return [(0, 0)]
    if hinh == "chu_nhat":
        return [(-11, 0), (-6, 3), (0, -3), (6, 3), (11, 0)][:n]
    if hinh == "chu_thap":
        return [(0, 0), (-10, 0), (10, 0)][:n]
    if hinh == "tam_giac":
        return [(0, -9), (-7, 5), (7, 5)][:n]
    t = {"vuong": 8, "bat_giac": 9, "ngu_giac": 8}.get(hinh, r - 4)
    goc = 270 if hinh == "ngu_giac" else 45
    return [(round(math.cos(math.radians(goc + 360 * i / n)) * t * (1 if hinh != "vuong" else 0.95)), round(math.sin(math.radians(goc + 360 * i / n)) * t)) for i in range(n)]


def dung(ts, vung, r):
    k = Khuon(vung, r)
    hinh, R, H, hang = ts["hinh"], ts["r"], ts["cao"], ts["hang"]
    o_dai = set()

    ban_kinh = mat_dai(k, ts, o_dai)
    hoa_van(k, ts, o_dai)
    cot = cho_cot(ts)
    dau_cot(k, ts, cot)

    if ts["dinh"] == "do":  # một cột đã đổ, thân nằm vắt ngang góc khuyết ngoài đài
        for i in range(11):  # thân ba khối nằm chéo, đứt một khúc, chóp văng ở cuối
            x, z = 7 + i, 7 + i
            for v in (-1, 0, 1):
                k.dat((x + v, 0, z - v), "san")
                if i != 6:
                    k.khoet((x + v, 1, z - v), (x + v, 4, z - v))
                    k.hop((x + v, 1, z - v), (x + v, 2 if v == 0 else 1, z - v), "nhan" if i % 5 == 4 else "cot")
                    k.dat((x + v + 1, 1, z - v), "tuong")
        k.hop((17, 1, 15), (19, 1, 19), "nhan")
        k.hop((15, 1, 19), (19, 1, 19), "nhan")
        k.dong_vun((-11, 1, -11), 4, 3)
        k.dong_vun((12, 1, -10), 3, 2)

    ham(k, ts, ban_kinh)

    if ts["than"]:  # gân đỡ quanh thân đài cao: tám trụ ốp xoè chân
        for i in range(8):
            g = math.radians(22.5 + 45 * i)
            for y in range(1, H - 2):
                t = ts["than"] + (2 if y <= 2 else 1 if y <= 5 else 0.6)
                x, z = round(math.cos(g) * t), round(math.sin(g) * t)
                k.hop((x, y, z), (x, y, z), "cot")
                k.dat((round(math.cos(g) * (t - 1)), y, round(math.sin(g) * (t - 1))), "tuong")
    elif H >= 7:  # ô cửa mù chạy quanh mặt đài: có bóng đổ thì nhìn xa không thành một cục đặc
        rr = ban_kinh(H - 1)
        for x, z in sorted(o_dai):
            if (x + z) % 4 == 0 and abs(x) > 3 and abs(z) > 3 and trong(hinh, x, z, rr):
                for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if not trong(hinh, x + a, z + b, rr):
                        k.khoet((x, H - 3, z), (x, H - 2, z))
                        k.dat((x - a, H - 3, z - b), "sang" if (x * z) % 3 == 0 else "tuong")

    gio = "west" if ts["dinh"] in ("gay", "do") else "north"
    muc = {"gay": 0.55, "do": 0.6, "chac": 0.35}.get(ts["dinh"], 0.2)
    k.giu((-4, H, -4), (4, H, 4))
    k.lam_cu(gio, muc, 0.6 if vung in ("rung_dam", "phe_tich", "bai_trieu") else 0.2)

    cua = bac_ngoai(k, ts, ban_kinh)

    # lan can quanh mép đài, chừa miệng bậc; cách quãng có đèn
    ria = sorted((p for p in o_dai if any((p[0] + a, p[1] + b) not in o_dai for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))), key=lambda p: math.atan2(p[1], p[0]))
    for i, (x, z) in enumerate(ria):
        mieng = min(abs(x), abs(z)) <= RONG_BAC + 1 and (ts["bac"] == 4 or z > 0 and abs(x) <= RONG_BAC + 1)
        if mieng or k.co((x, H + 1, z)) or not k.dac((x, H, z)):
            continue
        if ts["dinh"] in ("gay", "do") and k.hat(x // 2, z // 2, 83) < 0.4:
            continue
        k.dat((x, H + 1, z), "rao")
        if i % 11 == 5:
            k.den((x, H + 2, z))

    # chỗ núp trên đài: mảng tường thấp chắn đòn bắn thẳng, đặt giữa hai bệ
    be = o_be(ts)
    nup = {"vuong": [(-6, 0), (6, 0)], "bat_giac": [(-10, 0), (10, 0), (0, -10)], "tam_giac": [(-4, -3), (4, -3)], "chu_nhat": [(-9, -3), (9, -3)],
           "tron": [(-4, -1), (4, -1)], "chu_thap": [(0, -9), (-3, 3)], "ngu_giac": [(-6, 3), (6, 3)]}[hinh]
    for x, z in nup:
        doc = abs(x) > abs(z)
        for v in (-1, 0, 1):
            p = (x, H + 1, z + v) if doc else (x + v, H + 1, z)
            if k.dac((p[0], H, p[2])) and not k.co(p):
                k.hop(p, (p[0], H + (2 if v == 0 else 1), p[2]), "tuong")

    for x, z in be:
        k.dat((x, H, z), "nhan")
        k.moc("be", (x, H + 1, z))

    # rương: một dưới hầm, một sau đài; hạng cao có thêm một rương trên mặt đài
    zl = -max(2, min((ts["than"] - 2) if ts["than"] else R - 3, 5))
    ruong_ham(k, ts, hang, zl)
    tren = {"vuong": (-9, -6), "bat_giac": (-3, -13), "tam_giac": (0, -14), "chu_nhat": (-14, 0), "tron": (0, -7), "chu_thap": (0, -14), "ngu_giac": (0, -9)}[hinh]
    x, z = tren
    if k.dac((x, H, z)):
        k.ruong((x, H + 1, z), max(1, hang - 1), "south")
        for v in (-1, 1):
            k.dat((x + v, H + 1, z), "nhan")
            k.den((x + v, H + 2, z))
    k.moc("cua", cua)
    return k


def ruong_ham(k, ts, hang, zl):
    """Rương tốt nhất nằm cuối hầm, trước mặt một ngọn đèn đứng."""
    x = -3 if ts["than"] == 0 else -1
    k.khoet((x, 1, zl + 1), (x, 2, zl + 2))
    k.dat((x, 0, zl), "san")
    k.ruong((x, 1, zl), hang, "south")
    k.dat((x - 1, 1, zl), "nhan")
    k.den((x - 1, 2, zl))
