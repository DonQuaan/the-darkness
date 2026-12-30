"""Sinh bảng rơi rương công trình 2.0: thapdem:chests/<vùng>/<hạng 1-4> (13 x 4 = 52) và thapdem:chests/<vùng>/nguyen_lieu (lồng vào).
Chỉ món của game gốc; nguyên liệu và vũ khí 2.0 trao bằng mã, không nằm ở đây. Khoá "condition" và "modifier" số ít (khoá kiểu cũ game bỏ qua
không báo). Sửa bảng thì sửa dữ liệu trong tệp này rồi chạy lại, đừng sửa tay tệp JSON.
Dùng: python -I -X utf8 tools/v2/congtrinh/ruong.py          ghi 65 tệp vào mod/res/data/thapdem/loot_table/
      python -I -X utf8 tools/v2/congtrinh/ruong.py --kiem   ghi rồi nạp bằng mã game và mở thử mỗi rương 1.000 lượt
"""
import json, os, pathlib, shutil, subprocess, sys

sys.stdout.reconfigure(encoding="utf-8")
GOC = pathlib.Path(__file__).resolve().parents[3]
DICH = GOC / "mod" / "res" / "data" / "thapdem" / "loot_table"
TAM = GOC / ".ai-tmp" / "goi" / "ct-ruong"
LUOT = 1000

