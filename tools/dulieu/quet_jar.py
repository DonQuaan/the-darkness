"""Chỉ đọc: liệt kê mọi công trình (vanilla, mod, datapack), đi theo jigsaw/NBT để lấy loot table, spawner, thực thể.
Tổng ở đây là của MỌI mảnh có thể ghép; tools/tao_congtrinh.py --doc-jar tự gọi file này rồi ghép thử để ra số của một công trình.
Chạy riêng: python -I tools/dulieu/quet_jar.py <file ra>"""
import collections, gzip, io, json, math, os, pathlib, re, sys, zipfile
sys.dont_write_bytecode = True
ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from quet_cong_trinh import parse
from loot import place_of, NOT_CHEST, SKIP

files, owner = {}, {}
def add(z, mod):
    for n in z.namelist():
        if n.startswith("data/") and n.endswith((".json", ".nbt")):
            files[n] = z.read(n); owner.setdefault(n, []).append(mod)
        elif n.startswith("META-INF/jars/") and n.endswith(".jar"):
            add(zipfile.ZipFile(io.BytesIO(z.read(n))), mod)
add(zipfile.ZipFile(ROOT / "bridge/lib/server-26.4.1.jar"), "vanilla")
MODS = os.environ.get("DQ_MODS", "server-mods")  # server-mods-moi: bộ mod đang thử
for j in sorted((ROOT / MODS).glob("*.jar")): add(zipfile.ZipFile(j), j.name)
for j in sorted((ROOT / MODS.replace("mods", "datapacks")).glob("*.zip")): add(zipfile.ZipFile(j), j.name)
for d in sorted((ROOT / "datapacks").iterdir()):
    for p in (d / "data").rglob("*"):
        if p.suffix in (".json", ".nbt"):
            n = p.relative_to(d).as_posix(); files[n] = p.read_bytes(); owner.setdefault(n, []).append("datapack:" + d.name)

def rid(s):
    s = s.lstrip("#"); return s if ":" in s else "minecraft:" + s
def path(kind, i, ext="json"):
    ns, p = rid(i).split(":", 1); return f"data/{ns}/{kind}/{p}.{ext}"
def js(n):
    try: return json.loads(files[n])
    except Exception: return None
def ids(kind):
    for n in files:
        m = re.fullmatch(rf"data/([^/]+)/{kind}/(.+)\.json", n)
        if m: yield f"{m[1]}:{m[2]}", n

memo = {}
def tag(i):
    i = rid(i)
    if i in memo: return memo[i]
    memo[i] = out = set()
    j = js(path("tags/worldgen/biome", i))
    for v in (j or {}).get("values", []):
        v = v if isinstance(v, str) else v["id"]
        out |= tag(v) if v.startswith("#") else {v}
    return out

# bộ công trình: datapack ghi đè mod
sets = {i: js(n) for i, n in ids("worldgen/structure_set")}
in_set = collections.defaultdict(list)
for i, v in sets.items():
    if not v: continue
    tot = sum(e["weight"] for e in v["structures"])
    pl = v["placement"]
    for e in v["structures"]:
        in_set[rid(e["structure"])].append({"bo": i, "trongSo": e["weight"], "tyLe": round(e["weight"] / tot, 4), "spacing": pl.get("spacing"), "kieu": pl["type"]})

def nbt_of(tpl):
    n = path("structure", tpl, "nbt")
    if n not in files: n = path("structures", tpl, "nbt")
    if n not in files: return None
    raw = files[n]
    try: return parse(gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw)
    except Exception: return None

def strings(node, key, out):
    if isinstance(node, dict):
        for k, v in node.items():
            if k in key and isinstance(v, str): out.append(v)
            else: strings(v, key, out)
    elif isinstance(node, list):
        for v in node: strings(v, key, out)

BOSS_LOAI = {b["loai"] for b in json.loads((ROOT / "cauhinh/quantri-boss.json").read_text(encoding="utf-8"))["boss"]
             if not (set(b) & {"the", "nbt", "ten", "mauTu"})}
BOSS_THE = [(b["hien"], t) for b in json.loads((ROOT / "cauhinh/quantri-boss.json").read_text(encoding="utf-8"))["boss"]
            for t in ([b.get("the")] if isinstance(b.get("the"), str) else b.get("the") or [])]
tmemo = {}
def boss_the(blob):
    return {h for h, t in BOSS_THE if t.encode() in blob}

