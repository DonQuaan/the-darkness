# Sinh datapacks/phuphep và them-client/lang-phuphep (chỉ dùng lúc dựng, sản phẩm là các tệp JSON/mcfunction).
import json, math, shutil
from pathlib import Path

GOC = Path(__file__).resolve().parents[2]
RA = GOC / "datapacks" / "phuphep"
LANG = GOC / "them-client" / "lang-phuphep"
if RA.exists():
    shutil.rmtree(RA)
MAU = {1: "#7FDBCA", 2: "#C792EA", 3: "#FFB13B"}
# min, mỗi cấp, độ rộng tới max; bàn 30 cấp chỉ thỉnh thoảng chạm 33 nên phép bậc 1 mới hiếm.
# Bậc 2-3 đặt cao hơn mọi mức phù phép của loot (không quá 100) để enchant_with_levels của mod khác không bao giờ bốc trúng.
CHI_PHI = {1: (33, 2, 20), 2: (150, 10, 50), 3: (200, 0, 100)}
DE = {1: 2, 2: 5, 3: 8}


def ghi(path, d):
    p = RA / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(d if isinstance(d, str) else json.dumps(d, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")


def tag(kind, name, *values, ns="dq"):
    ghi(f"data/{ns}/tags/{kind}/{name}.json", {"values": [v if not v.startswith("?") else {"id": v[1:], "required": False} for v in values]})


def ham(name, *lines):
    ghi(f"data/dq/function/phep/{name}.mcfunction", "\n".join(l.rstrip() for part in lines for l in part.strip("\n").split("\n")) + "\n")


# ---------- mảnh JSON ----------
def lin(base, per=None):
    return base if per is None or per == 0 else {"type": "minecraft:linear", "base": base, "per_level_above_first": per}


def add(v):
    return {"type": "minecraft:add", "value": v}


def ent(who, **p):
    return {"type": "minecraft:entity_properties", "entity": who, "predicate": {f"minecraft:{k.replace('__', '/')}": v for k, v in p.items()}}


def va(*t):
    t = [x for x in t if x]
    return t[0] if len(t) == 1 else {"type": "minecraft:all_of", "terms": list(t)}


def khong(t):
    return {"type": "minecraft:inverted", "term": t}


def neu(effect, req=None):
    return {"effect": effect} | ({"requirements": req} if req else {})


def danh(effect, affected="victim", enchanted="attacker", req=None):
    return {"affected": affected, "enchanted": enchanted} | neu(effect, req)


def chay(name):
    return {"type": "minecraft:run_function", "function": f"dq:phep/{name}"}


def het(*e):
    return {"type": "minecraft:all_of", "effects": list(e)}


def hieu_ung(ma, giay, cap=0):
    return {"type": "minecraft:apply_mob_effect", "to_apply": f"minecraft:{ma}", "min_duration": giay, "max_duration": giay, "min_amplifier": cap, "max_amplifier": cap}


def hat(particle, off=0.1, vx=-0.2, vy=0.1, speed=1.0):
    return {"type": "minecraft:spawn_particles", "particle": particle if isinstance(particle, dict) else {"type": f"minecraft:{particle}"},
            "horizontal_position": {"type": "in_bounding_box"}, "vertical_position": {"type": "entity_position", "offset": off},
            "horizontal_velocity": {"movement_scale": vx}, "vertical_velocity": {"base": vy}, "speed": speed}


def moi(ticks):  # luôn đứng đầu danh sách điều kiện để mỗi tick chỉ tốn một phép chia
    return ent("this", periodic_tick=ticks)


NGUOI_DANH = ent("attacker", type_specific__player={})
CAN_CHIEN = {"type": "minecraft:damage_source_properties", "predicate": {"is_direct": True}}
TEN = ent("direct_attacker", entity_type="#minecraft:arrows")
NGUOI = ent("this", type_specific__player={})


def diem(ai, muc):
    return {"type": "minecraft:score", "target": {"type": "minecraft:fixed", "name": ai} if ai.startswith("#") else ai, "score": muc}


def san(o):
    """Chiêu của người đánh đã hồi. Sát thương thêm lên chính nạn nhân đi cùng nhát đánh ("damage") chứ không phải một đòn riêng:
    đòn riêng nhỏ ghi đè bộ nhớ miễn đòn, người đánh sau đó nửa giây ăn thêm gần trọn một nhát."""
    return {"type": "minecraft:int_value_check", "value": diem("#gio", "dq.t"), "test": {"min": diem("attacker", f"dq.hoi.{o}")}}


MUA = {"type": "minecraft:weather_check", "raining": True}
DANG_BAY = ent("this", flags={"is_fall_flying": True})

PHEP = {}


def phep(bac, ma, ten, mota, do, cap, slots, effects, loai_tru=None, primary=None, weight=1):
    mn, per, rong = CHI_PHI[bac]
    d = {"description": {"translate": f"enchantment.dq.{ma}", "fallback": ten, "color": MAU[bac]},
         "supported_items": do, "weight": weight, "max_level": cap,
         "min_cost": {"base": mn, "per_level_above_first": per}, "max_cost": {"base": mn + rong, "per_level_above_first": per},
         "anvil_cost": DE[bac], "slots": slots, "effects": {f"minecraft:{k}": v for k, v in effects.items()}}
    if primary:
        d["primary_items"] = primary
    if loai_tru:
        d["exclusive_set"] = loai_tru if loai_tru.startswith("#") else f"#dq:loai_tru/{loai_tru}"
    ghi(f"data/dq/enchantment/{ma}.json", d)
    PHEP[ma] = (bac, ten, mota)


# ---------- nhóm vật phẩm, khối, quái ----------
tag("item", "phep/kiem", "#minecraft:swords", "?#runeforged:daggers", "?#runeforged:rapiers", "?#runeforged:greatswords", "?#runeforged:scythes")
tag("item", "phep/cung_no", "#minecraft:enchantable/bow", "#minecraft:enchantable/crossbow")
tag("item", "phep/canh", "minecraft:elytra")
tag("block", "phep/quang", "#minecraft:coal_ores", "#minecraft:copper_ores", "#minecraft:iron_ores", "#minecraft:gold_ores", "#minecraft:redstone_ores", "#minecraft:lapis_ores",
    "#minecraft:diamond_ores", "#minecraft:emerald_ores", "minecraft:nether_quartz_ore", "minecraft:ancient_debris", "?#c:ores")
tag("block", "phep/dat_lanh", "minecraft:grass_block", "minecraft:moss_block", "minecraft:pale_moss_block", "minecraft:moss_carpet", "minecraft:podzol", "minecraft:mycelium",
    "minecraft:rooted_dirt", "#minecraft:leaves", "?biomesoplenty:origin_grass_block")
tag("block", "phep/trong", "#minecraft:air", "minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern", "minecraft:dead_bush", "minecraft:bush",
    "minecraft:short_dry_grass", "minecraft:tall_dry_grass", "minecraft:leaf_litter", "minecraft:snow", "minecraft:light", "#minecraft:small_flowers", "minecraft:glow_lichen",
    "minecraft:warped_roots", "minecraft:crimson_roots", "minecraft:nether_sprouts")
tag("block", "phep/nguy_hiem", "minecraft:lava", "minecraft:water", "minecraft:fire", "minecraft:soul_fire", "minecraft:cactus", "minecraft:magma_block", "minecraft:powder_snow",
    "minecraft:sweet_berry_bush", "minecraft:wither_rose", "#minecraft:campfires")
# Chỉ những con này mới dính đòn lan: người, dân làng, thú nuôi, golem, quái trung lập (enderman, piglin xác sống) không bao giờ bị vạ lây.
VAN = """blaze bogged breeze camel_husk cave_spider creaking creeper drowned elder_guardian ender_dragon endermite evoker frostbite ghast giant guardian hoglin husk illusioner
magma_cube parched phantom piglin piglin_brute pillager ravager shulker silverfish skeleton slime spider stray vex vindicator warden witch wither wither_skeleton zoglin zombie
zombie_villager""".split()
MOD = """mcendgame:arachne mcendgame:bandit mcendgame:beakburn mcendgame:beastweaver mcendgame:beastweaver_vine mcendgame:beastweaver_wolf mcendgame:bonecrusher mcendgame:elf_duelist
mcendgame:scarred_one mcendgame:skeleton_mage mcendgame:spiderling mcendgame:swamp_golem mcendgame:thal_veyra mcendgame:thar_zul arcananovum:dragon_phantom arcananovum:dragon_wizard
arcananovum:nul_construct arcananovum:nul_guardian enderzoology:concussion_creeper enderzoology:dire_wolf enderzoology:fallen_knight enderzoology:fallen_mount enderzoology:infested_zombie
enderzoology:wither_cat enderzoology:wither_witch friendsandfoes:barnacle friendsandfoes:iceologer friendsandfoes:illusioner friendsandfoes:wildfire lost_relics:doppelganger
magicalscepter:sorcerer nycto:vampire variantsandventures:gelid variantsandventures:murk variantsandventures:thicket variantsandventures:verdant
mutantmonsters:mutant_creeper mutantmonsters:mutant_skeleton mutantmonsters:mutant_zombie new_ores_26_3_neo:star_guardian new_ores_26_3_neo:crater_crawler
zombifiedplayer:zombified_player""".split()
tag("entity_type", "phep/muc_tieu", *[f"minecraft:{v}" for v in VAN], *[f"?{m}" for m in MOD])

# ---------- loại trừ nhau ----------
tag("enchantment", "loai_tru/hut_mau", "?enchantmentsplus:lifesteal")
tag("enchantment", "loai_tru/tuyet_ky", "dq:dich_anh", "dq:loi_an", "?enchantmentsplus:thunderlord", "?runeforged:lightning")
tag("enchantment", "loai_tru/ten", "dq:mua_sao", "dq:bang_lan", "dq:phuong_hoang", "?nova_structures:ghasted", "?nova_structures:gravity", "?enchantmentsplus:stormstrike")
tag("enchantment", "loai_tru/dinh_ba", "dq:voi_rong", "dq:hai_than", "minecraft:channeling")
tag("enchantment", "loai_tru/ao", "dq:khien_hon", "dq:niet_ban")
tag("enchantment", "loai_tru/canh", "dq:thuan_gio", "dq:cuoi_gio")
tag("enchantment", "loai_tru/quang", "minecraft:silk_touch")

# ---------- loại sát thương của đòn lan: bị giáp cản, tôn trọng thời gian miễn đòn; riêng tia sét nhảy (set) thì không vì con đứng gần vừa ăn đòn quét của kiếm ----------
ghi("data/dq/damage_type/phep.json", {"message_id": "indirectMagic", "scaling": "never", "exhaustion": 0.0})
ghi("data/dq/damage_type/set.json", {"message_id": "indirectMagic", "scaling": "never", "exhaustion": 0.0})
ghi("data/dq/damage_type/chan.json", {"message_id": "indirectMagic", "scaling": "never", "exhaustion": 0.0})
ghi("data/dq/damage_type/bang.json", {"message_id": "indirectMagic", "scaling": "never", "exhaustion": 0.0, "effects": "freezing"})
ghi("data/dq/damage_type/lua.json", {"message_id": "indirectMagic", "scaling": "never", "exhaustion": 0.0, "effects": "burning"})
TAT = ["dq:phep", "dq:set", "dq:chan", "dq:bang", "dq:lua"]
tag("damage_type", "bypasses_cooldown", "dq:set", ns="minecraft")
tag("damage_type", "no_knockback", "dq:phep", "dq:set", "dq:bang", "dq:lua", ns="minecraft")
tag("damage_type", "is_freezing", "dq:bang", ns="minecraft")
tag("damage_type", "is_fire", "dq:lua", ns="minecraft")
tag("damage_type", "panic_causes", *TAT, ns="minecraft")

# ==================== BẬC 1 ====================
VK = "#minecraft:enchantable/sharp_weapon"
DEM = va({"type": "minecraft:time_check", "clock": "minecraft:overworld", "period": 24000, "value": {"min": 13000, "max": 23000}},
         ent("attacker", location={"dimension": "minecraft:overworld", "can_see_sky": True}))
phep(1, "vet_trang", "Vệt Trăng", "Đêm xuống, lưỡi vũ khí hớp ánh trăng: đứng dưới trời đêm thì chém đau hơn hẳn.", VK, 3, ["mainhand"],
     {"damage": [neu(add(lin(1.2, 1.2)), DEM)], "post_attack": [danh(chay("vet_trang"), req=va(CAN_CHIEN, DEM))]}, "#minecraft:exclusive_set/damage")
phep(1, "xe_giap", "Xé Giáp", "Lưỡi rìu tìm đúng khe hở, bỏ qua một phần giáp của đối thủ.", "#minecraft:axes", 3, ["mainhand"],
     {"armor_effectiveness": [neu(add(lin(-0.03, -0.03)))], "post_attack": [danh(chay("xe_giap"), req=CAN_CHIEN)]})
phep(1, "dau_san", "Dấu Thợ Săn", "Mũi tên để lại vệt sáng trên con mồi. Đang sáng mà trúng thêm phát nữa thì đau hơn.", "#dq:phep/cung_no", 2, ["mainhand"],
     {"damage": [neu(add(lin(0.4, 0.4)), va(TEN, ent("this", effects={"minecraft:glowing": {}})))],
      "post_attack": [danh(het(hieu_ung("glowing", lin(5.0, 3.0)), chay("dau_san")), req=TEN)]})
phep(1, "hai_luu", "Hải Lưu", "Cầm đinh ba dưới nước là có dòng hải lưu đẩy lưng, bơi nhanh như cá heo.", "#minecraft:enchantable/trident", 1, ["hand"],
     {"tick": [neu(het(hieu_ung("dolphins_grace", 2.0), chay("hai_luu")), va(moi(20), ent("this", flags={"is_in_water": True})))]})
phep(1, "xuyen_van", "Xuyên Vân", "Mỗi cú đâm xé ra một vòng mây, bước chân nhẹ bẫng trong chốc lát.", "#minecraft:enchantable/lunge", 2, ["mainhand"],
     {"post_piercing_attack": [neu(het(hieu_ung("speed", 2.5, lin(0.0, 1.0)), chay("xuyen_van")))]})
phep(1, "tinh_thach", "Tinh Thạch", "Quặng reo lên khi bị gõ và nhả thêm kinh nghiệm. Không đi cùng Silk Touch.", "#minecraft:pickaxes", 3, ["mainhand"],
     {"block_experience": [neu({"type": "minecraft:multiply", "factor": lin(1.25, 0.25)})],
      "hit_block": [neu(chay("tinh_thach"), {"type": "minecraft:location_check", "predicate": {"block": {"blocks": "#dq:phep/quang"}}})]}, "quang")
phep(1, "nhip_mo", "Nhịp Mỏ", "Vào nhịp là tay tự nhanh: mỗi nhát gõ có thể cho bạn vài giây Đào Nhanh.", "#minecraft:enchantable/mining_loot", 3, ["mainhand"],
     {"hit_block": [neu(het(hieu_ung("haste", 3.0, lin(0.0, 0.5)), chay("nhip_mo")),
                        {"type": "minecraft:random_chance", "chance": {"type": "minecraft:enchantment_level", "amount": lin(0.08, 0.06)}})]})
phep(1, "vung_chai", "Vững Chãi", "Chân như bén rễ: khó bị hất lùi, gặp vụ nổ cũng ít bay.", "#minecraft:enchantable/leg_armor", 3, ["legs"],
     {"attributes": [{"id": "dq:phep.vung_chai", "attribute": "minecraft:knockback_resistance", "amount": lin(0.08, 0.08), "operation": "add_value"},
                     {"id": "dq:phep.vung_chai", "attribute": "minecraft:explosion_knockback_resistance", "amount": lin(0.1, 0.1), "operation": "add_value"}],
      "post_attack": [danh(chay("vung_chai"), "victim", "victim", ent("this", flags={"is_on_ground": True}))]})
DAT = {"movement_affected_by": {"block": {"blocks": "#dq:phep/dat_lanh"}}}
phep(1, "buoc_hoa", "Bước Hoa", "Đi trên cỏ, rêu hay đất rừng thì hoa rơi theo gót và bước chân nhanh hơn.", "#minecraft:enchantable/foot_armor", 2, ["feet"],
     {"location_changed": [neu({"type": "minecraft:attribute", "id": "dq:phep.buoc_hoa", "attribute": "minecraft:movement_speed", "amount": lin(0.07, 0.06), "operation": "add_multiplied_base"},
                               va(khong(ent("this", vehicle={})),
                                  {"type": "minecraft:any_of", "terms": [ent("this", **DAT),  # đang nhảy thì giữ, khỏi giật tốc độ
                                                                         va({"type": "minecraft:enchantment_active_check", "active": True}, ent("this", flags={"is_on_ground": False, "is_fall_flying": False}))]}))],
      "tick": [neu(hat("cherry_leaves", 0.25, -0.1, 0.05), va(moi(5), ent("this", flags={"is_on_ground": True}, movement={"horizontal_speed": {"min": 0.5}}, **DAT)))]})
phep(1, "canh_thep", "Cánh Thép", "Bọc thép cho đôi cánh: bay lâu mòn hơn hẳn.", "#dq:phep/canh", 3, ["chest"],
     {"item_damage": [neu({"type": "minecraft:remove_binomial", "chance": lin(0.2, 0.15)})],
      "tick": [neu(hat("electric_spark", 0.3, -0.3, 0.0, 0.5), va(moi(8), DANG_BAY))]})
phep(1, "cau_mua", "Câu Mưa", "Trời đổ mưa là cá tranh nhau cắn câu, lại dễ dính đồ xịn hơn.", "#minecraft:enchantable/fishing", 3, ["mainhand"],
     {"fishing_time_reduction": [neu(add(lin(2.0, 2.0)), MUA)], "fishing_luck_bonus": [neu(add(1.0), MUA)],
      "tick": [neu(chay("cau_mua"), va(moi(30), MUA, ent("this", location={"can_see_sky": True})))]})
phep(1, "toa_thien", "Toạ Thiền", "Ngồi yên trên đất mà hít thở: vết thương tự lành, đổi lại bụng hơi đói.", "#minecraft:enchantable/chest_armor", 1, ["chest"],
     {"tick": [neu(het(hieu_ung("regeneration", 2.6), {"type": "minecraft:apply_exhaustion", "amount": 0.6}, chay("toa_thien")),
                   va(moi(40), ent("this", flags={"is_sneaking": True, "is_on_ground": True}, movement={"horizontal_speed": {"max": 0.1}})))]})

# ==================== BẬC 2 ====================
phep(2, "huyet_khe", "Huyết Khế", "Chém ra máu thì máu tìm về bạn. Có hạn mức: hồi xong phải đợi hơn một giây mới hồi tiếp.", VK, 2, ["mainhand"],
     {"post_attack": [danh(chay("huyet_khe"), req=va(CAN_CHIEN, NGUOI_DANH))]}, "hut_mau")
phep(2, "dia_chan", "Địa Chấn", "Nhảy lên bổ rìu xuống (đòn chí mạng) là đất nứt ra: quái quanh đó dính đòn và khựng lại.", "#minecraft:axes", 1, ["mainhand"],
     {"post_attack": [danh(chay("dia_chan"), req=va(CAN_CHIEN, NGUOI_DANH, ent("attacker", flags={"is_on_ground": False, "is_flying": False, "is_in_water": False}, movement={"fall_distance": {"min": 0.05}})))]})
TEN_CHAM = ent("this", entity_type="#minecraft:arrows")
# "damage" của tên còn nhân với tốc độ bay (cung căng hết khoảng 3) nên số ở đây bằng một phần ba số máu thêm
phep(2, "mua_sao", "Mưa Sao", "Tên chạm đâu, sao băng rơi xuống đó.", "#minecraft:enchantable/bow", 1, ["mainhand"],
     {"damage": [neu(add(0.66), va(TEN, NGUOI_DANH, san("sao")))],
      "post_attack": [danh(chay("mua_sao/trung"), req=va(TEN, NGUOI_DANH))], "hit_block": [neu(chay("mua_sao/dat"), TEN_CHAM)]}, "ten")
phep(2, "bang_lan", "Băng Lan", "Mũi tên nở ra một đoá băng, hơi lạnh lan sang cả bầy.", "#minecraft:enchantable/crossbow", 1, ["mainhand"],
     {"damage": [neu(add(0.5), va(TEN, NGUOI_DANH, san("bang"))), neu(add(2.0), va(TEN, NGUOI_DANH, ent("this", entity_type="#minecraft:freeze_hurts_extra_types"), san("bang")))],
      "post_attack": [danh(chay("bang_lan"), req=va(TEN, NGUOI_DANH))]}, "ten")
DINH_BA = ent("direct_attacker", entity_type="minecraft:trident")
phep(2, "voi_rong", "Vòi Rồng", "Ném trúng là cột nước xoáy dựng lên, hất cả bầy quái lên trời.", "#minecraft:enchantable/trident", 1, ["mainhand"],
     {"post_attack": [danh(chay("voi_rong"), req=va(DINH_BA, NGUOI_DANH))]}, "dinh_ba")
phep(2, "thien_thach", "Thiên Thạch", "Nện chuỳ từ trên cao như sao rơi: vòng lửa quét quanh điểm chạm mà không cháy nhà.", "#minecraft:enchantable/mace", 1, ["mainhand"],
     {"post_attack": [danh(het({"type": "minecraft:ignite", "duration": 4.0}, chay("thien_thach")),
                           req=va(NGUOI_DANH, ent("direct_attacker", flags={"is_flying": False}, movement={"fall_distance": {"min": 3.0}})))]})
CUOI = ent("attacker", vehicle={})
phep(2, "ky_si", "Kỵ Sĩ", "Ngồi trên lưng thú mà đâm thì đau hơn, thú cưỡi cũng hăng máu chạy nhanh.", "#minecraft:enchantable/lunge", 3, ["mainhand"],
     {"damage": [neu(add(lin(0.6, 0.6)), CUOI)], "post_attack": [danh(chay("ky_si"), req=va(CAN_CHIEN, CUOI))]}, "tuyet_ky")
CO_KE_DANH = ent("attacker")
phep(2, "khien_hon", "Khiên Hồn", "Máu tụt dưới bốn phần mười mà còn trúng đòn, khiên hồn tự bật che cho bạn. Mỗi 45 giây một lần.", "#minecraft:enchantable/chest_armor", 1, ["chest"],
     {"post_attack": [danh(chay("khien_hon"), "victim", "victim", NGUOI)]}, "ao")
phep(2, "tan_anh", "Tàn Ảnh", "Trúng đòn đôi khi để lại một tàn ảnh: bạn mờ đi hai giây, kẻ đánh thì loạng choạng.", "#minecraft:enchantable/leg_armor", 2, ["legs"],
     {"post_attack": [danh(chay("tan_anh"), "victim", "victim",
                           va(NGUOI, {"type": "minecraft:random_chance", "chance": {"type": "minecraft:enchantment_level", "amount": lin(0.12, 0.08)}}))]})
phep(2, "linh_giac", "Linh Giác", "Ngồi xuống mà lắng nghe: quái trong 16 khối hiện bóng qua cả tường.", "#minecraft:enchantable/head_armor", 1, ["head"],
     {"tick": [neu(chay("linh_giac"), va(moi(40), ent("this", type_specific__player={"input": {"sneak": True}})))]})


def day(dx, dz):
    n = math.hypot(dx, dz)
    return [round(-0.5 * dx / n, 3), 0.4, round(-0.5 * dz / n, 3)]


# Lực đẩy phải qua "explode" (client cộng thêm vào vận tốc đang có); apply_impulse sẽ ghi đè vận tốc lượn của người chơi.
# "explode" chỉ nhận độ lệch cố định nên chia hướng bay thành 8 cung theo vận tốc (khối/giây). Tâm nổ sát người, tầm chỉ hơn một khối
# để không hất ai đứng gần. Kháng đẩy của vụ nổ (Blast Protection, Vững Chãi) được bù trọn trong lúc lượn, không thì gió mất tác dụng.
THUAN_LUONG = {"type": "minecraft:attribute", "attribute": "minecraft:explosion_knockback_resistance", "amount": -4.0, "operation": "add_value"}
HUONG = []
for dx in (-1, 0, 1):
    for dz in (-1, 0, 1):
        if dx or dz:
            truc = lambda d: {"min": 6.0} if d > 0 else {"max": -6.0} if d < 0 else {"min": -5.999, "max": 5.999}
            HUONG.append(neu({"type": "minecraft:explode", "block_interaction": "none", "knockback_multiplier": lin(0.11, 0.11), "offset": day(dx, dz), "radius": 0.6,
                              "small_particle": {"type": "minecraft:small_gust"}, "large_particle": {"type": "minecraft:small_gust"}},
                             va(moi(20), DANG_BAY, ent("this", movement={"x": truc(dx), "z": truc(dz)}))))
phep(2, "thuan_gio", "Thuận Gió", "Cứ mỗi giây lượn lại có luồng gió đẩy sau lưng, bay xa hơn hẳn mà không tốn pháo hoa.", "#dq:phep/canh", 3, ["chest"],
     {"location_changed": [neu({"id": "dq:phep.thuan_gio"} | THUAN_LUONG, DANG_BAY)], "tick": HUONG + [neu(chay("thuan_gio"), va(moi(20), DANG_BAY))]}, "canh")

# ==================== BẬC 3 ====================
AM_SAT = va(CAN_CHIEN, NGUOI_DANH, ent("attacker", flags={"is_sneaking": True}), khong(ent("attacker", vehicle={})))
phep(3, "dich_anh", "Dịch Ảnh", "Vừa ngồi vừa chém: nhát ấy đau hơn hẳn, bạn tan vào bóng tối rồi hiện ra ngay sau lưng đối thủ nếu ở đó có chỗ đứng. Hồi 6 giây.", "#dq:phep/kiem", 1, ["mainhand"],
     {"damage": [neu(add(4.0), va(AM_SAT, san("anh")))], "post_attack": [danh(chay("dich_anh"), req=AM_SAT)]}, "tuyet_ky")
phep(3, "loi_an", "Lôi Ấn", "Ba nhát đóng ấn, nhát thứ tư gọi sấm giáng xuống, tia sét nhảy sang ba con đứng gần.", "#minecraft:enchantable/weapon", 1, ["mainhand"],
     {"damage": [neu(add(6.0), va(CAN_CHIEN, NGUOI_DANH, {"type": "minecraft:entity_scores", "entity": "this", "scores": {"dq.an": {"min": 3}}},
                                  {"type": "minecraft:int_value_check", "value": diem("this", "dq.an.t"), "test": {"min": diem("#gio", "dq.t"), "max": diem("#han", "dq.t")}}, san("loi")))],
      "post_attack": [danh(chay("loi_an"), req=va(CAN_CHIEN, NGUOI_DANH))]}, "tuyet_ky")
phep(3, "phuong_hoang", "Phượng Hoàng Tiễn", "Mũi tên hoá phượng hoàng, bung cánh lửa ngay nơi nó chạm. Lửa chỉ thiêu quái, không cháy nhà. Hồi 3 giây.", "#dq:phep/cung_no", 1, ["mainhand"],
     {"damage": [neu(add(1.66), va(TEN, NGUOI_DANH, san("hoang")))],
      "post_attack": [danh(chay("phuong_hoang/trung"), req=va(TEN, NGUOI_DANH))], "hit_block": [neu(chay("phuong_hoang/dat"), TEN_CHAM)]}, "ten")
phep(3, "hai_than", "Hải Thần Nổi Giận", "Ném trúng thì sấm và sóng cùng giáng xuống, trời nắng cũng mặc. Bạn được biển che chở thêm vài giây. Hồi 4 giây.", "#minecraft:enchantable/trident", 1, ["mainhand"],
     {"post_attack": [danh(chay("hai_than"), req=va(DINH_BA, NGUOI_DANH))]}, "dinh_ba")
phep(3, "niet_ban", "Niết Bàn", "Chỉ còn một phần tư máu, bạn bùng cháy như phượng hoàng: đốt lùi bầy quái và hồi máu dần. Mỗi 5 phút một lần, không đỡ được đòn kết liễu.",
     "#minecraft:enchantable/chest_armor", 1, ["chest"], {"post_attack": [danh(chay("niet_ban"), "victim", "victim", NGUOI)]}, "ao")
phep(3, "cuoi_gio", "Cưỡi Gió", "Đang lượn mà bấm ngồi: một luồng gió bốc bạn vút lên cao. Hồi 8 giây, mỗi lần tốn 4 độ bền; cánh sắp rách thì gió không nâng nữa.", "#dq:phep/canh", 1, ["chest"],
     {"location_changed": [neu({"id": "dq:phep.cuoi_gio"} | THUAN_LUONG, DANG_BAY)],
      "tick": [neu(chay("cuoi_gio/dem"), moi(20)),
               neu(het({"type": "minecraft:explode", "block_interaction": "none", "knockback_multiplier": 1.48, "offset": [0.0, -0.3, 0.0], "radius": 0.5,
                        "small_particle": {"type": "minecraft:gust_emitter_small"}, "large_particle": {"type": "minecraft:gust_emitter_small"}, "sound": "minecraft:entity.wind_charge.wind_burst"},
                       {"type": "minecraft:change_item_damage", "amount": 4.0}, chay("cuoi_gio/thoi")),
                   va(ent("this", type_specific__player={"input": {"sneak": True}}), DANG_BAY, {"type": "minecraft:entity_scores", "entity": "this", "scores": {"dq.gio": {"max": 0}}},
                      ent("this", equipment={"chest": {"predicates": {"minecraft:damage": {"durability": {"min": 6}}}}})))]}, "canh")  # chừa lại cho cánh ít nhất 2 độ bền: hao thẳng tay thì vỡ giữa trời
phep(3, "dap_van", "Đạp Vân", "Rơi như bước trên mây: tiếp đất đỡ đau, mây bung ra quật ngã đám quái quanh chân.", "#minecraft:enchantable/foot_armor", 1, ["feet"],
     {"attributes": [{"id": "dq:phep.dap_van", "attribute": "minecraft:safe_fall_distance", "amount": 3.0, "operation": "add_value"},
                     {"id": "dq:phep.dap_van", "attribute": "minecraft:fall_damage_multiplier", "amount": -0.35, "operation": "add_multiplied_base"}],
      "tick": [neu(hat("cloud", 0.05, 0.0, 0.0, 0.0), va(moi(6), ent("this", flags={"is_on_ground": False, "is_fall_flying": False, "is_flying": False}, movement={"fall_distance": {"min": 1.0}})))]})
ghi("data/dq/advancement/phep/dap_van.json", {"criteria": {"roi": {"trigger": "minecraft:fall_from_height", "conditions": {
    "player": ent("this", equipment={"feet": {"predicates": {"minecraft:enchantments": [{"enchantments": "dq:dap_van"}]}}}), "distance": {"y": {"min": 4.0}}}}},
    "rewards": {"function": "dq:phep/dap_van"}})

# ==================== HÀM ====================
CD = {"huyet": 0, "chan": 30, "sao": 20, "bang": 40, "voi": 40, "thach": 20, "khien": 900, "anh": 120, "loi": 10, "hoang": 60, "than": 80, "niet": 6000, "van": 40}
ghi("data/minecraft/tags/function/load.json", {"values": ["dq:phep/nap"]})
ghi("data/minecraft/tags/function/tick.json", {"values": ["dq:phep/gio"]})
ham("gio", "# giờ của tick này cho điều kiện hồi chiêu trong các tệp phù phép; hàm chạy trước lúc thế giới tăng giờ nên cộng 1. #han: ấn đóng ngay tick này thì chưa tính", "execute store result score #gio dq.t run time query gametime",
    "scoreboard players add #gio dq.t 1", "scoreboard players operation #han dq.t = #gio dq.t", "scoreboard players add #han dq.t 119")
ham("nap", "kill @e[type=marker,tag=dq.tam]", "# bảng điểm: dq.t là ô nháp, dq.hoi.* là mốc hồi chiêu (thời gian game), dq.an* là số ấn trên nạn nhân",
    "scoreboard objectives add dq.t dummy", *[f"scoreboard objectives add dq.hoi.{k} dummy" for k in CD],
    "scoreboard objectives add dq.gio dummy", "scoreboard objectives add dq.an dummy", "scoreboard objectives add dq.an.t dummy")
ham("hoi", "# Hồi chiêu dùng chung, chạy với người dùng phép: trả 1 và gắn thẻ dq.toi nếu được phép, trả 0 nếu còn chờ.",
    "execute store result score #gio dq.t run time query gametime",
    "$execute if score @s dq.hoi.$(o) > #gio dq.t run return 0",
    "$scoreboard players operation @s dq.hoi.$(o) = #gio dq.t",
    "$scoreboard players add @s dq.hoi.$(o) $(t)",
    "tag @s add dq.toi", "return 1")


def xin(o, tu="attacker", thoat="0"):
    """Xin hồi chiêu từ ngữ cảnh nạn nhân/mũi tên; chưa hồi thì thoát."""
    return f"""scoreboard players set #ok dq.t 0
execute on {tu} store result score #ok dq.t run function dq:phep/hoi {{o:"{o}",t:{CD[o]}}}
execute if score #ok dq.t matches 0 run return {thoat}"""


def tra(tu="attacker"):
    return f"execute on {tu} run tag @s remove dq.toi"


# Công tính cho người dùng phép ("from"), nhưng thực thể trực tiếp ("by") phải khác người chơi: MCEndgame thấy người chơi cầm chuỳ
# đang rơi là tính lại trọn cú nện cho mọi đòn, đòn lan 4 máu thành 33. Có distance thì chỉ tìm trong thế giới này.
BOI = "by @s from @p[tag=dq.toi,distance=0..]"
TAM = "by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]"  # đứng ở tâm để quái bị hất văng ra ngoài
CAM_TAM, NHO_TAM = 'summon marker ~ ~ ~ {Tags:["dq.tam"]}', "kill @e[type=marker,tag=dq.tam,distance=..1]"
QUAI = "type=#dq:phep/muc_tieu"
BOSS = "type=!#dq:phep/muc_tieu,tag=dqboss"  # boss của mod dq-boss dựng trên golem sắt, enderman: hai loài này bản thường không bị vạ lây
NGHE = "@a[distance=..32]"


def lan(khoang, gioi_han, lenh, them=""):
    """Chạy một lệnh với từng con quái quanh điểm nổ, kể cả boss riêng của server."""
    return [f"execute as @e[{QUAI},distance={khoang},limit={gioi_han}{them}] {lenh}", f"execute as @e[{BOSS},distance={khoang},limit=2] {lenh}"]


def dinh_ba(them):
    """Đinh ba ném: MCEndgame tính lại từ đầu, luôn 8 máu, bỏ qua "damage" của phép trên cây đinh ba. Cũng không đánh thành đòn riêng nhỏ (xem san):
    đánh 8 + thêm bằng loại tôn trọng thời gian miễn đòn thì game chỉ trừ phần vượt quá cú ném vừa rồi."""
    return f"damage @s {8 + them} dq:phep {BOI}"


def keu(sound, vol, pitch, who=NGHE):
    return f"playsound minecraft:{sound} player {who} ~ ~ ~ {vol} {pitch}"


def r(x):
    s = f"{x:.2f}".rstrip("0").rstrip(".")
    return "~" if s in ("0", "-0") else "~" + s


def m(x):
    s = f"{x:.2f}".rstrip("0").rstrip(".")
    return "^" if s in ("0", "-0") else "^" + s


def vong(p, n, ban_kinh, y, delta="0.12 0.05 0.12", speed=0.02, count=2):
    return [f"particle {p} {r(ban_kinh * math.cos(2 * math.pi * i / n))} {r(y)} {r(ban_kinh * math.sin(2 * math.pi * i / n))} {delta} {speed} {count}" for i in range(n)]


def toa(p, n, y, speed):  # hạt bay ra ngoài theo vòng
    return [f"particle {p} ~ {r(y)} ~ {math.cos(2 * math.pi * i / n):.2f} 0.03 {math.sin(2 * math.pi * i / n):.2f} {speed} 0" for i in range(n)]


# --- hình vẽ dùng chung ---
zz = [(0, 0), (0.35, 0.8), (-0.1, 1.6), (0.4, 2.4), (0.05, 3.2), (-0.4, 4.0), (0.1, 4.8), (0.5, 5.6), (0.15, 6.4), (-0.3, 7.2), (0.1, 8.0)]
tia = []
for (x0, y0), (x1, y1) in zip(zz, zz[1:]):
    for k in range(2):
        t = k / 2
        tia.append(f"particle electric_spark {r(x0 + (x1 - x0) * t)} {r(y0 + (y1 - y0) * t)} {r((x0 + (x1 - x0) * t) * 0.4)} 0.03 0.18 0.03 0 5 force")
ham("ve/set", "# tia sét vẽ bằng hạt: không gọi lightning_bolt thật nên không cháy, không biến heo/dân làng", *tia,
    "particle flash{color:[0.75,0.88,1.0,1.0]} ~ ~1 ~ 0 0 0 0 1", "particle end_rod ~ ~0.6 ~ 0.2 0.4 0.2 0.12 10", *toa("electric_spark", 10, 0.15, 0.9),
    keu("entity.lightning_bolt.impact", 0.9, 1.1), keu("entity.lightning_bolt.thunder", 0.5, 1.5))
canh = [(0.45, 1.25), (0.9, 1.75), (1.4, 2.15), (1.95, 2.35), (2.5, 2.2), (2.95, 1.8), (2.4, 1.6), (1.85, 1.4), (1.3, 1.15), (0.8, 0.85)]
ham("ve/canh_lua", "# đôi cánh phượng hoàng, dang ngang theo hướng nhìn", *[f"particle {'flame' if i % 3 else 'small_flame'} {m(s * x)} {m(y)} {m(-0.12 * x)} 0.07 0.07 0.07 0.012 3" for s in (1, -1) for i, (x, y) in enumerate(canh)],
    "particle flame ~ ~1 ~ 0.15 0.5 0.15 0.03 14", "particle lava ~ ~0.8 ~ 0.4 0.3 0.4 0 6", "particle dust_color_transition{from_color:[1.0,0.85,0.35],to_color:[0.9,0.2,0.05],scale:1.6} ~ ~1.2 ~ 1.2 0.7 1.2 0 26",
    "particle flash{color:[1.0,0.72,0.3,1.0]} ~ ~1 ~ 0 0 0 0 1")
sao = []
for gx, gz in ((0, 0), (1.6, 0.7), (-1.3, 1.2), (0.6, -1.7), (-1.1, -1.0)):
    sao += [f"particle end_rod {r(gx + 0.28 * h)} {r(0.4 + h)} {r(gz + 0.12 * h)} 0.02 0.1 0.02 0 2 force" for h in (0.0, 1.1, 2.2, 3.3, 4.4)]
    sao.append(f"particle firework {r(gx)} ~0.3 {r(gz)} 0.05 0.05 0.05 0.1 6")
ham("ve/sao", *sao, "particle dust_color_transition{from_color:[1.0,0.97,0.75],to_color:[0.45,0.55,1.0],scale:1.3} ~ ~0.8 ~ 1.5 0.6 1.5 0 24",
    keu("block.amethyst_cluster.break", 0.9, 1.5), keu("entity.firework_rocket.twinkle", 0.7, 1.4))

# --- bậc 1 ---
ham("vet_trang", "particle end_rod ~ ~1 ~ 0.35 0.45 0.35 0.03 4", "particle dust_color_transition{from_color:[0.88,0.94,1.0],to_color:[0.35,0.45,0.95],scale:1.1} ~ ~1.1 ~ 0.45 0.5 0.45 0 10",
    keu("block.amethyst_block.chime", 0.6, 1.7, "@a[distance=..16]"))
ham("xe_giap", 'particle item{item:"minecraft:iron_nugget"} ~ ~1.1 ~ 0.2 0.3 0.2 0.12 6', "particle crit ~ ~1.1 ~ 0.3 0.4 0.3 0.25 6", keu("item.shield.block", 0.35, 1.7, "@a[distance=..16]"))
ham("dau_san", "particle wax_on ~ ~1 ~ 0.4 0.6 0.4 0.6 10", keu("block.note_block.bell", 0.5, 1.6))
ham("hai_luu", "particle bubble ~ ~0.6 ~ 0.4 0.4 0.4 0.05 8", "particle dolphin ~ ~0.6 ~ 0.5 0.4 0.5 0 6")
ham("xuyen_van", *[f"execute rotated ~ ~ anchored eyes positioned ^ ^-0.2 ^1.8 run particle cloud {m(0.55 * math.cos(2 * math.pi * i / 8))} {m(0.55 * math.sin(2 * math.pi * i / 8))} ^ 0.02 0.02 0.02 0.01 1" for i in range(8)],
    keu("entity.breeze.slide", 0.35, 1.8, "@a[distance=..16]"))
ham("tinh_thach", "particle wax_off ~ ~ ~ 0.4 0.4 0.4 0.4 7", "particle glow ~ ~ ~ 0.45 0.45 0.45 0 4", keu("block.amethyst_block.resonate", 0.6, 1.4, "@a[distance=..12]"))
ham("nhip_mo", "particle scrape ~ ~ ~ 0.45 0.45 0.45 0.6 8", keu("block.note_block.basedrum", 0.6, 1.2, "@s"), keu("block.note_block.hat", 0.5, 1.5, "@s"))
ham("vung_chai", *vong('block{block_state:"minecraft:deepslate"}', 6, 0.6, 0.1, "0.1 0.02 0.1", 0, 2), keu("block.deepslate.step", 0.7, 0.7, "@a[distance=..12]"))
ham("cau_mua", "particle falling_water ~ ~2.2 ~ 0.5 0.2 0.5 0 5", "particle splash ~ ~0.1 ~ 0.5 0 0.5 0 6")
ham("toa_thien", *vong("enchant", 8, 0.9, 1.2, "0 0 0", 0, 1), "particle composter ~ ~0.4 ~ 0.35 0.3 0.35 0 4", keu("block.beacon.ambient", 0.35, 1.6, "@s"))

# --- bậc 2 ---
MOT_LAN = "# khối đỡ tên thay đổi (piston, đào mất) là tên rơi rồi cắm lại: mỗi mũi chỉ nổ một lần\nexecute if entity @s[tag=dq.no] run return 0\ntag @s add dq.no"
ham("huyet_khe", "# chạy với nạn nhân", "scoreboard players set #ok dq.t 0", "execute on attacker store result score #ok dq.t run function dq:phep/huyet_khe/hut", "execute if score #ok dq.t matches 0 run return 0",
    "particle dust{color:[0.62,0.0,0.04],scale:1.4} ~ ~1.1 ~ 0.25 0.4 0.25 0 14", "particle damage_indicator ~ ~1.2 ~ 0.15 0.2 0.15 0.15 2",
    "execute on attacker at @s run particle dust{color:[0.95,0.1,0.15],scale:0.9} ~ ~1.1 ~ 0.3 0.45 0.3 0 8", keu("entity.warden.heartbeat", 0.8, 1.5, "@a[distance=..16]"))
ham("huyet_khe/hut", "# Regeneration chạy đúng 1 giây: bậc 2 = 1 máu, bậc 3 = 3 máu. Hồi chiêu 1,5 s (cấp I) hoặc 2,5 s (cấp II) là trần hút máu.",
    "execute store result score #gio dq.t run time query gametime", "execute if score @s dq.hoi.huyet > #gio dq.t run return 0", "scoreboard players operation @s dq.hoi.huyet = #gio dq.t",
    'execute if items entity @s weapon.mainhand *[minecraft:enchantments~[{enchantments:"dq:huyet_khe",levels:{min:2}}]] run return run function dq:phep/huyet_khe/cap2',
    "scoreboard players add @s dq.hoi.huyet 30", "effect give @s minecraft:regeneration 1 2 true", "return 1")
ham("huyet_khe/cap2", "scoreboard players add @s dq.hoi.huyet 50", "effect give @s minecraft:regeneration 1 3 true", "return 1")
ham("dia_chan", "# chạy với nạn nhân của đòn chí mạng", xin("chan"),
    CAM_TAM, *lan("0.01..3.5", 6, f"run damage @s 3 dq:chan {TAM}", ",sort=nearest"), NHO_TAM, *lan("..3.5", 7, "run effect give @s minecraft:slowness 2 1 true"), tra(),
    *vong('dust_pillar{block_state:"minecraft:coarse_dirt"}', 10, 1.6, 0.1, "0.15 0 0.15", 0.12, 3), *vong('block{block_state:"minecraft:stone"}', 8, 2.8, 0.1, "0.2 0.05 0.2", 0.1, 3),
    "particle dust_plume ~ ~0.2 ~ 1.2 0.1 1.2 0.05 14", keu("item.mace.smash_ground", 0.9, 0.8), keu("block.deepslate.break", 1, 0.6))
ham("mua_sao/trung", "# chạy với nạn nhân", xin("sao"), "function dq:phep/mua_sao/roi", tra())
ham("mua_sao/dat", "# chạy với mũi tên vừa cắm vào khối", MOT_LAN, xin("sao", "origin"), "function dq:phep/mua_sao/roi", tra("origin"))
ham("mua_sao/roi", *lan("0.01..3.5", 8, f"run damage @s 3 dq:phep {BOI}"), "function dq:phep/ve/sao")
ham("bang_lan", "# chạy với nạn nhân; is_freezing nên quái lửa đứng gần đau gấp năm", xin("bang"), "effect give @s minecraft:slowness 3 2 true", "effect give @s minecraft:freezing 6 0 true",
    *lan("0.01..4", 8, "at @s run function dq:phep/bang_lan/lan"), tra(),
    *toa("snowflake", 14, 0.5, 0.35), *vong('block{block_state:"minecraft:blue_ice"}', 8, 1.1, 0.15, "0.15 0.1 0.15", 0.05, 3), "particle snowflake ~ ~1 ~ 0.5 0.7 0.5 0.03 16",
    'particle item{item:"minecraft:ice"} ~ ~1 ~ 0.2 0.3 0.2 0.18 10', keu("block.glass.break", 0.8, 1.4), keu("entity.player.hurt_freeze", 0.9, 1.2))
ham("bang_lan/lan", f"damage @s 1.5 dq:bang {BOI}", "effect give @s minecraft:slowness 2 1 true", "effect give @s minecraft:freezing 4 0 true", "particle snowflake ~ ~0.9 ~ 0.35 0.6 0.35 0.02 8", 'particle block{block_state:"minecraft:ice"} ~ ~0.3 ~ 0.3 0.2 0.3 0 5')
xoay = [f"particle {'splash' if i % 2 else 'bubble_pop'} {r((0.5 + 0.09 * i) * math.cos(i * 0.9))} {r(0.28 * i)} {r((0.5 + 0.09 * i) * math.sin(i * 0.9))} 0.08 0.08 0.08 0.02 4" for i in range(18)]
ham("voi_rong", "# chạy với nạn nhân", xin("voi"), dinh_ba(2), *lan("0.01..3.5", 7, f"run damage @s 2 dq:phep {BOI}"),
    f"effect give @e[{QUAI},distance=..3.5,limit=8] minecraft:levitation 1 7 true", tra(), *xoay, "particle falling_water ~ ~3 ~ 0.9 1.2 0.9 0 30", "particle cloud ~ ~0.2 ~ 0.8 0.05 0.8 0.04 10",
    keu("item.trident.riptide_2", 0.8, 0.8), keu("entity.player.splash.high_speed", 0.9, 0.9))
ham("thien_thach", "# chạy với nạn nhân của cú nện từ 3 khối trở lên", xin("thach"), *lan("0.01..4", 8, f"run damage @s 4 dq:lua {BOI}"), tra(),
    *toa("flame", 16, 0.2, 0.32), *vong("lava", 6, 1.6, 0.3, "0.2 0 0.2", 0, 1), *vong('dust_pillar{block_state:"minecraft:magma_block"}', 10, 2.2, 0.1, "0.15 0 0.15", 0.15, 3),
    "particle explosion ~ ~0.5 ~ 0.6 0.2 0.6 0 3", "particle large_smoke ~ ~0.4 ~ 1.2 0.2 1.2 0.03 16", "particle flash{color:[1.0,0.55,0.2,1.0]} ~ ~0.6 ~ 0 0 0 0 1",
    keu("entity.generic.explode", 0.7, 0.8), keu("item.firecharge.use", 0.8, 0.7))
ham("ky_si", "particle crit ~ ~1 ~ 0.3 0.4 0.3 0.4 10", "execute on attacker on vehicle run effect give @s minecraft:speed 3 1 true",
    "execute on attacker on vehicle at @s run particle dust_plume ~ ~0.2 ~ 0.4 0.05 0.4 0.03 6", keu("entity.horse.gallop", 0.7, 1.2, "@a[distance=..16]"))


def duoi_mau(phan):  # máu hiện tại (x10) so với phần của máu tối đa
    return f"""execute store result score #mau dq.t run data get entity @s Health 10
execute store result score #nguong dq.t run attribute @s minecraft:max_health get {phan * 10:g}
execute unless score #mau dq.t matches 1.. run return 0
execute if score #mau dq.t > #nguong dq.t run return 0"""


def dang_hoi(o):  # xem trước để khỏi đọc máu khi còn hồi chiêu
    return f"execute store result score #gio dq.t run time query gametime\nexecute if score @s dq.hoi.{o} > #gio dq.t run return 0"


ham("khien_hon", "# chạy với người mặc áo vừa trúng đòn", dang_hoi("khien"), duoi_mau(0.4), f'function dq:phep/hoi {{o:"khien",t:{CD["khien"]}}}', "tag @s remove dq.toi",
    "effect give @s minecraft:absorption 10 1 true", "effect give @s minecraft:resistance 4 0 true", *vong("soul_fire_flame", 14, 1.1, 1.0, "0 0.25 0", 0.005, 2), *vong("sculk_soul", 6, 0.8, 0.3, "0 0.1 0", 0.04, 1),
    "particle dust_color_transition{from_color:[0.55,0.95,1.0],to_color:[0.1,0.35,0.55],scale:1.3} ~ ~1 ~ 0.6 0.7 0.6 0 24", keu("item.shield.block", 1, 0.7), keu("block.respawn_anchor.charge", 0.8, 1.4))
ham("tan_anh", "# chạy với người mặc quần vừa trúng đòn", "effect give @s minecraft:invisibility 2 0 true", "effect give @s minecraft:speed 2 1 true", "execute on attacker run effect give @s minecraft:slowness 1 3 true",
    "execute on attacker run effect give @s minecraft:weakness 2 0 true", "particle large_smoke ~ ~0.9 ~ 0.25 0.5 0.25 0.01 16", "particle squid_ink ~ ~1 ~ 0.25 0.5 0.25 0.02 8",
    "particle dust{color:[0.12,0.08,0.2],scale:1.8} ~ ~0.9 ~ 0.22 0.5 0.22 0 18", keu("entity.illusioner.mirror_move", 0.9, 1.2))
ham("linh_giac", f"effect give @e[{QUAI},distance=..16,limit=24] minecraft:glowing 3 0 true", "particle sculk_charge_pop ~ ~1.5 ~ 0.35 0.2 0.35 0.02 6", keu("entity.warden.heartbeat", 0.8, 1, "@s"))
ham("thuan_gio", "particle cloud ~ ~0.2 ~ 0.5 0.1 0.5 0.01 4", keu("entity.breeze.idle_air", 0.35, 1.5, "@s"))

# --- bậc 3 ---
# Chỗ đứng sau lưng và cả đường tới đó: hai vệt cách nhau nửa khối, chân và đầu, mỗi 0,3 khối, để tường dày một khối hay góc chéo cũng chặn được.
DUONG = " ".join(f"if block {m(s)} {m(y)} {m(-0.3 * k)} #dq:phep/trong" for k in range(1, 6) for s in (0.25, -0.25) for y in (0.1, 1.1))
ham("dich_anh", "# chạy với nạn nhân, hướng nhìn của nạn nhân; sát thương thêm đã nằm trong nhát chém", xin("anh"), tra(), "effect give @s minecraft:slowness 1 4 true", "effect give @s minecraft:blindness 2 0 true",
    "scoreboard players set #thong dq.t 0",
    "execute anchored eyes positioned ^ ^ ^ anchored feet on attacker facing entity @s eyes store result score #thong dq.t run function dq:phep/dich_anh/nhin",
    f"execute if score #thong dq.t matches 1 rotated ~ 0 {DUONG} positioned ^ ^ ^-1.5 unless block ~ ~-0.6 ~ #dq:phep/trong unless block ~ ~-0.6 ~ #dq:phep/nguy_hiem run return run function dq:phep/dich_anh/toi",
    "function dq:phep/dich_anh/khoi")
ham("dich_anh/nhin", "# từ mắt nạn nhân lần về mắt người chém: vướng khối là đang chém qua khe, song sắt, cửa sổ thì không được dịch sang", "execute unless block ~ ~ ~ #dq:phep/trong run return 0",
    "execute if entity @s[distance=..1.7] run return 1", "execute unless entity @s[distance=..8] run return 0", "execute positioned ^ ^ ^0.4 run return run function dq:phep/dich_anh/nhin")
ham("dich_anh/toi", "# vị trí là chỗ sẽ hiện ra", "execute on attacker at @s run function dq:phep/dich_anh/khoi", "execute facing entity @s eyes on attacker run tp @s ~ ~ ~ ~ ~", "function dq:phep/dich_anh/khoi")
ham("dich_anh/khoi", "particle large_smoke ~ ~0.9 ~ 0.25 0.5 0.25 0.02 18", "particle reverse_portal ~ ~0.9 ~ 0.25 0.6 0.25 0.05 26", "particle dust{color:[0.2,0.05,0.35],scale:1.6} ~ ~0.9 ~ 0.25 0.5 0.25 0 14",
    keu("entity.enderman.teleport", 0.6, 0.6), keu("entity.phantom.flap", 0.8, 0.7))
ham("loi_an", "# chạy với nạn nhân: đếm ấn, bỏ quá 6 giây thì mất ấn", "execute store result score #gio dq.t run time query gametime",
    "# đòn quét của kiếm gọi hàm này vài lần cho cùng một con trong một nhát: chỉ tính lần đầu", "scoreboard players operation #hoi dq.t = @s dq.an.t", "scoreboard players operation #hoi dq.t -= #gio dq.t",
    "execute if score #hoi dq.t matches 120 run return 0",
    "execute if score @s dq.an.t < #gio dq.t run scoreboard players set @s dq.an 0", "scoreboard players operation @s dq.an.t = #gio dq.t", "scoreboard players add @s dq.an.t 120",
    "scoreboard players add @s dq.an 1", "execute if score @s dq.an matches ..3 run return run function dq:phep/loi_an/an", xin("loi", thoat="run function dq:phep/loi_an/cung_nhat"), "scoreboard players set @s dq.an 0",
    *lan("0.01..5", 3, "at @s run function dq:phep/loi_an/nhay", ",sort=nearest"), tra(), "function dq:phep/ve/set")
ham("loi_an/cung_nhat", "# một nhát quét trúng nhiều con thì chỉ một con gọi sét, các con kia cũng mất ấn; hồi chiêu bắt đầu ngay tick này là dấu của cùng một nhát",
    "execute on attacker run scoreboard players operation #hoi dq.t = @s dq.hoi.loi", "scoreboard players operation #hoi dq.t -= #gio dq.t",
    f"execute if score #hoi dq.t matches {CD['loi']} run scoreboard players set @s dq.an 0")
ham("loi_an/an", *vong("electric_spark", 6, 0.5, 2.1, "0 0 0", 0, 1), keu("block.copper_bulb.turn_on", 0.7, 1.6, "@a[distance=..16]"))
ham("loi_an/nhay", f"damage @s 3 dq:set {BOI}", "particle electric_spark ~ ~1 ~ 0.3 0.6 0.3 0.25 14", keu("entity.firework_rocket.blast", 0.4, 1.8, "@a[distance=..16]"))
ham("phuong_hoang/trung", "# chạy với nạn nhân", xin("hoang"), "function dq:phep/phuong_hoang/no", tra())
ham("phuong_hoang/dat", "# chạy với mũi tên vừa cắm vào khối", MOT_LAN, xin("hoang", "origin"), "function dq:phep/phuong_hoang/no", tra("origin"))
ham("phuong_hoang/no", *lan("0.01..4", 10, f"run damage @s 5 dq:lua {BOI}"), "execute rotated ~ 0 run function dq:phep/ve/canh_lua", *toa("flame", 14, 0.3, 0.28),
    keu("entity.blaze.shoot", 0.9, 0.8), keu("entity.phantom.flap", 1, 0.6), keu("item.firecharge.use", 0.7, 1.2))
ham("hai_than", "# chạy với nạn nhân", xin("than"), dinh_ba(5), CAM_TAM, *lan("0.01..4.5", 8, f"run damage @s 3 dq:chan {TAM}"), NHO_TAM,
    "execute on attacker run effect give @s minecraft:conduit_power 6 0 true", tra(), "function dq:phep/ve/set", *toa("splash", 12, 0.3, 1), *vong("falling_water", 12, 2.4, 1.2, "0.2 0.4 0.2", 0, 3),
    "particle nautilus ~ ~1.5 ~ 1 0.8 1 0.4 24", "particle bubble_pop ~ ~0.6 ~ 1.4 0.4 1.4 0.03 20", keu("item.trident.thunder", 0.9, 1.1), keu("entity.player.splash.high_speed", 1, 0.7))
ham("niet_ban", "# chạy với người mặc áo vừa trúng đòn (còn sống)", dang_hoi("niet"), duoi_mau(0.25), f'function dq:phep/hoi {{o:"niet",t:{CD["niet"]}}}',
    "effect give @s minecraft:regeneration 5 2 true", "effect give @s minecraft:fire_resistance 10 0 true", CAM_TAM, *lan("..6", 12, f"run damage @s 5 dq:chan {TAM}"), NHO_TAM, "tag @s remove dq.toi",
    "execute rotated ~ 0 run function dq:phep/ve/canh_lua", *toa("flame", 20, 0.4, 0.45), "particle totem_of_undying ~ ~1 ~ 0.4 0.7 0.4 0.35 40",
    keu("item.totem.use", 0.6, 1.2), keu("entity.blaze.shoot", 1, 0.6), 'title @s actionbar {"text":"Niết Bàn! Từ tro tàn, bạn đứng dậy.","color":"gold"}')
ham("cuoi_gio/dem", "# mỗi giây một lần khi đang đeo cánh", "scoreboard players add @s dq.gio 0", "execute if score @s dq.gio matches 1 run playsound minecraft:block.amethyst_block.chime player @s ~ ~ ~ 0.6 1.8",
    "execute if score @s dq.gio matches 1.. run scoreboard players remove @s dq.gio 1")
ham("cuoi_gio/thoi", "scoreboard players set @s dq.gio 8", *vong("cloud", 12, 0.9, -0.4, "0.05 0 0.05", 0.02, 1), "particle small_gust ~ ~-0.5 ~ 0.6 0.1 0.6 0 5", keu("entity.breeze.wind_burst", 0.7, 1))
ham("dap_van", "# phần thưởng của advancement ẩn: người mang giày vừa tiếp đất từ 4 khối trở lên", "advancement revoke @s only dq:phep/dap_van", "scoreboard players set #ok dq.t 0",
    f'execute store result score #ok dq.t run function dq:phep/hoi {{o:"van",t:{CD["van"]}}}', "execute if score #ok dq.t matches 0 run return 0",
    CAM_TAM, *lan("..4", 10, f"run damage @s 4 dq:chan {TAM}"), NHO_TAM, *lan("..4", 10, "run effect give @s minecraft:slowness 2 1 true"), "tag @s remove dq.toi",
    *toa("cloud", 18, 0.15, 0.32), *vong("white_ash", 6, 1.5, 0.4, "0.3 0.2 0.3", 0, 4), "particle small_gust ~ ~0.2 ~ 1 0.05 1 0 6", keu("entity.wind_charge.wind_burst", 0.7, 0.8), keu("block.wool.fall", 1, 0.7))

# ==================== PHÂN PHỐI ====================
bac = {b: [f"dq:{k}" for k, v in PHEP.items() if v[0] == b] for b in (1, 2, 3)}
for b, l in bac.items():
    tag("enchantment", f"bac{b}", *l)
    ghi(f"data/dq/loot_table/sach/bac{b}.json", {"type": "minecraft:generic", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:book", "modifier": [
        {"type": "minecraft:enchant_randomly", "options": f"#dq:bac{b}", "only_compatible": False},
        {"type": "minecraft:set_components", "components": {"minecraft:rarity": ["uncommon", "rare", "epic"][b - 1]}}]}]}]})
