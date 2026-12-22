package dqboss;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

/** Mười hai boss: chỉ số, dáng vẻ, chiêu, nơi gặp, lễ vật, lời thoại. Xếp từ dễ tới khó. */
enum LoaiBoss {
	MOC_TINH("moc_tinh", "Mộc Tinh Cổ Thụ", 300, 6, 9, 0.27, 2, Kieu.BO, 0x7CB342, BossBarColor.GREEN, EntityTypes.BOGGED, b -> {
		b.soGd = 2;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, mon(Items.FLOWERING_AZALEA));
			mac(m, EquipmentSlot.CHEST, nhuom(Items.LEATHER_CHESTPLATE, 0x4E7A27, r, TrimMaterials.EMERALD, TrimPatterns.WILD));
			mac(m, EquipmentSlot.LEGS, nhuom(Items.LEATHER_LEGGINGS, 0x5D4037, r, TrimMaterials.EMERALD, TrimPatterns.WILD));
			mac(m, EquipmentSlot.MAINHAND, mon(Items.WOODEN_AXE));
		};
		b.trangSuc = List.of(new TrangSuc("azalea_leaves", 0.75, -0.2, 0.45), new TrangSuc("moss_block", 0.75, -0.2, 0.3), new TrangSuc("azalea_leaves", 0.75, -0.2, 0.45), new TrangSuc("oxeye_daisy", 0.75, -0.1, 0.5));
		b.chieu = List.of(Chieu.dung("Rễ Trói", 1, BoChieu::reTroi), Chieu.dung("Mưa Gai", 1, BoChieu::muaGai), Chieu.di("Bào Tử Độc", 1, BoChieu::baoTu), Chieu.dung("Mầm Sống", 2, BoChieu::mamSong));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.SPORE_BLOSSOM_AIR, 12);
		b.tiengGam = SoundEvents.CREAKING_ACTIVATE;
		b.loi = new String[] {"Ai cho ngươi chặt cây mà không trồng lại?", "Rễ ta còn sâu hơn nợ của ngươi!", "Trồng... lại... rừng..."};
		b.noi = DiaDiem.Noi.RUNG;
		b.camTay = Items.GOLDEN_APPLE;
		b.leVat = List.of(new LeVat(Items.BONE_MEAL, 32), new LeVat(Items.GLOW_BERRIES, 8));
		b.meo = "Vòng xanh dưới chân là rễ sắp trồi. Thấy mầm cây nối tia xanh với boss thì chặt mầm trước, không thì nó hồi máu hoài.";
	}),
	THO_MO("tho_mo", "Thợ Mỏ Quên Lãng", 350, 8, 9, 0.29, 1.35, Kieu.BO, 0xFFB300, BossBarColor.YELLOW, EntityTypes.ZOMBIE, b -> {
		b.soGd = 2;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, trim(Items.COPPER_HELMET, r, TrimMaterials.GOLD, TrimPatterns.SENTRY));
			mac(m, EquipmentSlot.CHEST, nhuom(Items.LEATHER_CHESTPLATE, 0xC77B1E, r, TrimMaterials.IRON, TrimPatterns.HOST));
			mac(m, EquipmentSlot.LEGS, nhuom(Items.LEATHER_LEGGINGS, 0x3A4A5C, r, TrimMaterials.IRON, TrimPatterns.HOST));
			mac(m, EquipmentSlot.FEET, mon(Items.IRON_BOOTS));
			mac(m, EquipmentSlot.MAINHAND, mon(Items.IRON_PICKAXE));
			mac(m, EquipmentSlot.OFFHAND, mon(Items.LANTERN));
		};
		b.trangSuc = List.of(new TrangSuc("lantern", 0.8, -0.4, 0.45), new TrangSuc("lantern", 0.8, -0.4, 0.45));
		b.chieu = List.of(Chieu.di("Ném Thuốc Nổ", 1, BoChieu::nemThuocNo), Chieu.di("Sập Hầm", 1, BoChieu::sapHam), Chieu.dung("Đào Ngầm", 1, BoChieu::daoNgam), Chieu.dung("Tắt Đèn", 2, BoChieu::tatDen));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.ASH, 10);
		b.tiengGam = SoundEvents.ZOMBIE_VILLAGER_CURE;
		b.loi = new String[] {"Ca đêm của ta kéo dài... một trăm năm rồi. Ngươi tới thay ca hả?", "Tắt đèn! Tiết kiệm điện!", "Cuối cùng... cũng được... tan ca."};
		b.noi = DiaDiem.Noi.HANG;
		b.camTay = Items.COMPASS;
		b.leVat = List.of(new LeVat(Items.TNT, 8), new LeVat(Items.COAL, 16));
		b.meo = "Khi nó lặn xuống đất, cứ chạy vòng vòng: vệt đất dừng ở đâu là nó trồi lên ở đó.";
	}),
	PHARAOH("pharaoh", "Pharaoh Cát Lún", 450, 10, 10, 0.27, 1.6, Kieu.BO, 0xFFC107, BossBarColor.YELLOW, EntityTypes.HUSK, b -> {
		b.soGd = 2;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, trim(Items.GOLDEN_HELMET, r, TrimMaterials.LAPIS, TrimPatterns.DUNE));
			mac(m, EquipmentSlot.CHEST, trim(Items.GOLDEN_CHESTPLATE, r, TrimMaterials.LAPIS, TrimPatterns.DUNE));
			mac(m, EquipmentSlot.LEGS, nhuom(Items.LEATHER_LEGGINGS, 0xE8D9B0, r, TrimMaterials.GOLD, TrimPatterns.DUNE));
			mac(m, EquipmentSlot.MAINHAND, mon(Items.GOLDEN_SPEAR));
		};
		b.trangSuc = nhieu(6, new TrangSuc("gold_block", 0.7, 0.15, 0.2));
		b.chieu = List.of(Chieu.di("Lốc Cát", 1, BoChieu::locCat), Chieu.dung("Cát Lún", 1, BoChieu::catLun), Chieu.di("Lời Nguyền Xác Ướp", 1, BoChieu::loiNguyen), Chieu.dung("Vệ Binh Lăng Mộ", 2, BoChieu::veBinhMo), Chieu.dung("Đao Mặt Trời", 2, BoChieu::daoMatTroi));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.WAX_ON, 14);
		b.tiengGam = SoundEvents.HUSK_CONVERTED_TO_ZOMBIE;
		b.loi = new String[] {"Bốn nghìn năm mới ngủ ngon được một giấc... và ngươi đánh thức ta?", "Vệ binh! Có kẻ quên mua vé tham quan!", "Lấp cát lại... giùm ta..."};
		b.noi = DiaDiem.Noi.SA_MAC;
		b.camTay = Items.GOLDEN_CARROT;
		b.leVat = List.of(new LeVat(Items.GOLD_INGOT, 8), new LeVat(Items.ROTTEN_FLESH, 16));
		b.meo = "Dính lời nguyền thì chạy ra xa đồng đội, đợi vòng tím khoá lại rồi hãy né. Cát lún thì chạy ngược ra ngoài.";
	}),
	TUONG_QUAN("tuong_quan", "Tướng Quân Không Đầu", 500, 12, 11, 0.31, 1.6, Kieu.BO, 0x40C4FF, BossBarColor.BLUE, EntityTypes.WITHER_SKELETON, b -> {
		b.soGd = 3;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, mon(Items.JACK_O_LANTERN));
			mac(m, EquipmentSlot.CHEST, trim(Items.IRON_CHESTPLATE, r, TrimMaterials.DIAMOND, TrimPatterns.VEX));
			mac(m, EquipmentSlot.LEGS, trim(Items.IRON_LEGGINGS, r, TrimMaterials.DIAMOND, TrimPatterns.VEX));
			mac(m, EquipmentSlot.FEET, trim(Items.IRON_BOOTS, r, TrimMaterials.DIAMOND, TrimPatterns.VEX));
			mac(m, EquipmentSlot.MAINHAND, bong(Items.IRON_SWORD));
		};
		b.trangSuc = nhieu(3, new TrangSuc("soul_lantern", 1.0, -0.6, 0.5));
		b.chieu = List.of(Chieu.dung("Ném Đầu", 1, BoChieu::nemDau), Chieu.dung("Xung Phong", 1, BoChieu::xungPhong), Chieu.di("Phong Ba Trảm", 1, BoChieu::phongBaTram), Chieu.dung("Âm Binh", 2, BoChieu::amBinh), Chieu.dung("Lệnh Xử Trảm", 3, BoChieu::xuTram));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.SOUL_FIRE_FLAME, 10);
		b.tiengGam = SoundEvents.RAID_HORN.value();
		b.loi = new String[] {"Có ai thấy cái đầu của ta đâu không? Thôi, lấy tạm đầu ngươi vậy.", "Toàn quân! À quên... quân ta cũng mất đầu hết rồi.", "Ta tuyên án: xử trảm! Ngươi thử cho biết cảm giác!", "Mất đầu đã đành... giờ mất luôn cả mặt..."};
		b.noi = DiaDiem.Noi.DEM;
		b.camTay = Items.PUMPKIN_PIE;
		b.leVat = List.of(new LeVat(Items.JACK_O_LANTERN, 1), new LeVat(Items.IRON_INGOT, 8));
		b.meo = "Cái đầu bay đuổi theo bạn, dụ nó đâm vào thân cây hay vách đá là nổ mất. Chỉ xuất hiện khi trời tối.";
	}),
	HEO_VUONG("heo_vuong", "Heo Vương Cuồng Nộ", 650, 12, 13, 0.3, 2, Kieu.BO, 0xFF7043, BossBarColor.RED, EntityTypes.HOGLIN, b -> {
		b.soGd = 2;
		b.phatSo4 = true;
		b.trangSuc = nhieu(5, new TrangSuc("gold_block", 0.55, 0.1, 0.25));
		b.chieu = List.of(Chieu.dung("Húc Điên Cuồng", 1, BoChieu::huc), Chieu.dung("Giậm Đất", 1, BoChieu::giamDat), Chieu.dung("Gầm Thét", 1, BoChieu::gamThet), Chieu.di("Dung Nham Tràn", 2, BoChieu::lanDungNham), Chieu.dung("Đại Địa Chấn", 2, BoChieu::daiDiaChan));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.CRIMSON_SPORE, 6);
		b.tiengGam = SoundEvents.HOGLIN_ANGRY;
		b.loi = new String[] {"Ngươi dám ăn thịt heo nướng trước mặt ta?!", "Giờ ta nóng thật rồi đấy. Nóng như cái lò ngươi hay nướng họ hàng ta!", "Đừng... nướng... ta... quá... lửa..."};
		b.noi = DiaDiem.Noi.RUNG_DO;
		b.camTay = Items.COOKED_PORKCHOP;
		b.leVat = List.of(new LeVat(Items.CRIMSON_FUNGUS, 16), new LeVat(Items.GOLD_INGOT, 8));
		b.meo = "Đứng trước vách đá rồi né sang bên khi nó húc: đâm vào tường là nó choáng, lúc đó đánh đau thêm một nửa. Sóng đất thì nhảy qua.";
	}),
	BANG_VUONG("bang_vuong", "Băng Vương Tuyết Vực", 700, 12, 12, 0.28, 1.9, Kieu.BO, 0x4FC3F7, BossBarColor.BLUE, EntityTypes.FROSTBITE, b -> {
		b.soGd = 3;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.CHEST, trim(Items.DIAMOND_CHESTPLATE, r, TrimMaterials.QUARTZ, TrimPatterns.SPIRE));
			mac(m, EquipmentSlot.LEGS, nhuom(Items.LEATHER_LEGGINGS, 0xD6F1FF, r, TrimMaterials.DIAMOND, TrimPatterns.SPIRE));
			mac(m, EquipmentSlot.MAINHAND, bong(Items.DIAMOND_SWORD));
		};
		b.trangSuc = nhieu(6, new TrangSuc("blue_ice", 0.65, 0.1, 0.28));
		b.chieu = List.of(Chieu.dung("Bão Tuyết", 1, BoChieu::baoTuyet), Chieu.dung("Cọc Băng", 1, BoChieu::cocBang), Chieu.dung("Ném Cầu Băng", 1, BoChieu::cauBang), Chieu.di("Đóng Băng", 2, BoChieu::dongBang), Chieu.dung("Quân Tuyết", 3, BoChieu::quanTuyet));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.SNOWFLAKE, 5);
		b.tiengGam = SoundEvents.PLAYER_HURT_FREEZE;
		b.loi = new String[] {"Quên mặc áo ấm à? Lỗi của ngươi đấy.", "Âm hai mươi độ mà gọi là lạnh? Để ta chỉnh máy lạnh xuống thêm.", "Quân tuyết đâu! Nặn chậm quá, ra trận luôn đi!", "Ta... tan chảy... vì ngươi mất rồi."};
		b.noi = DiaDiem.Noi.TUYET;
		b.camTay = Items.SNOWBALL;
		b.leVat = List.of(new LeVat(Items.BLUE_ICE, 8), new LeVat(Items.DIAMOND, 4));
		b.meo = "Nghe chuông báo bão tuyết là phải chạy ngay vào vòng lửa cam, đứng trong đó còn hết cả lạnh cóng.";
	}),
	LOI_DIEU("loi_dieu", "Lôi Vũ Thiên Điểu", 750, 8, 11, 0.3, 4, Kieu.BAY, 0xFFEE58, BossBarColor.YELLOW, EntityTypes.PHANTOM, b -> {
		b.soGd = 3;
		b.chieu = List.of(Chieu.di("Thiên Lôi", 1, BoChieu::thienLoi), Chieu.dung("Bổ Nhào", 1, BoChieu::boNhao), Chieu.dung("Cuồng Phong", 1, BoChieu::cuongPhong), Chieu.di("Lưới Điện", 2, BoChieu::luoiDien), Chieu.di("Mắt Bão", 3, BoChieu::matBao));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.ELECTRIC_SPARK, 3);
		b.tiengGam = SoundEvents.ENDER_DRAGON_GROWL;
		b.loi = new String[] {"Trời đánh tránh bữa ăn. May cho ngươi, giờ này không phải bữa ăn!", "Dự báo thời tiết: chỗ ngươi đứng có sét, xác suất một trăm phần trăm.", "Vào mắt bão mà trốn đi, bé con!", "Gió... ngừng... rồi..."};
		b.noi = DiaDiem.Noi.GIONG;
		b.camTay = Items.FEATHER;
		b.leVat = List.of(new LeVat(Items.LIGHTNING_ROD.weathering().unaffected(), 4), new LeVat(Items.PHANTOM_MEMBRANE, 4));
		b.meo = "Né cú bổ nhào xong là nó cắm đầu xuống đất, xông vào chém ngay. Cuồng Phong tới thì ngồi thụp xuống (Shift).";
	}),
	HAI_VUONG("hai_vuong", "Hải Vương Đáy Vực", 850, 12, 13, 0.3, 2, Kieu.BOI, 0x26C6DA, BossBarColor.BLUE, EntityTypes.DROWNED, b -> {
		b.soGd = 3;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, trim(Items.GOLDEN_HELMET, r, TrimMaterials.DIAMOND, TrimPatterns.TIDE));
			mac(m, EquipmentSlot.CHEST, trim(Items.DIAMOND_CHESTPLATE, r, TrimMaterials.GOLD, TrimPatterns.COAST));
			mac(m, EquipmentSlot.LEGS, trim(Items.DIAMOND_LEGGINGS, r, TrimMaterials.GOLD, TrimPatterns.COAST));
			mac(m, EquipmentSlot.MAINHAND, bong(Items.TRIDENT));
		};
		b.trangSuc = nhieu(4, new TrangSuc("sea_lantern", 1.3, -0.9, 0.35));
		b.chieu = List.of(Chieu.dung("Lao Đinh Ba", 1, BoChieu::laoDinhBa), Chieu.dung("Xoáy Nước", 1, BoChieu::xoayNuoc), Chieu.dung("Thuỷ Áp", 1, BoChieu::thuyAp), Chieu.dung("Cận Vệ San Hô", 2, BoChieu::canVeSanHo), Chieu.dung("Kình Nộ", 3, BoChieu::kinhNo));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.NAUTILUS, 5);
		b.khiTrung = p -> p.setAirSupply(Math.min(p.getMaxAirSupply(), p.getAirSupply() + 40));
		b.tiengGam = SoundEvents.ELDER_GUARDIAN_CURSE;
		b.loi = new String[] {"Bơi xuống tận đây mà không mang phao? Can đảm đấy.", "San hô! Ra tiễn khách!", "Cả đại dương này là phòng tắm của ta. NGƯƠI VÀO KHÔNG GÕ CỬA!", "Nhớ... tắt vòi nước... giùm ta..."};
		b.noi = DiaDiem.Noi.DAY_BIEN;
		b.camTay = Items.NAUTILUS_SHELL;
		b.leVat = List.of(new LeVat(Items.PRISMARINE_CRYSTALS, 16), new LeVat(Items.DIAMOND, 4));
		b.meo = "Đánh trúng boss là bạn được thêm hơi thở. Thuỷ Áp tới thì chui vào bong bóng khí, vào đó thở đầy phổi luôn.";
	}),
	THACH_VE("thach_ve", "Thạch Vệ Tháp Cổ", 1000, 16, 17, 0.27, 1.6, Kieu.BO, 0xCE93D8, BossBarColor.PINK, EntityTypes.IRON_GOLEM, b -> {
		b.soGd = 3;
		b.phatSo4 = true;
		b.nhipChem = 30;
		b.trangSuc = List.of(new TrangSuc("amethyst_cluster", 2.1, -2.4, 0.9), new TrangSuc("purpur_pillar", 2.1, -1.8, 0.45), new TrangSuc("amethyst_cluster", 2.1, -2.4, 0.9), new TrangSuc("purpur_pillar", 2.1, -1.8, 0.45), new TrangSuc("amethyst_cluster", 2.1, -2.4, 0.9), new TrangSuc("purpur_pillar", 2.1, -1.8, 0.45));
		b.chieu = List.of(Chieu.dung("Chấn Địa", 1, BoChieu::chanDia), Chieu.di("Mưa Tinh Thể", 1, BoChieu::muaTinhThe), Chieu.di("Khiên Phản Chiếu", 1, BoChieu::khienPhan), Chieu.dung("Quang Trụ", 2, BoChieu::quangTru), Chieu.dung("Ném Tháp", 3, BoChieu::nemDa));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.END_ROD, 8);
		b.tiengGam = SoundEvents.IRON_GOLEM_DAMAGE;
		b.loi = new String[] {"PHÁT HIỆN KẺ LẠ. MỤC ĐÍCH: TRỘM CÁNH CỨNG. KẾT LUẬN: ĐẬP.", "NÂNG CẤP PHẦN MỀM... HOÀN TẤT. ĐẬP MẠNH HƠN.", "PIN CÒN 33%. CHUYỂN SANG CHẾ ĐỘ NÉM CẢ TÒA NHÀ.", "LỖI... HỆ THỐNG... CẢM ƠN... ĐÃ... GHÉ... THĂM..."};
		b.noi = DiaDiem.Noi.END_NGOAI;
		b.camTay = Items.POPPED_CHORUS_FRUIT;
		b.leVat = List.of(new LeVat(Items.PURPUR_BLOCK, 32), new LeVat(Items.ENDER_PEARL, 4));
		b.meo = "Thấy vòng sáng trắng quanh thân thì dừng tay ngay, đánh lúc đó là đau mình. Sóng đất nhảy qua, ba lần liền.";
	}),
	NUOT_SANG("nuot_sang", "Kẻ Nuốt Ánh Sáng", 1200, 14, 19, 0.29, 1.25, Kieu.BO, 0x1DE9B6, BossBarColor.GREEN, EntityTypes.WARDEN, b -> {
		b.soGd = 3;
		b.toi = true;
		b.phatSo4 = true;
		b.nhipChem = 28;
		b.trangSuc = nhieu(4, new TrangSuc("sculk_shrieker", 1.5, -1.4, 0.5));
		b.chieu = List.of(Chieu.dung("Sóng Âm Huỷ Diệt", 1, BoChieu::songAm), Chieu.dung("Tiếng Thét Câm", 1, BoChieu::thetCam), Chieu.dung("Nuốt Sáng", 1, BoChieu::nuotSang), Chieu.dung("Xúc Tu Sculk", 2, BoChieu::xucTu), Chieu.dung("Vực Thẳm", 3, BoChieu::vucTham));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.SCULK_SOUL, 8);
		b.tiengGam = SoundEvents.WARDEN_ROAR;
		b.loi = new String[] {"Suỵt... Nhà ta đang ngủ. Cả nhà ta... là bóng tối.", "Ngươi thở to quá đấy.", "Đuốc của ngươi có vị cay. Cho ta thêm!", "Sáng... quá..."};
		b.noi = DiaDiem.Noi.HANG_SAU;
		b.camTay = Items.ECHO_SHARD;
		b.leVat = List.of(new LeVat(Items.SCULK, 8), new LeVat(Items.DIAMOND, 4));
		b.meo = "Nghe tim đập nhanh dần là phải đứng im re, nhúc nhích là ăn đòn. Nó biến mất thì nó sắp hiện sau lưng bạn.";
	}),
	DIEM_VUONG("diem_vuong", "Diêm Vương Hoả Ngục", 1300, 16, 20, 0.29, 2.2, Kieu.BO, 0xFF3D00, BossBarColor.RED, EntityTypes.WITHER_SKELETON, b -> {
		b.soGd = 3;
		b.toi = true;
		b.nhipChem = 28;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, trim(Items.NETHERITE_HELMET, r, TrimMaterials.GOLD, TrimPatterns.SILENCE));
			mac(m, EquipmentSlot.CHEST, trim(Items.NETHERITE_CHESTPLATE, r, TrimMaterials.REDSTONE, TrimPatterns.SILENCE));
			mac(m, EquipmentSlot.LEGS, trim(Items.NETHERITE_LEGGINGS, r, TrimMaterials.GOLD, TrimPatterns.RIB));
			mac(m, EquipmentSlot.FEET, trim(Items.NETHERITE_BOOTS, r, TrimMaterials.REDSTONE, TrimPatterns.RIB));
			mac(m, EquipmentSlot.MAINHAND, bong(Items.NETHERITE_AXE));
		};
		b.trangSuc = nhieu(8, new TrangSuc("magma_block", 0.8, 0.2, 0.25));
		b.chieu = List.of(Chieu.di("Cột Lửa Địa Ngục", 1, BoChieu::cotLua), Chieu.dung("Xích Linh Hồn", 1, BoChieu::xichHon), Chieu.dung("Phán Xét", 1, BoChieu::phanXet), Chieu.di("Thiên Thạch", 2, BoChieu::thienThach), Chieu.dung("Phán Quan", 3, BoChieu::phanQuan));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.FLAME, 4);
		b.tiengGam = SoundEvents.WITHER_SPAWN;
		b.loi = new String[] {"Sổ sinh tử ghi tên ngươi hôm nay. Chữ hơi xấu nhưng đúng là tên ngươi.", "Muốn khiếu nại à? Quầy lễ tân ở tầng dưới. Dưới nữa. Dưới nữa...", "Phán quan! Mang con dấu to nhất ra đây!", "Thôi được... ta gạch tên ngươi... lần này thôi nhé..."};
		b.noi = DiaDiem.Noi.NETHER;
		b.camTay = Items.BLAZE_ROD;
		b.leVat = List.of(new LeVat(Items.WITHER_SKELETON_SKULL, 1), new LeVat(Items.MAGMA_CREAM, 16));
		b.meo = "Cột lửa nhắm vào chỗ bạn đang đứng nên cứ chạy đều một hướng. Bị xích kéo lại thì bật ra ngay, nó chém quanh mình sau một giây. Hạ hai phán quan trước rồi mới đánh được boss.";
	}),
	HU_KHONG("hu_khong", "Chúa Tể Hư Không", 1500, 14, 21, 0.32, 1.7, Kieu.BO, 0x7C4DFF, BossBarColor.PURPLE, EntityTypes.ENDERMAN, b -> {
		b.soGd = 3;
		b.toi = true;
		b.nhipChem = 28;
		b.trangSuc = nhieu(6, new TrangSuc("crying_obsidian", 1.4, -1.2, 0.4));
		b.chieu = List.of(Chieu.dung("Hố Đen", 1, BoChieu::hoDen), Chieu.di("Xé Không Gian", 1, BoChieu::xeKhong), Chieu.di("Đảo Trọng Lực", 1, BoChieu::daoTrongLuc), Chieu.dung("Phân Thân", 2, BoChieu::phanThan), Chieu.di("Sụp Đổ", 3, BoChieu::supDo));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.REVERSE_PORTAL, 2);
		b.tiengGam = SoundEvents.ENDER_DRAGON_GROWL;
		b.loi = new String[] {"Ngươi nhìn vào hư không. Hư không nhìn lại ngươi, và thấy ngươi hơi lùn.", "Một ta chưa đủ? Vậy thì bốn ta.", "Thế giới này sập tới nơi rồi mà ngươi còn cầm kiếm nhỏ xíu đó à?", "Hẹn gặp lại... ở một vũ trụ... mà ta thắng..."};
		b.noi = DiaDiem.Noi.END_NGOAI;
		b.camTay = Items.ENDER_EYE;
		b.leVat = List.of(new LeVat(Items.SHULKER_SHELL, 4), new LeVat(Items.END_CRYSTAL, 1));
		b.meo = "Phân thân: đánh con giả thì nó nổ, trúng con thật thì cả bọn tan và boss khựng lại. Vòng sáng trắng lúc Sụp Đổ biết trôi, nhớ đi theo.";
	});

	enum Kieu { BO, BAY, BOI }

	/** Khối bay quanh thân: cách trục, cao so với đỉnh đầu, cỡ. */
	record TrangSuc(String khoi, double lech, double cao, double co) {}

	record LeVat(Item mon, int so) {}

	final String ma;
	final String ten;
	final double mau;
	final double giap;
	final double chem;
	final double tocDo;
	final double co;
	final Kieu kieu;
	final int rgb;
	final BossBarColor mauThanh;
	final EntityType<? extends Mob> than;

	boolean toi;
	boolean phatSo4;
	int soGd = 3;
	int nghi = 60;
	int nhipChem = 24;
	BiConsumer<Mob, RegistryAccess> mac = (m, r) -> {};
	List<TrangSuc> trangSuc = List.of();
	List<Chieu> chieu = List.of();
	String[] loi = {};
	SoundEvent tiengGam = SoundEvents.RAVAGER_ROAR;
	@Nullable Consumer<Tran> nen;
	@Nullable Consumer<ServerPlayer> khiTrung;
	DiaDiem.Noi noi = DiaDiem.Noi.HANG;
	Item camTay = Items.STICK;
	List<LeVat> leVat = List.of();
	String meo = "";

	LoaiBoss(String ma, String ten, double mau, double giap, double chem, double tocDo, double co, Kieu kieu, int rgb, BossBarColor mauThanh, EntityType<? extends Mob> than, Consumer<LoaiBoss> them) {
		this.ma = ma;
		this.ten = ten;
		this.mau = mau;
		this.giap = giap;
		this.chem = chem;
		this.tocDo = tocDo;
		this.co = co;
		this.kieu = kieu;
		this.rgb = rgb;
		this.mauThanh = mauThanh;
		this.than = than;
		them.accept(this);
	}

	/** Bốn con cuối cho sách bậc 3. */
	boolean cuoi() {
		return ordinal() >= THACH_VE.ordinal();
	}

	/** Tỷ lệ máu kết thúc giai đoạn gd. */
	float nguong(int gd) {
		return 1 - (float) gd / soGd;
	}

	/** Hồi máu không vượt quá mức này, để không quay lại giai đoạn cũ. */
	float tranHoi(int gd) {
		return gd <= 1 ? 1 : nguong(gd - 1);
	}

	static @Nullable LoaiBoss theoMa(String ma) {
		for (LoaiBoss l : values()) if (l.ma.equals(ma)) return l;
		return null;
	}

	// ---------- Trang bị cho đẹp (chỉ số lấy từ bảng trên, không lấy từ đồ) ----------
	private static ItemStack mon(ItemLike i) {
		ItemStack s = new ItemStack(i);
		s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		s.remove(DataComponents.ATTRIBUTE_MODIFIERS);
		return s;
	}

	private static ItemStack bong(ItemLike i) {
		ItemStack s = mon(i);
		s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return s;
	}

	private static ItemStack trim(ItemLike i, RegistryAccess r, ResourceKey<TrimMaterial> chat, ResourceKey<TrimPattern> mau) {
		ItemStack s = mon(i);
		s.set(DataComponents.TRIM, new ArmorTrim(r.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(chat), r.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(mau)));
		return s;
	}

	private static ItemStack nhuom(ItemLike i, int rgb, RegistryAccess r, ResourceKey<TrimMaterial> chat, ResourceKey<TrimPattern> mau) {
		ItemStack s = trim(i, r, chat, mau);
		s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
		return s;
	}

	private static void mac(Mob m, EquipmentSlot o, ItemStack s) {
		m.setItemSlot(o, s);
	}

	private static List<TrangSuc> nhieu(int n, TrangSuc s) {
		return java.util.Collections.nCopies(n, s);
	}
}
