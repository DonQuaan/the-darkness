package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Rình sau lưng: bị nhìn thì đứng im, người quay lưng thì lẻn tới rồi lấy đà vồ rất đau. Nghe tiếng thì quay lại ngay:
 * đối mặt trước khi nó vồ là nó hụt và khựng lâu.
 */
public final class NetRinhSau implements Net {
	/** Lấy đà trước khi vồ. */
	static final int KHUNG = 14;
	static final int HOI_VO = 60;
	/** Vồ hụt thì khựng chừng này tick. */
	static final int HUT = 30;
	/** Trong chừng này khối thì bắt đầu lấy đà; lùi quá TOI là thoát. */
	static final double VOI = 3;
	static final double TOI = 3.5;
	/** Việc của một lượt rình. */
	static final int THOI = 0, DUNG = 1, LEN = 2, VO = 3;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		// đang lơ lửng vì nhảy hay rơi thì để yên: khựng lúc này sẽ cắt ngang cú nhảy của nết khác (thân bay thì xét như thường)
		if (nay < c.nho[1] || !NetNhayCao.ranh(c) || NetDayLui.dangBan(m) || !(m.onGround() || m.isInWater() || m.isNoGravity())) return;
		ServerPlayer p = NetNhayCao.muc(c, c.p.so("tam"));
		if (p == null) return;
		double kc = m.distanceTo(p);
		ServerLevel w = c.w();
		int viec = viec(sauLung(p.getYRot(), m.getX() - p.getX(), m.getZ() - p.getZ()), kc, SoQuai.dangKhoa(m));
		if (viec == DUNG) {
			m.getNavigation().stop();
			m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
			NetDayLui.cham(m, 12, NetDayLui.CAP_RINH); // đứng yên mà vẫn rảnh tay: nết khác ra chiêu được
			NetDayLui.ghim(m, DqQuai2.CHU_KY, () -> !NetDayLui.dangBan(m)); // tới lượt xét sau, hoặc tới khi nết khác ra chiêu
			NetNhayCao.hat(w, ParticleTypes.SMOKE, m.getEyePosition(), 6, 0.2, 0.01);
		}
		if (viec == LEN) m.getNavigation().moveTo(p, 1.25);
		if (viec != VO || nay < c.nho[0]) return;
		c.nho[0] = nay + HOI_VO;
		c.nho[1] = nay + KHUNG;
		NetNhayCao.khung(m, KHUNG);
		NetDayLui.ghim(m, KHUNG);
		NetNhayCao.am(w, m.position(), SoundEvents.PHANTOM_AMBIENT, 1.5f, 0.6f);
		Chu.nhanh(p, "Có tiếng thở ngay sau lưng, quay lại!", ChatFormatting.RED);
		Nhip2.lap(3, 4, i -> {
			if (!m.isAlive() || m.isRemoved()) return false;
			NetNhayCao.hat(w, ParticleTypes.CRIT, m.getEyePosition().add(0, 0.4, 0), 6, 0.2, 0.05);
			return true;
		});
		Nhip2.sau(KHUNG, () -> vo(c, p));
	}

	private void vo(Con c, ServerPlayer p) {
		Mob m = c.m;
		if (!Bat.co("nd.quai") || !NetNhayCao.ranh(c) || p.level() != m.level() || !NetNhayCao.duocDanh(p)) return;
		ServerLevel w = c.w();
		if (!sauLung(p.getYRot(), m.getX() - p.getX(), m.getZ() - p.getZ())) {
			c.nho[1] = Nhip2.tick() + HUT;
			NetNhayCao.khung(m, HUT);
			NetDayLui.ghim(m, HUT);
			NetNhayCao.am(w, m.position(), SoundEvents.ITEM_BREAK.value(), 0.8f, 1.6f);
			NetNhayCao.hat(w, ParticleTypes.POOF, m.position().add(0, 0.8, 0), 12, 0.3, 0.02);
			return;
		}
		if (m.distanceTo(p) > TOI || !m.hasLineOfSight(p)) return;
		Vec3 o = p.position().add(0, 1, 0);
		NetNhayCao.am(w, o, SoundEvents.PHANTOM_BITE, 1.5f, 0.8f);
		NetNhayCao.hat(w, ParticleTypes.DAMAGE_INDICATOR, o, 10, 0.3, 0.1);
		DqQuai2.gay(m, p, dauSauLung(NetNhayCao.satThuong(c), c.p.so("gay")));
	}

	// ---------- Phép tính ----------
	/**
	 * Bị nhìn mà còn xa thì đứng rình (áp mặt rồi thì nó đánh trả như thường), sau lưng mà còn xa thì lẻn tới, sau lưng đủ gần thì vồ. Đang bị khoá
	 * thì bỏ hai việc tự lái, chỉ còn đòn vồ tại chỗ.
	 */
	static int viec(boolean sauLung, double kc, boolean khoa) {
		if (!sauLung) return !khoa && kc > TOI ? DUNG : THOI;
		if (kc <= VOI) return VO;
		return khoa ? THOI : LEN;
	}

	/** Điểm lệch (dx, dz) so với người có nằm sau lưng người quay theo yaw không: lệch hướng nhìn quá 100 độ. */
	static boolean sauLung(float yaw, double dx, double dz) {
		double dai = Math.hypot(dx, dz), g = Math.toRadians(yaw);
		return dai > 1.0e-6 && (-Math.sin(g) * dx + Math.cos(g) * dz) / dai < Math.cos(Math.toRadians(100));
	}

	/** Đòn vồ sau lưng: đòn thường cộng thêm phần gay. */
	static double dauSauLung(double st, double gay) {
		return st * (1 + Math.max(0, gay));
	}
}
