"""t08 Pháo Đài Đất: luỹ đất đắp theo hình sao, hào khô và các vành đồng tâm ôm lấy một lõi.

Thứ tự trong dung(): bản đồ độ cao của từng ô -> đổ đất, đào hào -> khoét hầm trong luỹ, cổng, phòng lõi -> làm cũ -> đồ mảnh (bậc dốc,
tường chắn, đèn, rương, mốc).

Góc tính bằng độ: 0 đông (+x), 90 nam (+z), 180 tây, 270 bắc. Cổng chính luôn ở nam.
  canh        số cánh sao (4 tới 7); xoay: góc của cánh đầu tiên; ban_kinh: từ tâm tới mũi cánh; lom: chỗ lõm giữa hai cánh, phần của ban_kinh
  vong        các vành từ ngoài vào, mỗi vành [mép trong, loại, số]: mép tính theo phần bán kính sao; loại "hao" (số = độ sâu), "luy"
              (số = độ cao, mặt trong dựng đứng;
              số thứ tư nếu có là độ dốc mặt ngoài: 1 bước lên được, lớn hơn thì thành vách), "san" (sân bằng, số không dùng)
  loi         lõi giữa: "go" gò đất có phòng bên trong, "bac" gò ba cấp có dốc leo lên đỉnh từ phía bắc, "thap" tháp tròn rỗng, "san" sân trống; cao_loi, rong_loi: cao và bán kính lõi
  thap_mui    độ cao tháp ở mũi cánh (0 là không có)
  cat         [hướng, bề rộng] phần bị xẻ mất hẳn khỏi hình sao (pháo đài hở lưng); bề rộng 0 là còn nguyên
  sap         các hướng luỹ đã sạt thành lối tắt
  so_be       số mốc "be"; hang: hạng rương tốt nhất, trùng "hang_ruong" trong JSON"""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, cong, huong_gan

BIEN_THE = [
    {"canh": 5, "xoay": 90, "ban_kinh": 23, "lom": 0.62, "vong": [[0.66, "hao", 3], [0.38, "luy", 4], [0.0, "san", 0]],
     "loi": "go", "cao_loi": 9, "rong_loi": 7, "thap_mui": 0, "cat": [0, 0], "sap": [205], "so_be": 3, "hang": 2},
    {"canh": 4, "xoay": 45, "ban_kinh": 23, "lom": 0.56, "vong": [[0.72, "luy", 5], [0.56, "san", 0], [0.3, "luy", 13, 4], [0.0, "san", 0]],
     "loi": "san", "cao_loi": 0, "rong_loi": 0, "thap_mui": 0, "cat": [0, 0], "sap": [315], "so_be": 3, "hang": 3},
    {"canh": 7, "xoay": 90, "ban_kinh": 22, "lom": 0.76, "vong": [[0.84, "luy", 3], [0.0, "san", 0]],
     "loi": "bac", "cao_loi": 15, "rong_loi": 14, "thap_mui": 0, "cat": [0, 0], "sap": [330, 150], "so_be": 3, "hang": 3},
    {"canh": 6, "xoay": 0, "ban_kinh": 22, "lom": 0.64, "vong": [[0.8, "luy", 4], [0.0, "san", 0]],
     "loi": "san", "cao_loi": 0, "rong_loi": 0, "thap_mui": 19, "cat": [0, 0], "sap": [240], "so_be": 3, "hang": 2},
    {"canh": 5, "xoay": 270, "ban_kinh": 23, "lom": 0.74, "vong": [[0.64, "luy", 12, 2], [0.0, "san", 0]],
     "loi": "san", "cao_loi": 0, "rong_loi": 0, "thap_mui": 14, "cat": [0, 0], "sap": [198], "so_be": 4, "hang": 4},
    {"canh": 6, "xoay": 90, "ban_kinh": 23, "lom": 0.68, "vong": [[0.66, "luy", 6], [0.0, "san", 0]],
     "loi": "thap", "cao_loi": 23, "rong_loi": 6, "thap_mui": 0, "cat": [270, 180], "sap": [30], "so_be": 1, "hang": 4},
    {"canh": 7, "xoay": 270, "ban_kinh": 23, "lom": 0.82, "vong": [[0.8, "luy", 3], [0.7, "san", 0], [0.5, "luy", 7, 2], [0.4, "san", 0], [0.18, "luy", 13, 4], [0.0, "san", 0]],
     "loi": "san", "cao_loi": 0, "rong_loi": 0, "thap_mui": 0, "cat": [0, 0], "sap": [20, 160], "so_be": 4, "hang": 3},
]


