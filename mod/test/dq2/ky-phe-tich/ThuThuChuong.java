package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Random;

/** Ngày Không Trôi: mỗi canh trúng đúng chỗ, lúc nào cũng có đường né kịp, và chạy thử cả chiêu với một người vừa gõ chuông vừa né. */
public class ThuThuChuong {
	/** Chạy bộ của người chơi (thật là 0,28), số tick ngẩn ra trước khi phản ứng, tầm với tới chuông. */
	private static final double CHAY = 0.25, VOI = 2.8;
	private static final int NGAN = 8;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_phe_tich_thu_chuong"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		thuTu();
		nang();
		pho();
		bien();
		Kiem.dung("moi canh deu bao tu 24 tick", MdKyPheTichThuChuong.KHOA >= 24, MdKyPheTichThuChuong.KHOA);
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) lay(so, "nhip", muc), hoi = MdKyPheTichThuChuong.soHoi(bao, (int) lay(so, "so", muc), nhip);
			double den = lay(so, "den", muc);
			dem(muc, den);
			int dai = bao + hoi * nhip + MdKyPheTichThuChuong.KET;
			Kiem.dung(muc + ": 8 toi 14 giay, du ba canh", dai >= 160 && dai <= 280 && hoi >= 3 && nhip > MdKyPheTichThuChuong.KHOA, dai + " tick, " + hoi + " hoi");
			xaNhat(muc, den);
			int[] biet = {0, 0}, im = {0, 0};
			for (int n = 0; n < 300; n++) {
				choi(new Random(n), bao, nhip, hoi, den, true, biet);
				choi(new Random(n), bao, nhip, hoi, den, false, im);
			}
			Kiem.dung(muc + ": mot minh biet choi thi tron ngay it nhat 8 phan 10", biet[0] >= 240, biet[0] + "/300");
			Kiem.dung(muc + ": mot minh vua go chuong vua ne, trung khong qua 1 phan 50", biet[1] * 50 <= 300 * hoi, biet[1] + "/" + 300 * hoi);
			Kiem.dung(muc + ": dung im thi khong bao gio tron ngay va an don nhieu", im[0] == 0 && im[1] * 3 >= 300 * hoi, im[1] + "/" + 300 * hoi);
		}
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Canh\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("quang"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("so") == 4, l.bao);
		Kiem.dung("bao dai 90 tick van khong qua 14 giay", 90 + MdKyPheTichThuChuong.soHoi(90, 4, 56) * 56 + MdKyPheTichThuChuong.KET <= 280, MdKyPheTichThuChuong.soHoi(90, 4, 56));
		Kiem.dung("chu ky cua dung con", "phe_tich_thu_chuong".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void thuTu() {
		int d = 0;
		for (int canh : new int[] {0, 1, 2}) d = MdKyPheTichThuChuong.troi(d, canh);
		Kiem.dung("binh minh, hoang hon, nua dem la tron ngay", d == MdKyPheTichThuChuong.SO_CANH, d);
		Kiem.dung("nhay coc thi mat het", MdKyPheTichThuChuong.troi(1, 2) == 0 && MdKyPheTichThuChuong.troi(0, 1) == 0, MdKyPheTichThuChuong.troi(1, 2));
		Kiem.dung("binh minh lai thi mo ngay moi", MdKyPheTichThuChuong.troi(2, 0) == 1, MdKyPheTichThuChuong.troi(2, 0));
		boolean sai = true;
		for (int q = 0; q < 3; q++) for (int bit = 0; bit < 2; bit++) sai &= MdKyPheTichThuChuong.bossChon(q, bit) != q;
		Kiem.dung("loi nhac chi dung chuong can go", MdKyPheTichThuChuong.loiGoi(2, 1).contains("chuông CAM") && MdKyPheTichThuChuong.loiKhoa(0, 1, true).contains("chuông CAM") && !MdKyPheTichThuChuong.loiKhoa(2, 3, true).contains("chuông"), MdKyPheTichThuChuong.loiGoi(2, 1));
		Kiem.dung("boss khong bao gio tu chon dung canh", sai, sai);
	}

	/** Số lạ: báo trước rất dài, chưa tới lúc đoàn chạy, mất đèn, đứng đúng tâm. */
	private static void bien() {
		Kiem.dung("bao dai qua ca chieu van con mot hoi", MdKyPheTichThuChuong.soHoi(500, 4, 54) == 1 && MdKyPheTichThuChuong.soHoi(36, 0, 54) == 1, MdKyPheTichThuChuong.soHoi(500, 4, 54));
		double doi = MdKyPheTichThuChuong.doiPho(0);
		boolean som = false;
		for (double doc = -20; doc <= 20; doc += 0.25) for (int k : new int[] {0, MdKyPheTichThuChuong.QUA + 1}) som |= MdKyPheTichThuChuong.trungPho(doc, 0, 0, doi, k);
		Kiem.dung("hoang hon: doan chua chay hay da chay het thi khong trung ai", !som, som);
		boolean ngoai = false;
		for (int k = 1; k <= MdKyPheTichThuChuong.QUA; k++) ngoai |= MdKyPheTichThuChuong.trungPho(MdKyPheTichThuChuong.NUA_DAI + 0.1, 0, 0, doi, k) || MdKyPheTichThuChuong.trungPho(0, MdKyPheTichThuChuong.PHO * 3, 0, doi, k);
		Kiem.dung("hoang hon: ngoai hai dau loi va ngoai loi cuoi thi yen", !ngoai, ngoai);
		Kiem.dung("nua dem: khong con den nao thi trong lang deu trung, ngoai lang thi yen", MdKyPheTichThuChuong.trungDem(3, 3, new double[3][], 2.8) && !MdKyPheTichThuChuong.trungDem(20.5, 0, new double[0][], 2.8), 2.8);
		Kiem.dung("binh minh: dung tam va goc am khong ra so la", !MdKyPheTichThuChuong.trungNang(0, 0, 0) && MdKyPheTichThuChuong.trungNang(5, 0, -Math.PI * 4) && !MdKyPheTichThuChuong.trungNang(-5, 0, -Math.PI * 4), 0);
	}

	private static void nang() {
		boolean giua = true, khe = true;
		for (double xa = 1.2; xa < 13.5; xa += 0.4) for (int n = 0; n < 3; n++) {
			double g = 0.7 + Math.PI * 2 * n / 3, k = g + Math.PI / 3;
			giua &= MdKyPheTichThuChuong.trungNang(Math.cos(g) * xa, Math.sin(g) * xa, 0.7);
			khe &= !MdKyPheTichThuChuong.trungNang(Math.cos(k) * xa, Math.sin(k) * xa, 0.7);
		}
		Kiem.dung("binh minh: giua quat nang thi trung", giua, giua);
		Kiem.dung("binh minh: trong khe ram thi yen, ke ca sau lung boss", khe, khe);
		Kiem.dung("binh minh: ngoai tam nang thi yen", !MdKyPheTichThuChuong.trungNang(Math.cos(0.7) * 14.5, Math.sin(0.7) * 14.5, 0.7), 14.5);
	}

	private static void pho() {
		double g = 1.1, doi = MdKyPheTichThuChuong.doiPho(8.3);
		double[] tren = tai(g, doi, 4), giua = tai(g, doi + MdKyPheTichThuChuong.PHO / 2, 4), khac = tai(g, doi + MdKyPheTichThuChuong.PHO, -6);
		Kiem.dung("hoang hon: loi chay qua dung nguoi bi nham", Math.abs(doi) <= 2.5 && MdKyPheTichThuChuong.trenPho(tai(g, 8.3, 2)[0], tai(g, 8.3, 2)[1], g, doi), doi);
		int lan = 0, lanKhac = 0;
		boolean yen = true;
		for (int k = 1; k <= MdKyPheTichThuChuong.QUA; k++) {
			if (MdKyPheTichThuChuong.trungPho(tren[0], tren[1], g, doi, k)) lan++;
			if (MdKyPheTichThuChuong.trungPho(khac[0], khac[1], g, doi, k)) lanKhac++;
			yen &= !MdKyPheTichThuChuong.trungPho(giua[0], giua[1], g, doi, k);
		}
		Kiem.dung("hoang hon: dung tren loi thi doan chay qua dung mot lan", lan == 1 && lanKhac == 1, lan + ", " + lanKhac);
		Kiem.dung("hoang hon: dung giua hai loi thi yen", yen, yen);
	}

	/** Chỗ có toạ độ dọc và ngang cho trước theo hướng lối đi. */
	private static double[] tai(double g, double ngang, double doc) {
		return new double[] {doc * Math.cos(g) - ngang * Math.sin(g), doc * Math.sin(g) + ngang * Math.cos(g)};
	}

	private static double[][] den(double goc0) {
		double[][] ra = new double[3][];
		for (int n = 0; n < 3; n++) ra[n] = cuc(MdKyPheTichThuChuong.gocDen(goc0, n), MdKyPheTichThuChuong.XA_CHUONG);
		return ra;
	}

	private static double[] cuc(double g, double xa) {
		return new double[] {Math.cos(g) * xa, Math.sin(g) * xa};
	}

	private static void dem(String muc, double r) {
		double[][] d = den(0.4);
		Kiem.dung(muc + ": nua dem, trong vong den thi yen", !MdKyPheTichThuChuong.trungDem(d[1][0] + r * 0.9, d[1][1], d, r) && !MdKyPheTichThuChuong.trungDem(d[2][0], d[2][1], d, r), r);
		Kiem.dung(muc + ": nua dem, sat boss hay ngoai vong den thi trung", MdKyPheTichThuChuong.trungDem(0, 0, d, r) && MdKyPheTichThuChuong.trungDem(d[0][0] + r + 0.5, d[0][1], d, r), r);
	}

	/** Người đứng xa nhất trong tầm 9 khối vẫn kịp tới chỗ yên sau khi canh khoá. */
	private static void xaNhat(String muc, double den) {
		double nhat = 0;
		double[][] d = den(0);
		for (double xa = 1; xa <= 9; xa += 0.5) for (double g = 0; g < Math.PI * 2; g += 0.1) for (int canh = 0; canh < 3; canh++) {
			double[] o = cuc(g, xa), yen = choYen(o, canh, d, den, 0.3, canh == 1 ? MdKyPheTichThuChuong.doiPho(o[1] * Math.cos(0.3) - o[0] * Math.sin(0.3)) : 0);
			nhat = Math.max(nhat, Math.hypot(yen[0] - o[0], yen[1] - o[1]));
		}
		double kip = (MdKyPheTichThuChuong.KHOA - NGAN) * CHAY;
		Kiem.dung(muc + ": tu 9 khoi tro vao, cho yen gan nhat luon chay kip", nhat <= kip, nhat + " khoi, kip " + kip);
	}

	private static boolean trung(double[] o, int canh, double[][] d, double den, double goc, double doi) {
		return canh == 0 ? MdKyPheTichThuChuong.trungNang(o[0], o[1], goc) : canh == 1 ? MdKyPheTichThuChuong.trenPho(o[0], o[1], goc, doi) : MdKyPheTichThuChuong.trungDem(o[0], o[1], d, den);
	}

	/** Chỗ yên gần nhất quanh người này, dò theo vòng tròn lớn dần như mắt người nhìn hình trên sân. */
	private static double[] choYen(double[] o, int canh, double[][] d, double den, double goc, double doi) {
		if (!trung(o, canh, d, den, goc, doi)) return o;
		for (double r = 0.25; r < 20; r += 0.25) for (int n = 0; n < 48; n++) {
			double[] x = {o[0] + Math.cos(n * Math.PI / 24) * r, o[1] + Math.sin(n * Math.PI / 24) * r};
			if (!trung(x, canh, d, den, goc, doi)) return x;
		}
		return new double[] {99, 99};
	}

	/** Người biết chơi né về phía chuông kế: trong các chỗ yên chạy kịp, lấy chỗ gần chuông ấy nhất. */
	private static double[] yenGanChuong(double[] o, double[] ch, int canh, double[][] d, double den, double goc, double doi) {
		double[] ra = choYen(o, canh, d, den, goc, doi);
		double nhat = Math.hypot(ra[0] - ch[0], ra[1] - ch[1]), kip = (MdKyPheTichThuChuong.KHOA - NGAN - 4) * CHAY;
		for (double r = 0.25; r <= kip; r += 0.25) for (int n = 0; n < 48; n++) {
			double[] x = {o[0] + Math.cos(n * Math.PI / 24) * r, o[1] + Math.sin(n * Math.PI / 24) * r};
			double xa = Math.hypot(x[0] - ch[0], x[1] - ch[1]);
			if (xa >= nhat - 1e-9 || trung(x, canh, d, den, goc, doi)) continue;
			nhat = xa;
			ra = x;
		}
		return ra;
	}

	private static void di(double[] o, double[] toi, double giu) {
		double x = toi[0] - o[0], z = toi[1] - o[1], xa = Math.hypot(x, z), b = Math.min(CHAY, xa - giu);
		if (b <= 0) return;
		o[0] += x / xa * b;
		o[1] += z / xa * b;
	}

	/** ra: {số lượt trọn ngày, số lần trúng}. Cùng trình tự với bản trong game: gõ lúc đã khoá thì để dành cho hồi sau. */
	private static void choi(Random rnd, int bao, int nhip, int hoi, double rDen, boolean biet, int[] ra) {
		double goc0 = rnd.nextDouble() * 7, goc = 0, doi = 0;
		double[][] d = den(goc0);
		double[] o = cuc(rnd.nextDouble() * 7, 3 + rnd.nextDouble() * 5), yen = o;
		int canh = 0, daQua = 0, dat = -1, quet = -1, vuaGo = -99;
		boolean daTrung = false;
		for (int i = 0; i < bao + hoi * nhip + MdKyPheTichThuChuong.KET; i++) {
			if (quet >= 0 && i - quet <= MdKyPheTichThuChuong.QUA && !daTrung && MdKyPheTichThuChuong.trungPho(o[0], o[1], goc, doi, i - quet)) {
				daTrung = true;
				ra[1]++;
			}
			int k = (i - bao) / nhip, j = i < bao ? -1 : (i - bao) % nhip;
			boolean khoa = j >= nhip - MdKyPheTichThuChuong.KHOA;
			int can = khoa ? MdKyPheTichThuChuong.troi(daQua, canh) : daQua; // đang khoá thì nghĩ tới canh sau đó
			if (biet && i >= NGAN) {
				boolean phaiGo = can < 3 && k < hoi && (khoa ? dat != can : j < 0 ? dat != can : canh != can);
				double[] ch = can < 3 ? cuc(MdKyPheTichThuChuong.gocChuong(goc0, can), MdKyPheTichThuChuong.XA_CHUONG) : o;
				if (phaiGo && Math.hypot(ch[0] - o[0], ch[1] - o[1]) <= VOI && i - vuaGo > 10) {
					dat = can;
					vuaGo = i;
				}
				boolean chay = quet >= 0 && i - quet <= MdKyPheTichThuChuong.QUA; // đoàn đang chạy thì đứng yên trong khe
				if (khoa && j >= nhip - MdKyPheTichThuChuong.KHOA + NGAN) di(o, yen, 0);
				else if (phaiGo && !chay) di(o, ch, VOI - 0.3);
			}
			if (i < bao || k >= hoi) continue;
			if (j == 0) canh = MdKyPheTichThuChuong.bossChon(daQua, rnd.nextInt(2));
			if (!khoa && dat >= 0) {
				canh = dat;
				dat = -1;
			}
			if (j == nhip - MdKyPheTichThuChuong.KHOA) {
				goc = canh == 0 ? Math.atan2(o[1], o[0]) : rnd.nextDouble() * 7;
				doi = MdKyPheTichThuChuong.doiPho(MdKyPheTichThuChuong.ngang(o[0], o[1], goc));
				int sau = MdKyPheTichThuChuong.troi(daQua, canh);
				yen = sau == 3 ? choYen(o, canh, d, rDen, goc, doi) : yenGanChuong(o, cuc(MdKyPheTichThuChuong.gocChuong(goc0, sau), MdKyPheTichThuChuong.XA_CHUONG), canh, d, rDen, goc, doi);
			}
			if (j < nhip - 1) continue;
			daTrung = false;
			quet = -1;
			if (canh == 1) quet = i;
			else if (trung(o, canh, d, rDen, goc, doi)) ra[1]++;
			daQua = MdKyPheTichThuChuong.troi(daQua, canh);
			if (daQua == 3) {
				ra[0]++;
				return;
			}
		}
	}
}
