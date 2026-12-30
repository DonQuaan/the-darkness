"""n07 Đầm Gương: mặt nước phẳng nông một khối, lối đá đi vòng trên mặt hồ, đình và bệ soi bóng xuống nước.

Mỗi biến thể một SƠ ĐỒ lối đi riêng (so_do):
  vong     hồ tròn, vành đá quanh đảo giữa có tháp đình ba tầng, măng đá dựng nửa bắc
  truc     hồ chữ nhật dài, một trục đá thẳng, hai trụ cao trấn đầu bắc
  xoan     lối đá xoắn ốc cuộn vào giữa, bia mộ cao dần
  tam_dao  ba đảo xếp tam giác trên hồ méo, vách băng lệch một bên
  so_tam   hai hồ tròn nối thành hình số tám, mảnh đá trời treo lơ lửng
  san_giua sân vành khăn giữa khơi ôm một hồ sâu sáu khối, đê chắn sóng hở một cung, tháp đèn gãy
  cuu_khuc cầu gỗ đá gấp khúc qua đầm méo, năm bệ đèn rẽ ngang

Tham số: so_dinh là số đình, rong và dai là nửa bề ngang và nửa bề dọc của mặt hồ, cao_dinh là chiều cao đình chính, hang là hạng rương tốt nhất.
Mặt đất y = 0 là mặt nước và mặt lối đá; đáy hồ ở y = -1."""
import math

from nen import HUONG, NGANG, Khuon

BIEN_THE = [
    {"so_do": "vong", "so_dinh": 1, "rong": 17, "dai": 17, "cao_dinh": 15, "hang": 3},
    {"so_do": "truc", "so_dinh": 1, "rong": 9, "dai": 22, "cao_dinh": 6, "hang": 3},
    {"so_do": "xoan", "so_dinh": 0, "rong": 20, "dai": 20, "cao_dinh": 9, "hang": 4},
    {"so_do": "tam_dao", "so_dinh": 2, "rong": 20, "dai": 19, "cao_dinh": 8, "hang": 2},
    {"so_do": "so_tam", "so_dinh": 2, "rong": 22, "dai": 11, "cao_dinh": 13, "hang": 3},
    {"so_do": "san_giua", "so_dinh": 0, "rong": 21, "dai": 21, "cao_dinh": 22, "hang": 4},
    {"so_do": "cuu_khuc", "so_dinh": 1, "rong": 13, "dai": 22, "cao_dinh": 7, "hang": 2},
]


HO_BOSS, SAU_HO = 8.2, 6  # hồ giữa sân của "san_giua": bán kính, số lớp nước (con bơi to nhất cao 4,6 khối phải chìm hẳn)


# ---------------------------------------------------------------- phần thuần toán
def doan(p, a, b):
    """Khoảng cách từ điểm p tới đoạn thẳng a b trên mặt bằng."""
    (px, pz), (ax, az), (bx, bz) = p, a, b
    dx, dz = bx - ax, bz - az
    t = 0.0 if not (dx or dz) else max(0.0, min(1.0, ((px - ax) * dx + (pz - az) * dz) / (dx * dx + dz * dz)))
    return math.hypot(px - ax - dx * t, pz - az - dz * t)


def tren_loi(p, loi, nua):
    return any(doan(p, a, b) <= nua for a, b in loi)


def noi(*diem):
    return list(zip(diem, diem[1:]))


def goc(R, do):
    """Điểm trên đường tròn bán kính R; 0 độ là đông, 90 độ là nam."""
    return round(R * math.cos(math.radians(do))), round(R * math.sin(math.radians(do)))


# ---------------------------------------------------------------- mảnh dựng chung
def ho(k, mat, lat, cao_khi=5):
    """Đổ hồ. mat: tập ô mặt hồ; lat: tập ô có đá nổi ngang mặt nước. Quanh hồ tự đắp một vành bờ để nước không chảy ra."""
    bo = {(x + dx, z + dz) for x, z in mat for dx in (-1, 0, 1) for dz in (-1, 0, 1)} - mat
    bo |= {p for p in lat if p not in mat}
    for x, z in sorted(mat | bo):
        k.dat((x, -1, z), "san")
        if (x, z) in mat and (x, z) not in lat:
            k.dat((x, 0, z), "water")
        else:
            k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, cao_khi, z))
    return bo


