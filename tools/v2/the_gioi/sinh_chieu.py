"""Sinh hai chiều của bản 2.0: `thapdem:san` (trống, dựng sân đấu) và `thapdem:mien` (Miền Thắp Đêm, 13 vùng).
  python -I -X utf8 tools/v2/the_gioi/sinh_chieu.py [--ra <thư mục data>]      mặc định mod/res/data; chạy lại ra byte giống hệt

VĨNH VIỄN, KHÔNG ĐỔI SAU KHI PHÁT HÀNH (đã ghi vào từng chunk trên đĩa; đổi là mất đất, mất chỗ ở, công trình mồ côi):
  - tên chiều `thapdem:san`, `thapdem:mien`;
  - tên 13 quần xã `thapdem:<vùng>` trong VUNG và quần xã nền của sân `thapdem:san`.
Cũng không nên đổi sau khi mở cửa: KHI_HAU, CO_NHIET, CO_AM, độ cao, mặt đất. Đất đã sinh giữ nguyên, đất mới theo số mới, chỗ giáp sẽ đứt gãy.
Đổi được lúc nào cũng xong: màu, nhạc, hạt, thú, quái.

Vài lựa chọn cần biết trước khi sửa:
  - Kiểu chiều riêng, không mượn `minecraft:overworld`: các mod chèn quần xã, mod công trình nhận chiều qua kiểu ấy và sẽ lọt vào miền.
  - Không cho quần xã nào vào thẻ chung (`#minecraft:is_overworld`...), cùng lý do.
  - Địa hình mượn hàm mật độ của overworld; chỉ hai trục nóng lạnh, khô ẩm được dồn hẹp lại cho 13 vùng nằm gần nhau. Hai trục này không ảnh hưởng độ cao.
  - Thứ tự cây cối, quặng của mọi quần xã phải theo CÙNG một dãy (BUOC). Hai quần xã trái thứ tự nhau là game ném lỗi lúc bật server.
"""
import json
import pathlib
import sys

GOC = pathlib.Path(__file__).resolve().parents[3]
NS = "thapdem"
VUNG = ["bai_trieu", "bien_sau", "long_dat", "nether", "nui_bang", "phe_tich", "rung_dam", "sa_mac", "san_chuong", "the_end", "bau_troi", "co_may", "nghia_dia"]


def mc(s):
    return s if ":" in s else "minecraft:" + s


# ---------------------------------------------------------------- khí hậu: vùng nào ở đâu

CO_NHIET, CO_AM = 0.75, 0.5        # gốc là 0.25 cả hai; lớn hơn thì vùng nhỏ và gần nhau hơn
BIEN, BO = -0.26, -0.12            # lục địa: dưới BIEN là Biển Sâu, BIEN tới BO là Bãi Triều, trên BO là đất liền
NUI = -0.375                       # xói mòn: dưới mức này là núi cao, thuộc Bầu Trời
T1, T2, T3 = -0.24, -0.02, 0.24      # nhiệt: rét | mát | ấm | nóng
TRON = [-1.0, 1.0]


def diem(luc_dia=TRON, xoi_mon=TRON, nhiet=TRON, am=TRON):
    return {"temperature": nhiet, "humidity": am, "continentalness": luc_dia, "erosion": xoi_mon, "weirdness": TRON, "depth": TRON, "offset": 0.0}


def dat(t0, t1, h0, h1):
    return [diem([BO, 1.0], [NUI, 1.0], [t0, t1], [h0, h1])]


KHI_HAU = {
    "bien_sau": [diem([-1.0, BIEN])],
    "bai_trieu": [diem([BIEN, BO])],
    "bau_troi": [diem([BO, 1.0], [-1.0, NUI])],
    "the_end": dat(-1.0, T1, -1.0, 0.0),
    "nui_bang": dat(-1.0, T1, 0.0, 1.0),
    "phe_tich": dat(T1, T2, -1.0, 0.0),
    "nghia_dia": dat(T1, T2, 0.0, 1.0),
    "co_may": dat(T2, T3, -1.0, -0.1),
    "san_chuong": dat(T2, T3, -0.1, 0.1),
    "long_dat": dat(T2, T3, 0.1, 1.0),
    "sa_mac": dat(T3, 1.0, -1.0, -0.1),
    "nether": dat(T3, 1.0, -0.1, 0.1),
    "rung_dam": dat(T3, 1.0, 0.1, 1.0),
}


# ---------------------------------------------------------------- cây cối, quặng

