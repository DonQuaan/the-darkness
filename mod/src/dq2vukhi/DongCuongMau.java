package dq2vukhi;

import dq2nen.He;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Cuồng Máu: đòn mạnh thêm theo phần máu người cầm đã mất; tham số he là phần cộng khi gần cạn máu. */
public final class DongCuongMau implements Dong {
	/** Mất từ nửa máu trở lên thì nhát đánh bốc hạt và kêu, để người chơi biết đang được cộng rõ. */
	static final double BAO = 0.5;

	/** Phần máu đã mất trong [0; 1]; số lạ thì coi như còn đầy. */
	static double thieu(double mau, double toiDa) {
		if (!(toiDa > 0) || !(mau >= 0)) return 0;
		return Math.max(0, Math.min(1, 1 - mau / toiDa));
	}

	static double heSo(double mau, double toiDa, double he) {
		return 1 + he * thieu(mau, toiDa);
	}

	@Override
	public double he(Dung d, LivingEntity nan) {
		return heSo(d.nguoi().getHealth(), d.nguoi().getMaxHealth(), d.p().so("he"));
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		double t = thieu(d.nguoi().getHealth(), d.nguoi().getMaxHealth());
		if (t >= BAO && nan.level() instanceof ServerLevel w) hien(w, nan, d.he(), (int) Math.round(12 * t), 0.5F, 0.7F);
	}

	/** Hạt và tiếng của hệ tại một con; các dòng cùng gói dùng chung. */
	static void hien(ServerLevel w, LivingEntity e, He he, int so, float am, float cao) {
		w.sendParticles(he.hat(), e.getX(), e.getY(0.6), e.getZ(), so, 0.3, 0.4, 0.3, 0.02);
		w.playSound(null, e.getX(), e.getY(), e.getZ(), he.tieng(), SoundSource.PLAYERS, am, cao);
	}
}
