"""Sinh datapack thưởng "bonusloot": giữ loot gốc (vanilla + mod công trình), nối thêm phần thưởng theo thế giới và độ khó.

Mỗi rương thuộc một thế giới (o = Overworld, n = Nether, e = End) và một bậc 1-4 (nhỏ/yếu -> lớn/khó). Bậc nào cũng có thể ra đồ khá;
đồ hiếm, sử thi tăng theo bậc; huyền thoại CHỈ ở bậc 4. Lootr cho mỗi người một phần rương riêng nên tỷ lệ tính theo đầu người (--uoc-tinh).
Loot gốc của mod mới (NEW) bị gọt ở rương dễ: bậc 1-2 bỏ đồ quá hào phóng (netherite, giáp/đồ kim cương, táo phép, elytra, totem...),
bậc 3 bỏ nhóm netherite/táo phép/elytra/totem và giảm nửa đồ kim cương.
Dùng: python -I tools/loot.py [thư mục ra]
      (DQ_MODS=server-mods-moi: bộ đang thử; --thieu-mod: cố ý dựng khi bộ mod không có đủ các mod trong FIXED)
      python -I tools/loot.py --uoc-tinh quet_o.json [quet_n.json quet_e.json]   ước số rương một người cần (kết quả của quet_cong_trinh.py)
"""
import collections, io, itertools, json, os, pathlib, re, shutil, sys, urllib.request, zipfile

sys.stdout.reconfigure(encoding="utf-8")  # chạy qua ống trên Windows thì mặc định cp1252, in tiếng Việt là sập
sys.stderr.reconfigure(encoding="utf-8")
ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = ROOT / "datapacks" / "bonusloot"
MODS = ROOT / os.environ.get("DQ_MODS", "server-mods")  # DQ_MODS=server-mods-moi: bộ mod đang thử
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
SKIP = ("dispenser", "pot", "spawn_bonus_chest", "trial_chambers/spawner", "trial_chambers/entrance", "archaeology", "archaelogy",
        "mvs:empty", "barrel_empty", "mtr:empty",
        "mss:empty", "mss:junk", "mss:sparse")  # thùng độn của Moog's: hàng trăm cái, thưởng thêm là phát đồ miễn phí
# chữ "pot" trong SKIP nhằm bình gốm; ba rương hầm mỏ này chỉ tình cờ chứa chữ đó (potion, potato)
KEEP = {"hopo:chests/mineshaft/base/potions", "hopo:chests/mineshaft/big_rooms/potion", "hopo:chests/mineshaft/big_rooms/farm_potato"}
# phần thưởng sau thử thách (hai loại vault của đảo đấu trường, mỗi người một lần, cần chìa): vẫn là rương dù tên khớp NOT_CHEST
REWARD = {"mss:arena/vault", "mss:arena/vault_ominous"}
# bảng chức năng của mod hỗ trợ (Lootr: cánh End ship, cúp; rương trong làng của Arcana Novum...): không đụng
# exposure: bảng chests/* của nó là phần mod chèn thêm vào rương gốc chứ không phải rương riêng (suy từ jar, chưa đo trong game);
# thưởng thêm ở đây thì rương gốc ăn thưởng hai lần.
# beautify: bản datapacks/ đã phát hành chưa thưởng rương nhà làm vườn; muốn thưởng thì gỡ khỏi dòng này rồi sinh lại và commit.
SKIP_NS = {"lootr", "farmingforblockheads", "arcananovum", "exposure", "beautify"}
# mod mới: bảng không phải rương (chìa khoá, bản đồ, đạn spawner, phần thưởng spawner thử thách có thể cày lặp)
NOT_CHEST = re.compile(r"keys/|special_items|charts?/|maps?/|villagers/|spawner|trial_reward|gameplay|entities|blocks/|vault|gift|"
                       r"^(archeology|dispensers|pots|trial)/|cartographer/|equipment/|/spear/|two_rings|proof/")
NEW = {"nova_structures", "ddd", "mns", "mos", "structory_towers", "structory", "friendsandfoes", "icewarrior", "magicalscepter",
       "relics_artifacts", "ecologics", "illager_arena", "roguelike", "rnt", "elkonia", "elkonia_pc",
       "mmv", "mtr", "mss", "hopo"}
