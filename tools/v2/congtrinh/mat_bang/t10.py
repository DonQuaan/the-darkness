"""t10 Cờ Đen Lơ Lửng: bệ treo nối xích, đảo nối cầu, cờ đen lớn nhìn thấy từ xa.

Mỗi biến thể là một SƠ ĐỒ riêng (tham số so_do), không phải cùng một dáng đổi cỡ:
  gian_cau  hàng bệ treo dưới một xà ngang dài giữa hai cột cẩu
  vong      vòng bệ quanh một tháp giữa, cầu khép kín, xích chéo từ đỉnh tháp
  thap      tầng tầng bệ vuông chồng quanh một cột, cầu thang vòng ngoài
  zic       năm bệ thấp đặt theo đường gãy khúc trên cọc
  san       một bệ lớn làm sân đấu, bốn trụ góc kéo xích
  xoan      chuỗi đảo nhỏ xoắn lên cao, đỉnh là chòi cờ
  vuc       hố sâu dưới đất, bệ treo trên khoảng tối, xà ngang đỡ xích
  so_san: số bệ; chenh_cao: chênh cao giữa bệ thấp nhất và cao nhất."""
import math

from nen import HUONG, Khuon, Loi, huong_gan

BIEN_THE = [
    {"so_do": "gian_cau", "so_san": 3, "chenh_cao": 5},
    {"so_do": "vong", "so_san": 5, "chenh_cao": 8},
    {"so_do": "thap", "so_san": 3, "chenh_cao": 14},
    {"so_do": "zic", "so_san": 5, "chenh_cao": 6},
    {"so_do": "san", "so_san": 1, "chenh_cao": 6},
    {"so_do": "xoan", "so_san": 8, "chenh_cao": 28},
    {"so_do": "vuc", "so_san": 5, "chenh_cao": 8},
]


# ---------------------------------------------------------------- phần thuần toán
def duong_di(diem):
    """Đường gãy khúc qua các điểm (x, z) theo từng đoạn thẳng trục: trả các ô kề nhau theo mặt."""
    ra = [diem[0]]
    for x1, z1 in diem[1:]:
        x, z = ra[-1]
        if x != x1 and z != z1:
            raise Loi(f"đoạn cầu {ra[-1]} -> {(x1, z1)} không thẳng trục")
        while (x, z) != (x1, z1):
            x += (x1 > x) - (x1 < x)
            z += (z1 > z) - (z1 < z)
            ra.append((x, z))
    return ra