BUOC = {
    1: ["lake_lava_underground", "lake_lava_surface"],
    2: ["iceberg_packed", "iceberg_blue", "amethyst_geode", "forest_rock", "large_dripstone"],
    3: ["fossil_upper", "fossil_lower", "monster_room", "monster_room_deep"],
    4: ["blue_ice", "desert_well", "ice_spike", "ice_patch", "small_basalt_columns"],
    6: ["ore_dirt", "ore_gravel", "ore_granite_upper", "ore_granite_lower", "ore_diorite_upper", "ore_diorite_lower", "ore_andesite_upper", "ore_andesite_lower",
        "ore_tuff", "ore_coal_upper", "ore_coal_lower", "ore_iron_upper", "ore_iron_middle", "ore_iron_small", "ore_gold_extra", "ore_gold", "ore_gold_lower",
        "ore_redstone", "ore_redstone_lower", "ore_diamond", "ore_diamond_medium", "ore_diamond_large", "ore_diamond_buried", "ore_lapis", "ore_lapis_buried",
        "ore_copper", "ore_copper_large", "ore_emerald", "ore_clay", "underwater_magma", "disk_sand", "disk_clay", "disk_gravel", "disk_grass"],
    7: ["dripstone_cluster", "pointed_dripstone", "sculk_vein", "sculk_patch_deep_dark", "patch_soul_fire", "ore_magma", "ore_quartz_nether"],
    8: ["spring_water", "spring_lava", "spring_lava_frozen"],
    9: ["glow_lichen", "lush_caves_ceiling_vegetation", "cave_vines", "lush_caves_clay", "lush_caves_vegetation", "rooted_azalea_tree", "spore_blossom",
        "classic_vines_cave_feature", "crimson_fungi", "warped_fungi", "crimson_forest_vegetation", "warped_forest_vegetation", "nether_sprouts", "chorus_plant",
        "bamboo_light", "trees_mangrove", "trees_swamp", "trees_water", "trees_grove", "trees_snowy", "trees_dappled_forest", "trees_cherry", "trees_meadow", "trees_savanna",
        "mushroom_island_vegetation", "pale_garden_vegetation", "pale_moss_patch", "pale_garden_flowers", "flower_pale_garden", "flower_cherry", "flower_meadow",
        "flower_swamp", "flower_warm", "flower_default", "wildflowers_meadow", "wildflowers_birch_forest", "patch_leaf_litter", "patch_red_shrub", "patch_large_fern",
        "patch_grass_plain", "patch_grass_forest", "patch_grass_meadow", "patch_grass_savanna", "patch_grass_badlands", "patch_grass_normal", "patch_grass_taiga",
        "patch_grass_jungle", "patch_berry_common", "patch_dry_grass_desert", "patch_dry_grass_badlands", "patch_dead_bush", "patch_dead_bush_2",
        "patch_dead_bush_badlands", "patch_waterlily", "brown_mushroom_swamp", "red_mushroom_swamp", "brown_mushroom_normal", "red_mushroom_normal",
        "brown_mushroom_taiga", "red_mushroom_taiga", "patch_sugar_cane", "patch_sugar_cane_swamp", "patch_sugar_cane_desert", "patch_pumpkin", "patch_cactus_desert",
        "patch_firefly_bush_swamp", "patch_firefly_bush_near_water_swamp", "patch_firefly_bush_near_water", "seagrass_deep", "seagrass_swamp", "seagrass_warm",
        "kelp_cold", "sea_pickle"],
    10: ["freeze_top_layer"],
}
CHUNG = ("lake_lava_underground amethyst_geode monster_room monster_room_deep "
         "ore_dirt ore_gravel ore_granite_upper ore_granite_lower ore_diorite_upper ore_diorite_lower ore_andesite_upper ore_andesite_lower ore_tuff ore_coal_upper "
         "ore_coal_lower ore_iron_upper ore_iron_middle ore_iron_small ore_gold ore_gold_lower ore_redstone ore_redstone_lower ore_diamond ore_diamond_medium "
         "ore_diamond_large ore_diamond_buried ore_lapis ore_lapis_buried disk_clay spring_water spring_lava glow_lichen freeze_top_layer").split()


def buoc(them):
    """Xếp danh sách của một quần xã theo dãy chung; tên không có trong dãy là gõ sai."""
    co = set(CHUNG) | set(them.split())
    if "ore_copper_large" not in co:
        co.add("ore_copper")
    la = co - {x for ds in BUOC.values() for x in ds}
    if la:
        sys.exit("ten khong co trong BUOC: " + ", ".join(sorted(la)))
    return [[mc(x) for x in BUOC.get(i, []) if x in co] for i in range(11)]


# ---------------------------------------------------------------- thú và quái

