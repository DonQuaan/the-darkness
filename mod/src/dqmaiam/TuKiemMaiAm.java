package dqmaiam;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tự kiểm trọn vòng Mái Ấm qua đường người chơi (lệnh /maiam, nút của màn, chuột phải, phím G) với các lớp thật, chỉ có trên server thử (cần Carpet):
 * lệnh dq15-tukiem-maiam, kết quả ở log, dòng [Thu].
 */
final class TuKiemMaiAm {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "MaiAmTronA", TEN_B = "MaiAmTronB";
	private static final List<String> KHOA = List.of("maiam", "maiam.nep", "maiam.vang", "maiam.khach", "khu", "linh", "linh.satthuong");
	private static final Set<String> LOAI = Set.of("the", "dong", "thanh", "muc");
	private static final List<String> NUT = List.of("nang", "do", "nhan", "chung", "doi", "doi:xacnhan", "roi", "roi:xacnhan", "khoe", "bokhoe", "nep:thu", "nep:kho",
		"nep:xuong", "nep:ngu");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	/** Dòng lệnh trả về của lệnh người chơi chạy gần nhất. */
	private static final List<String> NGHE = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;
	private static long gioThu;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemMaiAm() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-maiam")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} maiam: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	/** Người chơi gõ lệnh. */
	private static void go(ServerPlayer p, String lenh) {
		NGHE.clear();
		CommandSource nghe = new CommandSource() {
			@Override
			public void sendSystemMessage(Component c) {
				NGHE.add(c.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withSource(nghe), lenh);
	}

	/** Bấm một nút của màn gửi gần nhất, đúng đường chữ bấm trong chat (tối đa 5 lần mỗi giây). */
	private static void bam(ServerPlayer p, String man, String nut) {
		go(p, "dq bam " + man + " " + nut);
	}

	/** Màn phím G (dựng bằng hàm của dqduan, gọi phản chiếu) có nút "maiam" không. */
	private static boolean coNut(ServerPlayer p) throws Exception {
		Method m = Class.forName("dqduan.Viec").getDeclaredMethod("man", ServerPlayer.class);
		m.setAccessible(true);
		for (JsonElement n : JsonParser.parseString(((Man) m.invoke(null, p)).json()).getAsJsonObject().getAsJsonArray("nut")) {
			if (n.getAsJsonObject().get("id").getAsString().equals("maiam")) return true;
		}
		return false;
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		return truong(lop, ten).get(null);
	}

	/** Số nano giây đồng hồ "maiam" của DemMs đã cộng trong kỳ; hoãn kỳ chốt để số không bị đặt lại giữa chừng. */
	private static long nano() throws Exception {
		truong(DemMs.class, "phutTruoc").setLong(null, Util.getMillis());
		Object d = ((Map<?, ?>) tinh(DemMs.class, "HE")).get("maiam");
		return d == null ? 0 : truong(d.getClass(), "cong").getLong(d);
	}

	private static Mob quai(ServerLevel w, double x, double y, double z) {
		Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(x, y, z, 0, 0);
		m.setNoAi(true);
		m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	private static void boQuai() {
		QUAI.forEach(Entity::discard);
		QUAI.clear();
	}

	/** Trung bình máu và hấp thụ mất qua 40 đòn, hồi đầy trước mỗi đòn. */
	private static double don(ServerLevel w, LivingEntity nan, DamageSource s) {
		double tong = 0;
		for (int i = 0; i < 40; i++) {
			nan.setHealth(nan.getMaxHealth());
			nan.setAbsorptionAmount(nan.getMaxAbsorption());
			nan.damageCooldownTime = 0;
			double truoc = nan.getHealth() + nan.getAbsorptionAmount();
			nan.hurtServer(w, s, 8);
			tong += truoc - nan.getHealth() - nan.getAbsorptionAmount();
		}
		nan.setHealth(nan.getMaxHealth());
		return tong / 40;
	}

	/** Soát màn vừa dựng: chỉ bốn loại khối, dưới 30.000 byte, dưới 200 khối và 32 nút. */
	private static void soatMan(String ten) {
		String json = ManMaiAm.jsonCuoi;
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		int khoi = o.getAsJsonArray("khoi").size(), nut = o.getAsJsonArray("nut").size();
		boolean loai = true;
		for (JsonElement k : o.getAsJsonArray("khoi")) {
			loai &= LOAI.contains(k.getAsJsonObject().get("loai").getAsString());
			if (k.getAsJsonObject().has("nut")) nut += k.getAsJsonObject().getAsJsonArray("nut").size();
		}
		int dai = json.getBytes(StandardCharsets.UTF_8).length;
		kiem("man " + ten + " day: bon loai khoi, duoi 30000 byte, 200 khoi, 32 nut", loai && dai < 30_000 && khoi < 200 && nut < 32, dai + " byte, " + khoi + " khoi, " + nut + " nut");
	}

	private static String chup(ServerPlayer p) {
		StringBuilder t = new StringBuilder(SoNha.ghi().toString());
		t.append('|').append(NangLo.bac(p)).append('|').append(HoiAm.giay(p)).append('|').append(HoSo.docChu(p, "maiam.nep")).append('|').append(KinhNghiem.co(p));
		var tui = p.getInventory();
		for (int i = 0; i < tui.getContainerSize(); i++) t.append('|').append(tui.getItem(i));
		return t.append('|').append(DoNha.dangDo()).toString();
	}

	private static void dat(ServerLevel w, BlockPos o, BlockState st) {
		CU.putIfAbsent(o.immutable(), w.getBlockState(o));
		w.setBlock(o, st, 18);
	}

	private static BlockState khoi(String id) {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElseThrow(() -> new IllegalStateException("khong co khoi " + id)).defaultBlockState();
	}

	private static void dung(ServerPlayer p, BlockPos lo, double dx, double dz) {
		p.teleportTo(lo.getX() + 0.5 + dx, lo.getY(), lo.getZ() + 0.5 + dz);
	}

	private static void tui(ServerPlayer p, ItemStack... mon) {
		p.getInventory().clearContent();
		for (int i = 0; i < mon.length; i++) p.getInventory().setItem(i, mon[i].copy());
	}

	private static void xp(ServerPlayer p, int diem) {
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
		p.giveExperiencePoints(diem);
	}

	/** Quay đầu mỗi tick trong suốt thời gian chờ để không bị coi là đứng yên. */
	private static Buoc quayDau(Supplier<ServerPlayer> ai, int toiDa, BooleanSupplier xong) {
		return i -> {
			ai.get().setYRot(i % 90);
			if (xong.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick khi nghi", false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	/** Bấm "Đo nhà" trên màn rồi đợi lượt đo xong. */
	private static void doNha(Supplier<ServerPlayer> a) {
		lam(() -> {
			gioThu += 61_000;
			go(a.get(), "maiam");
			bam(a.get(), "maiam", "do");
			if (!DoNha.dangDo()) kiem("nut Do nha xep luot", false, ManMaiAm.loiCuoi);
		});
		VIEC.add(doi("do nha xong", 600, () -> !DoNha.dangDo()));
		cho(25);
	}

	private static int thucTheVat(ServerLevel w, BlockPos lo) {
		return w.getEntitiesOfClass(Entity.class, new AABB(lo).inflate(20), e -> e.entityTags().contains(Vat.THE)).size();
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos lo = new BlockPos(sinh.getX() - 48, 201, sinh.getZ() + 48);
		BlockPos giuong = lo.offset(-6, 0, -5);
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN);
		Supplier<ServerPlayer> b = () -> s.getPlayerList().getPlayerByName(TEN_B);
		boolean[] cu = new boolean[KHOA.size()];
		boolean[] daLuu = new boolean[1];
		List<UUID> id = new ArrayList<>();
		Path tepThat = SoNha.tep;
		SoNha.So soThat = SoNha.so;
		String daGhiThat = SoNha.daGhi;
		LongSupplier gioCu = DqMaiAm.gio;
		int heSoCu = DqMaiAm.heSoThu;
		Nep.ThaXp thaCu = Nep.tha;
		Path tepThu = s.getWorldPath(LevelResource.ROOT).resolve("quantri/thu-maiam-tron/maiam.json");
		int[] them = new int[1];
		double[] so = new double[4];
		long[] nano = new long[2];
		String[] ghi = new String[1];
		CU.clear();
		QUAI.clear();

		DON.add(buoc(() -> {
			boQuai();
			DoNha.huyHet();
			KhachGhe.goHet();
			Vat.goHet();
			DqMaiAm.gio = gioCu;
			DqMaiAm.heSoThu = heSoCu;
			Nep.tha = thaCu;
			SoNha.tep = tepThat;
			SoNha.so = soThat;
			SoNha.daGhi = daGhiThat;
			CauHinh.doc(DqMaiAm.tepCauHinh());
			CauHinh.dungBang();
			Files.deleteIfExists(tepThu);
			if (daLuu[0]) {
				for (String k : List.of("maiam", "khu", "linh")) CongTac.dat(k, true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				for (int i = KHOA.size() - 1; i >= 0; i--) CongTac.dat(KHOA.get(i), cu[i]);
			}
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				if (p == null) continue;
				if (!id.contains(p.getUUID())) id.add(p.getUUID());
				Guc.ep(p, false);
				Nep.go(p);
				TreoMay.ep(p.getUUID(), null);
				HoiAm.quen(p.getUUID());
				ChuyenNha.quen(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.setRespawnPosition(null, false);
				p.getInventory().clearContent();
				xp(p, 0);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
				lenhMc(s, "player " + p.getGameProfile().name() + " kill");
			}
			AABB quanh = new AABB(lo).inflate(30);
			w.getEntitiesOfClass(ItemEntity.class, quanh).forEach(Entity::discard);
			w.getEntitiesOfClass(ExperienceOrb.class, quanh).forEach(Entity::discard);
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID u : id) {
				((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(u);
				Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
				Files.deleteIfExists(goc.resolve("xuat/" + u + ".json"));
				Files.deleteIfExists(goc.resolve("ban-sao/" + u + ".json"));
			}
			if (daLuu[0]) {
				boolean[] sau = new boolean[cu.length];
				for (int i = 0; i < cu.length; i++) sau[i] = CongTac.bat(KHOA.get(i));
				kiem("cong tac ve dung nhu truoc bai", Arrays.equals(cu, sau), Arrays.toString(cu) + " " + Arrays.toString(sau));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			for (int i = 0; i < KHOA.size(); i++) cu[i] = CongTac.bat(KHOA.get(i));
			daLuu[0] = true;
			for (String k : List.of("maiam", "khu", "linh")) CongTac.dat(k, true);
			for (String k : KHOA) if (!k.equals("maiam")) CongTac.dat(k, false);
			CongTac.dat("maiam.nep", true);
			CongTac.dat("maiam", false);
			CauHinh.doc(Path.of("khong-co-tep-nay")); // số mặc định
			CauHinh.dungBang();
			Files.deleteIfExists(tepThu);
			SoNha.tep = null; // sổ thử chỉ ghi ra đĩa ở bài tắt giữa chừng
			SoNha.so = new SoNha.So();
			SoNha.daGhi = "";
			gioThu = System.currentTimeMillis();
			DqMaiAm.gio = () -> gioThu;
			DqMaiAm.heSoThu = 1;
			DoNha.huyHet();
			for (String ten : List.of(TEN, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (lo.getX() + 2.5) + " " + lo.getY() + " " + (lo.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		lam(() -> {
			for (int x = -26; x <= 26; x++) {
				for (int z = -8; z <= 8; z++) dat(w, lo.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
			dat(w, lo, Blocks.CAMPFIRE.defaultBlockState());
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				id.add(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.setRespawnPosition(null, false);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
				TreoMay.ep(p.getUUID(), false);
				p.getInventory().clearContent();
				xp(p, 0);
			}
			dung(a.get(), lo, 2, 0);
			dung(b.get(), lo, 0, -30); // ngoài vùng nhà cho tới bài ngồi nhờ
			b.get().setNoGravity(true);
		});
		cho(105); // hết thời gian được che lúc mới vào
		// quà lúc mới vào (Sổ Tay Săn Boss, DqBoss nghe JOIN) được hẹn qua hàng việc của server nên có thể tới sau lần dọn túi ở trên và nằm ngay trên tay
		lam(() -> {
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				LOG.info("[Thu] tay {} truoc khi don: {}", p.getGameProfile().name(), p.getMainHandItem());
				p.getInventory().clearContent();
			}
		});

		// ---------- Hệ tắt ----------
		lam(() -> {
			ServerPlayer p = a.get();
			int truoc = ManMaiAm.lanMan;
			go(p, "maiam");
			kiem("tat: /maiam tra 'Khong co lenh nay.'", ManMaiAm.lanMan == truoc && NGHE.contains("Không có lệnh này."), NGHE);
			kiem("tat: phim G khong co nut", !coNut(p), "");
			SoNha.Lo l = new SoNha.Lo();
			l.id = 99;
			l.x = lo.getX();
			l.y = lo.getY();
			l.z = lo.getZ();
			SoNha.so.lo.put(99, l);
			truoc = ManMaiAm.lanMan;
			chuotPhai(p, lo);
			kiem("tat: chuot phai bep khong mo man", ManMaiAm.lanMan == truoc, ManMaiAm.lanMan - truoc);
			SoNha.so.lo.clear();
		});

		// ---------- Nút phím G khi chưa có nhà ----------
		lam(() -> {
			ServerPlayer p = a.get();
			CongTac.dat("maiam", true);
			kiem("bat, chua nha, khong giuong: khong nut", !coNut(p), "");
			go(b.get(), "maiam");
			kiem("chua nha, chua nghi o dau: man khong co muc Nep", ManMaiAm.jsonCuoi.contains("Nhận bếp này làm lò") && !ManMaiAm.jsonCuoi.contains("nep:"), "");
			dat(w, giuong, khoi("yellow_bed"));
			lenhMc(s, "spawnpoint " + TEN + " " + giuong.getX() + " " + giuong.getY() + " " + giuong.getZ());
			boolean gan = coNut(p);
			dung(p, giuong, 33, 0);
			boolean xa = coNut(p);
			dung(p, lo, 2, 0);
			kiem("cach giuong <= 32 co nut, 33 thi khong", gan && !xa, gan + " " + xa);
			p.setRespawnPosition(null, false);
			dat(w, giuong, Blocks.AIR.defaultBlockState());
		});

		// ---------- Trọn vòng ----------
		lam(() -> {
			ServerPlayer p = a.get();
			go(p, "maiam");
			boolean ba = ManMaiAm.jsonCuoi.contains("Nhận bếp này làm lò") && !ManMaiAm.jsonCuoi.contains("Hơi Ấm 0/");
			bam(p, "maiam", "nhan");
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			kiem("chua nha: man co nut Nhan bep; bam la co lo", ba && l != null && l.cho().equals(lo), ManMaiAm.loiCuoi);
			int truoc = ManMaiAm.lanMan;
			chuotPhai(p, lo);
			kiem("chuot phai tay khong vao lo mo man", ManMaiAm.lanMan == truoc + 1,
				ManMaiAm.lanMan - truoc + ", tay " + p.getMainHandItem() + ", cui " + p.isSecondaryUseActive() + ", khoi " + w.getBlockState(lo));
			tui(p, new ItemStack(Items.STICK));
			truoc = ManMaiAm.lanMan;
			chuotPhai(p, lo);
			kiem("tay dang cam do thi khong mo man", ManMaiAm.lanMan == truoc, ManMaiAm.lanMan - truoc);
			p.getInventory().clearContent();
			ManHinh.mo(p, "viec");
			truoc = ManMaiAm.lanMan;
			bam(p, "viec", "maiam");
			kiem("nut Mai Am o phim G mo man maiam", ManMaiAm.lanMan == truoc + 1, ManMaiAm.lanMan - truoc);
		});
		cho(25);
		doNha(a); // nâng bậc nào cũng đòi một lần đo còn hạn, kể cả bậc 1
		lam(() -> {
			ServerPlayer p = a.get();
			tui(p, new ItemStack(Items.COBBLESTONE, 16));
			go(p, "maiam");
			bam(p, "maiam", "nang");
			kiem("du 16 da: nang bac 1", NangLo.bac(p) == 1 && NangLo.dem(p, "minecraft:cobblestone") == 0, ManMaiAm.loiCuoi);
			String[] mon = {"red_bed", "blue_bed", "green_bed", "white_carpet", "red_carpet", "blue_carpet", "lantern", "soul_lantern", "glowstone", "flower_pot",
				"azalea", "lectern"};
			for (int i = 0; i < mon.length; i++) dat(w, lo.offset(i - 12, 0, 5), khoi(mon[i]));
			for (int i = 0; i < 12; i++) dat(w, lo.offset(i, 0, 5), khoi("bookshelf"));
		});
		cho(25);
		doNha(a);
		lam(() -> {
			ServerPlayer p = a.get();
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			go(p, "maiam");
			boolean the = ManMaiAm.jsonCuoi.contains("Tiện nghi 41/10");
			bam(p, "maiam", "tiennghi");
			kiem("do xong man hien dung diem", l.do_ != null && l.do_.diem == 41 && the && ManMaiAm.jsonCuoi.contains("Tiện nghi: 41 điểm"), l.do_ == null ? "chua do" : l.do_.diem);
			tui(p, new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.EMERALD, 16));
			xp(p, 350);
			go(p, "maiam");
			bam(p, "maiam", "nang");
			kiem("nang bac 2", NangLo.bac(p) == 2 && KinhNghiem.co(p) == 0, NangLo.bac(p) + " " + ManMaiAm.loiCuoi);
		});
		lam(() -> DqMaiAm.heSoThu = 60);
		VIEC.add(quayDau(a, 200, () -> HoSo.docSo(a.get(), "maiam.nghi") != 0 && HoiAm.giay(a.get()) >= 300));
		lam(() -> {
			DqMaiAm.heSoThu = 1;
			ServerPlayer p = a.get();
			go(p, "maiam");
			bam(p, "maiam", "nep:thu");
			kiem("nghi roi chon duoc Nep Thu Phong", Nep.chon(p).equals(Set.of(Nep.Loai.THU)), ManMaiAm.loiCuoi);
			dung(p, lo, 20, 0);
			Nep.tha = (lv, cho, x) -> {
				them[0] += x;
				thaCu.tha(lv, cho, x);
			};
			so[0] = HoiAm.giay(p);
			Mob m = quai(w, lo.getX() + 22.5, lo.getY(), lo.getZ() + 0.5);
			var st = p.getAttribute(Attributes.ATTACK_DAMAGE);
			double goc = st.getBaseValue();
			st.setBaseValue(10_000);
			m.damageCooldownTime = 0;
			m.hurtServer(w, p.damageSources().playerAttack(p), 10_000);
			st.setBaseValue(goc);
			kiem("ra khoi nha ha quai that", !m.isAlive() || m.isDeadOrDying(), m.getHealth());
			kiem("Thu Phong tha them XP", them[0] > 0, them[0]);
			boQuai();
		});
		cho(60);
		lam(() -> {
			ServerPlayer p = a.get();
			kiem("dang cay co Nep: Hoi Am voi", HoiAm.giay(p) < so[0] && HoiAm.giay(p) > 0, so[0] + " -> " + HoiAm.giay(p));
			w.getEntitiesOfClass(ExperienceOrb.class, new AABB(lo).inflate(30)).forEach(Entity::discard);
		});

		// ---------- Gây và chịu ----------
		lam(() -> {
			ServerPlayer p = a.get();
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			Field oChim = truong(Class.forName("dqkhu.Den"), "oChim");
			Object oChimCu = oChim.get(null);
			List<NangLo.Bac> bacCu = CauHinh.bac;
			Set<String> phongCu = new LinkedHashSet<>(l.do_.phong);
			String nepCu = HoSo.docChu(p, "maiam.nep");
			try {
				// cấp hồn và cấp Đèn thật; riêng "đang ở ô chìm" thì đặt tay vì sân thử có thể nằm ở ô đã sáng
				lenhMc(s, "dq15-linh dat " + TEN + " thuong_gan 1000000");
				lenhMc(s, "dq15-linh dat " + TEN + " thuong_giap 1000000");
				HoSo.ghiSo(p, "khu.den", 5);
				Predicate<ServerPlayer> chim = x -> true;
				oChim.set(null, chim);
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
				p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
				// bảng thử cho bậc 8 bốn ô và nhà đủ bốn phòng, để bật đủ bốn Nếp cùng lúc
				NangLo.Bac bon = bacCu.get(7);
				List<NangLo.Bac> bang = new ArrayList<>(bacCu);
				bang.set(7, new NangLo.Bac(bon.tienNghi(), bon.nop(), bon.xp(), bon.tran(), 4, bon.nap(), bon.suc(), bon.mau()));
				CauHinh.bac = bang;
				HoSo.ghiSo(p, "maiam.bac", 8);
				HoSo.ghiChu(p, "maiam.nep", "thu,kho,xuong,ngu");
				l.do_.phong.addAll(List.of("thu", "kho", "xuong", "ngu"));
				Mob m = quai(w, lo.getX() + 22.5, lo.getY(), lo.getZ() + 0.5);
				DamageSource gay = w.damageSources().playerAttack(p), chiu = w.damageSources().mobAttack(m);

				CongTac.dat("maiam", false);
				Nep.go(p);
				double g0 = don(w, m, gay), c0 = don(w, p, chiu);
				CongTac.dat("khu", true);
				CongTac.dat("linh", true);
				CongTac.dat("linh.satthuong", true);
				double g = don(w, m, gay), c = don(w, p, chiu);
				kiem("khu va linh that su vao tong gay va chiu", g > g0 * 1.01 && c > 0 && c < c0 * 0.99, g0 + " " + g + " " + c0 + " " + c);
				CongTac.dat("maiam", true);
				CongTac.dat("maiam.nep", true);
				Nep.moiGiay(p);
				boolean du = true;
				for (Nep.Loai x : Nep.Loai.values()) du &= Nep.suc(p, x) > 0;
				double g2 = don(w, m, gay), c2 = don(w, p, chiu);
				kiem("khu, linh, maiam du bon Nep: tong gay va chiu bang luc maiam tat", du && Math.abs(g2 / g - 1) <= 0.008 && Math.abs(c2 / c - 1) <= 0.008,
					du + " " + g + " " + g2 + " " + c + " " + c2);
			} finally {
				oChim.set(null, oChimCu);
				CauHinh.bac = bacCu;
				l.do_.phong.retainAll(phongCu);
				HoSo.ghiSo(p, "maiam.bac", 2);
				HoSo.ghiChu(p, "maiam.nep", nepCu);
				HoSo.ghiSo(p, "khu.den", 0);
				CongTac.dat("khu", false);
				CongTac.dat("linh", false);
				CongTac.dat("maiam", true);
				Nep.go(p);
				p.setAbsorptionAmount(0);
				p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
				p.getInventory().clearContent();
				p.setHealth(p.getMaxHealth());
				boQuai();
			}
		});

		// ---------- Ngồi nhờ ----------
		lam(() -> {
			dung(a.get(), lo, 2, 0);
			b.get().setNoGravity(false);
			dung(b.get(), lo, -2, 0);
		});
		cho(260); // qua hạn 10 giây sau trận đòn
		lam(() -> {
			HoiAm.quen(a.get().getUUID());
			// người giả không quay đầu nên đã quá 120 giây từ các đoạn nạp nhanh ở trên
			HoiAm.quen(b.get().getUUID());
			HoSo.ghiThuc(a.get(), "maiam.hoi", 0);
			HoSo.ghiThuc(b.get(), "maiam.hoi", 0);
		});
		cho(100);
		lam(() -> {
			double x = HoiAm.giay(a.get()), y = HoiAm.giay(b.get());
			kiem("ngoi nho: ca hai duoc x1,5 (5 nhip x 3 x 1,5)", SoNha.loCua(b.get().getUUID()) == null && Math.abs(x - 22.5) < 1e-6 && Math.abs(y - 22.5) < 1e-6, x + " " + y);
			DqMaiAm.heSoThu = 60;
		});
		cho(80);
		lam(() -> {
			DqMaiAm.heSoThu = 1;
			ServerPlayer p = a.get();
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			boolean ghe = l.chuyen.stream().anyMatch(c -> c.ma().equals("ghe") && b.get().getUUID().equals(c.ai()));
			go(p, "maiam");
			bam(p, "maiam", "so");
			kiem("so nha co dong ghe", ghe && ManMaiAm.jsonCuoi.contains(TEN_B), l.chuyen.size());
			ServerPlayer k = b.get();
			go(k, "maiam");
			boolean muc = ManMaiAm.jsonCuoi.contains("nep:thu");
			bam(k, "maiam", "nep:thu");
			boolean mot = Nep.chon(k).equals(Set.of(Nep.Loai.THU));
			ManMaiAm.loiCuoi = "";
			bam(k, "maiam", "nep:ngu");
			kiem("chua nha da nghi nho o lo co Thu Phong: co muc Nep, chon duoc mot, Nep thu hai bi tu choi",
				SoNha.loCua(k.getUUID()) == null && muc && mot && Nep.chon(k).equals(Set.of(Nep.Loai.THU)) && ManMaiAm.loiCuoi.contains("ô Nếp"), muc + " " + mot + " " + ManMaiAm.loiCuoi);
		});

		// ---------- Nút phím G theo khoảng cách ----------
		lam(() -> {
			ServerPlayer p = a.get();
			dung(p, lo, 65, 0);
			boolean xa = coNut(p);
			dung(p, lo, 64, 0);
			boolean gan = coNut(p);
			dung(p, lo, 2, 0);
			kiem("cach lo 65 khoi mat nut, 64 thi co", !xa && gan, xa + " " + gan);
		});

		// ---------- Nút cũ, /maiam ten và nhan ----------
		cho(25);
		lam(() -> {
			ServerPlayer p = a.get();
			ItemStack go = new ItemStack(Items.OAK_LOG, 64);
			tui(p, go, go, go, go, new ItemStack(Items.EMERALD, 32));
			xp(p, 700);
			go(p, "maiam");
			boolean mo = !ManMaiAm.jsonCuoi.contains("\"id\":\"nang\",\"chu\":\"Nâng lò\",\"tat\"");
			p.getInventory().setItem(4, ItemStack.EMPTY);
			ManMaiAm.loiCuoi = "";
			bam(p, "maiam", "nang");
			kiem("nut Nang cu sau khi het ngoc: tu choi, khong tru", mo && NangLo.bac(p) == 2 && NangLo.dem(p, "#minecraft:logs") == 256 && KinhNghiem.co(p) == 700
				&& ManMaiAm.loiCuoi.startsWith("Thiếu ngọc"), mo + " " + ManMaiAm.loiCuoi);
			go(p, "maiam ten Nhà Thử");
			go(p, "maiam nhan chào cả nhà");
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			kiem("/maiam ten va nhan", l.ten.equals("Nhà Thử") && l.loi.containsKey(p.getUUID()), l.ten);
		});

		// ---------- Sáng tạo, khán giả, gục ----------
		cho(25);
		lam(() -> {
			ServerPlayer p = a.get();
			tui(p, new ItemStack(Items.STICK));
			for (String che : List.of("sang tao", "khan gia", "guc")) {
				p.setGameMode(GameType.SURVIVAL);
				go(p, "maiam");
				if (che.equals("sang tao")) p.setGameMode(GameType.CREATIVE);
				else if (che.equals("khan gia")) p.setGameMode(GameType.SPECTATOR);
				else if (!Guc.ep(p, true)) kiem("cho nguoi gia guc", false, "");
				String truoc = chup(p);
				for (String nut : NUT) ManMaiAm.bam(p, "maiam", nut);
				bam(p, "maiam", "do");
				go(p, "maiam ten Doi Ten");
				kiem(che + " bam moi nut: khong doi gi", chup(p).equals(truoc), ManMaiAm.loiCuoi);
				Guc.ep(p, false);
			}
			p.setGameMode(GameType.SURVIVAL);
			p.setHealth(p.getMaxHealth());
			dung(p, lo, 2, 0);
		});

		// ---------- Xuất, nhập hồ sơ ----------
		cho(25);
		lam(() -> {
			ServerPlayer p = a.get();
			int bac = NangLo.bac(p);
			double hoi = HoiAm.giay(p);
			String nep = HoSo.docChu(p, "maiam.nep");
			lenhMc(s, "dq15-hoso xuat " + TEN);
			HoSo.ghiSo(p, "maiam.bac", 0);
			HoSo.ghiThuc(p, "maiam.hoi", 0);
			HoSo.ghiChu(p, "maiam.nep", "");
			lenhMc(s, "dq15-hoso nhap " + TEN);
			kiem("xuat roi nhap dq15-hoso: bac, Hoi Am, Nep bang nhau", bac == 2 && hoi > 0 && NangLo.bac(p) == bac && HoiAm.giay(p) == hoi
				&& HoSo.docChu(p, "maiam.nep").equals(nep), bac + " " + hoi + " " + nep + " / " + NangLo.bac(p) + " " + HoiAm.giay(p));
		});

		// ---------- DemMs lúc yên và lúc đo ----------
		lam(() -> nano[0] = nano());
		cho(100);
		lam(() -> {
			double ms = (nano() - nano[0]) / 1e6 / 100;
			kiem("DemMs he maiam duoi 0,2 ms moi nhip luc yen", ms >= 0 && ms < 0.2, ms);
			gioThu += 61_000;
			go(a.get(), "maiam");
			nano[0] = nano();
			nano[1] = s.getTickCount();
			bam(a.get(), "maiam", "do");
		});
		VIEC.add(doi("do de tinh ms", 600, () -> !DoNha.dangDo()));
		lam(() -> {
			double ms = (nano() - nano[0]) / 1e6 / Math.max(1, s.getTickCount() - nano[1]);
			kiem("DemMs he maiam duoi 1 ms moi nhip luc do", ms > 0 && ms < 1, ms);
		});

		// ---------- Tắt giữa lúc đang đo và đang có khách ----------
		lam(() -> {
			CongTac.dat("maiam.khach", true);
			DqMaiAm.heSoThu = 60;
		});
		VIEC.add(quayDau(a, 300, () -> KhachGhe.dangO(SoNha.loCua(a.get().getUUID())) != null));
		lam(() -> {
			DqMaiAm.heSoThu = 1;
			gioThu += 61_000;
			go(a.get(), "maiam");
			bam(a.get(), "maiam", "do");
		});
		cho(5);
		lam(() -> {
			ServerPlayer p = a.get();
			boolean dang = DoNha.dangDo();
			int vat = thucTheVat(w, lo);
			so[0] = NangLo.bac(p);
			so[1] = HoiAm.giay(p);
			kiem("dang do va dang co khach", dang && vat > 0, dang + " " + vat);
			SoNha.tep = tepThu;
			SoNha.daGhi = "";
			SoNha.luu();
			ghi[0] = SoNha.daGhi;
			CongTac.dat("maiam", false);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			kiem("tat: don sach trong 2 giay, bac va Hoi Am nguyen", !DoNha.dangDo() && thucTheVat(w, lo) == 0 && NangLo.bac(p) == so[0] && HoiAm.giay(p) == so[1],
				thucTheVat(w, lo) + " " + NangLo.bac(p) + " " + HoiAm.giay(p));
			go(p, "maiam");
			chuotPhai(p, lo);
			boolean nguyen = Files.exists(tepThu) && Files.readString(tepThu).equals(ghi[0]);
			kiem("tat: so tren dia khong bi ghi them", nguyen, ghi[0].length());
			SoNha.tep = null;
			CongTac.dat("maiam", true);
			CongTac.dat("maiam.nep", true);
			CongTac.dat("maiam.khach", false);
			SoNha.loCua(p.getUUID()).do_.diem = 0;
		});
		cho(40);
		doNha(a);
		lam(() -> kiem("bat lai chay tiep", SoNha.loCua(a.get().getUUID()).do_.diem == 41, SoNha.loCua(a.get().getUUID()).do_.diem));

		// ---------- Ba màn lúc đầy ----------
		lam(() -> {
			ServerPlayer p = a.get();
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			l.chuyen.clear();
			String dai = "x".repeat(60);
			for (int i = 0; i < 60; i++) l.chuyen.add(new SoNha.Chuyen(++l.seq, i, "boss", p.getUUID(), TEN, dai));
			MonKhoe.KY_VAT.keySet().forEach(ma -> l.khach.put(ma, 3));
			List<UUID> gia = new ArrayList<>();
			for (int i = 0; i < 9; i++) {
				UUID u = UUID.randomUUID();
				gia.add(u);
				SoNha.so.o.put(u, new SoNha.O(l.id, "NguoiOThu_" + i + "_dai", gioThu + i));
				l.khoe.put(u, new SoNha.Khoe("NguoiOThu_" + i + "_dai", "minecraft:stick", new JsonObject(), false));
				l.loi.put(u, new SoNha.Loi("NguoiOThu_" + i + "_dai", i, dai));
			}
			for (String man : List.of("maiam", "maiamdo", "maiamso")) {
				ManHinh.mo(p, man);
				soatMan(man);
			}
			for (UUID u : gia) {
				SoNha.so.o.remove(u);
				l.khoe.remove(u);
				l.loi.remove(u);
			}
		});

		// ---------- Khoe rồi rời nhà ----------
		cho(25);
		lam(() -> {
			ServerPlayer p = a.get();
			SoNha.Lo l = SoNha.loCua(p.getUUID());
			dung(p, lo, 2, 0);
			tui(p, new ItemStack(Items.DIAMOND));
			ManHinh.mo(p, "maiamso");
			bam(p, "maiamso", "khoe");
			boolean khoe = l.khoe.containsKey(p.getUUID());
			go(p, "maiam");
			bam(p, "maiam", "roi");
			boolean con = SoNha.loCua(p.getUUID()) == l;
			bam(p, "maiam", "roi:xacnhan");
			kiem("Roi nha bam mot lan chua roi, lan hai moi roi", con && SoNha.loCua(p.getUUID()) == null, con + " " + ManMaiAm.loiCuoi);
			kiem("roi nha thi mon khoe o lo cu bi go", khoe && !l.khoe.containsKey(p.getUUID()), khoe);
		});
		lam(TuKiemMaiAm::sangDon);
	}

	/** Chuột phải tay chính vào mặt trên của bếp, đúng đường của game. */
	private static void chuotPhai(ServerPlayer p, BlockPos o) {
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
	}
}
