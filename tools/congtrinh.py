"""Sinh datapack "congtrinh": gộp công trình của các mod vào vài lưới chung cho mỗi thế giới.

Mỗi mod vốn tự rải theo lưới riêng nên cộng lại vừa dày vừa đè lên nhau. Ở đây mỗi ô lưới chỉ có một công trình, hai ô cách nhau
ít nhất `separation` chunk, và lưới đồ nhỏ tránh lưới công trình lớn. Minecraft chọn theo trọng số, không hợp địa hình thì thử cái khác.
Dùng: python -I tools/congtrinh.py
"""
import json, pathlib, re, shutil, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK = ROOT / "datapacks" / "congtrinh"
RS, FN = "repurposed_structures", "formationsnether"

END_BIG = {"minecraft:end_city": 40, f"{RS}:stronghold_end": 4, f"{RS}:ancient_city_end": 5, f"{RS}:outpost_end": 6,
           f"{RS}:pyramid_end": 6, f"{RS}:shipwreck_end": 7, f"{RS}:mineshaft_end": 4, "nullscape:crashed_ship": 3,
           "mes:phantom_citadel": 11, "mes:starlight_voyager": 8,
           "mes:enderkeep_courtyard": 9, "mes:ender_spire": 8, "mes:enderwatch_tower": 9, "mes:mythic_garden": 8,
           "mes:astral_hideaway": 7, "mes:manuscript_shrine": 7, "mes:monolith": 6, "mes:mystical_archway": 6,
           "mes:enderbloom_grove": 7, "mes:placid_prairie": 7, "mes:enderskog": 7, "mes:mega_ship": 2,
           "mes:mega_ship_basic": 2, "mes:mega_ship_deepslate": 2, "mes:mega_ship_deepslate_2": 2,
           "mes:mega_ship_deepslate_3": 2, "mes:mega_ship_crashed": 2, "mes:mega_ship_crashed_2": 2,
           "mes:mega_ship_crashed_deepslate": 2, "mes:royalty_mega_ship": 1, "mes:royalty_mega_ship_3": 1,
           "mes:royalty_mega_ship_crashed": 2, "mes:bloody_mary": 2}
END_SMALL = {"mes:ruined_pillar": 8, "mes:astral_meteorite": 6, "mes:enderpin_spikes": 6, "mes:endscraps": 8,
             "nullscape:dragon_skeleton": 3, f"{RS}:ruined_portal_end": 3,
             "structory_towers:end/end_tower": 2}
# Nullscape làm đất End gồ ghề: đo 17.689 chunk chỉ 0,65% đủ phẳng theo mức gốc (chênh 3-4 block) nên công trình Moog's gần như không mọc
END_SLOPE = 24
# pháo đài và bastion giữ khoảng một nửa số ô để đường tới Nether không khó hơn bản gốc
NETHER_BIG_WEIGHT = {"minecraft:fortress": 30, "minecraft:bastion_remnant": 45}
NETHER_BIG_SETS = {f"{RS}:shipwrecks_nether": 3, f"{RS}:temples_nether": 4, f"{RS}:pyramids_nether": 5,
                   f"{RS}:villages_nether": 5, f"{RS}:outposts_nether": 4, f"{RS}:cities_nether": 3,
                   f"{RS}:strongholds_nether": 3, f"{RS}:monuments_nether": 2, f"{RS}:ancient_cities_nether": 2,
                   f"{RS}:mineshafts_nether": 2, "structory_towers:nether_towers": 5, f"{FN}:rare": 8}
NETHER_SMALL_SETS = {f"{FN}:common": 4, f"{RS}:abandoned_camp_nether": 3, f"{RS}:ruins_nether": 6, "mvs:nether_well": 3,
                     "mvs:nether_devil": 3, "mvs:crimson_enchanting_table": 3}
MVS_SMALL = re.compile("tree|lantern|log_pile|bench|^pile|haystack|rock|boulder|cart$|cart_|well|pond|fountain|lamp_chest|paths|"
                       "fossil|grain_bin|stalls|statue|gallows|camp|pillars|garden|flower_hole|out_house|duck|pump|igloo|dog_hut")
MVS_BIG = {"tree_monument", "mine_with_campsite", "cartographer_tower"}
END_SETS = ["minecraft:end_cities", "nullscape:crashed_ship", "nullscape:dragon_skeleton", "structory_towers:end_towers"]