# ---- dữ liệu -------------------------------------------------------------------------------------------------------------------------------
# Một món: "id lo-hi w" (w: trọng số, mặc định 4). Số lượng là của hạng 1, hạng cao nhân thêm. Sau dấu @ là thuốc trong chai.
# thuong: đồ lượt nào cũng có; nl: nguyên liệu lồng; thap/cao: đồ quý hạng 1-2 và 3-4; hiem: món hiếm từ hạng 2.
VUNG = {
    "bai_trieu": dict(
        thuong="cod 2-4 6; salmon 1-3 4; dried_kelp 3-8 4; stick 2-6 3; string 2-5 3; oak_boat 1 1; torch 3-8 4",
        nl="clay_ball 4-10; sand 6-14; kelp 3-8; ink_sac 2-4; turtle_scute 1 2",
        thap="fishing_rod 1; iron_ingot 2-5 8; nautilus_shell 1 2; copper_boots 1; name_tag 1 2",
        cao="nautilus_shell 1-2 8; diamond 1-2 6; diamond_boots 1 2; turtle_helmet 1 3; golden_apple 1 3",
        hiem="heart_of_the_sea 1 4; trident 1 1; music_disc_wait 1 2"),
    "bien_sau": dict(
        thuong="cooked_cod 2-4 6; prismarine_shard 2-6 5; glow_ink_sac 1-3 3; potion@water_breathing 1 3; sponge 1 1; tropical_fish 1-3 3; sea_pickle 2-4 2",
        nl="prismarine_crystals 2-6; prismarine_shard 3-8; glow_ink_sac 1-3; lapis_lazuli 3-8; sponge 1 2",
        thap="iron_helmet 1 3; gold_ingot 2-5 8; nautilus_shell 1 4; potion@long_water_breathing 1; lapis_block 1 3",
        cao="diamond 1-3 8; sea_lantern 3-6 4; diamond_helmet 1 3; nautilus_shell 2-3 4; potion@long_night_vision 1 3; golden_apple 1 3",
        hiem="heart_of_the_sea 1 4; trident 1 2; conduit 1 1"),
    "long_dat": dict(
        thuong="torch 6-14 8; bread 2-4 6; coal 3-8 6; raw_iron 2-5 4; rail 4-10 2; ladder 3-8 2; glow_berries 2-5 3",
        nl="raw_iron 2-5; raw_gold 1-4; raw_copper 3-8; redstone 3-8; amethyst_shard 2-5; lapis_lazuli 2-6",
        thap="iron_pickaxe 1 6; iron_ingot 2-6 8; minecart 1 2; tnt 1-3 3; spyglass 1 2",
        cao="diamond 1-3 10; diamond_pickaxe 1 3; emerald 3-8 4; gold_block 1 3; golden_apple 1 3",
        hiem="echo_shard 1-2 4; disc_fragment_5 1-2 3; ancient_debris 1 1"),
    "nether": dict(
        thuong="cooked_porkchop 2-4 6; gold_nugget 4-12 8; blackstone 4-12 3; soul_torch 4-10 4; nether_brick 4-10 3; magma_cream 1-3 3; crimson_fungus 2-4 2",
        nl="quartz 4-10; glowstone_dust 3-8; blaze_powder 1-4; magma_cream 2-4; nether_wart 2-6; soul_sand 3-8",
        thap="gold_ingot 3-7 8; golden_boots 1 3; blaze_rod 1-3 5; obsidian 2-6 4; potion@fire_resistance 1 4",
        cao="diamond 2-3 6; blaze_rod 3-6 4; crying_obsidian 2-6 3; golden_apple 1-2 4; netherite_scrap 1 2; potion@long_fire_resistance 1 4",
        hiem="netherite_scrap 1-2 4; wither_skeleton_skull 1 2; music_disc_pigstep 1 1; netherite_upgrade_smithing_template 1 2"),
    "nui_bang": dict(
        thuong="cooked_mutton 2-4 6; snowball 4-12 5; leather 1-4 4; spruce_log 3-8 3; torch 4-10 4; sweet_berries 2-6 4; white_wool 2-5 3",
        nl="packed_ice 2-6; snowball 6-14; rabbit_hide 2-5; goat_horn 1 1; blue_ice 1-3 2",
        thap="leather_boots 1 4; iron_ingot 2-5 8; powder_snow_bucket 1 2; emerald 2-5 6; rabbit_foot 1 2",
        cao="diamond 1-3 8; emerald 6-12 6; diamond_leggings 1 3; golden_carrot 4-8 4; golden_apple 1 3",
        hiem="diamond_block 1 2; enchanted_golden_apple 1 1; music_disc_ward 1 3"),
    "phe_tich": dict(
        thuong="bread 2-5 8; arrow 4-12 6; iron_nugget 4-12 4; paper 2-6 3; book 1-2 3; apple 2-4 5; bone 2-5 3",
        nl="brick 4-10; iron_nugget 6-14; flint 2-6; bone_meal 3-8; mossy_cobblestone 4-10",
        thap="iron_ingot 2-6 8; emerald 2-5 6; iron_sword 1 3; chainmail_chestplate 1 3; brush 1 2; clock 1 2",
        cao="diamond 1-3 8; diamond_sword 1 3; emerald 6-10 4; golden_apple 1-2 4; recovery_compass 1 1",
        hiem="totem_of_undying 1 3; music_disc_otherside 1 2; heavy_core 1 1"),
    "rung_dam": dict(
        thuong="mushroom_stew 1 3; melon_slice 3-8 5; bamboo 4-12 3; vine 2-6 3; slime_ball 1-4 4; cocoa_beans 3-8 3; cookie 3-8 4",
        nl="slime_ball 2-6; moss_block 3-8; lily_pad 2-5; spider_eye 1-4; resin_clump 2-6; glow_berries 2-6",
        thap="iron_axe 1 4; emerald 2-6 8; lead 1-2 3; potion@poison 1 1; potion@healing 1 5; honey_bottle 2-4 3",
        cao="diamond 1-3 8; diamond_axe 1 3; emerald 6-12 4; golden_apple 1-2 4; potion@strong_healing 1-2 4",
        hiem="enchanted_golden_apple 1 1; music_disc_relic 1 2; sniffer_egg 1 2"),
    "sa_mac": dict(
        thuong="bread 2-4 6; cactus 2-6 3; dead_bush 1-3 2; gold_nugget 4-10 5; string 2-5 3; rotten_flesh 2-5 2; bone 2-6 4; water_bucket 1 2",
        nl="sand 6-14; gunpowder 2-6; terracotta 4-10; rabbit_hide 2-4; armadillo_scute 1-2 2",
        thap="gold_ingot 2-6 8; golden_helmet 1 3; emerald 2-5 6; golden_carrot 2-6 4; saddle 1 2",
        cao="diamond 1-3 8; gold_block 1-2 4; diamond_chestplate 1 2; golden_apple 1-2 5; emerald 5-10 4",
        hiem="enchanted_golden_apple 1 1; totem_of_undying 1 2; dune_armor_trim_smithing_template 1 4"),
    "san_chuong": dict(
        thuong="bread 2-4 6; candle 2-5 4; honeycomb 1-4 3; paper 3-8 3; gold_nugget 4-10 4; pumpkin_pie 1-3 3; lantern 1-3 2",
        nl="raw_copper 4-10; gold_nugget 6-14; honeycomb 2-5; candle 2-4; iron_chain 2-6",
        thap="bell 1 1; goat_horn 1 3; emerald 3-7 8; copper_chestplate 1 3; note_block 1-3 2; golden_apple 1 2",
        cao="emerald 8-14 8; gold_block 1-2 4; diamond 1-3 6; golden_apple 1-2 4; bell 1-2 1",
        hiem="totem_of_undying 1 2; music_disc_creator 1 2; bolt_armor_trim_smithing_template 1 3"),
    "the_end": dict(
        thuong="chorus_fruit 3-8 8; end_stone 4-12 3; ender_pearl 1-3 5; popped_chorus_fruit 2-6 3; arrow 6-14 4; end_rod 1-3 3",
        nl="end_stone 6-14; chorus_fruit 4-10; ender_pearl 1-4; phantom_membrane 1-3; purpur_block 3-8",
        thap="ender_eye 1-2 5; iron_ingot 3-7 6; diamond 1-2 4; potion@slow_falling 1 4; spectral_arrow 4-10 3",
        cao="diamond 2-5 8; shulker_shell 1 4; ender_chest 1 2; experience_bottle 6-14 4; golden_apple 1-2 3",
        hiem="shulker_shell 2 4; dragon_breath 2-4 3; spire_armor_trim_smithing_template 1 2; diamond_block 1 2"),
    "bau_troi": dict(
        thuong="bread 2-4 6; feather 3-8 6; wind_charge 2-5 4; scaffolding 4-12 3; apple 2-4 4; white_wool 2-6 3; arrow 4-12 4",
        nl="feather 4-10; phantom_membrane 1-3; breeze_rod 1-2; wind_charge 2-6; string 3-8",
        thap="firework_rocket 3-8 6; iron_ingot 2-5 6; potion@slow_falling 1 4; spyglass 1 2; phantom_membrane 2-4 3",
        cao="diamond 1-3 8; firework_rocket 8-16 5; breeze_rod 2-4 4; golden_apple 1-2 3; potion@long_slow_falling 1 3",
        hiem="heavy_core 1 2; flow_armor_trim_smithing_template 1 3; diamond_block 1 2"),
    "co_may": dict(
        thuong="bread 2-4 4; redstone 3-8 6; copper_ingot 2-7 6; iron_nugget 4-12 4; repeater 1-3 3; lever 1-3 2; coal 3-8 3",
        nl="copper_ingot 3-8; redstone 4-10; quartz 2-6; iron_chain 2-5; slime_ball 1-3",
        thap="iron_ingot 3-7 8; piston 1-4 4; observer 1-3 4; hopper 1 3; comparator 1-3 3; shears 1 2",
        cao="diamond 1-3 8; sticky_piston 3-6 4; crafter 1-2 3; iron_block 1-2 5; redstone_block 2-4 3; golden_apple 1 2",
        hiem="diamond_block 1 3; netherite_scrap 1 1; music_disc_creator_music_box 1 2"),
    "nghia_dia": dict(
        thuong="rotten_flesh 3-8 6; bone 3-8 6; candle 1-4 3; soul_lantern 1-3 3; bread 2-4 5; cobweb 1-4 2; arrow 4-10 4",
        nl="bone_meal 4-10; rotten_flesh 4-10; phantom_membrane 1-2 2; soul_soil 3-8; spider_eye 1-4",
        thap="iron_shovel 1 3; chainmail_leggings 1 3; gold_ingot 2-5 8; golden_apple 1 3; potion@night_vision 1 3; skeleton_skull 1 1",
        cao="diamond 1-3 8; diamond_shovel 1 2; golden_apple 1-2 5; emerald 5-10 5; skeleton_skull 1 2",
        hiem="totem_of_undying 1 3; music_disc_13 1 2; echo_shard 1 3"),
}
# món hồi phục và kinh nghiệm chung cho mọi vùng, trộn vào đồ quý
CHUNG = "experience_bottle 2-6 5"
HE_SO = (1.0, 1.35, 1.75, 2.2)                 # nhân số lượng theo hạng
LUOT_THUONG = ((2, 4), (3, 5), (4, 6), (5, 7))  # số lượt đồ thường
LUOT_NL = (1, 1, 2, 2)
LUOT_QUY = (1, 1, 2, 2)
TI_QUY = (0.3, 0.55, 0.75, 1.0)
TI_HIEM = (0, 0.05, 0.12, 0.3)
SACH = (None, (0.12, 5, 15), (0.3, 15, 25), (0.6, 25, 35))  # (tỉ lệ, cấp thấp, cấp cao)
CHONG_16 = {"snowball", "ender_pearl", "honey_bottle"}
CHONG_1 = {"mushroom_stew", "water_bucket", "powder_snow_bucket", "oak_boat", "minecart", "goat_horn", "saddle", "fishing_rod", "brush",
           "shears", "spyglass", "trident", "totem_of_undying"}