def template(t):
    if t in tmemo: return tmemo[t]
    r = tmemo[t] = {"loot": collections.Counter(), "spawner": collections.Counter(), "thucThe": collections.Counter(), "pool": set(), "size": None, "trial": 0, "boss": set()}
    d = nbt_of(t)
    if d is None: return r
    r["size"] = d.get("size")
    n = path("structure", t, "nbt"); raw = files.get(n) or files[path("structures", t, "nbt")]
    r["boss"] |= boss_the(gzip.decompress(raw) if raw[:2] == bytes([31, 139]) else raw)
    def walk(x):
        if isinstance(x, dict):
            if isinstance(x.get("LootTable"), str): r["loot"][rid(x["LootTable"])] += 1
            if isinstance(x.get("loot_table"), str): r["loot"][rid(x["loot_table"])] += 1
            if isinstance(x.get("pool"), str) and x["pool"] != "minecraft:empty": r["pool"].add(rid(x["pool"]))
            sd = x.get("SpawnData") or x.get("spawn_data")
            found = []
            for s in ([sd] if isinstance(sd, dict) else []) + [p.get("data") for p in (x.get("SpawnPotentials") or x.get("spawn_potentials") or []) if isinstance(p, dict)]:
                e = (s or {}).get("entity") if isinstance(s, dict) else None
                if e and e.get("id"): found.append(rid(e["id"]))
            for f in set(found): r["spawner"][f] += 1
            for k in ("normal_config", "ominous_config"):
                if k in x:
                    r["trial"] += k == "normal_config"
                    c = x[k]
                    c = js(path("trial_spawner", c)) if isinstance(c, str) else c
                    r["boss"] |= boss_the(json.dumps(c).encode())
                    for p in (c or {}).get("spawn_potentials", []):
                        e = p.get("data", {}).get("entity", {}).get("id")
                        if e: r["spawner"][rid(e)] += 1
            for v in x.values(): walk(v)
        elif isinstance(x, list):
            for v in x: walk(v)
    walk(d.get("blocks", []))
    for e in d.get("entities", []) or []:
        i = (e.get("nbt") or {}).get("id")
        if i: r["thucThe"][rid(i)] += 1
    return r

pmemo = {}
def pool(p):
    """(templates, loot từ processor, pool fallback)"""
    if p in pmemo: return pmemo[p]
    r = pmemo[p] = (set(), set(), set())
    j = js(path("worldgen/template_pool", p))
    if not j: return r
    if j.get("fallback") and j["fallback"] != "minecraft:empty": r[2].add(rid(j["fallback"]))
    def el(e):
        if "location" in e and isinstance(e["location"], str): r[0].add(rid(e["location"]))
        pr = e.get("processors")
        if isinstance(pr, str): pr = js(path("worldgen/processor_list", pr))
        out = []; strings(pr, ("loot_table",), out); r[1].update(map(rid, out))
        for c in e.get("elements", []): el(c)
    for e in j.get("elements", []): el(e["element"])
    return r

def explore(start):
    seen, todo, tpl, extra = set(), [rid(start)], set(), set()
    while todo and len(seen) < 3000:
        p = todo.pop()
        if p in seen: continue
        seen.add(p)
        t, lo, fb = pool(p); extra |= lo; todo += fb
        for x in t:
            tpl.add(x); todo += template(x)["pool"] - seen
    return tpl, extra

# công trình viết cứng trong mã (không có NBT/jigsaw): bảng loot ghi tay theo vanilla
C = "minecraft:chests/"
CUNG = {"minecraft:end_city": ["end_city_treasure"], "minecraft:fortress": ["nether_bridge"], "minecraft:mansion": ["woodland_mansion"],
        "minecraft:stronghold": ["stronghold_library", "stronghold_corridor", "stronghold_crossing"], "minecraft:desert_pyramid": ["desert_pyramid"],
        "minecraft:jungle_pyramid": ["jungle_temple"], "minecraft:mineshaft": ["abandoned_mineshaft"], "minecraft:mineshaft_mesa": ["abandoned_mineshaft"],
        "minecraft:monument": [], "minecraft:swamp_hut": [], "minecraft:buried_treasure": ["buried_treasure"], "minecraft:nether_fossil": []}
