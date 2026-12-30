"""t03 Cổng Ải: cửa quan chắn lối, tháp canh kèm cổng. Lối đi thẳng xuyên các lớp cổng, phòng nằm trong chân tháp hoặc trong lòng núi.

Bảy sơ đồ khác hẳn nhau (tham số "so_do"): hai vọng lâu giữa tường thành, ba lớp cổng nối tiếp, hầm ải xuyên gò đá, phễu tường dồn vào
tháp nghiêng, sân tử thủ trước thành lâu, đèo kẹp giữa hai vách, bốn cổng quay về một tâm.
Toạ độ: cổng chính ở nam (+z), lối đi dọc trục z, y = 0 là mặt đất."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong

# thap: số tháp; lop: số lớp cổng; rong: bề ngang cả cụm; cao: tháp cao nhất; hang: hạng rương tốt nhất (trùng "hang_ruong").
BIEN_THE = [
    {"so_do": "hai_vong", "thap": 2, "lop": 1, "rong": 45, "cao": 27, "hang": 2},
    {"so_do": "tam_quan", "thap": 6, "lop": 3, "rong": 17, "cao": 30, "hang": 2},
    {"so_do": "ham_nui", "thap": 2, "lop": 2, "rong": 35, "cao": 19, "hang": 3},
    {"so_do": "pheu", "thap": 4, "lop": 2, "rong": 43, "cao": 24, "hang": 2},
    {"so_do": "tu_thu", "thap": 6, "lop": 2, "rong": 31, "cao": 30, "hang": 3},
    {"so_do": "deo", "thap": 2, "lop": 1, "rong": 45, "cao": 34, "hang": 4},
    {"so_do": "tu_mon", "thap": 8, "lop": 4, "rong": 39, "cao": 26, "hang": 3},
]


def nen(k, x0, z0, x1, z1, cao=4):
    """Lát nền và ghi không khí thật phía trên: chỗ người đi được. Vẽ trước, tường và tháp đè lên sau."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            k.dat((x, 0, z), "san")
    k.khoet((x0, 1, z0), (x1, cao, z1))


def rang(k, x0, z0, x1, z1, y):
    """Răng cưa quanh mép một mặt bằng phẳng."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x in (x0, x1) or z in (z0, z1)) and (x + z) % 2 == 0:
                k.dat((x, y, z), "tuong")


def tuong(k, x0, z0, x1, z1, cao, lom=0):
    """Đoạn tường đặc có răng cưa; lom > 0: đỉnh sứt mẻ tới chừng ấy lớp."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            h = cao - int(k.hat(x // 2, z // 2, 81) * (lom + 1))
            for y in range(1, h + 1):
                k.dat((x, y, z), "cot" if y == h - 1 else "tuong")
            if not lom and (x + z) % 2 == 0 and (x in (x0, x1) or z in (z0, z1)):
                k.dat((x, h + 1, z), "tuong")


def loi_qua(k, x, z0, z1, nua, cao, song=True):
    """Lối vòm xuyên tường dọc trục z: rộng 2*nua+1, cao `cao` ở giữa; viền cột ở hai mặt, song sắt kéo lửng ở mặt ngoài."""
    for z in range(z0, z1 + 1):
        for v in range(-nua, nua + 1):
            h = cao - (1 if abs(v) == nua else 0)
            k.khoet((x + v, 1, z), (x + v, h, z))
            k.dat((x + v, 0, z), "cot" if v == 0 and z % 3 == 0 else "san")
    for z in (z0, z1):
        for v in (-nua - 1, nua + 1):
            for y in range(1, cao + 1):
                k.dat((x + v, y, z), "cot")
        for v in range(-nua - 1, nua + 2):
            k.dat((x + v, cao + 1, z), "nhan" if v == 0 else "cot")
    if song:
        for v in range(-nua, nua + 1):
            h = cao - (1 if abs(v) == nua else 0)
            k.hop((x + v, h - (v % 2), z1), (x + v, h, z1), "song")


