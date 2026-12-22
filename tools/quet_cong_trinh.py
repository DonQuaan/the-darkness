"""Đo công trình trong thế giới đã sinh: số lượng, khoảng cách, đè nhau, rương loot của từng loại.

Dùng:
  python -I tools/quet_cong_trinh.py <thư mục region> [tệp kết quả .json]   đo một chiều
  python -I tools/quet_cong_trinh.py --thieu a.json b.json ...             loại có trong lưới (datapack + mod) mà chưa chiều nào mọc
"""
import collections, io, json, math, multiprocessing as mp, pathlib, re, struct, sys, zipfile, zlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
SKIP = {"sections", "Heightmaps", "block_ticks", "fluid_ticks", "PostProcessing", "References", "blending_data", "carving_mask"}
SIZE = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}
FORM = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}
DECO = ("ore_shard", "fossil", "buried_treasure")
# công trình "nhỏ/ngầm": không tính vào mật độ đáng ghé và cặp đè lớn (hầm mỏ chạy dưới mọi thứ, giếng/đống đồ chỉ vài block)
SMALL = re.compile(r"mineshaft|ruined_portal|well|fossil|ore_shard|buried_treasure|ocean_decor|bench|pile|log_|haystack|lamp|pond|"
                   r"fountain|tree|boulder|rock|statue|campsite|camp_|grain_bin|wooden_cross|letter|lantern|duck|pump|stalls|paths|"
                   r"endscraps|ruined_pillar|enderpin|ocean_ruin|shipwreck|nether_fossil|rubble")


def parse(d):
    i = 0
    unpack = struct.unpack_from

    def text():
        nonlocal i
        n = unpack(">H", d, i)[0]
        i += 2 + n
        return d[i - n:i].decode("utf-8", "replace")

    def value(t, keep):
        nonlocal i
        if t in SIZE:
            i += SIZE[t]
            return unpack(FORM[t], d, i - SIZE[t])[0]
        if t == 8:
            return text()
        if t in (7, 11, 12):
            n = unpack(">i", d, i)[0]
            i += 4
            r = unpack(f">{n}i", d, i) if t == 11 and keep else None
            i += n * {7: 1, 11: 4, 12: 8}[t]
            return r
        if t == 9:
            e, n = d[i], unpack(">i", d, i + 1)[0]
            i += 5
            if e in SIZE and not keep:
                i += n * SIZE[e]
                return None
            return [value(e, keep) for _ in range(n)]
        o = {}
        while True:
            t2 = d[i]
            i += 1
            if t2 == 0:
                return o
            k = text()
            x = value(t2, keep and k not in SKIP)
            if keep:
                o[k] = x

    t = d[0]
    i = 1
    text()
    return value(t, True)


def region(p):
    b = pathlib.Path(p).read_bytes()
    starts, chests, n = [], [], 0
    for k in range(1024):
        o = struct.unpack_from(">I", b, k * 4)[0]
        if not o:
            continue
        a = (o >> 8) * 4096
        length, kind = struct.unpack_from(">IB", b, a)
        raw = b[a + 5:a + 4 + length]
        r = parse(zlib.decompress(raw) if kind == 2 else raw)
        if not str(r.get("status", r.get("Status", ""))).endswith("full"):
            continue
        n += 1
        for name, q in (r.get("structures") or {}).get("starts", {}).items():
            boxes = [c["BB"] for c in q.get("Children", []) if c.get("BB")]
            if boxes:
                starts.append((name, [(min if j < 3 else max)(x[j] for x in boxes) for j in range(6)], boxes))
        for e in r.get("block_entities") or []:
            if e.get("LootTable"):
                chests.append((e["LootTable"], e["x"], e["y"], e["z"]))
    return n, starts, chests


def hit(a, b):
    return all(a[j] <= b[j + 3] and b[j] <= a[j + 3] for j in range(3))


def short(name):
    return name.replace("repurposed_structures", "RS").replace("minecraft:", "")


