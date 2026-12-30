package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

/**
 * Giờ Tận, chiêu ký tên của Lão Chuông Câm. Chuông treo giữa sân, quanh nó ba vòng. Lão gõ mấy tiếng thì chỉ vòng thứ mấy (đếm từ chuông ra) là yên.
 * Hồi đầu gõ thật thà; từ hồi hai lão vung dùi đủ ba lần nhưng có nhát câm, chỉ tiếng vang mới tính; hồi cuối gõ liền hai lượt rồi nổ hai lần theo thứ tự ấy.
 * Người chơi cũng gõ được chuông: gõ đúng số tiếng thì cướp luôn lượt nổ và dội vào lão, gõ quá tay thì chuông đứt nhịp, đành chạy. Đứng gõ là đứng ở
 * vòng một, nên đếm sai lúc cần vòng ba thì trả giá. Cướp từ hai lượt trở lên: lão bị dư âm của chính mình làm choáng.
 */
final class MdKySanChuongChuongCuoi implements MoDun {
	/** Bốn lượt nổ; hai lượt cuối gõ liền nhau. */
	static final int SO_LUOT = 4;
	/** Mỗi lượt có ba nhịp dùi, cách nhau NHIP_GO tick. NGHI: quãng im giữa hai lượt gõ liền. LANG: nổ xong im bấy nhiêu tick mới gõ lượt sau, kẻo tiếng nổ lấp mất nhát đầu. */
	static final int NHIP_GO = 8, DAI_GO = 3 * NHIP_GO, NGHI = 12, LANG = 8, KET = 6;
	/** Hai nhát sát nhau quá thì tính một (hai người cùng gõ). Ngắn thôi: dài hơn thì bấm lia lịa tới lúc nổ vẫn chưa kịp quá tay. Im đủ YEN tick thì coi như gõ xong. */
	static final int CACH_NHAT = 3, YEN = 10;
	/** Nới về phía người chơi ở hai mép vòng yên; rộng hơn thì đứng trên vạch là né được cả hai vòng. */
	static final double MEP = 0.15;
	/** Ai từng tới gần chuông chừng TAM khối thì chiêu mới tính, và phải có đủ DU tick để đi bộ từ đó vào vòng một; sân rộng 48 khối nên người ở xa không tài nào chạy kịp. */
	static final double TAM = 16;
	static final int DU = 60;
	/** Lão đang đánh nhau cách giữa sân quá chừng này thì chuông hiện ngay chỗ lão. */
	static final double GAN_GIUA = 10;
	private static final int SO_MOC = 3, LUC_NHAC = 14;
	private static final double CAO_CHUONG = 1.9;
	private static final int[] MAU = {0x80DEEA, 0xFFF59D, 0xB39DDB};
	private static final int VANG = 0xFFD54F, CAM = 0xFF8A50, XAM = 0x757575;
	private static final String[] SO = {"không", "một", "hai", "ba"};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	// ---------- Phần tính ----------
	/** Tick lão bắt đầu gõ lượt k. */
	static int lucGo(int k, int bao, int nhip) {
		int mot = DAI_GO + nhip + LANG;
		return bao + Math.min(k, 2) * mot + (k == 3 ? DAI_GO + NGHI : 0);
	}

	/** Từ tick này người chơi gõ lại được cho lượt k, còn đúng nhip tick nữa thì nổ. */
	static int lucMo(int k, int bao, int nhip) {
		return switch (k) {
			case 2 -> lucGo(3, bao, nhip) + DAI_GO;
			case 3 -> lucNo(2, bao, nhip);
			default -> lucGo(k, bao, nhip) + DAI_GO;
		};
	}

	static int lucNo(int k, int bao, int nhip) {
		return lucMo(k, bao, nhip) + nhip;
	}

	static int tong(int bao, int nhip) {
		return lucNo(SO_LUOT - 1, bao, nhip) + KET;
	}

	/** Người cách chuông xa khối có trúng không khi lão gõ so tiếng: chỉ vòng thứ so, mỗi vòng dày rong khối, là yên. */
	static boolean trung(double xa, double rong, int so) {
		return xa < (so - 1) * rong - MEP || xa > so * rong + MEP;
	}

