"""Sinh src/congtrinh.json (dữ liệu tĩnh cho trang bản đồ /ban-do) từ bốn file trong tools/dulieu/.

Dùng:  python -I tools/tao_congtrinh.py            dựng lại và kiểm
       python -I tools/tao_congtrinh.py --doc-jar  đọc lại jar/datapack khi đổi mod -> dulieu/nguon.json
       (mất 3-4 phút; gọi tools/dulieu/quet_jar.py rồi ghép thử; DQ_MODS=server-mods-moi: đọc bộ mod đang thử)
nguon.json: số liệu của MỘT công trình thật (ghép thử jigsaw nhiều lần), không phải tổng mọi mảnh có thể ghép,
            vì tổng làm giếng, hầm mỏ có kho mảnh lớn trông khó hơn hẳn thành trùm.
ten.json: tên tiếng Việt. capct.json: chỉnh tay (cấp, loot, boss, ghi chú). huongdan.json: hướng dẫn theo họ.
"""
import collections, gzip, heapq, io, json, os, pathlib, random, re, subprocess, sys, tempfile, zipfile

sys.dont_write_bytecode = True

ROOT = pathlib.Path(__file__).resolve().parent.parent
DL = ROOT / "tools" / "dulieu"
RA = ROOT / "src" / "congtrinh.json"
MODS = os.environ.get("DQ_MODS", "server-mods")  # server-mods-moi: bộ mod đang thử


def doc(ten):
    return json.loads((DL / ten).read_text(encoding="utf-8"))


# ───────────────────────── đọc jar, ghép thử ─────────────────────────
# dấu nhận boss trong NBT/trial spawner (khớp cauhinh/quantri-boss.json) -> tên hiện cho người chơi
DAU_BOSS = {
    b"dnt_phantom_boss": "Trùm Phantom", b"dnt_shulker_boss": "Trùm Shulker", b"dnt_breeze_boss": "Trùm Breeze",
    b"dnt_ghast_boss": "Trùm Ghast", b"dnt_cave_spider_boss": "Trùm Nhện hang",
    b"Mater Octavia": "Mater Octavia", b"Pater Fidelis": "Pater Fidelis", b"Magister": "Magister", b"Tower Guardian": "Tower Guardian",
    b"rnt:internal/boss/borealis_archmage": "Đại pháp sư Borealis", b"rnt:internal/boss/slime_wizard": "Pháp sư Slime",
    b"rnt:internal/boss/krah-yan_aura": "Krah-Yan",
    b"elkonia.site.ice_queen": "Nữ Hoàng Băng", b"elkonia.site.hrodmar": "Hrodmar", b"elkonia.site.sigvar": "Sigvar",
    b"elkonia.site.solvi": "Solvi", b"elkonia.site.brynjar": "Brynjar", b"elkonia.site.corvenna": "Corvenna",
    b"elkonia.site.ulfrik": "Ulfrik", b"elkonia.site.quiet_guest": "Vị Khách Lặng Lẽ",
    b"elkonia_pc.wake_illusioner": "Ảo thuật sư Đỉnh Tháp",
}
HUONG = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
XOAY = (lambda x, y, z: (x, y, z), lambda x, y, z: (-z, y, x), lambda x, y, z: (-x, y, -z), lambda x, y, z: (z, y, -x))