DAU_CHONG_1 = ("potion", "music_disc_", "_boots", "_helmet", "_chestplate", "_leggings", "_sword", "_pickaxe", "_axe", "_shovel")

# giá trị ước theo ngọc lục bảo, chỉ để so hạng rương này với hạng kia
GIA = {k: gia for gia, ds in {
    0.1: "stick torch sand snowball rotten_flesh bone_meal nether_brick blackstone end_stone soul_sand soul_soil mossy_cobblestone cactus "
         "dead_bush kelp dried_kelp iron_nugget gold_nugget flint clay_ball bamboo vine ladder scaffolding",
    0.3: "cod salmon tropical_fish string coal bone paper apple bread cookie melon_slice sweet_berries glow_berries chorus_fruit "
         "popped_chorus_fruit arrow feather brick terracotta packed_ice moss_block lily_pad cocoa_beans spruce_log white_wool "
         "crimson_fungus sea_pickle candle soul_torch lever rail cobweb spider_eye purpur_block iron_chain",
    0.6: "cooked_cod cooked_mutton cooked_porkchop mushroom_stew pumpkin_pie leather rabbit_hide ink_sac raw_copper copper_ingot "
         "redstone lapis_lazuli quartz glowstone_dust gunpowder prismarine_shard prismarine_crystals nether_wart honeycomb slime_ball "
         "resin_clump lantern soul_lantern end_rod blue_ice oak_boat repeater spectral_arrow firework_rocket wind_charge",
    1.2: "raw_iron raw_gold iron_ingot gold_ingot amethyst_shard glow_ink_sac magma_cream blaze_powder ender_pearl phantom_membrane "
         "turtle_scute armadillo_scute experience_bottle water_bucket powder_snow_bucket golden_carrot honey_bottle note_block tnt "
         "piston observer comparator shears sea_lantern crying_obsidian obsidian minecart skeleton_skull",
    3: "emerald blaze_rod breeze_rod ender_eye potion lead rabbit_foot goat_horn sponge brush clock hopper sticky_piston crafter "
       "name_tag saddle fishing_rod copper_boots copper_chestplate leather_boots spyglass ender_chest dragon_breath",
    8: "lapis_block redstone_block iron_axe iron_pickaxe iron_shovel iron_sword iron_helmet golden_boots golden_helmet "
       "chainmail_chestplate chainmail_leggings golden_apple bell",
    12: "diamond nautilus_shell iron_block gold_block echo_shard disc_fragment_5 turtle_helmet",
    35: "diamond_boots diamond_helmet diamond_leggings diamond_chestplate diamond_sword diamond_pickaxe diamond_axe diamond_shovel "
        "shulker_shell recovery_compass music_disc_wait music_disc_ward music_disc_relic music_disc_otherside music_disc_creator "
        "music_disc_creator_music_box music_disc_pigstep music_disc_13 sniffer_egg",
    100: "heart_of_the_sea trident conduit ancient_debris netherite_scrap wither_skeleton_skull netherite_upgrade_smithing_template "
         "dune_armor_trim_smithing_template bolt_armor_trim_smithing_template spire_armor_trim_smithing_template "
         "flow_armor_trim_smithing_template totem_of_undying heavy_core diamond_block enchanted_golden_apple enchanted_book book",
}.items() for k in ds.split()}
GIA["book"] = 1.0  # sách thường; sách đã phù phép game đổi thành enchanted_book


