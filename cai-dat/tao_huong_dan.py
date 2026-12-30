"""Sinh hướng dẫn chơi từ một nguồn dữ liệu: datapack datapacks/huongdan (cây thành tựu "Hành trình DQ",
quyển "Cẩm nang DQ", công thức ghép sách) và trang cai-dat/huong-dan.html (pack.example.com/huong-dan).
Công thức, boss, phù phép đọc thẳng từ jar mod, mã mod boss và cấu hình nên không chép tay.

Dùng: python -X utf8 cai-dat/tao_huong_dan.py   (cần server-mods/ và mod/lib/server-*.jar)
"""
import html, io, json, pathlib, re, shutil, sys, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(GOC / "tools"))
from goi_client import BAN_CAN  # noqa: E402
GOI = GOC / "datapacks" / "huongdan"
TRANG = GOC / "cai-dat" / "huong-dan.html"
LINK = "https://pack.example.com/huong-dan"

# ---------- Đọc công thức, tag, tên món trong jar ----------
CT, THE, TEN_EN, MON_MOD = {}, {}, {}, set()


def doc_zip(z):
    for n in z.namelist():
        p = n.split("/")
        if n.startswith("META-INF/") and n.endswith(".jar"):
            doc_zip(zipfile.ZipFile(io.BytesIO(z.read(n))))
        elif n.endswith(".json") and len(p) > 3:
            if p[0] == "data" and p[2] == "recipe":
                CT[f"{p[1]}:{'/'.join(p[3:])[:-5]}"] = json.loads(z.read(n).decode("utf-8-sig"), strict=False)
            elif p[0] == "data" and p[2] == "tags" and p[3] == "item":
                THE.setdefault(f"{p[1]}:{'/'.join(p[4:])[:-5]}", []).extend(json.loads(z.read(n).decode("utf-8-sig"), strict=False)["values"])
            elif p[0] == "assets" and p[2] == "lang" and p[3] == "en_us.json":
                TEN_EN.update(json.loads(z.read(n).decode("utf-8-sig"), strict=False))
            elif p[0] == "assets" and p[2] == "items":
                MON_MOD.add(f"{p[1]}:{'/'.join(p[3:])[:-5]}")


for jar in [*(GOC / "mod" / "lib").glob("server-*.jar"), *sorted((GOC / "server-mods").glob("*.jar"))]:
    doc_zip(zipfile.ZipFile(jar))

# Tên tiếng Việt cho món hay nhắc; món khác giữ tên tiếng Anh như JEI hiển thị
VI = {
    "stick": "Que gỗ", "planks": "Ván gỗ", "#planks": "Ván gỗ", "#logs": "Gỗ tròn", "paper": "Giấy", "feather": "Lông vũ", "ink_sac": "Túi mực", "amethyst_shard": "Mảnh thạch anh tím",
    "ender_pearl": "Ngọc Ender", "gold_ingot": "Thỏi vàng", "gold_nugget": "Hạt vàng", "iron_ingot": "Thỏi sắt", "copper_ingot": "Thỏi đồng", "diamond": "Kim cương", "leather": "Da",
    "string": "Tơ", "chest": "Rương", "stone_bricks": "Gạch đá", "stone_brick_slab": "Phiến gạch đá", "brick": "Viên gạch", "bricks": "Khối gạch", "campfire": "Lửa trại",
    "wooden_shovel": "Xẻng gỗ", "water_bucket": "Xô nước", "nether_bricks": "Gạch Nether", "netherite_scrap": "Netherite Scrap", "netherite_ingot": "Thỏi Netherite",
    "crafting_table": "Bàn chế tạo", "comparator": "Bộ so sánh redstone", "glowstone_dust": "Bụi đá phát sáng", "redstone": "Bụi đá đỏ", "compass": "La bàn", "glass": "Kính",
    "iron_boots": "Ủng sắt", "iron_chestplate": "Áo giáp sắt", "iron_helmet": "Mũ sắt", "iron_leggings": "Quần sắt", "iron_block": "Khối sắt", "obsidian": "Obsidian", "nether_star": "Sao Nether",
    "cobblestone": "Đá cuội", "iron_nugget": "Hạt sắt", "lapis_lazuli": "Ngọc lưu ly", "arrow": "Mũi tên", "book": "Sách", "wheat_seeds": "Hạt lúa mì", "rotten_flesh": "Thịt thối",
    "#c:ingots/iron": "Thỏi sắt", "#c:ingots/gold": "Thỏi vàng", "#c:ingots/copper": "Thỏi đồng", "#c:ingots/netherite": "Thỏi Netherite", "#c:gems/diamond": "Kim cương",
    "#c:gems/quartz": "Thạch anh Nether", "#c:nuggets/gold": "Hạt vàng", "#c:chests": "Rương", "#c:chests/wooden": "Rương gỗ", "#c:leathers": "Da", "#c:strings": "Tơ",
    "#c:rods/wooden": "Que gỗ", "#trapdoors": "Cửa sập", "#c:ender_pearls": "Ngọc Ender", "#c:dusts/glowstone": "Bụi phát sáng", "#c:glass_blocks/colorless": "Kính",
    "#c:buckets/water": "Xô nước", "#travelersbackpack:sleeping_bags": "Túi ngủ", "#c:foods/bread": "Bánh mì", "#c:foods/leafy_green": "Rau lá", "#c:crops/tomato": "Cà chua",
    "#c:crops/onion": "Hành tây", "#c:foods/raw_beef": "Thịt bò sống", "#c:crops/carrot": "Cà rốt", "#c:crops/potato": "Khoai tây", "#iron_tool_materials": "Thỏi sắt", "#c:nuggets/iron": "Hạt sắt",
    "lever": "Cần gạt", "#buttons": "Nút bấm", "#c:glass_panes/colorless": "Tấm kính", "gunpowder": "Thuốc súng", "dried_kelp": "Tảo bẹ khô", "iron_trapdoor": "Cửa sập sắt", "redstone_torch": "Đuốc đá đỏ",
    "item_frame": "Khung treo", "writable_book": "Sách và bút", "phantom_membrane": "Màng Phantom", "hay_block": "Kiện rơm", "oak_slab": "Tấm lát sồi", "flower_pot": "Chậu hoa", "glass_bottle": "Lọ thuỷ tinh", "bone_meal": "Bột xương",
}


def ten(x):
    """Tên để hiển thị cho một nguyên liệu: chuỗi id, #tag hoặc danh sách."""
    if isinstance(x, dict):
        x = x.get("item") or x.get("id") or "#" + x.get("tag", "?")
    if isinstance(x, list):
        return " hoặc ".join(dict.fromkeys(map(ten, x)))
    tho = x.replace("minecraft:", "")
    if tho in VI:
        return VI[tho]
    ns, _, p = x.lstrip("#").partition(":")
    if not p:
        ns, p = "minecraft", ns
    t_ = TEN_EN.get(f"item.{ns}.{p}") or TEN_EN.get(f"block.{ns}.{p}") or p.split("/")[-1].replace("_", " ").title()
    return re.sub("§.", "", t_)  # tên trong jar có khi kèm mã màu