def grid(spacing, separation, salt, avoid=None, chunks=0, far=0):
    p = {"type": "minecraft:random_spread", "salt": salt, "spacing": spacing, "separation": separation}
    if far:  # đảo chính của End phải trống cho trận rồng
        p |= {"type": "moogs_structures:advanced_random_spread", "min_distance_from_world_origin": far}
    if avoid:
        p["exclusion_zone"] = {"other_set": avoid, "chunk_count": chunks}
    return p


def main():
    sets, slopes = {}, {}
    for jar in sorted((ROOT / "server-mods").glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            for f in z.namelist():
                m = re.fullmatch(r"data/([^/]+)/worldgen/structure_set/(.+)\.json", f)
                if m:
                    sets[f"{m[1]}:{m[2]}"] = json.loads(z.read(f))
                elif re.fullmatch(r"data/mes/worldgen/structure/.+\.json", f):
                    v = json.loads(z.read(f))
                    slopes[f] = v | {"terrain_height_radius_check": 1, "allowed_terrain_height_range": END_SLOPE}
                    for mob in (m for o in slopes[f]["spawn_overrides"].values() for m in o["spawns"]):
                        if "minCount" in mob:  # cách ghi trước 26.4
                            low, high = mob.pop("minCount"), mob.pop("maxCount")
                            mob["count"] = low if low == high else {"type": "minecraft:uniform", "min_inclusive": low, "max_inclusive": high}
    used = set()

    def of(set_id, weight):
        used.add(set_id)
        return {s["structure"]: weight for s in sets[set_id]["structures"]}

    out = {}
    end = {i for i in sets if i.startswith("mes:") or re.fullmatch(RS + ":.*_end", i)} | set(END_SETS)
    known = {s["structure"] for i in end for s in sets[i]["structures"]}
    assert known == set(END_BIG) | set(END_SMALL), known ^ (set(END_BIG) | set(END_SMALL))
    used |= end
    # Moog's cần đất phẳng nên hay trượt và nhường chỗ cho loại dễ tính (thành phố End, tháp): cho chúng thử trước
    first = lambda sets: {k: w * 8 if k.startswith("mes:") else w for k, w in sets.items()}
    out["minecraft:end_cities"] = (first(END_BIG), grid(9, 6, 10387313, far=1000))
    out["congtrinh:end_nho"] = (first(END_SMALL), grid(10, 6, 71830211, "minecraft:end_cities", 4, far=1000))

    big, small = dict(NETHER_BIG_WEIGHT), {}
    for i, w in NETHER_BIG_SETS.items():
        big |= of(i, w)
    for i, w in NETHER_SMALL_SETS.items():
        small |= of(i, w)
    out["minecraft:nether_complexes"] = (big, grid(20, 11, 30084232))
    out["congtrinh:nether_nho"] = (small, grid(11, 6, 71830212, "minecraft:nether_complexes", 5))
    out["formationsnether:ore_shards"] = ({s["structure"]: s["weight"] for s in sets["formationsnether:ore_shards"]["structures"]},
                                          grid(7, 3, 71830213))

    big, small = {}, {}
    for i, v in sets.items():
        if i.startswith("mvs:") and i not in used:
            used.add(i)
            name = i[4:]
            to = small if MVS_SMALL.search(name) and name not in MVS_BIG else big
            for s in v["structures"]:  # căn bậc hai: đồ hiếm vẫn hiếm hơn nhưng không biến mất
                to[s["structure"]] = max(to.get(s["structure"], 0), round(300 / v["placement"]["spacing"] / len(v["structures"]) ** .5))
    out["congtrinh:mvs_lon"] = (big, grid(20, 10, 71830214, "minecraft:villages", 8))
    out["congtrinh:mvs_nho"] = (small, grid(13, 7, 71830215, "congtrinh:mvs_lon", 5))

    shutil.rmtree(PACK, ignore_errors=True)
    # lưới cũ để rỗng chứ không xóa: vài công trình khác khai báo phải tránh các lưới này
    for i in sorted(used - set(out)):
        out[i] = ({}, grid(4096, 0, 1))
    files = {"pack.mcmeta": {"pack": {"description": "Mat do cong trinh", "min_format": [129, 0], "max_format": [129, 0]}}}
    for i, (structures, placement) in out.items():
        ns, path = i.split(":")
        files[f"data/{ns}/worldgen/structure_set/{path}.json"] = {
            "structures": [{"structure": s, "weight": w} for s, w in structures.items()], "placement": placement}
    files |= slopes
    for f, v in files.items():
        p = PACK / f
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(v, indent=1), encoding="utf-8", newline="\n")
    print({i: (len(s), p["spacing"]) for i, (s, p) in out.items() if s}, "lưới cũ để rỗng:", sum(not s for s, _ in out.values()))


if __name__ == "__main__":
    main()
