"""Hàm chung để dựng công trình 2.0 bằng Python, bọc quanh tools/litematic/build.py. Người viết mat_bang/<mã>.py chỉ cần tệp này và mẫu mat_bang/o01.py.

Quy ước một mặt bằng:
  BIEN_THE = [7 dict tham số]            tham số phải ĐỔI DÁNG nhìn từ xa, không chỉ đổi cỡ; trùng khít "tham_so" trong JSON
  def dung(ts, vung, r) -> Khuon         r là random.Random(<mã công trình>); mọi thứ ngẫu nhiên lấy từ r hoặc k.hat(...)
                                         (trả danh sách Khuon vẽ chung một hệ toạ độ cũng được, chúng được gộp lại rồi cắt như thường)
Toạ độ tự do (âm cũng được), nên lấy tâm là (0, y, 0). y = 0 là LỚP MẶT ĐẤT: khuôn đặt xuống thì lớp này thay lớp cỏ, người đi trên y = 1.
Công trình ăn sâu xuống đất thì vẽ tiếp xuống y âm; lam.py tự ghi "chim" (số lớp nằm dưới mặt đất) vào JSON.
Lớp thấp nhất phải ở y = 0 hoặc sâu hơn: game đặt đáy khuôn sát đất, nên bệ treo mà không vẽ gì ở y = 0 thì cả bệ rơi xuống đất.

Ba luật dễ quên:
  1. Ô không vẽ gì sẽ giữ nguyên đất đá của thế giới. Ruột phòng, lối đi, sân phải khoét bằng k.khoet(...) để ghi không khí THẬT vào khuôn.
  2. Vẽ sau đè vẽ trước, như sơn. Thứ tự hay dùng: khối đặc -> khoét phòng -> làm cũ -> cầu thang, đèn, rương, mốc (đồ mảnh vẽ sau cùng).
  3. Game không tự nối hàng rào, tường thấp, góc cầu thang cho khuôn ghép: k.chot() lo việc đó (lam.py gọi sẵn).
Khối cao quá 48 hay rộng quá 48 thì cứ vẽ liền một khuôn: lam.py tự cắt thành tối đa 9 mảnh và đặt ô nối."""
import collections
import heapq
import math
import pathlib
import sys

sys.dont_write_bytecode = True
GOC = pathlib.Path(__file__).resolve().parents[3]
if str(GOC / "tools/litematic") not in sys.path:
    sys.path.insert(0, str(GOC / "tools/litematic"))
from build import HUONG, NGUOC, PHAI, Build, Int, Loi, doc_nbt, ghep, luu_nbt, ngan, tach  # noqa: E402

CANH_MANH, SO_MANH, SO_BE = 48, 9, 40
NGANG = ("north", "east", "south", "west")
LOAI_MOC = ("be", "ruong", "cua", "bia")
KHI = ("minecraft:air", {})

