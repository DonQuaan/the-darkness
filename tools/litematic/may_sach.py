"""Nhà sách phù phép: thủ thư đặt sẵn, bán đủ mọi phép (trừ phép boss và phép nội bộ của mod) ở cấp cao nhất, kèm quầy đổi giấy/sách lấy ngọc.

    python tools/litematic/may_sach.py                 # xuất ra/sach.litematic, sach.nbt, sach.json
    python tools/litematic/thu.py tinh tools/litematic/may_sach.py lop

Vì sao đứng yên mà không cần redstone: dân làng NoAI (không mất nghề, không đi, không tốn AI), Invulnerable (zombie, sét,
boss không biến đổi được), giá cố định (priceMultiplier 0), quầy sâu 2 khối nên người chơi mua được mà Carry On không bê được.
Ý tưởng "sảnh thủ thư" là thiết kế quen thuộc của cộng đồng; bố cục quầy này tự vẽ.
Danh sách phép đối chiếu với registry server 26.4.1: mỗi phép hoặc đang bán, hoặc là phép boss (dq bậc 2-3), hoặc nội bộ
(fate_anchor, function_only, rnt:internal, srg:explosion, svm_fs, blue:tr của Trims Overhaul,
enchantable_staffs:magical_strengthening_weapon: mod gỡ ngay phép này nếu không phải do chính gậy phù lên, ép sách xong là mất). Đổi mod thì đối chiếu lại rồi sửa bảng dưới.
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build import Build, Byte, trade

# mỗi dòng: id (bỏ "minecraft:") | cấp tối đa | tên trên biển (đúng tên trong game, rút gọn nếu quá 15 chữ) | giá ngọc
GIAP = """protection 4 Bảo vệ 48
fire_protection 4 BV khỏi lửa 32
blast_protection 4 BV khỏi vụ nổ 32
projectile_protection 4 BV khỏi đạn 32
feather_falling 4 BV khỏi rơi 32
thorns 3 Gai 36
respiration 3 Hô hấp 32
aqua_affinity 1 Đào nhanh nước 16
depth_strider 3 Sải bước nước 36
frost_walker 2 Chân lạnh 40
soul_speed 3 Tốc độ linh hồn 48
swift_sneak 3 Rón rén nhanh 56
enchantmentsplus:blazewalker 2 Blaze Walker 40
enchantmentsplus:moonwalker 2 Moon Walker 32
enchantmentsplus:hiker 1 Hiker 16
enchantmentsplus:dualleap 1 Dual Leap 32
enchantmentsplus:lunarsight 1 Lunar Sight 24
enchantmentsplus:mysticmind 1 Mystic Mind 24
shields:bracing 5 Bracing 40
shields:momentum 5 Momentum 40
dq:vung_chai 3 Vững Chãi 52
dq:buoc_hoa 2 Bước Hoa 48
dq:canh_thep 3 Cánh Thép 56
dq:toa_thien 1 Toạ Thiền 44
binding_curse 1 Nguyền buộc 5"""

CONG_CU = """efficiency 5 Hiệu suất 52
fortune 3 Gia tài 56
silk_touch 1 Độ mềm mại 40
unbreaking 3 Chậm hỏng 48
enchantmentsplus:excavator 3 Excavator 48
enchantmentsplus:flashforge 1 Flash Forge 32
dq:nhip_mo 3 Nhịp Mỏ 52
dq:tinh_thach 3 Tinh Thạch 52
luck_of_the_sea 3 May mắn biển 32
lure 3 Nhử 32
dq:cau_mua 3 Câu Mưa 52
enderzoology:soulbound 3 Soulbound 48
vanishing_curse 1 Nguyền biến mất 5"""

CUNG_NO = """power 5 Sức mạnh 52
punch 2 Xung kích 24
flame 1 Lửa 32
infinity 1 Vô hạn 40
multishot 1 Mưa tên 32
quick_charge 3 Nạp nhanh 36
piercing 4 Xuyên thủng 36
weaponsexpanded:auto_load 1 Auto Load 32
loyalty 3 Trung thành 32
impaling 5 Xiên da thịt 40
riptide 3 Sóng dữ 40
channeling 1 Chớp điện 32
enchantmentsplus:sniper 3 Sniper 36
enchantmentsplus:stormstrike 3 Storm Strike 40
enderzoology:withering 1 Withering 24
weaponsexpanded:freeze 1 Freeze 24
weaponsexpanded:capacity 2 Capacity 28
dq:dau_san 2 Dấu Thợ Săn 48
dq:hai_luu 1 Hải Lưu 44"""

VU_KHI = """sharpness 5 Sắc bén 52
smite 5 Diệt xác sống 40
bane_of_arthropods 5 Diệt chân đốt 24
looting 3 Nhặt 48
sweeping_edge 3 Quét cạnh 32
knockback 2 Đánh bật lùi 16
fire_aspect 2 Gây cháy 32
lunge 3 Lao tới 36
density 5 Tỉ trọng 48
breach 4 Phá giáp 44
wind_burst 3 Phong bộc 64
farmersdelight:backstabbing 3 Đâm lén 32
runeforged:fire 5 Hỏa 48
runeforged:low_temperature 5 Băng Giá 48
runeforged:lightning 5 Sét 48
runeforged:holy 5 Thánh 48
enchantmentsplus:lifesteal 3 Life Steal 48
enchantmentsplus:raider 5 Raider 40
enchantmentsplus:endslayer 5 End Slayer 40
enchantmentsplus:cubical 5 Cubical 32
enchantmentsplus:thunderlord 3 Thunder Lord 40
enchantmentsplus:payback 3 Payback 36
enchantmentsplus:frostbite 2 Frostbite 28
enchantmentsplus:toxicstrike 2 Toxic Strike 28
enchantmentsplus:levitation 2 Levitation 28
elkonia:ice_castle/frostbite 2 Frostbite(đền) 28
weaponsexpanded:ends_bane 5 Ender's Bane 40
weaponsexpanded:nethers_scourge 5 Nether Scourge 40
weaponsexpanded:cleaving 3 Cleaving 36
weaponsexpanded:withering 2 Withering(kiếm) 32
weaponsexpanded:frostbite 2 Frostbite(rìu) 28
weaponsexpanded:polluting 2 Polluting 28
weaponsexpanded:leech 1 Leech 24
enderzoology:decay 1 Decay 20
dq:vet_trang 3 Vệt Trăng 52
dq:xe_giap 3 Xé Giáp 52
dq:xuyen_van 2 Xuyên Vân 48"""

XERCA = """xercatools:enchantment_devour 3 Devour 36
xercatools:enchantment_guillotine 1 Guillotine 32
xercatools:enchantment_poison 3 Poison 32
xercatools:enchantment_stealth 3 Stealth 32
xercatools:enchantment_maim 3 Maiming 32
xercatools:enchantment_quake 3 Quake 36
xercatools:enchantment_quick 4 Wieldy 36
xercatools:enchantment_uppercut 3 Uppercut 32
xercatools:enchantment_dashing 2 Dashing 28
xercatools:enchantment_grappling 1 Grappling 28
xercatools:enchantment_gentle_grab 1 Gentle Grab 20
xercatools:enchantment_turbo_grab 2 Turbo 24
xercatools:enchantment_capacity 3 Capacity(bình) 28
xercatools:enchantment_chug 2 Chug 24
xercatools:enchantment_range 2 Range 24"""

GAY = """enchantable_staffs:fireball 2 Fireball 32
enchantable_staffs:draconic_fireball 2 Draconic Fire 40
enchantable_staffs:explosion 5 Explosion 48
enchantable_staffs:wither_skull 1 Wither Skull 36
enchantable_staffs:lightning_bolt 1 Lightning Bolt 32
enchantable_staffs:lightning_circle 1 Lightning Ring 36
enchantable_staffs:ring_of_fire 1 Ring of Fire 36
enchantable_staffs:ring_of_fangs 1 Ring of Fangs 32
enchantable_staffs:flame_breath 1 Flame Breath 32
enchantable_staffs:freeze_breath 1 Freeze Breath 32
enchantable_staffs:dragon_breath 1 Dragon Breath 40
enchantable_staffs:evoker_fangs 1 Evoker Fangs 32
enchantable_staffs:summon_vex 1 Summon Vex 40
enchantable_staffs:necromancy 1 Necromancy 40
enchantable_staffs:summon_skeleton_horse 1 Skeleton Horse 24
enchantable_staffs:bite 1 Bite 24
enchantable_staffs:heal 2 Heal 28
enchantable_staffs:greater_heal 1 Greater Heal 40
enchantable_staffs:area_heal 1 Area Heal 32
enchantable_staffs:healing_ray 1 Healing Ray 32
enchantable_staffs:cleansing 1 Cleansing 24
enchantable_staffs:cure_illness 1 Cure Illness 24
enchantable_staffs:turn_undead 3 Turn Undead 32
enchantable_staffs:conversion 1 Conversion 32
enchantable_staffs:teleport 1 Teleport 32
enchantable_staffs:warp 1 Warp 32
enchantable_staffs:spectral_wings 1 Spectral Wings 48
enchantable_staffs:gills 1 Gills 24
enchantable_staffs:glow 1 Glow 8
enchantable_staffs:create_water 1 Create Water 16
enchantable_staffs:create_lava 1 Create Lava 24
enchantable_staffs:garden_growth 1 Garden Growth 24
enchantable_staffs:weather_alteration 1 Weather Change 24
enchantable_staffs:critical 4 Critical 40
enchantable_staffs:magical_strengthening_staff 4 Magic Strength 44
enchantable_staffs:capacity 3 Capacity(gậy) 32
enchantable_staffs:attunement 3 Attunement 32
enchantable_staffs:thrift 3 Thrift 32
enchantable_staffs:reach 3 Reach 28
enchantable_staffs:elemental_efficiency 2 Element Effic. 32
magicalscepter:insight 3 Insight 32"""

# Phép lấy từ công trình, đền, tháp và vài mod: giá cao hơn (56-64), lời nguyền vẫn 5 như các nguyền khác
DO_HIEM = """moblassos:holding 3 Giữ dây lâu 60
shields:evokering 3 Khiên gọi nanh 60
shields:launching 3 Khiên hất bay 60
shields:lifebound 2 Khiên hút máu 56
nova_structures:antidote 1 Giải độc 56
nova_structures:outreach 4 Tiếp cận xa 60
nova_structures:traveler 3 Lữ khách 60
nova_structures:wax_wings 1 Cánh sáp 56
nova_structures:photosynthesis 1 Quang hợp 56
enderzoology:repellent 4 Xua kẻ đánh 60
nova_structures:hydro_veil 4 Màn che nước 60
nova_structures:swift_soar 3 Bay nhanh 60
nova_structures:conductivity_curse 1 Nguyền dẫn điện 5
nova_structures:ghasted 3 Đạn Ghast 60
nova_structures:gravity 3 Trọng lực 60
nova_structures:power 5 Nỏ mạnh 64"""

VU_KHI_HIEM = """nova_structures:aerials_bane 5 Diệt trên không 64
nova_structures:illagers_bane 5 Diệt Illager 64
nova_structures:spiteful 3 Hiềm khích 60
nova_structures:wither_coated 3 Phủ Wither 60
nova_structures:multishot 1 Bắn ba 56
nova_structures:piercing 4 Tên xuyên thấu 60"""

MENDING = [("minecraft:mending", 1, "Tu sửa", 56)]  # DanLang (quantri) tự nâng giá Mending dưới 48


def _bang(chu):
    ra = []
    for dong in chu.splitlines():
        ma, cap, con = dong.split(" ", 2)
        ten, gia = con.rsplit(" ", 1)
        ra.append((ma if ":" in ma else "minecraft:" + ma, int(cap), ten, int(gia)))
    return ra


# (mã nhóm, tên nhóm, màu sàn trước quầy, danh sách phép)
NHOM_BAC = [("giap", "GIÁP", "light_blue_terracotta", _bang(GIAP)), ("cong_cu", "CÔNG CỤ", "lime_terracotta", _bang(CONG_CU)),
            ("cung_no", "CUNG NỎ", "yellow_terracotta", _bang(CUNG_NO)), ("xerca", "ĐỒ XERCA", "orange_terracotta", _bang(XERCA)),
            ("do_hiem", "ĐỒ HIẾM", "cyan_terracotta", _bang(DO_HIEM))]  # nhóm mới để cuối: nhà chỉ dài thêm về phía đông
NHOM_NAM = [("vu_khi", "VŨ KHÍ", "red_terracotta", _bang(VU_KHI)), ("gay", "GẬY PHÉP", "purple_terracotta", _bang(GAY)),
            ("vk_hiem", "VŨ KHÍ HIẾM", "pink_terracotta", _bang(VU_KHI_HIEM))]
DOI_NGOC = [(("paper", 24), ("emerald", 1)), (("book", 4), ("emerald", 1))]
LA_MA = {1: "I", 2: "II", 3: "III", 4: "IV", 5: "V"}
CHUA_BAN = [("Bậc 2 (boss)", ["Huyết Khế", "Địa Chấn", "Mưa Sao", "Băng Lan", "Vòi Rồng", "Thiên Thạch", "Kỵ Sĩ", "Khiên Hồn",
                              "Tàn Ảnh", "Linh Giác", "Thuận Gió"]),
            ("Bậc 3 (boss)", ["Dịch Ảnh", "Lôi Ấn", "Phượng Hoàng", "Hải Thần", "Niết Bàn", "Cưỡi Gió", "Đạp Vân"])]


def danh_sach():
    """Mọi (id, cấp, tên, giá) được bán."""
    return MENDING + [x for *_, ds in NHOM_BAC + NHOM_NAM for x in ds]


def quay():
    """Danh sách quầy: (phía 'bac'/'nam', chỉ số, mã nhóm, nhãn, màu sàn, loại 'sach'/'ngoc', hàng)."""
    ra = [("bac", 0, "ngoc", "ĐỔI NGỌC", "emerald_block", "ngoc", DOI_NGOC), ("nam", 0, "mending", "TU SỬA", "gold_block", "sach", MENDING)]
    for phia, nhom in (("bac", NHOM_BAC), ("nam", NHOM_NAM)):
        i = 1
        for ma, ten, mau, ds in nhom:
            for k in range(0, len(ds), 4):
                ra.append((phia, i, ma, f"{ten} {k // 4 + 1}", mau, "sach", ds[k:k + 4]))
                i += 1
    return ra


def offers(loai, hang):
    if loai == "ngoc":
        return [trade(mua, ban, toi_da=999999, xp=0, he_so=0.0) for mua, ban in hang]
    return [trade(("emerald", gia), ("enchanted_book", 1, {"minecraft:stored_enchantments": {ma: cap}}), ("book", 1),
                  toi_da=999999, xp=0, he_so=0.0) for ma, cap, _, gia in hang]


# mặt cắt theo z: 0 tường, 1-2 giá sách (đệm sét), 3 dân, 4-5 quầy, 6-10 lối đi, 11-12 quầy, 13 dân, 14-15 giá sách, 16 tường
ZM = 16
X0, RONG = 4, 3  # quầy đầu tiên bắt đầu ở x=4, mỗi quầy: 1 cột trụ + 2 ô
KE, TRU = "bookshelf", "stripped_dark_oak_log[axis=y]"


def may():
    b = Build("nha-sach", author="the-darkness", desc="Nhà sách phù phép: thủ thư bán sẵn, không redstone")
    ds_quay = quay()
    n = max(q[1] for q in ds_quay) + 1
    xt = X0 + n * RONG       # trụ cuối
    xd = xt + 5              # tường đông

    # vỏ nhà: sàn, tường, mái nửa khối đá (quái không sinh, lửa không bén), đèn trên trần
    for x in range(0, xd + 1):
        for z in range(ZM + 1):
            vien = x in (0, xd) or z in (0, ZM)
            b.set((x, 0, z), "stone_bricks" if vien else "polished_andesite")
            den = z == 8 and x % 4 == 2 or z in (6, 10) and x % 6 == 0 and 0 < x < xd
            b.set((x, 6, z), "ochre_froglight[axis=y]" if den else "deepslate_tile_slab[type=bottom]")  # đá: sét đánh cột thu lôi không đốt được mái
            if vien:
                for y in range(1, 6):
                    goc = x in (0, xd) and z in (0, ZM)
                    b.set((x, y, z), "polished_deepslate" if goc else "stone_bricks")
            elif not 6 <= z <= 10:
                for y in range(1, 6):
                    b.set((x, y, z), KE)
    for x in range(1, xd):
        for z in (7, 9):
            b.set((x, 0, z), "polished_deepslate", replace=True)
        b.set((x, 0, 8), "red_wool", replace=True)
    b.set((xd // 2, 7, 8), "lightning_rod[facing=up]")  # hút sét tự nhiên lên mái, xa dân

    # các quầy
    dem = {}
    for phia, i, ma, nhan, mau, loai, hang in ds_quay:
        bac = phia == "bac"
        x = X0 + i * RONG
        zd, zq1, zq2, zl = (3, 4, 5, 6) if bac else (13, 12, 11, 10)  # dân, quầy trong, quầy ngoài, mép lối đi
        huong = "south" if bac else "north"
        for cot in (x, x + RONG):  # trụ hai bên
            for y in range(1, 6):
                b.set((cot, y, zq2), TRU, replace=True)
        for o in (x + 1, x + 2):
            b.set((o, 0, zl), mau, replace=True)
            for y in (1, 2):  # chỗ dân đứng
                del b.o[(o, y, zd)]
                b.reserve((o, y, zd), (o, y, zd), "chỗ dân đứng")
            b.set((o, 3, zd), "ochre_froglight[axis=y]", replace=True)
            for z, chat in ((zq1, "spruce_planks"), (zq2, "stripped_spruce_log[axis=x]")):
                del b.o[(o, 1, z)], b.o[(o, 2, z)]
                b.set((o, 1, z), chat)
                b.set((o, 3, z), "dark_oak_planks", replace=True)
        dem[ma] = dem.get(ma, 0) + 1
        ten_nhom = nhan.rsplit(" ", 1)[0] if nhan[-1].isdigit() else nhan
        b.sign((x + 1, 4, zl), ["", ten_nhom, f"quầy {dem[ma]}" if nhan[-1].isdigit() else "", ""], huong=huong, glow=True, mau="yellow")
        if loai == "ngoc":
            b.sign((x + 1, 3, zl), ["ĐỔI NGỌC", "24 giấy", "= 1 ngọc", ""], huong=huong)
            b.sign((x + 2, 3, zl), ["ĐỔI NGỌC", "4 sách thường", "= 1 ngọc", ""], huong=huong)
        elif ma == "mending":
            b.sign((x + 1, 3, zl), ["★ TU SỬA ★", "Mending I", "56 ngọc", "+ 1 sách"], huong=huong, glow=True, mau="lime")
            b.sign((x + 2, 3, zl), ["★ TU SỬA ★", "đồ tự lành", "bằng kinh", "nghiệm"], huong=huong, glow=True, mau="lime")
        else:
            for k in (0, 2):  # hai phép một biển: tên + cấp, giá
                dong = []
                for _, cap, ten, gia in hang[k:k + 2]:
                    gt = f"cấp {LA_MA[cap]} · {gia} ngọc"
                    dong += [ten, gt if len(gt) <= 15 else f"{LA_MA[cap]} · {gia} ngọc"]
                if dong:
                    b.sign((x + 1 + k // 2, 3, zl), dong, huong=huong)
        zthuc = zd + (0.7 if bac else 0.3)  # sát quầy để đứng sát quầy là với tới, mà vẫn xa hơn tầm bê của Carry On
        b.villager((float(x + 2), 1.0, zthuc), "librarian", level=5, noai=True, rot=0 if bac else 180,
                   biome=("plains", "desert", "savanna", "taiga", "snow", "jungle", "swamp")[i % 7], offers=offers(loai, hang), name=nhan)
        b.ent[-1]["nbt"].update(Invulnerable=Byte(1), Silent=Byte(1), Tags=["dq_nhasach"])  # thẻ để admin dọn đúng dân của nhà này

    # cửa vào phía tây: 2 cửa sắt + nút (quái không bấm được nút, zombie không phá được cửa sắt)
    for z, banle in ((7, "left"), (8, "right")):
        for y, nua in ((1, "lower"), (2, "upper")):
            del b.o[(0, y, z)]
            b.set((0, y, z), f"iron_door[facing=east,half={nua},hinge={banle},open=false,powered=false]")
    for z in (6, 9):
        b.set((-1, 2, z), "stone_button[face=wall,facing=west,powered=false]")
        b.set((1, 2, z), "stone_button[face=wall,facing=east,powered=false]")
    b.sign((-1, 3, 7), ["", "NHÀ SÁCH", "PHÙ PHÉP", "bấm nút để vào"], huong="west", glow=True, mau="yellow")
    b.sign((-1, 3, 8), ["Bán đủ phép", "trừ phép boss", "Đổi giấy/sách", "lấy ngọc"], huong="west")

    # sảnh chờ: biển hướng dẫn hai bên (ô (1,2,6) và (1,2,10) đã là nút bấm)
    for (x, y), chu in zip(((2, 3), (2, 2), (3, 3), (3, 2)), (
            ["CÁCH MUA", "Đứng SÁT quầy", "bấm chuột phải", "vào thủ thư"],
            ["MỖI CUỐN TỐN", "ngọc + 1 sách", "thường (tự chế", "giấy + da)"],
            ["DÃY TRÁI:", "giáp, công cụ,", "cung nỏ, Xerca,", "cuối: đồ hiếm"],
            ["◄ QUẦY ĐẦU", "bên trái:", "ĐỔI giấy/sách", "lấy ngọc"])):
        b.sign((x, y, 6), chu, huong="south")
    for (x, y), chu in zip(((2, 3), (2, 2), (3, 3), (3, 2)), (
            ["KHÔNG HẾT HÀNG", "giá không đổi,", "mua bao nhiêu", "cũng được"],
            ["GHÉP SÁCH", "bằng đe. Sách", "đã ở sẵn cấp", "cao nhất"],
            ["DÃY PHẢI:", "vũ khí, gậy,", "cuối: vũ khí", "hiếm"],
            ["QUẦY ĐẦU ►", "bên phải:", "★ TU SỬA ★", "(Mending)"])):
        b.sign((x, y, 10), chu, huong="north")

    # cuối nhà: bảng phép không bán
    xb = xd - 1
    b.sign((xb, 4, 8), ["KHÔNG BÁN Ở ĐÂY", "phép dq bậc 2", "và bậc 3:", "LẤY TỪ BOSS"], huong="west", glow=True, mau="red")
    cho = [(3, 6), (3, 7), (3, 8), (3, 9), (3, 10), (2, 6), (2, 7), (2, 8), (2, 9), (2, 10)]
    trang = []
    for tieu_de, ten_ds in CHUA_BAN:
        for k in range(0, len(ten_ds), 3):
            trang.append([tieu_de, *ten_ds[k:k + 3]])
    trang.append(["Magical", "Strengthening:", "gậy tự phù,", "không có sách"])  # phép tạm của gậy, ép từ sách thì mod gỡ ngay
    assert len(trang) <= len(cho)
    for (y, z), chu in zip(cho, trang):
        b.sign((xb, y, z), chu, huong="west")
    for z in (6, 10):
        b.set((xb, 1, z), "potted_azalea_bush")
    for z in (6, 10):
        b.set((1, 1, z), "potted_flowering_azalea_bush")
    return b


def thong_tin(b):
    lo, _ = b.bbox()
    doi = lambda p: [p[i] - lo[i] for i in range(3)]
    n_dan = len(b.ent)
    n_phep = len({x[0] for x in danh_sach()})
    return {"ten": "sach", "chieu": "overworld", "kichThuoc": list(b.size()), "choDung": doi((2, 1, 8)), "congTac": None, "kho": None,
            "yeuCauCho": (f"Thế giới thường, khoảng trống {'x'.join(map(str, b.size()))} (đông-tây x cao x bắc-nam), máy tự dọn khi dán. "
                          "Sàn là lớp dưới cùng: đặt góc thấp nhất thấp hơn mặt đất 1 khối để sàn ngang mặt đất, cửa quay về hướng tây. "
                          "Không cần nước, redstone hay người treo máy; nên đặt trong vùng Căn cứ."),
            "nangSuat": f"Bán {n_phep} phù phép ở cấp cao nhất (đủ mọi phép, trừ phép boss). Mua bao nhiêu cũng được, giá không đổi.",
            "msptThem": None,
            "cachDung": ("1) Bấm nút đá cạnh cửa sắt phía tây để vào. 2) Quầy đầu bên trái đổi 24 giấy = 1 ngọc, 4 sách thường = 1 ngọc; "
                         "quầy đầu bên phải bán Tu sửa (Mending). 3) Đứng sát quầy, bấm chuột phải vào thủ thư, mỗi cuốn tốn ngọc + 1 sách thường. "
                         "4) Dãy trái: giáp, công cụ, cung nỏ, đồ Xerca, cuối dãy là đồ hiếm; dãy phải: vũ khí, gậy phép, cuối dãy là vũ khí hiếm; "
                         "biển trên mỗi quầy ghi tên, cấp, giá. "
                         "5) Phép dq bậc 2, 3 lấy từ boss (bảng cuối nhà). Admin dán: chép sach.nbt vào world/generated/thu/structure/, "
                         "chạy /place template thu:sach <x> <y> <z> đúng MỘT lần (chạy hai lần sẽ nhân đôi dân làng).")}


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    ra = Path(__file__).resolve().parent / "ra"
    b = may()
    ma = [x[0] for x in danh_sach()]
    assert len(ma) == len(set(ma)), "trùng phép"
    print(b.stats(), "| phép:", len(ma), "| quầy:", len(quay()))
    print("cảnh báo:", b.check() or "không")
    b.litematic(ra / "sach.litematic")
    b.structure(ra / "sach.nbt")
    cu = json.loads((ra / "sach.json").read_text(encoding="utf-8")) if (ra / "sach.json").exists() else {}
    tt = thong_tin(b)
    tt["msptThem"] = cu.get("msptThem")  # số đo tay ghi thẳng vào sach.json, dựng lại không mất
    (ra / "sach.json").write_text(json.dumps(tt, ensure_ascii=False, indent=1), encoding="utf-8")