def do_cao(n, h0, h1, dau, cuoi):
    """Độ cao sàn của n ô cầu: phẳng `dau` ô đầu và `cuoi` ô cuối, giữa thì lên xuống đều, mỗi ô nhiều nhất một khối."""
    doc, chieu = abs(h1 - h0), 1 if h1 >= h0 else -1
    dai = n - 1 - dau - cuoi
    if doc and dai < doc:
        raise Loi(f"cầu dài {n} ô không đủ để đổi {doc} khối")
    return [h0 + chieu * (min(doc, max(0, (i - dau) * doc // dai)) if doc else 0) for i in range(n)]


def khoang(x, z, hinh):
    """Khoảng cách theo hình bệ."""
    if hinh == "vuong":
        return max(abs(x), abs(z))
    if hinh == "bat_giac":
        return max(abs(x), abs(z), (abs(x) + abs(z)) * 0.7071)
    return math.hypot(x, z)


# ---------------------------------------------------------------- khối
def dao(k, cx, cz, y, r, hinh="tron", day=True):
    """Một bệ: sàn ở lớp y, bụng thu nhỏ dần xuống dưới."""
    n = math.ceil(r)
    lop = [(0, r), (-1, r - 1.2), (-2, r - 2.8), (-3, r - 6)] if day else [(0, r)]
    for dy, rr in lop:
        if rr < 0.9:
            continue
        for dx in range(-n, n + 1):
            for dz in range(-n, n + 1):
                d = khoang(dx, dz, hinh)
                if d > rr:
                    continue
                p = (cx + dx, y + dy, cz + dz)
                k.dat(p, "tuong" if dy or d > rr - 1 else "san")
                if not dy:
                    k.di.add(p)


def cau(k, diem, h0, h1, dau=0, cuoi=0, rong=3, den=True):
    """Cầu từ diem[0] (sàn cao h0) tới điểm cuối (sàn cao h1). Lòng cầu lát sàn, mép lát ván, chỗ dốc đặt bậc có khối lót."""
    o = duong_di(diem)
    cao = do_cao(len(o), h0, h1, dau, cuoi)
    huong = [huong_gan(o[i][0] - o[i - 1][0], o[i][1] - o[i - 1][1]) for i in range(1, len(o))]
    huong = [huong[0]] + huong
    bac = {}
    for i in range(1, len(o)):
        if cao[i] > cao[i - 1]:
            bac[i] = huong[i]
        elif cao[i] < cao[i - 1]:
            bac[i - 1] = huong_gan(o[i - 1][0] - o[i][0], o[i - 1][1] - o[i][1])
    o_san = {}
    nua = rong // 2
    for i, (x, z) in enumerate(o):
        o_san[x, z] = (cao[i], bac.get(i), "san")
    for i, (x, z) in enumerate(o):
        dx, _, dz = HUONG[huong[i]]
        goc = 0 < i < len(o) - 1 and huong[i] != huong[i + 1]
        for a in range(-nua, nua + 1):
            for b in range(-nua, nua + 1) if goc else (0,):
                o_san.setdefault((x - dz * a + dx * b, z + dx * a + dz * b), (cao[i], bac.get(i), "mai"))
    ten = k.chon("bac", (0, 0, 0))
    for (x, z), (h, f, vai) in o_san.items():
        cu = k.o.get((x, h, z))
        if f:
            k.dat((x, h, z), f"{ten}[facing={f},half=bottom]")
            k.dat((x, h - 1, z), "tuong")
        elif cu is None or cu[0] == "minecraft:air":
            k.dat((x, h, z), vai)
        k.di.add((x, h, z))
    if den:
        for i in range(4, len(o) - 3, 7):
            x, z = o[i]
            dx, _, dz = HUONG[huong[i]]
            p = (x - dz * nua, cao[i], z + dx * nua)
            if nua and i not in bac and (p[0], p[1] + 1, p[2]) not in k.di:
                k.cho_den.append(p)


def xich(k, a, b, suot=False):
    """Dây xích nối theo mặt từ ô a tới ô b; chỗ đã có khối thì giữ khối, chỗ đầu người đi thì bỏ (suot: buộc xuống tận góc sàn)."""
    d = [abs(b[i] - a[i]) for i in range(3)]
    di, p = [0, 0, 0], list(a)
    ten = ("x", "y", "z")
    buoc = 1
    while True:
        q = tuple(p)
        if (not k.co(q)) and (suot or not any((q[0], q[1] - s, q[2]) in k.di for s in (1, 2))):
            k.dat(q, f"iron_chain[axis={ten[buoc]}]")
        if q == tuple(b):
            return
        buoc = min((i for i in range(3) if di[i] < d[i]), key=lambda i: (di[i] + 0.5) / d[i])
        di[buoc] += 1
        p[buoc] += 1 if b[buoc] > a[buoc] else -1


def neo(k, x, z, y, day=0):
    """Xích neo bệ xuống đất: hòn neo ở lớp đáy, xích đi lên tới ô ngay dưới lớp y."""
    k.dat((x, day, z), "nhan")
    k.giu((x, day, z), (x, day, z))
    for i in range(day + 1, y):
        if not k.co((x, i, z)) and not any((x, i - s, z) in k.di for s in (1, 2)):
            k.dat((x, i, z), "iron_chain[axis=y]")


def cot_tru(k, x, z, y0, y1, r=0):
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            k.cot(x + dx, z + dz, y0, y1)
    k.giu((x - r, y0, z - r), (x + r, y1, z + r))


def co_den(k, x, z, dinh, huong="east", dai=9, cao=6):
    """Cờ đen đuôi nheo buộc vào cột tại (x, z), mép trên ở lớp dinh, dấu trắng giữa lá cờ."""
    dx, _, dz = HUONG[huong]
    for i in range(1, dai + 1):
        for j in range(cao):
            if i > dai - 3 and abs(j - (cao - 1) / 2) < i - (dai - 3):
                continue  # đuôi cờ xẻ chữ V
            tam = abs(i - dai * 0.4) + abs(j - (cao - 1) / 2)
            khoi = "white_wool" if dai > 6 and tam < 1.6 else "black_wool"
            k.dat((x + dx * i, dinh - j, z + dz * i), khoi)


def ruong(k, p, hang, nhin=(0, 0)):
    k.ruong(p, hang, huong_gan(nhin[0] - p[0], nhin[1] - p[2]))


def den_cot(k, x, y, z):
    """Đèn đứng trên cọc ngắn, chân cọc trên sàn lớp y."""
    k.dat((x, y + 1, z), "rao")
    k.den((x, y + 2, z))


def den_treo(k, x, y, z, xich_dai=3):
    """Đèn thả dưới khối sàn (x, y, z), chỉ khi khoảng dưới còn trống và không chắn đầu người."""
    if k.co((x, y, z)) and not any(k.co((x, y - i, z)) or any((x, y - i - s, z) in k.di for s in (1, 2)) for i in range(1, xich_dai + 1)):
        k.den((x, y, z), xich=xich_dai)


def vach(k, o_list, y, cao=2):
    """Vách che thấp trên sàn lớp y: chỗ núp."""
    for i, (x, z) in enumerate(o_list):
        for j in range(1, cao + 1 if i % 3 != 2 else cao):
            k.dat((x, y + j, z), "tuong")


# ---------------------------------------------------------------- bảy sơ đồ
def gian_cau(k, ts):
    ca = ts["chenh_cao"]
    bes = [(-13, 0, 5), (0, 0, 5 + ca), (13, 0, 7)]
    for x, z, y in bes:
        dao(k, x, z, y, 3.4, "vuong")
    cau(k, [(-13, 18), (-13, 3)], 0, 5, dau=2, cuoi=1)
    dao(k, -13, 19, 0, 2, "vuong", day=False)
    cau(k, [(-10, 0), (-3, 0)], 5, 5 + ca, dau=1)
    cau(k, [(3, 0), (10, 0)], 5 + ca, 7, cuoi=1)
    cau(k, [(16, 0), (19, 0)], 7, 7, den=False)
    for x in (-21, 21):
        cot_tru(k, x, 0, 0, 31, r=1 if x < 0 else 0)
        k.dia((x, 0, 0), 2.5, "tuong")
    cot_tru(k, 21, 0, 32, 38)
    cot_tru(k, -21, 0, 32, 34)
    for x in range(-20, 21):
        k.dat((x, 30, 0), "waxed_weathered_cut_copper")
        if x % 6 == 0:
            k.dat((x, 31, 0), "waxed_copper_grate")
    for x, z, y in bes:
        for sx in (-3, 3):
            for sz in range(-3, 4):
                k.dat((x + sx, 30, sz), "waxed_exposed_cut_copper")
            for sz in (-3, 3):
                xich(k, (x + sx, y + 1, sz), (x + sx, 29, sz), suot=True)
    co_den(k, 21, 0, 38, "west", 11, 7)
    for i in range(-5, 6):  # lá cờ thả dưới xà, giữa hai bệ
        for j in range(1, 7 if i % 3 else 9):
            k.dat((i + 6, 30 - j, 0), "black_wool")
    # thang tắt trên cột đông: leo thẳng lên bệ thứ ba
    k.dia((20, 0, 0), 1.5, "tuong")
    k.thang_leo((20, 1, 0), 7, "west")
    return dict(be=[(-13, 6, 0), (0, 6 + ca, 0), (13, 8, 0)], ruong=[((15, 8, -2), 2), ((-2, 6 + ca, -2), 1)],
                den=[(x + sx, y, sz) for x, _, y in bes for sx, sz in ((-2, 2), (2, -2))],
                cot_den=[(-15, 5, -2), (2, 5 + ca, 2), (11, 7, 2)],
                vach=[([(-1, -1), (0, -1), (1, -1)], 5 + ca), ([(13, 2), (14, 2)], 7)], cua=(-13, 1, 20))


def vong(k, ts):
    ca = ts["chenh_cao"]
    goc = [(0, 16), (-15, 5), (-9, -13), (9, -13), (15, 5)]
    cao = [4, 4 + ca * 3 // 8, 4 + ca, 4 + ca * 6 // 8, 6]
    for (x, z), y in zip(goc, cao):
        dao(k, x, z, y, 4.3, "bat_giac")
    dao(k, 0, 27, 0, 1.5, "vuong", day=False)
    cau(k, [(0, 27), (0, 19)], 0, 4, cuoi=3)
    duong = [[(0, 16), (-15, 16), (-15, 5)], [(-15, 5), (-15, -13), (-9, -13)], [(-9, -13), (9, -13)], [(9, -13), (15, -13), (15, 5)], [(15, 5), (15, 16), (0, 16)]]
    for i, d in enumerate(duong):
        cau(k, d, cao[i], cao[(i + 1) % 5], dau=4, cuoi=4)
    k.tru((0, 0, 0), 3.2, 34, "tuong", day=1.6, ruot=True)
    k.giu((-4, 0, -4), (4, 34, 4))
    for y in (10, 22, 33):
        k.dia((0, y, 0), 4.2, "cot")
    k.mai_non((0, 34, 0), 3.5, 4)
    cot_tru(k, 0, 0, 38, 45)
    co_den(k, 0, 0, 45, "east", 11, 7)
    for y in range(3, 33, 5):
        for q in ((3, y, 0), (-3, y, 0), (0, y, 3), (0, y, -3)):
            k.dat(q, "sang")
    for (x, z), y in zip(goc, cao):
        neo(k, x, z, y - 2)
        dx, dz = (x > 0) - (x < 0) or 1, (z > 0) - (z < 0) or 1
        cx, cz = x - dx * 3, z - dz * 3  # cọc buộc xích ở góc bệ phía tháp
        cot_tru(k, cx, cz, y + 1, y + 3)
        xich(k, (dx * 3, 32, dz * 2), (cx, y + 4, cz))
    # cửa vào lòng tháp: chỗ núp
    k.khoet((-1, 1, 1), (1, 3, 4))
    for x in range(-1, 2):
        for z in range(1, 4):
            k.dat((x, 0, z), "san")
    k.khoet((-1, 1, -1), (1, 3, 1))
    return dict(be=[(x, y + 1, z) for (x, z), y in list(zip(goc, cao))[1:4]], ruong=[((-10, cao[2] + 1, -15), 3), ((15, cao[4] + 1, 7), 2)],
                den=[(x + 3, y, z) for (x, z), y in zip(goc, cao)] + [(x - 3, y, z) for (x, z), y in zip(goc, cao)],
                cot_den=[(x + (3 if x <= 0 else -3), y, z) for (x, z), y in zip(goc, cao)],
                vach=[([(-17, 3), (-17, 4), (-17, 5)], cao[1]), ([(7, -15), (8, -15), (9, -15)], cao[3])], cua=(0, 1, 27))


def thap(k, ts):
    buoc = ts["chenh_cao"] // (ts["so_san"] - 1)
    tang = [(7.0, buoc), (6.0, buoc * 2), (5.0, buoc * 3)]
    for r, y in tang:
        dao(k, 0, 0, y, r, "vuong", day=False)
        for dx in range(-int(r), int(r) + 1):
            for dz in range(-int(r), int(r) + 1):
                if max(abs(dx), abs(dz)) == int(r):
                    k.dat((dx, y - 1, dz), "cot")
    dao(k, -10, 19, 0, 2, "vuong", day=False)
    cau(k, [(-10, 19), (-10, 9), (4, 9), (4, 6)], 0, buoc, dau=9, cuoi=3)
    cau(k, [(6, 0), (9, 0), (9, -9), (0, -9), (0, -5)], buoc, buoc * 2, dau=3, cuoi=7)
    cau(k, [(-5, 0), (-9, 0), (-9, 9), (0, 9), (0, 4)], buoc * 2, buoc * 3, dau=4, cuoi=6, den=False)
    cot_tru(k, 0, 0, 0, buoc * 3 + 12, r=1)
    dinh = buoc * 3 + 12
    k.dia((0, buoc * 3 + 7, 0), 4.5, "mai")
    k.mai_non((0, buoc * 3 + 8, 0), 3.5, 3)
    cot_tru(k, 0, 0, dinh + 1, dinh + 9)
    co_den(k, 0, 0, dinh + 9, "east", 10, 7)
    co_den(k, 0, 0, dinh + 1, "west", 6, 4)
    for sx in (-1, 1):
        for sz in (-1, 1):
            neo(k, sx * 6, sz * 6, buoc - 1)
            cot_tru(k, sx * 5, sz * 5, buoc * 3 + 1, buoc * 3 + 3)
            xich(k, (sx, buoc * 3 + 9, sz), (sx * 5, buoc * 3 + 4, sz * 5))
    # thang tắt áp mặt nam cột: từ tầng một lên thẳng tầng ba
    for y in range(buoc + 1, buoc * 3 + 2):
        k.dat((0, y, 2), "ladder[facing=south]")
    k.dia((0, 0, 0), 4.5, "tuong")
    return dict(be=[(-3, buoc + 1, 3), (3, buoc * 2 + 1, -3), (-2, buoc * 3 + 1, -3)], ruong=[((3, buoc * 3 + 1, 3), 3), ((-5, buoc + 1, -5), 1)],
                den=[(sx * 4, y - 1, sz * 4) for _, y in tang for sx, sz in ((1, 1), (-1, -1))],
                cot_den=[(sx * int(r), y, sz * int(r)) for r, y in tang for sx, sz in ((1, -1), (-1, 1))],
                vach=[([(-3, -4), (-4, -4), (-4, -3)], buoc), ([(4, 3), (4, 4), (3, 4)], buoc * 2)], cua=(-10, 1, 20))


def zic(k, ts):
    ca = ts["chenh_cao"]
    goc = [(-16, 16), (-16, 0), (0, 0), (0, -16), (16, -16)]
    cao = [4, 4 + ca * 2 // 3, 5, 4 + ca, 7]
    for (x, z), y in zip(goc, cao):
        dao(k, x, z, y, 3.4, "vuong")
    dao(k, -16, 23, 0, 1.5, "vuong", day=False)
    cau(k, [(-16, 23), (-16, 18)], 0, 4, cuoi=1)
    for i in range(4):
        (x0, z0), (x1, z1) = goc[i], goc[i + 1]
        cau(k, [(x0, z0), (x1, z1)], cao[i], cao[i + 1], dau=4, cuoi=4)
    cau(k, [(-13, 16), (0, 16), (0, 3)], cao[0], cao[2], dau=3, cuoi=3, rong=1, den=False)  # cầu ván tắt
    neo(k, 0, 16, cao[0])
    for (x, z), y in zip(goc, cao):
        for dx, dz in ((-3, -3), (3, 3)):
            cot_tru(k, x + dx, z + dz, 0, y + 3)
            k.den((x + dx, y + 4, z + dz))
        neo(k, x + 2, z - 2, y - 1)
        neo(k, x - 2, z + 2, y - 1)
    cot_tru(k, -3, -3, cao[2] + 3, cao[2] + 22)
    co_den(k, -3, -3, cao[2] + 22, "east", 10, 7)
    cot_tru(k, 19, -13, 10, 18)
    co_den(k, 19, -13, 18, "west", 7, 4)
    for dx, dz in ((-3, -3), (3, 3)):
        xich(k, (-3, cao[2] + 14, -3), (dx, cao[2] + 4, dz))
    # chòi trên bệ thứ tư: ba vách và mái, chỗ núp giữ rương
    x, z = goc[3]
    y = cao[3]
    for dx in range(-3, 0):
        for j in (1, 2, 3):
            k.dat((x + dx, y + j, z - 3), "tuong")
    for dz in range(-2, 0):
        for j in (1, 2, 3):
            k.dat((x - 3, y + j, z + dz), "tuong")
    k.hop((x - 3, y + 4, z - 3), (x - 1, y + 4, z - 1), "mai")
    k.khoet((x - 2, y + 1, z - 2), (x - 1, y + 3, z - 1))
    return dict(be=[(goc[i][0], cao[i] + 1, goc[i][1]) for i in (1, 2, 3)], ruong=[((18, cao[4] + 1, -18), 2), ((x - 2, y + 1, z - 2), 1)],
                den=[(x + 2, y - 0, z + 2) for (x, z), y in zip(goc, cao)],
                cot_den=[(-18, cao[1], -2), (2, cao[2], 2), (14, cao[4], -14)],
                vach=[([(-18, 2), (-17, 2)], cao[1]), ([(17, -15), (18, -15), (19, -16)], cao[4])], cua=(-16, 1, 23))


def san(k, ts):
    y = ts["chenh_cao"]
    dao(k, 0, 0, y, 14.4, "bat_giac")
    for x in range(-14, 15):
        for z in range(-14, 15):
            d = khoang(x, z, "bat_giac")
            if abs(d - 8.5) < 0.6 or d < 1.6:
                k.dat((x, y, z), "cot")
    dao(k, 0, 23, 0, 1.5, "vuong", day=False)
    cau(k, [(0, 23), (0, 13)], 0, y, dau=1, cuoi=1)
    # đường đất vòng xuống gầm sân, nơi giữ rương lớn
    dao(k, 0, -2, 0, 3.0, "bat_giac", day=False)
    cau(k, [(1, 23), (6, 23), (6, 0), (0, 0)], 0, 0, den=False)
    cao_tru = {(-1, -1): 26, (1, -1): 15, (-1, 1): 23, (1, 1): 26}
    for (sx, sz), h in cao_tru.items():
        x, z = sx * 19, sz * 19
        cot_tru(k, x, z, 0, h, r=1)
        k.dia((x, 0, z), 3.2, "tuong")
        k.dia((x, h + 1, z), 2.3, "nhan")
        xich(k, (sx * 17, h - 1, z), (sx * 10, y, sz * 10))
        k.den((x, h + 2, z))
    for (sx, sz), h in cao_tru.items():
        if h > 20:
            co_den(k, sx * 19 - sx, sz * 19, h - 3, "west" if sx > 0 else "east", 6, 5)
    cot_tru(k, 0, -15, 0, y + 17)
    k.dat((0, y, -14), "tuong")
    co_den(k, 0, -15, y + 17, "east", 12, 8)
    for x, z in ((-11, 0), (11, 0), (0, -11), (-4, 8), (4, -8)):
        k.dat((x, y - 4, z), "tuong")
    for x, z in ((-7, -7), (7, -7), (-7, 7), (7, 7)):
        neo(k, x, z, y - 2)
    return dict(be=[(-6, y + 1, -6), (6, y + 1, -6), (-6, y + 1, 6), (6, y + 1, 6)], ruong=[((0, 1, -3), 3), ((-2, y + 1, -12), 2)],
                den=[(x, y, z) for x, z in ((-13, -3), (13, 3), (-3, 13), (3, -13), (-10, 8), (10, -8))] + [(3, y - 2, 3), (-3, y - 2, -3)],
                cot_den=[(x, y, z) for x, z in ((-13, -5), (13, -5), (-13, 5), (13, 5), (-5, -13), (5, -13))],
                vach=[([(-10, -3), (-10, -2), (-10, -1)], y), ([(10, 1), (10, 2), (10, 3)], y), ([(-3, -10), (-2, -10), (-1, -10)], y)], cua=(0, 1, 23))


def xoan(k, ts):
    n, ca = ts["so_san"], ts["chenh_cao"]
    goc, cao = [], []
    for i in range(n):
        a = math.radians(90 + 65 * i)
        rr = 19 - 1.4 * i
        goc.append((round(math.cos(a) * rr), round(math.sin(a) * rr)))
        cao.append(3 + ca * i // (n - 1))
    for i, ((x, z), y) in enumerate(zip(goc, cao)):
        dao(k, x, z, y, 4.4 if i == n - 1 else 3.3)
    dao(k, 0, 27, 0, 1.5, "vuong", day=False)
    cau(k, [(0, 27), (0, 19)], 0, 3, dau=1, cuoi=3)
    for i in range(n - 1):
        (x0, z0), (x1, z1) = goc[i], goc[i + 1]
        g1, g2 = (x1, z0), (x0, z1)
        g = g1 if math.hypot(*g1) >= math.hypot(*g2) else g2
        cau(k, [(x0, z0), g, (x1, z1)], cao[i], cao[i + 1], dau=2, cuoi=5 if i == n - 2 else 2, den=i % 2 == 0)
    for i in (0, 1, 2, 4, 6):
        neo(k, goc[i][0], goc[i][1], cao[i] - 1)
    tx, tz = goc[-1]
    cot_tru(k, tx - 3, tz, cao[-1], cao[-1] + 12)
    co_den(k, tx - 3, tz, cao[-1] + 12, "east", 10, 6)
    mx, mz = goc[3]
    cot_tru(k, mx, mz - 3, cao[3], cao[3] + 9)
    co_den(k, mx, mz - 3, cao[3] + 9, "west", 6, 4)
    return dict(be=[(tx, cao[-1] + 1, tz)], ruong=[((tx + 2, cao[-1] + 1, tz + 2), 4), ((goc[3][0] - 2, cao[3] + 1, goc[3][1]), 2)],
                den=[(x + 2, y, z) for (x, z), y in zip(goc, cao)] + [(x - 2, y, z) for (x, z), y in zip(goc, cao)],
                cot_den=[(x, y, z + 2) for (x, z), y in list(zip(goc, cao))[1::2]] + [(tx, cao[-1], tz - 3)],
                vach=[([(goc[5][0] - 1, goc[5][1] - 2), (goc[5][0], goc[5][1] - 2)], cao[5])], cua=(0, 1, 27))


def vuc(k, ts):
    sau = ts["chenh_cao"] + 2
    day = -sau
    for x in range(-21, 22):
        for z in range(-21, 22):
            d = max(abs(x), abs(z))
            if d >= 19:
                k.dat((x, 0, z), "san")
                k.di.add((x, 0, z))
                if d == 19:
                    for y in range(day, 0):
                        k.dat((x, y, z), "sang" if y == day + 3 and (x + z) % 7 == 0 else "tuong")
            else:
                k.dat((x, day, z), "sang" if x % 9 == 4 and z % 9 == 4 else "san")
                k.khoet((x, day + 1, z), (x, 2, z))
    for x in range(-18, 19):  # đá gãy dưới đáy vực
        for z in range(-18, 19):
            h = int(k.hat(x // 3, z // 3, 81) * 6) - 3
            if h > 0 and max(abs(x), abs(z)) > 13:
                for y in range(day + 1, day + 1 + h):
                    k.dat((x, y, z), "tuong")
    goc = [(-11, -11), (11, -11), (-11, 11), (11, 11)]
    for x, z in goc:
        dao(k, x, z, -2, 3.4, "vuong")
    dao(k, 0, 0, -4, 4.3, "bat_giac")
    cau(k, [(0, 20), (0, 4)], 0, -4, dau=2, cuoi=2)
    for x, z in goc:
        cau(k, [((x > 0) * 8 - 4, 0), (x, 0), (x, z)], -4, -2, dau=3, cuoi=3, den=False)
    for x, z in goc + [(0, 0)]:
        y = -4 if (x, z) == (0, 0) else -2
        for dx, dz in ((-2, -2), (2, 2)):
            neo(k, x + dx, z + dz, y - 1, day)
    for z in (-14, 14):  # xà ngang gối lên hai vách, thả xích giữ bệ
        for x in (-19, 19):
            cot_tru(k, x, z, 1, 6)
        for x in range(-18, 19):
            k.dat((x, 6, z), "cot")
        for x in (-13, -9, 9, 13):
            gz = -11 if z < 0 else 11
            xich(k, (x, 5, z), (x, 5, gz - (3 if z > 0 else -3)))
            xich(k, (x, 4, gz - (3 if z > 0 else -3)), (x, -1, gz - (3 if z > 0 else -3)))
    cot_tru(k, 0, -20, 1, 16)
    co_den(k, 0, -20, 16, "east", 11, 7)
    for y in range(day + 1, 1):  # thang tắt xuống đáy ở vách đông
        k.dat((18, y, 6), "ladder[facing=west]")
    return dict(be=[(x, -1, z) for x, z in goc], ruong=[((-15, day + 1, -8), 3), ((13, -1, 13), 1)],
                den=[(x + dx, -2, z) for x, z in goc for dx in (-3, 3)] + [(3, -4, 0), (-3, -4, 0)],
                cot_den=[(x, 0, z) for x, z in ((-20, -20), (20, -20), (-20, 20), (20, 20), (-20, 0), (20, 0), (4, 20))],
                vach=[([(-2, -2), (-1, -3), (0, -3)], -4)], cua=(0, 1, 21))


SO_DO = dict(gian_cau=gian_cau, vong=vong, thap=thap, zic=zic, san=san, xoan=xoan, vuc=vuc)


def dung(ts, vung, r):
    k = Khuon(vung, r)
    k.di, k.cho_den = set(), []
    v = SO_DO[ts["so_do"]](k, ts)
    for x, y, z in k.di:  # khoảng đầu người trên mọi sàn là không khí thật
        for j in (1, 2, 3):
            if (x, y + j, z) not in k.o:
                k.khi((x, y + j, z))
    k.giu_o.update(k.di)
    k.giu_o.update((x, y - 1, z) for x, y, z in k.di)
    k.lam_cu("west", 0.3, 0.45 if vung in ("phe_tich", "bai_trieu", "long_dat") else 0.2)
    for x, y, z in k.cho_den:
        if k.dac((x, y, z)) and not k.co((x, y + 1, z)) and not k.co((x, y + 2, z)):
            den_cot(k, x, y, z)
    for x, y, z in v["cot_den"]:
        if k.dac((x, y, z)) and not k.co((x, y + 1, z)) and not k.co((x, y + 2, z)):
            den_cot(k, x, y, z)
    for x, y, z in v["den"]:
        den_treo(k, x, y, z)
    for o_list, y in v["vach"]:
        vach(k, [o for o in o_list if k.dac((o[0], y, o[1]))], y)
    for p, hang in v["ruong"]:
        ruong(k, p, hang)
    for p in v["be"]:
        k.moc("be", p)
    k.moc("cua", v["cua"])
    return k
