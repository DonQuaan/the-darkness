"""b07 Thánh Khố Treo: kho báu nhà đền treo trên xích, các đảo nối nhau bằng cầu, lên từ mặt đất bằng dốc bậc hoặc thang.

Mỗi biến thể một giá treo khác hẳn: tháp bốn tay, giá chuông dài, boong lớn giữa bốn cột cong, vòng cột móng ngựa,
bánh xe quanh cột buồm, khung vuông giữ tháp úp ngược, cán cân hai đĩa. Tham số: dang (sơ đồ), so_khoi (số khối treo), so_xich (số xích mỗi khối),
cao (độ cao giá treo), hang (rương tốt nhất)."""
import math

from nen import HUONG, NGANG, Khuon, cong, huong_gan

BIEN_THE = [
    {"dang": "bon_nhanh", "so_khoi": 4, "so_xich": 4, "cao": 30, "hang": 3},
    {"dang": "gia_chuong", "so_khoi": 3, "so_xich": 2, "cao": 30, "hang": 3},
    {"dang": "boong_treo", "so_khoi": 1, "so_xich": 4, "cao": 27, "hang": 2},
    {"dang": "mong_ngua", "so_khoi": 5, "so_xich": 2, "cao": 26, "hang": 2},
    {"dang": "banh_xe", "so_khoi": 6, "so_xich": 2, "cao": 34, "hang": 2},
    {"dang": "thap_up", "so_khoi": 1, "so_xich": 8, "cao": 36, "hang": 3},
    {"dang": "can_can", "so_khoi": 2, "so_xich": 4, "cao": 36, "hang": 2},
]


# ---------------------------------------------------------------- mảnh ghép chung (toạ độ: đông +x, nam +z, cửa ở nam)
def vuong(cx, cz, nua):
    return [(cx + x, cz + z) for x in range(-nua, nua + 1) for z in range(-nua, nua + 1)]


