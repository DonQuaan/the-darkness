package dq2quai;

import dq2nen.Chu;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Nết "chỉ yếu khi quay lưng": đánh trước mặt gần như không xước (chiu), đánh sau lưng ăn đậm (lung), ngang hông như thường. Thỉnh thoảng, và sau khi
 * đánh trúng người, nó khựng lại không xoay mình được: đó là lúc vòng ra sau, một mình cũng làm được.
 */
public final class NetYeuLung implements Net {
	/** Số tick khựng không xoay. */
	private static final int KHOANG = 25;
	/** Đang nhắm một người ở gần thì cứ chừng này tick khựng một lần. */
	private static final int CHU = 100;
	/** Đánh trúng người thì được khựng sớm, nhưng không sớm hơn chừng này. */
	private static final int SAU_DANH = 50;
	private static final double GAN = 5;
	/** Cos góc giữa hướng mặt và hướng tới kẻ đánh: trên mức TRUOC là trước mặt, dưới mức SAU là sau lưng. */
	private static final double TRUOC = 0.25, SAU = -0.5;

	// nho[0]: tick khựng gần nhất; nho[1]: tick hết khựng; nho[2]: hướng mặt đã khoá (bit của float); nho[3]: tick báo đòn gần nhất
	@Override
	public void nhip(Con c, int nay) {
		if (nay - c.nho[0] >= CHU && !NetSoSang.boQua(c.m) && !NetDayLui.dangBan(c.m) && c.m.getTarget() instanceof ServerPlayer p && c.m.distanceToSqr(p) <= GAN * GAN) khungLai(c, nay);
	}

	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		int nay = Nhip2.tick();
		if (nay - c.nho[0] >= SAU_DANH && !NetSoSang.boQua(c.m)) khungLai(c, nay);
	}

	@Override
	public double chiu(Con c, DamageSource s) {
		Entity ke = s.getEntity();
		Vec3 tu = ke != null ? ke.position() : s.getSourcePosition();
		if (tu == null) return 1;
		float mat = c.nho[1] > Nhip2.tick() ? Float.intBitsToFloat(c.nho[2]) : c.m.yBodyRot;
		double he = heSoHuong(cosHuong(mat, tu.x - c.m.getX(), tu.z - c.m.getZ()), c.p.so("chiu"), c.p.so("lung"));
		if (he != 1) bao(c, ke, he < 1);
		return he;
	}

	private static void khungLai(Con c, int nay) {
		Mob m = c.m;
		float mat = m.yBodyRot;
		c.nho[0] = nay;
		c.nho[1] = nay + KHOANG;
		c.nho[2] = Float.floatToIntBits(mat);
		NetSoSang.khung(m, KHOANG);
		c.w().sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 6, 0.35, 0.1, 0.35, 0);
		c.w().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 0.8f, 1.2f);
		ServerPlayer p = NetSoSang.nguoiGan(c, GAN * 2);
		if (p != null) Chu.nhanh(p, "Nó đang khựng, vòng ra sau lưng!", ChatFormatting.YELLOW);
		// AI vẫn muốn quay mặt theo người: đặt lại hướng cuối mỗi tick trong lúc khựng
		Nhip2.lap(1, KHOANG, i -> {
			if (!m.isAlive() || m.isRemoved()) return false;
			m.setYRot(mat);
			m.setYBodyRot(mat);
			m.setYHeadRot(mat);
			return true;
		});
	}

	/** Cho người chơi thấy và nghe đòn vừa rồi trúng giáp hay trúng lưng; đánh liên tục thì không báo dồn. */
	private static void bao(Con c, Entity ke, boolean truoc) {
		int nay = Nhip2.tick();
		if (nay - c.nho[3] < 10) return;
		c.nho[3] = nay;
		Mob m = c.m;
		if (truoc) {
			c.w().sendParticles(ParticleTypes.SMOKE, m.getX(), m.getY(0.7), m.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
			c.w().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.HOSTILE, 0.8f, 1f);
			if (ke instanceof ServerPlayer p) Chu.nhanh(p, "Trước mặt nó cứng lắm, đánh vào lưng.", ChatFormatting.GRAY);
		} else {
			c.w().sendParticles(ParticleTypes.ENCHANTED_HIT, m.getX(), m.getY(0.7), m.getZ(), 14, 0.3, 0.3, 0.3, 0.3);
			c.w().playSound(null, m.getX(), m.getY(), m.getZ(), c.he.tieng(), SoundSource.HOSTILE, 0.7f, 1.5f);
		}
	}

	/**
	 * Cos góc giữa hướng mặt (yaw của game: 0 nhìn +z, 90 nhìn -x) và hướng từ con quái tới điểm lệch (dx, dz). 1 là thẳng trước mặt, -1 là thẳng
	 * sau lưng; đứng trùng chỗ thì 0.
	 */
	static double cosHuong(float yaw, double dx, double dz) {
		double dai = Math.sqrt(dx * dx + dz * dz);
		if (dai < 1e-4) return 0;
		double goc = Math.toRadians(yaw);
		return (-Math.sin(goc) * dx + Math.cos(goc) * dz) / dai;
	}

	static double heSoHuong(double cos, double chiu, double lung) {
		return cos > TRUOC ? chiu : cos < SAU ? lung : 1;
	}
}