# thân: (nhóm, nặng, ít nhất, nhiều nhất, gò). Thân khớp thân của các loài trong mod/res/dq2/quai cùng vùng để khung quái thay da được.
# gò = True: loài sinh được cả ban ngày hoặc lơ lửng giữa hang (game không đòi chỗ đứng), không gò thì chúng chiếm hết suất quái. Phí mật độ giữ mỗi
# loài thưa quanh người chơi, dù nặng bao nhiêu.
THAN = {
    "zombie": ("monster", 95, 2, 4, False), "zombie_villager": ("monster", 25, 1, 2, False), "husk": ("monster", 80, 2, 4, False),
    "skeleton": ("monster", 90, 2, 4, False), "stray": ("monster", 60, 2, 4, False), "bogged": ("monster", 50, 2, 4, False),
    "wither_skeleton": ("monster", 25, 1, 2, False), "spider": ("monster", 90, 2, 4, False), "cave_spider": ("monster", 35, 1, 3, False),
    "creeper": ("monster", 60, 1, 3, False), "enderman": ("monster", 12, 1, 2, False), "witch": ("monster", 12, 1, 1, False),
    "drowned": ("monster", 60, 1, 3, False), "slime": ("monster", 60, 1, 3, False), "creaking": ("monster", 8, 1, 1, False), "parched": ("monster", 50, 2, 4, False),
    "pillager": ("monster", 25, 1, 3, False), "ravager": ("monster", 2, 1, 1, False), "zombie_horse": ("monster", 4, 1, 1, False),
    "silverfish": ("monster", 25, 1, 3, True), "endermite": ("monster", 15, 1, 2, True), "breeze": ("monster", 6, 1, 1, True),
    "blaze": ("monster", 10, 1, 2, True), "magma_cube": ("monster", 20, 1, 2, True), "piglin": ("monster", 25, 1, 3, True),
    "zombified_piglin": ("monster", 25, 1, 3, True), "hoglin": ("monster", 8, 1, 2, True), "zoglin": ("monster", 3, 1, 1, True),
    "guardian": ("monster", 4, 1, 2, True), "ghast": ("monster", 2, 1, 1, True),
    "piglin_brute": ("monster", 2, 1, 1, True), "vindicator": ("monster", 5, 1, 2, True), "evoker": ("monster", 1, 1, 1, True),
    "illusioner": ("monster", 1, 1, 1, True), "vex": ("monster", 4, 1, 2, True), "phantom": ("monster", 4, 1, 2, True), "shulker": ("monster", 1, 1, 1, True),
    "wolf": ("creature", 8, 2, 4, False), "fox": ("creature", 8, 2, 4, False), "goat": ("creature", 8, 1, 3, False), "horse": ("creature", 6, 2, 5, False),
    "skeleton_horse": ("creature", 1, 1, 1, False), "polar_bear": ("creature", 3, 1, 2, False), "llama": ("creature", 5, 3, 5, False),
    "camel": ("creature", 3, 1, 1, False), "armadillo": ("creature", 6, 1, 3, False), "cat": ("creature", 4, 1, 2, False), "parrot": ("creature", 10, 1, 2, False),
    "panda": ("creature", 2, 1, 2, False), "frog": ("creature", 10, 2, 5, False), "turtle": ("creature", 5, 2, 5, False), "allay": ("creature", 1, 1, 1, False),
    "sniffer": ("creature", 1, 1, 1, False), "strider": ("creature", 30, 1, 2, False),
    "sheep": ("creature", 10, 2, 4, False), "cow": ("creature", 8, 2, 4, False), "chicken": ("creature", 10, 2, 4, False), "pig": ("creature", 8, 2, 4, False),
    "rabbit": ("creature", 5, 2, 3, False), "bee": ("creature", 2, 1, 3, False), "ocelot": ("creature", 3, 1, 2, False),
    "mooshroom": ("creature", 5, 2, 4, False),
    "bat": ("ambient", 10, 4, 8, False), "axolotl": ("axolotls", 10, 2, 4, False), "glow_squid": ("underground_water_creature", 10, 2, 5, False),
    "squid": ("water_creature", 6, 1, 4, False), "dolphin": ("water_creature", 3, 1, 2, False), "nautilus": ("water_creature", 3, 1, 1, False),
    "pufferfish": ("water_ambient", 8, 1, 3, False), "cod": ("water_ambient", 15, 3, 6, False), "salmon": ("water_ambient", 5, 1, 5, False),
}
NHOM = ["monster", "creature", "ambient", "axolotls", "underground_water_creature", "water_creature", "water_ambient"]
PHI = {"charge": 1.0, "energy_budget": 0.12}


def dan(ds):
    """'zombie skeleton:40' -> bảng sinh tự nhiên; số sau dấu hai chấm đè độ nặng chung."""
    nhom, phi, thay = {n: [] for n in NHOM}, {}, set()
    for x in ds.split():
        than, _, nang = x.partition(":")
        n, w, it, nhieu, go = THAN[than]
        if than in thay:
            sys.exit("trung than " + than)
        thay.add(than)
        dem = it if it == nhieu else {"type": "minecraft:uniform", "min_inclusive": it, "max_inclusive": nhieu}
        nhom[n].append({"type": mc(than), "count": dem, "weight": int(nang or w)})
        if go:
            phi[mc(than)] = PHI
    return {"argument": {"spawn_costs": {k: phi[k] for k in sorted(phi)}, "spawns_by_category": {n: v for n, v in nhom.items() if v}}, "modifier": "overlay"}


# ---------------------------------------------------------------- mặt đất

def khoi(ten, **tt):
    o = {"type": "minecraft:block", "result_state": {"id": mc(ten), "properties": tt} if tt else mc(ten)}
    return o


def neu(dk, ra):
    return {"type": "minecraft:condition", "if_true": dk, "then_run": ra}


def day(*ds):
    return ds[0] if len(ds) == 1 else {"type": "minecraft:sequence", "sequence": list(ds)}


def khong(dk):
    return {"type": "minecraft:not", "invert": dk}


def nhieu(ten, tu, den=None):
    return {"type": "minecraft:noise_threshold", "noise": mc(ten), "min_threshold": tu, "max_threshold": 1.7976931348623157e+308 if den is None else den}


def tu_y(y, theo_day=0):
    return {"type": "minecraft:y_above", "anchor": {"absolute": y}, "surface_depth_multiplier": theo_day, "add_stone_depth": False}


