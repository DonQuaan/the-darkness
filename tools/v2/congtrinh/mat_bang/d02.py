"""d02 Thư Khố Sập: dãy nhà dài nhiều gian nối nhau, mái sập mất một phía, trong là kệ sách đổ.

Một gian là một ô chữ nhật trên lưới, hai gian kề nhau chung vách. Sơ đồ (SO_DO) quyết định dáng nhìn từ xa: thẳng, chữ U quanh sân, bậc thang,
chữ T có tháp, chữ H hai dãy, vành vuông ôm sảnh trũng, chữ thập. Tham số còn lại: chiều cao vách và trạng thái mái của từng gian, phía sập,
nền kê, độ sâu sảnh, tháp. Toạ độ: x sang đông, z xuống nam, cửa chính luôn quay về nam."""
from nen import HUONG, NGANG, NGUOC, huong_gan

# Mỗi sơ đồ: các gian (cột, hàng) theo thứ tự trùng với "cao" và "mai", các cặp gian thông cửa, gian có cửa chính.
# "tat" là lỗ chui hẹp cho người biết đường, "san_trong" là ô lưới để làm sân lát.
SO_DO = {
    "thang": dict(o=[(0, 4), (0, 3), (0, 2), (0, 1), (0, 0)], noi=[(0, 1), (1, 2), (2, 3), (3, 4)], tat=[], san_trong=[]),
    "chu_u": dict(o=[(1, 2), (0, 2), (0, 1), (0, 0), (2, 2), (2, 1), (2, 0)], noi=[(0, 1), (1, 2), (2, 3), (0, 4), (4, 5), (5, 6)], tat=[],
                  san_trong=[(1, 1), (1, 0)]),
    "bac_thang": dict(o=[(2, 3), (2, 2), (1, 2), (1, 1), (0, 1), (0, 0)], noi=[(0, 1), (1, 2), (2, 3), (3, 4), (4, 5)], tat=[], san_trong=[]),
    "chu_t": dict(o=[(2, 2), (2, 1), (2, 0), (1, 0), (0, 0), (3, 0), (4, 0)], noi=[(0, 1), (1, 2), (2, 3), (3, 4), (2, 5), (5, 6)], tat=[], san_trong=[]),
    "chu_h": dict(o=[(0, 3), (0, 2), (0, 1), (0, 0), (1, 1), (2, 1), (2, 0), (2, 2), (2, 3)], noi=[(0, 1), (1, 2), (2, 3), (2, 4), (4, 5), (5, 6), (5, 7), (7, 8)],
                  tat=[], san_trong=[(1, 0), (1, 2), (1, 3)]),
    "vanh": dict(o=[(1, 2), (0, 2), (0, 1), (0, 0), (1, 0), (2, 0), (2, 1), (2, 2), (1, 1)],
                 noi=[(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 7), (0, 8), (4, 8)], tat=[(7, 0)], san_trong=[]),
    "chu_thap": dict(o=[(1, 3), (1, 2), (1, 1), (0, 1), (2, 1), (1, 0)], noi=[(0, 1), (1, 2), (2, 3), (2, 4), (2, 5)], tat=[], san_trong=[]),
}

