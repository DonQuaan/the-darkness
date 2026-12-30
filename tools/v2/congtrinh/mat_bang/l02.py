"""l02 Tháp Học: một trục tháp xoáy (cầu thang bám ngoài thân, đỉnh cắt vát theo vòng) và vành nhà thấp quanh chân.

Trục: thân rỗng, phòng tầng trệt, phòng trên cao mở ra từ cầu thang. Vành: nhà phụ, mộ, giếng, bệ tuỳ vùng.
Tham số (bộ giống nhau ở cả bảy biến thể):
  so_do      sơ đồ mặt bằng, mỗi cái một dáng: vong, ben, do_nat, canh, gieng, xoan_vuong, ba_thap
  nha_phu    số nhà phụ (hoặc số cánh bệ, số hầm mộ)
  xoay       độ xoáy: tổng góc cầu thang quấn quanh trục, độ
  cao        chiều cao thân trục
  ban_kinh   bán kính thân trục
  vat        đỉnh cao dần theo vòng thêm chừng ấy khối
  hang       hạng rương tốt nhất, trùng "hang_ruong" trong JSON
Góc tính bằng độ: 0 là đông (+x), 90 là nam (+z). Cửa chính luôn ở nam."""
import math

from nen import HUONG, NGANG, NGUOC, VAI, Khuon, cong, huong_gan

BIEN_THE = [
    {"so_do": "vong", "nha_phu": 5, "xoay": 540, "cao": 24, "ban_kinh": 6, "vat": 7, "hang": 2},
    {"so_do": "ben", "nha_phu": 4, "xoay": 300, "cao": 17, "ban_kinh": 6, "vat": 4, "hang": 1},
    {"so_do": "do_nat", "nha_phu": 3, "xoay": 200, "cao": 12, "ban_kinh": 7, "vat": 6, "hang": 2},
    {"so_do": "canh", "nha_phu": 5, "xoay": 720, "cao": 34, "ban_kinh": 4, "vat": 5, "hang": 3},
    {"so_do": "gieng", "nha_phu": 2, "xoay": 540, "cao": 20, "ban_kinh": 3, "vat": 4, "hang": 3},
    {"so_do": "xoan_vuong", "nha_phu": 0, "xoay": 1080, "cao": 24, "ban_kinh": 20, "vat": 4, "hang": 4},
    {"so_do": "ba_thap", "nha_phu": 3, "xoay": 360, "cao": 27, "ban_kinh": 4, "vat": 6, "hang": 2},
]


def khoang_cach(x, z, vuong):
    return max(abs(x), abs(z)) if vuong else math.hypot(x, z)


def goc_do(x, z, dau):
    """Góc của (x, z) tính từ hướng dau, theo chiều kim đồng hồ nhìn từ trên, trong [0; 360)."""
    return (math.degrees(math.atan2(z, x)) - dau) % 360


def bac_xoan(x, z, ngoai, rong):
    """Số vòng đã đi (số thực, liên tục) của bậc thềm xoắn vuông tại (x, z): càng vào trong càng cao."""
    t = goc_do(x, z, 90) / 360
    u = (ngoai - max(abs(x), abs(z))) / rong
    return math.floor(u - t) + t


def diem(goc, r, tam=(0, 0)):
    g = math.radians(goc)
    return tam[0] + round(math.cos(g) * r), tam[1] + round(math.sin(g) * r)


def nen_san(k, ban, vai="san", cao_khi=4):
    """Lát nền và khoét khoảng trời thấp trên đó để đồi cây không chen vào lối đi."""
    for x, z in ban:
        k.dat((x, 0, z), vai)
        k.khoet((x, 1, z), (x, cao_khi, z))


def tron(tam, r):
    n = math.ceil(r)
    return [(tam[0] + x, tam[1] + z) for x in range(-n, n + 1) for z in range(-n, n + 1) if x * x + z * z <= r * r]


def than_truc(k, tam, R, cao, vat, dau, vuong=False, day=0):
    """Thân trục rỗng từ y = day. Mỗi cột cao thêm theo góc nên đỉnh là một đường xoắn. Trả về đỉnh từng ô tường."""
    cx, cz = tam
    n = math.ceil(R)
    dinh = {}
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = khoang_cach(x, z, vuong)
            if d > R + (0 if vuong else 0.4):
                continue
            h = cao + round(vat * goc_do(x, z, dau) / 360)
            if d <= R - 1.3:
                k.dat((cx + x, day, cz + z), "san")
                k.khoet((cx + x, day + 1, cz + z), (cx + x, cao - 1, cz + z))
                k.dat((cx + x, cao, cz + z), "mai")  # sàn mái lõm sau vành xoắn
            else:
                for y in range(day, h + 1):
                    k.dat((cx + x, y, cz + z), "tuong")
                trong_vung = goc_do(x, z, dau) % 30
                if trong_vung < 8:  # sống đứng nhô theo nhịp: nhìn xa thấy thân chia múi
                    for y in range(day + 1, h + 2):
                        k.dat((cx + x, y, cz + z), "cot")
                dinh[cx + x, cz + z] = h
    return dinh