# ---- phần thuần ----------------------------------------------------------------------------------------------------------------------------
def doc_mon(chuoi):
    """"id[@thuốc] lo[-hi] [trọng số]; ..." -> [(id, thuốc, lo, hi, trọng số)]."""
    ra = []
    for muc in chuoi.split(";"):
        phan = muc.split()
        ten, _, thuoc = phan[0].partition("@")
        lo, _, hi = phan[1].partition("-")
        ra.append((ten, thuoc, int(lo), int(hi or lo), int(phan[2]) if len(phan) > 2 else 4))
    return ra


def toi_da(ten):
    """Số món một ô chứa được."""
    return 1 if ten in CHONG_1 or ten.startswith(DAU_CHONG_1[:2]) or ten.endswith(DAU_CHONG_1[2:]) else 16 if ten in CHONG_16 else 64


def nhan(lo, hi, he_so, tran):
    return min(tran, max(1, round(lo * he_so))), min(tran, max(1, round(hi * he_so)))


def deu(lo, hi):
    return lo if lo == hi else {"type": "minecraft:uniform", "min": lo, "max": hi}


def dong(mon, he_so):
    ten, thuoc, lo, hi, w = mon
    lo, hi = nhan(lo, hi, he_so, toi_da(ten))
    sua = []
    if thuoc:
        sua.append({"type": "minecraft:set_potion", "id": "minecraft:" + thuoc})
    if hi > 1:
        sua.append({"type": "minecraft:set_count", "count": deu(lo, hi)})
    return {"type": "minecraft:item", "name": "minecraft:" + ten, "weight": w, **({"modifier": sua} if sua else {})}