def doc_jar(nguon_cu):
    sys.path.insert(0, str(ROOT / "tools"))
    from quet_cong_trinh import parse
    files = {}

    def add(z):
        for n in z.namelist():
            if n.startswith("data/") and n.endswith((".json", ".nbt")):
                files[n] = z.read(n)
            elif n.startswith("META-INF/jars/") and n.endswith(".jar"):
                add(zipfile.ZipFile(io.BytesIO(z.read(n))))

    add(zipfile.ZipFile(ROOT / "bridge/lib/server-26.4.1.jar"))
    for j in sorted((ROOT / MODS).glob("*.jar")) + sorted((ROOT / MODS.replace("mods", "datapacks")).glob("*.zip")):
        add(zipfile.ZipFile(j))
    for d in sorted((ROOT / "datapacks").iterdir()):
        for p in (d / "data").rglob("*"):
            if p.suffix in (".json", ".nbt"):
                files[p.relative_to(d).as_posix()] = p.read_bytes()

    def rid(s):
        s = s.lstrip("#")
        return s if ":" in s else "minecraft:" + s

    def js(kind, i):
        ns, p = rid(i).split(":", 1)
        try:
            return json.loads(files[f"data/{ns}/{kind}/{p}.json"])
        except (KeyError, ValueError):
            return None

    def dau(blob):
        return {t for d, t in DAU_BOSS.items() if d in blob}

    nho = {}

    def manh(t):
        """Nội dung một template: ô jigsaw, lồng quái, lồng thử thách, thực thể đặt sẵn, boss."""
        if t in nho:
            return nho[t]
        r = nho[t] = {"size": (1, 1, 1), "noi": [], "sp": collections.Counter(), "trial": 0, "tm": set(), "tt": collections.Counter(), "boss": set()}
        ns, p = t.split(":", 1)
        raw = files.get(f"data/{ns}/structure/{p}.nbt") or files.get(f"data/{ns}/structures/{p}.nbt")
        if raw is None:
            return r
        if raw[:2] == b"\x1f\x8b":
            raw = gzip.decompress(raw)
        d = parse(raw)
        r["boss"] = dau(raw)
        r["size"] = tuple(d.get("size") or (1, 1, 1))
        pal = d.get("palette") or (d.get("palettes") or [[]])[0]
        for b in d.get("blocks", []):
            x = b.get("nbt")
            if not x:
                continue
            tt = pal[b["state"]]
            if (tt.get("Name") or tt.get("id")) == "minecraft:jigsaw":  # 26.4 đổi Name/Properties thành id/properties
                truoc = (tt.get("Properties") or tt.get("properties") or {}).get("orientation", "north_up").split("_")[0]
                r["noi"].append((tuple(b["pos"]), HUONG[truoc], rid(x.get("pool", "minecraft:empty")),
                                 rid(x.get("name", "minecraft:empty")), rid(x.get("target", "minecraft:empty")),
                                 x.get("selection_priority", 0), x.get("placement_priority", 0)))
                continue
            sd = x.get("SpawnData") or x.get("spawn_data")
            ds = [sd] + [q.get("data") for q in (x.get("SpawnPotentials") or x.get("spawn_potentials") or []) if isinstance(q, dict)]
            co = {rid(e["id"]) for s in ds if isinstance(s, dict) for e in [s.get("entity")] if e and e.get("id")}
            if "normal_config" in x or "ominous_config" in x:
                r["trial"] += 1
                for k in ("normal_config", "ominous_config"):
                    c = x.get(k)
                    c = js("trial_spawner", c) if isinstance(c, str) else c
                    r["boss"] |= dau(json.dumps(c).encode())
                    if k == "normal_config":
                        co |= {rid(e) for q in (c or {}).get("spawn_potentials", []) for e in [q.get("data", {}).get("entity", {}).get("id")] if e}
                r["tm"] |= co
            else:
                for m in co:
                    r["sp"][m] += 1
        for e in d.get("entities") or []:
            i = (e.get("nbt") or {}).get("id")
            if i:
                r["tt"][rid(i)] += 1
        return r

    def phan_tu(e):
        """Phần tử pool -> danh sách template (rỗng = empty/feature)."""
        if isinstance(e.get("location"), str):
            return [rid(e["location"])]
        return [t for c in e.get("elements", []) for t in phan_tu(c)]

    bo_pool = {}

    def pool(p):
        if p not in bo_pool:
            j = js("worldgen/template_pool", p) or {}
            bo_pool[p] = ([(phan_tu(e["element"]), e["weight"]) for e in j.get("elements", [])], rid(j.get("fallback", "minecraft:empty")))
        return bo_pool[p]

    def chon(ds):  # xáo theo trọng số, như game thử lần lượt tới khi đặt được
        return sorted(ds, key=lambda e: random.random() ** (1 / e[1]), reverse=True)

    def bi_danh(aliases):
        r = {}
        for a in aliases or []:
            k = a["type"].split(":")[-1]
            if k == "direct":
                r[rid(a["alias"])] = rid(a["target"])
            elif k == "random":
                r[rid(a["alias"])] = rid(chon([(t["data"], t["weight"]) for t in a["targets"]])[0][0])
            elif k == "random_group":
                r.update(bi_danh(chon([(g["data"], g["weight"]) for g in a["groups"]])[0][0]))
        return r

    def hop(goc, size, r):
        a, b = goc, XOAY[r](size[0] - 1, size[1] - 1, size[2] - 1)
        return tuple(min(a[i], a[i] + b[i]) for i in range(3)) + tuple(max(a[i], a[i] + b[i]) for i in range(3))

    def de(a, b):
        return all(a[i] <= b[i + 3] and b[i] <= a[i + 3] for i in range(3))

    def trong(p, h):
        return all(h[i] <= p[i] <= h[i + 3] for i in range(3))

    def ghep(j):
        ali = bi_danh(j.get("pool_aliases"))
        xa = j.get("max_distance_from_center", 80)
        xa = xa.get("horizontal", 80) if isinstance(xa, dict) else xa
        dau_pool = chon(pool(rid(j["start_pool"]))[0])
        if not dau_pool or not dau_pool[0][0]:
            return []
        ts = dau_pool[0][0]
        h0 = hop((0, 0, 0), manh(ts[0])["size"], 0)
        ngoai, ra = [h0], list(ts)
        # (-ưu tiên đặt, thứ tự, mảnh): phòng trùm thường giữ chỗ bằng ưu tiên, bỏ qua thì boss không bao giờ mọc
        # mảnh = template, gốc, xoay, hộp, ô nối đã dùng, độ sâu, chỗ trống nó nằm trong (khung bao, các mảnh đã đặt)
        hang = [(0, 0, (ts[0], (0, 0, 0), 0, h0, None, 0, (None, ngoai)))]
        so = 1
        while hang and so < 500:
            t, goc, r, h, dung, sau, quanh = heapq.heappop(hang)[2]
            trong_long = []
            o = [n for n in manh(t)["noi"] if n[0] != dung]
            random.shuffle(o)
            o.sort(key=lambda n: -n[5])
            for vi_tri, truoc, pten, _, dich, _chon, dat in o:
                pten = ali.get(pten, pten)
                ds, du_phong = pool(pten)
                if not ds:
                    continue
                w = XOAY[r](*vi_tri)
                f = XOAY[r](*truoc)
                diem = tuple(goc[i] + w[i] + f[i] for i in range(3))
                # nối vào trong lòng mảnh thì chỉ cần vừa mảnh đó; thò ra ngoài thì dùng chỗ trống mà mảnh đó đang nằm
                khung, da_dat = (h, trong_long) if trong(diem, h) else quanh
                thu = (chon(ds) if sau < j.get("size", 1) else []) + chon(pool(du_phong)[0])
                for con, _w in thu:
                    if not con:
                        break
                    m = manh(con[0])
                    ok = None
                    for r2 in random.sample(range(4), 4):
                        for v2, t2, _p, ten2, *_ in m["noi"]:
                            if ten2 != dich or XOAY[r2](*t2) != (-f[0], -f[1], -f[2]):
                                continue
                            w2 = XOAY[r2](*v2)
                            g2 = tuple(diem[i] - w2[i] for i in range(3))
                            h2 = hop(g2, m["size"], r2)
                            vua = max(map(abs, g2)) <= xa if khung is None else all(h2[i] >= khung[i] and h2[i + 3] <= khung[i + 3] for i in range(3))
                            duoc = vua and not any(de(h2, k) for k in da_dat)
                            if duoc:
                                ok = (con[0], g2, r2, h2, v2, sau + 1, (khung, da_dat))
                                break
                        if ok:
                            break
                    if ok:
                        da_dat.append(ok[3])
                        heapq.heappush(hang, (-dat, so, ok))
                        ra.extend(con)
                        so += 1
                        break
        return ra

    nguon = {}
    for c in nguon_cu:
        sid = c["id"]
        ns, p = sid.split(":", 1)
        j = js("worldgen/structure", sid) or {}
        random.seed(sid)
        lan = [ghep(j) for _ in range(12)] if isinstance(j.get("start_pool"), str) else []
        sp, tt, trial, so_manh, boss, tm = collections.Counter(), collections.Counter(), 0, 0, collections.Counter(), set()
        for ts in lan:
            so_manh += len(ts)
            thay = set()
            for t in ts:
                m = manh(t)
                sp.update(m["sp"])
                tt.update(m["tt"])
                trial += m["trial"]
                tm |= m["tm"]
                thay |= m["boss"]
            boss.update(thay)
        n = max(len(lan), 1)
        if not any(lan):  # viết cứng trong mã (không jigsaw): lấy số đã đọc/ghi tay ở bản quét
            sp = collections.Counter(c["spawner"])
            tt = collections.Counter(c["thucThe"])
            trial, so_manh, n = c["trialSpawner"], 0, 1
        nguon[sid] = {
            "chieu": c["chieu"], "moc": c["moc"], "loot": c["bacLoot"] or 0, "kieu": (c["kieu"] or "").split(":")[-1],
            "manh": round(so_manh / n, 1),
            "sp": {k: round(v / n, 1) for k, v in sp.most_common() if v / n >= 0.3},
            "trial": round(trial / n, 1),
            "tm": sorted(tm),
            "tt": {k: round(v / n, 1) for k, v in tt.most_common() if v / n >= 0.3},
            "them": sorted(c["quaiSinhThem"]),
            "boss": {k: round(v / n, 2) for k, v in sorted(boss.items())},
        }
    DL.mkdir(exist_ok=True)
    dong = ",\n".join(f"{json.dumps(k)}:{json.dumps(v, ensure_ascii=False, separators=(',', ':'), sort_keys=True)}" for k, v in sorted(nguon.items()))
    (DL / "nguon.json").write_text("{\n" + dong + "\n}\n", encoding="utf-8", newline="\n")
    print("nguon.json:", len(nguon), "công trình")


