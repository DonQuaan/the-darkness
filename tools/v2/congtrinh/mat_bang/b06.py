"""b06 Lò Đúc Vương: lò cao đứng giữa hồ lửa (một biến thể là hồ nước vì lò đã tắt).

Một hồ có bờ (hàm khoảng cách sd: <= 0 là hồ, 0..3 là bờ), lò hay cụm lò ở giữa, cầu từ bờ vào, ruột lò là phòng vòng quanh lõi.
Tham số đổi SƠ ĐỒ: dang (hình bao và cách đặt khối cao), cau (số cầu), vanh (vành ngoài "kin" có tường, "ho" chỉ còn trụ).
Cửa chính luôn ở nam (+z). Lớp y = -1 là đáy hồ, y = 0 là mặt hồ và mặt bờ."""
import math

from nen import Khuon

BIEN_THE = [
    {"dang": "non", "cau": 1, "vanh": "kin", "hang": 3},
    {"dang": "vo", "cau": 2, "vanh": "ho", "hang": 2},
    {"dang": "chen", "cau": 4, "vanh": "kin", "hang": 3},
    {"dang": "coc", "cau": 3, "vanh": "ho", "hang": 4},
    {"dang": "xuong", "cau": 2, "vanh": "ho", "hang": 2},
    {"dang": "ba", "cau": 3, "vanh": "ho", "hang": 2},
    {"dang": "ong", "cau": 1, "vanh": "kin", "hang": 1},
]
LUA = "lava"
TRAN = 6  # lớp trần phòng vòng: người đi từ y = 1 tới y = 5


def tron(x, z):
    return math.hypot(x, z)


def vuong(x, z):
    return max(abs(x), abs(z))


def bat_giac(x, z):
    return max(abs(x), abs(z), (abs(x) + abs(z)) * 0.7071)


def o_quanh(cx, cz, r, hinh=tron):
    n = math.ceil(r)
    for x in range(cx - n, cx + n + 1):
        for z in range(cz - n, cz + n + 1):
            d = hinh(x - cx, z - cz)
            if d <= r:
                yield x, z, d


# ---------------------------------------------------------------- hồ, bờ, cầu
def ho_lua(k, sd, hop, long=LUA, tuong=0, cua_bo=()):
    """Đáy, mặt hồ, bờ rộng 3; tuong > 0 thì có tường vành cao chừng ấy, chừa chỗ cầu cắm vào (cua_bo: các ô giữa cầu trên bờ)."""
    x0, x1, z0, z1 = hop
    bo = []
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            d = sd(x, z)
            if d > 3:
                continue
            k.khoet((x, 1, z), (x, 8, z))
            k.dat((x, -1, z), "tuong")
            if d <= 0:
                k.dat((x, 0, z), long)
            else:
                k.dat((x, 0, z), "nhan" if d <= 1 else "san")
                bo.append((x, z, d))
    for x, z, d in bo:
        if tuong and d > 1.6 and not any(vuong(x - a, z - b) <= 2 for a, b in cua_bo):
            cot = (x * 3 + z * 5) % 11 == 0
            for y in range(1, tuong + 1 + cot):
                k.dat((x, y, z), "cot" if cot else "tuong")
            if cot:
                k.den((x, tuong + 2, z))
    return bo


def tru_vanh(k, sd, bo, goc, cao, tranh=()):
    """Vành hở: chỉ còn trụ rải quanh bờ, cao thấp lệch nhau."""
    for i, g in enumerate(goc):
        c, s = math.cos(math.radians(g)), math.sin(math.radians(g))
        t = 0.0
        while sd(round(c * t), round(s * t)) <= 1.6:
            t += 0.5
        x, z = round(c * t), round(s * t)
        if any(vuong(x - a, z - b) <= 3 for a, b in tranh):
            continue
        h = cao - (0, 2, 1, 3)[i % 4]
        for y in range(1, h + 1):
            k.dat((x, y, z), "cot")
        k.dat((x, h + 1, z), "nhan")
        if i % 2 == 0:
            k.den((x, h + 2, z))


