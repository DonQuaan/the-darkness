package dq2quai;

import dq2nen.Bat;
import dq2nen.Nhip2;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * Nết "tàng hình ngắn": khựng một nhịp có tiếng báo, rồi mờ đi trong lau tick; cứ nhip tick một lần. Đánh trúng nó (kể cả lúc đang khựng) thì nó
 * hiện hình, nó đánh trúng người cũng hiện. Người chơi phải canh tiếng và vệt khói mà đánh trước, hoặc quét đòn vào chỗ có vệt.
 */
public final class NetTangHinh implements Net {
	/** Số tick khựng trước khi mờ đi. */
	static final int BAO = 12;
	/** Sau mỗi lần mờ, con quái ở dạng nhìn thấy ít nhất chừng này tick. */
	static final int HIEN_TOI_THIEU = 40;
	private static final double NGUOI = 16;

	// nho[0]: tick được mờ lần sau; nho[1]: tick hết mờ (0 là đang hiện); nho[2]: 1 khi đang khựng báo trước
	@Override
	public void nhip(Con c, int nay) {
		if (c.nho[1] != 0) {
			if (nay >= c.nho[1]) c.nho[1] = 0;
			else c.w().sendParticles(ParticleTypes.SMOKE, c.m.getX(), c.m.getY() + 0.15, c.m.getZ(), 3, 0.2, 0.05, 0.2, 0);
			return;
		}
		if (NetSoSang.boQua(c.m) || NetDayLui.dangBan(c.m)) return;
		if (c.nho[0] == 0) {
			c.nho[0] = nay + HIEN_TOI_THIEU;
			return;
		}
		if (nay < c.nho[0] || NetSoSang.nguoiGan(c, NGUOI) == null) return;
		c.nho[0] = lanSau(nay, c.p.nguyen("nhip"), c.p.nguyen("lau"));
		c.nho[2] = 1;
		NetSoSang.khung(c.m, BAO);
		c.w().sendParticles(ParticleTypes.WITCH, c.m.getX(), c.m.getY(0.6), c.m.getZ(), 20, 0.35, 0.5, 0.35, 0);
		c.w().playSound(null, c.m.getX(), c.m.getY(), c.m.getZ(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, 1f, 1.4f);
		Nhip2.sau(BAO, () -> an(c));
	}

	@Override
	public double chiu(Con c, DamageSource s) {
		c.nho[2] = 0;
		// đang ở giữa đường tính sát thương: đợi một tick rồi mới gỡ hiệu ứng
		if (c.nho[1] != 0) Nhip2.sau(1, () -> hien(c));
		return 1;
	}

	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		hien(c);
	}

	private static void an(Con c) {
		if (c.nho[2] != 1 || !c.m.isAlive() || c.m.isRemoved() || !Bat.co("nd.quai") || NetSoSang.boQua(c.m) || DqQuai2.dangOm(c.m)) return;
		c.nho[2] = 0;
		int lau = c.p.nguyen("lau");
		if (!c.m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, lau, 0, false, false))) return;
		c.nho[1] = Nhip2.tick() + lau;
		c.w().sendParticles(ParticleTypes.POOF, c.m.getX(), c.m.getY(0.5), c.m.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
		c.w().playSound(null, c.m.getX(), c.m.getY(), c.m.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1f, 1.2f);
	}

	private static void hien(Con c) {
		if (c.nho[1] == 0) return;
		c.nho[1] = 0;
		if (!c.m.isAlive() || c.m.isRemoved()) return;
		c.m.removeEffect(MobEffects.INVISIBILITY);
		c.w().sendParticles(c.he.hat(), c.m.getX(), c.m.getY(0.6), c.m.getZ(), 14, 0.3, 0.4, 0.3, 0.02);
		c.w().playSound(null, c.m.getX(), c.m.getY(), c.m.getZ(), c.he.tieng(), SoundSource.HOSTILE, 0.8f, 1.3f);
	}

	/** Tick được mờ lần kế: đúng chu kỳ nhip, nhưng luôn chừa đủ khoảng nhìn thấy sau khi hết mờ. */
	static int lanSau(int nay, int nhip, int lau) {
		return nay + Math.max(nhip, BAO + lau + HIEN_TOI_THIEU);
	}
}
