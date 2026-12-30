package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Random;

/** Soái Ấn: ba nấc dồn đều có chỗ né trong tầm đi bộ, đứng im thì trúng, và một người chạy thử vừa né vừa chém vẫn làm ấn rực kịp giờ. */
public class ThuDaiSoai {
	private static final double DI = 0.2;
	/** Thấy hình xong chừng này tick mới nhấc chân. */
	private static final int CHAM = 6;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_san_chuong_dai_soai"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) lay(so, "nhip", muc);
			double r = lay(so, "ban_kinh", muc);
			hinh(muc, r);
			neDuoc(muc, r);
			int dai = MdKySanChuongDaiSoai.daiNhat(bao, nhip), ngan = MdKySanChuongDaiSoai.lucNo(MdKySanChuongDaiSoai.soLoat(bao, nhip) - 1, bao, nhip) + MdKySanChuongDaiSoai.KET;
			Kiem.dung(muc + ": ca chieu 8 toi 14 giay", ngan >= 160 && dai <= 280, ngan + ".." + dai);
			Kiem.dung(muc + ": moi loat bao tu 24 tick, hinh loat sau khong de len loat truoc", MdKySanChuongDaiSoai.KHOA >= 24 && nhip > MdKySanChuongDaiSoai.KHOA && bao >= MdKySanChuongDaiSoai.KHOA, nhip);
			int[] k = chayThu(bao, nhip, r, lay(so, "can", muc));
			Kiem.dung(muc + ": mot minh vua ne vua chem van lam an ruc kip", k[0] >= 180, k[0] + "/200 luot");
			Kiem.dung(muc + ": mot minh trung duoi mot phan nam muoi so loat", k[1] * 50 <= k[2], k[1] + "/" + k[2]);
		}
		nong();
		bay();
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Kỳ\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("tuong") == 3, l.bao);
		Kiem.dung("chu ky cua dung con", "san_chuong_dai_soai".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void hinh(String muc, double r) {
		double[] khong = {}, mot = {0.7};
		boolean dungIm = true;
		for (int n = 0; n <= 2; n++) dungIm &= MdKySanChuongDaiSoai.trung(0, 0, n, r, n == 0 ? khong : mot, 0.2, 3);
		Kiem.dung(muc + ": giu an dung im thi nac nao cung trung", dungIm, r);
		Kiem.dung(muc + ": nac mot, buoc khoi vong chan la yen", !MdKySanChuongDaiSoai.trung(r + 0.4, 0, 0, r, khong, 0, 0), r);
		double x = Math.cos(0.7) * 5, z = Math.sin(0.7) * 5;
		Kiem.dung(muc + ": dung tren duong giao thi trung, ca hai phia; buoc ngang la yen", MdKySanChuongDaiSoai.trung(x, z, 1, r, mot, 0, 0) && MdKySanChuongDaiSoai.trung(-x, -z, 1, r, mot, 0, 0)
			&& !MdKySanChuongDaiSoai.trung(-z, x, 1, r, mot, 0, 0), 5);
		Kiem.dung(muc + ": ha het pho tuong thi het giao", !MdKySanChuongDaiSoai.trung(x, z, 1, r, khong, 0, 0), 0);
		boolean vay = true, cua = true;
		for (int i = 0; i < MdKySanChuongDaiSoai.SO_VAY; i++) {
			double g = MdKySanChuongDaiSoai.gocVay(0.2, i);
			boolean dinh = false;
			for (double xa = 3; xa <= 6; xa += 0.2) dinh |= MdKySanChuongDaiSoai.trung(Math.cos(g) * xa, Math.sin(g) * xa, 2, r, khong, 0.2, 3);
			if (i == 3) cua &= !dinh;
			else vay &= dinh;
		}
		Kiem.dung(muc + ": vong vay bit bay phia, cua ho di thang ra duoc", vay && cua, 3);
	}

	/** Bốc ngẫu nhiên hướng giáo, vòng vây, cửa hở: từ chỗ bị khoá luôn có chỗ yên đi bộ kịp tới. */
	private static void neDuoc(String muc, double r) {
		Random rd = new Random(5);
		for (int nong = 0; nong <= 2; nong++) {
			int ket = 0;
			for (int n = 0; n < 2000; n++) {
				double[] g = giao(rd, nong == 0 ? 0 : 3);
				if (choYen(0, 0, nong, r, g, rd.nextDouble() * 6.28, rd.nextInt(8), (MdKySanChuongDaiSoai.KHOA - CHAM) * DI, 0, 0, 99) == null) ket++;
			}
			Kiem.dung(muc + ": nac " + nong + " luon co cho yen trong tam di bo", ket == 0, ket + " ket tren 2000");
		}
	}

	private static double[] giao(Random rd, int n) {
		double[] g = new double[n];
		for (int i = 0; i < n; i++) g[i] = rd.nextDouble() * 6.28;
		return g;
	}

	/** Chỗ yên gần nhất trong tầm; ưu tiên chỗ còn cách (bx, bz) không quá giu để chém tiếp được. */
	private static double[] choYen(double x, double z, int nong, double r, double[] g, double goc0, int cua, double tam, double bx, double bz, double giu) {
		double[] tam2 = null;
		for (double xa = 0; xa <= tam; xa += 0.1) for (int h = 0; h < 64; h++) {
			double dx = x + Math.cos(h * Math.PI / 32) * xa, dz = z + Math.sin(h * Math.PI / 32) * xa;
			if (MdKySanChuongDaiSoai.trung(dx, dz, nong, r, g, goc0, cua)) continue;
			if (Math.hypot(dx - bx, dz - bz) <= giu) return new double[] {dx, dz};
			if (tam2 == null) tam2 = new double[] {dx, dz};
		}
		return tam2;
	}

	/**
	 * Một người: hạ phó tướng đeo ấn ở tick 55, nhặt ấn, chạy lại gần đại soái, mỗi 13 tick chém một nhát khi trong tầm 3,6 khối, thấy hình thì né.
	 * Hai phó tướng: một đã ngã, còn một đường giáo. Trả {số lượt ấn rực trước loạt cuối, số lần trúng, số loạt}.
	 */
	private static int[] chayThu(int bao, int nhip, double r, double can) {
		Random rd = new Random(9);
		int ruc = 0, trung = 0, tong = 0;
		for (int lan = 0; lan < 200; lan++) {
			double x = 7, z = 0, tx = 0, tz = 0, tich = 0, goc0 = 0;
			double gt = 2.1 + rd.nextDouble() * 2, qx = Math.cos(gt) * 7, qz = Math.sin(gt) * 7;
			double[] g = {}, toi = null;
			int giu = 0, nong = 0, cua = 0, chem = 0;
			boolean xong = false;
			int so = MdKySanChuongDaiSoai.soLoat(bao, nhip);
			for (int i = 0; i <= MdKySanChuongDaiSoai.lucNo(so - 1, bao, nhip) && !xong; i++) {
				if (i >= 55) giu++;
				int k = i <= bao ? 0 : (i - bao + nhip - 1) / nhip, con = bao + k * nhip - i;
				if (con == MdKySanChuongDaiSoai.KHOA) {
					tx = x;
					tz = z;
					nong = MdKySanChuongDaiSoai.nong(giu);
					g = nong == 0 ? new double[0] : new double[] {Math.atan2(tz - qz, tx - qx)};
					goc0 = rd.nextDouble() * 6.28;
					cua = rd.nextInt(8);
				}
				if (con == MdKySanChuongDaiSoai.KHOA - CHAM) toi = choYen(0, 0, nong, r, g, goc0, cua, (MdKySanChuongDaiSoai.KHOA - CHAM) * DI, -tx, -tz, 3.4);
				double dx = 0, dz = 0;
				if (con < MdKySanChuongDaiSoai.KHOA - CHAM && toi != null) {
					dx = tx + toi[0] - x;
					dz = tz + toi[1] - z;
				} else if (Math.hypot(x, z) > 2.6 && i >= 55) {
					dx = -x;
					dz = -z;
				}
				double d = Math.hypot(dx, dz), b = Math.min(DI, d);
				if (d > 1e-6) {
					x += dx / d * b;
					z += dz / d * b;
				}
				if (i >= 55 && --chem <= 0 && Math.hypot(x, z) <= 3.6) {
					chem = 13;
					tich += MdKySanChuongDaiSoai.suc(1, MdKySanChuongDaiSoai.nong(giu));
					xong = tich >= can;
				}
				if (con == 0) {
					tong++;
					if (MdKySanChuongDaiSoai.trung(x - tx, z - tz, nong, r, g, goc0, cua)) trung++;
					toi = null;
				}
			}
			if (xong) ruc++;
		}
		return new int[] {ruc, trung, tong};
	}

	private static void nong() {
		int nac = MdKySanChuongDaiSoai.NAC;
		Kiem.dung("giu cang lau cang nong, co tran", MdKySanChuongDaiSoai.nong(0) == 0 && MdKySanChuongDaiSoai.nong(nac - 1) == 0 && MdKySanChuongDaiSoai.nong(nac) == 1 && MdKySanChuongDaiSoai.nong(nac * 9) == 2, nac);
		Kiem.dung("nong thi nhat chem nang hon, bam lia lia khong loi", MdKySanChuongDaiSoai.suc(1, 2) == 2 && MdKySanChuongDaiSoai.suc(VatCham.nhat(0.3), 2) * 2 < MdKySanChuongDaiSoai.suc(VatCham.nhat(1), 2), 2);
		Kiem.dung("mot minh hai pho tuong, mau tuong theo so nguoi", MdKySanChuongDaiSoai.soTuong(3, 1) == 2 && MdKySanChuongDaiSoai.soTuong(3, 4) == 3 && MdKySanChuongDaiSoai.mauTuong(20, 3) == 40, 40);
	}

	private static void bay() {
		int c = MdKySanChuongDaiSoai.CUI, m = MdKySanChuongDaiSoai.MO;
		Kiem.dung("danh som khong an, dung luc cham an thi an, muon thi thoi", MdKySanChuongDaiSoai.xetBay(c - m - 1) == -1 && MdKySanChuongDaiSoai.xetBay(c - m) == 0 && MdKySanChuongDaiSoai.xetBay(c - 1) == 0 && MdKySanChuongDaiSoai.xetBay(c) == 1, m);
		Kiem.dung("bao vong quat tu 24 tick, nguoi danh sat vuot thi hut ca cua so", c >= 24 && MdKySanChuongDaiSoai.PHAT > m - 1 && m >= 12, c);
	}
}