# mai: 2 còn nguyên, 1 mất nửa phía sập, 0 mất hẳn (vách phía sập cụt). o_x, o_z: bước lưới. thap: chỉ số gian là tháp (-1 là không),
# cao của gian ấy là chiều cao tháp, trong có gác lên bằng thang. nen: nền kê cao mấy lớp. ham: gian cuối trũng xuống mấy lớp.
# be: gian đặt bệ; bia: gian đặt bia; ruong: (gian, hạng).
BIEN_THE = [
    {"hinh": "thang", "so_gian": 5, "phia_sap": "west", "o_x": 12, "o_z": 8, "cao": [9, 7, 5, 7, 10], "mai": [2, 1, 0, 1, 2], "nen": 0, "ham": 0,
     "thap": -1, "be": [1, 2, 3, 4], "bia": [], "ruong": [[4, 3], [2, 1]]},
    {"hinh": "chu_u", "so_gian": 7, "phia_sap": "east", "o_x": 9, "o_z": 9, "cao": [10, 6, 6, 13, 5, 5, 5], "mai": [2, 2, 2, 2, 1, 0, 0], "nen": 0,
     "ham": 0, "thap": 3, "be": [0, 2, 4, 5, 6], "bia": [], "ruong": [[3, 3], [6, 2]]},
    {"hinh": "bac_thang", "so_gian": 6, "phia_sap": "north", "o_x": 11, "o_z": 8, "cao": [6, 8, 5, 9, 5, 7], "mai": [2, 1, 2, 0, 2, 1], "nen": 2,
     "ham": 0, "thap": -1, "be": [0, 2, 3, 5], "bia": [], "ruong": [[5, 2], [3, 1]]},
    {"hinh": "chu_t", "so_gian": 7, "phia_sap": "east", "o_x": 8, "o_z": 9, "cao": [5, 5, 19, 6, 6, 6, 4], "mai": [2, 2, 2, 2, 2, 1, 0], "nen": 0,
     "ham": 0, "thap": 2, "be": [], "bia": [0, 4, 5, 6], "ruong": [[2, 3], [4, 2], [6, 1]]},
    {"hinh": "chu_h", "so_gian": 9, "phia_sap": "north", "o_x": 8, "o_z": 8, "cao": [11, 11, 13, 11, 5, 4, 4, 4, 4], "mai": [2, 2, 1, 2, 2, 0, 0, 1, 2],
     "nen": 1, "ham": 0, "thap": 2, "be": [], "bia": [1, 3, 4, 6, 8], "ruong": [[2, 3], [6, 2]]},
    {"hinh": "vanh", "so_gian": 9, "phia_sap": "east", "o_x": 11, "o_z": 11, "cao": [6, 6, 8, 12, 8, 5, 5, 5, 9], "mai": [2, 2, 1, 2, 1, 0, 0, 0, 0],
     "nen": 0, "ham": 3, "thap": -1, "be": [8, 3], "bia": [], "ruong": [[3, 4], [5, 2]]},
    {"hinh": "chu_thap", "so_gian": 6, "phia_sap": "west", "o_x": 10, "o_z": 9, "cao": [6, 8, 16, 5, 9, 12], "mai": [2, 1, 1, 0, 2, 2], "nen": 0,
     "ham": 0, "thap": -1, "be": [2, 3, 4], "bia": [], "ruong": [[5, 2], [3, 1]]},
]

# cầu thang cùng màu với ngói của vùng, để mái không bị sọc hai màu
NGOI = {"nether": "nether_brick_stairs", "san_chuong": "dark_oak_stairs", "bai_trieu": "spruce_stairs", "phe_tich": "brick_stairs",
        "bau_troi": "waxed_oxidized_cut_copper_stairs", "long_dat": "deepslate_tile_stairs", "sa_mac": "red_sandstone_stairs"}


class Gian:
    """Phần thuần toán của một gian: góc, tâm, cạnh nào giáp gian khác."""

    def __init__(self, i, o, ox, oz, cao, mai, co):
        self.i, self.o, self.cao, self.mai = i, o, cao, mai
        self.x0, self.z0 = o[0] * ox, o[1] * oz
        self.x1, self.z1 = self.x0 + ox, self.z0 + oz
        self.cx, self.cz = (self.x0 + self.x1) // 2, (self.z0 + self.z1) // 2
        self.ngoai = [h for h in NGANG if (o[0] + HUONG[h][0], o[1] + HUONG[h][2]) not in co]  # cạnh không giáp gian nào

    def canh(self, h):
        """Các ô (x, z) dọc vách phía h, không kể hai góc."""
        if h in ("north", "south"):
            z = self.z0 if h == "north" else self.z1
            return [(x, z) for x in range(self.x0 + 1, self.x1)]
        x = self.x0 if h == "west" else self.x1
        return [(x, z) for z in range(self.z0 + 1, self.z1)]


def o_cua(a, b, lech):
    """Ba ô cửa trên vách chung của hai gian kề, lệch tâm để đường đi ngoằn ngoèo. -> (danh sách (x, z), trục đi qua)."""
    if a.o[0] == b.o[0]:
        z = max(a.z0, b.z0)
        return [(a.cx + lech + d, z) for d in (-1, 0, 1)], "z"
    x = max(a.x0, b.x0)
    return [(x, a.cz + lech + d) for d in (-1, 0, 1)], "x"