def cua_so(k, tam, R, goc, y, vuong=False):
    """Khe cửa sổ có khối sáng phía sau."""
    c, s = math.cos(math.radians(goc)), math.sin(math.radians(goc))
    t = R / max(abs(c), abs(s)) if vuong else R
    x, z = tam[0] + round(c * (t - 0.2)), tam[1] + round(s * (t - 0.2))
    k.khoet((x, y, z), (x, y + 1, z))
    k.dat((x, y - 1, z), "sang")


def cua_xuyen(k, tam, goc, R, y, rong=1, cao=3, vuong=False, san="san"):
    """Đục lối đi theo hướng goc từ ruột trục ra quá mặt tường một khối, nền lát ở lớp y."""
    c, s = math.cos(math.radians(goc)), math.sin(math.radians(goc))
    ngang = (-s, c)
    xa = R / max(abs(c), abs(s)) if vuong else R
    t = max(0.0, xa - 2.6)
    while t <= xa + 1.2:
        for v in range(-rong, rong + 1):
            x, z = tam[0] + round(c * t + ngang[0] * v), tam[1] + round(s * t + ngang[1] * v)
            k.dat((x, y, z), san)
            k.khoet((x, y + 1, z), (x, y + cao, z))
        t += 0.5


def cau_thang(k, tam, R, xoay, cao_vong, dau, vuong=False, rong=3, day=0):
    """Cầu thang quấn ngoài thân, mỗi vòng lên cao_vong khối. Trả về danh sách (góc đã đi, x, y, z, mép ngoài)."""
    n = math.ceil(R + rong) + 1
    ds = []
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = khoang_cach(x, z, vuong)
            if not (R + (0 if vuong else 0.4)) < d <= R + rong:
                continue
            g = goc_do(x, z, dau)
            while g <= xoay:
                ds.append((g, tam[0] + x, day + 1 + int(g / 360 * cao_vong), tam[1] + z, d > R + rong - 1))
                g += 360
    for _, x, y, z, _ in ds:
        k.khoet((x, y + 1, z), (x, y + 3, z))
    for _, x, y, z, _ in ds:
        k.dat((x, y, z), "san")
        k.giu_o.add((x, y, z))
    return ds


def lan_can(k, ds, nhip_den=47):
    """Lan can cách quãng ở mép ngoài, thỉnh thoảng một ngọn đèn: đêm nhìn thấy đường xoắn."""
    lan = -99.0
    for i, (g, x, y, z, ngoai) in enumerate(sorted(ds)):
        if not ngoai or k.co((x, y + 1, z)) or g < 25:
            continue
        if g - lan >= nhip_den:
            k.dat((x, y + 1, z), "rao")
            k.den((x, y + 2, z))
            lan = g
        elif int(g / 14) % 2 == 0:
            k.dat((x, y + 1, z), "rao")


def phong_tren(k, tam, R, y, goc_cua, hang, vuong=False):
    """Phòng trên cao trong thân: cửa mở ra đúng bậc thang cao bằng sàn."""
    cx, cz = tam
    n = math.ceil(R)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            if khoang_cach(x, z, vuong) <= R - 1.3:
                k.dat((cx + x, y, cz + z), "san")
                k.khoet((cx + x, y + 1, cz + z), (cx + x, y + 3, cz + z))
                k.dat((cx + x, y + 4, cz + z), "mai")
    cua_xuyen(k, tam, goc_cua, R, y, rong=1, vuong=vuong)
    g = goc_cua + 180
    px, pz = diem(g, max(1, R - 2), tam)
    k.ruong((px, y + 1, pz), hang, huong_gan(cx - px, cz - pz) if (px, pz) != tam else "south")
    k.den((cx, y + 4, cz), xich=1)


