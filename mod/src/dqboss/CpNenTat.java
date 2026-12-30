package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Thắp Nến: nến đứng quanh sân, thỉnh thoảng boss thổi tắt hết. Thắp lại đủ trong thời hạn (bấm hoặc đánh một nhát) thì nó choáng. */
final class CpNenTat implements CachPha {
	static final int CHU_KY = 900;
	private static final double CACH = 10;
	/** Cỡ cây nến trưng bày; ngọn lửa nằm trên đỉnh thân nến. */
	private static final double CO = 2.5;
	private static final double CAO_LUA = CO * 6 / 16 + 0.15;
	private static final int TRE_DEM = 60;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Nen(t, p.nguyen("so"), p.nguyen("han"), p.nguyen("choang"));
	}

	/** Cây nào đang sáng. Thuần số. */
	static final class Dem {
		private final boolean[] sang;

		Dem(int so) {
			sang = new boolean[so];
			sangHet();
		}

		void thoi() {
			Arrays.fill(sang, false);
		}

		void sangHet() {
			Arrays.fill(sang, true);
		}

		/** true khi cây i vừa từ tắt thành sáng. */
		boolean thap(int i) {
			if (i < 0 || i >= sang.length || sang[i]) return false;
			sang[i] = true;
			return true;
		}

		boolean sang(int i) {
			return sang[i];
		}

		int soSang() {
			int n = 0;
			for (boolean x : sang) if (x) n++;
			return n;
		}

		boolean du() {
			return soSang() == sang.length;
		}
	}

	private static final class Nen implements Dang {
		private final Tran t;
		private final int so;
		private final int han;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(CHU_KY);
		private final Set<UUID> daNhac = new HashSet<>();
		private final Dem dem;
		private final Vec3[] cho;
		private final @Nullable Entity[] hinh;
		private final @Nullable Entity[] khung;
		private boolean dung;
		private boolean toi;
		private boolean choPha;
		private int nay;
		private int lucThoi;
		/** Lúc câu chỉ việc gần nhất hiện ra: dòng đếm phải đợi, kẻo đè mất câu ấy. */
		private int lucNhac;

		Nen(Tran t, int so, int han, int choang) {
			this.t = t;
			this.so = so;
			this.han = han;
			this.choang = choang;
			dem = new Dem(so);
			cho = new Vec3[so];
			hinh = new Entity[so];
			khung = new Entity[so];
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || !t.boss.isAlive() || t.gan.isEmpty()) return;
			nay++;
			if (sp.het()) { // đã phá đủ lần: cất nến để khỏi ai đi thắp nữa
				if (dung) goHet();
				return;
			}
			if (!dung) xepCho();
			for (int i = 0; i < so; i++) giuCay(i);
			if (choPha) {
				phaThu();
				return;
			}
			if (!toi) {
				if (sp.duoc(nay, t.mienChoang) && t.batTu == 0 && !t.dangChoang() && !t.dangAn()) thoi();
				return;
			}
			if (nay - lucThoi >= han) {
				toi = false;
				dem.sangHet();
				sp.hoan(lucThoi, CHU_KY);
				for (ServerPlayer p : t.gan) Chu.nhanh(p, "Hết giờ, nến tự bén lại. Đợi nó thổi lần nữa.", ChatFormatting.GRAY);
				return;
			}
			int daCo = daNhac.size();
			CpCanDu.nhac(t, daNhac, p -> "Nó thổi tắt nến! Bấm hoặc đánh từng cây, thắp lại đủ " + so + ".");
			if (daNhac.size() > daCo) lucNhac = nay;
			if (nay % 20 == 0 && nay - lucNhac >= TRE_DEM) baoDem();
		}

		private void xepCho() {
			dung = true;
			double goc = t.rnd.nextDouble() * Math.PI * 2;
			double r = Math.min(CACH, t.banKinh() - 4);
			for (int i = 0; i < so; i++) {
				Vec3 c = null;
				// nến phải nằm chỗ người chơi tới được: vướng thì lùi dần vào trong
				for (double x = r; x >= 4 && c == null; x -= 1.5) {
					Vec3 thu = Mau.nen(t, CpCanDu.choVong(t.nha, i, so, goc, x));
					if (CpCanDu.choTot(t, thu, t.nha.y)) c = thu;
				}
				cho[i] = c != null ? c : Mau.nen(t, CpCanDu.choVong(t.nha, i, so, goc, 5));
			}
		}

		private void giuCay(int i) {
			Vec3 c = cho[i];
			boolean xem = nay % 20 == 0;
			if (hinh[i] == null || xem && !VatCham.con(t, hinh[i])) hinh[i] = t.vatBao(Ve.khoi(t.w, "candle", c, CO), 1200);
			// khung đón đòn chỉ đứng ở cây đang tắt: khung chặn mũi tên bay ngang nên cây đang cháy không được giữ
			if (!toi || dem.sang(i)) goKhung(i);
			else if (khung[i] == null || xem && !VatCham.con(t, khung[i])) khung[i] = VatCham.dat(t, c, 1, 1.4, 1200, (p, luc, bam) -> thap(i, p));
			if (nay % 5 != 0) return;
			Vec3 lua = c.add(0, CAO_LUA, 0);
			if (dem.sang(i)) Ve.hat(t.w, ParticleTypes.SMALL_FLAME, lua, 3, 0.03, 0.002);
			else {
				Ve.hat(t.w, ParticleTypes.SMOKE, lua, 2, 0.03, 0.01);
				Ve.vong(t.w, Ve.bui(0xFFB74D, 1), c, 0.8); // vòng dưới chân cây còn tối để tìm ra nó
			}
		}

		private void thoi() {
			toi = true;
			lucThoi = lucNhac = nay;
			dem.thoi();
			t.vungTay();
			Ve.am(t.w, t.boss.position(), SoundEvents.PLAYER_BREATH, 2, 0.6);
			for (int i = 0; i < so; i++) {
				Ve.am(t.w, cho[i], SoundEvents.CANDLE_EXTINGUISH, 2, 0.8);
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, cho[i].add(0, CAO_LUA, 0), 8, 0.15, 0.02);
				Ve.duong(t.w, ParticleTypes.CLOUD, t.bung(), cho[i].add(0, CAO_LUA, 0), 1.2);
			}
		}

		private void thap(int i, ServerPlayer p) {
			if (t.xong || !toi || cho[i] == null || !dem.thap(i)) return;
			Ve.am(t.w, cho[i], SoundEvents.FLINTANDSTEEL_USE, 1.5, 1);
			Ve.hat(t.w, ParticleTypes.FLAME, cho[i].add(0, CAO_LUA, 0), 8, 0.1, 0.02);
			baoDem();
			if (dem.du()) {
				toi = false;
				choPha = true; // gọi choáng ở nhịp kế, ngoài lúc game đang xử lý cú bấm
			}
		}

		private void baoDem() {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, "Thắp nến: " + dem.soSang() + "/" + so, ChatFormatting.GOLD);
		}

		private void phaThu() {
			if (sp.ghi(nay, t.pha(choang, "Nến sáng trở lại, " + t.loai.ten + " chói mắt choáng váng!", null), lucThoi + CHU_KY - nay)) choPha = false;
		}

		private void goHet() {
			for (int i = 0; i < so; i++) {
				if (hinh[i] != null) t.boVat(hinh[i]);
				hinh[i] = null;
				goKhung(i);
			}
			dung = false;
			toi = false;
			dem.sangHet();
		}

		private void goKhung(int i) {
			if (khung[i] != null) t.boVat(khung[i]);
			khung[i] = null;
		}

		@Override
		public void don() {
			goHet();
			choPha = false;
		}
	}
}