def vien_bo(k, bo, lat, chua, cach=7):
    """Mép bờ: đá trang trí lác đác, cứ vài ô một cột đèn, hai đèn cách nhau ít nhất ba ô (bờ chéo không thành hàng đèn đặc). Chừa lối vào."""
    da_co = []
    for x, z in sorted(bo):
        if (x, z) in lat or any(abs(x - a) <= 2 and abs(z - b) <= 2 for a, b in chua) or k.co((x, 1, z)):
            continue
        u = k.hat(x, z, 11)
        if (x * 3 + z * 5) % cach == 0 and all(max(abs(x - a), abs(z - b)) >= 3 for a, b in da_co):
            da_co.append((x, z))
            k.dat((x, 1, z), "rao")
            k.den((x, 2, z))
        elif u < 0.3:
            k.dat((x, 1, z), "trang_tri")


def day_sang(k, mat, lat, buoc=5):
    """Đốm sáng chìm dưới đáy, dọc theo lối đá: ban đêm mặt nước tự chỉ đường."""
    for x, z in sorted(mat - lat):
        if (x + 2 * z) % buoc == 0 and any((x + dx, z + dz) in lat for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            k.dat((x, -1, z), "sang")


def dinh(k, x, z, n, cao, tang=1):
    """Đình vuông cạnh 2n+1: bốn cột, mái xoè, đèn treo giữa. tang > 1 thành tháp đình, mỗi tầng thu vào một khối."""
    k.hop((x - n, -1, z - n), (x + n, 0, z + n), "san")
    y = 1
    for t in range(tang):
        m = max(1, n - t)
        h = max(3, cao // tang - 1) if tang > 1 else cao
        for a in (-m, m):
            for b in (-m, m):
                k.cot(x + a, z + b, y, y + h - 1)
        tran = y + h
        for a in range(-m - 1, m + 2):
            for b in range(-m - 1, m + 2):
                k.dat((x + a, tran, z + b), "mai")
        k.den((x, tran, z), xich=1 if h <= 3 else 2)
        y = tran + 1
    m = max(1, n - tang + 1)
    for i in range(m + 1):
        r = m - i
        k.hop((x - r, y + i, z - r), (x + r, y + i, z + r), "mai")
    k.cot(x, z, y + m + 1, y + m + 2, "rao")


def be(k, x, z):
    """Bệ kê một bậc, mốc việc ở ô trống ngay trên."""
    k.dat((x, 1, z), "nhan")
    k.moc("be", (x, 2, z))


def loi_vao(k, zmax):
    """Ngưỡng cửa phía nam: hai trụ đèn kẹp lối, đứng từ xa đã thấy chỗ vào."""
    for x in (-2, 2):
        k.cot(x, zmax, -1, 0, "san")
        k.cot(x, zmax, 1, 3)
        k.den((x, 4, zmax))
    for x in (-1, 0, 1):
        k.khoet((x, 1, zmax), (x, 3, zmax))
    k.moc("cua", (0, 1, zmax))


def luoi(rx, rz, dk):
    return {(x, z) for x in range(-rx, rx + 1) for z in range(-rz, rz + 1) if dk(x, z)}


# ---------------------------------------------------------------- bảy sơ đồ
def vong(k, ts):
    R = ts["rong"]
    mat = luoi(R, R, lambda x, z: math.hypot(x, z) <= R + 0.3)
    nan = [((0, 0), goc(R + 1, g)) for g in (90, 210, 330)]
    lat = {p for p in mat if math.hypot(*p) <= 5.4 or 9 <= math.hypot(*p) <= 11.4 or tren_loi(p, nan, 1.2)}
    cua = (0, R + 3)
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(R, R + 4)}
    bo = ho(k, mat, lat)
    # măng đá quây nửa bắc, cao nhất ở chính bắc
    for x, z in sorted(bo):
        if z < -3 and k.hat(x, z, 12) < 0.55:
            h = 1 + int((-z / R) * 7 * (0.35 + k.hat(x // 2, z // 2, 13)))
            k.cot(x, z, 1, h, "tuong")
            if k.hat(x, z, 14) < 0.35:
                k.cot(x, z, h + 1, h + 2, "rao")
    vien_bo(k, bo, lat, [cua])
    day_sang(k, mat, lat)
    dinh(k, 0, 0, 3, ts["cao_dinh"], 3)
    for g in (210, 330):
        x, z = goc(10, g)
        for a in (-1, 0, 1):
            k.hop((x + a, 1, z - 2), (x + a, 1 + (a != 1), z - 2), "tuong")  # mảng tường thấp để núp
    k.ruong((0, 1, -3), ts["hang"], "south")
    x, z = goc(R - 1, 210)
    k.ruong((x + 1, 1, z), ts["hang"] - 2, "east")
    k.moc("be", (0, 1, 3))
    loi_vao(k, cua[1])


def truc(k, ts):
    a, b = ts["rong"], ts["dai"]
    mat = luoi(a, b, lambda x, z: True)
    lat = {(x, z) for x, z in mat if abs(x) <= 1 or (abs(z) <= 4 and abs(x) <= 5) or (abs(z) in (11, 12) and abs(x) >= 1 and z % 2 == 0)
           or (z <= -b + 5 and abs(x) <= 6)}
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(b, b + 4)}
    bo = ho(k, mat, lat)
    # tường bao thấp, cao dần về bắc; khuyết hai đoạn làm lối tắt ngang hông
    for x, z in sorted(bo):
        if abs(x) > a and abs(z) <= b and not -3 <= z <= -1 and not 8 <= z <= 10:
            h = 1 + (z < -6) + (z < -15)
            k.cot(x, z, 1, h, "tuong")
            if z % 6 == 0:
                k.cot(x, z, h + 1, h + 2, "cot")
                k.den((x, h + 3, z))
    vien_bo(k, bo, lat, [(0, b + 3)], cach=9)
    day_sang(k, mat, lat, buoc=4)
    # hai trụ vuông vót nhọn đầu bắc
    for s in (-1, 1):
        x, z = s * 6, -b - 1
        k.hop((x - 2, -1, z - 2), (x + 2, 3, z + 2), "tuong")
        k.hop((x - 1, 4, z - 1), (x + 1, 14, z + 1), "tuong")
        k.hop((x, 15, z - 1), (x, 17, z + 1), "nhan")
        k.cot(x, z, 18, 20, "cot")
        k.den((x, 21, z))
        k.dat((x - s, 2, z + 2), "sang")
    dinh(k, 0, 0, 3, ts["cao_dinh"])
    k.ruong((0, 1, -b), ts["hang"], "south")
    k.ruong((-5, 1, 0), ts["hang"] - 2, "east")
    for x, z in ((4, 8), (-4, -9)):
        k.hop((x - 1, -1, z), (x + 1, 1, z), "tuong")
    k.moc("be", (0, 1, 0))
    loi_vao(k, b + 3)


def xoan(k, ts):
    R = ts["rong"]
    mat = luoi(R, R, lambda x, z: math.hypot(x, z) <= R + 0.3)

    def pha(x, z):
        """Chỉ số vòng xoắn tại ô: số nguyên là giữa lối, buoc = 7 khối mỗi vòng."""
        g = (math.atan2(z, x) - math.pi / 2) % (2 * math.pi)
        return (math.hypot(x, z) - 3) / 7 - g / (2 * math.pi)

    lat = {p for p in mat if math.hypot(*p) <= 4.4 or abs(pha(*p) - round(pha(*p))) * 7 <= 1.5 and math.hypot(*p) <= R - 0.5}
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(16, R + 4)}
    bo = ho(k, mat, lat)
    # bia đá đứng mép ngoài lối, càng vào trong càng cao
    for x, z in sorted(lat):
        d = math.hypot(x, z)
        if 5 < d < R - 1 and 0.7 < (pha(x, z) - round(pha(x, z))) * 7 <= 1.5 and (x * 2 + z * 3) % 7 < 2 and abs(x) > 2:
            h = 1 + int((R - d) / 3.5)
            k.cot(x, z, 1, h, "tuong")
            k.dat((x, h + 1, z), k.chon("phien", (x, h + 1, z)) + "[type=bottom]" if (x + z) % 3 else "rao")
    vien_bo(k, bo, lat, [(0, R + 3)], cach=8)
    day_sang(k, mat, lat, buoc=6)
    # lầu mộ giữa xoáy: bốn trụ, mái bậc, chóp nhọn
    for a in (-3, 3):
        for b in (-3, 3):
            k.cot(a, b, 1, ts["cao_dinh"])
            k.den((a, ts["cao_dinh"] + 1, b))
    y = ts["cao_dinh"]
    for i, r in enumerate((3, 2, 2, 1)):
        k.hop((-r, y + i, -r), (r, y + i, r), "mai")
    k.cot(0, 0, y + 4, y + 6, "cot")
    k.den((0, y, 0), xich=2)
    k.ruong((0, 1, -3), ts["hang"], "south")
    x, z = goc(17, 0)
    k.hop((x - 1, -1, z - 1), (x + 1, 0, z + 1), "san")  # bệ riêng cho rương ngoài vòng xoắn
    k.ruong((x, 1, z), ts["hang"] - 2, "west")
    k.moc("be", (0, 1, 0))
    loi_vao(k, R + 3)


def tam_dao(k, ts):
    rx, rz = ts["rong"], ts["dai"]
    mat = luoi(rx, rz, lambda x, z: math.hypot(x / rx, z / rz) <= 1 + 0.12 * math.sin(3 * math.atan2(z, x) + 1) - 0.08)
    dao = [(0, 10), (-11, -6), (10, -5)]
    cau = noi(dao[0], dao[1], dao[2], dao[0]) + [((0, 10), (0, rz + 3))]
    lat = {p for p in mat if any(math.dist(p, d) <= 5.3 for d in dao) or tren_loi(p, cau, 1.1)}
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(14, rz + 4)}
    bo = ho(k, mat, lat)
    # vách băng đông bắc: cao ở lõi, thoải dần, đè lên cả một góc hồ
    dinh_vach = (rx - 3, -rz + 4)
    for x in range(dinh_vach[0] - 9, dinh_vach[0] + 8):
        for z in range(dinh_vach[1] - 7, dinh_vach[1] + 10):
            d = math.dist((x, z), dinh_vach)
            h = int(19 - d * 2.3 + (k.hat(x // 2, z // 2, 15) - 0.5) * 7)
            if h > 0 and not any(math.dist((x, z), c) <= 6 for c in dao):
                k.cot(x, z, -1, h, "tuong")
                if k.hat(x, z, 16) < 0.25:
                    k.dat((x, h, z), "packed_ice")
    vien_bo(k, bo, lat, [(0, rz + 3)], cach=6)
    day_sang(k, mat, lat)
    dinh(k, dao[1][0], dao[1][1], 3, ts["cao_dinh"])
    dinh(k, dao[0][0] - 3, dao[0][1], 1, 4)
    be(k, dao[0][0] + 2, dao[0][1] - 1)
    be(k, dao[1][0], dao[1][1])
    be(k, dao[2][0], dao[2][1])
    for a in (-2, -1, 0):
        k.hop((dao[2][0] + a, 1, dao[2][1] + 3), (dao[2][0] + a, 2, dao[2][1] + 3), "tuong")
    k.ruong((dao[1][0] - 2, 1, dao[1][1] - 2), ts["hang"], "south")
    k.ruong((dao[2][0] + 3, 1, dao[2][1] - 2), ts["hang"] - 1, "west")
    loi_vao(k, rz + 3)


def so_tam(k, ts):
    rx, R = ts["rong"], ts["dai"]
    tam = (-(rx - R), rx - R)
    mat = {(x, z) for x, z in luoi(rx, R, lambda x, z: True) if any(math.hypot(x - c, z) <= R + 0.3 for c in tam)}
    lat = {(x, z) for x, z in mat if any(6 <= math.hypot(x - c, z) <= 8.4 or math.hypot(x - c, z) <= 3.4 for c in tam)
           or abs(z) <= 1 and abs(x) <= rx - R or any(abs(x - c) <= 1 and 0 <= z <= 7 for c in tam[:1])}
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(0, R + 4)}
    bo = ho(k, mat, lat)
    vien_bo(k, bo, lat, [(0, R + 3)], cach=6)
    day_sang(k, mat, lat, buoc=4)
    dinh(k, tam[0], 0, 3, ts["cao_dinh"])
    dinh(k, tam[1], 0, 2, 4)
    # hai trụ thắt eo số tám
    k.cot(0, -5, -1, 9, "cot")
    k.cot(0, -6, -1, 6, "tuong")
    k.cot(0, -4, -1, 4, "tuong")
    k.den((0, 10, -5))
    # mảnh đá trời: ba mảng lơ lửng trên hồ phải
    for i, (x, z, y, r) in enumerate(((tam[1] + 6, -5, 12, 2.6), (tam[1] - 3, 4, 16, 1.8), (tam[1] + 2, 7, 10, 1.4))):
        k.dia((x, y, z), r, "tuong")
        k.dia((x, y - 1, z), max(0.6, r - 1), "tuong")
        k.dat((x, y - 2, z), "sang")
        k.co_y_treo((x - 4, y - 3, z - 4), (x + 4, y + 1, z + 4), f"mảnh đá trời thứ {i + 1}")
    for x, z in ((tam[0] - 7, 0), (tam[1], -7), (tam[1] + 7, 0)):
        be(k, x, z)
    for a in (-1, 0, 1):
        k.hop((tam[1] + a, 1, 6), (tam[1] + a, 2, 6), "tuong")
    k.ruong((tam[0], 1, -2), ts["hang"], "south")
    k.ruong((tam[1], 1, 0), ts["hang"] - 1, "west")
    loi_vao(k, R + 3)


def san_giua(k, ts):
    R = ts["rong"]
    mat = luoi(R, R, lambda x, z: math.hypot(x, z) <= R + 0.3)
    cau = [((0, 0), (0, R + 3)), ((0, 0), (0, -R + 3)), ((0, 0), (-R + 3, 0)), ((0, 0), (R - 3, 0))]
    mut = [(0, -R + 4), (-R + 4, 0), (R - 4, 0)]
    lat = {p for p in mat if math.hypot(*p) <= 12.4 or tren_loi(p, cau, 1.2) or any(math.dist(p, m) <= 3.2 for m in mut)}
    lat -= {p for p in lat if math.hypot(*p) <= HO_BOSS}  # giữa sân là hồ sâu cho chủ vùng bơi, quanh hồ là vành sân khô rộng bốn khối
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(R - 1, R + 4)}
    bo = ho(k, mat, lat, cao_khi=7)
    for x, z in luoi(10, 10, lambda x, z: math.hypot(x, z) <= HO_BOSS + 1.3):
        d = math.hypot(x, z)
        day = -SAU_HO if d <= HO_BOSS - 1 else -1  # gờ nông sát bờ: bơi tới là đứng lên được
        for y in range(-SAU_HO, 0):
            k.dat((x, y, z), "tuong" if d > HO_BOSS else "water" if y > day else "san" if y == day else "tuong")
    for g in range(0, 360, 45):
        x, z = goc(6, g)
        k.dat((x, -SAU_HO, z), "sang")
    k.mocs["boss"] = [(0, 1 - SAU_HO, 0)]
    # đê chắn sóng: dày, cao bốn, hở cả cung phía nam
    for x, z in sorted(luoi(R + 2, R + 2, lambda x, z: R - 0.7 <= math.hypot(x, z) <= R + 1.6)):
        g = math.degrees(math.atan2(z, x)) % 360
        if not 35 <= g <= 145:
            h = 4 + (int(g // 9) % 3 == 0) - int(k.hat(x // 2, z // 2, 17) * 2.2)
            k.cot(x, z, -1, max(1, h), "tuong")
    vien_bo(k, bo, lat, [(0, R + 3)], cach=6)
    day_sang(k, mat, lat, buoc=4)
    # tháp đèn gãy trên đê tây bắc
    x, z = goc(R - 2, 232)
    cao = ts["cao_dinh"]
    k.tru((x, -1, z), 3.6, 7, "tuong")
    k.tru((x, 6, z), 2.6, cao - 9, "tuong")
    for y in range(9, cao - 4, 4):
        k.dia((x, y, z), 2.6, "cot")
        for h in NGANG:
            dx, _, dz = HUONG[h]
            k.dat((x + dx * 2, y + 1, z + dz * 2), "sang")
    k.dia((x, cao - 3, z), 3.4, "mai")
    k.cot(x - 2, z, cao - 2, cao + 1, "cot")
    k.cot(x, z - 2, cao - 2, cao - 1, "cot")
    k.den((x, cao - 2, z))
    # vành lát quanh sân và bốn bệ
    for px, pz in sorted(lat):
        if HO_BOSS < math.hypot(px, pz) <= HO_BOSS + 1 or 11.4 <= math.hypot(px, pz) <= 12.4:
            k.dat((px, 0, pz), "tuong")
    for g in (45, 135, 225, 315):
        x, z = goc(10.4, g)
        k.dat((x, 0, z), "nhan")
        k.moc("be", (x, 1, z))
    for mx, mz in mut:
        k.cot(mx, mz - 2, 1, 2, "cot")
        k.den((mx, 3, mz - 2))
    k.ruong((mut[0][0] + 2, 1, mut[0][1]), ts["hang"], "south")
    k.ruong((mut[1][0], 1, mut[1][1] + 2), ts["hang"] - 2, "east")
    k.ruong((mut[2][0], 1, mut[2][1] + 2), ts["hang"] - 2, "west")
    loi_vao(k, R + 3)


def cuu_khuc(k, ts):
    rx, rz = ts["rong"], ts["dai"]
    mat = luoi(rx + 2, rz, lambda x, z: abs(x - 3 * math.sin(z / 7)) <= rx - 2 - max(0, abs(z) - rz + 8) * 0.9 + 1.5 * math.sin(z / 2.6))
    moc_loi = [(0, rz + 3), (0, 17), (-7, 17), (-7, 9), (6, 9), (6, 1), (-6, 1), (-6, -7), (4, -7), (4, -14), (0, -14), (0, -17)]
    re_ngang = [((-7, 13), (-11, 13)), ((6, 5), (10, 5)), ((-6, -3), (-10, -3)), ((4, -10), (9, -10))]
    lat = {p for p in mat if tren_loi(p, noi(*moc_loi) + re_ngang, 1.1) or math.dist(p, (0, -17)) <= 4.4}
    lat |= {(a + dx, b + dz) for _, (a, b) in re_ngang for dx in range(-2, 3) for dz in range(-2, 3) if math.hypot(dx, dz) <= 2.3}
    lat |= {(x, z) for x in (-1, 0, 1) for z in range(18, rz + 4)}
    bo = ho(k, mat, lat)
    vien_bo(k, bo, lat, [(0, rz + 3)], cach=8)
    day_sang(k, mat, lat, buoc=4)
    # gốc đước cổ thụ: thân lệch, tán phẳng, rễ chống xuống nước
    for x, z, h, r in ((-12, 3, 14, 3.6), (12, -3, 10, 3.0), (11, 14, 7, 2.4), (-9, -15, 8, 2.4)):
        k.cot(x, z, -1, h, "cot")
        k.cot(x + 1, z, -1, h // 2, "cot")
        for dx, dz in ((2, 0), (-1, 1), (0, -1)):
            k.cot(x + dx, z + dz, -1, 1, "cot")
        k.dia((x, h + 1, z), r, "mangrove_leaves")
        k.dia((x, h + 2, z), r - 1.4, "mangrove_leaves")
        k.den((x - 1, h + 1, z), xich=2)
    for _, q in re_ngang:
        be(k, *q)
    be(k, 0, -15)
    dinh(k, 0, -18, 2, ts["cao_dinh"])
    # đoạn lan can ở vài khúc ngoặt để đứng núp
    for x, z in ((-8, 9), (7, 1), (-7, -7)):
        k.hop((x, -1, z - 1), (x, 0, z + 1), "tuong")
        k.hop((x, 1, z - 1), (x, 2, z), "tuong")
    k.ruong((0, 1, -20), ts["hang"], "south")
    k.ruong((-12, 1, 13), ts["hang"] - 1, "east")
    loi_vao(k, rz + 3)


SO_DO = {"vong": vong, "truc": truc, "xoan": xoan, "tam_dao": tam_dao, "so_tam": so_tam, "san_giua": san_giua, "cuu_khuc": cuu_khuc}


def dung(ts, vung, r):
    k = Khuon(vung, r)
    SO_DO[ts["so_do"]](k, ts)
    k.don_vun()
    return k