DOC = {"type": "minecraft:steep"}
TRAN = "minecraft:on_ceiling"
CAT = "minecraft:overworld/sand_or_sandstone_if_ceiling"
SOI = "minecraft:overworld/gravel_or_stone_if_ceiling"
CAT_DO = day(neu(TRAN, khoi("red_sandstone")), khoi("red_sand"))
DAT, CO, DAT_THO = khoi("dirt"), khoi("grass_block"), khoi("coarse_dirt")

SET_BO = neu(khong(tu_y(61)), neu(nhieu("surface", -5.0, -0.3), khoi("clay")))      # sét dưới nước: chỗ của kỳ giông

# vùng: (mặt khô, lớp dưới mặt, đáy nước sâu)
MAT = {
    "bai_trieu": (day(neu(nhieu("surface", 0.3), khoi("mud")), neu(tu_y(67, 1), CO), CAT),
                  day(neu(nhieu("surface", 0.3), khoi("mud")), neu(tu_y(67, 1), DAT), SET_BO, CAT), day(SET_BO, CAT)),
    "bien_sau": (CO, DAT, day(neu(nhieu("surface", 0.25), khoi("clay")), neu(nhieu("surface", -5.0, -0.25), CAT), SOI)),
    "long_dat": (day(neu(DOC, khoi("tuff")), neu(nhieu("surface", 0.3), CO), neu(nhieu("surface", -5.0, -0.4), khoi("tuff")), khoi("moss_block")),
                 day(neu(nhieu("surface", -5.0, -0.1), khoi("tuff")), khoi("rooted_dirt")), khoi("clay")),
    "nether": (day(neu(nhieu("patch", 0.55), DAT_THO),
                   neu(nhieu("gravel", 0.12), day(neu(nhieu("surface", -5.0, -0.35), khoi("netherrack")), khoi("crimson_nylium"))),
                   neu(nhieu("gravel", -0.12, 0.12), day(neu(nhieu("surface", 0.1), khoi("basalt", axis="y")), khoi("blackstone"))),
                   neu(nhieu("surface", 0.25), khoi("soul_soil")), khoi("warped_nylium")),
               khoi("netherrack"), khoi("blackstone")),
    "nui_bang": (day(neu(DOC, khoi("packed_ice")), neu(nhieu("surface", 0.25), CO), neu(nhieu("packed_ice", 0.45), khoi("packed_ice")), khoi("snow_block")),
                 day(neu(nhieu("surface", 0.25), DAT), khoi("snow_block")), SOI),
    "phe_tich": (day(neu(nhieu("patch", 0.6), khoi("mossy_cobblestone")), neu(nhieu("patch", -5.0, -0.7), khoi("cobblestone")),
                     neu(nhieu("surface", -5.0, -0.45), DAT_THO), CO), DAT, SOI),
    "rung_dam": (day(neu(nhieu("patch", 0.5), khoi("mycelium")), neu(khong(tu_y(65)), neu(nhieu("surface", 0.35), CAT)), neu(nhieu("surface", -5.0, -0.2), khoi("mud")), CO),
                 day(neu(khong(tu_y(65)), neu(nhieu("surface", 0.35), CAT)), neu(nhieu("surface", -5.0, -0.2), khoi("mud")), DAT), khoi("mud")),
    "sa_mac": (day(neu(nhieu("patch", 0.6), DAT_THO), neu(nhieu("patch", -5.0, -0.7), SOI), neu(nhieu("gravel", 0.2), CAT_DO), CAT),
               day(neu(nhieu("gravel", 0.2), CAT_DO), CAT), CAT),
    "san_chuong": (day(neu(nhieu("patch", 0.7), DAT_THO), CO), DAT, SOI),
    "the_end": (khoi("end_stone"), khoi("end_stone"), khoi("end_stone")),
    "bau_troi": (day(neu(tu_y(170, 2), day(neu(DOC, khoi("stone")), khoi("snow_block"))), neu(DOC, khoi("calcite")), neu(nhieu("surface", 0.4), khoi("stone")), CO),
                 day(neu(tu_y(170, 2), khoi("stone")), neu(DOC, khoi("calcite")), DAT), SOI),
    "co_may": (day(neu(nhieu("patch", 0.6), khoi("tuff")), neu(nhieu("surface", 0.35), SOI), neu(nhieu("surface", -5.0, -0.25), DAT_THO), CO),
               day(neu(nhieu("surface", 0.35), khoi("tuff")), DAT), SOI),
    "nghia_dia": (day(neu(nhieu("patch", 0.65), khoi("soul_soil")), neu(nhieu("surface", 0.35), CO), neu(nhieu("surface", -5.0, -0.35), DAT_THO), khoi("podzol")), DAT, SOI),
}
SAU = {"bai_trieu": "sandstone", "sa_mac": "sandstone", "the_end": "end_stone", "nether": "netherrack", "nui_bang": "packed_ice"}