# ───────────────────────── tính cấp, sinh file ─────────────────────────
QUAI = {
    "zombie": "Zombie", "husk": "Husk (zombie sa mạc)", "drowned": "Drowned (chết đuối)", "zombie_villager": "Zombie dân làng",
    "skeleton": "Skeleton", "stray": "Stray (xương băng)", "bogged": "Bogged (xương đầm lầy)", "parched": "Parched (xương khô)",
    "wither_skeleton": "Wither Skeleton", "spider": "Nhện", "cave_spider": "Nhện độc hang", "creeper": "Creeper",
    "slime": "Slime", "magma_cube": "Magma Cube", "silverfish": "Silverfish", "endermite": "Endermite", "enderman": "Enderman",
    "shulker": "Shulker", "phantom": "Phantom", "witch": "Phù thủy", "pillager": "Pillager", "vindicator": "Vindicator",
    "evoker": "Evoker", "illusioner": "Illusioner", "ravager": "Ravager", "vex": "Vex", "piglin": "Piglin",
    "piglin_brute": "Piglin Brute", "hoglin": "Hoglin", "zoglin": "Zoglin", "zombified_piglin": "Zombified Piglin",
    "blaze": "Blaze", "ghast": "Ghast", "guardian": "Guardian", "elder_guardian": "Elder Guardian", "breeze": "Breeze",
    "warden": "Warden", "frostbite": "Frostbite (quái băng)", "wildfire": "Wildfire (chúa quỷ lửa)",
    "iceologer": "Iceologer", "sorcerer": "Pháp sư hắc ám",
}
NHE = {"silverfish", "endermite", "slime", "magma_cube"}
NANG = {"vindicator", "evoker", "ravager", "piglin_brute", "blaze", "wither_skeleton", "ghast", "elder_guardian", "illusioner", "breeze", "warden", "wildfire"}


