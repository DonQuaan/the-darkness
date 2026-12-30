"""b04 Kho Chìm Sắt: khối kho nửa vùi dưới đất, phòng giữa toả ra các cánh, vào bằng đường dốc phía nam.

Khác nhau giữa bảy biến thể nằm ở SƠ ĐỒ: số cánh (2 tới 6) và hướng cánh, hình phòng giữa, dáng mái, độ vùi.
Cách dựng: (A) mỗi ô mặt bằng có một độ cao mái, (B) viền ngoài thành tường, ruột thành phòng, (C) cửa giữa phòng giữa và cánh,
(D) làm cũ, (E) đai sắt, đèn, thùng, rương, mốc."""
import math

from nen import HUONG, NGANG, Khuon, huong_gan

# Góc tính bằng độ: 0 là đông (+x), 90 là nam (+z), 270 là bắc. Cửa vào luôn ở nam.
#   do_vui  sàn kho nằm sâu dưới mặt đất chừng ấy khối
#   loi     hình phòng giữa: vuong, tron, bat_giac, thoi, vanh (vành vuông ôm sân hở, bán cạnh sân là "san")
#   dinh    dáng mái phòng giữa: bang, nghieng, lom, gay, chop, vom
#   canh    mỗi cánh: [hướng, dài, nửa rộng, cao mái, bán kính tháp đầu cánh (0 là không), cao tháp, lệch ngang]
#   so_be   số mốc "be"; hang: hạng rương tốt nhất, trùng "hang_ruong" trong JSON
BIEN_THE = [
    {"loi": "bat_giac", "nua": 8, "cao": 7, "dinh": "bang", "do_vui": 3, "so_canh": 2, "san": 0, "so_be": 1, "hang": 4,
     "canh": [[0, 19, 3, 4, 4, 15, 0], [180, 19, 3, 4, 4, 15, 0]]},
    {"loi": "thoi", "nua": 9, "cao": 8, "dinh": "nghieng", "do_vui": 7, "so_canh": 3, "san": 0, "so_be": 1, "hang": 4,
     "canh": [[270, 21, 3, 2, 0, 0, 0], [30, 20, 3, 2, 0, 0, 0], [150, 20, 3, 2, 0, 0, 0]]},
    {"loi": "vanh", "nua": 17, "cao": 5, "dinh": "bang", "do_vui": 2, "so_canh": 4, "san": 10, "so_be": 4, "hang": 3,
     "canh": [[45, 21, 3, 5, 5, 12, 0], [135, 21, 3, 5, 5, 12, 0], [225, 21, 3, 5, 5, 16, 0], [315, 21, 3, 5, 5, 16, 0]]},
    {"loi": "tron", "nua": 11, "cao": 6, "dinh": "lom", "do_vui": 4, "so_canh": 6, "san": 0, "so_be": 4, "hang": 3,
     "canh": [[0, 22, 2, 3, 0, 0, 0], [60, 22, 2, 9, 0, 0, 0], [120, 22, 2, 3, 0, 0, 0], [180, 22, 2, 9, 0, 0, 0],
              [240, 22, 2, 3, 0, 0, 0], [300, 22, 2, 9, 0, 0, 0]]},
    {"loi": "vuong", "nua": 9, "cao": 15, "dinh": "gay", "do_vui": 5, "so_canh": 2, "san": 0, "so_be": 3, "hang": 2,
     "canh": [[180, 27, 4, 5, 0, 0, -3], [270, 26, 4, 7, 4, 11, -3]]},
    {"loi": "bat_giac", "nua": 8, "cao": 25, "dinh": "chop", "do_vui": 2, "so_canh": 5, "san": 0, "so_be": 3, "hang": 2,
     "canh": [[270, 18, 2, 4, 3, 9, 0], [342, 18, 2, 4, 3, 9, 0], [54, 18, 2, 4, 3, 9, 0], [126, 18, 2, 4, 3, 9, 0], [198, 18, 2, 4, 3, 9, 0]]},
    {"loi": "vuong", "nua": 11, "cao": 1, "dinh": "vom", "do_vui": 8, "so_canh": 2, "san": 0, "so_be": 0, "hang": 1,
     "canh": [[270, 25, 3, 1, 0, 0, -8], [270, 25, 3, 1, 0, 0, 8]]},
]
NUA_NGACH = 2  # nửa rộng đường dốc vào
KE4 = ((1, 0), (-1, 0), (0, 1), (0, -1))
KE8 = KE4 + ((1, 1), (1, -1), (-1, 1), (-1, -1))