def pool(rolls, entries, ti_le=1.0):
    dk = {"condition": {"type": "minecraft:random_chance", "chance": ti_le}} if ti_le < 1 else {}
    return {"rolls": rolls, **dk, "entries": entries}


def bang(ma, muc, pools):
    return {"type": "minecraft:chest", "random_sequence": f"thapdem:chests/{ma}/{muc}", "pools": pools}


def bang_hang(ma, h):
    """Bảng rương hạng h (1-4) của một vùng."""
    v, i = VUNG[ma], h - 1
    pools = [pool(deu(*LUOT_THUONG[i]), [dong(m, HE_SO[i]) for m in doc_mon(v["thuong"])]),
             pool(LUOT_NL[i], [{"type": "minecraft:loot_table", "value": f"thapdem:chests/{ma}/nguyen_lieu"}]),
             pool(LUOT_QUY[i], [dong(m, 1.0) for m in doc_mon(v["cao" if h > 2 else "thap"] + "; " + CHUNG)], TI_QUY[i])]
    if TI_HIEM[i]:
        pools.append(pool(1, [dong(m, 1.0) for m in doc_mon(v["hiem"])], TI_HIEM[i]))
    if SACH[i]:
        ti, thap, cao = SACH[i]
        sach = {"type": "minecraft:item", "name": "minecraft:book", "modifier": [
            {"type": "minecraft:enchant_with_levels", "levels": deu(thap, cao), "options": "#minecraft:on_random_loot"}]}
        pools.append(pool(1, [sach], ti))
    return bang(ma, h, pools)