def dung(ts, vung, r):
    from nen import Khuon
    k = Khuon(vung, r)
    sd = SO_DO[ts["hinh"]]
    co = set(sd["o"])
    ox, oz, b, sap = ts["o_x"], ts["o_z"], ts["nen"], ts["phia_sap"]
    gian = [Gian(i, o, ox, oz, ts["cao"][i], ts["mai"][i], co) for i, o in enumerate(sd["o"])]
    assert len(gian) == ts["so_gian"]
    ham = len(gian) - 1 if ts["ham"] else -1

    # Nền (kê cao b lớp) và sân trong.
    for g in gian:
        k.hop((g.x0, 0, g.z0), (g.x1, b, g.z1), "san")
    for c, h in sd["san_trong"]:
        x0, z0 = c * ox, h * oz
        for x in range(x0, x0 + ox + 1):
            for z in range(z0, z0 + oz + 1):
                if not k.co((x, 0, z)):
                    k.dat((x, 0, z), "trang_tri" if k.hat(x, z, 11) < 0.04 else "san")
                    k.khoet((x, 1, z), (x, 4, z))
        k.dat((x0 + ox // 2, 1, z0 + oz // 2), "cot")  # cột đèn giữa sân
        k.dat((x0 + ox // 2, 2, z0 + oz // 2), "rao")
        k.den((x0 + ox // 2, 3, z0 + oz // 2))

    # Mái hai dốc, sống mái chạy theo chiều nối của dãy. Vẽ trước vách để vách cao đè lên mép mái thấp.
    for g in gian:
        if not g.mai or g.i == ts["thap"] or g.i == ham:
            continue
        doc = sum(1 for a, c in sd["noi"] if g.i in (a, c) and gian[a].o[0] == gian[c].o[0])
        ngang = sum(1 for a, c in sd["noi"] if g.i in (a, c) and gian[a].o[1] == gian[c].o[1])
        k.mai_doc((g.x0, 0, g.z0), (g.x1, 0, g.z1), b + g.cao + 1, "z" if doc >= ngang else "x", "mai", NGOI[vung])

    # Vách, trụ góc, khe sáng. Ruột gian là không khí thật.
    for g in gian:
        k.khoet((g.x0 + 1, b + 1, g.z0 + 1), (g.x1 - 1, b + g.cao, g.z1 - 1))
    for g in sorted(gian, key=lambda g: g.cao):
        for h in NGANG:
            for n, (x, z) in enumerate(g.canh(h)):
                cao = g.cao
                if g.mai == 0 and h == sap and h in g.ngoai:
                    cao = 1 + int(k.hat(x // 2, z // 2, 12) * 2.4)
                elif g.mai == 0:
                    cao = g.cao - int(k.hat(x // 2, z // 2, 13) * 2.6)
                for y in range(1, cao + 1):
                    k.dat((x, b + y, z), "tuong")
                if h in g.ngoai and n % 3 == 1 and cao >= 5:
                    k.khoet((x, b + 3, z), (x, b + min(cao - 2, 5), z))
                    for y in range(9, cao - 2, 5):  # tháp và vách cao: thêm tầng khe nữa
                        k.khoet((x, b + y, z), (x, b + y + 2, z))
    for g in gian:
        for x in (g.x0, g.x1):
            for z in (g.z0, g.z1):
                cao = max(q.cao for q in gian if x in (q.x0, q.x1) and z in (q.z0, q.z1))
                for y in range(1, cao + 2):
                    k.dat((x, b + y, z), "cot")

    # Tháp sách: chóp nhọn bốn mái, gờ ngang chia tầng.
    if ts["thap"] >= 0:
        g = gian[ts["thap"]]
        dinh = b + g.cao
        for h in NGANG:
            for x, z in g.canh(h):
                for y in range(b + 8, dinh, 6):
                    k.dat((x, y, z), "cot")
        for i in range(min(ox, oz) // 2 + 1):
            y = dinh + 1 + i * 2
            for x in range(g.x0 + i, g.x1 - i + 1):
                for z in range(g.z0 + i, g.z1 - i + 1):
                    if x in (g.x0 + i, g.x1 - i) or z in (g.z0 + i, g.z1 - i):
                        k.hop((x, y, z), (x, y + 2, z), "mai")  # vành trên chạm mặt vành dưới, không thì chóp rời tháp
        k.cot(g.cx, g.cz, dinh + min(ox, oz) + 1, dinh + min(ox, oz) + 4)

    # Nửa mái sập: xoá phần mái lệch về phía sập, mép lởm chởm theo mảng.
    dx, _, dz = HUONG[sap]
    for g in gian:
        if g.mai != 1 or g.i == ts["thap"]:
            continue
        nua = (ox if dx else oz) / 2
        for x in range(g.x0, g.x1 + 1):
            for z in range(g.z0, g.z1 + 1):
                lan = ((x - (g.x0 + g.x1) / 2) * dx + (z - (g.z0 + g.z1) / 2) * dz) / nua
                if lan + (k.hat(x // 2, z // 2, 14) - 0.5) * 0.7 > 0.05:
                    for y in range(b + g.cao + 1, b + g.cao + max(ox, oz)):
                        if k.co((x, y, z)):
                            k.khi((x, y, z))

    # Sảnh trũng ở gian giữa: sàn hạ xuống, bốn lối bậc đi xuống từ bốn cửa.
    day = -ts["ham"]
    if ham >= 0:
        g = gian[ham]
        k.khoet((g.x0 + 1, day + 1, g.z0 + 1), (g.x1 - 1, 0, g.z1 - 1))
        k.hop((g.x0, day, g.z0), (g.x1, day, g.z1), "san")
        for h in NGANG:
            for x, z in g.canh(h):
                k.hop((x, day + 1, z), (x, 0, z), "tuong")
        for h in ("north", "south"):
            z, buoc = (g.z0, 1) if h == "north" else (g.z1, -1)
            for t in range(1, ts["ham"] + 1):
                for x in (g.cx - 1, g.cx, g.cx + 1):
                    y = 1 - t
                    k.hop((x, day, z + buoc * t), (x, y - 1, z + buoc * t), "tuong")
                    k.dat((x, y, z + buoc * t), f"{NGOI[vung]}[facing={h},half=bottom]")
                    k.khoet((x, y + 1, z + buoc * t), (x, y + 4, z + buoc * t))

    # Cửa nối các gian: phòng nối phòng.
    for n, (a, c) in enumerate(sd["noi"]):
        ds, _ = o_cua(gian[a], gian[c], (-1, 1)[n % 2] if ham not in (a, c) else 0)
        for x, z in ds:
            k.khoet((x, b + 1, z), (x, b + 3, z))
            k.dat((x, b, z), "san")
        x, z = ds[1]
        k.dat((x, b + 4, z), "nhan")
    for a, c in sd["tat"]:  # lỗ tường vỡ cao hai khối, lối tắt
        ds, _ = o_cua(gian[a], gian[c], 2)
        x, z = ds[1]
        k.khoet((x, b + 1, z), (x, b + 2, z))

    # Cửa chính ở mặt nam gian đầu, có bậc khi nền kê cao.
    g = gian[0]
    cua_x = g.cx
    k.khoet((cua_x - 1, b + 1, g.z1), (cua_x + 1, b + 3, g.z1))
    k.khoet((cua_x, b + 4, g.z1), (cua_x, b + 4, g.z1))
    for x in (cua_x - 2, cua_x + 2):
        k.cot(x, g.z1 + 1, 0, b + 4)
        k.den((x, b + 5, g.z1 + 1))
    for t in range(1, max(b, 1) + 1):
        for x in (cua_x - 1, cua_x, cua_x + 1):
            y = max(0, b - t + 1)
            k.hop((x, 0, g.z1 + t), (x, max(0, y - 1), g.z1 + t), "san")
            if b:
                k.dat((x, y, g.z1 + t), f"{NGOI[vung]}[facing=north,half=bottom]")
            k.khoet((x, y + 1, g.z1 + t), (x, y + 3, g.z1 + t))

    # Gạch đổ tràn ra ngoài phía sập.
    for g in gian:
        if g.mai == 0 and sap in g.ngoai:
            x, z = g.cx + dx * (ox // 2 + 2), g.cz + dz * (oz // 2 + 2)
            k.dong_vun((x, 0, z), 3.6, 3.4)
            k.dong_vun((x - dz * 3, 0, z + dx * 3), 2.4, 2.2, "san")

    k.giu((cua_x - 3, 0, gian[0].z1), (cua_x + 3, b + 6, gian[0].z1 + max(b, 1)))
    k.lam_cu(sap, 0.45, 0.6 if vung in ("phe_tich", "bai_trieu") else 0.25)

    # ---- đồ trong nhà ----
    viec = {tuple((gian[i].cx, (day if i == ham else b) + 1, gian[i].cz)) for i in ts["be"] + ts["bia"]}
    ruong = {}
    for i, hang in ts["ruong"]:
        ruong[i] = hang

    for g in gian:
        san = day if g.i == ham else b
        # Kệ áp vách: từng khoang hai ô, cao ba, chừa lối cửa; kệ ở gian mất mái đổ còn một hai tầng.
        for h in NGANG:
            vao = NGUOC[h]
            for n, (x, z) in enumerate(g.canh(h)):
                p = (x + HUONG[vao][0], san + 1, z + HUONG[vao][2])
                sat = k.co((x, san + 1, z)) and k.co((x, san + 2, z))
                if not sat or n % 4 == 1 or k.co(p) or p in viec:
                    continue
                if g.i != ham and n in (0, len(g.canh(h)) - 1):
                    continue
                if any(abs(p[0] - q[0]) <= 1 and abs(p[2] - q[2]) <= 1 for q in viec):
                    continue
                cao = 3 if g.mai else 1 + int(k.hat(x, z, 15) * 2.2)
                for y in range(cao):
                    if k.hat(x, y, z, 16) > 0.08:
                        k.dat((p[0], p[1] + y, p[2]), "bookshelf")
                    else:
                        break
        # Hai dãy kệ đứng so le: chỗ núp. Gian tháp và sảnh trũng để trống giữa.
        if g.i not in (ham, ts["thap"]):
            for x, z, v in ((g.x0 + 2, g.z0 + 2, 1), (g.x1 - 2, g.z1 - 2, -1)):
                for t in range(2):
                    p = (x, b + 1, z + v * t)
                    if not k.co(p) and p not in viec:
                        cao = 2 if g.mai or t == 0 else 1
                        k.hop(p, (x, b + cao, z + v * t), "bookshelf")
        # Sách rơi và vụn gạch trên sàn.
        for x in range(g.x0 + 1, g.x1):
            for z in range(g.z0 + 1, g.z1):
                p = (x, san + 1, z)
                if k.co(p) or p in viec or not k.dac((x, san, z)) or abs(x - g.cx) <= 1 or abs(z - g.cz) <= 1:
                    continue
                u = k.hat(x, z, 17)
                if u < 0.05:
                    k.dat(p, "white_carpet" if u < 0.03 else "brown_carpet")
        # Đèn: xà ngang treo đèn ở gian còn mái; gian mất mái còn cột đèn đứng.
        if g.mai and g.i != ts["thap"] and g.i != ham:
            y = b + g.cao
            for x in range(g.x0, g.x1 + 1):
                if not k.co((x, y, g.cz)) or g.x0 < x < g.x1:
                    k.dat((x, y, g.cz), "cot")
            k.den((g.cx, y, g.cz), xich=1 if g.cao <= 7 else g.cao - 5)
        elif g.i != ham and g.i != ts["thap"]:
            p = (g.x1 - 1, b + 1, g.z0 + 1)
            k.dat(p, "cot")
            k.den((p[0], b + 2, p[2]))

    # Gác trong tháp: thang leo ở vách bắc, sàn ván có lỗ chui.
    if ts["thap"] >= 0:
        g = gian[ts["thap"]]
        gac = b + 6
        k.hop((g.x0 + 1, gac, g.z0 + 1), (g.x1 - 1, gac, g.z0 + 3), "mai")
        x = g.x0 + 2
        for y in range(b + 1, gac + 1):
            k.dat((x, y, g.z0), "tuong")
        k.thang_leo((x, b + 1, g.z0 + 1), gac - b, "south")
        k.khoet((x, gac + 1, g.z0 + 1), (x, gac + 2, g.z0 + 1))
        k.khoet((g.x0 + 1, gac + 1, g.z0 + 1), (g.x1 - 1, gac + 2, g.z0 + 3))
        for x2 in range(g.x0 + 4, g.x1):
            k.dat((x2, gac + 1, g.z0 + 1), "bookshelf")
        k.den((g.x0 + 1, gac + 1, g.z0 + 1))
        k.den((g.cx, gac, g.cz - 1), xich=1) if k.co((g.cx, gac, g.cz - 1)) else None
        for h in ("west", "east"):
            x3 = g.x0 + 1 if h == "west" else g.x1 - 1
            k.den((x3, b + 1, g.z1 - 1))
    if ham >= 0:
        g = gian[ham]
        for x in (g.x0 + 1, g.x1 - 1):
            for z in (g.z0 + 1, g.z1 - 1):
                k.hop((x, day + 1, z), (x, day + 2, z), "cot")
                k.den((x, day + 3, z))

    # Rương: trên gác tháp nếu gian ấy là tháp, không thì góc đông bắc của gian.
    for i, hang in ruong.items():
        g = gian[i]
        if i == ts["thap"]:
            p = (g.x1 - 2, b + 7, g.z0 + 2)
        else:
            p = (g.x1 - 2, (day if i == ham else b) + 1, g.z0 + 1)
        if not k.dac((p[0], p[1] - 1, p[2])):
            k.dat((p[0], p[1] - 1, p[2]), "san")
        k.ruong(p, hang, "south")
        k.khi((p[0], p[1], p[2] + 1))
        k.khi((p[0], p[1] + 1, p[2] + 1))

    for loai, ds in (("be", ts["be"]), ("bia", ts["bia"])):
        for i in ds:
            g = gian[i]
            san = day if i == ham else b
            k.dat((g.cx, san, g.cz), "nhan")
            k.moc(loai, (g.cx, san + 1, g.cz))
    k.moc("cua", (cua_x, b + 1, gian[0].z1))
    k.don_vun()
    return k
