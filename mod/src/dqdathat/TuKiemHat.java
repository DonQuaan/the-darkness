package dqdathat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import dqchung.Man;
import dqchung.SoVung;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bài trọn vòng, chỉ trên server thử (cần Carpet): lệnh dq15-tukiem-dathat, kết quả ở log, dòng [Thu]. Người giả đi đúng đường người
 * chơi: lệnh /dathat và chữ bấm "/dq bam". Sổ dùng tạm; chỉ đồng hồ nghe, diễn được tráo để khỏi chờ.
 */
final class TuKiemHat {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN_A = "HatTronA", TEN_B = "HatTronB";
	private static final int Y = 250, CANH = 256;
	private static final String CHIEU = Level.OVERWORLD.identifier().toString();
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final List<String> NGHE = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong, goiDau;
	private static final float AM_DAU = 0.125F;
	private static final String[] HE_KHAC = {"khu", "maiam", "cosu"};
	/** Đồng hồ giả của Nghe và Dien. */
	private static long gio;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemHat() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dathat")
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
		LOG.info("[Thu] {} dathat: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	// ---------- Đường người chơi ----------
	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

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

	private static void bam(ServerPlayer p, String man, String nut) {
		go(p, "dq bam " + man + " " + nut);
	}

	/** Hẹn một lần bấm rồi chờ qua nhịp chống bấm dồn. */
	private static void nut(Supplier<ServerPlayer> ai, String man, Supplier<String> id) {
		lam(() -> bam(ai.get(), man, id.get()));
		cho(6);
	}

	private static void nut(Supplier<ServerPlayer> ai, String man, String... id) {
		for (String x : id) nut(ai, man, () -> x);
	}

	private static void lenh(Supplier<ServerPlayer> ai, String l) {
		lam(() -> go(ai.get(), l));
		cho(6);
	}

	/** Mở một màn con từ màn chính. */
	private static void man(Supplier<ServerPlayer> ai, String nutChinh) {
		lenh(ai, "dathat");
		nut(ai, "dathat", nutChinh);
	}

	private static void baiThu(Supplier<ServerPlayer> ai, String viec, int k) {
		man(ai, "bai");
		nut(ai, "dathatbai", () -> viec + ":" + maBai(ai.get(), k));
	}

	private static String maBai(ServerPlayer p, int k) {
		return k + ":" + Soan.ma(Soan.baiCua(p.getUUID()).get(k));
	}

	/** Một lượt nghe bằng lệnh, cho qua đủ giây rồi qua luôn thời gian chờ. */
	private static void luotNghe(Supplier<ServerPlayer> ai) {
		lenh(ai, "dathat nghe");
		lam(() -> gio += CauHinh.ngheGiay * 20L + 1);
		cho(3);
		lam(() -> gio += CauHinh.ngheCach * 20L);
	}

	private static void hetBai() {
		cho(3);
		lam(() -> gio += 2000);
		cho(3);
		lam(() -> gio += CauHinh.dienHoi * 20L);
	}

	// ---------- Đọc kết quả ----------
	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static CompoundTag cayHoSo(ServerPlayer p) throws Exception {
		Method m = HoSo.class.getDeclaredMethod("cay", ServerPlayer.class);
		m.setAccessible(true);
		return (CompoundTag) m.invoke(null, p);
	}

	/** Phút chơi do HoSo đếm theo giờ thật, không liên quan hệ này. */
	private static String hoSoBoPhut(ServerPlayer p) throws Exception {
		CompoundTag c = cayHoSo(p).copy();
		c.remove("phut");
		return c.toString();
	}

	private static boolean coNut(ServerPlayer p) throws Exception {
		Method m = Class.forName("dqduan.Viec").getDeclaredMethod("man", ServerPlayer.class);
		m.setAccessible(true);
		return nutCua(((Man) m.invoke(null, p)).json()).contains("dathat");
	}

	/** Mọi id nút của một màn, kể cả nút mờ. */
	private static List<String> nutCua(String json) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		List<String> ra = new ArrayList<>();
		for (JsonElement n : o.getAsJsonArray("nut")) ra.add(n.getAsJsonObject().get("id").getAsString());
		for (JsonElement k : o.getAsJsonArray("khoi")) {
			if (!k.getAsJsonObject().has("nut")) continue;
			for (JsonElement n : k.getAsJsonObject().getAsJsonArray("nut")) ra.add(n.getAsJsonObject().get("id").getAsString());
		}
		return ra;
	}

	private static String loiMan(String json) {
		for (JsonElement k : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("khoi")) {
			if (!Set.of("the", "dong", "thanh", "muc").contains(k.getAsJsonObject().get("loai").getAsString())) return "khoi la";
		}
		int byte_ = json.getBytes(StandardCharsets.UTF_8).length, so = nutCua(json).size();
		return byte_ < 30_000 && so <= 32 ? "" : byte_ + " byte, " + so + " nut";
	}

