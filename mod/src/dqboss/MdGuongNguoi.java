package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoublePredicate;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Gương người: mỗi người (tối đa 4) có một cái bóng ở phía bên kia tâm sân, chép đúng từng bước của mình. Cạnh bóng có một vòng nguy hiểm;
 * hết giờ mà bóng còn trong vòng của nó thì chủ bóng ăn đòn. Đầu lượt có luồng kéo người (nên kéo cả bóng) về phía vòng: đứng yên thì trúng,
 * đi ngược lại thì thoát. Tham số keo = 0 thì bỏ luồng kéo.
 */
final class MdGuongNguoi implements MoDun {
	static final int NGUOI_NHIEU_NHAT = 4;
	/** Tâm vòng cách chỗ bóng xuất hiện chừng này khối: lớn hơn bán kính to nhất (3,5) nên lúc đầu bóng luôn ở ngoài. */
	static final double CACH = 4;
	/** Bóng không đứng xa tâm sân hơn chừng này, kẻo người chơi không nhìn ra bóng của mình. */
	static final double XA_TAM = 24;
	/** Người đứng ngay tâm sân thì bóng vẫn cách tâm chừng này, kẻo bóng trùm lên chính mặt họ. */
	static final double GAN_TAM = 3;
	/** Luồng kéo chỉ có trong phần đầu này của lượt; phần sau dành cho người chơi sửa. */
	static final double PHAN_KEO = 0.4;
	static final int NHIP_KEO = 4;
	private static final int[] MAU = {0xFFC83D, 0x4FC3F7, 0xF06EAA, 0x7ED957};
	private static final String[] LEN = {"yellow_concrete", "light_blue_concrete", "pink_concrete", "lime_concrete"};
	private static final String[] TEN = {"vàng", "xanh lam", "hồng", "xanh lục"};
	/** Bóng là ba khối chồng nhau: chân, thân, đầu. */
	private static final double[] CAO = {0, 0.55, 1.25}, CO = {0.5, 0.65, 0.5};

	/** Một người và cái bóng của họ. */
	private static final class Bong {
		final ServerPlayer p;
		final int so;
		final List<Entity> hinh = new ArrayList<>();
		final List<Entity> nenVong = new ArrayList<>();
		/** Chỗ người đứng ở nhịp trước, chỗ bóng, tâm vòng, hướng từ bóng tới vòng. */
		Vec3 truoc, cho, vong, huong;
		/** Nhịp kéo vừa rồi có thật sự kéo không, để lời nhắc nói đúng. */
		boolean dangKeo;

		Bong(ServerPlayer p, int so) {
			this.p = p;
			this.so = so;
			truoc = p.position();
		}

