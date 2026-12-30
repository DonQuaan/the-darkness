package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Trận đồ ba cờ, chiêu ký tên của Vạn Quân Soái. Mỗi lá cờ giữ một lối đánh: Cung phủ tên vòng ngoài (phải áp sát), Giáo đâm quanh chân Soái (phải
 * rời ra), Kỵ xéo thành từng vệt (phải nép vào khe). Soái chỉ gươm vào từng lá qua ba hồi tù và, rồi mọi cờ còn đứng đánh cùng một lúc. Cờ bị đốn thì
 * lối ấy mất hẳn, nên thứ tự đốn quyết định đòn cuối dễ hay khó. Đốn đúng lá đang được chỉ thì hồi ấy tắt; đốn cả ba thì trận vỡ.
 */
final class MdKyBaiTrieuVanQuan implements MoDun {
	static final int CUNG = 0, KY = 1, GIAO = 2, DU = 7;
	/** Ba hồi đánh lẻ, hồi thứ tư là tổng tiến công. */
	static final int SO_HOI = 4, DU_AM = 16;
	static final double NGOAI = 16, CACH_KY = 5;
	private static final double MEP = 0.4;
	private static final int DOAN = 14;
	private static final String[] TEN = {"Cờ Cung", "Cờ Kỵ", "Cờ Giáo"};
	static final String[] CO = {"light_blue_banner", "yellow_banner", "red_banner"};
	private static final int[] MAU = {0x4FC3F7, 0xFFC83D, 0xE53935};
	private static final String[] LOI = {"Cung giương: áp sát Soái", "Ngựa xéo: nép vào khe giữa hai vệt", "Giáo đâm: rời chân Soái"};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	// ---------- Phần tính ----------
	static boolean trungCung(double xa, double vongCung) {
		return xa > vongCung + MEP && xa <= NGOAI;
	}

	static boolean trungGiao(double xa, double vongGiao) {
		return xa < vongGiao;
	}

	/** Năm vệt song song hướng (hx, hz), cách nhau CACH_KY, vệt giữa lệch lech khối so với tâm; rong là nửa bề ngang vệt. */
	static boolean trungKy(double dx, double dz, double hx, double hz, double lech, double rong) {
		if (Math.hypot(dx, dz) > NGOAI) return false;
		double ngang = dz * hx - dx * hz - lech;
		return Math.abs(ngang - Math.clamp(Math.round(ngang / CACH_KY), -2, 2) * CACH_KY) < rong;
	}

	/** tap: các lối đang đánh (bit CUNG, KY, GIAO). Nhiều lối chồng nhau vẫn chỉ là một lần trúng. */
	static boolean trung(int tap, double dx, double dz, double vongCung, double vongGiao, double hx, double hz, double lech, double rong) {
		double xa = Math.hypot(dx, dz);
		return co(tap, CUNG) && trungCung(xa, vongCung) || co(tap, GIAO) && trungGiao(xa, vongGiao) || co(tap, KY) && trungKy(dx, dz, hx, hz, lech, rong);
	}

	static boolean co(int tap, int j) {
		return (tap >> j & 1) != 0;
	}

	/** Lá cờ Soái chỉ tới: một lá còn đứng, tránh lá vừa chỉ nếu còn lá khác. Hết cờ trả -1. */
	static int chon(int dung, int truoc, int so) {
		int kho = truoc >= 0 && (dung & ~(1 << truoc)) != 0 ? dung & ~(1 << truoc) : dung;
		int n = Integer.bitCount(kho);
		if (n == 0) return -1;
		int bo = Math.floorMod(so, n);
		for (int j = 0; j < 3; j++) if (co(kho, j) && bo-- == 0) return j;
		return -1;
	}

	static int lucNo(int k, int bao, int nhip) {
		return bao + k * nhip;
	}

	/** Số nhát để đốn một lá: đông người thì cờ chắc hơn, tối đa thêm 3. */
	static double mauCo(int mau, int nguoi) {
		return mau + Math.clamp((nguoi - 1) / 2, 0, 3);
	}