def mat_dat():
    def rieng(v):
        tren, duoi, nuoc = MAT[v]
        ds = [neu("minecraft:on_floor", neu("minecraft:not_underwater", tren)),
              neu("minecraft:not_under_deep_water", neu("minecraft:under_floor", duoi)),
              neu("minecraft:on_floor", nuoc)]
        if v in SAU:
            ds.append(neu("minecraft:deep_under_floor", khoi(SAU[v])))
        if v == "rung_dam":
            ds.insert(0, neu("minecraft:on_floor", neu(tu_y(62), neu(khong(tu_y(63)), neu(nhieu("surface_swamp", 0.0), khoi("water"))))))
        return neu({"type": "minecraft:biome", "biome_is": f"{NS}:{v}"}, day(*ds))
    return day("minecraft:bedrock_floor", "minecraft:overworld/copper_ore_vein", "minecraft:overworld/iron_ore_vein",
               neu({"type": "minecraft:above_preliminary_surface"}, day(*[rieng(v) for v in VUNG])), "minecraft:overworld/underground", khoi("stone"))


# ---------------------------------------------------------------- mười ba vùng

def nhac(ten, **them):
    return {"default": {"sound": "minecraft:music." + ten, "min_delay": 12000, "max_delay": 24000}, **them}


# trời, sương, sương nước, nước, cỏ, lá; ấm: (nhiệt, ẩm, mưa); hạt: (loại, dày); nhạc; cây; dân; thêm: thuộc tính riêng
QX = {
    "bai_trieu": dict(troi="#6f9fc4", suong="#c9d6cf", suong_nuoc="#1f4a4a", nuoc="#3f8f8c", co="#8fae5a", la="#7d9a4a", am=(0.75, 0.6, True), nhac="overworld.sparse_jungle", slime=0.4,
        cay="trees_mangrove flower_warm patch_grass_normal patch_dead_bush patch_sugar_cane seagrass_warm sea_pickle disk_sand disk_gravel",
        dan="skeleton:60 spider:50 cave_spider:15 hoglin vindicator parrot:3 llama:3 axolotl "
            "zombie zombie_villager husk stray bogged wither_skeleton drowned:90 piglin:12 blaze silverfish creeper breeze ravager slime:50 "
            "wolf frog skeleton_horse chicken:12 glow_squid squid cod"),
    "bien_sau": dict(troi="#4a7fb5", suong="#8fb3c4", suong_nuoc="#061c33", nuoc="#1d5a9e", co="#5f9e7a", la="#4c8a68", am=(0.5, 0.8, True), nhac="game",
        cay="trees_water flower_default patch_grass_badlands patch_sugar_cane seagrass_deep kelp_cold underwater_magma blue_ice disk_sand disk_gravel",
        dan="skeleton:40 spider:40 cave_spider:15 guardian vindicator nautilus parrot:2 "
            "drowned:120 zombie:60 stray bogged slime:30 silverfish wither_skeleton:10 witch breeze phantom vex shulker "
            "polar_bear squid:10 dolphin pufferfish cod salmon glow_squid axolotl"),
    "long_dat": dict(troi="#5e8a6e", suong="#7fa08a", suong_nuoc="#12332c", nuoc="#2f8f78", co="#4f9a52", la="#3f8a4c", am=(0.6, 0.9, True), nhac="overworld.lush_caves",
        hat=("spore_blossom_air", 0.004),
        cay="large_dripstone dripstone_cluster pointed_dripstone sculk_vein ore_clay lush_caves_ceiling_vegetation cave_vines lush_caves_clay lush_caves_vegetation "
            "rooted_azalea_tree spore_blossom classic_vines_cave_feature mushroom_island_vegetation patch_large_fern brown_mushroom_taiga red_mushroom_taiga patch_grass_forest",
        dan="creeper:40 enderman witch wither_skeleton pillager:10 ravager:1 vindicator frog parrot:4 "
            "zombie zombie_villager husk skeleton spider cave_spider:60 drowned:30 slime creaking silverfish:40 endermite breeze magma_cube:10 "
            "llama armadillo allay bat:20 axolotl glow_squid"),
    "nether": dict(troi="#7a2a1c", suong="#5a1a12", suong_nuoc="#3a0f08", nuoc="#7a3a2a", co="#8a4a2a", la="#9a3a24", am=(2.0, 0.0, False), nhac="nether.crimson_forest",
        hat=("crimson_spore", 0.008), dat_gio=True,
        cay="lake_lava_surface small_basalt_columns patch_soul_fire ore_magma ore_quartz_nether ore_gold_extra crimson_fungi warped_fungi crimson_forest_vegetation "
            "warped_forest_vegetation nether_sprouts brown_mushroom_normal red_mushroom_normal",
        dan="zoglin vex vindicator parrot:3 "
            "wither_skeleton:60 skeleton:60 husk bogged spider:40 enderman:20 slime:20 piglin:60 zombified_piglin:60 hoglin:25 blaze:20 magma_cube:40 ghast piglin_brute "
            "endermite ravager evoker fox strider"),
    "nui_bang": dict(troi="#a9c8ee", suong="#e2eefb", suong_nuoc="#123a5c", nuoc="#3a6fc0", co="#80b4a0", la="#6fa894", am=(-0.6, 0.6, True), nhac="overworld.frozen_peaks",
        hat=("snowflake", 0.004), ti_le_thu=0.08,
        cay="iceberg_packed iceberg_blue blue_ice ice_spike ice_patch spring_lava_frozen trees_grove patch_grass_taiga patch_berry_common",
        dan="zombie:50 stray:80 husk:20 cave_spider:15 pillager endermite ocelot allay "
            "skeleton spider:60 creeper:40 zombie_villager slime:20 enderman witch wither_skeleton silverfish breeze ravager vindicator evoker vex phantom "
            "fox goat polar_bear llama wolf rabbit"),
    "phe_tich": dict(troi="#8fa8b8", suong="#c4bfae", suong_nuoc="#2f4238", nuoc="#4f7f72", co="#a89a4e", la="#c08a3a", am=(0.6, 0.4, True), nhac="overworld.old_growth_taiga",
        cay="forest_rock trees_dappled_forest patch_red_shrub patch_leaf_litter patch_grass_plain wildflowers_birch_forest patch_pumpkin brown_mushroom_normal",
        dan="zombie:60 spider:50 cave_spider:15 wither_skeleton:10 frog:4 parrot:4 "
            "skeleton husk drowned:30 stray creeper zombie_villager enderman witch pillager ravager piglin:10 blaze silverfish vindicator evoker vex "
            "fox goat cat skeleton_horse sheep rabbit"),
    "rung_dam": dict(troi="#6a8f7a", suong="#8f9e74", suong_nuoc="#23301a", nuoc="#5a6b3a", co="#5c7a34", la="#4a6b2a", am=(0.9, 0.95, True), nhac="overworld.swamp",
        slime=0.5, cay="fossil_upper fossil_lower bamboo_light trees_swamp trees_mangrove flower_swamp patch_grass_jungle patch_waterlily brown_mushroom_swamp red_mushroom_swamp "
            "patch_sugar_cane_swamp patch_firefly_bush_swamp patch_firefly_bush_near_water_swamp seagrass_swamp",
        dan="zombie_villager bogged:40 stray:20 zoglin:1 fox:4 mooshroom sniffer bee "
            "zombie spider cave_spider creeper witch:20 slime:100 drowned creaking silverfish hoglin evoker vex "
            "parrot:20 turtle frog:16 panda:4 allay camel wolf axolotl bat"),
    "sa_mac": dict(troi="#d8b878", suong="#ead6a4", suong_nuoc="#3a5a50", nuoc="#3f9a9a", co="#c2b45c", la="#b0a04a", am=(2.0, 0.0, False), nhac="overworld.desert",
        hat=("white_ash", 0.003), tan_tuyet=True,
        cay="fossil_upper fossil_lower desert_well patch_dry_grass_desert patch_dead_bush_2 patch_cactus_desert patch_sugar_cane_desert ore_gold_extra",
        dan="parched spider:40 vindicator endermite bee:1 "
            "husk:110 zombie:40 zombie_villager stray skeleton bogged cave_spider witch pillager ravager creaking silverfish breeze evoker vex "
            "fox wolf goat camel armadillo rabbit"),
    "san_chuong": dict(troi="#f0b8c8", suong="#f6dcd8", suong_nuoc="#4a6a8a", nuoc="#5db0e0", co="#a6d060", la="#b6db61", am=(0.7, 0.6, True), nhac="overworld.cherry_grove",
        cay="trees_cherry flower_cherry patch_grass_meadow wildflowers_meadow",
        dan="zombie:50 husk:20 wolf goat:4 chicken rabbit bee:4 "
            "skeleton zombie_villager:50 creeper witch wither_skeleton pillager:40 drowned:30 creaking ravager:1 piglin:12 piglin_brute vindicator evoker vex shulker "
            "parrot fox llama cat skeleton_horse sheep pig"),
    "the_end": dict(troi="#3a2a4e", suong="#4a3a5a", suong_nuoc="#1a0f2a", nuoc="#5a4a8a", co="#8a7aa0", la="#9a7ab0", am=(0.4, 0.2, False), nhac="overworld.deep_dark",
        hat=("mycelium", 0.006),
        cay="chorus_plant sculk_vein ore_emerald",
        dan="husk:30 spider:40 zombie_villager pillager:10 vex parrot:3 bee:1 "
            "enderman:70 stray skeleton creeper:40 wither_skeleton cave_spider witch drowned:20 silverfish endermite:30 breeze vindicator evoker piglin_brute phantom shulker "
            "allay bat"),
    "bau_troi": dict(troi="#58b4ff", suong="#dff2ff", suong_nuoc="#1f5a8a", nuoc="#4fc0f0", co="#74c47a", la="#62b070", am=(0.3, 0.7, True), nhac="overworld.meadow",
        cay="ore_emerald trees_meadow flower_meadow patch_grass_meadow wildflowers_meadow patch_berry_common spring_lava_frozen",
        dan="bogged:30 slime:20 pillager hoglin:3 bee:4 chicken cow frog:4 "
            "skeleton husk spider creeper zombie_villager enderman witch wither_skeleton phantom:8 breeze:10 blaze magma_cube:10 vindicator illusioner vex "
            "goat:12 horse parrot allay sheep"),
    "co_may": dict(troi="#a08c78", suong="#b8a48c", suong_nuoc="#3a3a30", nuoc="#6a7a6a", co="#9a8450", la="#a86a34", am=(1.2, 0.1, False), nhac="overworld.stony_peaks",
        hat=("ash", 0.004),
        cay="trees_savanna patch_grass_savanna patch_dead_bush_badlands patch_dry_grass_badlands ore_copper_large ore_gold_extra disk_gravel",
        dan="spider:50 hoglin:4 zoglin piglin_brute vex armadillo fox:4 frog:3 "
            "zombie skeleton husk stray creeper cave_spider witch pillager ravager silverfish:40 endermite breeze:10 blaze vindicator evoker "
            "wolf sniffer allay chicken"),
    "nghia_dia": dict(troi="#6e7478", suong="#868c88", suong_nuoc="#24302c", nuoc="#4a5f5a", co="#72786a", la="#6a7064", am=(0.45, 0.7, True), nhac="nether.soul_sand_valley",
        cay="fossil_upper fossil_lower pale_garden_vegetation pale_moss_patch pale_garden_flowers flower_pale_garden patch_dead_bush brown_mushroom_normal red_mushroom_normal",
        dan="enderman witch slime:20 vex rabbit parrot:2 bee:1 "
            "zombie:110 zombie_villager:50 skeleton:100 husk wither_skeleton:40 bogged creeper:30 drowned:20 pillager zombie_horse zombified_piglin:12 silverfish vindicator "
            "evoker illusioner piglin_brute wolf skeleton_horse allay bat"),
}