		boolean trongVong(double r) {
			return trung(cho.x - vong.x, cho.z - vong.z, r);
		}
	}

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		double r = l.p.so("ban_kinh"), keo = l.p.so("keo");
		int lau = l.p.nguyen("lau"), bao = Mau.bao(t, l.bao), het = bao + lau;
		List<Bong> ds = new ArrayList<>();
		return new Chieu.Dien() {
			@Override
			public boolean tick(int i) {
				if (i == 0) for (ServerPlayer p : chon(t)) ds.add(moBong(t, p, ds.size(), r, het));
				for (Bong b : List.copyOf(ds)) if (!t.trongTran(b.p)) { // chết, gục, thoát, sang chiều khác: bóng tan theo, không ai ăn đòn thay
					go(t, b);
					ds.remove(b);
				}
				if (ds.isEmpty()) return false;
				if (i >= het) {
					no(t, l, List.copyOf(ds), r);
					dut();
					return false;
				}
				for (Bong b : ds) {
					if (i >= bao) {
						chep(t, b);
						if ((i - bao) % NHIP_KEO == 0) b.dangKeo = keo(t, b, i - bao, lau, keo);
					} else b.truoc = b.p.position();
					ve(t, b, i, bao, het, r);
				}
				return true;
			}

			@Override
			public void dut() {
				for (Bong b : ds) go(t, b);
				ds.clear();
			}
		};
	}

	// ---------- Phần đụng game ----------
	/** Người đang bị nhắm luôn có bóng, các suất còn lại bốc ngẫu nhiên. */
	private static List<ServerPlayer> chon(Tran t) {
		List<ServerPlayer> con = new ArrayList<>(t.gan), ra = new ArrayList<>();
		if (t.muc != null && con.remove(t.muc)) ra.add(t.muc);
		while (ra.size() < NGUOI_NHIEU_NHAT && !con.isEmpty()) ra.add(con.remove(t.rnd.nextInt(con.size())));
		return ra;
	}

	private static Bong moBong(Tran t, ServerPlayer p, int so, double r, int song) {
		Bong b = new Bong(p, so);
		b.cho = choBong(t, p.position());
		Vec3 san = Mau.nen(t, p.position());
		double dau = t.rnd.nextDouble() * 360;
		// ưu tiên hướng mà cả vòng lẫn đường người bị kéo đều có sàn; rồi tới hướng chỉ cần vòng có sàn
		double g = chonGoc(dau, x -> vongDuoc(t, b.cho, huong(x)) && duongDuoc(t, san, huong(x)));
		if (Double.isNaN(g)) g = chonGoc(dau, x -> vongDuoc(t, b.cho, huong(x)));
		b.huong = huong(Double.isNaN(g) ? dau : g);
		b.vong = Mau.nen(t, b.cho.add(b.huong.scale(CACH)));
		for (int k = 0; k < CAO.length; k++) b.hinh.add(t.vatBao(Ve.khoi(t.w, k == 1 ? "black_concrete" : LEN[so], b.cho.add(0, CAO[k], 0), CO[k]), song + 2));
		// hai ô vuông lệch 45 độ như Ve.tranPhap, nhưng giữ lại để gỡ được lúc chiêu bị cắt
		double canh = r * 1.55;
		for (int k = 0; k < 2; k++) {
			float yaw = 45 * k;
			b.nenVong.add(t.vatBao(Ve.dai(t.w, b.vong.subtract(Vec3.directionFromRotation(0, yaw).scale(canh / 2)).add(0, 0.015 * k, 0), yaw, canh, canh, MAU[so]), song + 2));
		}
		return b;
	}

	/** Đối xứng qua tâm sân; chỗ ấy là tường hay vực thì lùi dần về tâm. */
	private static Vec3 choBong(Tran t, Vec3 p) {
		for (double ti = 1; ti > 0.2; ti -= 0.25) {
			double[] o = doiXung(t.nha.x, t.nha.z, p.x, p.z, ti);
			Vec3 c = Mau.nen(t, new Vec3(o[0], t.nha.y, o[1]));
			if (Ve.dungDuoc(t.w, c)) return c;
		}
		double[] o = doiXung(t.nha.x, t.nha.z, p.x, p.z, 1);
		return Mau.nen(t, new Vec3(o[0], t.nha.y, o[1]));
	}

	private static boolean vongDuoc(Tran t, Vec3 bong, Vec3 h) {
		Vec3 c = Mau.nen(t, bong.add(h.scale(CACH)));
		return Math.abs(c.y - bong.y) < 2 && Ve.dungDuoc(t.w, c);
	}

	/** Cả quãng người bị kéo đi đều có sàn, không bậc cao, không đâm vào boss. */
	private static boolean duongDuoc(Tran t, Vec3 a, Vec3 h) {
		Vec3 truoc = a;
		for (int k = 1; k <= CACH + 1; k++) {
			Vec3 c = Mau.nen(t, new Vec3(a.x + h.x * k, truoc.y, a.z + h.z * k));
			if (!buocDuoc(t, truoc, c)) return false;
			truoc = c;
		}
		return true;
	}

	private static boolean buocDuoc(Tran t, Vec3 a, Vec3 c) {
		return buocVua(c.y - a.y) && Ve.dungDuoc(t.w, c) && Math.hypot(c.x - t.boss.getX(), c.z - t.boss.getZ()) > t.boss.getBbWidth() / 2 + 0.4;
	}

	/** Bóng đi đúng véc tơ bước của chủ, chỉ độ cao là bám theo sàn dưới chân bóng. */
	private static void chep(Tran t, Bong b) {
		Vec3 nay = b.p.position();
		b.cho = Mau.nen(t, buoc(b.cho, b.truoc, nay));
		b.truoc = nay;
		for (int k = 0; k < b.hinh.size(); k++) b.hinh.get(k).setPos(b.cho.x, b.cho.y + CAO[k], b.cho.z);
	}

	/** Trả true nếu nhịp này có kéo. */
	private static boolean keo(Tran t, Bong b, int k, int lau, double luc) {
		if (luc <= 0 || !conKeo(k, lau, conLai(b.vong.x - b.cho.x, b.vong.z - b.cho.z, b.huong.x, b.huong.z))) return false;
		Vec3 dang = b.p.getKnownMovement(), truoc = Mau.nen(t, b.p.position());
		double xa = nhinXa(conLai(dang.x, dang.z, b.huong.x, b.huong.z));
		for (double d = 0; d < xa; d += 1.5) { // trước mặt là vực, tường, dung nham hay chính boss thì thôi
			Vec3 c = Mau.nen(t, truoc.add(b.huong.scale(1.5)));
			if (!buocDuoc(t, truoc, c)) return false;
			truoc = c;
		}
		Tran.day(b.p, new Vec3(dang.x * 0.5 + b.huong.x * luc, b.p.onGround() ? 0.06 : dang.y, dang.z * 0.5 + b.huong.z * luc));
		return true;
	}

	private static void ve(Tran t, Bong b, int i, int bao, int het, double r) {
		int mau = MAU[b.so];
		Vec3 nguoi = b.p.position();
		if (i % 4 == 0) {
			Vec3 a = nguoi.add(0, 1, 0), c = b.cho.add(0, 1, 0);
			Ve.duong(t.w, Ve.bui(mau, 0.7), a, c, Math.max(0.7, a.distanceTo(c) / 24)); // tối đa chừng 25 hạt mỗi dây
			Ve.vong(t.w, Ve.bui(mau, 1.4), b.vong, r);
			int con = het - i;
			if (con <= 30) Ve.vong(t.w, Ve.bui(0xFFFFFF, 1.2), b.vong, r * con / 30); // vòng trắng khép vào tâm: sắp nổ
			if (i < bao) Ve.hat(t.w, Ve.bui(mau, 1.2), b.cho.add(0, 2.1, 0), 3, 0.2, 0);
		}
		if (i == 12) b.p.sendOverlayMessage(Chu.hien("Bóng " + TEN[b.so] + " là của bạn, nó chép từng bước: đừng để nó vào vòng " + TEN[b.so], mau));
		if (i < bao) {
			if (i % 6 == 0) Ve.am(t.w, nguoi, SoundEvents.NOTE_BLOCK_BIT, 0.9, 0.6 + 0.8 * i / bao);
			return;
		}
		if (i == bao) Ve.am(t.w, nguoi, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6, 0.8);
		if ((i - bao) % 10 == 0) {
			boolean trong = b.trongVong(r);
			String loi = trong ? "Bóng đang TRONG vòng " + TEN[b.so] + ", bước cho nó ra ngoài!" : b.dangKeo ? "Bóng bị kéo về vòng " + TEN[b.so] + ", đi ngược lại!" : "Bóng đã ở ngoài vòng " + TEN[b.so] + ", giữ nguyên thế";
			Chu.nhanh(b.p, loi, trong ? ChatFormatting.RED : b.dangKeo ? ChatFormatting.GOLD : ChatFormatting.GREEN);
			Ve.am(t.w, nguoi, SoundEvents.NOTE_BLOCK_BIT, trong ? 1.1 : 0.5, trong ? 0.6 + 1.2 * (i - bao) / (het - bao) : 0.6);
		}
	}

	private static void no(Tran t, LuotChieu l, List<Bong> ds, double r) {
		t.tqVung();
		t.vungTay();
		for (Bong b : ds) {
			Ve.hat(t.w, l.he.hat(), b.vong.add(0, 0.4, 0), (int) (r * 14), r * 0.4, 0.5, r * 0.4, 0.05);
			Ve.am(t.w, b.vong, l.he.tieng(), 1.2, 0.9);
			if (!b.trongVong(r)) continue;
			Vec3 c = b.p.position();
			Ve.duong(t.w, l.he.hat(), b.cho.add(0, 1, 0), c.add(0, 1, 0), Math.max(0.7, b.cho.distanceTo(c) / 24)); // đòn chạy theo dây về chủ
			Ve.am(t.w, c, l.he.tieng(), 1, 1.2);
			l.trung(t, b.p);
			if (t.xong || t.boss == null) return; // boss chết vì gai giáp ngay trong đòn này: trận đã tự dọn
		}
	}

	private static void go(Tran t, Bong b) {
		b.hinh.forEach(t::boVat);
		b.nenVong.forEach(t::boVat);
		b.hinh.clear();
		b.nenVong.clear();
	}

	private static Vec3 huong(double doGoc) {
		return new Vec3(Mth.cos(Math.toRadians(doGoc)), 0, Mth.sin(Math.toRadians(doGoc)));
	}

	// ---------- Phép tính thuần ----------
	/** Điểm đối xứng của (px, pz) qua tâm, cách tâm từ GAN_TAM tới XA_TAM; ti dưới 1 thì lùi về phía tâm. */
	static double[] doiXung(double tamX, double tamZ, double px, double pz, double ti) {
		double dx = px - tamX, dz = pz - tamZ, xa = Math.hypot(dx, dz);
		if (xa < 1e-3) return new double[] {tamX - GAN_TAM * ti, tamZ}; // đúng tâm: không có phía đối diện, lấy phía tây
		double k = ti * Math.clamp(xa, GAN_TAM, XA_TAM) / xa;
		return new double[] {tamX - dx * k, tamZ - dz * k};
	}

	/** Chỗ mới của bóng khi chủ đi từ truoc tới nay: cùng véc tơ, không lật. */
	static Vec3 buoc(Vec3 bong, Vec3 truoc, Vec3 nay) {
		return new Vec3(bong.x + nay.x - truoc.x, bong.y, bong.z + nay.z - truoc.z);
	}

	/** dx, dz: từ tâm vòng tới bóng. */
	static boolean trung(double dx, double dz, double r) {
		return Math.hypot(dx, dz) < r;
	}

	/** Quãng bóng còn phải đi dọc theo hướng kéo (hx, hz) mới ngang tâm vòng; âm là đã đi quá. */
	static double conLai(double dx, double dz, double hx, double hz) {
		return dx * hx + dz * hz;
	}

	/** k: số tick từ lúc bóng bắt đầu chép. Bóng gần tới tâm vòng, hoặc hết phần đầu lượt, thì thôi kéo. */
	static boolean conKeo(int k, int lau, double conLai) {
		return k < lau * PHAN_KEO && conLai > 0.5;
	}

	/** Chênh độ cao mà luồng kéo đưa người qua được: lên nửa khối (cao hơn là khựng lại), xuống một khối. */
	static boolean buocVua(double len) {
		return len < 0.6 && len > -1.3;
	}

	/** Phải nhìn trước bao xa, biết người đang trôi theo hướng kéo nhanh chừng nào: trên băng trôi nhanh và lâu dừng nên nhìn xa hơn. */
	static double nhinXa(double toc) {
		return Math.clamp(1.5 + (toc - 0.2) * 15, 1.5, 4.5);
	}

	/** Thử tám hướng đều nhau từ góc dau (độ), trả góc đầu tiên dùng được; không có thì NaN. */
	static double chonGoc(double dau, DoublePredicate duoc) {
		for (int i = 0; i < 8; i++) if (duoc.test(dau + i * 45)) return dau + i * 45;
		return Double.NaN;
	}
}
