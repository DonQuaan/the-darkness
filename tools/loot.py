"""Sinh datapack thưởng "bonusloot": giữ NGUYÊN loot gốc (vanilla + mod công trình), nối thêm phần thưởng theo thế giới và độ khó.

Mỗi rương thuộc một thế giới (o = Overworld, n = Nether, e = End) và một bậc 1-4 (nhỏ/yếu -> lớn/khó). Rương bậc nào cũng có thể ra
đồ hiếm, sử thi, huyền thoại; bậc và thế giới chỉ đổi tỷ lệ (bảng ODDS).
Dùng: python -I tools/loot.py
"""
import io, json, pathlib, re, shutil, urllib.request, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = ROOT / "datapacks" / "bonusloot"
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
SKIP = ("dispenser", "pot", "spawn_bonus_chest", "trial_chambers/spawner", "trial_chambers/entrance", "archaeology", "mvs:empty",
        "barrel_empty")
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
}
NUMBERS = {"count", "rolls", "bonus_rolls", "levels", "damage", "amount", "min", "max"}
NETHER = {"nether", "bastion", "crimson", "warped", "basalt", "soul", "wasteland", "hoglin"}
# phần trăm mỗi rương ra thêm: đồ khá (số lượt), hiếm, sử thi, huyền thoại
ODDS = {"o": {1: (1, 6, 0.6, 0.05), 2: (1, 16, 2, 0.2), 3: (2, 35, 6, 0.8), 4: (2, 70, 14, 2)},
        "n": {1: (1, 10, 1, 0.1), 2: (2, 24, 4, 0.4), 3: (2, 45, 9, 1.2), 4: (2, 85, 20, 3)},
        "e": {1: (1, 14, 2, 0.2), 2: (2, 32, 6, 0.6), 3: (2, 60, 14, 2), 4: (3, 100, 30, 5)}}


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
            kind = table.get("type", "" if parts[1] not in FIXED else "chest")
            if kind.removeprefix("minecraft:") == "chest":
                yield f"{parts[1]}:{'/'.join(parts[3:])[:-5]}", name, table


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
                **({"options": f.get("options", "#minecraft:on_random_loot")} if f["function"].endswith("enchant_with_levels") else {})}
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
    dim = "e" if ns == "mes" or "end" in words else "n" if ns == "formationsnether" or (words & NETHER and ns != "mvs") else "o"
    if ns in FIXED:
        return dim, next((t for t, names in FIXED[ns].items() if path in names.split()), 1)
    tier = next((t for t, keys in TIERS.items() if any(k in path for k in keys)), 1)
    if ns == "repurposed_structures" and dim == "n" and ("ruins/" in path or "strongholds" in path and "library" not in path):
        return dim, 1 if "ruins/" in path else 2  # phế tích mọc dày, hầm ngầm có hơn 30 rương: mỗi rương ít đồ xịn hơn
    if "spawners/" in path:
        return dim, min(tier, 2)
    if ns == "repurposed_structures" and dim != "o" and "village" not in path and "camp" not in path:
        tier = max(tier, 3 if dim == "e" else 2)
    return dim, tier


def fn(kind, **args):
    return {"type": "minecraft:" + kind, **args}


def uniform(low, high):
    return {"type": "minecraft:uniform", "min": low, "max": high}


def item(name, weight, low=1, high=1, functions=()):
    fns = list(functions) + ([fn("set_count", count=uniform(low, high))] if high > 1 else [])
    return {"type": "minecraft:item", "name": "minecraft:" + name, "weight": weight, **({"modifier": fns} if fns else {})}


def magic(low, high):
    return [fn("enchant_with_levels", levels=uniform(low, high), options="#minecraft:on_random_loot")]


def gear(material, weight, low, high, kinds):
    return [item(f"{material}_{k}", weight, functions=magic(low, high)) for k in kinds.split()]


