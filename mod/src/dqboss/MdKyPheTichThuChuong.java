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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chữ ký của Thủ Chuông Tàn Canh. Báo: ba chuông phụ (vàng: bình minh, cam: hoàng hôn, tím: nửa đêm) và ba cột đèn mọc quanh boss.
 * Căng: mỗi hồi chuông lớn ép cả làng vào một canh, mỗi canh một luật né; boss luôn chọn canh sai để ngày không trôi được. Gõ chuông phụ thì đổi canh sắp tới,
 * gõ lúc canh đã khoá thì để dành cho hồi sau. Lật kèo: ba canh điểm đúng thứ tự một ngày thì giờ của làng chạy lại, boss khuỵu.
 * Phần cho người giỏi: canh bình minh điểm xong lộ điểm yếu sau lưng boss một lúc, đánh trúng thì nó mất thêm máu.
 */
final class MdKyPheTichThuChuong implements MoDun {
	static final int BINH_MINH = 0, HOANG_HON = 1, NUA_DEM = 2, SO_CANH = 3;
	/** Canh khoá khi còn bấy nhiêu tick nữa chuông điểm; từ lúc ấy hình trên sân mới hiện, nên hình không bao giờ nói dối. */
	static final int KHOA = 32;
	static final int KET = 14, DAI_NHAT = 280;
	/** Nắng: ba quạt cách đều, nửa góc mỗi quạt (radian) và chiều dài. */
	static final double NUA_QUAT = Math.toRadians(28), DAI_NANG = 14;
	/** Lối đi trong làng: các dải song song cách nhau PHO, nửa bề rộng, nửa chiều dài; đoàn dân làng đi hết dải trong QUA tick. */
	static final double PHO = 5, NUA_PHO = 1.2, NUA_DAI = 13;
	static final int SO_PHO = 5, QUA = 8;
	static final double TAM_DEM = 20, XA_CHUONG = 5;
	static final int DIEM_NHIEU_NHAT = 4;
	private static final int LO_DIEM = 46, KHUYU = 40;
	private static final int[] MAU = {0xFFE066, 0xFF8A3D, 0x8E7BFF};
	private static final String[] KHOI = {"yellow_concrete", "orange_concrete", "purple_concrete"};
	private static final String[] TEN = {"BÌNH MINH", "HOÀNG HÔN", "NỬA ĐÊM"};
	private static final String[] CHUONG = {"chuông VÀNG", "chuông CAM", "chuông TÍM"};
	private static final String[] NE = {"Bình minh: đứng vào khe râm!", "Hoàng hôn: tránh lối dân làng chạy!", "Nửa đêm: vào vòng đèn!"};

	@Override
	public Chieu.Dien dung(Tran t, LuotChieu l) {
		return new Dang(t, l, Mau.bao(t, l.bao));
	}

	// ---------- Phép tính ----------
	/** Số hồi chuông vừa trong 14 giây, kể cả khi boss khai báo trước dài hơn khuôn. */
	static int soHoi(int bao, int so, int nhip) {
		return Math.max(1, Math.min(so, (DAI_NHAT - bao - KET) / nhip));
	}

	/** Ngày đã trôi được mấy canh sau khi canh này điểm; đủ SO_CANH là trọn ngày. Sai thứ tự thì mất hết, riêng bình minh luôn mở được một ngày mới. */
	static int troi(int daQua, int canh) {
		return canh == daQua ? daQua + 1 : canh == BINH_MINH ? 1 : 0;
	}

	/** Boss chọn một trong hai canh không phải canh người chơi đang cần. bit: 0 hoặc 1. */
	static int bossChon(int daQua, int bit) {
		return (daQua + 1 + bit) % SO_CANH;
	}

	/** Đứng trong quạt nắng. goc: hướng giữa quạt đầu; hai quạt kia lệch 120 độ. Lệch 0,3 khối về phía người chơi ở mép quạt. */
	static boolean trungNang(double dx, double dz, double goc) {
		double xa = Math.hypot(dx, dz), mot = Math.PI * 2 / 3;
		if (xa > DAI_NANG) return false;
		double lech = Math.atan2(dz, dx) - goc;
		lech -= mot * Math.rint(lech / mot);
		double con = NUA_QUAT - Math.abs(lech);
		return con > 0 && xa * Math.sin(con) > 0.3;
	}