	/** Người tới gần chuông từ tick thay có bị tính ở lượt nổ tại tick no không; null là chưa từng tới gần. */
	static boolean tinh(@Nullable Integer thay, int no) {
		return thay != null && no - thay >= DU;
	}

	/** Chuông treo cách giữa sân bao xa, về phía lão: giữa sân nếu lão ở gần đó, không thì chỗ lão, miễn ba vòng còn nằm trọn trong sân. */
	static double choTreo(double laoXa, double banKinh, double rong) {
		return laoXa <= GAN_GIUA ? 0 : Math.max(0, Math.min(laoXa, banKinh - 3 * rong));
	}

	/** Đang đứng vòng thứ mấy; 4 là ngoài cả ba vòng. */
	static int vong(double xa, double rong) {
		return Math.min(4, 1 + (int) (xa / rong));
	}

	/** Nhịp dùi nào vang, dạng bit. Chưa có nhát câm thì vang liền từ nhịp đầu; có thì boc chọn một trong các cách xếp. */
	static int nhipVang(int so, boolean coCam, int boc) {
		if (!coCam || so >= 3) return (1 << so) - 1;
		int o = Math.floorMod(boc, 3);
		return so == 1 ? 1 << o : 7 & ~(1 << o);
	}

	/** Số tiếng của bốn lượt; hai lượt liền nhau không bao giờ trùng, nên đứng lì một vòng là trúng. */
	static int[] boc(int a, int b, int c, int d) {
		int[] ra = {1 + Math.floorMod(a, 3), 0, 0, 0}, x = {a, b, c, d};
		for (int k = 1; k < SO_LUOT; k++) ra[k] = 1 + (ra[k - 1] + Math.floorMod(x[k], 2)) % 3;
		return ra;
	}

	static int tickChoang(int cuop) {
		return cuop < 2 ? 0 : 20 + 20 * cuop;
	}

	/** Sổ đếm nhát người chơi gõ vào chuông trong một lượt. */
	static final class SoGo {
		int can, da, cuoi;
		boolean qua, xong;

		void moi(int can) {
			this.can = can;
			da = cuoi = 0;
			qua = xong = false;
		}

		/** Trả false khi nhát này không tính: chuông còn đang văng, hoặc lượt đã ngã ngũ. */
		boolean go(int nay) {
			if (qua || xong || da > 0 && nay - cuoi < CACH_NHAT) return false;
			cuoi = nay;
			qua = ++da > can;
			return true;
		}

		/** Gõ đúng số rồi để chuông im: cướp được lượt. het: sắp nổ, không đợi im nữa. Chỉ trả true một lần. */
		boolean chot(int nay, boolean het) {
			if (xong || qua || da != can || !het && nay - cuoi < YEN) return false;
			xong = true;
			return true;
		}
	}

	/** Boss mất một phần máu tối đa, không chết vì việc này; người đã có tên trong sổ công thì được ghi thêm. */
	static void matMau(Tran t, double phan, @Nullable ServerPlayer ai) {
		if (t.xong || t.boss == null || !t.boss.isAlive()) return;
		float cu = t.boss.getHealth(), moi = Math.min(cu, Math.max(1, (float) (cu - t.boss.getMaxHealth() * phan)));
		t.boss.setHealth(moi);
		if (ai != null) t.gop.computeIfPresent(ai.getUUID(), (u, st) -> st + cu - moi);
	}

	static boolean conTran(Tran t) {
		return !t.xong && t.boss != null && t.boss.isAlive();
	}

