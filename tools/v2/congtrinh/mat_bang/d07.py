"""d07 Đài Thiên Văn: gò đắp đỡ một nhà vòm, giữa nhà là trục đứng đỡ ống kính, thang bám trục đi từ hầm lên buồng ngắm.

Bảy biến thể khác nhau ở SƠ ĐỒ: hình gò, chỗ đặt vòm, kiểu vòm vỡ, nhà phụ. Cửa chính luôn ở nam: một lối bậc leo thẳng lên gò.
Lối tắt: đường hầm ngang chân gò vào đáy trục rồi leo thang; riêng gò lòng chảo thì lối tắt là kẽ nứt phía đông của vành."""
import math

from nen import HUONG, NGANG, NGUOC, Khuon, huong_gan

#   doi        hình gò: dai, non, hai_dinh, long_chao, bac_vuong, bon_thap, vach
#   cao_doi    độ cao mặt nền nhà vòm; bk_doi: nửa bề rộng gò
#   bk_vom     bán kính nhà vòm; cao_tuong: tường trụ trước khi uốn vòm; tang: cao độ buồng ngắm so với nền (0 là không có)
#   vom        nguyen_khe (khe ngắm), vo_dong (vỡ một mảng theo goc_vo), suon (chỉ còn sườn), thung_dinh (mất chỏm)
#   phu        nhà phụ: nha_dai, khong, vom_nho, cot_kim, bon_thap, nha_nho
#   ham        cao độ sàn hầm (99 là không có hầm); tat: hướng đường hầm lối tắt
#   so_be      số bệ (di_tich 4 hoặc 5, o_quai 3, hiem 1); so_bia: số chỗ đọc chữ; hang: hạng rương tốt nhất
BIEN_THE = [
    {"doi": "dai", "cao_doi": 5, "bk_doi": 11, "bk_vom": 8, "cao_tuong": 7, "tang": 6, "vom": "vo_dong", "goc_vo": 200, "phu": "nha_dai", "ham": 0, "tat": "west", "so_be": 4, "so_bia": 0, "hang": 2},
    {"doi": "non", "cao_doi": 12, "bk_doi": 20, "bk_vom": 6, "cao_tuong": 15, "tang": 12, "vom": "nguyen_khe", "goc_vo": 270, "phu": "khong", "ham": 0, "tat": "east", "so_be": 4, "so_bia": 0, "hang": 3},
    {"doi": "hai_dinh", "cao_doi": 8, "bk_doi": 10, "bk_vom": 7, "cao_tuong": 6, "tang": 5, "vom": "nguyen_khe", "goc_vo": 270, "phu": "vom_nho", "ham": 0, "tat": "west", "so_be": 5, "so_bia": 0, "hang": 3},
    {"doi": "long_chao", "cao_doi": 0, "bk_doi": 22, "bk_vom": 7, "cao_tuong": 8, "tang": 0, "vom": "thung_dinh", "goc_vo": 270, "phu": "khong", "ham": -7, "tat": "east", "so_be": 0, "so_bia": 2, "hang": 2},
    {"doi": "bac_vuong", "cao_doi": 6, "bk_doi": 20, "bk_vom": 7, "cao_tuong": 3, "tang": 0, "vom": "suon", "goc_vo": 0, "phu": "cot_kim", "ham": 0, "tat": "west", "so_be": 0, "so_bia": 2, "hang": 2},
    {"doi": "bon_thap", "cao_doi": 5, "bk_doi": 17, "bk_vom": 9, "cao_tuong": 4, "tang": 0, "vom": "suon", "goc_vo": 0, "phu": "bon_thap", "ham": 0, "tat": "east", "so_be": 1, "so_bia": 0, "hang": 4},
    {"doi": "vach", "cao_doi": 15, "bk_doi": 21, "bk_vom": 7, "cao_tuong": 6, "tang": 5, "vom": "vo_dong", "goc_vo": 330, "phu": "nha_nho", "ham": 0, "tat": "west", "so_be": 3, "so_bia": 0, "hang": 3},
]


def lech(a, b):
    """Góc lệch nhỏ nhất giữa hai hướng, độ."""
    return abs((a - b + 180) % 360 - 180)


