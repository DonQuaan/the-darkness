package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.List;

/** Chép Lại Ngươi: sách chọn đúng thói quen; năm đòn trả mỗi đòn một chỗ né, đứng đúng thì yên, đứng sai thì trúng; một mình đi bộ luôn kịp né. */
public class ThuThuThu {
	private static final double DI = 0.2158;
	private static JsonObject so;

	private static double so(String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static double[] viec(double chem, double ban, double doKhien, double chay, double an) {
		return new double[] {chem, ban, doKhien, chay, an};
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_the_end_thu_thu");
		so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) so("nhip", muc), chuong = (int) so("chuong", muc);
			double gan = so("gan", muc), rong = so("rong", muc), goc = so("goc", muc), dau = so("dau", muc), sat = so("sat", muc);
			// chém: vòng quanh boss
			Kiem.dung(muc + ": tra chem, lui khoi vong thi yen, dung gan thi trung", !MdKyTheEndThuThu.trungChem(gan, 0, gan) && MdKyTheEndThuThu.trungChem(1, 1, gan) && MdKyTheEndThuThu.trungChem(gan - 0.5, 0, gan), gan);
			Kiem.dung(muc + ": tra chem, di bo tu chan boss ra kip", gan / DI <= nhip, gan / DI);
			// bắn: vệt thẳng về phía người, hướng +z
			Kiem.dung(muc + ": tra ban, dung nguyen tren vet thi trung", MdKyTheEndThuThu.trungBan(0, 8, 0, 1, rong) && MdKyTheEndThuThu.trungBan(rong * 0.9, 15, 0, 1, rong), rong);
			Kiem.dung(muc + ": tra ban, buoc ngang hoac dung sau boss thi yen", !MdKyTheEndThuThu.trungBan(rong + 0.3, 8, 0, 1, rong) && !MdKyTheEndThuThu.trungBan(0, -3, 0, 1, rong), rong);
			Kiem.dung(muc + ": tra ban, vet khoa roi moi buoc ngang van kip", (rong + 0.3) / DI + 6 <= MdKyTheEndThuThu.KHOA, (rong + 0.3) / DI);
			// đỡ khiên: quạt trước mặt
			Kiem.dung(muc + ": tra do, truoc mat thi trung", MdKyTheEndThuThu.trungDo(0, 3, 0, 1, goc) && MdKyTheEndThuThu.trungDo(2, 4, 0, 1, goc), goc);
			Kiem.dung(muc + ": tra do, sau lung, ngang suon hoac ngoai tam thi yen", !MdKyTheEndThuThu.trungDo(0, -2, 0, 1, goc) && !MdKyTheEndThuThu.trungDo(3, 0, 0, 1, goc) && !MdKyTheEndThuThu.trungDo(0, MdKyTheEndThuThu.TAM_DO + 0.5, 0, 1, goc), goc);
			double xaNhat = 0;
			for (double d = 0.5; d <= MdKyTheEndThuThu.TAM_DO; d += 0.1) xaNhat = Math.max(xaNhat, Math.min(d, MdKyTheEndThuThu.TAM_DO - d));
			Kiem.dung(muc + ": tra do, tu bat ky dau truoc mat di bo van thoat", (xaNhat + 0.5) / DI <= nhip, (xaNhat + 0.5) / DI);
			// chạy: dấu chân cũ
			List<double[]> buoc = List.of(new double[] {0, 0}, new double[] {2.2, 0}, new double[] {4.4, 0});
			Kiem.dung(muc + ": tra chay, dung tren dau chan cu thi trung, cho chua di thi yen", MdKyTheEndThuThu.trungChay(2.2, 0.5, buoc, dau) && !MdKyTheEndThuThu.trungChay(2.2, dau + 0.1, buoc, dau) && !MdKyTheEndThuThu.trungChay(0, 0, List.of(), dau), dau);
			Kiem.dung(muc + ": tra chay, buoc ngang khoi loi cu kip", (dau + 0.1) / DI <= nhip, dau / DI);
			// ăn uống: áp sát
			Kiem.dung(muc + ": tra an, sat chan boss thi yen, dung xa thi trung", !MdKyTheEndThuThu.trungAn(sat, 0, sat) && MdKyTheEndThuThu.trungAn(sat + 1, 0, sat) && MdKyTheEndThuThu.trungAn(12, 0, sat) && !MdKyTheEndThuThu.trungAn(MdKyTheEndThuThu.NGOAI + 1, 0, sat), sat);
			double giua = (MdKyTheEndThuThu.NGOAI - sat) / 2;
			Kiem.dung(muc + ": tra an, tu cho xa nhat di bo vao hoac ra van kip", giua / DI <= nhip, giua / DI);

			int tong = MdKyTheEndThuThu.tong(bao, chuong, nhip);
			Kiem.dung(muc + ": dai 8 toi 14 giay", tong >= 160 && tong <= 280, tong / 20.0);
		}
		// sách chọn thói quen
		Kiem.dung("mot nguoi chem nhieu nhat", MdKyTheEndThuThu.nhieuNhat(MdKyTheEndThuThu.gop(List.of(viec(4, 2, 0, 1, 0))), -1) == MdKyTheEndThuThu.CHEM, "4/2/1");
		Kiem.dung("khong ai lam gi thi trang trang", MdKyTheEndThuThu.nhieuNhat(MdKyTheEndThuThu.gop(List.of(viec(0, 0, 0, 0.2, 0))), MdKyTheEndThuThu.CHAY) == -1 && MdKyTheEndThuThu.nhieuNhat(MdKyTheEndThuThu.gop(List.of()), 2) == -1, "-1");
		Kiem.dung("mot nguoi bam nhanh khong quyet thay hai ban", MdKyTheEndThuThu.nhieuNhat(MdKyTheEndThuThu.gop(List.of(viec(40, 0, 0, 0, 0), viec(0, 2, 0, 0, 0), viec(0, 4, 0, 1, 0))), -1) == MdKyTheEndThuThu.BAN, "1 chem, 2 ban");
		Kiem.dung("ngang nhau thi giu thoi quen cu", MdKyTheEndThuThu.nhieuNhat(viec(1, 1, 0, 0, 0), MdKyTheEndThuThu.BAN) == MdKyTheEndThuThu.BAN && MdKyTheEndThuThu.nhieuNhat(viec(1, 1, 0, 0, 0), MdKyTheEndThuThu.CHEM) == MdKyTheEndThuThu.CHEM
			&& MdKyTheEndThuThu.nhieuNhat(viec(1, 1, 0, 0, 0), MdKyTheEndThuThu.AN) == MdKyTheEndThuThu.CHEM, "hoa");
		Kiem.dung("doi kieu thi trang lech, giu kieu hay dung khong thi khong tinh", MdKyTheEndThuThu.khongKhop(0, 1) && !MdKyTheEndThuThu.khongKhop(1, 1) && !MdKyTheEndThuThu.khongKhop(1, -1), "lech");
		// chơi thử trọn chiêu: chép dần từng chương như trong trận
		Kiem.dung("chem mai mot kieu thi khong trang nao lech", choi(viec(3, 0, 0, 0, 0), viec(5, 0, 0, 1, 0), viec(5, 0, 0, 0, 0), viec(4, 1, 0, 0, 0)) == 0, 0);
		Kiem.dung("luan phien hai kieu la du de moi trang deu lech", choi(viec(3, 0, 0, 0, 0), viec(1, 4, 0, 0, 0), viec(4, 0, 0, 1, 0), viec(0, 0, 3, 1, 0)) == 3, 3);
		// dấu chân chia đều cho đội đông
		List<double[]> nam = List.of(new double[] {0, 0, 0}, new double[] {3, 0, 0}, new double[] {6, 0, 0}, new double[] {9, 0, 0}, new double[] {12, 0, 0});
		List<double[]> mot = List.of(new double[] {50, 50, 0});
		List<double[]> chon = MdKyTheEndThuThu.chonBuoc(List.of(nam, nam, nam, mot), MdKyTheEndThuThu.BUOC_DOI);
		Kiem.dung("doi dong: khong qua tran ma nguoi cuoi van co dau chan", chon.size() == MdKyTheEndThuThu.BUOC_DOI && MdKyTheEndThuThu.trungChay(50, 50, chon, 1.6), chon.size());
		Kiem.dung("mot minh giu du dau chan, khong ai thi rong", MdKyTheEndThuThu.chonBuoc(List.of(nam), MdKyTheEndThuThu.BUOC_DOI).size() == 5 && MdKyTheEndThuThu.chonBuoc(List.of(), 12).isEmpty() && MdKyTheEndThuThu.chonBuoc(List.of(nam), 0).isEmpty(), 5);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Âm\",\"st\":13}").getAsJsonObject(), He.cua("tich"));
		boolean co = true;
		for (String k : new String[] {"chuong", "nhip", "gan", "rong", "goc", "dau", "sat", "mau_boss"}) co &= l.p.co(k);
		Kiem.dung("tep khai du moi tham so chieu can", co && l.st == 13 && l.bao >= 30 && l.p.nguyen("chuong") == 3, l.bao);
		Kiem.xong();
	}

	/** Số trang lệch khi đội làm lần lượt từng việc: chương đầu là lúc báo, mỗi chương sau vừa trả trang trước vừa chép trang mới. */
	private static int choi(double[]... chuong) {
		int tra = MdKyTheEndThuThu.nhieuNhat(MdKyTheEndThuThu.gop(List.of(chuong[0])), -1), lech = 0;
		for (int j = 1; j < chuong.length; j++) {
			int nay = MdKyTheEndThuThu.nhieuNhat(MdKyTheEndThuThu.gop(List.of(chuong[j])), tra);
			if (MdKyTheEndThuThu.khongKhop(tra, nay)) lech++;
			tra = nay;
		}
		return lech;
	}
}