def moi_bang():
    """{đường dẫn trong loot_table/ (không đuôi): bảng}."""
    ra = {}
    for ma, v in VUNG.items():
        ra[f"chests/{ma}/nguyen_lieu"] = bang(ma, "nguyen_lieu", [pool(1, [dong(m, 1.0) for m in doc_mon(v["nl"])])])
        for h in range(1, 5):
            ra[f"chests/{ma}/{h}"] = bang_hang(ma, h)
    return ra


def khoa_cu(nut):
    """Khoá kiểu cũ: game nhận mà bỏ qua, điều kiện thành luôn đúng."""
    if isinstance(nut, dict):
        return bool({"functions", "conditions", "function"} & set(nut)) or any(khoa_cu(x) for x in nut.values())
    return isinstance(nut, list) and any(khoa_cu(x) for x in nut)


def soat(tat):
    """Lỗi nhìn ra được mà không cần game."""
    loi = [f"thiếu giá của {t}" for ma, v in VUNG.items() for o in ("thuong", "nl", "thap", "cao", "hiem")
           for t, *_ in doc_mon(v[o]) if t not in GIA]
    for ten, b in tat.items():
        if khoa_cu(b):
            loi.append(f"{ten}: khoá kiểu cũ")
        if not any("condition" not in p and p["entries"] for p in b["pools"]):
            loi.append(f"{ten}: không có pool không điều kiện")
        if any(e["type"] == "minecraft:empty" for p in b["pools"] for e in p["entries"]):
            loi.append(f"{ten}: có mục rỗng")
    return loi


def gia_tri(mon, cap_phu_phep, luot):
    """Giá trị trung bình một lượt mở: tổng giá món cộng 2 cho mỗi cấp phù phép."""
    return (sum(GIA[k] * n for k, n in mon.items()) + 2 * cap_phu_phep) / luot


# ---- ghi và kiểm bằng game -----------------------------------------------------------------------------------------------------------------
def ghi(goc, tat):
    for ten, b in tat.items():
        p = goc / f"{ten}.json"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(b, indent=1) + "\n", encoding="utf-8", newline="\n")


