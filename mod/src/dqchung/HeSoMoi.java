package dqchung;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Hệ số sát thương của các hệ mới: "gay" là phần cộng thêm khi người chơi đánh, "chiu" là phần giảm khi người chơi chịu đòn.
 * Mỗi nguồn bị ép trần theo suất đã đăng ký, tổng lại bị ép trần chung. Người đánh người không đổi. Chỉ gọi trên luồng server.
 */
public final class HeSoMoi {
	public static final double TRAN_GAY = 0.50;
	public static final double TRAN_CHIU = 0.25;

	/** Nguồn "gay" cần biết nguồn sát thương; nguon là null khi hỏi ngoài một đòn. */
	public interface GayNguon {
		double tinh(ServerPlayer p, LivingEntity nan, DamageSource nguon);
	}

	private record Gay(String he, double suat, GayNguon ham) {}

	private record Chiu(String he, double suat, ToDoubleFunction<ServerPlayer> ham) {}

	/** Mảng thay cả khi đăng ký, để đường đánh duyệt mà không cấp phát. */
	private static volatile Gay[] gay = new Gay[0];
	private static volatile Chiu[] chiu = new Chiu[0];

	/** Một trong hai mixin đã chạy vào đây ít nhất một lần; bài thử đọc. */
	public static volatile boolean mixinDaAp;

	private HeSoMoi() {}

	public static void dangKyGay(String he, double suat, ToDoubleBiFunction<ServerPlayer, LivingEntity> ham) {
		dangKyGayNguon(he, suat, (p, nan, nguon) -> ham.applyAsDouble(p, nan));
	}

	public static void dangKyGayNguon(String he, double suat, GayNguon ham) {
		kiemSuat(suat);
		for (Gay g : gay) if (g.he.equals(he)) throw new IllegalStateException("nguon gay dang ky hai lan: " + he);
		Gay[] moi = Arrays.copyOf(gay, gay.length + 1);
		moi[gay.length] = new Gay(he, suat, ham);
		gay = moi;
	}

	public static void dangKyChiu(String he, double suat, ToDoubleFunction<ServerPlayer> ham) {
		kiemSuat(suat);
		for (Chiu c : chiu) if (c.he.equals(he)) throw new IllegalStateException("nguon chiu dang ky hai lan: " + he);
		Chiu[] moi = Arrays.copyOf(chiu, chiu.length + 1);
		moi[chiu.length] = new Chiu(he, suat, ham);
		chiu = moi;
	}

	/** Gỡ mọi nguồn của một hệ (bài thử). */
	public static void go(String he) {
		List<Gay> g = new ArrayList<>(List.of(gay));
		g.removeIf(x -> x.he.equals(he));
		gay = g.toArray(Gay[]::new);
		List<Chiu> c = new ArrayList<>(List.of(chiu));
		c.removeIf(x -> x.he.equals(he));
		chiu = c.toArray(Chiu[]::new);
	}

	private static void kiemSuat(double suat) {
		if (!(suat >= 0) || !Double.isFinite(suat)) throw new IllegalArgumentException("suat khong hop le: " + suat);
	}

	/** Có nguồn nào đăng ký không; mixin hỏi trước để thoát sớm. */
	public static boolean co() {
		return gay.length > 0 || chiu.length > 0;
	}

	public static double gay(ServerPlayer p, LivingEntity nan) {
		return gay(p, nan, null);
	}

	public static double gay(ServerPlayer p, LivingEntity nan, DamageSource nguon) {
		double tong = 0;
		for (Gay g : gay) tong += ep(g.ham.tinh(p, nan, nguon), g.suat);
		return Math.min(tong, TRAN_GAY);
	}

	public static double chiu(ServerPlayer p) {
		double tong = 0;
		for (Chiu c : chiu) tong += ep(c.ham.applyAsDouble(p), c.suat);
		return Math.min(tong, TRAN_CHIU);
	}

	/** Âm hay NaN thì coi như 0. */
	private static double ep(double v, double suat) {
		return v > 0 ? Math.min(v, suat) : 0;
	}

	/** Bước cuối của một đòn, gọi từ mixin. */
	public static float sauTru(LivingEntity nan, DamageSource s, float v) {
		if (!co() || !(v > 0)) return v;
		Entity ke = s.getEntity();
		if (nan instanceof ServerPlayer p) {
			if (ke instanceof Player) return v;
			double h = chiu(p);
			return h == 0 ? v : (float) (v * (1 - h));
		}
		if (nan instanceof Player || !(ke instanceof ServerPlayer p)) return v;
		double h = gay(p, nan, s);
		return h == 0 ? v : (float) (v * (1 + h));
	}
}