def ten_ngan(i):
    return i.split(":")[-1]


def cap_tu_dong(c):
    """Mức nguy của một công trình thật: lồng quái sinh mãi, lồng thử thách ra từng đợt, lính đặt sẵn đánh một lần.
    Trọng số chỉnh để mốc quen biết đúng: hầm mỏ 2, biệt thự rừng 4, bastion 4."""
    if c["boss"] and max(c["boss"].values()) >= 0.5:
        return 5
    he = lambda m: 0.3 if m in NHE else 1.8 if m in NANG else 1.0
    lam = min(8, sum(min(v, 6) * he(ten_ngan(m)) for m, v in c["sp"].items() if ten_ngan(m) in QUAI))
    lt = min(10, c["trial"]) * 0.9
    lin = sum(v * (1.0 if ten_ngan(m) in NANG else 0.3) for m, v in c["tt"].items() if ten_ngan(m) in QUAI)
    them = {ten_ngan(m) for m in c["them"]} & set(QUAI)
    d = lam + lt + min(8, lin) + (1.5 if them & NANG else 1 if them else 0) + (1 if c["chieu"] != "overworld" and (lam + lt + lin) else 0)
    if d >= 9:
        return 4
    if d >= 5:
        return 3
    if d >= 1.5:
        return 2
    return 1 if d or c["loot"] else 0


