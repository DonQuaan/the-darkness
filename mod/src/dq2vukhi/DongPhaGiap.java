package dq2vukhi;

import dq2nen.He;
import dq2nen.Nhip2;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Mạnh hơn với kẻ nhiều giáp: cộng dần theo điểm giáp, tới GIAP_DAY thì đủ "he". nho: [0] tick báo gần nhất. */
public final class DongPhaGiap implements Dong {
	static final double GIAP_DAY = 20;

	@Override
	public double he(Dung d, LivingEntity nan) {
		return heSo(nan.getArmorValue(), d.p().so("he"));
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		// chỉ kẻ có giáp mới toé hạt, để người chơi biết nên dùng món này vào con nào
		if (nan.getArmorValue() <= 0 || !DongNoLan.nhip(d.nho(), 0, Nhip2.tick(), 10)) return;
		ServerLevel w = d.nguoi().level();
		He he = d.he();
		w.sendParticles(he.hat(), nan.getX(), nan.getY(0.6), nan.getZ(), 8, 0.25, 0.3, 0.25, 0.08);
		w.playSound(null, nan.getX(), nan.getY(), nan.getZ(), he.tieng(), SoundSource.PLAYERS, 0.5f, 0.6f);
	}

	/** 1 khi không giáp, 1 + them khi giáp từ GIAP_DAY trở lên. */
	static double heSo(double giap, double them) {
		return 1 + them * Math.max(0, Math.min(GIAP_DAY, giap)) / GIAP_DAY;
	}
}
