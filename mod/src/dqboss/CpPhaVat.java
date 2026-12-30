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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Phá Tế Đàn: vài tế đàn quanh boss đỡ bớt đòn cho nó. Đập vỡ hết thì nó choáng; một phút sau tế đàn mọc lại ở chỗ khác. */
final class CpPhaVat implements CachPha {
	static final double CACH = 8;
	/** Phá hết thì bấy lâu sau tế đàn mới dựng lại. */
	static final int DUNG_LAI = 1200;
	/** Phần sát thương boss được hồi lại khi còn tế đàn. */
	static final float CHE = 0.3f;
	/** Số hướng đem thử khi chọn chỗ dựng. */
	static final int THU = 12;
	/** Chừng này tick không ai đánh trúng tế đàn nào thì dời những cái còn lại: chỗ cũ có thể không ai tới được. */
	static final int DOI_CHO = 1800;
	/** Đủ dài để hình không chớp tắt giữa trận; vỡ hay dọn trận thì gỡ ngay. */
	private static final int SONG = 72000;
	private static final double RONG = 1.4;
	private static final double CAO = 1.7;

	@Override
	public Dang dung(Tran t, ThamSo p) {
		return new Pha(t, p.nguyen("so"), soNhat(p.so("mau")), p.nguyen("choang"));
	}

	/** Số nhát đầy lực để vỡ một tế đàn. */
	static int soNhat(double mau) {
		return Math.max(1, (int) Math.ceil(mau / 4));
	}

	static boolean vo(double con) {
		return con <= 1e-6;
	}

	static boolean phaiDoi(int nay, int lucDap) {
		return nay - lucDap > DOI_CHO;
	}

	/** Máu boss sau khi được hồi lại một phần đòn st; tran là tỷ lệ máu không được vượt. Đang trên mức ấy hoặc đã chết thì giữ nguyên. */
	static float che(float mau, float max, float st, float tran) {
		if (mau <= 0 || st <= 0 || mau >= max * tran) return mau;
		return Math.min(max * tran, mau + st * CHE);
	}

	/** Góc dựng thử thứ k (r từ 0 tới 1). cu là góc lần trước, NaN nếu chưa có: lần sau luôn lệch chỗ cũ từ một phần tư tới ba phần tư khoảng cách. */
	static double gocThu(double cu, int so, int k, double r) {
		double buoc = Math.PI * 2 / so, phan = (k + r) / THU;
		return Double.isNaN(cu) ? buoc * phan : cu + buoc * (0.25 + 0.5 * phan);
	}

	private static final class TeDan {
		final Vec3 cho;
		double con;
		@Nullable Entity khung;
		@Nullable Entity de;
		@Nullable Entity ngon;

		TeDan(Vec3 cho, double con) {
			this.cho = cho;
			this.con = con;
		}
	}

	private static final class Pha implements Dang {
		private final Tran t;
		private final int so;
		private final int nhat;
		private final int choang;
		private final CpCanDu.SoPha sp = new CpCanDu.SoPha(60);
		private final Set<UUID> daNhac = new HashSet<>();
		private final List<TeDan> ds = new ArrayList<>();
		private boolean mo;
		private int nay;
		private int lucLoe;
		/** Lần cuối có người đánh trúng tế đàn, hoặc lúc tế đàn vừa dựng. */
		private int lucDap;
		private double goc = Double.NaN;

		Pha(Tran t, int so, int nhat, int choang) {
			this.t = t;
			this.so = so;
			this.nhat = nhat;
			this.choang = choang;
		}

		@Override
		public void nhip(int tuoi) {
			if (t.xong || t.boss == null || !t.boss.isAlive() || t.gan.isEmpty()) return;
			nay++;
			if (!mo) {
				if (sp.duoc(nay, t.mienChoang) && t.batTu == 0 && !t.dangChoang()) dungTe();
				return;
			}
			if (ds.isEmpty()) {
				if (sp.ghi(nay, t.pha(choang, "Tế đàn vỡ hết! " + t.loai.ten + " mất chỗ dựa, choáng váng!", null), DUNG_LAI)) mo = false;
				return;
			}
			CpCanDu.nhac(t, daNhac, p -> "Tế đàn đang đỡ đòn cho nó! Đập vỡ hết " + ds.size() + " tế đàn quanh sân.");
			if (phaiDoi(nay, lucDap) && !t.dangChoang()) doiCho();
			for (TeDan x : ds) ve(x);
		}

		private void dungTe() {
			mo = true;
			lucDap = nay;
			for (Vec3 c : chonCho()) ds.add(moc(c, nhat));
		}

		/** Giữ số nhát đã đánh, chỉ đổi chỗ. */
		private void doiCho() {
			lucDap = nay;
			List<Vec3> cho = chonCho();
			for (int i = 0; i < ds.size(); i++) {
				TeDan cu = ds.get(i);
				go(cu);
				ds.set(i, moc(cho.get(i), cu.con));
			}
			for (ServerPlayer p : t.gan) Chu.nhanh(p, "Tế đàn vừa dời sang chỗ khác!", ChatFormatting.GOLD);
		}

		private TeDan moc(Vec3 c, double con) {
			Ve.am(t.w, c, SoundEvents.ANVIL_LAND, 1, 0.5);
			Ve.hat(t.w, ParticleTypes.LARGE_SMOKE, c.add(0, 1, 0), 12, 0.4, 0.02);
			return new TeDan(c, con);
		}

