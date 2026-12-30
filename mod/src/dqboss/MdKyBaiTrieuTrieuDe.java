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
 * Ba con triều, chiêu ký tên của Cổ Triều Đế. Sân chia ba vành quanh boss: lòng, giữa, bờ. Mỗi mực nước mở một vành (trắng), khoá một vành (đỏ),
 * vành còn lại ướt nửa đòn (màu nước). Hai cái cống cho người chơi hạ hoặc nâng mực một nấc mỗi con triều, nên có thể chạy theo nước hoặc bắt nước
 * chạy theo mình. Con triều cuối luôn báo mực giữa: xả cạn thì boss mắc cạn, dâng đầy thì chỉ còn một vành nguy hiểm.
 */
final class MdKyBaiTrieuTrieuDe implements MoDun {
	/** Cống kẹt trong bấy nhiêu tick trước lúc sóng đánh, đủ để cả đội đi sang vành liền kề khi có người vừa đổi mực. */
	static final int KHOA_CONG = 28;
	static final int SO_TRIEU = 3, DU_AM = 16;
	/** Dải ngoài bờ vẫn bị sóng xô, để bỏ chạy khỏi sân không phải là cách né. */
	static final double RIA = 8;
	private static final double MEP = 0.4, CAO = 10;
	private static final int[] DOAN = {0, 10, 14};
	private static final int TRANG = 0xFFFFFF, DO = 0xE53935;
	private static final String[] LOI = {"Nước CẠN: vào lòng sân", "Nước LƯNG: đứng vành giữa", "Nước ĐẦY: ra bờ ngoài"};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	// ---------- Phần tính ----------
	/** Ba bán kính của lòng, giữa, bờ. Lòng nới theo thân boss để còn chỗ đứng bên trong. */
	static double[] vanh(double rong, double nuaThan) {
		double r = Math.clamp(nuaThan + 2.2, rong, 6);
		return new double[] {r, r + rong, r + 2 * rong};
	}

	/** Vành bị khoá ở mực m; mỗi vành được mở đúng một mực và bị khoá đúng một mực. */
	static int khoa(int m) {
		return (m + 2) % 3;
	}

	/** Phần sát thương ở cách tâm xa khối khi mực nước là m. diu: con triều cuối đã được dâng đầy, chỉ vành khoá còn đánh. Mép vành mở lệch về phía người chơi. */
	static double phan(double xa, int m, double[] r, boolean diu) {
		if (xa > r[2] + RIA) return 0;
		double tu = m == 0 ? 0 : r[m - 1];
		if (xa >= tu - MEP && xa <= r[m] + MEP) return 0;
		int o = xa <= r[0] ? 0 : xa <= r[1] ? 1 : xa <= r[2] ? 2 : 3;
		return o == khoa(m) ? 1 : diu ? 0 : 0.5;
	}

	/** Mực sau khi quay cống một nấc: huong -1 xả, 1 dâng. */
	static int doi(int m, int huong) {
		return Math.clamp(m + huong, 0, 2);
	}

	/** Mực báo của ba con triều: con thứ hai luôn khác con đầu, con cuối luôn ở giữa để người chơi được chọn hướng. */
	static int[] keHoach(int a, boolean b) {
		int dau = Math.floorMod(a, 3);
		return new int[] {dau, dau == 1 ? (b ? 0 : 2) : 2 - dau, 1};
	}

	static int lucNo(int k, int bao, int nhip) {
		return bao + k * nhip;
	}

	static boolean quayDuoc(int con, boolean daQuay) {
		return !daQuay && con >= KHOA_CONG;
	}

	/** Phần máu boss mất khi mắc cạn: mỗi lần đội xả nước trong lượt chiêu là 1 %. */
	static double matMau(int soXa) {
		return 0.01 * Math.clamp(soXa, 0, SO_TRIEU);
	}