TIERS = {
    4: ("ancient_city", "ancient_cities", "end_city", "treasure", "ominous", "reward_rare", "reward_unique", "mansion"),
    3: ("bastion", "stronghold", "nether", "fortress", "trial_chambers", "reward", "end", "cities"),
    2: ("temple", "pyramid", "mineshaft", "dungeon", "outpost", "monument", "shipwreck", "portal", "ruin", "tower",
        "igloo", "ocean"),
}
# Mod mới: xếp tay theo loại rương (thùng hàng trên tàu có hàng chục cái nên bậc thấp, rương kho báu bậc cao)
FIXED = {
    "mes": {4: "royal_mega_ship_treasure bloody_mary_treasure mega_ship_treasure end_rare",
            3: "astral_hideaway_chest starlight_voyager_chest manuscript_shrine_chest end_uncommon",
            2: "end_common royal_mega_ship_cargo bloody_mary_plunder"},
    "formationsnether": {4: "blackstone_castle", 3: "parkour_challenge small_fire_arena small_lava_arena sphere_cage/piglin sphere_cage/wither",
                         2: "large_house/chest basalt_hut small_lava_shrine campsite"},
    "mvs": {4: "ocean_tower/treasure red_tower/treasure",
            3: "cathedral_rare crystal rare large_floating_island/geode_cache",
            2: "ocean_tower/uncommon red_tower/uncommon jungle_tower cartographer_tower pillager floating_islands large_carts "
               "large_carts_2 houses_rare swamps large_floating_island/study"},
    # rương Roguelike do mã của mod điền (cấu hình roguelike_loot=false để chỉ còn bảng này); bảng gốc rỗng, "2" là độ khó cao
    "roguelike": {3: "chests/armor2 chests/weapon2 chests/tool2 chests/ore2", 2: "chests/armor1 chests/weapon1 chests/tool1 chests/ore1 chests/brewing"},
    "rnt": {2: "chests/badlands_temple chests/calcite_obelisc chests/pale_outpost chests/archeology_site_new"},
    # lâu đài băng (Elkonia) và hội kín pillager: nhiều boss, đi theo bản đồ
    "elkonia": {4: "ice_castle/fortress/chests/treasury",
                3: "ice_castle/chests/armory ice_castle/chests/tower ice_castle/fortress/chests/armory ice_castle/fortress/chests/crypt "
                   "ice_castle/fortress/chests/lab ice_castle/fortress/chests/library ice_castle/fortress/chests/tower",
                2: "ice_castle/chests/deadend ice_castle/chests/supplies ice_castle/fortress/chests/barracks ice_castle/fortress/chests/supplies"},
    "elkonia_pc": {4: "chests/treasury", 3: "chests/arcane chests/armory", 2: "chests/maze"},
    # v1.0.0, bảng không ghi ở đây là bậc 1
    "mmv": {},  # làng rừng rậm, đầm lầy, rừng tối: nhà nhỏ, không quái canh
    "mtr": {4: "nether_temple_rare",  # đền Nether lớn: rất hiếm, piglin brute canh
            3: "nether_temple_uncommon desert_temple_crypt_chest desert_temple_lower_chamber "  # hầm kho có TNT, lồng quái
               "jungle_temple_puzzle_treasure jungle_temple_lava_chamber "  # phòng đố và phòng dung nham
               "stronghold_library_chest stronghold_library_trapped_chest stronghold_corridor_rare",  # thành trì đang tắt, để ngang bản gốc
            2: "nether_temple_common desert_temple_pillar_chest desert_temple_wall_chest badlands_temple_rare "  # rương thường của đền
               "jungle_temple_main_common jungle_temple_main_double jungle_temple_upper_chest jungle_temple_upper_double "
               "jungle_temple_crypt_chest stronghold_corridor_uncommon stronghold_mossy_special"},
    "mss": {4: "arena/vault_ominous",  # vault ominous: cần chìa ominous, ngang vault ominous của trial chamber gốc
            3: "arena arena_mossy_hallway_chest arena_dungeon_chest arena_amethyst_cove arena/vault "  # đảo đấu trường
               "castle_tower_top",  # đỉnh tháp treo trên không, có lồng quái
            2: "rare houses_rare"},  # rương quý dùng chung cho tháp, núi lửa, nhà nhỏ; còn lại (nhà, thùng đồ) bậc 1
    # chests/small_ruin_* để bậc 1: phế tích nhỏ mọc dày, và một thành phố có tới khoảng 60 thùng loại này (đo trên máy thử)
    "hopo": {3: "chests/coral chests/food chests/prismarine",  # thành phố dưới nước: phòng lớn có Drowned, lồng thử thách
             2: "chests/mineshaft/base/armor chests/mineshaft/base/tools chests/mineshaft/base/weapons chests/mineshaft/base/diamond "
                "chests/mineshaft/deepslate/copper chests/mineshaft/deepslate/diamond chests/mineshaft/deepslate/emerald "
                "chests/mineshaft/deepslate/gold chests/mineshaft/deepslate/iron chests/mineshaft/deepslate/lapis "
                "chests/mineshaft/deepslate/redstone"},  # phòng kho và tầng đá sâu; phòng thường của hầm mỏ bậc 1
}
# công trình khó (theo tên trong đường dẫn bảng loot) của mod mới: bậc nền; cộng/trừ theo từ khoá của rương
BASE4 = ("end_castle", "lone_citadel", "trident_trial", "dungeon_liv4", "dungeon_7", "large_arena", "dragon_hoard", "royalty", "boss")
BASE3 = ("stray_fort", "catacomb", "creeping_crypt", "illager_manor", "witch_villa", "toxic_lair", "nether_keep",
         "piglin_donjon", "sealing_halls", "shrine_tower", "bunker", "monolithic", "wizard", "dungeon_liv3", "dungeon_5", "dungeon_6",
         "ocean_temple", "atlantis", "church", "tomb", "illager_hideout", "mega_", "citadel", "castle", "fortress")
BASE2 = ("crypt", "shrine", "tower", "nether_port", "piglin", "cave_chamber", "ruin", "badland", "dungeon", "temple", "hideout", "outpost",
         "barracks", "manor", "residence", "lair", "villa", "arena", "wreck", "ship", "fort", "stray", "witch", "spider", "library", "forge")
UP = re.compile(r"treasure|tresure|hoard|ominous|heart|greater|reliquary|boss|altar|master|legend|royal|unique|inner|sacristy")
DOWN = re.compile(r"lesser|supply|food|trash|junk|kitchen|barrel|stock|common|basic|farm|meat|veg|water|mining|pantry|cargo|plunder|"
                  r"brew|raw|utility|small|minor|camp|generic|bar$|liv1")
# bảng bị bảng khác gọi nhưng thật ra cũng gắn thẳng vào rương trong thế giới (đo bằng quet_cong_trinh.py): vẫn thêm thưởng cho chúng;
# bảng gọi chúng thì khỏi thêm lần nữa
DIRECT = {"mes:mega_ship_crate", "minecraft:chests/end_city_treasure", "minecraft:chests/ruined_portal", "minecraft:chests/shipwreck_supply",
          "minecraft:chests/simple_dungeon", "minecraft:chests/underwater_ruin_big", "minecraft:chests/underwater_ruin_small",
          *(f"nova_structures:chests/dungeon_{i}" for i in range(1, 8)), "nova_structures:chests/ruin_loot_master",
          "structory:mood/farmer", "structory:mood/fisherman", "structory:mood/grassy"}
NUMBERS = {"count", "rolls", "bonus_rolls", "levels", "damage", "amount", "min", "max"}
NETHER = {"nether", "bastion", "crimson", "warped", "basalt", "soul", "wasteland", "hoglin", "piglin", "keep", "port"}
# phần trăm mỗi rương ra thêm: (số lượt đồ khá, hiếm, sử thi, huyền thoại, sách giáp). Huyền thoại chỉ có ở bậc 4. Chỉnh bằng --uoc-tinh
# theo số rương đo được: đủ bộ giáp kim cương+ khoảng 90 rương/người, một món huyền thoại khoảng 450 rương/người (đo thật 266 khi huyền thoại bậc 4 là 2,6/3,3/5,5 %; đã hạ ×0,6, chưa đo lại).
# Cột huyền thoại gồm cả sách phù phép bậc 3 (3 phần trên 8-9), nên riêng món huyền thoại vẫn 1,6/2/3,3 % như trước.
ODDS = {"o": {1: (1, 4, 0.4, 0, 1), 2: (1, 10, 1.2, 0, 4), 3: (2, 24, 4, 0, 7), 4: (2, 48, 10, 2.6, 15)},
        "n": {1: (1, 7, 0.6, 0, 1), 2: (2, 16, 2.4, 0, 4), 3: (2, 30, 6, 0, 7), 4: (2, 60, 14, 3.2, 15)},
        "e": {1: (1, 10, 1.2, 0, 1), 2: (2, 22, 4, 0, 4), 3: (2, 40, 9, 0, 7), 4: (3, 72, 20, 5, 15)}}