def lech(a, b):
    """Góc lệch nhỏ nhất giữa hai hướng, độ."""
    return abs((a - b + 180) % 360 - 180)


def goc_cua(x, z):
    return math.degrees(math.atan2(z, x)) % 360


def ban_kinh_sao(goc, canh, xoay, R, lom):
    """Khoảng cách từ tâm tới viền sao theo hướng goc: mỗi nửa cánh là một đoạn thẳng từ mũi tới chỗ lõm."""
    buoc = 360 / canh
    a = (goc - xoay) % buoc
    a = math.radians(min(a, buoc - a))                  # lệch so với mũi gần nhất
    nua = math.radians(buoc / 2)
    mx, my = R, 0.0
    lx, ly = R * lom * math.cos(nua), R * lom * math.sin(nua)
    dx, dy = lx - mx, ly - my
    return (mx * dy - my * dx) / (math.cos(a) * dy - math.sin(a) * dx)


def vanh_tai(u, vong):
    """Vành chứa phần bán kính u -> (mép ngoài, mép trong, loại, số)."""
    ngoai = 1.0
    for trong, loai_v, so, *doc in vong:
        if u >= trong:
            return ngoai, trong, loai_v, so, doc[0] if doc else 1
        ngoai = trong
    return ngoai, 0.0, "san", 0, 1


def cao_doc(cao, cach_mep, doc=1):
    """Luỹ đất: cách mép ngoài càng xa càng cao (mỗi khối vào trong lên doc khối), nhiều nhất bằng cao."""
    return min(cao, 1 + int(max(0.0, cach_mep) * doc))


def cao_bac_go(x, z, d, rong, cao):
    """Gò ba cấp; dải rộng 5 ở phía bắc là dốc lên đỉnh, mỗi khối vào trong cao thêm một."""
    cap = cao // 3
    h = cao if d <= rong * 0.45 else cap * 2 if d <= rong * 0.72 else cap
    if z < 0 and abs(x) <= 2:
        h = min(cao, 1 + int(max(0.0, rong + 0.3 - d)))
    return h