# Nạp như WorldLoader, giải mã từng tệp bằng LootTable.DIRECT_CODEC, mở LUOT lần bằng chính mã bảng rơi. Không có thế giới thật: dựng một
# ServerLevel rỗng chỉ mang sổ đăng ký (enchant_with_levels hỏi đúng chỗ đó).
JAVA = r'''
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.*;

public class RuongKiem {
	public static void main(String[] a) throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var o = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8);
		Path goi = Path.of(a[0]);
		int luot = Integer.parseInt(a[1]);
		var tin = new PackLocationInfo("goi", net.minecraft.network.chat.Component.literal("goi"), PackSource.DEFAULT, Optional.empty());
		var rm = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources(), new PathPackResources(tin, goi)));
		Executor ex = ForkJoinPool.commonPool();
		var lop = RegistryLayer.createRegistryAccess();
		var the = TagLoader.loadTagsForExistingRegistries(rm, lop.getLayer(RegistryLayer.STATIC));
		var tra = TagLoader.buildUpdatedLookups(lop.getAccessForLoading(RegistryLayer.WORLD), the);
		var tg = RegistryDataLoader.load(rm, tra, RegistryDataLoader.WORLD_REGISTRIES, ex).join();
		var tat = Stream.concat(tra.stream(), tg.listRegistries()).toList();
		var ch = RegistryDataLoader.load(rm, tat, RegistryDataLoader.DIMENSION_REGISTRIES, ex).join();
		var tren = lop.replaceFrom(RegistryLayer.WORLD, tg, ch);
		var res = ReloadableServerResources.loadResources(rm, tren, the, net.minecraft.world.flag.FeatureFlags.VANILLA_SET,
			net.minecraft.commands.Commands.CommandSelection.DEDICATED, net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS, ex, ex).join();
		res.updateComponentsAndStaticRegistryTags();
		HolderLookup.Provider so = res.fullRegistries().lookup();
		var ops = so.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);

		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		var u = (sun.misc.Unsafe) f.get(null);
		var the_gioi = (ServerLevel) u.allocateInstance(ServerLevel.class);
		u.putObject(the_gioi, u.objectFieldOffset(Level.class.getDeclaredField("registryAccess")), tren.compositeAccess());
		var tao = LootContext.class.getDeclaredConstructor(LootParams.class, RandomSource.class, HolderGetter.Provider.class);
		tao.setAccessible(true);
		var thamSo = new LootParams(the_gioi, ContextMap.EMPTY, Map.of(), 0f);

		Path goc = goi.resolve("data/thapdem/loot_table");
		List<Path> tep;
		try (var ds = Files.walk(goc)) { tep = ds.filter(x -> x.toString().endsWith(".json")).sorted().toList(); }
		var bangDaNap = so.lookupOrThrow(Registries.LOOT_TABLE);
		for (Path p : tep) {
			String ten = goc.relativize(p).toString().replace('\\', '/').replace(".json", "");
			try {
				if (bangDaNap.get(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse("thapdem:" + ten))).isEmpty()) throw new IllegalStateException("game bo bang nay");
				var bang = LootTable.DIRECT_CODEC.parse(ops, com.google.gson.JsonParser.parseString(Files.readString(p))).getOrThrow();
				var mon = new TreeMap<String, Long>();
				long cap = 0;
				int rong = 0, qua = 0;
				for (int i = 0; i < luot; i++) {
					var ra = new ArrayList<net.minecraft.world.item.ItemStack>();
					bang.getRandomItemsRaw(tao.newInstance(thamSo, RandomSource.create(1000L * ten.hashCode() + i), so), ra::add);
					int co = 0;
					for (var s : ra) {
						if (s.isEmpty()) continue;
						co++;
						if (s.getCount() > s.getMaxStackSize()) qua++;
						mon.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(), (long) s.getCount(), Long::sum);
						for (var key : List.of(DataComponents.ENCHANTMENTS, DataComponents.STORED_ENCHANTMENTS)) {
							var e = s.get(key);
							if (e != null) for (var x : e.entrySet()) cap += x.getIntValue();
						}
					}
					if (co == 0) rong++;
				}
				o.println("@@ " + ten + " " + rong + " " + qua + " " + cap + " " + mon.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(",")));
			} catch (Exception e) {
				o.println("LOI " + ten + ": " + e);
			}
		}
		System.exit(0);
	}
}
'''


