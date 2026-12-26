package dqkhu;

import com.mojang.authlib.GameProfile;
import dqchung.CongTac;
import dqchung.HeSoMoi;
import dqchung.HoSo;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm Đèn và phúc, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-khu-den, kết quả ở log, dòng [Thu]. */
final class TuKiemDen {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "KhuDenThu";
	private static final int LAN = 40;
	/** Sai số tương đối khi so sát thương, nhỏ hơn hiệu ứng nhỏ nhất cần thấy (2 %). */
	private static final double SAI = 0.008;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>();
	private static final List<Entity> QUAI = new ArrayList<>();
	private static int dem;
	private static int dat;
	private static int hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemDen() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				boolean xong = true;
				try {
					xong = VIEC.peek().chay(dem++);
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
				}
				if (!xong) return;
				VIEC.poll();
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-khu-den")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} khu-den: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			v.chay();
			return true;
		});
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	/** Kiểm: điều kiện phải đúng trong hạn tick. */
	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			boolean ok = x.getAsBoolean();
			if (!ok && i < toiDa) return false;
			kiem(ten, ok, "tick " + i + "/" + toiDa);
			return true;
		});
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	/** Trung bình máu mất qua nhiều đòn; hồi đầy trước mỗi đòn. */
	private static double don(ServerLevel w, LivingEntity nan, DamageSource s, float goc) {
		double tong = 0;
		for (int i = 0; i < LAN; i++) {
			nan.setHealth(nan.getMaxHealth());
			nan.damageCooldownTime = 0;
			float truoc = nan.getHealth();
			nan.hurtServer(w, s, goc);
			tong += truoc - nan.getHealth();
		}
		nan.setHealth(nan.getMaxHealth());
		return tong / LAN;
	}

	private static Mob sinh(ServerLevel w, EntityType<? extends Mob> loai, BlockPos o) {
		Mob m = loai.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a / b - 1) <= SAI;
	}

	private static boolean bang(double a, double b) {
		return Math.abs(a - b) <= 1e-9;
	}

	private static String so(double... v) {
		StringBuilder s = new StringBuilder();
		for (double x : v) s.append(String.format(Locale.ROOT, "%.4f ", x));
		return s.toString().strip();
	}

	private static Object tinh(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	/** Đặt XP bằng cấp và điểm lẻ; totalExperience để 0 cho chắc là không ai dùng tới. */
	private static void datXp(ServerPlayer p, int cap, int le) {
		p.setExperienceLevels(cap);
		p.setExperiencePoints(le);
		p.totalExperience = 0;
	}

	private static void datTt(ServerPlayer p, long tt) {
		HoSo.truTanTinh(p, HoSo.tanTinh(p));
		HoSo.congTanTinh(p, tt, "thu");
	}

	private static String xpTt(ServerPlayer p) {
		return "cap " + p.experienceLevel + " le " + so(p.experienceProgress) + " tt " + HoSo.tanTinh(p) + " den " + Den.cap(p);
	}

	private static double tim(ServerPlayer p) {
		AttributeModifier m = p.getAttribute(Attributes.MAX_HEALTH).getModifier(Den.MA_TIM);
		return m == null ? 0 : m.amount();
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[2];
		IntSupplier soSangCu = Den.soSang;
		Predicate<ServerPlayer> oChimCu = Den.oChim;
		int[] o = new int[1];
		boolean[] chim = new boolean[1];
		UUID[] id = new UUID[1];
		/* máu tối đa khi không có phúc và khi có phúc */
		double[] mau = new double[2];

		lam(() -> {
			cu[0] = CongTac.bat("khu");
			CongTac.dat("khu", true);
			cu[1] = CongTac.bat("khu.phuc"); // khoá con chỉ đọc đúng khi khoá cha bật
			CongTac.dat("khu.phuc", true);
			CauHinh.doc(Path.of("khong-co-tep-nay")); // số mặc định
			o[0] = 0;
			chim[0] = false;
			Den.soSang = () -> o[0];
			Den.oChim = p -> chim[0];
			CU.clear();
			QUAI.clear();
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(i -> {
			if (ai.get() != null) return true;
			if (i < 400) return false;
			kiem("qua han: nguoi gia vao", false, i);
			return true;
		});
		lam(() -> {
			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					BlockPos p = san.offset(x, 0, z);
					CU.put(p, w.getBlockState(p));
					w.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
			HoSo.ghiSo(p, "khu.den", 0);
			datTt(p, 0);
		});
		cho(80); // hết thời gian được che lúc mới vào

		lam(() -> {
			int[] so = {2, 3, 8, 20, 24};
			double[] st = {0, 0.01, 0.02, 0.04, 0.04};
			for (int i = 0; i < so.length; i++) {
				double v = Den.phucTheoO(so[i]).satThuong();
				kiem("phuc o " + so[i] + " o", bang(v, st[i]), so(v));
			}
		});

		// giá và điều kiện nâng Đèn
		lam(() -> {
			ServerPlayer p = ai.get();
			datXp(p, 65, 330); // 11.000 XP
			datTt(p, 159);
			boolean a = Den.nang(p);
			kiem("thieu Tan Tinh: khong tru thu nao", !a && p.experienceLevel == 65 && HoSo.tanTinh(p) == 159 && Den.cap(p) == 0, xpTt(p));
			datXp(p, 12, 7); // cấp 12 là 216 XP
			datXp(p, 11, 12); // 199 XP
			datTt(p, 2400);
			float le = p.experienceProgress;
			boolean b = Den.nang(p);
			kiem("thieu XP: khong tru thu nao", !b && p.experienceLevel == 11 && p.experienceProgress == le && HoSo.tanTinh(p) == 2400 && Den.cap(p) == 0, xpTt(p));
			datXp(p, 65, 330);
			int len = 0;
			for (int i = 0; i < 5; i++) if (Den.nang(p)) len++;
			kiem("gia 5 cap dung 11.000 XP va 2.400 Tan Tinh", len == 5 && Den.cap(p) == 5 && p.experienceLevel == 0 && p.experienceProgress == 0 && HoSo.tanTinh(p) == 0, len + " lan, " + xpTt(p));
			datXp(p, 100, 0);
			datTt(p, 5000);
			boolean c = Den.nang(p);
			kiem("cap 6 bi tu choi, khong tru", !c && Den.cap(p) == 5 && p.experienceLevel == 100 && HoSo.tanTinh(p) == 5000, xpTt(p));
			datXp(p, 0, 0);
			datTt(p, 0);
		});

		// đòn thật qua mixin
		lam(() -> {
			ServerPlayer p = ai.get();
			Mob quai = sinh(w, EntityTypes.ZOMBIE, san.offset(3, 1, 0));
			Mob danhTa = sinh(w, EntityTypes.ZOMBIE, san.offset(0, 1, 3));
			Mob bo = sinh(w, EntityTypes.COW, san.offset(-3, 1, 0));
			DamageSource danh = w.damageSources().playerAttack(p);
			DamageSource bi = w.damageSources().mobAttack(danhTa);
			o[0] = 0;
			chim[0] = false;
			CongTac.dat("khu", false);
			double nenDanh = don(w, quai, danh, 10), nenChiu = don(w, p, bi, 4), nenBo = don(w, bo, danh, 10);
			kiem("don nen co sat thuong", nenDanh > 0 && nenChiu > 0 && nenBo > 0, so(nenDanh, nenChiu, nenBo));
			o[0] = 20;
			chim[0] = true;
			double a = don(w, quai, danh, 10), b = don(w, p, bi, 4);
			kiem("tat khu: don bang nen", gan(a, nenDanh) && gan(b, nenChiu), so(a / nenDanh, b / nenChiu));
			datXp(p, 100, 0);
			datTt(p, 5000);
			HoSo.ghiSo(p, "khu.den", 0);
			boolean len = Den.nang(p);
			kiem("tat khu: khong nang duoc, khong tru", !len && p.experienceLevel == 100 && HoSo.tanTinh(p) == 5000, xpTt(p));
			datXp(p, 0, 0);
			datTt(p, 0);
			CongTac.dat("khu", true);

			HoSo.ghiSo(p, "khu.den", 0);
			chim[0] = false;
			double g = don(w, quai, danh, 10), h = don(w, bo, danh, 10);
			kiem("phuc 20 o: don that len quai +4 %", gan(g / nenDanh, 1.04), so(g / nenDanh));
			kiem("phuc khong len con khong phai quai", gan(h / nenBo, 1), so(h / nenBo));
			CongTac.dat("khu.phuc", false);
			double k = don(w, quai, danh, 10);
			kiem("tat khu.phuc: don len quai bang nen", gan(k / nenDanh, 1), so(k / nenDanh));
			CongTac.dat("khu.phuc", true);

			o[0] = 0;
			HoSo.ghiSo(p, "khu.den", 5);
			chim[0] = true;
			double c = don(w, quai, danh, 10), d = don(w, p, bi, 4);
			kiem("Den cap 5 trong o chim: don +5 %, chiu -4 %", gan(c / nenDanh, 1.05) && gan(d / nenChiu, 0.96), so(c / nenDanh, d / nenChiu));
			chim[0] = false;
			double e = don(w, quai, danh, 10), f = don(w, p, bi, 4);
			kiem("Den ngoai o chim (o sang): 0", gan(e / nenDanh, 1) && gan(f / nenChiu, 1) && Den.gay(p, quai) == 0 && Den.chiu(p) == 0, so(e / nenDanh, f / nenChiu));

			chim[0] = true;
			for (var chieu : List.of(Level.NETHER, Level.END)) {
				FakePlayer kia = FakePlayer.get(s.getLevel(chieu), new GameProfile(UUID.randomUUID(), "KhuDenXa"));
				HoSo.ghiSo(kia, "khu.den", 5);
				double gk = Den.gay(kia, quai), ck = Den.chiu(kia);
				kiem("Den o " + chieu.identifier().getPath() + ": 0", Den.cap(kia) == 5 && gk == 0 && ck == 0, so(gk, ck));
			}

			o[0] = 20;
			FakePlayer ban = FakePlayer.get(w, new GameProfile(UUID.randomUUID(), "KhuDenBan"));
			float v = HeSoMoi.sauTru(ban, danh, 10);
			kiem("nguoi danh nguoi khong doi", v == 10, v);
			chim[0] = false;
			o[0] = 0;
			QUAI.forEach(Entity::discard);
			QUAI.clear();
		});

		// tim
		lam(() -> o[0] = 7);
		cho(25);
		lam(() -> {
			ServerPlayer p = ai.get();
			mau[0] = p.getMaxHealth();
			kiem("tim: 7 o khong them", tim(p) == 0, so(tim(p), mau[0]));
			o[0] = 8;
		});
		doi("tim: co modifier sau khi du 8 o", 21, () -> tim(ai.get()) == 2);
		lam(() -> {
			ServerPlayer p = ai.get();
			mau[1] = p.getMaxHealth();
			kiem("tim: 8 o them 2 mau", tim(p) == 2 && mau[1] - mau[0] >= 1.99, so(tim(p), mau[0], mau[1]));
			// cùng đường PlayerList.respawn của người chết thật
			ServerPlayer moi = s.getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
			moi.connection.player = moi;
		});
		cho(45);
		lam(() -> {
			ServerPlayer p = ai.get();
			kiem("tim: chet hoi sinh khong cong doi", tim(p) == 2 && Math.abs(p.getMaxHealth() - mau[1]) <= 0.01, so(tim(p), mau[1], p.getMaxHealth()));
			CongTac.dat("khu.phuc", false);
		});
		doi("tim: tat khu.phuc thi mat trong 1 giay", 21, () -> tim(ai.get()) == 0);
		lam(() -> CongTac.dat("khu.phuc", true));
		doi("tim: bat lai thi co", 21, () -> tim(ai.get()) == 2);
		lam(() -> CongTac.dat("khu", false));
		doi("tim: tat khu thi mat trong 1 giay", 21, () -> tim(ai.get()) == 0);

		// dọn
		lam(() -> {
			Den.soSang = soSangCu;
			Den.oChim = oChimCu;
			CongTac.dat("khu", true);
			CongTac.dat("khu.phuc", cu[1]);
			CongTac.dat("khu", cu[0]);
			CauHinh.doc(DqKhu.tepCauHinh());
			QUAI.forEach(Entity::discard);
			QUAI.clear();
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			ServerPlayer p = ai.get();
			if (p == null) return;
			datXp(p, 0, 0);
			p.getAttribute(Attributes.MAX_HEALTH).removeModifier(Den.MA_TIM);
			// xoá cả hồ sơ thử: cấp Đèn, Tàn Tinh và số cả đời
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) tinh(HoSo.class, "LOAI"));
			// sau hồi sinh không còn là người giả của Carpet nên gỡ thẳng khỏi danh sách
			s.getPlayerList().remove(p);
		});
		cho(5);
		lam(() -> {
			((Map<?, ?>) tinh(HoSo.class, "BANG")).remove(id[0]);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		});
	}
}