	/** Toạ độ ngang của một chỗ so với hướng lối đi. */
	static double ngang(double dx, double dz, double goc) {
		return dz * Math.cos(goc) - dx * Math.sin(goc);
	}

	/** Dời cả bàn cờ lối đi để có một lối chạy đúng qua chỗ có toạ độ ngang cho trước. */
	static double doiPho(double ngang) {
		return ngang - PHO * Math.rint(ngang / PHO);
	}

	/** Đứng trên một lối đi, không kể đoàn đã tới chưa. */
	static boolean trenPho(double dx, double dz, double goc, double doi) {
		double n = ngang(dx, dz, goc) - doi, thu = Math.rint(n / PHO);
		return Math.abs(thu) <= SO_PHO / 2 && Math.abs(n - thu * PHO) < NUA_PHO;
	}

	/** Đầu đoàn dân làng ở đâu trên lối sau k tick. */
	static double dauDoan(int k) {
		return -NUA_DAI + 2 * NUA_DAI * Math.min(k, QUA) / QUA;
	}

	/** Đoàn vừa chạy qua người này trong tick thứ k (1 tới QUA). */
	static boolean trungPho(double dx, double dz, double goc, double doi, int k) {
		double doc = dx * Math.cos(goc) + dz * Math.sin(goc);
		return k >= 1 && trenPho(dx, dz, goc, doi) && doc > dauDoan(k - 1) && doc <= dauDoan(k);
	}

	/** Nửa đêm: trong làng mà không ở vòng đèn nào. Lệch 0,3 khối về phía người chơi. */
	static boolean trungDem(double dx, double dz, double[][] den, double r) {
		if (Math.hypot(dx, dz) > TAM_DEM) return false;
		for (double[] d : den) if (d != null && Math.hypot(dx - d[0], dz - d[1]) <= r + 0.3) return false;
		return true;
	}

	static double gocChuong(double goc0, int i) {
		return goc0 + Math.PI * 2 * i / SO_CANH;
	}

	/** Cột đèn đứng xen giữa hai chuông, nên từ chuông nào chạy sang vòng đèn cũng gần. */
	static double gocDen(double goc0, int i) {
		return gocChuong(goc0, i) + Math.PI / SO_CANH;
	}

	/** Câu đầu mỗi hồi: ngày trôi tới đâu, boss gọi canh nào, cần gõ chuông nào. can cũng là số canh đã qua. */
	static String loiGoi(int canh, int can) {
		return "Qua " + can + "/3 canh. " + (canh == can ? "Sắp tới " + TEN[canh] + ", đúng rồi, giữ nguyên!" : "Nó gọi " + TEN[canh] + ". Gõ " + CHUONG[can] + " để đổi!");
	}

	/** Lúc canh khoá: né thế nào, và nên né về phía chuông nào để gõ sẵn cho hồi sau. */
	static String loiKhoa(int canh, int can, boolean conHoi) {
		return NE[canh] + (conHoi && can < SO_CANH ? " Né về phía " + CHUONG[can] + " mà gõ sẵn." : "");
	}

	// ---------- Phần chung của hai chiêu ký tên vùng Phế Tích ----------
	/** Boss mất một phần máu tối đa, không bao giờ chết vì việc này; người làm được đã có trong sổ công thì được ghi thêm. */
	static void matMau(Tran t, double phan, @Nullable ServerPlayer ai) {
		if (t.xong || t.boss == null || !t.boss.isAlive()) return;
		float cu = t.boss.getHealth(), moi = Math.min(cu, Math.max(1, (float) (cu - t.boss.getMaxHealth() * phan)));
		t.boss.setHealth(moi);
		if (ai != null) t.gop.computeIfPresent(ai.getUUID(), (u, st) -> st + cu - moi);
		Ve.hat(t.w, ParticleTypes.CRIT, t.bung(), 24, 0.8, 0.3);
	}

	/** Mặt sàn cách tâm chừng xa khối theo góc g, lùi vào dần tới khi đứng được. */
	static Vec3 cho(Tran t, Vec3 tam, double g, double xa) {
		for (double lui = 0; lui <= 2.5; lui += 0.5) {
			Vec3 c = Mau.nen(t, tam.add(Math.cos(g) * (xa - lui), 0, Math.sin(g) * (xa - lui)));
			if (Math.abs(c.y - tam.y) < 3 && Ve.dungDuoc(t.w, c)) return c;
		}
		return Mau.nen(t, tam.add(Math.cos(g) * xa, 0, Math.sin(g) * xa));
	}