ARMOR, TOOLS = "helmet chestplate leggings boots", "sword pickaxe axe shovel"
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
RARE = {
    "o": gear("iron", 3, 20, 30, ARMOR + " " + TOOLS) + gear("diamond", 3, 12, 25, ARMOR + " " + TOOLS) + [
        item("book", 22, functions=magic(20, 30)), item("diamond", 16, 2, 5), item("golden_apple", 14, 1, 3),
        item("bow", 5, functions=magic(20, 30)), item("crossbow", 5, functions=magic(20, 30)), item("lapis_block", 5, 1, 3),
        item("spyglass", 2), item("netherite_scrap", 2)],
    "n": gear("diamond", 4, 18, 30, ARMOR + " " + TOOLS) + [
        item("book", 20, functions=magic(25, 35)), item("netherite_scrap", 16, 1, 2), item("golden_apple", 16, 2, 4),
        item("diamond", 14, 3, 6), item("wither_skeleton_skull", 6), item("ancient_debris", 8),
        item("crossbow", 6, functions=magic(25, 35)), item("netherite_upgrade_smithing_template", 5)],
    "e": gear("diamond", 5, 25, 39, ARMOR + " " + TOOLS) + [
        item("book", 24, functions=magic(30, 45)), item("diamond", 14, 5, 10), item("shulker_shell", 14, 2, 4),
        item("netherite_scrap", 12, 1, 3), item("golden_apple", 10, 3, 6), item("shulker_box", 6), item("ghast_tear", 5, 2, 5),
        item("spire_armor_trim_smithing_template", 5), item("netherite_upgrade_smithing_template", 5)],
}
EPIC = {
    "o": gear("netherite", 1, 15, 25, ARMOR + " " + TOOLS) + [
        item("totem_of_undying", 10), item("enchanted_golden_apple", 9), item("netherite_ingot", 7), item("diamond_block", 10, 1, 2),
        item("trident", 5, functions=magic(20, 30)), item("heart_of_the_sea", 3), item("netherite_upgrade_smithing_template", 8)],
    "n": gear("netherite", 2, 20, 30, ARMOR + " " + TOOLS) + [
        item("netherite_ingot", 14, 1, 2), item("enchanted_golden_apple", 10, 1, 2), item("totem_of_undying", 8),
        item("wither_skeleton_skull", 8, 1, 2), item("heavy_core", 3), item("diamond_block", 9, 1, 3), item("beacon", 1)],
    "e": gear("netherite", 3, 25, 39, ARMOR + " " + TOOLS) + [
        item("elytra", 14), item("netherite_ingot", 14, 1, 3), item("enchanted_golden_apple", 11, 1, 3), item("totem_of_undying", 9, 1, 2),
        item("diamond_block", 9, 2, 4), item("dragon_head", 4), item("nether_star", 3), item("mace", 2, functions=magic(20, 30))],
}


def legend(name, title, lore, enchants, *bonus):
    """Món có tên riêng: phù phép vượt mức thường một bậc và cộng thêm chỉ số. bonus: (thuộc tính, phép cộng, số, chỗ mặc)."""
    fns = [fn("set_name", target="custom_name", name={"text": title, "color": "gold", "bold": True, "italic": False}),
           fn("set_lore", mode="replace_all", lore=[{"text": lore, "color": "gray", "italic": True},
                                                   {"text": "Huyền thoại", "color": "light_purple", "italic": False}]),
           fn("set_enchantments", enchantments={"minecraft:" + k: v for k, v in enchants.items()})]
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


def dump(rel, data):
    p = PACK / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, indent=1), encoding="utf-8")


def chance(table, percent):
    w = round(percent * 100)
    return {"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": table, "weight": w}]
            + ([{"type": "minecraft:empty", "weight": 10000 - w}] if w < 10000 else [])}


def main():
    vanilla = mojang_jar(ROOT / ".ai-tmp" / "server-26.4.1.jar")
    tables = {tid: (name, t) for tid, name, t in chest_tables(vanilla)}
    for jar in sorted((ROOT / "server-mods").glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            for tid, name, table in chest_tables(z):
                tables.setdefault(tid, (name, table))

    shutil.rmtree(PACK, ignore_errors=True)
    fmt = json.loads(vanilla.read("version.json"))["pack_version"]
    major, minor = fmt.get("data_major", fmt.get("data")), fmt.get("data_minor", 0)
    dump("pack.mcmeta", {"pack": {"description": "Loot thuong theo the gioi va do kho", "min_format": [major, minor],
                                  "max_format": [major, minor]}})
    chest = lambda *pools: {"type": "minecraft:chest", "pools": list(pools)}
    for dim, tiers in ODDS.items():
        for kind, rows in (("kha", GOOD), ("hiem", RARE), ("su_thi", EPIC), ("huyen_thoai", LEGEND)):
            dump(f"data/bonus/loot_table/{dim}/{kind}.json", chest({"rolls": 1, "entries": rows[dim]}))
        for tier, (rolls, rare, epic, leg) in tiers.items():
            dump(f"data/bonus/loot_table/{dim}/bac{tier}.json", chest(
                {"rolls": rolls, "entries": GOOD[dim]}, chance(f"bonus:{dim}/hiem", rare), chance(f"bonus:{dim}/su_thi", epic),
                chance(f"bonus:{dim}/huyen_thoai", leg)))

    inner = {r for _, t in tables.values() for r in referenced(t)}
    done = []
    for tid, (name, table) in sorted(tables.items()):
        if tid in inner or any(s in tid for s in SKIP):
            continue
        dim, tier = place_of(tid)
        patched = modernize(table)
        patched["pools"] = patched.get("pools", []) + [
            {"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": f"bonus:{dim}/bac{tier}"}]}]
        dump(name, patched)
        done.append(f"{dim}{tier} {tid}")
    for ns, tiers in FIXED.items():  # tên viết sai thì báo ngay
        assert not (bad := {n for t in tiers.values() for n in t.split()} - {d.split(":", 1)[1] for d in done if f" {ns}:" in d}), (ns, bad)
    (ROOT / ".ai-tmp" / "loot-tables.txt").write_text("\n".join(done) + "\n", encoding="utf-8", newline="\n")
    print("tables:", len(done), {k: sum(d.startswith(k) for d in done) for k in sorted({d[:2] for d in done})})


if __name__ == "__main__":
    main()