	// ---------- Phần diễn ----------
	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip;
		private final double vongCung, vongGiao, rong;
		private final double[] con = new double[3];
		private final Vec3[] cho = new Vec3[3];
		private final Entity[] la = new Entity[3];
		private final List<List<Entity>> vatCo = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		private final List<List<Entity>> vet = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		private Vec3 c = Vec3.ZERO, h = new Vec3(1, 0, 0);
		private double lech;
		private int k, dung = DU, tap, chi = -1, choVe = 3, nay;
		private boolean het;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			vongCung = l.p.so("vong_cung");
			vongGiao = l.p.so("vong_giao");
			rong = l.p.so("rong_ky");
		}

		@Override
		public boolean tick(int i) {
			nay = i;
			if (i == 0) {
				camCo();
				moHoi();
			}
			doCo();
			if (dung == 0) {
				voTran();
				return false;
			}
			if (k >= SO_HOI) {
				if (i < lucNo(SO_HOI - 1, bao, nhip) + DU_AM) return true;
				dut();
				return false;
			}
			if (choVe < 3) ve(choVe++);
			int conLai = lucNo(k, bao, nhip) - i;
			if (conLai > 0) {
				nhac(conLai);
				return true;
			}
			danh();
			if (het) return false; // gai giáp phản đòn vừa hạ boss hay đẩy nó sang giai đoạn mới ngay trong lúc cờ đánh
			for (int j = 0; j < 3; j++) xoa(vet.get(j));
			if (++k < SO_HOI) moHoi();
			return true;
		}

		private void camCo() {
			c = Mau.nen(t, t.boss.position());
			double xa = (vongCung + vongGiao) / 2, g = t.rnd.nextDouble() * 360;
			int song = lucNo(SO_HOI - 1, bao, nhip) + DU_AM + 5;
			for (int j = 0; j < 3; j++) {
				con[j] = mauCo(l.p.nguyen("mau"), t.gan.size());
				cho[j] = choCo(g + 120 * j, xa);
				la[j] = Ve.mon(t.w, CO[j], cho[j].add(0, 1.6, 0), Ve.yaw(Mau.huong(cho[j], c)), 2.2);
				la[j].setCustomNameVisible(true);
				datTen(j);
				vatCo.get(j).add(t.vat(la[j], song));
				vatCo.get(j).add(t.vat(Ve.khoi(t.w, "polished_deepslate", cho[j], 0.7), song));
				int so = j;
				vatCo.get(j).add(VatCham.dat(t, cho[j], 1.3, 2.8, song, (p, luc, bam) -> {
					if (!bam) chem(p, so, luc); // bấm chuột phải luôn tính đủ lực, nhận thì đốn cờ quá dễ
				}));
			}
			Ve.am(t.w, c, SoundEvents.RAID_HORN, 3, 0.8);
		}

		/** Chỗ cắm cờ, dò quanh góc g cho khỏi nằm trong tường hay ngoài vực. */
		private Vec3 choCo(double g, double xa) {
			Vec3 dau = null;
			for (int j = 0; j < 9; j++) {
				Vec3 o = Ve.tren(t.w, c.add(Mau.xoayNgang(new Vec3(xa, 0, 0), g + (j % 2 == 0 ? 1 : -1) * (j + 1) / 2 * 12)));
				if (dau == null) dau = o;
				if (Math.abs(o.y - c.y) < 3 && Ve.dungDuoc(t.w, o)) return o;
			}
			return dau;
		}

		private void datTen(int j) {
			la[j].setCustomName(Chu.hien(TEN[j] + ": " + (int) Math.ceil(con[j] - 0.01) + " nhát", MAU[j]));
		}

		private void chem(ServerPlayer p, int j, double luc) {
			if (het || !co(dung, j) || con[j] <= 0.01 || !t.trongTran(p)) return;
			con[j] -= VatCham.nhat(luc);
			datTen(j);
			Ve.hat(t.w, ParticleTypes.CRIT, cho[j].add(0, 1.6, 0), 8, 0.4, 0.1);
			Ve.am(t.w, cho[j], SoundEvents.ARMOR_STAND_HIT, 1.2, 0.7);
		}

		/** Hạ các lá vừa hết nhát; làm ở nhịp chiêu, không làm trong sự kiện chém. */
		private void doCo() {
			for (int j = 0; j < 3; j++) {
				if (!co(dung, j) || con[j] > 0.01) continue;
				dung &= ~(1 << j);
				boolean trungHoi = k < SO_HOI - 1 && co(tap, j);
				tap &= ~(1 << j);
				xoa(vatCo.get(j));
				xoa(vet.get(j));
				Ve.hat(t.w, ParticleTypes.POOF, cho[j].add(0, 1.2, 0), 15, 0.4, 0.05);
				Ve.am(t.w, cho[j], SoundEvents.SHIELD_BREAK, 1.5, 0.6);
				if (trungHoi) matMau(0.01);
				if (dung != 0) noi(trungHoi ? "Đốn đúng lá đang phất, hồi này tắt!" : TEN[j] + " đổ, lối ấy hết đánh", ChatFormatting.GREEN);
			}
		}

		private void moHoi() {
			if (k < SO_HOI - 1) {
				chi = chon(dung, chi, t.rnd.nextInt(6));
				tap = chi < 0 ? 0 : 1 << chi;
				if (chi >= 0) noi(LOI[chi], ChatFormatting.YELLOW);
			} else {
				chi = -1;
				tap = dung;
				noi("Tổng tiến công! Đốn thêm cờ hoặc tìm chỗ hở", ChatFormatting.GOLD);
				Ve.am(t.w, c, SoundEvents.RAID_HORN, 3, 1.1);
			}
			h = Mau.xoayNgang(new Vec3(1, 0, 0), t.rnd.nextDouble() * 360);
			lech = (t.rnd.nextDouble() - 0.5) * CACH_KY;
			choVe = 0;
		}

		private void ve(int j) {
			if (!co(tap, j)) return;
			int song = lucNo(k, bao, nhip) - nay + 3;
			List<Entity> ds = vet.get(j);
			switch (j) {
				case CUNG -> {
					for (int i = 0; i < DOAN; i++) {
						Vec3 x = Mau.xoayNgang(new Vec3(1, 0, 0), 360.0 * i / DOAN);
						dai(ds, c.add(x.scale((vongCung + NGOAI) / 2)).add(0, 0.015 * (i % 2), 0), new Vec3(-x.z, 0, x.x), 2 * NGOAI * Math.tan(Math.PI / DOAN), NGOAI - vongCung, MAU[j], song);
					}
				}
				case KY -> {
					for (int i = -2; i <= 2; i++) {
						double ngang = lech + i * CACH_KY;
						dai(ds, c.add(vuong().scale(ngang)).add(0, 0.04, 0), h, 2 * Math.sqrt(Math.max(1, NGOAI * NGOAI - ngang * ngang)), rong * 2, MAU[j], song);
					}
				}
				default -> {
					for (int i = 0; i < 2; i++) dai(ds, c.add(0, 0.02 + 0.015 * i, 0), Mau.xoayNgang(new Vec3(1, 0, 0), 45 * i), vongGiao * 1.55, vongGiao * 1.55, MAU[j], song);
				}
			}
		}

		/** Véc tơ ngang vuông góc với hướng vệt, cùng chiều dương với trungKy. */
		private Vec3 vuong() {
			return new Vec3(-h.z, 0, h.x);
		}

		private void dai(List<Entity> ds, Vec3 giua, Vec3 huong, double dai, double ngang, int mau, int song) {
			ds.add(t.vatBao(Ve.dai(t.w, giua.subtract(huong.scale(dai / 2)), Ve.yaw(huong), dai, ngang, mau), song));
		}

		private void nhac(int conLai) {
			if (chi >= 0 && co(tap, chi)) {
				t.nhinVe(cho[chi]);
				if (conLai % 6 == 0) Ve.duong(t.w, Ve.bui(MAU[chi], 1.6), t.bung(), cho[chi].add(0, 2, 0), 0.8);
			}
			if (conLai % 5 == 0) {
				if (co(tap, CUNG)) Ve.vong(t.w, Ve.bui(MAU[CUNG], 1.6), c, vongCung);
				if (co(tap, GIAO)) Ve.vong(t.w, Ve.bui(MAU[GIAO], 1.6), c, vongGiao);
			}
			int dai = k == 0 ? bao : nhip;
			if (tap != 0 && conLai % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BASEDRUM, 1.6, 0.6 + 0.9 * (dai - conLai) / dai);
		}

		private void danh() {
			if (tap == 0) return;
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, l.he.tieng(), 1.6, 0.7);
			if (co(tap, CUNG)) {
				Ve.am(t.w, c, SoundEvents.ARROW_SHOOT, 2, 0.6);
				for (double x = vongCung + 1; x <= NGOAI; x += 2.5) Ve.vong(t.w, ParticleTypes.CRIT, c.add(0, 1.5, 0), x);
			}
			if (co(tap, GIAO)) {
				Ve.am(t.w, c, SoundEvents.TRIDENT_HIT_GROUND, 2, 0.6);
				for (double x = 1; x <= vongGiao; x += 1.4) Ve.vong(t.w, l.he.hat(), c.add(0, 0.6, 0), x);
			}
			if (co(tap, KY)) {
				Ve.am(t.w, c, SoundEvents.HORSE_GALLOP, 2, 0.7);
				for (int i = -2; i <= 2; i++) {
					double ngang = lech + i * CACH_KY, nua = Math.sqrt(Math.max(1, NGOAI * NGOAI - ngang * ngang));
					Vec3 g = c.add(vuong().scale(ngang)).add(0, 0.6, 0);
					Ve.duong(t.w, ParticleTypes.CLOUD, g.subtract(h.scale(nua)), g.add(h.scale(nua)), 1.3);
				}
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || Math.abs(p.getY() - c.y) > 5) continue;
				if (trung(tap, p.getX() - c.x, p.getZ() - c.z, vongCung, vongGiao, h.x, h.z, lech, rong)) l.trung(t, p);
			}
		}

		private void voTran() {
			dut();
			if (t.xong || t.boss == null || !t.boss.isAlive()) return;
			matMau(0.03);
			noi("Ba cờ đổ hết, trận vỡ rồi. Xông lên!", ChatFormatting.GREEN);
			t.pha(80, "Trận vỡ!", null);
		}

		private void matMau(double phan) {
			if (t.boss != null && t.boss.isAlive()) t.boss.setHealth((float) Math.max(1, t.boss.getHealth() - t.boss.getMaxHealth() * phan));
		}

		private void noi(String s, ChatFormatting mau) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, s, mau);
		}

		private void xoa(List<Entity> ds) {
			ds.forEach(t::boVat);
			ds.clear();
		}

		@Override
		public void dut() {
			het = true;
			vatCo.forEach(this::xoa);
			vet.forEach(this::xoa);
		}
	}
}