	static void nhac(Tran t, String loi, ChatFormatting mau) {
		for (ServerPlayer p : t.gan) Chu.nhanh(p, loi, mau);
	}

	/** Đĩa màu như Ve.tranPhap nhưng giữ lại vật, để gỡ được ngay khi chiêu bị cắt. */
	static void dia(Tran t, List<Entity> vao, Vec3 o, double r, int rgb, int song) {
		double canh = r * 1.55;
		for (int n = 0; n < 2; n++) {
			Vec3 h = Vec3.directionFromRotation(0, 45 * n);
			vao.add(t.vatBao(Ve.dai(t.w, o.add(h.scale(-canh / 2)).add(0, 0.015 * n, 0), 45 * n, canh, canh, rgb), song));
		}
	}

	static void bo(Tran t, List<Entity> ds) {
		ds.forEach(t::boVat);
		ds.clear();
	}

	/** Boss khuỵu: xin choáng qua cửa cách phá; công tắc ấy đang tắt thì trả true để chiêu tự giữ nó đứng khuỵu. */
	static boolean khuyu(Tran t, String loi) {
		if (t.xong || t.boss == null) return false;
		Ve.am(t.w, t.boss.position(), SoundEvents.RAVAGER_STUNNED, 2, 0.6);
		if (t.pha(60, loi, null)) return false;
		nhac(t, loi, ChatFormatting.YELLOW);
		return true;
	}

	// ---------- Một lượt chiêu ----------
	private static final class Dang implements Chieu.Dien {
		private final Tran t;
		private final LuotChieu l;
		private final int bao, nhip, soHoi, song;
		private final double rDen, mauDiem;
		private final Vec3[] chuong = new Vec3[SO_CANH], den = new Vec3[SO_CANH];
		private final double[][] choDen = new double[SO_CANH][];
		private final List<Entity> vat = new ArrayList<>(), vet = new ArrayList<>(), doan = new ArrayList<>(), diem = new ArrayList<>();
		private final Set<UUID> thay = new HashSet<>(), da = new HashSet<>();
		private Vec3 c = Vec3.ZERO, choDiem = Vec3.ZERO;
		private double goc0, goc, doi, nhat;
		/** dat: canh người chơi vừa gõ, chờ tick xử lý hoặc để dành cho hồi sau; -1 là không có. */
		private int canh, daQua, dat = -1, quetTu = -1, loTu = -1, soDiem, khuyu = -1;
		private @Nullable ServerPlayer aiDat, aiDiem;
		private boolean don;

		Dang(Tran t, LuotChieu l, int bao) {
			this.t = t;
			this.l = l;
			this.bao = bao;
			nhip = l.p.nguyen("nhip");
			soHoi = soHoi(bao, l.p.nguyen("so"), nhip);
			rDen = l.p.so("den");
			mauDiem = l.p.so("mau_boss");
			song = DAI_NHAT + 240;
		}

		/** Đòn vừa gây có thể làm boss chết hoặc sang giai đoạn (gai giáp): khi ấy dut() đã chạy, phần còn lại của tick phải thôi ngay. */
		private boolean conTran() {
			return !don && !t.xong && t.boss != null;
		}

		@Override
		public boolean tick(int i) {
			if (t.xong || t.boss == null) return false;
			if (khuyu >= 0) {
				if (i % 5 == 0) Ve.hat(t.w, ParticleTypes.CRIT, t.dinh(), 8, 0.6, 0.1);
				return i < khuyu + KHUYU;
			}
			if (don) return false;
			if (i == 0) moDau();
			moc(i);
			veSan(i);
			diemYeu(i);
			if (quetTu >= 0 && !quet(i - quetTu)) return false;
			if (i < bao) return true;
			int k = (i - bao) / nhip, j = (i - bao) % nhip;
			if (k >= soHoi) {
				if (i < bao + soHoi * nhip + KET) return true;
				nhac(t, "Giờ của làng lại kẹt. Lần sau gõ đủ vàng, cam, tím!", ChatFormatting.GRAY);
				xoaHet();
				return false;
			}
			hoi(i, k, j);
			if (!conTran()) return false;
			if (daQua < SO_CANH) return true;
			return tronNgay(i);
		}

