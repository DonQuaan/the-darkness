"""Sinh datapack "congtrinh": gộp công trình của các mod vào vài lưới chung cho mỗi thế giới.

Mỗi mod vốn tự rải theo lưới riêng nên cộng lại vừa dày vừa đè lên nhau. Ở đây mỗi ô lưới chỉ có một công trình, hai ô cách nhau
ít nhất `separation` chunk, và lưới đồ nhỏ tránh lưới công trình lớn. Minecraft chọn theo trọng số, không hợp địa hình thì thử cái khác.
Làng, stronghold, thành cổ, trial chamber, biệt thự, đền biển, pháo đài, bastion của vanilla giữ nguyên (lưới chung tránh chúng).
Trọng số: mỗi mod/nhóm có tổng cố định trong lưới (bảng OW_*, NETHER_*) để mod nhiều bộ không át mod ít bộ; trong nhóm chia theo tần suất gốc.
Dùng: python -I tools/congtrinh.py [thư mục ra]
      (DQ_MODS=server-mods-moi: đọc bộ mod đang thử thay cho server-mods/;
       --thieu-mod: cố ý dựng khi bộ mod không có đủ công trình trong các bảng dưới, phần trọng số của bộ vắng bỏ luôn)
"""
import json, math, os, pathlib, re, shutil, sys, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
ARGS = [a for a in sys.argv[1:] if a != "--thieu-mod"]
PACK = pathlib.Path(ARGS[0]) if ARGS else ROOT / "datapacks" / "congtrinh"
RS, FN = "repurposed_structures", "formationsnether"
NOVA = "nova_structures"

END_BIG = {"minecraft:end_city": 40, f"{RS}:stronghold_end": 4, f"{RS}:ancient_city_end": 5, f"{RS}:outpost_end": 6,
           f"{RS}:pyramid_end": 6, f"{RS}:shipwreck_end": 7, f"{RS}:mineshaft_end": 4, "nullscape:crashed_ship": 3,
           "mes:phantom_citadel": 11, "mes:starlight_voyager": 8,
           "mes:enderkeep_courtyard": 9, "mes:ender_spire": 8, "mes:enderwatch_tower": 9, "mes:mythic_garden": 8,
           "mes:astral_hideaway": 7, "mes:manuscript_shrine": 7, "mes:monolith": 6, "mes:mystical_archway": 6,
           "mes:enderbloom_grove": 7, "mes:placid_prairie": 7, "mes:enderskog": 7, "mes:mega_ship": 2,
           "mes:mega_ship_basic": 2, "mes:mega_ship_deepslate": 2, "mes:mega_ship_deepslate_2": 2,
           "mes:mega_ship_deepslate_3": 2, "mes:mega_ship_crashed": 2, "mes:mega_ship_crashed_2": 2,
           "mes:mega_ship_crashed_deepslate": 2, "mes:royalty_mega_ship": 1, "mes:royalty_mega_ship_3": 1,
           "mes:royalty_mega_ship_crashed": 2, "mes:bloody_mary": 2,
           f"{NOVA}:end_lighthouse": 7, f"{NOVA}:end_ship": 7}
END_SMALL = {"mes:ruined_pillar": 8, "mes:astral_meteorite": 6, "mes:enderpin_spikes": 6, "mes:endscraps": 8,
             "nullscape:dragon_skeleton": 3, f"{RS}:ruined_portal_end": 3,
             "structory_towers:end/end_tower": 2}
# Nullscape làm đất End gồ ghề: đo 17.689 chunk chỉ 0,65% đủ phẳng theo mức gốc (chênh 3-4 block) nên công trình Moog's gần như không mọc
END_SLOPE = 24
# pháo đài và bastion giữ khoảng một nửa số ô để đường tới Nether không khó hơn bản gốc (trọng số chỉnh theo tổng của mod mới)
NETHER_BIG_WEIGHT = {"minecraft:fortress": 70, "minecraft:bastion_remnant": 65}
NETHER_BIG_SETS = {f"{RS}:shipwrecks_nether": 3, f"{RS}:temples_nether": 4, f"{RS}:pyramids_nether": 5,
                   f"{RS}:villages_nether": 5, f"{RS}:outposts_nether": 4, f"{RS}:cities_nether": 3,
                   f"{RS}:strongholds_nether": 3, f"{RS}:monuments_nether": 2, f"{RS}:ancient_cities_nether": 2,
                   f"{RS}:mineshafts_nether": 2, "structory_towers:nether_towers": 5, f"{FN}:rare": 8}
NETHER_SMALL_SETS = {f"{FN}:common": 4, f"{RS}:abandoned_camp_nether": 3, f"{RS}:ruins_nether": 6, "mvs:nether_well": 3,
                     "mvs:nether_devil": 3, "mvs:crimson_enchanting_table": 3}
