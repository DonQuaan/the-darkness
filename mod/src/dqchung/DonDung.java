package dqchung;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Đòn do mã mod tự ra, cho đúng cặp người bị đánh, người đánh. Chỉ gọi trên luồng server.
 * ep: số trước giáp của một đòn trên đường tính của MCEndgame, thay đúng một lần ngay sau khi MCEndgame nhân xong mọi chỉ số tăng sát thương.
 * lap: món của đòn lặp, cho phần nhân theo món (quantri.SatThuong) vì đòn này không có thực thể trực tiếp.
 */
public final class DonDung {
	private static LivingEntity nanEp;
	private static Entity keEp;
	private static float soEp = Float.NaN;
	private static LivingEntity nanLap;
	private static Entity keLap;
	private static ItemStack monLap;

	private DonDung() {}

	public static void ep(LivingEntity nan, Entity ke, float so) {
		nanEp = nan;
		keEp = ke;
		soEp = so;
	}

	public static void lap(LivingEntity nan, Entity ke, ItemStack mon) {
		nanLap = nan;
		keLap = ke;
		monLap = mon;
	}

	/** Số ép còn chưa được dùng: đường tính chưa đi qua tinh(). */
	public static boolean conCho() {
		return !Float.isNaN(soEp);
	}

	public static void thoi() {
		nanEp = null;
		keEp = null;
		soEp = Float.NaN;
		nanLap = null;
		keLap = null;
		monLap = null;
	}

	public static float tinh(LivingEntity nan, Entity ke, float so) {
		if (!conCho() || nan != nanEp || ke != keEp) return so;
		float ra = soEp;
		nanEp = null;
		keEp = null;
		soEp = Float.NaN;
		return ra;
	}

	/** Món tính hệ số cho đòn này: món của đòn lặp, ngoài ra là món của nguồn sát thương. */
	public static ItemStack vuKhi(LivingEntity nan, Entity ke, ItemStack cuaNguon) {
		return monLap != null && nan == nanLap && ke == keLap ? monLap : cuaNguon;
	}
}
