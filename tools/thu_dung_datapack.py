"""Bài thử hành vi của tools/dung_datapack.py: chạy chính công cụ, không giả lập logic.
  python -I -X utf8 tools/thu_dung_datapack.py [--chi-gia]     mã 0 là đạt (--chi-gia: chỉ ca datapack giả, nhanh)
Ghi vào .ai-tmp/dp/; để lại mods-thieu/, t-daydu/, t-thieu/ cho người soát.
"""
import importlib.util, json, os, pathlib, shutil, subprocess, sys, zipfile

sys.stdout.reconfigure(encoding="utf-8")
GOC = pathlib.Path(__file__).resolve().parent.parent
TAM = GOC / ".ai-tmp" / "dp"
GIA = TAM / "gia"
VANG_LOCK = ("arcana-novum catenary deadly-deadly-dungeon exposure-new-port fighting-styles ketkets-furnicraft magical-scepter "
             "quickleafdecay redstone-golem roguelikedungeons ruins-and-towers runeforged server-side-blood-moon sharpenedswords "
             "simple-fast-happy-ghasts untitled-duck-mod visible-traders").split()
hong = []


def thu(ten, dat, chi_tiet=""):
    print(("đạt  " if dat else "HỎNG ") + ten + ("" if dat else f": {chi_tiet}"))
    if not dat:
        hong.append(ten)


def chay(*tham_so):
    r = subprocess.run([sys.executable, "-I", "-X", "utf8", str(GOC / "tools" / "dung_datapack.py"), *map(str, tham_so)],
                       cwd=GOC, capture_output=True, encoding="utf-8", timeout=1800)
    return r.returncode, r.stdout + r.stderr


def cay(thu_muc):
    return {p.relative_to(thu_muc).as_posix(): p.read_bytes() for p in thu_muc.rglob("*") if p.is_file()}


def viet(goc, tep):
    for rel, d in tep.items():
        p = goc / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(d if isinstance(d, str) else json.dumps(d, indent=1), encoding="utf-8", newline="\n")


def jar(p, ns, *them):
    p.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(p, "w") as z:
        z.writestr("fabric.mod.json", json.dumps({"id": ns}))
        for n in them:
            z.writestr(n, "{}")


# ---------- datapack giả ----------