def thu_vien(k, tam, R, goc_tranh):
    """Phòng tầng trệt: kệ sách thấp dựa tường, đèn treo giữa. Đây là thứ làm cho tháp ra tháp học."""
    for g in range(0, 360, 30):
        if min(abs((g - t + 180) % 360 - 180) for t in goc_tranh) < 45:
            continue
        x, z = diem(g, R - 2, tam)
        if (x, z) != tam:
            k.dat((x, 1, z), "bookshelf")
            if g % 60 == 0:
                k.dat((x, 2, z), "bookshelf")
    k.den((tam[0], 5 if k.dac((tam[0], 5, tam[1])) else 6, tam[1]), xich=1)


def nha(k, tam, nx, nz, mat, ruong=0, do_mai=True, truc="x"):
    """Nhà thấp: tường ba khối, mái hai dốc (hoặc đã sập), một cửa, đèn, bàn học. tam là giữa nhà, mat là hướng cửa."""
    cx, cz = tam
    x0, x1, z0, z1 = cx - nx, cx + nx, cz - nz, cz + nz
    k.phong((x0, 0, z0), (x1, 4, z1), tran="mai" if do_mai else "air")
    for x, z in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)):
        k.cot(x, z, 1, 3)
    if do_mai:
        k.mai_doc((x0, 0, z0), (x1, 0, z1), 4, truc=truc)
        k.khoet((x0 + 1, 4, z0 + 1), (x1 - 1, 4, z1 - 1))
    else:
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if x in (x0, x1) or z in (z0, z1):
                    if k.hat(x, z, 71) < 0.45:
                        k.khi((x, 3, z))
                    if k.hat(x, z, 72) < 0.2:
                        k.khi((x, 2, z))
    dx, _, dz = HUONG[mat]
    cua = (cx + dx * nx, cz + dz * nz)
    for t in range(0, 3):
        x, z = cua[0] + dx * t, cua[1] + dz * t
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, 2, z))
    for x, z in ((cx + dz * 2, cz + dx * 2), (cx - dz * 2, cz - dx * 2)):  # cửa sổ hai bên
        wx, wz = cx + dz * nx if dz == 0 else x, cz + dx * nz if dx == 0 else z
        if (dz == 0 and abs(z - cz) <= nz) or (dx == 0 and abs(x - cx) <= nx):
            k.khi((x if dx == 0 else cx + dx * nx, 2, z if dz == 0 else cz + dz * nz))
    lui = (cx - dx * (nx - 1), cz - dz * (nz - 1))
    k.dat((lui[0], 1, lui[1]), "bookshelf")
    canh = (lui[0] + abs(dz), lui[1] + abs(dx))
    if ruong:
        k.ruong((canh[0], 1, canh[1]), ruong, mat)
    else:
        k.dat((canh[0], 1, canh[1]), "trang_tri")
    if do_mai:
        k.den((cx, 4, cz)) if k.dac((cx, 3, cz)) else treo_den(k, cx, cz)
    else:
        k.den((lui[0], 2, lui[1]))


def treo_den(k, x, z):
    """Đèn treo dưới mái: tìm khối đặc thấp nhất trên đầu."""
    y = 4
    while y < 20 and not k.dac((x, y, z)):
        y += 1
    k.den((x, y, z), xich=max(1, y - 3))