	/** Sổ dạng chữ, bỏ đồng hồ giây. */
	private static String so() {
		JsonObject o = JsonParser.parseString(SoHat.ghi(SoHat.so)).getAsJsonObject();
		o.remove("giay");
		return o.toString();
	}

	private static String boTen(String so) {
		JsonObject o = JsonParser.parseString(so).getAsJsonObject();
		o.remove("ten");
		return o.toString();
	}

	private static double manh(double x, double z) {
		return SoVung.manh(CHIEU, x, z, SoVung.Loai.LANG);
	}

	private static SoHat.O cauDu(String khoa, int[] cau) {
		SoHat.O o = new SoHat.O();
		o.ho = HoDat.DONGCO.ma;
		o.cau = cau;
		o.soNot = VungDat.NOT_DAT;
		SoHat.so.o.put(khoa, o);
		return o;
	}

	private static SoHat.Bai bai(String ten, int[]... cau) {
		SoHat.Bai b = new SoHat.Bai();
		b.ten = ten;
		for (int[] c : cau) b.cau.add(c.clone());
		return b;
	}

	/** {máu quái mất khi người đánh 6, máu người mất khi quái đánh 6}. */
	private static double[] satThuong(net.minecraft.server.level.ServerLevel w, ServerPlayer p, net.minecraft.world.entity.LivingEntity quai) {
		quai.setHealth(quai.getMaxHealth());
		quai.hurtServer(w, w.damageSources().playerAttack(p), 6);
		double gay = quai.getMaxHealth() - quai.getHealth();
		p.getAbilities().invulnerable = false;
		p.setHealth(p.getMaxHealth());
		p.setAbsorptionAmount(0);
		p.hurtServer(w, w.damageSources().mobAttack(quai), 6);
		double chiu = p.getMaxHealth() - p.getHealth();
		p.getAbilities().invulnerable = true;
		p.setHealth(p.getMaxHealth());
		return new double[] {gay, chiu};
	}

	private static void toi(ServerPlayer p, int x, int z) {
		p.setDeltaMovement(Vec3.ZERO);
		p.teleportTo(x + 0.5, Y, z + 0.5);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		int cx = Math.floorDiv(w.getRespawnData().pos().getX(), CANH) * CANH + CANH, cz = Math.floorDiv(w.getRespawnData().pos().getZ(), CANH) * CANH;
		int ax = cx + 40, az = cz + 40;
		String oA = cx / CANH + "," + cz / CANH;
		String vung = cx + " " + cz + " " + (cx + 120) + " " + (cz + 120);
		long seed = w.getSeed();
		// hoO lấy mẫu theo cạnh ô của sổ đang mở: tính bằng sổ tạm đúng cạnh CANH như lúc bài chạy
		SoHat.So dangMo = SoHat.so;
		SoHat.so = new SoHat.So();
		SoHat.so.canhO = CANH;
		int[] datCau = Cau.cauDat(seed, cx / CANH, cz / CANH, VungDat.hoO(w, cx / CANH, cz / CANH));
		SoHat.so = dangMo;
		int[] lang = Cau.cauViec(seed, Viec4.LANG);
		HoDat[] demBa = {HoDat.NUOC, HoDat.TUYET, HoDat.NUI};

		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN_A), b = () -> s.getPlayerList().getPlayerByName(TEN_B);
		Set<UUID> ids = new LinkedHashSet<>();
		List<String> overlay = new ArrayList<>();
		Path[] tam = new Path[1];
		boolean[] cu = new boolean[3], daDoc = new boolean[1];
		long[] gioCu = new long[1];
		int[] luc = new int[1];
		double[] heSo = new double[2];
		String[] nho = new String[3];
		Path tepThat = SoHat.tep;
		SoHat.So soThat = SoHat.so;
		String daGhiThat = SoHat.daGhi;
		var guiThat = Tieng.gui;
		var chuThat = Tieng.chu;
		var ngheThat = Nghe.gio;
		var dienThat = Dien.gio;
		int thuThat = DqDatHat.heSoThu;
		boolean[] heKhac = new boolean[HE_KHAC.length], daBat = new boolean[1];
		List<net.minecraft.world.entity.LivingEntity> quai = new ArrayList<>();
		double[][] do_ = new double[2][];