class Hinh:
    """Phần thuần toán: ô (x, z) thuộc vành nào, cao bao nhiêu."""

    def __init__(self, ts, k):
        self.ts, self.k = ts, k

    def vien(self, x, z):
        t = self.ts
        return ban_kinh_sao(goc_cua(x, z), t["canh"], t["xoay"], t["ban_kinh"], t["lom"])

    def trong(self, x, z):
        huong, rong = self.ts["cat"]
        d = math.hypot(x, z)
        if rong and d > 9 and lech(goc_cua(x, z), huong) < rong / 2:
            return False
        return d <= self.vien(x, z) + 0.2

    def o(self, x, z):
        """(độ cao mặt đất đắp, loại vành, cách mép ngoài, cách mép trong) tính bằng khối."""
        s = self.vien(x, z)
        u = min(1.0, math.hypot(x, z) / s)
        ngoai, trong, loai_v, so, doc = vanh_tai(u, self.ts["vong"])
        ra, vao = (ngoai - u) * s, (u - trong) * s
        if loai_v == "hao":
            return -so, loai_v, ra, vao
        if loai_v == "luy":
            c = cao_doc(so, ra, doc)
            sap = [h for h in self.ts["sap"] if lech(goc_cua(x, z), h) < 16]
            if sap:
                c = int(self.k.hat(x, z, 51) * 1.8)     # gạch đất sạt: cao nhất một khối, bước qua được
            return c, loai_v, ra, vao
        return 0, loai_v, ra, vao

    def loi(self, x, z):
        """Độ cao phần lõi giữa tại (x, z)."""
        t = self.ts
        d = math.hypot(x, z)
        if t["loi"] == "go" and d <= t["rong_loi"] + 0.3:
            return max(1, round(t["cao_loi"] * (1 - (d / (t["rong_loi"] + 1)) ** 2)))
        if t["loi"] == "bac" and d <= t["rong_loi"] + 0.3:
            return cao_bac_go(x, z, d, t["rong_loi"], t["cao_loi"])
        if t["loi"] == "thap" and d <= t["rong_loi"] + 0.3:
            return t["cao_loi"] - (2 if d > t["rong_loi"] - 1.2 and self.k.hat(x // 2, z // 2, 53) < 0.5 else 0)
        return 0


def dung(ts, vung, r):
    k = Khuon(vung, r)
    h = Hinh(ts, k)
    R = ts["ban_kinh"]
    o_dat = [(x, z) for x in range(-R, R + 1) for z in range(-R, R + 1) if h.trong(x, z)]
    cao, loai_o, mep = {}, {}, {}
    for x, z in o_dat:
        c, loai_v, ra, vao = h.o(x, z)
        loi = h.loi(x, z)
        if loi:
            c, loai_v = loi, "loi"
        cao[x, z], loai_o[x, z], mep[x, z] = c, loai_v, (ra, vao)

    day = min(0, min(cao.values()))
    tran = max(cao.values()) + 2

    # Đổ đất và đào hào. Khí thật phủ lên mọi ô trong viền sao để đồi, cây không chen vào.
    for (x, z), c in cao.items():
        if c < 0:
            k.dat((x, c, z), "san")
            k.khoet((x, c + 1, z), (x, tran, z))
            continue
        k.dat((x, 0, z), "san")
        if day and c > 0:
            k.hop((x, day, z), (x, -1, z), "tuong")
        for y in range(1, c + 1):
            k.dat((x, y, z), "san" if y == c and loai_o[x, z] != "loi" else "tuong")
        k.khoet((x, c + 1, z), (x, tran, z))

    # Viền dưới chân luỹ và thành hào: một vòng cột để từ xa đọc được hình sao.
    for (x, z), c in cao.items():
        ria = any((x + HUONG[n][0], z + HUONG[n][2]) not in cao for n in NGANG)
        if ria:
            for y in range(day if c >= 0 else c, max(c, 0) + 1):
                k.dat((x, y, z), "cot")

    # Hầm trong luỹ dày: hành lang vòng cao 3, nối với đường cổng.
    ham = []
    for (x, z), c in cao.items():
        ra, vao = mep[x, z]
        if loai_o[x, z] == "luy" and c >= 5 and ra >= 3 and 1.2 <= vao <= 4.2:
            k.khoet((x, 1, z), (x, 3, z))
            ham.append((x, z))

    # Lõi: phòng tròn bên trong gò hoặc tháp.
    rl = ts["rong_loi"]
    if rl:
        rp = max(3.6, min(rl * 0.65, 5.4))
        for (x, z), c in cao.items():
            if math.hypot(x, z) <= rp:
                if c > 1:
                    k.khoet((x, 1, z), (x, min(4, c - 1), z))
                k.dat((x, 0, z), "san")
        if ts["loi"] == "thap":  # khe cửa sổ nhìn bốn phía, xếp tầng
            for y in range(9, ts["cao_loi"] - 4, 5):
                for (x, z), c in cao.items():
                    d = math.hypot(x, z)
                    if d <= rl - 1.5:
                        k.khoet((x, y, z), (x, y + 2, z))
                    elif min(abs(x), abs(z)) == 0:
                        k.khoet((x, y, z), (x, y + 1, z))

    if ts["loi"] == "bac":  # mép mỗi cấp viền cột, đỉnh gò bốn trụ đèn quanh chiếc trống
        for (x, z), c in cao.items():
            if loai_o[x, z] == "loi" and abs(x) > 2 and c < ts["cao_loi"] + 1 and any(cao.get((x + HUONG[n][0], z + HUONG[n][2]), 0) < c - 1 for n in NGANG):
                k.dat((x, c, z), "cot")
        dinh_go = ts["cao_loi"]
        for x, z in ((-4, -3), (4, -3), (-4, 3), (4, 3)):
            k.hop((x, dinh_go + 1, z), (x, dinh_go + 3, z), "cot")
            k.den((x, dinh_go + 4, z))
        k.hop((-1, dinh_go + 1, 0), (1, dinh_go + 2, 1), "stripped_dark_oak_log[axis=z]")
    if ts["loi"] == "thap":  # đai đá sáng màu, sàn đèn nhô ra và lồng đèn hải đăng
        cao_thap = ts["cao_loi"]
        for (x, z) in cao:
            d = math.hypot(x, z)
            if rl - 1.2 < d <= rl + 0.3:
                for y in range(6, cao_thap - 2, 5):
                    if k.co((x, y, z)):
                        k.dat((x, y, z), "cot")
        k.dia((0, cao_thap + 1, 0), rl + 1.5, "cot")
        for x in range(-rl - 2, rl + 3):
            for z in range(-rl - 2, rl + 3):
                d = math.hypot(x, z)
                if rl + 0.4 < d <= rl + 1.5:
                    k.dat((x, cao_thap + 2, z), "rao")
        for x, z in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
            k.hop((x, cao_thap + 2, z), (x, cao_thap + 4, z), "song")
        k.hop((-1, cao_thap + 2, -1), (1, cao_thap + 4, 1), "sang")
        k.dia((0, cao_thap + 5, 0), 3.2, "mai")
        k.dia((0, cao_thap + 6, 0), 1.6, "mai")

    # Tháp mũi cánh: trụ đặc có chòi, phòng nhỏ ở chân mở vào trong.
    mui = []
    if ts["thap_mui"]:
        buoc = 360 / ts["canh"]
        for i in range(ts["canh"]):
            g = math.radians(ts["xoay"] + buoc * i)
            tx, tz = round(math.cos(g) * (R - 4)), round(math.sin(g) * (R - 4))
            if (tx, tz) not in cao:
                continue
            ct = ts["thap_mui"] - (0, 4, 1, 6, 2, 5, 3)[i]
            k.tru((tx, 1, tz), 3.2, ct, "tuong")
            k.dia((tx, ct + 1, tz), 3.8, "cot")
            for v in range(0, 360, 60):
                q = (tx + round(3 * math.cos(math.radians(v))), ct + 2, tz + round(3 * math.sin(math.radians(v))))
                k.dat(q, "rao")
            k.den((tx, ct + 2, tz))
            for y in range(max(5, ct // 2), ct - 1, 5):
                for dx, dz in ((3, 0), (-3, 0), (0, 3), (0, -3)):
                    k.khoet((tx + dx, y, tz + dz), (tx + dx, y + 1, tz + dz))
                    k.dat((tx + dx * 2 // 3, y, tz + dz * 2 // 3), "sang")
            for x in range(-2, 3):
                for z in range(-2, 3):
                    if x * x + z * z <= 5:
                        k.khoet((tx + x, 1, tz + z), (tx + x, 3, tz + z))
            huong = huong_gan(-tx, -tz)
            dx, _, dz = HUONG[huong]
            k.cong_vom((tx + dx * 2, 1, tz + dz * 2), huong, 3, 3, 3)
            mui.append((tx, tz, huong))

    # Cổng chính: đường thẳng từ mép nam vào tận lõi, có khung cột; đoạn ngoài viền là đường đắp.
    z_mep = max(z for _, z in cao)
    for z in range(0, z_mep + 1):
        for x in range(-2, 3):
            if abs(x) == 2:
                if cao.get((x, z), 0) > 3 and (z % 3 == 0):
                    k.hop((x, 1, z), (x, 3, z), "cot")
                continue
            k.dat((x, 0, z), "cot" if x == 0 and z % 2 == 0 else "san")
            if day and cao.get((x, z), 0) < 0:
                k.hop((x, day, z), (x, -1, z), "tuong")
            k.khoet((x, 1, z), (x, 3, z))
    k.giu((-2, day, 0), (2, 4, z_mep))

    if ts["loi"] == "go":  # giàn tời khổng lồ choãi bốn chân trên gò, bánh xe đứng ở đỉnh, dây cáp thả xuống nóc gò
        chan, dinh_gian = 11.0, 30
        for y in range(1, dinh_gian + 1):
            w = round(chan - (chan - 3) * y / dinh_gian)
            for sx in (-1, 1):
                for sz in (-1, 1):
                    for a, b in ((0, 0), (1, 0), (0, 1), (1, 1)):
                        p = (sx * (w - a), y, sz * (w - b))
                        if y >= cao.get((p[0], p[2]), 0):
                            k.dat(p, "cot")
                            k.giu_o.add(p)
            if y in (12, 21, dinh_gian):  # ba tầng giằng
                for v in range(-w, w + 1):
                    for p in ((v, y, -w), (v, y, w), (-w, y, v), (w, y, v)):
                        k.dat(p, "mai")
                        k.giu_o.add(p)
        for v in range(-3, 4):
            for x in (-3, 0, 3) if v % 3 else range(-3, 4):
                k.dat((x, dinh_gian, v), "cot")
        for i in range(72):
            g = math.radians(i * 5)
            for rr in (4.2, 5.0):
                k.dat((round(math.cos(g) * rr), dinh_gian + 6 + round(math.sin(g) * rr), 0), "nhan" if i % 9 < 2 else "waxed_cut_copper")
        for v in range(-4, 5):
            k.dat((v, dinh_gian + 6, 0), "cot")
            k.dat((0, dinh_gian + 6 + v, 0), "cot")
        for y in range(cao[0, 0] + 4, dinh_gian):
            k.dat((0, y, 0), "iron_chain[axis=y]")
        k.hop((-1, cao[0, 0] + 2, -1), (1, cao[0, 0] + 3, 1), "raw_copper_block")
        for x, z in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
            k.den((x, dinh_gian + 1, z))
    if len(ts["vong"]) > 4:  # bảy cọc gỗ khắc mặt cao ngất trên luỹ giữa, đầu cọc xoè tán nấm
        for i in range(ts["canh"]):
            g = math.radians(ts["xoay"] + 360 / ts["canh"] * i)
            x0, z0 = round(math.cos(g) * 12.6), round(math.sin(g) * 12.6)
            y0, y1 = 1, 17 + (0, 7, 3, 9, 5, 11, 2)[i]
            for x in range(x0 - 1, x0 + 2):
                for z in range(z0 - 1, z0 + 2):
                    for y in range(max(y0, cao.get((x, z), 0)), y1 + 1):
                        goc_coc = abs(x - x0) + abs(z - z0) == 2
                        if y > y1 - 9 and goc_coc and y % 4 == 1:
                            continue
                        k.dat((x, y, z), "nhan" if not goc_coc and y % 9 == 5 else "cot")
                        k.giu_o.add((x, y, z))
            for h in NGANG:  # mắt sáng nhìn ra bốn phía
                k.dat((x0 + HUONG[h][0], y1 - 3, z0 + HUONG[h][2]), "sang")
            for j, rr in enumerate((4.4, 3.8, 2.6)):
                k.dia((x0, y1 + 1 + j, z0), rr, "red_mushroom_block" if i % 2 else "brown_mushroom_block")

    # Gió quất từ phía chỗ sạt đầu tiên.
    gio = huong_gan(math.cos(math.radians(ts["sap"][0])), math.sin(math.radians(ts["sap"][0])))
    k.lam_cu(gio, 0.35, 0.6 if vung in ("rung_dam", "nghia_dia", "bien_sau") else 0.2)

    ten_bac = k.chon("bac", (0, 0, 0))

    # Bậc đất trên mặt thoải: cạnh thấp của mỗi nấc thành bậc quay lưng vào trong.
    for (x, z), c in cao.items():
        if c < 1 or loai_o[x, z] != "luy" or k.co((x, c + 1, z)) or not k.dac((x, c, z)) or (x, c, z) in k.giu_o:
            continue
        huong = huong_gan(-x, -z)
        dx, _, dz = HUONG[huong]
        if cao.get((x + dx, z + dz)) == c + 1:
            k.dat((x, c, z), f"{ten_bac}[facing={huong},half=bottom]")

    # Tường chắn trên đỉnh luỹ, sát mặt trong, cách quãng; cứ một đoạn lại một đèn.
    dinh = sorted((p for p in cao if loai_o[p] == "luy" and cao[p] >= 3 and mep[p][1] < 1.1 and k.dac((p[0], cao[p], p[1])) and not k.co((p[0], cao[p] + 1, p[1]))),
                  key=lambda p: math.atan2(p[1], p[0]))
    for i, (x, z) in enumerate(dinh):
        if abs(x) <= 2 and z > 0 or k.hat(x // 2, z // 2, 61) < 0.3:
            continue
        k.dat((x, cao[x, z] + 1, z), "rao")
        if i % 11 == 5:
            k.den((x, cao[x, z] + 2, z))

    # Đèn hầm và đèn đường cổng.
    for i, (x, z) in enumerate(sorted(ham, key=lambda p: math.atan2(p[1], p[0]))):
        if i % 13 == 3 and k.dac((x, 4, z)) and not k.co((x, 3, z)):
            k.den((x, 4, z), xich=1)
    for z in range(3, z_mep, 6):
        if k.dac((0, 4, z)) and not k.co((0, 3, z)):
            k.den((0, 4, z), xich=1)
    if rl:
        k.dat((0, 0, 0), "sang")
        for x, z in ((-3, 0), (3, 0), (0, -3)):
            if k.dac((x, 5, z)) and not k.co((x, 4, z)):
                k.den((x, 5, z), xich=1)
    for x in (-2, 2):  # hai trụ đèn đón khách ở đầu đường
        k.hop((x, day, z_mep), (x, 3, z_mep), "cot")
        k.den((x, 4, z_mep))

    toi = di_toi(k, (0, z_mep))
    san_toi = {p for p in cao if p in toi}
    dat_ruong(ts, k, cao, loai_o, [p for p in ham if p in toi], mui, ten_bac, day, san_toi)
    dat_moc(ts, k, cao, loai_o, ten_bac, day, san_toi)
    k.moc("cua", (0, 1, z_mep))
    return k


def cho_trong(k, x, y, z):
    """Ô đứng được: trống hai tầng, dưới là khối đặc."""
    return not k.co((x, y, z)) and not k.co((x, y + 1, z)) and k.dac((x, y - 1, z))


def tim(k, ds, y, goc, xa):
    """Ô đứng được ở tầng y, gần điểm cực (goc, xa) nhất, chừa đường cổng."""
    tx, tz = math.cos(math.radians(goc)) * xa, math.sin(math.radians(goc)) * xa
    for x, z in sorted(ds, key=lambda p: ((p[0] - tx) ** 2 + (p[1] - tz) ** 2, p)):
        if not (abs(x) <= 2 and z >= -1) and cho_trong(k, x, y, z):
            return x, y, z
    raise ValueError(f"không còn chỗ đứng quanh góc {goc}")


def di_toi(k, dau):
    """Các ô tầng y = 1 đi bộ tới được từ cổng."""
    thay, hang = {dau}, [dau]
    while hang:
        x, z = hang.pop()
        for q in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
            if q not in thay and cho_trong(k, q[0], 1, q[1]):
                thay.add(q)
                hang.append(q)
    return thay


def dat_ruong(ts, k, cao, loai_o, ham, mui, ten_bac, day, san_toi):
    """Rương đặt theo địa thế: cuối phòng lõi, sâu trong hầm luỹ, dưới hào, trong chân tháp."""
    hang = ts["hang"]
    da = []

    def bo(p, bac_hang):
        if all(abs(p[0] - q[0]) + abs(p[2] - q[2]) > 4 for q in da):
            k.ruong(p, max(1, bac_hang), huong_gan(-p[0], -p[2]))
            da.append(p)

    san = [p for p in san_toi if loai_o[p] in ("san", "loi")]
    if ts["rong_loi"]:
        bo(tim(k, san, 1, 270, 3.5), hang)
    else:
        bo(tim(k, san, 1, 270, 7), hang)
    if ham:
        bo(tim(k, ham, 1, 200, ts["ban_kinh"] * 0.6), hang - 1)
    if day:
        hao = [p for p in cao if loai_o[p] == "hao"]
        bo(tim(k, hao, day + 1, 325, ts["ban_kinh"]), hang - 1)
        for goc in (20, 160):  # bậc leo khỏi hào: lối tắt từ đáy hào lên sân
            tx, tz = math.cos(math.radians(goc)) * 40, math.sin(math.radians(goc)) * 40
            trong = [p for p in hao if any(loai_o.get((p[0] + HUONG[n][0], p[1] + HUONG[n][2])) in ("luy", "san") for n in NGANG)]
            x, z = min(trong, key=lambda p: ((p[0] - tx) ** 2 + (p[1] - tz) ** 2, p))
            huong = next(n for n in NGANG if loai_o.get((x + HUONG[n][0], z + HUONG[n][2])) in ("luy", "san"))
            for i in range(-day):
                q = (x - HUONG[huong][0] * (-day - 1 - i), day + 1 + i, z - HUONG[huong][2] * (-day - 1 - i))
                k.hop((q[0], day, q[2]), (q[0], q[1] - 1, q[2]), "tuong")
                k.dat(q, f"{ten_bac}[facing={huong},half=bottom]")
                k.khoet((q[0], q[1] + 1, q[2]), (q[0], q[1] + 3, q[2]))
    if mui:
        tx, tz, huong = min(mui, key=lambda t: t[1])
        dx, _, dz = HUONG[huong]
        bo((tx - dx, 1, tz - dz), hang - 1)
    if len(da) < 2:
        bo(tim(k, san, 1, 335, ts["ban_kinh"] * 0.55), hang - 1)


def dat_moc(ts, k, cao, loai_o, ten_bac, day, san_toi):
    n = ts["so_be"]
    # chỉ đặt bệ ở chỗ đi bộ từ cổng tới được: khe hở lọt giữa luỹ và lõi cũng là "san" nhưng nhảy xuống là kẹt; sân quá hẹp thì vào phòng lõi
    san = [p for p in cao if loai_o[p] == "san" and p in san_toi]
    if len(san) < 40:
        san = [p for p in cao if loai_o[p] in ("san", "loi") and p in san_toi]
    if n == 1:  # vòng giữ chỗ: sân trước tháp, trên đường cổng
        x, z = 0, ts["rong_loi"] + 4
        k.dia((x, 0, z), 3.4, "nhan")
        k.dat((x, 0, z), "sang")
        for v in (0, 60, 120, 180, 240, 300):
            q = (x + round(4 * math.cos(math.radians(v))), 1, z + round(4 * math.sin(math.radians(v))))
            if abs(q[0]) > 2 and cho_trong(k, *q):
                k.dat(q, "rao")
        k.moc("be", (x, 1, z))
        return
    xa = max(math.hypot(*p) for p in san)
    goc_be = (45, 135, 225, 315) if n == 4 else (270, 150, 30)
    for i, g in enumerate(goc_be[:n]):
        if len(ts["vong"]) > 4:     # di tích nhiều vành: mỗi ngọn đèn một tầng sân, đi vào sâu dần
            muc = (0.75, 0.45, 0.45, 0.0)[i]
            gan = [p for p in san if abs(math.hypot(*p) - muc * ts["ban_kinh"]) < 3.5] or san
            x, _, z = tim(k, gan, 1, g, muc * ts["ban_kinh"])
        else:
            x, _, z = tim(k, san, 1, g, min(xa * 0.62, 12))
        k.dat((x, 0, z), "sang")
        for m in NGANG:
            q = cong((x, 0, z), HUONG[m])
            if k.co(q):
                k.dat(q, "nhan")
        k.moc("be", (x, 1, z))
        for dx in (-2, 2):          # hai mảng tường đổ cạnh bệ làm chỗ núp
            for dz in (-1, 0):
                q = (x + dx, 1, z + dz)
                if abs(q[0]) > 2 and cho_trong(k, *q):
                    k.hop(q, (q[0], 2 + dz, q[2]), "tuong")
