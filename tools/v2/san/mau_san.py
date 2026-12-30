"""Sáu mẫu sân đấu. Mỗi hàm trả về một San đã dựng xong; điểm khác nhau nằm ở mặt bằng, không ở màu."""
from khung import NEN, San, bam, doc_canh, vanh

V = NEN + 1   # tầng chân đứng trên sàn chuẩn


def den_san(u, v, buoc=9, lech=4):
    """Lưới đèn chìm trong sàn."""
    return u % buoc == lech and v % buoc == lech


def rung_cot():
    """Cột che: tám cột lớn đỡ vành đá, tám cột gãy vòng ngoài. Đòn bắn và đòn húc bị cột chặn."""
    s = San("rung_cot", "Rừng Cột")
    den = "ochre_froglight[axis=y]"

    def mat(u, v, r):
        if r <= 2:
            return den if r == 0 else "waxed_oxidized_cut_copper"
        if den_san(u, v, 8, 4):
            return den
        if r in (12, 13, 22, 39):
            return "waxed_oxidized_cut_copper" if r in (12, 22) else "quartz_bricks"
        if v <= 1 and r < 12:
            return "chiseled_sandstone"
        return "cut_sandstone" if (u // 3 + v // 3) % 2 else "smooth_sandstone"

    s.nen_san(lambda u, v, r: NEN, mat, "sandstone")
    m = dict(chan="smooth_sandstone", tuong="cut_sandstone", cot="quartz_pillar[axis=y]", go="quartz_bricks", den=den,
             ghe="smooth_sandstone", dem="waxed_oxidized_cut_copper", hoc="orange_terracotta", co="cyan")
    s.tuong(m)
    # vành đá trên đầu tám cột lớn
    for x in range(0, 19):
        for z in range(0, 19):
            u, v = max(x, z), min(x, z)
            r = vanh(x, z)
            if 16 <= r <= 18:
                s.dat((x, V + 11, z), "smooth_sandstone" if r != 17 else den if (u - v) % 5 == 0 else "cut_sandstone")
                s.dat((x, V + 12, z), "quartz_bricks" if r != 17 else "waxed_oxidized_cut_copper")
    for cx, cz in ((17, 7), (17, -7)):
        s.hop((cx - 1, cx + 1), (V, V + 10), (cz - 1, cz + 1), "quartz_pillar[axis=y]")
        s.hop((cx - 1, cx + 1), (V, V), (cz - 1, cz + 1), "quartz_bricks")
        s.hop((cx - 2, cx + 2), (V + 10, V + 10), (cz - 2, cz + 2), "quartz_bricks")
    for cx, cz in ((31, 11), (31, -11)):
        for i in range(-1, 2):
            for j in range(-1, 2):
                cao = 6 - bam(i + 3, (j if cz > 0 else -j) + 3, 2) % 3
                s.hop((cx + i, cx + i), (V, V + cao), (cz + j, cz + j), "quartz_pillar[axis=y]")
        s.hop((cx - 1, cx + 1), (V, V), (cz - 1, cz + 1), "quartz_bricks")
        s.dat((cx, V + 7, cz), den)
    s.cua(m)
    s.be("quartz_bricks", "smooth_sandstone_stairs", den, "cut_sandstone")
    return s


def hai_tang():
    """Hai tầng: lòng chảo thấp ở giữa, thềm cao bốn khối bao quanh, bốn cầu thang rộng. Ai giữ thềm thì giữ tầm bắn."""
    tren = NEN + 4
    s = San("hai_tang", "Đài Hai Tầng", tren)
    den = "shroomlight"

    def cao(u, v, r):
        if r >= 28:
            return tren
        return NEN + u - 23 if v <= 5 and 24 <= u <= 27 else NEN

    def mat(u, v, r):
        if r <= 1:
            return den if r == 0 else "red_nether_bricks"
        if r in (28, 29):
            return "polished_blackstone_bricks"
        if r in (9, 10, 20, 36):
            return "red_nether_bricks"
        if den_san(u, v):
            return den
        if r > 28:
            return "polished_blackstone" if (u // 4 + v // 4) % 2 else "deepslate_tiles"
        return "polished_deepslate" if (u + v) % 6 else "deepslate_tiles"

    s.nen_san(cao, mat, "polished_blackstone_bricks")
    for x in range(24, 28):
        for z in range(-5, 6):
            s.dat((x, NEN + x - 23, z), "polished_blackstone_brick_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]"
                  if abs(z) < 5 else "red_nether_bricks")
    for y in range(NEN + 1, tren + 2):   # trụ hai bên cầu thang
        s.dat((27, y, 6), "red_nether_bricks", True)
    s.dat((27, tren + 2, 6), den, True)
    # lan can cách quãng và đèn ở vách thềm
    for x in range(0, 29):
        for z in range(0, 29):
            u, v = max(x, z), min(x, z)
            if u + v > 40 or (u != 28 and u + v < 39) or (u == 28 and v < 7):
                continue
            thang, t = doc_canh(u, v, 28)
            if (thang and t % 4 == 1) or (not thang and u + v == 40 and t % 4 == 2):
                s.dat((x, tren + 1, z), "polished_blackstone_bricks")
            if (thang and t % 4 == 3) or (not thang and u + v == 39 and t % 4 == 2):
                s.dat((x, NEN + 3, z), den)
    m = dict(chan="polished_blackstone", tuong="polished_blackstone_bricks", cot="polished_basalt[axis=y]", go="red_nether_bricks",
             den=den, ghe="deepslate_tiles", dem="red_wool", hoc="cracked_polished_blackstone_bricks", co="red")
    s.tuong(m)
    s.cua(m)
    s.be("polished_blackstone", "red_nether_brick_stairs", den, "polished_basalt[axis=y]")
    return s


def dam_nong():
    """Nước nông: hai vòng nước cạn một khối, đi trong nước thì chậm; lối khô là trục, đường chéo và hai vòng."""
    s = San("dam_nong", "Đầm Nông")
    den = "sea_lantern"

    def nuoc(u, v, r):
        if v <= 3 or u - v <= 4:
            return False
        if 14 <= r <= 25:
            return not (18 <= r <= 20 and 8 <= v <= 9)    # đá kê chân
        return 33 <= r <= 39 and not (35 <= r <= 36 and v % 6 <= 1)

    def mat(u, v, r):
        if nuoc(u, v, r):
            return den if (u * 2 + v) % 9 == 0 and v % 3 == 0 else "prismarine" if bam(u, v) < 60 else "dark_prismarine"
        if r <= 1:
            return den if r == 0 else "dark_prismarine"
        if r in (13, 26, 32, 40) or r == 6:
            return "dark_prismarine"
        if den_san(u, v, 7, 3) or (v == 0 and u % 8 == 4):
            return den
        if r >= 41:
            return "polished_diorite" if (u + v) % 4 else "calcite"
        return "prismarine_bricks" if (u // 2 + v // 2) % 4 else "quartz_bricks"

    s.nen_san(lambda u, v, r: NEN - 1 if nuoc(u, v, r) else NEN, mat, "dark_prismarine")
    for x in range(0, 45):
        for z in range(0, 45):
            u, v = max(x, z), min(x, z)
            r = vanh(x, z)
            if r <= 44 and nuoc(u, v, r):
                s.dat((x, NEN, z), "water[level=0]")
    m = dict(chan="dark_prismarine", tuong="prismarine_bricks", cot="quartz_pillar[axis=y]", go="dark_prismarine", den=den,
             ghe="prismarine_bricks", dem="light_blue_wool", hoc="prismarine", co="light_blue")
    s.tuong(m)
    s.cua(m)
    s.be("quartz_bricks", "dark_prismarine_stairs", den, "prismarine_bricks")
    return s


def cau_vuc():
    """Cầu và vực nông: hào sâu ba khối quanh đảo giữa, tám hố ở vòng ngoài. Rơi không đau nhưng phải chạy vòng tìm bậc lên."""
    s = San("cau_vuc", "Cầu Vực")
    den, day = "pearlescent_froglight[axis=y]", NEN - 3

    def hao(u, v, r):
        return 15 <= r <= 23

    def ho(u, v, r):
        return 30 <= u <= 37 and 8 <= v <= 15

    def cau(u, v):
        return v <= 4 or u - v <= 4

    def mat(u, v, r):
        if hao(u, v, r) or ho(u, v, r):
            return den if u % 5 == 3 and v % 5 == 2 else "crying_obsidian" if bam(u, v) < 9 else "obsidian"
        if r <= 1:
            return den if r == 0 else "purpur_block"
        if r in (14, 24) or r == 7:
            return "purpur_block"
        if 29 <= u <= 38 and 7 <= v <= 16:
            return "purpur_block"
        if den_san(u, v, 8, 3):
            return den
        return "end_stone_bricks" if bam(u // 2, v // 2, 3) < 72 else "end_stone"

    s.nen_san(lambda u, v, r: day if hao(u, v, r) or ho(u, v, r) else NEN, mat, "end_stone_bricks")
    for x in range(0, 24):
        for z in range(0, 24):
            u, v = max(x, z), min(x, z)
            r = vanh(x, z)
            if hao(u, v, r) and cau(u, v):
                mep = v == 4 or (v > 4 and u - v == 4)
                s.dat((x, NEN, z), "purpur_pillar[axis=y]" if mep else "purpur_block" if (u + v) % 5 else "end_stone_bricks")
                if mep and r in (15, 19, 23):
                    s.dat((x, V, z), "purpur_pillar[axis=y]")
                    s.dat((x, V + 1, z), "end_rod[facing=up]")
    bac = "purpur_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]"
    for g in (1, -1):
        for i in range(3):          # bậc lên khỏi hào và khỏi hố
            for j in range(3):
                s.hop((21 + i, 21 + i), (day, day + i), ((6 + j) * g, (6 + j) * g), "end_stone_bricks")
                s.dat((21 + i, day + 1 + i, (6 + j) * g), bac % "east")
                for z, h in ((10 - i, "north" if g > 0 else "south"), (13 + i, "south" if g > 0 else "north")):
                    s.hop((33 + j, 33 + j), (day, day + i), (z * g, z * g), "end_stone_bricks")
                    s.dat((33 + j, day + 1 + i, z * g), bac % h)
    m = dict(chan="end_stone_bricks", tuong="end_stone_bricks", cot="purpur_pillar[axis=y]", go="purpur_block", den=den,
             ghe="end_stone_bricks", dem="magenta_wool", hoc="obsidian", co="magenta")
    s.tuong(m)
    s.cua(m)
    s.be("purpur_block", "purpur_stairs", den, "purpur_pillar[axis=y]")
    return s


def vuon_da():
    """Vườn đá: ba vòng tường thấp hai khối, cửa so le nên phải vòng; mỗi vòng có chỗ sạt cao một khối, nhảy qua được.
    Từ trên bệ nhìn qua được đầu tường."""
    s = San("vuon_da", "Vườn Đá Rêu")
    den = "verdant_froglight[axis=y]"

    def cao_tuong(u, v, r):
        """Tường ở ô này cao mấy khối: 0 là cửa, 1 là chỗ sạt. Cửa vòng trong ở đường chéo, vòng giữa ở trục,
        vòng ngoài ở quãng giữa hai hướng ấy."""
        if r in (14, 15):
            return 0 if u - v <= 7 else 1 if v <= 1 else 2
        if r in (24, 25):
            return 0 if v <= 4 else 1 if u - v <= 2 else 2
        if r in (34, 35):
            return 0 if 7 <= v <= 14 else 1 if v <= 1 else 2
        return 0

    def mat(u, v, r):
        if r <= 1:
            return den if r == 0 else "mossy_stone_bricks"
        if den_san(u, v, 8, 5):
            return den
        if v <= 1 and r >= 36 or r in (13, 16):
            return "stone_bricks"
        if r < 14:
            return "calcite" if r % 3 else "diorite"
        if r in (20, 30, 40):        # lối sỏi trắng chạy giữa hành lang
            return "calcite"
        return "mossy_cobblestone" if bam(u, v, 4) < 8 else "moss_block"

    def da(u, v, y):
        n = bam(u, v + y * 5, 1)
        return "mossy_cobblestone" if n < 30 else "stone" if n < 55 else "andesite" if n < 75 else "moss_block" if n < 88 else "tuff"

    s.nen_san(lambda u, v, r: NEN, mat, "stone")
    for x in range(0, 36):
        for z in range(0, 36):
            u, v = max(x, z), min(x, z)
            r = vanh(x, z)
            for y in range(V, V + cao_tuong(u, v, r)):
                n = bam(u, v, y)
                s.dat((x, y, z), "moss_block" if y > V and n < 12 else "mossy_stone_bricks" if n < 40 else "stone_bricks")
    # trụ đèn ở mép cửa
    for x, z in ((25, 5), (35, 6)):
        for g in (1, -1):
            s.hop((x, x), (V, V + 2), (z * g, z * g), "stone_bricks")
            s.dat((x, V + 3, z * g), den)
    # đá tảng và cây anh đào ở hành lang ngoài
    for g in (1, -1):
        for i in range(-2, 3):
            for j in range(-2, 3):
                for y in range(3):
                    if i * i + j * j + y * y <= 5:
                        s.dat((35 + i, V + y, 23 * g + j * g), da(i + 5, j + 5, y))
        s.hop((40, 40), (V, V + 5), (17 * g, 17 * g), "cherry_log[axis=y]")
        for i in range(-3, 4):
            for j in range(-3, 4):
                for y in range(4, 8):
                    if i * i + j * j + (y - 5) ** 2 * 3 <= 12 - bam(i + 9, j + 9, y) % 4 and (i or j or y > 5):
                        s.dat((40 + i, V + y, 17 * g + j * g), "cherry_leaves[distance=7,persistent=true,waterlogged=false]")
    s.la("minecraft:cherry_leaves", "minecraft:cherry_log")
    m = dict(chan="stone_bricks", tuong=da, cot="mossy_stone_bricks", go="chiseled_stone_bricks", den=den, ghe="moss_block", co="lime")
    s.tuong(m, "vach")
    s.cua(m)
    s.be("mossy_stone_bricks", "mossy_stone_brick_stairs", den, "chiseled_stone_bricks")
    return s


def lo_nung():
    """Lò: vành ngoài là đá nóng, chỉ bốn đường cửa và bốn bệ là mát. Bị hất ra rìa thì bỏng, nên phải giữ giữa sân."""
    s = San("lo_nung", "Lò Nung")
    den = "shroomlight"

    def nong(u, v, r):
        return r >= 37 and v > 4 and not (abs(u - 27) <= 5 and abs(v - 27) <= 5)

    def mat(u, v, r):
        if nong(u, v, r):
            return "magma_block"
        if r <= 1:
            return den if r == 0 else "waxed_cut_copper"
        if r == 36 or (r > 36 and v == 4) or r in (10, 11):
            return "waxed_cut_copper"
        if den_san(u, v, 9, 5):
            return den
        if u % 6 == 0 or v % 6 == 0:
            return "polished_blackstone"
        return "polished_deepslate" if (u // 6 + v // 6) % 2 else "gray_concrete"

    s.nen_san(lambda u, v, r: NEN, mat, "blackstone")
    # bốn lò đứng, xếp lệch theo chiều quay: lõi đá nóng đỏ sau kính cam (không dùng dung nham thật: quái nổ vỡ kính là tràn khắp sân)
    cx, cz = 23, 10
    for i in range(-2, 3):
        for j in range(-2, 3):
            goc, vien = abs(i) == abs(j) == 2, max(abs(i), abs(j)) == 2
            if goc:
                continue
            for y in range(0, 9):
                k = "polished_blackstone_bricks"
                if y == 0 or y == 5:
                    k = "waxed_cut_copper" if vien else k
                elif 1 <= y <= 4:
                    k = ("orange_stained_glass" if i == 0 or j == 0 else "polished_basalt[axis=y]") if vien else "shroomlight" if (i + j + y) % 2 else "magma_block"
                elif y > 6 and vien:
                    continue
                s.dat((cx + i, V + y, cz + j), k)
    s.hop((cx, cx), (V + 9, V + 11), (cz, cz), "polished_basalt[axis=y]")
    s.dat((cx, V + 12, cz), den)
    m = dict(chan="blackstone", tuong="polished_blackstone_bricks", cot="polished_basalt[axis=y]", go="waxed_cut_copper", den=den,
             ghe="gray_concrete", dem="orange_concrete", hoc="magma_block", co="orange")
    s.tuong(m)
    s.cua(m)
    s.be("waxed_cut_copper", "polished_blackstone_stairs", den, "polished_blackstone_bricks")
    return s


SAU_SAN = (rung_cot, hai_tang, dam_nong, cau_vuc, vuon_da, lo_nung)
