"""o10 Vực Cầu Đứt: một hẻm vực, một đường cầu có nhịp gãy. Bảy biến thể là bảy sơ đồ hẻm khác hẳn nhau.

Cách làm: mỗi sơ đồ vẽ bản đồ độ sâu (x, z) -> số khối khoét xuống, hàm dat_vuc() đổ đất đá và khoét theo đó, rồi mỗi sơ đồ dựng cầu, trụ, bậc,
đèn, rương, mốc của riêng nó. Mặt đi luôn đặt bằng vai "san" để làm cũ không gặm mất đường.

Tham số: so_do (sơ đồ), so_nhip (số nhịp cầu), nhip_dut (các nhịp gãy), sau (độ sâu hẻm), so_be (số bệ), hang (hạng rương tốt nhất)."""
import math

from nen import HUONG, KHI, NGUOC, Khuon

BIEN_THE = [
    {"so_do": "cau_don", "so_nhip": 4, "nhip_dut": [0], "sau": 10, "so_be": 4, "hang": 3},
    {"so_do": "nga_tu", "so_nhip": 4, "nhip_dut": [1], "sau": 12, "so_be": 4, "hang": 3},
    {"so_do": "cau_ziczac", "so_nhip": 3, "nhip_dut": [1], "sau": 4, "so_be": 3, "hang": 2},
    {"so_do": "cau_vom", "so_nhip": 5, "nhip_dut": [2], "sau": 4, "so_be": 4, "hang": 2},
    {"so_do": "cau_xoan", "so_nhip": 6, "nhip_dut": [2, 4], "sau": 5, "so_be": 1, "hang": 4},
    {"so_do": "hem_da", "so_nhip": 3, "nhip_dut": [1], "sau": 9, "so_be": 3, "hang": 2},
    {"so_do": "gieng_tron", "so_nhip": 4, "nhip_dut": [2], "sau": 8, "so_be": 4, "hang": 3},
]


# ---------------------------------------------------------------- phần chung
def chu_nhat(x0, x1, z0, z1):
    return [(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)]


def tron(r):
    n = math.ceil(r)
    return [(x, z) for x, z in chu_nhat(-n, n, -n, n) if math.hypot(x, z) <= r]


def dat_vuc(k, ds, sau, tran=4):
    """Đổ đất đá theo bản đồ độ sâu. ds: các ô thuộc công trình; sau(x, z) -> số khối khoét xuống (0 là mặt đất).
    Vách của mỗi cột cao tới đáy cột kề sâu nhất, nên không bao giờ hở ra đất thế giới."""
    d = {p: sau(*p) for p in ds}
    for (x, z), c in d.items():
        ke = max([d.get((x + dx, z + dz), 0) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))] + [c])
        for y in range(-ke, -c):
            k.dat((x, y, z), "tuong")
        mep = c == 0 and ke > 0
        k.dat((x, -c, z), "cot" if mep else "san")
        k.khoet((x, 1 - c, z), (x, tran, z))
    return d


def mat_cau(k, o, y=0, khoi="san"):
    """Một ô mặt cầu, đầu người được thoáng."""
    x, z = o
    k.dat((x, y, z), khoi)
    k.khoet((x, y + 1, z), (x, y + 3, z))


def tru_cau(k, x, z, day, dinh, gi="tuong"):
    for y in range(day, dinh + 1):
        k.dat((x, y, z), gi)


def lan_can(k, o, y, i=0, nhip_den=6):
    """Một cọc lan can trên mép cầu; cách vài cọc thì có đèn."""
    x, z = o
    if not k.co((x, y, z)):
        return
    k.dat((x, y + 1, z), "rao")
    if i % nhip_den == 0:
        k.den((x, y + 2, z))


def bac_xuong(k, x, z, huong, sau, rong=2, dinh=0):
    """Cầu thang từ ô mép (x, z) ở lớp dinh đi xuống theo huong, hết bậc thì chạm đáy ở lớp -sau."""
    dx, _, dz = HUONG[huong]
    bac = k.chon("bac", (0, 0, 0))
    for i in range(1, dinh + sau + 1):
        for v in range(rong):
            px, pz = x + dx * i - dz * v, z + dz * i + dx * v
            y = dinh - i
            for yy in range(-sau, y):
                k.dat((px, yy, pz), "tuong")
            k.dat((px, y, pz), f"{bac}[facing={NGUOC[huong]},half=bottom]")
            k.khoet((px, y + 1, pz), (px, y + 4, pz))


