package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Dây Sét: đòn trúng nhảy lần lượt sang tối đa so con đứng gần nhau, mỗi con gốc x he; hai lần nhảy cách nhau nhip tick. */
public final class DongDaySet implements Dong {
	static final int TOI_DA = 8;
	static final double QUET = 16;

	/**
	 * Đường nhảy: từ goc chọn con gần nhất trong tam, rồi từ con ấy chọn tiếp, mỗi con một lần, nhiều nhất so con (không quá TOI_DA).
	 * vt là chỗ đứng các con {x, y, z}; trả chỉ số trong vt theo thứ tự nhảy.
	 */
	static int[] chuoi(double[][] vt, double[] goc, double tam, int so) {
		int[] thu = new int[Math.max(0, Math.min(Math.min(so, TOI_DA), vt.length))];
		boolean[] roi = new boolean[vt.length];
		double[] tu = goc;
		for (int i = 0; i < thu.length; i++) {
			int chon = -1;
			double gan = tam * tam;
			for (int j = 0; j < vt.length; j++) {
				double dx = vt[j][0] - tu[0], dy = vt[j][1] - tu[1], dz = vt[j][2] - tu[2], xa = dx * dx + dy * dy + dz * dz;
				if (!roi[j] && xa <= gan) {
					gan = xa;
					chon = j;
				}
			}
			if (chon < 0) return Arrays.copyOf(thu, i);
			thu[i] = chon;
			roi[chon] = true;
			tu = vt[chon];
		}
		return thu;
	}

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		nhay(d, nan);
	}

	/** Nhát kết liễu không đi qua trung, nên vẫn cho sét nhảy từ con vừa ngã. */
	@Override
	public void ha(Dung d, LivingEntity nan) {
		if (!GayDon.dang()) nhay(d, nan);
	}

	private static void nhay(Dung d, LivingEntity nan) {
		ServerPlayer p = d.nguoi();
		int nay = Nhip2.tick();
		if (nay < d.nho()[0] || !(nan.level() instanceof ServerLevel w)) return;
		double tam = d.p().so("tam");
		int so = d.p().nguyen("so");
		List<LivingEntity> gan = w.getEntitiesOfClass(LivingEntity.class, nan.getBoundingBox().inflate(Math.min(QUET, tam * so)), e -> e != nan && GayDon.duoc(p, e));
		double[][] vt = new double[gan.size()][];
		for (int i = 0; i < vt.length; i++) vt[i] = cho(gan.get(i));
		int[] thu = chuoi(vt, cho(nan), tam, so);
		if (thu.length == 0) return;
		d.nho()[0] = nay + d.p().nguyen("nhip");
		List<LivingEntity> duong = new ArrayList<>(List.of(nan));
		for (int i : thu) duong.add(gan.get(i));
		double dame = GayDon.goc(p) * d.p().so("he");
		He he = d.he();
		Nhip2.lap(2, thu.length, i -> {
			LivingEntity tu = duong.get(i), den = duong.get(i + 1);
			if (!DongDauAn.raDuoc(p) || p.level() != w) return false;
			if (GayDon.don(p, den, dame)) {
				tia(w, he, tu, den);
				DongCuongMau.hien(w, den, he, 6, 0.4F, 1.2F + 0.1F * i);
			}
			return true;
		});
	}

	private static double[] cho(LivingEntity e) {
		return new double[] {e.getX(), e.getY(0.5), e.getZ()};
	}

	/** Vệt hạt nối hai con, để thấy sét đi đâu. */
	private static void tia(ServerLevel w, He he, LivingEntity tu, LivingEntity den) {
		double[] a = cho(tu), b = cho(den);
		for (int k = 1; k < 10; k++) {
			double t = k / 10.0;
			w.sendParticles(he.hat(), a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, 1, 0.05, 0.05, 0.05, 0);
		}
	}
}