def quan_xa(v):
    q = QX[v]
    tt = {"minecraft:audio/background_music": nhac(q["nhac"], **({"underwater": {"sound": "minecraft:music.under_water", "min_delay": 12000, "max_delay": 24000}}
                                                                  if v == "bien_sau" else {}))}
    if "ti_le_thu" in q:
        tt["minecraft:gameplay/creature_world_gen_spawn_probability"] = q["ti_le_thu"]
    tt["minecraft:gameplay/natural_mob_spawns"] = dan(q["dan"])
    if "tan_tuyet" in q or "dat_gio" in q:
        tt["minecraft:gameplay/snow_golem_melts"] = True
    if "slime" in q["dan"]:      # chỉ có tác dụng khi vùng nằm trong thẻ quần xã minecraft:allows_surface_slime_spawns; ngoài thẻ thì slime chỉ ra ở ô slime dưới sâu
        tt["minecraft:gameplay/surface_slime_spawn_chance"] = q.get("slime", 0.15)
    if "hat" in q:
        tt["minecraft:visual/ambient_particles"] = {"argument": [{"particle": {"type": mc(q["hat"][0])}, "probability": q["hat"][1]}], "modifier": "append"}
    tt["minecraft:visual/fog_color"] = q["suong"]
    tt["minecraft:visual/sky_color"] = q["troi"]
    tt["minecraft:visual/water_fog_color"] = q["suong_nuoc"]
    nhiet, am, mua = q["am"]
    return {"attributes": tt, "carvers": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"], "downfall": am,
            "effects": {"foliage_color": q["la"], "grass_color": q["co"], "water_color": q["nuoc"]},
            "features": buoc(q["cay"]), "has_precipitation": mua, "temperature": nhiet}