		private void moDau() {
			c = Mau.nen(t, t.boss.position());
			goc0 = t.rnd.nextDouble() * Math.PI * 2;
			for (int n = 0; n < SO_CANH; n++) {
				chuong[n] = cho(t, c, gocChuong(goc0, n), XA_CHUONG);
				den[n] = cho(t, c, gocDen(goc0, n), XA_CHUONG);
				choDen[n] = new double[] {den[n].x - c.x, den[n].z - c.z};
			}
			nhac(t, "Gõ chuông theo thứ tự vàng, cam, tím để ngày trôi qua!", ChatFormatting.GOLD);
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 3, 0.5);
		}

		/** Mỗi hai tick mọc một cột: không dồn việc tạo vật vào một nhịp. */
		private void moc(int i) {
			if (i % 2 != 0 || i / 2 >= SO_CANH * 2) return;
			int n = i / 2 % SO_CANH;
			boolean laChuong = i / 2 < SO_CANH;
			Vec3 o = laChuong ? chuong[n] : den[n];
			vat.add(t.vatBao(Ve.khoi(t.w, laChuong ? "stone_bricks" : "stripped_oak_log", o, 0.7), song));
			vat.add(t.vatBao(Ve.khoi(t.w, laChuong ? KHOI[n] : "glowstone", o.add(0, 0.7, 0), 0.95), song));
			Ve.hat(t.w, ParticleTypes.CLOUD, o.add(0, 0.3, 0), 8, 0.4, 0.04);
			if (!laChuong) return;
			vat.add(t.vatBao(Ve.mon(t.w, "bell", o.add(0, 2.1, 0), Ve.yaw(Mau.huong(o, c)), 1.2), song));
			vat.add(VatCham.dat(t, o, 1.3, 2.6, song, (p, luc, bam) -> go(n, p)));
			Ve.am(t.w, o, SoundEvents.NOTE_BLOCK_BELL, 1.5, 0.7 + 0.25 * n);
		}

		/** Chạy ngoài nhịp của trận nên chỉ ghi lại, tick mới đổi canh. */
		private void go(int n, ServerPlayer p) {
			if (don) return;
			dat = n;
			aiDat = p;
			Ve.am(t.w, chuong[n], SoundEvents.BELL_BLOCK, 2, 1.1 + 0.25 * n);
			Ve.hat(t.w, ParticleTypes.NOTE, chuong[n].add(0, 2.4, 0), 4, 0.4, 1);
		}

		private void veSan(int i) {
			if (i % 6 != 0) return;
			for (int n = 0; n < SO_CANH; n++) {
				if (i >= n * 2) Ve.hat(t.w, Ve.bui(MAU[n], 1.6), chuong[n].add(0, 2.8, 0), 3, 0.25, 0);
				if (n < daQua) Ve.duong(t.w, ParticleTypes.END_ROD, chuong[n].add(0, 2.5, 0), chuong[n].add(0, 5.5, 0), 0.6); // canh đã điểm đúng
				if (i >= (SO_CANH + n) * 2) Ve.vong(t.w, Ve.bui(0xFFF3B0, 1.2), den[n], rDen);
			}
		}

