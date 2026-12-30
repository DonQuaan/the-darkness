package dq2quai;

import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Giáp cứng phía trước: đòn từ phía mặt chỉ còn một phần, có tiếng khiên, đốm sáng bắn ra và một dòng nhắc để người đánh biết. Tham số "goc" là cả
 * bề rộng mảng cứng: nửa goc mỗi bên hướng thân. Đốm sáng đánh dấu đúng giữa và hai mép mảng ấy; đánh vòng ra hông, ra lưng thì đủ sát thương.
 */
public final class NetGiapTruoc implements Net {
	/** Giãn cách tiếng khiên, để đánh dồn không thành tiếng ồn. */
	private static final int HOI_KENG = 10;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		// đang tàng hình (tàng hình, chui đất) thì đốm sáng không được chỉ chỗ
		if (NetDonTho.boQua(m) || m.isInvisible()) return;
		double goc = c.p.so("goc");
		for (int i = -1; i <= 1; i++) dom(c, i * goc / 2, 1, 0);
	}

	/** Đốm sáng ở mặt cứng, lệch "do" độ so với hướng thân. */
	private static void dom(Con c, double lech, int so, double toa) {
		Mob m = c.m;
		double r = Math.toRadians(m.yBodyRot + lech), xa = m.getBbWidth() / 2 + 0.3;
		c.w().sendParticles(ParticleTypes.WAX_OFF, m.getX() - Math.sin(r) * xa, m.getY() + m.getBbHeight() * 0.6, m.getZ() + Math.cos(r) * xa, so, toa, toa, toa, 0);
	}

	@Override
	public double chiu(Con c, DamageSource s) {
		Mob m = c.m;
		Vec3 tu = NetDonTho.boQua(m) ? null : noiRa(s);
		if (tu == null || !phiaTruoc(m.yBodyRot, tu.x - m.getX(), tu.z - m.getZ(), c.p.so("goc"))) return 1;
		keng(c, s.getEntity());
		return c.p.so("chiu");
	}

	/** Đòn tới từ đâu: đạn và chiêu thì tính theo người ra tay, còn lại theo chỗ gây đòn. */
	private static @Nullable Vec3 noiRa(DamageSource s) {
		Entity truc = s.getDirectEntity(), ke = s.getEntity();
		return ke != null && (truc == null || truc instanceof Projectile) ? ke.position() : s.getSourcePosition();
	}

	/** Hướng (dx, dz) tính từ con quái có nằm trong mảng rộng goc độ trước mặt nó (thân quay yaw, mỗi bên nửa goc) không. Ngay trên đỉnh đầu thì không tính là trước. */
	static boolean phiaTruoc(float yaw, double dx, double dz, double goc) {
		double d = Math.hypot(dx, dz);
		if (d < 1e-6) return false;
		double r = Math.toRadians(yaw);
		return (Math.cos(r) * dz - Math.sin(r) * dx) / d >= Math.cos(Math.toRadians(goc / 2)) - 1e-9;
	}

	/** Không dùng hạt chí mạng: người đánh sẽ tưởng vừa đánh đau. */
	private static void keng(Con c, @Nullable Entity ke) {
		int nay = Nhip2.tick();
		if (nay - c.nho[0] < HOI_KENG) return;
		c.nho[0] = nay;
		Mob m = c.m;
		c.w().playSound(null, m.getX(), m.getY(), m.getZ(), He.tieng("item.shield.block"), SoundSource.HOSTILE, 0.8f, 1.1f);
		dom(c, 0, 10, 0.3);
		if (ke instanceof ServerPlayer p) Chu.nhanh(p, "Giáp trước đỡ mất phần lớn, vòng ra hông mà đánh.", ChatFormatting.GRAY);
	}
}
