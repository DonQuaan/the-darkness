"""Bài thử của tools/kiem_loot_thieu.py và gói datapacks/bangroi: python -I -X utf8 tools/thu_loot_thieu.py
Phần 1 dựng nguồn giả nhỏ để chắc công cụ thấy đủ kiểu lời gọi (và bỏ qua đúng chỗ); phần 2 so khoá của từng bảng trong
datapacks/bangroi với các bảng của chính game (mod/lib/server-*.jar): khoá lạ là 26.4.1 lặng lẽ bỏ qua hoặc không nạp.
"""
import gzip, importlib.util, io, json, pathlib, struct, sys, tempfile, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
spec = importlib.util.spec_from_file_location("k", GOC / "tools" / "kiem_loot_thieu.py")
k = importlib.util.module_from_spec(spec)
spec.loader.exec_module(k)
hong = []


def thu(ten, dung, them=""):
    print("DAT " if dung else "HONG", ten, "" if dung else them)
    if not dung:
        hong.append(ten)


def chu(s):
    return struct.pack(">H", len(s.encode())) + s.encode()


def nbt_ruong(ma):
    """Công trình nhỏ nhất: {blocks:[{nbt:{LootTable:ma}}]}"""
    khoi = b"\x0a" + chu("nbt") + b"\x08" + chu("LootTable") + chu(ma) + b"\x00\x00"
    return gzip.compress(b"\x0a" + chu("") + b"\x09" + chu("blocks") + b"\x0a" + struct.pack(">i", 1) + khoi + b"\x00")


def goi_jar(tep):
    b = io.BytesIO()
    with zipfile.ZipFile(b, "w") as z:
        for n, d in tep.items():
            z.writestr(n, d if isinstance(d, bytes) else json.dumps(d) if not isinstance(d, str) else d)
    return b.getvalue()


with tempfile.TemporaryDirectory() as tam:
    tam = pathlib.Path(tam)
    (tam / "mods").mkdir()
    (tam / "dp" / "goi" / "data" / "t" / "loot_table").mkdir(parents=True)
    (tam / "dp" / "goi" / "data" / "t" / "loot_table" / "co_trong_datapack.json").write_text('{"pools":[]}', "utf-8")
    long = goi_jar({"data/t/structure/long.nbt": nbt_ruong("t:trong_jar_long")})
    (tam / "mods" / "a.jar").write_bytes(goi_jar({
        "pack.mcmeta": {"pack": {}, "overlays": {"entries": [{"directory": "moi", "min_format": 129, "max_format": 129},
                                                             {"directory": "cu", "formats": [1, 40]}]}},
        "moi/data/t/loot_table/trong_overlay.json": {"pools": []},
        "cu/data/t/loot_table/overlay_cu.json": {"pools": []},
        "data/t/loot_table/co.json": {"pools": [{"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": "t:bang_long"}],
                                                  "modifier": {"type": "minecraft:set_loot_table", "name": "t:dat_bang"}}]},
        "data/t/tags/loot_table/nhom.json": {"values": []},
        "data/t/structure/s.nbt": nbt_ruong("t:ruong_nbt"),
        "data/t/structure/s2.nbt": nbt_ruong("t:co"),
        "data/t/structure/s3.nbt": nbt_ruong("#t:nhom"),
        "data/t/structure/s4.nbt": nbt_ruong("t:overlay_cu"),
        "data/t/structures/cu.nbt": nbt_ruong("t:thu_muc_cu"),
        "data/t/worldgen/processor_list/p.json": {"processors": [{"rules": [{"block_entity_modifier": {"type": "minecraft:append_loot", "loot_table": "t:processor"}}]}]},
        "data/t/trial_spawner/c.json": {"loot_tables_to_eject": [{"data": "t:spawner_nha", "weight": 1}], "items_to_drop_when_ominous": "t:spawner_diem"},
        "data/t/advancement/q.json": {"rewards": {"loot": ["t:thuong"]}},
        "data/t/function/f.mcfunction": "\n".join([
            "# loot give @s loot t:trong_chu_thich",
            "loot give @a[tag=x, distance=..5] loot t:lenh_give",
            "execute as @e run loot spawn ~ ~1 ~ loot t:lenh_spawn",
            "loot replace entity @s weapon.mainhand loot t:lenh_replace",
            'summon zombie ~ ~ ~ {DeathLootTable:"t:lenh_summon"}',
            "$loot give @s loot t:macro/$(ten)",
            "loot insert 0 0 0 loot co_trong_game",
        ]),
        "META-INF/jars/long.jar": long,
        "META-INF/jars/subtle_long.jar": goi_jar({"data/t/structure/x.nbt": nbt_ruong("t:trong_subtle")}),
    }))
    (tam / "mods" / "subtle.jar").write_bytes(b"khong phai zip: mo ra la loi")
    game = tam / "server-gia.jar"
    game.write_bytes(goi_jar({"data/minecraft/loot_table/co_trong_game.json": {"pools": []}}))
    q = k.quet(tam / "mods", tam / "dp", [game])
    thay = set(k.thieu(q))
    can = {"t:bang_long", "t:dat_bang", "t:ruong_nbt", "t:overlay_cu", "t:processor", "t:spawner_nha", "t:spawner_diem", "t:thuong",
           "t:lenh_give", "t:lenh_spawn", "t:lenh_replace", "t:lenh_summon", "t:trong_jar_long"}
    thu("thấy đủ mọi kiểu lời gọi, không báo thừa", thay == can, f"thiếu {sorted(can - thay)}, thừa {sorted(thay - can)}")
    thu("đọc được mọi tệp giả", not q.hong, q.hong)
    thu("bảng trong datapack, overlay đúng format, tag đều tính là có", {"t:co_trong_datapack", "t:trong_overlay", "#t:nhom"} <= q.co and "t:overlay_cu" not in q.co)