# ---------------------------------------------------------------- bảng khối
# Vai trộn (tuong, san, mai, den, trang_tri): "khối trọng_số, ..." 3 tới 5 khối. Vai đơn: cot (cột, viền), bac (cầu thang), phien (nửa khối),
# rao (tường thấp), song (chấn song), sang (khối sáng chìm trong tường, nền), nhan (khối nhấn, bệ). Không dùng khối rơi (cát, sỏi), khối tan, khối cháy lan.
BANG = {
    "bai_trieu": dict(tuong="mud_bricks 6, packed_mud 3, stone_bricks 2, mossy_stone_bricks 2", san="packed_mud 5, mud_bricks 3, mossy_cobblestone 1, stone 1",
                      mai="spruce_planks 4, stripped_spruce_wood 2, dark_oak_planks 1", den="lantern 5, waxed_weathered_copper_lantern 2, waxed_oxidized_copper_lantern 1",
                      trang_tri="mossy_cobblestone_wall 3, hay_block 2, moss_block 2, bone_block 1", cot="stripped_spruce_log", bac="mud_brick_stairs", phien="mud_brick_slab",
                      rao="mud_brick_wall", song="iron_bars", sang="sea_lantern", nhan="chiseled_stone_bricks"),
    "bien_sau": dict(tuong="prismarine_bricks 5, prismarine 3, dark_prismarine 2", san="dark_prismarine 4, prismarine_bricks 3, prismarine 2, dead_tube_coral_block 1",
                     mai="dark_prismarine 5, waxed_oxidized_cut_copper 3, prismarine_bricks 1", den="waxed_oxidized_copper_lantern 4, soul_lantern 2, lantern 1",
                     trang_tri="dead_brain_coral_block 2, dead_bubble_coral_block 2, prismarine_wall 3, wet_sponge 1", cot="quartz_pillar", bac="prismarine_brick_stairs",
                     phien="prismarine_brick_slab", rao="prismarine_wall", song="waxed_oxidized_copper_bars", sang="sea_lantern", nhan="waxed_oxidized_chiseled_copper"),
    "long_dat": dict(tuong="deepslate_bricks 5, cobbled_deepslate 3, cracked_deepslate_bricks 2, tuff_bricks 2", san="deepslate_tiles 4, cracked_deepslate_tiles 2, polished_deepslate 2, tuff 1",
                     mai="deepslate_tiles 5, cracked_deepslate_tiles 2, tuff_bricks 2", den="lantern 4, waxed_copper_lantern 2, soul_lantern 1",
                     trang_tri="cobbled_deepslate_wall 3, amethyst_block 2, raw_copper_block 1, tuff_wall 2", cot="polished_basalt", bac="deepslate_brick_stairs",
                     phien="deepslate_brick_slab", rao="deepslate_brick_wall", song="iron_bars", sang="ochre_froglight", nhan="chiseled_deepslate"),
    "nether": dict(tuong="polished_blackstone_bricks 5, blackstone 3, cracked_polished_blackstone_bricks 2, gilded_blackstone 1", san="polished_blackstone 4, blackstone 3, basalt 2, smooth_basalt 1",
                   mai="nether_bricks 5, red_nether_bricks 3, cracked_nether_bricks 2", den="soul_lantern 4, lantern 3, waxed_copper_lantern 1",
                   trang_tri="nether_brick_wall 3, bone_block 2, nether_wart_block 1, polished_blackstone_wall 2", cot="polished_basalt", bac="polished_blackstone_brick_stairs",
                   phien="polished_blackstone_brick_slab", rao="polished_blackstone_brick_wall", song="nether_brick_fence", sang="shroomlight", nhan="chiseled_polished_blackstone"),
    "nui_bang": dict(tuong="snow_bricks 6, snow_block 2, polished_diorite 2, packed_ice_bricks 1", san="polished_andesite 4, stone_bricks 4, cobblestone 2, packed_ice 1",
                     mai="spruce_planks 6, stripped_spruce_wood 2, snow_block 1", den="soul_lantern 4, lantern 3, waxed_exposed_copper_lantern 1",
                     trang_tri="packed_ice 3, snow_brick_wall 2, blue_ice 1, spruce_fence 2", cot="spruce_log", bac="stone_brick_stairs", phien="stone_brick_slab",
                     rao="stone_brick_wall", song="iron_bars", sang="pearlescent_froglight", nhan="chiseled_packed_ice"),
    "phe_tich": dict(tuong="stone_bricks 5, cracked_stone_bricks 3, mossy_stone_bricks 3, andesite 1", san="stone_bricks 3, cobblestone 2, mossy_cobblestone 2, polished_andesite 2",
                     mai="bricks 5, granite 2, brown_terracotta 2", den="lantern 5, soul_lantern 1, waxed_weathered_copper_lantern 1",
                     trang_tri="mossy_cobblestone_wall 3, moss_block 2, cobblestone_wall 2, bone_block 1", cot="polished_andesite", bac="stone_brick_stairs", phien="stone_brick_slab",
                     rao="stone_brick_wall", song="iron_bars", sang="glowstone", nhan="chiseled_stone_bricks"),
    "rung_dam": dict(tuong="mossy_cobblestone 4, mud_bricks 3, muddy_mangrove_roots 2, mossy_stone_bricks 2", san="moss_block 3, packed_mud 3, mossy_cobblestone 2, mangrove_planks 1",
                     mai="mangrove_planks 4, stripped_mangrove_wood 2, dark_oak_planks 2", den="lantern 4, waxed_weathered_copper_lantern 2, soul_lantern 1",
                     trang_tri="mossy_cobblestone_wall 3, brown_mushroom_block 1, mangrove_roots 2, moss_block 2", cot="mangrove_log", bac="mossy_cobblestone_stairs",
                     phien="mossy_cobblestone_slab", rao="mossy_cobblestone_wall", song="mangrove_fence", sang="verdant_froglight", nhan="chiseled_stone_bricks"),
    "sa_mac": dict(tuong="sandstone 4, smooth_sandstone 3, cut_sandstone 3, yellow_terracotta 1", san="smooth_sandstone 4, sandstone 3, cut_sandstone 2, terracotta 1",
                   mai="cut_red_sandstone 4, orange_terracotta 3, terracotta 2", den="lantern 5, waxed_copper_lantern 2, waxed_exposed_copper_lantern 1",
                   trang_tri="sandstone_wall 3, bone_block 2, red_sandstone_wall 1, hay_block 1", cot="chiseled_sandstone", bac="sandstone_stairs", phien="sandstone_slab",
                   rao="sandstone_wall", song="iron_bars", sang="ochre_froglight", nhan="chiseled_red_sandstone"),
    "san_chuong": dict(tuong="cinnabar_bricks 3, dark_oak_planks 2, polished_cinnabar 2, red_terracotta 2", san="polished_andesite 3, dark_oak_planks 3, cinnabar_bricks 1, stone_bricks 2",
                       mai="dark_oak_planks 4, brown_terracotta 2, waxed_weathered_cut_copper 3", den="waxed_copper_lantern 4, lantern 3, waxed_exposed_copper_lantern 2",
                       trang_tri="cinnabar_brick_wall 3, waxed_chiseled_copper 1, dark_oak_fence 2, red_wool 1", cot="stripped_dark_oak_log", bac="cinnabar_brick_stairs",
                       phien="cinnabar_brick_slab", rao="cinnabar_brick_wall", song="dark_oak_fence", sang="shroomlight", nhan="chiseled_cinnabar"),
    "the_end": dict(tuong="end_stone_bricks 5, end_stone 3, purpur_block 2", san="end_stone_bricks 4, purpur_block 2, end_stone 2, polished_calcite 1",
                    mai="purpur_block 5, purpur_pillar 1, magenta_terracotta 2", den="soul_lantern 4, lantern 2, waxed_oxidized_copper_lantern 1",
                    trang_tri="end_stone_brick_wall 3, amethyst_block 2, obsidian 1, crying_obsidian 1", cot="purpur_pillar", bac="end_stone_brick_stairs", phien="end_stone_brick_slab",
                    rao="end_stone_brick_wall", song="iron_bars", sang="pearlescent_froglight", nhan="chiseled_quartz_block"),
    "bau_troi": dict(tuong="polished_calcite_bricks 5, calcite 3, quartz_bricks 2, polished_diorite 1", san="polished_calcite 4, calcite 2, smooth_quartz 2, light_gray_concrete 1",
                     mai="waxed_oxidized_cut_copper 5, waxed_weathered_cut_copper 3, light_blue_terracotta 1", den="waxed_copper_lantern 3, lantern 3, soul_lantern 1",
                     trang_tri="calcite_wall 3, amethyst_block 2, white_wool 1, polished_calcite_brick_wall 2", cot="calcite_pillar", bac="polished_calcite_brick_stairs",
                     phien="polished_calcite_brick_slab", rao="polished_calcite_brick_wall", song="waxed_copper_bars", sang="sea_lantern", nhan="waxed_chiseled_copper"),
    "co_may": dict(tuong="waxed_cut_copper 3, waxed_exposed_cut_copper 3, tuff_bricks 4, bricks 1", san="polished_tuff 4, tuff_bricks 3, waxed_exposed_copper 1, waxed_copper_grate 1",
                   mai="waxed_weathered_cut_copper 4, waxed_exposed_cut_copper 3, iron_block 1", den="waxed_copper_lantern 4, waxed_exposed_copper_lantern 3, lantern 1",
                   trang_tri="tuff_brick_wall 3, waxed_chiseled_copper 2, waxed_copper_grate 2, iron_block 1", cot="chiseled_tuff_bricks", bac="tuff_brick_stairs", phien="tuff_brick_slab",
                   rao="tuff_brick_wall", song="waxed_copper_bars", sang="ochre_froglight", nhan="waxed_chiseled_copper"),
    "nghia_dia": dict(tuong="cobbled_deepslate 3, stone_bricks 3, cracked_stone_bricks 2, tuff_bricks 2", san="coarse_dirt 3, cobblestone 3, tuff 2, packed_mud 2",
                      mai="deepslate_tiles 4, gray_terracotta 2, cracked_deepslate_tiles 2", den="soul_lantern 5, lantern 2, waxed_oxidized_copper_lantern 1",
                      trang_tri="cobbled_deepslate_wall 3, bone_block 3, tuff_brick_wall 2, mossy_cobblestone_wall 1", cot="chiseled_tuff_bricks", bac="cobbled_deepslate_stairs",
                      phien="cobbled_deepslate_slab", rao="cobbled_deepslate_wall", song="iron_bars", sang="shroomlight", nhan="chiseled_tuff"),
}
# khối cùng loại nhưng cũ hơn: (nứt, rêu). Không có tên ở đây thì làm cũ chỉ mòn chứ không đổi khối.
CU = {"stone_bricks": ("cracked_stone_bricks", "mossy_stone_bricks"), "cobblestone": (None, "mossy_cobblestone"), "deepslate_bricks": ("cracked_deepslate_bricks", None),
      "deepslate_tiles": ("cracked_deepslate_tiles", None), "nether_bricks": ("cracked_nether_bricks", None), "polished_blackstone_bricks": ("cracked_polished_blackstone_bricks", None),
      "waxed_cut_copper": ("waxed_exposed_cut_copper", "waxed_weathered_cut_copper"), "waxed_exposed_cut_copper": ("waxed_weathered_cut_copper", "waxed_oxidized_cut_copper"),
      "smooth_sandstone": ("sandstone", None), "polished_calcite_bricks": ("calcite", None), "mud_bricks": ("packed_mud", None), "andesite": (None, "mossy_cobblestone")}