# ---------------------------------------------------------------- chiều

GIUONG_CAM = {"can_set_spawn": "never", "can_sleep": "never", "error_message": {"text": "Trong sân đấu không ngủ được."}}
GIUONG_NGU = {"can_set_spawn": "never", "can_sleep": "when_dark", "error_message": {"translate": "block.minecraft.bed.no_sleep"}}
GIUONG_ROM = {**GIUONG_NGU, "destroy_on_leave": True}      # giường rơm nằm một lần là hỏng, như ở overworld


def kieu_mien():
    """Ngày đêm chung đồng hồ với overworld. Giường ngủ được nhưng không đặt điểm hồi sinh: tắt cửa miền thì không ai kẹt lại trong đó."""
    return {"ambient_light": 0.0, "attributes": {
        "minecraft:audio/ambient_sounds": {"mood": {"block_search_extent": 8, "offset": 2.0, "sound": "minecraft:ambient.cave", "tick_delay": 6000}},
        "minecraft:audio/background_music": nhac("game"),
        "minecraft:gameplay/bed_rule": GIUONG_NGU, "minecraft:gameplay/can_pillager_patrol_spawn": False, "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/nether_portal_spawns_piglin": False, "minecraft:gameplay/piglins_zombify": False, "minecraft:gameplay/respawn_anchor_works": False,
        "minecraft:gameplay/straw_bed_rule": GIUONG_ROM,
        "minecraft:visual/ambient_light_color": "#0a0a0a", "minecraft:visual/cloud_color": "#ccffffff", "minecraft:visual/cloud_height": 192.33,
        "minecraft:visual/fog_color": "#c0d8ff", "minecraft:visual/has_sky_occluder": True, "minecraft:visual/sky_color": "#78a7ff"},
        "coordinate_scale": 1.0, "default_clock": "minecraft:overworld", "has_ceiling": False, "has_ender_dragon_fight": False, "has_skylight": True,
        "height": 384, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 384, "min_y": -64,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": {"type": "minecraft:uniform", "min_inclusive": 0, "max_inclusive": 7},
        "timelines": "#minecraft:in_overworld"}