def duong(k, a, b, rong=1, vai="nhan"):
    """Lối lát đá từ a tới b, khoét đầu."""
    n = int(max(abs(b[0] - a[0]), abs(b[1] - a[1]), 1))
    for i in range(n + 1):
        x, z = round(a[0] + (b[0] - a[0]) * i / n), round(a[1] + (b[1] - a[1]) * i / n)
        for v in range(-rong // 2 + 1, rong // 2 + 1):
            for p in ((x + v, z), (x, z + v)):
                if not k.co((p[0], 1, p[1])):
                    k.dat((p[0], 0, p[1]), "tuong" if vai == "nhan" and (i + v) % 3 else vai)
                    k.khoet((p[0], 1, p[1]), (p[0], 2, p[1]))


def cot_den(k, x, z, cao=2):
    if not k.co((x, 0, z)):
        k.dat((x, 0, z), "san")
    k.cot(x, z, 1, cao, "rao")
    k.den((x, cao + 1, z))


def truc_chinh(k, ts, tam, dau=100, vuong=False, cao_vong=None, cua=(90,), phong=True):
    """Trục hoàn chỉnh: thân, cầu thang, phòng trệt, phòng trên, cửa sổ, lan can."""
    R, cao = ts["ban_kinh"], ts["cao"]
    cao_vong = cao_vong or max(6, round((cao - 4) / (ts["xoay"] / 360)))
    dinh = than_truc(k, tam, R, cao, ts["vat"], dau, vuong)
    nb = cau_thang(k, tam, R, ts["xoay"], cao_vong, dau, vuong)
    cao_thang = 1 + int(ts["xoay"] / 360 * cao_vong)
    for i, g in enumerate(range(0, ts["xoay"], 75)):  # khe sáng đi theo vòng thang
        y = 4 + int(g / 360 * cao_vong)
        if y + 2 < cao:
            cua_so(k, tam, R, dau + g + 40, y, vuong)
    for g in cua:
        cua_xuyen(k, tam, g, R, 0, vuong=vuong)
    if phong and R >= 4:
        for x, z in [(tam[0] + i, tam[1] + j) for i in range(-R, R + 1) for j in range(-R, R + 1)]:
            if khoang_cach(x - tam[0], z - tam[1], vuong) <= R - 1.3:
                k.dat((x, 5, z), "mai")
        thu_vien(k, tam, R, cua)
        yf = min(cao - 5, cao_thang - 2)
        if yf >= 7:
            goc = dau + (yf - 1 + 0.5) / cao_vong * 360
            phong_tren(k, tam, R, yf, goc % 360, ts["hang"], vuong)
    return dinh, nb


def cua_ngoai(k, x, z):
    k.khoet((x, 1, z), (x, 2, z))
    k.dat((x, 0, z), "san")
    k.moc("cua", (x, 1, z))


def so_do_vong(k, ts, r):
    """Sân tròn, nhà rải đều trên vành, tường thấp nối lưng các nhà, trục giữa."""
    nen_san(k, tron((0, 0), 20))
    for x, z in tron((0, 0), 20):
        d = math.hypot(x, z)
        if 11.2 < d <= 12.4:
            k.dat((x, 0, z), "cot")
        elif d > 18.8 and abs(x) > 3 and (goc_do(x, z, 0) % 24) > 5:
            k.dat((x, 1, z), "rao")
    lan_can(k, truc_chinh(k, ts, (0, 0), dau=115, cao_vong=12)[1], nhip_den=60)
    for i in range(ts["nha_phu"]):
        g = 126 + 288 * i / (ts["nha_phu"] - 1)
        x, z = diem(g, 16)
        mat = huong_gan(-x, -z)
        doc = mat in ("east", "west")
        nha(k, (x, z), 3, 3, mat, ruong=(1 if i == 1 else 0), truc="z" if doc else "x")
        duong(k, diem(g, 10.5), diem(g, 12.5))
    duong(k, (0, 10), (0, 20), rong=3)
    for x in (-3, 3):
        cot_den(k, x, 13)
        cot_den(k, x, 19)
    cua_ngoai(k, 0, 20)


def so_do_ben(k, ts, r):
    """Bến dài: trục đứng đầu tây, nhà sàn xếp hàng dọc cầu ván về phía đông, mỏ neo cọc ngoài cuối bến."""
    truc = (-15, 0)
    nen_san(k, tron(truc, 10.5))
    nen_san(k, [(x, z) for x in range(-8, 28) for z in range(-3, 4)], "mai")
    lan_can(k, truc_chinh(k, ts, truc, dau=240, cao_vong=12, cua=(0, 90))[1], nhip_den=60)
    for i in range(ts["nha_phu"]):
        x = -1 + i * 8
        ben = -1 if i % 2 == 0 else 1
        z = ben * 7
        nen_san(k, [(a, b) for a in range(x - 4, x + 5) for b in range(z - 4, z + 5) if abs(b) >= 3], "san", 3)
        nha(k, (x, z), 3, 3, "south" if ben < 0 else "north", ruong=(1 if i in (1, 3) else 0))
    for x in range(-6, 28, 5):
        for z in (-3, 3):
            if not k.co((x, 1, z)) and not k.co((x, 0, z + (3 if z > 0 else -3))):
                k.cot(x, z, 1, 2, "cot")
                k.den((x, 3, z))
    for z in (-3, 3):  # hai cột neo cuối bến
        k.cot(28, z, 0, 7, "cot")
        k.den((28, 8, z))
    cua_ngoai(k, 27, 0)


def so_do_do_nat(k, ts, r):
    """Trục vuông cụt, đoạn ngọn đổ nằm chéo sân thành dãy tường; ba nhà mất mái ở ba góc."""
    san = [(x, z) for x in range(-21, 22) for z in range(-19, 20) if k.hat(x // 3, z // 3, 81) < 0.82 or max(abs(x + 6), abs(z + 4)) < 14 or abs(x + 6) < 3]
    nen_san(k, san)
    truc = (-7, -5)
    truc_chinh(k, ts, truc, dau=110, vuong=True, cao_vong=12, cua=(90, 0))
    for t in range(0, 22):  # ngọn tháp gãy: ống đổ nằm dài, chui qua được
        x, z = 2 + t, -10 + t * 2 // 3
        ry = 4 if t < 9 else 3
        for v in range(-3, 4):
            for y in range(1, ry + 2):
                d = math.hypot(v, y - 2)
                if 1.9 < d <= 3.3 and k.hat(x, y, z + v, 82) > 0.05 + t * 0.014:
                    k.dat((x, y, z + v), "cot" if t % 6 == 0 else "tuong")
                elif d <= 1.9:
                    k.khoet((x, y, z + v), (x, y, z + v))
    k.den((8, 1, -6))
    goc = [((-14, 13), "east", 2, "x"), ((8, 13), "north", 0, "x"), ((17, -15), "west", 0, "z")]
    for tam, mat, ru, truc_mai in goc[: ts["nha_phu"]]:
        nen_san(k, [(a, b) for a in range(tam[0] - 5, tam[0] + 6) for b in range(tam[1] - 5, tam[1] + 6)], cao_khi=3)
        nha(k, tam, 4, 3, mat, ruong=ru, do_mai=False, truc=truc_mai)
    duong(k, (-7, 5), (-7, 19), rong=3)
    k.dong_vun((3, 1, 2), 3.2, 3)
    k.dong_vun((15, 1, 8), 2.4, 2)
    cot_den(k, -11, 9)
    cot_den(k, -3, 15)
    cua_ngoai(k, -7, 19)


def so_do_canh(k, ts, r):
    """Trục mảnh rất cao, năm đài tròn đeo quanh cầu thang ở năm độ cao, mỗi đài một trụ chống: từ xa là chong chóng bậc thang."""
    nen_san(k, tron((0, 0), 9))
    R, dau, cao_vong = ts["ban_kinh"], 115, 14
    dinh, nb = truc_chinh(k, ts, (0, 0), dau=dau, cao_vong=cao_vong, phong=False)
    for x, z in tron((0, 0), R - 1.3):
        k.dat((x, 5, z), "mai")
    thu_vien(k, (0, 0), R, (90,))
    lan_can(k, nb)  # đặt trước đài: nhịp cầu khoét sau sẽ mở lại lan can đúng chỗ rẽ
    n = ts["nha_phu"]
    dai = []
    for i in range(n):
        g = 40 + i * 112  # góc đã đi trên thang tính từ chân
        y = 1 + int(g / 360 * cao_vong)
        tam = diem(dau + g, R + 9)
        dai.append((tam, y, dau + g))
    for tam, y, g in dai:
        o = tron(tam, 4.4)
        for x, z in o:
            k.khoet((x, y + 1, z), (x, y + 4, z))
        for x, z in o:
            k.dat((x, y, z), "san")
            if math.hypot(x - tam[0], z - tam[1]) > 3.3:
                k.dat((x, y - 1, z), "tuong")
        bac = {(x, z): h for _, x, h, z, _ in nb if abs(h - y) <= 3}
        c, sn = math.cos(math.radians(g)), math.sin(math.radians(g))
        for x, z in tron((0, 0), R + 7):  # cầu ngắn nối đài vào thang: không đè lên bậc, chỉ mở lan can ở chỗ rẽ
                if not (R + 1.2 <= x * c + z * sn <= R + 6 and abs(z * c - x * sn) <= 1.7):
                    continue
                if (x, z) in bac:
                    h = bac[x, z]
                    if abs(h - y) <= 1:
                        k.khoet((x, h + 1, z), (x, h + 2, z))
                    continue
                k.dat((x, y, z), "san")
                k.khoet((x, y + 1, z), (x, y + 3, z))
        k.tru((tam[0], 0, tam[1]), 1.5, y, "cot")
    for i, (tam, y, g) in enumerate(dai):
        for a in range(0, 360, 30):
            x, z = diem(a, 4, tam)
            if abs((a - (g + 180) + 180) % 360 - 180) > 50 and k.co((x, y, z)) and not k.co((x, y + 1, z)):
                k.dat((x, y + 1, z), "rao")
        px, pz = diem(g, 2, tam)
        k.dat((px, y, pz), "nhan")
        k.moc("be", (px, y + 1, pz))
        qx, qz = diem(g + 70, 3, tam)
        k.cot(qx, qz, y + 1, y + 2 + i % 3, "cot")
        k.den((qx, y + 3 + i % 3, qz))
    tam, y, g = dai[-1]
    px, pz = diem(g - 60, 2, tam)
    k.ruong((px, y + 1, pz), ts["hang"], huong_gan(tam[0] - px, tam[1] - pz))
    tam, y, g = dai[1]
    px, pz = diem(g - 60, 2, tam)
    k.ruong((px, y + 1, pz), 1, huong_gan(tam[0] - px, tam[1] - pz))
    duong(k, (0, R + 5), (0, 22), rong=3)
    for x in (-2, 2):
        cot_den(k, x, 20)
    cua_ngoai(k, 0, 22)
    return True


def so_do_gieng(k, ts, r):
    """Tháp học lộn ngược: giếng sâu, bậc xoắn bám thành giếng đi xuống, lõi là một mũi tháp mảnh vươn lên khỏi miệng."""
    sau, ngoai = 14, 13
    nen_san(k, [p for p in tron((0, 0), 19) if math.hypot(*p) > ngoai - 0.5])
    for x, z in tron((0, 0), ngoai + 1.4):
        d = math.hypot(x, z)
        if d > ngoai - 0.3:
            for y in range(-sau, 1):
                k.dat((x, y, z), "cot" if goc_do(x, z, 0) % 40 < 6 else "tuong")
        else:
            k.dat((x, -sau, z), "san")
            k.khoet((x, -sau + 1, z), (x, 4, z))
    dau, cao_vong = 90, sau / (ts["xoay"] / 360)
    ds = []
    for x, z in tron((0, 0), ngoai - 0.3):
        d = math.hypot(x, z)
        if d <= ngoai - 3.4:
            continue
        g = goc_do(x, z, dau)
        while g <= ts["xoay"]:
            y = max(-sau, -int(g / 360 * cao_vong))
            ds.append((g, x, y, z, d < ngoai - 2.4))
            g += 360
    for _, x, y, z, _ in ds:
        k.khoet((x, y + 1, z), (x, y + 3, z))
    for _, x, y, z, _ in ds:
        k.dat((x, y, z), "san")
    lan_can(k, [(g, x, y, z, ng) for g, x, y, z, ng in ds if y > -sau + 6], nhip_den=53)
    dinh = than_truc(k, (0, 0), ts["ban_kinh"], ts["cao"] - sau, ts["vat"], dau, day=-sau)
    for x, z in tron((0, 0), ts["ban_kinh"] - 1.3):
        k.dat((x, -sau + 5, z), "mai")
    cua_xuyen(k, (0, 0), 90, ts["ban_kinh"], -sau, rong=0)
    k.den((0, -sau + 5, 0), xich=1)
    k.ruong((0, -sau + 1, -1), ts["hang"], "south")
    for y in range(-sau + 4, 1, 4):
        for g in (30, 150, 270):
            x, z = diem(g, ts["ban_kinh"])
            k.dat((x, y, z), "sang")
    k.mai_non((0, ts["cao"] - sau + 1, 0), 3.4, 8)
    for i in range(ts["nha_phu"]):  # hai gian hầm khoét vào đáy giếng
        g = (40, 340)[i]  # tránh cung tây, nơi vòng bậc thấp nhất đi ngang: đục hầm ở đó là cụt lối lên
        c, s = math.cos(math.radians(g)), math.sin(math.radians(g))
        for t in range(8, 17):
            for v in range(-2, 3):
                x, z = round(c * t - s * v), round(s * t + c * v)
                k.dat((x, -sau, z), "san")
                k.khoet((x, -sau + 1, z), (x, -sau + 3, z))
                k.dat((x, -sau + 4, z), "mai")
        for t in range(14, 18):  # phần hầm ăn ra ngoài thành giếng: xây vách và đầu hồi, không để đất lở vào
            for v in (-3, 3) if t < 17 else range(-3, 4):
                x, z = round(c * t - s * v), round(s * t + c * v)
                if not k.co((x, -sau + 1, z)) and (x, -sau + 1, z) not in k.o:
                    for y in range(-sau, -sau + 5):
                        k.dat((x, y, z), "tuong")
        x, z = round(c * 16), round(s * 16)
        if i == 0:
            k.ruong((x, -sau + 1, z), 2, huong_gan(-c, -s))
        else:
            k.dat((x, -sau + 1, z), "bookshelf")
            k.dat((x, -sau + 2, z), "bookshelf")
        x, z = round(c * 14), round(s * 14)
        k.den((x, -sau + 4, z), xich=1)
    k.moc("bia", (0, -sau + 1, 6))
    for x, z in tron((0, 0), ngoai + 0.6):  # gờ miệng giếng, chừa đầu bậc ở phía nam
        if math.hypot(x, z) > ngoai - 0.5 and not (z > 0 and abs(x) < 5):
            k.dat((x, 1, z), "rao")
    for giua, nua, cao_ke in ((270, 24, 21), (197, 19, 16), (343, 19, 16)):  # ba kệ sách khổng lồ đứng vòng cung sau lưng giếng
        for x, z in tron((0, 0), 19):
            d, lech = math.hypot(x, z), (goc_do(x, z, 0) - giua + 180) % 360 - 180
            if d <= 15.6 or abs(lech) > nua:
                continue
            khung = abs(lech) > nua - 4 or abs(lech) < 2
            for y in range(1, cao_ke + 1):
                k.dat((x, y, z), "cot" if khung or y % 5 == 0 else "nhan" if y == cao_ke else "tuong" if d > 17.6 else "bookshelf")
            if khung:
                k.dat((x, cao_ke + 1, z), "cot")
                k.dat((x, cao_ke + 2, z), "nhan")
            elif d > 16.5:
                k.dat((x, cao_ke + 1, z), "mai")
    for g in (45, 135, 225, 315):
        x, z = diem(g, 16)
        k.cot(x, z, 1, 6, "cot")
        k.den((x, 7, z))
    duong(k, (0, 13), (0, 19), rong=3)
    cua_ngoai(k, 0, 19)
    return True


def so_do_xoan_vuong(k, ts, r):
    """Tháp học đặc hình vuông xoắn ốc: thềm quấn từ ngoài vào giữa, đỉnh có chòi. Đi hết một vòng lên thêm năm khối."""
    ngoai, rong, nac = ts["ban_kinh"], 4, 5
    cao = {}
    for x in range(-ngoai, ngoai + 1):
        for z in range(-ngoai, ngoai + 1):
            s = bac_xoan(x, z, ngoai, rong)
            h = max(0, min(ts["cao"], math.floor(s * nac)))
            cao[x, z] = h
    for (x, z), h in cao.items():
        k.dat((x, 0, z), "san")
        for y in range(1, h + 1):
            k.dat((x, y, z), "san" if y == h else "cot" if y % 6 == 0 else "tuong")
        k.khoet((x, h + 1, z), (x, h + 3, z))
    for (x, z), h in cao.items():  # gờ thấp ở mép hụt: đường xoắn hiện rõ từ xa
        ra = huong_gan(x, z)
        q = (x + HUONG[ra][0], z + HUONG[ra][2])
        if h >= 3 and h - cao.get(q, 0) >= 3 and (x + z) % 2 == 0:
            k.dat((x, h + 1, z), "rao")
            if (x * 3 + z) % 14 == 0:
                k.den((x, h + 2, z))
    dinh = max(cao.values())
    for (cx, cz), cao_thap in (((-21, 21), 13), ((-21, -21), 20), ((21, -21), 27), ((21, 21), 34)):  # bốn tháp canh góc, cao dần theo chiều thềm xoắn
        for x in range(cx - 2, cx + 3):
            for z in range(cz - 2, cz + 3):
                goc_thap = abs(x - cx) == 2 and abs(z - cz) == 2
                for y in range(0, cao_thap + 1):
                    k.dat((x, y, z), "cot" if goc_thap or y % 9 == 8 else "tuong")
        for h in NGANG:
            for y in range(cao_thap - 3, 6, -7):
                k.dat((cx + 2 * HUONG[h][0], y, cz + 2 * HUONG[h][2]), "sang")
        k.hop((cx - 2, cao_thap + 1, cz - 2), (cx + 2, cao_thap + 1, cz + 2), "nhan")
        k.mai_non((cx, cao_thap + 2, cz), 2.9, 6)
    for x, z in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        y = cao[x, z]
        k.cot(x, z, y + 1, dinh + 5, "cot")
    for x in range(-4, 5):
        for z in range(-4, 5):
            k.dat((x, dinh + 6, z), "mai")
    k.mai_non((0, dinh + 7, 0), 3.6, ts["vat"])
    k.den((0, dinh + 6, 0), xich=2)
    k.dat((0, cao[0, 0], 0), "nhan")
    k.moc("be", (0, cao[0, 0] + 1, 0))
    k.ruong((0, cao[0, -2] + 1, -2), ts["hang"], "south")
    for y0, goc in ((1, 0), (1, 180)):  # hai gian khoét vào chân đế: chỗ núp bão cát
        c = 1 if goc == 0 else -1
        k_sau = [(c * t, v) for t in range(ngoai - 6, ngoai + 1) for v in range(-2, 3)]
        h = min(cao[p] for p in k_sau)
        if h >= 4:
            for x, z in k_sau:
                k.khoet((x, 1, z), (x, 3, z))
            x = c * (ngoai - 6)
            k.ruong((x, 1, 0), 2 if goc == 0 else 1, "west" if c < 0 else "east") if goc == 180 else k.dat((x, 1, 0), "bookshelf")
            k.den((c * (ngoai - 3), 4, 0), xich=1)
    nen_san(k, [(x, z) for x in range(-5, 6) for z in range(ngoai + 1, ngoai + 3)], cao_khi=3)
    for x in (-3, 3):
        cot_den(k, x, ngoai + 2)
    cua_ngoai(k, 0, ngoai + 2)
    return True


def so_do_ba_thap(k, ts, r):
    """Ba tháp mảnh cao thấp thành tam giác, hai nhịp cầu trên cao, sân mộ ở giữa với hầm mộ thấp."""
    san = [(x, z) for x in range(-21, 22) for z in range(-20, 22) if z <= 21 - abs(x) * 0.6 and z >= -20 + max(0, abs(x) - 14) * 1.5]
    nen_san(k, san)
    R = ts["ban_kinh"]
    thap = [((0, -13), ts["cao"]), ((-14, 8), ts["cao"] - 7), ((14, 8), ts["cao"] - 14)]
    for i, (tam, cao) in enumerate(thap):
        t2 = dict(ts, cao=cao, xoay=ts["xoay"] if i == 0 else 270)
        vao = math.degrees(math.atan2(-tam[1], -tam[0])) % 360
        dinh, nb = truc_chinh(k, t2, tam, dau=vao + 20, cao_vong=12, cua=(vao,), phong=False)
        k.ruong((tam[0], 1, tam[1] - 1), ts["hang"] if i == 0 else 1, "south") if i != 2 else k.dat((tam[0], 1, tam[1] - 1), "bookshelf")
        k.den((tam[0] + 1, 1, tam[1] - 1))
        k.mai_non((tam[0], cao + 1, tam[1]), R - 0.4, 6 + 2 * (i == 0))
        lan_can(k, nb)
    for x in range(-11, 12):  # xà cầu nối hai tháp thấp: nhìn xa thành cổng
        k.dat((x, 11, 8), "cot")
        if x % 4 == 0:
            k.den((x, 11, 8), xich=2)
    for i in range(3):
        g = 30 + 120 * i
        x, z = diem(g, 6)
        k.dat((x, 0, z), "nhan")
        k.moc("be", (x, 1, z))
    for x in range(-18, 19, 4):
        for z in range(-14, 19, 4):
            if (x, z) in set(san) and k.hat(x, z, 91) < 0.55 and 8 < math.hypot(x, z) and all(math.hypot(x - t[0], z - t[1]) > 9 for t, _ in thap) and abs(x) > 3:
                k.dat((x, 1, z), "rao" if k.hat(x, z, 92) < 0.5 else "nhan")
                k.dat((x, 0, z + 1), "trang_tri" if k.hat(x, z, 93) < 0.2 else "san")
    ham = [(-15, -10), (15, -10), (0, 14)]
    for i, (x, z) in enumerate(ham[: ts["nha_phu"]]):
        if i == 2:
            continue
        nha(k, (x, z), 2, 3, "south", ruong=(2 if i == 0 else 0), truc="z")
    duong(k, (0, 3), (0, 21), rong=3)
    for x in (-3, 3):
        cot_den(k, x, 14)
        cot_den(k, x, 20)
    cot_den(k, 0, 0, 3)
    cua_ngoai(k, 0, 21)
    return True


SO_DO = {"vong": so_do_vong, "ben": so_do_ben, "do_nat": so_do_do_nat, "canh": so_do_canh, "gieng": so_do_gieng, "xoan_vuong": so_do_xoan_vuong, "ba_thap": so_do_ba_thap}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["so_do"]](k, ts, r)
    if ts["so_do"] in ("do_nat", "vong", "ben"):
        k.lam_cu("west", 0.55 if ts["so_do"] == "do_nat" else 0.2, 0.6 if ts["so_do"] == "do_nat" else 0.3)
    k.don_vun()
    return k
