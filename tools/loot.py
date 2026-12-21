"""Sinh datapack thưởng 4 bậc: giữ NGUYÊN loot gốc (vanilla + mod công trình), chỉ nối thêm đúng 1 pool.

Dùng: python -I tools/loot.py <server-26.4.1.jar của Mojang>
"""
import io, json, pathlib, shutil, sys, urllib.request, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = ROOT / "datapacks" / "bonusloot"
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
SKIP = ("dispenser", "pot", "spawn_bonus_chest", "trial_chambers/spawner", "trial_chambers/entrance")
TIERS = {
    4: ("ancient_city", "end_city", "treasure", "ominous", "reward_rare", "reward_unique", "mansion"),
    3: ("bastion", "stronghold", "nether", "fortress", "trial_chambers", "reward", "end"),
    2: ("temple", "pyramid", "mineshaft", "dungeon", "outpost", "monument", "shipwreck", "portal", "ruin", "tower",
        "igloo", "ocean"),
}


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
            if table.get("type", "").removeprefix("minecraft:") == "chest":
                yield f"{parts[1]}:{'/'.join(parts[3:])[:-5]}", name, table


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


def tier_of(table_id):
    path = table_id.split(":", 1)[1]
    return next((t for t, keys in TIERS.items() if any(k in path for k in keys)), 1)


def item(name, weight, low=1, high=1, functions=None):
    fns = list(functions if isinstance(functions, list) else [functions] if functions else [])
    if high > 1:
        fns.append({"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}})
    entry = {"type": "minecraft:item", "name": "minecraft:" + name, "weight": weight}
    if fns:
        entry["modifier"] = fns
    return entry


def tier_tables(enchant):
    """enchant: hàm phù phép chép nguyên từ loot vanilla (đúng cú pháp của phiên bản này)."""
    book = lambda w: item("book", w, functions=enchant)
    return {
        1: [item("bread", 30, 2, 5), item("iron_ingot", 25, 1, 4), item("torch", 20, 4, 12), item("arrow", 15, 4, 12),
            item("emerald", 8, 1, 3), item("diamond", 2)],
        2: [item("iron_ingot", 25, 3, 7), item("gold_ingot", 20, 2, 6), item("emerald", 18, 2, 6),
            item("golden_apple", 10), item("experience_bottle", 12, 3, 8), item("diamond", 9, 1, 3), book(8),
            item("name_tag", 4), item("saddle", 4)],
        3: [item("diamond", 25, 2, 5), book(25), item("golden_apple", 16, 1, 3), item("ender_pearl", 14, 2, 6),
            item("experience_bottle", 12, 8, 16), item("netherite_scrap", 6), item("totem_of_undying", 4),
            item("enchanted_golden_apple", 2)],
        4: [item("diamond", 22, 4, 9), book(22), item("netherite_scrap", 16, 1, 3), item("totem_of_undying", 10),
            item("enchanted_golden_apple", 8), item("netherite_upgrade_smithing_template", 7),
            item("diamond_block", 6), item("netherite_ingot", 5), item("trident", 2), item("elytra", 2)],
    }


def dump(rel, data):
    p = PACK / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, indent=1), encoding="utf-8")


def main():
    vanilla = mojang_jar(ROOT / ".ai-tmp" / "server-26.4.1.jar")
    tables = {tid: (name, t) for tid, name, t in chest_tables(vanilla)}
    library = tables["minecraft:chests/stronghold_library"][1]
    enchant = next(e["modifier"] for pool in library["pools"] for e in pool["entries"]
                   if e.get("name") == "minecraft:book" and "enchant" in json.dumps(e.get("modifier", "")))
    for jar in sorted((ROOT / "server-mods").glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            for tid, name, table in chest_tables(z):
                tables.setdefault(tid, (name, table))

    shutil.rmtree(PACK, ignore_errors=True)
    fmt = json.loads(vanilla.read("version.json"))["pack_version"]
    major, minor = fmt.get("data_major", fmt.get("data")), fmt.get("data_minor", 0)
    dump("pack.mcmeta", {"pack": {"description": "Loot thuong 4 bac", "min_format": [major, minor],
                                  "max_format": [major, minor]}})
    for tier, entries in tier_tables(enchant).items():
        dump(f"data/bonus/loot_table/tier{tier}.json",
             {"type": "minecraft:chest", "pools": [{"rolls": 2 if tier == 4 else 1, "entries": entries}]})

    inner = {r for _, t in tables.values() for r in referenced(t)}
    done = []
    for tid, (name, table) in sorted(tables.items()):
        if tid in inner or any(s in tid for s in SKIP):
            continue
        tier = tier_of(tid)
        patched = dict(table)
        patched["pools"] = table.get("pools", []) + [
            {"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": f"bonus:tier{tier}"}]}]
        dump(name, patched)
        assert json.loads((PACK / name).read_text(encoding="utf-8"))["pools"][:-1] == table.get("pools", [])
        done.append(f"{tier} {tid}")
    (ROOT / ".ai-tmp" / "loot-tables.txt").write_text("\n".join(done) + "\n", encoding="utf-8", newline="\n")
    print("tables:", len(done), {t: sum(d.startswith(str(t)) for d in done) for t in (1, 2, 3, 4)})


if __name__ == "__main__":
    main()
