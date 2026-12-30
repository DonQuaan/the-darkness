package dq2uyhiep;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;

/** Công thức Uy Hiếp trên số thật ở bang/uyhiep.json. */
public class ThuCongThuc {
	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject tep = Kho2.mot("bang", "uyhiep");
		CongThuc.So s = CongThuc.So.doc(tep);
		Kiem.dung("doc duoc tep so that", s != CongThuc.So.TRUNG_TINH, tep == null ? "thieu tep" : "co tep");

		// mốc: cách tính phải ra lại hai hằng cũ của đồ sắt, rồi mới tin hai hằng của netherite
		double sat = CongThuc.giamGiap(15, 0, s.donThu()), neth = CongThuc.giamGiap(20, 12, s.donThu());
		Kiem.gan("do sat ra lai 9,6", 6 * 1.6, 9.6, 1e-9);
		Kiem.gan("do sat ra lai 36", 20 / (1 - sat), 36, 0.5);
		Kiem.gan("moc cong la kiem netherite", s.mocCong(), 8 * 1.6, 0.01);
		Kiem.gan("moc thu la bo netherite, 20 mau", s.mocThu(), s.doBen(20, neth), 0.1);
		Kiem.gan("Bao Ve IV du bo giam 64 %", CongThuc.giamBaoVe(16), 0.64, 1e-9);
		Kiem.gan("gop 50 % va 50 % la 75 %", CongThuc.gopGiam(0.5, 0.5), 0.75, 1e-9);

		Kiem.gan("giap mong truoc don lon van giam mot phan nam so giap", CongThuc.giamGiap(10, 0, 40), 0.08, 1e-9);
		Kiem.gan("giap day toi da giam 80 %", CongThuc.giamGiap(60, 20, 8), 0.8, 1e-9);
		Kiem.gan("Bao Ve qua 20 diem khong giam them", CongThuc.giamBaoVe(35), 0.8, 1e-9);
		Kiem.gan("nguoi moc la 100 diem", CongThuc.diem(1, 1), 100, 1e-9);
		Kiem.gan("cong gap 4, thu bang moc la 200 diem", CongThuc.diem(4, 1), 200, 1e-9);
		Kiem.gan("nguoi moc ha con 20 mau trong 1,56 giay", CongThuc.giayHa(20, s.mocCong(), s, 0.7), 1.5625, 1e-9);
		Kiem.dung("khong co suc danh thi khong bao gio ha duoc", CongThuc.giayHa(20, 0, s, 0.7) == Double.POSITIVE_INFINITY, "");

		// lịch
		double[][] lich = {{0, 0.28}, {29.9, 0.28}, {30, 0.42}, {59.9, 0.42}, {60, 0.56}, {89.9, 0.56}, {90, 0.70}, {400, 0.70}};
		for (double[] l : lich) Kiem.gan("mu ngay " + l[0], s.mu(l[0]), l[1], 1e-9);
		Kiem.gan("ngay am hoac NaN thi khong kho them", s.mu(-1) + s.mu(Double.NaN), 0, 0);
		double mu = s.mu(400);

		// người yếu và người mốc
		for (double c : new double[] {0, 0.1, 0.75, 0.999, 1}) {
			Kiem.gan("nguoi yeu " + c + " duoc 1,0", CongThuc.dai(c, mu), 1, 0);
			Kiem.gan("nguoi yeu " + c + " chiu 1,0", CongThuc.dau(c, mu), 1, 0);
		}
		Kiem.gan("bo netherite tran la 1,0", CongThuc.dai(s.c(8 * 1.6), mu) * CongThuc.dau(s.t(s.doBen(20, neth)), mu), 1, 0);

		// mạnh gấp 10: ở mũ cuối 0,70 là 10^-0,3 = 0,501, tức một nửa khi làm tròn hai chữ số
		double moc = CongThuc.giayHa(20, s.mocCong(), s, mu), manh = CongThuc.giayHa(20, 10 * s.mocCong(), s, mu);
		Kiem.dung("manh gap 10 ha quai mat 1/4 toi 1/2 thoi gian", manh / moc >= 0.25 && Math.round(manh / moc * 100) <= 50, manh / moc);
		double truoc = 0;
		for (CongThuc.Buoc b : s.lich()) {
			double r = CongThuc.giayHa(20, 10 * s.mocCong(), s, b.mu()) / CongThuc.giayHa(20, s.mocCong(), s, b.mu());
			Kiem.dung("mu " + b.mu() + ": kho dan len, manh van nhanh hon", r > truoc && r < 0.6, r);
			truoc = r;
		}
		boolean tang = true;
		for (double c = 0.1; c < 500; c *= 1.1) {
			tang &= CongThuc.giayHa(20, c * 1.1 * s.mocCong(), s, mu) < CongThuc.giayHa(20, c * s.mocCong(), s, mu);
			tang &= c * 1.1 / CongThuc.dau(c * 1.1, mu) > c / CongThuc.dau(c, mu);
		}
		Kiem.dung("moi muc suc: manh them thi ha nhanh hon va chiu lau hon", tang, "0,1 toi 500");
		Kiem.gan("bang da duyet: gap 5 thi dai 3,09", CongThuc.dai(5, 0.7), 3.09, 0.005);

