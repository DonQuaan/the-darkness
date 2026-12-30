package dqboss;

import dq2nen.Chu;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * Ấn của Mẹ Ngàn Dòng: ba vây đá trồi lên quanh boss, mỗi vây phun một dòng hải lưu cuốn người đi như băng chuyền. Cuối mỗi đợt nước nín lại rồi xiết:
 * ai còn trong dòng thì trúng. Đánh một vây thì nó xoay một nấc; nối cả ba vây thành vòng khép kín thì dòng nước quay ngược lại cuốn chính boss.
 * Dòng đã nối chở người từ vây này sang vây kế, nên nối đúng rồi cưỡi dòng mà đi là nhanh nhất.
 */
final class MdKyBienSauNganDong implements MoDun {
	/** Hướng phun của vây, xếp theo chiều xoay: ra ngoài, sang vây kế, vào tâm. */
	static final int RA = 0, NOI = 1, VAO = 2;
	/** Số tick nước nín trước khi xiết: vây kẹt, dòng thôi cuốn, đủ để rời dòng. */
	static final int KHOA = 24;
	/** Số đợt xiết. Ít hơn thì người chơi một mình không kịp nối cả ba vây khi cả ba đều lệch hai nấc. */
	static final int DOT = 4;
	/** Số tick boss bị cuốn vòng trước khi nằm. */
	static final int CUON = 30;
	private static final int DO = 0xFF5252, LUC = 0x69F0AE;

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Luot(t, l);
	}

	private static final class Luot implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, nhat;
		private final double r, nua, luc, dai;
		private final int[] huong = new int[3];
		private final double[] don = new double[3];
		private final Entity[] vet = new Entity[3], chi = new Entity[3];
		private final List<Entity> hinh = new ArrayList<>();
		private final Set<UUID> thay = new HashSet<>();
		private Vec3 c = Vec3.ZERO;
		private double goc;
		private boolean mo;
		/** Tick bắt đầu cuốn boss, -1 khi vòng chưa khép; conLai là số đợt còn dư lúc ấy. */
		private int khep = -1, conLai;

		Luot(Tran t, LuotChieu l) {
			this.t = t;
			this.l = l;
			bao = Mau.bao(t, l.bao);
			nhip = l.p.nguyen("nhip");
			nhat = l.p.nguyen("nhat");
			r = l.p.so("r");
			nua = l.p.so("nua");
			luc = l.p.so("luc");
			dai = daiDong(r);
		}

		@Override
		public boolean tick(int i) {
			if (i == 0) chonCho();
			if (i < 3) dungVay(i);
			if (khep >= 0) return cuonBoss(i - khep);
			if (i < bao) {
				if (i % 2 == 0) veDong(i, false);
				if (i % 8 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.2, 0.5 + 0.8 * i / bao);
				if (i % 20 == 4) for (ServerPlayer p : t.gan) Chu.nhanh(p, "Ba vây đá trồi lên! Lại gần một vây, chuẩn bị xoay nó.", ChatFormatting.AQUA);
				return true;
			}
			int j = i - bao, thu = j / nhip, m = j % nhip;
			if (thu >= DOT) {
				dut();
				return false;
			}
			if (m == 0) {
				mo = true;
				thay.clear();
			}
			if (mo) for (int k = 0; k < 3; k++) if (don[k] >= nhat) xoayVay(k);
			if (mo && kin(huong)) {
				khep = i + 1;
				conLai = DOT - 1 - thu;
				mo = false;
				Ve.am(t.w, c, SoundEvents.BEACON_ACTIVATE, 2.5, 0.6);
				return true;
			}
			boolean nin = m >= nhip - KHOA;
			if (m == nhip - KHOA) {
				mo = false;
				for (ServerPlayer p : t.gan) thay.add(p.getUUID()); // ai vào sân sau lúc này thì chưa kịp nhìn, đợt này bỏ qua
				Ve.am(t.w, c, SoundEvents.BEACON_DEACTIVATE, 2, 0.6);
			}
			if (i % 2 == 0) {
				veDong(i, nin);
				if (!nin) cuonNguoi();
			}
			if (nin && m % 4 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.7 + 0.9 * (m - nhip + KHOA) / KHOA);
			if (m % 10 == 3) t.gan.forEach(p -> nhac(p, nin));
			if (m == nhip - 1) xiet();
			return !t.xong && t.boss != null;
		}

		// ---------- Dựng vây ----------
		private void chonCho() {
			c = Mau.nen(t, t.boss.position());
			double dau = t.rnd.nextDouble() * 120;
			int nhieu = -1;
			for (int k = 0; k < 12 && nhieu < 3; k++) { // xoay tam giác tới khi cả ba vây không kẹt trong tường
				int thoang = 0;
				for (int q = 0; q < 3; q++) {
					Vec3 o = c.add(huongGoc(dau + 10 * k + 120 * q).scale(r));
					if (!Ve.ran(t.w, o.x, o.y + 0.5, o.z) && !Ve.ran(t.w, o.x, o.y + 1.5, o.z)) thoang++;
				}
				if (thoang <= nhieu) continue;
				nhieu = thoang;
				goc = dau + 10 * k;
			}
			for (int k = 0; k < 3; k++) huong[k] = t.rnd.nextBoolean() ? RA : VAO;
		}

		private void dungVay(int k) {
			int song = bao + DOT * nhip + CUON + 5;
			Vec3 a = vay(k);
			vet[k] = t.vatBao(Ve.dai(t.w, a.add(0, 0.2, 0), (float) yawDong(k), dai, 2 * nua, l.rgb), song);
			hinh.add(vet[k]);
			hinh.add(t.vatBao(Ve.khoi(t.w, "prismarine_bricks", a, 1), song));
			hinh.add(t.vatBao(Ve.khoi(t.w, "dark_prismarine", a.add(0, 1, 0), 0.8), song));
			hinh.add(t.vatBao(Ve.khoi(t.w, "sea_lantern", a.add(0, 1.8, 0), 0.45), song));
			chi[k] = t.vatBao(Ve.khoi(t.w, "prismarine", choChi(k), 0.5), song);
			hinh.add(chi[k]);
			hinh.add(VatCham.dat(t, a, 1.8, 2.4, song, (p, lucDanh, bam) -> danhVay(k, p, lucDanh)));
			Ve.hat(t.w, ParticleTypes.CLOUD, a.add(0, 0.5, 0), 12, 0.5, 0.05);
		}

		private Vec3 vay(int k) {
			return c.add(huongGoc(goc + 120 * k).scale(r));
		}

		private Vec3 dong(int k) {
			return huongGoc(gocDong(goc + 120 * k, huong[k]));
		}

		private double yawDong(int k) {
			return Ve.yaw(dong(k));
		}

		/** Mỏ vây chỉ về phía dòng phun ra. */
		private Vec3 choChi(int k) {
			return vay(k).add(dong(k).scale(0.9)).add(0, 1.1, 0);
		}

		// ---------- Vây và dòng ----------
		/** Chạy lúc người chơi bấm, ngoài nhịp của chiêu: chỉ cộng nhát. */
		private void danhVay(int k, ServerPlayer p, double lucDanh) {
			if (huong[k] == NOI) Chu.nhanh(p, "Vây này nối đúng rồi. Cưỡi dòng của nó sang vây kế!", ChatFormatting.GREEN);
			else if (!mo) Chu.nhanh(p, "Vây đá chưa xoay được, chờ nước chảy lại.", ChatFormatting.GRAY);
			else {
				don[k] += VatCham.nhat(lucDanh);
				Ve.am(t.w, vay(k), SoundEvents.GRINDSTONE_USE, 1.2, 1.2);
			}
		}

		private void xoayVay(int k) {
			don[k] = 0;
			huong[k] = xoay(huong[k]);
			vet[k].setYRot((float) Mth.wrapDegrees(yawDong(k) + 180)); // Ve.dai đặt vật quay lưng về hướng dải
			Vec3 o = choChi(k);
			chi[k].setPos(o.x, o.y, o.z);
			boolean noi = huong[k] == NOI;
			Ve.am(t.w, vay(k), noi ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2, noi ? 1.4 : 0.8);
			Ve.hat(t.w, ParticleTypes.CRIT, vay(k).add(0, 1.2, 0), 12, 0.5, 0.1);
		}

		/** Chấm sáng chạy dọc dòng cho thấy hướng chảy; lúc nước nín thì đứng yên và hoá đỏ. */
		private void veDong(int i, boolean nin) {
			for (int k = 0; k < 3; k++) {
				Vec3 a = vay(k).add(0, 1, 0), h = dong(k);
				var bui = Ve.bui(nin ? DO : huong[k] == NOI ? LUC : l.rgb, 1.7);
				for (int q = 0; q < 6; q++) {
					double s = (q * dai / 6 + (nin ? 0 : i * 0.2)) % dai;
					Ve.hat(t.w, bui, a.add(h.scale(s)), 1, nua * 0.35, 0);
				}
				if (i % 6 == 0 && !nin) Ve.hat(t.w, l.he.hat(), a.add(h.scale(t.rnd.nextDouble() * dai)), 4, nua * 0.4, 0.02);
			}
		}

		/** Số dòng đang chảy qua người p, -1 khi đứng ngoài mọi dòng. */
		private int trongDong(ServerPlayer p) {
			Vec3 q = p.position().add(0, 0.9, 0).subtract(c.add(0, 1, 0));
			return dongQua(q.x, q.y, q.z, goc, huong, r, nua);
		}

		private void cuonNguoi() {
			for (ServerPlayer p : t.gan) {
				int k = t.trongTran(p) ? trongDong(p) : -1;
				if (k >= 0) Tran.day(p, cuon(p.getKnownMovement(), dong(k), luc));
			}
		}

		private void xiet() {
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, l.he.tieng(), 2.2, 0.6);
			for (int k = 0; k < 3; k++) {
				Vec3 a = vay(k).add(0, 1, 0);
				Ve.duong(t.w, ParticleTypes.CLOUD, a, a.add(dong(k).scale(dai)), 0.7);
			}
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (!thay.contains(p.getUUID()) || !t.trongTran(p)) continue;
				int k = trongDong(p);
				if (k < 0) continue;
				l.trung(t, p);
				if (t.xong || t.boss == null) return; // boss chết vì gai giáp ngay giữa đợt
				Tran.day(p, dong(k).scale(0.9).add(0, 0.15, 0));
			}
		}

		// ---------- Vòng khép ----------
		private boolean cuonBoss(int k) {
			if (k % 2 == 0) {
				veDong(k, false);
				cuonNguoi();
				Ve.vong(t.w, l.he.hat(), c.add(0, 0.5 + 0.12 * k, 0), 3.2 - 0.05 * k);
			}
			if (k % 6 == 0) Ve.am(t.w, c, SoundEvents.BREEZE_WHIRL, 2, 0.6 + 0.02 * k);
			t.boss.move(MoverType.SELF, huongGoc(24.0 * k + 90).scale(0.5)); // hai vòng trọn, bán kính chừng 1,2 khối, về lại gần chỗ cũ
			if (k < CUON) return true;
			Ve.hat(t.w, ParticleTypes.EXPLOSION, t.bung(), 5, 1.2, 0);
			MdKyBienSauDoDoc.truMau(t, l.p.so("mau_boss"));
			MdKyBienSauDoDoc.quy(t, MdKyBienSauDoDoc.tickQuy(conLai), "Vòng nước đã khép! " + t.loai.ten + " quay tít rồi nằm phơi thân, xông vào!");
			for (ServerPlayer p : t.gan) if (t.trongTran(p) && trongDong(p) >= 0) { // sau quy(): lời choáng cũng hiện trên thanh đồ, gửi trước thì bị đè mất
				p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 200, 0));
				p.setAirSupply(p.getMaxAirSupply());
				Chu.nhanh(p, "Vòng nước đã khép, xông vào! Bạn cưỡi được dòng xoáy nên đầy hơi, bơi nhanh như cá heo.", ChatFormatting.GREEN);
			}
			dut();
			return false;
		}

		private void nhac(ServerPlayer p, boolean nin) {
			if (nin) {
				boolean trong = trongDong(p) >= 0;
				Chu.nhanh(p, trong ? "Nước sắp xiết, bơi ra khỏi vệt sáng!" : "Nước sắp xiết, đừng vào dòng!", trong ? ChatFormatting.RED : ChatFormatting.AQUA);
			} else Chu.nhanh(p, "Đã nối " + soNoi(huong) + "/3 vây. Đánh vây cho dòng của nó chảy sang vây kế!", ChatFormatting.GOLD);
		}

		@Override
		public void dut() {
			mo = false;
			hinh.forEach(t::boVat);
			hinh.clear();
		}
	}

	// ---------- Phép tính của dòng ----------
	/** Hướng ngang theo góc (độ), 0 là trục x. */
	static Vec3 huongGoc(double goc) {
		double g = Math.toRadians(goc);
		return new Vec3(Math.cos(g), 0, Math.sin(g));
	}

	/** Ba vây là ba đỉnh tam giác đều nội tiếp vòng bán kính r, mọi dòng dài bằng một cạnh. */
	static double daiDong(double r) {
		return r * Math.sqrt(3);
	}

	/** Góc dòng phun của vây nằm ở góc gocVay quanh tâm. */
	static double gocDong(double gocVay, int huong) {
		return gocVay + (huong == RA ? 0 : huong == NOI ? 150 : 180);
	}

	static int xoay(int huong) {
		return (huong + 1) % 3;
	}

	static int soNoi(int[] huong) {
		int n = 0;
		for (int h : huong) if (h == NOI) n++;
		return n;
	}

	static boolean kin(int[] huong) {
		return soNoi(huong) == huong.length;
	}

	/** Khoảng cách từ điểm (x, y, z) tới đoạn dài dai, bắt đầu ở (ax, 0, az), hướng ngang đơn vị (ux, uz). */
	static double xaDong(double x, double y, double z, double ax, double az, double ux, double uz, double dai) {
		double s = Math.clamp((x - ax) * ux + (z - az) * uz, 0, dai);
		double dx = x - ax - ux * s, dz = z - az - uz * s;
		return Math.sqrt(dx * dx + y * y + dz * dz);
	}

	/** Điểm (x, y, z) tính từ tâm nằm trong dòng của vây nào; nhiều dòng thì lấy dòng gần nhất, -1 là ở ngoài hết. goc: góc của vây 0. */
	static int dongQua(double x, double y, double z, double goc, int[] huong, double r, double nua) {
		int ra = -1;
		double gan = nua;
		for (int k = 0; k < huong.length; k++) {
			Vec3 a = huongGoc(goc + 120 * k).scale(r), h = huongGoc(gocDong(goc + 120 * k, huong[k]));
			double xa = xaDong(x, y, z, a.x, a.z, h.x, h.z, daiDong(r));
			if (xa >= gan) continue;
			gan = xa;
			ra = k;
		}
		return ra;
	}

	/** Vận tốc của người trong dòng: dọc dòng ít nhất là luc, phần ngang giữ nguyên để lúc nào cũng bơi ra được. */
	static Vec3 cuon(Vec3 v, Vec3 dong, double luc) {
		double doc = v.dot(dong);
		return v.add(dong.scale(Math.max(doc, luc) - doc));
	}
}
