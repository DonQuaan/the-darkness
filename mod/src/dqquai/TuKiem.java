package dqquai;

import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.core.HolderSet;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import dqchung.Guc;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bộ tự kiểm, chỉ có trên server thử (tools/thu.sh): lệnh console /dqquai-tukiem, kết quả ở log, dòng [DqTuKiem]. */
final class TuKiem {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	/** Góc chunk; khu thử rộng KHU x KHU chunk tính từ đây. */
	private static final BlockPos GOC = new BlockPos(0, 250, 0);
	private static final int KHU = 6;
	private static final Deque<Buoc> viec = new ArrayDeque<>();
	private static int dat;
	private static int hong;

	interface Bai {
		void chay() throws Exception;
	}

	/** Mỗi tick hỏi "xong" một lần, đúng thì chạy "lam" rồi sang bước sau. */
	private record Buoc(String ten, Bai lam, BooleanSupplier xong) {}

	private final ServerLevel w;

	private TuKiem(ServerLevel w) {
		this.w = w;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		d.register(Commands.literal("dqquai-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
			if (c.getSource().getEntity() != null || !viec.isEmpty()) return 0; // chỉ console và rcon
			new TuKiem(c.getSource().getServer().overworld()).hen();
			c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [DqTuKiem]"), false);
			return 1;
		}).then(Commands.literal("g9").executes(c -> { // trước/sau 1 giờ game, chạy bằng tick sprint
			if (c.getSource().getEntity() != null || !viec.isEmpty()) return 0;
			new TuKiem(c.getSource().getServer().overworld()).theoGio();
			c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [DqTuKiem]"), false);
			return 1;
		})).then(Commands.literal("dau").then(Commands.argument("so", StringArgument.greedyString()).executes(c -> { // dò số: thoiGianHa san tran tocDo li
			if (c.getSource().getEntity() != null || !viec.isEmpty()) return 0;
			double[] v = Arrays.stream(StringArgument.getString(c, "so").split(" ")).mapToDouble(Double::parseDouble).toArray();
			CauHinh.xsThoiGianHa = v[0];
			CauHinh.xsSan = v[1];
			CauHinh.xsTran = v[2];
			CauHinh.xsTocDo = v[3];
			CauHinh.xsLi = v[4];
			new TuKiem(c.getSource().getServer().overworld()).chiDau(Arrays.toString(v));
			return 1;
		}))));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			Buoc b = viec.peek();
			if (b == null) return;
			try {
				if (!b.xong.getAsBoolean()) return;
			} catch (Throwable e) {
				hong++;
				DqQuai.LOG.error("[DqTuKiem] HONG khi cho {}", b.ten, e);
			}
			viec.poll();
			DqQuai.LOG.info("[DqTuKiem] == {}", b.ten);
			try {
				b.lam.chay();
			} catch (Throwable e) {
				hong++;
				DqQuai.LOG.error("[DqTuKiem] HONG {}: nem loi", b.ten, e);
			}
		});
	}

	// ---------- Khung ----------
	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		DqQuai.LOG.info("[DqTuKiem] {} {}: {}", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void ghi(String mau, Object... a) {
		DqQuai.LOG.info("[DqTuKiem] {}", String.format(Locale.ROOT, mau, a));
	}

	private static BooleanSupplier sau(int tick) {
		int[] n = {tick};
		return () -> n[0]-- <= 0;
	}

	private void hen() {
		dat = 0;
		hong = 0;
		giuChunk(true);
		viec.add(new Buoc("dung san", this::dungSan, () -> w.isPositionEntityTicking(GOC) && w.isPositionEntityTicking(GOC.offset(KHU * 16 - 1, 0, KHU * 16 - 1))));
		viec.add(new Buoc("ty le quay hang", this::tyLe, sau(80)));
		viec.add(new Buoc("sinh tu nhien", this::tuNhien, sau(0)));
		viec.add(new Buoc("phantom, tuan tra, vay lang", this::sinhRieng, sau(1)));
		viec.add(new Buoc("long sinh quai", this::longSinh, sau(1)));
		viec.add(new Buoc("bang mau va sat thuong that", this::chiSo, sau(1)));
		viec.add(new Buoc("moi truong va farm", this::moiTruong, sau(1)));
		viec.add(new Buoc("roi that 23 khoi", this::roiThat, sau(1)));
		viec.add(new Buoc("ket qua roi that", this::ketQuaRoi, sau(100)));
		viec.add(new Buoc("chuyen doi, luu va nap lai", this::luuNap, sau(1)));
		viec.add(new Buoc("chi manh", this::chiManh, sau(1)));
		viec.add(new Buoc("farm enderman va thuong", this::farmThuong, sau(1)));
		viec.add(new Buoc("do hiem theo cho (g9)", this::theoCho, sau(1)));
		viec.add(new Buoc("slime tach", this::slimeTach, sau(1)));
		viec.add(new Buoc("ket qua slime tach", this::ketQuaSlime, sau(60)));
		viec.add(new Buoc("the end: giu chunk", () -> endGiu(true), sau(1)));
		viec.add(new Buoc("the end: sinh them", this::endThu, () -> end().isPositionEntityTicking(END.offset(-32, 0, -32)) && end().isPositionEntityTicking(END.offset(32, 0, 32))));
		viec.add(new Buoc("the end: tim end city", this::timThanh, sau(1)));
		viec.add(new Buoc("the end: khong sinh trong cong trinh", this::trongThanh, () -> thanh == null || end().isPositionEntityTicking(thanh)));
		viec.add(new Buoc("xac song: do sao", this::xacSong, sau(1)));
		viec.add(new Buoc("xac song: vat pham roi", this::xacSongRoi, sau(40)));
		viec.add(new Buoc("xac song: gioi han qua chunk", this::xacSongChunk, sau(1)));
		viec.add(new Buoc("xac song: nua giay bat tu", this::xacSongBatTu, sau(1)));
		viec.add(new Buoc("xac song: moi mon do", this::xacSongMon, sau(1)));
		viec.add(new Buoc("xac song: so don cua moi vu khi", this::xacSongDon, sau(1)));
		viec.add(new Buoc("phao hoa", this::phaoHoa, sau(1)));
		viec.add(new Buoc("ket qua phao hoa", this::ketQuaPhao, sau(140)));
		viec.add(new Buoc("toc do", this::tocDo, sau(1)));
		henDau(4);
		viec.add(new Buoc("don dep", this::donDep, sau(5)));
	}

	private void chiDau(String so) {
		dat = 0;
		hong = 0;
		giuChunk(true);
		viec.add(new Buoc("dung san " + so, this::dungSan, () -> w.isPositionEntityTicking(GOC) && w.isPositionEntityTicking(GOC.offset(KHU * 16 - 1, 0, KHU * 16 - 1))));
		henDau(3);
		viec.add(new Buoc("don dep", this::donDep, sau(5)));
	}

	private void donDep() {
		donQuai();
		giuChunk(false);
		DqQuai.LOG.info("[DqTuKiem] XONG: {} dat, {} HONG", dat, hong);
	}

	private void henDau(int vong) {
		for (int ngay : new int[] {1, 100}) {
			viec.add(new Buoc("toi ngay " + ngay, () -> lenh("time set " + ((Ngay.moc() + ngay - 1) * 24000L + 18000)), sau(1)));
			for (int v = 0; v < vong; v++) {
				viec.add(new Buoc("dau tay doi, ngay " + ngay + " vong " + (v + 1), () -> dauTay(ngay), sau(v == 0 ? 45 : 5)));
				viec.add(new Buoc("xong vong", () -> {}, this::dauXong));
			}
			viec.add(new Buoc("kiem ngay", () -> kiem("dong ho ngay " + ngay, Ngay.nay() == ngay, Ngay.nay()), sau(0)));
		}
		viec.add(new Buoc("ket qua dau tay doi", this::ketQuaDau, sau(1)));
	}

	private void giuChunk(boolean giu) {
		for (int x = 0; x < KHU; x++) for (int z = 0; z < KHU; z++) w.setChunkForced((GOC.getX() >> 4) + x, (GOC.getZ() >> 4) + z, giu);
	}

	private static AABB khu() {
		return new AABB(GOC).expandTowards(KHU * 16, 0, KHU * 16).inflate(4, 60, 4);
	}

	private void donQuai() {
		w.getEntities((Entity) null, khu(), e -> true).forEach(Entity::discard);
	}

	private void hop(BlockPos a, BlockPos b, Block k) {
		for (BlockPos p : BlockPos.betweenClosed(a, b)) w.setBlock(p, k.defaultBlockState(), 2);
	}

	/** Lệnh console, như admin gõ. */
	private void lenh(String l) {
		w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack().withSuppressedOutput(), l);
	}

	private void dungSan() {
		lenh("time set 18000");
		lenh("gamerule spawn_mobs false");
		hop(GOC.offset(0, -1, 0), GOC.offset(15, -1, 15), Blocks.STONE); // sân ngoài trời
		hop(GOC.offset(16, -1, 0), GOC.offset(31, 3, 15), Blocks.STONE); // phòng tối trần cao 3
		hop(GOC.offset(17, 0, 1), GOC.offset(30, 2, 14), Blocks.AIR);
		hop(GOC.offset(32, -1, 0), GOC.offset(63, -1, 15), Blocks.STONE); // sân rơi
		for (int i = 0; i < 64; i++) { // 64 sàn đấu, lòng 10x10, tường kính cao 3
			BlockPos o = san(i);
			hop(o.offset(-6, -1, -6), o.offset(5, 2, 5), Blocks.GLASS);
			hop(o.offset(-5, 0, -5), o.offset(4, 2, 4), Blocks.AIR);
			hop(o.offset(-5, -1, -5), o.offset(4, -1, 4), Blocks.STONE);
		}
	}

	private static BlockPos san(int i) {
		return GOC.offset(6 + (i % 8) * 11, -40, 6 + (i / 8) * 11);
	}

	private static Vec3 giua(BlockPos p) {
		return Vec3.atBottomCenterOf(p);
	}

	private NguoiThu nguoi() {
		return new NguoiThu(w, giua(GOC.offset(8, 0, 8)));
	}

	private <T extends Mob> T sinh(EntityType<T> t, Hang h, BlockPos o) {
		T e = t.create(w, EntitySpawnReason.COMMAND);
		e.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		if (h != null) XepHang.apDung(e, h);
		return e;
	}

	private double matMau(LivingEntity e, DamageSource s, float d) {
		e.damageCooldownTime = 0;
		float truoc = e.getHealth();
		e.hurtServer(w, s, d);
		return truoc - e.getHealth();
	}

	private ItemStack mon(Item i, ResourceKey<Enchantment> bua, int cap) {
		ItemStack s = new ItemStack(i);
		if (bua != null) s.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(bua), cap);
		return s;
	}

	/** Gọi hàm riêng của quantri.DoKho để thử cùng độ khó thật. */
	private static Object doKho(String ham, Class<?>[] kieu, Object... a) throws Exception {
		Method m = Class.forName("quantri.DoKho").getDeclaredMethod(ham, kieu);
		m.setAccessible(true);
		return m.invoke(null, a);
	}

	private static void epBac(int b) throws Exception {
		doKho("epBac", new Class<?>[] {int.class}, b);
	}

	private static int bacCuaNgay(int ngay) throws Exception {
		return (int) doKho("tinhBac", new Class<?>[] {long.class, long.class, long.class}, (long) ngay - 1, 0L, 0L);
	}

	// ---------- 1. Hạng ----------
	private void tyLe() {
		int n = 20000;
		for (int ngay : new int[] {1, 25, 50, 75, 100, 500}) {
			int[] c = new int[5];
			for (int i = 0; i < n; i++) c[XepHang.quay(ngay, w.getRandom()).ordinal()]++;
			double[] bang = CauHinh.tyLe(ngay);
			boolean ok = true;
			StringBuilder s = new StringBuilder();
			for (int i = 0; i < 5; i++) {
				double p = c[i] * 100.0 / n;
				ok &= Math.abs(p - bang[i]) < 1.2;
				s.append(String.format(Locale.ROOT, "%s %.1f (bang %.1f)  ", Hang.values()[i].ten(), p, bang[i]));
			}
			kiem("ngay " + ngay + ", " + n + " mau", ok, s);
		}
		kiem("sau ngay 100 dung yen", Arrays.equals(CauHinh.tyLe(100), CauHinh.tyLe(5000)), Arrays.toString(CauHinh.tyLe(5000)));
		double[] khong = CauHinh.chuanHoa(com.google.gson.JsonParser.parseString("[0,0,0,0,0]").getAsJsonArray());
		double[] am = CauHinh.chuanHoa(com.google.gson.JsonParser.parseString("[-1,-1,-1,-1,-1]").getAsJsonArray());
		double[] nua = CauHinh.chuanHoa(com.google.gson.JsonParser.parseString("[1,1,0,0,0]").getAsJsonArray());
		kiem("moc toan 0 hoac am thi bo, moc lanh chia dung", khong == null && am == null && Arrays.equals(nua, new double[] {50, 50, 0, 0, 0}), Arrays.toString(khong) + " " + Arrays.toString(am) + " " + Arrays.toString(nua));
	}

	/** Gọi thẳng bộ sinh tự nhiên của Minecraft trên sân thử ban đêm. */
	private void tuNhien() {
		NguoiThu p = new NguoiThu(w, giua(GOC.offset(8, 0, 48)));
		w.players().add(p); // quái chỉ sinh khi có người chơi cách 24 tới 128 khối
		try {
			for (int ngay : new int[] {1, 100}) {
				Ngay.ep(ngay);
				Map<Hang, Integer> c = new EnumMap<>(Hang.class);
				int[] toRa = new int[2];
				int trongPhong = 0;
				int[] chiManh = new int[2];
				int tong = 0;
				int vuot = 0;
				for (int i = 0; i < 12000; i++) {
					int phong = i / 50 % 2; // xen kẽ ngoài trời và trong phòng
					NaturalSpawner.spawnCategoryForPosition(MobCategory.MONSTER, w, GOC.offset(phong * 16 + 2 + w.getRandom().nextInt(12), 0, 2 + w.getRandom().nextInt(12)));
					if (i % 50 != 49) continue;
					for (Mob m : w.getEntitiesOfClass(Mob.class, new AABB(GOC).expandTowards(32, 3, 16).inflate(4), e -> true)) {
						Hang h = XepHang.cua(m);
						boolean trong = m.getX() > GOC.getX() + 17 && m.getX() < GOC.getX() + 31 && m.getZ() > GOC.getZ() + 1 && m.getZ() < GOC.getZ() + 15;
						if (trong || CauHinh.chiManh.contains(m.getType())) { // farm: không được yếu
							chiManh[0]++;
							if (h == Hang.YEU) chiManh[1]++;
						}
						// bảng tỷ lệ chỉ đúng nguyên với quái được phép yếu: ngoài trời, ngoài chiManh
						if (!trong && !CauHinh.chiManh.contains(m.getType())) {
							tong++;
							c.merge(h == null ? Hang.THUONG : h, 1, Integer::sum);
						}
						// bầy sinh toả ra xa điểm gọi vài khối nên phải xem chính chỗ con quái đứng
						if (trong) trongPhong++;
						if (m.getScale() > 1.01) toRa[trong ? 1 : 0]++;
						if (h != null && m.getMaxHealth() > m.getAttributeBaseValue(Attributes.MAX_HEALTH) * 1.801) vuot++;
						m.discard();
					}
				}
				double[] bang = CauHinh.tyLe(ngay);
				boolean ok = tong > 200 && vuot == 0;
				StringBuilder s = new StringBuilder(tong + " con: ");
				for (Hang h : Hang.values()) {
					double pt = c.getOrDefault(h, 0) * 100.0 / tong;
					ok &= Math.abs(pt - bang[h.ordinal()]) < 5;
					s.append(String.format(Locale.ROOT, "%s %.1f%% (bang %.0f)  ", h.ten(), pt, bang[h.ordinal()]));
				}
				kiem("sinh tu nhien ngay " + ngay, ok, s + ", vuot 1,8 lan mau: " + vuot);
				kiem("trong phong va loai chiManh khong con nao yeu", chiManh[1] == 0 && chiManh[0] > 300, chiManh[1] + " yeu / " + chiManh[0]);
				kiem("trong phong co tran khong con nao to ra", toRa[1] == 0 && toRa[0] > 0 && trongPhong > 1000, "to ra: ngoai troi " + toRa[0] + ", trong phong " + toRa[1] + "/" + trongPhong);
			}
		} finally {
			w.players().remove(p);
			Ngay.tinh(w.getServer());
		}
	}

	/** Phantom, đội tuần tra và zombie vây làng có bộ sinh riêng của Minecraft: gọi thẳng từng bộ ở ngày 100. */
	private void sinhRieng() throws Exception {
		BlockPos o = GOC.offset(8, 0, 8);
		NguoiThu p = new NguoiThu(w, giua(o));
		p.getStats().setValue(p, Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 1_000_000_000);
		lenh("gamerule spawn_phantoms true");
		var poi = w.getPoiManager();
		poi.add(o, PoiTypes.HOME); // một chiếc giường đã có chủ là đủ để Minecraft coi chỗ này là làng
		poi.take(t -> t.value() == PoiTypes.HOME.value(), (t, b) -> b.equals(o), o, 1);
		var phantom = new PhantomSpawner();
		var tuanTra = new PatrolSpawner();
		var vayLang = new VillageSiege();
		datSo(vayLang, "spawnX", o.getX());
		datSo(vayLang, "spawnY", o.getY());
		datSo(vayLang, "spawnZ", o.getZ());
		var motLinh = PatrolSpawner.class.getDeclaredMethod("spawnPatrolMember", ServerLevel.class, BlockPos.class, RandomSource.class, boolean.class);
		var motXac = VillageSiege.class.getDeclaredMethod("trySpawn", ServerLevel.class);
		motLinh.setAccessible(true);
		motXac.setAccessible(true);
		w.players().add(p);
		Ngay.ep(100);
		try {
			demHang("phantom", () -> {
				datSo(phantom, "nextTick", 0);
				phantom.tick(w, true);
			});
			demHang("doi tuan tra", () -> motLinh.invoke(tuanTra, w, GOC.offset(1 + w.getRandom().nextInt(13), 0, 1 + w.getRandom().nextInt(13)), w.getRandom(), false));
			demHang("zombie vay lang", () -> motXac.invoke(vayLang, w));
		} finally {
			poi.remove(o);
			w.players().remove(p);
			Ngay.tinh(w.getServer());
		}
	}

	private static void datSo(Object x, String truong, int v) throws Exception {
		var f = x.getClass().getDeclaredField(truong);
		f.setAccessible(true);
		f.setInt(x, v);
	}

	private void demHang(String ten, Bai sinh) throws Exception {
		int[] c = new int[5];
		int tong = 0;
		for (Mob m : w.getEntitiesOfClass(Mob.class, khu(), e -> true)) m.discard(); // quái còn sót của bài trước sẽ bị đếm nhầm là quái thường
		for (int i = 0; i < 6000 && tong < 600; i++) {
			sinh.chay();
			for (Mob m : w.getEntitiesOfClass(Mob.class, khu(), e -> true)) {
				Hang h = XepHang.cua(m);
				c[h == null ? 1 : h.ordinal()]++;
				tong++;
				m.discard();
			}
		}
		double[] bang = CauHinh.tyLe(100).clone();
		if (!ten.startsWith("zombie")) { // phantom, cướp bóc nằm trong chiManh: phần yếu dồn sang thường
			bang[1] += bang[0];
			bang[0] = 0;
		}
		boolean ok = tong >= 600;
		StringBuilder s = new StringBuilder(tong + " con: ");
		for (Hang h : Hang.values()) {
			double pt = c[h.ordinal()] * 100.0 / Math.max(1, tong);
			ok &= Math.abs(pt - bang[h.ordinal()]) < 7;
			s.append(String.format(Locale.ROOT, "%s %.1f%% (bang %.0f)  ", h.ten(), pt, bang[h.ordinal()]));
		}
		kiem(ten + " ngay 100 duoc quay hang", ok, s);
	}

	private void longSinh() {
		BlockPos o = GOC.offset(24, 1, 8);
		AABB quanh = new AABB(o).inflate(10);
		NguoiThu p = new NguoiThu(w, giua(o.above()));
		w.players().add(p);
		Ngay.ep(100);
		int tong = 0;
		int coHang = 0;
		try {
			w.setBlock(o, Blocks.SPAWNER.defaultBlockState(), 2);
			var be = (SpawnerBlockEntity) w.getBlockEntity(o);
			be.setEntityId(EntityTypes.ZOMBIE, w.getRandom());
			for (int i = 0; i < 90000 && tong < 150; i++) {
				be.getSpawner().serverTick(w, o);
				if (i % 100 != 99) continue;
				for (Mob m : w.getEntitiesOfClass(Mob.class, quanh, e -> true)) {
					tong++;
					if (XepHang.cua(m) != null || m.getAttribute(Attributes.MAX_HEALTH).getModifiers().stream().anyMatch(x -> x.id().getNamespace().equals("dqquai"))) coHang++;
					m.discard();
				}
			}
			kiem("long sinh quai, ngay 100: khong con nao co hang", tong >= 100 && coHang == 0, coHang + "/" + tong);
			w.setBlock(o, Blocks.TRIAL_SPAWNER.defaultBlockState(), 2);
			var tb = (TrialSpawnerBlockEntity) w.getBlockEntity(o);
			tb.setEntityId(EntityTypes.HUSK, w.getRandom());
			tong = 0;
			for (int i = 0; i < 400; i++) {
				tb.getTrialSpawner().spawnMob(w, o);
				for (Mob m : w.getEntitiesOfClass(Mob.class, quanh, e -> true)) {
					tong++;
					if (XepHang.cua(m) != null) coHang++;
					m.discard();
				}
			}
			kiem("long thu thach, ngay 100: khong con nao co hang", tong > 50 && coHang == 0, coHang + "/" + tong);
			for (int i = 0; i < 60; i++) lenh("summon zombie " + (o.getX() + 0.5) + " " + (o.getY() + 1) + " " + (o.getZ() + 0.5));
			var goi = w.getEntitiesOfClass(Mob.class, quanh, e -> true);
			kiem("lenh summon: khong con nao co hang", goi.size() >= 60 && goi.stream().allMatch(m -> XepHang.cua(m) == null), goi.size() + " con");
			goi.forEach(Entity::discard);
			Mob boss = sinh(EntityTypes.ZOMBIE, null, o);
			boss.addTag("dqboss.thu");
			kiem("quai co the dqboss khong duoc xep hang", !XepHang.duoc(boss) && XepHang.duoc(sinh(EntityTypes.ZOMBIE, null, o)), "");
		} finally {
			w.setBlock(o, Blocks.AIR.defaultBlockState(), 2);
			w.players().remove(p);
			Ngay.tinh(w.getServer());
		}
	}

	/** Máu thật và số máu người chơi không giáp mất mỗi đòn, đã gồm độ khó theo ngày của quantri. */
	private void chiSo() throws Exception {
		BlockPos o = GOC.offset(8, 0, 8);
		Map<String, EntityType<? extends Mob>> loai = new LinkedHashMap<>();
		loai.put("zombie", EntityTypes.ZOMBIE);
		loai.put("skeleton", EntityTypes.SKELETON);
		loai.put("spider", EntityTypes.SPIDER);
		StringBuilder sai = new StringBuilder();
		for (var l : loai.entrySet()) {
			double mauGoc = sinh(l.getValue(), null, o).getMaxHealth();
			double goc = 0;
			for (int ngay : new int[] {1, 50, 100}) {
				int bac = bacCuaNgay(ngay);
				epBac(bac);
				StringBuilder s = new StringBuilder();
				double tbMau = 0;
				double tbDon = 0;
				double[] tyLe = CauHinh.tyLe(ngay);
				double thuong = matMau(nguoi(), don(sinh(l.getValue(), null, o)), 4);
				if (ngay == 1) goc = thuong;
				for (Hang h : Hang.values()) {
					Mob m = sinh(l.getValue(), h, o);
					double st = matMau(nguoi(), don(m), 4);
					double hieuLuc = m.getMaxHealth() / (1 - 0.025 * bac); // người chơi đánh yếu đi theo bậc
					s.append(String.format(Locale.ROOT, "%s %.1f mau, %.2f/don | ", h.ten(), m.getMaxHealth(), st));
					tbMau += tyLe[h.ordinal()] / 100 * hieuLuc;
					tbDon += tyLe[h.ordinal()] / 100 * st;
					if (goc <= 0 || Math.abs(m.getMaxHealth() - mauGoc * h.mau) > 0.01 || Math.abs(st - goc * h.satThuong * (1 + 0.04 * bac)) > 0.03) sai.append(l.getKey()).append(' ').append(ngay).append(' ').append(h).append("; ");
				}
				ghi("%s ngay %d (do kho bac %d): %strung binh: mau quy doi %.1f (goc %.0f), %.2f/don (goc %.2f)", l.getKey(), ngay, bac, s, tbMau, mauGoc, tbDon, goc);
			}
		}
		epBac(0);
		kiem("mau = goc x hang; don = goc x hang x do kho", sai.isEmpty(), sai);
		var t = sinh(EntityTypes.CREEPER, null, o);
		var c = sinh(EntityTypes.CREEPER, Hang.HUNGTHAN, o);
		double t1 = matMau(nguoi(), w.damageSources().explosion(t, t), 8);
		double c1 = matMau(nguoi(), w.damageSources().explosion(c, c), 8); // 10 thì đủ hạ gục, mà gục giữ lại nửa máu
		kiem("creeper hung than: no dau hon dung he so, khong mang hieu ung", Math.abs(c1 / t1 - Hang.HUNGTHAN.satThuong) < 0.02 && c.getActiveEffects().isEmpty(), t1 + " -> " + c1);
	}

	/** Đòn thường của quái; xương thì là mũi tên bay 1,6 khối mỗi tick. */
	private DamageSource don(Mob m) {
		if (m.getType() != EntityTypes.SKELETON) return w.damageSources().mobAttack(m);
		Arrow a = new Arrow(w, m, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
		a.setDeltaMovement(1.6, 0, 0);
		return w.damageSources().arrow(a, m);
	}

	// ---------- 2. Farm ----------
	private void moiTruong() {
		BlockPos o = GOC.offset(8, 0, 8);
		var n = w.damageSources();
		int lech = 0;
		StringBuilder song = new StringBuilder();
		for (var t : List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.SPIDER, EntityTypes.CREEPER, EntityTypes.HUSK, EntityTypes.STRAY)) {
			for (Hang h : Hang.values()) {
				Mob m = sinh(t, h, o);
				m.causeFallDamage(23, 1, n.fall());
				if (!m.isDeadOrDying()) song.append(EntityType.getKey(t)).append(' ').append(h).append(" con ").append(m.getHealth()).append("; ");
				// rơi 22 khối: loài 20 máu còn đúng 1 máu trong Minecraft gốc
				Mob a = sinh(t, null, o);
				Mob b = sinh(t, h, o);
				a.causeFallDamage(22, 1, n.fall());
				b.causeFallDamage(22, 1, n.fall());
				if (Math.abs(a.getHealth() - b.getHealth()) > 0.01) lech++;
			}
		}
		kiem("roi 23 khoi: chet het moi hang", song.isEmpty(), song);
		kiem("roi 22 khoi: con dung so mau nhu quai thuong", lech == 0, lech + " con lech");
		var golem = EntityTypes.IRON_GOLEM.create(w, EntitySpawnReason.COMMAND);
		Map<String, Supplier<DamageSource>> nguon = new LinkedHashMap<>();
		nguon.put("dung nham 4", n::lava);
		nguon.put("chay 1", n::onFire);
		nguon.put("ngat 1", n::inWall);
		nguon.put("chen 6", n::cramming);
		nguon.put("duoi nuoc 2", n::drown);
		nguon.put("khoi magma 1", n::hotFloor);
		nguon.put("golem 15", () -> n.mobAttack(golem));
		for (var x : nguon.entrySet()) {
			float d = Float.parseFloat(x.getKey().replaceAll("\\D", ""));
			int[] c = new int[5];
			for (Hang h : Hang.values()) {
				Mob m = sinh(EntityTypes.ZOMBIE, h, o);
				while (!m.isDeadOrDying() && c[h.ordinal()] < 60) {
					matMau(m, x.getValue().get(), d);
					c[h.ordinal()]++;
				}
			}
			kiem(x.getKey() + ": moi hang chet sau cung so don", Arrays.stream(c).allMatch(v -> v == c[1]) && c[1] < 60, Arrays.toString(c));
		}
	}

	private final List<Mob> dangRoi = new ArrayList<>();

	private void roiThat() {
		int i = 0;
		for (var t : List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.SPIDER, EntityTypes.CREEPER)) {
			for (int k = 0; k < 15; k++, i++) {
				Mob m = sinh(t, Hang.values()[k % 5], GOC.offset(33 + (i % 15) * 2, 23, 1 + (i / 15) * 4));
				m.setPos(m.getX(), m.getY() + 0.2, m.getZ());
				w.addFreshEntity(m);
				dangRoi.add(m);
			}
		}
	}

	private void ketQuaRoi() {
		long con = dangRoi.stream().filter(Entity::isAlive).count();
		kiem("60 con (du 5 hang) roi that 23 khoi: chet het", con == 0, con + " con song");
		dangRoi.clear();
		donQuai();
	}

	private void luuNap() {
		Mob z = sinh(EntityTypes.ZOMBIE, Hang.HUNGTHAN, GOC.offset(8, 0, 8));
		w.addFreshEntity(z);
		double truoc = z.getMaxHealth();
		z.setHealth(20);
		Mob nap = napLai(z);
		kiem("nap lai: giu hang, khong cong don", nap != null && XepHang.cua(nap) == Hang.HUNGTHAN && nap.getMaxHealth() == truoc && Math.abs(nap.getHealth() - 20) < 0.02, truoc + " -> " + (nap == null ? null : nap.getMaxHealth() + ", mau " + nap.getHealth()));
		if (nap == null) return;
		Mob d = nap.convertTo(EntityTypes.DROWNED, ConversionParams.single(nap, true, true), x -> {});
		kiem("chuyen thanh drowned: ve quai thuong", d != null && XepHang.cua(d) == null && d.getMaxHealth() == 20 && d.getActiveEffects().isEmpty() && d.getScale() == 1, d == null ? null : d.getMaxHealth() + " " + d.entityTags() + d.getActiveEffects());
		if (d != null) d.discard();
	}

	// ---------- Farm chỉ mạnh, thưởng theo hạng ----------
	private void chiManh() {
		BlockPos ngoai = GOC.offset(8, 0, 8), trong = GOC.offset(24, 0, 8);
		Mob z = sinh(EntityTypes.ZOMBIE, null, ngoai), zt = sinh(EntityTypes.ZOMBIE, null, trong);
		kiem("zombie: ngoai troi duoc yeu, trong phong thi khong", XepHang.chinh(z, Hang.YEU) == Hang.YEU && XepHang.chinh(zt, Hang.YEU) == Hang.THUONG && XepHang.chinh(zt, Hang.KHOE) == Hang.KHOE, "");
		StringBuilder sai = new StringBuilder();
		for (var t : List.of(EntityTypes.ENDERMAN, EntityTypes.ZOMBIFIED_PIGLIN, EntityTypes.CREEPER, EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.GUARDIAN, EntityTypes.BLAZE, EntityTypes.WITCH, EntityTypes.CAVE_SPIDER, EntityTypes.DROWNED)) {
			Mob m = sinh(t, null, ngoai);
			if (!XepHang.duoc(m) || XepHang.chinh(m, Hang.YEU) != Hang.THUONG) sai.append(EntityType.getKey(t)).append(' ');
		}
		kiem("loai farm ngoai troi: duoc quay hang va khong yeu", sai.isEmpty(), sai);
		Mob p = sinh(EntityTypes.ZOMBIFIED_PIGLIN, Hang.HUNGTHAN, ngoai);
		kiem("piglin xac song hung than van trung lap", p instanceof NeutralMob n && !n.isAngry() && p.getTarget() == null, p);
	}

	/** Người hạ một con, trả về tổng XP rơi ra. */
	private int ha(NguoiThu p, Mob m) {
		donQuai();
		m.snapTo(GOC.getX() + 8.5, GOC.getY(), GOC.getZ() + 8.5, 0, 0); // enderman rơi xong có thể đã dịch chuyển
		if (w.getEntity(m.getId()) == null) w.addFreshEntity(m);
		m.setHealth(0.1f); // MCEndgame tự tính đòn của người giả rất nhỏ, chỉ cần đòn kết liễu
		danhChet(m, w.damageSources().playerAttack(p));
		return w.getEntitiesOfClass(ExperienceOrb.class, khu(), e -> true).stream().mapToInt(ExperienceOrb::getValue).sum(); // mod Clumps gộp hạt: getValue là tổng
	}

	private void farmThuong() {
		BlockPos o = GOC.offset(8, 0, 8);
		var n = w.damageSources();
		NguoiThu p = nguoi();
		Mob goc = sinh(EntityTypes.ENDERMAN, null, o), manh = sinh(EntityTypes.ENDERMAN, Hang.HUNGTHAN, o);
		goc.causeFallDamage(42, 1, n.fall());
		manh.causeFallDamage(42, 1, n.fall());
		kiem("farm roi enderman: hung than con mau nhu goc", !manh.isDeadOrDying() && Math.abs(manh.getHealth() - goc.getHealth()) < 0.02 && goc.getHealth() <= 2, goc.getHealth() + " / " + manh.getHealth());
		kiem("roi xong ve thuong nhung giu phan thuong", XepHang.cua(manh) == null && XepHang.thuong(manh) == Hang.HUNGTHAN, manh.entityTags());
		float[] sau = new float[4];
		w.players().add(p);
		try {
			for (int i = 0; i < 4; i++) {
				if (i == 3) w.players().remove(p); // không ai chờ ở đáy
				Mob e = sinh(EntityTypes.ENDERMAN, i == 1 ? Hang.HUNGTHAN : null, o);
				e.causeFallDamage(i == 2 ? 60 : 43, 1, n.fall());
				sau[i] = e.getHealth();
			}
		} finally {
			w.players().remove(p);
		}
		kiem("enderman roi qua da vai khoi: con 1 mau khi co nguoi o day, van chet khi gieng qua sau hoac khong co nguoi", Math.abs(sau[0] - 1) < 0.05 && Math.abs(sau[1] - 1) < 0.05 && sau[2] <= 0 && sau[3] <= 0, Arrays.toString(sau));
		quenHiem();
		int thuong = ha(p, goc);
		int sauRoi = ha(p, manh);
		kiem("chem con da roi: XP cua hung than", thuong > 0 && sauRoi >= thuong * heSo(Hang.HUNGTHAN) && sauRoi <= thuong * 20, thuong + " -> " + sauRoi);
		int[] xp = new int[5];
		for (Hang h : Hang.values()) xp[h.ordinal()] = ha(p, sinh(EntityTypes.ENDERMAN, h, o));
		kiem("XP enderman tang theo hang, toi thieu x2 x4 x8", xp[1] > 0 && xp[2] >= xp[1] * 2 && xp[3] >= xp[1] * 4 && xp[4] >= xp[1] * 8, Arrays.toString(xp));
		double[] cu = {Hang.HUNGTHAN.kimCuong, Hang.HUNGTHAN.sach};
		int kc = 0, sach = 0;
		try {
			Hang.HUNGTHAN.kimCuong = 1;
			Hang.HUNGTHAN.sach = 0;
			quenHiem();
			for (int i = 0; i < 3; i++) {
				ha(p, sinh(EntityTypes.ENDERMAN, Hang.HUNGTHAN, o));
				kc += dem(Items.DIAMOND);
			}
			Hang.HUNGTHAN.kimCuong = 0;
			Hang.HUNGTHAN.sach = 1;
			quenHiem();
			ha(p, sinh(EntityTypes.ENDERMAN, Hang.HUNGTHAN, o));
			sach = dem(Items.ENCHANTED_BOOK);
		} finally {
			Hang.HUNGTHAN.kimCuong = cu[0];
			Hang.HUNGTHAN.sach = cu[1];
			quenHiem();
		}
		kiem("mon hiem co thoi gian nghi: 3 con chi 1 kim cuong", kc == 1, kc);
		kiem("hung than roi duoc sach phu phep", sach == 1, sach);
		donQuai();
	}

	private static void quenHiem() {
		XepHang.lanHiem.clear();
		XepHang.choHiem.clear();
	}

	// ---------- G9: đồ hiếm theo chỗ ----------
	/** Một con hung thần chết ở o, người p hạ; true = món hiếm có rơi. Bỏ nhịp nghỉ 180 giây để chỉ xét chỗ. */
	private boolean raMon(NguoiThu p, ServerLevel tg, BlockPos o) {
		XepHang.lanHiem.remove(p.getUUID());
		Mob m = EntityTypes.ZOMBIE.create(tg, EntitySpawnReason.COMMAND);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		XepHang.quaHiem(tg, m, p, Hang.HUNGTHAN);
		return XepHang.lanHiem.containsKey(p.getUUID());
	}

	/** Hàng chờ ghi của sổ đo (của mod chung, không công khai). */
	@SuppressWarnings("unchecked")
	private static java.util.Collection<String> sodoCho() {
		try {
			var f = dqchung.SoDo.class.getDeclaredField("CHO");
			f.setAccessible(true);
			return (java.util.Collection<String>) f.get(null);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** Số dòng "một viên kim cương từ quái"; thứ tự khoá trong dòng không cố định. */
	private static long dongSoDo(java.util.Collection<String> ds) {
		return ds.stream().filter(x -> x.contains("\"su\":\"monquy\"") && x.contains("\"nguon\":\"quai\"") && x.contains("\"mon\":\"minecraft:diamond\"") && x.contains("\"so\":1")).count();
	}

	private void theoCho() {
		BlockPos o = GOC.offset(8, 0, 8);
		NguoiThu p = nguoi(), q = nguoi();
		double[] cu = {Hang.HUNGTHAN.kimCuong, Hang.HUNGTHAN.sach};
		boolean batCu = CongTac.bat("g9");
		try {
			Hang.HUNGTHAN.kimCuong = 1;
			Hang.HUNGTHAN.sach = 0;
			CongTac.dat("g9", true);
			quenHiem();
			donQuai();
			var sodo = sodoCho();
			long truoc = dongSoDo(sodo);
			boolean dau = raMon(p, w, o), lai = raMon(p, w, o);
			kiem("so do: mon hiem tu quai ghi nguon quai, chi khi roi that", dongSoDo(sodo) == truoc + 1, dongSoDo(sodo) - truoc);
			kiem("g9: cho moi thi roi, cung cho thi thoi, khong tinh luot nghi", dau && !lai && dem(Items.DIAMOND) == 1 && XepHang.choHiem.get(p.getUUID()).size() == 1, dau + " " + lai + " " + dem(Items.DIAMOND));
			boolean gan = raMon(p, w, o.offset(64, 0, 0)), xa = raMon(p, w, o.offset(65, 0, 0));
			kiem("g9: cach 64 khoi van chan, 65 khoi thi roi", !gan && xa, gan + " " + xa);
			raMon(p, w, o);
			var tin = p.tin.stream().filter(c -> c.getString().contains("hết đồ hiếm")).toList();
			kiem("g9: bao dung mot dong, co qt:hien", tin.size() == 1 && "qt:hien".equals(tin.get(0).getStyle().getInsertion()), tin.stream().map(Component::getString).toList());
			kiem("g9: nguoi khac cung cho van roi", raMon(q, w, o), q.tin.size());
			var ds = XepHang.choHiem.get(p.getUUID());
			ds.clear();
			long nay = w.getGameTime();
			ds.add(new XepHang.ChoHiem(Level.END, o.getX() + 0.5, o.getY(), o.getZ() + 0.5, nay));
			kiem("g9: cho o chieu khac khong tinh", raMon(p, w, o), "");
			ds.clear();
			ds.add(new XepHang.ChoHiem(w.dimension(), o.getX() + 0.5, o.getY(), o.getZ() + 0.5, nay - XepHang.CHO_NHO));
			boolean vua = raMon(p, w, o);
			ds.clear();
			ds.add(new XepHang.ChoHiem(w.dimension(), o.getX() + 0.5, o.getY(), o.getZ() + 0.5, nay - XepHang.CHO_NHO - 1));
			boolean qua = raMon(p, w, o);
			kiem("g9: nho dung 24000 tick roi quen", !vua && qua, vua + " " + qua);
			quenHiem();
			for (int i = 0; i < 10; i++) {
				ds = XepHang.choHiem.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
				raMon(p, w, o.offset(0, i * 70, 0));
			}
			kiem("g9: nho toi da 8 cho, bo cho cu nhat", ds.size() == 8 && ds.peekFirst().y() == o.getY() + 140 && raMon(p, w, o), ds.size() + " cho dau y=" + ds.peekFirst().y());
			CongTac.dat("g9", false);
			quenHiem();
			kiem("tat g9: cung cho roi lien tiep nhu cu", raMon(p, w, o) && raMon(p, w, o) && XepHang.choHiem.isEmpty(), XepHang.choHiem.size());
		} finally {
			Hang.HUNGTHAN.kimCuong = cu[0];
			Hang.HUNGTHAN.sach = cu[1];
			CongTac.dat("g9", batCu);
			quenHiem();
			donQuai();
		}
	}

	/** Một lượt 1 giờ game: cứ 10 tick một con ngày 70 bị một người đứng yên hạ. {số con, món hiếm, đồ thường, xp, dòng báo} */
	private final long[] gio = new long[5];
	private long gioTu;
	private int nhipGio;
	private NguoiThu nguoiGio;

	private void gioBatDau(boolean bat) {
		CongTac.dat("g9", bat);
		quenHiem();
		donQuai();
		Arrays.fill(gio, 0);
		nguoiGio = nguoi();
		nhipGio = 0;
		gioTu = w.getGameTime();
		lenh("tick sprint 72000");
	}

	private boolean gioXong() {
		if (nhipGio++ % 10 == 0) {
			Ngay.ep(70);
			Mob m = sinh(EntityTypes.ZOMBIE, null, GOC.offset(8, 0, 8));
			XepHang.sinhTuNhien(m);
			m.setNoAi(true);
			w.addFreshEntity(m);
			m.setHealth(0.1f);
			Long truoc = XepHang.lanHiem.get(nguoiGio.getUUID());
			danhChet(m, w.damageSources().playerAttack(nguoiGio));
			if (!m.isDeadOrDying()) return false;
			gio[0]++;
			if (!java.util.Objects.equals(truoc, XepHang.lanHiem.get(nguoiGio.getUUID()))) gio[1]++;
			for (ItemEntity i : w.getEntitiesOfClass(ItemEntity.class, khu(), e -> true)) {
				if (!i.getItem().is(Items.DIAMOND) && !i.getItem().is(Items.ENCHANTED_BOOK)) gio[2] += i.getItem().getCount();
				i.discard();
			}
			for (ExperienceOrb x : w.getEntitiesOfClass(ExperienceOrb.class, khu(), e -> true)) {
				gio[3] += x.getValue();
				x.discard();
			}
		}
		return w.getGameTime() - gioTu >= 72000;
	}

	private void theoGio() {
		dat = 0;
		hong = 0;
		giuChunk(true);
		boolean batCu = CongTac.bat("g9");
		long[] truoc = new long[5];
		viec.add(new Buoc("dung san", () -> {
			lenh("gamerule spawn_mobs false");
			hop(GOC.offset(0, -1, 0), GOC.offset(15, -1, 15), Blocks.STONE);
		}, () -> w.isPositionEntityTicking(GOC)));
		viec.add(new Buoc("truoc (g9 tat): 1 gio", () -> gioBatDau(false), sau(20)));
		viec.add(new Buoc("sau (g9 bat): 1 gio", () -> {
			System.arraycopy(gio, 0, truoc, 0, 5);
			ghi("TRUOC: %d con, %d mon hiem, %d do thuong, %d xp", truoc[0], truoc[1], truoc[2], truoc[3]);
			gioBatDau(true);
		}, this::gioXong));
		viec.add(new Buoc("so sanh", () -> {
			long bao = nguoiGio.tin.stream().filter(c -> c.getString().contains("hết đồ hiếm")).count();
			ghi("SAU: %d con, %d mon hiem, %d do thuong, %d xp", gio[0], gio[1], gio[2], gio[3]);
			double lechDo = (gio[2] - truoc[2]) * 100.0 / truoc[2], lechXp = (gio[3] - truoc[3]) * 100.0 / truoc[3];
			kiem("mon hiem moi gio: truoc khoang 17, sau toi da 4", truoc[1] >= 13 && truoc[1] <= 20 && gio[1] >= 1 && gio[1] <= 4, truoc[1] + " -> " + gio[1]);
			kiem("do thuong lech duoi 5%", Math.abs(truoc[0] - gio[0]) < 10 && Math.abs(lechDo) < 5, String.format(Locale.ROOT, "%d -> %d (%+.2f%%)", truoc[2], gio[2], lechDo));
			kiem("xp lech duoi 5%", Math.abs(lechXp) < 5, String.format(Locale.ROOT, "%d -> %d (%+.2f%%)", truoc[3], gio[3], lechXp));
			kiem("g9: ca gio chi bao mot dong", bao == 1, bao);
			CongTac.dat("g9", batCu);
			quenHiem();
		}, this::gioXong));
		viec.add(new Buoc("don dep", this::donDep, sau(5)));
	}

	private static int heSo(Hang h) {
		return (int) h.xpHeSo;
	}

	private int dem(Item i) {
		return w.getEntitiesOfClass(ItemEntity.class, khu(), e -> e.getItem().is(i)).stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private Mob slime;

	private void slimeTach() {
		var s = (net.minecraft.world.entity.monster.cubemob.Slime) sinh(EntityTypes.SLIME, null, GOC.offset(8, 0, 8));
		s.setSize(4, true);
		XepHang.apDung(s, Hang.HUNGTHAN);
		kiem("slime to hung than: mau x1,8", Math.abs(s.getMaxHealth() - 16 * 1.8) < 0.1 && s.getHealth() == s.getMaxHealth(), s.getMaxHealth());
		w.addFreshEntity(s);
		s.kill(w);
		slime = s;
	}

	private void ketQuaSlime() {
		var con = w.getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.Slime.class, khu(), e -> e != slime && e.isAlive());
		kiem("slime tach con, con khong mang hang", !con.isEmpty() && con.stream().allMatch(c -> XepHang.thuong(c) == null && c.getMaxHealth() == c.getSize() * c.getSize()), con.stream().map(c -> c.getMaxHealth() + "" + c.entityTags()).toList());
		donQuai();
	}

	// ---------- The End ----------
	private static final BlockPos END = new BlockPos(4008, 90, 4008);

	private ServerLevel end() {
		return w.getServer().getLevel(Level.END);
	}

	private void endGiu(boolean giu) {
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) end().setChunkForced((END.getX() >> 4) + x, (END.getZ() >> 4) + z, giu);
	}

	private void endThu() {
		ServerLevel e = end();
		var r = e.getRandom();
		// dọn cả cột rồi đặt bệ mỏng 41x41 và một nền dày
		for (BlockPos q : BlockPos.betweenClosed(END.offset(-20, -2, -20), END.offset(20, 3, 20))) e.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
		for (BlockPos q : BlockPos.betweenClosed(END.offset(-20, 0, -20), END.offset(20, 0, 20))) e.setBlock(q, Blocks.COBBLESTONE.defaultBlockState(), 2);
		BlockPos cot = END.offset(5, 0, 5);
		BlockPos san = TheEnd.san(e, cot, r);
		kiem("the end: thay san mong tren be", san != null && san.getY() == END.getY() + 1, san);
		for (int y = -1; y >= -2; y--) e.setBlock(cot.offset(0, y, 0), Blocks.COBBLESTONE.defaultBlockState(), 2);
		boolean day = false;
		for (int i = 0; i < 200; i++) {
			BlockPos q = TheEnd.san(e, cot, r);
			day |= q != null && q.getY() == END.getY() + 1;
		}
		kiem("the end: nen day khong duoc sinh them", !day, "");
		// lớp nằm ngay trên sàn: ray không va chạm thì vẫn sinh được, thảm thì Minecraft gốc cũng từ chối
		for (int y = -1; y >= -2; y--) e.setBlock(cot.offset(0, y, 0), Blocks.AIR.defaultBlockState(), 2);
		e.setBlock(cot.above(), Blocks.RAIL.defaultBlockState(), 2);
		BlockPos ray = TheEnd.san(e, cot, r);
		kiem("the end: be trai ray van la cho dung", cot.above().equals(ray), ray);
		e.setBlock(cot.above(), Blocks.CARPET.white().defaultBlockState(), 2);
		BlockPos tham = cot.above();
		kiem("the end: tren tham Minecraft goc cung khong sinh", !e.noCollision(EntityTypes.ENDERMAN.getSpawnAABB(tham.getX() + 0.5, tham.getY(), tham.getZ() + 0.5)), "");
		e.setBlock(cot.above(), Blocks.AIR.defaultBlockState(), 2);
		NguoiThu p = new NguoiThu(e, giua(END.offset(0, 30, 0)));
		p.setPos(giua(END.offset(0, 30, 0)));
		boolean moiDen = TheEnd.dungYen(p, 0), daLau = TheEnd.dungYen(p, CauHinh.endDungYen * 20);
		p.setPos(giua(END.offset(20, 30, 0)));
		boolean vuaDi = TheEnd.dungYen(p, CauHinh.endDungYen * 20 + 20);
		p.setPos(giua(END.offset(0, 30, 0)));
		TheEnd.quenHet();
		kiem("the end: chi nguoi dung mot cho moi duoc sinh them", !moiDen && daLau && !vuaDi, moiDen + " " + daLau + " " + vuaDi);
		int sinh = 0;
		for (int i = 0; i < 300; i++) sinh += TheEnd.sinhQuanh(e, p);
		var ra = e.getEntitiesOfClass(Mob.class, new AABB(END).inflate(64, 64, 64), m -> m.entityTags().contains(TheEnd.THE));
		long tren = ra.stream().filter(m -> m.getType() == EntityTypes.ENDERMAN && Math.abs(m.getY() - END.getY() - 1) < 0.1).count();
		kiem("the end: enderman sinh tren be, dung tran", tren > 0 && sinh == CauHinh.endTran && ra.size() == sinh, "sinh " + sinh + ", tren be " + tren);
		ra.forEach(Entity::discard);
		for (BlockPos q : BlockPos.betweenClosed(END.offset(-20, -2, -20), END.offset(20, 3, 20))) e.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
		endGiu(false);
	}

	private BlockPos thanh;

	private void thanhGiu(boolean giu) {
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) end().setChunkForced((thanh.getX() >> 4) + x, (thanh.getZ() >> 4) + z, giu);
	}

	private void timThanh() {
		ServerLevel e = end();
		var loai = e.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.END_CITY);
		var thay = e.getChunkSource().getGenerator().findNearestMapStructure(e, HolderSet.direct(loai), END, 100, false);
		thanh = null;
		if (thay != null) {
			var moc = e.getChunk(thay.getFirst().getX() >> 4, thay.getFirst().getZ() >> 4).getStartForStructure(loai.value());
			if (moc != null && !moc.getPieces().isEmpty()) thanh = moc.getPieces().get(0).getBoundingBox().getCenter();
		}
		kiem("the end: tim thay end city", thanh != null, thanh);
		if (thanh != null) thanhGiu(true);
	}

	private void trongThanh() {
		if (thanh == null) return;
		ServerLevel e = end();
		// dọn một hốc giữa mảnh công trình rồi lát sàn một lớp: mọi điều kiện sinh đều đạt, chỉ khác là nằm trong công trình
		for (BlockPos q : BlockPos.betweenClosed(thanh.offset(-2, -3, -2), thanh.offset(2, 3, 2))) e.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
		for (BlockPos q : BlockPos.betweenClosed(thanh.offset(-2, -1, -2), thanh.offset(2, -1, 2))) e.setBlock(q, Blocks.PURPUR_BLOCK.defaultBlockState(), 2);
		NguoiThu p = new NguoiThu(e, giua(thanh.above(40)));
		p.setPos(giua(thanh.above(40)));
		boolean du = SpawnPlacements.isSpawnPositionOk(EntityTypes.ENDERMAN, e, thanh) && e.noCollision(EntityTypes.ENDERMAN.getSpawnAABB(thanh.getX() + 0.5, thanh.getY(), thanh.getZ() + 0.5));
		int sinh = 0;
		for (int i = 0; i < 50; i++) if (TheEnd.sinh(e, thanh, p)) sinh++;
		kiem("the end: trong end city khong sinh them", du && sinh == 0, "du dieu kien " + du + ", sinh " + sinh);
		e.getEntitiesOfClass(Mob.class, new AABB(thanh).inflate(8), m -> m.entityTags().contains(TheEnd.THE)).forEach(Entity::discard);
		thanhGiu(false);
	}

	/** Lưu ra NBT, bỏ con cũ, nạp lại như khi chunk được nạp. */
	private Mob napLai(Mob z) {
		return nap(doChunk(z));
	}

	/** Như khi chunk bị dỡ: lưu rồi rời thế giới. */
	private CompoundTag doChunk(Mob z) {
		var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, w.registryAccess());
		z.save(out);
		z.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
		return out.buildResult();
	}

	private Mob nap(CompoundTag tep) {
		var m = (Mob) EntityType.loadEntityRecursive(TagValueInput.create(ProblemReporter.DISCARDING, w.registryAccess(), tep), w, EntitySpawnReason.LOAD, e -> e);
		m.setUUID(UUID.randomUUID());
		return w.addFreshEntity(m) ? m : null;
	}

	// ---------- 3. Xác sống ----------
	private static Mob goiXacSong(Player p) throws Exception {
		return (Mob) Class.forName("net.petemc.zombifiedplayer.entity.ZombifiedPlayerEntity").getMethod("spawnZombifiedPlayer", Player.class, DamageSource.class).invoke(null, p, p.damageSources().generic());
	}

	private ItemStack[] netherite() {
		return new ItemStack[] {mon(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5), mon(Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4), mon(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4),
			mon(Items.NETHERITE_LEGGINGS, Enchantments.PROTECTION, 4), mon(Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4), new ItemStack(Items.SHIELD)};
	}

	private void xacSong() throws Exception {
		BlockPos o = GOC.offset(8, 0, 8);
		NguoiThu p = nguoi();
		p.mac(netherite());
		// chết thật vì zombie, đi qua ServerPlayer.die của game
		Mob ke = sinh(EntityTypes.ZOMBIE, null, o);
		w.addFreshEntity(ke);
		p.setHealth(0.01f);
		matMau(p, w.damageSources().mobAttack(ke), 50);
		kiem("bi zombie danh het mau: moi guc, chua sinh xac song", Guc.dangGuc(p) && w.getEntitiesOfClass(Mob.class, new AABB(o).inflate(6), XacSong::la).isEmpty(), p.getHealth());
		// hết giờ không ai cứu: đúng đòn mà Hardcore Revival tự đánh lúc đó
		matMau(p, new DamageSource(w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.parse("hardcorerevival:not_rescued_in_time"))), ke), Float.MAX_VALUE);
		ke.discard();
		var ra = w.getEntitiesOfClass(Mob.class, new AABB(o).inflate(6), XacSong::la);
		kiem("het gio khong ai cuu, chet that: sinh dung 1 xac song", p.isDeadOrDying() && ra.size() == 1, "con " + p.getHealth() + " mau, " + ra);
		if (ra.isEmpty()) return;
		Mob z = ra.getFirst();
		kiem("mac du 6 mon sao", EquipmentSlot.VALUES.stream().filter(s -> XacSong.laSao(z.getItemBySlot(s))).count() == 6 && z.getMainHandItem().is(Items.NETHERITE_SWORD) && z.getItemBySlot(EquipmentSlot.CHEST).hasFoil(), z.getMainHandItem() + ", ten " + z.getName().getString());
		kiem("nguoi chet van giu do that", p.getMainHandItem().isEnchanted() && !XacSong.laSao(p.getMainHandItem()), p.getMainHandItem());
		kiem("do sao khong co chi so, khong bua", z.getAttributeValue(Attributes.ARMOR) == 0 && !z.getMainHandItem().isEnchanted() && z.getWeaponItem().isEmpty(), "giap " + z.getAttributeValue(Attributes.ARMOR) + ", mau " + z.getMaxHealth());
		goiXacSong(p);
		kiem("moi nguoi toi da " + CauHinh.xsToiDa + " con", XacSong.dem(p.getUUID()) == CauHinh.xsToiDa && !z.isAlive(), XacSong.dem(p.getUUID()));
		Mob a = goiXacSong(p);
		double mau = a.getMaxHealth();
		Mob nap = napLai(a);
		kiem("nap lai chunk: van la xac song, giu mau va do sao", nap != null && XacSong.la(nap) && nap.getMaxHealth() == mau && XacSong.laSao(nap.getMainHandItem()), mau + " -> " + (nap == null ? null : nap.getMaxHealth()));
		if (nap != null) {
			List.copyOf(nap.entityTags()).stream().filter(t -> t.startsWith("dqquai.tan.")).forEach(nap::removeTag);
			nap.addTag("dqquai.tan.1");
			kiem("qua han luc chunk nghi: nap lai thi bien mat", napLai(nap) == null, "");
		}
		kiem("vat pham sao khong vao duoc the gioi", !w.addFreshEntity(new ItemEntity(w, o.getX(), o.getY() + 1, o.getZ(), XacSong.sao(new ItemStack(Items.NETHERITE_SWORD)))), "");

		var n = w.damageSources();
		int xp = xp();
		for (int kieu = 0; kieu < 6; kieu++) {
			NguoiThu q = nguoi();
			q.mac(netherite());
			Mob x = goiXacSong(q);
			switch (kieu) {
				case 0 -> danhChet(x, n.playerAttack(q));
				case 1 -> danhChet(x, n.lava());
				case 2 -> danhChet(x, n.fellOutOfWorld());
				case 3 -> x.kill(w);
				case 4 -> x.discard();
				default -> {
					x.setCanPickUpLoot(true); // kể cả khi nó đổi sang món nhặt được, món sao đang cầm cũng không rơi
					x.equipItemIfPossible(w, new ItemStack(Items.DIAMOND_AXE));
					danhChet(x, n.playerAttack(q));
				}
			}
		}
		kiem("ha bang tay nguoi choi: co kinh nghiem thuong", xp() - xp >= 2 * CauHinh.xsXp, "+" + (xp() - xp));
	}

	private int xp() {
		return w.getEntitiesOfClass(ExperienceOrb.class, khu(), e -> true).stream().mapToInt(ExperienceOrb::getValue).sum();
	}

	private void danhChet(Mob x, DamageSource s) {
		for (int i = 0; i < 100 && !x.isDeadOrDying(); i++) {
			x.tickCount++;
			matMau(x, s, 100);
		}
	}

	private void xacSongRoi() {
		var vat = w.getEntitiesOfClass(ItemEntity.class, khu(), e -> true).stream().map(ItemEntity::getItem).toList();
		kiem("6 kieu chet: khong mon sao nao roi", vat.stream().noneMatch(s -> XacSong.laSao(s) || s.getItem().toString().contains("netherite") || s.is(Items.SHIELD)), vat);
		kiem("qua thuong co roi", vat.stream().anyMatch(s -> s.is(Items.GOLDEN_CARROT)), "");
		donQuai();
	}

	/** Chết ở A, chunk A dỡ, chết ở B rồi quay lại A. */
	private void xacSongChunk() throws Exception {
		NguoiThu p = nguoi();
		p.mac(netherite());
		Mob a = goiXacSong(p);
		var tepA = doChunk(a);
		Mob b = goiXacSong(p);
		kiem("co con moi thi con cu o chunk da do khong vao lai duoc", nap(tepA) == null && b.isAlive() && XacSong.dem(p.getUUID()) == 1, XacSong.dem(p.getUUID()));
		var tepB = doChunk(b);
		Mob b1 = nap(tepB);
		kiem("con moi nhat ra vao chunk binh thuong", b1 != null && XacSong.dem(p.getUUID()) == 1, XacSong.dem(p.getUUID()));
		danhChet(b1, w.damageSources().lava());
		kiem("ha con moi roi thi con cu cung khong song lai", nap(tepA) == null, "");
		XacSong.quenHet(); // như vừa khởi động lại server: chỉ còn tag trên từng con
		Mob a2 = nap(tepA);
		Mob b2 = nap(tepB);
		int luc = XacSong.dem(p.getUUID());
		XacSong.moiGiay();
		kiem("khoi dong lai, nap con cu truoc con moi sau: trong 1 giay chi con con moi", a2 != null && !a2.isAlive() && b2 != null && b2.isAlive(), luc + " -> " + XacSong.dem(p.getUUID()));
		b2.discard();
		XacSong.quenHet();
		b2 = nap(tepB);
		kiem("khoi dong lai, nap con moi truoc: con cu bi chan", b2 != null && nap(tepA) == null, XacSong.dem(p.getUUID()));
		donQuai();
	}

	/** Quái thường đánh trước, xác sống đánh nhỉnh hơn 0,2 ngay sau đó; rồi một đòn sạch. */
	private void xacSongBatTu() throws Exception {
		NguoiThu p = nguoi();
		p.chiGhi = true;
		Mob z = goiXacSong(p);
		var t = w.damageSources().mobAttack(sinh(EntityTypes.ZOMBIE, null, GOC.offset(8, 0, 8)));
		double[] cu = {CauHinh.xsSan, CauHinh.xsTran};
		CauHinh.xsSan = CauHinh.xsTran = 0.16; // đòn xác sống cố định 3,2 máu, không thì ca kiểm đỏ xanh theo may rủi
		p.setHealth(p.getMaxHealth());
		double dau = matMau(p, t, 3);
		float truoc = p.getHealth();
		p.hurtServer(w, w.damageSources().mobAttack(z), 3.2f);
		double chen = truoc - p.getHealth();
		truoc = p.getHealth();
		p.hurtServer(w, w.damageSources().mobAttack(z), 3.2f);
		double lap = truoc - p.getHealth();
		double sach = matMau(p, w.damageSources().mobAttack(z), 3.2f);
		// Máy thử chơi khó nên đòn quái x1,5: phần nhỉnh hơn 0,2 đã là 0,30, con xác sống đứng trong thế giới còn chịu hệ số của mod khác
		// (đo 0,32-0,36). Cái cần bắt là nó không thành một đòn mới (từ 3,2 máu trở lên)
		kiem("don chen trong nua giay bat tu chi lay phan nhinh hon, don sach moi du luc", dau > 2.9 && chen > 0 && chen < 0.6 && lap == 0 && sach >= p.getMaxHealth() * CauHinh.xsSan - 0.01 && sach <= p.getMaxHealth() * CauHinh.xsTran + 0.01,
			String.format(Locale.ROOT, "zombie %.2f, chen %.2f, lap lai %.2f, don sach %.2f", dau, chen, lap, sach));
		CauHinh.xsSan = cu[0];
		CauHinh.xsTran = cu[1];
		donQuai();
	}

	/** Mọi món trong bộ mod, ở hai tay và ô giáp: chạy tick thật trên xác sống (đồ sao) và trên quái thường (đồ thật) để đối chiếu. */
	private void xacSongMon() throws Exception {
		BlockPos o = GOC.offset(8, 0, 8);
		Mob x = goiXacSong(nguoi());
		Mob t = sinh(EntityTypes.ZOMBIE, null, o);
		w.addFreshEntity(t);
		var chiSo = List.of(Attributes.MAX_HEALTH, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED, Attributes.KNOCKBACK_RESISTANCE);
		double[] goc = chiSo.stream().mapToDouble(x::getAttributeValue).toArray();
		List<String> thuong = new ArrayList<>();
		List<String> sai = new ArrayList<>();
		int n = 0;
		int loi = 0;
		for (Item i : BuiltInRegistries.ITEM) {
			if (i == Items.AIR) continue;
			String id = BuiltInRegistries.ITEM.getKey(i).toString();
			n++;
			for (Mob m : List.of(t, x)) {
				ItemStack s = new ItemStack(i);
				if (m == x) s = XacSong.sao(s);
				m.setItemSlot(EquipmentSlot.MAINHAND, s);
				m.setItemSlot(EquipmentSlot.OFFHAND, s.copy());
				var mac = s.get(DataComponents.EQUIPPABLE);
				boolean giap = mac != null && mac.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
				if (giap) m.setItemSlot(mac.slot(), s.copy());
				try {
					for (int k = 0; k < 3; k++) {
						m.setPos(giua(o));
						m.tick();
					}
				} catch (RuntimeException e) {
					if (m == x) sai.add(id + " nem " + e);
					else loi++;
				}
				if (!m.getActiveEffects().isEmpty()) (m == x ? sai : thuong).add(id + "=" + m.getActiveEffects().iterator().next().getEffect().getRegisteredName());
				if (m == x && !Arrays.equals(goc, chiSo.stream().mapToDouble(x::getAttributeValue).toArray())) sai.add(id + " doi chi so");
				m.removeAllEffects();
				m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				m.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
				if (giap) m.setItemSlot(mac.slot(), ItemStack.EMPTY);
				m.clearFire();
				m.setHealth(m.getMaxHealth());
			}
		}
		ghi("quai thuong mang do that bi/duoc hieu ung tu %d mon: %s (%d mon nem loi)", thuong.size(), thuong, loi);
		kiem(n + " mon, xac song mang ban sao: khong hieu ung, khong doi chi so", n > 1000 && sai.isEmpty() && x.isAlive(), sai);
		donQuai();
	}

	private static ItemStack monMod(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).map(ItemStack::new).orElse(ItemStack.EMPTY);
	}

	/** Chủ chết với bộ đồ d (có thể đang có thuốc), quay lại không thuốc, đánh toàn đòn đủ lực: {số đòn thật, số đòn thiết kế, phần trăm một đòn thật so với thiết kế}. */
	private int[] demDon(ItemStack[] d, boolean thuoc) throws Exception {
		NguoiThu p = new NguoiThu(w, giua(GOC.offset(8, 0, 8)), new UUID(0x7475_6b69L, 7));
		p.chiGhi = true;
		p.mac(d);
		if (thuoc) {
			p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 2000, 1));
			p.addEffect(new MobEffectInstance(MobEffects.HASTE, 2000, 1));
		}
		Mob z = goiXacSong(p);
		p.removeAllEffects();
		int can = z.entityTags().stream().filter(t -> t.startsWith("dqquai.don.")).mapToInt(t -> Integer.parseInt(t.substring(11))).findFirst().orElse(0);
		int n = 0;
		double mat = 0;
		while (!z.isDeadOrDying() && n < 90) {
			if (n < 3) z.tick(); // cho đồ sao có dịp phát hiệu ứng
			z.setPos(p.getX() + 1.5, p.getY(), p.getZ());
			p.setHealth(p.getMaxHealth());
			p.mac(Arrays.stream(d).map(ItemStack::copy).toArray(ItemStack[]::new)); // vài món gãy sau một đòn
			p.sanDanh();
			z.tickCount++;
			z.damageCooldownTime = 0;
			float truoc = z.getHealth();
			p.attack(z);
			if (n++ == 0) mat = truoc - z.getHealth();
		}
		z.discard();
		return new int[] {n, can, (int) Math.round(mat * can / z.getMaxHealth() * 100)};
	}

	private void xacSongDon() throws Exception {
		ItemStack nhan = monMod("new_ores_26_3_neo:onyx_ring");
		ItemStack guom = new ItemStack(Items.DIAMOND_SWORD);
		ItemStack trong = ItemStack.EMPTY;
		int[] a = demDon(new ItemStack[] {guom.copy()}, false);
		int[] b = demDon(new ItemStack[] {guom.copy()}, true);
		kiem("chet luc co Suc manh II va Haste II, quay lai khong thuoc: van dung so don", a[0] == a[1] && Arrays.equals(a, b), Arrays.toString(a) + " va " + Arrays.toString(b));
		if (!nhan.isEmpty()) {
			int[] c = demDon(new ItemStack[] {guom.copy(), trong, trong, trong, trong, nhan}, false);
			kiem("nhan onyx o tay trai: van dung so don", Arrays.equals(a, c), Arrays.toString(c));
		} else ghi("bo mod nay khong co nhan onyx");

		int tong = 0;
		int dung = 0;
		List<String> kho = new ArrayList<>();
		List<String> de = new ArrayList<>();
		for (Item i : BuiltInRegistries.ITEM) {
			ItemStack s = new ItemStack(i);
			var cs = s.get(DataComponents.ATTRIBUTE_MODIFIERS);
			if (cs == null || cs.modifiers().stream().noneMatch(m -> m.attribute().equals(Attributes.ATTACK_DAMAGE) && (m.slot() == EquipmentSlotGroup.MAINHAND || m.slot() == EquipmentSlotGroup.HAND || m.slot() == EquipmentSlotGroup.ANY))) continue;
			if (cs.modifiers().stream().anyMatch(m -> m.attribute().equals(Attributes.ATTACK_DAMAGE) && m.modifier().operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL && m.modifier().amount() <= -1)) continue; // thú bông: cầm lên là đánh không đau, không phải vũ khí
			String id = BuiltInRegistries.ITEM.getKey(i).toString();
			tong++;
			try {
				int[] k = demDon(new ItemStack[] {s}, false);
				if (k[0] == k[1]) dung++;
				else (k[0] > k[1] + 1 || k[2] > 134 ? kho : de).add(id + " " + k[0] + "/" + k[1] + " (" + k[2] + "%)");
			} catch (RuntimeException e) {
				kho.add(id + " nem " + e);
			}
		}
		ghi("vu khi lech thiet ke nhung trong gioi han: %s", de);
		kiem(tong + " vu khi: khong mon nao can hon thiet ke qua 1 don, khong nhat nao qua 4/3 don", tong > 30 && kho.isEmpty(), dung + " dung khit, " + de.size() + " lech it, sai: " + kho);
		for (String id : List.of("weaponsexpanded:diamond_katana", "xercatools:diamond_knife")) if (!monMod(id).isEmpty()) ghi("%s: %s", id, Arrays.toString(demDon(new ItemStack[] {monMod(id)}, false)));
		donQuai();
	}

	// ---------- 4. Pháo hoa ----------
	private final Map<String, List<FireworkRocketEntity>> phao = new LinkedHashMap<>();

	private void phaoHoa() {
		phao.clear();
		ItemStack s = new ItemStack(Items.FIREWORK_ROCKET);
		for (int i = 0; i < 40; i++) {
			Vec3 o = giua(GOC.offset(34 + i % 20, 20, 2 + i / 20 * 6));
			NguoiThu bay = new NguoiThu(w, o);
			bay.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
			bay.startFallFlying();
			ban("gan nguoi dang bay", new FireworkRocketEntity(w, s, bay));
			ban("gan nguoi khong bay", new FireworkRocketEntity(w, s, new NguoiThu(w, o.add(0, 0, 3))));
			ban("ban tu dat", new FireworkRocketEntity(w, null, o.x, o.y + 5, o.z, s));
		}
	}

	private void ban(String nhom, FireworkRocketEntity f) {
		w.addFreshEntity(f);
		phao.computeIfAbsent(nhom, k -> new ArrayList<>()).add(f);
	}

	private void ketQuaPhao() {
		Map<String, Double> tb = new LinkedHashMap<>();
		phao.forEach((k, l) -> {
			var st = l.stream().mapToInt(f -> f.tickCount).summaryStatistics();
			tb.put(k, st.getAverage());
			ghi("phao hoa %s: song trung binh %.1f tick (%d..%d), con lai %d", k, st.getAverage(), st.getMin(), st.getMax(), l.stream().filter(Entity::isAlive).count());
		});
		double dung = tb.get("gan nguoi khong bay");
		kiem("phao gan nguoi bay lau gap " + CauHinh.phaoHoa, Math.abs(tb.get("gan nguoi dang bay") / dung - CauHinh.phaoHoa) < 0.2, tb.get("gan nguoi dang bay") / dung);
		kiem("phao ban tu dat khong doi", Math.abs(tb.get("ban tu dat") / dung - 1) < 0.15, tb.get("ban tu dat") / dung);
		donQuai();
	}

	// ---------- 5. Tốc độ ----------
	private void tocDo() {
		BlockPos o = GOC.offset(8, 0, 8);
		NguoiThu p = nguoi();
		var n1 = w.damageSources().mobAttack(sinh(EntityTypes.ZOMBIE, null, o));
		var n2 = w.damageSources().mobAttack(sinh(EntityTypes.ZOMBIE, Hang.HUNGTHAN, o));
		int n = 200000;
		float rac = 0;
		for (int i = 0; i < n; i++) rac += XepHang.sauTru(p, n1, 3) + XepHang.sauTru(p, n2, 3); // làm nóng
		long t0 = System.nanoTime();
		for (int i = 0; i < n; i++) rac += XepHang.sauTru(p, n1, 3);
		long t1 = System.nanoTime();
		for (int i = 0; i < n; i++) rac += XepHang.sauTru(p, n2, 3);
		long t2 = System.nanoTime();
		List<Mob> ds = new ArrayList<>();
		for (int i = 0; i < 3000; i++) ds.add(sinh(EntityTypes.ZOMBIE, null, o));
		long t3 = System.nanoTime();
		ds.forEach(XepHang::sinhTuNhien);
		long t4 = System.nanoTime();
		for (int i = 0; i < 1000; i++) {
			XepHang.moiGiay();
			XacSong.moiGiay();
			Ngay.tinh(w.getServer());
		}
		double moiGiay = (System.nanoTime() - t4) / 1000.0 / 1e6;
		ghi("moi don: quai thuong %.0f ns, hung than %.0f ns; xep hang 1 con %.1f us (%s)", (t1 - t0) / (double) n, (t2 - t1) / (double) n, (t4 - t3) / 3000 / 1000.0, rac > 0);
		kiem("luc ranh: viec dinh ky duoi 0,3 ms", moiGiay < 0.3, String.format(Locale.ROOT, "%.4f ms moi giay", moiGiay));
	}

	// ---------- 6. Đấu tay đôi ----------
	/** Một trận: người giả đánh theo nhịp hồi đòn, có trễ tay và đánh trượt 15 %; xác sống dùng AI thật của nó. Không tính hồi máu, chí mạng, khiên, thức ăn. */
	private final class Tran {
		final String nhom;
		final NguoiThu p;
		final Mob z;
		final BlockPos o;
		final boolean lui;
		int tre = 5;
		int tick;
		int donTrung;
		int donNhan;
		float mauTruoc;
		String kq;

		Tran(String nhom, BlockPos o, boolean lui, ItemStack[] d) throws Exception {
			this.nhom = nhom;
			this.o = o;
			this.lui = lui;
			p = new NguoiThu(w, giua(o), new UUID(0x7475_6b69L, o.asLong()));
			p.chiGhi = true;
			p.mac(d);
			p.setHealth(p.getMaxHealth());
			z = goiXacSong(p);
			z.setPos(giua(o.offset(w.getRandom().nextBoolean() ? 3 : -4, 0, w.getRandom().nextInt(7) - 3)));
			mauTruoc = p.getHealth();
		}

		void nhip() {
			if (kq != null) return;
			tick++;
			p.nhip();
			z.setTarget(p);
			if (p.getHealth() < mauTruoc - 0.01) donNhan++;
			mauTruoc = p.getHealth();
			if (p.thua || p.isDeadOrDying()) kq = "thua";
			else if (z.isDeadOrDying()) kq = "thang";
			else if (tick > 1800 || z.isRemoved()) kq = "bo";
			if (kq != null) {
				z.discard();
				return;
			}
			double xa = p.distanceTo(z);
			boolean san = p.getAttackStrengthScale(0) >= 1;
			if (san && xa <= 3 && --tre <= 0) {
				if (w.getRandom().nextDouble() < 0.85) {
					float m = z.getHealth();
					p.attack(z);
					if (z.getHealth() < m) donTrung++;
				}
				p.resetAttackStrengthTicker();
				tre = 2 + w.getRandom().nextInt(5);
			}
			if (!lui) return;
			// đánh xong thì lùi (bằng nửa tốc độ đi bộ), hồi đòn xong mới áp vào
			double v = !san && xa < 3.2 ? 0.11 : san && xa > 2.8 ? -0.15 : 0;
			if (v == 0) return;
			Vec3 huong = p.position().subtract(z.position()).multiply(1, 0, 1).normalize();
			Vec3 moi = p.position().add(huong.scale(v)).add(huong.yRot((float) Math.PI / 2).scale(0.05));
			p.setPos(Math.clamp(moi.x, o.getX() - 4.5, o.getX() + 4.5), o.getY(), Math.clamp(moi.z, o.getZ() - 4.5, o.getZ() + 4.5));
		}
	}

	private final List<Tran> tran = new ArrayList<>();
	/** nhóm -> {thắng, tổng, đòn trúng, đòn nhận, tick, máu xác sống, bỏ} */
	private final Map<String, double[]> ketQua = new LinkedHashMap<>();

	private void dauTay(int ngay) throws Exception {
		tran.clear();
		Map<String, ItemStack[]> bo = new LinkedHashMap<>();
		bo.put("tay khong", new ItemStack[] {ItemStack.EMPTY});
		bo.put("do sat", new ItemStack[] {mon(Items.IRON_SWORD, null, 0), mon(Items.IRON_HELMET, null, 0), mon(Items.IRON_CHESTPLATE, null, 0), mon(Items.IRON_LEGGINGS, null, 0), mon(Items.IRON_BOOTS, null, 0)});
		bo.put("riu kim cuong III", new ItemStack[] {mon(Items.DIAMOND_AXE, Enchantments.SHARPNESS, 3), mon(Items.DIAMOND_HELMET, Enchantments.PROTECTION, 3), mon(Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 3), mon(Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 3), mon(Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 3)});
		bo.put("kiem netherite V", netherite());
		ItemStack katana = monMod("weaponsexpanded:diamond_katana");
		if (!katana.isEmpty()) bo.put("katana kim cuong + nhan onyx", new ItemStack[] {katana, mon(Items.DIAMOND_HELMET, null, 0), mon(Items.DIAMOND_CHESTPLATE, null, 0), mon(Items.DIAMOND_LEGGINGS, null, 0), mon(Items.DIAMOND_BOOTS, null, 0), monMod("new_ores_26_3_neo:onyx_ring")});
		int i = 0;
		for (int k = 0; k < 6; k++) {
			for (var b : bo.entrySet()) {
				for (boolean lui : new boolean[] {true, false}) {
					ItemStack[] d = Arrays.stream(b.getValue()).map(ItemStack::copy).toArray(ItemStack[]::new);
					tran.add(new Tran("ngay " + ngay + ", " + b.getKey() + (lui ? ", can than" : ", dung yen doi don"), san(i++), lui, d));
				}
			}
		}
	}

	private boolean dauXong() {
		tran.forEach(Tran::nhip);
		if (tran.stream().anyMatch(t -> t.kq == null)) return false;
		for (Tran t : tran) {
			double[] k = ketQua.computeIfAbsent(t.nhom, x -> new double[7]);
			if (t.kq.equals("thang")) k[0]++;
			if (t.kq.equals("bo")) k[6]++;
			k[1]++;
			k[2] += t.donTrung;
			k[3] += t.donNhan;
			k[4] += t.tick;
			k[5] += t.z.getMaxHealth();
		}
		donQuai();
		return true;
	}

	private void ketQuaDau() {
		double thang = 0;
		double tong = 0;
		for (var e : ketQua.entrySet()) {
			double[] k = e.getValue();
			ghi("dau %s: thang %.0f/%.0f = %.0f%% (bo %.0f), trung %.1f don, an %.1f don, %.1f giay, xac song %.0f mau", e.getKey(), k[0], k[1], k[0] * 100 / k[1], k[6], k[2] / k[1], k[3] / k[1], k[4] / k[1] / 20, k[5] / k[1]);
			if (!e.getKey().endsWith("can than")) continue;
			thang += k[0];
			tong += k[1];
		}
		kiem("danh can than thang khoang 70 %", thang / tong > 0.6 && thang / tong < 0.82, String.format(Locale.ROOT, "%.0f/%.0f = %.1f%%", thang, tong, thang * 100 / tong));
	}
}
