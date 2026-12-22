"""Đo công trình trong thế giới đã sinh: số lượng, khoảng cách, đè nhau, rương loot của từng loại.

Dùng: python -I tools/quet_cong_trinh.py <thư mục region> [tệp kết quả .json]
"""
import collections, json, math, multiprocessing as mp, pathlib, struct, sys, zlib

SKIP = {"sections", "Heightmaps", "block_ticks", "fluid_ticks", "PostProcessing", "References", "blending_data", "carving_mask"}
SIZE = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}
FORM = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}
DECO = ("ore_shard", "fossil", "buried_treasure")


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


def main():
    files = [str(f) for f in pathlib.Path(sys.argv[1]).glob("*.mca") if f.stat().st_size > 8192]
    with mp.Pool(8) as pool:
        parts = pool.map(region, files, chunksize=1)
    n = sum(r[0] for r in parts)
    every = [s for r in parts for s in r[1]]
    chests = [c for r in parts for c in r[2]]
    main_ = [s for s in every if not any(k in s[0] for k in DECO)]
    count = collections.Counter(s[0] for s in every)
    mid = [((s[1][0] + s[1][3]) / 2, (s[1][2] + s[1][5]) / 2) for s in main_]
    near = sorted(min((math.dist(a, b) for j, b in enumerate(mid) if j != i), default=0) for i, a in enumerate(mid)) or [0]
    clash = collections.Counter()
    for i, a in enumerate(main_):
        for b in main_[:i]:
            if hit(a[1], b[1]) and any(hit(x, y) for x in a[2] for y in b[2]):
                clash[" x ".join(sorted((a[0], b[0])))] += 1
    print(f"{n} chunk, {len(main_)} công trình = {len(main_) / max(n, 1) * 1e4:.0f}/10k chunk; cái gần nhất cách (10/50/90%) "
          f"{near[len(near) // 10]:.0f}/{near[len(near) // 2]:.0f}/{near[len(near) * 9 // 10]:.0f} block; đè nhau {sum(clash.values())}")
    print("đè:", clash.most_common(12))
    print(" ".join(f"{k.replace('repurposed_structures', 'RS').replace('minecraft:', '')}={v}" for k, v in count.most_common()))
    per, outside = collections.defaultdict(collections.Counter), 0
    for t, *at in chests:
        owner = next((s[0] for s in main_ if any(all(p[j] <= at[j] <= p[j + 3] for j in range(3)) for p in s[2])), None)
        if owner:
            per[owner][t] += 1
        else:
            outside += 1
    print("rương:", len(chests), "ngoài công trình:", outside)
    if len(sys.argv) > 2:
        pathlib.Path(sys.argv[2]).write_text(json.dumps({"chunks": n, "count": count, "chests": per}), encoding="utf-8")


if __name__ == "__main__":
    main()
