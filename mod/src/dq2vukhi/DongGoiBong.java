package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Chuột phải gọi một cái bóng đứng sau lưng. Trong lúc bóng còn, mỗi nhát của người cầm được bóng đánh theo một đòn nhỏ hơn. */
public final class DongGoiBong implements Dong {
	/** Bóng đánh chậm hơn người từng này tick, và hai đòn của bóng cách nhau ít nhất từng này. */
	private static final int TRE = 4, CACH = 10;
	/** Vẽ lại hình bóng mỗi từng này tick. */
	private static final int VE = 5;

	/** nho: [0] lượt gọi, [1] tick bóng tan, [2] tick sớm nhất bóng được đánh tiếp. */
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		int nay = Nhip2.tick(), lau = d.p().nguyen("lau");
		double[] n = d.nho();
		double luot = ++n[0];
		n[1] = nay + lau;
		n[2] = nay;
		He he = d.he();
		DongGaiChong.hien(p, he, 20, 0.8f);
		Chu.nhanh(p, "Gọi Bóng: bóng đánh cùng bạn trong " + ChayDong.giay(lau) + " giây", ChatFormatting.GOLD);
		int lan = lau / VE;
		Nhip2.lap(VE, lan, i -> {
			if (n[0] != luot) return false;
			// chết hay thoát là mất bóng, hồi sinh rồi phải gọi lại
			if (p.isRemoved() || !p.isAlive()) {
				n[1] = 0;
				return false;
			}
			veBong(p, he);
			// bóng đứng sau lưng nên người cầm không thấy lúc nó tan
			if (i == lan - 1) Chu.nhanh(p, "Gọi Bóng: bóng đã tan", ChatFormatting.GRAY);
			return true;
		});
		return true;
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = d.nguoi();
		double[] n = d.nho();
		if (!GayDon.duoc(p, nan) || !toiNhip(n, Nhip2.tick())) return;
		double dame = GayDon.goc(p) * d.p().so("he"), luot = n[0];
		He he = d.he();
		Nhip2.sau(TRE, () -> {
			if (n[0] != luot || n[1] == 0 || !DongGaiChong.conDanh(p, nan)) return;
			DongGaiChong.hien(nan, he, 10, 0.5f);
			((ServerLevel) nan.level()).sendParticles(ParticleTypes.SWEEP_ATTACK, nan.getX(), nan.getY() + nan.getBbHeight() * 0.5, nan.getZ(), 1, 0, 0, 0, 0);
			DongGaiChong.danhPhu(p, nan, dame);
		});
	}

	/** Bóng còn và đã đủ nhịp thì nhận đòn này và hẹn nhịp sau. */
	static boolean toiNhip(double[] n, int nay) {
		if (nay >= n[1] || nay < n[2]) return false;
		n[2] = nay + CACH;
		return true;
	}

	/** Chỗ bóng đứng {x, z}: lùi 0,8 khối sau lưng và lệch phải 0,8 khối theo hướng nhìn yaw (độ). */
	static double[] choBong(double x, double z, float yaw) {
		double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
		return new double[] {x + 0.8 * sin - 0.8 * cos, z - 0.8 * cos - 0.8 * sin};
	}

	private static void veBong(ServerPlayer p, He he) {
		double[] c = choBong(p.getX(), p.getZ(), p.getYRot());
		ServerLevel w = p.level();
		w.sendParticles(ParticleTypes.SMOKE, c[0], p.getY() + 0.5, c[1], 6, 0.12, 0.3, 0.12, 0);
		w.sendParticles(ParticleTypes.SMOKE, c[0], p.getY() + 1.2, c[1], 6, 0.2, 0.2, 0.2, 0);
		w.sendParticles(he.hat(), c[0], p.getY() + 1.75, c[1], 2, 0.08, 0.08, 0.08, 0);
	}
}
