package dqboss;

import static dqboss.LoiBoss.c;
import static dqboss.LoiBoss.dong;
import static dqboss.LoiBoss.motMinh;
import static dqboss.LoiBoss.nhom;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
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
/**
 * Một loài boss. Trước 2.0 là enum 12 hằng; nay là lớp thường để boss từ dữ liệu (dq2/boss) đăng ký thêm bằng {@link #them}.
 * values() và ordinal() vẫn chỉ nói về 12 con gốc: raid, sách và Bảng Dự Án dựa vào con số ấy. Cần cả hai thì gọi {@link #duLieu()}.
 */
final class LoaiBoss {
	// phải đứng trước 12 hằng: hằng tĩnh chạy theo thứ tự viết
	private static final List<LoaiBoss> GOC = new java.util.ArrayList<>();
	private static final Map<String, LoaiBoss> THEM = new java.util.LinkedHashMap<>();

	static final LoaiBoss MOC_TINH = goc("moc_tinh", "Mộc Tinh Cổ Thụ", 300, 6, 9, 0.27, 2, Kieu.BO, 0x7CB342, BossBarColor.GREEN, EntityTypes.BOGGED, b -> {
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
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Tỉa Cành", 0.85, Map.of("Rễ Trói", 4, "Mưa Gai", 4)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Gieo Ngờ", 1, Map.of("Bào Tử Độc", 4), 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Ngủ Đông", 1.15, Map.of("Mầm Sống", 4)));
		b.thoThem = Map.of(TinhKhi.HUNG_HANG, 20);
		b.khoangTho = List.of(
				new KhoangTho("Rễ Trói", 3, 2, 80, LoiMoi.MOC_THO_RE, MocTinh::dauReDuoi),
				new KhoangTho("Mưa Gai", 3, 2, 60, null, MocTinh::dauHaiNhip));
		b.donGia = new DonGia("Rễ Khô", "Rễ Trói", "Mưa Gai", MocTinh::reKho);
		b.tranDoan = 0.6;
		b.mucRieng = MocTinh::mucYeu;
		b.doiChieu = MocTinh::doiChieu;
		b.dauMien = MocTinh::khoiChay;
		b.chamKhoi = MocTinh::chamKhoi;
		b.loi(0xCFE8B0, 0xF48FB1, List.of(
				List.of(c("[tiêu-đề]Đến mùa tỉa cành rồi.[/] Ta bắt đầu từ cành yếu nhất."),
						c("[tiêu-đề]Vào đi.[/] [nghiêng]Chân ngươi[/] đã tính sẵn đường chạy từ ngoài kia."),
						c("Ta có cả nghìn mùa. [tiêu-đề]Ngươi có bao lâu?[/]"),
						nhom("[tiêu-đề]Luống này mọc lộn xộn quá.[/] Để ta dọn lại cho ngay hàng."),
						nhom("[tiêu-đề]Đông đủ cả.[/] Vậy ai là kẻ được mang theo cho đủ số?"),
						c("[tiêu-đề]Cứ đánh đi.[/] Ta đã ngủ qua những cơn bão lớn hơn ngươi.")),
				List.of(c("[tiêu-đề]Phần trên mặt đất, ta nhường ngươi.[/] Giờ tới phần rễ."),
						c("Ngươi vừa đốn xong [chuyển]cái bóng[/] của ta. [tiêu-đề]Khu vườn mới thức dậy.[/]"),
						c("[tiêu-đề]Lớp vỏ ấy ta định thay từ lâu.[/] Cảm ơn đã bóc giúp."),
						c("Nãy giờ ta chỉ xem mầm nào đáng giữ. [tiêu-đề]Không có mầm nào.[/]")),
				List.of(c("Đốn được ta rồi thì ngươi tự che nắng lấy."),
						c("Ta ngã, hạt vẫn rơi. Mùa sau ngươi sẽ [nghiêng]lại đến tưới[/]."),
						nhom("Các ngươi hạ một cái cây. Khu rừng đã nhớ mặt từng người."))));
		b.noi = DiaDiem.Noi.RUNG;
		b.camTay = Items.GOLDEN_APPLE;
		b.leVat = List.of(new LeVat(Items.BONE_MEAL, 32), new LeVat(Items.GLOW_BERRIES, 8));
		b.meo = "Vòng xanh dưới chân là rễ sắp trồi. Thấy mầm cây nối tia xanh với boss thì chặt mầm trước, không thì nó hồi máu hoài.";
	});
	static final LoaiBoss THO_MO = goc("tho_mo", "Thợ Mỏ Quên Lãng", 350, 8, 9, 0.29, 1.35, Kieu.BO, 0xFFB300, BossBarColor.YELLOW, EntityTypes.ZOMBIE, b -> {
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
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Đào Dồn", 0.85, Map.of("Đào Ngầm", 4)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Cài Mìn", 1, Map.of("Ném Thuốc Nổ", 4), 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Giữ Hầm", 1, Map.of("Sập Hầm", 4)));
		b.thoThem = Map.of(TinhKhi.HUNG_HANG, 20);
		// khoảng thở sau Sập Hầm Hai Lớp và Tắt Đèn gọi từ ThoMo (phụ thuộc dạng thật, lúc bóng ma tan)
		b.khoangTho = List.of(new KhoangTho("Đào Ngầm", 1, -1, 80, null, ThoMo::dauKet));
		b.donGia = new DonGia("Ngòi Câm", "Ném Thuốc Nổ", "Đào Ngầm", ThoMo::ngoiCam);
		b.tranDoan = 0.7;
		b.doiChieu = ThoMo::doiChieu;
		b.dauMien = ThoMo::theTreo;
		b.loi(0xE3CB98, 0xFF5252, List.of(
				List.of(c("[tiêu-đề]Vào ca.[/] Không ai về sớm."),
						c("[tiêu-đề]Bước khẽ.[/] Ta đã đi trước ngươi một vòng."),
						c("[tiêu-đề]Cửa hầm đóng rồi.[/]"),
						nhom("[tiêu-đề]Đủ {so} người xuống.[/] Đếm ngược từ đây."),
						c("[tiêu-đề]Đường ra có ba lối.[/] Ta đã chọn hộ."),
						c("[tiêu-đề]Ta không vội.[/] Dầu đèn của ngươi cạn trước.")),
				List.of(c("[tiêu-đề]Tắt đèn.[/]"),
						c("[tiêu-đề]Quen dần đi.[/] Giờ ngươi thấy [nhiễu]bằng mắt ta[/]."),
						c("[tiêu-đề]Ta làm trong tối đã lâu.[/] Ngươi mới bắt đầu."),
						c("Phần đào xong. [tiêu-đề]Tới phần lấp.[/]")),
				List.of(c("Hết ca. Vách còn chỗ cho vạch của ngươi."),
						c("Đèn để lại. Rồi sẽ có người [nhấn]xuống thay ta[/]."),
						c("Ta nằm lại. Lần này là ta chọn."))));
		b.noi = DiaDiem.Noi.HANG;
		b.camTay = Items.COMPASS;
		b.leVat = List.of(new LeVat(Items.TNT, 8), new LeVat(Items.COAL, 16));
		b.meo = "Khi nó lặn xuống đất, cứ chạy vòng vòng: vệt đất dừng ở đâu là nó trồi lên ở đó.";
	});
	static final LoaiBoss PHARAOH = goc("pharaoh", "Pharaoh Cát Lún", 450, 10, 10, 0.27, 1.6, Kieu.BO, 0xFFC107, BossBarColor.YELLOW, EntityTypes.HUSK, b -> {
		b.soGd = 2;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, trim(Items.GOLDEN_HELMET, r, TrimMaterials.LAPIS, TrimPatterns.DUNE));
			mac(m, EquipmentSlot.CHEST, trim(Items.GOLDEN_CHESTPLATE, r, TrimMaterials.LAPIS, TrimPatterns.DUNE));
			mac(m, EquipmentSlot.LEGS, nhuom(Items.LEATHER_LEGGINGS, 0xE8D9B0, r, TrimMaterials.GOLD, TrimPatterns.DUNE));
			mac(m, EquipmentSlot.MAINHAND, mon(Items.GOLDEN_SPEAR));
		};
		b.trangSuc = nhieu(6, new TrangSuc("gold_block", 0.7, 0.15, 0.2));
		b.chieu = List.of(Chieu.di("Lốc Cát", 1, BoChieu::locCat), Chieu.dung("Cát Lún", 1, BoChieu::catLun), Chieu.di("Lời Nguyền Xác Ướp", 1, BoChieu::loiNguyen), Chieu.dung("Vệ Binh Lăng Mộ", 2, BoChieu::veBinhMo), Chieu.dung("Đao Mặt Trời", 2, BoChieu::daoMatTroi));
		b.nen = t -> {
			BoChieu.khi(t, ParticleTypes.WAX_ON, 14);
			Pharaoh.nhip(t);
		};
		b.tiengGam = SoundEvents.HUSK_CONVERTED_TO_ZOMBIE;
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Thân Chinh", 0.85, Map.of("Cát Lún", 4)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Cấm Chỉ", 1, Map.of("Lời Nguyền Xác Ướp", 4)),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Ngự Triều", 1, Map.of("Lốc Cát", 4, "Vệ Binh Lăng Mộ", 4)));
		b.thoThem = Map.of(TinhKhi.HUNG_HANG, 20);
		// khoảng thở sau Vệ Binh gọi từ Pharaoh (lúc vệ binh cuối ngã)
		b.khoangTho = List.of(
				new KhoangTho("Đao Mặt Trời", 1, -1, 100, Pharaoh.THO_DAO, Pharaoh::dauDao),
				new KhoangTho("Cát Lún", 1, -1, 60, null, Pharaoh::dauCatLun));
		b.donGia = new DonGia("Thánh Chỉ Suông", "Cát Lún", "Lời Nguyền Xác Ướp", Pharaoh::chiSuong);
		b.tranDoan = 0.55;
		b.mucRieng = Pharaoh::mucRieng;
		b.tenRaMat = Pharaoh::tenRaMat;
		b.dungGiua = Pharaoh::dungGiua;
		b.dauMien = Pharaoh::vuongMienTron;
		b.loi(0xFFF1C2, 0x6FA8FF, List.of(
				List.of(c("[tiêu-đề]Quỳ xuống.[/] Trẫm chỉ nói một lần."),
						nhom("[tiêu-đề]Trẫm cấm các ngươi tin nhau.[/] Thử trái lệnh xem."),
						c("[tiêu-đề]Trẫm không đứng dậy vì khách nhỏ.[/]"),
						c("[tiêu-đề]Cát đã nhận ra chủ của nó.[/] Đến lượt ngươi."),
						c("[tiêu-đề]Cứ dâng lễ bằng kiếm.[/] Trẫm ngồi xem ai mỏi tay trước."),
						motMinh("[tiêu-đề]Trẫm cấm ngươi quay đầu.[/] Đường về đã thuộc về cát.")),
				List.of(c("[tiêu-đề]Buổi chầu kết thúc.[/] Giờ là buổi xử tội."),
						c("[tiêu-đề]Nửa vương triều đã ngủ.[/] [đậm]Nửa còn lại vừa dậy.[/]"),
						c("[tiêu-đề]Trẫm cấm ngươi thắng thêm.[/] Cát đã nghe, và cát tuân lệnh."),
						c("Mặt trời nghe lệnh trẫm. [tiêu-đề]Rút đao.[/]")),
				List.of(c("Khắc tên ngươi đi. Dưới tên trẫm, và nhỏ hơn."),
						nhom("Ngai trống rồi. Để xem [nhấn]ai trong các ngươi[/] ngồi lên trước."),
						c("Cát sẽ trả trẫm về. Cát chưa từng trả ai khác."))));
		b.noi = DiaDiem.Noi.SA_MAC;
		b.camTay = Items.GOLDEN_CARROT;
		b.leVat = List.of(new LeVat(Items.GOLD_INGOT, 8), new LeVat(Items.ROTTEN_FLESH, 16));
		b.meo = "Dính lời nguyền thì chạy ra xa đồng đội, đợi vòng tím khoá lại rồi hãy né. Cát lún thì chạy ngược ra ngoài.";
	});
	static final LoaiBoss TUONG_QUAN = goc("tuong_quan", "Tướng Quân Không Đầu", 500, 12, 11, 0.31, 1.6, Kieu.BO, 0x40C4FF, BossBarColor.BLUE, EntityTypes.WITHER_SKELETON, b -> {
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
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Dồn Bước", 0.85, Map.of("Xung Phong", 4)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Đánh Tiếng", 1, Map.of("Ném Đầu", 4), 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Lặng Tai", 1, Map.of("Phong Ba Trảm", 4)));
		b.thoThem = Map.of(TinhKhi.HUNG_HANG, 20);
		// khoảng thở sau Ném Đầu gọi từ TuongQuan (lúc đầu cuối cùng tan)
		b.khoangTho = List.of(
				new KhoangTho("Xung Phong", 1, -1, 80, LoiMoi.TUONG_THO_XUNG, TuongQuan::dauXung),
				new KhoangTho("Lệnh Xử Trảm", 1, -1, 100, LoiMoi.TUONG_THO_XU, TuongQuan::dauXu));
		b.donGia = new DonGia("Hư Trống", "Xung Phong", "Phong Ba Trảm", TuongQuan::huTrong);
		b.donGiaThem = List.of(new DonGia("Hư Trống", "Xung Phong", "Ném Đầu", TuongQuan::huTrong));
		b.tranDoan = 0.7;
		b.doiChieu = TuongQuan::doiChieu;
		b.dungGiua = TuongQuan::giuCho;
		b.dauMien = TuongQuan::songAm;
		b.loi(0xC3E9FA, 0xFFA040, List.of(
				List.of(c("[tiêu-đề]Mỗ nghe đủ rồi.[/] Kẻ bước nặng nhất, mỗ tới trước."),
						nhom("[tiêu-đề]Có kẻ vừa nín thở.[/] Mỗ sẽ không nói đó là ai."),
						c("[tiêu-đề]Mỗ không cần mắt.[/] Cứ rút kiếm, mỗ nghe được cả tiếng vỏ."),
						nhom("Khiên nào ở đây kêu to nhất? [tiêu-đề]Mỗ gõ thử từng tấm.[/]"),
						c("[tiêu-đề]Mỗ sẽ gõ một tiếng giả.[/] Ngươi cứ tin tai mình xem."),
						c("[tiêu-đề]Đêm này lặng lắm.[/] Ngươi thở một hơi, mỗ biết thêm một điều.")),
				List.of(c("[tiêu-đề]Âm binh, lắng tai.[/] Kẻ nào bước mạnh thì tới trước."),
						c("[tiêu-đề]Mỗ đã thuộc nhịp chân ngươi.[/] Từ giờ mỗ ra đòn trước tiếng động."),
						c("Đòn vừa rồi kêu hay lắm. [tiêu-đề]Tới lượt kiếm mỗ kêu.[/]")),
				List.of(c("[tiêu-đề]Nghe cho kỹ tiếng sắt rơi.[/]"),
						c("[tiêu-đề]Trống vừa đổi nhịp.[/] Ai còn bước theo nhịp cũ thì ngã."),
						c("[tiêu-đề]Mỗ nghe xong rồi.[/] [đậm]Giờ mỗ chém.[/]")),
				List.of(c("Tiếng mỗ ngã đấy. Nghe cho kỹ, ngươi sẽ nhớ nó rất lâu."),
						c("Thắng rồi đấy. [đậm]Đừng reo.[/] Có thứ khác đang lắng nghe."),
						c("Đêm sau có tiếng bước theo ngươi. Đừng quay lại, mỗ cũng không gọi."))));
		b.noi = DiaDiem.Noi.DEM;
		b.camTay = Items.PUMPKIN_PIE;
		b.leVat = List.of(new LeVat(Items.JACK_O_LANTERN, 1), new LeVat(Items.IRON_INGOT, 8));
		b.meo = "Cái đầu bay đuổi theo bạn, dụ nó đâm vào thân cây hay vách đá là nổ mất. Chỉ xuất hiện khi trời tối.";
	});
	static final LoaiBoss HEO_VUONG = goc("heo_vuong", "Heo Vương Cuồng Nộ", 650, 12, 13, 0.3, 2, Kieu.BO, 0xFF7043, BossBarColor.RED, EntityTypes.HOGLIN, b -> {
		b.soGd = 2;
		b.phatSo4 = true;
		b.trangSuc = nhieu(5, new TrangSuc("gold_block", 0.55, 0.1, 0.25));
		b.chieu = List.of(Chieu.dung("Húc Điên Cuồng", 1, BoChieu::huc), Chieu.dung("Giậm Đất", 1, BoChieu::giamDat), Chieu.dung("Gầm Thét", 1, BoChieu::gamThet), Chieu.di("Dung Nham Tràn", 2, BoChieu::lanDungNham), Chieu.dung("Đại Địa Chấn", 2, BoChieu::daiDiaChan));
		b.nen = t -> {
			BoChieu.khi(t, ParticleTypes.CRIMSON_SPORE, 6);
			HeoVuong.nhip(t);
		};
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Đuổi Riết", 0.85, Map.of("Húc Điên Cuồng", 4)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Lùa Bầy", 1, null, 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Canh Hang", 1, Map.of("Giậm Đất", 4)));
		b.thoThem = Map.of(TinhKhi.HUNG_HANG, 20);
		b.khoangTho = List.of(
				new KhoangTho("Đại Địa Chấn", 1, -1, 100, LoiMoi.HEO_THO_CHAN, HeoVuong::thoChan),
				new KhoangTho("Húc Điên Cuồng", 1, -1, 60, null, HeoVuong::thoHuc),
				new KhoangTho("Dung Nham Tràn", 1, -1, 80, LoiMoi.HEO_THO_NHAM, HeoVuong::thoNham));
		b.donGia = new DonGia("Cào Hờ", "Húc Điên Cuồng", "Giậm Đất", HeoVuong::caoHo);
		b.tranDoan = 0.6;
		b.tranDoanGd2 = 0.45;
		b.mucRieng = HeoVuong::mucXa;
		b.doiChieu = HeoVuong::doiChieu;
		b.dauMien = HeoVuong::manhBazan;
		b.dungGiua = HeoVuong::giuSan;
		b.dungTrang = HeoVuong::quayCham;
		b.tiengGam = SoundEvents.HOGLIN_ANGRY;
		b.loi(0xFFD0C0, 0xFFEB3B, List.of(
				List.of(nhom("Ta chưa chọn ai cả. [tiêu-đề]Để bầy tự đẩy ra một kẻ.[/]"),
						c("[tiêu-đề]Đã vào hang ta thì nói khẽ thôi.[/]"),
						nhom("[tiêu-đề]Ta ngửi thấy {so} nỗi sợ.[/] Có một cái còn rất mới."),
						dong("[tiêu-đề]Bầy đông thật.[/] Kẻ nào đứng rìa ngoài, kẻ đó là của ta."),
						c("[tiêu-đề]Ta không đói.[/] Đó mới là tin xấu cho ngươi."),
						motMinh("[tiêu-đề]Con mồi đi lẻ.[/] Bầy của ngươi bỏ ngươi từ lúc nào?")),
				List.of(c("[tiêu-đề]Thôi đùa.[/]"),
						c("[tiêu-đề]Ngươi vừa làm ta thấy đau.[/] [chuyển]Lâu lắm rồi.[/]"),
						c("Nãy là rình. [tiêu-đề]Giờ là đuổi cùng.[/]"),
						c("[tiêu-đề]Đất này nóng lên vì ta.[/] Đứng đâu ngươi cũng ở trong hang.")),
				List.of(c("Săn giỏi lắm. Giờ ngươi cũng [nhấn]giống ta[/] rồi."),
						c("Nhớ lấy cảm giác này. Kẻ săn nào cũng bắt đầu bằng nó."),
						c("Ta ngã trên đất của ta. Con mồi thì chẳng có đất nào."))));
		b.noi = DiaDiem.Noi.RUNG_DO;
		b.camTay = Items.COOKED_PORKCHOP;
		b.leVat = List.of(new LeVat(Items.CRIMSON_FUNGUS, 16), new LeVat(Items.GOLD_INGOT, 8));
		b.meo = "Đứng trước vách đá rồi né sang bên khi nó húc: đâm vào tường là nó choáng, lúc đó đánh đau thêm một nửa. Sóng đất thì nhảy qua.";
	});
	static final LoaiBoss BANG_VUONG = goc("bang_vuong", "Băng Vương Tuyết Vực", 700, 12, 12, 0.28, 1.9, Kieu.BO, 0x4FC3F7, BossBarColor.BLUE, EntityTypes.FROSTBITE, b -> {
		b.soGd = 3;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.CHEST, trim(Items.DIAMOND_CHESTPLATE, r, TrimMaterials.QUARTZ, TrimPatterns.SPIRE));
			mac(m, EquipmentSlot.LEGS, nhuom(Items.LEATHER_LEGGINGS, 0xD6F1FF, r, TrimMaterials.DIAMOND, TrimPatterns.SPIRE));
			mac(m, EquipmentSlot.MAINHAND, bong(Items.DIAMOND_SWORD));
		};
		b.trangSuc = nhieu(6, new TrangSuc("blue_ice", 0.65, 0.1, 0.28));
		b.chieu = List.of(Chieu.dung("Bão Tuyết", 1, BoChieu::baoTuyet), Chieu.dung("Cọc Băng", 1, BoChieu::cocBang), Chieu.dung("Ném Cầu Băng", 1, BoChieu::cauBang), Chieu.di("Đóng Băng", 2, BoChieu::dongBang), Chieu.dung("Quân Tuyết", 3, BoChieu::quanTuyet));
		b.nen = t -> {
			BoChieu.khi(t, ParticleTypes.SNOWFLAKE, 5);
			BangVuong.nen(t);
		};
		b.tiengGam = SoundEvents.PLAYER_HURT_FREEZE;
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Thực Nghiệm", 0.85, Map.of("Cọc Băng", 4, "Ném Cầu Băng", 4)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Giả Thuyết", 1, null, 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Bảo Quản", 1.15, Map.of("Bão Tuyết", 4, "Đóng Băng", 4)));
		b.thoThem = Map.of(TinhKhi.HUNG_HANG, 20);
		// khoảng thở sau Hàng Dội và sau lính cuối vỡ gọi từ BangVuong (phụ thuộc dạng thật và lúc lính gục)
		b.khoangTho = List.of(new KhoangTho("Bão Tuyết", 1, -1, BangVuong.THO_BAO, LoiMoi.BANG_THO_BAO, BangVuong::dauBao));
		b.donGia = new DonGia("Mẫu Đối Chứng", "Đóng Băng", "Cọc Băng", BangVuong::mauDoiChung);
		b.tranDoan = 0.7;
		b.dauMien = BangVuong::seoBang;
		b.dungTrang = BangVuong::dungTrang;
		b.loi(0xDDF4FF, 0xD7A6FF, List.of(
				List.of(nhom("[tiêu-đề]Mời quý vị vào phòng mẫu.[/] Ta làm nhanh thôi."),
						c("Ta đã viết sẵn kết luận. [tiêu-đề]Ngươi chỉ cần diễn lại.[/]"),
						c("[tiêu-đề]Cái lạnh không tấn công ai.[/] Nó chỉ chờ."),
						c("[tiêu-đề]Thí nghiệm bắt đầu.[/] {so} sinh vật ấm, một căn phòng lạnh."),
						nhom("Một người trong quý vị sẽ làm hỏng tất cả. [tiêu-đề]Ta biết tên.[/]"),
						nhom("[tiêu-đề]Ta có thời gian.[/] Quý vị chỉ có thân nhiệt.")),
				List.of(c("[tiêu-đề]Phần quan sát kết thúc.[/] Chuyển sang phần bảo quản."),
						nhom("[tiêu-đề]Lớp băng ngoài nứt rồi.[/] Quý vị vừa làm căn phòng lạnh thêm."),
						c("Ta đã đủ số liệu. [tiêu-đề]Đủ để thôi khoan dung.[/]")),
				List.of(nhom("[tiêu-đề]Mở tủ mẫu.[/] Những người đến trước xin chào quý vị."),
						c("[tiêu-đề]Quân tuyết từng đứng chỗ ngươi.[/] Cũng tự tin như thế."),
						c("[tiêu-đề]Kết luận viết xong rồi.[/] Giờ ta chỉ [nhiễu]điền tên[/].")),
				List.of(c("Ghi chú cuối: ta tính sai một biến số. Là ngươi."),
						nhom("Băng tan. [nghiêng]Những gì ta ghi về quý vị thì không.[/]"),
						nhom("Quý vị thắng mà vẫn không hiểu vì sao. Thật đáng tiếc."))));
		b.noi = DiaDiem.Noi.TUYET;
		b.camTay = Items.SNOWBALL;
		b.leVat = List.of(new LeVat(Items.BLUE_ICE, 8), new LeVat(Items.DIAMOND, 4));
		b.meo = "Nghe chuông báo bão tuyết là phải chạy ngay vào vòng lửa cam, đứng trong đó còn hết cả lạnh cóng.";
	});
	static final LoaiBoss LOI_DIEU = goc("loi_dieu", "Lôi Vũ Thiên Điểu", 750, 8, 11, 0.3, 4, Kieu.BAY, 0xFFEE58, BossBarColor.YELLOW, EntityTypes.PHANTOM, b -> {
		b.soGd = 3;
		b.chieu = List.of(Chieu.di("Thiên Lôi", 1, LoiDieu::thienLoi), Chieu.dung("Bổ Nhào", 1, LoiDieu::boNhao), Chieu.dung("Cuồng Phong", 1, LoiDieu::cuongPhong), Chieu.di("Lưới Điện", 2, LoiDieu::luoiDien), Chieu.di("Mắt Bão", 3, LoiDieu::matBao));
		b.nen = t -> {
			BoChieu.khi(t, ParticleTypes.ELECTRIC_SPARK, 3);
			LoiDieu.nhip(t);
		};
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Giông Đói", 0.85, Map.of("Thiên Lôi", 3)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Vòng Lượn", 1, null, 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Trời Xa", 1.15, Map.of("Cuồng Phong", 4)));
		b.khoangTho = List.of(new KhoangTho("Mắt Bão", 1, -1, 80, LoiMoi.DIEU_THO_BAO, LoiDieu::dauMatBao));
		b.donGia = new DonGia("Bổ Nhào giả", "Bổ Nhào", "Thiên Lôi", 16, LoiDieu::nhaoGia, 0);
		b.donGiaThem = List.of(new DonGia("Cuồng Phong giả", "Cuồng Phong", "Lưới Điện", 16, LoiDieu::phongGia, 0));
		b.tranDoan = 0.65;
		b.dauMien = LoiDieu::mayCo;
		b.doiLuon = LoiDieu::doiLuon;
		b.tiengGam = SoundEvents.ENDER_DRAGON_GROWL;
		b.loi(0xFFF6BF, 0x5CC8FF, List.of(
				List.of(c("Hôm nay ta không lượn. [tiêu-đề]Ta bổ xuống ngay.[/]"),
						c("[tiêu-đề]Bầu trời đã chọn xong con mồi.[/]"),
						c("[tiêu-đề]Cứ chạy đi.[/] Ta thích nhìn từ trên này, trước khi chọn."),
						c("Bóng ta ở khắp sân. [tiêu-đề]Tìm xem đâu là ta.[/]"),
						c("Muốn chạm vào ta? [tiêu-đề]Hãy học cách ngẩng đầu.[/]"),
						c("Trời còn cao, giông còn dài. [tiêu-đề]Ta chẳng việc gì phải vội.[/]")),
				List.of(c("Đủ rồi. [tiêu-đề]Giờ ta giăng lưới.[/]"),
						c("Ngươi tưởng đó là giông? [tiêu-đề]Đó mới là gió nhẹ.[/]")),
				List.of(c("Bão chỉ có một con mắt. [tiêu-đề]Nó đang nhìn ngươi.[/]"),
						c("Dưới trời này còn một chỗ yên. [tiêu-đề]Ta vừa dời nó đi.[/]")),
				List.of(c("[tiêu-đề]Trời không thua, trời chỉ tạnh.[/]"),
						c("Nhớ lấy hôm nay. Ngươi sẽ không lên cao hơn thế này đâu."),
						c("Ta khép cánh. Không phải vì ngươi, mà vì giông đã hết."))));
		b.noi = DiaDiem.Noi.GIONG;
		b.camTay = Items.FEATHER;
		b.leVat = List.of(new LeVat(Items.LIGHTNING_ROD.weathering().unaffected(), 4), new LeVat(Items.PHANTOM_MEMBRANE, 4));
		b.meo = "Né cú bổ nhào xong là nó cắm đầu xuống đất, xông vào chém ngay. Cuồng Phong tới thì ngồi thụp xuống (Shift).";
	});
	static final LoaiBoss HAI_VUONG = goc("hai_vuong", "Hải Vương Đáy Vực", 850, 12, 13, 0.3, 2, Kieu.BOI, 0x26C6DA, BossBarColor.BLUE, EntityTypes.DROWNED, b -> {
		b.soGd = 3;
		b.mac = (m, r) -> {
			mac(m, EquipmentSlot.HEAD, trim(Items.GOLDEN_HELMET, r, TrimMaterials.DIAMOND, TrimPatterns.TIDE));
			mac(m, EquipmentSlot.CHEST, trim(Items.DIAMOND_CHESTPLATE, r, TrimMaterials.GOLD, TrimPatterns.COAST));
			mac(m, EquipmentSlot.LEGS, trim(Items.DIAMOND_LEGGINGS, r, TrimMaterials.GOLD, TrimPatterns.COAST));
			mac(m, EquipmentSlot.MAINHAND, bong(Items.TRIDENT));
		};
		b.trangSuc = nhieu(4, new TrangSuc("sea_lantern", 1.3, -0.9, 0.35));
		b.chieu = List.of(Chieu.dung("Lao Đinh Ba", 1, BoChieu::laoDinhBa), Chieu.dung("Xoáy Nước", 1, BoChieu::xoayNuoc), Chieu.dung("Thuỷ Áp", 1, BoChieu::thuyAp), Chieu.dung("Cận Vệ San Hô", 2, BoChieu::canVeSanHo), Chieu.dung("Kình Nộ", 3, BoChieu::kinhNo));
		b.nen = t -> {
			BoChieu.khi(t, ParticleTypes.NAUTILUS, 5);
			HaiVuong.nhip(t);
		};
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Dìm Sâu", 0.85, Map.of("Lao Đinh Ba", 3, "Kình Nộ", 3)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Dòng Ngầm", 1, null, 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Đáy Lặng", 1, Map.of("Thuỷ Áp", 3, "Cận Vệ San Hô", 3)));
		b.thoThem = Map.of(TinhKhi.THU_THE, 20);
		b.khoangTho = List.of(
				new KhoangTho("Xoáy Nước", 1, -1, 80, LoiMoi.HAI_THO_XOAY, HaiVuong::thoXoay),
				new KhoangTho("Thuỷ Áp", 1, -1, 60, LoiMoi.HAI_THO_AP, HaiVuong::thoThuyAp),
				new KhoangTho("Kình Nộ", 1, -1, 120, LoiMoi.HAI_THO_KINH, HaiVuong::thoKinh));
		b.donGia = new DonGia("Lao Đinh Ba giả", "Lao Đinh Ba", "Xoáy Nước", HaiVuong::daoGia);
		b.donGiaThem = List.of(new DonGia("Xoáy Nước giả", "Xoáy Nước", "Lao Đinh Ba", 16, HaiVuong::xoayGia, 0));
		b.tranDoan = 0.65;
		b.doiChieu = HaiVuong::doiChieu;
		b.chieuPha = HaiVuong::chieuPha;
		b.dauMien = HaiVuong::sanHo;
		b.khiTrung = p -> p.setAirSupply(Math.min(p.getMaxAirSupply(), p.getAirSupply() + 40));
		b.tiengGam = SoundEvents.ELDER_GUARDIAN_CURSE;
		b.loi(0xBDEFF5, 0xFF8A65, List.of(
				List.of(c("Nước đã quá đầu ngươi rồi. [tiêu-đề]Bản vương không cần đợi nữa.[/]"),
						c("Đáy đã gần. [tiêu-đề]Ngươi tự xuống, hay chìm xuống?[/]"),
						c("[tiêu-đề]Kẻ thông minh bơi thẳng vào lưới.[/] Bản vương thích kẻ thông minh."),
						c("Cứ nhìn mặt nước đi. [tiêu-đề]Dòng bên dưới đang nhìn lại.[/]"),
						c("[tiêu-đề]Đại dương không đuổi theo ai.[/] Nó đợi."),
						c("Cứ đánh. [tiêu-đề]Bản vương nghe hơi ngươi cạn dần.[/]")),
				List.of(c("San hô, nghe lệnh. [tiêu-đề]Dìm xuống sâu hơn nữa.[/]"),
						c("Nãy giờ ngươi mới bơi trên mặt. [tiêu-đề]Giờ mới tới chỗ sâu.[/]")),
				List.of(c("[tiêu-đề]Cả đại dương đứng dậy.[/] Bản vương chỉ vừa nhấc tay."),
						c("Ngươi đã thấy mặt nước nổi giận. [tiêu-đề]Đáy nước chưa từng nguôi.[/]")),
				List.of(c("[tiêu-đề]Vua có thể chìm, biển vẫn còn.[/]"),
						c("Bản vương về chỗ sâu. Ngươi cứ lên thở, bản vương đợi được."))));
		b.noi = DiaDiem.Noi.DAY_BIEN;
		b.camTay = Items.NAUTILUS_SHELL;
		b.leVat = List.of(new LeVat(Items.PRISMARINE_CRYSTALS, 16), new LeVat(Items.DIAMOND, 4));
		b.meo = "Đánh trúng boss là bạn được thêm hơi thở. Thuỷ Áp tới thì chui vào bong bóng khí, vào đó thở đầy phổi luôn.";
	});
	static final LoaiBoss THACH_VE = goc("thach_ve", "Thạch Vệ Tháp Cổ", 1000, 16, 17, 0.27, 1.6, Kieu.BO, 0xCE93D8, BossBarColor.PINK, EntityTypes.IRON_GOLEM, b -> {
		b.soGd = 3;
		b.phatSo4 = true;
		b.nhipChem = 30;
		b.trangSuc = List.of(new TrangSuc("amethyst_cluster", 2.1, -2.4, 0.9), new TrangSuc("purpur_pillar", 2.1, -1.8, 0.45), new TrangSuc("amethyst_cluster", 2.1, -2.4, 0.9), new TrangSuc("purpur_pillar", 2.1, -1.8, 0.45), new TrangSuc("amethyst_cluster", 2.1, -2.4, 0.9), new TrangSuc("purpur_pillar", 2.1, -1.8, 0.45));
		b.chieu = List.of(Chieu.dung("Chấn Địa", 1, BoChieu::chanDia), Chieu.di("Mưa Tinh Thể", 1, BoChieu::muaTinhThe), Chieu.di("Khiên Phản Chiếu", 1, BoChieu::khienPhan), Chieu.dung("Quang Trụ", 2, BoChieu::quangTru), Chieu.dung("Ném Tháp", 3, BoChieu::nemDa));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.END_ROD, 8);
		b.tiengGam = SoundEvents.IRON_GOLEM_DAMAGE;
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Nện", 1, Map.of("Chấn Địa", 3, "Khiên Phản Chiếu", 1)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Đo", 1, null, 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Khoá", 1.15, Map.of("Khiên Phản Chiếu", 4)));
		b.khoangTho = List.of(
				new KhoangTho("Chấn Địa", 1, -1, 60, LoiMoi.THACH_THO_CHAN, ThachVe::thoChan),
				new KhoangTho("Quang Trụ", 1, -1, 100, LoiMoi.THACH_THO_TRU, ThachVe::thoTru));
		b.donGia = new DonGia("Chấn Địa giả", "Chấn Địa", "Mưa Tinh Thể", 16, ThachVe::chanGia, 0);
		b.donGiaThem = List.of(new DonGia("Khiên Phản Chiếu giả", "Khiên Phản Chiếu", "Quang Trụ", 16, ThachVe::khienGia, 0));
		b.tranDoan = 0.7;
		b.doiChieu = ThachVe::doiChieu;
		b.dauMien = ThachVe::tramTrang;
		b.dungTrang = ThachVe::dungTrang;
		b.loi(0xF0E0F3, 0xFFD54F, List.of(
				List.of(c("Vật lạ. [tiêu-đề]Tháp nghiền.[/]"),
						c("[tiêu-đề]Tháp không hỏi tên.[/]"),
						c("Tháp đứng yên. [tiêu-đề]Vật lạ tự sai.[/]"),
						c("Đo xong. [tiêu-đề]Thừa {so} vật.[/]"),
						c("[tiêu-đề]Cửa đã khoá.[/] Từ bên trong."),
						c("[tiêu-đề]Đá không vội.[/]")),
				List.of(c("Tầng hai. [tiêu-đề]Thắp sáng.[/]"),
						c("[tiêu-đề]Tháp mới dùng một tay.[/]")),
				List.of(c("[tiêu-đề]Tháp đổ về phía vật lạ.[/]"),
						c("Hết luật canh. [tiêu-đề]Còn luật nghiền.[/]")),
				List.of(c("[tiêu-đề]Tháp đổ, nền còn.[/]"),
						nhom("Các ngươi thắng một bức tường."),
						c("Phiên canh dừng. Không ai thay được."))));
		b.noi = DiaDiem.Noi.END_NGOAI;
		b.camTay = Items.POPPED_CHORUS_FRUIT;
		b.leVat = List.of(new LeVat(Items.PURPUR_BLOCK, 32), new LeVat(Items.ENDER_PEARL, 4));
		b.meo = "Thấy vòng sáng trắng quanh thân thì dừng tay ngay, đánh lúc đó là đau mình. Sóng đất nhảy qua, ba lần liền.";
	});
	static final LoaiBoss NUOT_SANG = goc("nuot_sang", "Kẻ Nuốt Ánh Sáng", 1200, 14, 19, 0.29, 1.25, Kieu.BO, 0x1DE9B6, BossBarColor.GREEN, EntityTypes.WARDEN, b -> {
		b.soGd = 3;
		b.toi = true;
		b.phatSo4 = true;
		b.nhipChem = 28;
		b.trangSuc = nhieu(4, new TrangSuc("sculk_shrieker", 1.5, -1.4, 0.5));
		b.chieu = List.of(Chieu.dung("Sóng Âm Huỷ Diệt", 1, BoChieu::songAm), Chieu.dung("Tiếng Thét Câm", 1, BoChieu::thetCam), Chieu.dung("Nuốt Sáng", 1, BoChieu::nuotSang), Chieu.dung("Xúc Tu Sculk", 2, BoChieu::xucTu), Chieu.dung("Vực Thẳm", 3, BoChieu::vucTham));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.SCULK_SOUL, 8);
		b.tiengGam = SoundEvents.WARDEN_ROAR;
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Tắt Ngay", 0.85, Map.of("Sóng Âm Huỷ Diệt", 3, "Xúc Tu Sculk", 3)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Trốn Tìm", 1, Map.of("Nuốt Sáng", 4), 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Nín Thở", 1.15, Map.of("Tiếng Thét Câm", 4)));
		// khoảng thở "Nuốt Sáng chém hụt" gọi từ NuotSang
		b.khoangTho = List.of(
				new KhoangTho("Vực Thẳm", 1, -1, 100, LoiMoi.NUOT_THO_VUC, NuotSang::dauVuc),
				new KhoangTho("Xúc Tu Sculk", 1, -1, 60, null, NuotSang::dauTua));
		b.donGia = new DonGia("Tiếng Thét Câm giả", "Tiếng Thét Câm", "Xúc Tu Sculk", 30, NuotSang::thetGia, 0);
		b.donGiaThem = List.of(new DonGia("Nuốt Sáng giả", "Nuốt Sáng", "Sóng Âm Huỷ Diệt", 24, NuotSang::nuotGia, 0));
		b.nhuThem = NuotSang::nhuThem;
		b.tranDoan = 0.6;
		b.dauMien = NuotSang::khoiTay;
		b.loi(0xBFF7E8, 0xFFB347, List.of(
				List.of(c("Ta đợi đủ lâu rồi. [tiêu-đề]Ngọn nào cũng phải tắt.[/]"),
						c("Ngươi mang sáng xuống tận đây. [tiêu-đề]Để lại hết cho ta.[/]"),
						c("Tắt đèn rồi. [tiêu-đề]Tới lượt ngươi trốn.[/]"),
						c("Ta sẽ nhắm mắt đếm. [tiêu-đề]Ngươi có tin ta không?[/]"),
						c("[tiêu-đề]Ai động đậy trước thì thua.[/] Ta chưa thua bao giờ."),
						c("[tiêu-đề]Đừng nhúc nhích.[/] Luật hôm nay chỉ có một dòng ấy.")),
				List.of(c("Ta đổi luật. [tiêu-đề]Giờ bóng tối cũng có tay.[/]"),
						c("Ngươi thuộc luật rồi. [tiêu-đề]Vậy ta bỏ luật ấy.[/]")),
				List.of(c("Hết sáng rồi. [tiêu-đề]Lại gần đây.[/]"),
						c("Dưới ta còn một chỗ sâu hơn. [tiêu-đề]Chưa ai quay lên từ đó.[/]")),
				List.of(c("Ngọn đèn ấy đủ cho hôm nay. [tiêu-đề]Đêm nào rồi cũng tới.[/]"),
						c("Ngươi cứ lên đi. Đèn nào cũng phải tắt một lần."),
						c("Ta lùi vào tối. Lần sau, [nhiễu]ngươi phải tìm ta[/]."))));
		b.noi = DiaDiem.Noi.HANG_SAU;
		b.camTay = Items.ECHO_SHARD;
		b.leVat = List.of(new LeVat(Items.SCULK, 8), new LeVat(Items.DIAMOND, 4));
		b.meo = "Nghe tim đập nhanh dần là phải đứng im re, nhúc nhích là ăn đòn. Nó biến mất thì nó sắp hiện sau lưng bạn.";
	});
	static final LoaiBoss DIEM_VUONG = goc("diem_vuong", "Diêm Vương Hoả Ngục", 1300, 16, 20, 0.29, 2.2, Kieu.BO, 0xFF3D00, BossBarColor.RED, EntityTypes.WITHER_SKELETON, b -> {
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
		b.nen = t -> {
			DiemVuong.nhip(t);
			DiemVuong.khi(t);
		};
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Thi Hành Ngay", 0.85, Map.of("Cột Lửa Địa Ngục", 3, "Thiên Thạch", 3)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Gài Cung", 1, null, 0.3),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Đúng Thủ Tục", 1.15, Map.of("Phán Xét", 3)));
		// hai khoảng thở kia gọi từ DiemVuong (xích chém hụt, hạ hai Phán Quan)
		b.khoangTho = List.of(new KhoangTho("Phán Xét", 1, -1, 80, null, DiemVuong::sauXet));
		b.donGia = new DonGia("Phán Xét giả", "Phán Xét", "Thiên Thạch", 40, DiemVuong::xetGia, 0);
		b.donGiaThem = List.of(new DonGia("Xích Linh Hồn giả", "Xích Linh Hồn", "Cột Lửa Địa Ngục", 24, DiemVuong::xichGia, 0));
		b.tranDoan = 0.7;
		b.dauMien = DiemVuong::xichVang;
		b.khiTrung = DiemVuong::danhTrung;
		b.khiNga = DiemVuong::nga;
		b.tiengGam = SoundEvents.WITHER_SPAWN;
		b.loi(0xFFCBBA, 0x64FFF0, List.of(
				List.of(c("Miễn tranh tụng. [tiêu-đề]Thi hành ngay.[/]"),
						c("[tiêu-đề]Án đã có trước khi ngươi bước vào.[/]"),
						c("[tiêu-đề]Bị cáo cứ nói.[/] Mỗi bước chân của ngươi đều là lời khai."),
						c("Bản toà để ngỏ một lối. [tiêu-đề]Hãy tự hỏi vì sao.[/]"),
						c("[tiêu-đề]Phiên này sẽ dài.[/] Bản toà có thừa thời gian để chờ ngươi."),
						c("[tiêu-đề]Mời bị cáo đứng đúng chỗ.[/] Chưa tới lượt ngươi.")),
				List.of(c("Hết phần xét hỏi. [tiêu-đề]Trời sẽ đổ án xuống.[/]"),
						c("Bị cáo kháng cự. [tiêu-đề]Bản toà ghi thêm một tội.[/]")),
				List.of(c("[tiêu-đề]Phán quan, nhập phiên.[/] Không ai được rời chỗ."),
						c("Từ giờ không còn bị cáo. [tiêu-đề]Chỉ còn án đã tuyên.[/]")),
				List.of(c("[tiêu-đề]Toà bãi, bản án thì còn.[/]"),
						c("Bản toà gạch một cái tên. Sổ còn rất nhiều trang."),
						c("Ngươi thắng kiện. Đừng nhầm nó với [gạch]vô tội[/]."))));
		b.noi = DiaDiem.Noi.NETHER;
		b.camTay = Items.BLAZE_ROD;
		b.leVat = List.of(new LeVat(Items.WITHER_SKELETON_SKULL, 1), new LeVat(Items.MAGMA_CREAM, 16));
		b.meo = "Cột lửa nhắm vào chỗ bạn đang đứng nên cứ chạy đều một hướng. Bị xích kéo lại thì bật ra ngay, nó chém quanh mình sau một giây. Hạ hai phán quan trước rồi mới đánh được boss.";
	});
	static final LoaiBoss HU_KHONG = goc("hu_khong", "Chúa Tể Hư Không", 1500, 14, 21, 0.32, 1.7, Kieu.BO, 0x7C4DFF, BossBarColor.PURPLE, EntityTypes.ENDERMAN, b -> {
		b.soGd = 3;
		b.toi = true;
		b.nhipChem = 28;
		b.trangSuc = nhieu(6, new TrangSuc("crying_obsidian", 1.4, -1.2, 0.4));
		b.chieu = List.of(Chieu.dung("Hố Đen", 1, BoChieu::hoDen), Chieu.di("Xé Không Gian", 1, BoChieu::xeKhong), Chieu.di("Đảo Trọng Lực", 1, BoChieu::daoTrongLuc), Chieu.dung("Phân Thân", 2, BoChieu::phanThan), Chieu.di("Sụp Đổ", 3, BoChieu::supDo));
		b.nen = t -> BoChieu.khi(t, ParticleTypes.REVERSE_PORTAL, 2);
		b.tiengGam = SoundEvents.ENDER_DRAGON_GROWL;
		b.tinhKhi = Map.of(
				TinhKhi.HUNG_HANG, new TinhKhi.Rieng("Kết Cục Sớm", 0.85, Map.of("Hố Đen", 3, "Xé Không Gian", 3)),
				TinhKhi.MUU_MO, new TinhKhi.Rieng("Nhánh Giả", 1, Map.of("Phân Thân", 3), 0.35),
				TinhKhi.THU_THE, new TinhKhi.Rieng("Đọc Lại", 1.15, Map.of("Đảo Trọng Lực", 4)));
		b.khoangTho = List.of(
				new KhoangTho("Hố Đen", 1, -1, 60, LoiMoi.HU_THO_DEN, HuKhong::dauHoDen),
				new KhoangTho("Sụp Đổ", 1, -1, 120, LoiMoi.HU_THO_SUP, HuKhong::dauSupDo));
		b.donGia = new DonGia("Hố Đen giả", "Hố Đen", "Xé Không Gian", 24, HuKhong::denGia, 0);
		b.donGiaThem = List.of(new DonGia("Đảo Trọng Lực giả", "Đảo Trọng Lực", "Hố Đen", 16, HuKhong::daoGia, 0));
		b.tranDoan = 0.7;
		b.dauMien = HuKhong::vanhTrang;
		b.loi(0xD8CCFF, 0xF4FF81, List.of(
				List.of(c("[tiêu-đề]Ngươi đã thua rồi.[/] Ta chỉ tới để xem lại."),
						c("[tiêu-đề]Kết cục đến sớm hôm nay.[/]"),
						c("Có bốn con đường. [tiêu-đề]Ta đứng ở cuối cả bốn.[/]"),
						c("[tiêu-đề]Ngươi đã tin vào mắt mình.[/] Ta bắt đầu từ chỗ ấy."),
						c("[tiêu-đề]Ta đã xem trận này nghìn lần.[/] Cứ từ từ mà đi tới."),
						c("Đánh đi. [tiêu-đề]Ta đợi ở đoạn ngươi buông tay.[/]")),
				List.of(c("Một ta là lòng tốt. [tiêu-đề]Đây là bốn.[/]"),
						c("Ngươi tới được đây trong ba kết cục. [tiêu-đề]Cả ba đều dừng ở đây.[/]")),
				List.of(c("[tiêu-đề]Thế giới này gấp lại được.[/] Nhìn đi."),
						c("[tiêu-đề]Ta vừa xé trang có lối thoát.[/] Đọc tiếp đi.")),
				List.of(c("[tiêu-đề]Vậy ra có nhánh này.[/]"),
						c("Ngươi thắng một lần. Ta đã thắng [chuyển]mọi lần khác[/]."),
						c("Khép trang lại. Ta biết chỗ mở nó ra."))));
		b.noi = DiaDiem.Noi.END_NGOAI;
		b.camTay = Items.ENDER_EYE;
		b.leVat = List.of(new LeVat(Items.SHULKER_SHELL, 4), new LeVat(Items.END_CRYSTAL, 1));
		b.meo = "Phân thân: đánh con giả thì nó nổ, trúng con thật thì cả bọn tan và boss khựng lại. Vòng sáng trắng lúc Sụp Đổ biết trôi, nhớ đi theo.";
	});

	enum Kieu { BO, BAY, BOI }

	/** Khối bay quanh thân: cách trục, cao so với đỉnh đầu, cỡ. */
	record TrangSuc(String khoi, double lech, double cao, double co) {}

	record LeVat(Item mon, int so) {}

	/** Sau chiêu tên chieu thì thở tick (boss15.pha). bienThe âm: dạng nào cũng thở; không thì chỉ khi Tran.bienThe(soDang) == bienThe. */
	/** dau: vẽ dấu hiệu riêng lúc khoảng thở mở. */
	record KhoangTho(String chieu, int soDang, int bienThe, int tick, @Nullable String loiPhu, @Nullable Consumer<Tran> dau) {
		KhoangTho(String chieu, int soDang, int bienThe, int tick, @Nullable String loiPhu) {
			this(chieu, soDang, bienThe, tick, loiPhu, null);
		}

		KhoangTho(String chieu, int tick, @Nullable String loiPhu) {
			this(chieu, 1, -1, tick, loiPhu);
		}
	}

	/** Đòn giả (boss15.ngaunhien): hiện như chieuGia, chạy ve trong tick tick rồi ra chieuThat. ve nhận số tick đã giả, chỉ được vẽ. */
	/** dangThat: dạng của chiêu thật; âm là bốc như thường. */
	record DonGia(String ten, String chieuGia, String chieuThat, int tick, BiConsumer<Tran, Integer> ve, int dangThat) {
		DonGia(String ten, String chieuGia, String chieuThat, int tick, BiConsumer<Tran, Integer> ve) {
			this(ten, chieuGia, chieuThat, tick, ve, -1);
		}

		DonGia(String ten, String chieuGia, String chieuThat, BiConsumer<Tran, Integer> ve) {
			this(ten, chieuGia, chieuThat, 16, ve);
		}
	}

	/** Bấm chuột phải vào khối trong trận của boss; PASS là không nhận. */
	interface ChamKhoi {
		InteractionResult cham(Tran t, ServerPlayer p, InteractionHand tay, BlockHitResult hit);
	}

	/** Boss dữ liệu hạng S: tính như bốn con cuối. */
	boolean cuoiRieng;
	/** Boss dữ liệu: món rơi riêng (PhanThuong.huyenThoai); null là không có. */
	@Nullable Function<RegistryAccess, ItemStack> monRieng;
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
	/** Phần máu còn lại để sang giai đoạn 2, 3...; không đặt thì chia đều. Cấu hình boss.<mã>.nguongGiaiDoan đè được. */
	float[] nguongGd;
	/** Bán kính sân riêng; 0 = theo số chung banKinhSan (48). Cấu hình boss.<mã>.banKinhSan đè được. */
	int banKinh;
	BiConsumer<Mob, RegistryAccess> mac = (m, r) -> {};
	List<TrangSuc> trangSuc = List.of();
	List<Chieu> chieu = List.of();
	List<KhoangTho> khoangTho = List.of();
	@Nullable DonGia donGia;
	/** Đòn giả thứ hai trở đi (chỉ xét khi đã có donGia). */
	List<DonGia> donGiaThem = List.of();
	/** Tỷ lệ nhử tối thiểu theo tình hình (thói quen) khi vừa rút chiêu này; null là chỉ theo tính khí. */
	java.util.function.@Nullable ToDoubleBiFunction<Tran, Chieu> nhuThem;
	/** Sửa chỗ boss bay muốn lượn tới. */
	@Nullable BiFunction<Tran, net.minecraft.world.phys.Vec3, net.minecraft.world.phys.Vec3> doiLuon;
	/** Chọn mục tiêu riêng; trả null thì chọn như chung. */
	@Nullable Function<Tran, @Nullable ServerPlayer> mucRieng;
	/** Đổi chiêu vừa rút từ túi (boss15.ngaunhien). */
	@Nullable BiFunction<Tran, Chieu, Chieu> doiChieu;
	/** Cách phá ép chiêu kế (xét cả khi không rút từ túi). */
	@Nullable BiFunction<Tran, Chieu, Chieu> chieuPha;
	/** Dấu miễn choáng riêng; null là vòng chung. */
	@Nullable Consumer<Tran> dauMien;
	@Nullable ChamKhoi chamKhoi;
	/** Gọi khi một người trong trận vừa dính đòn hay chết; người nhận tự xét có gục không. */
	java.util.function.@Nullable BiConsumer<Tran, ServerPlayer> khiNga;
	/** Tên điền vào {ten} của câu ra mắt; null là bỏ câu cần tên. */
	@Nullable Function<Tran, @Nullable String> tenRaMat;
	/** Đúng thì boss không đuổi ai mà về đứng giữa sân. */
	java.util.function.@Nullable Predicate<Tran> dungGiua;
	/** Khoảng thở dài thêm (tick) theo tính khí. */
	Map<TinhKhi, Integer> thoThem = Map.of();
	/** Trần xác suất dùng thói quen của boss này (Tran.doan kẹp ở 0,7). */
	double tranDoan = 0.6;
	/** Trần riêng từ giai đoạn 2; âm là giữ tranDoan. */
	double tranDoanGd2 = -1;
	/** Đúng thì đồ đeo quanh thân ngừng xoay. */
	java.util.function.@Nullable Predicate<Tran> dungTrang;
	/** Bảng tính khí riêng; null hoặc thiếu mục thì theo mặc định của TinhKhi. */
	@Nullable Map<TinhKhi, TinhKhi.Rieng> tinhKhi;
	/** Kho câu theo thời điểm: [0] ra mắt, [gd - 1] sang giai đoạn gd, cuối cùng là lúc thua. */
	List<List<LoiBoss.Cau>> loi = List.of();
	int mauLoi;
	int mauNhan;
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
		for (KhoangTho k : khoangTho) kiemChieu(k.chieu());
		if (donGia != null) {
			kiemChieu(donGia.chieuGia());
			kiemChieu(donGia.chieuThat());
		}
		for (DonGia g : donGiaThem) {
			kiemChieu(g.chieuGia());
			kiemChieu(g.chieuThat());
		}
		if (nguongGd == null) {
			nguongGd = new float[soGd - 1];
			for (int g = 1; g < soGd; g++) nguongGd[g - 1] = 1 - (float) g / soGd;
		}
	}

	/** Bảng khai gõ sai tên chiêu thì phải lộ ngay lúc nạp, không im lặng mất cơ chế. */
	private void kiemChieu(String tenChieu) {
		if (chieu.stream().noneMatch(x -> x.ten().equals(tenChieu))) throw new IllegalStateException(ma + ": khong co chieu " + tenChieu);
	}

	void loi(int mauLoi, int mauNhan, List<List<LoiBoss.Cau>> kho) {
		this.mauLoi = mauLoi;
		this.mauNhan = mauNhan;
		this.loi = kho;
	}

	private int thuTu = -1;

	private static LoaiBoss goc(String ma, String ten, double mau, double giap, double chem, double tocDo, double co, Kieu kieu, int rgb, BossBarColor mauThanh, EntityType<? extends Mob> than, Consumer<LoaiBoss> them) {
		LoaiBoss l = new LoaiBoss(ma, ten, mau, giap, chem, tocDo, co, kieu, rgb, mauThanh, than, them);
		l.thuTu = GOC.size();
		GOC.add(l);
		return l;
	}

	static LoaiBoss[] values() {
		return GOC.toArray(new LoaiBoss[0]);
	}

	int ordinal() {
		return thuTu;
	}

	static void them(LoaiBoss l) {
		if (theoMa(l.ma) != null) throw new IllegalStateException("trung ma boss " + l.ma);
		THEM.put(l.ma, l);
	}

	/** Boss từ dữ liệu, theo thứ tự đăng ký. */
	static java.util.Collection<LoaiBoss> duLieu() {
		return java.util.Collections.unmodifiableCollection(THEM.values());
	}

	/** Boss từ dữ liệu (dq2/boss), không phải một trong 12 con gốc. */
	boolean laDuLieu() {
		return thuTu < 0;
	}

	/** Bốn con cuối cho sách bậc 3; boss dữ liệu theo cuoiRieng. */
	boolean cuoi() {
		return cuoiRieng || ordinal() >= THACH_VE.ordinal();
	}

	/** Tỷ lệ máu kết thúc giai đoạn gd. */
	float nguong(int gd) {
		return gd < soGd ? CauHinh.cua(this).nguong()[gd - 1] : 0;
	}

	/** Hồi máu không vượt quá mức này, để không quay lại giai đoạn cũ. */
	float tranHoi(int gd) {
		return gd <= 1 ? 1 : nguong(gd - 1);
	}

	static @Nullable LoaiBoss theoMa(String ma) {
		for (LoaiBoss l : values()) if (l.ma.equals(ma)) return l;
		return THEM.get(ma);
	}

	// ---------- Trang bị cho đẹp (chỉ số lấy từ bảng trên, không lấy từ đồ) ----------
	static ItemStack mon(ItemLike i) {
		ItemStack s = new ItemStack(i);
		s.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		s.remove(DataComponents.ATTRIBUTE_MODIFIERS);
		return s;
	}

	static ItemStack bong(ItemLike i) {
		ItemStack s = mon(i);
		s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return s;
	}

	static ItemStack trim(ItemLike i, RegistryAccess r, ResourceKey<TrimMaterial> chat, ResourceKey<TrimPattern> mau) {
		ItemStack s = mon(i);
		s.set(DataComponents.TRIM, new ArmorTrim(r.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(chat), r.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(mau)));
		return s;
	}

	static ItemStack nhuom(ItemLike i, int rgb, RegistryAccess r, ResourceKey<TrimMaterial> chat, ResourceKey<TrimPattern> mau) {
		ItemStack s = trim(i, r, chat, mau);
		s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
		return s;
	}

	static void mac(Mob m, EquipmentSlot o, ItemStack s) {
		m.setItemSlot(o, s);
	}

	private static List<TrangSuc> nhieu(int n, TrangSuc s) {
		return java.util.Collections.nCopies(n, s);
	}
}