BOOK = "giap:sach/ngau_nhien"  # bảng của mod quantri (datapack canbang)
DIM_SHARE = {"o": 0.6, "n": 0.25, "e": 0.15}  # giả định: phần rương một người mở ở mỗi chiều (--uoc-tinh)


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "your-game-worker-setup/0.6"}), timeout=120) as r:
        return r.read()


def mojang_jar(path):
    if not path.exists():
        version = next(v for v in json.loads(get(MANIFEST))["versions"] if v["id"] == "26.4.1")
        path.parent.mkdir(exist_ok=True)
        path.write_bytes(get(json.loads(get(version["url"]))["downloads"]["server"]["url"]))
    outer = zipfile.ZipFile(path)
    inner = next(n for n in outer.namelist() if n.startswith("META-INF/versions/") and n.endswith(".jar"))
    return zipfile.ZipFile(io.BytesIO(outer.read(inner)))


def chest_tables(z):
    for name in z.namelist():
        parts = name.split("/")
        if len(parts) > 3 and parts[0] == "data" and parts[2] == "loot_table" and name.endswith(".json"):
            table = json.loads(z.read(name))
            path = "/".join(parts[3:])[:-5]
            ns = parts[1]
            if ns in SKIP_NS:
                continue
            kind = (table.get("type") or "").removeprefix("minecraft:")
            # bảng không ghi "type" hoặc "generic" của mod mới thường là rương; lọc bằng tên
            chest = kind == "chest" or (kind in ("", "generic") and (ns in FIXED or ns in NEW) and not NOT_CHEST.search(path))
            if chest and not (ns in NEW and NOT_CHEST.search(path) and f"{ns}:{path}" not in REWARD):
                yield f"{ns}:{path}", name, table


def modernize(node, key=""):
    """Bảng của Moog's Voyager ghi khoảng số kiểu cũ {"min","max"}; 26.4 đòi "type", thiếu là server không khởi động."""
    if isinstance(node, list):
        return [modernize(v, key) for v in node]
    if not isinstance(node, dict):
        return node
    if key in NUMBERS and set(node) == {"min", "max"}:
        return {"type": "minecraft:uniform", **{k: modernize(v, key) for k, v in node.items()}}
    if "functions" in node:  # tên cũ của "modifier"; 26.4 bỏ qua âm thầm nên đồ mất số lượng và phù phép
        old = [{"type": f["function"], **{k: v for k, v in f.items() if k not in ("function", "treasure")},
                **({"options": f.get("options", "#minecraft:on_random_loot")} if f["function"].endswith(("enchant_with_levels", "enchant_randomly")) else {})}
               for f in node["functions"]]
        node = {"modifier": old, **{k: v for k, v in node.items() if k != "functions"}}
    return {k: v if k in ("condition", "conditions", "predicate", "terms") else modernize(v, k) for k, v in node.items()}


def referenced(node):
    if isinstance(node, dict):
        if node.get("type", "").removeprefix("minecraft:") == "loot_table":
            ref = node.get("value") or node.get("name")
            if isinstance(ref, str):
                yield ref if ":" in ref else "minecraft:" + ref
        for v in node.values():
            yield from referenced(v)
    elif isinstance(node, list):
        for v in node:
            yield from referenced(v)


def place_of(table_id):
    """(thế giới, bậc) của một bảng loot."""
    ns, path = table_id.split(":", 1)
    words = set(re.split(r"[/_]", path))
    dim = "e" if ns == "mes" or "end" in words else "n" if ns in ("formationsnether", "mns") or (words & NETHER and ns != "mvs") else "o"
    if ns in FIXED:
        return dim, next((t for t, names in FIXED[ns].items() if path in names.split()), 1)
    if ns in NEW:
        base = 4 if any(k in path for k in BASE4) else 3 if any(k in path for k in BASE3) else 2 if any(k in path for k in BASE2) else 1
        liv = re.search(r"liv([1-4])", path)  # Deadly Deadly Dungeon tự đánh số bậc
        base = int(liv[1]) if liv else base
        return dim, max(1, min(4, base + bool(UP.search(path)) - bool(DOWN.search(path)) * (base > 1)))
    tier = next((t for t, keys in TIERS.items() if any(k in path for k in keys)), 1)
    if ns == "repurposed_structures" and dim == "n" and ("ruins/" in path or "strongholds" in path and "library" not in path):
        return dim, 1 if "ruins/" in path else 2  # phế tích mọc dày, hầm ngầm có hơn 30 rương: mỗi rương ít đồ xịn hơn
    if "spawners/" in path:
        return dim, min(tier, 2)
    if ns == "repurposed_structures" and dim != "o" and "village" not in path and "camp" not in path:
        tier = max(tier, 3 if dim == "e" else 2)
    return dim, tier


TOP = re.compile(r"minecraft:(netherite_|enchanted_golden_apple|elytra|totem_of_undying|nether_star|beacon|heavy_core|dragon_head|mace$|trident$)")
GEAR = re.compile(r"minecraft:diamond_(helmet|chestplate|leggings|boots|sword|axe|pickaxe|shovel|hoe|spear)$")