		// nén, bảng ở đề xuất 2 mục 6.3
		double[][] nen = {{0.1, 0.1}, {0.2, 0.2}, {0.3, 0.288}, {0.5, 0.411}, {1, 0.546}, {2, 0.596}, {5, 0.6}};
		for (double[] n : nen) Kiem.gan("nen don " + n[0], CongThuc.nen(n[0], s, false), n[1], 0.001);
		Kiem.gan("chieu bao truoc cham tran 85 %", CongThuc.nen(50, s, true), 0.85, 1e-9);
		Kiem.gan("don vo cuc van khong qua 60 %", CongThuc.nen(Double.POSITIVE_INFINITY, s, false), 0.6, 1e-9);
		Kiem.dung("bao truoc luon nang hon don thuong", CongThuc.nen(1, s, true) > CongThuc.nen(1, s, false), CongThuc.nen(1, s, true));
		Kiem.gan("don von nang hon tran thi giu nguyen", CongThuc.nenDon(18, 40, 20, s, false), 18, 1e-9);
		Kiem.gan("don khong bi 2.0 lam nang them thi giu nguyen", CongThuc.nenDon(18, 15, 20, s, false), 15, 1e-9);
		Kiem.gan("don bi day len gap 5 mau thi con 12 tren 20", CongThuc.nenDon(5, 100, 20, s, false), 12, 0.01);

		// số xấu
		double[] xau = {0, -5, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
		boolean sach = true;
		for (double x : xau) for (double y : xau) {
			for (double v : new double[] {CongThuc.dai(s.c(x), y), CongThuc.dau(s.t(x), y), CongThuc.diem(x, y), CongThuc.nen(x, s, true), CongThuc.nenDon(x, y, x, s, false), s.doBen(x, y), s.sucDanh(x, y), CongThuc.giamGiap(x, y, x), CongThuc.gopGiam(x, y)})
				sach &= Double.isFinite(v) && v >= 0;
			sach &= !Double.isNaN(CongThuc.giayHa(x, y, s, mu));
		}
		Kiem.dung("dau vao 0, am, NaN, vo cuc khong ra NaN", sach, "25 cap");
		Kiem.dung("giam 100 % khong ra vo cuc", Double.isFinite(s.doBen(20, 1)), s.doBen(20, 1));

		// sàn theo đồ
		Kiem.gan("danh nhe khong giau duoc do manh", s.sucDanh(3, 100), 70, 1e-9);
		Kiem.gan("do duoc cao hon thi lay so do", s.sucDanh(90, 100), 90, 1e-9);

		// tệp số thiếu hoặc hỏng
		Kiem.dung("thieu tep thi trung tinh", CongThuc.So.doc(null) == CongThuc.So.TRUNG_TINH, "");
		for (String[] x : new String[][] {{"mu tu 1 tro len", "lich", "[{\"tu_ngay\":0,\"mu\":1.2}]"}, {"thieu khoa", "moc", "{\"cong\":12.8}"}, {"thieu nhom", "nen", "null"}}) {
			JsonObject o = tep.deepCopy();
			o.add(x[1], JsonParser.parseString(x[2]));
			Kiem.dung(x[0] + " thi trung tinh", CongThuc.So.doc(o) == CongThuc.So.TRUNG_TINH, x[1]);
		}
		for (String[] x : new String[][] {{"giu_phut", "3000000000"}, {"giu_phut", "0"}, {"cua_so_giay", "0.4"}, {"cua_so_giay", "100000000"}, {"tut_phut", "1"}, {"giam_toi_da", "1"}}) {
			JsonObject o = tep.deepCopy();
			o.getAsJsonObject("do").add(x[0], JsonParser.parseString(x[1]));
			Kiem.dung(x[0] + " = " + x[1] + " thi trung tinh", CongThuc.So.doc(o) == CongThuc.So.TRUNG_TINH, "");
		}
		CongThuc.So k = CongThuc.So.TRUNG_TINH;
		Kiem.gan("trung tinh: nguoi manh van 1,0", CongThuc.dai(k.c(9999), k.mu(400)), 1, 0);
		Kiem.xong();
	}
}
