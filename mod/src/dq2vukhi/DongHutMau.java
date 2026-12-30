package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.Nhip2;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

/** Đánh quái thì hồi máu bằng một phần máu nó mất thật, mỗi giây không quá trần. */
public final class DongHutMau implements Dong {
	private static final int GIAY = 20;

	/** nho: [0] tick mở giây đang tính, [1] máu đã hồi trong giây đó. */
	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		if (GayDon.duoc(d.nguoi(), nan)) hoi(d, that(Nhip2.vuaMat(nan), st));
	}

	/** Nhát kết liễu không đi qua trung: tính theo sát thương gốc, không quá máu tối đa của con quái. */
	@Override
	public void ha(Dung d, LivingEntity nan) {
		if (nan instanceof Enemy) hoi(d, Math.min(GayDon.goc(d.nguoi()), nan.getMaxHealth()));
	}

	/** Máu mất thật của đòn; không đo được (âm) thì lấy số trước giáp. */
	static double that(double mat, double st) {
		return mat >= 0 ? mat : st;
	}

	private static void hoi(Dung d, double st) {
		ServerPlayer p = d.nguoi();
		// đang đầy máu thì không tiêu trần của giây này
		if (p.getHealth() >= p.getMaxHealth()) return;
		double x = luong(d.nho(), Nhip2.tick(), st, d.p().so("phan"), d.p().so("tran"));
		if (x <= 0) return;
		p.heal((float) x);
		DongGaiChong.hien(p, d.he(), 4, 0.25f);
	}

	/** Máu được hồi cho đòn này, đã trừ phần đã hồi trong giây đang tính. */
	static double luong(double[] n, int nay, double st, double phan, double tran) {
		if (!(st > 0) || !Double.isFinite(st)) return 0;
		if (nay - n[0] >= GIAY || nay < n[0]) {
			n[0] = nay;
			n[1] = 0;
		}
		double x = Math.min(st * phan, tran - n[1]);
		if (!(x > 0)) return 0;
		n[1] += x;
		return x;
	}
}
