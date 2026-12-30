package dqboss;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.He;
import dq2nen.Kho2;
import dq2nen.Mon2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Nghịch Hệ: boss khoác áo sáng, dồn đủ sát thương của hệ khắc nó trong thời hạn thì áo vỡ. Món không có hệ thì đòn chí mạng tính nửa phần. */
final class CpKhacHe implements CachPha {
	static final int CHU_KY = 700;
	/** Câu chỉ việc được đứng một lúc rồi mới tới dòng đếm phần trăm. */
	private static final int TRE_DEM = 60;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Khac(t, p.so("st"), p.nguyen("han"), p.nguyen("choang"));
	}

	/** Hệ khắc được hệ của boss, theo dòng "khac" của bảng hệ; null khi không hệ nào khắc. */
	static @Nullable String heKhac(String heBoss) {
		for (String ma : He.TAM_HE) if (He.cua(ma).khac().equals(heBoss)) return ma;
		return null;
	}

	/** Phần một đòn được cộng. coHe: món có hệ; dungHe: hệ ấy khắc boss; roi: chém lúc đang rơi. */
	static double diem(boolean coHe, boolean dungHe, boolean roi, double st) {
		if (coHe) return dungHe ? st : 0;
		return roi ? st / 2 : 0;
	}

	static int phanTram(double tong, double can) {
		return can <= 0 ? 0 : (int) Math.min(100, Math.floor(tong / can * 100 + 1e-9));
	}

	/** Câu chỉ việc. Boss đánh dưới nước thì không nhảy chém được, phải lặn xuống mới tính. */
	static String cauNhac(String he, boolean duoiNuoc) {
		return "Nó khoác áo sáng! Đánh bằng món hệ " + he + ", hoặc cầm món không có hệ mà " + (duoiNuoc ? "lặn xuống chém." : "nhảy lên chém.");
	}

	private static boolean dangRoi(ServerPlayer p) {
		if (p.onGround() || p.onClimbable() || p.isPassenger()) return false;
		// dưới nước game không tính đà rơi: đang lặn xuống mà chém thì coi như rơi
		return p.isInWater() ? p.getKnownMovement().y < -0.03 : p.fallDistance > 0;
	}

	private static final class Khac implements Dang {
		private final Tran t;
		private final double st;
		private final int han;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(CHU_KY);
		private final Set<UUID> daNhac = new HashSet<>();
		private @Nullable He heBoss;
		private @Nullable He heCan;
		private @Nullable Entity hinh;
		private boolean daTra;
		private boolean mo;
		private boolean choPha;
		private double tong;
		private int nay;
		private int lucMo;
		/** Lúc câu chỉ việc gần nhất hiện ra: dòng đếm phải đợi, kẻo đè mất câu ấy. */
		private int lucNhac;

		Khac(Tran t, double st, int han, int choang) {
			this.t = t;
			this.st = st;
			this.han = han;
			this.choang = choang;
		}

		private void traHe() {
			daTra = true;
			JsonObject boss = Kho2.mot("boss", t.loai.ma);
			if (boss == null) return;
			String ma = Json2.chu(boss, "he", "");
			String khac = heKhac(ma);
			if (khac == null) return;
			heBoss = He.cua(ma);
			heCan = He.cua(khac);
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || !t.boss.isAlive() || t.gan.isEmpty()) return;
			if (!daTra) traHe();
			if (heBoss == null || heCan == null) return;
			nay++;
			if (choPha) {
				phaThu();
				return;
			}
			if (!mo) {
				if (sp.duoc(nay, t.mienChoang) && t.batTu == 0 && !t.dangChoang() && !t.dangAn()) mo();
				return;
			}
			if (nay - lucMo >= han) {
				khep();
				sp.hoan(lucMo, CHU_KY);
				for (ServerPlayer p : t.gan) Chu.nhanh(p, "Áo sáng lặn mất rồi, đợi nó khoác lại.", ChatFormatting.GRAY);
				return;
			}
			String ten = heCan.ten();
			int daCo = daNhac.size();
			CpCanDu.nhac(t, daNhac, p -> cauNhac(ten, t.loai.kieu == LoaiBoss.Kieu.BOI));
			if (daNhac.size() > daCo) lucNhac = nay;
			ve();
			if (nay % 20 == 0 && nay - lucNhac >= TRE_DEM) for (ServerPlayer p : t.gan) dem(p);
		}

		private void mo() {
			mo = true;
			lucMo = lucNhac = nay;
			tong = 0;
			Ve.am(t.w, t.boss.position(), SoundEvents.BEACON_ACTIVATE, 2, 1.4);
		}

		private void ve() {
			Vec3 dau = t.dinh().add(0, 0.55, 0);
			if (hinh == null || nay % 20 == 0 && !VatCham.con(t, hinh)) hinh = t.vatBao(Ve.khoi(t.w, heCan.khoi(), dau, 0.6), 400);
			else hinh.setPos(dau.x, dau.y + 0.15 * Math.sin(nay * 0.2), dau.z);
			if (nay % 5 != 0) return;
			double r = t.boss.getBbWidth() * 0.6 + 0.35, cao = t.boss.getBbHeight();
			for (int i = 1; i <= 3; i++) Ve.vong(t.w, Ve.bui(heBoss.rgb(), 1.3), t.boss.position().add(0, cao * i / 4, 0), r);
			Ve.hat(t.w, heCan.hat(), dau.add(0, 0.3, 0), 4, 0.25, 0.01);
		}

		private void dem(ServerPlayer p) {
			p.sendOverlayMessage(Chu.hien("◆ " + heCan.ten() + " khắc nó: " + phanTram(tong, st * t.boss.getMaxHealth()) + "%", heCan.rgb()));
		}

		@Override
		public void danh(ServerPlayer p, DamageSource s, float luong) {
			if (!mo || !(luong > 0) || t.xong || t.boss == null || heCan == null || s.getEntity() != p) return; // thú đánh hộ không tính
			ItemStack mon = s.getWeaponItem() == null ? p.getMainHandItem() : s.getWeaponItem();
			JsonObject du = Mon2.duLieu(Mon2.ma(mon));
			String he = du == null ? "" : Json2.chu(du, "he", "");
			double cong = diem(!he.isEmpty(), he.equals(heCan.ma()), s.getDirectEntity() == p && dangRoi(p), DlBen.truocBen(t, luong));
			if (cong <= 0) {
				if (nay - lucNhac >= TRE_DEM) dem(p);
				return;
			}
			tong += cong;
			Ve.hat(t.w, heCan.hat(), t.bung(), 10, 0.5, 0.05);
			Ve.hat(t.w, ParticleTypes.ENCHANTED_HIT, t.bung(), 6, 0.5, 0.1);
			for (ServerPlayer x : t.gan) dem(x);
			if (tong >= st * t.boss.getMaxHealth() - 1e-6) {
				khep();
				choPha = true; // gọi choáng ở nhịp kế, ngoài lúc game đang tính đòn
			}
		}

		private void phaThu() {
			if (sp.ghi(nay, t.pha(choang, "Áo sáng vỡ tung trước hệ khắc, " + t.loai.ten + " choáng váng!", null), lucMo + CHU_KY - nay)) choPha = false;
		}

		private void khep() {
			mo = false;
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