def tron(cx, cz, r):
    n = math.ceil(r)
    return [(cx + x, cz + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r]


def quang(k, o_san, duoi, tren):
    """Ghi không khí thật vào các ô chưa vẽ: sườn đồi, cây không chen được vào giữa các đảo."""
    for x, z in o_san:
        for y in range(duoi, tren + 1):
            if (x, y, z) not in k.o:
                k.khi((x, y, z))


def nen_dat(k, o_san, vanh=()):
    """Lớp mặt đất: nền lát, vành dẫn mắt, lỗ chỗ vài viên mòn."""
    for x, z in o_san:
        k.dat((x, 0, z), "san" if k.hat(x // 2, z // 2, 3) > 0.16 else "tuong")
    for x, z in vanh:
        k.dat((x, 0, z), "nhan")


def san(k, o_san, y, day=0):
    """Mặt sàn đảo ở lớp y, khoảng trống bốn ô phía trên, bụng đá thu dần day lớp bên dưới."""
    cac = set(o_san)
    for x, z in cac:
        k.dat((x, y, z), "san")
        k.khoet((x, y + 1, z), (x, y + 4, z))
    lop = cac
    for i in range(1, day + 1):
        lop = {(x, z) for x, z in lop if all((x + dx, z + dz) in lop for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))}
        for x, z in lop:
            k.dat((x, y - i, z), "tuong")


def doc_bac(k, x, z, huong, y0, so, nua=1, tru_moi=0):
    """Dốc bậc đi lên theo huong: bậc đầu tại (x, y0, z), lên so khối, rộng 2*nua+1; mỗi bậc có viên lót để cả dốc liền khối."""
    dx, _, dz = HUONG[huong]
    ten = k.chon("bac", (0, 0, 0))
    for i in range(so):
        for v in range(-nua, nua + 1):
            px, pz = x + dx * i - dz * v, z + dz * i + dx * v
            k.dat((px, y0 + i, pz), f"{ten}[facing={huong},half=bottom]")
            if y0 + i - 1 >= 0:
                k.dat((px, y0 + i - 1, pz), "tuong")
            k.khoet((px, y0 + i + 1, pz), (px, y0 + i + 4, pz))
            if tru_moi and i % tru_moi == tru_moi - 1 and abs(v) == nua:
                for y in range(1, y0 + i - 1):
                    k.dat((px, y, pz), "cot")


def lan_can(k, o_san, y, hong=0.12):
    """Lan can ở mép đảo chỗ không có sàn nào nối tiếp (ngang, thấp hơn hay cao hơn một khối). Gãy lác đác."""
    cac = set(o_san)
    dat = []
    for x, z in cac:
        ho = any((x + dx, z + dz) not in cac and not any(k.dac((x + dx, y + d, z + dz)) for d in (-1, 0, 1)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if ho and k.dac((x, y, z)) and not k.co((x, y + 1, z)) and k.hat(x, y, z, 77) >= hong:
            dat.append((x, z))
    for i, (x, z) in enumerate(sorted(dat)):
        k.dat((x, y + 1, z), "rao")
        if i % 11 == 5:
            k.den((x, y + 2, z))


def xich(k, x, z, y0, y1):
    """Xích thẳng từ y0 tới y1, không đâm xuyên khối đặc."""
    for y in range(y0, y1 + 1):
        if not k.dac((x, y, z)):
            k.dat((x, y, z), "iron_chain[axis=y]")


def dam(k, a, b, gi="cot"):
    """Dầm thẳng theo trục giữa hai điểm (hộp đặc)."""
    k.hop(a, b, gi)


def cot_vuong(k, cx, cz, nua, y0, y1, gi="tuong", vien="cot"):
    """Trụ vuông đặc, bốn cạnh góc dùng vai viền."""
    for x, z in vuong(cx, cz, nua):
        goc = abs(x - cx) == nua and abs(z - cz) == nua
        for y in range(y0, y1 + 1):
            k.dat((x, y, z), vien if goc and nua else gi)


def thang_tru(k, x, z, y1, huong):
    """Thang áp mặt trụ: ô (x, z) là ô thang, trụ nằm phía ngược với huong. Lên tới y1."""
    dx, _, dz = HUONG[huong]
    for y in range(1, y1 + 1):
        k.dat((x - dx, y, z - dz), "tuong")
        k.dat((x, y, z), f"ladder[facing={huong}]")
    k.khoet((x, y1 + 1, z), (x, y1 + 2, z))


def den_treo(k, x, z, y_tran, dai=2):
    """Đèn treo dưới khối ở (x, y_tran, z)."""
    if k.dac((x, y_tran, z)):
        k.den((x, y_tran, z), xich=dai)


def nua_khoi(k):
    """Nửa khối úp sát trần: mái nhẹ, nhìn từ dưới thấy khe."""
    return k.chon("phien", (0, 0, 0)) + "[type=top]"


def long_nho(k, cx, cz, nua, y, cao, mai="mai"):
    """Khung lồng trên đảo: bốn cột góc, mái phẳng viền, song sắt nửa bức làm chỗ núp ở lưng bắc."""
    for sx in (-nua, nua):
        for sz in (-nua, nua):
            for h in range(y + 1, y + cao):
                k.dat((cx + sx, h, cz + sz), "cot")
    for x, z in vuong(cx, cz, nua):
        k.dat((x, y + cao, z), mai if max(abs(x - cx), abs(z - cz)) > nua - 2 else nua_khoi(k))
    for x in range(-nua + 1, nua):
        if k.hat(cx, x, cz, 8) < 0.75:
            k.hop((cx + x, y + 1, cz - nua), (cx + x, y + 2, cz - nua), "song")


# ---------------------------------------------------------------- bảy giá treo
def bon_nhanh(k, ts):
    """Tháp giữa với bốn tay đòn, mỗi đầu tay treo một lồng ở độ cao khác nhau."""
    H = ts["cao"]
    nen = tron(0, 0, 7.5) + [p for d in ((14, 0), (-14, 0), (0, 14), (0, -14)) for p in vuong(d[0], d[1], 5)] + \
        [(x, z) for x in range(-2, 3) for z in range(-14, 26)] + [(x, z) for x in range(-14, 15) for z in range(-2, 3)]
    nen_dat(k, nen, [p for p in tron(0, 0, 6.5) if p not in set(tron(0, 0, 5.5))])
    quang(k, nen, 1, 18)
    vong = [p for p in tron(0, 0, 8.5) if p not in set(tron(0, 0, 3.2))]
    san(k, vong, 10, 1)
    # bốn đảo: (hướng, độ cao sàn)
    dao = {"south": 7, "east": 13, "north": 13, "west": 10}
    cac_san = {}
    for h, y in dao.items():
        dx, _, dz = HUONG[h]
        cx, cz = dx * 14, dz * 14
        cac_san[h] = (cx, cz, y)
        san(k, vuong(cx, cz, 4), y, 3)
        # cầu từ vòng giữa ra đảo, dốc bậc nếu lệch cao
        lech = y - 10
        for d in range(8, 11):
            for v in (-1, 0, 1):
                k.dat((dx * d - dz * v, 10, dz * d + dx * v), "san")
                k.khoet((dx * d - dz * v, 11, dz * d + dx * v), (dx * d - dz * v, 14, dz * d + dx * v))
        if lech > 0:
            doc_bac(k, dx * 8, dz * 8, h, 11, lech)
        elif lech < 0:
            doc_bac(k, dx * 11, dz * 11, {"south": "north", "north": "south", "east": "west", "west": "east"}[h], 8, 3)
    # dốc từ mặt đất lên đảo nam
    doc_bac(k, 0, 25, "north", 1, 7, 1)
    for x, z in vuong(0, 25, 2):
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, 4, z))
    # tháp giữa, tay đòn, chóp
    for x, z in tron(0, 0, 3.2):
        for y in range(1, H + 2):
            k.dat((x, y, z), "cot" if (abs(x) == 3 or abs(z) == 3) else "tuong")
    for h, (cx, cz, y) in cac_san.items():
        dx, _, dz = HUONG[h]
        for v in (-1, 0, 1):
            dam(k, (dz * v, H, -dx * v), (cx + dz * v, H, cz - dx * v), "mai" if v else "cot")
        dam(k, (dx * 4, H - 5, dz * 4), (dx * 4, H - 1, dz * 4))
        dam(k, (dx * 5, H - 3, dz * 5), (dx * 5, H - 1, dz * 5))
        dam(k, (dx * 6, H - 1, dz * 6), (dx * 8, H - 1, dz * 8))
        for x, z in vuong(cx, cz, 2):
            if max(abs(x - cx), abs(z - cz)) == 2:
                k.dat((x, H, z), "mai")
    k.mai_non((0, H + 2, 0), 4.2, 7)
    for h, (cx, cz, y) in cac_san.items():
        lan_can(k, vuong(cx, cz, 4), y)
        long_nho(k, cx, cz, 3, y, 6)
        for sx, sz in ((-2, -2), (2, 2), (-2, 2), (2, -2))[:ts["so_xich"]]:
            xich(k, cx + sx, cz + sz, y + 7, H - 1)
        den_treo(k, cx, cz, y + 6, 1)
    lan_can(k, vong, 10, 0.2)
    # lối tắt: thang sau lưng tháp từ đất lên vòng giữa (phía bắc)
    thang_tru(k, 0, -4, 11, "north")
    for x, z in ((4, 4), (-4, 4), (4, -4), (-4, -4)):
        den_treo(k, x, z, 10, 3)
    cx, cz, y = cac_san["north"]
    k.ruong((cx, y + 1, cz - 2), ts["hang"], "south")
    k.moc("be", (cx, y + 1, cz + 1))
    cx, cz, y = cac_san["west"]
    k.ruong((cx - 2, y + 1, cz), 2, "east")
    cx, cz, y = cac_san["east"]
    k.ruong((cx + 2, y + 1, cz), 1, "west")
    k.moc("cua", (0, 1, 27))
    for x, z in vuong(0, 27, 1):
        k.dat((x, 0, z), "san")
    quang(k, vuong(0, 27, 1), 1, 3)


def gia_chuong(k, ts):
    """Hai tháp đầu hồi đỡ một xà dài, dưới xà treo ba quả chuông lớn trên ba đảo nối cầu."""
    H = ts["cao"]
    nen = [(x, z) for x in range(-23, 24) for z in range(-6, 7)] + [(x, z) for x in range(-4, 5) for z in range(7, 18)]
    nen_dat(k, nen, [(x, z) for x in range(-18, 19) for z in (-5, 5)])
    quang(k, nen, 1, 17)
    Y = 10
    san(k, vuong(0, 0, 5), Y, 3)
    san(k, vuong(-12, 0, 3), Y, 2)
    san(k, vuong(12, 0, 3), Y, 2)
    cau = [(x, z) for x in range(-18, 19) for z in range(-2, 3) if 5 < abs(x) < 9 or 15 < abs(x)]
    san(k, cau, Y)
    doc_bac(k, 0, 15, "north", 1, Y, 1)
    for sx in (-1, 1):
        cot_vuong(k, sx * 20, 0, 3, 1, H + 1)
        for x, z in vuong(sx * 20, 0, 2):
            k.khoet((x, Y + 1, z), (x, Y + 4, z))
            k.dat((x, Y, z), "san")
        k.khoet((sx * 17, Y + 1, -1), (sx * 17, Y + 3, 1))
        for v in (-1, 0, 1):
            k.khoet((sx * 20 + v, Y + 6, -3), (sx * 20 + v, Y + 9, 3))
        k.mai_doc((sx * 20 - 3, 0, -4), (sx * 20 + 3, 0, 4), H + 2, truc="x")
        den_treo(k, sx * 20, 0, Y + 5, 1)
    for z in (-1, 0, 1):
        dam(k, (-17, H, z), (17, H, z), "cot" if z == 0 else "mai")
    dam(k, (-17, H + 1, 0), (17, H + 1, 0), "mai")
    for x in (-16, -15, 15, 16):
        dam(k, (x, H - (3 if abs(x) == 16 else 1), 0), (x, H - 1, 0))
    # ba quả chuông: (x, đáy, bán kính miệng, cao)
    for cx, day, r, c in ((0, Y + 7, 4.4, 8), (-12, Y + 9, 3.2, 6), (12, Y + 6, 3.2, 6)):
        for i in range(c):
            rr = r if i == 0 else (r - 0.8) * (1 - (i / c) ** 3 * 0.55)
            for x, z in tron(cx, 0, rr):
                if (x - cx) ** 2 + z * z > (rr - 1.3) ** 2 or i == c - 1:
                    k.dat((x, day + i, z), "nhan" if i in (0, 2) else "mai")
                else:
                    k.khi((x, day + i, z))
        xich(k, cx - 1, 0, day + c, H - 1)
        xich(k, cx + 1, 0, day + c, H - 1)
        for y in range(day + c - 3, day + c - 1):
            k.dat((cx, y, 0), "iron_chain[axis=y]")
        k.dat((cx, day + c - 4, 0), "sang")
    lan_can(k, vuong(0, 0, 5), Y)
    lan_can(k, vuong(-12, 0, 3), Y)
    lan_can(k, vuong(12, 0, 3), Y)
    lan_can(k, cau, Y, 0.25)
    for sx in (-1, 1):
        for sz in (-4, 4):
            for y in range(Y + 1, Y + 4):
                k.dat((sx * 4, y, sz), "cot")
            k.den((sx * 4, Y + 4, sz))
    # lối tắt: thang trong tháp tây, ra cửa thang ở mặt nam tháp
    k.khoet((-20, 1, 0), (-20, Y + 1, 3))
    k.khoet((-20, 1, 4), (-20, 2, 4))
    for y in range(1, Y + 1):
        k.dat((-20, y, 0), "ladder[facing=south]")
        k.dat((-20, y, -1), "tuong")
    k.khoet((-20, Y + 1, 0), (-20, Y + 2, 2))
    for y in (Y, ):
        k.dat((-20, y, 1), "san")
        k.dat((-20, y, 2), "san")
    k.ruong((21, Y + 1, 0), ts["hang"], "west")
    k.ruong((-21, Y + 1, 1), 2, "east")
    k.ruong((-12, Y + 1, -2), 1, "south")
    k.moc("be", (0, Y + 1, 0))
    k.moc("cua", (0, 1, 17))


def boong_treo(k, ts):
    """Một boong tàu bát giác rất rộng treo giữa bốn cột cong, dốc lên ở hai phía; dưới boong là rừng cọc bùn."""
    H = ts["cao"]
    Y = 8
    boong = [(x, z) for x in range(-13, 14) for z in range(-13, 14) if abs(x) + abs(z) <= 19]
    nen = [(x, z) for x in range(-20, 21) for z in range(-20, 21) if abs(x) + abs(z) <= 30]
    nen_dat(k, nen, [(x, z) for x, z in nen if max(abs(x), abs(z)) == 14])
    quang(k, nen, 1, 15)
    san(k, boong, Y)
    for x, z in boong:
        if (abs(x) + abs(z) >= 18 or max(abs(x), abs(z)) == 13) and k.hat(x, z, 12) < 0.85:
            k.dat((x, Y - 1, z), "mai")
    for x in range(-13, 14):
        if x % 4 == 0:
            dam(k, (x, Y - 1, -(19 - abs(x)) if abs(x) > 6 else -13), (x, Y - 1, (19 - abs(x)) if abs(x) > 6 else 13), "cot")
    doc_bac(k, 0, 21, "north", 1, Y, 2)
    doc_bac(k, -21, 0, "east", 1, Y, 1)
    for x, z in vuong(0, 21, 2) + vuong(-21, 0, 2):
        k.dat((x, 0, z), "san")
    quang(k, vuong(0, 21, 2) + vuong(-21, 0, 2), 1, 3)
    for sx in (-1, 1):
        for sz in (-1, 1):
            # cột cong: càng cao càng ngả vào giữa
            truoc = 17
            for y in range(1, H + 1):
                t = 17 - round(7 * (max(0, y - 9) / (H - 9)) ** 2)
                for a in (min(t, truoc), max(t, truoc)):
                    for x, z in vuong(sx * a, sz * a, 1):
                        k.dat((x, y, z), "cot" if abs(x) == a and abs(z) == a else "mai")
                truoc = t
            dam(k, (sx * 8, H, sz * 8), (sx * 10, H, sz * 10))
            dam(k, (sx * 8, H, sz * 8), (sx * 9, H, sz * 9))
            for x, z in ((sx * 9, sz * 9), (sx * 9, sz * 8), (sx * 8, sz * 8)):
                k.dat((x, H, z), "cot")
            k.dat((sx * 10, H + 1, sz * 10), "nhan")
            k.den((sx * 10, H + 2, sz * 10))
            xich(k, sx * 8, sz * 8, Y + 1, H - 1)
            xich(k, sx * 9, sz * 8, Y + 1, H - 1)
    # cọc bùn gãy dưới boong: chỗ núp dưới đất
    for i in range(16):
        x, z = int(k.hat(i, 1) * 22) - 11, int(k.hat(i, 2) * 22) - 11
        for y in range(1, 2 + int(k.hat(i, 3) * 4)):
            k.dat((x, y, z), "cot")
    lan_can(k, boong, Y, 0.22)
    # thùng hàng trên boong làm chỗ nấp
    for x, z, dai in ((-5, 1, 0), (5, -2, 0), (1, -7, 1), (-2, 8, 1)):
        for v in (-1, 0, 1):
            q = (x + v, z) if dai else (x, z + v)
            k.hop((q[0], Y + 1, q[1]), (q[0], Y + 2 - (v > 0), q[1]), "trang_tri" if v else "mai")
    for x, z in ((-12, -4), (12, 4), (4, -12), (-4, 12)):
        den_treo(k, x, z, Y - 1 if k.dac((x, Y - 1, z)) else Y, 2)
    for x, z in ((-6, -6), (6, 6), (6, -6), (-6, 6)):
        k.moc("be", (x, Y + 1, z))
        k.dat((x, Y, z), "nhan")
    # khoang chứa giấu dưới boong
    for x, z in vuong(8, 8, 2):
        k.dat((x, 0, z), "san")
    for x in range(6, 11):
        k.hop((x, 1, 6), (x, 2, 6), "tuong")
    k.ruong((8, 1, 8), ts["hang"], "south")
    den_treo(k, 8, 8, Y, 4)
    k.ruong((0, Y + 1, -11), 1, "south")
    k.moc("cua", (0, 1, 22))


def mong_ngua(k, ts):
    """Vòng cột móng ngựa đổ nát ôm một sân trống; dưới các nhịp còn lại treo năm gian điện nối cầu."""
    H = ts["cao"]
    Y = 8
    nen = tron(0, 0, 21.5) + [(x, z) for x in range(-3, 4) for z in range(20, 23)]
    nen_dat(k, nen, [p for p in tron(0, 0, 11) if p not in set(tron(0, 0, 10))])
    quang(k, nen, 1, 13)
    goc = [135, 180, 225, 270, 315, 360, 405]  # góc 90 là nam, chừa trống
    cao = [13, H - 6, H, H + 3, H - 3, H - 9, 11]
    cot = [(round(19 * math.cos(math.radians(g))), round(19 * math.sin(math.radians(g)))) for g in goc]
    dao = []
    for i in range(1, 6):
        g = math.radians(goc[i])
        dao.append((round(14 * math.cos(g)), round(14 * math.sin(g))))
    cau = []
    for a, b in zip(dao, dao[1:]):
        for t in range(0, 41):
            x, z = a[0] + (b[0] - a[0]) * t / 40, a[1] + (b[1] - a[1]) * t / 40
            cau += [p for p in vuong(round(x), round(z), 1)]
    cac = set(cau)
    for cx, cz in dao:
        cac |= set(vuong(cx, cz, 3))
    san(k, sorted(cac), Y)
    for cx, cz in dao:
        san(k, vuong(cx, cz, 3), Y, 2)
    for i, (x, z) in enumerate(cot):
        cot_vuong(k, x, z, 2 if 0 < i < 6 else 1, 1, cao[i])
        for y in range(5, cao[i] - 2, 7):
            k.dat((x, y, z), "nhan")
    # vòm nối hai cột kề; nhịp đầu và nhịp cuối đã sập, chỉ còn cụt
    for i in range(1, 5):
        a, b = cot[i], cot[i + 1]
        y = min(cao[i], cao[i + 1])
        for t in range(0, 41):
            x, z = round(a[0] + (b[0] - a[0]) * t / 40), round(a[1] + (b[1] - a[1]) * t / 40)
            k.dat((x, y, z), "tuong")
            k.dat((x, y - 1, z), "tuong")
            if t < 8 or t > 32:
                k.dat((x, y - 2, z), "tuong")
    for i, (cx, cz) in enumerate(dao):
        k_cot = cot[i + 1]
        y_tay = cao[i + 1] - 1
        for t in range(0, 21):
            x, z = round(k_cot[0] + (cx - k_cot[0]) * t / 20), round(k_cot[1] + (cz - k_cot[1]) * t / 20)
            k.dat((x, y_tay, z), "cot")
            k.dat((x, y_tay - 1, z), "cot") if t < 7 else None
        mai = min(Y + 6, y_tay - 3)
        for x, z in vuong(cx, cz, 2):
            if k.hat(x, z, 9) < 0.85 or max(abs(x - cx), abs(z - cz)) == 2:
                k.dat((x, mai, z), "mai")
        k.dat((cx, mai + 1, cz), "cot")
        for sx, sz in ((-2, -2), (2, 2)):
            for y in range(Y + 1, mai):
                k.dat((cx + sx, y, cz + sz), "cot" if y < Y + 3 else "iron_chain[axis=y]")
        xich(k, cx, cz, mai + 2, y_tay - 1)
        k.den((cx, mai, cz), xich=1)
    k.lam_cu(("west", "north"), 0.3, 0.7)
    lan_can(k, sorted(cac), Y, 0.3)
    # dốc lên đầu đông của hành lang, thang lối tắt ở đầu tây
    dx, dz = dao[4]
    doc_bac(k, dx, dz + 3 + Y, "north", 1, Y, 1)
    wx, wz = dao[0]
    thang_tru(k, wx, wz + 4, Y + 1, "south")
    k.dat((wx, Y, wz + 3), "san")
    # gạch đổ trong sân và hai đầu nhịp sập
    for x, z, r, c in ((-10, 12, 3, 3), (11, 3, 2.5, 2), (-3, -10, 2.5, 2), (12, 16, 2, 2)):
        k.dong_vun((x, 1, z), r, c)
    for x, z in ((-8, -8), (8, -8), (8, 8), (-8, 8)):
        for y in range(1, 3):
            k.dat((x + (1 if x > 0 else -1), y, z), "cot")
        k.den((x + (1 if x > 0 else -1), 3, z))
    for x, z in ((-7, -5), (7, -5), (7, 6), (-7, 6)):
        k.moc("be", (x, 1, z))
    cx, cz = dao[2]
    k.ruong((cx, Y + 1, cz - 2), ts["hang"], "south")
    cx, cz = dao[1]
    k.ruong((cx - 1, Y + 1, cz - 1), 1, "south")
    k.ruong((0, 1, -17), 1, "south")
    k.moc("cua", (0, 1, 21))


def banh_xe(k, ts):
    """Cột buồm giữa đội một bánh xe khổng lồ; sáu đảo tròn treo dưới vành, nối thành vòng."""
    H = ts["cao"]
    Y = 11
    dao = [(round(15 * math.cos(math.radians(g))), round(15 * math.sin(math.radians(g)))) for g in range(0, 360, 60)]
    nen = tron(0, 0, 10) + [p for cx, cz in dao for p in tron(cx, cz, 3)] + [(x, z) for x in range(-2, 3) for z in range(8, 22)]
    nen_dat(k, nen, [p for p in tron(0, 0, 9) if p not in set(tron(0, 0, 8))])
    quang(k, nen, 1, 16)
    giua = [p for p in tron(0, 0, 7.5) if p not in set(tron(0, 0, 2.2))]
    san(k, giua, Y, 2)
    vong = set()
    for i, (cx, cz) in enumerate(dao):
        nx, nz = dao[(i + 1) % 6]
        for t in range(0, 41):
            vong |= set(vuong(round(cx + (nx - cx) * t / 40), round(cz + (nz - cz) * t / 40), 1))
        vong |= set(tron(cx, cz, 4.2))
    for i in (0, 3):  # hai cầu nan nối đảo đông, tây vào giữa
        for x in range(7, 15):
            for z in (-1, 0, 1):
                vong.add((x if i == 0 else -x, z))
    san(k, sorted(vong), Y)
    for cx, cz in dao:
        san(k, tron(cx, cz, 4.2), Y, 3)
    doc_bac(k, 0, 18, "north", 1, Y, 1)
    for x, z in tron(0, 0, 2.2):
        for y in range(1, H + 3):
            k.dat((x, y, z), "cot" if abs(x) + abs(z) >= 2 else "tuong")
    vanh = [p for p in tron(0, 0, 17) if p not in set(tron(0, 0, 15))]
    for x, z in vanh:
        k.dat((x, H, z), "mai")
    for x, z in vanh[::1]:
        if (x * x + z * z) < 16.1 ** 2:
            k.dat((x, H - 1, z), "tuong")
    for i, (cx, cz) in enumerate(dao):
        for t in range(0, 41):
            x, z = round(cx * t / 40), round(cz * t / 40)
            k.dat((x, H, z), "cot")
            if t % 2 == 0 and abs(x) + abs(z) > 1:
                k.dat((x, H, z + (1 if abs(cx) > abs(cz) else 0)), "cot")
        ux, uz = cz / 15, -cx / 15
        for v in (-2, 2)[:ts["so_xich"]]:
            xich(k, round(cx + ux * v), round(cz + uz * v), Y + 1, H - 1)
            for t in range(-2, 3):
                k.dat((round(cx + ux * t), H, round(cz + uz * t)), "mai")
        k.den((round(cx * 0.97), H, round(cz * 0.97)), xich=4 + i % 3 * 2)
    k.mai_non((0, H + 3, 0), 5.5, 6)
    for r, y in ((4.5, H + 2), (3.5, H - 8)):
        for x, z in tron(0, 0, r):
            if x * x + z * z > 2.2 ** 2:
                k.dat((x, y, z), nua_khoi(k))
    lan_can(k, sorted(vong | set(giua)), Y, 0.15)
    for cx, cz in dao:  # bia chắn thấp giữa đảo làm chỗ núp
        ux, uz = round(cx / 15 * 1.5), round(cz / 15 * 1.5)
        k.dat((cx + ux, Y + 1, cz + uz), "tuong")
        k.dat((cx + ux, Y + 2, cz + uz), "nhan")
    thang_tru(k, 0, -3, Y + 1, "north")
    for x, z in ((4, 4), (-4, 4), (4, -4), (-4, -4)):
        k.den((x, Y + 1, z))
    k.moc("be", (dao[0][0] - 1, Y + 1, dao[0][1]))
    k.moc("be", (dao[2][0], Y + 1, dao[2][1] - 2))
    k.moc("be", (dao[4][0], Y + 1, dao[4][1] + 2))
    k.ruong((dao[5][0] + 1, Y + 1, dao[5][1] - 2), ts["hang"], "south")
    k.ruong((dao[3][0] - 2, Y + 1, dao[3][1]), 1, "east")
    k.moc("cua", (0, 1, 21))


def thap_up(k, ts):
    """Khung vuông bốn trụ lớn giữ một toà tháp lộn ngược bằng xích; miệng hầm dưới mũi tháp, gác kho trên đáy tháp."""
    H = ts["cao"]
    nen = vuong(0, 0, 19) + [(x, z) for x in range(-2, 3) for z in range(20, 23)]
    nen_dat(k, nen, [p for p in vuong(0, 0, 9) if max(abs(p[0]), abs(p[1])) == 9])
    quang(k, nen, 1, 12)
    for sx in (-1, 1):
        for sz in (-1, 1):
            cot_vuong(k, sx * 17, sz * 17, 2, 1, H)
            for x, z in vuong(sx * 17, sz * 17, 3):
                k.dat((x, 1, z), "tuong")
                k.dat((x, H + 1, z), "mai")
            k.mai_non((sx * 17, H + 2, sz * 17), 3.0, 4)
    for v in (-17, 17):
        dam(k, (-15, H - 2, v), (15, H - 2, v), "mai")
        dam(k, (v, H - 2, -15), (v, H - 2, 15), "mai")
    for v in (-4, 4):
        dam(k, (-17, H - 2, v), (17, H - 2, v), "cot")
        dam(k, (v, H - 2, -17), (v, H - 2, 17), "cot")
    # tháp lộn ngược: mũi ở y = 8, đáy (mặt trên) ở y = 24
    Y = 24
    for i, y in enumerate(range(8, Y + 1)):
        nua = min(8, i // 2)
        for x, z in vuong(0, 0, nua):
            vo = max(abs(x), abs(z)) == nua
            k.dat((x, y, z), "nhan" if vo and i % 4 == 1 else "mai" if vo and abs(x) == abs(z) else "tuong")
        if i % 4 == 2 and nua >= 3:
            for v in (-nua, nua):
                k.dat((v, y, 0), "sang")
                k.dat((0, y, v), "sang")
    gac = vuong(0, 0, 8)
    san(k, gac, Y)
    for x in (-6, 6):
        for z in (-6, 6):
            xich(k, x, z, Y + 1, H - 3)
    for x, z in ((-4, -8), (4, 8), (-8, 4), (8, -4))[:max(0, ts["so_xich"] - 4)]:
        xich(k, x, z, Y + 1, H - 3)
    # thang trong trụ đông nam lên sàn kho, cầu chéo sang gác
    for x, z in vuong(17, 17, 1):
        k.khoet((x, 1, z), (x, Y + 3, z))
    k.khoet((14, 1, 17), (15, 2, 17))  # cửa trụ mở vào phía trong khung
    for y in range(1, Y + 2):
        k.dat((17, y, 16), "ladder[facing=south]")
        k.dat((17, y, 15), "tuong")
    for x, z in ((16, 16), (16, 17), (16, 18), (17, 17), (17, 18), (18, 16), (18, 17), (18, 18)):
        k.dat((x, Y, z), "san")
    cau = {(x, z) for x in range(9, 17) for z in range(14, 17)} | {(x, z) for x in range(5, 12) for z in range(9, 16) if x >= 6}
    cau |= {(x, z) for x in range(6, 9) for z in range(8, 16)}
    k.khoet((14, Y + 1, 15), (15, Y + 3, 17))
    san(k, sorted(cau), Y)
    for y in range(Y + 1, Y + 4):
        k.khoet((15, y, 16), (16, y, 16))
    lan_can(k, sorted(cau | set(gac)), Y, 0.15)
    for x in (-5, 5):
        for z in (-5, 5):
            k.hop((x, Y + 1, z), (x, Y + 2, z), "cot")
            k.den((x, Y + 3, z))
    k.ruong((0, Y + 1, -6), ts["hang"], "south")
    k.ruong((-6, Y + 1, 0), 2, "east")
    # miệng hầm dưới mũi tháp: giếng tròn viền đá, bốn bệ quanh nó, tường thấp làm chỗ núp
    for x, z in tron(0, 0, 3.5):
        k.dat((x, 0, z), "nhan" if x * x + z * z > 6 else "tuong")
    for x, z in ((0, 11), (11, 0), (-11, 0), (0, -11)):
        k.moc("be", (x, 1, z))
    for x, z in ((-9, 9), (9, -9), (-9, -9), (9, 9)):
        for v in (-1, 0, 1):
            k.hop((x + v, 1, z), (x + v, 2 - abs(v), z), "tuong")
        k.den((x, 3, z))
    for x in (-10, 10):
        den_treo(k, x, 17, H - 2, 6)
        den_treo(k, x, -17, H - 2, 8)
    k.moc("cua", (0, 1, 21))


def can_can(k, ts):
    """Trụ bia giữa đội một đòn cân, hai đĩa đá treo lệch nhau; đường lên đi từ đĩa thấp qua lưng trụ tới đĩa cao."""
    H = ts["cao"]
    nen = vuong(0, 0, 7) + tron(-16, 0, 7) + tron(16, 0, 7) + [(x, z) for x in range(-16, 17) for z in range(-3, 4)] + \
        [(x, z) for x in range(14, 19) for z in range(7, 18)]
    nen_dat(k, nen, [p for p in vuong(0, 0, 6) if max(abs(p[0]), abs(p[1])) == 6])
    quang(k, nen, 1, 18)
    dong, tay = 8, 14
    san(k, tron(16, 0, 6.8), dong, 3)
    san(k, tron(-16, 0, 6.8), tay, 3)
    # ban công quanh trụ ở y = 11
    ban = [p for p in vuong(0, 0, 5) if max(abs(p[0]), abs(p[1])) > 2]
    san(k, ban, 11, 1)
    for x in range(6, 10):  # cầu phẳng từ ban công ra chân dốc đông
        for z in (-1, 0, 1):
            k.dat((x, 11, z), "san")
            k.khoet((x, 12, z), (x, 15, z))
    doc_bac(k, 9, 0, "west", 9, 3)
    for x in range(-7, -5):
        for z in (-1, 0, 1):
            k.dat((x, 11, z), "san")
            k.khoet((x, 12, z), (x, 15, z))
    doc_bac(k, -7, 0, "west", 12, 3)
    doc_bac(k, 16, 14, "north", 1, dong, 1)
    for x, z in vuong(16, 16, 2):
        k.dat((x, 0, z), "san")
    # trụ bia: đế bậc, thân thuôn, chóp
    for y in range(1, H + 6):
        nua = 2 if y < H - 4 else 1 if y < H + 3 else 0
        cot_vuong(k, 0, 0, nua, y, y)
        if y % 8 == 4 and nua:
            for huong in NGANG:
                k.dat((HUONG[huong][0] * nua, y, HUONG[huong][2] * nua), "nhan")
    k.dat((0, H + 6, 0), "sang")
    # đòn cân và hai đầu móc
    for z in (-1, 0, 1):
        dam(k, (-18, H - 6, z), (18, H - 6, z), "cot" if z == 0 else "mai")
    for sx in (-1, 1):
        for i in range(8):  # thanh giằng xiên từ đỉnh trụ xuống đầu đòn
            x = sx * (2 + i * 2)
            y = H + 1 - i
            k.hop((x, y - 1, 0), (x + sx, y, 0), "mai")
        k.dat((sx * 18, H - 5, 0), "nhan")
        k.den((sx * 18, H - 4, 0))
    for cx, y in ((16, dong), (-16, tay)):
        for sx, sz in ((-4, 0), (4, 0), (0, -4), (0, 4))[:ts["so_xich"]]:
            # quai chữ thập trên đầu đĩa, bốn xích buông xuống bốn phía
            dam(k, (cx, H - 7, 0), (cx + sx, H - 7, sz), "mai")
            xich(k, cx + sx, sz, y + 1, H - 8)
        k.den((cx, H - 7, 0), xich=4)
    lan_can(k, tron(16, 0, 6.8), dong, 0.15)
    lan_can(k, tron(-16, 0, 6.8), tay, 0.15)
    lan_can(k, ban, 11, 0.2)
    # thùng quả cân trên đĩa, vừa là chỗ núp vừa giấu rương
    for cx, y, ds in ((16, dong, ((-2, -3), (3, -2), (-3, 2))), (-16, tay, ((2, -2), (-2, 3)))):
        for i, (x, z) in enumerate(ds):
            k.hop((cx + x, y + 1, z), (cx + x + 1, y + 1 + i % 2, z), "trang_tri")
    k.ruong((-19, tay + 1, -2), ts["hang"], "east")
    k.ruong((19, dong + 1, 2), 1, "west")
    k.moc("bia", (16, dong + 1, -4))
    k.moc("bia", (0, 12, -4))
    k.moc("bia", (-16, tay + 1, 0))
    k.moc("bia", (-3, 1, 5))
    # hai bệ đèn cạnh đế trụ
    for x in (-4, 4):
        k.dat((x, 1, 4), "cot")
        k.den((x, 2, 4))
    k.moc("cua", (16, 1, 17))


DANG = {"bon_nhanh": bon_nhanh, "gia_chuong": gia_chuong, "boong_treo": boong_treo, "mong_ngua": mong_ngua, "banh_xe": banh_xe,
        "thap_up": thap_up, "can_can": can_can}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](k, ts)
    k.don_vun()
    return k
