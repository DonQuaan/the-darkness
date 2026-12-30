package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import dqchung.Guc;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Mỗi nhát thêm một tầng gai lên kẻ đang bị đánh; gai rút máu mỗi giây theo số tầng, hết hạn khi ngừng đánh. Mỗi người chỉ giữ một kẻ mang gai:
 * đổi mục tiêu thì chồng lại từ đầu. Kèm vài hàm dùng chung cho các dòng có đòn đến sau.
 */
public final class DongGaiChong implements Dong {
	/** Gai rút máu mỗi từng này tick. */
	private static final int NHIP = 20;

	/** nho: [0] id kẻ mang gai, [1] số tầng, [2] tick của nhát cuối, [3] số lượt, để vòng rút cũ tự thôi. */
	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = d.nguoi();
		if (!GayDon.duoc(p, nan)) return;
		int lau = d.p().nguyen("lau");
		double[] n = d.nho();
		boolean vongMoi = ghi(n, nan.getId(), Nhip2.tick(), lau, d.p().nguyen("chong"));
		hien(nan, d.he(), 2 + (int) n[1], 0);
		if (!vongMoi) return;
		double luot = n[3], goc = GayDon.goc(p), he = d.p().so("he");
		He hinh = d.he();
		Nhip2.lap(NHIP, Integer.MAX_VALUE, i -> {
			if (n[3] != luot) return false;
			if (Nhip2.tick() - n[2] > lau || !(p.level().getEntity((int) n[0]) instanceof LivingEntity e) || !conDanh(p, e)) {
				n[1] = 0;
				return false;
			}
			danhPhu(p, e, rut(goc, he, (int) n[1]));
			hien(e, hinh, 3 + (int) n[1], 0.35f);
			return true;
		});
	}

	/**
	 * Ghi một nhát vào sổ gai; true khi phải mở vòng rút mới. Trong cùng một tick chỉ tính một nhát, nên quét ngang không cướp gai của kẻ bị đánh
	 * chính.
	 */
	static boolean ghi(double[] n, int id, int nay, int lau, int toiDa) {
		if (n[1] > 0 && n[2] == nay) return false;
		boolean conGai = n[1] > 0 && n[0] == id && nay - n[2] <= lau;
		n[2] = nay;
		if (conGai) {
			n[1] = Math.min(n[1] + 1, toiDa);
			return false;
		}
		n[0] = id;
		n[1] = 1;
		n[3]++;
		return true;
	}

	/** Máu gai rút trong một giây. */
	static double rut(double goc, double he, int tang) {
		return goc * he * tang;
	}

	/** Lúc đòn đến sau nổ, người còn đứng được và mục tiêu còn đánh được. */
	static boolean conDanh(ServerPlayer p, LivingEntity e) {
		return p.isAlive() && !p.isRemoved() && !Guc.dangGuc(p) && !e.isRemoved() && GayDon.duoc(p, e);
	}

	/** Đòn phụ: trả lại quãng bất tử đang có trước đó, để nhát đánh tay kế tiếp không bị đòn phụ nuốt mất. */
	static boolean danhPhu(ServerPlayer p, LivingEntity e, double dame) {
		int cu = e.damageCooldownTime;
		boolean an = GayDon.don(p, e, dame);
		e.damageCooldownTime = cu;
		return an;
	}

	/** Hạt của hệ quanh thân; am lớn hơn 0 thì kèm tiếng của hệ. */
	static void hien(LivingEntity e, He he, int so, float am) {
		ServerLevel w = (ServerLevel) e.level();
		double y = e.getY() + e.getBbHeight() * 0.6;
		w.sendParticles(he.hat(), e.getX(), y, e.getZ(), so, e.getBbWidth() * 0.4, e.getBbHeight() * 0.25, e.getBbWidth() * 0.4, 0.02);
		if (am > 0) w.playSound(null, e.getX(), y, e.getZ(), he.tieng(), SoundSource.PLAYERS, am, 1.2f);
	}
}
