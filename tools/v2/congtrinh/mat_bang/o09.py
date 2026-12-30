"""o09 Cây Chết Rỗng: thân gỗ khô khoét rỗng làm trục đứng, cành và rễ mở ra chỗ đi, chỗ núp.

Bảy biến thể là bảy sơ đồ khác hẳn, không phải một cây phóng to thu nhỏ:
  goc   gốc cây gãy khổng lồ, lòng gốc là sân đấu, rễ bò ra thành hình sao
  che   thân bị sét chẻ đôi, hai nửa đứng ôm một khoảng sân ở giữa
  do    thân đổ nằm ngang đi xuyên được, mâm rễ dựng đứng một đầu, gốc cụt đầu kia
  thap  thân cao mảnh, bốn cành đi ra được ở bốn độ cao
  vong  thân bị gió uốn thành cầu vòng, trụ rỗng đỡ đỉnh
  rung  ba thân đứng thế chân vạc nối nhau bằng cành
  chan  thân treo trên bốn rễ khổng lồ, sân đấu nằm dưới bụng cây

"cao" là độ cao phần thân, "so_canh" là số cành hay số rễ, "gay" là độ sâu vết gãy ở ngọn."""
import math

from nen import NGANG, HUONG, Khuon, cong

BIEN_THE = [
    {"dang": "goc", "cao": 14, "so_canh": 7, "gay": 7},
    {"dang": "che", "cao": 30, "so_canh": 6, "gay": 9},
    {"dang": "do", "cao": 13, "so_canh": 5, "gay": 4},
    {"dang": "thap", "cao": 34, "so_canh": 4, "gay": 6},
    {"dang": "vong", "cao": 11, "so_canh": 6, "gay": 3},
    {"dang": "rung", "cao": 26, "so_canh": 3, "gay": 5},
    {"dang": "chan", "cao": 38, "so_canh": 4, "gay": 8},
]

# vỏ cây của từng vùng: ba sắc gỗ, sắc đầu chiếm phần lớn
VO = {
    "sa_mac": ("stripped_oak_wood", "smooth_sandstone", "stripped_acacia_wood"),
    "nghia_dia": ("pale_oak_wood", "stripped_pale_oak_wood", "tuff_bricks"),
    "nui_bang": ("spruce_wood", "stripped_spruce_wood", "dark_oak_wood"),
    "the_end": ("stripped_crimson_hyphae", "purpur_pillar", "purpur_block"),
    "bien_sau": ("stripped_mangrove_wood", "mangrove_wood", "dead_horn_coral_block"),
    "rung_dam": ("mangrove_wood", "muddy_mangrove_roots", "stripped_mangrove_wood"),
    "co_may": ("dark_oak_wood", "stripped_dark_oak_wood", "waxed_exposed_cut_copper"),
}


def cot_song(a, b):
    """Chuỗi ô liền mặt từ a tới b: mỗi bước chỉ đổi một trục, nên cành mảnh mấy cũng không đứt."""
    a, b = tuple(round(v) for v in a), tuple(round(v) for v in b)
    n = max(abs(b[i] - a[i]) for i in range(3)) or 1
    ra = [a]
    for s in range(1, n + 1):
        dich = tuple(round(a[i] + (b[i] - a[i]) * s / n) for i in range(3))
        p = list(ra[-1])
        for i in (0, 2, 1):
            while p[i] != dich[i]:
                p[i] += 1 if dich[i] > p[i] else -1
                ra.append(tuple(p))
    return ra