		DON.add(buoc(() -> {
			// tắt hệ trên sổ tạm để mọi phiên và vùng được rút trước khi trả sổ thật
			if (daDoc[0]) CongTac.dat("dathat", false);
		}));
		DON.add(i -> i >= 105 || i >= 3 && s.getTickCount() - luc[0] >= 105);
		DON.add(buoc(() -> {
			Tieng.gui = guiThat;
			Tieng.chu = chuThat;
			Nghe.gio = ngheThat;
			Dien.gio = dienThat;
			DqDatHat.heSoThu = thuThat;
			quai.forEach(net.minecraft.world.entity.Entity::discard);
			if (daBat[0]) for (int k = 0; k < HE_KHAC.length; k++) CongTac.dat(HE_KHAC[k], heKhac[k]);
			Soan.xoaHet();
			SoHat.tep = tepThat;
			SoHat.so = soThat;
			SoHat.daGhi = daGhiThat;
			CauHinh.doc(DqDatHat.tepCauHinh());
			for (String ten : List.of(TEN_A, TEN_B)) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				if (p == null) continue;
				Guc.ep(p, false);
				TreoMay.ep(p.getUUID(), null);
				p.setGameMode(GameType.SURVIVAL);
				p.getInventory().clearContent();
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + ten + " kill");
			}
			if (daDoc[0]) {
				CongTac.dat("dathat", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				CongTac.dat("dathat.ngam", cu[1]);
				CongTac.dat("dathat.behai", cu[2]);
				CongTac.dat("dathat", cu[0]);
				lenhMc(s, "time set " + gioCu[0]);
			}
			lenhMc(s, "forceload remove " + vung);
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID id : ids) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id + ".json"));
			}
			if (tam[0] != null) {
				try (var ds = Files.newDirectoryStream(tam[0])) {
					for (Path f : ds) Files.delete(f);
				}
				Files.delete(tam[0]);
			}
			LOG.info("[Thu] XONG dathat: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("dathat");
			CongTac.dat("dathat", true);
			cu[1] = CongTac.bat("dathat.ngam");
			cu[2] = CongTac.bat("dathat.behai");
			gioCu[0] = w.getOverworldClockTime();
			daDoc[0] = true;
			CongTac.dat("dathat", false);
		});
		cho(3);

		// ---------- Hệ tắt ----------
		lam(() -> {
			tam[0] = Files.createTempDirectory("dq-dathat-tron");
			SoHat.tep = tam[0].resolve("dathat.json");
			SoHat.so = new SoHat.So();
			SoHat.so.canhO = CANH;
			SoHat.daGhi = "";
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			gio = 1_000_000;
			Nghe.gio = () -> gio;
			Dien.gio = () -> gio;
			// chỉ đếm tiếng mang âm lượng dấu riêng của câu kiểm «tắt: im»
			Tieng.gui = (p, g) -> {
				if (g instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket x && x.getVolume() == AM_DAU) goiDau++;
			};
			Tieng.chu = (p, c) -> overlay.add(c.getString());
			lenhMc(s, "forceload add " + vung);
			lenhMc(s, "time set " + (gioCu[0] / 24000 * 24000 + 6000));
			lenhMc(s, "weather clear");
			for (String ten : List.of(TEN_A, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (ax + 0.5) + " " + Y + " " + (az + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		lam(() -> {
			luc[0] = s.getTickCount();
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				ids.add(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getAbilities().invulnerable = true;
				p.setNoGravity(true);
				p.setDeltaMovement(Vec3.ZERO);
				p.teleportTo(ax + 0.5, Y, az + 0.5);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				TreoMay.ep(p.getUUID(), false);
			}
		});
		cho(105);
		lam(() -> {
			a.get().getInventory().clearContent();
			b.get().getInventory().clearContent();
			go(a.get(), "dathat nghe");
			boolean nghe = NGHE.contains("Không có lệnh này.");
			go(a.get(), "dathat");
			kiem("tat: /dathat tra 'Khong co lenh nay.'", nghe && NGHE.contains("Không có lệnh này."), NGHE);
			heSo[0] = HeSoMoi.chiu(a.get());
			heSo[1] = HeSoMoi.gay(a.get(), b.get());
		});
		cho(25);
		lam(() -> kiem("tat: phim G khong nut, khong tao tep, ho so khong co khoa dathat", !coNut(a.get()) && !Files.exists(SoHat.tep)
			&& !cayHoSo(a.get()).toString().contains("dathat"), Files.exists(SoHat.tep)));
		lam(() -> {
			CongTac.dat("dathat", true);
			CongTac.dat("dathat.ngam", true);
			CongTac.dat("dathat.behai", true);
		});
		cho(3);

		// ---------- Giờ đầu ----------
		lam(() -> kiem("bat: phim G co nut khi ca nhom chua nghe gi", coNut(a.get()), ""));
		lam(() -> kiem("bat khi dang online: ten hai nguoi vao so", TEN_A.equals(SoHat.so.ten.get(a.get().getUUID())) && TEN_B.equals(SoHat.so.ten.get(b.get().getUUID())), SoHat.so.ten.values()));
		luotNghe(a);
		lam(() -> kiem("nghe luot dau: tron cau dat 5 not", SoHat.so.o.containsKey(oA) && SoHat.so.o.get(oA).soNot == 5, so()));
		lam(() -> lenhMc(s, "time set " + (gioCu[0] / 24000 * 24000 + 18000)));
		cho(10);
		luotNghe(a);
		luotNghe(a);
		lam(() -> kiem("dem: hai luot du cau Lang", SoHat.so.viec.getOrDefault("lang", 0) == 4, SoHat.so.viec));
		lam(() -> lenhMc(s, "time set " + (gioCu[0] / 24000 * 24000 + 6000)));
		cho(10);
		luotNghe(a);
		lam(() -> kiem("ngay: hoc duoc khuc dem cua dat dang dung", SoHat.so.dem.size() == 1, SoHat.so.dem));
		lenh(a, "dathat nghe");
		lam(() -> {
			kiem("luot khong ra gi: bao ly do ngay luc bat dau", ManDatHat.loiCuoi.contains(Chu.vi("du")), ManDatHat.loiCuoi);
			gio += CauHinh.ngheGiay * 20L + 1;
		});
		cho(3);
		man(a, "soan");
		nut(a, "dathatsoan", "giup", "luu");
		baiThu(a, "choi", 0);
		hetBai();
		lam(() -> {
			Map<?, ?> tamDung = (Map<?, ?>) truong(HieuUng.class, "TAM").get(null);
			HieuUng.Tam t = (HieuUng.Tam) tamDung.get(a.get().getUUID());
			kiem("ghep giup, luu, choi: dat lang o day, khoang 600 giay", manh(ax, az) > 0 && t != null && t.conGiay() > 590 && t.conGiay() <= 600, t);
			DqDatHat.heSoThu = 600;
		});
		cho(25);
		lam(() -> {
			DqDatHat.heSoThu = 1;
			kiem("het han thi het tac dung", manh(ax, az) == 0, manh(ax, az));
		});

		// ---------- Tự soạn ----------
		lam(() -> {
			for (int i = 0; i < 3; i++) cauDu((1000 + i) + ",1000", datCau);
			SoHat.so.viec.put("tu", VungDat.NOT_VIEC);
			for (HoDat h : demBa) SoHat.so.dem.add(h.ma);
			SoHat.so.o.get(oA).ngam.clear();
		});
		man(a, "soan");
		nut(a, "dathatsoan", "dat", "viec:lang", "dem:nuoc", "n:0", "n:5", "het", "lat", "ket");
		lam(() -> {
			List<int[]> mong = List.of(datCau, lang, Cau.cauDem(seed, HoDat.NUOC), Cau.lat(new int[] {0, 5}), new int[] {datCau[0]});
			List<int[]> co = Soan.cua(a.get().getUUID()).cau;
			String j = ManDatHat.jsonCuoi;
			kiem("tu soan bang nut: ra dung bai man mo ta", Arrays.deepEquals(co.toArray(), mong.toArray()) && j.contains("1. Câu Đất") && j.contains("2. Việc Lặng")
				&& j.contains("3. Đệm Nước") && j.contains("4. Câu lạ") && j.contains("5. Kết về"), j);
			Soan.xoaHet();
		});

		// ---------- Ô nhớ ----------
		for (HoDat h : demBa) nut(a, "dathatsoan", "dat", "viec:lang", "dem:" + h.ma, "ket", "luu");
		for (int k = 1; k <= 3; k++) {
			baiThu(a, "choi", k);
			hetBai();
		}
		lam(() -> {
			SoHat.Ngam1 n = SoHat.so.o.get(oA).ngam.get("lang");
			kiem("ba bai ba dem: ngam 3/3", n != null && n.soBai == 3, n == null ? null : n.soBai);
			HoSo.congTanTinh(a.get(), 100, "thu");
			nho[0] = String.valueOf(HoSo.tanTinh(a.get()));
			overlay.clear();
		});
		man(a, "dau:" + oA.replace(',', '|') + ":lang");
		cho(25);
		lam(() -> {
			SoHat.Nho n = SoHat.so.o.get(oA).nho.get("lang");
			kiem("dong dau bang nut: co o nho ban kinh 16, tru 40 TT", n != null && n.r == 16 && HoSo.tanTinh(a.get()) == Long.parseLong(nho[0]) - 40, ManDatHat.loiCuoi);
			kiem("dat ngan goi ten bai", overlay.stream().anyMatch(x -> x.startsWith("Đất đang ngân «Bài 4» của ")), overlay);
			DqDatHat.heSoThu = 1300;
		});
		cho(25);
		lam(() -> {
			DqDatHat.heSoThu = 1;
			kiem("o nho con tac dung khi bai tam da het, dung ban kinh", manh(ax, az) > 0 && manh(ax + 17, az) == 0, manh(ax, az) + " " + manh(ax + 17, az));
			kiem("khong cong suc chien dau", HeSoMoi.chiu(a.get()) == heSo[0] && HeSoMoi.gay(a.get(), b.get()) == heSo[1], HeSoMoi.chiu(a.get()));
		});

		// ---------- Gỡ ----------
		man(a, "soan");
		nut(a, "dathatsoan", "dat", "viec:lang", "lat", "ket", "luu");
		baiThu(a, "choi", 4);
		hetBai();
		lam(() -> kiem("bai lat go o nho", SoHat.so.o.get(oA).nho.isEmpty() && manh(ax, az) == 0, SoHat.so.o.get(oA).nho.keySet()));

		// ---------- Giới hạn của Bàn Soạn ----------
		lam(() -> {
			for (HoDat h : HoDat.values()) SoHat.so.dem.add(h.ma);
		});
		man(a, "soan");
		nut(a, "dathatsoan", "dat", "viec:lang", "dem:nuoc", "dem:tuyet", "dem:nui", "dem:rung");
		lam(() -> kiem("qua 3 khuc dem: man bao loi", ManDatHat.jsonCuoi.contains(Chu.loiBai(NguPhap.LOI_NHIEU_DEM)), ManDatHat.jsonCuoi));
		nut(a, "dathatsoan", "dem:nuoc", "dem:nuoc");
		lam(() -> {
			kiem("qua 6 cau: tu choi them", Soan.cua(a.get().getUUID()).cau.size() == 6, Soan.cua(a.get().getUUID()).cau.size());
			Soan.xoaHet();
		});
		for (int i = 0; i < 35; i++) nut(a, "dathatsoan", "n:0");
		lam(() -> {
			kiem("qua 32 not: tu choi them", Soan.cua(a.get().getUUID()).soNot() == 32, Soan.cua(a.get().getUUID()).soNot());
			Soan.xoaHet();
		});
		nut(a, "dathatsoan", "n:10", "len");
		lam(() -> kiem("len giong o mep 10: tu choi", Arrays.equals(Soan.cua(a.get().getUUID()).toanBo().getFirst(), new int[] {10})
			&& ManDatHat.loiCuoi.startsWith("Đã tới mép"), ManDatHat.loiCuoi));
		lam(() -> {
			Soan.xoaHet();
			List<SoHat.Bai> ds = SoHat.so.bai.get(a.get().getUUID());
			while (ds.size() < 8) ds.add(bai("Thêm " + ds.size(), datCau, lang));
		});
		nut(a, "dathatsoan", "giup", "luu");
		lam(() -> kiem("bai thu 9: tu choi", Soan.baiCua(a.get().getUUID()).size() == 8 && ManDatHat.loiCuoi.startsWith("Bạn đã giữ đủ"), ManDatHat.loiCuoi));

		// ---------- Bài: id lạ, nút cũ, đổi tên ----------
		man(b, "bai");
		lam(() -> nho[0] = maBai(a.get(), 0));
		nut(b, "dathatbai", () -> "choi:" + nho[0]);
		nut(b, "dathatbai", () -> "xoa:" + nho[0]);
		lam(() -> kiem("id bai cua nguoi khac: khong choi, khong xoa", !Dien.dang(b.get().getUUID()) && Soan.baiCua(a.get().getUUID()).size() == 8, ""));
		for (String viec : List.of("choi", "xoa")) {
			lam(() -> SoHat.so.bai.put(a.get().getUUID(), new ArrayList<>(List.of(bai("Cũ", datCau, lang)))));
			man(a, "bai");
			lam(() -> {
				nho[0] = maBai(a.get(), 0);
				lenhMc(s, "dq15-dathat xoabai " + TEN_A);
				ManDatHat.loiCuoi = "";
			});
			nut(a, "dathatbai", () -> viec + ":" + nho[0]);
			lam(() -> kiem("nut " + viec + " cu sau khi bai da xoa: tu choi", ManDatHat.loiCuoi.equals("Bài này không còn nữa.") && !Dien.dang(a.get().getUUID()), ManDatHat.loiCuoi));
		}
		lam(() -> SoHat.so.bai.put(a.get().getUUID(), new ArrayList<>(List.of(bai("Cũ", datCau, lang)))));
		lenh(a, "dathat ten 1 §c" + "ạ".repeat(25));
		lam(() -> {
			String ten = Soan.baiCua(a.get().getUUID()).getFirst().ten;
			kiem("ten dai co dau doan: bi cat va loc", ten.length() == 24 && ten.indexOf('§') < 0, ten);
		});

		// ---------- Xoá bấm hai lần, tắt mở tiếng ----------
		Supplier<List<SoHat.Bai>> haiBai = () -> new ArrayList<>(List.of(bai("Một", datCau, lang), bai("Hai", datCau, lang)));
		lam(() -> SoHat.so.bai.put(a.get().getUUID(), haiBai.get()));
		baiThu(a, "xoa", 0);
		lam(() -> kiem("bam Xoa mot lan: chua xoa", Soan.baiCua(a.get().getUUID()).size() == 2, ""));
		nut(a, "dathatbai", () -> "xoax:" + maBai(a.get(), 0));
		lam(() -> kiem("bam lan hai: mat dung bai do, so ghi lai", Soan.baiCua(a.get().getUUID()).stream().map(x -> x.ten).toList().equals(List.of("Hai"))
			&& !SoHat.daGhi.contains("\"Một\"") && SoHat.daGhi.contains("\"Hai\""), Soan.baiCua(a.get().getUUID()).size()));
		lam(() -> {
			SoHat.so.bai.put(a.get().getUUID(), haiBai.get());
			SoHat.so.bai.put(b.get().getUUID(), new ArrayList<>(List.of(bai("Của B", datCau, lang))));
		});
		baiThu(a, "xoa", 0);
		baiThu(a, "sua", 0);
		man(a, "bai");
		nut(a, "dathatbai", () -> "xoax:" + maBai(a.get(), 0));
		lam(() -> kiem("bam nut khac roi nut xoa cu: khong xoa", Soan.baiCua(a.get().getUUID()).size() == 2, ""));
		baiThu(b, "xoa", 0);
		nut(b, "dathatbai", () -> "xoax:" + maBai(a.get(), 0));
		lam(() -> {
			kiem("xoax bai cua nguoi khac: ca hai con nguyen", Soan.baiCua(a.get().getUUID()).size() == 2 && Soan.baiCua(b.get().getUUID()).size() == 1, "");
			SoHat.so.bai.remove(b.get().getUUID());
		});
		lenh(a, "dathat tat");
		lam(() -> kiem("/dathat tat: vao danh sach tat tieng", SoHat.so.cam.contains(a.get().getUUID()), ""));
		lenh(a, "dathat mo");
		lam(() -> kiem("/dathat mo: ra khoi danh sach", !SoHat.so.cam.contains(a.get().getUUID()), ""));

		// ---------- Sửa bài: đổi tên giữa chừng, xoá trống ----------
		lam(() -> {
			Soan.xoaHet();
			SoHat.so.bai.put(a.get().getUUID(), new ArrayList<>(List.of(bai("Cũ", datCau, lang))));
		});
		baiThu(a, "sua", 0);
		lenh(a, "dathat ten 1 Ru Đêm");
		man(a, "soan");
		lam(() -> kiem("man soan ghi bai dang sua", ManDatHat.jsonCuoi.contains("Đang sửa «Ru Đêm»."), ManDatHat.jsonCuoi));
		nut(a, "dathatsoan", "luu");
		lam(() -> kiem("doi ten luc dang sua roi luu: van mot bai, giu ten moi",
			Soan.baiCua(a.get().getUUID()).stream().map(x -> x.ten).toList().equals(List.of("Ru Đêm")), Soan.baiCua(a.get().getUUID()).size()));
		baiThu(a, "sua", 0);
		nut(a, "dathatsoan", "xoa", "xoa", "dat", "viec:lang", "ket", "luu");
		lam(() -> {
			List<SoHat.Bai> ds = Soan.baiCua(a.get().getUUID());
			kiem("sua roi xoa trong, soan bai khac: bai cu con nguyen", ds.size() == 2 && ds.getFirst().ten.equals("Ru Đêm")
				&& Arrays.deepEquals(ds.getFirst().cau.toArray(), new int[][] {datCau, lang}), ds.size());
		});

		// ---------- Bốn màn lúc đầy ----------
		lam(() -> {
			for (int i = 3; i < 7; i++) cauDu((1000 + i) + ",1000", datCau);
			for (Viec4 v : Viec4.values()) SoHat.so.viec.put(v.ma, VungDat.NOT_VIEC);
			for (int i = 0; i < 6; i++) {
				for (String ma : List.of("lang", "tu")) {
					SoHat.Nho n = new SoHat.Nho();
					n.bai = bai("Bài nhớ có cái tên rất dài", datCau, lang);
					n.chu = a.get().getUUID();
					SoHat.so.o.get((1000 + i) + ",1000").nho.put(ma, n);
				}
			}
			List<SoHat.Bai> ds = new ArrayList<>();
			for (int i = 0; i < 8; i++) ds.add(bai("Bài có cái tên rất dài " + i, datCau, lang, lang, lang, lang, datCau));
			SoHat.so.bai.put(a.get().getUUID(), ds);
			for (int i = 0; i < 6; i++) Soan.them(Soan.cua(a.get().getUUID()), lang);
		});
		for (String nutChinh : List.of("soan", "bai", "kho")) {
			lenh(a, "dathat");
			lam(() -> kiem("man chinh luc day", loiMan(ManDatHat.jsonCuoi).isEmpty(), loiMan(ManDatHat.jsonCuoi)));
			nut(a, "dathat", nutChinh);
			lam(() -> kiem("man " + nutChinh + " luc day: khoi, co, so nut", loiMan(ManDatHat.jsonCuoi).isEmpty(), loiMan(ManDatHat.jsonCuoi)));
		}

		// ---------- Không lộ nốt chưa nghe ----------
		lam(() -> {
			Soan.xoaHet();
			SoHat.so = new SoHat.So();
			SoHat.so.canhO = CANH;
			cauDu(oA, datCau).soNot = 2;
			SoHat.so.viec.put("lang", 2);
		});
		lenh(a, "dathat");
		lam(() -> kiem("man chinh chi in not da nghe", ManDatHat.jsonCuoi.contains("Câu đất 2/5 " + Cau.thanh(Arrays.copyOf(datCau, 2)) + "\"")
			&& !ManDatHat.jsonCuoi.contains(Cau.thanh(datCau)), ManDatHat.jsonCuoi));
		nut(a, "dathat", "kho");
		lam(() -> kiem("kho chi in not da nghe", !ManDatHat.jsonCuoi.contains(Cau.thanh(lang)) && !ManDatHat.jsonCuoi.contains("Quái không tự sinh"), ManDatHat.jsonCuoi));
		// bậc 0: chỉ nghe
		lam(() -> {
			Soan.xoaHet();
			SoHat.so.bai.remove(a.get().getUUID());
			bam(a.get(), "dathatsoan", "n:0");
		});
		cho(6);
		lam(() -> {
			UUID u = a.get().getUUID();
			boolean nutKhoa = Soan.cua(u).trong();
			Soan.them(Soan.cua(u), datCau);
			Soan.them(Soan.cua(u), lang);
			String loi = Soan.luu(u);
			kiem("bac 0: ban soan khong nhan not, khong luu bai", Ngam.bac() == 0 && nutKhoa && Soan.CHUA_MO.equals(loi) && Soan.baiCua(u).isEmpty(), nutKhoa + " " + loi);
			Soan.xoaHet();
		});

		// ---------- Sáng tạo, khán giả, gục ----------
		List<String[]> moiNut = new ArrayList<>();
		lam(() -> {
			SoHat.so.o.get(oA).soNot = 5;
			SoHat.so.viec.put("lang", VungDat.NOT_VIEC);
			SoHat.so.dem.add(HoDat.NUOC.ma);
			SoHat.so.bai.put(a.get().getUUID(), new ArrayList<>(List.of(bai("Cũ", datCau, lang))));
			Soan.them(Soan.cua(a.get().getUUID()), datCau);
			Soan.them(Soan.cua(a.get().getUUID()), lang);
			// bậc 2, Ngấm đủ và đủ TT: có nút đóng dấu bấm được
			for (int i = 3; i < 6; i++) cauDu((1000 + i) + ",1000", datCau);
			SoHat.so.viec.put("tu", VungDat.NOT_VIEC);
			SoHat.Ngam1 g = new SoHat.Ngam1();
			g.soBai = CauHinh.baiCanDu;
			g.bai = bai("Cũ", datCau, lang);
			g.cong.add(a.get().getUUID());
			SoHat.so.o.get(oA).ngam.put("lang", g);
			HoSo.congTanTinh(a.get(), 100, "thu");
		});
		for (String[] m : new String[][] {{null, "dathat"}, {"soan", "dathatsoan"}, {"bai", "dathatbai"}, {"kho", "dathatkho"}}) {
			lenh(a, "dathat");
			if (m[0] != null) nut(a, "dathat", m[0]);
			lam(() -> {
				for (String id : nutCua(ManDatHat.jsonCuoi)) {
					moiNut.add(new String[] {m[1], id});
					// nút xác nhận chỉ hiện sau lần bấm đầu: xếp ngay sau nó
					if (id.startsWith("xoa:")) moiNut.add(new String[] {m[1], "xoax:" + id.substring(4)});
				}
			});
		}
		for (String cheDo : List.of("sang tao", "khan gia", "guc")) {
			lam(() -> {
				nho[0] = so();
				nho[1] = String.valueOf(HoSo.tanTinh(a.get()));
				nho[2] = "";
				if (cheDo.equals("guc")) kiem("danh guc duoc nguoi gia", Guc.ep(a.get(), true), "");
				else a.get().setGameMode(cheDo.equals("sang tao") ? GameType.CREATIVE : GameType.SPECTATOR);
			});
			VIEC.add(i -> {
				if (i % 6 != 0) return false;
				if (i / 6 >= moiNut.size()) return true;
				bam(a.get(), moiNut.get(i / 6)[0], moiNut.get(i / 6)[1]);
				if (Dien.dang(a.get().getUUID()) || Nghe.dang(a.get().getUUID())) nho[2] += " " + moiNut.get(i / 6)[1];
				return false;
			});
			lam(() -> {
				boolean duNut = moiNut.stream().anyMatch(x -> x[1].startsWith("dau:")) && moiNut.stream().anyMatch(x -> x[1].startsWith("xoax:"));
				kiem(cheDo + ": bam moi nut ca dau va xoax, so va TT khong doi, khong mo phien", so().equals(nho[0]) && String.valueOf(HoSo.tanTinh(a.get())).equals(nho[1])
					&& nho[2].isEmpty() && duNut && moiNut.size() > 15, moiNut.size() + " " + duNut + " phien:" + nho[2]);
				Guc.ep(a.get(), false);
				a.get().setGameMode(GameType.SURVIVAL);
				a.get().getAbilities().invulnerable = true;
				a.get().setNoGravity(true);
				a.get().teleportTo(ax + 0.5, Y, az + 0.5);
				gio += 2000;
			});
			cho(10);
		}

		// ---------- Tắt giữa lúc đang diễn ----------
		lam(() -> {
			SoHat.Nho n = new SoHat.Nho();
			n.x = ax;
			n.z = az;
			n.r = 16;
			n.bai = bai("Cũ", datCau, lang);
			n.chu = a.get().getUUID();
			SoHat.so.o.get(oA).nho.put("lang", n);
			Ngam.doiNho.run();
		});
		baiThu(a, "choi", 0);
		lam(() -> {
			kiem("dang dien va o nho dang lang", Dien.dang(a.get().getUUID()) && manh(ax, az) > 0, ManDatHat.loiCuoi);
			// còn nốt trong hàng đợi lúc tắt
			Tieng.hen(List.of(a.get()), a.get().position(), HoDat.DONGCO, List.of(new int[] {1, 2, 3, 4, 5}), AM_DAU);
			goiDau = 0;
			CongTac.dat("dathat", false);
		});
		cho(5);
		lam(() -> {
			kiem("tat: im, het moi tac dung", !Dien.dang(a.get().getUUID()) && manh(ax, az) == 0, manh(ax, az));
			nho[0] = Files.readString(SoHat.tep);
			nho[1] = hoSoBoPhut(a.get());
			nho[2] = so();
		});
		lenh(a, "dathat nghe");
		nut(a, "dathatbai", () -> "choi:" + maBai(a.get(), 0));
		lam(() -> gio += 2000);
		cho(40);
		lam(() -> kiem("tat: khong ghi them gi", Files.readString(SoHat.tep).equals(nho[0]) && hoSoBoPhut(a.get()).equals(nho[1]) && !coNut(a.get()),
			"tep " + Files.readString(SoHat.tep).equals(nho[0]) + ", nut " + coNut(a.get()) + ", ho so " + nho[1] + " -> " + hoSoBoPhut(a.get())));
		lam(() -> {
			CongTac.dat("dathat", true);
			CongTac.dat("dathat.ngam", true);
			CongTac.dat("dathat.behai", true);
		});
		cho(60);
		lam(() -> {
			kiem("tat: not dang cho bi bo, bat lai khong phat tiep", goiDau == 0, goiDau);
			// tên người đang online được ghi lại lúc bật, không thuộc ba thứ câu này kiểm
			kiem("bat lai: bai, kho, o nho con nguyen", boTen(so()).equals(boTen(nho[2])) && manh(ax, az) > 0, manh(ax, az) + " " + nho[2] + " -> " + so());
			kiem("nguoi khong dung he: ho so khong co khoa dathat", !cayHoSo(b.get()).toString().contains("dathat"), "");
		});

		// ---------- Sức chiến đấu khi bốn hệ cùng bật ----------
		lam(() -> {
			for (int k = 0; k < HE_KHAC.length; k++) {
				heKhac[k] = CongTac.bat(HE_KHAC[k]);
				CongTac.dat(HE_KHAC[k], true);
			}
			daBat[0] = true;
			toi(a.get(), ax, az);
			lenhMc(s, "summon minecraft:husk " + (ax + 2.5) + " " + Y + " " + (az + 0.5) + " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:[\"hattron\"]}");
		});
		cho(25);
		lam(() -> {
			var q = w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, a.get().getBoundingBox().inflate(6), e -> e.entityTags().contains("hattron"));
			quai.addAll(q);
			do_[0] = satThuong(w, a.get(), quai.getFirst());
			CongTac.dat("dathat", false);
		});
		cho(25);
		lam(() -> {
			do_[1] = satThuong(w, a.get(), quai.getFirst());
			kiem("bon he cung bat: sat thuong gay va chiu nhu khi dathat tat", do_[0][0] > 0 && do_[0][1] > 0 && Arrays.equals(do_[0], do_[1]),
				Arrays.toString(do_[0]) + " " + Arrays.toString(do_[1]));
			quai.forEach(net.minecraft.world.entity.Entity::discard);
			CongTac.dat("dathat", true);
			CongTac.dat("dathat.ngam", true);
		});
		cho(5);
		lam(() -> lenhMc(s, "dq15-dathat xoa " + oA.replace(',', ' ')));
		cho(5);
		lam(() -> kiem("dq15-dathat xoa: o het nho, manh ve 0", SoHat.so.o.get(oA).nho.isEmpty() && SoHat.so.o.get(oA).ngam.isEmpty() && manh(ax, az) == 0, manh(ax, az)));
		lam(TuKiemHat::sangDon);
	}
}
