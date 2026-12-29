"""Các máy "xưởng": lồng quái hoặc ruộng, phần ruột do mod dqmay lo (mod/src/dqmay/Xuong.java, LongQuai.java): mỗi giây hạ quái trong
buồng, nhặt đồ, chia từng loại vào đúng rương, gặt rồi trồng lại, chế đồ. Không phễu, không đá đỏ nên máy đứng xa người vẫn nhẹ.
Vì vậy bản vẽ chỉ chạy khi đặt bằng lệnh /dqmay; người chơi tự dựng theo .litematic thì chỉ có cái vỏ.

Bố cục chung (x sang đông, z về nam, mặt trước là nam; y=0 là sàn ngang mặt đất):
  buồng lồng 5x5x5 ở phía bắc, tường kính nhìn vào; sảnh kho ở phía nam, rương dựa tường, biển trên rương ghi tên món.

Chạy: python may_xuong.py            -> xuất ra/<tên>.{litematic,nbt,json} cho cả tám máy
      python may_xuong.py bo cuu     -> chỉ những máy ghi tên
"""
import json
import sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
from build import Build, Int, Short, doc_nbt, luu_nbt

NEN, TUONG, KINH, NOC, COT = "polished_andesite", "stone_bricks", "glass", "deepslate_tile_slab[type=bottom]", "stripped_dark_oak_log[axis=y]"
MAU = ("white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black").split()
TEN_MAU = dict(zip(MAU, ("Trắng", "Cam", "Hồng sẫm", "Xanh nhạt", "Vàng", "Xanh nõn", "Hồng", "Xám", "Xám nhạt", "Xanh lơ", "Tím", "Xanh dương", "Nâu", "Xanh lá", "Đỏ", "Đen")))


def _long(b, p, quai, tre, so=4):
    """Lồng ở p. quai: danh sách NBT con vật, sức nặng bằng nhau. tre = (ít nhất, nhiều nhất) tick giữa hai lượt."""
    luat = {"block_light_limit": [Int(0), Int(15)], "sky_light_limit": [Int(0), Int(15)]}
    ds = [{"entity": q, "custom_spawn_rules": luat} for q in quai]
    be = {"id": "minecraft:mob_spawner", "SpawnData": ds[0], "Delay": Short(20), "MinSpawnDelay": Short(tre[0]), "MaxSpawnDelay": Short(tre[1]),
          "SpawnCount": Short(so), "MaxNearbyEntities": Short(12), "RequiredPlayerRange": Short(16), "SpawnRange": Short(2)}
    if len(ds) > 1:
        be["SpawnPotentials"] = [{"weight": Int(1), "data": d} for d in ds]
    b.set(p, "spawner", be=be)


def _buong(b, x, quai, tre, so=4):
    """Buồng 7x8x7 (ruột 5x5x5) góc tây bắc (x, 0, 0); trả hộp ruột."""
    b.fill((x, 1, 0), (x + 6, 7, 6), TUONG, mode="hollow")
    for y in range(2, 6):
        for i in range(1, 6):
            b.set((x + i, y, 0), KINH, replace=True)
            b.set((x + i, y, 6), KINH, replace=True)
    b.fill((x + 1, 1, 1), (x + 5, 1, 5), KINH, mode="replace")  # sàn kính: quái tự nhiên không sinh thêm; đừng dùng khối gây sát thương, người Ender bị đau là dịch chuyển mất
    _long(b, (x + 3, 3, 3), quai, tre, so)
    return [x + 1, 2, 1, x + 5, 6, 5]