def thang_day(k, x, z, mat, day, dinh=0):
    """Thang leo áp vách từ đáy lên tới lớp mặt đất; vách ở phía sau lưng thang."""
    bx, _, bz = HUONG[NGUOC[mat]]
    for y in range(day, dinh + 1):
        k.dat((x + bx, y, z + bz), "tuong")
        k.dat((x, y, z), f"ladder[facing={mat}]")


def cot_den(k, x, y, z, cao=2):
    """Cọc đèn đứng trên mặt y."""
    for i in range(1, cao + 1):
        k.dat((x, y + i, z), "rao")
    k.den((x, y + cao + 1, z))


def rong_mep(k, x, z, mai=0.45):
    """Mép hẻm lởm chởm: nhô vào hay lùi ra một ô theo mảng."""
    return int(k.hat(x // 3, z // 3, 71) < mai)


def be_dai(k, x, y, z):
    """Bệ đặt mốc trên mặt y: một phiến đá nhấn, mốc nằm ngay trên nó."""
    k.dat((x, y, z), "nhan")
    k.moc("be", (x, y + 1, z))


def sang_vach(k, o, y, tu, den):
    """Ô sáng chìm vào mặt vách: đi từ trong lòng hẻm ra theo o(t) -> (x, z), thay khối đầu tiên gặp phải."""
    truoc = None
    for t in range(tu, den):
        x, z = o(t)
        if truoc == KHI and k.co((x, y, z)):
            if k.dac((x, y, z)):  # gặp thang leo hay đồ mảnh thì thôi, đừng đè
                k.dat((x, y, z), "sang")
            return
        truoc = k.o.get((x, y, z))


# ---------------------------------------------------------------- 1. một cầu thẳng, sân tròn giữa vực, hai cổng tháp
def cau_don(k, ts):
    sau = ts["sau"]
    ds = chu_nhat(-17, 17, -23, 23)

    def d(x, z):
        return sau if abs(x) <= 15 - rong_mep(k, x, z) and abs(z) <= 16 - rong_mep(k, z, x) else 0

    dat_vuc(k, ds, d)
    k.lam_cu("east", 0.35, 0.2)
    # dung nham kín trong các hốc giữa đáy, hai bên đường đi men chân cầu
    for x, z in chu_nhat(-12, 12, -14, 14):
        if 6 <= abs(x) <= 12 and k.hat(x // 3, z // 3, 81) < 0.3:
            k.dat((x, -sau - 1, z), "tuong")
            k.dat((x, -sau, z), "lava")
    # bậc xuống đáy ở bờ nam, hốc kho dưới chân trụ giữa
    bac_xuong(k, -13, 17, "north", sau, 2)
    for x, z in chu_nhat(-3, 3, 14, 17):
        k.khoet((x, 1, z), (x, 3, z))
    moc_nhip = [-16, -9, 0, 9, 16]
    dut = set()
    for i in ts["nhip_dut"]:
        a, b = moc_nhip[i], moc_nhip[i + 1]
        dut.update(range((a + b) // 2 - 1, (a + b) // 2 + 2))
    for x, z in chu_nhat(-3, 3, -17, 17):
        if z in dut and x != -3:
            continue
        mat_cau(k, (x, z), 0, "mai" if abs(x) < 3 else "cot")
    for z in range(-17, 18):
        if z not in dut:
            for x in (-3, 3):
                lan_can(k, (x, z), 0, z, 6)
    for z in sorted(dut):
        k.khoet((-3, 1, z), (-3, 3, z))  # dầm một khối còn lại, không lan can
    # trụ nhịp
    for z in moc_nhip:
        for x in (-2, -1, 0, 1, 2):
            for zz in (z - 1, z, z + 1):
                if abs(zz) <= 16 and zz not in dut:
                    tru_cau(k, x, zz, -sau, -1, "cot" if abs(x) == 2 else "tuong")
    # sân tròn giữa vực trên trụ to, vành hạ từng bậc như cái đài
    for x, z in tron(8.5):
        mat_cau(k, (x, z), 0, "nhan" if 5.5 < math.hypot(x, z) <= 6.5 else "cot" if math.hypot(x, z) > 7.4 else "mai")
    for x, z in tron(8.5):
        r = math.hypot(x, z)
        if r <= 4.5:
            tru_cau(k, x, z, -sau, -1)
        elif r <= 8.5:
            for y in range(-int(9 - r) - 1, 0):
                k.dat((x, y, z), "tuong")
        if r > 7.4 and abs(x) > 3:
            lan_can(k, (x, z), 0, x + z, 5)
    for x, z in ((4, 4), (-4, 4), (-4, -4), (4, -4)):
        be_dai(k, x, 0, z)
        k.dat((x, -1, z), "sang")
    # cổng tháp hai đầu cầu: đôi trụ vuông cao, xà ngang, lửa đèn trên đỉnh
    for chieu in (-1, 1):
        zc = chieu * 19
        cao = 15 if chieu < 0 else 12
        for x0 in (-6, 3):
            for x, z in chu_nhat(x0, x0 + 3, zc - 1, zc + 2):
                for y in range(1, cao + 1):
                    k.dat((x, y, z), "cot" if (x in (x0, x0 + 3) and z in (zc - 1, zc + 2)) else "tuong")
                if x in (x0, x0 + 3) or z in (zc - 1, zc + 2):
                    if (x + z) % 2 == 0:
                        k.dat((x, cao + 1, z), "rao")
            k.den((x0 + 1, cao + 1, zc))
            for y in (5, 9):
                k.dat((x0 + 1, y, zc - chieu * 1 if chieu > 0 else zc + 2), "sang")
        for x in range(-2, 3):
            for y in (cao - 3, cao - 2):
                k.dat((x, y, zc), "tuong")
        k.den((0, cao - 3, zc), xich=2)
    # hẻm kho dưới đáy, rương trong tháp bắc
    k.khoet((4, 1, -20), (5, 3, -18))
    k.ruong((4, 1, -19), ts["hang"], "south")
    k.khoet((4, 1, -18), (4, 2, -17))
    k.ruong((0, 1 - sau, 6), 2, "south")
    k.den((1, 1 - sau, 6))
    k.ruong((11, 1 - sau, -15), 1, "west")
    for z in (-13, -5, 5, 13):
        for chieu in (-1, 1):  # ô sáng chìm vào đúng mặt vách, dù mép lở tới đâu
            x = next(x for x in range(1, 18) if k.co((chieu * x, 4 - sau, z)) and x > 9)
            k.dat((chieu * x, 4 - sau, z), "sang")
    k.moc("cua", (0, 1, 22))


# ---------------------------------------------------------------- 2. hai hẻm cắt nhau, đảo bát giác giữa ngã tư, bốn tháp trống
def nga_tu(k, ts):
    sau = ts["sau"]
    ds = chu_nhat(-22, 22, -22, 22)

    def d(x, z):
        m = rong_mep(k, x, z)
        return sau if (abs(x) <= 10 - m or abs(z) <= 10 - m) and max(abs(x), abs(z)) <= 19 else 0

    dat_vuc(k, ds, d)
    k.lam_cu("north", 0.3, 0.2)
    bac = k.chon("bac", (0, 0, 0))
    dao = [(x, z) for x, z in chu_nhat(-8, 8, -8, 8) if abs(x) + abs(z) <= 12]
    for x, z in dao:
        for y in range(-sau, 0):
            if y > -3 or abs(x) + abs(z) <= 10 and max(abs(x), abs(z)) <= 6:
                k.dat((x, y, z), "tuong")
        mat_cau(k, (x, z), 0, "nhan" if abs(x) + abs(z) == 8 else "san")
    for x, z in dao:
        if (max(abs(x), abs(z)) == 8 or abs(x) + abs(z) == 12) and min(abs(x), abs(z)) > 2:
            lan_can(k, (x, z), 0, x + 2 * z, 7)
    for x, z in ((4, 4), (-4, 4), (-4, -4), (4, -4)):
        be_dai(k, x, 0, z)
    # bốn nhánh cầu; nhánh gãy chỉ còn hai xà ngoài cùng đứt quãng và đi vòng được qua đáy
    nhanh = [(0, 1), (1, 0), (0, -1), (-1, 0)]  # nam, đông, bắc, tây
    for i, (dx, dz) in enumerate(nhanh):
        gay = i in ts["nhip_dut"]
        for t in range(9, 21):
            for v in range(-2, 3):
                o = (dx * t + dz * v, dz * t + dx * v)
                if gay and 12 <= t <= 16:
                    continue
                mat_cau(k, o, 0)
                if abs(v) == 2:
                    lan_can(k, o, 0, t, 4)
        for t in (10, 15):
            if gay and t == 15:
                continue
            for v in (-2, 2):
                tru_cau(k, dx * t + dz * v, dz * t + dx * v, -sau, -1, "cot")
    bac_xuong(k, 12, 20, "west", sau, 2)  # từ bờ nam-đông xuống đáy
    thang_day(k, 0, 9, "south", 1 - sau, 0)  # thang leo từ đáy lên lại đảo giữa
    # bốn góc: bốn tháp trống trận cao thấp khác nhau
    for (sx, sz), cao in zip(((-1, -1), (1, -1), (1, 1), (-1, 1)), (18, 13, 5, 9)):
        cx, cz = sx * 16, sz * 16
        for x, z in chu_nhat(cx - 4, cx + 4, cz - 4, cz + 4):
            goc = abs(x - cx) == 4 and abs(z - cz) == 4
            bien = abs(x - cx) == 4 or abs(z - cz) == 4
            if bien:
                for y in range(1, cao + 1):
                    if goc or y <= 1 or y >= cao - 1 or (abs(x - cx) >= 2 and abs(z - cz) >= 2):
                        k.dat((x, y, z), "cot" if goc else "tuong")
            else:
                k.dat((x, cao - 1, z), "san")
        for x, z in chu_nhat(cx - 1, cx + 1, cz - 1, cz + 1):
            k.dat((x, cao, z), "trang_tri")
        for x, z in ((cx - 4, cz - 4), (cx + 4, cz - 4), (cx - 4, cz + 4), (cx + 4, cz + 4)):
            k.dat((x, cao + 1, z), "cot")
            k.den((x, cao + 2, z))
        k.khoet((cx - sx * 4, 1, cz), (cx - sx * 4, 2, cz))  # cửa tháp mở vào trong
    k.ruong((-18, 1, -18), ts["hang"], "east")
    k.ruong((18, 1, 18), 2, "north")
    k.ruong((3, 1 - sau, -16), 1, "south")
    for t in (-15, -10, 10, 15):
        for chieu in (-1, 1):
            sang_vach(k, lambda u: (t, chieu * u), 2 - sau, 5, 23)
    for x, z in ((0, 14), (0, -14), (14, 0), (-14, 0)):
        k.dat((x, -sau, z), "sang")
    k.moc("cua", (0, 1, 22))


# ---------------------------------------------------------------- 3. lạch triều dài và nông, cầu ván gấp khúc trên cọc
def cau_ziczac(k, ts):
    sau = ts["sau"]
    ds = chu_nhat(-23, 23, -10, 10)

    def d(x, z):
        return sau if abs(z) <= 8 - rong_mep(k, x, z) and abs(x) <= 19 else 0

    dat_vuc(k, ds, d, 5)
    for x, z in chu_nhat(-18, 18, -6, 6):
        if k.hat(x // 4, z // 3, 91) < 0.55:
            k.dat((x, -sau - 1, z), "san")
            k.dat((x, -sau, z), "water")
    # ba đoạn cầu gấp khúc: (x0, x1, z) rồi hai khúc ngang nối
    doan = [(-21, -7, -4), (-7, 7, 4), (7, 21, -4)]
    mat = set()
    for i, (a, b, zc) in enumerate(doan):
        for x in range(a, b + 1):
            if i in ts["nhip_dut"] and -2 <= x <= 2:
                continue
            for v in (-1, 0, 1):
                mat.add((x, zc + v))
    for xc in (-7, 7):
        for z in range(-5, 6):
            for v in (-1, 0, 1):
                mat.add((xc + v, z))
    for x, z in sorted(mat):
        mat_cau(k, (x, z), 0, "spruce_planks")
    for x in range(-2, 3):  # một ván hẹp còn bắc qua chỗ gãy
        mat_cau(k, (x, 3), 0, "spruce_slab[type=top]")
    for x, z in sorted(mat):
        ngoai = [(x + dx, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + dx, z + dz) not in mat]
        if ngoai and abs(x) <= 18 and (x + z) % 4 == 0:
            tru_cau(k, x, z, -sau, -1, "cot")
            cot_den(k, x, 0, z, 1) if (x + z) % 8 == 0 else lan_can(k, (x, z), 0, 1, 2)
    # xác thuyền nằm nghiêng dưới đáy, thân hở làm chỗ núp
    for x in range(-17, -8):
        nua = 3 if -15 <= x <= -11 else 2
        for v in range(-nua, nua + 1):
            z = 4 + v
            k.dat((x, 1 - sau, z), "dark_oak_planks")
            if abs(v) == nua:
                k.dat((x, 2 - sau, z), "dark_oak_planks")
                if x % 3 == 0:
                    k.dat((x, 3 - sau, z), "dark_oak_fence")
    for y in range(2 - sau, 9):
        k.dat((-13, y, 4), "stripped_spruce_log")
    for y in (5, 8):
        for z in range(2, 7):
            k.dat((-13, y, z), "dark_oak_fence")
    k.den((-13, 9, 4))
    # chòi canh trên bờ đông: sàn cao có mái, nhìn từ xa là cái mốc
    for x, z in ((17, -9), (22, -9), (17, -4), (22, -4)):
        tru_cau(k, x, z, 1, 9, "cot")
    for x, z in chu_nhat(16, 23, -10, -3):
        k.dat((x, 10, z), "mai")
    for x, z in chu_nhat(18, 21, -9, -5):
        k.dat((x, 11, z), "mai")
    k.den((19, 10, -6), xich=2)
    thang_day(k, -19, -6, "east", 1 - sau, 0)
    thang_day(k, 19, 6, "west", 1 - sau, 0)
    thang_day(k, 0, -8, "south", 1 - sau, 0)
    for x, y, z in ((-7, 0, -4), (7, 0, 4), (20, 0, -7)):
        be_dai(k, x, y, z)
    k.ruong((21, 1, -8), ts["hang"], "west")
    k.ruong((-12, 2 - sau, 4), 1, "west")
    for x in (-18, -6, 6, 18):
        k.dat((x, 1 - sau, -8), "sang")
        cot_den(k, x, 0, 9, 2)
    k.moc("cua", (-21, 1, 9))


# ---------------------------------------------------------------- 4. cầu máng hai tầng vòm, nhịp giữa sập
def cau_vom(k, ts):
    sau = ts["sau"]
    ds = chu_nhat(-23, 23, -7, 7)

    def d(x, z):
        return sau if abs(x) <= 13 - rong_mep(k, z, x) and abs(z) <= 6 else 0

    dat_vuc(k, ds, d, 5)
    cao = 12  # lớp mặt máng
    tru = [-20, -12, -4, 4, 12, 20][: ts["so_nhip"] + 1]
    dut = [(tru[i], tru[i + 1]) for i in ts["nhip_dut"]]
    gay = lambda x: any(a + 1 < x < b - 1 for a, b in dut)
    for xc in tru:
        day = -d(xc, 0)
        for x, z in chu_nhat(xc - 1, xc + 1, -2, 2):
            tru_cau(k, x, z, day, cao - 1, "cot" if abs(z) == 2 and x == xc else "tuong")
    for a, b in zip(tru, tru[1:]):
        for x in range(a + 2, b - 1):
            vom = min(x - a - 1, b - 1 - x) - 1  # càng gần giữa nhịp vòm càng cao
            for z in range(-2, 3):
                if not gay(x):
                    for y in range(9 + min(2, vom), cao):
                        k.dat((x, y, z), "tuong")
                if vom < 2:
                    k.dat((x, 6 + vom, z), "tuong")
                k.dat((x, 6 + min(2, vom) if vom >= 2 else 7, z), "cot" if abs(z) == 2 else "tuong")
    for x in range(-21, 22):
        for z in range(-2, 3):
            if not gay(x):
                mat_cau(k, (x, z), cao)
        if not gay(x):
            for z in (-2, 2):
                if not (-11 <= x <= -9 and z == 2) and not (9 <= x <= 11 and z == -2):
                    lan_can(k, (x, z), cao, x, 7)
    for a, b in dut:  # đống đá của nhịp sập dưới đáy
        k.dong_vun(((a + b) // 2, 1 - sau, 0), 4.2, 4)
        for z in (-2, 2):
            k.dat((a + 2, cao, z), "tuong")
    k.lam_cu("west", 0.4, 0.7)
    # hai thang đá lên mặt máng: bờ tây áp phía nam, bờ đông áp phía bắc
    bac = k.chon("bac", (0, 0, 0))
    for chieu, zs in ((1, (3, 4)), (-1, (-3, -4))):
        x0 = -23 if chieu > 0 else 23
        for i in range(1, cao + 1):
            x = x0 + chieu * i
            huong = "east" if chieu > 0 else "west"
            for z in zs:
                for y in range(1 - d(x, z), i):
                    k.dat((x, y, z), "tuong")
                k.dat((x, i, z), f"{bac}[facing={huong},half=bottom]")
                k.khoet((x, i + 1, z), (x, i + 4, z))
        for z in zs:
            x = x0 + chieu * (cao + 1)
            k.dat((x, cao, z), "san")
            k.khoet((x, cao + 1, z), (x, cao + 3, z))
    # thang xuống đáy hẻm
    thang_day(k, -12, -4, "east", 1 - sau, 0)
    thang_day(k, 12, 4, "west", 1 - sau, 0)
    for x, y, z in ((-8, cao, 0), (8, cao, 0)):
        be_dai(k, x, y, z)
    for x, y, z in ((-8, -sau, 4), (8, -sau, -4)):
        be_dai(k, x, y, z)
    k.ruong((19, cao + 1, 0), ts["hang"], "west")
    k.ruong((0, 1 - sau, -5), 1, "south")
    for x in (-16, -8, 8, 16):
        y = next((y for y in range(5, cao) if k.co((x, y, 0))), None)
        if y:
            k.den((x, y, 0), xich=1)
    for x in (-23, 23):
        for z in (-7, 7):
            cot_den(k, x, 0, z, 2)
    k.moc("cua", (-20, 1, 7))


# ---------------------------------------------------------------- 5. giếng trời: trụ giữa, đường ván xoắn lên đỉnh
def cau_xoan(k, ts):
    sau = ts["sau"]
    ds = tron(21.5)
    dat_vuc(k, ds, lambda x, z: sau if math.hypot(x, z) <= 18.5 - rong_mep(k, x, z) else 0)
    k.lam_cu("west", 0.3, 0.2)
    dinh = 18
    vong = 540
    buoc = vong / ts["so_nhip"]
    for x, z in tron(3.2):
        tru_cau(k, x, z, -sau, dinh, "cot" if math.hypot(x, z) > 2.2 else "tuong")
        if math.hypot(x, z) < 1.6:
            tru_cau(k, x, z, dinh + 1, dinh + 10, "tuong")
    k.den((0, dinh + 11, 0))
    ring = [(x, z) for x, z in tron(9.4) if math.hypot(x, z) > 6.3]
    hep = {p for p in ring if not 6.9 <= math.hypot(*p) <= 8.7}
    bac = k.chon("bac", (0, 0, 0))
    for vg in (0, 1):
        for x, z in ring:
            g = (math.degrees(math.atan2(z, x)) - 90) % 360 + vg * 360
            if g > vong:
                continue
            h = min(dinh, int(g / (vong / dinh)))
            if int(g / buoc) in ts["nhip_dut"] and (x, z) in hep:
                continue
            mat_cau(k, (x, z), h)
            if h:
                k.dat((x, h - 1, z), "tuong")
            if math.hypot(x, z) > 8.5 and int(g / buoc) not in ts["nhip_dut"] and abs(g - 0) > 20:
                lan_can(k, (x, z), h, int(g / 9), 5)
    for i in range(ts["so_nhip"] + 1):  # xà đỡ đường ván vào trụ
        g = i * buoc
        h = min(dinh, int(g / (vong / dinh)))
        a = math.radians(g + 90)
        for t in (3, 4, 5, 6, 7):
            x, z = round(math.cos(a) * t), round(math.sin(a) * t)
            k.dat((x, h - 1, z), "tuong")
            if t < 5:
                k.dat((x, h - 2, z), "cot")
        k.den((round(math.cos(a) * 5), h - 1, round(math.sin(a) * 5)), xich=1)
    # đỉnh: sân tròn quanh chóp
    for x, z in tron(6.4):
        if math.hypot(x, z) > 3.2:
            mat_cau(k, (x, z), dinh, "nhan" if 4.5 < math.hypot(x, z) <= 5.4 else "san")
    for x, z in tron(6.4):
        r = math.hypot(x, z)
        if r > 5.4 and z > -2:
            lan_can(k, (x, z), dinh, x + z, 4)
    k.moc("be", (0, dinh + 1, 5))
    # cầu vào: từ bờ nam ra chân đường xoắn
    for z in range(8, 21):
        for x in (-1, 0, 1):
            mat_cau(k, (x, z), 0)
        if z % 4 == 0:
            tru_cau(k, 0, z, -sau, -1, "cot")
            for x in (-1, 1):
                lan_can(k, (x, z), 0, 0, 1)
    # đảo đá trôi lơ lửng quanh giếng
    for gd, r, y in ((200, 16, 13), (340, 15, 19), (60, 17, 8)):
        cx, cz = round(math.cos(math.radians(gd)) * r), round(math.sin(math.radians(gd)) * r)
        for yy, bk in ((y, 3.4), (y - 1, 2.6), (y - 2, 1.5), (y - 3, 0.5)):
            k.dia((cx, yy, cz), bk, "tuong")
        k.dat((cx, y + 1, cz), "cot")
        k.den((cx, y + 2, cz))
        k.co_y_treo((cx - 4, y - 3, cz - 4), (cx + 4, y + 2, cz + 4), "đảo trời trôi trên giếng")
    thang_day(k, 0, -17, "south", 1 - sau, 0)
    for z in (-19, -20):
        k.khoet((0, 1, z), (0, 3, z))
    k.ruong((0, dinh + 1, -5), ts["hang"], "south")
    k.ruong((12, 1 - sau, 0), 2, "west")
    k.ruong((-12, 1 - sau, -3), 1, "east")
    for g in range(0, 360, 45):
        sang_vach(k, lambda u: (round(math.cos(math.radians(g)) * u), round(math.sin(math.radians(g)) * u)), 2 - sau, 11, 23)
    for x, z in ((-4, 20), (4, 20)):
        cot_den(k, x, 0, z, 3)
    k.moc("cua", (0, 1, 21))


# ---------------------------------------------------------------- 6. hẻm đá kẹp giữa hai vách cao, ba cầu ngang và hai vòm đá
def hem_da(k, ts):
    sau = ts["sau"]
    ds = chu_nhat(-17, 17, -21, 21)

    def d(x, z):
        return sau if abs(x) <= 8 - rong_mep(k, z, x, 0.35) and abs(z) <= 17 else 0

    dat_vuc(k, ds, d)
    # vách: thềm đi men ở mặt đất rồi vách đá nhô cao, đỉnh răng cưa
    cao_vach = {}
    for x, z in ds:
        ax = abs(x)
        if ax < 11:
            continue
        nen = 8 + 7 * math.sin((z + (5 if x > 0 else -9)) / 7.0) + (3 if x < 0 else 0)
        h = max(2, round(nen - max(0, 13 - ax) * 2 + k.hat(x // 2, z // 3, 93) * 4 - max(0, ax - 15) * 3))
        cao_vach[x, z] = h
        for y in range(1, h + 1):
            k.dat((x, y, z), "tuong")
        k.khoet((x, h + 1, z), (x, h + 2, z))
    for z0 in (-12, 12):  # vòm đá bắc qua đầu hẻm
        for x in range(-13, 14):
            v = round(11 + 4 * (1 - (x / 13) ** 2))
            for z in (z0, z0 + 1, z0 - 1):
                for y in range(v - (1 if abs(x) > 8 else 0), v + 2):
                    if z == z0 or y <= v:
                        k.dat((x, y, z), "tuong")
        for x in (-13, -12, 12, 13):
            for y in range(1, round(11 + 4 * (1 - (x / 13) ** 2)) + 1):
                k.dat((x, y, z0), "tuong")
    k.lam_cu("south", 0.25, 0.3)
    cau = [-10, 0, 10][: ts["so_nhip"]]
    for i, zc in enumerate(cau):
        gay = i in ts["nhip_dut"]
        for x in range(-10, 11):
            for v in (-1, 0, 1):
                if gay and -3 <= x <= 3 and not (v == -1):
                    continue
                mat_cau(k, (x, zc + v), 0)
            if not (gay and -3 <= x <= 3) and abs(x) < 8:
                for v in (-1, 1):
                    lan_can(k, (x, zc + v), 0, x, 5)
        for x in (-5, 0, 5):
            if gay and x == 0:
                continue
            tru_cau(k, x, zc, -sau, -1, "cot")
    bac_xuong(k, -8, 18, "north", sau, 2)
    thang_day(k, 7, -16, "south", 1 - sau, 0)
    k.khoet((7, 1, -18), (7, 3, -16))
    for x, z in chu_nhat(-6, 6, -15, 15):
        if k.hat(x // 3, z // 4, 95) < 0.2 and abs(x) > 1:
            k.dat((x, 1 - sau, z), "amethyst_block")
            if k.hat(x, z, 96) < 0.35:
                k.dat((x, 2 - sau, z), "amethyst_cluster[facing=up]")
    # hang trong vách: kho của thợ mỏ
    for chieu, zc, hang, bk in ((-1, -5, ts["hang"], 3), (1, 6, 1, 2)):
        for x, z in chu_nhat(11, 14, zc - 2, zc + 2):
            x *= chieu
            k.khoet((x, 1, z), (x, 3, z))
            k.dat((x, 0, z), "san")
            k.dat((x, 4, z), "tuong")
        k.ruong((chieu * 14, 1, zc), hang, "east" if chieu < 0 else "west")
        k.den((chieu * 12, 4, zc + 1), xich=1)
    k.ruong((0, 1 - sau, -8), 1, "south")
    for x, y, z in ((0, 0, 10), (0, 0, -10), (0, -sau, 0)):
        be_dai(k, x, y, z)
    for z in (-16, -6, 6, 16):
        for x in (-9, 9):
            cot_den(k, x, 0, z, 1)
        for chieu in (-1, 1):
            sang_vach(k, lambda u: (chieu * u, z), 2 - sau, 4, 13)
    k.moc("cua", (0, 1, 20))


# ---------------------------------------------------------------- 7. giếng cát tròn, sân trên trụ giữa, bốn cầu nan và bốn cột nhọn
def gieng_tron(k, ts):
    sau = ts["sau"]
    ds = tron(22.4)
    dat_vuc(k, ds, lambda x, z: sau if math.hypot(x, z) <= 17.4 - rong_mep(k, x, z) else 0)
    for x, z in ds:  # vành bờ xây cao thành ba bậc thềm
        r = math.hypot(x, z)
        if r >= 19 and abs(x) > 3 and abs(z) > 3 and z < 6:
            for y in range(1, 2 + int((r - 19) * 1.2) + (1 if (x + z) % 7 == 0 else 0)):
                k.dat((x, y, z), "tuong")
    k.lam_cu(("east", "south"), 0.45, 0.0)
    for x, z in tron(8.6):
        r = math.hypot(x, z)
        for y in range(-sau, 0):
            if r <= 5.2 or y > -3 and r <= 5.2 + 3 + y * 1.0 + 1:
                k.dat((x, y, z), "cot" if r > 4.2 and (x + z) % 3 == 0 else "tuong")
        mat_cau(k, (x, z), 0, "nhan" if 2.6 < r <= 3.4 else "san")
    for x, z in tron(8.6):
        if math.hypot(x, z) > 7.5 and min(abs(x), abs(z)) > 2:
            lan_can(k, (x, z), 0, x - z, 6)
    for x, z in ((4, 4), (-4, 4), (-4, -4), (4, -4)):
        be_dai(k, x, 0, z)
    nan = [(0, 1), (1, 0), (0, -1), (-1, 0)]
    for i, (dx, dz) in enumerate(nan):
        gay = i in ts["nhip_dut"]
        for t in range(9, 19):
            for v in (-1, 0, 1):
                if gay and 11 <= t <= 14 and v != 1:
                    continue
                o = (dx * t + dz * v, dz * t + dx * v)
                mat_cau(k, o, 0)
                if v and not (gay and 11 <= t <= 14):
                    lan_can(k, o, 0, t, 5)
        for t in (10, 16):
            tru_cau(k, dx * t, dz * t, -sau, -1, "cot")
        # cột nhọn canh đầu cầu, cột bắc cao nhất
        cao = (10, 13, 20, 13)[i]
        for v in (-4, 4):
            cx, cz = dx * 20 + dz * v, dz * 20 + dx * v
            for x, z in chu_nhat(cx - 1, cx + 1, cz - 1, cz + 1):
                if (x, z) not in set(ds):
                    continue
                for y in range(1, cao - 4 if (x != cx and z != cz) else cao - 2):
                    k.dat((x, y, z), "tuong")
            tru_cau(k, cx, cz, 1, cao, "cot")
            k.den((cx, cao + 1, cz))
    thang_day(k, 6, 0, "east", 1 - sau, 0)
    thang_day(k, -15, 5, "east", 1 - sau, 0)
    k.khoet((-17, 1, 5), (-16, 3, 5))
    k.khoet((6, 1, 0), (6, 3, 0))
    k.ruong((0, 1, 0), ts["hang"], "south")
    k.ruong((0, 1 - sau, -15), 2, "south")
    k.ruong((13, 1 - sau, 6), 1, "west")
    for g in range(0, 360, 30):
        if g % 90:
            sang_vach(k, lambda u: (round(math.cos(math.radians(g)) * u), round(math.sin(math.radians(g)) * u)), 2 - sau, 10, 22)
    k.moc("cua", (0, 1, 21))


SO_DO = {"cau_don": cau_don, "nga_tu": nga_tu, "cau_ziczac": cau_ziczac, "cau_vom": cau_vom, "cau_xoan": cau_xoan, "hem_da": hem_da, "gieng_tron": gieng_tron}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["so_do"]](k, ts)
    return k