def chay_game(tat):
    """Trả ({bảng: (lượt rỗng, ô quá chồng, cấp phù phép, {món: số})}, [lỗi])."""
    chinh = pathlib.Path(os.environ.get("CHINH") or GOC.parents[2])
    if not (chinh / "mod" / "lib").is_dir():
        chinh = GOC
    if not (chinh / "mod" / "lib").is_dir():
        return {}, ["không thấy mod/lib ở kho chính; đặt biến CHINH=<kho chính>"]
    jdk = pathlib.Path("C:/Program Files/Java/jdk-25.0.5/bin")
    javac, java = (str(jdk / n) if jdk.is_dir() else n for n in ("javac", "java"))
    shutil.rmtree(TAM / "goi", ignore_errors=True)
    shutil.rmtree(TAM / "lop", ignore_errors=True)
    ghi(TAM / "goi" / "data" / "thapdem" / "loot_table", tat)
    (TAM / "lop").mkdir(parents=True)
    (TAM / "RuongKiem.java").write_text(JAVA, encoding="utf-8", newline="\n")
    cp = str(chinh / "mod" / "lib") + "/*"
    dich = subprocess.run([javac, "-proc:none", "-nowarn", "-encoding", "UTF-8", "--release", "25", "-cp", cp, "-d", str(TAM / "lop"),
                           str(TAM / "RuongKiem.java")], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if dich.returncode:
        return {}, ["không biên dịch được RuongKiem.java:\n" + dich.stderr[-3000:]]
    r = subprocess.run([java, "-Dfile.encoding=UTF-8", "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow",
                        "-cp", str(TAM / "lop") + os.pathsep + cp, "RuongKiem", str(TAM / "goi"), str(LUOT)],
                       capture_output=True, text=True, encoding="utf-8", errors="replace", cwd=TAM, timeout=600)
    kq, loi = {}, []
    for dong_ra in r.stdout.splitlines():
        if dong_ra.startswith("@@ "):
            _, ten, rong, qua, cap, *mon = dong_ra.split(" ")
            kq[ten] = (int(rong), int(qua), int(cap), {k: int(n) for k, n in (x.split(":") for x in "".join(mon).split(",") if x)})
        elif dong_ra.startswith("LOI ") or "ERROR" in dong_ra or "thapdem:" in dong_ra:
            loi.append(dong_ra[:600])
    if r.returncode or not kq:
        loi.append(f"java thoát {r.returncode}:\n" + (r.stdout + r.stderr)[-3000:])
    return kq, loi


def kiem(tat):
    kq, loi = chay_game(tat)
    loi += [f"{t}: chưa mở thử được" for t in tat if t not in kq]
    gia = {}
    for ten, (rong, qua, cap, mon) in sorted(kq.items()):
        if rong or qua:
            loi.append(f"{ten}: {rong} lượt rỗng, {qua} ô quá số chồng")
        la = [k for k in mon if k not in GIA and k != "enchanted_book"]
        if la:
            loi.append(f"{ten}: thiếu giá của {la}")
        else:
            gia[ten] = gia_tri(mon, cap, LUOT)
    for ma in VUNG if gia else ():
        ds = [gia.get(f"chests/{ma}/{h}", 0) for h in range(1, 5)]
        print(f"{ma:11} giá trị trung bình hạng 1-4: " + "  ".join(f"{x:7.1f}" for x in ds)
              + f"   nguyên liệu: {gia.get(f'chests/{ma}/nguyen_lieu', 0):.1f}")
        if any(b < a * 1.25 for a, b in zip(ds, ds[1:])):
            loi.append(f"{ma}: hạng cao chưa hơn hạng thấp ít nhất 25 %")
    return loi


def main():
    tat = moi_bang()
    loi = soat(tat)
    so = sum(1 for t in tat if t.rsplit("/", 1)[1].isdigit())
    if not loi:
        ghi(DICH, tat)
        print(f"ghi {len(tat)} bảng vào {DICH.relative_to(GOC).as_posix()}")
        if "--kiem" in sys.argv:
            loi = kiem(tat)
    for x in loi:
        print("LỖI", x)
    if loi:
        print("RUONG: HONG")
        sys.exit(1)
    if "--kiem" in sys.argv:
        print(f"RUONG: DAT {so}")


if __name__ == "__main__":
    main()