def _trong_so(chu):
    ra = [(m.split()[0], float(m.split()[1])) for m in chu.split(",")]
    tong = sum(v for _, v in ra)
    cong, moc = 0.0, []
    for ten, v in ra:
        cong += v / tong
        moc.append((cong, ten))
    return moc


VAI = {v: {vai: _trong_so(chu) if " " in chu else chu for vai, chu in b.items()} for v, b in BANG.items()}
VAI_THAN = ("tuong", "mai", "cot", "phien", "bac")  # vai được phép mòn khi làm cũ

# ---------------------------------------------------------------- khối đi qua được, đứng lên được, cần đỡ
ROI = ("sand", "red_sand", "gravel", "suspicious_sand", "suspicious_gravel", "anvil", "chipped_anvil", "damaged_anvil", "dragon_egg", "scaffolding")
CO_CAY = ("short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "poppy", "dandelion", "allium", "azure_bluet", "cornflower", "torchflower", "brown_mushroom", "red_mushroom",
          "crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "bush", "firefly_bush", "leaf_litter", "wildflowers", "pink_petals", "short_dry_grass",
          "tall_dry_grass", "closed_eyeblossom", "open_eyeblossom", "oak_sapling", "spruce_sapling")
HAI = ("lava", "fire", "soul_fire", "campfire", "soul_campfire", "magma_block", "cactus", "sweet_berry_bush", "wither_rose", "powder_snow", "cobweb", "sulfur_spike", "pointed_dripstone")
CO_DU_LIEU = ("chest", "trapped_chest", "barrel", "decorated_pot", "spawner", "trial_spawner", "vault", "furnace", "blast_furnace", "smoker", "hopper", "dropper", "dispenser", "crafter",
              "brewing_stand", "lectern", "chiseled_bookshelf", "bell", "beacon", "conduit", "enchanting_table", "ender_chest", "campfire", "soul_campfire", "sculk_sensor", "sculk_shrieker",
              "sculk_catalyst", "calibrated_sculk_sensor", "daylight_detector", "comparator", "jukebox", "beehive", "bee_nest", "end_gateway", "end_portal", "jigsaw", "suspicious_sand",
              "suspicious_gravel", "creaking_heart")
_NHO: dict = {}


def loai(khoi):
    """Khối này với người đi bộ là gì: trong (đi xuyên), nua (đứng ở lưng ô), dac, cao (chắn, không trèo lên được), leo, nuoc, hai."""
    ten, pr = khoi
    n = ngan(ten)
    if n in _NHO:
        return _NHO[n]
    tinh = True  # kết quả chỉ tuỳ tên, nhớ lại được
    if n in ("air", "cave_air", "rail", "lever", "redstone_wire", "glow_lichen", "light", "frogspawn", "sculk_vein", "pale_hanging_moss", "structure_void") or n in CO_CAY \
            or n.endswith(("torch", "_carpet", "_button", "_pressure_plate", "_sign", "_banner", "_rail", "_fan", "_coral")):
        ra = "trong"
    elif n in ("ladder", "vine", "cave_vines", "cave_vines_plant", "twisting_vines", "twisting_vines_plant", "weeping_vines", "weeping_vines_plant", "scaffolding"):
        ra = "leo"
    elif n in ("water", "kelp", "kelp_plant", "seagrass", "tall_seagrass", "bubble_column"):
        ra = "nuoc"
    elif n in HAI:
        ra = "hai"
    elif n.endswith("_slab"):
        ra, tinh = ("nua" if pr.get("type", "bottom") == "bottom" else "dac"), False
    elif n == "snow":
        ra, tinh = ("trong" if int(pr.get("layers", 1)) <= 2 else "nua"), False
    elif n.endswith("trapdoor"):
        ra, tinh = ("trong" if pr.get("open") == "true" else "nua" if pr.get("half", "bottom") == "bottom" else "dac"), False
    elif n.endswith("_door"):
        ra = "cao" if n == "iron_door" else "trong"
    elif n.endswith("fence_gate"):
        ra = "trong"
    elif n.endswith(("_fence", "_wall", "_bars", "_pane", "lantern", "_chain", "candle", "_skull", "_head", "lightning_rod", "amethyst_cluster", "amethyst_bud")) and n != "sea_lantern" \
            and n != "jack_o_lantern" or n in ("end_rod", "decorated_pot", "flower_pot", "bell", "lectern") or n.startswith("potted_"):
        ra = "cao"
    elif n.endswith("_bed"):
        ra = "nua"
    else:
        ra = "dac"
    if tinh:
        _NHO[n] = ra
    return ra


def cho_bam(p, khoi):
    """Ô mà khối này phải bám vào, None nếu tự đứng được."""
    ten, pr = khoi
    n = ngan(ten)
    if n in ("air", "water", "lava"):
        return None
    if n.endswith("lantern") and n not in ("sea_lantern", "jack_o_lantern"):
        return cong(p, HUONG["up" if pr.get("hanging") == "true" else "down"])
    if n == "ladder" or n.endswith(("wall_torch", "_wall_sign", "_wall_banner", "_wall_fan")):
        return cong(p, HUONG[NGUOC[pr.get("facing", "north")]])
    if n.endswith("_button") or n == "lever":
        return cong(p, HUONG[{"floor": "down", "ceiling": "up"}.get(pr.get("face", "wall"), NGUOC[pr.get("facing", "north")])])
    if n.endswith(("amethyst_cluster", "amethyst_bud")):
        return cong(p, HUONG[NGUOC[pr.get("facing", "up")]])
    if n == "pale_hanging_moss" or n == "spore_blossom":
        return cong(p, HUONG["up"])
    if n in ROI or n in CO_CAY or n in ("snow", "rail", "redstone_wire", "repeater", "comparator", "cactus", "flower_pot", "sweet_berry_bush") or n.startswith("potted_") \
            or n.endswith(("torch", "_carpet", "_pressure_plate", "candle", "_concrete_powder", "_rail", "_sign", "_banner", "_door", "_coral", "_fan")) and "hanging" not in n:
        return None if n.endswith("_door") and pr.get("half") == "upper" else cong(p, HUONG["down"])
    return None


def cong(a, b):
    return a[0] + b[0], a[1] + b[1], a[2] + b[2]


def huong_gan(dx, dz):
    """Hướng chính gần nhất của véc-tơ ngang (dx, dz)."""
    if abs(dx) >= abs(dz):
        return "east" if dx >= 0 else "west"
    return "south" if dz >= 0 else "north"