	// ---------- Phần diễn ----------
	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip;
		private final double rong, mauBoss;
		private final int[] so, vang = new int[SO_LUOT];
		private final SoGo go = new SoGo();
		private final List<Entity> vat = new ArrayList<>(), chuong = new ArrayList<>();
		/** Tick đầu tiên mỗi người tới gần chuông; gục, chết hay rời trận thì quên. */
		private final Map<UUID, Integer> thay = new HashMap<>();
		private final Set<UUID> vuaTrung = new HashSet<>();
		private Vec3 c = Vec3.ZERO;
		private int nay, k, cuop, rung = -99;
		private boolean het;
		private @Nullable ServerPlayer tay;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			rong = l.p.so("rong");
			mauBoss = l.p.so("mau_boss");
			so = boc(t.rnd.nextInt(3), t.rnd.nextInt(2), t.rnd.nextInt(2), t.rnd.nextInt(2));
			for (int i = 0; i < SO_LUOT; i++) vang[i] = nhipVang(so[i], i > 0, t.rnd.nextInt(3));
		}

		@Override
		public boolean tick(int i) {
			nay = i;
			if (het || !conTran(t)) return false;
			if (i == 0) treoChuong();
			else if (i <= SO_MOC * 3) camMoc(i - 1);
			theoNguoi(i);
			if (i == LUC_NHAC) noi("Đếm tiếng chuông: mấy tiếng thì vào vòng thứ mấy, tính từ chuông ra", ChatFormatting.GOLD);
			veSan(i);
			for (int h = 0; h < SO_LUOT; h++) {
				int j = i - lucGo(h, bao, nhip);
				if (j >= 0 && j < DAI_GO) laoGo(h, j);
			}
			if (k < SO_LUOT) {
				int mo = lucMo(k, bao, nhip), no = mo + nhip;
				if (i == mo) moCua();
				if (i >= mo && !go.xong) {
					if (go.chot(i, i >= no)) cuopLuot();
					else if (i < no) demGio(no - i);
				}
				if (i >= no) {
					if (!go.xong) no();
					if (!conTran(t)) return false;
					if (++k < SO_LUOT && lucMo(k, bao, nhip) == i) moCua();
				}
			}
			return i < tong(bao, nhip) || ket();
		}

		private void treoChuong() {
			Vec3 lao = t.boss.position().subtract(t.nha).horizontal();
			double xa = lao.length();
			c = Mau.nen(t, xa < 0.1 ? t.nha : t.nha.add(lao.scale(choTreo(xa, t.banKinh(), rong) / xa)).add(0, xa <= GAN_GIUA ? 0 : t.boss.getY() - t.nha.y, 0));
			if (!Ve.dungDuoc(t.w, c)) c = Mau.nen(t, t.boss.position());
			int song = tong(bao, nhip) + 100;
			// chuông trưng bày là hình phẳng: hai tấm bắt chéo thì nhìn phía nào cũng ra quả chuông
			for (int n = 0; n < 2; n++) chuong.add(t.vatBao(Ve.mon(t.w, "bell", c.add(0, CAO_CHUONG, 0), 90 * n, 3), song));
			vat.addAll(chuong);
			vat.add(VatCham.dat(t, c, 2.2, 3.4, song, (p, luc, bam) -> nguoiGo(p)));
			if (Math.hypot(t.boss.getX() - c.x, t.boss.getZ() - c.z) < 3.5) luiRa();
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 3, 0.5);
		}

		private void theoNguoi(int i) {
			Set<UUID> con = new HashSet<>();
			for (ServerPlayer p : t.gan) {
				con.add(p.getUUID());
				if (Math.hypot(p.getX() - c.x, p.getZ() - c.z) <= TAM) thay.putIfAbsent(p.getUUID(), i);
			}
			thay.keySet().retainAll(con);
		}

		/** Lão đứng trùm lên chuông thì không ai gõ được: bước ra giữa vòng hai. */
		private void luiRa() {
			double g = t.rnd.nextDouble() * 360;
			for (int n = 0; n < 8; n++) {
				Vec3 o = Mau.nen(t, c.add(Mau.xoayNgang(new Vec3(rong * 1.4, 0, 0), g + 45 * n)));
				if (Math.abs(o.y - c.y) > 2 || !Ve.dungDuoc(t.w, o) || !t.trong(o)) continue;
				t.dich(o);
				return;
			}
		}

		/** Mốc của từng vòng: vòng thứ mấy thì mỗi cụm có bấy nhiêu chuông nhỏ. Mỗi tick một cụm. */
		private void camMoc(int n) {
			int v = 1 + n / SO_MOC;
			Vec3 h = Mau.xoayNgang(new Vec3(1, 0, 0), 60 + 120 * (n % SO_MOC)), ngang = new Vec3(-h.z, 0, h.x);
			for (int i = 0; i < v; i++) {
				Vec3 o = Mau.nen(t, c.add(h.scale((v - 0.5) * rong)).add(ngang.scale((i - (v - 1) / 2.0) * 0.8)));
				vat.add(t.vatBao(Ve.mon(t.w, "bell", o.add(0, 0.6, 0), Ve.yaw(h), 0.8), tong(bao, nhip) + 100));
			}
		}

		private void veSan(int i) {
			int j = i - rung;
			if (j < 14 && i % 2 == 0) for (int n = 0; n < chuong.size(); n++) chuong.get(n).setYRot((float) (90 * n + 24 * Math.sin(j * 1.1) * (14 - j) / 14));
			if (i % 6 == 0) for (int v = 1; v <= 3; v++) Ve.vong(t.w, Ve.bui(MAU[v - 1], 1.6), c, v * rong);
		}

		// ---------- Lão gõ ----------
		private void laoGo(int h, int j) {
			int o = j / NHIP_GO, trong = j % NHIP_GO;
			boolean keu = (vang[h] >> o & 1) != 0;
			int mau = h == 3 ? CAM : VANG;
			if (j == 0) {
				t.nhinVe(c);
				if (h == 3) noi("... lượt hai!", ChatFormatting.RED);
			}
			if ((h == 1 || h == 2) && (j == 0 || j == 2 * NHIP_GO)) // người vừa trúng đòn thì báo sau, để họ kịp đọc vì sao trúng
				for (ServerPlayer p : t.gan) if (vuaTrung.contains(p.getUUID()) == (j > 0))
					Chu.nhanh(p, h == 1 ? "Coi chừng dùi câm: chỉ tiếng vang mới tính!" : "Hồi cuối gõ liền hai lượt, nhớ cả hai số!", ChatFormatting.GOLD);
			if (trong == 0 && (keu || h > 0)) {
				t.vungTay();
				if (keu) {
					rung = nay;
					Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 3, h == 3 ? 0.9 : 0.6);
					Ve.duong(t.w, Ve.bui(mau, 1.6), t.bung(), c.add(0, CAO_CHUONG, 0), 0.6);
				} else { // nhát câm: thấy tay vung, thấy khói xám, không có tiếng và không có sóng vàng
					Ve.duong(t.w, Ve.bui(XAM, 1), t.bung(), c.add(0, CAO_CHUONG, 0), 1);
					Ve.hat(t.w, ParticleTypes.SMOKE, c.add(0, CAO_CHUONG, 0), 8, 0.4, 0.01);
				}
			}
			if (keu && trong % 2 == 0) Ve.vong(t.w, Ve.bui(mau, 2.2), c.add(0, 0.9, 0), 1.6 + trong * 1.2); // mỗi tiếng một vòng sóng, người tắt tiếng vẫn đếm được
		}

		private void moCua() {
			go.moi(so[k]);
			tay = null;
			switch (k) {
				case 0 -> noi("Lão gõ " + SO[so[0]] + " tiếng: chạy vào vòng " + SO[so[0]] + ", hoặc gõ trả chuông đúng " + SO[so[0]] + " nhát!", ChatFormatting.YELLOW);
				case 1 -> noi("Vào vòng đúng số tiếng, hoặc gõ trả chuông đúng bấy nhiêu nhát!", ChatFormatting.YELLOW);
				case 2 -> noi("Lượt một nổ trước!", ChatFormatting.YELLOW);
				default -> { // người vừa trúng lượt một thì để họ đọc câu nói vì sao trúng
					for (ServerPlayer p : t.gan) if (!vuaTrung.contains(p.getUUID())) Chu.nhanh(p, "Giờ tới số tiếng của lượt hai!", ChatFormatting.RED);
				}
			}
		}

		/** Cột sáng trên chuông tụt dần, tiếng tích cao dần: chạm chuông là nổ. */
		private void demGio(int con) {
			Vec3 a = c.add(0, CAO_CHUONG + 1.4, 0);
			if (con % 4 == 0) Ve.duong(t.w, Ve.bui(l.rgb, 1.8), a, a.add(0, 6.0 * con / nhip, 0), 0.6);
			if (con % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1, 1.6 - 0.9 * con / nhip);
		}

		private void no() {
			vuaTrung.clear();
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.6); // không dùng tiếng chuông: người chơi đang đếm chuông
			Ve.am(t.w, c, l.he.tieng(), 1.6, 0.7);
			for (int v = 1; v <= 4; v++) {
				if (v == so[k]) {
					Ve.vong(t.w, ParticleTypes.END_ROD, c, (v - 0.5) * rong);
					continue;
				}
				Ve.vong(t.w, l.he.hat(), c.add(0, 0.5, 0), (v - 0.75) * rong);
				Ve.vong(t.w, ParticleTypes.POOF, c, (v - 0.35) * rong);
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!conTran(t)) return;
				if (!t.trongTran(p) || Math.abs(p.getY() - c.y) > 6 || !tinh(thay.get(p.getUUID()), nay)) continue;
				double xa = Math.hypot(p.getX() - c.x, p.getZ() - c.z);
				if (!trung(xa, rong, so[k])) continue;
				int v = vong(xa, rong);
				vuaTrung.add(p.getUUID());
				Chu.nhanh(p, "Lão gõ " + SO[so[k]] + " tiếng, bạn lại đứng " + (v > 3 ? "ngoài cả ba vòng" : "vòng " + SO[v]) + "!", ChatFormatting.RED);
				l.trung(t, p, k == SO_LUOT - 1 ? 1 : 0.8);
			}
		}

		// ---------- Người chơi gõ ----------
		/** Tới từ sự kiện đánh, ngoài nhịp của chiêu: chỉ ghi sổ và kêu một tiếng. */
		private void nguoiGo(ServerPlayer p) {
			if (het || k >= SO_LUOT || !t.trongTran(p)) return;
			if (nay < lucMo(k, bao, nhip)) {
				Chu.nhanh(p, "Đợi lão gõ xong đã!", ChatFormatting.GRAY);
				return;
			}
			if (!go.go(nay)) return;
			tay = p;
			rung = nay;
			if (go.qua) {
				Ve.vo(t.w, c, Blocks.ANVIL, 2, 0.6);
				noi("Gõ quá tay, chuông đứt nhịp! Chạy vào vòng đi!", ChatFormatting.RED);
				return;
			}
			Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BELL, 2.5, 0.8 + 0.2 * go.da);
			Ve.vong(t.w, Ve.bui(0xFFFFFF, 1.6), c.add(0, CAO_CHUONG, 0), 1.4);
			noi("Đã gõ trả " + SO[go.da] + " nhát", ChatFormatting.AQUA);
		}

		private void cuopLuot() {
			cuop++;
			vuaTrung.clear();
			Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_CHIME, 3, 1.4);
			Ve.am(t.w, t.boss.position(), SoundEvents.RAVAGER_STUNNED, 1.4, 1.3);
			Ve.duong(t.w, ParticleTypes.END_ROD, c.add(0, CAO_CHUONG, 0), t.bung(), 0.4);
			Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 24, 0.7, 0.3);
			matMau(t, mauBoss, tay != null && t.gan.contains(tay) ? tay : null);
			noi(cuop == 1 ? "Đúng nhịp! Cướp được lượt của lão, thêm một lượt nữa là lão choáng" : "Đúng nhịp! Đã cướp " + cuop + " lượt", ChatFormatting.GREEN);
		}

		private boolean ket() {
			dut();
			if (tickChoang(cuop) == 0 || !conTran(t)) return false;
			String loi = "Lão bị dư âm của chính mình dội lại. Xông lên!";
			Ve.am(t.w, t.boss.position(), SoundEvents.BELL_RESONATE, 3, 1.2);
			if (!t.pha(tickChoang(cuop), loi, null) && !t.dangChoang()) t.choang(tickChoang(cuop), loi);
			return false;
		}

		private void noi(String s, ChatFormatting mau) {
			for (ServerPlayer p : t.gan) Chu.nhanh(p, s, mau);
		}

		@Override
		public void dut() {
			het = true;
			vat.forEach(t::boVat);
			vat.clear();
			chuong.clear();
		}
	}
}
