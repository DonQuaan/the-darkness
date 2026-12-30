package dq2vukhi;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Đâm Lưng: đứng sau lưng mục tiêu thì đòn mạnh thêm phần he. Muốn ăn được phải vòng ra sau hoặc để bạn kéo nó quay đi. */
public final class DongDamLung implements Dong {
	/** Cos của góc giữa hướng mặt mục tiêu và hướng tới người đánh; từ đây trở xuống là sau lưng (hình quạt rộng chừng 140 độ). */
	static final double NGUONG = -0.35;

	/** huong: góc xoay thân mục tiêu tính bằng độ, như yRot của game; dx, dz: từ mục tiêu tới người đánh. */
	static boolean sauLung(float huong, double dx, double dz) {
		double dai = Math.sqrt(dx * dx + dz * dz);
		if (!(dai > 1e-4)) return false;
		double r = Math.toRadians(huong);
		return (-Math.sin(r) * dx + Math.cos(r) * dz) / dai <= NGUONG;
	}

	private static boolean sau(Dung d, LivingEntity nan) {
		return sauLung(nan.yBodyRot, d.nguoi().getX() - nan.getX(), d.nguoi().getZ() - nan.getZ());
	}

	@Override
	public double he(Dung d, LivingEntity nan) {
		return sau(d, nan) ? 1 + d.p().so("he") : 1;
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		if (nan.level() instanceof ServerLevel w && sau(d, nan)) DongCuongMau.hien(w, nan, d.he(), 10, 0.6F, 1.4F);
	}
}
