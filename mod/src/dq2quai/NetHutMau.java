package dq2quai;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Hút máu: đánh trúng người thì hồi "phan" phần sát thương vừa gây. Đỡ được đòn thì nó không hồi gì. */
public final class NetHutMau implements Net {
	@Override
	public void nhip(Con c, int nay) {}

	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		Mob m = c.m;
		if (!m.isAlive()) return;
		float hoi = luongHoi(st, c.p.so("phan"), m.getHealth(), m.getMaxHealth());
		if (hoi <= 0) return;
		m.heal(hoi);
		ServerLevel w = c.w();
		// vệt hạt chạy từ người về quái, để thấy máu đi đâu
		double cao = m.getY() + m.getBbHeight() * 0.6, tu = nan.getY() + nan.getBbHeight() * 0.6;
		for (int i = 1; i <= 8; i++) {
			double t = i / 8.0;
			w.sendParticles(c.he.hat(), nan.getX() + (m.getX() - nan.getX()) * t, tu + (cao - tu) * t, nan.getZ() + (m.getZ() - nan.getZ()) * t, 1, 0.03, 0.03, 0.03, 0);
		}
		w.sendParticles(ParticleTypes.HEART, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 3, 0.3, 0.2, 0.3, 0);
		w.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.WITCH_DRINK, SoundSource.HOSTILE, 0.8f, 1.3f);
	}

	/** Máu được hồi: theo phần sát thương gây ra, không vượt quá chỗ còn thiếu. */
	static float luongHoi(float st, double phan, float mau, float toiDa) {
		if (!(st > 0) || !(phan > 0)) return 0;
		return (float) Math.max(0, Math.min(st * phan, toiDa - mau));
	}
}
