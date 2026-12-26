package dqkhu;

import dqchung.CongTac;
import dqchung.HeSoMoi;
import dqquai.XepHang;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nền, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-khu-nen, kết quả ở log, dòng [Thu]. */
final class TuKiemNen {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "KhuNenThu";
	/** Nguồn hệ số chỉ của bài thử, gỡ hết lúc dọn. */
	private static final String[] NGUON = {"thu.a", "thu.b", "thu.c"};
	private static final int LAN = 40;
	private static final int MAU_THU = 4000;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Khối gốc ở sàn thử, để trả lại. */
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

	private TuKiemNen() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-khu-nen")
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
		LOG.info("[Thu] {} khu-nen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static void lam(Viec v) {
		VIEC.add(i -> {
			v.chay();
			return true;
		});
	}

	/** Đợi tới khi điều kiện đúng; quá hạn thì in HONG rồi đi tiếp. */
	private static void doi(String ten, int toiDa, BooleanSupplier x) {
		VIEC.add(i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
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

	private static Mob quai(ServerLevel w, BlockPos o, String the) {
		Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		m.setNoAi(true);
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		if (the != null) m.addTag(the);
		w.addFreshEntity(m);
		QUAI.add(m);
		return m;
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) <= 0.01;
	}

	private static String so(double... v) {
		StringBuilder s = new StringBuilder();
		for (double x : v) s.append(String.format(Locale.ROOT, "%.4f ", x));
		return s.toString().strip();
	}

	private static void goNguon() {
		for (String n : NGUON) HeSoMoi.go(n);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 6, 200, sinh.getZ() + 6);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[1];
		/* {đánh thường, đánh hung thần, chịu thường, chịu hung thần} lúc không có nguồn */
		double[] nen = new double[4];
		Mob[] mob = new Mob[4];

		lam(() -> {
			cu[0] = CongTac.bat("khu");
			CongTac.dat("khu", false);
			goNguon();
			CU.clear();
			QUAI.clear();
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			Method macDinh = CongTac.class.getDeclaredMethod("macDinh", String.class);
			macDinh.setAccessible(true);
			StringBuilder thay = new StringBuilder();
			boolean tat = true;
			for (String k : new String[] {"khu", "khu.quai", "khu.phuc"}) {
				boolean v = (boolean) macDinh.invoke(null, k);
				tat &= !v;
				thay.append(k).append('=').append(v).append(' ');
			}
			java.lang.reflect.Field khoa = CongTac.class.getDeclaredField("KHOA");
			khoa.setAccessible(true);
			kiem("ba khoa tat san", tat && ((List<?>) khoa.get(null)).containsAll(List.of("khu", "khu.quai", "khu.phuc")), thay);
		});
		doi("nguoi gia vao", 400, () -> ai.get() != null);
		lam(() -> {
			for (int x = -5; x <= 5; x++) {
				for (int z = -5; z <= 5; z++) {
					BlockPos p = san.offset(x, 0, z);
					CU.put(p, w.getBlockState(p));
					w.setBlock(p, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			ai.get().teleportTo(san.getX() + 0.5, san.getY() + 1, san.getZ() + 0.5);
		});
		VIEC.add(i -> i >= 80); // hết thời gian được che lúc mới vào
		lam(() -> {
			ServerPlayer p = ai.get();
			mob[0] = quai(w, san.offset(3, 1, 0), null);
			mob[1] = quai(w, san.offset(-3, 1, 0), "dqquai.hang.hungthan");
			mob[2] = quai(w, san.offset(0, 1, 3), null);
			mob[3] = quai(w, san.offset(0, 1, -3), "dqquai.hang.hungthan");
			DamageSource danh = w.damageSources().playerAttack(p);
			DamageSource thuong = w.damageSources().mobAttack(mob[2]);
			DamageSource hung = w.damageSources().mobAttack(mob[3]);
			nen[0] = don(w, mob[0], danh, 10);
			nen[1] = don(w, mob[1], danh, 10);
			nen[2] = don(w, p, thuong, 4);
			nen[3] = don(w, p, hung, 4);
			kiem("don nen co sat thuong", nen[0] > 0 && nen[1] > 0 && nen[2] > 0 && nen[3] > 0, so(nen));

			// công tắc tắt: nguồn theo công tắc trả 0, qua mixin vẫn y như trước
			HeSoMoi.dangKyGay(NGUON[0], 0.3, (x, y) -> CongTac.bat("khu") ? 0.3 : 0);
			HeSoMoi.dangKyChiu(NGUON[0], 0.2, x -> CongTac.bat("khu") ? 0.2 : 0);
			double a = don(w, mob[0], danh, 10), b = don(w, p, thuong, 4);
			kiem("tat: don khong doi", gan(a / nen[0], 1) && gan(b / nen[2], 1), so(a, nen[0], b, nen[2]));
			goNguon();

			// trần
			double goc = HeSoMoi.gay(p, mob[0]), gocChiu = HeSoMoi.chiu(p);
			HeSoMoi.dangKyGay(NGUON[0], 0.1, (x, y) -> 0.3);
			double mot = HeSoMoi.gay(p, mob[0]);
			kiem("tran nguon: 0,3 vao suat 0,1 ra 0,1", gan(mot - goc, 0.1), so(goc, mot));
			goNguon();
			for (String n : NGUON) HeSoMoi.dangKyGay(n, 0.3, (x, y) -> 0.3);
			HeSoMoi.dangKyChiu(NGUON[0], 0.4, x -> 0.4);
			double tong = HeSoMoi.gay(p, mob[0]), chiu = HeSoMoi.chiu(p);
			kiem("tran tong: gay 0,9 ra 0,5, chiu 0,4 ra 0,25", gan(tong, 0.5) && gan(chiu, 0.25), so(tong, chiu, gocChiu));
			goNguon();

			// một lần, qua đường MCEndgame
			HeSoMoi.dangKyGay(NGUON[0], 0.1, (x, y) -> 0.1);
			HeSoMoi.dangKyChiu(NGUON[0], 0.1, x -> 0.1);
			double g = don(w, mob[0], danh, 10), c = don(w, p, thuong, 4);
			kiem("nhan mot lan qua MCEndgame: gay 1,10, chiu 0,90", FabricLoader.getInstance().isModLoaded("mcendgame") && gan(g / nen[0], 1.1) && gan(c / nen[2], 0.9), so(g / nen[0], c / nen[2]));

			kiem("mixin he so da ap", HeSoMoi.mixinDaAp, HeSoMoi.mixinDaAp);

			// sau hạng quái: hạng vẫn còn, hệ số nhân thêm đúng một lần
			double gh = don(w, mob[1], danh, 10), ch = don(w, p, hung, 4);
			kiem("sau hang quai: don hung than van theo hang va chia dung he so", nen[3] / nen[2] > 1.01 && gan(gh / nen[1], 1.1) && gan(ch / nen[3], 0.9), so(nen[3] / nen[2], gh / nen[1], ch / nen[3]));
			float tuMinh = HeSoMoi.sauTru(p, danh, 10);
			kiem("nguoi danh nguoi khong doi", tuMinh == 10, tuMinh);
			goNguon();
		});
		lam(() -> hangQuai(w, san.above()));
		lam(TuKiemNen::cauHinh);
		lam(() -> {
			goNguon();
			QUAI.forEach(Entity::discard);
			QUAI.clear();
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU.clear();
			lenhMc(s, "player " + TEN + " kill");
			CongTac.dat("khu", cu[0]);
			CauHinh.doc(DqKhu.tepCauHinh());
		});
		doi("nguoi gia ra", 200, () -> ai.get() == null);
		lam(() -> LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong));
	}

	/** Đếm hạng của nhiều con zombie mới, gộp yếu với thường (trong nhà hay loài chỉ mạnh thì yếu thành thường). */
	private static double[] phanBo(ServerLevel w, BlockPos o) {
		double[] d = new double[4];
		for (int i = 0; i < MAU_THU; i++) {
			Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.NATURAL);
			m.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
			XepHang.sinhTuNhien(m);
			var the = m.entityTags();
			int h = the.contains("dqquai.hang.khoe") ? 1 : the.contains("dqquai.hang.tinhnhue") ? 2 : the.contains("dqquai.hang.hungthan") ? 3 : 0;
			d[h] += 100.0 / MAU_THU;
		}
		return d;
	}

	/** Khoảng lệch lớn nhất (điểm phần trăm) giữa số đếm và bảng 5 hạng. */
	private static double lech(double[] dem, double[] bang) {
		double[] gop = {bang[0] + bang[1], bang[2], bang[3], bang[4]};
		double lon = 0;
		for (int i = 0; i < 4; i++) lon = Math.max(lon, Math.abs(dem[i] - gop[i]));
		return lon;
	}

	private static void hangQuai(ServerLevel w, BlockPos o) throws Exception {
		Class<?> cauHinh = Class.forName("dqquai.CauHinh"), ngay = Class.forName("dqquai.Ngay");
		Method tyLe = cauHinh.getDeclaredMethod("tyLe", int.class), nay = ngay.getDeclaredMethod("nay"), ep = ngay.getDeclaredMethod("ep", int.class);
		tyLe.setAccessible(true);
		nay.setAccessible(true);
		ep.setAccessible(true);
		// ngày mà cộng 10 thì bảng tỷ lệ đổi nhiều nhất
		int chon = 1;
		double xa = -1;
		for (int n = 1; n <= 200; n++) {
			double[] a = (double[]) tyLe.invoke(null, n), b = (double[]) tyLe.invoke(null, n + 10);
			double k = lech(new double[] {a[0] + a[1], a[2], a[3], a[4]}, b);
			if (k > xa) {
				xa = k;
				chon = n;
			}
		}
		int ngayCu = (int) nay.invoke(null);
		ToIntFunction<Entity> buCu = XepHang.bu;
		try {
			ep.invoke(null, chon);
			double[] truoc = (double[]) tyLe.invoke(null, chon), sau = (double[]) tyLe.invoke(null, chon + 10);
			XepHang.bu = e -> 0;
			double k0 = lech(phanBo(w, o), truoc);
			kiem("bu 0: phan bo hang nhu cu", k0 < 3, "ngay " + chon + ", lech " + so(k0));
			XepHang.bu = e -> 10;
			double k10 = lech(phanBo(w, o), sau);
			kiem("bu 10: phan bo bang tyLe(ngay+10)", xa > 6 && k10 < 3, "ngay " + chon + ", hai bang cach " + so(xa) + ", lech " + so(k10));
		} finally {
			XepHang.bu = buCu;
			ep.invoke(null, ngayCu);
		}
	}

	private static boolean laMacDinh() {
		return CauHinh.tam.equals("diemsinh") && CauHinh.canhO == 512 && CauHinh.soVanh == 2 && CauHinh.soRe[0] == 2 && CauHinh.soRe[1] == 3
			&& CauHinh.vong == 24 && CauHinh.congDiem == 600 && CauHinh.haiDangDiem == 1500 && CauHinh.chienGiay[0] == 90 && CauHinh.buNgay[1] == 10
			&& CauHinh.phuc.size() == 3 && CauHinh.phuc.get(8).mau() == 2 && CauHinh.denToiDa == 5 && CauHinh.diemHang.get("minecraft:ender_pearl") == 200;
	}

	private static void cauHinh() throws Exception {
		Path tam = Files.createTempDirectory("dq-khu");
		Path tep = tam.resolve("dq-khu.json");
		try {
			CauHinh.doc(tep);
			kiem("thieu tep: ra mac dinh", laMacDinh(), CauHinh.canhO);
			Files.writeString(tep, "{\"tam\":5,\"canhO\":\"rong\",\"soVanh\":9,\"soRe\":[1],\"vong\":2.5,\"phuc\":{\"3\":[0.5]},\"diemHang\":{\"a:b\":-1},\"denToiDa\":null,\"congDiem\":700}");
			CauHinh.doc(tep);
			boolean rieng = CauHinh.congDiem == 700;
			CauHinh.congDiem = 600;
			kiem("khoa hong: ra mac dinh, khoa dung van duoc doc", rieng && laMacDinh(), CauHinh.canhO + " " + CauHinh.vong + " " + rieng);
			Files.writeString(tep, "{\"canhO\":");
			CauHinh.doc(tep);
			kiem("tep cut: ra mac dinh", laMacDinh(), CauHinh.canhO);
		} finally {
			Files.deleteIfExists(tep);
			Files.delete(tam);
		}
	}
}