def trim(node, tier):
    """Gọt loot gốc quá hào phóng: bậc 1-2 bỏ netherite/táo phép/elytra/totem... và đồ kim cương; bậc 3 bỏ nhóm đầu, đồ kim cương giảm nửa
    trọng số; bậc 4 giữ."""
    if isinstance(node, list):
        out = []
        for e in node:
            if isinstance(e, dict) and e.get("type", "").removeprefix("minecraft:") == "item":
                name = e.get("name", "")
                if (TOP.match(name) and tier <= 3) or (GEAR.match(name) and tier <= 2):
                    continue
                if GEAR.match(name) and tier == 3:
                    e = {**e, "weight": max(1, e.get("weight", 1) // 2)}
            out.append(trim(e, tier))
        return out
    if isinstance(node, dict):
        return {k: trim(v, tier) if k in ("pools", "entries", "children", "value") else v for k, v in node.items()}
    return node


def inline(node, raw):
    """Thay dòng gọi bảng trong `raw` ({id: bảng}) bằng chính nội dung bảng đó, viết thẳng tại chỗ."""
    if isinstance(node, list):
        return [inline(v, raw) for v in node]
    if not isinstance(node, dict):
        return node
    ref = node.get("value") or node.get("name")
    if node.get("type", "").removeprefix("minecraft:") == "loot_table" and isinstance(ref, str) and ref in raw:
        return {**{k: v for k, v in node.items() if k != "name"}, "value": raw[ref]}
    return {k: inline(v, raw) for k, v in node.items()}


def fn(kind, **args):
    return {"type": "minecraft:" + kind, **args}


def uniform(low, high):
    return {"type": "minecraft:uniform", "min": low, "max": high}


def item(name, weight, low=1, high=1, functions=()):
    fns = list(functions) + ([fn("set_count", count=uniform(low, high))] if high > 1 else [])
    return {"type": "minecraft:item", "name": name if ":" in name else "minecraft:" + name, "weight": weight, **({"modifier": fns} if fns else {})}


def magic(low, high):
    return [fn("enchant_with_levels", levels=uniform(low, high), options="#minecraft:on_random_loot")]


def gear(material, weight, low, high, kinds):
    return [item(f"{material}_{k}", weight, functions=magic(low, high)) for k in kinds.split()]


def mod(names, weight=1, enchant=None):
    """Món của mod khác: names là 'mod:ten mod:ten ...'; enchant = (thấp, cao) nếu cho phù phép."""
    return [item(n, weight, functions=magic(*enchant) if enchant else ()) for n in names.split()]


ARMOR, TOOLS = "helmet chestplate leggings boots", "sword pickaxe axe shovel"
WE = "battleaxe broadsword glaive greatsword halberd hammer hatchet katana longsword morningstar rapier scythe sickle warhammer"
RF = "ruby emerald lapis_lazuli obsidian amethyst"


def we(material):
    return " ".join(f"weaponsexpanded:{material}_{k}" for k in WE.split())


def rf(kinds, lesser=""):
    return " ".join(f"runeforged:{lesser}{m}_{k}" for m in RF.split() for k in kinds.split())


def ghep(goc, kieu):
    return " ".join(f"{goc}{k}" for k in kieu.split())


def bo_giap(goc):
    return ghep(goc, ARMOR)


def wm(material):
    return " ".join(f"weaponmod:{k}.{material}" for k in "spear halberd battleaxe knife warhammer katana boomerang".split())


def sach(bac, weight):
    """Sách phù phép riêng của server (datapack phuphep): bậc 1 xanh, 2 tím, 3 cam."""
    return {"type": "minecraft:loot_table", "value": f"dq:sach/bac{bac}", "weight": weight}


NO, SS, KN, VK = "new_ores_26_3_neo:", "sharpened_swords:", "knightarmorweapons:", "vikingarmorweapons:"

GOOD = {
    "o": [item("bread", 14, 3, 7), item("iron_ingot", 20, 2, 7), item("gold_ingot", 14, 2, 6), item("emerald", 14, 2, 6),
          item("arrow", 8, 8, 20), item("experience_bottle", 10, 2, 6), item("diamond", 5, 1, 2), item("name_tag", 3),
          item("saddle", 3), item("golden_carrot", 9, 3, 8)],
    "n": [item("gold_ingot", 18, 4, 10), item("blaze_rod", 12, 2, 5), item("quartz", 10, 8, 20), item("magma_cream", 8, 2, 5),
          item("ender_pearl", 12, 2, 5), item("experience_bottle", 12, 4, 10), item("golden_carrot", 12, 4, 10),
          item("diamond", 8, 1, 3), item("obsidian", 8, 4, 10)],
    "e": [item("diamond", 18, 2, 5), item("emerald", 12, 6, 14), item("gold_block", 8, 1, 3), item("experience_bottle", 16, 8, 18),
          item("ender_pearl", 14, 4, 10), item("shulker_shell", 9, 1, 2), item("golden_carrot", 10, 8, 16),
          item("end_crystal", 6), item("firework_rocket", 14, 12, 32)],
}
# Đồ của mod vũ khí/phép/di vật, mỗi bảng con chiếm một phần nhỏ của bảng cha (số "w" trong RARE/EPIC/GOOD)
MOD_GOOD = (mod(we("stone") + " " + we("copper") + " " + rf("sword axe dagger", "lesser_") + " shields:copper_shield "
                "xercatools:stone_knife xercatools:copper_knife enchantable_staffs:iron_staff", 1)
            + mod("relics_artifacts:torch_charm relics_artifacts:wind_charm", 2)
            + mod(wm("stone") + " " + wm("copper") + " weaponmod:blowgun " + ghep(SS, "worn_stone_sword worn_iron_sword granite_sword sand_sword sharpened_stone_sword"), 1)
            + mod(bo_giap(NO + "bronze_armor_") + f" {NO}bronze_sword {KN}knight_throwing_axe {VK}throwing_axe", 1))
MOD_RARE = (mod(we("iron"), 1, (15, 28)) + mod(we("diamond"), 1, (12, 25))
            + mod("elementalswords:air_sword elementalswords:earth_sword elementalswords:fire_sword elementalswords:water_sword", 3)
            + mod(rf("sword axe spear"), 1, (15, 25))
            + mod("enchantable_staffs:iron_staff enchantable_staffs:gold_staff magicalscepter:magical_scepter", 3, (10, 20))
            + mod("relics_artifacts:feather_pendant relics_artifacts:ring_of_recall relics_artifacts:travelers_ring "
                  "relics_artifacts:spider_talisman relics_artifacts:magnet_core relics_artifacts:chrono_watch", 2)
            + mod("xercatools:diamond_knife xercatools:diamond_scythe xercatools:diamond_warhammer xercatools:ender_bow "
                  "xercatools:grab_hook", 2, (10, 20))
            + mod("shields:diamond_shield shields:gold_shield", 3, (10, 20))
            + mod("nycto:vampiric_dagger nycto:halberd", 2, (10, 20))
            + mod("uselessreptile:dragon_chestplate_iron uselessreptile:dragon_helmet_iron uselessreptile:dragon_chestplate_gold "
                  "uselessreptile:dragon_helmet_gold uselessreptile:dragon_tail_armor_iron", 1)
            + mod(wm("iron"), 1, (15, 28)) + mod(wm("diamond"), 1, (12, 25))
            + mod("weaponmod:musket weaponmod:flintlock weaponmod:crossbow weaponmod:blunderbuss weaponmod:firerod", 1)
            + mod(ghep(SS, "sharpened_iron_sword sharpened_diamond_sword ice_sword emerald_sword obsidian_sword end_stone_sword venomfang emberbrand_sword "
                           "gale_sword guardian_sword bloodletter stormcaller"), 1, (12, 25))
            + mod(bo_giap(KN + "knight_") + " " + ghep(KN, "knight_long_sword knight_spiked_mace knight_war_sickle") + " " + bo_giap(VK + "viking_")
                  + " " + ghep(VK, "viking_battle_axe viking_hammer"), 1, (15, 28))
            + mod(" ".join(bo_giap(f"{NO}{m}_armor_") for m in "silver steel platinum angelite turmaline tanzanite".split()), 1, (12, 25))
            + mod(ghep(NO, "platinum_sword angelite_sword turmaline_sword tanzanite_sword ice_sword"), 1, (12, 25))
            + mod("hangglider:hang_glider", 4))
MOD_EPIC = (mod(we("netherite"), 1, (20, 35))
            + mod("elementalswords:fusion_sword", 3, (20, 30))
            + mod("enchantable_staffs:reinforced_iron_staff enchantable_staffs:reinforced_gold_staff enchantable_staffs:netherite_staff "
                  "enchantable_staffs:plated_netherite_staff magicalscepter:arcane_scepter magicalscepter:charged_arcane_scepter", 2, (20, 30))
            + mod("shields:netherite_shield shields:plated_diamond_shield shields:plated_netherite_shield", 2, (20, 30))
            + mod("lost_relics:cursed_amulet lost_relics:smoking_mirror lost_relics:triple_toothed_snake lost_relics:turquoise_eye "
                  "relics_artifacts:ashen_idol relics_artifacts:void_crystal relics_artifacts:ghast_mantle", 2)
            + mod("xercatools:netherite_knife xercatools:netherite_scythe xercatools:netherite_warhammer", 2, (20, 30))
            + mod("nycto:vampire_hunter_helmet nycto:vampire_hunter_chestplate nycto:vampire_hunter_leggings nycto:vampire_hunter_boots",
                  1, (15, 25))
            + mod("uselessreptile:dragon_chestplate_diamond uselessreptile:dragon_helmet_diamond uselessreptile:dragon_tail_armor_diamond "
                  "uselessreptile:dragon_chestplate_netherite uselessreptile:dragon_helmet_netherite", 1)
            + mod(wm("netherite"), 1, (20, 35))
            + mod(ghep(SS, "sharpened_netherite_sword red_netherite_sword air_sword portal_sword"), 2, (20, 30))
            + mod(" ".join(bo_giap(f"{NO}{m}_armor_") for m in "ruby sapphire topaz sunstone moonstone".split()), 1, (15, 28))
            + mod(ghep(NO, "ruby_sword sapphire_sword topaz_sword sunstone_sword moonstone_sword"), 1, (20, 30))
            + mod(bo_giap("advancednetherite:netherite_iron_") + " " + bo_giap("advancednetherite:netherite_gold_")
                  + " advancednetherite:netherite_iron_sword advancednetherite:netherite_gold_sword", 1, (15, 28))
            + mod("hangglider:reinforced_hang_glider", 4))
RARE = {
    "o": gear("iron", 3, 20, 30, ARMOR + " " + TOOLS) + gear("diamond", 18, 12, 25, ARMOR) + gear("diamond", 3, 12, 25, TOOLS) + [
        item("book", 22, functions=magic(20, 30)), item("diamond", 16, 2, 5), item("golden_apple", 14, 1, 3),
        item("bow", 5, functions=magic(20, 30)), item("crossbow", 5, functions=magic(20, 30)), item("lapis_block", 5, 1, 3),
        item("spyglass", 2), item("netherite_scrap", 2)],
    "n": gear("diamond", 24, 18, 30, ARMOR) + gear("diamond", 4, 18, 30, TOOLS) + [
        item("book", 20, functions=magic(25, 35)), item("netherite_scrap", 16, 1, 2), item("golden_apple", 16, 2, 4),
        item("diamond", 14, 3, 6), item("wither_skeleton_skull", 6), item("ancient_debris", 8),
        item("crossbow", 6, functions=magic(25, 35)), item("netherite_upgrade_smithing_template", 5)],
    "e": gear("diamond", 30, 25, 39, ARMOR) + gear("diamond", 5, 25, 39, TOOLS) + [
        item("book", 24, functions=magic(30, 45)), item("diamond", 14, 5, 10), item("shulker_shell", 14, 2, 4),
        item("netherite_scrap", 12, 1, 3), item("golden_apple", 10, 3, 6), item("shulker_box", 6), item("ghast_tear", 5, 2, 5),
        item("spire_armor_trim_smithing_template", 5), item("netherite_upgrade_smithing_template", 5)],
}
EPIC = {
    "o": gear("netherite", 6, 15, 25, ARMOR) + gear("netherite", 1, 15, 25, TOOLS) + [
        item("totem_of_undying", 10), item("enchanted_golden_apple", 9), item("netherite_ingot", 7), item("diamond_block", 10, 1, 2),
        item("trident", 5, functions=magic(20, 30)), item("heart_of_the_sea", 3), item("netherite_upgrade_smithing_template", 8)],
    "n": gear("netherite", 12, 20, 30, ARMOR) + gear("netherite", 2, 20, 30, TOOLS) + [
        item("netherite_ingot", 14, 1, 2), item("enchanted_golden_apple", 10, 1, 2), item("totem_of_undying", 8),
        item("wither_skeleton_skull", 8, 1, 2), item("heavy_core", 3), item("diamond_block", 9, 1, 3), item("beacon", 1)],
    # không còn elytra: cánh chỉ từ tàu End và món huyền thoại
    "e": gear("netherite", 18, 25, 39, ARMOR) + gear("netherite", 3, 25, 39, TOOLS) + [
        item("netherite_ingot", 14, 1, 3), item("enchanted_golden_apple", 11, 1, 3), item("totem_of_undying", 9, 1, 2),
        item("diamond_block", 9, 2, 4), item("dragon_head", 4), item("nether_star", 3), item("mace", 2, functions=magic(20, 30))],
}
MOD_SHARE = {"kha": 10, "hiem": 40, "su_thi": 24}  # trọng số bảng đồ mod trong bảng cha (bảng cha tổng khoảng 100-170 => 8-22 %)


def legend(name, title, lore, enchants, *bonus):
    """Món có tên riêng: phù phép vượt mức thường một bậc và cộng thêm chỉ số. bonus: (thuộc tính, phép cộng, số, chỗ mặc)."""
    fns = [fn("set_name", target="custom_name", name={"text": title, "color": "gold", "bold": True, "italic": False}),
           fn("set_lore", mode="replace_all", lore=[{"text": lore, "color": "gray", "italic": True},
                                                   {"text": "Huyền thoại", "color": "light_purple", "italic": False}]),
           fn("set_enchantments", enchantments={"minecraft:" + k: v for k, v in enchants.items()}),
           fn("set_custom_data", tag="{huyen_thoai:1b}")]  # dấu để phân biệt món huyền thoại (test_loot.py đếm theo dấu này)
    if bonus:
        fns.append(fn("set_attributes", replace=False, modifiers=[
            {"attribute": "minecraft:" + a, "id": f"bonus:{a}_{slot}", "operation": op, "amount": n, "slot": slot}
            for a, op, n, slot in bonus]))
    return item(name, 1, functions=fns)


ADD, MUL = "add_value", "add_multiplied_base"
LEGEND = {
    "o": [legend("netherite_sword", "Kiếm Cổ Thành", "Rèn trong bóng tối dưới lòng đất.",
                 dict(sharpness=6, looting=4, unbreaking=4, mending=1), ("attack_speed", MUL, 0.1, "mainhand")),
          legend("trident", "Đinh Ba Hải Vương", "Biển lặng khi nó im tiếng.",
                 dict(impaling=6, loyalty=3, channeling=1, unbreaking=4, mending=1), ("submerged_mining_speed", ADD, 0.5, "mainhand")),
          legend("netherite_shovel", "Xẻng Dời Non", "Núi cũng phải nhường lối.",
                 dict(efficiency=6, unbreaking=4, silk_touch=1, mending=1), ("block_interaction_range", ADD, 1.5, "mainhand")),
          legend("fishing_rod", "Cần Câu Vận May", "Cá nào cũng muốn cắn câu.",
                 dict(luck_of_the_sea=5, lure=3, unbreaking=4, mending=1), ("luck", ADD, 2, "mainhand")),
          legend("netherite_hoe", "Lưỡi Hái Mùa Vàng", "Một nhát, no cả làng.",
                 dict(fortune=4, efficiency=5, unbreaking=4, mending=1), ("block_interaction_range", ADD, 1.5, "mainhand"))],
    "n": [legend("netherite_axe", "Rìu Địa Ngục", "Còn nóng từ lò luyện của piglin.",
                 dict(sharpness=6, fire_aspect=2, efficiency=6, unbreaking=4, mending=1)),
          legend("netherite_chestplate", "Giáp Tro Tàn", "Lửa chỉ làm nó cứng hơn.",
                 dict(protection=5, unbreaking=4, mending=1), ("burning_time", MUL, -0.6, "chest"), ("max_health", ADD, 2, "chest")),
          legend("netherite_leggings", "Quần Dung Nham", "Bước qua than hồng như đi dạo.",
                 dict(protection=5, swift_sneak=3, unbreaking=4, mending=1), ("knockback_resistance", ADD, 0.15, "legs")),
          legend("mace", "Chùy Bastion", "Tiếng nó rơi vang khắp Nether.",
                 dict(density=6, wind_burst=2, unbreaking=4, mending=1), ("fall_damage_multiplier", MUL, -0.3, "mainhand")),
          legend("crossbow", "Nỏ Linh Hồn", "Mỗi mũi tên là một lời thì thầm.",
                 dict(quick_charge=4, piercing=5, unbreaking=4, mending=1))],
    "e": [legend("netherite_sword", "Lưỡi Hư Không", "Chém vào đâu, ở đó chỉ còn khoảng trống.",
                 dict(sharpness=7, sweeping_edge=4, looting=5, unbreaking=5, mending=1),
                 ("entity_interaction_range", ADD, 1, "mainhand"), ("attack_speed", MUL, 0.15, "mainhand")),
          legend("elytra", "Cánh Rồng Cổ", "Vảy của con rồng đầu tiên.",
                 dict(protection=4, unbreaking=5, mending=1), ("armor", ADD, 7, "chest"), ("armor_toughness", ADD, 2, "chest")),
          legend("netherite_boots", "Giày Bước Sao", "Người mang nó quên mất mặt đất.",
                 dict(protection=5, feather_falling=5, depth_strider=3, unbreaking=5, mending=1),
                 ("movement_speed", MUL, 0.12, "feet"), ("step_height", ADD, 0.5, "feet"), ("safe_fall_distance", ADD, 5, "feet")),
          legend("netherite_helmet", "Vương Miện End", "Vị vua cuối cùng vẫn đang nhìn qua nó.",
                 dict(protection=5, respiration=4, aqua_affinity=1, unbreaking=5, mending=1), ("max_health", ADD, 4, "head")),
          legend("bow", "Cung Nhật Thực", "Bắn tắt cả mặt trời.",
                 dict(power=6, punch=2, flame=1, unbreaking=5, mending=1), ("movement_speed", MUL, 0.08, "mainhand")),
          legend("netherite_pickaxe", "Cuốc Thiên Thạch", "Đập từ lõi một ngôi sao rơi.",
                 dict(efficiency=7, fortune=4, unbreaking=5, mending=1), ("block_interaction_range", ADD, 1.5, "mainhand"))],
}
for d in RARE:  # sách phù phép riêng: rương hiếm bậc 1-2, sử thi bậc 2, huyền thoại bậc 3
    RARE[d] += [sach(1, 16), sach(2, 8)]
    EPIC[d] += [sach(2, 6)]
    LEGEND[d] += [sach(3, 3)]


def chance(table, percent):
    w = round(percent * 100)
    return {"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": table, "weight": w}]
            + ([{"type": "minecraft:empty", "weight": 10000 - w}] if w < 10000 else [])}