# Moog's Nether (mns) và nova nether_*: tổng trọng số trong lưới lớn/nhỏ của Nether; công trình nhỏ nhận ra bằng tên
MNS_TOTAL = {"lon": 70, "nho": 28}
MNS_SMALL = re.compile("very_small|well|pool|rubble|hanging|fungus|ruined_portal|lava|soul_fire|grave|shrine|circle|small_nether|forge|"
                       "bridges|leafy|medium_blackstone|large_blackstone_(walls|pillars)")
NOVA_NETHER = {"nether_structures": "lon", "nether_encampments": "nho"}
MVS_SMALL = re.compile("tree|lantern|log_pile|bench|^pile|haystack|rock|boulder|cart$|cart_|well|pond|fountain|lamp_chest|paths|"
                       "fossil|grain_bin|stalls|statue|gallows|camp|pillars|garden|flower_hole|out_house|duck|pump|igloo|dog_hut")
MVS_BIG = {"tree_monument", "mine_with_campsite", "cartographer_tower"}
END_SETS = ["minecraft:end_cities", "nullscape:crashed_ship", "nullscape:dragon_skeleton", "structory_towers:end_towers",
            f"{NOVA}:end_lighthouses", f"{NOVA}:end_ship"]

# Overworld: mỗi mod một nhóm; số là tổng trọng số của nhóm trong lưới. "lon" = công trình đáng ghé, "nho" = đồ nhỏ, "bien" = dưới biển.
# Công trình khó (hầm ngục, tháp pháp sư, đấu trường) có tổng nhỏ nên hiếm; tên bộ liệt kê ở dưới, mọi bộ của mod mới phải có chỗ (có kiểm).
OW_TOTAL = {
    "lon": {"mvs": 70, "nova_structures": 110, "structory": 32, "structory_towers": 24, "relics_artifacts": 24, "friendsandfoes": 18,
            "ecologics": 5, "magicalscepter": 5, "icewarrior": 8, "ddd": 12, "illager_arena": 6, "rnt": 44, "elkonia": 14},
    "nho": {"mvs": 55, "nova_structures": 35, "structory": 10, "rnt": 16},
    "bien": {"mos": 70, "nova_structures": 14, "relics_artifacts": 6, "rnt": 10},
}
OW_SETS = {
    "lon": f"""{NOVA}:villages {NOVA}:taverns {NOVA}:crypts {NOVA}:small_overworld_dungeons {NOVA}:firewatch_towers
        {NOVA}:illager_barracks {NOVA}:illager_hideout {NOVA}:illager_manor {NOVA}:stray_big_structures {NOVA}:swamp_structure
        {NOVA}:shrines {NOVA}:shrine_tower {NOVA}:bunker {NOVA}:pale_residence {NOVA}:ruin_town {NOVA}:badlands_miner_outpost
        {NOVA}:desert_structures {NOVA}:jungle_ruins {NOVA}:remnants {NOVA}:common_remnants ddd:dddtowers ddd:dddungeons illager_arena:illager_arena
        structory:old_manor structory:mid_rare_ruin structory:ruin structory_towers:towers structory_towers:rare_towers
        structory_towers:ultra_rare_towers relics_artifacts:desert_tomb relics_artifacts:forgotten_shrine relics_artifacts:old_reactor
        relics_artifacts:ruined_watchtower relics_artifacts:sky_monolith relics_artifacts:the_collector friendsandfoes:citadel
        friendsandfoes:iceologer_cabin friendsandfoes:illusioner_shack friendsandfoes:illusioner_training_grounds
        magicalscepter:old_taiga_cabins ecologics:desert_ruins icewarrior:ice_guard_tower_structureset
        icewarrior:ice_guard_tower_low_structureset rnt:ancient rnt:badlands rnt:challenge_towers rnt:illusionist rnt:pale_garden
        rnt:prehistoric rnt:scott rnt:triton elkonia:ice_castle/village""".split(),
    "nho": f"""{NOVA}:wells {NOVA}:witch_huts {NOVA}:small_cave_structures {NOVA}:wild_ruin
        {NOVA}:illager_camps structory:ruin_quiet structory:outcast_villager rnt:obelisks rnt:trenches""".split(),
    "bien": f"{NOVA}:conduit_ruin {NOVA}:ocean_structures {NOVA}:trident_trial_monument relics_artifacts:sea_skeleton rnt:cages".split(),
}
# Công trình khó nhân thêm hệ số < 1 (trước khi chuẩn hoá nhóm) để hiếm hơn cùng nhóm
HARD = {"ddd:dddtowers": 0.5, "ddd:dddungeons": 0.4, f"{NOVA}:illager_manor": 0.6,
        f"{NOVA}:stray_big_structures": 0.7, f"{NOVA}:shrine_tower": 0.7, f"{NOVA}:trident_trial_monument": 0.7,
        "structory_towers:ultra_rare_towers": 0.6, f"{NOVA}:bunker": 0.7}