# ---------- khoá của bảng tự viết ----------
game = sorted((GOC / "mod" / "lib").glob("server-*.jar"))
if not game:
    sys.exit("thieu mod/lib/server-*.jar")


def gom(o, ra):
    """{(loại nút, khoá)} cho mọi nút có "type": loại bảng, mục, hàm sửa, điều kiện, số ngẫu nhiên; và nút pool."""
    if isinstance(o, list):
        for x in o:
            gom(x, ra)
    elif isinstance(o, dict):
        loai = o.get("type") or ("pool" if "entries" in o else None)
        if loai:
            ra.update((loai, x) for x in o)
        for kk, v in o.items():
            if kk not in ("components", "enchantments"):
                gom(v, ra)


mau, mon = set(), set()
with zipfile.ZipFile(game[-1]) as z:
    for n in z.namelist():
        if n.startswith("data/minecraft/loot_table/") and n.endswith(".json"):
            d = json.loads(z.read(n))
            gom(d, mau)
            stack = [d]
            while stack:
                o = stack.pop()
                if isinstance(o, dict):
                    if o.get("type") == "minecraft:item":
                        mon.add(o["name"])
                    stack += o.values()
                elif isinstance(o, list):
                    stack += o
        elif n.startswith("data/minecraft/recipe/") and n.endswith(".json"):
            r = json.loads(z.read(n)).get("result")
            if isinstance(r, dict) and "id" in r:
                mon.add(r["id"])
bang = sorted((GOC / "datapacks" / "bangroi" / "data").rglob("*.json"))
thu("gói có bảng", len(bang) > 0)
la, mon_la = [], []
for p in bang:
    d = json.loads(p.read_text("utf-8"))
    cua_minh = set()
    gom(d, cua_minh)
    la += [f"{p.name}: {x}" for x in sorted(cua_minh - mau)]
    s = p.read_text("utf-8")
    for o in json.loads(s)["pools"]:
        for e in o["entries"]:
            if e["type"] == "minecraft:item" and e["name"] not in mon:
                mon_la.append(f"{p.name}: {e['name']}")
thu("khoá và kiểu đều có trong bảng của game", not la, la[:8])
# vật phẩm: game không kê danh sách trong data, nên đối chiếu với mọi món có trong bảng rơi hoặc công thức của nó
thu("vật phẩm đều có trong game", not mon_la, mon_la[:8])
print(f"{len(bang)} bang; {'TAT CA DAT' if not hong else 'HONG: ' + ', '.join(hong)}")
sys.exit(bool(hong))