def quet_ns(thu_muc):
    """(id mod, thư mục namespace) của mọi jar trong một thư mục, kể cả jar lồng: id và provides trong fabric.mod.json; data/, assets/."""
    ids, cay = set(), set()

    def scan(z):
        for n in z.namelist():
            parts = n.split("/")
            if len(parts) > 2 and parts[0] in ("data", "assets") and parts[1]:
                cay.add(parts[1])
            elif n == "fabric.mod.json":
                meta = json.loads(z.read(n).decode("utf-8-sig"), strict=False)
                ids.update([meta["id"], *meta.get("provides", [])])
            elif n.startswith("META-INF/jars/") and n.endswith(".jar"):
                scan(zipfile.ZipFile(io.BytesIO(z.read(n))))

    for jar in sorted(pathlib.Path(thu_muc).glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            scan(z)
    return ids, cay


def namespace_vang(mods, day_du):
    """(vắng, có, mọi namespace của bộ đủ). Namespace trùng id một mod là của mod đó: bộ đang dựng không khai id ấy thì vắng, dù jar khác
    còn kèm thư mục tương thích cùng tên. Namespace không là id của ai thì xét theo thư mục."""
    ids, cay = quet_ns(mods)
    ids_du, cay_du = quet_ns(day_du)
    vang = ((ids_du - ids) | (cay_du - ids_du - ids - cay)) - {"minecraft"}
    return vang, (ids | cay | {"minecraft"}) - vang, ids_du | cay_du


def mod_namespaces():
    """Namespace mà bộ mod đang dựng thật sự cung cấp, so với bộ đủ (DQ_DAY_DU, mặc định server-mods)."""
    return namespace_vang(MODS, ROOT / os.environ.get("DQ_DAY_DU", "server-mods"))[1]


def bonus_tables():
    """Mọi bảng thưởng: {đường dẫn trong gói (không có data/bonus/loot_table/): bảng}."""
    chest = lambda *pools: {"type": "minecraft:chest", "pools": list(pools)}
    out = {}
    for dim, tiers in ODDS.items():
        mods = {"kha": MOD_GOOD, "hiem": MOD_RARE, "su_thi": MOD_EPIC}
        for kind, rows in mods.items():
            out[f"{dim}/mod_{kind}"] = chest({"rolls": 1, "entries": rows})
        pools = {"kha": GOOD[dim], "hiem": RARE[dim], "su_thi": EPIC[dim]}
        for kind, rows in pools.items():  # đồ mod chiếm phần nhỏ trong bảng cha
            out[f"{dim}/{kind}"] = chest({"rolls": 1, "entries": rows + [
                {"type": "minecraft:loot_table", "value": f"bonus:{dim}/mod_{kind}", "weight": MOD_SHARE[kind]}]})
        out[f"{dim}/huyen_thoai"] = chest({"rolls": 1, "entries": LEGEND[dim]})
        for tier, (rolls, rare, epic, leg, book) in tiers.items():
            out[f"{dim}/bac{tier}"] = chest(
                {"rolls": rolls, "entries": GOOD[dim] + [{"type": "minecraft:loot_table", "value": f"bonus:{dim}/mod_kha", "weight": MOD_SHARE["kha"]}]},
                chance(f"bonus:{dim}/hiem", rare), chance(f"bonus:{dim}/su_thi", epic),
                *([chance(f"bonus:{dim}/huyen_thoai", leg)] if leg else []), *([chance(BOOK, book)] if book else []))
    if "--thieu-mod" in sys.argv:  # món của mod vắng làm server không lên: bỏ khỏi bảng
        have = mod_namespaces()
        for table in out.values():
            for pool in table["pools"]:
                pool["entries"] = [e for e in pool["entries"] if e["type"] != "minecraft:item" or e["name"].split(":")[0] in have]
    return out


def chance_of(node):
    """Xác suất của điều kiện random_chance trên entry/pool (điều kiện khác coi như đạt)."""
    p = 1.0
    conds = node.get("conditions", []) + ([node["condition"]] if "condition" in node else [])
    for c in conds:
        if isinstance(c, dict) and c.get("condition", c.get("type", "")).removeprefix("minecraft:") == "random_chance" and isinstance(c.get("chance"), (int, float)):
            p *= c["chance"]
    return p


def mean(v):
    """Giá trị trung bình của số lượt: số, constant, uniform (min/max hoặc min_inclusive/max_inclusive), binomial."""
    if not isinstance(v, dict):
        return v
    kind = v.get("type", "").removeprefix("minecraft:")
    if kind == "binomial":
        return mean(v["n"]) * mean(v["p"])
    if kind == "constant" or "value" in v:
        return mean(v["value"])
    return (mean(v.get("min", v.get("min_inclusive", 1))) + mean(v.get("max", v.get("max_inclusive", 1)))) / 2


def expect(table, lib, items=None, refs=None):
    """Số lần kỳ vọng trong một lần mở rương: món có tên khớp `items`, hoặc dòng gọi bảng khớp `refs` (mỗi lần trúng tính 1)."""
    total = 0.0
    for pool in table.get("pools", []):
        rolls = mean(pool.get("rolls", 1))
        entries = pool.get("entries", [])
        weight = sum(e.get("weight", 1) for e in entries) or 1
        for e in entries:
            kind = e["type"].removeprefix("minecraft:")
            share = rolls * chance_of(pool) * chance_of(e) * e.get("weight", 1) / weight
            if kind == "item" and items and items.search(e["name"]):
                total += share
            elif kind == "loot_table":
                ref = e.get("value") or e.get("name") or ""
                if not isinstance(ref, str):  # bảng viết thẳng trong entry (dict, hoặc danh sách pool)
                    if isinstance(ref, dict) or (ref and not isinstance(ref[0], str)):
                        total += share * expect(ref if isinstance(ref, dict) else {"pools": ref}, lib, items, refs)
                    continue
                ref = ref if ":" in ref else "minecraft:" + ref
                if refs and refs.search(ref):
                    total += share
                elif ref in lib:
                    total += share * expect(lib[ref], lib, items, refs)
    return total


def mixes(paths):
    """Số rương theo bảng loot ở mỗi thế giới, từ kết quả quet_cong_trinh.py: {thế giới: Counter(bảng -> số rương)}."""
    mix = {}
    known = set((ROOT / ".ai-tmp" / "loot-tables.txt").read_text(encoding="utf-8").split()[1::2])
    for path in paths:
        counts = collections.Counter()
        for struct in json.loads(pathlib.Path(path).read_text(encoding="utf-8"))["chests"].values():
            counts.update({t: n for t, n in struct.items() if t in known})  # bỏ bình, máy bắn tên, khảo cổ...
        dim = max("one", key=lambda d: sum(n for t, n in counts.items() if place_of(t)[0] == d))
        mix[dim] = counts
        print(f"{path}: {sum(counts.values())} rương, thế giới {dim}")
    return mix


def solve(rate, mix):
    """rate(thế giới, bảng) -> ({mảnh giáp: xác suất mỗi rương}, xác suất huyền thoại) cho từng bảng; trung bình theo số rương đo được và
    DIM_SHARE. Trả (số rương đủ 4 mảnh, số rương ra 1 huyền thoại, xác suất từng mảnh)."""
    total = sum(DIM_SHARE[d] for d in mix)
    q, leg = dict.fromkeys(ARMOR.split(), 0.0), 0.0
    for dim, counts in mix.items():
        n = sum(counts.values())
        for table, c in counts.items():
            pieces, l = rate(dim, table)
            w = DIM_SHARE[dim] / total * c / n
            leg += w * l
            for k in q:
                q[k] += w * pieces[k]
    ps = list(q.values())  # thời gian chờ đủ 4 mảnh = bao hàm-loại trừ của các phân phối hình học
    need = sum((-1) ** (len(c) + 1) / sum(c) for r in range(1, 5) for c in itertools.combinations(ps, r) if sum(c))
    return need, 1 / leg if leg else float("inf"), q


def estimate(paths):
    """Ước theo công thức trên bảng đã vá (loot gốc + thưởng thêm): số rương một người cần để đủ giáp kim cương+ và để có huyền thoại."""
    _, patched, _, _ = build()
    lib = {tid: t for tid, (_, t) in patched.items()} | {f"bonus:{k}": v for k, v in bonus_tables().items()}
    pat = {k: re.compile(rf"(diamond|netherite)_{k}$") for k in ARMOR.split()}
    legend_ref = re.compile(r"huyen_thoai$")
    cache = {}

    def rate(dim, table):
        if table not in cache:
            t = lib.get(table)
            cache[table] = ({k: expect(t, lib, p) for k, p in pat.items()}, expect(t, lib, refs=legend_ref)) if t else ({k: 0.0 for k in pat}, 0.0)
        return cache[table]

    need, leg, q = solve(rate, mixes(paths))
    print("xác suất mỗi rương ra từng mảnh giáp kim cương+:", {k: f"{v * 100:.2f}%" for k, v in q.items()})
    print(f"(công thức, gồm loot gốc) đủ 4 mảnh giáp kim cương+: {need:.0f} rương/người; 1 món huyền thoại: {leg:.0f} rương/người")


def boss_drops():
    """Rơi từ boss giữ nguyên, trừ thứ quá lố: Redstone Golem/Monstrosity rơi netherite ingot gần như chắc chắn (2-5 thỏi) mỗi lần hạ.
    Hạ còn 25 % cho golem, 1-2 thỏi cho Monstrosity. Trả {tên tệp: bảng}."""
    out = {}
    for jar in sorted(MODS.glob("redstone-golem*.jar")):
        with zipfile.ZipFile(jar) as z:
            for name in z.namelist():
                if re.fullmatch(r"data/srg/loot_table/entities/redstone_(golem|monstrosity)\.json", name):
                    table = json.loads(z.read(name))
                    for pool in table["pools"]:
                        if any(e.get("name") == "minecraft:netherite_ingot" for e in pool["entries"]):
                            if isinstance(pool.get("condition"), dict):
                                pool["condition"]["chance"] = min(pool["condition"]["chance"], 0.25)
                            else:
                                pool["rolls"] = uniform(1, 2)
                    out[name] = table
    return out


def build():
    """Đọc loot gốc (vanilla + mod), vá: trả (vanilla zip, {id: (tên tệp, bảng đã vá)}, danh sách 'bậc id' đã thêm thưởng, số bảng bị gọt)."""
    vanilla = mojang_jar(ROOT / ".ai-tmp" / "server-26.4.1.jar")
    tables = {tid: (name, t) for tid, name, t in chest_tables(vanilla)}
    for jar in sorted(MODS.glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            for tid, name, table in chest_tables(z):
                tables.setdefault(tid, (name, table))
    inner = {r for _, t in tables.values() for r in referenced(t)}
    outer = {tid for tid in tables if (tid not in inner or tid in DIRECT) and (tid in KEEP or not any(s in tid for s in SKIP))}
    tier_of = {tid: place_of(tid)[1] for tid in outer}
    # bảng con (được bảng khác gọi) lấy bậc dễ nhất trong các bảng gọi nó để gọt đúng mức
    sub, todo = {}, list(outer)
    while todo:
        tid = todo.pop()
        for ref in referenced(tables[tid][1]):
            if ref in tables and ref not in outer and sub.get(ref, 9) > (t := sub.get(tid, tier_of.get(tid, 9))):
                sub[ref] = t
                todo.append(ref)
    patched_all, done, trimmed = {}, [], 0
    for tid, (name, table) in sorted(tables.items()):
        ns = tid.split(":")[0]
        patched = modernize(table)
        if ns in NEW:
            before = json.dumps(patched, sort_keys=True)
            patched = trim(patched, tier_of.get(tid, sub.get(tid, 1)))
            trimmed += tid in outer and json.dumps(patched, sort_keys=True) != before
        if tid in outer:
            dim, tier = place_of(tid)
            called = set(referenced(table)) & DIRECT
            # gọi rương chung cao hơn hẳn bậc mình (tháp End cấp 2 gọi rương End City cấp 4): gọi thẳng thì ăn luôn thưởng bậc 4 của rương đó.
            # Chép nội dung gốc (chưa nối thưởng) vào tại chỗ, gọt theo bậc của mình
            high = {r for r in called if place_of(r)[1] >= tier + 2}
            if high:
                patched["pools"] = inline(patched["pools"], {r: {"pools": trim(modernize(tables[r][1]), tier)["pools"]} for r in high})
            if not called - high:
                patched["pools"] = patched.get("pools", []) + [
                    {"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": f"bonus:{dim}/bac{tier}"}]}]
            done.append(f"{dim}{tier} {tid}")
        elif not (ns in NEW and tid in sub):  # bảng con của mod mới thì ghi bản đã gọt, còn lại không đụng
            continue
        patched_all[tid] = (name, patched)
    vang = []
    for ns, tiers in FIXED.items():  # tên viết sai thì báo ngay
        have = {d.split(":", 1)[1] for d in done if f" {ns}:" in d}
        if have:
            assert not (bad := {n for t in tiers.values() for n in t.split()} - have), (ns, bad)
        else:
            vang.append(ns)
    if vang:  # thiếu cả một mod: gần như chắc là quên DQ_MODS, gói ghi ra sẽ mất bảng của mod đó
        print(f"CẢNH BÁO: {MODS.name} không có bảng loot của: {', '.join(vang)}")
        if "--thieu-mod" not in sys.argv:
            raise SystemExit("dừng, chưa ghi gì. Bộ mod đang thử: đặt DQ_MODS=server-mods-moi. Cố ý dựng khi thiếu mod: thêm --thieu-mod")
    return vanilla, patched_all, done, trimmed