		/** Thử quanh boss trước, chật quá thì quanh tâm sân; lấy hướng có nhiều chỗ đứng được nhất. */
		private List<Vec3> chonCho() {
			Vec3 b = t.boss.position();
			Vec3 duoi = t.loai.kieu == LoaiBoss.Kieu.BAY ? new Vec3(b.x, t.nha.y, b.z) : b;
			List<Vec3> chon = List.of();
			double gocChon = 0;
			int diem = -1;
			tim:
			for (Vec3 tam : List.of(duoi, t.nha)) for (int k = 0; k < THU; k++) {
				double g = gocThu(goc, so, k, t.rnd.nextDouble());
				List<Vec3> thu = new ArrayList<>();
				int tot = 0;
				for (int i = 0; i < so; i++) {
					Vec3 c = Mau.nen(t, CpCanDu.choVong(tam, i, so, g, CACH));
					if (CpCanDu.choTot(t, c, tam.y)) tot++;
					else c = luiVao(tam, i, g);
					thu.add(c);
				}
				if (tot > diem) {
					diem = tot;
					chon = thu;
					gocChon = g;
				}
				if (tot == so) break tim;
			}
			goc = gocChon;
			return chon;
		}

		/** Chỗ đủ xa bị vướng: nhích dần về tâm cho người chơi tới được. */
		private Vec3 luiVao(Vec3 tam, int i, double g) {
			for (double r = CACH - 1.5; r >= 3.5; r -= 1.5) {
				Vec3 c = Mau.nen(t, CpCanDu.choVong(tam, i, so, g, r));
				if (CpCanDu.choTot(t, c, tam.y)) return c;
			}
			return Mau.nen(t, CpCanDu.choVong(tam, i, so, g, 3));
		}

		private void ve(TeDan x) {
			boolean xem = nay % 20 == 0;
			if (x.khung == null || xem && !VatCham.con(t, x.khung)) x.khung = VatCham.dat(t, x.cho, RONG, CAO, SONG, (p, luc, bam) -> dap(x, p, luc, bam));
			if (x.de == null || xem && !VatCham.con(t, x.de)) x.de = t.vatBao(Ve.khoi(t.w, "chiseled_stone_bricks", x.cho, 1), SONG);
			if (x.ngon == null || xem && !VatCham.con(t, x.ngon)) x.ngon = t.vatBao(Ve.khoi(t.w, "crying_obsidian", x.cho.add(0, 1, 0), 0.6), SONG);
			if (nay % 5 == 0) Ve.duong(t.w, Ve.bui(t.loai.rgb, 1), x.cho.add(0, 1.6, 0), t.bung(), 0.9);
			if (nay % 10 != 0) return;
			Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, x.cho.add(0, 1.8, 0), 3, 0.15, 0.01);
			Ve.vong(t.w, Ve.bui(0xFFD54F, 1.2), x.cho, 1);
		}

		private void dap(TeDan x, ServerPlayer p, double luc, boolean bam) {
			if (!mo || t.xong || t.boss == null || !ds.contains(x)) return;
			if (bam) {
				Chu.nhanh(p, "Phải đánh hoặc bắn mới vỡ được tế đàn.", ChatFormatting.GRAY);
				return;
			}
			lucDap = nay;
			x.con -= VatCham.nhat(luc);
			Vec3 giua = x.cho.add(0, 0.8, 0);
			Ve.vo(t.w, giua, Blocks.STONE_BRICKS, 1.5, 0.8);
			Ve.hat(t.w, ParticleTypes.CRIT, giua, 8, 0.4, 0.2);
			if (!vo(x.con)) {
				Chu.nhanh(p, "Tế đàn còn chịu được " + (int) Math.ceil(x.con - 1e-6) + " nhát nữa", ChatFormatting.YELLOW);
				return;
			}
			ds.remove(x);
			go(x);
			Ve.hat(t.w, CpDuTuong.vun(Blocks.CRYING_OBSIDIAN), giua, 30, 0.5, 0.15);
			Ve.am(t.w, giua, SoundEvents.ANVIL_LAND, 1.5, 1.4);
			for (ServerPlayer y : t.gan) Chu.nhanh(y, ds.isEmpty() ? "Vỡ tế đàn cuối cùng!" : "Vỡ một tế đàn, còn " + ds.size() + "!", ChatFormatting.GOLD);
		}

		/** Còn tế đàn thì đòn nào cũng bị đỡ bớt. */
		@Override
		public void danh(ServerPlayer p, DamageSource s, float st) {
			if (!mo || ds.isEmpty() || t.boss == null || !t.boss.isAlive()) return;
			float cu = t.boss.getHealth(), moi = che(cu, t.boss.getMaxHealth(), st, t.loai.tranHoi(t.gd));
			if (moi <= cu) return;
			t.boss.setHealth(moi);
			if (nay - lucLoe < 10) return;
			lucLoe = nay;
			Ve.hat(t.w, ParticleTypes.ENCHANTED_HIT, t.bung(), 8, 0.6, 0.1);
		}

		private void go(TeDan x) {
			if (x.khung != null) t.boVat(x.khung);
			if (x.de != null) t.boVat(x.de);
			if (x.ngon != null) t.boVat(x.ngon);
		}

		@Override
		public void don() {
			ds.forEach(this::go);
			ds.clear();
			daNhac.clear();
			mo = false;
		}
	}
}
