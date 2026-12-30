package dqboss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chuông Nuốt Hồn, chiêu ký tên của Vạn Hồn Chung. Mỗi hồi chuông đánh cùng lúc ba khúc: đĩa đỏ sát tâm, vành lam ở rìa, tia vàng xẻ ngang.
 * Hồn lính trôi dần về chuông; lại gần thì hồn bám theo đèn của người chơi, dẫn vào nấm mộ nào thì khúc cùng màu tắt hẳn.
 * Chuông nuốt hồn thứ nhất thì thêm vòng gọi tên dưới chân từng người, hồn thứ hai thì các mộ còn trống cũng nổ, từ hồn thứ ba mỗi hồn làm chuông nặng tay hơn.
 * Đi nhanh quá thì hồn tuột đèn; người giỏi dẫn hai hồn một lượt. Lấp đủ ba mộ: chuông câm, nó rơi xuống đất ngay.
 */
final class MdKyNetherVanHonChung implements MoDun {
	static final int DO = 0, LAM = 1, VANG = 2, SO_MO = 3;
	static final double XA_MO = 7, XA_HON = 12, NUA_TIA = 0.9, DAI_TIA = 17, VONG_TEN = 1.7, VONG_MO = 1.8;
	/** Hồn tự trôi, hồn theo đèn (chậm hơn người đi bộ một chút), tầm bắt đèn, tầm tuột đèn, tầm vào mộ, tầm chuông nuốt; mỗi tick hoặc khối. */
	static final double TROI = 0.075, THEO = 0.2, BAT = 2.8, TUOT = 4.5, VAO_MO = 1.7, NUOT = 1.6;
	/** Vòng gọi tên khoá chỗ khi còn chừng này tick nữa chuông điểm. */
	static final int KHOA_TEN = 26;
	static final int TOI_DA = 280, KET = 16, HOI_NHIEU_NHAT = 5, CACH_HON = 18;
	private static final int[] MAU = {0xE5484D, 0x4FA3FF, 0xFFC83D};
	private static final String[] KHOI = {"red_concrete", "light_blue_concrete", "yellow_concrete"};
	private static final String[] TEN = {"đĩa ĐỎ", "vành LAM", "tia VÀNG"};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dang(t, l);
	}

	// ---------- Phần tính ----------
	static int soHoi(int bao, int nhip) {
		return Math.max(1, Math.min(HOI_NHIEU_NHAT, (TOI_DA - bao - KET) / nhip));
	}

	static int soHon(int nguoi) {
		return Math.min(6, 3 + Math.max(1, nguoi));
	}

	/** Một khúc có trúng chỗ lệch tâm (dx, dz) không. goc: hướng tia đầu (radian); 0,3 là nửa thân người. Tia chỉ dài đúng bằng vệt đã kẻ. */
	static boolean trungKhuc(int khuc, double dx, double dz, double trong, double ngoai, int soTia, double goc) {
		double xa = Math.hypot(dx, dz);
		if (khuc == DO) return xa < trong + 0.3;
		if (khuc == LAM) return xa > ngoai - 0.3;
		for (int i = 0; i < soTia; i++) {
			double g = goc + Math.PI * 2 * i / soTia;
			double doc = dx * Math.cos(g) + dz * Math.sin(g);
			if (doc > 0 && doc < DAI_TIA && Math.abs(dx * Math.sin(g) - dz * Math.cos(g)) < NUA_TIA + 0.3) return true;
		}
		return false;
	}

	/** Cả hồi chuông: khúc nào mộ đã lấp thì thôi; vong là các vòng thêm {x, z, bán kính} tính từ tâm, vòng của mộ có thêm số mộ ở cuối. */
	static boolean trungHoi(boolean[] lap, List<double[]> vong, double dx, double dz, double trong, double ngoai, int soTia, double goc) {
		for (int k = 0; k < SO_MO; k++) if (!lap[k] && trungKhuc(k, dx, dz, trong, ngoai, soTia, goc)) return true;
		for (double[] v : vong) if (conVong(lap, v) && Math.hypot(dx - v[0], dz - v[1]) < v[2] + 0.3) return true;
		return false;
	}

	/** Mộ vừa lấp thì vòng nổ của nó tắt ngay, kẻo người dẫn hồn tới nơi lại ăn đòn tại mộ. */
	static boolean conVong(boolean[] lap, double[] v) {
		return v.length < 4 || !lap[(int) v[3]];
	}

	static double nang(int nuot) {
		return 0.8 + 0.1 * Math.max(0, nuot - 2);
	}

	/** Đi một bước tới (tx, tz), dừng khi còn cách giu. */
	static double[] buoc(double x, double z, double tx, double tz, double toc, double giu) {
		double dx = tx - x, dz = tz - z, xa = Math.hypot(dx, dz), di = Math.min(toc, xa - giu);
		return di <= 0 ? new double[] {x, z} : new double[] {x + dx / xa * di, z + dz / xa * di};
	}

	/** Người cầm đèn của một hồn: đang theo ai thì giữ tới khi tuột, không thì người gần nhất trong tầm mà chưa dẫn đủ hai hồn. -1 là không ai. */
	static int chonDen(double x, double z, int cu, double[][] nguoi, int[] dangDan) {
		if (cu >= 0 && cu < nguoi.length && nguoi[cu] != null && Math.hypot(nguoi[cu][0] - x, nguoi[cu][1] - z) <= TUOT) return cu;
		int ra = -1;
		double gan = BAT;
		for (int i = 0; i < nguoi.length; i++) {
			if (nguoi[i] == null || dangDan[i] >= 2) continue;
			double xa = Math.hypot(nguoi[i][0] - x, nguoi[i][1] - z);
			if (xa <= gan) {
				gan = xa;
				ra = i;
			}
		}
		return ra;
	}

	static double gocMo(double goc0, int i) {
		return goc0 + Math.PI * 2 * i / SO_MO;
	}

	/** Hồn hiện xen giữa các mộ, lần lượt ở các phía khác nhau. */
	static double gocHon(double goc0, int i) {
		return gocMo(goc0, i) + Math.PI / 3 + (i >= SO_MO ? 0.35 : 0);
	}

	static String loi(int hoi, int soHoi, boolean[] lap, int nuot) {
		List<String> ds = new ArrayList<>();
		for (int k = 0; k < SO_MO; k++) if (!lap[k]) ds.add(TEN[k]);
		if (nuot >= 1) ds.add("vòng dưới chân");
		if (nuot >= 2) ds.add("mộ trống");
		return "Hồi " + hoi + "/" + soHoi + ", tránh: " + String.join(", ", ds);
	}

	// ---------- Một lượt chiêu ----------
	private static final class Hon {
		double x, z;
		@Nullable UUID den;
		final @Nullable Entity hinh;

		Hon(double x, double z, @Nullable Entity hinh) {
			this.x = x;
			this.z = z;
			this.hinh = hinh;
		}
	}

	private static final class Dang implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final double trong, ngoai;
		private final int soTia, nhip, bao, soHoi;
		private final boolean[] lap = new boolean[SO_MO];
		private final Vec3[] mo = new Vec3[SO_MO];
		private final Entity[] nap = new Entity[SO_MO];
		private final List<Entity> vat = new ArrayList<>(), vetDo = new ArrayList<>(), vetVang = new ArrayList<>(), vetVong = new ArrayList<>();
		private final List<List<Entity>> vetMo = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		/** Người đã ở trong sân từ đầu hồi chuông: ai vào giữa chừng thì chưa kịp thấy báo, hồi ấy không trúng. */
		private final Set<UUID> thay = new HashSet<>();
		private final List<Hon> hon = new ArrayList<>();
		private final List<double[]> vong = new ArrayList<>();
		private Vec3 c = Vec3.ZERO;
		private double goc0, goc;
		private int soHon, daHien, soLap, nuot, ketTu = -1;

		Dang(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			trong = l.p.so("trong");
			ngoai = l.p.so("ngoai");
			soTia = l.p.nguyen("so_tia");
			nhip = l.p.nguyen("nhip");
			bao = Mau.bao(t, l.bao);
			soHoi = soHoi(bao, nhip);
		}

		private boolean conTran() {
			return !t.xong && t.boss != null;
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) moDau();
			if (t.loai.kieu == LoaiBoss.Kieu.BAY) t.luot(c.add(0, 6 + Math.sin(i * 0.15) * 0.4, 0), 0.9); // nó treo giữa sân, đung đưa như quả chuông
			veSan(i);
			if (ketTu >= 0) return ket(i - ketTu);
			if (daHien < soHon && i >= bao / 2 + CACH_HON * daHien) hienHon();
			dichHon(i);
			if (soLap == SO_MO) {
				boVet();
				ketTu = i + 1;
				return true;
			}
			if (i < bao) return true;
			int k = (i - bao) / nhip, j = (i - bao) % nhip;
			hoi(k, j);
			if (!conTran()) return false;
			if (j == nhip - 1 && k + 1 >= soHoi) ketTu = i + 1;
			return true;
		}

		private void moDau() {
			c = Mau.nen(t, t.nha);
			if (!Ve.dungDuoc(t.w, c)) c = Mau.nen(t, t.boss.position());
			if (!Ve.dungDuoc(t.w, c) && !t.gan.isEmpty()) c = Mau.nen(t, t.gan.getFirst().position()); // nó treo cao quá thì tâm lơ lửng, không ai với tới hồn: lấy sàn chỗ người chơi
			soHon = soHon(t.gan.size());
			int nhat = -1;
			for (int thu = 0; thu < 12; thu++) { // xoay vài hướng, lấy hướng nhiều mộ đứng được nhất
				double g = t.rnd.nextDouble() * Math.PI * 2;
				int dung = 0;
				for (int n = 0; n < SO_MO; n++) if (Ve.dungDuoc(t.w, cho(gocMo(g, n), XA_MO))) dung++;
				if (dung <= nhat) continue;
				nhat = dung;
				goc0 = g;
				if (dung == SO_MO) break;
			}
			for (int n = 0; n < SO_MO; n++) {
				mo[n] = cho(gocMo(goc0, n), XA_MO);
				vat.add(t.vatBao(Ve.khoi(t.w, "bone_block", mo[n].add(0, -0.4, 0), 1.3), TOI_DA + 40));
				nap[n] = t.vatBao(Ve.khoi(t.w, KHOI[n], mo[n].add(0, 0.9, 0), 0.7), TOI_DA + 40);
				vat.add(nap[n]);
			}
			Ve.am(t.w, c, SoundEvents.GHAST_WARN, 3, 0.5);
			for (ServerPlayer p : t.gan) nhac(p, "Lại gần hồn để soi đèn, dẫn về mộ: lấp mộ màu nào, khúc màu ấy tắt");
		}

		private Vec3 cho(double g, double xa) {
			return Mau.nen(t, c.add(Math.cos(g) * xa, 0, Math.sin(g) * xa));
		}

		private void veSan(int i) {
			if (i % 6 == 0) for (int n = 0; n < SO_MO; n++) {
				if (lap[n]) Ve.hat(t.w, ParticleTypes.SOUL, mo[n].add(0, 1.2, 0), 1, 0.2, 0.01);
				else Ve.vong(t.w, Ve.bui(MAU[n], 1.4), mo[n], VAO_MO);
			}
			if (i % 5 == 0) Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, c, c.add(0, 5, 0), 1); // chỗ chuông nuốt hồn
		}

		// ---------- Hồn ----------
		private void hienHon() {
			Vec3 o = cho(gocHon(goc0, daHien++), XA_HON);
			hon.add(new Hon(o.x, o.z, t.vatBao(Ve.mon(t.w, "soul_lantern", o.add(0, 1.2, 0), 0, 1.1), TOI_DA + 40)));
			vat.add(t.vatBao(Ve.mon(t.w, "skeleton_skull", o.add(0, 0.3, 0), 0, 1), 40)); // xác lính vừa ngã, hồn bốc lên từ đó
			Ve.am(t.w, o, SoundEvents.SKELETON_DEATH, 2, 0.7);
			Ve.am(t.w, o, SoundEvents.SOUL_ESCAPE, 3, 0.7);
			Ve.hat(t.w, ParticleTypes.SOUL, o.add(0, 1, 0), 12, 0.3, 0.05);
		}

		private void dichHon(int i) {
			if (hon.isEmpty()) return;
			List<ServerPlayer> gan = t.gan;
			double[][] cho = new double[gan.size()][];
			int[] dan = new int[gan.size()];
			for (int n = 0; n < cho.length; n++) {
				ServerPlayer p = gan.get(n);
				if (t.trongTran(p) && Math.abs(p.getY() - c.y) < 6) cho[n] = new double[] {p.getX(), p.getZ()};
				for (Hon h : hon) if (p.getUUID().equals(h.den)) dan[n]++;
			}
			for (Hon h : List.copyOf(hon)) {
				int cu = -1;
				for (int n = 0; n < cho.length; n++) if (gan.get(n).getUUID().equals(h.den)) cu = n;
				int den = chonDen(h.x, h.z, cu, cho, dan);
				if (den != cu) {
					if (cu >= 0) {
						dan[cu]--;
						if (cho[cu] != null) nhac(gan.get(cu), "Đi nhanh quá, hồn tuột khỏi đèn rồi!");
					}
					if (den >= 0) {
						dan[den]++;
						Ve.am(t.w, gan.get(den).position(), SoundEvents.ALLAY_ITEM_TAKEN, 1.2, 0.8);
					}
				}
				h.den = den >= 0 ? gan.get(den).getUUID() : null;
				double[] b = den >= 0 ? buoc(h.x, h.z, cho[den][0], cho[den][1], THEO, 1.2) : buoc(h.x, h.z, c.x, c.z, TROI, 0);
				h.x = b[0];
				h.z = b[1];
				double y = Ve.san(t.w, h.x, c.y, h.z) + 1.2;
				if (h.hinh != null) h.hinh.setPos(h.x, y, h.z);
				if (i % 4 == 0) {
					Vec3 o = new Vec3(h.x, y, h.z);
					Ve.hat(t.w, ParticleTypes.SOUL, o, 1, 0.1, 0.01);
					if (den >= 0) Ve.duong(t.w, Ve.bui(l.rgb, 0.9), o, gan.get(den).position().add(0, 1.2, 0), 0.6);
				}
				xetHon(h);
			}
		}

		private void xetHon(Hon h) {
			for (int n = 0; n < SO_MO; n++) {
				if (lap[n] || h.den == null || Math.hypot(h.x - mo[n].x, h.z - mo[n].z) > VAO_MO) continue;
				lap[n] = true;
				soLap++;
				t.boVat(nap[n]);
				vat.remove(nap[n]);
				go(h);
				Ve.am(t.w, mo[n], SoundEvents.NOTE_BLOCK_BELL, 2.5, 0.6 + 0.3 * soLap);
				Ve.hat(t.w, ParticleTypes.SOUL_FIRE_FLAME, mo[n].add(0, 1, 0), 24, 0.4, 0.05);
				for (ServerPlayer p : t.gan) nhac(p, "Mộ đã lấp, chuông mất " + TEN[n] + ". Còn " + (SO_MO - soLap) + " mộ");
				return;
			}
			if (h.den != null || Math.hypot(h.x - c.x, h.z - c.z) > NUOT) return;
			go(h);
			nuot++;
			Ve.am(t.w, c, SoundEvents.GHAST_SCREAM, 2, 0.6);
			Ve.duong(t.w, ParticleTypes.SOUL, c.add(0, 1, 0), t.bung(), 0.6);
			for (ServerPlayer p : t.gan) nhac(p, nuot == 1 ? "Chuông nuốt một hồn: từ nay nó gọi tên, đừng đứng lại trong vòng dưới chân"
				: nuot == 2 ? "Chuông nuốt hai hồn: mộ còn trống cũng nổ theo chuông" : "Chuông nuốt thêm hồn, tiếng nó nặng hơn");
		}

		private void go(Hon h) {
			hon.remove(h);
			if (h.hinh != null) t.boVat(h.hinh);
		}

		// ---------- Hồi chuông ----------
		private void hoi(int k, int j) {
			if (j == 0) {
				vong.clear();
				thay.clear();
				for (ServerPlayer p : t.gan) if (t.trongTran(p)) thay.add(p.getUUID());
				goc = t.rnd.nextDouble() * Math.PI * 2;
				for (ServerPlayer p : t.gan) nhac(p, loi(k + 1, soHoi, lap, nuot));
				Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 2, 0.5);
				if (!lap[DO]) dia(vetDo, c, trong, MAU[DO], nhip);
				if (!lap[VANG]) for (int n = 0; n < soTia; n++) {
					double g = goc + Math.PI * 2 * n / soTia;
					vetVang.add(t.vatBao(Ve.dai(t.w, c, Ve.yaw(new Vec3(Math.cos(g), 0, Math.sin(g))), DAI_TIA, NUA_TIA * 2, MAU[VANG]), nhip));
				}
			}
			if (j == nhip - KHOA_TEN) khoaVong();
			if (lap[DO]) bo(vetDo); // mộ vừa lấp giữa hồi: khúc ấy tắt hình ngay
			if (lap[VANG]) bo(vetVang);
			for (int n = 0; n < SO_MO; n++) if (lap[n]) bo(vetMo.get(n));
			if (j % 4 == 0) {
				if (!lap[DO]) Ve.vong(t.w, Ve.bui(MAU[DO], 1.5), c, trong);
				if (!lap[LAM]) {
					Ve.vong(t.w, Ve.bui(MAU[LAM], 1.8), c, ngoai);
					Ve.vong(t.w, Ve.bui(MAU[LAM], 1.2), c, ngoai + 6.0 * (nhip - j) / nhip);
					for (ServerPlayer p : t.gan) if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) > ngoai + 6) Ve.vong(t.w, Ve.bui(MAU[LAM], 1.4), p.position(), 1); // đứng xa không thấy vành thì thấy vòng lam dưới chân: vẫn đang ở trong vùng nổ
				}
				for (double[] v : vong) if (conVong(lap, v)) Ve.vong(t.w, Ve.bui(l.rgb, 1.3), Mau.nen(t, c.add(v[0], 0, v[1])), v[2]);
			}
			if (j % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 0.6 + 1.0 * j / nhip);
			if (j == nhip - 1) diem(k);
		}

		/** Hai khúc chuông học được nhờ nuốt hồn: gọi tên từng người, và nổ các mộ còn trống. */
		private void khoaVong() {
			if (nuot >= 1) for (ServerPlayer p : t.gan) if (vong.size() < 6 && t.trongTran(p)) vong.add(new double[] {p.getX() - c.x, p.getZ() - c.z, VONG_TEN});
			if (nuot >= 2) for (int n = 0; n < SO_MO; n++) if (!lap[n]) vong.add(new double[] {mo[n].x - c.x, mo[n].z - c.z, VONG_MO, n});
			for (double[] v : vong) dia(v.length < 4 ? vetVong : vetMo.get((int) v[3]), Mau.nen(t, c.add(v[0], 0, v[1])), v[2], l.rgb, KHOA_TEN);
		}

		/** Đĩa màu như Ve.tranPhap nhưng giữ lại vật để gỡ được khi mộ bị lấp hay chiêu bị cắt. */
		private void dia(List<Entity> vao, Vec3 o, double r, int rgb, int song) {
			double canh = r * 1.55;
			for (int n = 0; n < 2; n++) {
				Vec3 h = Vec3.directionFromRotation(0, 45 * n);
				vao.add(t.vatBao(Ve.dai(t.w, o.add(h.scale(-canh / 2)).add(0, 0.015 * n, 0), 45 * n, canh, canh, rgb), song));
			}
		}

		private void diem(int k) {
			boVet();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 3, 0.6);
			Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 3, 0.7);
			Ve.am(t.w, c, l.he.tieng(), 1.4, 0.7);
			if (!lap[DO]) for (double r = 1; r < trong; r += 1.5) Ve.vong(t.w, l.he.hat(), c, r);
			if (!lap[LAM]) for (double r = ngoai + 0.5; r < ngoai + 6; r += 2) Ve.vong(t.w, l.he.hat(), c, r);
			if (!lap[VANG]) for (int n = 0; n < soTia; n++) {
				double g = goc + Math.PI * 2 * n / soTia;
				Ve.duong(t.w, ParticleTypes.SOUL_FIRE_FLAME, c.add(0, 0.8, 0), c.add(Math.cos(g) * DAI_TIA, 0.8, Math.sin(g) * DAI_TIA), 1);
			}
			for (double[] v : vong) if (conVong(lap, v)) Ve.hat(t.w, l.he.hat(), Mau.nen(t, c.add(v[0], 0.4, v[1])), 16, 0.7, 0.05);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran()) return;
				if (!t.trongTran(p) || !thay.contains(p.getUUID()) || Math.abs(p.getY() - c.y) > 5) continue;
				if (trungHoi(lap, vong, p.getX() - c.x, p.getZ() - c.z, trong, ngoai, soTia, goc)) l.trung(t, p, nang(nuot) * (k + 1 == soHoi ? 1.25 : 1));
			}
			vong.clear();
		}

		private void boVet() {
			bo(vetDo);
			bo(vetVang);
			bo(vetVong);
			vetMo.forEach(this::bo);
		}

		private void bo(List<Entity> ds) {
			ds.forEach(t::boVat);
			ds.clear();
		}

		// ---------- Kết ----------
		private boolean ket(int k) {
			if (k == 0) {
				Ve.am(t.w, c, soLap == SO_MO ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.GHAST_AMBIENT, 3, 0.6);
				if (soLap == SO_MO) for (Vec3 m : mo) Ve.duong(t.w, ParticleTypes.SOUL, m.add(0, 1, 0), t.bung(), 0.8);
			}
			if (k < KET - 1) return true;
			don();
			if (soLap == SO_MO) t.choang(110, "Ba mộ đều yên, chuông câm! Nó rơi xuống đất, xông vào!");
			else if (soLap == SO_MO - 1) t.choang(50, "Chuông chỉ còn một khúc, nó sà xuống lấy hơi!");
			return false;
		}

		private void don() {
			boVet();
			vat.forEach(t::boVat);
			vat.clear();
			for (Hon h : List.copyOf(hon)) go(h);
		}

		@Override
		public void dut() {
			don();
		}
	}

	private static void nhac(ServerPlayer p, String chu) {
		p.sendOverlayMessage(Component.literal(chu).withStyle(ChatFormatting.BOLD, ChatFormatting.AQUA));
	}
}