def cau(k, a, b, rong=1, den=True):
    """Cầu phẳng ở y = 0 từ a tới b (x, z), rộng 2 * rong + 1; cột thấp hai bên, cách quãng có đèn."""
    dx, dz = b[0] - a[0], b[1] - a[1]
    n = max(1, round(math.hypot(dx, dz) * 2))
    ux, uz = dx / math.hypot(dx, dz), dz / math.hypot(dx, dz)
    mat = set()
    for i in range(n + 1):
        t = i / n
        for v in range(-rong, rong + 1):
            mat.add((round(a[0] + dx * t - uz * v), round(a[1] + dz * t + ux * v)))
    for x, z in sorted(mat):
        k.dat((x, -1, z), "tuong")
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, 4, z))
    for i in range(3, n - 4, 8):
        t = i / n
        for v in (-rong - 1, rong + 1):
            x, z = round(a[0] + dx * t - uz * v), round(a[1] + dz * t + ux * v)
            if (x, z) in mat:
                continue
            k.hop((x, -1, z), (x, 0, z), "cot")
            k.dat((x, 1, z), "rao")
            if den:
                k.den((x, 2, z))


def mang_rot(k, a, b):
    """Máng rót cũ rộng một ô bắc qua hồ: đường tắt, đi phải cẩn thận."""
    n = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
    cu = None
    for i in range(n + 1):
        x, z = round(a[0] + (b[0] - a[0]) * i / n), round(a[1] + (b[1] - a[1]) * i / n)
        for q in ([(x, cu[1])] if cu and cu[0] != x and cu[1] != z else []) + [(x, z)]:
            k.dat((q[0], -1, q[1]), "tuong")
            k.dat((q[0], 0, q[1]), "cot")
            k.khoet((q[0], 1, q[1]), (q[0], 3, q[1]))
        cu = (x, z)


# ---------------------------------------------------------------- lò
def lo(k, cx, cz, r0, r1, cao, hinh=tron, loi=1.6, mieng=True, do_cao=None, dai=7, khe=True, ruot=LUA):
    """Thân lò thon từ bán kính r0 xuống r1, dày 2; ruột có phòng vòng quanh lõi, trên trần là ống rỗng; miệng đầy lửa.
    do_cao(góc) cho thân bị vỡ lệch. Trả về bán kính trong của phòng vòng."""
    n = math.ceil(r0) + 1
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = hinh(x, z)
            g = math.degrees(math.atan2(z, x)) % 360
            h = do_cao(g) if do_cao else cao
            if d <= r0 + 1:
                k.dat((cx + x, -1, cz + z), "tuong")
                k.dat((cx + x, 0, cz + z), "san")
            for y in range(1, max(h, TRAN) + 1):
                r = r0 + (r1 - r0) * y / cao
                vong = dai and y % dai == 0
                if d > r + (0.8 if vong or (mieng and y > cao - 2) else 0):
                    if d <= r0:
                        k.khi((cx + x, y, cz + z))
                    continue
                p = (cx + x, y, cz + z)
                if d > r - 2:
                    if y <= h:
                        k.dat(p, "cot" if vong or (mieng and y > cao - 2) or (min(abs(x), abs(z)) == 0 and y < h - 3) else "tuong")
                elif y < TRAN and d <= loi:
                    k.dat(p, "nhan" if y in (1, 4) else "tuong")
                elif y == TRAN:
                    k.dat(p, "sang" if (x % 4 == 2 and z % 4 == 0) else "mai")
                    k.giu(p, p)
                elif mieng and y == cao - 3:
                    k.dat(p, "tuong")
                elif mieng and y == cao - 2:
                    k.dat(p, ruot)
                else:
                    k.khi(p)
    if mieng:
        k.giu((cx - n, cao - 3, cz - n), (cx + n, cao, cz + n))
    if khe and cao > TRAN + 6:
        for hx, hz in ((1, 1), (-1, 1), (1, -1), (-1, -1)):
            for y in range(TRAN + 3, cao - 5, 6):
                if do_cao and y + 2 > do_cao(math.degrees(math.atan2(hz, hx)) % 360):
                    continue
                r = r0 + (r1 - r0) * y / cao
                t = 0
                while hinh((t + 1) * hx, (t + 1) * hz) <= r:
                    t += 1
                for dy in (0, 1):
                    k.dat((cx + hx * t, y + dy, cz + hz * t), "sang")
    return r0 - 2