# bộ của mod cũ/mới bị thay bằng lưới chung hoặc loại bỏ: ghi rỗng để các công trình khác vẫn tham chiếu được
RETIRED = [f"{NOVA}:strongholds_bunker", f"{NOVA}:badlands_miner_outpost_mineshafts"]
NEW_NS = {NOVA, "ddd", "illager_arena", "structory", "structory_towers", "relics_artifacts", "friendsandfoes", "magicalscepter",
          "ecologics", "icewarrior", "mos", "mns", "rnt", "elkonia", "elkonia_pc"}
# bộ của mod mới không nằm ở Overworld (End/Nether xử lý ở trên) hoặc là đồng tâm (giữ nguyên)
ELSEWHERE = {f"{NOVA}:end_castle", f"{NOVA}:end_lighthouses", f"{NOVA}:end_ship", f"{NOVA}:nether_structures", f"{NOVA}:nether_encampments",
             "structory_towers:nether_towers", "structory_towers:end_towers",
             "rnt:sculk"}  # ống sculk nhỏ dưới lòng đất Deep Dark: giữ nguyên
# Lâu đài boss của Elkonia: rất to nên có lưới riêng (bản đồ của người vẽ bản đồ tìm nhanh) và tránh xa lưới công trình lớn: (spacing, separation, salt, cách)
LAU_DAI = {"elkonia:ice_castle/ice_castle": (60, 32, 26020611, 9), "elkonia_pc:pillagers_conclave": (40, 20, 711260313, 9)}


def grid(spacing, separation, salt, avoid=None, chunks=0, far=0):
    p = {"type": "minecraft:random_spread", "salt": salt, "spacing": spacing, "separation": separation}
    if far:  # đảo chính của End phải trống cho trận rồng
        p |= {"type": "moogs_structures:advanced_random_spread", "min_distance_from_world_origin": far}
    if avoid:
        p["exclusion_zone"] = {"other_set": avoid, "chunk_count": chunks}
    return p