def thap(k, cx, cz, r, cao, mai="rang", tron=False, cua="south", tang=7):
    """Tháp rỗng: phòng chân tháp có cửa, thang leo ở vách bắc lên phòng gác ở lớp `tang`, khe nhìn ba phía."""
    trong_thap = lambda x, z: math.hypot(x, z) <= r - 1 + 0.2 if tron else max(abs(x), abs(z)) < r
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            if tron and math.hypot(x, z) > r + 0.3:
                continue
            h = cao
            if mai == "gay":
                h = max(tang + 6, cao - int((x + z + 2 * r) * 1.1 + k.hat(cx + x, cz + z, 82) * 3))
            k.dat((cx + x, 0, cz + z), "san")
            for y in range(1, h + 1):
                if not trong_thap(x, z):
                    vien = y in (tang, h) or not tron and abs(x) == r and abs(z) == r
                    k.dat((cx + x, y, cz + z), "cot" if vien else "tuong")
                elif y in (tang, tang + 5):
                    k.dat((cx + x, y, cz + z), "san")
                else:
                    k.khi((cx + x, y, cz + z))
    dx, _, dz = HUONG[cua]
    k.khoet((cx + dx * r, 1, cz + dz * r), (cx + dx * r, 2, cz + dz * r))
    for h in ("south", "east", "west"):
        ax, _, az = HUONG[h]
        k.khoet((cx + ax * r, tang + 2, cz + az * r), (cx + ax * r, tang + 3, cz + az * r))
        if cao >= tang + 12:
            k.khoet((cx + ax * r, cao - 4, cz + az * r), (cx + ax * r, cao - 3, cz + az * r))
    if mai == "rang":
        for x in range(-r - 1, r + 2):
            for z in range(-r - 1, r + 2):
                d = math.hypot(x, z) if tron else max(abs(x), abs(z))
                if r + (0.3 if tron else 0) < d <= r + 1.3:
                    k.dat((cx + x, cao, cz + z), "cot")
                    if (x + z) % 2 == 0:
                        k.dat((cx + x, cao + 1, cz + z), "tuong")
                elif d <= r:
                    k.dat((cx + x, cao, cz + z), "san")
    elif mai in ("chop", "nhon"):
        doc = 1 if mai == "chop" else 2
        for i in range((r + 2) * doc):
            nua = r + 1 - i // doc
            for x in range(-nua, nua + 1):
                for z in range(-nua, nua + 1):
                    if not tron or math.hypot(x, z) <= nua + 0.3:
                        k.dat((cx + x, cao + 1 + i, cz + z), "mai")
        for i in range(2):
            k.dat((cx, cao + 1 + (r + 2) * doc + i, cz), "rao")


def ruot_thap(k, cx, cz, r, tang=7):
    """Đồ trong tháp, vẽ sau khi làm cũ: vách đỡ thang, thang leo, đèn treo hai phòng."""
    z = cz - r + 1
    for y in range(1, tang + 3):
        k.dat((cx, y, z - 1), "tuong")
    k.thang_leo((cx, 1, z), tang + 1, "south")
    k.khi((cx, tang + 2, z))
    for tran in (tang, tang + 5):
        k.dat((cx, tran, cz), "san")
        k.den((cx, tran, cz), xich=1)


def cot_den(k, x, z, cao=2):
    for y in range(1, cao + 1):
        k.dat((x, y, z), "rao")
    k.den((x, cao + 1, z))


def num(k, x, z):
    """Mảng tường thấp để núp."""
    for v in (-1, 0, 1):
        k.hop((x + v, 1, z), (x + v, 1 if v else 2, z), "tuong")


