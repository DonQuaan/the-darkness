package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.Nhip2;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Kẻ còn ít máu chịu đòn nặng hơn. Đánh nó xuống dưới ngưỡng thì có hạt bùng trên đầu để người cầm biết lúc dồn đòn. */
public final class DongKetLieu implements Dong {
	/** Hai lần báo cách nhau ít nhất từng này tick. */
	private static final int CACH_BAO = 10;

	@Override
	public double he(Dung d, LivingEntity nan) {
		return sapGuc(nan.getHealth(), nan.getMaxHealth(), d.p().so("nguong")) ? 1 + d.p().so("he") : 1;
	}

	/** nho: [0] tick của lần báo gần nhất cộng 1. */
	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		double[] n = d.nho();
		int nay = Nhip2.tick() + 1;
		if (!sapGuc(nan.getHealth(), nan.getMaxHealth(), d.p().so("nguong")) || !GayDon.duoc(d.nguoi(), nan)) return;
		if (n[0] > 0 && nay - n[0] < CACH_BAO) return;
		n[0] = nay;
		ServerLevel w = (ServerLevel) nan.level();
		double y = nan.getY() + nan.getBbHeight() + 0.4;
		w.sendParticles(d.he().hat(), nan.getX(), y, nan.getZ(), 14, 0.15, 0.1, 0.15, 0.03);
		w.playSound(null, nan.getX(), y, nan.getZ(), d.he().tieng(), SoundSource.PLAYERS, 0.5f, 1.6f);
	}

	/** Máu còn lại không quá phần nguong của máu tối đa. */
	static boolean sapGuc(double mau, double toiDa, double nguong) {
		return toiDa > 0 && mau > 0 && mau <= toiDa * nguong;
	}
}
