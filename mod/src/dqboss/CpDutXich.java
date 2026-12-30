package dqboss;

import dq2nen.Chu;
import dq2nen.loi.ThamSo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Đứt Xích: cột mờ quanh sân truyền sức cho boss qua dây xích. Chém mắt xích sáng ở giữa mỗi dây; đứt hết thì boss ngã, còn dây thì nó còn hồi máu. */
final class CpDutXich implements CachPha {
	/** Phần máu tối đa mỗi sợi trả cho boss mỗi giây. tools/v2/can_bang.py đọc cùng số. */
	static final double HOI = 0.001;
	private static final double CACH = 10;
	/** Phá xong bấy lâu thì cột mọc lại. */
	static final int MO_LAI = 900;
	/** Boss chỉ có một giai đoạn thì mở theo giờ. */
	private static final int MO_MOT_GD = 600;
	private static final double CO = 1.4;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Xich(t, p.nguyen("so"), p.so("mau"), p.nguyen("choang"));
	}

	/** Máu sau một giây còn soXich dây; tran là tỷ lệ máu không được vượt. Đang trên mức ấy thì giữ nguyên, không kéo xuống. */
	static float hoi(float mau, float max, int soXich, float tran) {
		if (mau <= 0 || soXich <= 0 || mau >= max * tran) return mau;
		return (float) Math.min(max * tran, mau + max * HOI * soXich);
	}

	/** Độ cao mắt xích: giữa hai đầu dây nhưng không quá tầm với của người đứng dưới đất. */
	static double cao(double a, double b, double san) {
		return Math.max(san + 0.8, Math.min((a + b) / 2, san + 1.5));
	}

	static boolean dut(double con) {
		return con <= 1e-6;
	}

	static boolean denLuc(int gd, int soGd, int nay) {
		return soGd >= 2 ? gd >= 2 : nay >= MO_MOT_GD;
	}

	private static final class Day {
		final Vec3 cot;
		final Entity[] hinhCot = new Entity[3];
		double con;
		@Nullable Entity mat;
		@Nullable Entity khung;

		Day(Vec3 cot, double con) {
			this.cot = cot;
			this.con = con;
		}
	}

	private static final class Xich implements Dang {
		private final Tran t;
		private final int so;
		private final double mau;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(0);
		private final Set<UUID> daNhac = new HashSet<>();
		private final List<Day> ds = new ArrayList<>();
		private boolean mo;
		private int nay;

		Xich(Tran t, int so, double mau, int choang) {
			this.t = t;
			this.so = so;
			this.mau = mau;
			this.choang = choang;
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || !t.boss.isAlive() || t.gan.isEmpty()) return;
			nay++;
			boolean denLuc = denLuc(t.gd, t.loai.soGd, nay);
			if (!mo) {
				if (denLuc && sp.duoc(nay, t.mienChoang) && t.batTu == 0) moXich(); // còn miễn choáng thì đội đông đứt hết xích cũng chỉ được một nhịp thở
				return;
			}
			if (!denLuc) { // trận vừa đặt lại từ đầu
				khep();
				return;
			}
			if (ds.isEmpty()) {
				if (sp.ghi(nay, t.pha(choang, "Xích đứt hết! " + t.loai.ten + " mất đà ngã khuỵu!", null), MO_LAI)) khep();
				return;
			}
			CpCanDu.nhac(t, daNhac, p -> "Xích đang nuôi máu nó! Chém đứt mắt xích sáng giữa mỗi dây.");
			for (Day x : ds) nhipDay(x);
			if (nay % 20 == 0) {
				float cu = t.boss.getHealth(), moi = DlBen.hoi(t, cu, hoi(cu, t.boss.getMaxHealth(), ds.size(), t.loai.tranHoi(t.gd)));
				if (moi > cu) {
					t.boss.setHealth(moi);
					Ve.hat(t.w, ParticleTypes.HEART, t.dinh().add(0, 0.3, 0), ds.size(), 0.4, 0);
				}
			}
		}

		private void moXich() {
			mo = true;
			double goc = t.rnd.nextDouble() * Math.PI * 2;
			double r = Math.min(CACH, t.banKinh() - 4);
			for (int i = 0; i < so; i++) {
				Vec3 c = null;
				// cột phải nằm chỗ người chơi tới được: vướng thì lùi dần vào trong
				for (double x = r; x >= 4 && c == null; x -= 1.5) {
					Vec3 thu = Mau.nen(t, CpCanDu.choVong(t.nha, i, so, goc, x));
					if (CpCanDu.choTot(t, thu, t.nha.y)) c = thu;
				}
				if (c == null) c = Mau.nen(t, CpCanDu.choVong(t.nha, i, so, goc, 5));
				ds.add(new Day(c, mau));
				Ve.am(t.w, c, SoundEvents.ANVIL_LAND, 1, 0.5);
				Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, c.add(0, 1, 0), 12, 0.4, 0.02);
			}
		}

		private Vec3 giua(Day x) {
			Vec3 a = x.cot.add(0, 2.2, 0), b = t.bung(), m = a.lerp(b, 0.5);
			if (t.loai.kieu == LoaiBoss.Kieu.BOI) return m;
			return new Vec3(m.x, cao(a.y, b.y, Ve.san(t.w, m.x, x.cot.y, m.z)), m.z);
		}

		private void nhipDay(Day x) {
			Vec3 m = giua(x), day = m.add(0, -CO / 2, 0);
			boolean xem = nay % 20 == 0;
			if (x.khung == null || xem && !VatCham.con(t, x.khung)) x.khung = VatCham.dat(t, day, CO, CO, 1200, (p, luc, bam) -> chem(x, p, luc, bam));
			else if (nay % 2 == 0) x.khung.setPos(day.x, day.y, day.z);
			if (x.mat == null || xem && !VatCham.con(t, x.mat)) x.mat = t.vatBao(Ve.khoi(t.w, "iron_chain", m.add(0, -0.55, 0), 1.1), 1200);
			else if (nay % 2 == 0) x.mat.setPos(m.x, m.y - 0.55, m.z);
			for (int i = 0; i < x.hinhCot.length; i++) if (x.hinhCot[i] == null || xem && !VatCham.con(t, x.hinhCot[i]))
				x.hinhCot[i] = t.vatBao(Ve.khoi(t.w, "gray_stained_glass", x.cot.add(0, 0.8 * i, 0), 0.8), 1200);
			if (nay % 5 != 0) return;
			var hat = Ve.bui(t.loai.rgb, 1);
			Ve.duong(t.w, hat, x.cot.add(0, 2.2, 0), m, 0.9);
			Ve.duong(t.w, hat, m, t.bung(), 0.9);
			if (nay % 10 == 0) Ve.hat(t.w, ParticleTypes.END_ROD, m, 2, 0.35, 0.01);
		}

		private void chem(Day x, ServerPlayer p, double luc, boolean bam) {
			if (!mo || t.xong || t.boss == null || !ds.contains(x)) return;
			if (bam) {
				Chu.nhanh(p, "Phải chém hoặc bắn mới đứt được xích.", ChatFormatting.GRAY);
				return;
			}
			x.con -= VatCham.nhat(luc);
			Vec3 m = x.khung == null ? x.cot : x.khung.position().add(0, CO / 2, 0);
			Ve.vo(t.w, m, Blocks.IRON_CHAIN, 1.5, 0.8);
			Ve.hat(t.w, ParticleTypes.CRIT, m, 8, 0.3, 0.2);
			if (!dut(x.con)) {
				Chu.nhanh(p, "Xích còn chịu được " + (int) Math.ceil(x.con - 1e-6) + " nhát nữa", ChatFormatting.YELLOW);
				return;
			}
			ds.remove(x);
			go(x);
			Ve.hat(t.w, CpDuTuong.vun(Blocks.IRON_CHAIN), m, 30, 0.5, 0.15);
			Ve.am(t.w, m, SoundEvents.ANVIL_LAND, 1.5, 1.6);
			for (ServerPlayer y : t.gan) Chu.nhanh(y, ds.isEmpty() ? "Đứt sợi cuối cùng!" : "Đứt một sợi, còn " + ds.size() + " sợi!", ChatFormatting.GOLD);
		}

		private void go(Day x) {
			if (x.khung != null) t.boVat(x.khung);
			if (x.mat != null) t.boVat(x.mat);
			for (Entity e : x.hinhCot) if (e != null) t.boVat(e);
		}

		private void khep() {
			ds.forEach(this::go);
			ds.clear();
			mo = false;
		}

		@Override
		public void don() {
			khep();
		}
	}
}