def quai_cua(c, them_tay):
    """Tối đa 6 tên Việt: boss trước, rồi quái nguy hiểm, rồi theo số lượng."""
    so = collections.Counter()
    for m, v in c["sp"].items():
        so[ten_ngan(m)] += 3 * v
    for m in c["tm"]:
        so[ten_ngan(m)] += 2
    for m, v in c["tt"].items():
        so[ten_ngan(m)] += v
    for m in c["them"]:
        so[ten_ngan(m)] += 1
    ds = sorted((m for m in so if m in QUAI), key=lambda m: (m not in NANG, -so[m], m))
    ra = list(them_tay)
    for m in ds:
        if QUAI[m] not in ra:
            ra.append(QUAI[m])
    return ra[:6]


def dung():
    nguon, ten, tay, hd = doc("nguon.json"), doc("ten.json"), doc("capct.json"), doc("huongdan.json")
    loi = []
    thieu = sorted(set(nguon) - set(ten))
    if thieu:
        loi.append(f"thiếu tên: {thieu[:8]} ({len(thieu)})")
    thua = sorted((set(tay["ct"]) | set(ten)) - set(nguon))
    if thua:
        loi.append(f"id lạ trong ten/capct (mod đã đổi?): {thua[:8]} ({len(thua)})")

    def ho_cua(khoa):  # khoá "chiều/id": công trình End, Nether cần lời khuyên khác
        return next((ho for mau, ho in hd["khop"] if re.search(mau, khoa)), None)

    ct = {}
    for sid, c in sorted(nguon.items()):
        o = dict(tay["ct"].get(sid, {}))
        cap = o.get("cap", cap_tu_dong(c))
        ho = o.get("ho") or ("trang_tri" if cap == 0 else ho_cua(c["chieu"] + "/" + sid))
        if not ho:
            loi.append(f"không có họ: {sid}")
            continue
        boss = o.get("boss")
        if boss is None:  # tên boss (nếu có) cũng đứng đầu danh sách quái
            boss = [k for k, v in c["boss"].items() if v >= 0.25]
        long_du = any(ten_ngan(m) in QUAI for m in c["sp"]) or c["trial"] > 0
        if long_du:  # quái sinh mãi hay ra từng đợt thì không thể xếp "Dễ": người mới sẽ vào tay gần không
            cap = max(cap, 2)
        e = {"ten": ten.get(sid, ""), "cap": cap, "loot": o.get("loot", c["loot"]), "ho": ho,
             "boss": bool(boss), "quai": o.get("quai") or quai_cua(c, boss),
             "spawner": o.get("spawner", bool(c["sp"] or c["trial"]))}
        if c["trial"] > 0:  # đuốc không tắt được lồng thử thách nên trang phải khuyên khác; "chi" = không có lồng thường
            e["thuThach"] = "co" if c["sp"] else "chi"
        if "thuThach" in o:
            e["thuThach"] = o["thuThach"]
        ghi = [o["ghiChu"]] if o.get("ghiChu") else []
        if boss:
            ghi.insert(0, "Boss: " + ", ".join(boss) + ".")
        if not o.get("moc", c["moc"]):  # moc false ở capct: bị tắt trong cauhinh/ của mod, bản quét jar không thấy
            ghi.append("Hiện không mọc tự nhiên trên server.")
        if ghi:
            e["ghiChu"] = " ".join(ghi)
        ct[sid] = e
    ra = {"capTen": hd["capTen"], "ho": hd["ho"], "ct": ct, "toiThieu": hd["toiThieu"]}
    loi += kiem(ra, nguon)
    if loi:
        sys.exit("LỖI:\n" + "\n".join(loi[:40]))
    # mỗi công trình một dòng để diff đọc được mà vẫn nhỏ
    g = lambda x: json.dumps(x, ensure_ascii=False, separators=(",", ":"))
    than = ",\n".join(f"{g(k)}:{g(v)}" for k, v in ct.items())
    RA.write_text('{"capTen":' + g(ra["capTen"]) + ',\n"toiThieu":' + g(ra["toiThieu"]) + ',\n"ho":' + g(ra["ho"])
                  + ',\n"ct":{\n' + than + "\n}}\n", encoding="utf-8", newline="\n")
    moc = {k for k, c in nguon.items() if c["moc"]}
    print("ct:", len(ct), "| họ:", len(ra["ho"]), "| cấp:", sorted(collections.Counter(e["cap"] for e in ct.values()).items()))
    print("cấp (chỉ công trình mọc):", sorted(collections.Counter(ct[k]["cap"] for k in moc).items()))
    print("boss:", sum(e["boss"] for e in ct.values()), "| dung lượng:", RA.stat().st_size, "byte")