CUNG_MOB = {"minecraft:fortress": (["minecraft:blaze"], []), "minecraft:stronghold": (["minecraft:silverfish"], []),
            "minecraft:mineshaft": (["minecraft:cave_spider"], []), "minecraft:mineshaft_mesa": (["minecraft:cave_spider"], []),
            "minecraft:monument": ([], ["minecraft:elder_guardian", "minecraft:guardian"]), "minecraft:mansion": ([], ["minecraft:vindicator", "minecraft:evoker"]),
            "minecraft:end_city": ([], ["minecraft:shulker"]), "minecraft:swamp_hut": ([], ["minecraft:witch"])}

MOD_BOSS = {"elkonia", "elkonia_pc", "illager_arena", "mcendgame", "roguelike", "roguelike_dungeons"}
TU = ("fortress", "bastion", "monument", "ancient_city", "stronghold", "end_city", "trial_chamber", "mansion", "boss", "arena")

out = []
for sid, n in sorted(ids("worldgen/structure")):
    j = js(n)
    if not j: continue
    ns, p = sid.split(":", 1)
    b = j.get("biomes", [])
    bs = tag(b) if isinstance(b, str) and b.startswith("#") else {b} if isinstance(b, str) else set().union(*[tag(x) if x.startswith("#") else {x} for x in b]) if b else set()
    sp0 = j.get("start_pool") or j.get("template")
    tpl, extra = explore(sp0) if isinstance(sp0, str) else (set(), set())
    if not tpl:  # không jigsaw: đoán template theo thư mục cùng tên
        base = p.split("/")[0]
        tpl = {m[1] + ":" + m[2] for k in files for m in [re.fullmatch(rf"data/({ns})/structures?/(.+)\.nbt", k)] if m and (m[2] == base or m[2].startswith(base + "/"))}
    loot, sp, tt, trial, size = collections.Counter(), collections.Counter(), collections.Counter(), 0, 0
    boss_thay = set()
    for t in tpl:
        r = template(t)
        boss_thay |= r["boss"]
        loot.update(r["loot"]); sp.update(r["spawner"]); tt.update(r["thucThe"]); trial += r["trial"]
    for x in extra: loot[x] += 1
    if ns == "minecraft":
        for k, v in (("ruined_portal", ["ruined_portal"]), ("shipwreck", ["shipwreck_supply", "shipwreck_treasure", "shipwreck_map"]), ("ocean_ruin", ["underwater_ruin_small", "underwater_ruin_big"])):
            if p.startswith(k):
                for x in v: loot[C + x] += 1
    if ns == "repurposed_structures" and p.startswith("mansion_"):
        w = p[8:]
        for k in files:
            if re.fullmatch(rf"data/repurposed_structures/loot_table/chests/mansions/{w}(_storage)?\.json", k): loot["repurposed_structures:chests/mansions/" + k.rsplit("/", 1)[1][:-5]] += 1
        tt["minecraft:vindicator"] += 1; tt["minecraft:evoker"] += 1
    for x in CUNG.get(sid, []): loot[C + x] += 1
    hm = CUNG_MOB.get(sid)
    if hm:
        for m in hm[0]: sp[m] += 1
        for m in hm[1]: tt[m] += 1
    over = sorted({rid(m["type"]) for o in j.get("spawn_overrides", {}).values() for m in o.get("spawns", [])})
    chests = [t for t in loot if not NOT_CHEST.search(t.split(":", 1)[1]) and not any(s in t for s in SKIP)]
    tiers = collections.Counter(place_of(t)[1] for t in chests)
    bac = max(tiers) if tiers else None
    bs = {rid(x) for x in bs}
    nether = any("nether" in x or x.split(":")[1] in ("crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas") for x in bs) or bs & tag("minecraft:is_nether")
    end = bs & tag("minecraft:is_end") or any(x.split(":")[1].startswith("end_") or x == "minecraft:the_end" for x in bs)
    chieu = "nether" if nether else "end" if end else "overworld"
    boss = ns in MOD_BOSS or any(k in p for k in TU)
    ts = json.dumps([sorted(tt), sorted(sp)])
    bosses = sorted((set(tt) | set(sp)) & BOSS_LOAI)
    # boss thật (phải đánh một con trùm), khác cờ coBoss rộng của BanDo
    BOSS_CUNG = {"minecraft:ancient_city": "Warden", "minecraft:monument": "Elder Guardian"}
    that = set(boss_thay) | ({BOSS_CUNG[sid]} if sid in BOSS_CUNG else set()) | ({p.rsplit("_", 1)[0]} if False else set())
    if ns == "repurposed_structures" and p.startswith("ancient_city"): that.add("Warden")
    if ns == "repurposed_structures" and p.startswith("monument"): that.add("Elder Guardian")
    if ns in ("elkonia", "elkonia_pc", "illager_arena"): that.add("boss của " + ns)
    that |= {t for t in bosses if t in ("friendsandfoes:wildfire", "minecraft:elder_guardian")}
    so_sp = sum(sp.values()) + trial
    co_gi = bool(chests or sp or tt or over or trial)
    nguy = any(k in p for k in ("fortress", "bastion", "mansion", "stronghold", "end_city", "trial_chambers"))
    # cấp thử thách tính theo mối nguy, KHÔNG theo loot (bậc loot hiện riêng)
    THU = {"zombie", "skeleton", "spider", "cave_spider", "creeper", "drowned", "husk", "stray", "bogged", "witch", "pillager", "slime", "magma_cube", "silverfish", "piglin", "hoglin", "guardian", "shulker", "phantom", "zombie_villager", "enderman", "breeze"}
    TINH = {"vindicator", "evoker", "ravager", "piglin_brute", "blaze", "wither_skeleton", "elder_guardian", "illusioner", "vex", "ghast", "warden", "wither"}
    ten = lambda x: x.split(":")[1]
    thuong_n = sum(v for k, v in tt.items() if ten(k) in THU); tinh_n = sum(v for k, v in tt.items() if ten(k) in TINH)
    sp_ngu = sum(v for k, v in sp.items() if ten(k) in THU | TINH or ":" in k and not k.startswith("minecraft:"))
    diem = 2 * min(sp_ngu, 6) + min(thuong_n, 20) * 0.3 + min(tinh_n, 10) * 1.0 + 2 * min(trial, 4)
    diem += 6 if nguy else 0
    diem += 2 if any(ten(x) in THU | TINH for x in over) else 0
    diem += 2 if chieu != "overworld" and co_gi else 0
    diem = round(diem, 1)
    cap = 5 if that else 4 if diem >= 12 else 3 if diem >= 6 else 2 if diem >= 2 else 1 if co_gi else 0
    out.append({"capDeXuat": cap, "diemNguy": diem, "quaiDatSan": thuong_n + tinh_n, "quaiTinhNhue": tinh_n, "bossThat": sorted(that), "soSpawner": so_sp,
                "id": sid, "mod": [m for m in owner[n]][0], "ghiDe": owner[n][1:], "chieu": chieu, "soBiome": len(bs), "biome": sorted(bs)[:12],
                "trongBo": in_set.get(sid, []), "moc": bool(in_set.get(sid)) and bool(bs),
                "bacLoot": bac, "soRuongTheoBac": {str(k): v for k, v in sorted(tiers.items())}, "bangLoot": sorted(loot),
                "spawner": dict(sp.most_common()), "trialSpawner": trial, "thucThe": dict(tt.most_common()), "quaiSinhThem": over,
                "coBossTheoBanDo": boss, "bossTrongDuLieu": bosses, "soManh": len(tpl), "kieu": j.get("type"),
                "coBang": bool(tpl or CUNG.get(sid) is not None)})
pathlib.Path(sys.argv[1]).write_text(json.dumps({"_": "sinh bởi tools/dulieu/quet_jar.py; moc=false nghĩa là không nằm trong bộ công trình nào hoặc biome rỗng", "tong": len(out), "congTrinh": out}, ensure_ascii=False, indent=1), encoding="utf-8")
m = [o for o in out if o["moc"]]
print("tong", len(out), "moc", len(m))
print("chieu", collections.Counter(o["chieu"] for o in m), "bac", collections.Counter(o["bacLoot"] for o in m))
print("mod", collections.Counter(o["id"].split(":")[0] for o in m))
print("khong template", sum(1 for o in m if not o["soManh"]), [o["id"] for o in m if not o["soManh"]][:40])
print("boss", [o["id"] for o in m if o["coBossTheoBanDo"]])
print("cap", sorted(collections.Counter(o["capDeXuat"] for o in m).items()))
for c in (5,4): print(c, [o["id"] for o in m if o["capDeXuat"]==c])
print("bossdl", [(o["id"], o["bossTrongDuLieu"]) for o in m if o["bossTrongDuLieu"]][:60])
