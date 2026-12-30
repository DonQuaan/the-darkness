package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Im Lặng: boss khum tay nghe ngóng, cả sân nín đánh đủ lâu thì nó hẫng mà choáng. Ai đánh trong lúc ấy thì nó gầm đẩy mọi người ra, hết lượt. */
final class CpImLang implements CachPha {
	static final int CHU_KY = 800;
	static final int BAO = 30;
	static final double TAM_GAM = 5;
	private static final String CAU = "Nó đang nghe. Đừng đánh.";
	private static final int TOI = 0x141018;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Im(t, p.nguyen("lau"), p.nguyen("choang"));
	}

	/** Một lượt nghe, không đụng game: báo trước rồi mới nghe, đòn trong lúc báo chưa tính. */
	static final class Luot {
		private final int bao;
		private final int lau;
		private int tick;

		Luot(int bao, int lau) {
			this.bao = bao;
			this.lau = lau;
		}

		void tick() {
			tick++;
		}

		/** Đã hết báo, đòn đánh từ giờ làm hỏng lượt. */
		boolean dangNghe() {
			return tick >= bao && !du();
		}

		/** Im đủ lâu. */
		boolean du() {
			return tick >= bao + lau;
		}
	}

	/** Người ở lệch (dx, dz) so với boss có bị tiếng gầm hất ra không. */
	static boolean trongGam(double dx, double dz) {
		return dx * dx + dz * dz <= TAM_GAM * TAM_GAM;
	}

	private static final class Im implements Dang {
		private final Tran t;
		private final int lau;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(CHU_KY);
		private @Nullable Luot luot;
		private @Nullable Entity tai;
		private boolean choPha;
		private boolean chemCu;
		private int nay;
		private int lucMo;

		Im(Tran t, int lau, int choang) {
			this.t = t;
			this.lau = lau;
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
			if (luot == null) {
				// lõi sau lưng đang mở là đang bảo cả đội đánh: đợi khép rồi mới bảo ngừng tay
				if (sp.duoc(nay, t.mienChoang) && t.dang == null && t.batTu == 0 && !t.dangChoang() && t.choangTho <= 0 && !t.dangAn() && !CpLoLoi.dangMo(t)) mo();
				return;
			}
			if (t.dangChoang()) { // việc khác vừa làm nó choáng: lúc này cứ đánh, không phạt ai
				khep();
				sp.hoan(lucMo, CHU_KY);
				return;
			}
			luot.tick();
			giu();
			ve();
			if (luot.du()) {
				khep();
				choPha = true;
				phaThu();
			}
		}

		private void mo() {
			lucMo = nay;
			luot = new Luot(Mau.bao(t, BAO), lau);
			t.cat();
			chemCu = t.khongChem;
			t.khongChem = true;
			t.dangNghe = true;
			giu();
			loi(CAU, ChatFormatting.DARK_AQUA);
			Ve.am(t.w, t.boss.position(), SoundEvents.WARDEN_LISTENING, 2, 0.8);
		}

		/** Đứng yên, không ra chiêu mới trong lúc nghe. */
		private void giu() {
			t.nghi = Math.max(t.nghi, 10);
			t.dung();
		}

		private void ve() {
			Vec3 dau = t.dinh().add(0, 0.35, 0);
			if (tai == null || nay % 20 == 0 && !VatCham.con(t, tai)) tai = t.vatBao(Ve.mon(t.w, "nautilus_shell", dau, t.boss.getYRot(), 0.9), 200);
			else tai.setPos(dau.x, dau.y, dau.z);
			double r = t.boss.getBbWidth() * 0.5 + 1.5;
			if (nay % 4 == 0) {
				Ve.hat(t.w, Ve.bui(TOI, 2.5), t.bung(), 24, r, t.boss.getBbHeight() * 0.4, r, 0);
				Ve.vong(t.w, Ve.bui(0x4DD0C8, 0.9), dau, 2.2 - 0.18 * (nay % 40 / 4)); // vòng tiếng động thu dần vào tai
			}
			if (nay % 20 == 0) loi(CAU, ChatFormatting.DARK_AQUA);
		}

		private void loi(String chu, ChatFormatting mau) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, chu, mau);
		}

		private void phaThu() {
			if (sp.ghi(nay, t.pha(choang, "Nó căng tai mà chẳng nghe được gì, hẫng chân choáng váng!", null), lucMo + CHU_KY - nay)) choPha = false;
		}

		@Override
		public void danh(ServerPlayer p, DamageSource s, float st) {
			if (luot == null || !luot.dangNghe() || !(st > 0) || t.xong || t.boss == null || t.dangChoang()) return;
			khep();
			sp.hoan(lucMo, CHU_KY);
			gam();
			// đánh hộ cũng làm hỏng lượt: nói rõ để chủ biết vì sao dù mình đã ngừng tay
			if (s.getEntity() != p) Chu.nhanh(p, "Thú của bạn cắn trúng nó! Cho chúng ngồi yên trước lần nghe sau.", ChatFormatting.RED);
		}

		private void gam() {
			Vec3 b = t.boss.position();
			Ve.am(t.w, b, SoundEvents.RAVAGER_ROAR, 1.8, 0.8);
			Ve.vong(t.w, Ve.bui(t.loai.rgb, 1.8), b.add(0, 0.4, 0), TAM_GAM);
			loi("Nó nghe thấy rồi! Tiếng gầm hất văng cả sân, đợi nó nghe lại.", ChatFormatting.RED);
			for (ServerPlayer x : List.copyOf(t.gan)) {
				if (!t.trongTran(x) || !trongGam(x.getX() - b.x, x.getZ() - b.z)) continue;
				Tran.day(x, Mau.huong(b, x.position()).scale(1.1).add(0, 0.45, 0));
			}
		}

		private void khep() {
			if (luot == null) return;
			luot = null;
			t.khongChem = chemCu;
			t.dangNghe = false;
			if (tai != null) t.boVat(tai);
			tai = null;
		}

		@Override
		public void don() {
			khep();
			choPha = false;
		}
	}
}