def thanh_tuu(icon="minecraft:stone", cha=None, vat=("minecraft:stone",), **them):
    d = {"display": {"icon": {"id": icon}, "title": "t", "description": "d"},
         "criteria": {"c0": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": list(vat)}]}}}, **them}
    return d | ({"parent": cha} if cha else {})


def bang(*entries):
    return {"pools": [{"rolls": 1, "entries": list(entries)}]}


def ca_gia():
    shutil.rmtree(GIA, ignore_errors=True)
    jar(GIA / "daydu" / "co.jar", "co")
    # co.jar kèm thư mục tương thích trùng tên mod vắng: mọi ca dưới đây phải vẫn coi "vang" là vắng
    jar(GIA / "daydu" / "vang.jar", "vang", "data/kho_cua_vang/x.json", "data/kho_chung/x.json")
    for bo in ("daydu", "thieu"):
        jar(GIA / bo / "co.jar", "co", "data/vang/recipe/tuong_thich.json", "data/kho_chung/x.json")
    chung = ("--mods", GIA / "thieu", "--day-du", GIA / "daydu")

    def dung(ten, tep):
        viet(GIA / ten / "nguon", tep)
        ra = GIA / ten / "ra"
        ma, out = chay(*chung, "--nguon", GIA / ten / "nguon", "--ra", ra, "--khong-sinh")
        return ma, out, ra

    def doc(ra, rel):
        return json.loads((ra / rel).read_text("utf-8"))

    tag = "g/data/co/tags/item/t.json"
    nap = "g/data/co/recipe/co_dieu_kien.json"
    ma, out, ra = dung("tag", {tag: {"values": ["minecraft:stone", "vang:a", {"id": "vang:b", "required": True},
                                                {"id": "#vang:c", "required": False}]},
                               nap: {"fabric:load_conditions": [{}], "result": {"id": "vang:x"}}})
    thu("mục tag chữ trơn / required:true của mod vắng bị bỏ và báo lỗi nguồn, required:false được giữ",
        ma == 0 and doc(ra, tag)["values"] == ["minecraft:stone", {"id": "#vang:c", "required": False}] and out.count("LỖI NGUỒN") == 2, out)
    thu("tệp có fabric:load_conditions giữ nguyên và không bị soát", ma == 0 and (ra / nap).read_bytes() == (GIA / "tag" / "nguon" / nap).read_bytes(), out)

    ct = "g/data/co/recipe/"
    ma, out, ra = dung("cong_thuc", {
        ct + "ket_qua.json": {"type": "minecraft:crafting_shapeless", "ingredients": ["minecraft:stone"], "result": {"id": "vang:x"}},
        ct + "bat_buoc.json": {"type": "minecraft:crafting_shapeless", "ingredients": ["minecraft:stone", "vang:x"], "result": {"id": "co:a"}},
        ct + "lua_chon.json": {"type": "minecraft:crafting_shaped", "pattern": ["#"], "key": {"#": ["minecraft:stone", "vang:x"]},
                               "result": {"id": "co:b"}},
        "g/data/co/enchantment/p.json": {"supported_items": "#vang:kiem"},
        "g/data/co/tags/enchantment/e.json": {"values": ["co:p"]},
        "g/data/vang/recipe/r.json": {"result": {"id": "minecraft:stone"}},
    })
    thu("công thức có kết quả vắng bị bỏ", ma == 0 and not (ra / ct / "ket_qua.json").exists(), out)
    thu("công thức thiếu một nguyên liệu bắt buộc bị bỏ", ma == 0 and not (ra / ct / "bat_buoc.json").exists(), out)
    thu("chỉ lựa chọn thay thế vắng bị bỏ, công thức còn", ma == 0 and doc(ra, ct + "lua_chon.json")["key"]["#"] == ["minecraft:stone"], out)
    thu("phù phép trỏ mod vắng bị bỏ, tag trỏ tới nó được gỡ",
        ma == 0 and not (ra / "g/data/co/enchantment/p.json").exists() and doc(ra, "g/data/co/tags/enchantment/e.json")["values"] == [], out)
    thu("data/<mod vắng>/ bị bỏ cả thư mục", ma == 0 and not (ra / "g/data/vang").exists(), out)

    spec = importlib.util.spec_from_file_location("loot", GOC / "tools" / "loot.py")
    loot = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(loot)
    vang, co_ns, _ = loot.namespace_vang(GIA / "thieu", GIA / "daydu")
    thu("jar còn lại có data/vang/ không che được mod vắng; namespace thư mục theo jar còn lại",
        vang == {"vang", "kho_cua_vang"} and {"co", "kho_chung"} <= co_ns and "vang" not in co_ns, (vang, co_ns))
    loot.MODS = GIA / "thieu"
    os.environ["DQ_DAY_DU"] = str(GIA / "daydu")
    thu("loot.mod_namespaces không tính namespace của mod vắng", loot.mod_namespaces() == co_ns, loot.mod_namespaces())
    del os.environ["DQ_DAY_DU"]

    lt = "g/data/co/loot_table/l.json"
    item = lambda n: {"type": "minecraft:item", "name": n}
    ma, out, ra = dung("loot", {lt: {"pools": [
        {"rolls": 1, "entries": [item("vang:x"), {"type": "minecraft:alternatives", "children": [item("vang:y"), item("minecraft:stone")]}]},
        {"rolls": 1, "entries": [{"type": "minecraft:group", "children": [item("vang:z")]}]}]}})
    thu("mục loot của mod vắng bị bỏ, pool rỗng bị bỏ",
        ma == 0 and doc(ra, lt) == bang({"type": "minecraft:alternatives", "children": [item("minecraft:stone")]}), out)

    a = "g/data/co/advancement/"
    ma, out, ra = dung("thanh_tuu", {
        a + "a.json": thanh_tuu(),
        a + "b.json": thanh_tuu("vang:x", "co:a", rewards={"loot": ["co:thuong/b", "co:thuong/chung"]}),
        a + "c.json": thanh_tuu(cha="co:b", vat=("vang:y", "minecraft:dirt"), rewards={"loot": ["co:thuong/chung"]}),
        a + "d.json": thanh_tuu(cha="co:c", vat=("vang:y",)),
        a + "e.json": thanh_tuu(cha="co:d"),
        "g/data/co/loot_table/thuong/b.json": bang(item("minecraft:stone")),
        "g/data/co/loot_table/thuong/chung.json": bang(item("minecraft:stone")),
    })
    co = ma == 0 and not (ra / a / "b.json").exists() and not (ra / a / "d.json").exists()
    thu("chuỗi A -> B(biểu tượng vắng) -> C: cha của C là A", co and doc(ra, a + "c.json")["parent"] == "co:a", out)
    thu("tiêu chí không thể đạt thì bỏ thành tựu, con nối lên trên", co and doc(ra, a + "e.json")["parent"] == "co:c", out)
    thu("id vắng bị gỡ khỏi danh sách vật trong tiêu chí",
        co and doc(ra, a + "c.json")["criteria"]["c0"]["conditions"]["items"][0]["items"] == ["minecraft:dirt"], out)
    thu("bảng thưởng mồ côi bị bỏ, bảng còn người dùng được giữ",
        co and not (ra / "g/data/co/loot_table/thuong/b.json").exists() and (ra / "g/data/co/loot_table/thuong/chung.json").exists(), out)

    ma, out, ra = dung("goc_cay", {a + "a.json": thanh_tuu("vang:x"), a + "b.json": thanh_tuu(cha="co:a")})
    thu("bỏ gốc cây còn con thì dừng, không đoán", ma != 0 and "DỪNG:" in out and "gốc cây" in out, out)
    for ten, rel, d in (("villager_trade", "g/data/co/villager_trade/v.json", {"gives": {"id": "vang:x"}}),
                        ("điều kiện pool", lt, {"pools": [{"entries": [], "conditions": [{"item": "vang:x"}]}]}),
                        ("tiêu chí loại lạ", a + "k.json", {"criteria": {"c": {"trigger": "minecraft:player_killed_entity",
                                                                              "conditions": {"entity": {"type": "vang:m"}}}}})):
        ma, out, ra = dung("la_" + ten.split()[0], {rel: d})
        thu(f"cấu trúc không có luật tỉa ({ten}) thì dừng và nêu tệp", ma != 0 and "DỪNG:" in out and "không có luật" in out and rel.split("/")[-1] in out, out)

    ma, out, ra = dung("lenh", {"g/data/co/function/f.mcfunction": "# vang:khong_tinh\ngive @s vang:x\n"})
    thu("mcfunction chỉ cảnh báo, không sửa", ma == 0 and "cảnh báo mcfunction" in out and "1 cảnh báo" in out
        and (ra / "g/data/co/function/f.mcfunction").read_text("utf-8").endswith("give @s vang:x\n"), out)

    # --chi-soat
    for ten, tep, mong in (("giá trị", {"g/data/co/recipe/r.json": {"result": {"id": "vang:x"}}}, 1),
                           ("khoá", {"g/data/co/recipe/r.json": {"components": {"vang:x": 1}}}, 1),
                           ("thư mục data/", {"g/data/vang/function/f.mcfunction": "say a\n"}, 1),
                           ("tag required:false", {tag: {"values": [{"id": "vang:x", "required": False}]}}, 0),
                           ("tag trơn", {tag: {"values": ["#vang:x"]}}, 1)):
        d = GIA / "soat" / str(abs(hash(ten)))
        viet(d, tep)
        ma, out = chay(*chung, "--chi-soat", "--ra", d)
        thu(f"--chi-soat ({ten}) trả mã {mong}", ma == mong and "soát:" in out, out)

    d = GIA / "soat" / "thu_muc_rong"
    viet(d, {tag: {"values": []}})
    (d / "g/data/vang").mkdir()
    ma, out = chay(*chung, "--chi-soat", "--ra", d)
    thu("--chi-soat (thư mục data/<mod vắng>/ rỗng) trả mã 1", ma == 1 and "soát:" in out, out)

    # từ chối --ra (nguồn giả: kể cả khi cổng hỏng cũng không ghi vào datapacks/ thật)
    nguon = GIA / "tu_choi" / "nguon"
    viet(nguon, {tag: {"values": []}})
    ban = GIA / "tu_choi" / "ban"
    viet(ban, {"x.txt": "x"})
    for ten, ra in (("trong datapack nguồn", nguon / "ra"), ("không trống", ban)):
        ma, out = chay(*chung, "--nguon", nguon, "--ra", ra, "--khong-sinh")
        thu(f"từ chối --ra {ten}", ma != 0 and "DỪNG: --ra" in out and not (ra / "g").exists(), out)


    # gói tuỳ chọn: mặc định không vào gói, gọi tên mới vào
    nguon = GIA / "tuy_chon" / "nguon"
    viet(nguon, {"g/data/co/tags/item/a.json": {"values": []}, "trancao/data/minecraft/dimension_type/overworld.json": {"height": 1088}})
    for them, co in (((), False), (("--tran-cao",), True)):
        ra = GIA / "tuy_chon" / f"ra{len(them)}"
        ma, out = chay(*chung, "--nguon", nguon, "--ra", ra, "--khong-sinh", *them)
        thu(f"trancao {'có' if co else 'không'} trong gói khi gọi {them or 'mặc định'}", ma == 0 and (ra / "g").is_dir() and (ra / "trancao").exists() == co, out)


# ---------- bộ mod thật ----------

def bo_thieu():
    d = TAM / "mods-thieu"
    if d.is_dir() and any(d.iterdir()):
        return d
    lock = json.loads((GOC / "mods.lock.json").read_text("utf-8"))
    bo = {m["filename"] for s, m in lock["server"] if s in VANG_LOCK} | {"dq-banner-flags.jar"}
    d.mkdir(parents=True)
    for j in (GOC / "server-mods").glob("*.jar"):
        if j.name not in bo:
            os.link(j, d / j.name)
    return d


def ca_that():
    for ten in ("t-daydu", "t-thieu"):
        shutil.rmtree(TAM / ten, ignore_errors=True)
    ra = TAM / "t-daydu"
    ma, out = chay("--mods", GOC / "server-mods", "--ra", ra)
    thu("bộ đủ: mã 0, không tỉa gì", ma == 0 and "việc đã làm (0)" in out, out[-2000:])
    goc, moi = {k: v for k, v in cay(GOC / "datapacks").items() if not k.startswith("trancao/")}, cay(ra)
    lech = sorted(k for k in goc.keys() | moi.keys() if goc.get(k) != moi.get(k))
    thu(f"bộ đủ: {len(moi)} tệp giống từng byte với datapacks/ (trừ trancao, gói tuỳ chọn)", not lech, f"{len(lech)} lệch, đầu tiên {lech[:8]}")

    ra = TAM / "t-thieu"
    ma, out = chay("--mods", bo_thieu(), "--ra", ra)
    print(out[out.find("--- việc đã làm"):] if "--- việc đã làm" in out else out[-3000:])
    thu("bộ thiếu: mã 0", ma == 0, out[-2000:])
    vang = set(next(x for x in out.splitlines() if x.startswith("namespace vắng")).split(": ", 1)[1].split(", "))
    thu("bộ thiếu: không còn data/<mod vắng>/", not [d for d in ra.glob("*/data/*") if d.name in vang],
        [d.as_posix() for d in ra.glob("*/data/*") if d.name in vang])
    co = {"advancement": {}, "loot_table": {}, "recipe": {}}
    for loai, ds in co.items():
        for p in ra.glob(f"*/data/*/{loai}/**/*.json"):
            phan = p.relative_to(ra).parts
            ds[f"{phan[2]}:{'/'.join(phan[4:])[:-5]}"] = json.loads(p.read_text("utf-8"))
    mat = []
    for i, d in co["advancement"].items():
        thuong = d.get("rewards", {})
        for loai, ids in (("advancement", [d["parent"]] if "parent" in d else []),
                          ("loot_table", thuong.get("loot", [])), ("recipe", thuong.get("recipes", []))):
            mat += [(i, loai, x) for x in ids if not x.startswith("minecraft:") and x not in co[loai]]
    thu(f"bộ thiếu: cha, bảng thưởng, công thức của {len(co['advancement'])} thành tựu đều tồn tại", co["advancement"] and not mat, mat[:8])
    ma, out = chay("--mods", TAM / "mods-thieu", "--ra", ra, "--chi-soat")
    thu("bộ thiếu: --chi-soat chạy lại đạt", ma == 0 and "ĐẠT" in out, out[-2000:])


ca_gia()
if "--chi-gia" not in sys.argv:
    ca_that()
shutil.rmtree(GIA, ignore_errors=True)
print(f"{len(hong)} ca hỏng" + (": " + "; ".join(hong) if hong else ""))
sys.exit(1 if hong else 0)