def truc(goc):
    c, s = math.cos(math.radians(goc)), math.sin(math.radians(goc))
    return (round(c, 6), round(s, 6))


def toa_do(x, z, goc):
    """(u dọc trục cánh, v ngang trục cánh) của ô (x, z)."""
    c, s = truc(goc)
    return x * c + z * s, z * c - x * s


def diem(goc, u, v=0):
    c, s = truc(goc)
    return round(c * u - s * v), round(s * u + c * v)


def xa(ts, x, z):
    """Khoảng cách tới tâm theo hình phòng giữa."""
    loi = ts["loi"]
    if loi == "tron":
        return math.hypot(x, z)
    if loi == "bat_giac":
        return max(abs(x), abs(z), (abs(x) + abs(z)) * 0.7071)
    if loi == "thoi":
        return (abs(x) + abs(z)) / 1.35
    return max(abs(x), abs(z))


def mai_loi(ts, x, z):
    """Cao mái phòng giữa tại ô (x, z), tính theo mặt đất."""
    cao, dinh, nua = ts["cao"], ts["dinh"], ts["nua"]
    d = xa(ts, x, z)
    san_thap = 5 - ts["do_vui"]  # trần thấp nhất vẫn cao hơn sàn 5 khối
    if dinh == "nghieng":
        return max(san_thap, cao + round((x - z) * 0.55))
    if dinh == "lom":
        return cao + 3 if d > nua - 2.5 else cao - 3
    if dinh == "gay":
        return max(san_thap, 4, cao - 2 * int(max(0, x + 2) // 2 + max(0, -z + 2) // 3)) if x > -2 and z < 2 else cao
    if dinh == "chop":
        return max(5, cao - int(d * 2.6))
    if dinh == "vom":
        return cao + round(3 * math.sqrt(max(0.0, 1 - (d / (nua + 1)) ** 2)))
    return cao


def mat_bang(ts):
    """-> (ô: [sàn, mái], ô phòng giữa, ô sân hở, mép cửa nam)."""
    fy, nua = -ts["do_vui"], ts["nua"]
    loi, san, o = set(), set(), {}

    def them(p, mai):
        cu = o.get(p)
        o[p] = [fy, mai if cu is None else max(mai, cu[1])]

    for x in range(-nua - 4, nua + 5):
        for z in range(-nua - 4, nua + 5):
            if xa(ts, x, z) > nua + 0.3:
                continue
            if ts["san"] and xa(ts, x, z) <= ts["san"]:
                san.add((x, z))
            else:
                loi.add((x, z))
                them((x, z), mai_loi(ts, x, z))
    for goc, dai, rong, cao, rt, ct, lech in ts["canh"]:
        for x in range(-30, 31):
            for z in range(-30, 31):
                u, v = toa_do(x, z, goc)
                v -= lech
                trong_canh = 0 <= u <= dai and abs(v) <= rong + 0.3
                trong_thap = rt and math.hypot(u - dai, v) <= rt + 0.3
                if (x, z) in san or not (trong_canh or trong_thap):
                    continue
                if trong_thap:
                    them((x, z), ct)
                else:
                    them((x, z), cao)
    mep = max(z for x, z in loi if x == 0)
    cuoi = max(mep + ts["do_vui"] + 3, max(z for _, z in o) - 1)  # cửa phải nằm sát mép ngoài, kể cả khi cánh chìa quá về nam
    for x in range(-NUA_NGACH, NUA_NGACH + 1):
        for z in range(0, cuoi + 1):
            if (x, z) in san:
                continue
            san_nay = fy if (x, z) in loi else max(fy, min(0, z - cuoi + 1))
            if (x, z) in o:
                o[(x, z)] = [san_nay, max(o[(x, z)][1], 4)]
            elif z > 0:
                o[(x, z)] = [san_nay, 4]
    return o, loi, san, cuoi


def vien(o, loi, ts):
    """Ô tường ngoài, và ô vách ngăn giữa phòng giữa với cánh."""
    tuong = {p for p in o if any((p[0] + dx, p[1] + dz) not in o for dx, dz in KE8)}
    vach = {p for p in loi - tuong if any((p[0] + dx, p[1] + dz) not in loi and (p[0] + dx, p[1] + dz) in o for dx, dz in KE8)}
    return tuong, vach


def loi_cua(p, ts):
    """Ô vách nằm trên trục một cánh hay đường vào thì mở thành cửa."""
    for goc, _, _, _, _, _, lech in [*ts["canh"], [90, 0, 0, 0, 0, 0, 0]]:
        u, v = toa_do(p[0], p[1], goc)
        if u > 0 and abs(v - lech) <= 1.45:
            return True
    return False


def dung(ts, vung, r):
    k = Khuon(vung, r)
    fy = -ts["do_vui"]
    o, loi, san, cuoi = mat_bang(ts)
    tuong, vach = vien(o, loi, ts)
    dac = tuong | vach

    # A, B. Vỏ kho: tường ở viền, trong là sàn, phòng, mái. Chỗ mái lệch bậc thì xây bít mặt bậc.
    for (x, z), (f, h) in sorted(o.items()):
        for y in range(fy, f + 1):
            k.dat((x, y, z), "san" if y == f else "tuong")
        if (x, z) in dac:
            for y in range(f + 1, h + 1):
                k.dat((x, y, z), "tuong")
            continue
        thap = min([o[(x + dx, z + dz)][1] for dx, dz in KE4 if (x + dx, z + dz) in o] + [h])
        day = max(f + 4, min(thap, h))
        k.khoet((x, f + 1, z), (x, h - 1, z))
        for y in range(day if thap < h else h, h + 1):
            k.dat((x, y, z), "mai" if y == h else "tuong")
    for x, z in sorted(san):
        k.dat((x, fy, z), "cot" if max(abs(x), abs(z)) in (4, 8) else "san")
        k.khoet((x, fy + 1, z), (x, max(3, ts["cao"]), z))
    for (x, z), (f, h) in sorted(o.items()):
        if h >= 0 and (x, z) not in vach:
            k.khoet((x, h + 1, z), (x, h + 2, z))

    # C. Cửa trong: vách ngăn giữa phòng giữa và cánh.
    for x, z in sorted(vach):
        if loi_cua((x, z), ts):
            k.khoet((x, fy + 1, z), (x, fy + 3, z))
    if san:  # vành quanh sân: bốn cửa thẳng và bốn cửa chéo, vừa là lối tắt vừa là chỗ lùi vào núp
        s = ts["san"]
        for t in (-1, 0, 1):
            for d in (s + 1,):
                for x, z in ((t, -d), (d, t), (-d, t), (t, d), (t + 6, -d), (t - 6, -d), (d, t + 6), (-d, t - 6)):
                    k.khoet((x, fy + 1, z), (x, fy + 3 - abs(t), z))

    # D. Làm cũ: gió thổi từ tây bắc, rêu mọc phía khuất.
    for p in tuong:
        k.giu((p[0], fy, p[1]), (p[0], fy + 3, p[1]))
    k.lam_cu(("west", "north"), 0.2 if ts["dinh"] != "gay" else 0.4, 0.6 if vung in ("phe_tich", "bai_trieu", "long_dat") else 0.2)

    # E. Đai sắt, khe song, gờ mái.
    for x, z in sorted(tuong):
        f, h = o[(x, z)]
        ngoai = [(x + dx, z + dz) for dx, dz in KE4 if (x + dx, z + dz) not in o]
        if not ngoai:
            continue
        if (x + 2 * z) % 7 == 0:
            for y in range(max(f + 1, 1), h + 1):
                if k.co((x, y, z)):
                    k.dat((x, y, z), "iron_block" if y % 4 == 0 or y == h else "cot")
        elif h >= 6 and (x + 2 * z) % 7 in (3, 4):
            for y in range(3, h - 2, 6):
                k.hop((x, y, z), (x, y + 1, z), "song")
        if k.co((x, h, z)) and (x + 2 * z) % 7:
            k.dat((x, h, z), "nhan")
        if 1 <= h and (x + 2 * z) % 7 and k.co((x, 1, z)):
            k.dat((x, 1, z), "cot")

    # Đường dốc: bậc thang từng khối một, cửa khung sắt, sân trước cửa.
    bac = k.chon("bac", (0, 0, 0))
    for z in range(cuoi - ts["do_vui"] - 1, cuoi):  # tính cả ô sàn sát chân dốc: thiếu bậc ấy thì xuống được mà không lên lại được
        for x in (-1, 0, 1):
            f = o[(x, z)][0]
            if o[(x, z + 1)][0] == f + 1:
                k.dat((x, f + 1, z), f"{bac}[facing=south,half=bottom]")
    k.khoet((-1, 1, cuoi), (1, 3, cuoi))
    for x in (-2, 2):
        k.hop((x, 1, cuoi), (x, 4, cuoi), "iron_block")
    k.hop((-1, 4, cuoi), (1, 4, cuoi), "iron_block")
    for z in (cuoi + 1, cuoi + 2):
        for x in range(-2, 3):
            k.dat((x, 0, z), "san")
            k.khoet((x, 1, z), (x, 3, z))
    for x in (-3, 3):
        k.hop((x, 0, cuoi + 1), (x, 2, cuoi + 1), "cot")
        k.den((x, 3, cuoi + 1))
    k.moc("cua", (0, 1, cuoi))

    def treo(x, z):
        """Đèn treo cách sàn bốn khối; mái thủng thì thôi."""
        f, h = o[(x, z)]
        if (x, z) not in dac and k.co((x, h, z)):
            k.den((x, h, z), xich=max(1, h - (f + 4)))

    # Đèn dẫn lối: vệt sáng chìm dọc trục mỗi cánh, đèn treo cách quãng.
    for goc, dai, _, _, rt, _, lech in ts["canh"]:
        for u in range(3, dai, 3):
            p = diem(goc, u, lech)
            if p in o and p not in dac and p not in san:
                k.dat((p[0], o[p][0], p[1]), "sang" if u % 6 == 0 else "nhan")
                if u % 6 == 3:
                    treo(*p)
    for z in range(ts["nua"] + 2, cuoi, 3):
        treo(0, z)
    for x, z in sorted(loi):
        if (x % 6, z % 6) == (3, 3):
            treo(x, z)

    # Trụ núp trong phòng giữa và thùng hàng chất dọc cánh.
    if not san:
        d = ts["nua"] - 4
        for x, z in ((-d, -d), (d, -d), (-d, d), (d, d)):
            if (x, z) in loi and (x, z) not in dac:
                k.hop((x, fy + 1, z), (x, fy + 3, z), "cot")
                k.dat((x, fy + 4, z), "iron_block")
    else:
        s = ts["san"] - 3
        for x, z in ((-s, 0), (s, 0), (0, -s)):
            k.hop((x - 1, fy + 1, z), (x + 1, fy + 2, z), "tuong")
    for i, (goc, dai, rong, _, _, _, lech) in enumerate(ts["canh"]):
        for j, u in enumerate(range(ts["nua"] + 3, dai - 3, 4)):
            p = diem(goc, u, lech + (rong - 1) * (1 if (i + j) % 2 else -1))
            if p in o and p not in dac and abs(p[0]) > 2:
                k.dat((p[0], fy + 1, p[1]), "trang_tri")
                if (i + j) % 3 == 0:
                    k.dat((p[0], fy + 2, p[1]), "trang_tri")

    # Rương: ở đầu cánh, xa lối vào trước; rương hạng cao nhất nằm cánh đầu tiên.
    so_ruong = min(4, max(2, ts["so_canh"]))
    cho = [(goc, dai, lech) for goc, dai, _, _, _, _, lech in ts["canh"]]
    cho.sort(key=lambda c: -abs((c[0] - 90 + 180) % 360 - 180))
    cho = cho[::2] + cho[1::2] if len(cho) > 4 else cho
    if ts["so_be"] == 0:  # kho chìm: chỉ hai rương nhỏ
        so_ruong = 2
    for i, (goc, dai, lech) in enumerate(cho[:so_ruong]):
        x, z = diem(goc, dai - 2, lech)
        c, s = truc(goc)
        k.khoet((x, fy + 1, z), (x, fy + 2, z))
        k.ruong((x, fy + 1, z), ts["hang"] if i == 0 else max(1, ts["hang"] - 1), huong_gan(-c, -s))
        sx, sz = diem(goc, dai - 2, lech + 1)
        if (sx, sz) in o and (sx, sz) not in dac:
            k.den((sx, fy + 1, sz))

    # Mốc việc.
    if ts["so_be"] == 1:
        k.dia((0, fy, 0), 2.5, "nhan")
        k.dat((0, fy, 0), "sang")
        k.moc("be", (0, fy + 1, 0))
    elif ts["so_be"]:
        n = ts["so_be"]
        ban = (ts["san"] or ts["nua"]) * 0.55
        for i in range(n):
            g = math.radians((45 if n == 4 else 270) + 360 * i / n)
            x, z = round(math.cos(g) * ban), round(math.sin(g) * ban)
            for dx, dz in ((0, 0), *KE4):
                k.dat((x + dx, fy, z + dz), "nhan")
            k.moc("be", (x, fy + 1, z))
    else:  # bia: tấm biển đá cuối kho, giữa hai ngọn đèn
        z = -ts["nua"] + 3
        k.hop((-2, fy + 1, z - 1), (2, fy + 3, z - 1), "nhan")
        for x in (-2, 2):
            k.dat((x, fy + 1, z), "cot")
            k.den((x, fy + 2, z))
        k.moc("bia", (0, fy + 1, z))
    trang_noc(k, ts, o)
    do_vun(k, o, cuoi)
    k.don_vun()  # khe cửa và khe song có thể để lại vài viên rời
    return k


def trang_noc(k, ts, o):
    """Dấu hiệu trên nóc để từ xa nhận ra từng kho."""
    dinh = ts["dinh"]
    if dinh == "bang" and ts["san"] == 0:  # vô lăng két sắt khổng lồ dựng đứng trên nóc
        y = ts["cao"] + 6
        for x in range(-5, 6):
            for dy in range(-5, 6):
                d = math.hypot(x, dy)
                if 3.9 <= d <= 5.3 or d <= 1.5 or (d < 4.4 and (x == 0 or dy == 0)):
                    k.dat((x, y + dy, 0), "iron_block" if d > 1.5 else "nhan")
    elif dinh == "nghieng":  # hai vòng quai sắt trên mặt nghiêng
        for x in (-4, 4):
            h = o[(x, 0)][1]
            k.hop((x, h - 1, -2), (x, h + 4, -2), "iron_block")
            k.hop((x, h - 1, 2), (x, h + 4, 2), "iron_block")
            k.hop((x, h + 4, -2), (x, h + 4, 2), "iron_block")
    elif ts["san"]:  # cờ xích trên bốn tháp góc
        for goc, dai, _, _, _, ct, _ in ts["canh"]:
            x, z = diem(goc, dai)
            k.hop((x, ct, z), (x, ct + 5, z), "cot")
            k.dat((x, ct + 6, z), "iron_block")
            k.den((x, ct + 7, z))
    elif dinh == "lom":  # nan sắt bắc ngang lòng mái
        h = ts["cao"] + 3
        for t in range(-ts["nua"] + 1, ts["nua"]):
            for x, z in ((t, 0), (0, t)):
                k.dat((x, h, z), "iron_block" if t % 3 == 0 else "cot")
        for y in range(ts["cao"] - 2, h + 1):
            k.dat((0, y, 0), "iron_chain[axis=y]")
    elif dinh == "chop":
        y = ts["cao"]
        k.hop((0, y, 0), (0, y + 4, 0), "iron_block")
        k.dat((0, y + 5, 0), "lightning_rod[facing=up]")
    elif dinh == "vom":  # trục khoá: cột cao duy nhất còn nhô lên khỏi mặt đất
        h = o[(0, 0)][1]
        k.hop((-1, h, -1), (1, h + 11, 1), "cot")
        k.hop((-4, h + 9, 0), (4, h + 9, 0), "iron_block")
        for x in (-4, 4):
            k.dat((x, h + 8, 0), "iron_chain[axis=y]")
            k.dat((x, h + 7, 0), f"{k.chon('den', (x, h, 0))}[hanging=true]")
        k.dat((0, h + 12, 0), "sang")


def do_vun(k, o, cuoi):
    """Gạch đổ rải quanh chân kho, chỉ ở ô ngoài mặt bằng."""
    ngoai = sorted({(x + 2 * dx, z + 2 * dz) for x, z in o for dx, dz in KE4 if (x + 2 * dx, z + 2 * dz) not in o})
    rong = max(abs(x) for x, _ in o)
    for x, z in ngoai:
        if k.hat(x, z, 81) < 0.09 and abs(x) <= rong and not (abs(x) <= 4 and z >= cuoi - 2) and z <= cuoi:
            if all((x + dx, z + dz) not in o for dx, dz in KE8):
                k.hop((x, 0, z), (x, int(k.hat(x, z, 82) * 2), z), "tuong" if k.hat(x, z, 83) < 0.6 else "trang_tri")