# lời khuyên của họ nói đích danh quái nào thì công trình phải có quái đó; khớp theo tên id dễ gán nhầm khi mod đổi
HO_CAN_QUAI = {"thanh_co": ("Warden",), "den_bien": ("Elder Guardian",), "bastion": ("Piglin", "Piglin Brute")}


def kiem(ra, nguon):
    loi = []
    ct = ra["ct"]
    if set(ct) != set(nguon):
        loi.append(f"ct không đủ 100% id: {len(ct)}/{len(nguon)}")
    if len(ra["capTen"]) != 6 or len(ra["toiThieu"]) != 6:
        loi.append("capTen/toiThieu phải đủ 6 mục")
    da = collections.defaultdict(list)
    for sid, e in ct.items():
        da[(nguon[sid]["chieu"], e["ten"].casefold())].append(sid)
        if e["ho"] not in ra["ho"]:
            loi.append(f"họ không tồn tại: {sid} -> {e['ho']}")
        if e["ho"] in HO_CAN_QUAI and not set(e["quai"]) & set(HO_CAN_QUAI[e["ho"]]):
            loi.append(f"họ nói về quái không có ở đây: {sid} -> {e['ho']} {e['quai']}")
        if e["cap"] not in range(6) or e["loot"] not in range(5) or len(e["quai"]) > 6:
            loi.append(f"giá trị ngoài khoảng: {sid}")
    loi += [f"tên trùng trong {k[0]}: {k[1]} -> {v}" for k, v in da.items() if len(v) > 1]
    thua = set(ra["ho"]) - {e["ho"] for e in ct.values()}
    if thua:
        loi.append(f"họ không ai dùng: {sorted(thua)}")

    def rong(x, cho):
        if isinstance(x, str) and not x.strip() or isinstance(x, (dict, list)) and not x and not cho.endswith(".quai"):
            loi.append(f"rỗng: {cho}")
        elif isinstance(x, dict):
            for k, v in x.items():
                rong(v, f"{cho}.{k}")
        elif isinstance(x, list):
            for i, v in enumerate(x):
                rong(v, f"{cho}[{i}]")

    rong(ra, "goc")
    for k, h in ra["ho"].items():
        if set(h) != {"ten", "mang", "cach", "canhBao"} or not 3 <= len(h["cach"]) <= 6:
            loi.append(f"họ sai cấu trúc hoặc cach không 3-6 bước: {k}")
    n = len(json.dumps(ra, ensure_ascii=False).encode())
    if n >= 300_000:
        loi.append(f"quá 300 KB: {n}")
    return loi


if __name__ == "__main__":
    if "--doc-jar" in sys.argv:
        with tempfile.TemporaryDirectory() as tam:
            quet = pathlib.Path(tam) / "quet.json"
            subprocess.run([sys.executable, "-I", str(DL / "quet_jar.py"), str(quet)], check=True, timeout=600)
            doc_jar(json.loads(quet.read_text(encoding="utf-8"))["congTrinh"])
    else:
        sys.stdout.reconfigure(encoding="utf-8")
        sys.stderr.reconfigure(encoding="utf-8")
        dung()