def main():
    sets, slopes, structures = {}, {}, set()
    for jar in sorted((ROOT / os.environ.get("DQ_MODS", "server-mods")).glob("*.jar")):
        with zipfile.ZipFile(jar) as z:
            for f in z.namelist():
                if s := re.fullmatch(r"data/([^/]+)/worldgen/structure/(.+)\.json", f):
                    structures.add(f"{s[1]}:{s[2]}")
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
    def co(structure):
        return structure.startswith("minecraft:") or structure in structures

    can = [*END_SETS, *NETHER_BIG_SETS, *NETHER_SMALL_SETS, *(f"{NOVA}:{n}" for n in NOVA_NETHER), f"{FN}:ore_shards",
           *(i for ids in OW_SETS.values() for i in ids), *LAU_DAI]
    vang = sorted({i for i in can if i not in sets and not i.startswith("minecraft:")}
                  | {k for k in [*END_BIG, *END_SMALL] if not co(k)}
                  | {f"{ns}:*" for ns in ("mvs", "mos", "mns") if not any(i.startswith(ns + ":") for i in sets)})
    if vang:
        if "--thieu-mod" not in sys.argv:
            raise SystemExit(f"dừng, chưa ghi gì. Bộ mod không có: {', '.join(vang)}\n"
                             "Bộ mod đang thử: đặt DQ_MODS=server-mods-moi. Cố ý dựng khi thiếu mod: thêm --thieu-mod")
        print("bỏ qua vì bộ mod không có:", ", ".join(vang))
    used = set()

    def of(set_id, weight):
        if set_id not in sets:
            return {}
        used.add(set_id)
        return {s["structure"]: weight for s in sets[set_id]["structures"] if co(s["structure"])}

    def share(set_ids, total, hard=True):
        """Chia `total` trọng số cho các bộ theo tần suất gốc (căn bậc hai số công trình / spacing), trong bộ theo trọng số gốc."""
        raw = {}
        for i in (i for i in set_ids if i in sets):
            used.add(i)
            v = sets[i]
            raw[i] = math.sqrt(len(v["structures"])) / v["placement"].get("spacing", 40) * (HARD.get(i, 1) if hard else 1)
        out, norm = {}, sum(raw.values())
        for i, r in raw.items():
            inner = sum(s["weight"] for s in sets[i]["structures"])
            for s in (s for s in sets[i]["structures"] if co(s["structure"])):
                out[s["structure"]] = out.get(s["structure"], 0) + total * r / norm * s["weight"] / inner
        return out

    def ints(weights, scale=4):
        return {k: max(1, round(v * scale)) for k, v in weights.items()}

    out = {}
    end = {i for i in sets if i.startswith("mes:") or re.fullmatch(RS + ":.*_end", i)} | {i for i in END_SETS if i in sets}
    end_big, end_small = ({k: w for k, w in t.items() if co(k)} for t in (END_BIG, END_SMALL))
    known = {s["structure"] for i in end for s in sets[i]["structures"] if co(s["structure"])}
    if "minecraft:end_cities" not in sets:  # không mod nào ghi đè: vẫn là bộ gốc của vanilla
        known.add("minecraft:end_city")
    assert known == set(end_big) | set(end_small), known ^ (set(end_big) | set(end_small))
    used |= end
    # Moog's cần đất phẳng nên hay trượt và nhường chỗ cho loại dễ tính (thành phố End, tháp): cho chúng thử trước
    first = lambda sets: {k: w * 8 if k.startswith("mes:") else w for k, w in sets.items()}
    out["minecraft:end_cities"] = (first(end_big), grid(11, 7, 10387313, far=1000))
    out["congtrinh:end_nho"] = (first(end_small), grid(13, 7, 71830211, "minecraft:end_cities", 4, far=1000))

    big, small = dict(NETHER_BIG_WEIGHT), {}
    for i, w in NETHER_BIG_SETS.items():
        big |= of(i, w)
    for i, w in NETHER_SMALL_SETS.items():
        small |= of(i, w)
    mns = sorted(i for i in sets if i.startswith("mns:"))
    for grp, ids in (("lon", [i for i in mns if not MNS_SMALL.search(i[4:])]), ("nho", [i for i in mns if MNS_SMALL.search(i[4:])])):
        extra = [f"{NOVA}:{n}" for n, g in NOVA_NETHER.items() if g == grp]
        (big if grp == "lon" else small).update(ints(share(ids + extra, MNS_TOTAL[grp]), 1))
    out["minecraft:nether_complexes"] = (big, grid(24, 13, 30084232))
    out["congtrinh:nether_nho"] = (small, grid(14, 7, 71830212, "minecraft:nether_complexes", 5))
    if (i := f"{FN}:ore_shards") in sets:
        out[i] = ({s["structure"]: s["weight"] for s in sets[i]["structures"] if co(s["structure"])}, grid(7, 3, 71830213))

    # Overworld: các nhóm mod mới + Moog's Voyager vào ba lưới (lớn, nhỏ, biển)
    mvs_big, mvs_small = [], []
    for i in sets:
        if i.startswith("mvs:") and i not in used:
            (mvs_small if MVS_SMALL.search(i[4:]) and i[4:] not in MVS_BIG else mvs_big).append(i)
    mos = sorted(i for i in sets if i.startswith("mos:"))
    groups = {"lon": {"mvs": mvs_big}, "nho": {"mvs": mvs_small}, "bien": {"mos": mos}}
    for g, ids in OW_SETS.items():
        for i in (i for i in ids if i in sets):
            groups[g].setdefault(i.split(":")[0], []).append(i)
    claimed = {i for g in groups.values() for ids in g.values() for i in ids} | set(RETIRED) | set(LAU_DAI) | ELSEWHERE | used
    stray = sorted(i for i in sets if i.split(":")[0] in NEW_NS and i not in claimed)
    assert not stray, f"bộ công trình của mod mới chưa có chỗ trong lưới: {stray}"
    for g in ("lon", "nho", "bien"):
        merged = {}
        for ns, ids in groups[g].items():
            for s, w in share(ids, OW_TOTAL[g][ns]).items():
                merged[s] = merged.get(s, 0) + w
        out[f"congtrinh:ow_{g}"] = (ints(merged), None)
    out["congtrinh:ow_lon"] = (out["congtrinh:ow_lon"][0], grid(32, 16, 71830214, "minecraft:villages", 8))
    out["congtrinh:ow_nho"] = (out["congtrinh:ow_nho"][0], grid(18, 9, 71830215, "congtrinh:ow_lon", 5))
    out["congtrinh:ow_bien"] = (out["congtrinh:ow_bien"][0], grid(26, 13, 71830216, "minecraft:ocean_monuments", 6))

    for i, (spacing, separation, salt, cach) in LAU_DAI.items():
        if i in sets:
            out[i] = ({s["structure"]: s["weight"] for s in sets[i]["structures"] if co(s["structure"])},
                      grid(spacing, separation, salt, "congtrinh:ow_lon", cach))

    shutil.rmtree(PACK, ignore_errors=True)
    # lưới cũ để rỗng chứ không xóa: vài công trình khác khai báo phải tránh các lưới này
    co_ns = {i.split(":")[0] for i in sets} | {"minecraft"}  # mod vắng thì không ghi gì dưới data/<namespace> của nó
    for i in sorted((used | {r for r in RETIRED if r.split(":")[0] in co_ns}) - set(out)):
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