# ---------------------------------------------------------------- khuôn
class Khuon:
    def __init__(self, vung, r):
        """vung: một trong 13 vùng, quyết định bảng khối và bảng rơi. r: random.Random của công trình."""
        if vung not in VAI:
            raise Loi(f"vùng lạ {vung!r}, có: {', '.join(VAI)}")
        self.vung, self.r, self.b = vung, r, Build(vung)
        self.o = self.b.o                     # (x, y, z) -> (tên đầy đủ, thuộc tính)
        self.vai = {}                         # (x, y, z) -> vai của khối, để biết chỗ nào được làm cũ
        self.mocs = {l: [] for l in LOAI_MOC}  # điểm việc, toạ độ lúc vẽ
        self.treo = []                        # hộp cố ý lơ lửng: (thấp, cao, lý do)
        self.giu_o = set()                    # ô cấm làm cũ
        self.vun_quy = {}                     # khối sáng, kính mà don_vun() đã xoá: tên -> số, cho bộ kiểm báo lại
        self._goc = r.getrandbits(32)

    # ---- ngẫu nhiên theo chỗ
    def hat(self, *so):
        """Số trong [0; 1) chỉ tuỳ mã công trình và các số truyền vào: cùng ô luôn ra cùng số, không phụ thuộc thứ tự vẽ."""
        h = self._goc
        for v in so:
            h = ((h ^ (int(v) & 0xFFFFFFFF)) * 0x9E3779B1) & 0xFFFFFFFF
            h ^= h >> 15
            h = (h * 0x85EBCA6B) & 0xFFFFFFFF
            h ^= h >> 13
        return h / 4294967296

    def chon(self, vai, p):
        """Khối của một vai tại ô p. Sáu phần mười theo mảng cỡ 3-4 ô (vệt màu), còn lại theo từng ô (hạt lẻ), nên tường không phẳng mà cũng không nhiễu."""
        b = VAI[self.vung].get(vai)
        if b is None:
            raise Loi(f"không có vai {vai!r}, có: {', '.join(VAI[self.vung])}")
        if isinstance(b, str):
            return b
        x, y, z = p
        if self.hat(x, y, z, 1) < 0.6:
            u = self.hat((x + int(self.hat(y, z, 2) * 3)) // 4, (y + int(self.hat(x, z, 3) * 3)) // 3, (z + int(self.hat(x, y, 4) * 3)) // 4, 5)
        else:
            u = self.hat(x, y, z, 6)
        return next(ten for moc, ten in b if u < moc or moc is b[-1][0])

    # ---- đặt khối
    def dat(self, p, gi, be=None):
        """gi: tên vai ("tuong", "san"...) hoặc trạng thái khối ("oak_stairs[facing=north]"). Đè lên khối cũ."""
        p = (int(p[0]), int(p[1]), int(p[2]))
        la_vai = gi in VAI[self.vung]
        khoi = tach(self.chon(gi, p) if la_vai else gi)
        if khoi[0] == "minecraft:air":
            return self.khi(p)
        if khoi[0].endswith("_leaves"):
            khoi[1].setdefault("persistent", "true")  # không thì lá rụng dần
        self.o[p] = khoi
        self.b.be.pop(p, None)
        if be is not None:
            self.b.be[p] = be
        self.vai.pop(p, None)
        if la_vai:
            self.vai[p] = gi

    def khi(self, p):
        """Không khí ghi thật vào khuôn."""
        self.o[p] = KHI
        self.b.be.pop(p, None)
        self.vai.pop(p, None)

    def co(self, p):
        """Ô này có khối nhìn thấy được không."""
        k = self.o.get(p)
        return k is not None and k[0] != "minecraft:air"

    def dac(self, p):
        k = self.o.get(p)
        return k is not None and loai(k) == "dac"

    @staticmethod
    def o_hop(a, b):
        for x in range(min(a[0], b[0]), max(a[0], b[0]) + 1):
            for y in range(min(a[1], b[1]), max(a[1], b[1]) + 1):
                for z in range(min(a[2], b[2]), max(a[2], b[2]) + 1):
                    yield x, y, z

    def hop(self, a, b, gi):
        """Hộp đặc giữa hai góc."""
        for p in self.o_hop(a, b):
            self.dat(p, gi)

    def khoet(self, a, b):
        """Khoét rỗng một hộp (phòng, cửa, lối đi)."""
        for p in self.o_hop(a, b):
            self.khi(p)

    def phong(self, a, b, tuong="tuong", san="san", tran="mai"):
        """Phòng hộp: vỏ dày một khối, ruột là không khí thật."""
        y0, y1 = min(a[1], b[1]), max(a[1], b[1])
        for p in self.o_hop(a, b):
            canh = p[0] in (a[0], b[0]) or p[2] in (a[2], b[2])
            if p[1] == y0:
                self.dat(p, san)
            elif p[1] == y1:
                self.dat(p, tran)
            elif canh:
                self.dat(p, tuong)
            else:
                self.khi(p)

    def cot(self, x, z, y0, y1, gi="cot"):
        for y in range(y0, y1 + 1):
            self.dat((x, y, z), gi)

    def dia(self, tam, r, gi):
        """Đĩa tròn nằm ngang; r lẻ rưỡi (3.5) cho viền tròn đẹp hơn r nguyên."""
        x0, y, z0 = tam
        n = math.ceil(r)
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                if x * x + z * z <= r * r:
                    (self.khi if gi == "air" else lambda p: self.dat(p, gi))((x0 + x, y, z0 + z))

    def tru(self, tam, r, cao, gi="tuong", day=0, ruot=True):
        """Trụ tròn từ tam lên cao lớp. day > 0: chỉ vỏ dày chừng ấy; ruot=True thì ruột là không khí thật."""
        x0, y0, z0 = tam
        n = math.ceil(r)
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                d = math.hypot(x, z)
                if d > r:
                    continue
                for y in range(y0, y0 + cao):
                    if day and d <= r - day:
                        if ruot:
                            self.khi((x0 + x, y, z0 + z))
                    else:
                        self.dat((x0 + x, y, z0 + z), gi)

    def vom(self, tam, r, gi="mai", day=1.0, ruot=True, cao=1.0):
        """Nửa cầu úp trên lớp tam; cao < 1 là vòm dẹt, > 1 là vòm nhọn."""
        x0, y0, z0 = tam
        n = math.ceil(r)
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                for y in range(0, math.ceil(r * cao) + 1):
                    d = math.sqrt(x * x + z * z + (y / cao) ** 2)
                    if d <= r - day:
                        if ruot:
                            self.khi((x0 + x, y0 + y, z0 + z))
                    elif d <= r:
                        self.dat((x0 + x, y0 + y, z0 + z), gi)

    def mai_non(self, tam, r, cao, gi="mai"):
        """Chóp nón đặc trên tháp tròn."""
        for i in range(cao):
            self.dia((tam[0], tam[1] + i, tam[2]), max(0.5, r * (1 - i / cao)), gi)

    def mai_doc(self, a, b, y, truc="x", gi="mai", bac="bac"):
        """Mái hai dốc phủ hộp a..b (chỉ dùng x, z), chân mái ở lớp y, sống mái chạy theo truc. Hai đầu hồi được bịt."""
        x0, x1, z0, z1 = min(a[0], b[0]), max(a[0], b[0]), min(a[2], b[2]), max(a[2], b[2])
        d0, d1 = (z0, z1) if truc == "x" else (x0, x1)
        l0, l1 = (x0, x1) if truc == "x" else (z0, z1)
        o = (lambda l, h, d: (l, h, d)) if truc == "x" else (lambda l, h, d: (d, h, l))
        thap, cao = ("south", "north") if truc == "x" else ("east", "west")
        ten = VAI[self.vung].get(bac, bac)
        i = 0
        while d0 + i <= d1 - i:
            for l in range(l0, l1 + 1):
                if d0 + i == d1 - i:
                    self.dat(o(l, y + i, d0 + i), gi)
                    self.giu_o.add(o(l, y + i, d0 + i))  # sống mái không mòn: mất sống là cả mái lơ lửng
                else:
                    self.dat(o(l, y + i, d0 + i), f"{ten}[facing={thap},half=bottom]")
                    self.dat(o(l, y + i, d1 - i), f"{ten}[facing={cao},half=bottom]")
                    self.vai[o(l, y + i, d0 + i)] = self.vai[o(l, y + i, d1 - i)] = "bac"
                for d in range(d0 + i + 1, d1 - i):
                    if l in (l0, l1):
                        self.dat(o(l, y + i, d), "tuong")
                    elif d in (d0 + i + 1, d1 - i - 1):
                        self.dat(o(l, y + i, d), gi)  # lớp lót: bậc trên chỉ chạm bậc dưới bằng cạnh, thiếu lót thì mòn một chỗ là rời cả mảng
                    else:
                        self.khi(o(l, y + i, d))
            i += 1

    def cong_vom(self, tam, huong, rong, cao, sau):
        """Khoét cửa vòm xuyên tường: tam là ô giữa ngưỡng cửa ở mặt ngoài, đi sâu `sau` khối theo huong. Rộng lẻ cho cân."""
        dx, _, dz = HUONG[huong]
        nua = rong // 2
        for s in range(sau):
            for v in range(-nua, nua + 1):
                h = cao - (1 if abs(v) == nua and rong >= 3 else 0)
                for y in range(h):
                    self.khi((tam[0] + dx * s - dz * v, tam[1] + y, tam[2] + dz * s + dx * v))

    def thang(self, p, huong, so_bac, rong=1, bac="bac", than="tuong"):
        """Cầu thang đi lên theo huong, bậc đầu ở p; dưới mỗi bậc có thân đỡ tới lớp p, trên mỗi bậc khoét 3 ô đầu."""
        dx, _, dz = HUONG[huong]
        ten = VAI[self.vung].get(bac, bac)
        for i in range(so_bac):
            for v in range(rong):
                x, z = p[0] + dx * i - dz * v, p[2] + dz * i + dx * v
                for y in range(p[1], p[1] + i):
                    self.dat((x, y, z), than)
                self.dat((x, p[1] + i, z), f"{ten}[facing={huong},half=bottom]")
                self.khoet((x, p[1] + i + 1, z), (x, p[1] + i + 3, z))

    def thang_leo(self, p, cao, mat):
        """Thang leo từ p lên cao ô, quay mặt về mat; phía sau phải có tường đặc sẵn."""
        for i in range(cao):
            self.dat((p[0], p[1] + i, p[2]), f"ladder[facing={mat}]")

    def den(self, p, xich=0):
        """Đèn. xich = 0: đứng trên khối bên dưới. xich >= 1: treo, p là khối TRẦN, đèn nằm dưới xich - 1 mắt xích."""
        ten = self.chon("den", p)
        if not xich:
            return self.dat(p, f"{ten}[hanging=false]")
        for i in range(1, xich):
            self.dat((p[0], p[1] - i, p[2]), "iron_chain[axis=y]")
        self.dat((p[0], p[1] - xich, p[2]), f"{ten}[hanging=true]")

    def dong_vun(self, tam, r, cao, gi="tuong"):
        """Đống gạch đổ hình gò: cao ở giữa, thoai ra mép, đi bộ lên được."""
        n = math.ceil(r)
        for x in range(-n, n + 1):
            for z in range(-n, n + 1):
                h = cao * (1 - math.hypot(x, z) / r) + self.hat(tam[0] + x, tam[2] + z, 21) * 0.9 - 0.3
                for y in range(max(0, round(h))):
                    self.dat((tam[0] + x, tam[1] + y, tam[2] + z), gi)

    # ---- rương, điểm việc
    def ruong(self, p, hang, mat="south"):
        """Rương có bảng rơi của vùng. hang 1 tới 4; mat: hướng rương quay mặt ra. Ô phía trên được dọn để mở được nắp."""
        if hang not in (1, 2, 3, 4):
            raise Loi(f"hạng rương phải từ 1 tới 4, đang là {hang!r}")
        if mat not in NGANG:
            raise Loi(f"rương quay mặt về {mat!r}, phải là {', '.join(NGANG)}")
        self.dat(p, f"chest[facing={mat},type=single]", {"id": "minecraft:chest", "LootTable": f"thapdem:chests/{self.vung}/{hang}"})
        self.khi((p[0], p[1] + 1, p[2]))
        self.mocs["ruong"].append(tuple(p))

    def moc(self, ten, p):
        """Ghi điểm việc tại ô TRỐNG p (mã trong game tự dựng đèn, bia lên đó; đừng đặt khối làm dấu). Dưới p phải có khối đỡ.
        be: chỗ thắp lửa, giữ vòng, gọi quái · cua: ngưỡng cửa, đặt sát mép ngoài · bia: chỗ đọc chữ. Rương thì dùng ruong()."""
        if ten not in LOAI_MOC or ten == "ruong":
            raise Loi(f"loại mốc {ten!r} không dùng được, có: be, cua, bia (rương thì gọi ruong)")
        p = tuple(int(v) for v in p)
        self.khoet(p, (p[0], p[1] + 1, p[2]))
        self.mocs[ten].append(p)

    def co_y_treo(self, a, b, ly_do):
        """Báo cho bộ kiểm: khối trong hộp này lơ lửng là cố ý (đảo bay, bệ treo). Nói lý do."""
        self.treo.append((tuple(map(min, a, b)), tuple(map(max, a, b)), ly_do))

    def giu(self, a, b):
        """Cấm làm cũ trong hộp này."""
        self.giu_o.update(self.o_hop(a, b))

    # ---- làm cũ
    def lam_cu(self, huong, muc=0.5, reu=0.5):
        """Làm cũ có hướng. huong ("west", hay ("west", "north")): phía mưa gió quất vào, mép ở phía ấy mòn, vỡ trước; chân tường phía khuất mọc rêu.
        muc 0..1: mức mòn; reu 0..1: mức rêu. Chỉ chạm khối đặt bằng vai, chừa ô đang đỡ đèn, thang, rương, mốc. Gọi TRƯỚC khi đặt đồ mảnh."""
        gio = {huong} if isinstance(huong, str) else set(huong)
        khuat = {NGUOC[h] for h in gio}
        chua = set(self.giu_o)
        for p, k in self.o.items():
            q = cho_bam(p, k)
            if q:
                chua.add(q)
        for ds in self.mocs.values():
            chua.update((x, y - 1, z) for x, y, z in ds)
        thap = min(p[1] for p in self.o)
        ten_phien, ten_bac = VAI[self.vung]["phien"], VAI[self.vung]["bac"]
        for p in sorted((p for p, v in self.vai.items() if v in VAI_THAN), key=lambda p: (-p[1], p[0], p[2])):
            if p in chua or p[1] <= thap or self.co((p[0], p[1] + 1, p[2])):
                continue
            ho = [h for h in NGANG if not self.co(cong(p, HUONG[h]))]
            if not ho:
                continue
            nang = muc * (0.18 * len(ho) + (0.35 if gio & set(ho) else 0))
            mang = self.hat(p[0] // 4, p[1] // 5, p[2] // 4, 31)  # mòn thành mảng, không rỗ đều
            u = self.hat(*p, 32) * 0.6 + mang * 0.4
            if u < nang * 0.75:
                self.khi(p)
            elif u < nang and self.vai[p] in ("tuong", "mai", "cot"):
                mat = next((h for h in NGANG if h in ho and h in gio), ho[0])
                self.o[p] = tach(f"{ten_bac}[facing={NGUOC[mat]},half=bottom]" if len(ho) == 1 else f"{ten_phien}[type=bottom]")
        for p, v in sorted(self.vai.items()):
            doi = CU.get(ngan(self.o[p][0])) if v in ("tuong", "san", "mai") else None
            if not doi:
                continue
            ho = {h for h in NGANG if not self.co(cong(p, HUONG[h]))}
            am = reu * (0.55 if ho & khuat else 0.2) * max(0.15, 1 - (p[1] - thap) / 10)
            u = self.hat(p[0] // 3, p[1] // 2, p[2] // 3, 41) * 0.5 + self.hat(*p, 42) * 0.5
            if doi[1] and u < am:
                self.o[p] = tach(doi[1])
            elif doi[0] and ho & gio and self.hat(*p, 43) < muc * 0.45:
                self.o[p] = tach(doi[0])
        self.don_vun()

    def cum_roi(self):
        """Các cụm khối không nối (theo mặt) xuống đất, tính cả cụm cố ý treo. Chạm đất là từ y = 0 trở xuống và kề một ô khuôn không ghi
        (ô ấy còn nguyên đất đá); đảo giữa hố đã khoét thì vẫn là lơ lửng."""
        dat = min(0, max(p[1] for p in self.o))
        ke_dat = lambda p: p[1] <= dat and any(cong(p, h) not in self.o for h in HUONG.values())
        # đồ bám (đèn, nến, hoa) không đỡ được khối khác nên không tính là chỗ nối; xích, hàng rào thì có
        chua = {p for p, k in self.o.items() if loai(k) not in ("trong", "nuoc", "leo") and (loai(k) == "dac" or cho_bam(p, k) is None)}
        ra = []
        while chua:
            g = chua.pop()
            cum, hang, cham = [g], [g], ke_dat(g)
            while hang:
                x, y, z = hang.pop()
                for q in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
                    if q in chua:
                        chua.discard(q)
                        cum.append(q)
                        hang.append(q)
                        cham = cham or ke_dat(q)
            if not cham:
                ra.append(sorted(cum))
        return sorted(ra)

    def la_treo(self, p):
        return any(all(a[i] <= p[i] <= b[i] for i in range(3)) for a, b, _ in self.treo)

    def don_vun(self, toi_da=40):
        """Bỏ mảnh vụn lơ lửng (cụm nhỏ do làm cũ, cung sập để lại). Cụm lớn hơn toi_da để nguyên cho bộ kiểm báo."""
        for cum in self.cum_roi():
            if len(cum) <= toi_da and not any(self.la_treo(p) for p in cum):
                for p in cum:
                    n = ngan(self.o[p][0])
                    if n.endswith(("light", "glowstone", "sea_lantern", "jack_o_lantern", "glass", "glass_pane")):
                        self.vun_quy[n] = self.vun_quy.get(n, 0) + 1
                    self.khi(p)

    # ---- chốt
    def chot(self):
        """Tính thuộc tính nối cho hàng rào, tường thấp, chấn song, kính tấm và góc cầu thang: khuôn ghép được game dán nguyên xi, không tự nối."""
        for p, (ten, pr) in list(self.o.items()):
            n = ngan(ten)
            if n.endswith("_stairs") and pr.get("facing", "north") not in NGANG:
                raise Loi(f"cầu thang ở {p} quay mặt về {pr['facing']!r}, phải là {', '.join(NGANG)}")
            if n.endswith("_stairs") and "shape" not in pr:
                self.o[p] = (ten, {"half": "bottom", **pr, "shape": self._goc_bac(p, pr)})
            elif n.endswith(("_fence", "_wall", "_bars", "_pane")) or n == "glass_pane":
                noi = {h: self._noi(n, cong(p, HUONG[h]), h) for h in NGANG}
                if n.endswith("_wall"):
                    tren = self.o.get((p[0], p[1] + 1, p[2]), KHI)
                    de = loai(tren) in ("dac", "nua") or ngan(tren[0]).endswith("_wall")
                    thang = [h for h in NGANG if noi[h]] in (["north", "south"], ["east", "west"])
                    self.o[p] = (ten, {**{h: ("tall" if de else "low") if noi[h] else "none" for h in NGANG}, "up": "false" if thang and tren[0] == "minecraft:air" else "true"})
                else:
                    self.o[p] = (ten, {h: "true" if noi[h] else "false" for h in NGANG})
        return self

    def _noi(self, n, q, h):
        k = self.o.get(q)
        if k is None:
            return False
        m = ngan(k[0])
        if m.endswith("fence_gate"):
            return not n.endswith(("_bars", "_pane"))
        if n.endswith("_fence"):
            if m.endswith("_fence"):
                return (n == "nether_brick_fence") == (m == "nether_brick_fence")
        elif m.endswith(("_wall", "_bars", "_pane")):
            return True
        if m.endswith("_stairs"):
            return k[1].get("facing") == NGUOC[h]
        return loai(k) == "dac" and not m.endswith(("_leaves", "_slab", "chest", "_trapdoor"))

    def _goc_bac(self, p, pr):
        f, nua = pr.get("facing", "north"), pr.get("half", "bottom")

        def bac(h):
            k = self.o.get(cong(p, HUONG[h]))
            return k[1].get("facing", "north") if k and k[0].endswith("_stairs") and k[1].get("half", "bottom") == nua else None

        ngang = lambda a: (a in ("north", "south")) != (f in ("north", "south"))
        trai = NGUOC[PHAI[f]]
        sau, truoc = bac(f), bac(NGUOC[f])
        if sau and ngang(sau) and bac(NGUOC[sau]) != f:
            return "outer_left" if sau == trai else "outer_right"
        if truoc and ngang(truoc) and bac(truoc) != f:
            return "inner_left" if truoc == trai else "inner_right"
        return "straight"

    # ---- số đo
    def goc(self):
        """(góc nhỏ nhất, cỡ) của khuôn, tính cả ô không khí đã ghi."""
        lo = tuple(min(p[i] for p in self.o) for i in range(3))
        return lo, tuple(max(p[i] for p in self.o) - lo[i] + 1 for i in range(3))

    def moc_ra(self):
        """Điểm việc theo toạ độ tính từ góc nhỏ nhất: đúng thứ KieuViec.Cho.moc đọc."""
        lo, _ = self.goc()
        return {l: [[p[i] - lo[i] for i in range(3)] for p in ds] for l, ds in self.mocs.items() if ds}


# ---------------------------------------------------------------- đi bộ
class DiBo:
    """Người chơi đi, nhảy một khối, rơi tối đa ba khối, leo thang, bơi. Chỉ bước vào ô khuôn đã GHI: ô bỏ trống sẽ là đất đá của thế giới."""

    def __init__(self, o):
        self.o = o

    def l(self, p):
        k = self.o.get(p)
        return "dat" if k is None else loai(k)

    def dung(self, p):
        """Độ cao chân nếu đứng được với chân ở ô p, None nếu không."""
        c, dau = self.l(p), self.l(cong(p, (0, 1, 0)))
        if c not in ("trong", "nua", "leo", "nuoc") or dau not in ("trong", "leo", "nuoc"):
            return None
        if c == "nua":
            return p[1] + 0.5 if self.l(cong(p, (0, 2, 0))) in ("trong", "leo", "nuoc") else None
        return float(p[1]) if c in ("leo", "nuoc") or self.l(cong(p, (0, -1, 0))) == "dac" and ngan(self.o[cong(p, (0, -1, 0))][0]) != "chest" else None

    def ke(self, p):
        """Các ô bước tới được từ p trong một bước: [(ô, có phải leo thang, bơi thẳng đứng không)]."""
        ra, h = [], self.dung(p)
        nhay = self.l(cong(p, (0, 2, 0))) in ("trong", "leo", "nuoc")  # có chỗ cho đầu thì mới nhảy lên được
        for n in NGANG:
            q = cong(p, HUONG[n])
            ra.append(q)
            if nhay:
                ra.append(cong(q, (0, 1, 0)))
            for s in range(1, 4):
                if self.l(cong(q, (0, 2 - s, 0))) not in ("trong", "leo", "nuoc") or self.l(cong(q, (0, 1 - s, 0))) not in ("trong", "leo", "nuoc"):
                    break
                ra.append(cong(q, (0, -s, 0)))
        if self.l(p) in ("leo", "nuoc"):
            ra += [cong(p, (0, 1, 0)), cong(p, (0, -1, 0))]
        if self.l(cong(p, (0, -1, 0))) in ("leo", "nuoc"):
            ra.append(cong(p, (0, -1, 0)))
        return [q for q in ra for hq in [self.dung(q)] if hq is not None and hq - h <= 1.0]

    def toi(self, dau):
        thay, hang = set(), collections.deque(p for p in dau if self.dung(p) is not None)
        thay.update(hang)
        while hang:
            for q in self.ke(hang.popleft()):
                if q not in thay:
                    thay.add(q)
                    hang.append(q)
        return thay

    def ve(self, thay, cua):
        """Giây đi bộ từ mỗi ô trong thay ra cửa gần nhất; ô không có mặt là hố một chiều, xuống rồi không lên được."""
        nguoc = collections.defaultdict(list)
        for p in thay:
            for q in self.ke(p):
                dung = (p[0], p[2]) == (q[0], q[2])
                nguoc[q].append((p, 1 / 2.35 if dung else 1 / 4.3 + (0.25 if q[1] > p[1] else 0)))
        giay = {c: 0.0 for c in cua if c in thay}
        hang = [(0.0, c) for c in giay]
        while hang:
            t, q = heapq.heappop(hang)
            if t > giay[q]:
                continue
            for p, them in nguoc[q]:
                if t + them < giay.get(p, math.inf):
                    giay[p] = t + them
                    heapq.heappush(hang, (t + them, p))
        return giay

    def loi_ra(self, thay, cua, co, chim=0):
        """Các ô coi là đã ra ngoài: cửa, hoặc mép khuôn ở ngang mặt đất (hầm trổ ra sườn)."""
        return [*cua, *(p for p in thay if abs(p[1] - chim - 1) <= 1 and (p[0] in (0, co[0] - 1) or p[2] in (0, co[2] - 1)))]


def giay_thoat(o, moc, co, chim=0):
    """Hạn chạy thoát của kiểu "hiem", giây: đường đi bộ thật từ chỗ ấn ra cửa nhân rưỡi, cộng 20 giây để tìm đường và lách quái, không dưới 60.
    Chỗ ấn chọn y như ViecHiem.trongCung: bệ hoặc nóc rương nào xa cửa gần nhất của nó nhất."""
    cua = [tuple(p) for p in moc["cua"]]
    ung = [tuple(p) for p in moc.get("be", ())] + [(p[0], p[1] + 1, p[2]) for p in moc.get("ruong", ())]
    an = max(ung, key=lambda u: min(sum((a - b) ** 2 for a, b in zip(u, c)) for c in cua))
    di = DiBo(o)
    thay = di.toi(cua)
    giay = di.ve(thay, cua)
    gan = [t for p, t in giay.items() if max(abs(p[i] - an[i]) for i in range(3)) <= 2]
    return max(60, 5 * math.ceil((min(gan, default=0) * 1.5 + 20) / 5))


# ---------------------------------------------------------------- ô nối, cắt mảnh, ghi
def jigsaw(k, p, huong, pool, ten, dich, sau="minecraft:air", uu=0):
    """Ô nối. huong là <mặt trước>_<mặt trên>: "east_up", "up_north". Hai ô nối nhau khi dich của ô cha bằng ten của ô con và hai mặt trước quay vào nhau."""
    b = k.b if isinstance(k, Khuon) else k
    b.o[tuple(p)] = tach(f"jigsaw[orientation={huong}]")
    b.be[tuple(p)] = {"id": "minecraft:jigsaw", "joint": "aligned", "name": ten, "target": dich, "pool": pool, "final_state": sau,
                      "placement_priority": Int(uu), "selection_priority": Int(uu)}


def cat(k, ma):
    """Khuôn -> [Build], mảnh 0 là mảnh bắt đầu. Trong 48 khối mỗi cạnh thì một mảnh; lớn hơn thì cắt đều, nối bằng ô jigsaw ẩn trong tường, nền
    (khi dán xong trở lại đúng khối cũ). Pool của mảnh n (n >= 1) tên thapdem:<mã>/<n>, mỗi pool một phần tử thapdem:<mã>/<n>."""
    lo, co = k.goc()
    so = [math.ceil(c / CANH_MANH) for c in co]
    if so == [1, 1, 1]:
        return [k.b]
    if so[0] * so[1] * so[2] > SO_MANH:
        raise Loi(f"công trình cỡ {co} cần {so[0] * so[1] * so[2]} mảnh, trần là {SO_MANH}: thu nhỏ lại")
    canh = [math.ceil(co[i] / so[i]) for i in range(3)]
    manh = {}
    for p in k.o:
        i = tuple((p[j] - lo[j]) // canh[j] for j in range(3))
        m = manh.setdefault(i, Build(f"{ma}_{i}"))
        m.o[p] = k.o[p]
        if p in k.b.be:
            m.be[p] = k.b.be[p]
    dau = min(manh, key=lambda i: (i[1], sum((2 * i[j] + 1 - so[j]) ** 2 for j in (0, 2)), i))
    thu, xong = [dau], {dau: 0}
    for i in thu:
        for ten_h in ("up", "down", *NGANG):
            n = cong(i, HUONG[ten_h])
            if n not in manh or n in xong:
                continue
            dung = [p for p in manh[i].o if _nguyen(manh[i], p) and _nguyen(manh[n], cong(p, HUONG[ten_h]))]
            if not dung:
                continue
            p = min(dung, key=lambda p: (p[1], abs(p[0]) + abs(p[2]), p))
            q = cong(p, HUONG[ten_h])
            xong[n] = len(thu)
            thu.append(n)
            tren = "north" if ten_h in ("up", "down") else "up"
            jigsaw(manh[i], p, f"{ten_h}_{tren}", f"thapdem:{ma}/{xong[n]}", f"thapdem:{ma}/cha{xong[n]}", f"thapdem:{ma}/n{xong[n]}", _sau(manh[i].o[p]))
            jigsaw(manh[n], q, f"{NGUOC[ten_h]}_{tren}", "minecraft:empty", f"thapdem:{ma}/n{xong[n]}", "minecraft:empty", _sau(manh[n].o[q]))
    if len(thu) < len(manh):
        raise Loi(f"{len(manh) - len(thu)} mảnh không chạm khối đặc nào của mảnh bên: cho nền hoặc tường chạy liền qua chỗ cắt")
    return [manh[i] for i in thu]


def chim(ds_manh):
    """Mảnh bắt đầu ăn xuống dưới lớp mặt đất y = 0 mấy lớp. Game canh độ cao theo riêng mảnh này, nên hầm nằm ở mảnh khác không tính vào đây."""
    return -min(p[1] for p in ds_manh[0].o)


def _nguyen(b, p):
    return p in b.o and p not in b.be and loai(b.o[p]) == "dac" and ngan(b.o[p][0]) != "jigsaw"


def _sau(khoi):
    ten, pr = khoi
    return ten + ("[" + ",".join(f"{a}={v}" for a, v in sorted(pr.items())) + "]" if pr else "")


def ten_tep(ma, so_manh):
    """Đường dẫn các tệp .nbt của một công trình, đúng thứ tự mảnh."""
    g = GOC / "mod/res/data/thapdem/structure"
    return [g / f"{ma}.nbt"] if so_manh == 1 else [g / ma / f"{i}.nbt" for i in range(so_manh)]


def nap_mat_bang(ma):
    """Nạp mat_bang/<mã>.py và kiểm quy ước."""
    import importlib.util
    f = GOC / f"tools/v2/congtrinh/mat_bang/{ma}.py"
    if not f.exists():
        raise Loi(f"chưa có {f.relative_to(GOC).as_posix()}")
    sys.modules.setdefault("nen", sys.modules[__name__])  # mặt bằng viết `from nen import ...` nhận đúng bản đang chạy
    if str(f.parents[1]) not in sys.path:
        sys.path.insert(0, str(f.parents[1]))
    spec = importlib.util.spec_from_file_location("mat_bang_" + ma, f)
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    if len(getattr(m, "BIEN_THE", ())) != 7 or not callable(getattr(m, "dung", None)):
        raise Loi(f"{ma}: cần BIEN_THE gồm đúng 7 bộ tham số và hàm dung(ts, vung, r)")
    if len({repr(sorted(t.items())) for t in m.BIEN_THE}) < 7:
        raise Loi(f"{ma}: có hai biến thể trùng hết tham số")
    return m


def gop(ds):
    """Gộp các khuôn vẽ chung một hệ toạ độ thành một. Hai khuôn cùng vẽ khối vào một ô là lỗi; không khí nhường khối."""
    k = ds[0]
    for m in ds[1:]:
        for p, khoi in m.o.items():
            if khoi == KHI:
                k.o.setdefault(p, khoi)
                continue
            if k.co(p):
                raise Loi(f"hai mảnh cùng vẽ ô {p}: {ghep(*k.o[p])} và {ghep(*khoi)}")
            k.o[p] = khoi
            if p in m.b.be:
                k.b.be[p] = m.b.be[p]
        for l, d in m.mocs.items():
            k.mocs[l] += d
        k.treo += m.treo
        for n, v in m.vun_quy.items():
            k.vun_quy[n] = k.vun_quy.get(n, 0) + v
    return k


def loi_ma(x):
    """Một dòng cho lỗi bất kỳ lúc dựng: lỗi lập trình thì kèm tệp và dòng, ưu tiên dòng nằm trong mat_bang."""
    if isinstance(x, Loi):
        return str(x)
    import traceback
    ds = traceback.extract_tb(x.__traceback__)
    f = next((f for f in reversed(ds) if "mat_bang" in f.filename), ds[-1])
    return f"{type(x).__name__}: {x} ({pathlib.Path(f.filename).name} dòng {f.lineno})"


def dung_mot(m, ma, o):
    """Dựng một công trình từ mô-đun mặt bằng m và JSON o của nó -> Khuon đã chốt."""
    import random
    if o["bien_the"] not in range(1, 8) or ma != f"{o['mat_bang']}_{o['bien_the']}":
        raise Loi(f"{ma}: mat_bang {o['mat_bang']!r}, bien_the {o['bien_the']!r} trong JSON không khớp tên tệp")
    if o["tham_so"] != m.BIEN_THE[o["bien_the"] - 1]:
        raise Loi(f"{ma}: tham_so trong JSON khác BIEN_THE[{o['bien_the'] - 1}] của mặt bằng; hai chỗ phải y hệt")
    k = m.dung(dict(o["tham_so"]), o["vung"], random.Random(ma))
    if isinstance(k, (list, tuple)):
        k = gop(k)
    if not isinstance(k, Khuon):
        raise Loi(f"{ma}: dung() phải trả Khuon (lớn hơn 48 khối cũng vẽ một khuôn, lam.py tự cắt)")
    if not k.o or k.goc()[0][1] > 0:
        raise Loi(f"{ma}: không có gì ở lớp mặt đất y = 0 nên cả công trình sẽ rơi sát đất: vẽ nền, chân cột hoặc ghi không khí ở y = 0")
    return k.chot()