def kieu_san():
    """Sân đấu: luôn chạng vạng, không quái tự sinh, không giường, không neo hồi sinh, không raid của game.
    sky_light_level 4 là mức đêm: để mặc định 15 thì sân ngoài trời sáng như trưa, nhện không tự đánh ai và hay bỏ mục tiêu giữa trận."""
    return {"ambient_light": 0.25, "attributes": {
        "minecraft:gameplay/bed_rule": GIUONG_CAM, "minecraft:gameplay/can_pillager_patrol_spawn": False, "minecraft:gameplay/can_start_raid": False,
        "minecraft:gameplay/monsters_burn": False, "minecraft:gameplay/nether_portal_spawns_piglin": False, "minecraft:gameplay/piglins_zombify": False,
        "minecraft:gameplay/respawn_anchor_works": False, "minecraft:gameplay/sky_light_level": 4.0, "minecraft:gameplay/snow_golem_melts": False, "minecraft:gameplay/straw_bed_rule": GIUONG_CAM,
        "minecraft:gameplay/water_evaporates": False,
        "minecraft:visual/ambient_light_color": "#3a3444", "minecraft:visual/fog_color": "#2a2238", "minecraft:visual/sky_color": "#1c1630",
        "minecraft:visual/sky_light_color": "#c8b8ff", "minecraft:visual/sky_light_factor": 0.6, "minecraft:visual/star_brightness": 0.7,
        "minecraft:visual/sun_angle": 180.0, "minecraft:visual/moon_angle": 0.0},
        "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": True,
        "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
        "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0}


def quan_xa_san():
    return {"attributes": {"minecraft:gameplay/natural_mob_spawns": {"argument": {"spawn_costs": {}, "spawns_by_category": {}}, "modifier": "overlay"}},
            "carvers": [], "downfall": 0.0, "effects": {"foliage_color": "#6a5a8a", "grass_color": "#7a6a9a", "water_color": "#5a5ac0"},
            "features": [], "has_precipitation": False, "temperature": 0.5}


def bo_nhieu():
    def truc(ten, co):
        return {"type": "minecraft:noise", "noise": mc(ten), "shift_x": "minecraft:shift_x", "shift_z": "minecraft:shift_z", "xz_scale": co, "y_scale": 0.0}

    def ngam(ten, co_y):
        return {"type": "minecraft:noise", "noise": mc(ten), "xz_scale": 1.0, "y_scale": co_y}
    ow = "minecraft:overworld/"
    nuoc_ngam = {"barrier": ngam("aquifer_barrier", 0.5),
                 "exclusion": {"type": "minecraft:min", "left": {"type": "minecraft:sub", "left": -0.225, "right": ow + "erosion"},
                               "right": {"type": "minecraft:max", "left": {"type": "minecraft:sub", "left": ow + "depth", "right": 0.9}, "right": 0.0}},
                 "fluid_level_floodedness": ngam("aquifer_fluid_level_floodedness", 0.67), "fluid_level_spread": ngam("aquifer_fluid_level_spread", 0.7142857142857143),
                 "lava": ngam("aquifer_lava", 1.0), "surface_level": ow + "preliminary_surface_level"}
    return {"aquifers": nuoc_ngam, "default_fluid": "minecraft:water", "disable_mob_generation": False, "legacy_random_source": False, "material_rule": mat_dat(),
            "noise": {"height": 384, "min_y": -64},
            "noise_router": {"chunk_surface_level": ow + "chunk_surface_level", "continents": ow + "continents", "depth": ow + "depth", "erosion": ow + "erosion",
                             "final_density": ow + "final_density", "ridges": ow + "ridges", "temperature": truc("temperature", CO_NHIET), "vegetation": truc("vegetation", CO_AM)},
            "sea_level": 63, "spawn_target": []}


def tat_ca():
    ra = {
        "dimension/mien": {"type": f"{NS}:mien", "generator": {"type": "minecraft:noise", "settings": f"{NS}:mien", "biome_source": {
            "type": "minecraft:multi_noise", "biomes": [{"biome": f"{NS}:{v}", "parameters": p} for v in VUNG for p in KHI_HAU[v]]}}},
        "dimension/san": {"type": f"{NS}:san", "generator": {"type": "minecraft:flat", "settings": {
            "biome": f"{NS}:san", "features": False, "lakes": False, "layers": [{"block": "minecraft:air", "height": 1}], "structure_overrides": []}}},
        "dimension_type/mien": kieu_mien(),
        "dimension_type/san": kieu_san(),
        "worldgen/noise_settings/mien": bo_nhieu(),
        "worldgen/biome/san": quan_xa_san(),
    }
    for v in VUNG:
        ra["worldgen/biome/" + v] = quan_xa(v)
    return ra


if __name__ == "__main__":
    ra = pathlib.Path(sys.argv[2]) if len(sys.argv) == 3 and sys.argv[1] == "--ra" else GOC / "mod/res/data"
    if len(sys.argv) not in (1, 3):
        sys.exit(__doc__)
    tep = tat_ca()
    doi = 0
    for ten, o in tep.items():
        f = ra / NS / (ten + ".json")
        f.parent.mkdir(parents=True, exist_ok=True)
        moi = (json.dumps(o, ensure_ascii=False, indent=1) + "\n").encode("utf-8")
        if not f.exists() or f.read_bytes() != moi:
            f.write_bytes(moi)
            doi += 1
    print(f"SINH CHIEU: {len(tep)} tep, {doi} tep doi")