	// ---------- Phần diễn ----------
	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip;
		private final int[] ke;
		private final double[] r;
		private final List<List<Entity>> san = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		private final List<Entity> cong = new ArrayList<>();
		private final Entity[] phao = new Entity[2];
		private final Vec3[] choPhao = new Vec3[2];
		private Vec3 c = Vec3.ZERO;
		private int k, muc, nay, soXa;
		private int choVe;
		private boolean daQuay, het;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			ke = keHoach(t.rnd.nextInt(3), t.rnd.nextBoolean());
			muc = ke[0];
			r = vanh(l.p.so("rong"), t.boss.getBbWidth() / 2);
		}

		@Override
		public boolean tick(int i) {
			nay = i;
			if (i == 0) mo();
			if (k >= SO_TRIEU) {
				if (i < lucNo(SO_TRIEU - 1, bao, nhip) + DU_AM) return true;
				dut();
				return false;
			}
			if (choVe < 3) ve(choVe++);
			int con = lucNo(k, bao, nhip) - i;
			if (con > 0) {
				nhac(con);
				return true;
			}
			danh();
			if (het) return false; // gai giáp phản đòn vừa hạ boss hay đẩy nó sang giai đoạn mới ngay trong lúc sóng đánh
			if (k == SO_TRIEU - 1 && daQuay && muc == 0) {
				macCan();
				return false;
			}
			if (++k < SO_TRIEU) {
				muc = ke[k];
				daQuay = false;
				choVe = 0;
				doiPhao();
				if (k == SO_TRIEU - 1) {
					noi("Triều cuối! Xả cạn cho nó mắc cạn, hoặc dâng đầy cho dễ đứng", ChatFormatting.GOLD);
					Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 3, 0.6);
				} else noi(LOI[muc], ChatFormatting.AQUA);
			} else xoaSan();
			return true;
		}

		private void mo() {
			Vec3 b = t.boss.position();
			boolean boi = t.loai.kieu == LoaiBoss.Kieu.BOI;
			c = Mau.nen(t, b);
			if (boi && t.muc != null) c = new Vec3(b.x, Ve.san(t.w, b.x, t.muc.getY(), b.z), b.z); // vẽ ngang tầm người chơi, không phải ngang tầm boss đang bơi
			double g = t.rnd.nextDouble() * 360;
			int song = lucNo(SO_TRIEU - 1, bao, nhip) + DU_AM + 5;
			for (int j = 0; j < 2; j++) {
				int huong = j == 0 ? -1 : 1;
				Vec3 o = choCong(g + 180 * j, boi);
				Entity e = Ve.khoi(t.w, j == 0 ? "sponge" : "sea_lantern", o, 1.1);
				e.setCustomName(Chu.hien(j == 0 ? "Gõ để XẢ nước" : "Gõ để DÂNG nước", ChatFormatting.WHITE));
				e.setCustomNameVisible(true);
				cong.add(t.vat(e, song));
				choPhao[j] = o;
				phao[j] = t.vat(Ve.khoi(t.w, "prismarine_bricks", o.add(0, 1.3 + 0.5 * muc, 0), 0.4), song);
				cong.add(phao[j]);
				cong.add(VatCham.dat(t, o, 1.5, 2, song, (p, luc, bam) -> quay(p, huong)));
			}
			noi(LOI[muc], ChatFormatting.AQUA);
			Ve.am(t.w, c, SoundEvents.ELDER_GUARDIAN_CURSE, 1.5, 0.7);
		}

		/** Chỗ đặt cống ở vành giữa, dò quanh góc g cho khỏi nằm trong tường. */
		private Vec3 choCong(double g, boolean boi) {
			double xa = (r[0] + r[1]) / 2;
			Vec3 dau = null;
			for (int j = 0; j < 12; j++) {
				Vec3 o = c.add(Mau.xoayNgang(new Vec3(xa, 0, 0), g + (j % 2 == 0 ? 1 : -1) * (j + 1) / 2 * 14));
				if (!boi) o = Ve.tren(t.w, o);
				if (dau == null) dau = o;
				boolean trong = !Ve.ran(t.w, o.x, o.y + 0.5, o.z) && !Ve.ran(t.w, o.x, o.y + 1.5, o.z);
				if (trong && Math.abs(o.y - c.y) < 3 && (boi || Ve.dungDuoc(t.w, o))) return o;
			}
			return dau;
		}

		private void quay(ServerPlayer p, int huong) {
			if (het || k >= SO_TRIEU || !t.trongTran(p)) return;
			if (!quayDuoc(lucNo(k, bao, nhip) - nay, daQuay)) {
				Chu.nhanh(p, daQuay ? "Con triều này đã có người chỉnh" : "Cống kẹt vì sóng sắp tới", ChatFormatting.GRAY);
				return;
			}
			int moi = doi(muc, huong);
			if (moi == muc) {
				Chu.nhanh(p, huong < 0 ? "Nước đã cạn hết mức" : "Nước đã đầy hết mức", ChatFormatting.GRAY);
				return;
			}
			muc = moi;
			daQuay = true;
			if (huong < 0) soXa++;
			choVe = 0;
			doiPhao();
			Ve.am(t.w, p.position(), SoundEvents.IRON_TRAPDOOR_OPEN, 1.6, 0.6);
			noi(LOI[muc], ChatFormatting.GREEN);
		}

		private boolean diu() {
			return k == SO_TRIEU - 1 && daQuay && muc == 2;
		}

		private void doiPhao() {
			for (int j = 0; j < 2; j++) if (phao[j] != null) phao[j].setPos(choPhao[j].x, choPhao[j].y + 1.3 + 0.5 * muc, choPhao[j].z);
		}

		/** Tô lại một vành: màu lấy thẳng từ hàm tính trúng nên hình không bao giờ nói khác đòn. */
		private void ve(int o) {
			List<Entity> ds = san.get(o);
			ds.forEach(t::boVat);
			ds.clear();
			double trong = o == 0 ? 0 : r[o - 1];
			double p = phan((trong + r[o]) / 2, muc, r, diu());
			int mau = p == 0 ? TRANG : p == 1 ? DO : l.rgb, song = lucNo(k, bao, nhip) - nay + 3;
			if (o == 0) {
				double canh = r[0] * 1.55;
				for (int j = 0; j < 2; j++) them(ds, c.add(0, 0.015 * j, 0), Mau.xoayNgang(new Vec3(1, 0, 0), 45 * j), canh, canh, mau, song);
				return;
			}
			int n = DOAN[o];
			for (int j = 0; j < n; j++) {
				Vec3 h = Mau.xoayNgang(new Vec3(1, 0, 0), 360.0 * j / n);
				them(ds, c.add(h.scale((trong + r[o]) / 2)).add(0, 0.015 * (j % 2), 0), new Vec3(-h.z, 0, h.x), 2 * r[o] * Math.tan(Math.PI / n), r[o] - trong, mau, song);
			}
		}

		private void them(List<Entity> ds, Vec3 giua, Vec3 h, double dai, double rong, int mau, int song) {
			ds.add(t.vatBao(Ve.dai(t.w, giua.subtract(h.scale(dai / 2)), Ve.yaw(h), dai, rong, mau), song));
		}

		private void nhac(int con) {
			if (con % 4 == 0) {
				Ve.vong(t.w, Ve.bui(TRANG, 1.5), c, r[muc]);
				if (muc > 0) Ve.vong(t.w, Ve.bui(TRANG, 1.5), c, r[muc - 1]);
			}
			if (con % 8 == 0) Ve.vong(t.w, Ve.bui(l.rgb, 2), c, r[2] + RIA);
			int dai = k == 0 ? bao : nhip;
			if (con % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.6 + 1.1 * (dai - con) / dai);
			if (con == KHOA_CONG) Ve.am(t.w, c, SoundEvents.IRON_TRAPDOOR_CLOSE, 2, 0.5);
			if (k == SO_TRIEU - 1 && !daQuay && con == KHOA_CONG) noi(LOI[muc], ChatFormatting.AQUA);
		}

		private void danh() {
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, l.he.tieng(), 2, 0.6);
			Ve.am(t.w, c, SoundEvents.GENERIC_SPLASH, 1.6, 0.5);
			boolean diu = diu();
			for (double x = 1.5; x <= r[2] + RIA; x += 2.5) {
				double p = phan(x, muc, r, diu);
				if (p > 0) Ve.vong(t.w, p == 1 ? ParticleTypes.CLOUD : l.he.hat(), c.add(0, p == 1 ? 1 : 0.4, 0), x);
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!t.trongTran(p) || Math.abs(p.getY() - c.y) > CAO) continue;
				double phan = phan(Math.hypot(p.getX() - c.x, p.getZ() - c.z), muc, r, diu);
				if (phan > 0) l.trung(t, p, phan);
			}
		}

		private void macCan() {
			dut();
			if (t.xong || t.boss == null || !t.boss.isAlive()) return;
			t.boss.setHealth((float) Math.max(1, t.boss.getHealth() - t.boss.getMaxHealth() * matMau(soXa)));
			Ve.hat(t.w, ParticleTypes.CLOUD, t.bung(), 30, 1.5, 0.05);
			noi("Nước rút sạch, nó mắc cạn rồi. Đánh đi!", ChatFormatting.GREEN);
			t.pha(60, "Mắc cạn!", null);
		}

		private void noi(String s, ChatFormatting mau) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, s, mau);
		}

		private void xoaSan() {
			for (List<Entity> ds : san) {
				ds.forEach(t::boVat);
				ds.clear();
			}
		}

		@Override
		public void dut() {
			het = true;
			xoaSan();
			cong.forEach(t::boVat);
			cong.clear();
		}
	}
}