# ---- bảy sơ đồ: mỗi hàm vẽ khối lớn rồi trả về hàm đặt đồ mảnh (gọi sau khi làm cũ) ----
def hai_vong(k, ts):
    nen(k, -10, -10, 10, 10, 5)
    nen(k, -22, -4, 22, 4, 3)
    for dau in (-1, 1):
        for x in range(14, 23):
            cao = 9 - (x - 14) // 2 - (3 if dau > 0 else 0)
            tuong(k, x * dau, -1, x * dau, 1, max(2, cao), lom=2)
    tuong(k, -4, -2, 4, 2, 13)
    loi_qua(k, 0, -2, 2, 2, 7)
    thap(k, -9, 0, 4, ts["cao"], "rang")
    thap(k, 9, 0, 4, 20, "gay")
    k.dong_vun((15, 1, -5), 4.5, 3)
    k.khoet((17, 1, -1), (18, 3, 1))  # lỗ thủng trong tường cánh đông: lối tắt

    def do():
        ruot_thap(k, -9, 0, 4)
        ruot_thap(k, 9, 0, 4)
        k.ruong((-6, 8, 0), 2, "west")
        k.ruong((12, 1, 0), 1, "west")
        for x, z in ((-3, 6), (3, 6), (-3, -6), (3, -6)):
            cot_den(k, x, z)
        k.den((0, 8, 0), xich=1)
        for p in ((0, 1, 7), (0, 1, -7), (-6, 1, 7)):
            k.moc("be", p)
        k.moc("cua", (0, 1, 10))
    return do


def tam_quan(k, ts):
    nen(k, -4, -22, 4, 22, 5)
    lop = ((16, 14, 7, "chop"), (0, 19, 10, "chop"), (-16, ts["cao"], 13, "nhon"))
    for z, ct, cc, mai in lop:
        nen(k, -9, z - 4, 9, z + 4, 3)
        tuong(k, -4, z - 1, 4, z + 1, cc)
        loi_qua(k, 0, z - 1, z + 1, 1, min(cc - 2, 6))
        for x in (-6, 6):
            thap(k, x, z, 3, ct, mai, tron=True, tang=6)
    for x in (-6, 6):  # cầu gió nối các lớp: đi trên cao nhìn xuống lối giữa
        for z in range(-13, 14):
            if abs(z) > 2 and abs(z) < 14:
                k.dat((x, 12, z), "phien")
                k.dat((x, 11, z), "tuong" if abs(z) in (3, 4, 12, 13) else "cot")
                if z % 2:
                    k.dat((x + (1 if x > 0 else -1), 12, z), "tuong")
                    k.dat((x + (1 if x > 0 else -1), 13, z), "rao")

    def do():
        for z, _, cc, _ in lop:
            for x in (-6, 6):
                ruot_thap(k, x, z, 3, tang=6)
            k.den((0, min(cc - 2, 6) + 1, z), xich=1)
        k.ruong((-5, 7, 0), 2, "west")
        k.ruong((7, 1, -16), 1, "west")
        for z in (-8, 8):
            num(k, -3, z)
            cot_den(k, 3, z)
        for p in ((0, 1, 9), (0, 1, -7), (0, 1, -21)):
            k.moc("be", p)
        k.moc("cua", (0, 1, 22))
    return do