def _sanh(b, rong, z0, ngan, sau=5, cao=5):
    """Sảnh kho rộng `rong`, từ z0 về nam; rương đôi dựa tường bắc, hai tầng. ngan = [(tên trên biển, [mã])]. Trả JSON "ngan"."""
    b.fill((0, 0, z0), (rong - 1, 0, z0 + sau), NEN, mode="keep")
    b.fill((0, 1, z0), (0, cao, z0 + sau), TUONG, mode="keep")
    b.fill((rong - 1, 1, z0), (rong - 1, cao, z0 + sau), TUONG, mode="keep")
    b.fill((0, cao + 1, z0), (rong - 1, cao + 1, z0 + sau), NOC, mode="keep")
    b.fill((0, 1, z0 + sau), (rong - 1, cao, z0 + sau), KINH, mode="keep")
    cua = rong // 2 - 1
    for i in (0, 1, 2):  # cửa mở rộng ba ô, cao ba
        for y in (1, 2, 3):
            b.o.pop((cua + i, y, z0 + sau), None)
    ra, cot = [], (rong - 2) // 2
    if len(ngan) > 2 * cot:
        raise SystemExit(f"{b.name}: {len(ngan)} ngăn mà sảnh chỉ đủ {2 * cot}")
    for n, (ten, vat) in enumerate(ngan):
        x, y = 1 + 2 * (n % cot), 1 + 2 * (n // cot)
        b.chest((x, y, z0), "south", double_to=(x + 1, y, z0))
        b.sign((x, y + 1, z0), ten.split("|"), huong="south")
        ra.append({"vat": ["minecraft:" + v if ":" not in v else v for v in vat], "o": [[x, y, z0], [x + 1, y, z0]]})
    for x in range(3, rong - 2, 6):
        b.set((x, cao, z0 + 2), "lantern[hanging=true]")
    b.set((rong - 2, 2, z0 + sau - 2), "lever[face=wall,facing=west,powered=false]")
    return ra, (rong - 2, 2, z0 + sau - 2), (rong - 4, 1, z0 + sau - 2)


def lap(ten, quai, ngan, so_buong, tre, so=4, che=(), toi_thieu=9):
    """Máy lồng: `so_buong` buồng nối nhau, sảnh kho phía trước."""
    cot = max(-(-len(ngan) // 2), 3)
    rong = max(so_buong * 6 + 1, 2 * cot + 2, toi_thieu)
    b = Build(ten, "DQ", "Đặt bằng lệnh /dqmay")
    b.fill((0, 0, 0), (rong - 1, 0, 6), NEN)
    dau = (rong - (so_buong * 6 + 1)) // 2
    buong = []
    for i in range(so_buong):
        m = Build("b")
        h = _buong(m, 0, quai, tre, so)
        for p, v in m.o.items():
            q = (p[0] + dau + 6 * i, p[1], p[2])
            b.set(q, v[0] + ("[" + ",".join(f"{k}={w}" for k, w in v[1].items()) + "]" if v[1] else ""), be=m.be.get(p), giu=True)
        buong.append([h[0] + dau + 6 * i, h[1], h[2], h[3] + dau + 6 * i, h[4], h[5]])
    b.fill((0, 1, 6), (rong - 1, 5, 6), TUONG, mode="keep")
    n, gat, dung = _sanh(b, rong, 7, ngan)
    xuong = {"buong": buong, "ngan": n}
    if che:
        xuong["che"] = list(che)
    return b, xuong, gat, dung


def _ruong(b, x, z, cay, cao=4):
    """Ruộng 9x9 ở góc (x, 0, z), nhà kính quanh và trên. cay: 'carrots' 'wheat' 'potatoes' 'nether_wart' 'sugar_cane' 'cactus' 'melon'. Trả hộp lớp cây."""
    b.fill((x - 1, 0, z - 1), (x + 9, 0, z + 9), NEN, mode="keep")
    b.fill((x - 1, 1, z - 1), (x + 9, cao, z + 9), KINH, mode="keep")
    for p in [p for p in b.o if x <= p[0] <= x + 8 and z <= p[2] <= z + 8 and 0 <= p[1] <= cao]:
        del b.o[p]
    b.fill((x - 1, cao + 1, z - 1), (x + 9, cao + 1, z + 9), KINH, mode="keep")
    for i in (1, 4, 7):
        for k in (1, 4, 7):
            b.set((x + i, cao + 1, z + k), "sea_lantern", replace=True)
    b.fill((x, -1, z), (x + 8, -1, z + 8), "stone")  # đáy đỡ nước và cát
    for i in range(9):
        for k in range(9):
            nen, tren = (x + i, 0, z + k), (x + i, 1, z + k)
            if cay == "sugar_cane":
                if k % 3 == 1:
                    b.set(nen, "water[level=0]")
                else:
                    b.set(nen, "sand")
                    b.set(tren, "sugar_cane[age=0]")
            elif cay == "cactus":
                b.set(nen, "sand")
                if i % 2 and k % 2:  # cách vách kính một ô, sát vách là cây tự gãy
                    b.set(tren, "cactus[age=0]")
            elif cay == "nether_wart":
                b.set(nen, "soul_sand")
                b.set(tren, "nether_wart[age=0]")
            elif cay == "melon":
                if k == 4 and i % 4 == 0:
                    b.set(nen, "water[level=0]")
                elif k % 3 == 1:
                    b.set(nen, "farmland[moisture=7]")
                    b.set(tren, "melon_stem[age=0]")
                else:
                    b.set(nen, "dirt")
            elif i == 4 and k == 4:
                b.set(nen, "water[level=0]")
                b.set(tren, "lily_pad")
            else:
                b.set(nen, "farmland[moisture=7]")
                b.set(tren, f"{cay}[age=0]")
    return [x, 1, z, x + 8, 1, z + 8]


def vuon():
    """Sáu ruộng 3 x 2 trong nhà kính, sảnh kho chạy dọc phía nam."""
    b = Build("vuon", "DQ", "Đặt bằng lệnh /dqmay")
    cay = (("sugar_cane", "wheat", "potatoes"), ("nether_wart", "melon", "cactus"))
    ruong = [_ruong(b, 1 + 10 * i, 1 + 10 * k, c) for k, hang in enumerate(cay) for i, c in enumerate(hang)]
    ngan = [("Mía", ["sugar_cane"]), ("Lúa mì", ["wheat"]), ("Hạt lúa", ["wheat_seeds"]), ("Khoai tây", ["potato", "poisonous_potato"]),
            ("Bướu Nether", ["nether_wart"]), ("Dưa hấu", ["melon_slice"]), ("Xương rồng", ["cactus"])]
    n, gat, dung = _sanh(b, 31, 21, [(t, v) for t, v in ngan])
    return b, {"ruong": ruong, "ngan": n}, gat, dung


def ca_rot():
    """Ruộng cà rốt cạnh hai buồng lồng piglin thây ma; vàng vụn cộng cà rốt chế ngay thành cà rốt vàng."""
    ngan = [("Cà rốt vàng", ["golden_carrot"]), ("Cà rốt", ["carrot"]), ("Vàng hạt", ["gold_nugget"]), ("Bỏ thỏi vàng|vào đây|cho nhanh hơn", ["gold_ingot"])]
    b = Build("ca-rot-vang", "DQ", "Đặt bằng lệnh /dqmay")
    b.fill((0, 0, 0), (12, 0, 6), NEN)
    buong = []
    for i in range(2):
        m = Build("b")
        h = _buong(m, 0, [{"id": "minecraft:zombified_piglin"}], (100, 260))
        for p, v in m.o.items():
            b.set((p[0] + 6 * i, p[1], p[2]), v[0], be=m.be.get(p), giu=True)
        buong.append([h[0] + 6 * i, *h[1:3], h[3] + 6 * i, *h[4:]])
    b.fill((0, 0, 7), (12, 0, 10), NEN, mode="keep")
    ruong = [_ruong(b, 14, 1, "carrots")]
    b.fill((0, 1, 10), (23, 5, 10), TUONG, mode="keep")
    n, gat, dung = _sanh(b, 24, 11, ngan)
    che = [{"vao": {"minecraft:gold_ingot": 1}, "ra": "minecraft:gold_nugget", "so": 9, "khiDuoi": 64},
           {"vao": {"minecraft:gold_nugget": 8, "minecraft:carrot": 1}, "ra": "minecraft:golden_carrot", "so": 1}]
    return b, {"buong": buong, "ruong": ruong, "ngan": n, "che": che}, gat, dung


def _con(ten, **nbt):
    return {"id": "minecraft:" + ten, **nbt}


# tên -> (hàm dựng, tên hiện, năng suất, câu cách dùng riêng)
MAY = {
    "bo": (lambda: lap("bo", [_con("cow")], [("Thịt bò", ["beef"]), ("Da bò", ["leather"])], 1, (240, 560)), "Máy bò", "", ["Thịt bò sống và da nằm riêng hai ngăn"]),
    "cuu": (lambda: lap("cuu", [_con("sheep", Color=c) for c in range(16)], [(f"Len|{TEN_MAU[m]}", [m + "_wool"]) for m in MAU] + [("Thịt cừu", ["mutton"])], 3, (230, 500)),
            "Máy len cừu", "", ["Mỗi màu len một rương đôi, đủ 16 màu, biển trên rương ghi tên màu; thịt cừu có ngăn riêng"]),
    "ca-rot-vang": (ca_rot, "Máy cà rốt vàng", "", ["Máy tự trồng cà rốt, lấy vàng hạt từ piglin thây ma rồi tự chế thành cà rốt vàng", "Muốn nhanh hơn thì bỏ thỏi vàng vào rương ghi Bỏ thỏi vàng"]),
    "sat": (lambda: lap("sat", [_con("iron_golem")], [("Sắt thỏi", ["iron_ingot"]), ("Hoa anh túc", ["poppy"])], 1, (500, 900), 2), "Máy sắt", "", ["Sắt thỏi và hoa nằm riêng hai ngăn"]),
    "ender": (lambda: lap("ender", [_con("enderman")], [("Ngọc Ender", ["ender_pearl"])], 1, (900, 1500)), "Máy ngọc Ender", "", ["Ngọc Ender vào rương trước mặt"]),
    "phu-thuy": (lambda: lap("phu-thuy", [_con("witch")], [("Đá đỏ", ["redstone"]), ("Bụi phát sáng", ["glowstone_dust"]), ("Thuốc súng", ["gunpowder"]), ("Đường", ["sugar"]),
                 ("Lọ thuỷ tinh", ["glass_bottle"]), ("Que gỗ", ["stick"]), ("Mắt nhện", ["spider_eye"])], 1, (600, 1200)), "Máy phù thuỷ", "", ["Đá đỏ, bụi phát sáng, thuốc súng, đường, lọ, que, mắt nhện: mỗi món một ngăn"]),
    "canh-bien": (lambda: lap("canh-bien", [_con("guardian")], [("Mảnh lăng trụ", ["prismarine_shard"]), ("Tinh thể|lăng trụ", ["prismarine_crystals"]), ("Cá", ["cod", "salmon", "tropical_fish", "pufferfish"])], 1, (260, 520)),
                  "Máy canh biển", "", ["Mảnh lăng trụ, tinh thể lăng trụ và cá: mỗi món một ngăn"]),
    "vuon": (vuon, "Máy vườn", "", ["Mía, lúa mì, khoai tây, bướu Nether, dưa hấu, xương rồng tự lớn, tự gặt, tự trồng lại; mỗi món một ngăn"]),
}
# đo trên máy thử 29/12/2026: tick sprint 48.000 tick cho cây lớn rồi đếm kho trong 72.000 tick, một người chơi giả đứng cách 300 khối
NANG_SUAT = {
    "bo": "khoảng 970 thịt bò sống và 470 da mỗi giờ",
    "cuu": "khoảng 1.550 len (mỗi màu chừng 95) và 1.800 thịt cừu mỗi giờ",
    "ca-rot-vang": "khoảng 150 tới 190 cà rốt vàng mỗi giờ, dư khoảng 85 cà rốt",
    "sat": "khoảng 550 sắt thỏi và 130 hoa anh túc mỗi giờ",
    "ender": "khoảng 100 ngọc Ender mỗi giờ",
    "phu-thuy": "khoảng 1.400 đá đỏ, 70 bụi phát sáng, 60 thuốc súng, 60 đường, 57 lọ thuỷ tinh, 150 que gỗ và 70 mắt nhện mỗi giờ",
    "canh-bien": "khoảng 620 mảnh lăng trụ, 230 tinh thể lăng trụ và 250 cá mỗi giờ",
    "vuon": "mỗi giờ khoảng 175 mía, 95 lúa mì, 290 khoai tây, 250 bướu Nether, 450 miếng dưa hấu và 40 xương rồng",
}
MSPT = 0.2  # chín máy chạy xa cùng bật thêm 1,2 tới 1,4 ms mỗi tick


def xuat(ten):
    ham, hien, _, cau = MAY[ten]
    b, xuong, gat, dung = ham()
    lo, hi = b.bbox()
    if lo[1] < 0:  # lớp dưới sàn đặc hẳn, không chừa hốc tối
        b.fill((lo[0], -1, lo[2]), (hi[0], -1, hi[2]), "stone", mode="keep")
    for x in (lo[0], hi[0]):
        for z in (lo[2], hi[2]):
            for y in range(1, 6):
                if (x, y, z) in b.o:
                    b.set((x, y, z), COT, replace=True)
    doi = lambda p: [p[i] - lo[i] for i in range(3)]
    hop = lambda h: doi(h[:3]) + doi(h[3:])
    xuong = {**xuong, **{k: [hop(h) for h in xuong[k]] for k in ("buong", "ruong") if k in xuong},
             "ngan": [{**n, "o": [doi(o) for o in n["o"]]} for n in xuong["ngan"]]}
    ra = DAY / "ra"
    b.litematic(ra / f"{ten}.litematic")
    b.structure(ra / f"{ten}.nbt")
    x, y, z = b.size()
    (ra / f"{ten}.json").write_text(json.dumps({
        "ten": ten, "tenHien": hien, "chieu": "overworld", "kichThuoc": [x, y, z], "choDung": doi(dung), "congTac": doi(gat), "cot": doi((1, 1, gat[2])),
        "bien": ["Gạt cần để chạy", "Đi xa vẫn chạy", "Rương có tên"], "chayXa": True, "xuong": xuong, "msptThem": MSPT,
        "kho": f"{len(xuong['ngan'])} rương đôi, mỗi rương một loại, biển trên rương ghi tên món; rương nào đầy thì phần thừa của món đó bỏ, mọi rương đều đầy thì máy nghỉ",
        "yeuCauCho": f"Thế giới thường, đất phẳng, chỗ trống {x} x {y} x {z}, cửa quay về nam. " + ("Góc máy thấp hơn mặt đất 2 khối." if lo[1] < 0 else "Góc máy thấp hơn mặt đất 1 khối để sàn ngang mặt đất."),
        "cachDung": ["Gạt cần cạnh cửa: máy chạy, gạt lại là tắt", *cau, "Không phải đứng chờ: trong lúc server còn người chơi, máy vẫn chạy dù không ai đứng gần"],
        "nangSuat": NANG_SUAT.get(ten, "chưa đo"),
    }, ensure_ascii=False, indent=1), encoding="utf-8")
    return b


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    for ten in sys.argv[1:] or MAY:
        b = xuat(ten)
        print(ten, b.size(), b.stats())
        print("  cảnh báo:", *b.check()[:8], sep="\n    ")