def vo(k, p):
    """Khối vỏ cây tại p: vân dọc theo cột, lẫn vài hạt."""
    chinh, phu, la = VO[k.vung]
    u = k.hat(p[0], p[1] // 5, p[2], 11)
    if k.hat(p[0], p[1], p[2], 12) < 0.06:
        return la
    return chinh if u < 0.62 else phu if u < 0.86 else la


def go(k, p):
    k.dat(p, vo(k, p))


def canh(k, a, b, r0, r1):
    """Một cành hay rễ thon dần từ a (bán kính r0) tới b (bán kính r1)."""
    dai = math.dist(a, b)
    buoc = max(1, int(dai * 2))
    for s in range(buoc + 1):
        t = s / buoc
        c = [a[i] + (b[i] - a[i]) * t for i in range(3)]
        r = r0 + (r1 - r0) * t
        n = math.ceil(r)
        for x in range(round(c[0]) - n, round(c[0]) + n + 1):
            for y in range(max(0, round(c[1]) - n), round(c[1]) + n + 1):
                for z in range(round(c[2]) - n, round(c[2]) + n + 1):
                    if math.dist((x, y, z), c) <= r:
                        go(k, (x, y, z))
    for p in cot_song(a, b):
        if p[1] >= 0:
            go(k, p)


def than(k, cx, cz, cao, r_chan, r_ngon, day, gay, y0=0, mo=0):
    """Thân rỗng: chân loe, vỏ có gân, ngọn gãy lởm chởm sâu tới `gay` khối."""
    for x in range(-math.ceil(r_chan) - 1, math.ceil(r_chan) + 2):
        for z in range(-math.ceil(r_chan) - 1, math.ceil(r_chan) + 2):
            d, g = math.hypot(x, z), math.atan2(z, x)
            manh = int((g + math.pi) / math.tau * 9) % 9
            dinh = y0 + cao - round(gay * k.hat(cx, cz, manh, 21)) - int(k.hat(x + cx, z + cz, 22) * 2)
            for y in range(y0, dinh):
                t = (y - y0) / cao
                r = r_ngon + (r_chan - r_ngon) * (1 - t) ** 2.2
                gan = r + 0.55 * math.sin(g * 5 + y * 0.11 + mo)
                if d > gan:
                    continue
                p = (cx + x, y, cz + z)
                if d > r - day:
                    go(k, p)
                elif y == 0:
                    k.dat(p, "san")  # nền trong lòng thân, không thì người vào là hụt chân
                else:
                    k.khi(p)


def san(k, cx, cz, r, cao=5, gi="san"):
    """Khoảng sân tròn: lát ở y = 0, ghi không khí thật phía trên để đồi, cây không chen vào."""
    n = math.ceil(r)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            if x * x + z * z <= r * r:
                k.dat((cx + x, 0, cz + z), gi)
                k.khoet((cx + x, 1, cz + z), (cx + x, cao, cz + z))


def loi_di(k, a, b, rong=1, cao=3):
    """Lối đi ngang mặt đất giữa hai ô (x, z), thẳng theo một trục."""
    for x in range(min(a[0], b[0]) - (rong if a[0] == b[0] else 0), max(a[0], b[0]) + (rong if a[0] == b[0] else 0) + 1):
        for z in range(min(a[1], b[1]) - (rong if a[1] == b[1] else 0), max(a[1], b[1]) + (rong if a[1] == b[1] else 0) + 1):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, cao, z))


def thang_truc(k, x, z, mat, cao, y0=1):
    """Thang leo trong lòng thân, lưng thang là một cột gỗ đặc (đặt luôn ở đây)."""
    dx, _, dz = HUONG[mat]
    for y in range(y0 - 1, y0 + cao):
        go(k, (x - dx, y, z - dz))
    k.thang_leo((x, y0, z), cao, mat)


def tang(k, cx, cz, y, r, chua=()):
    """Sàn gỗ trong lòng thân ở lớp y, chừa các ô trong `chua`; trên sàn là khoảng trống cao hai ô."""
    n = math.ceil(r)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            if x * x + z * z <= r * r and (cx + x, cz + z) not in chua:
                k.dat((cx + x, y, cz + z), "stripped_dark_oak_wood" if k.vung == "co_may" else VO[k.vung][1])
                k.khoet((cx + x, y + 1, cz + z), (cx + x, y + 2, cz + z))


def treo_den(k, tran, dai):
    """Đèn treo dưới khối gỗ `tran`, xích dài `dai`."""
    if not k.co(tran):
        go(k, tran)
    for i in range(1, dai + 1):
        k.khi((tran[0], tran[1] - i, tran[2]))
    k.den(tran, xich=dai)


def coc_den(k, x, z):
    """Cọc gỗ thấp đội đèn, có nền lát bên dưới."""
    k.dat((x, 0, z), "san")
    go(k, (x, 1, z))
    k.khi((x, 3, z))
    k.den((x, 2, z))


def quay_do(do, dai=1.0):
    g = math.radians(do)
    return math.cos(g) * dai, math.sin(g) * dai