def main():
    args = [a for a in sys.argv[1:] if a != "--thieu-mod"]
    out = pathlib.Path(args[0]) if args else PACK
    vanilla, patched, done, trimmed = build()

    def dump(rel, data):
        p = out / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(data, indent=1), encoding="utf-8")

    shutil.rmtree(out, ignore_errors=True)
    fmt = json.loads(vanilla.read("version.json"))["pack_version"]
    major, minor = fmt.get("data_major", fmt.get("data")), fmt.get("data_minor", 0)
    dump("pack.mcmeta", {"pack": {"description": "Loot thuong theo the gioi va do kho", "min_format": [major, minor],
                                  "max_format": [major, minor]}})
    for rel, table in bonus_tables().items():
        dump(f"data/bonus/loot_table/{rel}.json", table)
    for name, table in patched.values():
        dump(name, table)
    for name, table in boss_drops().items():
        dump(name, table)
    # danh sách bảng cho --uoc-tinh và tools/test_loot.py: hai công cụ đó xét bộ mod đủ, nên chỉ ghi khi đang dựng bộ đủ
    # (dựng cho bộ mod khác mà ghi đè thì hai công cụ kia lặng lẽ xét thiếu bảng)
    if MODS.resolve() == (ROOT / "server-mods").resolve():
        (ROOT / ".ai-tmp" / "loot-tables.txt").write_text("\n".join(done) + "\n", encoding="utf-8", newline="\n")
    print("tables:", len(done), {k: sum(d.startswith(k) for d in done) for k in sorted({d[:2] for d in done})}, "gọt:", trimmed)


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "--uoc-tinh":
        estimate(sys.argv[2:])
    else:
        main()
