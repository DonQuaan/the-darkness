"""t06 Trại Tế Lửa: cột lửa ở giữa hoặc ở đầu trại, bàn tế xếp thành vòng quanh.

Bảy biến thể là bảy sơ đồ khác nhau (tham số "dang"):
  cau_vong  cột cao giữa đĩa nền, vành đường đi trên cao đỡ bằng trụ
  lo_vom    vòm lò lớn trùm cả trại, ống khói chọc qua đỉnh
  bac_thang đài vuông hai cấp đội một chảo lửa khổng lồ, hành lang bên trong
  bai_do    bãi thấp ba vòng tường đổ, cột lửa đã ngã
  mong_ngua vòng đá nhọn hở phía nam, tháp lửa bậc ở đầu bắc
  xoan      dốc xoắn ôm quanh một đài treo trên cột giữa
  nam_lo    năm lò tròn quanh một bếp giữa
so_ban là số bàn tế, so_vong là số vòng xếp bàn."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, huong_gan

BIEN_THE = [
    {"dang": "cau_vong", "so_ban": 6, "so_vong": 1},
    {"dang": "lo_vom", "so_ban": 8, "so_vong": 1},
    {"dang": "bac_thang", "so_ban": 9, "so_vong": 2},
    {"dang": "bai_do", "so_ban": 14, "so_vong": 3},
    {"dang": "mong_ngua", "so_ban": 6, "so_vong": 1},
    {"dang": "xoan", "so_ban": 6, "so_vong": 1},
    {"dang": "nam_lo", "so_ban": 10, "so_vong": 2},
]

KINH = {"bau_troi": "light_blue_stained_glass", "long_dat": "orange_stained_glass", "sa_mac": "orange_stained_glass", "nghia_dia": "cyan_stained_glass",
        "nui_bang": "light_blue_stained_glass", "the_end": "purple_stained_glass", "bien_sau": "cyan_stained_glass"}


def vung_tron(r, trong=0.0):
    """Các ô (x, z) trong vành trong < d <= r."""
    n = math.ceil(r)
    return [(x, z) for x in range(-n, n + 1) for z in range(-n, n + 1) if trong < math.hypot(x, z) <= r or trong == 0 and x == 0 and z == 0]


def toa(goc, r):
    """Ô ở góc goc (độ; 0 đông, 90 nam) cách tâm r."""
    return round(math.cos(math.radians(goc)) * r), round(math.sin(math.radians(goc)) * r)


def nen_tron(k, r, cao, vong=()):
    """Lát sân tròn ở y = 0, khoét không khí phía trên; vong: bán kính các vành lát khác màu dẫn mắt."""
    for x, z in vung_tron(r):
        d = math.hypot(x, z)
        k.dat((x, 0, z), "tuong" if any(abs(d - v) < 0.6 for v in vong) else "san")
        for y in range(1, cao + 1):
            k.khi((x, y, z))


def lua(k, x, y, z, r, cao):
    """Ngọn lửa bằng kính màu bọc lõi sáng, thuôn dần và hơi ngả; lớp dưới cùng ở y."""
    for i in range(cao):
        rr = max(0.4, r * (1 - i / cao) + 0.2)
        lech = 1 if i > cao * 0.6 else 0
        for dx, dz in vung_tron(rr):
            d = math.hypot(dx, dz)
            loi = d <= rr - 1.1 or (i < 2 and k.hat(dx, i, dz, 81) < 0.4) or i == cao - 1
            k.dat((x + dx + lech, y + i, z + dz), "sang" if loi else KINH[k.vung])
        if i == int(cao * 0.6):  # khối nối để đoạn ngả không rời thân
            k.dat((x + 1, y + i, z), "sang")


def cot_lua(k, x, z, y0, cao, r, lua_cao=5):
    """Cột tế: thân tròn có đai nhấn, miệng loe, ngọn lửa trên đỉnh."""
    for y in range(y0, y0 + cao):
        dai = (y - y0) % 6 == 4
        k.dia((x, y, z), r + 0.6 if dai else r, "nhan" if dai else "cot")
    dinh = y0 + cao
    k.dia((x, dinh, z), r + 1.6, "nhan")
    for dx, dz in vung_tron(r + 1.6, r + 0.4):
        k.dat((x + dx, dinh + 1, z + dz), "rao")
    lua(k, x, dinh + 1, z, r, lua_cao)


def ban(k, x, y, z, truc="x"):
    """Bàn tế: mặt đá ba ô trên hai chân, giữa có nến."""
    if truc == "x":
        ds = [((x - 1, y, z), "west"), ((x + 1, y, z), "east")]
    else:
        ds = [((x, y, z - 1), "north"), ((x, y, z + 1), "south")]
    ten = k.chon("bac", (0, 0, 0))
    for p, h in ds:
        k.dat(p, f"{ten}[facing={NGUOC[h]},half=top]")
    k.dat((x, y, z), "nhan")
    k.dat((x, y + 1, z), "candle[candles=3,lit=true]")


def vong_ban(k, r, n, lech, y=1):
    """n bàn đặt đều trên vòng bán kính r, mặt bàn quay theo tiếp tuyến."""
    for i in range(n):
        g = lech + 360 * i / n
        x, z = toa(g, r)
        ban(k, x, y, z, "z" if abs(math.cos(math.radians(g))) > 0.7 else "x")


def den_tru(k, x, z, y0, cao):
    """Trụ đèn: cột rào cao rồi đèn đứng trên."""
    for y in range(y0, y0 + cao):
        k.dat((x, y, z), "rao")
    k.den((x, y0 + cao, z))


# ---------------------------------------------------------------- 1. vành cầu trên cao
def cau_vong(k, ts):
    nen_tron(k, 20.5, 12, (7.5, 16))
    # vành đi ở y = 7 đỡ bằng tám trụ, dưới vành có vai vòm
    for x, z in vung_tron(18.2, 12.8):
        k.dat((x, 7, z), "san")
        for y in range(8, 11):
            k.khi((x, y, z))
    for i in range(8):
        g = 22.5 + 45 * i
        cx, cz = toa(g, 15.5)
        k.hop((cx - 1, 1, cz - 1), (cx, 6, cz), "tuong")
        for x, z in vung_tron(18.2, 12.8):
            a = math.degrees(math.atan2(z, x))
            lech = abs((a - g + 180) % 360 - 180)
            if lech < 11:
                k.dat((x, 6, z), "tuong")
            if lech < 6:
                k.dat((x, 5, z), "cot")
    cot_lua(k, 0, 0, 1, 21, 2.5, 7)
    for i, (x, z) in enumerate(sorted(vung_tron(18.2, 17.1), key=lambda p: math.atan2(p[1], p[0]))):
        if i % 4 != 3:
            k.dat((x, 8, z), "rao")
        if i % 13 == 6:
            k.dat((x, 8, z), "nhan")
            k.den((x, 9, z))
    # hai cầu thang lên vành, đối nhau, mỗi bên rộng 2
    k.thang((6, 1, -1), "east", 7, 2)
    k.thang((-6, 1, 0), "west", 7, 2)
    vong_ban(k, 9.5, ts["so_ban"], 30)
    for g in (45, 135, 225, 315):
        x, z = toa(g, 7)
        den_tru(k, x, z, 1, 2)
    # hốc trong chân cột: khe nhìn ra phía bắc, rương giấu sau cột
    k.khoet((0, 1, -2), (0, 2, -2))
    k.ruong((0, 1, -2), 2, "north")
    # bàn thờ trên vành phía bắc, rương hạng cao
    k.hop((-2, 8, -17), (2, 8, -17), "tuong")
    k.ruong((0, 8, -16), 3, "south")
    k.den((-2, 9, -17))
    k.den((2, 9, -17))
    for g in (90, 210, 330):
        x, z = toa(g, 5)
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 20))


# ---------------------------------------------------------------- 2. vòm lò
def lo_vom(k, ts):
    nen_tron(k, 21, 3, (6, 12))
    k.vom((0, 1, 0), 19.5, "mai", 1.6, True, 0.62)
    # chân vòm dày, gân nổi tám phía
    for x, z in vung_tron(19.5, 17.5):
        k.dat((x, 1, z), "tuong")
        k.dat((x, 2, z), "tuong")
    for i in range(8):
        g = 22.5 + 45 * i
        for y in range(1, 9):
            r = math.sqrt(max(0, 19.5 ** 2 - (y / 0.62) ** 2))
            x, z = toa(g, r + 0.4)
            k.dat((x, y, z), "cot")
            k.dat((x, y + 1, z), "cot")
    # một múi vòm đã thủng phía tây bắc
    for x, y, z in list(k.o):
        a = math.degrees(math.atan2(z, x)) % 360
        if 200 < a < 250 and y >= 6 and 4.5 < math.hypot(x, z) and y + k.hat(x, z, 83) * 3 > 8:
            k.khi((x, y, z))
    # vòng tường trong hở ba cửa lệch nhau: đường vòng ngắn và chỗ núp
    for x, z in vung_tron(10.4, 9.2):
        a = math.degrees(math.atan2(z, x)) % 360
        if any(abs((a - g + 180) % 360 - 180) < 14 for g in (60, 170, 300)):
            continue
        for y in range(1, 4):
            k.dat((x, y, z), "tuong")
    cot_lua(k, 0, 0, 1, 19, 2.5, 6)
    for h, dx, dz in (("south", 0, 1), ("north", 0, -1), ("east", 1, 0), ("west", -1, 0)):
        # hiên cửa nhô ra khỏi vòm
        for s in range(17, 21):
            for v in (-3, -2, 2, 3):
                for y in range(1, 5):
                    k.dat((dx * s + dz * v, y, dz * s + dx * v), "tuong")
            for v in range(-3, 4):
                k.dat((dx * s + dz * v, 5 if abs(v) < 3 else 4, dz * s + dx * v), "mai")
        k.cong_vom((dx * 21, 1, dz * 21), NGUOC[h], 3, 4, 7)
        for v in (-2, 2):
            k.dat((dx * 20 + dz * v, 6, dz * 20 + dx * v), "nhan")
            k.den((dx * 20 + dz * v, 7, dz * 20 + dx * v))
    vong_ban(k, 14, ts["so_ban"], 22.5)
    for x, z in ((toa(g, 9.8)) for g in (20, 110, 235, 340)):
        k.den((x, 4, z))
    for g in (45, 135, 225, 315):
        x, z = toa(g, 17)
        k.dat((x, 1, z), "sang")
        x, z = toa(g, 5.5)
        den_tru(k, x, z, 1, 2)
    k.khoet((0, 1, -2), (0, 2, -2))
    k.ruong((0, 1, -2), 2, "north")
    x, z = toa(200, 15)
    k.ruong((x, 1, z), 3, huong_gan(-x, -z))
    for g in (90, 215, 325):
        x, z = toa(g, 6.5)
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 21))


# ---------------------------------------------------------------- 3. đài bậc thang
def bac_thang(k, ts):
    for x in range(-22, 23):
        for z in range(-22, 23):
            k.dat((x, 0, z), "san")
            for y in range(1, 17):
                k.khi((x, y, z))
    for i in range(2):
        n, y0 = 20 - 5 * i, 1 + 3 * i
        k.hop((-n, y0, -n), (n, y0 + 2, n), "tuong")
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                k.dat((x, y0 + 2, z), "san")
                for y in range(y0 + 3, y0 + 6):
                    k.khi((x, y, z))
                if max(abs(x), abs(z)) == n:
                    k.dat((x, y0 + 2, z), "cot")
                    if (x + z) % 5 == 0:
                        for y in range(y0, y0 + 2):
                            k.dat((x, y, z), "cot")
    # chảo lửa khổng lồ trên đỉnh: thân cột thắt eo, lòng chảo xoè rộng, lửa bốc cao gấp đôi thân
    for y in range(7, 14):
        k.dia((0, y, 0), 5.4 if y == 7 else 4.6 if y < 9 or y > 12 else 4.0, "nhan" if y in (7, 13) else "cot")
    for i, rr in enumerate((5.6, 7.4, 9.0, 10.3, 11.3, 12.0)):
        k.dia((0, 14 + i, 0), rr, "mai")
    for x, z in vung_tron(12.6, 10.8):
        k.dat((x, 20, z), "nhan" if (math.degrees(math.atan2(z, x)) % 30) < 10 else "mai")
    for i in range(8):  # tám vấu sừng quanh miệng chảo
        x, z = toa(22.5 + 45 * i, 12.4)
        k.hop((x, 18, z), (x, 23, z), "cot")
        k.dat((x, 24, z), "nhan")
    lua(k, 0, 20, 0, 9.4, 17)
    # hành lang chữ U xuyên chân đài, cửa đông và tây
    k.khoet((12, 1, -13), (13, 3, 4))
    k.khoet((-13, 1, -13), (-12, 3, 4))
    k.khoet((-13, 1, -13), (13, 3, -12))
    k.khoet((12, 1, -1), (20, 3, 0))
    k.khoet((-20, 1, -1), (-12, 3, 0))
    # hầm giữa: vào từ hành lang bắc
    k.khoet((-4, 1, -4), (4, 4, 4))
    k.khoet((-1, 1, -12), (0, 3, -5))
    for x, z in ((-4, -4), (4, -4), (-4, 4), (4, 4)):
        k.dat((x, 1, z), "cot")
        k.den((x, 2, z))
    for x, z in ((12, -12), (-12, -12), (13, 4), (-13, 4), (14, 0), (-14, 0), (0, -9)):
        k.den((x, 4, z), xich=1)
    # thang chính phía nam lên tới đỉnh
    k.khoet((-2, 1, 18), (2, 5, 22))
    k.thang((-2, 1, 17), "north", 6, 5)
    for i in range(0, 6, 3):
        for x in (-3, 3):
            k.hop((x, 1, 17 - i), (x, 2 + i, 17 - i), "cot")
            k.den((x, 3 + i, 17 - i))
    for x in (-13, 13):  # bốn cột mồi lửa ở góc bậc hai
        for z in (-13, 13):
            cot_lua(k, x, z, 7, 4, 1.0, 3)
    n = ts["so_ban"]
    ngoai = [(-17, -9), (17, -9), (-9, -17), (9, -17), (-17, 10), (17, 10)]
    for x, z in ngoai[:n - 3]:
        ban(k, x, 4, z, "z" if abs(x) > abs(z) else "x")
    for x, z, truc in ((-12, 0, "z"), (12, 0, "z"), (0, -12, "x")):
        ban(k, x, 7, z, truc)
    k.ruong((0, 1, 3), 3, "north")
    k.ruong((-13, 1, 4), 2, "north")
    for x, z in ((17, 4), (-17, 4), (0, -17)):
        k.moc("be", (x, 4, z))
    k.moc("cua", (0, 1, 22))


# ---------------------------------------------------------------- 4. bãi giỗ đổ nát
def bai_do(k, ts):
    nen_tron(k, 22.5, 5, (11, 17))
    for i, (r, lech) in enumerate(((7.5, 90), (14, 30), (20.5, 90))[:ts["so_vong"]]):
        cua = (lech, lech + 120, lech + 240) if i < 2 else (90, 270, 180)
        for x, z in vung_tron(r, r - 1.05):
            a = math.degrees(math.atan2(z, x)) % 360
            if any(abs((a - g + 180) % 360 - 180) < 16 - i * 4 for g in cua):
                continue
            h = 1 + int(k.hat(x // 3, z // 3, 85) * 2.4)
            for y in range(1, h + 1):
                k.dat((x, y, z), "tuong")
    # gốc cột còn đứng, lửa xanh leo lét trên chỗ gãy
    k.dia((0, 1, 0), 3.5, "nhan")
    for y in range(2, 7):
        k.dia((0, y, 0), 2.5, "cot")
    k.dat((2, 6, 0), "air")
    k.dat((2, 5, 1), "air")
    lua(k, 0, 7, 0, 1.4, 3)
    # thân cột đổ nằm vắt từ tây nam sang đông bắc, gãy ba khúc
    for t in range(0, 41):
        if t % 14 in (12, 13):
            continue
        x, z = round(4 + t * 0.34), round(-3 - t * 0.38)
        if math.hypot(x, z) > 19:
            break
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                for y in range(1, 4):
                    if abs(dx) + abs(dz) + abs(y - 2) <= 2:
                        k.dat((x + dx, y, z + dz), "nhan" if t % 7 == 0 else "cot")
    # một trụ lửa lẻ còn đứng ở rìa tây, cao gấp ba mọi thứ quanh nó
    k.tru((-17, 1, -6), 2.2, 14, "tuong")
    for y in (5, 10):
        k.dia((-17, y, -6), 2.8, "cot")
    k.dia((-17, 15, -6), 3.2, "nhan")
    lua(k, -17, 16, -6, 1.6, 4)
    dat = [(11, 30), (11, 150), (11, 210), (11, 270), (11, 90), (17, 60), (17, 120), (17, 150), (17, 240), (17, 0), (17, 30), (17, 260), (4.8, 150), (4.8, 30)]
    for r, g in dat[:ts["so_ban"]]:
        x, z = toa(g, r)
        if not any(k.co((x + d, 1, z)) or k.co((x, 1, z + d)) for d in (-1, 0, 1)):
            ban(k, x, 1, z, "z" if abs(math.cos(math.radians(g))) > 0.7 else "x")
    for r, g in ((5, 90), (12, 60), (12, 120), (18.5, 75), (18.5, 105), (14, 200), (14, 330), (5, 200)):
        x, z = toa(g, r)
        if not k.co((x, 1, z)):
            den_tru(k, x, z, 1, 1)
    k.khoet((-17, 1, -5), (-17, 2, -4))
    k.ruong((-17, 1, -5), 3, "south")
    k.hop((10, 1, -15), (12, 2, -15), "tuong")
    k.ruong((11, 1, -14), 2, "south")
    for r, g in ((10, 90), (12, 200), (12, 340)):
        x, z = toa(g, r)
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 22))


# ---------------------------------------------------------------- 5. móng ngựa đá nhọn
def mong_ngua(k, ts):
    nen_tron(k, 23, 8, (4, 12))
    # đá nhọn: càng về bắc càng cao
    for i, g in enumerate((135, 160, 186, 212, 238, 302, 328, 354, 20, 45)):
        x, z = toa(g, 19.5)
        cao = 6 + int(8 * (1 - abs((g - 270 + 180) % 360 - 180) / 140)) + (i % 2)
        for y in range(1, cao + 1):
            k.dia((x, y, z), max(0.6, 2.3 * (1 - (y - 1) / (cao + 2))), "tuong" if y % 5 else "cot")
        k.dat((x, cao + 1, z), "nhan")
    # tháp lửa ba cấp ở đầu bắc
    for nua, sau, y0, y1 in ((8, 5, 1, 8), (5, 4, 9, 17), (3, 3, 18, 26)):
        k.hop((-nua, y0, -18 - sau), (nua, y1, -18 + sau), "tuong")
        for x in (-nua, nua):
            for z in (-18 - sau, -18 + sau):
                k.hop((x, y0, z), (x, y1 + 1, z), "cot")
                k.dat((x, y1 + 2, z), "nhan")
        for x in range(-nua, nua + 1):
            for z in (-18 - sau, -18 + sau):
                k.dat((x, y1, z), "cot")
    for y in (4, 12, 21):  # khe lửa nhìn về sân
        z = -13 if y < 9 else -14 if y < 18 else -15
        k.khoet((0, y, z), (0, y + 2, z))
        k.hop((0, y, z - 1), (0, y + 2, z - 1), "sang")
    k.dia((0, 27, -18), 3.6, "nhan")
    lua(k, 0, 28, -18, 3.2, 9)
    # gian trong chân tháp, lối xuyên đông sang tây là đường tắt ra sau vòng đá
    k.khoet((-4, 1, -20), (4, 4, -16))
    k.khoet((-1, 1, -15), (1, 3, -13))
    k.khoet((-8, 1, -19), (-5, 3, -18))
    k.khoet((5, 1, -19), (8, 3, -18))
    for x, z in ((-3, -18), (3, -18), (0, -20)):
        k.den((x, 5, z), xich=1)
    # hai bếp thấp canh lối vào phía nam
    for x in (-6, 6):
        k.hop((x - 1, 1, 17), (x + 1, 2, 19), "tuong")
        lua(k, x, 3, 18, 1.2, 3)
    for i in range(ts["so_ban"]):
        g = (150, 180, 210, 330, 0, 30)[i]
        x, z = toa(g, 15)
        ban(k, x, 1, z, "z" if abs(math.cos(math.radians(g))) > 0.7 else "x")
    for x, z in ((-13, 9), (13, 9), (-7, -10), (7, -10), (-3, 21), (3, 21)):
        den_tru(k, x, z, 1, 2)
    k.ruong((0, 1, -19), 4, "south")
    x, z = toa(354, 16)
    k.ruong((x, 1, z), 2, "west")
    for g in (45, 135, 225, 315):
        x, z = toa(g, 9)
        k.moc("be", (x, 1, z))
    k.moc("cua", (0, 1, 23))


# ---------------------------------------------------------------- 6. dốc xoắn và đài treo
def xoan(k, ts):
    nen_tron(k, 21, 4, (7, 17))
    cao_dinh = 16
    for x, z in vung_tron(15.2, 10.6):
        t = (math.degrees(math.atan2(z, x)) - 90) % 360  # 0 ở nam, đi theo chiều kim đồng hồ
        if t > 325:
            continue
        h = min(cao_dinh, int(t / 300 * cao_dinh))
        for y in range(1, h):
            k.dat((x, y, z), "tuong")
        if h:
            k.dat((x, h, z), "san")
        for y in range(h + 1, h + 4):
            k.khi((x, y, z))
        if math.hypot(x, z) > 14.1:
            k.dat((x, h + 1, z), "rao")
            if int(t) % 45 < 5 and h:
                k.den((x, h + 2, z))
    # cột giữa và đài treo
    k.tru((0, 1, 0), 3.2, cao_dinh, "cot")
    for y in (5, 11):
        k.dia((0, y, 0), 3.8, "nhan")
    for h, v in (("north", (0, -3)), ("east", (3, 0)), ("west", (-3, 0)), ("south", (0, 3))):
        for y in (7, 8, 9, 13):
            k.dat((v[0], y, v[1]), "sang" if y != 9 else KINH[k.vung])
    for x, z in vung_tron(8.8):
        d = math.hypot(x, z)
        k.dat((x, cao_dinh, z), "tuong" if abs(d - 4) < 0.6 else "san")
        for y in range(cao_dinh + 1, cao_dinh + 4):
            k.khi((x, y, z))
        if d > 7.4:
            k.dat((x, cao_dinh - 1, z), "mai")
    # cầu nối từ cuối dốc vào đài
    for r in range(8, 15):
        for g in range(46, 60, 2):
            x, z = toa(g, r)
            k.dat((x, cao_dinh, z), "san")
            k.khoet((x, cao_dinh + 1, z), (x, cao_dinh + 3, z))
    # vương miện bốn ngọn lửa trên mép đài
    for i, g in enumerate((112.5, 202.5, 292.5, 22.5)):
        x, z = toa(g, 8)
        cao = 5 + (i % 2) * 2
        k.cot(x, z, cao_dinh + 1, cao_dinh + cao, "cot")
        k.dat((x, cao_dinh + cao + 1, z), "nhan")
        lua(k, x, cao_dinh + cao + 2, z, 1.1, 3)
    # cửa vòm xuyên dốc: đường tắt ra ngoài và chỗ núp
    for g in (270, 190, 350):
        for r in range(10, 17):
            x, z = toa(g, r)
            for dx, dz in ((0, 0), (1, 0), (0, 1)):
                if 10.4 < math.hypot(x + dx, z + dz) <= 15.3:
                    k.khoet((x + dx, 1, z + dz), (x + dx, 3, z + dz))
    vong_ban(k, 7.5, ts["so_ban"], 0)
    for x, z in ((6, 16), (-6, 16), (-4, 4), (4, -4), (-4, -4), (4, 4)):
        den_tru(k, x, z, 1, 2)
    for x, z in ((0, -6), (6, 0), (-6, 0)):
        k.den((x, cao_dinh, z), xich=1)
    k.khoet((0, 1, -3), (0, 2, -3))
    k.ruong((0, 1, -3), 2, "north")
    k.ruong((0, cao_dinh + 1, -7), 4, "south")
    k.moc("be", (0, cao_dinh + 1, 0))
    k.moc("cua", (0, 1, 21))


# ---------------------------------------------------------------- 7. năm lò chìm
def nam_lo(k, ts):
    nen_tron(k, 22, 5, (8, 16))
    cao_lo = (13, 6, 9, 7, 10)
    khoi_noc = ("dead_brain_coral_block", "waxed_oxidized_copper", "sea_lantern", "dead_tube_coral_block", "wet_sponge")
    lo = []
    for i in range(5):
        g = 270 + 72 * i
        cx, cz = toa(g, 15.5)
        lo.append((cx, cz, g))
        c = cao_lo[i]
        k.tru((cx, 1, cz), 4.6, c, "tuong", 1.4)
        for y in range(1, c + 1, 4):
            for dx, dz in vung_tron(4.9, 3.6):
                k.dat((cx + dx, y + 2 if y + 2 <= c else c, cz + dz), "cot")
        k.vom((cx, c + 1, cz), 4.6, "mai", 1.4, True, 0.7)
        k.dia((cx, c + 3, cz), 2.3, "mai")  # lót dưới chỏm: chỏm chỉ chạm thân vòm theo đường chéo thì rời ra
        k.dat((cx, c + 4, cz), khoi_noc[i])
        lua(k, cx, c + 5, cz, 1.0, 2 + i % 3)
    # vách cánh hoa giữa các lò, chừa khe đi qua
    for i in range(5):
        g = 306 + 72 * i
        if abs((g - 90 + 180) % 360 - 180) < 20:
            continue
        for r in range(6, 21):
            if r in (10, 11, 12):
                continue
            x, z = toa(g, r)
            for y in range(1, 3 if r < 16 else 4):
                k.dat((x, y, z), "tuong")
        x, z = toa(g, 20)
        den_tru(k, x, z, 4, 1)
    # cửa mỗi lò nhìn vào bếp giữa
    for cx, cz, g in lo:
        ux, uz = -math.cos(math.radians(g)), -math.sin(math.radians(g))
        for s in range(2, 8):
            for v in range(-1, 2):
                x, z = round(cx + ux * s * 0.9 - uz * v), round(cz + uz * s * 0.9 + ux * v)
                k.khoet((x, 1, z), (x, 3, z))
                k.dat((x, 0, z), "nhan" if v == 0 else "san")
        for dx, dz in ((-2, 0), (2, 0)):
            x, z = cx + dx, cz + dz
            if not k.co((x, 1, z)):
                k.den((x, 1, z))
    # bếp giữa: thành thấp bốn cửa, cột lửa vừa
    for x, z in vung_tron(5.4, 4.2):
        if min(abs(x), abs(z)) > 1:
            k.dat((x, 1, z), "tuong")
            if abs(x) == abs(z):
                k.den((x, 2, z))
    cot_lua(k, 0, 0, 1, 8, 1.8, 5)
    for i in range(ts["so_ban"]):
        g = 90 + 36 * i
        r = 8 if i % 2 else 11.5
        x, z = toa(g, r)
        if not any(k.co((x + d, 1, z)) or k.co((x, 1, z + d)) for d in (-1, 0, 1)):
            ban(k, x, 1, z, "z" if abs(math.cos(math.radians(g))) > 0.7 else "x")
    cx, cz, _ = lo[0]
    k.ruong((cx, 1, cz - 2), 3, "south")
    k.khoet((0, 1, -2), (0, 2, -2))
    k.ruong((0, 1, -2), 2, "north")
    for cx, cz, _ in lo:
        k.moc("be", (cx, 1, cz))
    k.moc("cua", (0, 1, 22))


DANG = {"cau_vong": cau_vong, "lo_vom": lo_vom, "bac_thang": bac_thang, "bai_do": bai_do, "mong_ngua": mong_ngua, "xoan": xoan, "nam_lo": nam_lo}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    DANG[ts["dang"]](k, ts)
    k.don_vun()
    return k