# ---------------------------------------------------------------- bảy sơ đồ
def dang_goc(k, ts):
    cao, gay = ts["cao"], ts["gay"]
    san(k, 0, 0, 12.5, cao=8)
    # rễ bò ra bảy phía, gồ lên rồi cắm xuống đất: nhìn từ cao là một ngôi sao lệch
    for i in range(ts["so_canh"]):
        g = 360 * i / ts["so_canh"] + 64
        ux, uz = quay_do(g)
        dai = 19 + (i % 3) * 2
        goc = (ux * 11, 4, uz * 11)
        giua = (ux * 16 - uz * 2, 3, uz * 16 + ux * 2)
        canh(k, goc, giua, 2.3, 1.5)
        canh(k, giua, (ux * dai, 0, uz * dai), 1.5, 0.9)
    # vành gốc dày ba khối, mảnh cao mảnh thấp, một lưỡi gỗ tước lên trời ở phía bắc
    for x in range(-16, 17):
        for z in range(-16, 17):
            d, g = math.hypot(x, z), math.degrees(math.atan2(z, x)) % 360
            r_ngoai = 13.6 + 0.8 * math.sin(math.radians(g * 7))
            if not 10.4 < d <= r_ngoai:
                continue
            h = cao - round(gay * k.hat(int(g // 24), 31)) - int(k.hat(x, z, 32) * 2)
            if abs(g - 262) < 26:
                h = cao + 9 - int(abs(g - 262) / 3) - int(k.hat(x, z, 33) * 3)
            for y in range(0, h + 1):
                go(k, (x, y, z))
    # cửa chính phía nam, khe nứt phía tây bắc làm lối tắt
    loi_di(k, (0, 8), (0, 22), rong=2, cao=4)
    for x in range(-13, -6):
        for y in range(1, 4):
            k.khi((x, y, -7))
            k.khi((x, y, -6))
        k.dat((x, 0, -7), "san")
        k.dat((x, 0, -6), "san")
    # gác trong lòng gốc ở phía đông: leo thang lên lấy rương
    for x in range(7, 12):
        for z in range(-3, 4):
            if math.hypot(x, z) <= 11.2:
                go(k, (x, 7, z))
                k.khoet((x, 8, z), (x, 10, z))
    for y in range(1, 8):
        go(k, (8, y, 3))
    k.thang_leo((7, 1, 3), 7, "west")
    k.khoet((7, 8, 3), (7, 9, 3))
    k.ruong((10, 8, 0), 2, "west")
    k.den((10, 8, -2))
    # mảnh vỏ đổ giữa sân làm chỗ nấp
    for x, z, dx, dz in ((-7, 3, 0, 1), (3, -8, 1, 0), (6, 6, -1, 1)):
        for i in range(3):
            for y in range(1, 3 if i < 2 else 2):
                go(k, (x + dx * i, y, z + dz * i))
    # hốc dưới rễ phía tây nam giấu rương thứ hai
    for x in range(-13, -6):
        for z in range(14, 21):
            for y in range(0, 5):
                if math.hypot(x + 10, (y - 0.5) * 0.9, z - 17) <= 3.8:
                    go(k, (x, y, z))
    k.hop((-12, 0, 15), (-9, 0, 19), "san")
    k.khoet((-12, 1, 15), (-9, 2, 19))
    loi_di(k, (-9, 16), (-2, 16), rong=0, cao=2)
    k.ruong((-12, 1, 17), 1, "east")
    treo_den(k, (-11, 3, 15), 1)
    # đèn treo từ các gờ vỏ, vòng sáng chỉ lòng sân
    for g in (20, 75, 130, 185, 325):
        x, z = (round(v) for v in quay_do(g, 9.6))
        xo, zo = (round(v) for v in quay_do(g, 11.2))
        for p in cot_song((xo, 7, zo), (x, 7, z)):
            go(k, p)
        treo_den(k, (x, 7, z), 2)
    for x, z in ((-3, 17), (3, 20), (-3, 22)):
        coc_den(k, x, z)
    for x, z in ((5, 5), (-5, 5), (-5, -5), (5, -5)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 22))


def dang_che(k, ts):
    cao, gay = ts["cao"], ts["gay"]
    san(k, 0, 0, 13.5, cao=9)
    # hai nửa thân lệch nhau: nửa đông cao và rộng, nửa tây thấp hơn
    for huong, mo, dinh in ((0, 66, cao), (180, 48, cao - 10)):
        for x in range(-18, 19):
            for z in range(-18, 19):
                d = math.hypot(x, z)
                lech = abs((math.degrees(math.atan2(z, x)) - huong + 180) % 360 - 180)
                if lech > mo or not 10.5 <= d <= 14.6 + 0.7 * math.sin(lech / 6):
                    continue
                h = round(dinh * (1 - 0.7 * (lech / mo) ** 2)) - int(k.hat(x, z, 41) * gay * 0.5)
                for y in range(h + 1):
                    # thớ toác ở mặt trong: càng lên càng mỏng
                    if d < 10.5 + 2.2 * y / dinh and y > 4:
                        continue
                    go(k, (x, y, z))
    for i in range(ts["so_canh"]):
        dong = i % 2 == 0
        g = (-34 + 34 * (i // 2)) if dong else (148 + 30 * (i // 2))
        ux, uz = quay_do(g)
        y = (18 if dong else 11) + (i // 2) * 3
        canh(k, (ux * 13, y, uz * 13), (ux * 20, y + 5 + i % 3, uz * 20), 1.6, 0.6)
        canh(k, (ux * 17, y + 3, uz * 17), (ux * 18 - uz * 4, y + 9, uz * 18 + ux * 4), 0.9, 0.5)
        # cành thấp chĩa vào sân treo đèn
        canh(k, (ux * 12, 7, uz * 12), (ux * 7.5, 8, uz * 7.5), 1.0, 0.6)
        treo_den(k, (round(ux * 7.5), 8, round(uz * 7.5)), 3)
    loi_di(k, (0, 9), (0, 20), rong=2, cao=4)
    # đường luồn qua chân nửa đông: ra phía sau thân mà không qua cửa
    loi_di(k, (9, 0), (18, 0), rong=1, cao=3)
    # gác trong thớ gỗ phía đông
    for x in range(7, 12):
        for z in range(3, 8):
            if math.hypot(x, z) <= 12.5:
                go(k, (x, 9, z))
                k.khoet((x, 10, z), (x, 11, z))
    for y in range(1, 10):
        go(k, (10, y, 6))
    k.thang_leo((9, 1, 6), 9, "west")
    k.khoet((9, 10, 6), (9, 11, 6))
    k.ruong((9, 10, 4), 3, "west")
    treo_den(k, (8, 13, 3), 2)
    for x in range(9, 13):
        go(k, (x, 13, 3))
    k.ruong((-9, 1, -5), 1, "east")
    # bia mộ cũ rải trong sân, đủ che một người
    for x, z, h in ((-6, 4, 2), (-4, -8, 2), (5, -6, 2), (6, 3, 1), (-7, -2, 1), (2, 8, 2), (-3, 7, 1)):
        k.hop((x, 1, z), (x, h, z), "cot")
        k.dat((x, h + 1, z), "cobbled_deepslate_slab")
    for x, z in ((0, -13), (-3, 18), (3, 14)):
        coc_den(k, x, z)
    for x, z in ((4, 4), (-4, 4), (-4, -4), (4, -4)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 20))


def dang_do(k, ts):
    so = ts["so_canh"]
    # khoảng tuyết quang phía nam thân đổ: chỗ quái ra
    for x in range(-16, 13):
        for z in range(4, 17):
            if (x + 2) ** 2 / 225 + (z - 9) ** 2 / 64 <= 1:
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, 6, z))
    # thân nằm dọc trục đông tây, thon dần về ngọn phía tây, ruột đi được
    for x in range(-15, 12):
        r = 4.3 + 1.3 * (x + 15) / 27
        for y in range(0, 12):
            for z in range(-7, 8):
                d = math.hypot(y - 3.5, z)
                if d > r + 0.3 * math.sin(x * 1.7 + z):
                    continue
                if y == 0 or d > r - 1.7:
                    go(k, (x, y, z))
                else:
                    k.khi((x, y, z))
    # miệng gãy phía tây lởm chởm
    for x in range(-19, -15):
        for y in range(0, 10):
            for z in range(-6, 7):
                d = math.hypot(y - 3.5, z)
                if 2.9 < d <= 4.4 and k.hat(y, z, 51) * ts["gay"] >= -15 - x:
                    go(k, (x, y, z))
        for z in range(-2, 3):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
    # mâm rễ dựng đứng ở đầu đông
    cao = ts["cao"]
    for y in range(0, cao + 1):
        for z in range(-10, 11):
            if math.hypot((y - 3) * 0.95, z) <= cao - 3.5 + k.hat(y // 2, z // 2, 52) * 2 - 1:
                for x in (12, 13):
                    go(k, (x, y, z))
    for i in range(7):
        uz, uy = quay_do(15 + 25 * i)
        canh(k, (13, max(0.0, 3 + uy * 7), uz * 7), (17 + i % 2 * 2, max(0.0, 3 + uy * 11), uz * 11), 1.4, 0.6)
    k.khoet((12, 1, -1), (13, 3, 1))
    k.hop((14, 0, -2), (18, 0, 2), "san")
    k.khoet((14, 1, -1), (18, 3, 1))
    # cành chĩa lên từ lưng thân
    for i in range(so):
        x = -13 + 5 * i
        z = -3 if i % 2 else 2
        canh(k, (x, 7, z * 0.5), (x - 3 + i, 14 - (i % 3) * 2, z * 2.6), 1.3, 0.5)
    # hai lỗ mục bên hông làm lối tắt ra khoảng quang
    for x in (-9, 4):
        k.khoet((x, 1, 2), (x + 1, 3, 6))
        k.hop((x, 0, 2), (x + 1, 0, 6), "san")
    # nhánh cụt bên bắc là chỗ nấp, có rương
    for x in range(-4, 1):
        for y in range(0, 6):
            for z in range(-10, -3):
                if math.hypot(x + 2, y - 2) <= 3.2:
                    go(k, (x, y, z))
    k.khoet((-3, 1, -9), (-1, 2, -3))
    k.hop((-3, 0, -9), (-1, 0, -3), "san")
    k.ruong((-2, 1, -9), 2, "south")
    k.den((-3, 1, -8))
    # leo lỗ thủng trên lưng thân lên lấy rương
    thang_truc(k, 8, -2, "south", 10)
    k.hop((5, 9, -1), (10, 9, 1), VO[k.vung][1])
    k.khoet((5, 10, -1), (10, 11, 1))
    k.thang_leo((8, 1, -2), 10, "south")
    k.khoet((8, 11, -2), (8, 11, -2))
    k.ruong((5, 10, 0), 1, "east")
    k.den((10, 10, 1))
    for x in (-13, -6, 2, 9):
        go(k, (x, 7, 0))
        treo_den(k, (x, 7, 0), 1)
    # tuyết đọng trên lưng
    for x in range(-15, 12):
        for z in range(-4, 5):
            tren = next((y for y in range(12, 4, -1) if k.co((x, y, z))), None)
            if tren and not k.co((x, tren + 1, z)) and k.o.get((x, tren + 1, z)) is None and k.hat(x // 2, z // 2, 53) < 0.4:
                k.dat((x, tren + 1, z), "snow_block")
    for x, z in ((-2, 9), (-10, 10), (7, 9)):
        k.moc("be", (x, 1, z))
    loi_di(k, (-2, 12), (-2, 17), rong=1)
    k.moc("cua", (-2, 1, 17))


def dang_thap(k, ts):
    cao, gay = ts["cao"], ts["gay"]
    san(k, 0, 0, 9.5, cao=4)
    than(k, 0, 0, cao + gay // 2, 7.2, 4.6, 1.7, gay)
    for i in range(6):
        ux, uz = quay_do(60 * i + 30)
        canh(k, (ux * 5, 3, uz * 5), (ux * 11, 0, uz * 11), 1.7, 0.8)
    loi_di(k, (0, 3), (0, 18), rong=1)
    loi_di(k, (-9, 0), (-3, 0), rong=0, cao=2)  # khe nứt phía tây
    # bốn cành đi ra được, mỗi cành một độ cao và một hướng
    canh_di = [(7, (1, 0), 17), (13, (-1, 0), 16), (19, (0, 1), 15), (25, (1, -1), 10)][:ts["so_canh"]]
    tren = canh_di[-1][0] + 1
    chua = {(0, -3)}
    for y, _, _ in canh_di:
        tang(k, 0, 0, y, 3.6, chua)
    mat = []
    for y, (dx, dz), dai in canh_di:
        cuoi = (dx * dai, y, dz * dai)
        canh(k, (dx * 3, y - 2, dz * 3), (cuoi[0], y - 1, cuoi[2]), 1.8, 1.0)
        for t in range(2, dai + 1):
            for v in (-1, 0, 1):
                x, z = dx * t - (dz * v if not (dx and dz) else 0), dz * t + (dx * v if not (dx and dz) else 0)
                o = [(x, z)] if not (dx and dz) else [(x + v, z), (x, z)]
                for a, b in o:
                    go(k, (a, y, b))
                    k.khoet((a, y + 1, b), (a, y + 2, b))
        for x in range(-2, 3):
            for z in range(-2, 3):
                if abs(x) + abs(z) < 4:
                    go(k, (cuoi[0] + x, y, cuoi[2] + z))
                    k.khoet((cuoi[0] + x, y + 1, cuoi[2] + z), (cuoi[0] + x, y + 2, cuoi[2] + z))
        canh(k, (cuoi[0] + dx * 2, y, cuoi[2] + dz * 2), (cuoi[0] + dx * 3, y + 5, cuoi[2] + dz * 3), 0.8, 0.5)
        treo_den(k, (cuoi[0], y - 2, cuoi[2]), 2)
        treo_den(k, (dx * (dai // 2), y - 2, dz * (dai // 2)), 1)
        mat.append((cuoi[0], y + 1, cuoi[2]))
    thang_truc(k, 0, -3, "south", tren + 1)
    for y, _, _ in canh_di:
        k.khoet((0, y + 1, -2), (0, y + 2, -2))
    k.ruong((-2, tren, 1), 3, "east")
    k.den((-2, tren, -1))
    k.ruong((3, 1, -2), 2, "west")
    for y in (5, 11, 17, 23):
        # sáng nhất là cạnh thang; chỗ ấy đã khoét thành lối đi thì dời sang khối thân cây gần nhất
        k.dat(min((p for p in k.o_hop((-5, y, -5), (5, y, 0)) if k.dac(p) and p[0]), key=lambda p: (math.dist(p, (-1, y, -3)), p)), "sang")
    k.dat((2, 0, -2), "sang")
    for x, z in ((-3, 9), (3, 12)):
        coc_den(k, x, z)
    k.moc("be", (-2, 1, 2))
    for p in mat:
        k.moc("be", p)
    k.moc("cua", (0, 1, 18))


def dang_vong(k, ts):
    dinh, dai = ts["cao"], 19
    mat = lambda x: round(dinh * math.cos(math.pi * x / (2 * dai)))
    # bãi cát đáy biển dưới cầu
    for x in range(-22, 23):
        for z in range(-7, 8):
            if (x / 22) ** 2 + (z / 7) ** 2 <= 1:
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, 4, z))
    # thân uốn cong: lưng phẳng đi được, bụng dày ở chân và mảnh dần lên đỉnh
    for x in range(-dai, dai + 1):
        h = mat(x)
        day = 2 + round(2 * abs(x) / dai)
        for z in range(-3, 4):
            sau = day - (abs(z) >= 2)
            for y in range(max(0, h - sau), h + 1):
                if abs(z) < 3 or y < h:
                    go(k, (x, y, z))
            if abs(z) <= 2:
                k.khoet((x, h + 1, z), (x, h + 3, z))
        if x % 4 == 0 and abs(x) > 5:
            for z in (-3, 3):
                go(k, (x, h, z))
                go(k, (x, h + 1, z))
    # trụ rỗng đỡ đỉnh, là trục đứng của cây
    than(k, 0, 0, dinh, 5.6, 4.4, 1.6, 0)
    # tổ gỗ trên đỉnh
    for x in range(-5, 6):
        for z in range(-5, 6):
            d = math.hypot(x, z)
            if d <= 5.4:
                go(k, (x, dinh, z))
                k.khoet((x, dinh + 1, z), (x, dinh + 3, z))
                if d > 4.4 and abs(z) > 2:
                    go(k, (x, dinh + 1, z))
    # cành bị dòng chảy quật cùng một phía, từ lưng cầu vươn lên và ra nam
    for i in range(ts["so_canh"]):
        x = (-14, -9, -5, 5, 9, 14)[i]
        h = mat(x)
        canh(k, (x, h - 1, -3), (x + 5, h + 6 + (i % 3) * 2, -8 - i % 2 * 2), 1.4, 0.5)
        canh(k, (x + 3, h + 3, -6), (x + 9, h + 4, -9), 0.8, 0.5)
    for i in range(5):
        ux, uz = quay_do((150, 200, 340, 25, 90)[i])
        canh(k, (ux * 18, 2, uz * 3), (ux * 21, 0, uz * 11), 1.6, 0.7)
    loi_di(k, (-22, 0), (-19, 0), rong=1)
    loi_di(k, (19, 0), (22, 0), rong=1)
    loi_di(k, (0, 4), (0, 8), rong=1)
    thang_truc(k, 0, -3, "south", dinh + 1)
    k.khoet((0, dinh + 2, -3), (0, dinh + 3, -3))
    k.ruong((-3, 1, 0), 2, "east")
    treo_den(k, (0, dinh - 2, 1), 2)
    k.ruong((3, dinh + 1, 3), 3, "north")
    for x, z in ((-3, -3), (-3, 3)):
        go(k, (x, dinh + 1, z))
        k.den((x, dinh + 2, z))
    for x in (-13, -7, 7, 13):
        for z in (-3, 3):
            treo_den(k, (x, mat(x) - 1, z), 2)
    k.co_y_treo((-22, 0, -12), (22, dinh + 12, 12), "cầu cong, cành vươn khỏi lưng cầu")
    k.moc("be", (0, dinh + 1, 0))
    k.moc("cua", (-22, 1, 0))
    k.moc("cua", (0, 1, 8))


def dang_rung(k, ts):
    cao, gay = ts["cao"], ts["gay"]
    tru = [(0, -13, cao), (-13, 9, cao - 7), (13, 9, cao - 12)]
    san(k, 0, 0, 12, cao=5)
    for i, (x, z, c) in enumerate(tru):
        san(k, x, z, 6.5, cao=3)
        than(k, x, z, c, 5.8, 4.3, 1.6, gay, mo=i * 2)
        for j in range(4):
            ux, uz = quay_do(90 * j + 40 * i + 20)
            canh(k, (x + ux * 4, 3, z + uz * 4), (x + ux * 9, 0, z + uz * 9), 1.5, 0.7)
    # ba cành làm cầu: hai cầu cao, một cầu thấp
    for a, b, y in ((0, 1, 11), (0, 2, 11), (1, 2, 7)):
        pa, pb = (tru[a][0], tru[a][1]), (tru[b][0], tru[b][1])
        d = math.dist(pa, pb)
        ngang = (-(pb[1] - pa[1]) / d, (pb[0] - pa[0]) / d)
        canh(k, (pa[0], y - 2, pa[1]), ((pa[0] + pb[0]) / 2, y - 1.4, (pa[1] + pb[1]) / 2), 2.0, 1.1)
        canh(k, ((pa[0] + pb[0]) / 2, y - 1.4, (pa[1] + pb[1]) / 2), (pb[0], y - 2, pb[1]), 1.1, 2.0)
        for s in range(int(d * 2) + 1):
            t = s / int(d * 2)
            if not 3 <= t * d <= d - 3:
                continue
            for v in (-1, 0, 1):
                x = round(pa[0] + (pb[0] - pa[0]) * t + ngang[0] * v)
                z = round(pa[1] + (pb[1] - pa[1]) * t + ngang[1] * v)
                go(k, (x, y, z))
                k.khoet((x, y + 1, z), (x, y + 2, z))
        treo_den(k, (round((pa[0] + pb[0]) / 2), y - 3, round((pa[1] + pb[1]) / 2)), 1)
    for i, (x, z, c) in enumerate(tru):
        muc = (11,) if i == 0 else (7, 11)
        for y in muc:
            tang(k, x, z, y, 3.0, {(x, z - 2)})
        thang_truc(k, x, z - 2, "south", max(muc) + 1)
        # cửa trên tầng: khoét vỏ về phía hai thân kia
        for j, (ox, oz, _) in enumerate(tru):
            if j == i:
                continue
            y = 11 if 0 in (i, j) else 7
            d = math.dist((x, z), (ox, oz))
            for s in range(2, 8):
                px, pz = round(x + (ox - x) * s / d), round(z + (oz - z) * s / d)
                for dx, dz in ((0, 0), (1, 0), (0, 1)):
                    if (px + dx, pz + dz) != (x, z - 3):
                        go(k, (px + dx, y, pz + dz))
                        k.khoet((px + dx, y + 1, pz + dz), (px + dx, y + 2, pz + dz))
        # cửa đất nhìn vào khoảng giữa
        d = math.hypot(x, z)
        for s in range(2, 9):
            px, pz = round(x - x * s / d), round(z - z * s / d)
            for dx, dz in ((0, 0), (1, 0)):
                k.khoet((px + dx, 1, pz + dz), (px + dx, 3, pz + dz))
                k.dat((px + dx, 0, pz + dz), "san")
        k.dat((x, 0, z), "sang")
        treo_den(k, (x + 3, 6, z), 2)
    for x in range(10, 14):
        go(k, (x, 6, 9))
    k.ruong((2, 12, -13), 2, "west")
    k.den((-2, 12, -13))
    k.ruong((15, 1, 10), 1, "west")
    for x, z, h in ((-4, -3, 2), (5, -2, 2), (0, 5, 2)):
        k.hop((x, 1, z), (x + 1, h, z), "trang_tri")
    loi_di(k, (0, 10), (0, 19), rong=1)
    for x, z in ((-3, 13), (3, 17)):
        coc_den(k, x, z)
    for x, z in ((0, 0), (-6, 2), (6, 2)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 19))


def dang_chan(k, ts):
    cao, gay = ts["cao"], ts["gay"]
    san(k, 0, 0, 16, cao=9)
    # bốn rễ lớn chống thân lên khỏi mặt đất
    for i in range(ts["so_canh"]):
        ux, uz = quay_do(360 * i / ts["so_canh"] + 45)
        canh(k, (ux * 23, 0, uz * 23), (ux * 15, 10, uz * 15), 2.8, 2.4)
        canh(k, (ux * 15, 10, uz * 15), (ux * 5.5, 17, uz * 5.5), 2.4, 2.6)
    than(k, 0, 0, cao - 14, 8.4, 5.4, 1.8, gay, y0=14)
    for x in range(-7, 8):
        for z in range(-7, 8):
            d = math.hypot(x, z)
            if d <= 7.2:
                go(k, (x, 14, z))
                if d <= 5.6:
                    go(k, (x, 15, z))
    # ống đồng quấn quanh thân, máy cũ còn bám trên cây
    for y in (20, 28):
        for g in range(0, 360, 4):
            x, z = (round(v) for v in quay_do(g, 7.6 if y == 20 else 6.4))
            for p in cot_song((x, y, z), tuple([round(x * 0.8), y, round(z * 0.8)])):
                if not k.co(p):
                    k.dat(p, "waxed_weathered_cut_copper")
    for g, y in ((10, 25), (140, 31), (250, 23)):
        ux, uz = quay_do(g)
        canh(k, (ux * 5, y, uz * 5), (ux * 14, y + 5, uz * 14), 1.5, 0.6)
        k.dat((round(ux * 14), y + 6, round(uz * 14)), "waxed_copper_grate")
    # ống rễ rỗng phía bắc: thang lên bụng cây
    for y in range(0, 16):
        for x in range(-2, 3):
            for z in range(-12, -7):
                if max(abs(x), abs(z + 10)) == 2 or abs(x) + abs(z + 10) == 2:
                    go(k, (x, y, z))
                elif y == 0:
                    k.dat((x, y, z), "san")
                else:
                    k.khi((x, y, z))
    k.khoet((0, 1, -9), (0, 3, -8))
    thang_truc(k, 0, -11, "south", 16)
    # sàn trong lòng cây ở lớp 16, cầu nối từ ống thang vào
    tang(k, 0, 0, 16, 5.0)
    for z in range(-10, -4):
        for x in (-1, 0, 1):
            if (x, z) != (0, -11):
                if not (x == 0 and z == -10):
                    go(k, (x, 15, z))
                    k.khoet((x, 16, z), (x, 18, z))
    go(k, (0, 15, -10))
    k.khoet((0, 16, -10), (0, 18, -10))
    k.khoet((0, 17, -11), (0, 18, -11))
    k.thang_leo((0, 15, -11), 2, "south")
    go(k, (0, 15, -12))
    go(k, (0, 16, -12))
    # gác trên cùng
    tang(k, 0, 0, 23, 4.4, {(0, 3)})
    for y in range(17, 24):
        go(k, (0, y, 4))
        k.khoet((0, y, 3), (0, y, 3))
    k.thang_leo((0, 17, 3), 7, "north")
    k.khoet((0, 24, 3), (0, 25, 3))
    k.ruong((-3, 17, 2), 2, "east")
    k.ruong((0, 24, -3), 3, "south")
    k.den((2, 24, -2))
    k.den((3, 17, 0))
    for y in (19, 26):
        for huong in NGANG:
            dx, _, dz = HUONG[huong]
            for s in range(3, 9):
                if not k.dac(cong((0, y, 0), (dx * s, 0, dz * s))):  # chừa thang, chỉ khảm vào gỗ đặc
                    continue
                k.dat((dx * s, y, dz * s), "sang")
                break
    loi_di(k, (0, 12), (0, 23), rong=1)
    for g in (0, 90, 180, 270):
        x, z = (round(v) for v in quay_do(g, 6))
        treo_den(k, (x, 14, z), 5)
    for x, z, dx, dz in ((-10, 0, 0, 1), (10, -1, 0, 1), (-1, 10, 1, 0)):
        k.hop((x, 1, z), (x + dx * 2, 2, z + dz * 2), "trang_tri")
    for x, z in ((-4, 20), (4, 17)):
        coc_den(k, x, z)
    for x, z in ((5, 5), (-5, 5), (-5, -5), (5, -5)):
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 23))


DANG = {"goc": dang_goc, "che": dang_che, "do": dang_do, "thap": dang_thap, "vong": dang_vong, "rung": dang_rung, "chan": dang_chan}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](k, ts)
    k.don_vun(12)
    return k