		// ---------- Hồi chuông ----------
		private void hoi(int i, int k, int j) {
			if (j == 0) {
				canh = bossChon(daQua, t.rnd.nextInt(2));
				t.vungTay();
				Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 2, 0.6);
				if (dat < 0) nhac(t, loiGoi(canh, daQua), canh == daQua ? ChatFormatting.GREEN : ChatFormatting.GOLD);
			}
			if (j < nhip - KHOA) {
				doiCanh();
				if (!conTran()) return;
				if (j % 4 == 0) Ve.duong(t.w, Ve.bui(MAU[canh], 1.4), t.dinh(), chuong[canh].add(0, 2, 0), 0.8); // tia chỉ canh sắp tới
				return;
			}
			if (j == nhip - KHOA) khoa(k + 1 < soHoi);
			veLuat(j);
			if (j % 6 == 0) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BIT, 1.4, 0.6 + 1.0 * (j - nhip + KHOA) / KHOA);
			if (j == nhip - 1) diem(i);
		}

		private void doiCanh() {
			if (dat < 0) return;
			boolean khac = dat != canh;
			canh = dat;
			dat = -1;
			nhac(t, loiGoi(canh, daQua), canh == daQua ? ChatFormatting.GREEN : ChatFormatting.GOLD);
			if (khac && canh == daQua && aiDat != null && t.gan.contains(aiDat)) DlNghe.viec(t, "doi_canh", aiDat);
		}

		private void khoa(boolean conHoi) {
			thay.clear();
			for (ServerPlayer p : t.gan) thay.add(p.getUUID()); // vào sân sau lúc này thì chưa kịp thấy báo, hồi này không tính
			nhac(t, loiKhoa(canh, troi(daQua, canh), conHoi), ChatFormatting.RED);
			Vec3 m = t.muc == null ? c.add(1, 0, 0) : t.muc.position();
			if (canh == BINH_MINH) {
				goc = Math.atan2(m.z - c.z, m.x - c.x);
				for (int n = 0; n < 3; n++) for (int v = -1; v <= 1; v++) dai(c, goc + Math.PI * 2 * n / 3 + v * NUA_QUAT * 0.62, DAI_NANG, 1.4);
			} else if (canh == HOANG_HON) {
				goc = t.rnd.nextDouble() * Math.PI * 2;
				doi = doiPho(ngang(m.x - c.x, m.z - c.z, goc));
				for (int n = 0; n < SO_PHO; n++) {
					Vec3 dau = choPho(n, -NUA_DAI);
					dai(dau, goc, NUA_DAI * 2, NUA_PHO * 2);
					doan.add(t.vatBao(Ve.mon(t.w, "lantern", dau.add(0, 1.3, 0), 0, 1.6), song));
				}
			} else for (Vec3 d : den) dia(t, vet, d, rDen, 0xFFF3B0, song);
		}

		private void dai(Vec3 a, double g, double dai, double rong) {
			vet.add(t.vatBao(Ve.dai(t.w, a, Ve.yaw(new Vec3(Math.cos(g), 0, Math.sin(g))), dai, rong, MAU[canh]), song));
		}

		/** Một chỗ trên lối thứ n, cách giữa lối chừng doc khối. */
		private Vec3 choPho(int n, double doc) {
			double ng = doi + (n - SO_PHO / 2) * PHO;
			return c.add(doc * Math.cos(goc) - ng * Math.sin(goc), 0, doc * Math.sin(goc) + ng * Math.cos(goc));
		}

		private void veLuat(int j) {
			if (j % 5 != 0) return;
			if (canh == BINH_MINH) {
				for (int n = 0; n < 6; n++) {
					double g = goc + Math.PI * 2 * (n / 2) / 3 + (n % 2 == 0 ? NUA_QUAT : -NUA_QUAT);
					Ve.duong(t.w, Ve.bui(MAU[canh], 1.5), c.add(0, 0.4, 0), c.add(Math.cos(g) * DAI_NANG, 0.4, Math.sin(g) * DAI_NANG), 1.6);
				}
			} else if (canh == HOANG_HON) {
				for (int n = 0; n < SO_PHO; n++) Ve.hat(t.w, ParticleTypes.SOUL, choPho(n, -NUA_DAI).add(0, 1, 0), 4, 0.5, 0.02);
			} else {
				for (Vec3 d : den) Ve.duong(t.w, ParticleTypes.END_ROD, d.add(0, 1.8, 0), d.add(0, 5, 0), 0.8);
				for (ServerPlayer p : t.gan) Ve.hat(t.w, ParticleTypes.SQUID_INK, p.position().add(0, 2.6, 0), 5, 1.8, 0.4, 1.8, 0.01);
			}
		}

		private void diem(int i) {
			if (canh != HOANG_HON) bo(t, vet); // hoàng hôn: vệt lối đi nằm lại tới khi đoàn chạy hết
			t.vungTay();
			t.tqVung();
			Ve.am(t.w, c, SoundEvents.BELL_BLOCK, 3, 0.5);
			Ve.am(t.w, c, l.he.tieng(), 1.6, 0.7);
			da.clear();
			if (canh == HOANG_HON) quetTu = i;
			else for (ServerPlayer p : List.copyOf(t.gan)) {
				double x = p.getX() - c.x, z = p.getZ() - c.z;
				if (canh == BINH_MINH ? trungNang(x, z, goc) : trungDem(x, z, choDen, rDen)) danh(p);
				if (!conTran()) return;
			}
			if (canh == BINH_MINH) moDiem(i);
			int truoc = daQua;
			daQua = troi(daQua, canh);
			// câu nhắc của hồi sau hiện ngay tick kế nên ở đây chỉ báo bằng tiếng: đúng thì trong, hỏng cả ngày thì đục
			if (daQua > truoc) Ve.am(t.w, c, SoundEvents.NOTE_BLOCK_BELL, 3, 1 + 0.3 * daQua);
			else if (truoc > 0) Ve.am(t.w, c, SoundEvents.BEACON_DEACTIVATE, 2, 0.6);
		}

		private void danh(ServerPlayer p) {
			if (!thay.contains(p.getUUID()) || !t.trongTran(p) || Math.abs(p.getY() - c.y) > 6 || !da.add(p.getUUID())) return;
			Ve.hat(t.w, l.he.hat(), p.position().add(0, 1, 0), 14, 0.5, 0.05);
			l.trung(t, p, 0.75);
		}

		/** Đoàn dân làng xách đèn chạy hết các lối. Trả false nếu trận vừa hết giữa chừng. */
		private boolean quet(int k) {
			if (k > QUA) {
				bo(t, doan);
				bo(t, vet);
				quetTu = -1;
				return true;
			}
			if (k < 1) return true;
			for (int n = 0; n < doan.size(); n++) {
				Vec3 o = choPho(n, dauDoan(k)).add(0, 1.3, 0);
				doan.get(n).setPos(o.x, o.y, o.z);
				Ve.duong(t.w, ParticleTypes.SOUL, choPho(n, dauDoan(k - 1)).add(0, 0.8, 0), o, 1);
			}
			if (k % 3 == 1) Ve.am(t.w, c, SoundEvents.SOUL_ESCAPE, 3, 0.8);
			for (ServerPlayer p : List.copyOf(t.gan)) {
				if (trungPho(p.getX() - c.x, p.getZ() - c.z, goc, doi, k)) danh(p);
				if (!conTran()) return false;
			}
			return true;
		}

		// ---------- Điểm yếu lúc bình minh ----------
		private void moDiem(int i) {
			dongDiem();
			loTu = i;
			nhat = soDiem = 0;
			double xa = t.boss.getBbWidth() / 2 + 0.6; // khe râm đối diện quạt nắng đầu: ngay sau lưng boss
			choDiem = t.boss.position().add(-Math.cos(goc) * xa, 0.7, -Math.sin(goc) * xa);
			diem.add(t.vatBao(Ve.khoi(t.w, "ochre_froglight", choDiem.add(0, 0.3, 0), 0.6), song));
			diem.add(VatCham.dat(t, choDiem, 1.2, 1.3, song, (p, luc, bam) -> {
				if (don) return;
				nhat += VatCham.nhat(bam ? 0 : luc);
				aiDiem = p;
			}));
		}

		private void diemYeu(int i) {
			if (loTu < 0) return;
			if (i % 4 == 0) Ve.hat(t.w, ParticleTypes.END_ROD, choDiem.add(0, 0.6, 0), 3, 0.3, 0.02);
			while (soDiem < DIEM_NHIEU_NHAT && nhat >= soDiem + 1 - 1e-6) {
				soDiem++;
				matMau(t, mauDiem, aiDiem != null && t.gan.contains(aiDiem) ? aiDiem : null);
				Ve.vo(t.w, choDiem, Blocks.AMETHYST_BLOCK, 1.6, 0.7 + 0.15 * soDiem);
			}
			if (soDiem >= DIEM_NHIEU_NHAT || i > loTu + LO_DIEM) dongDiem();
		}

		private void dongDiem() {
			bo(t, diem);
			loTu = -1;
		}

		private boolean tronNgay(int i) {
			xoaHet();
			matMau(t, mauDiem * 5, aiDat != null && t.gan.contains(aiDat) ? aiDat : null);
			for (int n = 1; n <= 3; n++) Ve.vong(t.w, Ve.bui(MAU[n - 1], 2), c, n * 3);
			Ve.am(t.w, c, SoundEvents.BELL_RESONATE, 3, 1.4);
			if (khuyu(t, "Một ngày đã trôi qua, chuông ngân ngược! Đánh đi!")) khuyu = i;
			return khuyu >= 0;
		}

		private void xoaHet() {
			don = true;
			quetTu = -1;
			dongDiem();
			for (List<Entity> ds : List.of(vat, vet, doan)) bo(t, ds);
		}

		@Override
		public void dut() {
			xoaHet();
			khuyu = -1;
		}
	}
}