def cua_lo(k, cx, cz, r0, huong, rong=3):
    """Cửa vòm xuyên vách lò, treo đèn hai bên."""
    dx, dz = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[huong]
    ngoai = math.floor(r0) + 1
    vao = {"south": "north", "north": "south", "east": "west", "west": "east"}[huong]
    k.cong_vom((cx + dx * ngoai, 1, cz + dz * ngoai), vao, rong, 4, 4)
    for v in (-(rong // 2 + 1), rong // 2 + 1):
        x, z = cx + dx * ngoai - dz * v, cz + dz * ngoai + dx * v
        k.hop((x, 0, z), (x, 1, z), "cot")
        k.den((x, 2, z))


def nap(k, cho):
    """Vài mảng khuôn đúc bỏ lại cao hai khối, đủ nấp một người."""
    for x, z, ngang in cho:
        for v in (0, 1):
            q = (x + v, z) if ngang else (x, z + v)
            k.hop((q[0], 1, q[1]), (q[0], 2 - v, q[1]), "trang_tri")


def be(k, x, z, y=1):
    k.dat((x, y - 1, z), "nhan")
    k.moc("be", (x, y, z))


# ---------------------------------------------------------------- bảy sơ đồ
def non(k, ts):
    """Một lò nón cao giữa hồ tròn, vành kín, một cầu."""
    sd = lambda x, z: tron(x, z) - 19
    ho_lua(k, sd, (-22, 22, -22, 22), tuong=4, cua_bo=[(0, 21)])
    r = lo(k, 0, 0, 9.5, 5, 34)
    cau(k, (0, 10), (0, 20))
    mang_rot(k, (-20, 0), (-9, 0))
    cua_lo(k, 0, 0, 9.5, "south")
    cua_lo(k, 0, 0, 9.5, "west", 1)
    k.lam_cu("east", 0.35, 0.2)
    k.ruong((0, 1, -round(r)), ts["hang"], "south")
    k.ruong((round(r), 1, 0), 2, "west")
    be(k, 3, -3)
    nap(k, [(-5, 2, False), (3, 4, True)])
    for x, z in ((0, 4), (0, -4), (4, 0), (-4, 0)):
        k.den((x, TRAN, z), xich=1)
    k.moc("cua", (0, 1, 22))


def vo(k, ts):
    """Lò vỡ một nửa: vách tây còn đứng cao, vách đông chỉ còn chân, gạch đổ lan sang hồ."""
    sd = lambda x, z: vuong(x, z * 1.45) - 19
    bo = ho_lua(k, sd, (-22, 22, -17, 17))

    def cao(g):
        lech = abs((g - 180 + 180) % 360 - 180)
        return 29 - int(lech / 9) if lech < 100 else 6 + (int(g) // 23) % 3

    r = lo(k, -5, 0, 10, 7, 29, do_cao=cao, mieng=False)
    cau(k, (-5, 10), (-5, 15))
    cau(k, (-5, -10), (-5, -15))
    mang_rot(k, (5, 0), (21, 0))
    tru_vanh(k, sd, bo, range(8, 360, 30), 6, tranh=[(-5, 16), (-5, -16), (21, 0)])
    cua_lo(k, -5, 0, 10, "south")
    cua_lo(k, -5, 0, 10, "north")
    cua_lo(k, -5, 0, 10, "east")
    for x, z, h in ((14, 6, 3), (8, 8, 1)):
        for a, b, d in o_quanh(x, z, 2.6):
            k.hop((a, -1, b), (a, max(0, round(h - d)), b), "tuong")
    k.lam_cu("east", 0.55, 0.45)
    k.ruong((-5 - round(r), 1, 0), ts["hang"], "east")
    mang_rot(k, (9, 0), (9, -7))
    for a, b, d in o_quanh(9, -7, 2.6):
        k.hop((a, -1, b), (a, max(0, round(2 - d)), b), "tuong")
    k.ruong((9, 3, -7), 1, "west")
    be(k, -5, 4)
    nap(k, [(-11, 2, False), (-3, -5, True)])
    for x, z in ((-5, 5), (-10, 0), (-5, -5)):
        k.den((x, TRAN, z), xich=1)
    k.moc("cua", (-5, 1, 15))


def chen(k, ts):
    """Chén đúc vuông: sân giữa, hành lang vòng có mái, bốn ống khói đứng ở bốn góc hồ, bốn cầu."""
    sd = lambda x, z: vuong(x, z) - 19
    ho_lua(k, sd, (-22, 22, -22, 22), tuong=3, cua_bo=[(0, 21), (0, -21), (21, 0), (-21, 0)])
    for x, z, d in o_quanh(0, 0, 13, bat_giac):
        k.dat((x, -1, z), "tuong")
        k.dat((x, 0, z), "cot" if 6 <= d < 7 else "san")
        for y in range(1, 10):
            k.khi((x, y, z))
        if d > 11.5:
            for y in range(1, 9 if (x + z) % 3 else 10):
                k.dat((x, y, z), "tuong")
        elif 7 < d <= 8.5:
            for y in range(1, 6):
                if y < 3 or (x + z) % 4 < 2:
                    k.dat((x, y, z), "cot")
                else:
                    k.dat((x, 5, z), "mai")
        if 7 < d <= 11.5:
            k.dat((x, TRAN, z), "sang" if (x % 6 == 0 and z % 6 == 0) or d == 10 and (x == 0 or z == 0) else "mai")
            k.giu((x, TRAN, z), (x, TRAN, z))
    for sx in (-1, 1):
        for sz in (-1, 1):
            lo(k, sx * 14, sz * 14, 4.2, 3, 30, loi=0, dai=6, khe=False)
            for y in (12, 13, 20, 21):
                k.dat((sx * 14 - sx * 3, y, sz * 14), "sang")
    for a, b in (((0, 13), (0, 20)), ((0, -13), (0, -20)), ((13, 0), (20, 0)), ((-13, 0), (-20, 0))):
        cau(k, a, b)
    for h in ("south", "north", "east", "west"):
        dx, dz = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[h]
        for t in range(7, 14):
            for v in (-1, 0, 1):
                k.khoet((dx * t - dz * v, 1, dz * t + dx * v), (dx * t - dz * v, 4 - abs(v), dz * t + dx * v))
    for x, z, _ in o_quanh(0, 0, 2.2):
        k.dat((x, 1, z), "tuong")
    for x, z, _ in o_quanh(0, 0, 1.2):
        k.dat((x, 1, z), LUA)
    k.giu((-3, 1, -3), (3, 1, 3))
    mang_rot(k, (10, -19), (10, -10))
    k.khoet((10, 1, -12), (10, 3, -9))
    k.lam_cu("north", 0.3, 0.15)
    k.ruong((-9, 1, -5), ts["hang"], "east")
    k.ruong((9, 1, 5), 2, "west")
    k.ruong((5, 1, -9), 1, "south")
    for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        be(k, x, z)
    nap(k, [(-9, 4, False), (9, -5, False), (3, 9, True), (-5, -10, True)])
    for x, z in ((-9, -2), (9, 2), (-2, 9), (2, -9)):
        k.den((x, TRAN, z), xich=1)
    k.moc("cua", (0, 1, 22))


def coc(k, ts):
    """Vương miện cọc lò: lò vòm thấp giữa mâm tròn, tám cọc nhọn cắm trong hồ, ba cầu chia ba, không tường vành."""
    sd = lambda x, z: tron(x, z) - 19
    ho_lua(k, sd, (-22, 22, -22, 22))
    for x, z, d in o_quanh(0, 0, 12.3):
        k.dat((x, -1, z), "tuong")
        k.dat((x, 0, z), "cot" if 11 < d else "san")
    r = lo(k, 0, 0, 7, 6.4, 8, mieng=False, dai=0, khe=False)
    for x, z, d in o_quanh(0, 0, 7):
        for y in range(TRAN + 1, TRAN + 7):
            if d * d + ((y - TRAN) * 1.2) ** 2 <= 49 and d > 2:
                k.dat((x, y, z), "mai")
    for x, z, d in o_quanh(0, 0, 3.2):
        for y in range(TRAN + 1, 19):
            if d > 1.4:
                k.dat((x, y, z), "cot" if y in (12, 18) else "tuong")
            else:
                k.dat((x, y, z), LUA if y == 17 else "tuong" if y < 17 else "minecraft:air")
    k.giu((-4, 15, -4), (4, 18, 4))
    for i in range(8):
        g = math.radians(45 * i + 22.5)
        x, z = round(math.cos(g) * 16), round(math.sin(g) * 16)
        cao = 27 if i % 2 == 0 else 15
        for y in range(-1, cao + 1):
            rr = 0.4 + 2.4 * (1 - max(0, y) / cao)
            for a, b, _ in o_quanh(x, z, rr):
                k.dat((a, y, b), "sang" if y == cao - 4 else "cot" if y % 8 == 0 else "tuong")
        k.den((x, cao + 1, z))
    for g in (90, 210, 330):
        c, s = math.cos(math.radians(g)), math.sin(math.radians(g))
        cau(k, (round(c * 11.5), round(s * 11.5)), (round(c * 20), round(s * 20)))
    for h in ("south", "east", "west"):
        cua_lo(k, 0, 0, 7, h)
    mang_rot(k, (0, -20), (0, -12))
    k.lam_cu("west", 0.25, 0.1)
    k.ruong((0, 1, -round(r)), ts["hang"], "south")
    k.ruong((-3, 1, -3), 2, "east")
    for x, z in ((-7, -7), (7, -7), (-7, 7), (7, 7)):
        be(k, x, z)
    nap(k, [(-9, -1, False), (9, -1, False)])
    for x, z in ((0, 3), (3, 0), (-3, 0)):
        k.den((x, TRAN, z), xich=1)
    k.moc("cua", (0, 1, 21))


def xuong(k, ts):
    """Xưởng đúc đã tắt, ngập nước: tháp lò vuông ở đầu tây, xưởng dài mái dốc quanh máng đúc."""
    sd = lambda x, z: max(abs(x) - 20, abs(z) - 10)
    bo = ho_lua(k, sd, (-23, 23, -13, 13), long="water")
    for x in range(-4, 19):
        for z in range(-7, 8):
            k.dat((x, -1, z), "tuong")
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 10, z))
            if abs(z) == 7 or x == 18:
                for y in range(1, 6):
                    cot = x % 5 == 1
                    if not (y in (2, 3) and x % 5 in (3, 4) and x != 18):
                        k.dat((x, y, z), "cot" if cot else "tuong")
    k.mai_doc((-4, 0, -8), (19, 0, 8), 6, "x")
    for x in range(0, 14):
        k.dat((x, 0, -1), "cot")
        k.dat((x, 0, 0), "water")
        k.dat((x, 0, 1), "cot")
    for z in (-1, 0, 1):
        k.dat((-1, 0, z), "cot")
        k.dat((14, 0, z), "cot")
    r = lo(k, -12, 0, 8, 6, 27, hinh=vuong, loi=1.2, dai=8, ruot="water")  # lò đã tắt, miệng đọng nước
    for x in range(-4, -2):
        for z in (-1, 0, 1):
            k.dat((x, 0, z), "san")
    cau(k, (6, 8), (6, 12))
    cau(k, (19, 0), (22, 0))
    k.khoet((18, 1, -1), (19, 3, 1))
    k.khoet((5, 1, 7), (7, 3, 8))
    cua_lo(k, -12, 0, 8, "east")
    cua_lo(k, -12, 0, 8, "north")
    k.khoet((-4, 1, -1), (-3, 3, 1))
    mang_rot(k, (-12, -11), (-12, -9))
    tru_vanh(k, sd, bo, (25, 75, 110, 145, 200, 235, 260, 285, 320), 5, tranh=[(6, 12), (22, 0), (-12, -12)])
    k.lam_cu("south", 0.45, 0.55)
    k.ruong((-12 - round(r), 1, 0), ts["hang"], "east")
    k.ruong((16, 1, -5), 1, "west")
    be(k, 8, -4)
    be(k, 8, 4)
    nap(k, [(2, 4, True), (12, -5, True), (15, 3, False)])
    for x in (0, 7, 14):
        for y in range(9, 13):
            if k.co((x, y + 1, 0)):
                k.den((x, y + 1, 0), xich=4)
                break
    for x, z in ((-12, 4), (-16, 0), (-12, -4)):
        k.den((x, TRAN, z), xich=1)
    k.moc("cua", (6, 1, 13))


def ba(k, ts):
    """Ba lò chụm đầu trong hồ ba thuỳ, cao thấp khác nhau, nối nhau bằng sàn rót."""
    tam = [(0, -11), (-11, 8), (11, 8)]
    sd = lambda x, z: min(min(tron(x - a, z - b) - 9 for a, b in tam), tron(x, z - 1) - 9)
    bo = ho_lua(k, sd, (-23, 23, -23, 20))
    for a, b in ((0, 1), (1, 2), (2, 0)):
        cau(k, tam[a], tam[b], 1, den=False)
    for x, z, d in o_quanh(0, 1, 4.5):
        k.dat((x, 0, z), "san")
        k.dat((x, -1, z), "tuong")
        k.khoet((x, 1, z), (x, 5, z))
    for (x, z), cao in zip(tam, (32, 22, 14)):
        lo(k, x, z, 6, 4 if cao > 20 else 5, cao, loi=1.0, dai=6)
    cau(k, (0, -18), (0, -22))
    cau(k, (-18, 8), (-22, 8))
    cau(k, (11, 15), (11, 19))
    for (x, z), hs in zip(tam, (("south", "north", "west"), ("north", "east", "west"), ("north", "west", "south"))):
        for h in hs:
            cua_lo(k, x, z, 6, h, 1 if h != "south" else 3)
    for a, b in ((0, 1), (1, 2), (2, 0)):
        (x0, z0), (x1, z1) = tam[a], tam[b]
        d = math.hypot(x1 - x0, z1 - z0)
        ux, uz = (x1 - x0) / d, (z1 - z0) / d
        for t in range(5, int(d) - 4):
            k.khoet((round(x0 + ux * t), 1, round(z0 + uz * t)), (round(x0 + ux * t), 3, round(z0 + uz * t)))
    tru_vanh(k, sd, bo, range(20, 360, 36), 4, tranh=[(0, -22), (-22, 8), (11, 19)])
    k.lam_cu("north", 0.4, 0.55)
    k.ruong((0, 1, -15), ts["hang"], "south")
    k.ruong((-15, 1, 8), 1, "east")
    be(k, 0, 1)
    nap(k, [(-2, 4, True), (1, -3, True)])
    k.den((0, 1, 4))
    for x, z in tam:
        k.den((x + 3, TRAN, z), xich=1)
        k.den((x - 3, TRAN, z), xich=1)
    k.moc("cua", (11, 1, 20))


def ong(k, ts):
    """Một ống khói thật cao trên hồ nhỏ, lưng tựa tường lò bát giác, một cây cầu dài từ nam."""
    sd = lambda x, z: min(bat_giac(x, z) - 14, max(abs(x) - 4, -z, z - 21))
    ho_lua(k, sd, (-17, 17, -17, 24), tuong=3, cua_bo=[(0, 23)])
    for x, z, d in o_quanh(0, 0, 17, bat_giac):
        if d > 15.6 and z <= 2:
            cao = 17 - max(0, z + 8) - (3 if x % 4 else 0)
            for y in range(1, max(3, cao) + 1):
                k.dat((x, y, z), "cot" if x % 6 == 0 else "tuong")
            if x % 6 == 0:
                k.den((x, max(3, cao) + 1, z))
    r = lo(k, 0, 0, 7, 3.6, 42, dai=9, loi=1.2)
    cau(k, (0, 8), (0, 22))
    mang_rot(k, (14, 0), (7, 0))
    cua_lo(k, 0, 0, 7, "south")
    cua_lo(k, 0, 0, 7, "east", 1)
    k.lam_cu("east", 0.3, 0.1)
    k.ruong((-round(r), 1, 0), ts["hang"], "east")
    k.moc("bia", (0, 1, -round(r)))
    k.dat((-1, 1, -round(r)), "nhan")
    k.den((-1, 2, -round(r)))
    nap(k, [(-3, 17, False)])
    k.khoet((0, 1, 8), (0, 3, 21))
    for x, z in ((0, 3), (0, -3), (3, 0)):
        k.den((x, TRAN, z), xich=1)
    k.moc("cua", (0, 1, 24))


DANG = {"non": non, "vo": vo, "chen": chen, "coc": coc, "xuong": xuong, "ba": ba, "ong": ong}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](k, ts)
    return k
