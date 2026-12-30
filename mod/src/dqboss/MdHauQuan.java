package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Hậu quân: vài vật sáng rơi quanh boss, một cái bệ dựng ở phía khác. Chạm vào vật là cầm, bước vào bệ là nộp. Nộp đủ trước giờ thì boss khựng,
 * thiếu bao nhiêu phần thì cả sân ăn bấy nhiêu phần đòn. Boss đứng niệm suốt chiêu: tham đánh nó hay lo chạy vật là chuyện của người chơi.
 */
final class MdHauQuan implements MoDun {
	/** Bước tới gần chừng này là cầm; vào vòng chừng này là nộp. */
	static final double R_CAM = 1.2, R_BE = 1.6;
	static final double XA_BE = 6, XA_VAT = 8, XA_NHAT = 10;
	/** Quanh boss chia chừng này hướng để tìm chỗ đặt. Chỗ đặt gần boss hơn GAN thì bỏ. */
	static final int CHIA = 24;
	static final double GAN = 4;
	/** Vật rơi trong bấy nhiêu tick, chạm đất rồi mới cầm được. */
	static final int ROI = 20;
	/** Vừa vào sân hay vừa quay lại chưa được chừng này thì chưa kịp hiểu chuyện gì, không trúng. */
	static final int KIP_NHIN = 40;
	private static final int KHUNG = 40;
	private static final int SANG = 0xFFF3B0;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dien(t, l, Mau.bao(t, l.bao) + l.p.nguyen("han"));
	}

	private static final class Dien implements Chieu.Dien {
		final Tran t;
		final LuotChieu l;
		/** Tick hết giờ, tính cả phần báo. */
		final int het;
		final List<Entity> hinh = new ArrayList<>();
		/** Chỗ đứng được gần nhất của từng vật: người cầm ngã xuống vực hay dung nham thì vật về đây. */
		final List<Vec3> choTot = new ArrayList<>();
		final Map<UUID, Integer> thayTu = new HashMap<>();
		@Nullable Entity hinhBe;
		@Nullable Lo lo;
		Vec3 be = Vec3.ZERO;

		Dien(Tran t, LuotChieu l, int het) {
			this.t = t;
			this.l = l;
			this.het = het;
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) bay();
			Lo b = lo;
			if (b == null) return false; // sân chật tới mức không có chỗ đặt: bỏ chiêu, không phạt ai
			Map<UUID, ServerPlayer> ai = new HashMap<>();
			Map<UUID, double[]> cho = new HashMap<>();
			for (ServerPlayer p : t.gan) {
				if (!t.trongTran(p)) continue;
				ai.put(p.getUUID(), p);
				cho.put(p.getUUID(), new double[] {p.getX(), p.getY(), p.getZ()});
			}
			diemDanh(thayTu, ai.keySet(), i);
			if (i >= ROI) for (Viec v : b.buoc(cho)) xuLy(b, v, ai);
			ve(b, i, ai);
			if (b.nop == b.vat.size()) {
				don();
				Ve.am(t.w, be, SoundEvents.BEACON_ACTIVATE, 2, 1.4);
				Ve.hat(t.w, ParticleTypes.END_ROD, be.add(0, 1, 0), 30, 0.6, 0.12);
				t.choang(KHUNG, "Đủ vật rồi! " + t.loai.ten + " khựng lại, đánh đi!");
				return false;
			}
			if (i < het) {
				loi(b, i);
				return true;
			}
			no(b, i);
			return false;
		}

		/** Mọi vật là đồ trưng bày của trận: chiêu bị cắt thì gỡ hết. Chậm chân của người cầm tự hết sau chưa tới một giây. */
		@Override
		public void dut() {
			don();
		}

		private void don() {
			hinh.forEach(t::boVat);
			hinh.clear();
			if (hinhBe != null) t.boVat(hinhBe);
			hinhBe = null;
			lo = null;
		}

		private void bay() {
			int nguoi = Math.max(1, t.gan.size()), so = soVat(l.p.nguyen("so"), nguoi);
			Vec3 goc = Mau.nen(t, t.boss.position());
			int[] chon = chon(doXa(t, goc), so, nguoi == 1, t.rnd.nextInt(CHIA));
			if (chon == null) { // boss kẹt trong hốc hay sát vách: lấy giữa sân làm tâm
				goc = Mau.nen(t, t.nha);
				chon = chon(doXa(t, goc), so, nguoi == 1, t.rnd.nextInt(CHIA));
			}
			if (chon == null) return;
			be = di(t, goc, chon[0], XA_BE);
			Lo b = new Lo(be.x, be.y, be.z);
			int song = het + 200; // boss bị choáng giữa chừng thì chiêu dừng theo, vật phải còn đó khi nó tiếp tục; xong thì don() gỡ
			hinhBe = t.vatBao(Ve.khoi(t.w, l.he.khoi(), be, 0.8), song);
			for (int k = 1; k < chon.length; k++) {
				Vec3 c = di(t, goc, chon[k], nguoi == 1 ? XA_VAT : XA_VAT + t.rnd.nextDouble() * (XA_NHAT - XA_VAT));
				b.vat.add(new Vat(c.x, c.y, c.z));
				choTot.add(c);
				Entity e = Ve.mon(t.w, "nether_star", c.add(0, 9, 0), 0, 1.1);
				e.setGlowingTag(true); // viền sáng nhìn xuyên vách, đứng đâu cũng biết vật ở hướng nào
				hinh.add(t.vatBao(e, song));
				Ve.tranPhap(t, c, R_CAM, SANG, ROI + 2);
			}
			lo = b;
			Ve.am(t.w, be, SoundEvents.BEACON_POWER_SELECT, 2, 0.8);
		}

		private void xuLy(Lo b, Viec v, Map<UUID, ServerPlayer> ai) {
			Vat x = b.vat.get(v.vat());
			Vec3 c = new Vec3(x.x, x.y, x.z);
			switch (v.loai()) {
				case CAM -> {
					Ve.am(t.w, c, SoundEvents.ITEM_PICKUP, 1.4, 0.8);
					Ve.hat(t.w, ParticleTypes.END_ROD, c.add(0, 1, 0), 10, 0.3, 0.05);
					cham(ai.get(v.ai()));
				}
				case ROI -> {
					Vec3 d = Mau.nen(t, c);
					if (!Ve.dungDuoc(t.w, d)) d = choTot.get(v.vat());
					x.dat(d.x, d.y, d.z);
					Ve.am(t.w, d, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.6);
				}
				case NOP -> {
					t.boVat(hinh.get(v.vat()));
					Ve.am(t.w, be, SoundEvents.NOTE_BLOCK_BELL, 2, 0.9 + 0.25 * b.nop);
					Ve.hat(t.w, l.he.hat(), be.add(0, 1, 0), 16, 0.4, 0.05);
				}
			}
		}

		private void ve(Lo b, int i, Map<UUID, ServerPlayer> ai) {
			for (int k = 0; k < b.vat.size(); k++) {
				Vat x = b.vat.get(k);
				if (x.nop) continue;
				Entity e = hinh.get(k);
				ServerPlayer p = x.cam == null ? null : ai.get(x.cam);
				e.setYRot(i * 6 % 360);
				if (p != null) {
					e.setPos(p.getX(), p.getY() + p.getBbHeight() + 0.7, p.getZ());
					if (p.onGround() && Ve.dungDuoc(t.w, p.position())) choTot.set(k, p.position());
					if (i % 8 == 0) cham(p);
					if (i % 6 == 0) Ve.duong(t.w, Ve.bui(l.rgb, 1), p.position().add(0, 0.3, 0), be.add(0, 0.3, 0), 1.2); // vệt dẫn từ chân người cầm tới bệ
					continue;
				}
				e.setPos(x.x, x.y + 0.8 + (i < ROI ? 8.0 * (ROI - i) / ROI : 0.15 * Math.sin(i * 0.15)), x.z);
				if (i % 5 == 0) {
					Vec3 c = new Vec3(x.x, x.y, x.z);
					Ve.vong(t.w, Ve.bui(SANG, 1.3), c, R_CAM);
					cot(c, SANG, 4);
				}
			}
			if (i % 20 == 0) Ve.tranPhap(t, be, R_BE, l.rgb, 21);
			if (i % 5 == 0) {
				Ve.vong(t.w, Ve.bui(l.rgb, 1.6), be, R_BE);
				cot(be.add(0, 1, 0), l.rgb, 6);
			}
			int con = het - i;
			if (con > 0 && con <= 40 && con % 5 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 1.8), t.boss.position(), 1 + con * 0.25); // vòng khép về boss: sắp nổ
			if (con > 0 && con % (con <= 40 ? 5 : 20) == 0) Ve.am(t.w, t.boss.position(), SoundEvents.NOTE_BLOCK_BIT, 2, con <= 40 ? 1.8 - con * 0.02 : 0.7);
		}

		/** Cột hạt đứng để nhìn thấy từ xa. */
		private void cot(Vec3 c, int rgb, double cao) {
			Ve.duong(t.w, Ve.bui(rgb, 1.4), c.add(0, 0.6, 0), c.add(0, cao, 0), 0.8);
		}

		private static void cham(@Nullable ServerPlayer p) {
			if (p != null) p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 14, 0, true, false, false));
		}

		private void loi(Lo b, int i) {
			if (i < ROI || i % 10 != 0) return; // nhường chỗ cho tên chiêu lúc mới ra
			int con = het - i;
			String duoi = " " + b.nop + "/" + b.vat.size() + ", còn " + Math.ceilDiv(con, 20) + " giây";
			for (ServerPlayer p : t.gan) {
				boolean cam = b.dangCam(p.getUUID());
				Chu.nhanh(p, (cam ? "Bước vào bệ để nộp" : b.conRoi() ? "Nhặt vật sáng, mang về bệ" : "Che cho người cầm vật") + duoi,
					con <= 60 ? ChatFormatting.RED : cam ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
			}
		}

		private void no(Lo b, int i) {
			int tong = b.vat.size(), nop = b.nop;
			don();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, t.boss.position(), l.he.tieng(), 2, 0.6);
			for (double r = 2; r <= 10; r += 2) Ve.vong(t.w, l.he.hat(), t.boss.position(), r);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				double phan = phanDon(tong, nop, i - thayTu.getOrDefault(p.getUUID(), i));
				if (phan <= 0 || !t.trongTran(p)) continue;
				Chu.nhanh(p, "Thiếu " + (tong - nop) + " vật, cả sân trúng đòn!", ChatFormatting.RED);
				Ve.hat(t.w, l.he.hat(), p.position().add(0, 0.8, 0), 14, 0.4, 0.05);
				l.trung(t, p, phan);
			}
		}
	}

	// ---------- Tìm chỗ đặt ----------
	/** Đi bộ từ goc theo một trong CHIA hướng, dừng trước vách, mép vực, dung nham hay mép sân: chỗ trả về chắc chắn đi tới được từ goc. */
	private static Vec3 di(Tran t, Vec3 goc, int huong, double xa) {
		double g = Math.PI * 2 * huong / CHIA, dx = Math.cos(g), dz = Math.sin(g);
		Vec3 a = goc;
		for (double r = 0.5; r <= xa + 0.01; r += 0.5) {
			double x = goc.x + dx * r, z = goc.z + dz * r;
			if (Math.hypot(x - t.nha.x, z - t.nha.z) > t.banKinh() - 1) break;
			Vec3 c = new Vec3(x, Ve.san(t.w, x, a.y, z), z);
			if (Math.abs(c.y - a.y) > 1.2 || !Ve.dungDuoc(t.w, c)) break;
			a = c;
		}
		return a;
	}

	private static double[] doXa(Tran t, Vec3 goc) {
		double[] xa = new double[CHIA];
		for (int k = 0; k < CHIA; k++) {
			Vec3 c = di(t, goc, k, XA_NHAT);
			xa[k] = Math.round(Math.hypot(c.x - goc.x, c.z - goc.z) * 2) / 2.0;
		}
		return xa;
	}

	// ---------- Phần thuần số ----------
	/** Một mình thì chỉ một vật. */
	static int soVat(int so, int nguoi) {
		return nguoi <= 1 ? 1 : so;
	}

	/** Số ô lệch giữa hai hướng, đi đường ngắn. */
	static int lechO(int a, int b) {
		int d = Math.floorMod(a - b, CHIA);
		return Math.min(d, CHIA - d);
	}

	/**
	 * xa: từ tâm đi được bao xa theo từng hướng. Trả {hướng bệ, hướng vật 1, ...}; null khi không đủ chỗ. Bệ và vật cách nhau ít nhất 60 độ,
	 * vật với vật 30 độ. Đông người thì vật nằm phía bên kia boss so với bệ; một mình thì lệch 90 độ cho đường ngắn.
	 */
	static int @Nullable [] chon(double[] xa, int so, boolean motMinh, int lech) {
		int[] tot = null;
		double re = Double.MAX_VALUE;
		for (int n = 0; n < CHIA; n++) {
			int b = (n + lech) % CHIA;
			if (xa[b] < GAN) continue;
			int[] ra = new int[so + 1];
			ra[0] = b;
			double gia = 2 * Math.max(0, XA_BE - xa[b]);
			for (int k = 1; k <= so && ra != null; k++) {
				double muon = b + (motMinh ? 6 : 8 + (k - 0.5) * 8 / so), nhat = Double.MAX_VALUE;
				int o = -1;
				for (int s = 0; s < CHIA; s++) {
					if (xa[s] < GAN || lechO(s, b) < 4) continue;
					boolean sat = false;
					for (int j = 1; j < k; j++) sat |= lechO(s, ra[j]) < 2;
					double g = 2 * Math.max(0, XA_VAT - xa[s]) + Math.abs(Math.IEEEremainder(s - muon, CHIA));
					if (sat || g >= nhat) continue;
					nhat = g;
					o = s;
				}
				if (o < 0) ra = null;
				else {
					ra[k] = o;
					gia += nhat;
				}
			}
			if (ra != null && gia < re) {
				re = gia;
				tot = ra;
			}
		}
		return tot;
	}

	/** tu: ai có mặt liền mạch từ tick nào. Chết, gục hay ra khỏi sân rồi quay lại thì tính lại từ đầu. */
	static void diemDanh(Map<UUID, Integer> tu, Set<UUID> dangCo, int i) {
		tu.keySet().retainAll(dangCo);
		for (UUID u : dangCo) tu.putIfAbsent(u, i);
	}

	/** Phần đòn một người phải ăn lúc hết giờ: đúng bằng phần vật còn thiếu; vừa vào sân thì 0. */
	static double phanDon(int tong, int nop, int coMat) {
		return coMat < KIP_NHIN || tong <= 0 ? 0 : Math.clamp((double) (tong - nop) / tong, 0, 1);
	}

	static boolean cham(double dx, double dy, double dz, double r) {
		return Math.hypot(dx, dz) < r && Math.abs(dy) < 2.5;
	}

	enum Loai { CAM, ROI, NOP }

	record Viec(Loai loai, int vat, UUID ai) {}

	static final class Vat {
		double x, y, z;
		@Nullable UUID cam;
		boolean nop;

		Vat(double x, double y, double z) {
			dat(x, y, z);
		}

		void dat(double x, double y, double z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	/** Sổ của một lượt: vật nào ở đâu, ai cầm, nộp được mấy. Không đụng game. */
	static final class Lo {
		final List<Vat> vat = new ArrayList<>();
		final double x, y, z;
		int nop;

		Lo(double x, double y, double z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}

		boolean dangCam(UUID ai) {
			for (Vat v : vat) if (ai.equals(v.cam)) return true;
			return false;
		}

		/** Còn vật nằm trên sân chưa ai cầm. */
		boolean conRoi() {
			for (Vat v : vat) if (!v.nop && v.cam == null) return true;
			return false;
		}

		/** Một tick. cho: chỗ đứng của những người còn trong trận; người cầm vắng mặt (chết, gục, rời sân, thoát) thì vật nằm lại chỗ cuối của họ. */
		List<Viec> buoc(Map<UUID, double[]> cho) {
			List<Viec> ra = new ArrayList<>();
			for (int k = 0; k < vat.size(); k++) {
				Vat v = vat.get(k);
				if (v.nop || v.cam == null) continue;
				UUID ai = v.cam;
				double[] c = cho.get(ai);
				if (c == null) {
					v.cam = null;
					ra.add(new Viec(Loai.ROI, k, ai));
					continue;
				}
				v.dat(c[0], c[1], c[2]);
				if (!cham(c[0] - x, c[1] - y, c[2] - z, R_BE)) continue;
				v.nop = true;
				v.cam = null;
				nop++;
				ra.add(new Viec(Loai.NOP, k, ai));
			}
			for (int k = 0; k < vat.size(); k++) {
				Vat v = vat.get(k);
				if (v.nop || v.cam != null) continue;
				double gan = Double.MAX_VALUE;
				for (var e : cho.entrySet()) {
					double[] c = e.getValue();
					double d = Math.hypot(c[0] - v.x, c[2] - v.z);
					if (d >= gan || !cham(c[0] - v.x, c[1] - v.y, c[2] - v.z, R_CAM) || dangCam(e.getKey())) continue; // mỗi người một vật
					gan = d;
					v.cam = e.getKey();
				}
				if (v.cam != null) ra.add(new Viec(Loai.CAM, k, v.cam));
			}
			return ra;
		}
	}
}
