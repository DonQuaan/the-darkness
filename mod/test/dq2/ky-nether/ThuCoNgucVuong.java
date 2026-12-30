package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Random;

/** Bảy Khoá: hình học của xích, luật ngục, và chạy thử cả chiêu với người đi bộ một mình (0,2 khối mỗi tick, phản ứng chậm 6 tick). */
public class ThuCoNgucVuong {
	private static final double DI = 0.2;
	private static final int CHAM = 6;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_nether_co_nguc_vuong"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double rong = so.getAsJsonObject("rong").get(muc).getAsDouble();
			int nhip = so.getAsJsonObject("nhip").get(muc).getAsInt(), nhat = so.getAsJsonObject("nhat").get(muc).getAsInt();
			hinh(muc, rong);
			int dai = bao + MdKyNetherCoNgucVuong.soNhat(bao, nhat, nhip) * nhip + MdKyNetherCoNgucVuong.CUOI;
			Kiem.dung(muc + ": ca chieu 8 toi 14 giay", dai >= 160 && dai <= 280, dai);
			Kiem.dung(muc + ": moi cu quat bao tu 24 tick", nhip - 1 >= 24 && MdKyNetherCoNgucVuong.KHOA_HUONG < nhip, nhip);
			Kiem.dung(muc + ": buoc ngang kip sau khi xich khoa huong", (MdKyNetherCoNgucVuong.KHOA_HUONG - CHAM) * DI >= rong + 0.3, rong);
			int[] gioi = chayThu(rong, nhip, MdKyNetherCoNgucVuong.soNhat(bao, nhat, nhip), true), dung = chayThu(rong, nhip, MdKyNetherCoNgucVuong.soNhat(bao, nhat, nhip), false);
			Kiem.dung(muc + ": mot nguoi choi dung cach vo it nhat 5 khoa, khong trung cu nao", gioi[0] >= 5 && gioi[1] == 0, gioi[0] + " khoa, trung " + gioi[1]);
			Kiem.dung(muc + ": dung im thi cu nao cung trung", dung[1] == dung[2], dung[1] + "/" + dung[2]);
			Kiem.dung(muc + ": dung im mot cho thi khong bao gio vo qua hai khoa", dung[3] <= 2, dung[3]);
			int[] tinh = chayTinh(rong, nhip, MdKyNetherCoNgucVuong.soNhat(bao, nhat, nhip));
			Kiem.dung(muc + ": nguoi gioi biet chay va ghep doi khoa thi thuong vo du bay, khong an don", tinh[0] >= 160 && tinh[1] == 0, tinh[0] + "/200 luot, trung " + tinh[1]);
		}
		luat();
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Vương\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("nhat") == 7, l.bao);
		Kiem.dung("chu ky cua dung con", "nether_co_nguc_vuong".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static void hinh(String muc, double rong) {
		boolean dung = true, sai = true;
		for (int d = 0; d < 360; d += 7) {
			double g = Math.toRadians(d), n = g + Math.PI / 2;
			for (double xa = 1; xa <= 18; xa += 1) {
				double x = Math.cos(g) * xa, z = Math.sin(g) * xa, ra = rong + 0.35, trong = rong * 0.9;
				sai &= MdKyNetherCoNgucVuong.trungXich(x, z, g, rong, false) && MdKyNetherCoNgucVuong.trungXich(x + Math.cos(n) * trong, z + Math.sin(n) * trong, g, rong, false);
				dung &= !MdKyNetherCoNgucVuong.trungXich(x + Math.cos(n) * ra, z + Math.sin(n) * ra, g, rong, false) && !MdKyNetherCoNgucVuong.trungXich(x - Math.cos(n) * ra, z - Math.sin(n) * ra, g, rong, true);
				dung &= !MdKyNetherCoNgucVuong.trungXich(-x, -z, g, rong, false);
				sai &= MdKyNetherCoNgucVuong.trungXich(-x, -z, g, rong, true);
			}
		}
		Kiem.dung(muc + ": tren duong xich thi trung", sai, rong);
		Kiem.dung(muc + ": buoc ngang ra thi thoat", dung, rong);
		double k0 = MdKyNetherCoNgucVuong.gocKhoa(0.4, 0), k1 = MdKyNetherCoNgucVuong.gocKhoa(0.4, 1), k4 = MdKyNetherCoNgucVuong.gocKhoa(0.4, 4);
		Kiem.dung(muc + ": quat dung huong thi vo khoa ay, khong vo khoa ben", MdKyNetherCoNgucVuong.voKhoa(k0, k0, rong, false) && !MdKyNetherCoNgucVuong.voKhoa(k0, k1, rong, false), rong);
		// khoá 0 và khoá 4 gần như đối nhau: hướng chia đôi độ lệch thì xích hai đầu quét cả hai
		double lech = Math.IEEEremainder(k4 - Math.PI - k0, Math.PI * 2);
		Kiem.dung(muc + ": xich hai dau, nham dung giua thi vo hai khoa", MdKyNetherCoNgucVuong.voKhoa(k0 + lech / 2, k0, rong, true) && MdKyNetherCoNgucVuong.voKhoa(k0 + lech / 2, k4, rong, true), lech);
		boolean[] vo = new boolean[MdKyNetherCoNgucVuong.SO_KHOA];
		vo[2] = true;
		double g2 = MdKyNetherCoNgucVuong.gocKhoa(0.4, 2), g3 = MdKyNetherCoNgucVuong.gocKhoa(0.4, 3), giua = MdKyNetherCoNgucVuong.gocKhoa(0.4, 0) + Math.PI / 7;
		boolean cuaMo = true, conSang = true, khe = true;
		for (double xa = 4; xa <= 14; xa += 1) {
			cuaMo &= !MdKyNetherCoNgucVuong.trungCuoi(Math.cos(g2) * xa, Math.sin(g2) * xa, 0.4, vo, rong);
			conSang &= MdKyNetherCoNgucVuong.trungCuoi(Math.cos(g3) * xa, Math.sin(g3) * xa, 0.4, vo, rong);
			khe &= !MdKyNetherCoNgucVuong.trungCuoi(Math.cos(giua) * xa, Math.sin(giua) * xa, 0.4, vo, rong);
		}
		Kiem.dung(muc + ": cu cuoi, truoc khoa da vo thi yen, truoc khoa con sang thi trung", cuaMo && conSang, rong);
		Kiem.dung(muc + ": cu cuoi, khe giua hai khoa van dung duoc ke ca khi chua vo khoa nao", khe, rong);
	}

	private static void luat() {
		Kiem.dung("chua vo khoa thi khong cho nao chay", !MdKyNetherCoNgucVuong.chay(18, 15, 0) && !MdKyNetherCoNgucVuong.chay(1, 15, 0), 0);
		Kiem.dung("vo 1: ngoai gong chay, trong gong yen", MdKyNetherCoNgucVuong.chay(15, 14, 1) && !MdKyNetherCoNgucVuong.chay(13, 14, 1) && !MdKyNetherCoNgucVuong.chay(1, 14, 1), 1);
		Kiem.dung("vo 5: sat chan cung chay, khoang giua van yen", MdKyNetherCoNgucVuong.chay(1.5, 10, 5) && !MdKyNetherCoNgucVuong.chay(5, 10, 5), 5);
		double g = MdKyNetherCoNgucVuong.GONG;
		int n = 0;
		while (g > MdKyNetherCoNgucVuong.GONG - 2 * MdKyNetherCoNgucVuong.KHEP + 1e-9 && n < 1000) {
			g = MdKyNetherCoNgucVuong.khep(g, 2);
			n++;
		}
		Kiem.dung("gong khep cham hon nguoi di bo, toi muc thi dung", n >= 30 && MdKyNetherCoNgucVuong.khep(g, 2) >= g - 1e-9, n);
		Kiem.dung("khep het van con cho dung", MdKyNetherCoNgucVuong.GONG - MdKyNetherCoNgucVuong.KHEP * 7 - MdKyNetherCoNgucVuong.CHAN >= 4, 5);
		Kiem.dung("so cu quat luon tu 1, ca khi bao dai hon ca chieu", MdKyNetherCoNgucVuong.soNhat(1000, 7, 28) == 1 && MdKyNetherCoNgucVuong.soNhat(40, 0, 28) == 1, 1);
		Kiem.dung("ngoai tam xich la ngoai nguc: khong chay, khong trung", !MdKyNetherCoNgucVuong.chay(MdKyNetherCoNgucVuong.DAI, 8, 7) && !MdKyNetherCoNgucVuong.trungXich(MdKyNetherCoNgucVuong.DAI, 0, 0, 1.3, true), MdKyNetherCoNgucVuong.DAI);
		boolean chi = true;
		for (double xa = 0; xa < 20; xa += 0.1) if (MdKyNetherCoNgucVuong.chay(xa, 8, 7)) chi &= MdKyNetherCoNgucVuong.loiChay(xa).contains(xa < 5 ? "lùi ra" : "vào bên trong");
		Kiem.dung("dang chay thi cau nhac chi dung huong di", chi, MdKyNetherCoNgucVuong.loiChay(1));
		Kiem.dung("chua vo khoa nao thi khong bao dung truoc khoa da vo", !MdKyNetherCoNgucVuong.loiCuoi(0).contains("đã vỡ") && MdKyNetherCoNgucVuong.loiCuoi(1).contains("đã vỡ"), MdKyNetherCoNgucVuong.loiCuoi(0));
		Kiem.dung("cau nhac noi luat vua tha", MdKyNetherCoNgucVuong.loi(2, 4).contains("hai đầu") && MdKyNetherCoNgucVuong.loi(3, 5).contains("sát chân") && !MdKyNetherCoNgucVuong.loi(1, 1).contains("Luật mới"), MdKyNetherCoNgucVuong.loi(2, 4));
	}

	/** Trả {khoá vỡ, số cú trúng, số cú quất}. Người biết chơi: tới trước khoá còn sáng gần nhất ở tầm 5 khối, xích khoá hướng thì bước ngang. */
	private static int[] chayThu(double rong, int nhip, int nhat, boolean biet) {
		Random r = new Random(7);
		int itNhat = 99, trung = 0, tong = 0, nhieu = 0;
		for (int lan = 0; lan < 200; lan++) {
			double g0 = r.nextDouble() * 6.28, x = r.nextDouble() * 16 - 8, z = r.nextDouble() * 16 - 8, goc = 0;
			if (Math.hypot(x, z) < 1) x += 3;
			boolean[] vo = new boolean[MdKyNetherCoNgucVuong.SO_KHOA];
			int soVo = 0;
			for (int k = 0; k < nhat && soVo < vo.length; k++) {
				double khoa = 0, nx = 0, nz = 0;
				for (int j = 0; j < nhip; j++) {
					boolean daKhoa = j >= nhip - MdKyNetherCoNgucVuong.KHOA_HUONG;
					if (!daKhoa) goc = Math.atan2(z, x);
					if (biet && !daKhoa) {
						double gan = 1e9;
						for (int n = 0; n < vo.length; n++) {
							double gk = MdKyNetherCoNgucVuong.gocKhoa(g0, n), d = Math.hypot(Math.cos(gk) * 5 - x, Math.sin(gk) * 5 - z);
							if (!vo[n] && d < gan) {
								gan = d;
								khoa = gk;
							}
						}
						double b = Math.min(DI, gan) / Math.max(gan, 1e-9);
						x += (Math.cos(khoa) * 5 - x) * b;
						z += (Math.sin(khoa) * 5 - z) * b;
					} else if (biet && j >= nhip - MdKyNetherCoNgucVuong.KHOA_HUONG + CHAM) { // bước ngang về phía khoá sáng kế bên
						if (nx == 0 && nz == 0) {
							double phia = 1, it = 1e9;
							for (int n = 0; n < vo.length; n++) {
								double gk = Math.IEEEremainder(MdKyNetherCoNgucVuong.gocKhoa(g0, n) - goc, Math.PI * 2);
								if (!vo[n] && Math.abs(gk) > 0.4 && Math.abs(gk) < it) {
									it = Math.abs(gk);
									phia = Math.signum(gk);
								}
							}
							nx = -Math.sin(goc) * phia;
							nz = Math.cos(goc) * phia;
						}
						x += nx * DI;
						z += nz * DI;
					}
				}
				boolean hai = MdKyNetherCoNgucVuong.haiDau(soVo);
				tong++;
				if (MdKyNetherCoNgucVuong.trungXich(x, z, goc, rong, hai)) trung++;
				for (int n = 0; n < vo.length; n++) if (!vo[n] && MdKyNetherCoNgucVuong.voKhoa(goc, MdKyNetherCoNgucVuong.gocKhoa(g0, n), rong, hai)) {
					vo[n] = true;
					soVo++;
				}
			}
			itNhat = Math.min(itNhat, soVo);
			nhieu = Math.max(nhieu, soVo);
		}
		return new int[] {itNhat, trung, tong, nhieu};
	}

	/** Trả {số lượt vỡ đủ bảy, số cú trúng}. Mỗi cú chọn hướng tới kịp mà vỡ nhiều khoá nhất, chạy 0,26 khối mỗi tick (người thật 0,28), vẫn chậm 6 tick lúc xích khoá hướng. */
	private static int[] chayTinh(double rong, int nhip, int nhat) {
		Random r = new Random(5);
		double di = 0.26;
		int mo = nhip - MdKyNetherCoNgucVuong.KHOA_HUONG, du = 0, trung = 0;
		for (int lan = 0; lan < 200; lan++) {
			double g0 = r.nextDouble() * 6.28, x = 3 + r.nextDouble() * 5, z = r.nextDouble() * 16 - 8, goc = 0;
			boolean[] vo = new boolean[MdKyNetherCoNgucVuong.SO_KHOA];
			int soVo = 0;
			for (int k = 0; k < nhat && soVo < vo.length; k++) {
				boolean hai = MdKyNetherCoNgucVuong.haiDau(soVo);
				double nhieu = -1e9, tx = x, tz = z;
				for (int d = 0; d < 360; d += 2) {
					double g = Math.toRadians(d), xa = Math.hypot(Math.cos(g) * 5 - x, Math.sin(g) * 5 - z);
					int so = 0;
					for (int n = 0; n < vo.length; n++) if (!vo[n] && MdKyNetherCoNgucVuong.voKhoa(g, MdKyNetherCoNgucVuong.gocKhoa(g0, n), rong - 0.2, hai)) so++;
					double diem = so == 0 ? -1e9 : (xa <= di * (mo - 1) ? so * 100 : -100) - xa;
					if (diem <= nhieu) continue;
					nhieu = diem;
					tx = Math.cos(g) * 5;
					tz = Math.sin(g) * 5;
				}
				for (int j = 0; j < mo; j++) {
					goc = Math.atan2(z, x);
					double[] b = MdKyNetherVanHonChung.buoc(x, z, tx, tz, di, 0);
					x = b[0];
					z = b[1];
				}
				double phia = 1, it = 1e9;
				for (int n = 0; n < vo.length; n++) {
					double lech = Math.IEEEremainder(MdKyNetherCoNgucVuong.gocKhoa(g0, n) - goc, Math.PI * 2);
					if (vo[n] || Math.abs(lech) < 0.4 || Math.abs(lech) >= it) continue;
					it = Math.abs(lech);
					phia = Math.signum(lech);
				}
				double buoc = (MdKyNetherCoNgucVuong.KHOA_HUONG - CHAM) * di * phia;
				x -= Math.sin(goc) * buoc;
				z += Math.cos(goc) * buoc;
				if (MdKyNetherCoNgucVuong.trungXich(x, z, goc, rong, hai)) trung++;
				for (int n = 0; n < vo.length; n++) if (!vo[n] && MdKyNetherCoNgucVuong.voKhoa(goc, MdKyNetherCoNgucVuong.gocKhoa(g0, n), rong, hai)) {
					vo[n] = true;
					soVo++;
				}
			}
			if (soVo == vo.length) du++;
		}
		return new int[] {du, trung};
	}
}