# ---------- Cây thành tựu ----------
def co(*ids, **them):
    """Tiêu chí: có một trong các món này trong người (người chơi cũ đã có đồ thì tự hoàn thành)."""
    return {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": list(ids) if len(ids) > 1 else ids[0], **them}]}}


def giet(loai, the=None):
    p = {"minecraft:entity_type": loai}
    if the:
        p["minecraft:entity_tags"] = {"any_of": [the] if isinstance(the, str) else list(the)}
    return {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": {"type": "minecraft:entity_properties", "entity": "this", "predicate": p}}}


def o_dau(**dk):
    return {"trigger": "minecraft:location", "conditions": {"player": {"type": "minecraft:entity_properties", "entity": "this", "predicate": {"minecraft:location": dk}}}}


def chi(loai, **dk):
    return {"trigger": "minecraft:" + loai, **({"conditions": dk} if dk else {})}


NUT = []  # (mã, cha, tên, biểu tượng, mô tả, tiêu chí, xp, quà, khung)


def nut(ma, cha, tieu_de, icon, mo_ta, tieu_chi, xp=10, qua=(), khung="task"):
    NUT.append((ma, cha, tieu_de, icon, mo_ta, tieu_chi if isinstance(tieu_chi, list) else [tieu_chi], xp, qua, khung))


def bo(ns, *ids):
    return [f"{ns}:{i}" for i in ids]


nut("root", None, "Hành trình DQ", "minecraft:filled_map", "Bấm L để xem việc tiếp theo. Nút nào đủ đồ sẽ tự sáng. Quyển Cẩm nang DQ đã nằm trong túi bạn.", chi("tick"), 0)

# -- Nhánh sinh tồn và bếp
nut("go", "root", "Cây gỗ đầu tiên", "minecraft:crafting_table", "Đấm cây lấy gỗ rồi ghép Bàn chế tạo (4 ván gỗ).", co("minecraft:crafting_table"), 10, [("minecraft:bread", 8)])
nut("cup_da", "go", "Đồ nghề bằng đá", "minecraft:stone_pickaxe", "Ghép cuốc đá: 3 đá cuội + 2 que. Đá ở ngay dưới lớp đất.", co("minecraft:stone_pickaxe"), 10, [("minecraft:torch", 16)])
nut("giuong", "go", "Chỗ ngủ an toàn", "minecraft:red_bed", "Ngủ một giấc (3 len + 3 ván). Giường cũng là điểm hồi sinh.", [co("#minecraft:beds"), chi("slept_in_bed")], 15, [("minecraft:cooked_beef", 8)])
nut("sat", "cup_da", "Thời đồ sắt", "minecraft:iron_ingot", "Đào quặng sắt rồi nung. Sắt là chìa khoá cho balo, dao, giáp hiệp sĩ.", co("minecraft:iron_ingot"), 15, [("minecraft:bread", 8)])
nut("khien", "sat", "Giơ khiên lên", "minecraft:shield", "1 thỏi sắt + 6 ván gỗ. Khiên chặn được tên, sao của boss và nhiều đòn chiêu.", co("minecraft:shield", *bo("shields", "copper_shield", "gold_shield", "diamond_shield", "netherite_shield")), 15, [("minecraft:arrow", 32)])
nut("dao", "giuong", "Dao bếp", "farmersdelight:iron_knife", "Dao Farmer's Delight: 1 đá lửa / sắt / kim cương đặt trên 1 que. Dùng cắt cỏ lấy rơm, thái thịt.", co(*bo("farmersdelight", "flint_knife", "copper_knife", "iron_knife", "golden_knife", "diamond_knife", "netherite_knife")), 10, [("farmersdelight:tomato_seeds", 4), ("farmersdelight:onion", 4)])
nut("thot", "dao", "Thớt gỗ", "farmersdelight:cutting_board", "Ghép từ que và ván gỗ. Đặt đồ lên thớt rồi chuột phải bằng dao để thái.", co("farmersdelight:cutting_board"), 10, [("farmersdelight:rice", 4)])
nut("noi", "thot", "Nồi hầm", "farmersdelight:cooking_pot", "5 sắt, 2 gạch, 1 xẻng gỗ, 1 xô nước. Đặt nồi trên lửa trại hoặc bếp lò rồi mới nấu được.", co("farmersdelight:cooking_pot"), 20, [("farmersdelight:cabbage_seeds", 4), ("minecraft:bowl", 8)])
nut("bo_ham", "noi", "Bữa ăn tử tế", "farmersdelight:beef_stew", "Nấu Bò hầm trong nồi (thịt bò, cà rốt, khoai) hoặc làm Hamburger. Món Farmer's Delight cho hiệu ứng no lâu.", co("farmersdelight:beef_stew", "farmersdelight:hamburger", "farmersdelight:chicken_soup", "farmersdelight:vegetable_soup", "farmersdelight:fried_rice"), 30, [("minecraft:golden_carrot", 8)], "goal")
nut("cho", "thot", "Chợ nông trại", "farmingforblockheads:market", "1 len đỏ, ván và gỗ tròn. Đặt Market rồi mua hạt giống, cây non bằng emerald.", co("farmingforblockheads:market"), 20, [("minecraft:emerald", 4)])

# -- Nhánh đi lại và kho đồ
WAYSTONE = THE["waystones:waystones"]
nut("da_dich_chuyen", "root", "Đá dịch chuyển", "waystones:warp_stone", "Warp Stone: 4 thạch anh tím ở góc, 4 ngọc Ender ở cạnh, 1 thỏi vàng ở giữa.", co("waystones:warp_stone"), 20, [("minecraft:stone_bricks", 8)])
nut("cot_moc", "da_dich_chuyen", "Cột mốc Waystone", "waystones:andesite_waystone", "Warp Stone + gạch đá. Đặt ở nhà, chuột phải để ghi nhớ. Waystone ở làng cũng kích hoạt được.", co(*WAYSTONE), 30, [("waystones:warp_scroll", 3)], "goal")
nut("cuon_giay", "cot_moc", "Cuộn giấy về nhà", "waystones:warp_scroll", "Warp Scroll / Return Scroll: giấy, hạt vàng, túi mực. Giữ chuột phải để bay về Waystone.", co("waystones:warp_scroll", "waystones:return_scroll", "waystones:bound_scroll"), 10, [("minecraft:ender_pearl", 2)])
BALO = bo("travelersbackpack", "standard", "iron", "gold", "diamond", "netherite")
nut("balo", "root", "Balo du hành", "travelersbackpack:standard", "Da, tơ, rương gỗ (thêm bình chứa và túi ngủ nếu muốn). Đeo lên lưng, bấm B để mở.", co(*BALO), 25, [("travelersbackpack:blank_upgrade", 2)])
nut("balo_len_cap", "balo", "Balo to hơn", "travelersbackpack:iron_tier_upgrade", "Ghép Tier Upgrade (8 sắt quanh Blank Upgrade) rồi ép vào balo ở bàn rèn, dùng 1 tấm da làm khuôn.", co(*BALO[1:], *bo("travelersbackpack", "iron_tier_upgrade", "gold_tier_upgrade", "diamond_tier_upgrade")), 25, [("minecraft:leather", 6)])
nut("kho", "balo", "Kho thông minh", "toms_storage:storage_terminal", "Tom's Storage: Inventory Connector áp vào dãy rương, gắn Storage Terminal để tìm mọi món trong một màn hình.", co("toms_storage:storage_terminal", "toms_storage:crafting_terminal"), 30, [("minecraft:chest", 8)])
nut("kho_xa", "kho", "Kho bỏ túi", "toms_storage:wireless_terminal", "Wireless Terminal: ván, ống nhòm, so sánh, ngọc Ender, bụi phát sáng, kính. Mở kho từ xa.", co("toms_storage:wireless_terminal", "toms_storage:adv_wireless_terminal"), 40, [("minecraft:ender_pearl", 4)], "goal")

# -- Nhánh vũ khí, giáp, phép
VK = [i for i in sorted(MON_MOD) if i.startswith(("weaponsexpanded:", "runeforged:")) and re.search(r"(katana|greatsword|rapier|halberd|glaive|longsword|battleaxe|morningstar|warhammer|scythe|dagger|broadsword|longbow)$", i)]
nut("vu_khi", "root", "Vũ khí mới", "weaponsexpanded:iron_katana", "Thử katana, đại kiếm, thương, lưỡi hái... Gõ tên trong JEI (bấm R) để xem công thức.", co(*VK, "knightarmorweapons:knight_long_sword", "vikingarmorweapons:viking_battle_axe", "vikingarmorweapons:viking_hammer"), 20, [("minecraft:iron_ingot", 6)])
nut("hiep_si", "vu_khi", "Hiệp sĩ hay Viking", "knightarmorweapons:knight_helmet", "Nâng giáp sắt: Knight = giáp sắt + sắt + da. Viking = giáp sắt + 1 tấm da.", co(*bo("knightarmorweapons", "knight_helmet", "knight_chestplate", "knight_leggings", "knight_boots"), *bo("vikingarmorweapons", "viking_helmet", "viking_chestplate", "viking_leggings", "viking_boots")), 20, [("minecraft:leather", 8)])
nut("phu_phep", "vu_khi", "Bàn phù phép", "minecraft:enchanting_table", "1 sách, 2 kim cương, 4 obsidian. Kê kệ sách xung quanh. 12 phép mới bậc 1 ra ngay ở bàn này.", [co("minecraft:enchanting_table"), chi("enchanted_item")], 25, [("minecraft:lapis_lazuli", 16)])
nut("phep_moi", "phu_phep", "Phép của DQ", "minecraft:enchanted_book", "Kiếm một món mang phép mới (bậc 1: bàn phù phép, thủ thư bậc 5; bậc cao hơn: rương hiếm, boss). Danh sách 30 phép ở trang web.", [co("minecraft:enchanted_book", predicates={"minecraft:stored_enchantments": [{"enchantments": f"#dq:bac{b}"}]}) for b in (1, 2, 3)] + [{"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"predicates": {"minecraft:enchantments": [{"enchantments": f"#dq:bac{b}"}]}}]}} for b in (1, 2, 3)], 40, [("minecraft:experience_bottle", 8)], "goal")
DA_RUNE = bo("runeforged", "shaping_stone", "reinforcement_stone", "tempering_stone", "reforging_stone", "rune_fragment", "edict_stone", "infusion_gem", "ascension_stone")
nut("rune", "vu_khi", "Đá Rune", "runeforged:shaping_stone", "Đánh quái, câu cá, buôn bán sẽ ra Rune Stone. Đặt Shaping Stone cùng trang bị vào bàn chế tạo để thêm dòng chỉ số.", co(*DA_RUNE), 25, [("minecraft:experience_bottle", 4)])
nut("rune_cao", "rune", "Thợ rèn Rune", "runeforged:infusion_gem", "Ghép Infusion Gem (lưu ly, kim cương, vàng) hoặc Edict Stone (đá cuội, kim cương, vàng).", co("runeforged:infusion_gem", "runeforged:edict_stone", "runeforged:ascension_stone"), 40, [("minecraft:diamond", 2)], "goal")
nut("di_vat", "rune", "Di vật cổ", "relics_artifacts:ancient_fragment", "Nhặt Ancient Fragment rồi ghép bùa (nam châm, lông vũ, nhẫn...). Món để trong túi là có tác dụng.", co(*sorted(i for i in MON_MOD if i.startswith("relics_artifacts:") and not i.endswith(("stone", "cobblestone")))), 25, [("minecraft:ender_pearl", 2)])
nut("tho_san", "vu_khi", "Thợ săn đêm", "nycto:wooden_stake", "Ma cà rồng ra đêm không trăng ở rừng. Ghép Cọc Gỗ (4 mũi tên + 1 gỗ tròn) để hạ chúng.", co("nycto:wooden_stake", "nycto:garlic", "nycto:vampiric_dagger", "nycto:aconite"), 20, [("minecraft:arrow", 16)])

# -- Nhánh khai khoáng
NEO = "new_ores_26_3_neo"
nut("dong_thau", "root", "Quặng mới", f"{NEO}:bronze_ingot", "Đào Bronze (như đồng), Silver và Steel (như sắt). Quặng thô đem nung.", co(*bo(NEO, "raw_bronze", "bronze_ingot", "raw_silver", "silver_ingot", "raw_steel", "steel_ingot")), 15, [("minecraft:torch", 32)])
nut("kim_cuong", "dong_thau", "Kim cương!", "minecraft:diamond", "Đào sâu quanh Y -58. Nhớ mang xô nước.", co("minecraft:diamond"), 30, [("minecraft:cooked_beef", 16)])
DA_QUY = ["ruby", "sapphire", "topaz", "angelite", "turmaline", "tanzanite"]
nut("da_quy", "kim_cuong", "Đá quý lạ", f"{NEO}:ruby", "Ruby, Sapphire, Topaz (hiếm hơn kim cương), Angelite, Turmaline, Tanzanite (như kim cương). Đủ bộ giáp có thưởng riêng.", co(*bo(NEO, *DA_QUY)), 40, [("minecraft:experience_bottle", 8)])
nut("nhan", "da_quy", "Chiếc nhẫn", f"{NEO}:ring", "4 thỏi vàng ghép Ring, rồi bọc 8 viên đá cùng loại. Đeo ở tay phụ nhận hiệu ứng.", co(*bo(NEO, *[g + "_ring" for g in DA_QUY + ["onyx", "moonstone", "sunstone"]])), 40, [("minecraft:gold_ingot", 4)])
nut("thien_thach", "da_quy", "Sao rơi", f"{NEO}:core_fragment", "Vài đêm lại có thiên thạch rơi, khung chat báo chỗ. Hạ lũ canh hố lấy Core Fragment, đào Moonstone và Sunstone.", co(*bo(NEO, "core_fragment", "moonstone", "sunstone")), 40, [("minecraft:golden_apple", 2)])
nut("star_guardian", "thien_thach", "Star Guardian", f"{NEO}:star_signal", "Ghép Star Signal (Core Fragment, Moonstone, Sunstone, kim cương), dùng ban đêm trong hố thiên thạch. Khiên đỡ được sao.", giet(f"{NEO}:star_guardian"), 300, [("minecraft:diamond", 6)], "challenge")

# -- Nhánh khám phá
nut("kham_pha", "root", "Lên đường", "minecraft:compass", "Ghép La bàn hoặc Bản đồ. Bấm J mở bản đồ JourneyMap, đặt điểm đánh dấu nhà.", co("minecraft:compass", "minecraft:map", "minecraft:filled_map"), 10, [("minecraft:map", 1), ("minecraft:bread", 8)])
nut("lang", "kham_pha", "Tới làng", "minecraft:emerald", "Tìm một ngôi làng rồi đổi đồ với dân làng. Thủ thư bậc 5 bán phép mới.", [o_dau(structures="#minecraft:village"), chi("villager_trade")], 20, [("minecraft:emerald", 5)])
nut("hop_ham", "kham_pha", "Hầm thử thách", "minecraft:trial_key", "Trial Chambers: đánh lồng thử thách lấy chìa, mở Vault.", [o_dau(structures="minecraft:trial_chambers"), co("minecraft:trial_key")], 40, [("minecraft:golden_apple", 2)])
nut("den_bien", "kham_pha", "Đền dưới biển", "minecraft:prismarine_shard", "Tìm Đền Biển (Ocean Monument). Mang thuốc thở nước.", [o_dau(structures="minecraft:monument"), giet("minecraft:elder_guardian")], 40, [("minecraft:sponge", 2)])
nut("thap_bang", "kham_pha", "Tháp băng", "minecraft:blue_ice", "Tìm Ice Guard Tower ở vùng tuyết. Cầm xô dung nham làm tan băng trong phòng để gọi Ice Warrior.", [o_dau(structures="#icewarrior:ice_guard_tower"), giet("minecraft:stray", "icew.hitbox")], 60, [("minecraft:golden_carrot", 8)])
nut("toi_tam", "hop_ham", "Thành phố cổ", "minecraft:echo_shard", "Ancient City dưới Deep Dark. Đi khom, đừng đánh thức Warden.", [o_dau(structures="minecraft:ancient_city"), co("minecraft:echo_shard")], 60, [("minecraft:experience_bottle", 8)], "goal")

# -- Nhánh Nether
nut("nether", "root", "Cổng Nether", "minecraft:flint_and_steel", "Khung obsidian 4x5 rồi châm lửa. Mặc một món vàng cho Piglin đỡ gây sự.", [chi("changed_dimension", to="minecraft:the_nether"), o_dau(dimension="minecraft:the_nether"), co("minecraft:blaze_rod")], 30, [("minecraft:golden_helmet", 1)])
nut("que_lua", "nether", "Que quỷ lửa (Blaze Rod)", "minecraft:blaze_rod", "Tìm Pháo đài Nether, hạ Blaze. Cần cho Mắt Ender và pha thuốc.", co("minecraft:blaze_rod", "minecraft:blaze_powder"), 30, [("minecraft:nether_wart", 4)])
nut("ruong_nether", "nether", "Rương Nether", "netherchested:nether_chest", "Gạch Nether ở cạnh, Netherite Scrap ở góc, rương ở giữa. Mọi rương Nether chung một kho.", co("netherchested:nether_chest"), 40, [("minecraft:netherite_scrap", 1)])
nut("netherite", "que_lua", "Netherite", "minecraft:netherite_ingot", "Đào Ancient Debris quanh Y 15 (nổ bằng giường hoặc TNT), 4 mảnh + 4 vàng = 1 thỏi.", co("minecraft:netherite_ingot"), 80, [("minecraft:golden_apple", 3)], "goal")
MAU = "minecraft:netherite_upgrade_smithing_template"
nut("khuon", "netherite", "Nhân bản khuôn rèn", MAU, "Khuôn Netherite lấy ở Bastion. Nhân đôi: 7 kim cương + 1 netherrack + khuôn.", co(MAU), 30, [("minecraft:netherrack", 8)])
ADV = "advancednetherite"
nut("nether_sat", "khuon", "Netherite Sắt", f"{ADV}:netherite_iron_ingot", "1 thỏi Netherite + 4 thỏi sắt, rồi rèn lên đồ Netherite ở bàn rèn (cần khuôn).", co(f"{ADV}:netherite_iron_ingot"), 60, [("minecraft:iron_ingot", 8)])
nut("nether_vang", "nether_sat", "Netherite Vàng", f"{ADV}:netherite_gold_ingot", "1 thỏi Netherite Sắt + 4 vàng.", co(f"{ADV}:netherite_gold_ingot"), 80, [("minecraft:gold_ingot", 8)])
nut("nether_ngoc", "nether_vang", "Netherite Lục Bảo", f"{ADV}:netherite_emerald_ingot", "1 thỏi Netherite Vàng + 4 emerald.", co(f"{ADV}:netherite_emerald_ingot"), 100, [("minecraft:emerald", 8)])
nut("nether_kim", "nether_ngoc", "Netherite Kim Cương", f"{ADV}:netherite_diamond_ingot", "1 thỏi Netherite Lục Bảo + 4 kim cương. Đỉnh của trang bị.", co(f"{ADV}:netherite_diamond_ingot"), 200, [("minecraft:diamond", 4)], "challenge")

# -- Boss gọi bằng Obsidian Khóc (thứ tự dễ tới khó): đọc thẳng từ mod boss
ma_java = (GOC / "mod" / "src" / "dqboss" / "LoaiBoss.java").read_text(encoding="utf-8")
dia = (GOC / "mod" / "src" / "dqboss" / "DiaDiem.java").read_text(encoding="utf-8")
sach_java = (GOC / "mod" / "src" / "dqboss" / "SachBoss.java").read_text(encoding="utf-8")
NOI = dict(re.findall(r'^\t\t([A-Z_]+)\("([^"]+)"', dia, re.M))
TEN_LE = {m: t for m, t in re.findall(r'Map\.entry\(Items\.([A-Z_]+)[^"]*?, "([^"]+)"\)', sach_java)}
CH_BOSS = json.loads((GOC / "cauhinh" / "dq-boss.json").read_text(encoding="utf-8"))["boss"]
QT_BOSS = json.loads((GOC / "cauhinh" / "quantri-boss.json").read_text(encoding="utf-8"))["boss"]
TIM = {b["ma"]: b["mau"] for b in QT_BOSS}
BOSS = []
for khoi in re.split(r"^\tstatic final LoaiBoss [A-Z_]+ = goc\(", ma_java, flags=re.M)[1:]:
    ma, ten_b = re.match(r'"(\w+)", "([^"]+)"', khoi).groups()
    if not CH_BOSS.get(ma, {}).get("bat", True):
        continue
    cam = re.search(r"b\.camTay = Items\.([A-Z_]+)", khoi).group(1)
    le = [(int(n), m) for m, n in re.findall(r"new LeVat\(Items\.([A-Z_]+)[\w.()]*, (\d+)\)", khoi)]
    BOSS.append(dict(ma=ma, ten=ten_b, mau=int(CH_BOSS[ma]["mau"]), noi=NOI[re.search(r"DiaDiem\.Noi\.(\w+)", khoi).group(1)],
                     cam=(cam.lower(), TEN_LE[cam]), le=[(n, m.lower(), TEN_LE[m]) for n, m in le],
                     meo=re.search(r'b\.meo = "((?:[^"\\]|\\.)*)"', khoi).group(1), tim=TIM.get(ma, 0) / 2,
                     than=re.search(r"EntityTypes\.(\w+)", khoi).group(1).lower()))
assert len(BOSS) == 12, len(BOSS)
OBS, QUE_LUA = TEN_LE["CRYING_OBSIDIAN"], TEN_LE["BLAZE_ROD"].replace("Que Quỷ Lửa", "Que quỷ lửa")  # tên kèm tiếng Anh, theo sổ boss

# Boss chia 4 nhóm theo sức, con trong nhóm đứng ngang hàng để không ai tưởng phải đánh lần lượt.
# Nút đầu nhóm tự sáng (tick): chỉ là đề mục, và cha đã xong thì các boss được tính là việc làm được ngay.
NHOM = [("Boss dễ", 3, "wooden_sword", "Ba boss dễ nhất. Đánh con nào trước cũng được. Nên mặc đủ giáp sắt."),
        ("Boss vừa", 2, "stone_sword", "Mạnh hơn nhóm dễ. Đánh con nào trước cũng được. Nên mặc đủ giáp sắt."),
        ("Boss khó", 3, "iron_sword", "Đánh con nào trước cũng được. Nên rủ thêm bạn."),
        ("Boss rất khó", 4, "diamond_sword", "Bốn boss mạnh nhất. Nên mặc giáp kim cương và rủ bạn đi cùng.")]
assert sum(n[1] for n in NHOM) == len(BOSS)
CHA_BOSS = []
for k, (ten_n, so, kiem, mo_ta) in enumerate(NHOM, 1):
    nut(f"nhom_boss_{k}", "root", ten_n, "minecraft:" + kiem, mo_ta, chi("tick"), 0)
    CHA_BOSS += [f"nhom_boss_{k}"] * so
for i, b in enumerate(BOSS):
    ma, ten_b = b["ma"], b["ten"]
    le = ", ".join(f"{n} {t}" for n, _, t in b["le"])
    nut("boss_" + ma, CHA_BOSS[i], ten_b, "minecraft:" + b["cam"][0],
        f"Nơi: {b['noi']}. Đặt {OBS}, cầm {b['cam'][1]}, túi có {le}; ngồi (Shift) và chuột phải 2 lần. +{b['tim']:g} tim lần đầu.",
        [giet("minecraft:" + b["than"], "dqboss." + ma), {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"predicates": {"minecraft:custom_data": '{dq_boss:"%s"}' % ma}}]}}],  # góp công mà không ra đòn cuối: có món huyền thoại cũng tính
        min(100 + i * 25, 400), [("minecraft:golden_apple", 2 + i // 4)], "challenge" if i >= 8 else "goal")

# -- Raid theo chuông (quái raid mang tag "dqraid" do mod raid gắn)
nut("raid_chuan_bi", "root", "Chuẩn bị đón raid", "minecraft:bell", "Ghép một cây nỏ (3 que, 2 tơ, 1 sắt, 1 móc bẫy), có chuông hoặc Totem cũng tính. Thủ sẵn khiên, đồ ăn; chuông sáng thì cả nhóm rung để đánh raid.", co("minecraft:bell", "minecraft:crossbow", "minecraft:totem_of_undying"), 20, [("minecraft:arrow", 64), ("minecraft:cooked_beef", 16)])
RAID = {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": {"type": "minecraft:entity_properties", "entity": "this", "predicate": {"minecraft:entity_tags": {"any_of": ["dqraid"]}}}}}
nut("raid_dau", "raid_chuan_bi", "Lính gác nhà", "minecraft:iron_sword", "Hạ một con quái trong raid. Diệt 80% đợt là qua đợt sau; cứ 3 đợt có 1 boss.", RAID, 150, [("minecraft:golden_apple", 4)], "goal")
nut("totem", "raid_chuan_bi", "Lá bùa hộ mệnh", "minecraft:totem_of_undying", "Totem of Undying rơi từ Evoker (dinh thự rừng, đột kích làng). Cầm tay phụ để thoát chết.", co("minecraft:totem_of_undying"), 50, [("minecraft:golden_apple", 2)])

# -- Nhánh The End và hậu kỳ
nut("mat_ender", "que_lua", "Mắt Ender", "minecraft:ender_eye", "Ngọc Ender + bụi quỷ lửa. Ném lên trời để tìm Stronghold.", co("minecraft:ender_eye"), 40, [("minecraft:ender_pearl", 4)])
nut("the_end", "mat_ender", "Bước vào The End", "minecraft:end_stone", "Lắp 12 mắt vào cổng ở Stronghold rồi nhảy vào. Mang giường hoặc nước và đủ tên.", [chi("changed_dimension", to="minecraft:the_end"), o_dau(dimension="minecraft:the_end"), co("minecraft:end_stone", "minecraft:dragon_breath")], 100, [("minecraft:arrow", 64)], "goal")
nut("rong", "the_end", "Rồng Enderia", "minecraft:dragon_head", "Rồng của True Ending mạnh hơn rồng thường: phá pha lê trước, rủ đủ bạn bè.", [giet("minecraft:ender_dragon"), co("minecraft:dragon_egg", "minecraft:dragon_head")], 400, [("minecraft:diamond", 8)], "challenge")
nut("cuoi_the_gioi", "rong", "Đảo End ngoài", "minecraft:chorus_fruit", "Ném ngọc vào cổng nhỏ sau khi hạ rồng, tìm End City.", [o_dau(structures="minecraft:end_city"), co("minecraft:elytra", "minecraft:shulker_shell")], 60, [("minecraft:ender_pearl", 8)])
nut("elytra", "cuoi_the_gioi", "Đôi cánh", "minecraft:elytra", "Elytra ở tàu cạnh End City. Mặc vào chỗ áo giáp.", co("minecraft:elytra"), 100, [("minecraft:firework_rocket", 32)], "goal")
nut("phao_hoa", "elytra", "Nhiên liệu bay", "minecraft:firework_rocket", "1 giấy + 1 thuốc súng. Đang lượn thì chuột phải để phóng.", co("minecraft:firework_rocket"), 20, [("minecraft:gunpowder", 16)])
nut("hop_shulker", "cuoi_the_gioi", "Hộp Shulker", "minecraft:shulker_box", "2 vỏ Shulker + 1 rương. Rê chuột vào hộp trong túi là thấy đồ bên trong.", co("#minecraft:shulker_boxes"), 60, [("minecraft:chest", 4)])
nut("hoi_sinh_rong", "rong", "Gọi lại Rồng", "minecraft:end_crystal", "Đặt 4 End Crystal quanh cổng bedrock để đấu lại (và lấy thêm Elytra).", co("minecraft:end_crystal"), 50, [("minecraft:experience_bottle", 16)])
nut("wither", "que_lua", "Wither", "minecraft:wither_skeleton_skull", "4 cát linh hồn hình chữ T + 3 đầu lâu Wither. Rơi Sao Nether.", [giet("minecraft:wither"), co("minecraft:nether_star")], 300, [("minecraft:golden_apple", 8)], "challenge")
nut("hau_ky", "wither", "Hầm ngục MCEndgame", "mcendgame:dungeon_device", "Dungeon Device: 4 thỏi Netherite, 4 obsidian, 1 Sao Nether. Cửa vào hầm ngục nhiều cấp.", co("mcendgame:dungeon_device"), 150, [("minecraft:diamond", 6)], "goal")
nut("tuyet_dinh", "hau_ky", "Chúa tể hầm ngục", "mcendgame:crystal_forge", "Hạ boss trong hầm ngục, mang Crystal về ghép Crystal Forge để độ trang bị.", [co("mcendgame:crystal_forge")], 250, [("minecraft:netherite_scrap", 3)], "challenge")

# ---------- Máy farm ----------
# Tên (cũng là tên cột dịch chuyển), biển, cách dùng, công suất đọc từ json của mod dqmay nên sửa máy là trang đổi theo.
# mã máy: (ra món gì, đứng ở đâu, tay cầm gì, bật tắt, một dòng cho sách trong game)
MAY_VIET = {
    "da": ("Đá cuội", "Lối đi ngay trước rương", "Không cần cầm gì", "Gạt cần để chạy, gạt lại để tắt", "Đứng trước rương."),
    "cat": ("Cát, cát đỏ, sỏi (bấm nút ở mỗi dãy để chọn)", "Gần máy, trước rương", "Không cần cầm gì", "Gạt cần ở trụ bên phải, gạt lại để tắt", "Bấm nút đổi loại."),
    "go": ("Gỗ nhiều loại và tre", "Hố đứng trước quầy của loại gỗ muốn chặt",
           "Rìu ở tay chính, mầm cây ở tay phụ (sồi đen, sồi nhạt: để trống tay phụ)", "Gạt cần ở đầu tây lối đi; rời hố là quầy dừng", "Cầm rìu và mầm."),
    "bot-xuong": ("Bột xương", "Bệ kính giữa máy (leo thang phía nam)", "Cầm gì cũng được", "Gạt cần cạnh kho: đèn sáng là chạy", "Đứng bệ kính."),
    "blaze": (f"{QUE_LUA} và kinh nghiệm", "Ô vàng trong phòng, chém vào khe", "Kiếm (có Looting III và Lưỡi Quét thì ra nhiều nhất)",
              "Gạt cần cạnh cửa; nghỉ thì gạt tắt rồi chém nốt", "Cầm kiếm chém."),
    "may-quai": ("Xương, mũi tên, thuốc súng, thịt thối, đá đỏ", "Chỗ trên cao có biển TREO MÁY Ở ĐÂY", "Không cần cầm gì", "Gạt cần cạnh biển, gạt lại để tắt", "Đứng yên ở biển."),
    "slime": ("Cục slime (Slimeball)", "Ô có biển ĐỨNG TREO MÁY; đi xa quá 16 ô là máy nghỉ", "Cầm gì cũng được", "Gạt cần ở đầu bắc lối đi, gạt lại để tắt", "Đứng ô có biển."),
    "ngoc": ("Bí ngô, đổi thành ngọc lục bảo (1 bí đổi 1 ngọc)", "Trước quầy, rương bí ở sau lưng", "Bí ngô, rồi bấm chuột phải vào nông dân",
             "Gạt cần cạnh tường tây, gạt lại để tắt", "Đem bí đổi ngọc."),
    "sach": ("Sách phù phép (mua bằng ngọc lục bảo)", "Sát quầy của thủ thư", "Ngọc lục bảo và 1 cuốn sách thường", "Không cần bật; bấm nút đá cạnh cửa sắt phía tây để vào", ""),
}
# máy xưởng: cùng một cách dùng, chỉ khác món
TU_CHAY = {
    "bo": "Thịt bò, da", "cuu": "Len đủ 16 màu, mỗi màu một rương; thịt cừu", "ca-rot-vang": "Cà rốt vàng, cà rốt", "sat": "Sắt thỏi, hoa anh túc", "ender": "Ngọc Ender",
    "phu-thuy": "Đá đỏ, bụi phát sáng, thuốc súng, đường, lọ thuỷ tinh, que gỗ, mắt nhện", "canh-bien": "Mảnh và tinh thể lăng trụ, cá",
    "vuon": "Mía, lúa mì, khoai tây, bướu Nether, dưa hấu, xương rồng",
}
MAY_VIET |= {m: (mon, "Không cần đứng chờ: còn người chơi trong server là máy chạy", "Không cần cầm gì", "Gạt cần cạnh cửa, gạt lại để tắt", "") for m, mon in TU_CHAY.items()}
MAY = {f.stem: json.loads(f.read_text(encoding="utf-8")) for f in (GOC / "mod" / "res" / "data" / "dqmay" / "may").glob("*.json")}
assert set(MAY) == set(MAY_VIET), f"máy lệch: {sorted(set(MAY) ^ set(MAY_VIET))}"
TEN_MAY = {m: MAY[m]["tenHien"] for m in MAY_VIET}


def gon(s):
    """Bỏ phần đo đạc và phần dành cho người dựng máy, giữ câu người chơi cần. Ngoặc có "ước tính" thì giữ: bỏ đi số thành chắc chắn."""
    s = re.sub(r"\s*\((?![^()]*ước tính)[^()]*(?:đo |theo công thức|do nạp|tick)[^()]*\)", "", s).replace("file ", "máy ")
    return " ".join(c for c in re.split(r"(?<=\.)\s+", s) if not re.search(r"Chép đè|server|/place|[Dd]án ", c)).strip()


# Số của mấy máy này chỉ đúng kèm điều kiện đo, nên viết lại câu và giữ điều kiện. Số vẫn đọc từ json.
CONG_SUAT = {
    "bot-xuong": (r"khoảng (\d+) giờ, ước tính.*?rương và thùng nhận khoảng ([\d.]+)/giờ",
                  "Lúc đầu khoảng {1} bột xương vào rương; sau chừng {0} giờ chạy (ước tính) thì nhiều hơn"),
    "blaze": (r"khoảng ([\d.\-]+) que quỷ lửa/giờ.*?khoảng (\d+) cấp XP",
              "Khoảng {0} " + QUE_LUA.lower().replace("(blaze rod)", "(Blaze Rod)") + " nếu chém liên tục bằng kiếm Looting III và Lưỡi Quét (đo bằng người chơi giả); "
              "người thật chém thưa hơn thì ít hơn. Khoảng {1} cấp XP trong giờ đầu"),
    "may-quai": (r"đặt thấp[^:]*: ([\d.\-]+) món/giờ", "Khoảng {0} món, khi có một người đứng yên ở chỗ treo máy"),
    "slime": (r"ban ngày ([\d.]+).*?ban đêm ([\d.]+)", "Khoảng {0} tới {1} cục slime, một người đứng ở ô treo máy"),
    "ngoc": (r"khoảng ([\d.]+) bí", "Khoảng {0} bí, tự đem đổi được {0} ngọc"),
}


def cong_suat(ma):
    s = MAY[ma].get("nangSuat", "")
    if ma == "sach":
        return "Mua bao nhiêu cũng được, giá không đổi"
    if ma in CONG_SUAT:
        m = re.search(CONG_SUAT[ma][0], s)
        assert m, f"json máy {ma} đổi câu công suất, sửa lại CONG_SUAT"
        return CONG_SUAT[ma][1].format(*m.groups())
    if ma in TU_CHAY:  # cột này đã ghi "Mỗi giờ"
        s = re.sub(r"^mỗi giờ | mỗi giờ", "", s)
    s = gon(s)
    return s[:1].upper() + s[1:]


def buoc(ma):
    return [g for b in re.split(r"(?:^|\s)\d\) ", MAY[ma].get("cachDung", "")) if (g := gon(b))]


# Nhà sách: giá và danh sách đọc thẳng từ script dựng máy, không chép tay
sys.path.insert(0, str(GOC / "tools" / "litematic"))
import may_sach

GIA_MENDING = may_sach.MENDING[0][3]
DOI = " hoặc ".join(f"{n} {ten(x)}" for (x, n), _ in may_sach.DOI_NGOC).replace("Giấy", "giấy").replace("Sách", "sách")

CHET = "Chết không mất đồ. Bấm G rồi Quay lại để về chỗ vừa chết, trong 15 phút."
# cột dịch chuyển gần căn cứ nhất. Toạ độ chỉ ghi trong sách: trang web ai cũng mở được, không để lộ căn cứ (thu.py kiểm)
COT_GAN = ("cột tên Home gần Bảng Dự Án", "chuột phải vào cột là thấy tên các máy")


# ---------- Lì Đòn: số đọc từ cấu hình boss và raid ----------
CH_RAID = json.loads((GOC / "cauhinh" / "dq-raid.json").read_text(encoding="utf-8"))
LI_DON = json.loads((GOC / "cauhinh" / "dq-boss.json").read_text(encoding="utf-8"))["liDon"]
assert all(LI_DON[k] == CH_RAID["liDon"][k] for k in LI_DON if k != "_"), "liDon của boss và raid lệch nhau, sửa lại câu chữ"
NHE_MOT_MINH = round((1 - LI_DON["motMinh"]) * 100)
WARDEN_NGUOI, WARDEN_CON = CH_RAID["wardenTuNguoi"], CH_RAID["tranLoai"]["minecraft:warden"]
CK_GOC, CK_THEM, CK_TRAN = CH_RAID["chuKyNgay"], CH_RAID["chuKyThemNgay"], CH_RAID["chuKyTranNgay"]


# ---------- Cẩm nang (written_book) ----------
def t(s, **kieu):
    return {"text": s, **kieu}


def nhay(nhan, trang):
    return t(nhan + "\n", color="dark_blue", click_event={"action": "change_page", "page": trang}, hover_event={"action": "show_text", "value": "Sang trang " + str(trang)})


def mo_web(nhan, duoi=""):
    return t(nhan, color="blue", underlined=True, click_event={"action": "open_url", "url": LINK + duoi}, hover_event={"action": "show_text", "value": LINK})


CHU_DE = [
    ("Bắt đầu", "Gỗ, bàn, cuốc đá, giường. Bấm L làm theo cây \"Hành trình DQ\".\n" + CHET),
    ("Ăn uống", "Dao + thớt + nồi (nồi đặt trên lửa). Món Farmer's Delight no lâu, có hiệu ứng."),
    ("Waystone, balo", "Warp Stone + gạch đá = cột dịch chuyển, cả nhóm dùng chung. Balo: da, tơ, rương; bấm B để mở."),
    ("Kho đồ", "Inventory Connector áp dãy rương, thêm Storage Terminal: tìm mọi món một chỗ."),
    ("Vũ khí, giáp", "Katana, thương, lưỡi hái... Giáp Knight/Viking nâng từ giáp sắt. Rune Stone thêm dòng chỉ số."),
    ("Quặng mới", "Bronze, Silver, Steel nung ra thỏi. Đá quý ở sâu. Thiên thạch rơi ban đêm có Moonstone."),
    ("Phù phép mới", "30 phép. Bậc 1: bàn phù phép, thủ thư bậc 5. Bậc 2, 3: rương hiếm, boss."),
    ("Boss", f"12 boss gọi bằng {OBS}, xem Sổ Tay Săn Boss. Hạ lần đầu được thêm tim vĩnh viễn."),
    ("Quái mạnh yếu", "Quái có hạng: yếu, thường, khoẻ, tinh nhuệ, hung thần. Càng mạnh càng nhiều XP và đồ."),
    ("Độ khó", "Mỗi người một bậc, theo số ngày game bạn có mặt: 4-6 ngày lên một bậc, không quá bậc thế giới."),
    ("Raid", f"Chuông ở căn cứ sáng lại sau {CK_GOC} ngày; mỗi raid đã đánh thì lâu thêm {CK_THEM} ngày, tối đa {CK_TRAN}. Raid không tự tới: ai rung chuông thì mới đánh. Diệt 80% đợt là qua."),
    ("Raid (tiếp)", "Rung xong 2 phút quái tới. Trụ 20 phút là thắng. Cứ 3 đợt có 1 boss, không hạ kịp thì chỉ mất quà boss."),
    ("Nether, End", "Netherite nâng tiếp: sắt, vàng, lục bảo, kim cương. End: rồng Enderia rồi lấy Elytra."),
    ("Phím tắt", "G: giờ làm gì?\nL: hành trình\nJ: bản đồ, B: balo\nR / U: công thức\nK: tắt shader\nY: bảng đũa xây\n; ' : chiêu cưỡi rồng\nChuột giữa: xếp túi\nAlt+chuột phải: xoa thú"),
    ("Dịch chuyển", "/tp <tên bạn>: tới chỗ bạn.\n/nha: về nhà, đứng yên 3 giây.\n/skin <tên>: đổi ngoại hình.\nBấm G, Quay lại: về chỗ cũ trong 15 phút."),
    ("Gục, cứu bạn", "Hết máu là gục, 60 giây sau mới chết hẳn. Tới sát, nhìn vào bạn đang gục, giữ chuột phải 2 giây là đỡ dậy. Chơi một mình hoặc rơi dung nham thì chết luôn."),
    ("Máy ảnh", "Ngồi + chuột phải để lắp phim. Chuột phải: ngắm, bấm lần nữa: chụp. Phim đen trắng rửa bằng 1 chai nước, in ở Lightroom (cắm đuốc trên nóc), cần giấy và thuốc nhuộm đen."),
    # ---- mới ở bản 1.0.0 ----
    ("Bảng Dự Án", "Ở căn cứ. Góp đá, gỗ, cát, kính, khối slime, ngọc, xương vào thùng, không lấy lại được. Đầy 3 thanh là có thưởng."),
    ("Quà boss", "Quà đủ mỗi boss 10 ngày game một lần: chọn 1 trong 3 sách. Có bạn hạ lần đầu thì cả đội được quà đủ."),
    ("Giáp", "Giáp mới chế có 1 dòng tốt. Đổi miễn phí 1 lần: G, Của tôi. Sách Đổi Mệnh ở đe cho chọn lại."),
    ("Máy farm", f"Gần nhất: {COT_GAN[0]}; {COT_GAN[1]}."),
    *(("Máy farm (tiếp)", dau + "\n".join(f"• {TEN_MAY[m].removeprefix('Máy ').capitalize()}: {MAY_VIET[m][4]}" for m in ds)) for dau, ds in (
        ("Tới bằng cột cùng tên. Gạt cần để chạy.\n\n", ("da", "cat", "go", "bot-xuong")),
        ("", ("blaze", "may-quai", "slime", "ngoc")))),
    ("Máy farm (tiếp)", "Gạt cần rồi đi đâu cũng được, đồ tự vào rương có tên:\n" + "\n".join(f"• {TEN_MAY[m].removeprefix('Máy ').capitalize()}" for m in TU_CHAY)),
    ("Nhà sách", f"Cột {TEN_MAY['sach']}. {DOI} đổi 1 ngọc. Đứng sát quầy, cầm ngọc và 1 sách. Tu sửa (Mending): {GIA_MENDING} ngọc. Phép boss không bán."),
    ("Thang, nội thất", "Thang máy: 8 len quanh Ngọc Ender. Nhảy để lên, Shift để xuống. Bàn mộc: rìu, kéo, 4 ván."),
    ("Bản đồ, giờ", "Bản đồ web hiện vùng đã khám phá (bấm dưới). Vắng người hoặc cả nhóm treo máy ban ngày thì trời đứng yên."),
    ("Xem công thức", "Mở túi (E), gõ tên món vào ô góc dưới bên phải.\nChuột trái: cách làm.\nChuột phải: món đó dùng làm gì."),
    ("Công thức (tiếp)", "Đồ bàn rèn: công thức thật ở TRANG CUỐI (bấm mũi tên phải).\nTừ bản 1.4, rê chuột vào món là thấy 3 thứ cần đặt, trái sang phải."),
    ("Nâng Netherite", "Bàn rèn: Mẫu nâng cấp Netherite + đồ bậc trước + phôi bậc mới.\nKim cương > Netherite > Sắt > Vàng > Ngọc Lục Bảo > Kim Cương."),
    ("Netherite (tiếp)", "Phôi mới = phôi bậc trước + 4 sắt, vàng, ngọc lục bảo hoặc kim cương.\nPhôi Netherit Kim Cương KHÔNG gắn thẳng lên giáp kim cương: phải đi đủ từng bậc."),
    ("Thanh máu", "Quá 10 tim thì các tim chồng thành một hàng. Số nhỏ bên trái (3x) là số lớp tim, mỗi lớp một màu.\nGiáp, đói, hấp thụ cũng vậy."),
    ("Tự xây máy farm", "Bấm Insert, thẻ Local, bấm bản vẽ tên \"TD-\", bấm Load.\nBóng xanh là khối còn thiếu. Không thấy: thẻ Loaded, bấm con mắt."),
    ("Bản vẽ (tiếp)", "Position: dời.\nRotation: xoay.\nMaterials: vật liệu cần.\nMáy chung đã dựng sẵn, tới bằng cột. Bản vẽ để xây thêm máy riêng."),
    ("Khó quá thì sao?", f"Chết từ lần {LI_DON['tuLanChet']} trong một trận: quái trận đó đánh bạn nhẹ dần, tối đa {LI_DON['tranPhanTram']}%.\nĐánh một mình: nhẹ {NHE_MOT_MINH}%."),
    ("Khó quá (tiếp)", f"Hồi sinh quay lại sân: {LI_DON['cheHoiSinhGiay']} giây quái không đụng, đánh trúng nó là hết.\nWarden: raid đủ {WARDEN_NGUOI} người, {WARDEN_CON} con.\nRủ bạn: G, nút Rủ."),
    ("Cường Hoá", "Đặt Sách Cường Hoá ở đe cùng giáp có dòng hoặc vũ khí. Tối đa +10: cấp 1-5 tốn 1-5 cuốn, cấp 6-10 tốn 5 cuốn mỗi cấp.\nBoss cho 3 cuốn (4 boss cuối: 6), thắng raid cho thêm."),
    ("Đá rune", "Boss và raid thưởng Đá Gia Cố, Tôi Luyện; boss cuối và raid từ đợt 10 có Đá Thăng Hoa. Ghép 1 đá + 1 món ở bàn chế tạo.\nCẩn thận: Đá Tái Rèn xoá cả phù phép của món."),
    ("Đào mạch", "Shift + cúp: đào cả mạch quặng (tối đa 64). Đồ và kinh nghiệm gom về khối đầu. Khối đầu sát dung nham thì đừng: đồ sẽ cháy.\nCúi + rìu: chặt cả cây."),
]
# một trang sách hiện được 14 dòng nên mục lục chia 2 trang; trang nối không lên mục lục
MUC = [(i, tieu) for i, (tieu, _) in enumerate(CHU_DE) if not tieu.endswith("(tiếp)")]
TRANG_MUC = [MUC[k:k + 13] for k in range(0, len(MUC), 13)]
TRANG_SACH = [["", t(("MỤC LỤC (tiếp)" if k else "CẨM NANG DQ") + "\n", bold=True, color="dark_red"), *(nhay(tieu, i + len(TRANG_MUC) + 1) for i, tieu in muc)]
              for k, muc in enumerate(TRANG_MUC)]
for i, (tieu, chu) in enumerate(CHU_DE):
    duoi = [t("\n\n"), nhay("« Mục lục", 1)]
    if tieu in ("Bắt đầu", "Phù phép mới", "Boss", "Dịch chuyển"):
        duoi = [t("\n\n"), mo_web("Mở trang hướng dẫn"), t("\n"), nhay("« Mục lục", 1)]
    if tieu == "Bản đồ, giờ":
        ban_do = t("Mở bản đồ web", color="blue", underlined=True, click_event={"action": "open_url", "url": "https://pack.example.com/map"})
        duoi = [t("\n\n"), ban_do, t("\n"), nhay("« Mục lục", 1)]
    TRANG_SACH.append(["", t(tieu + "\n\n", bold=True, color="dark_red"), t(chu), *duoi])

QUYEN = {
    "minecraft:written_book_content": {"title": "Cẩm nang DQ", "author": "Máy chủ DQ", "pages": TRANG_SACH, "resolved": True},
    "minecraft:custom_data": {"dq_cam_nang": True},
}
SACH_BOSS = {
    "minecraft:custom_data": {"dq_sach": "boss"},
    "minecraft:item_name": {"text": "Sổ Tay Săn Boss", "color": "gold"},
    "minecraft:lore": [{"text": "Chuột phải để mở", "color": "gray", "italic": False}],
    "minecraft:enchantment_glint_override": True,
}


# ---------- Ghi datapack ----------
def ghi(duong, noi_dung):
    f = GOI / duong
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(noi_dung, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")


# Mọi món của mod nêu trong tiêu chí, biểu tượng, quà phải có thật: thiếu một cái là server không nạp được datapack
NEU = set(re.findall(r'"((?!minecraft:|dqhd:|#)[a-z0-9_-]+:[a-z0-9_./-]+)"', json.dumps([[n[3], [c.get("conditions", {}).get("items") for c in n[5]], [q[0] for q in n[7]]] for n in NUT])))
assert not NEU - MON_MOD, f"món không tồn tại: {sorted(NEU - MON_MOD)}"
shutil.rmtree(GOI, ignore_errors=True)
ghi("pack.mcmeta", {"pack": {"description": "Huong dan choi DQ (sinh boi cai-dat/tao_huong_dan.py)", "min_format": [129, 0], "max_format": [129, 0]}})
MA = {n[0] for n in NUT}
assert len(MA) == len(NUT), "trùng mã nút"
for ma, cha_, tieu_de, icon, mo_ta, tieu_chi, xp, qua, khung in NUT:
    hien = {"icon": {"id": icon}, "title": tieu_de, "description": mo_ta, "announce_to_chat": False, "frame": khung}
    adv = {"display": hien, "criteria": {f"c{i}": c for i, c in enumerate(tieu_chi)}, "requirements": [[f"c{i}" for i in range(len(tieu_chi))]]}
    if cha_:
        assert cha_ in MA, cha_
        adv["parent"] = "dqhd:" + cha_
    else:
        hien.update(background="minecraft:gui/advancements/backgrounds/adventure", show_toast=False)
    if ma.startswith("nhom_"):
        hien["show_toast"] = False  # người chơi cũ vào lại không bị bốn thông báo đề mục
    thuong = {"experience": xp} if xp else {}
    if qua:
        ghi(f"data/dqhd/loot_table/thuong/{ma}.json", {"type": "minecraft:advancement_reward", "pools": [
            {"rolls": 1, "entries": [{"type": "minecraft:item", "name": m, "modifier": [{"type": "minecraft:set_count", "count": n}]}]} for m, n in qua]})
        thuong["loot"] = [f"dqhd:thuong/{ma}"]
    if ma == "root":  # quà lần đầu vào: quyển cẩm nang (túi đầy thì rơi dưới chân)
        ghi("data/dqhd/loot_table/thuong/root.json", {"type": "minecraft:advancement_reward", "pools": [
            {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:written_book", "modifier": [{"type": "minecraft:set_components", "components": QUYEN}]}]}]})
        thuong = {"loot": ["dqhd:thuong/root"], "recipes": ["dqhd:cam_nang", "dqhd:sach_boss"]}
    if thuong:
        adv["rewards"] = thuong
    ghi(f"data/dqhd/advancement/{ma}.json", adv)

ghi("data/dqhd/recipe/cam_nang.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ["minecraft:book", "minecraft:wheat_seeds"],
                                       "result": {"id": "minecraft:written_book", "components": QUYEN}})
ghi("data/dqhd/recipe/sach_boss.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ["minecraft:book", "minecraft:rotten_flesh"],
                                        "result": {"id": "minecraft:book", "components": SACH_BOSS}})

# ---------- Trang web ----------
e = html.escape


def cong_thuc(ma, ghi_chu="", ten_ra=None):
    r = CT[ma]
    ra = r["result"]
    ra = ra if isinstance(ra, dict) else {"id": ra}
    ten_ra = ten_ra or ten(ra["id"])
    so = ra.get("count", 1)
    loai = r["type"].split(":")[1]
    if "pattern" in r:
        hang = [h.ljust(3) for h in r["pattern"]] + ["   "] * (3 - len(r["pattern"]))
        o = "".join(f'<i>{e(ten(r["key"][c])) if c != " " else ""}</i>' for h in hang for c in h)
        nl = [ten(r["key"][c]) for h in hang for c in h if c != " "]
        than = f'<div class="luoi" role="img" aria-label="Lưới chế tạo {e(ten_ra)}: {e(", ".join(f"{nl.count(k)} {k}" for k in dict.fromkeys(nl)))}">{o}</div>'
    elif "smithing" in loai:
        than = f'<p>Bàn rèn: {e(ten(r["template"]))} + {e(ten(r["base"]))} + {e(ten(r["addition"]))}</p>'
    else:
        dem = {}
        for x in r["ingredients"]:
            dem[ten(x)] = dem.get(ten(x), 0) + 1
        noi = "Nồi hầm" if loai == "cooking" else "Xếp tự do"
        than = f'<p>{noi}: {e(", ".join(f"{n} {k}" for k, n in dem.items()))}</p>'
    return f'<div class="ct muc"><h4>{e(ten_ra)}{f" x{so}" if so > 1 else ""}</h4>{than}{f"<small>{e(ghi_chu)}</small>" if ghi_chu else ""}</div>'


CT["dqhd:cam_nang"] = {"type": "minecraft:crafting_shapeless", "ingredients": ["minecraft:book", "minecraft:wheat_seeds"], "result": "minecraft:written_book"}
CT["dqhd:sach_boss"] = {"type": "minecraft:crafting_shapeless", "ingredients": ["minecraft:book", "minecraft:rotten_flesh"], "result": "minecraft:book"}
W, F, TB, TS = "waystones:", "farmersdelight:", "travelersbackpack:", "toms_storage:"
BANG = [
    ("Sách của máy chủ", [cong_thuc("dqhd:cam_nang", "Lỡ mất thì ghép lại", "Cẩm nang DQ"), cong_thuc("dqhd:sach_boss", "Chuột phải để mở", "Sổ Tay Săn Boss")]),
    ("Đi lại", [cong_thuc(W + "warp_stone"), cong_thuc(W + "andesite_waystone", "Đổi loại đá để đổi kiểu dáng"), cong_thuc(W + "warp_scroll"), cong_thuc("hangglider:glider_wing"), cong_thuc("hangglider:glider_framework"), cong_thuc("hangglider:hang_glider", "Lượn từ chỗ cao")]),
    ("Bếp", [cong_thuc(F + "iron_knife"), cong_thuc(F + "cutting_board"), cong_thuc(F + "cooking_pot"), cong_thuc(F + "stove"), cong_thuc(F + "cooking/beef_stew"), cong_thuc(F + "hamburger")]),
    ("Balo và kho", [cong_thuc(TB + "standard_no_tanks_sleeping_bag", "Bản đơn giản nhất"), cong_thuc(TB + "blank_upgrade"), cong_thuc(TB + "iron_tier_upgrade"), cong_thuc(TS + "inventory_connector"), cong_thuc(TS + "storage_terminal"), cong_thuc(TS + "inventory_cable"), cong_thuc("netherchested:nether_chest")]),
    ("Máy ảnh và trang trí", [cong_thuc("exposure:camera"), cong_thuc("exposure:black_and_white_film", "Rửa bằng 1 chai nước"), cong_thuc("exposure:color_film", "Rửa bằng 3 chai Awkward, Thick, Mundane"), cong_thuc("exposure:lightroom", "In ảnh"), cong_thuc("exposure:photograph_frame"), cong_thuc("exposure:album"),
        cong_thuc("strawstatues:straw_statue"), cong_thuc("beautify:oak_blinds", "Gỗ nào cũng được"), cong_thuc("beautify:rope"), cong_thuc("beautify:hanging_pot"), cong_thuc("beautify:lamp_jar")]),
    ("Trang bị", [cong_thuc("knightarmorweapons:knight_chestplate"), cong_thuc("weaponsexpanded:iron_katana"), cong_thuc("runeforged:infusion_gem"), cong_thuc("runeforged:edict_stone"), cong_thuc("new_ores_26_3_neo:ring_recipe"), cong_thuc("relics_artifacts:magnet_core_r", "Hút đồ xung quanh"), cong_thuc("nycto:wooden_stake")]),
    ("Hậu kỳ", [cong_thuc("new_ores_26_3_neo:star_signal_recipe"), cong_thuc("minecraft:netherite_upgrade_smithing_template"), cong_thuc("advancednetherite:netherite_iron_ingot"), cong_thuc("mcendgame:dungeon_device"), cong_thuc("mcendgame:crystal_forge")]),
]

lang = json.loads((GOC / "them-client" / "lang-phuphep" / "vi_vn.json").read_text(encoding="utf-8"))
PP = GOC / "datapacks" / "phuphep" / "data" / "dq"
BAC = {m.split(":")[1]: b for b in (1, 2, 3) for m in json.loads((PP / "tags" / "enchantment" / f"bac{b}.json").read_text(encoding="utf-8"))["values"]}
CHO_DO = {"crossbow": "Nỏ", "foot_armor": "Ủng", "canh": "Cánh / áo", "fishing": "Cần câu", "cung_no": "Cung, nỏ", "axes": "Rìu", "kiem": "Kiếm", "trident": "Đinh ba", "sharp_weapon": "Kiếm, rìu",
          "chest_armor": "Áo giáp", "lunge": "Thương", "head_armor": "Mũ", "weapon": "Vũ khí", "bow": "Cung", "mining_loot": "Đồ đào", "leg_armor": "Quần", "mace": "Chuỳ", "pickaxes": "Cuốc"}
PHEP = []
for f in sorted((PP / "enchantment").glob("*.json"), key=lambda f: (BAC[f.stem], f.stem)):
    d = json.loads(f.read_text(encoding="utf-8"))
    PHEP.append((BAC[f.stem], lang[f"enchantment.dq.{f.stem}"], d["max_level"], CHO_DO[d["supported_items"].split("/")[-1].split(":")[-1]], lang[f"enchantment.dq.{f.stem}.desc"]))
assert len(PHEP) == 30, len(PHEP)


def bang(dau, hang):
    return '<div class="cuon"><table><thead><tr>' + "".join(f"<th>{e(x)}</th>" for x in dau) + "</tr></thead><tbody>" + "".join(
        '<tr class="muc">' + "".join(f'<td data-ten="{e(d)}">{e(str(x))}</td>' for d, x in zip(dau, h)) + "</tr>" for h in hang) + "</tbody></table></div>"


def ds(*muc):
    return "<ul>" + "".join(f'<li class="muc">{x}</li>' for x in muc) + "</ul>"


khac = [b for b in QT_BOSS if not b.get("the", "") or not str(b.get("the")).startswith("dqboss.")]
cha_nut = {}
for n in NUT[1:]:
    goc = n[0]
    while next(x for x in NUT if x[0] == goc)[1] != "root":
        goc = next(x for x in NUT if x[0] == goc)[1]
    if not n[0].startswith("nhom_"):  # đề mục đã có ở tên nhánh
        cha_nut.setdefault(goc, []).append(n)
TEN_NHANH = {"go": "Sinh tồn", "giuong": "Bếp", "da_dich_chuyen": "Dịch chuyển", "balo": "Balo và kho", "vu_khi": "Vũ khí, giáp, phép", "dong_thau": "Khai khoáng", "kham_pha": "Khám phá",
             "nether": "Nether và The End", "raid_chuan_bi": "Raid",
             **{f"nhom_boss_{k}": n[0] for k, n in enumerate(NHOM, 1)}}
lo_trinh = "".join(f'<details class="nhom"><summary>{e(TEN_NHANH.get(g, n[0][2]))} ({len(n)} bước)</summary><ol>' +
                   "".join(f'<li class="muc"><b>{e(x[2])}</b>: {e(x[4])}</li>' for x in n) + "</ol></details>" for g, n in cha_nut.items())

def the_may(ma):
    _, dung, cam, bat, _ = MAY_VIET[ma]
    hang = (("Ra món", MAY_VIET[ma][0]), ("Mỗi giờ", cong_suat(ma)), ("Đứng ở đâu", dung), ("Tay cầm", cam), ("Bật, tắt", bat),
            ("Tới bằng cột", TEN_MAY[ma]))
    return (f'<div class="may muc"><h3>{e(TEN_MAY[ma])}</h3><dl>' + "".join(f"<dt>{k}</dt><dd>{e(v)}</dd>" for k, v in hang) + "</dl>" +
            f'<p class="nho">Biển ở máy ghi: {e(" · ".join(MAY[ma].get("bien", [])))}</p>' +
            "<details><summary>Cách dùng từng bước</summary><ol>" + "".join(f"<li>{e(b)}</li>" for b in buoc(ma)) + "</ol></details></div>")


def nha_sach():
    ban = may_sach.danh_sach()
    nhom = "".join(f'<details class="nhom"><summary>{e(t_.capitalize())} ({len(ds_)} cuốn)</summary><ul class="gia">' +
                   "".join(f'<li class="muc">{e(n)} {may_sach.LA_MA[c]}: <b>{g}</b> ngọc</li>' for _, c, n, g in ds_) + "</ul></details>"
                   for _, t_, _, ds_ in may_sach.NHOM_BAC + may_sach.NHOM_NAM)
    return (ds(f"Tới bằng cột <b>{e(TEN_MAY['sach'])}</b>. Có {len(ban)} loại sách, đều ở cấp cao nhất, mua bao nhiêu cũng được.",
               f"Chưa có ngọc: ở quầy đổi ngọc, {e(DOI)} đổi 1 ngọc lục bảo.",
               f"<b>Tu sửa (Mending)</b>: {GIA_MENDING} ngọc và 1 sách thường, ở quầy đầu bên phải.",
               "Mua: đứng sát quầy, cầm ngọc và sách thường, bấm chuột phải vào thủ thư. Biển trên quầy ghi tên, cấp, giá.") +
            "<h3>Phép boss, nhà sách không bán</h3>" + ds(*(f"<b>{e(t_)}</b>: {e(', '.join(x))}." for t_, x in may_sach.CHUA_BAN)) +
            "<h3>Bảng giá (mỗi cuốn thêm 1 sách thường)</h3>" + nhom)


# tệp bản vẽ: (nơi xây, thứ không tự kiếm được trong sinh tồn). Rút từ mod/res/data/dqmay/may/*.json và nội dung bản vẽ
BAN_VE = {
    "TD-May-da-cuoi": ("Overworld, góc nhỏ nhất trùng góc chunk, cách nhà ít nhất 32 ô (có TNT).", ""),
    "TD-May-cat": ("Mặt trước quay về nam (xoay được, không lật gương); cần datapack mayfarm và khối lệnh đang bật.", "khối lệnh"),
    "TD-May-go": ("Overworld, ngoài trời, ngay trên mặt đất; không đặt ván, cửa sát cây.", "phần đổi gỗ: 2 thợ đổi gỗ"),
    "TD-May-bot-xuong": ("Overworld, quần xã nào cũng được, trên đất bằng.", ""),
    "TD-May-quy-lua": ("Overworld (Nether không dùng được), tránh sông, biển.", "3 lồng sinh quái"),
    "TD-May-quai": ("Giữa đại dương sâu, không có đất liền trong 128 khối, góc máy ở y=63.", ""),
    "TD-May-slime": ("Overworld, đúng 2 slime chunk liền nhau bắc nam, đất khô cao 63-90, góc máy ở y=-33.", "20 Người sắt đứng yên trên không"),
    "TD-May-ngoc-luc-bao": ("Overworld, mặt đất phẳng, quần xã nào cũng được.", "2 nông dân mua bí giá riêng"),
    "TD-Nha-sach-phu-phep": ("Overworld, cửa quay về tây, góc máy thấp hơn mặt đất 1 khối.", "49 thủ thư bán sẵn sách"),
    "TD-May-XP-piglin-Nether": ("Nether: trên nóc, biome Nether Wastes. Đứng ở độ cao y=231 mới ra đủ.", ""),
}
TEP_VE = {f.stem: f for f in (GOC / "them-client" / "schematics").glob("*.litematic")}
assert set(TEP_VE) == set(BAN_VE), f"bản vẽ lệch: {sorted(set(TEP_VE) ^ set(BAN_VE))}"
from build import doc_nbt  # noqa: E402  (tools/litematic đã có trong sys.path)


def muc_ban_ve(ma):
    noi, thieu = BAN_VE[ma]
    co_ = doc_nbt(TEP_VE[ma])["Metadata"]["EnclosingSize"]
    them = f" Không tự xây đủ được ({e(thieu)}): cần quản trị dựng (trang quản trị, thẻ Máy farm) hoặc tự kiếm phần đó." if thieu else ""
    return f'<a href="/schematics/{ma}.litematic" download>{ma}.litematic</a> ({"×".join(str(int(co_[k])) for k in "xyz")}): {e(noi)}{them}'


PHOI = (("Netherite", "Kim cương", "Phôi Netherite", "4 Netherite Scrap + 4 vàng"),
        ("Netherit Sắt", "Netherite", "Phôi Netherit Sắt", "Phôi Netherite + 4 thỏi sắt"),
        ("Netherit Vàng", "Netherit Sắt", "Phôi Netherit Vàng", "Phôi Netherit Sắt + 4 thỏi vàng"),
        ("Netherit Ngọc Lục Bảo", "Netherit Vàng", "Phôi Netherit Ngọc Lục Bảo", "Phôi Netherit Vàng + 4 ngọc lục bảo"),
        ("Netherit Kim Cương", "Netherit Ngọc Lục Bảo", "Phôi Netherit Kim Cương", "Phôi Netherit Ngọc Lục Bảo + 4 kim cương"))

PHAN_MOI = [
    ("xem-cong-thuc", "Xem công thức một món", ds(
        "Mở túi đồ (<b>E</b>), gõ tên món vào ô tìm ở góc dưới bên phải.",
        "Bấm <b>chuột trái</b> vào món: xem cách làm. <b>Chuột phải</b>: xem món đó dùng làm gì.",
        "Món làm ở bàn rèn: các công thức gắn hoa văn xếp trước, công thức thật ở <b>trang cuối</b> (bấm mũi tên phải).",
        "Từ bản 1.4, rê chuột vào món đó là thấy dòng \"Làm ở bàn rèn\": ba thứ cần đặt, theo thứ tự trái sang phải.")),
    ("netherite", "Nâng đồ Netherite thêm 4 bậc", ds(
        "Mỗi lần nâng ở <b>bàn rèn</b>: Mẫu nâng cấp Netherite + món đồ bậc trước + một phôi của bậc mới.",
        "Thứ tự: Kim cương, Netherite, Netherit Sắt, Netherit Vàng, Netherit Ngọc Lục Bảo, Netherit Kim Cương.",
        "Phôi ghép ở bàn chế tạo, không cần xếp hình.",
        "Dùng cho cả giáp lẫn kiếm, cuốc, rìu, xẻng, cuốc đất, giáo.",
        "<b>Phôi Netherit Kim Cương KHÔNG gắn thẳng lên giáp kim cương: phải đi đủ từng bậc.</b>") +
        bang(("Bậc mới", "Rèn từ đồ", "Phôi cần", "Ghép phôi"), PHOI)),
    ("thanh-mau", "Thanh máu khi có nhiều tim", ds(
        "Hạ boss lần đầu được thêm tim vĩnh viễn.",
        "Quá 10 tim thì các tim chồng thành một hàng.",
        "Con số nhỏ bên trái (ví dụ <b>3x</b>) là số lớp tim đang có, mỗi lớp một màu.",
        "Giáp, đói, hấp thụ cũng gộp kiểu đó.")),
    ("ban-ve", "Tự xây máy farm theo bản vẽ", ds(
        "Bấm <b>Insert</b>, thẻ <b>Local</b>, bấm một bản vẽ tên bắt đầu bằng \"TD-\", rồi <b>Load</b>. BuildPrint có sẵn trong gói từ bản 1.4.",
        "Bóng mờ màu xanh hiện ngay chỗ bạn đứng là khối còn thiếu. Đặt đúng khối vào thì bóng mất.",
        "Trong bảng đó: <b>Position</b> để dời, <b>Rotation</b> để xoay, <b>Materials</b> xem cần bao nhiêu vật liệu.",
        "Không thấy bóng: Insert, thẻ <b>Loaded</b>, bấm hình con mắt cạnh tên bản vẽ.",
        "Máy dùng chung đã dựng sẵn, tới bằng cột dịch chuyển. Bản vẽ là để ai thích thì tự xây thêm máy riêng.") +
        f"<h3>{len(BAN_VE)} bản vẽ (rộng × cao × dài)</h3>" +
        '<p class="muc">Cài tay thì tải tệp rồi chép vào thư mục <code>schematics</code> trong thư mục game.</p>' +
        ds(*map(muc_ban_ve, BAN_VE))),
    ("dan-lon", "Dán công trình lớn sao cho khỏi văng", ds(
        "Nút <b>Paste</b> của BuildPrint chỉ dùng được ở chế độ sáng tạo và người có quyền quản trị. Nó đặt cả công trình bằng hàng loạt lệnh <code>/fill</code>.",
        "Công trình lớn thì dán <b>từng phần</b>: bật <b>Layer view</b> rồi dán vài lớp một, xong mới dán lớp kế.",
        "Đứng gần chỗ dán để vùng đó đã nạp. Chỗ bị bỏ sót thì tới gần, chọn <b>Keep</b> rồi Paste lại: chỉ đặt phần còn thiếu, không đặt lại từ đầu.",
        "Đang dán mà máy khựng thì bấm <b>Cancel</b>; phần đã đặt vẫn còn, <code>/buildprint undo</code> để gỡ.",
        "Gói đã hạ tốc độ dán ở <b>example.com</b> còn 1 lệnh mỗi nhịp (20 lệnh mỗi giây), nên dán chậm hơn trước. Đừng xoá <code>config/voxelsprout/command_pace.json</code>: xoá là về 20 lệnh mỗi nhịp.",
        "<b>Máy farm thì đừng dán bằng BuildPrint</b>: server có lệnh dựng máy riêng. Quản trị vào trang quản trị, thẻ <b>Máy farm</b>, để server tự dựng, máy bạn không phải gửi lệnh nào.")),
    ("kho-qua", "Boss, raid khó quá thì sao?", ds(
        f"<b>Lì Đòn</b>: trong một trận, chết từ lần thứ {LI_DON['tuLanChet']} trở đi thì quái trận đó đánh riêng bạn nhẹ dần, mỗi lần {LI_DON['moiLanPhanTram']}%, tối đa {LI_DON['tranPhanTram']}%.",
        f"Đánh một mình thì boss và raid đánh nhẹ hơn {NHE_MOT_MINH}%.",
        f"Vừa hồi sinh quay lại sân: {LI_DON['cheHoiSinhGiay']} giây quái không đụng tới bạn, bạn đánh trúng nó là hết.",
        f"Warden chỉ vào raid khi nhóm đủ {WARDEN_NGUOI} người, và chỉ {WARDEN_CON} con.",
        "Mẹo: nên mặc đủ giáp sắt, boss rất khó thì giáp kim cương. Rủ bạn: bấm <b>G</b>, nút <b>Rủ</b>.")),
]

PHAN = [
    ("bat-dau", "Bắt đầu thế nào", ds(
        "Vào server lần đầu bạn nhận quyển <b>Cẩm nang DQ</b> và Sổ Tay Săn Boss.",
        CHET,
        "Bấm <b>L</b>, chọn tab <b>Hành trình DQ</b>. Làm xong một nút thì nút tiếp theo hiện ra, có thưởng XP và đồ.",
        "Không biết món này ghép sao? Mở túi, rê chuột vào món trong danh sách JEI rồi bấm <b>R</b> (công thức) hoặc <b>U</b> (dùng làm gì).",
        "Đồ bạn đã có từ trước: nút tương ứng tự sáng khi món còn trong người. Cất trong rương thì cầm ra lại.")),
    *PHAN_MOI,
    ("ban-2-0", "Mới ở bản 2.0: Miền Thắp Đêm", ds(
        "<b>Sổ Thắp Đêm</b>: gõ <code>/so</code>, hoặc bấm <b>G</b> rồi chọn Sổ Thắp Đêm. Mọi trang của bản 2.0 nằm ở đây; không biết làm gì thì bấm <b>Giờ làm gì?</b>",
        "<b>Vào Miền Thắp Đêm</b>: hạ một boss bất kỳ thì lối mở. Gõ <code>/mien</code>, đứng yên 5 giây; gõ <code>/mien</code> lần nữa để về chỗ cũ. Miền có 13 vùng: Bãi Triều, Biển Sâu, Bầu Trời, Cỗ Máy, Hoả Ngục, Hư Vô, Lòng Đất, Nghĩa Địa, Núi Băng, Phế Tích, Rừng Đầm, Sa Mạc, Sân Chuông.",
        "<b>Công trình trong Miền</b>: sân đấu boss, ổ quái, di tích câu đố, chốn hiểm, làng nghỉ, bia chữ. Mở <a href=\"/map\">bản đồ</a>, chọn chiều <b>Miền Thắp Đêm</b>, bấm vào một chỗ để xem việc phải làm, quái và boss ở đó.",
        "<b>214 boss mới</b>: vào sân đấu boss, đốt đủ bốn bệ lửa thì một boss của vùng đó ra. Danh sách đầy đủ ở mục Công trình và boss trên trang này.",
        "<b>520 loài quái mới</b> thay hình cho quái tự nhiên theo vùng. Có loài hiền giúp được bạn, có loài trộm đồ rồi chạy.",
        "<b>Vài cơ chế nên thử</b>: giơ khiên đúng lúc đòn tới thì không mất máu và phản đòn; quái đang ướt, buốt hay cháy mà trúng nguyên tố khác thì nổ lan; <code>/doi moi &lt;tên&gt;</code> để lập đội, thấy máu và hướng của nhau.",
        "Vũ khí, vai, lò rèn 12 bậc, raid mới và Uy Hiếp có trong bản này nhưng <b>server chưa bật</b>.")),
    ("moi", "Mới ở bản 1.2 và 1.3", ds(
        "<b>Cài lại gói mod</b> ở <a href=\"/\">pack.example.com</a>: bản cũ hơn " + BAN_CAN + " không vào được server.",
        "<b>Bếp chung</b>: đặt bàn bếp (<b>Cooking Table</b>), tủ lạnh, lò nướng, bồn rửa, tủ và kệ sát nhau thành một dãy. Chuột phải vào bàn bếp là thấy mọi món nấu được từ đồ trong túi và trong cả dãy bếp; bấm vào món, bấm lần nữa là nấu. Cách ghép bàn: nung 1 quyển sách ra sách nấu ăn, ghép sách đó với 2 kim cương và 2 bàn chế tạo, rồi thêm 3 đá và 5 đất nung. Tìm bằng JEI: <code>@cooking</code>.",
        "<b>Sao băng</b>: đêm trời quang nhìn lên, cả nhóm thấy cùng một ngôi. Sao bay qua giữa màn hình là được ước, May mắn 1 phút, mỗi đêm một lần.",
        "<b>Thêm món ăn</b>: bánh mì kẹp, bánh mì nướng, món hầm mới, dao gỗ và dao đá. Rê chuột vào món là thấy hiệu ứng khi ăn.",
        "<b>Gục rồi mới chết</b>: hết máu thì bạn gục xuống, còn 60 giây. Bạn khác tới sát, nhìn vào người nằm, <b>giữ chuột phải 2 giây</b> là đỡ dậy, còn 8 máu. Không ai tới được thì bấm nút Chịu thua để hồi sinh luôn. Chơi một mình hoặc rơi vào dung nham thì chết ngay như cũ. Đang gục thì không gõ lệnh, không dịch chuyển được.",
        "<b>Máy ảnh phim</b>: cầm máy, ngồi (Shift) rồi chuột phải để lắp phim, ống kính, đèn. Đứng dậy chuột phải để ngắm, bấm lần nữa là chụp. Lấy phim ra ghép với <b>1 chai nước</b> (phim đen trắng) hoặc 3 chai Awkward, Thick, Mundane (phim màu), rồi bỏ vào khối <b>Lightroom</b> cùng giấy và thuốc nhuộm để in: ảnh đen trắng cần màu đen; ảnh màu cần đủ xanh lơ, hồng cánh sen, vàng, đen. Lightroom cần sáng ở ô ngay trên nóc: <b>cắm đuốc lên nóc</b>, hoặc để ngoài trời lúc ban ngày. Treo ảnh lên tường bằng Photograph Frame (dán được 1x1 tới 3x3) hoặc xếp vào Photo Album.",
        "<b>Đặt tên khu nhà</b>: cắm biển, dòng đầu ghi <code>[Area] 12</code> (12 là bán kính tính bằng khối), dòng dưới ghi tên. Ai bước vào cũng thấy \"Đang vào ...\".",
        "<b>Thuyền gỗ chở 6 người</b>: thuyền tự dài ra theo số người ngồi. Happy Ghast bay nhanh hơn gấp ba khi có người cưỡi.",
        "<b>Đèn đeo hông</b>: mở túi, rê chuột vào ô quần rồi đặt đèn lồng vào ô hiện ra bên trái (hoặc Shift + bấm vào đèn). Đèn chỉ giúp nhìn, <b>không chặn quái sinh ra</b>.",
        "<b>Lửa trại hồi máu</b>: ngồi trong vòng 5 khối quanh lửa đang cháy. Vừa trúng đòn thì đợi 15 giây.",
        "<b>Rơi xuống vực ở The End</b> thì rơi lại từ trên trời, mất 5 tim, không chết.",
        "<b>Trang trí</b>: rèm kéo, dây thừng leo được, chậu treo, chồng sách, khung ảnh, đèn chùm, tấm lát dựng đứng, <b>tượng rơm</b> (tay không, Shift + chuột phải vào tượng để tạo dáng; thẻ khối vàng có ô gõ tên: tên bạn đang online hoặc tên Minecraft thật, tượng mang skin của người đó). Tìm bằng JEI: <code>blinds</code>, <code>rope</code>, <code>vertical</code>, <code>straw statue</code>.",
        "<b>Rương sau biển</b>: bấm thẳng vào tấm biển hay khung dán trước rương là rương mở. Muốn sửa biển thì ngồi rồi bấm.",
        "<b>Máy cắt đá</b> hiện nhiều công thức hơn và nhớ món vừa cắt.",
        "<b>Nhìn đẹp hơn</b>: bạn bè có dáng chạy, bơi, leo thang riêng; hoa mọc thành khóm; lửa đuốc nhảy múa; mỗi vùng một màu nước; mũi tên cắm lại trên quái; cửa, cần gạt chuyển động mượt; quái cháy lửa linh hồn thì lửa màu xanh; tim, giáp nhiều hơn một hàng thì gộp lại kèm số hàng (3x là 3 hàng); tuyết phủ kín dưới chân rào; 46 bức tranh mới.",
        "<b>Giao thừa 31/12</b>: đúng 0 giờ có pháo hoa ở phía bắc điểm hồi sinh. Vào trước vài phút nhé.")),
    ("ban-11", "Có từ bản 1.1", ds(
        "<b>Bản 1.1.1</b>: bấm G gợi ý công trình hợp với giáp của nhóm; Về nhà không còn làm mất chỗ vừa chết.",
        "<b>Hơn 20 loài thú</b>: hải ly, capybara, gấu trúc đỏ, bướm, cá đuối, sứa, chim cánh cụt hoàng đế, tắc kè hoa... Thú chỉ có nhiều ở vùng đất mới. Cá sấu ở đầm lầy cắn đau, đừng đứng gần.",
        "<b>Vào công trình</b> là hiện tên, độ khó và giáp nên có.",
        "<b>Ngồi</b>: tay không, chuột phải vào <b>mặt trên</b> của bậc thang hoặc tấm lát đặt sát đất, phía trên trống. Shift để đứng dậy.",
        "<b>Tìm đồ trong rương</b>: rê chuột vào một món trong túi hoặc danh sách JEI rồi bấm <b>Y</b>, rương nào có món đó thì sáng lên. Phím <b>`</b> (trên Tab) mở danh sách mọi thứ bạn đã cất. Chỉ nhớ những rương bạn từng mở, trong khoảng 256 khối quanh bạn.",
        "<b>Cờ treo ngang</b>: Shift rồi cắm cờ hiệu lên hàng rào, xích hoặc song sắt. Đứng sát cờ, giữ Shift: cầm lông vũ thì cờ bay, cầm kim cương thì cờ to ra (mất 1 viên, đập cờ thì trả lại). Đừng để đồ rơi cạnh chỗ cắm.",
        "<b>Ngủ</b>: trời chuyển dần tới sáng. Đi trên tuyết, cát để lại dấu chân.",
        "<b>Cửa chớp</b> cho cửa sổ và <b>cá mập bông</b>: xem cách ghép bằng phím R.")),
    ("ban-104", "Có từ bản 1.0.4", ds(
        "<b>Tới bạn</b>: bạn đứng ngay cạnh, quay mặt về phía bạn ấy. Bạn ấy đang ở trên cao thì bạn đứng ngay bên dưới. Tới xong bấm Quay lại được; nếu bạn vừa chết thì Quay lại vẫn đưa về chỗ chết.",
        "<b>/nha khi chưa có giường</b>: về một chỗ cố định ở căn cứ.",
        "<b>Rương lớn</b>: rương sắt 54 ô, vàng 72, kim cương 90, netherite 108. Ghép sắt từ 8 thỏi sắt quanh 1 rương; các bậc sau xem bằng phím R. <b>Ngồi rồi bấm chuột phải</b> vào rương, thùng cũ bằng rương mới là nâng cấp tại chỗ, đồ giữ nguyên.",
        "<b>Nhà sách phép</b> có thêm quầy Đồ hiếm và Vũ khí hiếm.",
        "<b>Máy gỗ</b>: thêm 2 thợ đổi gỗ, 16 gỗ sồi lấy 16 gỗ của mod, đủ 22 loại.")),
    ("co-tu-1", "Có từ bản 1.0", ds(
        "<b>Bấm G</b>: màn \"Giờ làm gì?\" (việc nên làm, rủ bạn, tới bạn, về nhà, quay lại, Của tôi). Không có mod thì gõ <code>/viec</code>.",
        "<b>Bảng Dự Án Chung</b> ở căn cứ: cả nhóm góp đá, gỗ khúc, cát, kính, khối slime, ngọc, xương vào thùng (chuột phải; ngồi Shift để góp hết). <b>Đồ góp không lấy lại được.</b> Còn ba thanh nữa: tìm công trình, chiến tích (thắng raid, hạ boss), khánh thành công trình tự xây. Đầy 3 thanh là qua chương và có thưởng: bay trong căn cứ, thêm vùng nhà, bay ở vùng đó, tên Kỳ Quan lên bản đồ.",
        "<b>Quay lại</b>: sau khi về nhà hoặc chết, bấm G rồi Quay lại để tới chỗ cũ, một lần, trong 15 phút.",
        "<b>Cột dịch chuyển dùng chung</b>: cột mới đặt hoặc mới chạm thì cả nhóm dùng được, không phải ai cũng tới tự ghi nhớ.",
        "<b>Quà boss</b>: mỗi boss cho quà đủ 10 ngày game một lần, kèm chọn 1 trong 3 cuốn sách (bấm dòng chat hoặc G, Của tôi). Trong đội có bạn hạ lần đầu (đã chơi từ 1 giờ) thì cả đội được quà đủ. Còn lại được nửa kinh nghiệm.",
        "<b>Giáp một dòng</b>: giáp mới chế có sẵn một dòng tốt (mũ: đào nhanh, áo: máu, quần: sát thương, giày: chạy), đổi miễn phí một lần ở G, Của tôi. Sách <b>Đổi Mệnh</b> đặt ở đe đưa món về dòng gốc để chọn lại, giữ cấp Cường Hoá. Giáp cũ nhiều dòng dùng sách này sẽ còn một dòng.",
        "<b>Cường Hoá tới +10</b>: đặt Sách Cường Hoá ở đe cùng giáp có dòng hoặc vũ khí. Cấp 1-5 tốn số cuốn bằng cấp, cấp 6-10 tốn 5 cuốn mỗi cấp (tổng 40 cuốn một món), mỗi lần thêm 3 × cấp kinh nghiệm. Giáp +10 có dòng mạnh gấp 3, vũ khí +10 thêm 40 % sát thương. Sách có từ boss (quà đủ: 3 cuốn, bốn boss cuối 6 cuốn) và từ quà thắng raid. Giáp huyền thoại của boss cũng có một dòng và Cường Hoá được.",
        "<b>Đá rune</b>: quà đủ của boss kèm 2 Đá Gia Cố và 1 Đá Tôi Luyện, bốn boss cuối thêm 1 Đá Thăng Hoa; thắng raid cũng có, từ đợt 10 có Đá Thăng Hoa. Ghép 1 đá với 1 món ở bàn chế tạo. <b>Đá Tái Rèn xoá cả phù phép của món</b>: đừng dùng lên đồ đã ép sách.",
        "<b>Độ khó từng người</b>: tính theo số ngày game bạn có mặt, không vượt bậc thế giới.",
        f"<b>{len(MAY_VIET)} máy farm</b> dùng chung, miễn phí. Xem mục <a href=\"#may-farm\">Máy farm</a> và <a href=\"#nha-sach\">Nhà sách phép</a>.",
        "<b>Đồ hiếm</b>: đứng một chỗ đánh quái lâu thì chỗ đó không ra kim cương, sách nữa trong một lúc. Đi chỗ khác là có tiếp.",
        "<b>Bản đồ web</b>: <a href=\"/map\">pack.example.com/map</a>, công trình, boss và máy farm. Bấm <b>Nạp thêm</b> để server quét rộng hơn.",
        "<b>Đồng hồ nghỉ</b>: không ai online, hoặc cả nhóm treo máy ban ngày, thì trời đứng yên. Không phải server lỗi.",
        "<b>Thang máy</b>: 8 len quanh 1 Ngọc Ender. Đặt hai khối thẳng cột, đứng lên nhảy để lên, Shift để xuống.",
        "<b>Nội thất</b>: ghép Carpenter Bench (1 rìu, 1 kéo, 4 ván), đặt xuống rồi mở ra để làm bàn ghế.",
        "<b>Túi đồ</b>: chuột giữa để sắp xếp túi hoặc rương. Rê chuột vào hộp Shulker là thấy đồ bên trong.")),
    ("may-farm", "Máy farm", f'<p class="muc">Cả {len(MAY_VIET)} máy đã dựng sẵn, ai cũng dùng được. Mở một cột dịch chuyển bất kỳ rồi chọn tên máy. Số mỗi giờ đo trên máy thử, trên server thật có thể khác.</p>' +
        f'<p class="muc">Cột gần căn cứ nhất tên Home, toạ độ có trong Cẩm nang DQ, trang Máy farm (quyển cũ chưa ghi thì ghép quyển mới); {e(COT_GAN[1])}.</p><div class="ds-may">' + "".join(map(the_may, MAY_VIET)) + "</div>"),
    ("nha-sach", "Nhà sách phép", nha_sach()),
    ("lo-trinh", "Lộ trình", lo_trinh),
    ("cong-thuc", "Công thức đáng chú ý", "".join(f'<div class="nhom"><h3>{e(t_)}</h3><div class="ds-ct">{"".join(o)}</div></div>' for t_, o in BANG)),
    ("boss", f"Boss gọi bằng {OBS}", f'<p class="muc">Tới đúng nơi, đặt một khối {OBS}, để lễ vật trong túi, tay cầm vật dẫn, ngồi (Shift) và chuột phải vào khối đó hai lần. Máu tăng theo số người; góp từ 3% sát thương là có phần thưởng. Xếp từ dễ tới khó.</p>' +
        bang(("Boss", "Máu", "Nơi gặp", "Cầm", "Lễ vật trong túi", "Mẹo", "Thêm tim"), [(b["ten"], b["mau"], b["noi"], b["cam"][1], ", ".join(f"{n} {t_}" for n, _, t_ in b["le"]), b["meo"], f"+{b['tim']:g}") for b in BOSS]) +
        "<h3>Boss khác được thêm tim lần đầu hạ</h3>" + bang(("Boss", "Thêm tim"), [(b["hien"], f"+{b['mau'] / 2:g}") for b in khac])),
    # Hai danh sách này do server trả (đường /bd/ds của Worker): công trình hay boss mới vào server là trang có, không cần sinh lại tệp
    ("tren-ban-do", "Công trình và boss trên bản đồ", """<p class="muc">Lấy thẳng từ server, kèm chỗ gần tâm thế giới nhất. Xem đủ mọi chỗ ở <a href="/map">bản đồ</a>.</p>
<p><button type="button" id="nap" disabled>Nạp thêm công trình và boss</button></p><p id="naptin" class="nho" role="status">Đang hỏi server…</p>
<details class="nhom" id="ndboss" hidden><summary>Boss <span></span></summary><div class="cuon"><table><thead><tr><th>Boss</th><th>Nơi gặp</th><th>Thêm tim</th></tr></thead><tbody id="dsboss"></tbody></table></div></details>
<details class="nhom" id="ndct" hidden><summary>Công trình <span></span></summary><div class="cuon"><table><thead><tr><th>Công trình</th><th>Độ khó</th><th>Chiều</th><th>Đã thấy</th><th>Gần tâm nhất</th></tr></thead><tbody id="dsct"></tbody></table></div></details>
"""),
    ("phu-phep", "30 phù phép mới", '<p class="muc">Bậc 1 có ở bàn phù phép và thủ thư bậc 5. Bậc 2 và 3 là đồ quý: rương hiếm trong công trình và boss.</p>' + bang(("Bậc", "Phép", "Cấp tối đa", "Dùng cho", "Tác dụng"), PHEP)),
    ("quai", "Quái mạnh yếu", ds(
        "Quái ngoài tự nhiên có hạng: yếu, thường, khoẻ, tinh nhuệ, hung thần. Ngày càng dài thì quái hạng cao càng nhiều.",
        "Càng mạnh càng nhiều XP; tinh nhuệ và hung thần còn hay rơi thêm đồ. Đứng một chỗ đánh lâu thì chỗ đó tạm hết kim cương và sách.",
        "Enderman, Zombified Piglin, Creeper và các loài hay làm farm chỉ có thể mạnh hơn chứ không yếu đi, farm vẫn chạy.",
        "Quái không phá được khối trong căn cứ của bạn.")),
    ("do-kho", "Độ khó và raid", ds(
        "Mỗi người một bậc khó, tăng sau mỗi <b>4-6 ngày</b> game bạn có mặt, không vượt bậc thế giới.",
        f"Raid <b>không tự tới</b>. Sau trận đầu <b>{CK_GOC} ngày</b> game chuông ở căn cứ sáng lên; mỗi raid đã đánh thì lần chờ kế lâu thêm {CK_THEM} ngày, tối đa {CK_TRAN} ngày. Chuông sáng rồi thì đợi mãi tới khi có người rung (chuột phải vào chuông). Chơi một mình thì rung hai lần.",
        "Rung xong <b>2 phút</b> quái tới. Người đang ở nhà bấm được <b>Để sau</b> (mỗi người một lần mỗi trận), người ở xa bấm <b>Tới căn cứ</b>.",
        "Raid không phá nhà nhưng rất thử thách: đủ loại quái Overworld, Nether, End và quái của mod. Trụ <b>20 phút</b> là thắng. Sắp hết giờ, quá nửa người đồng ý thì đánh thêm 20 phút, tối đa hai lần.",
        "Hơn nửa thời gian không ai giữ nhà là thua. Đợt sau mạnh hơn đợt trước.",
        "Diệt được 80% quái của đợt là qua đợt kế. Quái sót mất 75% máu và bị suy yếu, rồi đợt mới đầy máu ra ngay, có thể kèm boss.",
        "Cứ 3 đợt chắc chắn có 1 boss. Hết giờ mà boss còn thì được đánh thêm tối đa 5 phút; không hạ kịp thì boss bỏ đi, chỉ mất quà boss.",
        "Raid 1 và 2 vừa sức. Sau đó sức mạnh tăng theo tốc độ diệt quái. Diệt quá nhanh thì boss ra sớm, nhưng boss đó chậm hoặc yếu hơn một chút.")),
    ("phim", "Phím tắt", bang(("Phím", "Việc"), [("G", "Giờ làm gì? (việc nên làm, rủ bạn, tới bạn, về nhà, quay lại)"), ("L", "Thành tựu, tab Hành trình DQ"), ("J", "Bản đồ JourneyMap (nút điểm đánh dấu nằm trong bản đồ)"), ("R / U", "Công thức của món / món dùng làm gì (JEI)"), ("B", "Mở balo đang đeo"),
                                                ("Chuột giữa", "Sắp xếp túi hoặc rương"), ("Ngồi + chuột phải, tay không", "Bế rương, thú, dân làng đi; chuột phải lần nữa để đặt xuống"), ("Alt + chuột phải, tay không", "Xoa đầu con vật"), ("Y (trong túi, JEI)", "Tìm món đang rê chuột nằm ở rương nào"), ("` (trên Tab)", "Danh sách đồ đã cất trong các rương"), ("Y / End / Home / ]", "Cầm đũa xây: bảng, ghim, huỷ chọn, bảng khối (đặt 16-128 khối tuỳ đũa; không đặt cây trồng, tổ ong, thùng ủ, vạc đầy)"), ("Giữ \\", "Đũa xây: đổi chế độ"), ("Shift + đào", "Vỡ cả mạch quặng, tối đa 32 khối"), ("; và '", "Hai chiêu khi cưỡi rồng"),
                                                ("K / O", "Tắt bật shader / đổi shader"), ("E", "Túi đồ (JEI hiện bên phải)")]) + '<p class="muc">Phím nào không ăn: Options, Controls để xem hoặc đổi.</p><p class="muc">Game chạy chậm: bấm K tắt shader. Vẫn chậm thì Options, Video Settings, để Render Distance 6 và Particles Minimal. Máy dưới 30 khung hình mỗi giây thì game tự nhắc một dòng.</p>'),
    ("tp", "Lệnh /tp, /nha, /skin", ds("<code>/tp &lt;tên người chơi&gt;</code> để tới chỗ bạn đó. Không dùng được @a, @s, toạ độ hay kéo người khác tới mình.", "Bấm G, <b>Quay lại</b>: tới chỗ vừa rời hoặc vừa chết, trong 15 phút.", "<code>/nha</code> về nhà, đứng yên 3 giây. <code>/viec</code> xem \"Giờ làm gì?\" bằng chữ.", "<code>/skin &lt;tên Minecraft&gt;</code> mang skin của tên đó, ai cũng thấy. Dùng Ely.by thì <code>/skin ely &lt;tên&gt;</code>. <code>/skin bo</code> để bỏ skin đang mang, vào lại server là về như cũ.")),
]

mau = (GOC / "cai-dat" / "index.html").read_text(encoding="utf-8")
css = mau[mau.index("<style>") + 7:mau.index("</style>")].strip()
css += """
main{max-width:52rem}
nav{display:flex;flex-wrap:wrap;gap:.4rem 1rem;font-size:.95rem}
input{box-sizing:border-box;width:100%;font:inherit;color:inherit;background:var(--nen);border:1px solid var(--vach);padding:.6rem .8rem;margin:1rem 0 .5rem}
input:focus-visible,button:focus-visible{outline:3px solid #888;outline-offset:2px}
#nap{font:inherit;font-weight:600;color:var(--nen);background:var(--chu);border:1px solid var(--chu);padding:.6rem 1rem;cursor:pointer}#nap:disabled{opacity:.45;cursor:default}
section ul{list-style:disc;padding-left:1.3rem}
section ul li{display:list-item;border:0;padding:0;margin:.45rem 0}
h3{font-size:1.05rem;margin:1.5rem 0 .5rem}
h4{margin:0 0 .4rem;font-size:.95rem}
.ds-ct{display:grid;grid-template-columns:repeat(auto-fill,minmax(14rem,1fr));gap:.75rem}
.ct{border:1px solid var(--vach);padding:.7rem;min-width:0}
.ct p{margin:0;font-size:.92rem}
.ct small{display:block;margin-top:.4rem;color:var(--nho)}
.luoi{display:grid;grid-template-columns:repeat(3,1fr);gap:2px;max-width:14rem}
.luoi i{display:flex;align-items:center;justify-content:center;aspect-ratio:1;border:1px solid var(--vach);font-style:normal;font-size:.7rem;line-height:1.2;text-align:center;overflow-wrap:anywhere;padding:1px}
.ds-may{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(20rem,100%),1fr));gap:.75rem}
.may{border:1px solid var(--vach);padding:.8rem;min-width:0;font-size:.92rem}
.may h3{margin:0 0 .5rem}
.may dl{display:grid;grid-template-columns:auto 1fr;gap:.25rem .75rem;margin:0}
.may dt{color:var(--nho)}.may dd{margin:0;min-width:0}
.may p{margin:.5rem 0 0}.may summary{margin-top:.5rem}.may ol{margin:.5rem 0 0}
section ul.gia{columns:13rem;font-size:.92rem}section ul.gia li{margin:.2rem 0;break-inside:avoid}
#len{position:fixed;right:1rem;bottom:1rem;width:2.75rem;height:2.75rem;display:flex;align-items:center;justify-content:center;background:var(--chu);color:var(--nen);text-decoration:none;font-size:1.3rem;border:1px solid var(--nen)}
section{scroll-margin-top:.5rem}
.cuon{overflow-x:auto}
table{border-collapse:collapse;width:100%;font-size:.88rem;line-height:1.4}
th,td{border-bottom:1px solid var(--vach);padding:.45rem .5rem;text-align:left;vertical-align:top}
td:first-child{font-weight:600}
code{font-family:ui-monospace,monospace}
[hidden]{display:none!important}
@media (max-width:40rem){thead{position:absolute;clip:rect(0 0 0 0)}table,tbody,tr,td{display:block;width:100%;box-sizing:border-box}tr{border:1px solid var(--vach);margin:.5rem 0;padding:.3rem .5rem}td{border:0;padding:.15rem 0}td::before{content:attr(data-ten) ": ";color:var(--nho);font-weight:400}}"""

JS = """
const o = document.getElementById("tim"), rong = document.getElementById("khong-thay");
const bo = s => s.toLowerCase().normalize("NFD").replace(/[\\u0300-\\u036f]/g, "").replace(/đ/g, "d");
const loc = () => {
	const q = bo(o.value.trim()), trung = x => q !== "" && bo(x.textContent).includes(q);
	for (const s of document.querySelectorAll("section")) {
		const caPhan = trung(s.querySelector("h2")); // trùng tiêu đề mục hay nhóm thì hiện cả mục, cả nhóm
		for (const m of s.querySelectorAll(".muc")) {
			const n = m.closest(".nhom");
			m.hidden = q !== "" && !caPhan && !(n && trung(n.querySelector("h3,summary"))) && !trung(m);
		}
		for (const n of s.querySelectorAll(".nhom")) {
			n.hidden = q !== "" && !n.querySelector(".muc:not([hidden])");
			if (n.tagName === "DETAILS") n.open = q !== "";
		}
		s.hidden = q !== "" && !s.querySelector(".muc:not([hidden])");
	}
	rong.hidden = q === "" || !!document.querySelector("section:not([hidden])");
};
o.addEventListener("input", loc);
// đang lọc mà bấm mục lục thì bỏ lọc trước, trình duyệt cuộn tới ngay sau đó
document.addEventListener("click", ev => {
	if (o.value && ev.target.closest('a[href^="#"]:not(#len)')) { o.value = ""; loc(); }
});
const len = document.getElementById("len"), cuon = () => { len.hidden = scrollY < 600; };
addEventListener("scroll", cuon, { passive: true });
cuon();

// ---------- Danh sách lấy từ server và nút nạp thêm ----------
const $ = id => document.getElementById(id), soVi = n => Number(n).toLocaleString("vi-VN");
const CHIEU = { "minecraft:overworld": "Thế giới thường", "minecraft:the_nether": "Địa ngục", "minecraft:the_end": "The End", "thapdem:mien": "Miền Thắp Đêm" };
const CAP = ["Cảnh trang trí", "Dễ", "Cẩn thận", "Khó", "Rất khó", "Trùm"];
let so = null, luc = 0, banCu = "", coDs = false, tin = "", hanTin = 0, dangGui = false;
const hoi = async (duong, kieu) => {
	const r = await fetch("/bd/" + duong, { method: kieu || "GET", signal: AbortSignal.timeout(20000) }), j = await r.json().catch(() => ({}));
	if (!r.ok) throw Object.assign(new Error(j.error || "Lỗi " + r.status), { tat: r.status === 503 });
	return j;
};
const hang = (bang, o) => {
	const tr = document.createElement("tr");
	tr.className = "muc";
	for (const [ten, chu] of o) { const td = document.createElement("td"); td.dataset.ten = ten; td.textContent = chu; tr.append(td); }
	bang.append(tr);
};
const veDs = j => {
	const ten = new Map(j.ct.map(c => [c[0], c])), boss = $("dsboss"), ct = $("dsct");
	boss.textContent = ct.textContent = "";
	for (const [t, tim, noi, ma] of j.boss) {
		const cho = ma.map(m => ten.get(m)).filter(Boolean).map(c => c[1] + " (" + c[6] + ", " + c[7] + (c[4] === "minecraft:overworld" ? "" : ", " + (CHIEU[c[4]] || c[4])) + ")");
		hang(boss, [["Boss", t], ["Nơi gặp", noi || cho.slice(0, 3).join("; ") || (ma.length ? "Trong công trình chưa nạp tới, bấm nút nạp thêm" : "Không gắn với công trình nào trên bản đồ")], ["Thêm tim", tim ? "+" + soVi(tim) : "không"]]);
	}
	for (const c of [...j.ct].sort((a, b) => b[3] - a[3] || b[2] - a[2] || a[1].localeCompare(b[1], "vi"))) {
		hang(ct, [["Công trình", c[1] + (c[3] ? " · có boss" : "")], ["Độ khó", CAP[c[2]] || "Chưa phân cấp"], ["Chiều", CHIEU[c[4]] || c[4]], ["Đã thấy", soVi(c[5]) + " chỗ"], ["Gần tâm nhất", c[6] + ", " + c[7]]]);
	}
	$("ndboss").hidden = !j.boss.length; $("ndct").hidden = !j.ct.length;
	$("ndboss").querySelector("span").textContent = "(" + j.boss.length + ")";
	$("ndct").querySelector("span").textContent = "(" + j.ct.length + " loại, " + soVi(j.ct.reduce((t, c) => t + c[5], 0)) + " chỗ)";
	coDs = true;
	if (o.value) loc();
};
const veTin = () => {
	const cho = so ? Math.max(0, Math.ceil(so.choGiay - (Date.now() - luc) / 1000)) : 0, lo = so && (so.lo.find(l => l.loai !== "tudong") || so.lo[0]);
	$("nap").disabled = dangGui || !so || cho > 0 || so.lo.some(l => l.loai === "chung");
	$("naptin").textContent = Date.now() < hanTin || !so ? tin : lo ? (lo.loai === "chung" ? "Đang nạp" : "Server đang tự quét") + " " + (CHIEU[lo.chieu] || lo.chieu) + ": " + lo.xong + "/" + lo.tong + " vùng, thêm " + soVi(lo.them) + " công trình" + (so.nhuong ? ". Server đang bận, tạm chờ" : "")
		: cho > 0 ? "Bấm tiếp được sau " + cho + " giây." : "Bấm để server quét rộng thêm một lô.";
};
const docSo = async () => {
	try {
		const j = await hoi("so");
		luc = Date.now();
		so = j.mo ? j : null;
		if (!so) tin = j.tat ? "Nạp thêm công trình đang tắt, nên chỉ có danh sách boss." : "Chủ server đang tắt phần xem trước vùng chưa tới, nên chỉ có danh sách boss.";
	} catch (e) {
		so = null;
		tin = e.tat ? "Server đang tắt hoặc chưa trả lời nên chưa nạp thêm được." : e.message;
	}
	const ban = so ? so.chieu.map(c => c.ban).join() : "";
	if (!coDs || (so && ban !== banCu)) {
		try {
			const d = await hoi("ds");
			veDs(d); banCu = d.ban ?? ban; // Worker nhớ danh sách 30 giây: nhận bản cũ thì lần sau hỏi lại
			if (d.ngu) tin = "Server đang tắt nên chưa nạp thêm được. Danh sách này chép lúc " + new Date(d.luc).toLocaleString("vi-VN") + ".";
		} catch { /* giữ danh sách đang hiện */ }
	}
	veTin();
};
$("nap").onclick = async () => {
	if (dangGui) return;
	dangGui = $("nap").disabled = true;
	try {
		const j = await hoi("nap", "POST");
		if (j.so && j.so.mo) { so = j.so; luc = Date.now(); }
		if (!j.ok) { tin = j.loi; hanTin = Date.now() + 8000; }
	} catch (e) { tin = e.message; hanTin = Date.now() + 8000; }
	dangGui = false;
	veTin();
};
// đang quét thì hỏi mỗi 5 giây (danh sách ở Worker nhớ 30 giây), không thì mỗi phút; chỉ khi mục này đang trong tầm nhìn
let thay = false, hoiLuc = 0, ban = false;
new IntersectionObserver(d => { thay = d.at(-1).isIntersecting; }, { rootMargin: "400px" }).observe($("tren-ban-do"));
setInterval(async () => {
	if (!thay || document.hidden) return;
	if (!ban && Date.now() - hoiLuc > (so && so.lo.length ? 5000 : 60000)) { ban = true; hoiLuc = Date.now(); await docSo(); ban = false; }
	veTin();
}, 1000);
"""

TRANG.write_text(f"""<!doctype html>
<html lang="vi">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="robots" content="noindex">
<title>Hướng dẫn chơi server example.com</title>
<link rel="icon" href="/favicon.svg" type="image/svg+xml">
<style>
{css}
</style>
<main>
<p class="nho"><a href="/">« Trang tải mod</a></p>
<h1>Hướng dẫn chơi server example.com</h1>
<p class="nho">Đi từ ngày đầu tới True Ending. Gõ vào ô dưới để tìm món, boss hay phép (không cần dấu).</p>
<nav aria-label="Mục lục">{"".join(f'<a href="#{i}">{e(t_)}</a>' for i, t_, _ in PHAN)}</nav>
<input id="tim" type="search" placeholder="Tìm: balo, máy farm, mending..." aria-label="Tìm trong trang">
<p id="khong-thay" hidden>Không thấy gì. Thử từ ngắn hơn nhé.</p>
{"".join(f'<section id="{i}"><h2>{e(t_)}</h2>{n}</section>' for i, t_, n in PHAN)}
</main>
<a id="len" href="#top" aria-label="Về đầu trang" hidden>↑</a>
<script>{JS}</script>
</html>
""", encoding="utf-8", newline="\n")
print(f"{len(NUT)} nut thanh tuu, {len(TRANG_SACH)} trang sach, {sum(len(o) for _, o in BANG)} cong thuc, {len(BOSS)} boss, {len(PHEP)} phep")
