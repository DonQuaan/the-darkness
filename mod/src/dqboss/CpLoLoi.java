package dqboss;

import dq2nen.Chu;
import dq2nen.Khoi2;
import dq2nen.loi.ThamSo;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lộ Lõi: lõi sau lưng boss mở ra một lúc, người đứng sau lưng đánh đủ thì nó gục. Lúc lõi mở boss xoay thân rất chậm nên một mình cũng vòng kịp. */
final class CpLoLoi implements CachPha {
	static final int CHU_KY = 600;
	/** Độ boss được xoay mỗi tick khi lõi đang mở. */
	static final float XOAY = 3;
	private static final double CO = 0.7;
	private static final int SANG = 0xFFE082;

	/** Những trận đang mở lõi: giữ lại hướng thân trước mỗi tick, vì đi lại và chiêu của boss quay nó ngoắt về phía người. */
	private static final Set<Loi> MO = new HashSet<>();
	private static boolean daNghe;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Loi(t, p.nguyen("mo"), p.so("st"), p.nguyen("choang"));
	}

	/** Hướng kế tiếp (độ) khi đang ở cu, muốn tới muon, mỗi lần nhiều nhất toiDa. */
	static float xoay(float cu, float muon, float toiDa) {
		return Mth.wrapDegrees(cu + Math.clamp(Mth.wrapDegrees(muon - cu), -toiDa, toiDa));
	}

	/** (dx, dz) là từ boss tới người; yaw là hướng thân (độ, 0 là nhìn về +z). */
	static boolean sauLung(double dx, double dz, float yaw) {
		double g = Math.toRadians(yaw);
		return dx * -Math.sin(g) + dz * Math.cos(g) < 0;
	}

	/** Chỗ cái lõi so với chân boss: áp ngoài lưng, ngang nửa thân trên. */
	static Vec3 lung(float yaw, double rong, double cao) {
		double g = Math.toRadians(yaw), xa = rong * 0.5 + 0.25;
		return new Vec3(Math.sin(g) * xa, cao * 0.55, -Math.cos(g) * xa);
	}

	/** Trận này đang mở lõi. */
	static boolean dangMo(Tran t) {
		for (Loi x : MO) if (x.t == t) return true;
		return false;
	}

	private static void nghe() {
		if (daNghe) return;
		daNghe = true;
		ServerTickEvents.START_SERVER_TICK.register(s -> {
			if (MO.isEmpty()) return;
			for (Loi x : List.copyOf(MO)) {
				try {
					x.giuThan();
				} catch (RuntimeException e) {
					Khoi2.LOG.error("[2.0] lo loi: khong giu duoc huong than boss", e);
					MO.remove(x);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> MO.clear());
	}

	private static final class Loi implements Dang {
		private final Tran t;
		private final int lau;
		private final double st;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(CHU_KY);
		private final Set<UUID> daNhac = new HashSet<>();
		private final Set<UUID> daNhacSau = new HashSet<>();
		private @Nullable Entity hinh;
		private boolean mo;
		private boolean choPha;
		private float huong;
		private double tong;
		private int nay;
		private int lucMo;

		Loi(Tran t, int lau, double st, int choang) {
			this.t = t;
			this.lau = lau;
			this.st = st;
			this.choang = choang;
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || !t.boss.isAlive() || t.gan.isEmpty()) return;
			nay++;
			if (choPha) {
				phaThu();
				return;
			}
			if (!mo) {
				// boss đang lắng nghe (Im Lặng) thì cả đội đang được bảo ngừng tay, chưa mở lõi
				if (sp.duoc(nay, t.mienChoang) && t.batTu == 0 && !t.dangChoang() && !t.dangAn() && !t.khongChem) mo();
				return;
			}
			if (nay - lucMo >= lau) {
				khep();
				sp.hoan(lucMo, CHU_KY);
				for (ServerPlayer p : t.gan) Chu.nhanh(p, "Lõi sau lưng khép lại rồi.", ChatFormatting.GRAY);
				return;
			}
			if (!t.dangChoang() && t.muc != null) huong = xoay(huong, Ve.yaw(t.muc.position().subtract(t.boss.position())), XOAY);
			giuThan();
			CpCanDu.nhac(t, daNhac, p -> "Lõi sau lưng nó mở! Vòng ra sau mà đánh.");
			ve();
		}

		private void mo() {
			nghe();
			mo = true;
			lucMo = nay;
			tong = 0;
			daNhacSau.clear();
			huong = t.boss.yBodyRot;
			MO.add(this);
			Ve.am(t.w, t.boss.position(), SoundEvents.BEACON_POWER_SELECT, 2, 0.7);
		}

		private void giuThan() {
			if (!mo || t.xong || t.boss == null || !t.boss.isAlive()) return;
			t.boss.setYRot(huong);
			t.boss.setYBodyRot(huong);
			t.boss.setYHeadRot(huong);
			t.boss.getNavigation().stop();
			double g = Math.toRadians(huong);
			t.boss.getLookControl().setLookAt(t.boss.getX() - Math.sin(g) * 8, t.boss.getEyeY(), t.boss.getZ() + Math.cos(g) * 8);
		}

		private void ve() {
			Vec3 c = t.boss.position().add(lung(huong, t.boss.getBbWidth(), t.boss.getBbHeight()));
			Vec3 day = c.add(0, -CO / 2, 0);
			if (hinh == null || nay % 20 == 0 && !VatCham.con(t, hinh)) hinh = t.vatBao(Ve.khoi(t.w, "shroomlight", day, CO), 400);
			else hinh.setPos(day.x, day.y, day.z);
			if (nay % 3 == 0) {
				Ve.hat(t.w, ParticleTypes.END_ROD, c, 3, 0.25, 0.03);
				Ve.hat(t.w, Ve.bui(SANG, 1.4), c, 6, 0.4, 0);
			}
		}

		@Override
		public void danh(ServerPlayer p, DamageSource s, float luong) {
			if (!mo || !(luong > 0) || t.xong || t.boss == null) return;
			if (!sauLung(p.getX() - t.boss.getX(), p.getZ() - t.boss.getZ(), huong)) {
				if (daNhacSau.add(p.getUUID())) Chu.nhanh(p, "Đánh phía trước không tới lõi, phải vòng ra sau lưng.", ChatFormatting.YELLOW);
				return;
			}
			tong += DlBen.truocBen(t, luong);
			double can = st * t.boss.getMaxHealth();
			Vec3 c = t.boss.position().add(lung(huong, t.boss.getBbWidth(), t.boss.getBbHeight()));
			Ve.hat(t.w, ParticleTypes.CRIT, c, 10, 0.3, 0.2);
			Ve.am(t.w, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5, 1.4);
			for (ServerPlayer x : t.gan) Chu.nhanh(x, "Lõi nứt: " + CpKhacHe.phanTram(tong, can) + "%", ChatFormatting.GOLD);
			if (tong >= can - 1e-6) {
				khep();
				choPha = true; // gọi choáng ở nhịp kế, ngoài lúc game đang tính đòn
			}
		}

		private void phaThu() {
			if (sp.ghi(nay, t.pha(choang, "Lõi vỡ toác, " + t.loai.ten + " đổ gục!", null), lucMo + CHU_KY - nay)) choPha = false;
		}

		private void khep() {
			mo = false;
			MO.remove(this);
			if (hinh != null) t.boVat(hinh);
			hinh = null;
		}

		@Override
		public void don() {
			khep();
			choPha = false;
		}
	}
}