def ham_nui(k, ts):
    nen(k, -13, 9, 13, 17, 6)
    nen(k, -3, -25, 3, -22, 4)
    for x in range(-17, 18):
        for z in range(-23, 9):
            d = math.hypot(x, (z + 6) * 1.05) / 18
            if d >= 1:
                continue
            h = round(17 * (1 - d ** 2.4) + (k.hat(x // 3, z // 3, 83) - 0.4) * 4) + 1
            for y in range(0, max(1, h) + 1):
                k.dat((x, y, z), "tuong" if k.hat(x // 2, y // 2, z // 2, 84) < 0.65 else "cobbled_deepslate")
    tuong(k, -9, 7, 9, 9, 13)
    loi_qua(k, 0, 7, 9, 2, 6)
    for x in (-11, 11):
        thap(k, x, 9, 3, ts["cao"], "rang")
    for z in range(-23, 8):
        for v in range(-2, 3):
            k.dat((v, 0, z), "san")
            k.khoet((v, 1, z), (v, 5 - (abs(v) == 2), z))
    for dau, z in ((-1, -1), (1, -13)):
        a, b = sorted((3 * dau, 8 * dau))
        for x in range(a, b + 1):
            for zz in range(z - 3, z + 4):
                k.dat((x, 0, zz), "san")
                k.dat((x, 5, zz), "mai")
                k.khoet((x, 1, zz), (x, 4, zz))

    def do():
        for x in (-11, 11):
            ruot_thap(k, x, 9, 3)
        k.ruong((-8, 1, -1), 3, "east")
        k.ruong((8, 1, -13), 2, "west")
        k.ruong((13, 8, 9), 1, "west")
        for dau, z in ((-1, -1), (1, -13)):
            k.den((5 * dau, 5, z), xich=1)
            k.hop((5 * dau, 1, z - 3), (6 * dau, 2, z - 3), "trang_tri")
        for z in (-21, -16, -10, -4, 2):
            k.dat((0, 0, z), "sang")
            k.den((0, 6, z), xich=1)
        for x in (-2, 2):  # cổng trong: hai trụ và hàng song gãy
            k.hop((x, 1, -7), (x, 4, -7), "cot")
        for x in (-1, 1):
            k.hop((x, 4, -7), (x, 5, -7), "song")
        for x in (-5, 5):
            cot_den(k, x, 14, 3)
        for p in ((0, 1, 2), (0, 1, -10), (0, 1, -19)):
            k.moc("be", p)
        k.moc("cua", (0, 1, 17))
    return do


def pheu(k, ts):
    for z in range(-18, 19):
        nua = max(8, 8 + round((z + 2) * 0.65))
        nen(k, -nua, z, nua, z, 4)
    for dau in (-1, 1):
        for z in range(-2, 19):  # hai cánh tường chéo mở dần về nam
            x = 8 + round((z + 2) * 0.65)
            cao = 9 - (z + 2) // 4
            if not (dau > 0 and 7 <= z <= 9):
                for v in (0, 1):
                    tuong(k, dau * (x + v), z, dau * (x + v), z, cao, lom=1)
        for y in range(1, ts["cao"] - 2):  # tháp nghiêng vuốt dần
            co = y // 6
            x0, x1 = sorted((dau * (3 + co // 2), dau * (14 - co)))
            z0, z1 = -8 + co, 0 - co // 2
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    k.dat((x, y, z), "cot" if y % 6 == 5 or x in (x0, x1) and z in (z0, z1) else "tuong")
        a, b = sorted((dau * 6, dau * 11))
        k.hop((min(dau * 3, dau * 14), 0, -8), (max(dau * 3, dau * 14), 0, 0), "san")
        k.hop((a, ts["cao"] - 2, -5), (b, ts["cao"] - 2, -2), "nhan")
        k.giu((a, ts["cao"] - 4, -6), (b, ts["cao"], -1))
        k.khoet((min(dau * 7, dau * 10), 1, -6), (max(dau * 7, dau * 10), 4, -2))
        k.khoet((dau * 8, 1, -1), (dau * 8, 2, 0))
        for x in (dau * 13,):  # cột đá nhọn đứng ngoài cánh tường
            k.hop((x - 1, 0, -14), (x + 1, 3, -12), "tuong")
            k.hop((x, 4, -13), (x, 15, -13), "cot")
            k.dat((x, 16, -13), "nhan")
            k.giu((x - 1, 0, -14), (x + 1, 16, -12))
    tuong(k, -3, -6, 3, -3, 12)
    loi_qua(k, 0, -6, -3, 2, 7)
    tuong(k, -7, -14, 7, -13, 7, lom=1)
    loi_qua(k, 0, -14, -13, 2, 5, song=False)

    def do():
        for dau in (-1, 1):
            a, b = sorted((dau * 6, dau * 11))
            rang(k, a, -5, b, -2, ts["cao"] - 1)
            for y in (ts["cao"] - 7, ts["cao"] - 6):  # cửa sổ cao nhìn xuống lối vào
                k.khi((dau * 7, y, -2))
                k.khi((dau * 10, y, -2))
        k.ruong((-10, 1, -5), 2, "east")
        k.ruong((10, 1, -5), 1, "west")
        for dau in (-1, 1):
            k.den((dau * 8, 5, -4), xich=1)
            for z in (4, 12):
                cot_den(k, dau * 4, z)
        num(k, -8, 6)
        num(k, 7, 2)
        k.den((0, 8, -4), xich=1)
        for p in ((0, 1, 8), (-6, 1, 2), (0, 1, -9)):
            k.moc("be", p)
        k.moc("cua", (0, 1, 18))
    return do


def tu_thu(k, ts):
    nen(k, -15, -12, 15, 22, 5)
    nen(k, -12, -21, 12, -12, 3)
    tuong(k, -9, -19, 9, -12, 18)
    for x in (-12, 12):
        thap(k, x, -15, 3, ts["cao"], "chop")
    loi_qua(k, 0, -19, -12, 2, 8)
    k.hop((-3, 19, -17), (3, 23, -14), "tuong")
    k.khoet((-2, 20, -14), (2, 21, -14))
    for i in range(5):
        k.hop((-4 + i, 24 + i, -18), (4 - i, 24 + i, -13), "mai")
    for dau in (-1, 1):
        tuong(k, dau * 14, -10, dau * 14, 17, 4, lom=2)
        k.khoet((dau * 14, 1, 2), (dau * 14, 3, 4))
        a, b = sorted((dau * 4, dau * 14))
        tuong(k, a, 18, b, 19, 5, lom=1)
        thap(k, dau * 13, 18, 2, 11 if dau < 0 else 8, "rang", cua="west" if dau > 0 else "east", tang=20)
    tuong(k, -6, 17, -4, 20, 12)
    tuong(k, 4, 17, 6, 20, 12)
    k.hop((-3, 9, 18), (3, 11, 19), "tuong")
    for dau in (-1, 1):
        for i, z in enumerate((-7, -3, 3, 9, 13)):
            x = dau * (11 - i % 2)
            k.hop((x, 1, z), (x, 2 if i % 2 else 1, z), "trang_tri")

    def do():
        k.ruong((-12, 1, -15), 3, "east")
        k.ruong((12, 1, -15), 2, "west")
        for x in (-12, 12):
            k.den((x, 7, -15), xich=1)
        for x in (-4, 4):
            cot_den(k, x, -9, 3)
            cot_den(k, x, 14, 3)
        for z in (-17, -14):
            k.den((0, 9, z), xich=1)
        k.den((0, 9, 18), xich=1)
        num(k, -6, 3)
        num(k, 6, -2)
        for p in ((-8, 1, -6), (8, 1, -6), (-8, 1, 10), (8, 1, 10)):
            k.moc("be", p)
        k.moc("cua", (0, 1, 22))
    return do


def deo(k, ts):
    nen(k, -6, -16, 6, 16, 5)
    for dau, dinh in ((-1, 26), (1, 14)):
        for x in range(6, 23):
            for z in range(-14, 15):
                mep = 14 - (x - 6) * 0.35 - (0 if dau < 0 else 4)
                h = dinh - (x - 6) * 0.9 - max(0, abs(z - 2 * dau) - 4) * 1.1 + (k.hat(dau * x // 3, z // 3, 85) - 0.5) * 7
                if abs(z) > mep + k.hat(x, z, 86) * 2 or h < 1:
                    continue
                for y in range(0, round(h) + 1):
                    k.dat((dau * x, y, z), "snow_block" if y == round(h) else "tuong" if k.hat(x // 3, y // 2, z // 3, 87) < 0.5 else "stone")
    for x in range(-21, -5):
        for z in range(-9, 6):
            if abs(x + 13) <= 4 and abs(z + 2) <= 4:
                for y in range(1, 27):
                    k.dat((x, y, z), "tuong")
    thap(k, -13, -2, 3, ts["cao"], "nhon", cua="east", tang=24)
    k.khoet((-10, 1, -4), (-6, 3, 0))  # hang trú dưới chân vọng lâu
    k.khoet((6, 1, -4), (11, 3, 0))
    thap(k, 12, 6, 3, 19, "chop", tang=12)
    tuong(k, -5, -2, 5, 2, 10)
    loi_qua(k, 0, -2, 2, 2, 6)
    k.khoet((-4, 11, -1), (4, 13, 1))  # mặt cổng phẳng, chỗ đứng quanh rương
    k.khoet((4, 12, -2), (4, 13, -2))

    def do():
        k.dat((4, 11, -1), "cot")  # thang khoét trong mặt bắc của cổng, lên chỗ đặt rương
        k.thang_leo((4, 1, -2), 11, "north")
        k.ruong((-2, 11, 1), 4, "north")
        k.ruong((-9, 1, -2), 2, "east")
        k.ruong((10, 1, -2), 1, "west")
        for x in (-7, 7):
            k.den((x, 4, -2), xich=1)
        for z in (-9, 9):
            cot_den(k, -5, z)
            cot_den(k, 5, z)
        k.den((0, 7, 0), xich=1)
        num(k, 3, -8)
        k.dia((0, 0, -9), 2.5, "nhan")
        k.dat((0, 0, -9), "sang")
        k.moc("be", (0, 1, -9))
        k.moc("cua", (0, 1, 16))
    return do


def tu_mon(k, ts):
    for x in range(-19, 20):
        for z in range(-19, 20):
            if math.hypot(x, z) <= 11.3 or min(abs(x), abs(z)) <= 3:
                nen(k, x, z, x, z, 4)
    cao = {"south": (13, 9), "east": (17, 13), "north": (ts["cao"], 20), "west": (21, 16)}
    for huong, hai in cao.items():
        dx, _, dz = HUONG[huong]
        o = lambda ra, ngang: (dx * ra - dz * ngang, dz * ra + dx * ngang)
        for dau, h in zip((-1, 1), hai):
            for ra in range(13, 16):
                for n in range(4, 7):
                    x, z = o(ra, dau * n)
                    for y in range(0, h + 1):
                        k.dat((x, y, z), "cot" if y in (1, h - 2) else "tuong")
            x, z = o(14, dau * 5)
            k.hop((x - 1, h + 1, z - 1), (x + 1, h + 1, z + 1), "mai")
            k.hop((x, h + 2, z), (x, h + 4, z), "rao")
        for n in range(-3, 4):
            for ra in range(13, 16):
                x, z = o(ra, n)
                for y in range(min(hai) - 4, min(hai) - 1):
                    k.dat((x, y, z), "cot" if y == min(hai) - 4 else "tuong")
        for n in range(-4, 5):
            for ra in range(12, 17):
                x, z = o(ra, n)
                k.dat((x, min(hai) - 1, z), "mai")
                if ra == 14:
                    k.dat((x, min(hai), z), "mai")
        for n in (-7, 7):  # trụ ốp bậc dưới chân cổng
            for ra, h in ((13, 5), (14, 7), (15, 5)):
                x, z = o(ra, n)
                k.hop((x, 0, z), (x, h, z), "tuong")
    for sx in (-1, 1):
        for sz in (-1, 1):
            for i in range(8, 14):  # tường vát thấp, chừa một khe mỗi góc để lách ra
                x, z = sx * i, sz * (21 - i)
                nen(k, x, z, x, z, 4)
                nen(k, x - sx, z, x - sx, z, 4)
                if i != 10:
                    tuong(k, x, z, x, z, 4 if i % 3 else 6, lom=1)
                    tuong(k, x - sx, z, x - sx, z, 3, lom=1)
    k.dia((0, 0, 0), 3.5, "nhan")

    def do():
        k.dat((0, 0, 0), "sang")
        k.ruong((-3, 1, -18), 3, "east")
        k.ruong((-18, 1, 3), 2, "north")
        for x, z in ((-3, -10), (3, 10), (10, -3), (-10, 3)):
            cot_den(k, x, z, 3)
        for huong, hai in cao.items():
            dx, _, dz = HUONG[huong]
            k.den((dx * 14, min(hai) - 4, dz * 14), xich=1)
        num(k, 0, -6)
        num(k, 0, 6)
        for p in ((0, 1, 0), (-7, 1, -7), (7, 1, -7), (7, 1, 7), (-7, 1, 7)):
            k.moc("be", p)
        k.moc("cua", (0, 1, 19))
    return do


SO_DO = {"hai_vong": hai_vong, "tam_quan": tam_quan, "ham_nui": ham_nui, "pheu": pheu, "tu_thu": tu_thu, "deo": deo, "tu_mon": tu_mon}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    do = SO_DO[ts["so_do"]](k, ts)
    k.lam_cu(("west", "north"), 0.55 if vung in ("phe_tich", "sa_mac") else 0.3, 0.6 if vung in ("phe_tich", "nghia_dia") else 0.2)
    do()
    k.don_vun()
    return k