def tam_vom(ts):
    return {"dai": (-9, 0), "hai_dinh": (-12, 0), "vach": (-3, -9)}.get(ts["doi"], (0, 0))


def cao_gon(d, ria, dinh, cao):
    """Sườn gò: bằng `cao` trong bán kính dinh, thoải dần về 0 ở bán kính ria."""
    if d > ria:
        return None
    if d <= dinh:
        return cao
    return max(0, min(cao, round((ria - d) * cao / max(1, ria - dinh))))


def mat_go(ts, x, z, hat):
    """Mặt trên của khối đắp tại (x, z); None là ngoài chân công trình (giữ nguyên đất của thế giới). Thuần."""
    doi, H, R = ts["doi"], ts["cao_doi"], ts["bk_doi"]
    if doi == "dai":
        return cao_gon(math.hypot(x - max(-9, min(12, x)), z), R, 8, H)
    if doi == "non":
        return cao_gon(math.hypot(x, z), R, 8, H)
    if doi == "hai_dinh":
        ds = [cao_gon(math.hypot(x - cx, z), R, R - 3, H) for cx in (-12, 13)]
        ds = [v for v in ds if v is not None]
        return max(ds) if ds else None
    if doi == "long_chao":
        d = math.hypot(x, z)
        if d > R:
            return None
        g = math.degrees(math.atan2(z, x)) % 360
        dinh = 7 + 6 * max(0.0, 1 - lech(g, 270) / 150) + (hat(int(g // 20), 3) - 0.5) * 3  # vành bắc cao nhất, sứt mẻ
        return max(0, round(dinh * max(0.0, 1 - abs(d - 17) / (5.0 if d > 17 else 6.0))))
    if doi == "bac_vuong":
        m = max(abs(x), abs(z))
        if m > R:
            return None
        return min(H, 3 * ((R - m) // 3 + 1))
    if doi == "bon_thap":
        m = max(abs(x), abs(z))
        return None if m > R else H if m <= R - 3 else max(0, (R - m) + 1)
    # vach: dốc dài từ nam lên bắc, lưng bắc cắt đứng
    if (x / R) ** 2 + (z / R) ** 2 > 1:
        return None
    if z < -18:
        return max(0, H - (-18 - z) * 7)
    h = H if z <= -3 else H - (z + 3) * H / 21
    if abs(x + 3) > 11:
        h -= (abs(x + 3) - 11) * 1.6
    return max(0, round(h))


def dap_go(k, ts):
    """Đổ gò và ghi không khí phía trên để sườn đất, cây không chen vào."""
    R = 24
    cao = {}
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            h = mat_go(ts, x, z, k.hat)
            if h is None:
                continue
            cao[x, z] = h
            k.dat((x, 0, z), "san")
            for y in range(1, h + 1):
                k.dat((x, y, z), "san" if y == h else "cot" if y % 6 == 3 and k.hat(x // 4, z // 4, y) < 0.35 else "tuong")
            k.khoet((x, h + 1, z), (x, h + 4, z))
    return cao


def loi_len(k, x0, z0, B, rong=1):
    """Lối bậc từ mép nam (z0) đi lên phía bắc cho tới cao độ B. Trả (danh sách bậc, z cuối)."""
    bac = []
    z, c = z0, 0
    while True:
        moi = min(B, c + 1) if z < z0 else 0
        for v in range(-rong, rong + 1):
            x = x0 + v
            k.dat((x, 0, z), "san")
            for y in range(1, moi + 1):
                k.dat((x, y, z), "tuong")
            k.khoet((x, moi + 1, z), (x, moi + 4, z))
            if moi > c:
                bac.append((x, moi, z))
        c = moi
        if c >= B:
            return bac, z
        z -= 1


def nha_vom(k, ts, cx, cz, B, rt, cao_t, vom, goc_vo, nhon=1.0, cua=("south",)):
    """Nhà vòm: sàn, tường trụ có gờ và cửa sổ, vòm úp lên trên; rồi làm vỡ vòm theo kiểu."""
    k.dia((cx, B, cz), rt + 0.2, "san")
    for x in range(-rt, rt + 1):
        for z in range(-rt, rt + 1):
            if abs(math.hypot(x, z) - rt * 0.55) < 0.55:
                k.dat((cx + x, B, cz + z), "nhan")
    k.tru((cx, B + 1, cz), rt + 0.3, cao_t, "tuong", day=1.3)
    k.vom((cx, B + cao_t + 1, cz), rt + 0.3, "mai", day=1.4, cao=nhon)
    n = math.ceil(rt) + 1
    dinh = B + cao_t + 1 + math.ceil(rt * nhon)
    for x in range(-n, n + 1):
        for z in range(-n, n + 1):
            d = math.hypot(x, z)
            g = math.degrees(math.atan2(z, x)) % 360
            vien = rt - 1.0 < d <= rt + 0.3
            if vien and min(lech(g, t) for t in (45, 135, 225, 315)) < 7:  # trụ ốp
                for y in range(B + 1, B + cao_t + 1):
                    k.dat((cx + x, y, cz + z), "cot")
            elif vien and cao_t >= 4 and min(lech(g, t) for t in (0, 90, 180, 270)) < 9:
                for tang in range(B + 2, B + cao_t - 1, 5):
                    k.khoet((cx + x, tang, cz + z), (cx + x, tang + 1, cz + z))
            if rt - 0.7 < d <= rt + 1.2:  # gờ chân vòm: đường ngang cho mắt nhận ra mái
                k.dat((cx + x, B + cao_t + 1, cz + z), "nhan" if int(g // 15) % 2 else "cot")
    # phá vòm
    ux, uz = math.cos(math.radians(goc_vo)), math.sin(math.radians(goc_vo))
    for p in list(k.o):
        x, y, z = p[0] - cx, p[1], p[2] - cz
        if y <= B + cao_t - 2 or y > dinh + 1 or math.hypot(x, z) > rt + 1.4 or not k.co(p):
            continue
        d = math.hypot(x, z)
        g = math.degrees(math.atan2(z, x)) % 360
        if vom == "nguyen_khe":
            doc, ngang = x * ux + z * uz, abs(x * uz - z * ux)
            if y > B + cao_t + 1 and doc > -1.5 and ngang <= 1.2:
                k.khi(p)
        elif vom == "vo_dong":
            rong = 55 + (y - B - cao_t) * 6 + (k.hat(x // 2, y // 2, z // 2, 81) - 0.5) * 40
            if d > 1 and lech(g, goc_vo) < rong:
                k.khi(p)
        elif vom == "thung_dinh":
            if y > B + cao_t + 3 + k.hat(x // 2, z // 2, 82) * 3:
                k.khi(p)
        elif vom == "suon":
            giua = B + cao_t + 1 + round(rt * nhon * 0.6)
            suon = abs(x) <= 0.6 or abs(z) <= 0.6 or abs(abs(x) - abs(z)) <= 0.8
            if y > B + cao_t + 1 and not suon and y != giua and d > 1.6:
                k.khi(p)
    for h in cua:
        dx, _, dz = HUONG[h]
        k.cong_vom((cx + dx * rt, B + 1, cz + dz * rt), NGUOC[h], 3, 4, 3)
    return dinh


def truc(k, cx, cz, day, dinh_thang, B):
    """Trục đứng: cột đặc giữa nhà, thang bám mặt nam từ `day` tới `dinh_thang`."""
    k.cot(cx, cz, day, dinh_thang + 1, "cot")
    for y in range(day, dinh_thang + 1):
        k.khoet((cx, y, cz + 1), (cx, y, cz + 1))
    k.thang_leo((cx, day, cz + 1), dinh_thang - day + 1, "south")


def ong_kinh(k, cx, cz, y0, huong, dai):
    """Ống kính đồng chếch lên khỏi đầu trục, mỗi nấc nối mặt với nấc trước."""
    dx, _, dz = HUONG[huong]
    k.dat((cx, y0, cz), "waxed_chiseled_copper")
    x, y, z = cx, y0, cz
    for i in range(dai):
        y += 1
        k.dat((x, y, z), "waxed_cut_copper")
        x, z = x + dx, z + dz
        k.dat((x, y, z), "waxed_cut_copper")
    k.dat((x + dx, y, z + dz), "tinted_glass")


def ham_ngam(k, cx, cz, san_y, B):
    """Hầm tròn dưới đáy trục."""
    for y in range(san_y, san_y + 5):
        for x in range(-5, 6):
            for z in range(-5, 6):
                if x * x + z * z <= 30 and y < B:
                    k.dat((cx + x, y, cz + z), "san" if y == san_y else "tuong")
    for y in range(san_y + 1, san_y + 4):
        k.dia((cx, y, cz), 3.6, "air")


def duong_ham(k, ts, cx, cz, huong):
    """Lối tắt: đi ngang từ đáy trục ra khỏi chân gò, có khung đá ở miệng."""
    dx, _, dz = HUONG[huong]
    for t in range(3, 40):
        x, z = cx + dx * t, cz + dz * t
        h = mat_go(ts, x, z, k.hat)
        if h is None:
            break
        k.dat((x, 0, z), "san")
        k.khoet((x, 1, z), (x, 3, z))
        for v in (-1, 1):
            for y in range(1, min(h, 3) + 1):
                k.dat((x + dz * v, y, z + dx * v), "cot" if t % 4 == 3 else "tuong")
        if h >= 4:
            k.dat((x, 4, z), "tuong")
        if t % 5 == 0 and h >= 4:
            k.den((x, 4, z), xich=1)


def nha_phu_dai(k, x0, x1, B):
    """Nhà sổ sách nằm dài phía đông, mái hai dốc thủng vài chỗ."""
    k.hop((x0, B, -5), (x1, B, 5), "san")
    for y in range(B + 1, B + 5):
        for x in range(x0, x1 + 1):
            for z in (-4, 4):
                k.dat((x, y, z), "cot" if (x - x0) % 4 == 0 else "tuong")
                if (x - x0) % 4 == 2 and y in (B + 2, B + 3):
                    k.khi((x, y, z))
        for z in range(-4, 5):
            k.dat((x1, y, z), "tuong")
        k.khoet((x0, y, -3), (x1 - 1, y, 3))
    k.mai_doc((x0, 0, -5), (x1, 0, 5), B + 5, "x")
    k.khoet((x1, B + 1, -1), (x1, B + 3, 1))
    for x in range(x0 + 3, x1 - 2):
        for z in range(-3, 0):
            for y in range(B + 6, B + 12):
                if k.co((x, y, z)) and k.hat(x // 3, z, 83) < 0.45:
                    k.khi((x, y, z))


def nha_phu_nho(k, cx, cz, B):
    """Chái nhà của người trông kính, có mái dốc riêng."""
    for x in range(cx - 4, cx + 5):
        for z in range(cz - 4, cz + 5):
            for y in range(0, B + 1):
                k.dat((x, y, z), "san" if y in (0, B) else "tuong")
    k.phong((cx - 4, B, cz - 3), (cx + 4, B + 5, cz + 3))
    k.mai_doc((cx - 4, 0, cz - 4), (cx + 4, 0, cz + 4), B + 5, "x")
    k.khoet((cx - 4, B + 1, cz - 1), (cx - 4, B + 3, cz + 1))
    for x in (cx - 1, cx + 2):
        k.khoet((x, B + 2, cz + 3), (x, B + 3, cz + 3))


def dong_ho_nang(k, B, R):
    """Đồng hồ nắng khổng lồ sau lưng nhà vòm: vây đá chếch lên bắc làm kim, hai cánh cung đông tây hứng bóng."""
    for z in range(-9, -R - 3, -1):
        dinh = B + 5 + round((-9 - z) * 2.0)
        day = 2 if z > -17 else 1
        for x in range(-day, day + 1):
            for y in range(0 if z < -R else 1, dinh + 1 - (2 if abs(x) == 2 else 0)):
                k.dat((x, y, z), "cot" if y >= dinh - 1 or (z + y) % 7 == 0 else "tuong")
            k.khoet((x, dinh + 1, z), (x, dinh + 2, z))
    z = -R - 2
    k.cot(0, z, B + 5 + round((-9 - z) * 2.0), B + 13 + round((-9 - z) * 2.0), "cot")
    k.dat((0, B + 14 + round((-9 - z) * 2.0), z), "waxed_chiseled_copper")
    ban_kinh, tam_y = 18.5, B + 18
    for i in range(361):  # cung đi từ chân kim ra hai bên rồi dựng đứng lên
        g = math.radians(i / 2)
        for rr in (ban_kinh, ban_kinh + 0.8, ban_kinh + 1.6):
            x, y = round(math.cos(g) * rr), round(tam_y - math.sin(g) * rr)
            if y < 1 or abs(x) < 2:
                continue
            for z in range(-17, -10):
                vai = "mai" if z in (-17, -11) else "nhan" if rr == ban_kinh and i % 24 < 3 else "tuong"
                k.dat((x, y, z), vai)
    for s in (-1, 1):  # chân chống dưới hai cánh cung và ngọn đèn ở hai đầu
        for x in (12, 17):
            for z in (-16, -12):
                y = 1
                while y < 24 and (not k.co((s * x, y, z)) or y <= B):
                    k.dat((s * x, y, z), "cot")
                    y += 1
        for z in (-17, -11):
            y = max(y for y in range(40) if k.co((s * 19, y, z)))
            k.cot(s * 19, z, y + 1, y + 2, "cot")
            k.dat((s * 19, y + 3, z), "sang")


def thap_goc(k, x0, z0, H, cao, i):
    """Tháp canh ở góc nền: thân rỗng khe sáng, chóp nón hoặc đỉnh sứt."""
    k.tru((x0, 1, z0), 3.3, H + cao, "tuong", day=1.2)
    top = H + cao
    for y in range(H + 4, top - 1, 5):  # khe đèn bốn phía
        for h in NGANG:
            k.dat((x0 + 3 * HUONG[h][0], y, z0 + 3 * HUONG[h][2]), "sang")
    k.dia((x0, top + 1, z0), 4.0, "cot")
    if i % 3:
        k.mai_non((x0, top + 2, z0), 3.3, 7 if i == 1 else 4)
    else:
        for h in NGANG:
            k.dat((x0 + 3 * HUONG[h][0], top + 2, z0 + 3 * HUONG[h][2]), "rao")


def dung(ts, vung, r):
    k = Khuon(vung, r)
    doi, rt, cao_t, tang = ts["doi"], ts["bk_vom"], ts["cao_tuong"], ts["tang"]
    B, san_ham = ts["cao_doi"], ts["ham"]
    cx, cz = tam_vom(ts)
    cao = dap_go(k, ts)

    # nhà phụ
    if ts["phu"] == "nha_dai":
        nha_phu_dai(k, cx + rt - 1, 21, B)
    elif ts["phu"] == "nha_nho":
        nha_phu_nho(k, 11, 5, B - 8)
    elif ts["phu"] == "cot_kim":
        dong_ho_nang(k, B, ts["bk_doi"])

    cua = ["south"] + (["east"] if ts["phu"] in ("nha_dai", "vom_nho") else [])
    nhon = 1.35 if doi == "non" else 1.0
    nha_vom(k, ts, cx, cz, B, rt, cao_t, ts["vom"], ts["goc_vo"], nhon, cua)

    if ts["phu"] == "vom_nho":
        nha_vom(k, ts, 13, 0, B, 5, 3, "thung_dinh", 270, 1.0, ("west", "south"))
        x0, x1 = cx + rt, 13 - 5
        for x in range(x0, x1 + 1):
            for z in range(-2, 3):
                k.dat((x, B, z), "san")
                k.khoet((x, B + 1, z), (x, B + 3, z))
            for z in (-2, 2):
                k.dat((x, B + 1, z), "rao")
            if x in (x0 + 1, (x0 + x1) // 2, x1 - 1):  # trụ cầu
                for z in (-2, 2):
                    k.cot(x, z, 0, B - 1, "cot")
    if ts["phu"] == "bon_thap":
        for i, (sx, sz) in enumerate(((-1, -1), (1, -1), (1, 1), (-1, 1))):
            thap_goc(k, sx * 14, sz * 14, B, (19, 16, 12, 9)[i], i)

    gio = huong_gan(math.cos(math.radians(ts["goc_vo"])), math.sin(math.radians(ts["goc_vo"])))
    zc = max(z for (x, z) in cao if abs(x - cx) <= 1)
    bac, z_tren = [], cz + rt
    if B > 0:
        bac, z_tren = loi_len(k, cx, zc, B)
        for z in range(cz + rt - 1, z_tren):  # thềm nối đầu lối bậc với cửa
            for x in range(cx - 1, cx + 2):
                k.dat((x, B, z), "san")
                k.khoet((x, B + 1, z), (x, B + 3, z))
    else:
        for z in range(cz + rt, zc + 1):  # đường vào xuyên khe vành
            for x in range(cx - 1, cx + 2):
                k.dat((x, 0, z), "san")
                k.khoet((x, 1, z), (x, 4, z))
    for x, y, z in bac:
        k.giu((x, 0, z), (x, y + 1, z))
    k.lam_cu(gio, 0.45 if vung in ("phe_tich", "sa_mac", "nghia_dia") else 0.25, 0.5 if vung in ("phe_tich", "bai_trieu") else 0.2)
    ten_bac = k.chon("bac", (0, 0, 0))
    for p in bac:
        k.dat(p, f"{ten_bac}[facing=north,half=bottom]")
    for i, (x, y, z) in enumerate(bac):  # trụ đèn hai bên lối lên, cứ bốn bậc một cặp
        if x != cx and y % 4 == 2:
            q = (x + (1 if x > cx else -1), y, z)
            k.cot(q[0], q[2], 0, y + 1, "tuong")
            k.den((q[0], y + 2, q[2]))

    # trục, hầm, lối tắt
    day = san_ham + 1
    cao_thang = B + tang + 1 if tang else B + 1
    ham_ngam(k, cx, cz, san_ham, B if B > 0 else 1)
    if B <= 0:
        k.dia((cx, B, cz), rt - 0.8, "san")
    if tang:
        k.dia((cx, B + tang, cz), rt - 0.7, "san")
        k.khoet((cx - 1, B + tang + 1, cz - 1), (cx + 1, B + tang + 3, cz + 1))
        for x in range(-rt + 1, rt):
            for z in range(-rt + 1, rt):
                if x * x + z * z <= (rt - 1.3) ** 2:
                    k.khoet((cx + x, B + tang + 1, cz + z), (cx + x, B + tang + 3, cz + z))
    truc(k, cx, cz, day, cao_thang, B)
    if tang:
        ong_kinh(k, cx, cz, B + tang + 3, huong_gan(math.cos(math.radians(ts["goc_vo"])), math.sin(math.radians(ts["goc_vo"]))), rt + 2 if doi != "vach" else rt + 5)
    else:
        ong_kinh(k, cx, cz, B + 3, "north", 3 if ts["vom"] != "thung_dinh" else 9)
    if san_ham == 0:
        duong_ham(k, ts, cx, cz, ts["tat"])
    else:  # lòng chảo: lối tắt là kẽ nứt hẹp qua vành đông
        for x in range(rt - 1, ts["bk_doi"] + 1):
            k.dat((x, 0, 0), "san")
            k.khoet((x, 1, 0), (x, 3, 0))
        k.cong_vom((rt, 1, 0), "west", 1, 3, 3)

    # đèn: hầm, sảnh, buồng ngắm
    k.den((cx - 3, san_ham + 1, cz))
    k.den((cx + 2, san_ham + 1, cz - 2))
    san_sanh = B
    if tang:
        for x, z in ((-rt + 3, 0), (rt - 3, 0), (0, -rt + 3)):
            k.den((cx + x, B + tang, cz + z), xich=1)
        k.den((cx + rt - 2, B + tang + 1, cz))
    else:
        for x, z in ((-rt + 2, 1), (rt - 2, -2)):
            k.den((cx + x, B + 1, cz + z))

    # rương
    hang = ts["hang"]
    k.ruong((cx, san_ham + 1, cz - 3), max(1, hang - 1), "south")
    if tang:
        k.ruong((cx, B + tang + 1, cz - rt + 2), hang, "south")
    else:
        k.ruong((cx - 2, san_sanh + 1, cz - rt + 3), hang, "south")
    if ts["phu"] == "nha_dai":
        k.ruong((19, B + 1, -2), 1, "west")
        for x in range(cx + rt + 3, 17, 4):
            for z in (-3, 3):
                k.dat((x, B + 1, z), "bookshelf")
                k.dat((x, B + 2, z), "bookshelf")
            k.den((x, B + 1, -2))
    elif ts["phu"] == "vom_nho":
        k.ruong((13, B + 1, -3), 1, "south")
        k.den((15, B + 1, 1))
    elif ts["phu"] == "nha_nho":
        k.ruong((13, B - 7, 4), 1, "west")
        k.dat((10, B - 7, 3), "crafting_table")
        k.den((13, B - 7, 6))
        # đường mòn từ chái nhà ra lối bậc
        y = B - 8
        for x in range(cx + 2, 8):
            for z in (4, 5, 6):
                k.dat((x, y, z), "san")
                for u in range(0, y):
                    k.dat((x, u, z), "tuong")
                k.khoet((x, y + 1, z), (x, y + 3, z))

    # đồ vật kể chuyện, và ánh sáng nhìn từ xa
    if ts["phu"] == "nha_dai":
        k.dat((cx + rt + 1, B + 1, 2), "lectern[facing=west]")
    elif ts["phu"] == "bon_thap":
        for sx in (-10, 10):
            for sz in (-10, 10):
                k.dat((sx, B + 1, sz), "bell[attachment=floor,facing=north]")
    elif ts["phu"] == "nha_nho":
        k.dat((10, B - 7, 7), "furnace[facing=north]")
    if doi == "long_chao":
        for g, cao_vuot in ((38, 25), (140, 28), (180, 22), (222, 32), (270, 36), (318, 30)):  # sáu vuốt đá mọc từ vành, cong vào giữa trời
            c, sn = math.cos(math.radians(g)), math.sin(math.radians(g))
            truoc = None
            for i in range(121):
                t = i / 120
                rr, y = 19.5 - 10.5 * t ** 2.2, round(1 + (cao_vuot - 1) * math.sin(t * math.pi / 2))
                x, z = round(c * rr), round(sn * rr)
                day = 3.1 * (1 - t) ** 0.8 + 0.5
                if (x, y, z) == truoc:
                    continue
                truoc = (x, y, z)
                n = math.ceil(day)
                for a in range(-n, n + 1):
                    for b in range(-n, n + 1):
                        for e in range(-n, n + 1):
                            if a * a + b * b + e * e <= day * day and y + e >= 1 and math.hypot(x + a, z + b) > 7.5:
                                k.dat((x + a, y + e, z + b), "amethyst_block" if t > 0.8 else "cot" if t > 0.55 else "tuong")
        k.dat((cx - 2, san_ham + 1, cz + 2), "cauldron")
        for g in (150, 205, 250, 290, 335, 30):  # đốm sáng trên đỉnh vành: từ xa đếm được miệng chảo
            x = round(math.cos(math.radians(g)) * 17)
            z = round(math.sin(math.radians(g)) * 17)
            y = max(y for y in range(0, 40) if k.co((x, y, z)))
            k.dat((x, y + 1, z), "sang")
        for x in (-2, 2):  # hai trụ đèn ở miệng khe vào
            k.cot(x, zc, 0, 6, "nhan")
            k.den((x, 7, zc))

    # điểm việc
    n = ts["so_be"]
    if n == 1:
        k.dat((cx, B, cz + 4), "sang")
        k.moc("be", (cx, B + 1, cz + 4))
    else:
        goc = (45, 135, 225, 315) if n == 4 else (150, 210, 270, 330, 30) if n == 5 else (135, 270, 45)
        for g in goc[:n]:
            x = cx + round(math.cos(math.radians(g)) * (rt - 2.6))
            z = cz + round(math.sin(math.radians(g)) * (rt - 2.6))
            k.dat((x, B, z), "nhan")
            k.moc("be", (x, B + 1, z))
    if ts["so_bia"]:
        k.moc("bia", (cx + rt - 3, B + 1, cz + 2))
        k.moc("bia", (cx + 2, san_ham + 1, cz + 1))
    k.moc("cua", (cx, 1, zc))
    return k