tag("enchantment", "in_enchanting_table", "#dq:bac1", ns="minecraft")
tag("enchantment", "treasure", "#dq:bac2", "#dq:bac3", ns="minecraft")  # Bàn phù phép Nửa Đêm của Arcana Novum tính giá gấp đôi
tag("enchantment", "tooltip_order", *[f"dq:{k}" for k in sorted(PHEP, key=lambda k: -PHEP[k][0])], ns="minecraft")
ghi("data/dq/villager_trade/librarian/5/sach_bac1.json", {
    "merchant_predicate": {"type": "minecraft:random_chance", "chance": 0.35},
    "wants": {"id": "minecraft:emerald", "count": {"type": "minecraft:uniform", "min": 40, "max": 64}}, "additional_wants": {"id": "minecraft:book"},
    "gives": {"id": "minecraft:enchanted_book"},
    "given_item_modifier": [{"type": "minecraft:enchant_randomly", "options": "#dq:bac1", "only_compatible": False}],
    "max_uses": 3, "reputation_discount": 0, "xp": 30})
tag("villager_trade", "librarian/level_5", "dq:librarian/5/sach_bac1", ns="minecraft")
ghi("pack.mcmeta", {"pack": {"description": "Phu phep moi (dq): 30 phep, 3 bac", "min_format": [129, 0], "max_format": [129, 0]}})

# ---------- ngôn ngữ ----------
LANG.mkdir(parents=True, exist_ok=True)
lang = {}
for k, (b, ten, mota) in PHEP.items():
    lang[f"enchantment.dq.{k}"] = ten
    lang[f"enchantment.dq.{k}.desc"] = mota
for n in ("en_us", "vi_vn"):  # client để tiếng Anh vẫn phải đọc được tiếng Việt nên hai tệp giống nhau
    (LANG / f"{n}.json").write_text(json.dumps(lang, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
assert {b: len(l) for b, l in bac.items()} == {1: 12, 2: 11, 3: 7}, bac
print("ok", {b: len(l) for b, l in bac.items()}, sum(1 for _ in RA.rglob("*") if _.is_file()), "tep")