def expected():
    """Mọi công trình mà lưới hiện hành (datapack ghi đè mod) cho phép mọc."""
    sets = {}
    for jar in sorted((ROOT / "server-mods").glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            for f in z.namelist():
                m = re.fullmatch(r"data/([^/]+)/worldgen/structure_set/(.+)\.json", f)
                if m:
                    sets[f"{m[1]}:{m[2]}"] = json.loads(z.read(f))
    for f in (ROOT / "datapacks").glob("*/data/*/worldgen/structure_set/**/*.json"):
        parts = f.relative_to(ROOT / "datapacks").parts
        sets[f"{parts[2]}:{'/'.join(parts[4:])[:-5]}"] = json.loads(f.read_text(encoding="utf-8"))
    return {s["structure"] for v in sets.values() for s in v["structures"]}


def data_files():
    """Mọi tệp data/*.json của vanilla và mod (mod ghi đè vanilla)."""
    outer = zipfile.ZipFile(ROOT / ".ai-tmp" / "server-26.4.1.jar")
    vanilla = zipfile.ZipFile(io.BytesIO(outer.read(next(n for n in outer.namelist() if n.startswith("META-INF/versions/") and n.endswith(".jar")))))
    files = {}
    for z in [vanilla] + [zipfile.ZipFile(j) for j in sorted((ROOT / "server-mods").glob("*.jar"))]:
        for n in z.namelist():
            if n.startswith("data/") and n.endswith(".json"):
                files[n] = z.read(n)
    return files


def biome_count(files, structure, memo={}):
    """Số biome mà công trình này được phép mọc (0 = thẻ rỗng/thiếu: không bao giờ mọc)."""
    def tag(name):
        ns, _, path = name.lstrip("#").partition(":")
        if name in memo:
            return memo[name]
        memo[name] = set()
        out = set()
        for pre in ("tags/worldgen/biome", "tags/biome"):
            raw = files.get(f"data/{ns}/{pre}/{path}.json")
            for v in json.loads(raw)["values"] if raw else []:
                v = v if isinstance(v, str) else v["id"]
                out |= tag(v) if v.startswith("#") else {v}
        memo[name] = out
        return out

    ns, _, path = structure.partition(":")
    raw = files.get(f"data/{ns}/worldgen/structure/{path}.json")
    if not raw:
        return -1
    b = json.loads(raw).get("biomes", [])
    return len(tag(b) if isinstance(b, str) and b.startswith("#") else {b} if isinstance(b, str) else set(b))


def missing(paths):
    seen = set()
    for p in paths:
        seen |= set(json.loads(pathlib.Path(p).read_text(encoding="utf-8"))["count"])
    want = expected()
    never = sorted(want - seen)
    files = data_files()
    print(f"có trong lưới {len(want)}, đã thấy {len(want & seen)}, chưa thấy {len(never)} (số trong ngoặc = số biome cho phép; 0 là lỗi cấu hình):")
    by = collections.defaultdict(list)
    for s in never:
        by[s.split(":")[0]].append(f"{s.split(':', 1)[1]}({biome_count(files, s)})")
    for ns, names in sorted(by.items()):
        print(f"  {ns} ({len(names)}):", " ".join(names))


def main():
    files = [str(f) for f in pathlib.Path(sys.argv[1]).glob("*.mca") if f.stat().st_size > 8192]
    with mp.Pool(8) as pool:
        parts = pool.map(region, files, chunksize=1)
    n = sum(r[0] for r in parts)
    every = [s for r in parts for s in r[1]]
    chests = [c for r in parts for c in r[2]]
    main_ = [s for s in every if not any(k in s[0] for k in DECO)]
    big = [s for s in main_ if not SMALL.search(s[0])]
    count = collections.Counter(s[0] for s in every)
    mid = [((s[1][0] + s[1][3]) / 2, (s[1][2] + s[1][5]) / 2) for s in big]
    near = sorted(min((math.dist(a, b) for j, b in enumerate(mid) if j != i), default=0) for i, a in enumerate(mid)) or [0]
    clash, clash_big = collections.Counter(), collections.Counter()
    for i, a in enumerate(main_):
        for b in main_[:i]:
            if hit(a[1], b[1]) and any(hit(x, y) for x in a[2] for y in b[2]):
                pair = " x ".join(sorted((short(a[0]), short(b[0]))))
                clash[pair] += 1
                if not SMALL.search(a[0]) and not SMALL.search(b[0]):
                    clash_big[pair] += 1
    per10k = lambda k: k / max(n, 1) * 1e4
    print(f"{n} chunk; mọi công trình {len(main_)} = {per10k(len(main_)):.0f}/10k chunk; đáng ghé (lớn) {len(big)} = {per10k(len(big)):.1f}/10k chunk; "
          f"cái lớn gần nhất cách (10/50/90%) {near[len(near) // 10]:.0f}/{near[len(near) // 2]:.0f}/{near[len(near) * 9 // 10]:.0f} block")
    print(f"cặp đè: lớn x lớn {sum(clash_big.values())}, tính cả nhỏ/hầm {sum(clash.values())}")
    print("đè lớn:", clash_big.most_common(12))
    print("đè (mọi loại):", clash.most_common(8))
    ns = collections.Counter(s[0].split(":")[0] for s in big)
    print("lớn theo mod:", " ".join(f"{short(k)}={v}" for k, v in ns.most_common()))
    print(" ".join(f"{short(k)}={v}" for k, v in count.most_common()))
    per, outside = collections.defaultdict(collections.Counter), collections.Counter()
    for t, *at in chests:
        owner = next((s[0] for s in main_ if any(all(p[j] <= at[j] <= p[j + 3] for j in range(3)) for p in s[2])), None)
        if owner:
            per[owner][t] += 1
        else:
            outside[t.split(":")[0]] += 1
    print("rương:", len(chests), "ngoài công trình:", sum(outside.values()), dict(outside.most_common(6)))
    if len(sys.argv) > 2:
        pathlib.Path(sys.argv[2]).write_text(json.dumps({
            "chunks": n, "count": count, "chests": per, "big": len(big), "near": [near[len(near) // 10], near[len(near) // 2], near[len(near) * 9 // 10]],
            "clash_big": clash_big, "clash": clash, "outside": outside}), encoding="utf-8")


if __name__ == "__main__":
    if sys.argv[1] == "--thieu":
        missing(sys.argv[2:])
    else:
        main()
