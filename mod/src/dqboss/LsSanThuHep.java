package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Sân thu hẹp: mỗi giai đoạn vòng an toàn nhỏ lại, vành đỏ khép dần vào. Đứng ngoài vành thì cứ một giây mất một máu, nên đội
 * phải dồn lại gần boss hơn. Không dựng tường: lúc nào cũng quay vào hay bỏ đi được.
 */
final class LsSanThuHep implements LuatSan {
	static final int KHEP = 100, NHIP_DAU = 20, NHIP_VE = 10, CUNG = 9;
	static final double NHO_NHAT = 7;
	private static final int DO = 0xFF3B30;
	/** Không quá chừng này người được vẽ cung vành quanh mình mỗi lượt. */
	private static final int NGUOI_VE = 6;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Cua(t, p.so("con"));
	}

	/** Bán kính an toàn ở giai đoạn gd: cứ qua một giai đoạn nhân thêm con, không dưới 7, không quá sân. */
	static double anToan(double san, double con, int gd) {
		return Math.min(san, Math.max(NHO_NHAT, san * Math.pow(con, Math.max(0, gd - 1))));
	}

	/** Vành đang khép từ tu về den, sau tick tick. */
	static double khep(double tu, double den, int tick) {
		return tick >= KHEP ? den : tu + (den - tu) * Math.max(0, tick) / KHEP;
	}

	/** Cách tâm xa thì có mất máu không. Vành chưa thu (bằng cả sân) thì không ai bị gì. */
	static boolean ngoai(double xa, double r, double san) {
		return r < san - 0.01 && xa > r;
	}

	/** Góc của n điểm trên một cung quanh góc giua, hai điểm cạnh nhau cách nhau cach khối đo trên vòng bán kính r. */
	static double[] cung(double r, double giua, int n, double cach) {
		double[] ra = new double[n];
		for (int i = 0; i < n; i++) ra[i] = giua + (i - (n - 1) / 2.0) * cach / Math.max(1, r);
		return ra;
	}

	/** Máu mất mỗi giây khi đứng ngoài vành: đúng một máu (trước phù phép và thuốc đỡ) dù hệ số sát thương he của trận là bao nhiêu; hệ số 0 thì thôi. */
	static double mauMat(double he) {
		return he > 0 ? 1 : 0;
	}

	private static final class Cua implements Dang {
		private final Tran t;
		private final double con;
		private final Set<UUID> daNhac = new HashSet<>();
		private double tu, den;
		private int dem, tick, gd;
		/** Vành vừa bắt đầu khép mà chưa báo (luật dựng giữa trận: đổi luật sân, boss được nạp lại). */
		private boolean chuaBao;

		Cua(Tran t, double con) {
			this.t = t;
			this.con = con;
			gd = t.gd;
			tu = t.banKinh(); // dựng giữa trận thì vành cũng khép từ ngoài vào, người ở xa kịp thấy
			den = anToan(tu, con, gd);
			chuaBao = den < tu;
		}

		@Override
		public void sangGd(int g) {
			if (g <= gd) return;
			tu = khep(tu, den, tick);
			gd = g;
			den = anToan(t.banKinh(), con, gd);
			tick = 0;
			if (den < tu) bao();
		}

		private void bao() {
			chuaBao = false;
			Ve.am(t.w, t.nha, SoundEvents.BELL_BLOCK, 3, 0.6);
			Ve.am(t.w, t.nha, SoundEvents.WARDEN_HEARTBEAT, 3, 0.8);
			for (ServerPlayer p : t.gan) Chu.nhanh(p, "Vành đỏ đang khép, lùi vào trong", ChatFormatting.RED);
		}

		@Override
		public void nhip(int tuoi) {
			dem++;
			tick++;
			if (chuaBao) bao();
			int san = t.banKinh();
			double r = khep(tu, den, tick);
			if (r >= san - 0.01) return;
			if (dem % NHIP_VE == 0) ve(r, san);
			if (dem % NHIP_DAU == 0) tru(r, san);
		}

		private void tru(double r, int san) {
			if (t.boss == null) return;
			double st = mauMat(t.heSt * CauHinh.heSoSatThuong * CauHinh.cua(t.loai).satThuong());
			if (st == 0) return;
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p) || !ngoai(Math.hypot(p.getX() - t.nha.x, p.getZ() - t.nha.z), r, san)) continue;
				// mất máu do đứng ngoài vành thì không đẩy người đi: giữ nguyên đà đang có
				Vec3 da = p.getDeltaMovement();
				boolean dongBo = p.syncVelocity;
				t.danhNen(p, st); // máu của sân, không phải đòn boss: không phá chuỗi đỡ khiên, không lời boss
				p.setDeltaMovement(da);
				p.syncVelocity = dongBo;
				Ve.hat(t.w, Ve.bui(DO, 1.4), p.position().add(0, 1, 0), 14, 0.5, 0.7, 0.5, 0);
				if (daNhac.add(p.getUUID())) Chu.nhanh(p, "Ngoài vành đỏ thì mất máu, quay vào trong", ChatFormatting.RED);
			}
		}

		/** Cả vòng vẽ thưa để thấy hình, riêng đoạn gần mỗi người vẽ dày để biết mép ở đâu. */
		private void ve(double r, int san) {
			if (dem % (NHIP_VE * 2) == 0) for (int i = 0; i < 32; i++) diem(r, Math.PI * 2 * i / 32, t.nha.y, 3);
			for (int i = 0; i < Math.min(NGUOI_VE, t.gan.size()); i++) {
				ServerPlayer p = t.gan.get(i);
				double dx = p.getX() - t.nha.x, dz = p.getZ() - t.nha.z, xa = Math.hypot(dx, dz);
				if (xa < r - 10) continue;
				for (double g : cung(r, Math.atan2(dz, dx), CUNG, 1.2)) diem(r, g, p.getY(), 2);
				if (ngoai(xa, r, san)) Ve.hat(t.w, Ve.bui(DO, 1.1), p.position().add(0, 0.3, 0), 6, 0.6, 0.2, 0.6, 0);
			}
		}

		private void diem(double r, double g, double cao, int n) {
			double x = t.nha.x + Math.cos(g) * r, z = t.nha.z + Math.sin(g) * r;
			Ve.hat(t.w, Ve.bui(DO, 1.6), new Vec3(x, Ve.san(t.w, x, cao, z) + 0.5, z), n, 0.15, 0.4, 0.15, 0);
		}
	}
}
