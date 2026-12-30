"""Ảnh chiếu nghiêng một sân để nhìn trước khi nộp. Màu là màu trung bình gần đúng của khối, không phải ảnh trong game."""
from PIL import Image, ImageDraw

from khung import CAO, NUA, bam, vanh

MAU = {"bedrock": 0x3a3a3a, "smooth_sandstone": 0xe0d6aa, "cut_sandstone": 0xd9ce9f, "sandstone": 0xd8cb9b, "chiseled_sandstone": 0xc9b77c,
       "quartz_bricks": 0xeae5dd, "quartz_pillar": 0xebe6df, "waxed_oxidized_cut_copper": 0x4f997e, "orange_terracotta": 0xa15325,
       "ochre_froglight": 0xfbf5ce, "shroomlight": 0xffb45e, "sea_lantern": 0xd8efe6, "pearlescent_froglight": 0xf5e3f2,
       "verdant_froglight": 0xdff5d6, "red_nether_bricks": 0x6a0c10, "polished_blackstone_bricks": 0x3a343e, "polished_blackstone": 0x46404b,
       "cracked_polished_blackstone_bricks": 0x352f38, "deepslate_tiles": 0x37373a, "polished_deepslate": 0x4c4c50, "polished_basalt": 0x68676b,
       "blackstone": 0x2b242a, "red_wool": 0xa12722, "prismarine": 0x639c97, "dark_prismarine": 0x335b4b, "prismarine_bricks": 0x63ab9e,
       "polished_diorite": 0xc1c1c3, "calcite": 0xdfe0dc, "water": 0x3f76e4, "light_blue_wool": 0x3aafd9, "obsidian": 0x181026,
       "crying_obsidian": 0x3a0f70, "purpur_block": 0xa97da9, "purpur_pillar": 0xab81ab, "end_stone": 0xdbde9e, "end_stone_bricks": 0xdae0a2,
       "magenta_wool": 0xbd44b3, "end_rod": 0xffffff, "mossy_stone_bricks": 0x737a5f, "stone_bricks": 0x7a7a7a, "chiseled_stone_bricks": 0x777677,
       "moss_block": 0x596d2d, "diorite": 0xbcbcbd, "polished_andesite": 0x848685, "mossy_cobblestone": 0x6e775e, "stone": 0x7d7d7d,
       "andesite": 0x888889, "tuff": 0x6c6d66, "cherry_log": 0x36212c, "cherry_leaves": 0xe5acc2, "magma_block": 0xc85a1e, "waxed_cut_copper": 0xbf6b51,
       "gray_concrete": 0x36393d, "orange_concrete": 0xe06101, "orange_stained_glass": 0xe8893a, "iron_bars": 0x9a9c9a, 
       "cyan_wall_banner": 0x169c9c, "red_wall_banner": 0xb02e26, "light_blue_wall_banner": 0x3ab3da, "magenta_wall_banner": 0xc74ebd,
       "lime_wall_banner": 0x80c71f, "orange_wall_banner": 0xf9801d}
BAC = {"polished_blackstone_brick_stairs": "polished_blackstone_bricks", "red_nether_brick_stairs": "red_nether_bricks",
       "smooth_sandstone_stairs": "smooth_sandstone", "dark_prismarine_stairs": "dark_prismarine", "purpur_stairs": "purpur_block",
       "mossy_stone_brick_stairs": "mossy_stone_bricks", "polished_blackstone_stairs": "polished_blackstone"}


def ve(ten, sang, duong, k=8):
    """Nhìn từ góc đông nam xuống; tường phía gần bị cắt để thấy lòng sân."""
    anh = Image.new("RGB", (4 * NUA * k + 4 * k, 2 * NUA * k + CAO * k + 3 * k), 0x14101a)
    but = ImageDraw.Draw(anh)

    def to(n, p, mat):
        c = MAU[BAC.get(n, n)]
        he = mat * (.62 + .38 * min(1, sang.get(p, 0) / 12)) * (.96 + bam(p[0] * 3 + p[1], p[2]) / 1200)
        return tuple(min(255, int((c >> d & 255) * he)) for d in (16, 8, 0))

    def hien(x, y, z):
        n = ten.get((x, y, z))
        if n in (None, "barrier"):
            return None
        return None if vanh(x - NUA, z - NUA) >= 44 and x + z - 2 * NUA > 8 and y > 9 - 4 else n

    for x in range(2 * NUA + 1):
        for z in range(2 * NUA + 1):
            for y in range(CAO):
                n = hien(x, y, z)
                if not n:
                    continue
                X, Y = (x - z + 2 * NUA + 1) * k + k, (x + z) * k // 2 + (CAO - y) * k - k
                if hien(x, y + 1, z) in (None, "end_rod"):
                    but.polygon([(X, Y), (X + k, Y + k // 2), (X, Y + k), (X - k, Y + k // 2)], to(n, (x, y + 1, z), 1.08))
                if hien(x, y, z + 1) in (None, "water"):
                    but.polygon([(X - k, Y + k // 2), (X, Y + k), (X, Y + 2 * k), (X - k, Y + k // 2 + k)], to(n, (x, y, z + 1), .82))
                if hien(x + 1, y, z) in (None, "water"):
                    but.polygon([(X + k, Y + k // 2), (X, Y + k), (X, Y + 2 * k), (X + k, Y + k // 2 + k)], to(n, (x + 1, y, z), .66))
    anh.save(duong)


def mat_bang(ten, duong, k=8):
    """Nhìn thẳng từ trên, bỏ mọi thứ cao quá tám khối tính từ chỗ thấp nhất của sàn."""
    c = 2 * NUA + 1
    anh = Image.new("RGB", (c * k, c * k), 0x14101a)
    but = ImageDraw.Draw(anh)
    for x in range(c):
        for z in range(c):
            y = next((y for y in range(16, -1, -1) if ten.get((x, y, z), "barrier") != "barrier"), None)
            if y is not None:
                n, m = ten[x, y, z], .55 + y * .05
                mau = MAU[BAC.get(n, n)]
                but.rectangle([x * k, z * k, x * k + k - 1, z * k + k - 1], tuple(min(255, int((mau >> d & 255) * m)) for d in (16, 8, 0)))
    anh.save(duong)
