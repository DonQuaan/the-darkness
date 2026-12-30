package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import dqchung.Man;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tinh thông (nấc, trần giờ, hồi chiêu, thứ mở ra), vai phụ, và phần dựng chữ của trang Vai. */
public class ThuVaiTrang {
	private static final long[] MOC = {15, 40, 80, 140, 220, 320, 450, 610, 800, 1000};

	public static void main(String[] a) {
		nac();
		tranGio();
		hoiVaPhu();
		moNac();
		Kiem.moKho();
		soTrongDuLieu();
		trang();
		Kiem.xong();
	}

	static void nac() {
		Kiem.dung("chua co diem la nac 0", TinhThong.nac(0, MOC) == 0 && TinhThong.nac(14, MOC) == 0, "");
		Kiem.dung("dung moc thi len nac", TinhThong.nac(15, MOC) == 1 && TinhThong.nac(39, MOC) == 1 && TinhThong.nac(40, MOC) == 2, "");
		Kiem.dung("nac 5 o 220 diem", TinhThong.nac(219, MOC) == 4 && TinhThong.nac(220, MOC) == 5, "");
		Kiem.dung("nhieu nhat 10 nac", TinhThong.nac(999, MOC) == 9 && TinhThong.nac(1000, MOC) == 10 && TinhThong.nac(Long.MAX_VALUE, MOC) == 10, "");
		Kiem.dung("diem am khong len nac", TinhThong.nac(-5, MOC) == 0, "");
		Kiem.dung("moc dai hon 10 van dung o 10", TinhThong.nac(99, new long[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12}) == 10, "");
	}

	static void tranGio() {
		var c = TinhThong.congCoTran(0, 0, 10, 25, 120);
		Kiem.dung("con tran thi cong du", c.gio() == 0 && c.daNhan() == 25 && c.duoc() == 25, c);
		c = TinhThong.congCoTran(0, 110, 59, 25, 120);
		Kiem.dung("sat tran thi chi cong phan con lai", c.duoc() == 10 && c.daNhan() == 120, c);
		c = TinhThong.congCoTran(0, 120, 59, 3, 120);
		Kiem.dung("het tran thi khong cong", c.duoc() == 0 && c.daNhan() == 120, c);
		c = TinhThong.congCoTran(0, 120, 60, 3, 120);
		Kiem.dung("sang gio choi moi thi tran mo lai", c.gio() == 1 && c.duoc() == 3 && c.daNhan() == 3, c);
		Kiem.dung("phut khong troi (dung treo) thi van la gio cu", TinhThong.congCoTran(1, 120, 119, 3, 120).duoc() == 0, "");
		Kiem.dung("so am khong lam mat diem", TinhThong.congCoTran(0, 0, 0, -9, 120).duoc() == 0 && TinhThong.congCoTran(0, -500, 0, 200, 120).duoc() == 120, "");
		Kiem.dung("tran ha thap giua gio thi khong am", TinhThong.congCoTran(0, 100, 5, 5, 50).duoc() == 0, "");
		long gio = 0, da = 0, tong = 0;
		for (int phut = 0; phut < 180; phut++) {
			var x = TinhThong.congCoTran(gio, da, phut, 25, 120);
			gio = x.gio();
			da = x.daNhan();
			tong += x.duoc();
		}
		Kiem.dung("ba gio cay lien tuc dung bang ba lan tran", tong == 360, tong);
	}

	static void hoiVaPhu() {
		Kiem.gan("nac 0 khong bot hoi", TinhThong.heHoiTheoNac(0), 1, 1e-9);
		Kiem.gan("nac 3 bot 3 %", TinhThong.heHoiTheoNac(3), 0.97, 1e-9);
		Kiem.gan("toi da bot 10 %", TinhThong.heHoiTheoNac(99), 0.90, 1e-9);
		Kiem.gan("nac am khong lam hoi cham", TinhThong.heHoiTheoNac(-2), 1, 1e-9);
		Kiem.dung("chieu 480 tick o nac 10 con 432", ChieuVai.hoi(480, TinhThong.heHoiTheoNac(10)) == 432, "");
		Kiem.gan("vai phu gay 1,52 con 1,208", TinhThong.heNen(1.52, 0.4), 1.208, 1e-9);
		Kiem.gan("vai phu chiu 0,68 con 0,872", TinhThong.heNen(0.68, 0.4), 0.872, 1e-9);
		Kiem.gan("he 1 khong doi", TinhThong.heNen(1, 0.4), 1, 1e-9);
		Kiem.gan("ti le bi ep 0..1", TinhThong.heNen(1.5, 7), 1.5, 1e-9);
		Kiem.gan("so la thi coi nhu 1", TinhThong.heNen(Double.NaN, 0.4), 1, 1e-9);
		Kiem.dung("du nac, khac vai thi duoc", TinhThong.phuHopLe("hiep_si", "te_tu", 5, 5), "");
		Kiem.dung("thieu nac thi khong", !TinhThong.phuHopLe("hiep_si", "te_tu", 4, 5), "");
		Kiem.dung("trung vai chinh hay bo trong thi khong", !TinhThong.phuHopLe("hiep_si", "hiep_si", 10, 5) && !TinhThong.phuHopLe("", "te_tu", 10, 5)
			&& !TinhThong.phuHopLe("hiep_si", "", 10, 5), "");
	}

	static void moNac() {
		List<String> meo = List.of("m1", "m2"), dx = List.of("d1", "d2", "d3", "d4", "d5", "d6", "d7", "d8", "d9", "d10");
		Kiem.dung("nac le mo meo theo thu tu", TinhThong.moNac(1, "V", meo, dx).equals("Mẹo: m1") && TinhThong.moNac(3, "V", meo, dx).equals("Mẹo: m2"), "");
		Kiem.dung("nac chan mo danh xung", TinhThong.moNac(2, "Tế Tư", meo, dx).equals("Danh xưng: Tế Tư d2"), TinhThong.moNac(2, "Tế Tư", meo, dx));
		Kiem.dung("het meo thi mo danh xung", TinhThong.moNac(5, "V", meo, dx).equals("Danh xưng: V d5"), "");
		Kiem.dung("khong co danh xung thi rong", TinhThong.moNac(2, "V", meo, List.of()).isEmpty() && TinhThong.moNac(0, "V", meo, dx).isEmpty(), "");
	}

	static void soTrongDuLieu() {
		var s = TinhThong.so();
		Kiem.dung("muoi moc tang dan", s.moc().length == 10 && tangDan(s.moc()), s.moc().length);
		Kiem.dung("tran gio va diem tung nguon duong", s.tranGio() > 0 && s.haQuai() > 0 && s.dungChieu() > 0 && s.boss() > 0 && s.boss() <= s.tranGio(), s);
		Kiem.dung("du muoi danh xung khong trung", TinhThong.danhXung().size() == 10 && TinhThong.danhXung().stream().distinct().count() == 10, TinhThong.danhXung());
		Kiem.dung("vai phu mo o nac 5, 40 %", TinhThong.nacPhu() == 5 && TinhThong.tiLePhu() == 0.4, "");
		for (String ma : List.of("bac_tinh_thong_vai", "nguon_luc_rieng_theo_vai", "vai_phu")) {
			JsonObject o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " nam trong he vai, khong con nhap", o != null && !Json2.co(o, "nhap", false) && Json2.chu(o, "trong_he", "").equals("vai"), ma);
		}
		Kho2.tatCa("vai").forEach((ma, v) -> {
			boolean du = true;
			for (int n = 1; n <= 10; n++) du &= !TinhThong.moNac(n, DqVai.ten(ma), Json2.dsChu(v, "meo"), TinhThong.danhXung()).isEmpty();
			Kiem.dung(ma + ": nac nao cung mo mot thu", du, Json2.dsChu(v, "meo").size() + " meo");
		});
	}

	static boolean tangDan(long[] x) {
		for (int i = 1; i < x.length; i++) if (x[i] <= x[i - 1]) return false;
		return x[0] > 0;
	}

	static void trang() {
		Map<String, JsonObject> vai = Kho2.tatCa("vai");
		Kiem.dung("muoi hai vai deu co nhom va do kho", vai.size() == 12 && vai.keySet().stream().allMatch(m -> List.of("dễ", "vừa", "khó").contains(TrangVai.doKho(m))), vai.size());
		for (String nhom : TrangVai.NHOM) {
			Kiem.dung("nhom " + nhom + " co vai", vai.values().stream().anyMatch(v -> TrangVai.loaiNhom(Json2.chu(v, "nhom", "")).equals(nhom)), "");
		}
		String phim = TrangVai.dongPhim(vai.get("hiep_si"));
		Kiem.dung("dong phim doc tu du lieu", phim.contains("Lời Thề") && phim.contains("Đứng bấm F: Gánh Thề") && phim.contains("Ngồi bấm F: Tuyên Án")
			&& phim.contains("Thành Luỹ Bình Minh") && phim.contains("vũ khí từ bậc V"), phim);
		Kiem.dung("tep trong khong nem", TrangVai.dongPhim(JsonParser.parseString("{}").getAsJsonObject()).startsWith("Hai nhánh"), "");

		Kiem.dung("cau di mot minh doc so tu tep", TrangVai.dongMotMinh(vai.get("hiep_si")).equals("Đi một mình (không ai trong 48 khối) thì đánh mạnh hơn 8 % và chịu đòn nhẹ hơn 5 %."), TrangVai.dongMotMinh(vai.get("hiep_si")));
		Kiem.dung("chi bu mot ben thi chi noi mot ben", TrangVai.dongMotMinh(vai.get("te_tu")).endsWith("thì chịu đòn nhẹ hơn 20 %."), TrangVai.dongMotMinh(vai.get("te_tu")));
		Kiem.dung("vai tu bu trong lop thi khong them cau", TrangVai.dongMotMinh(vai.get("thiet_ve")).isEmpty(), "");

		List<JsonObject> mo = new ArrayList<>(vai.values());
		List<String> motMinhDanh = TrangVai.thieu(List.of(vai.get("cuong_chien")), mo);
		Kiem.dung("doi chi co Cuong Chien thi thieu do don va hoi", motMinhDanh.size() == 2 && motMinhDanh.get(0).contains("đỡ đòn")
			&& motMinhDanh.get(0).contains("Thiết Vệ") && motMinhDanh.get(1).contains("hồi máu") && motMinhDanh.get(1).contains("Tế Tư"), motMinhDanh);
		Kiem.dung("du bo thu, danh, hoi thi khong goi y gi", TrangVai.thieu(List.of(vai.get("thiet_ve"), vai.get("cuong_chien"), vai.get("te_tu")), mo).isEmpty(),
			TrangVai.thieu(List.of(vai.get("thiet_ve"), vai.get("cuong_chien"), vai.get("te_tu")), mo));
		Kiem.dung("khong vai nao mo thi khong goi y", TrangVai.thieu(List.of(), List.of()).isEmpty(), "");
		List<String> giaoKy = TrangVai.thieu(List.of(vai.get("thuong_ky"), vai.get("te_tu")), mo);
		Kiem.dung("Thuong Ky tinh la nguoi danh chinh", giaoKy.size() == 1 && giaoKy.getFirst().contains("đỡ đòn"), giaoKy);
		List<String> theThu = TrangVai.thieu(List.of(vai.get("hiep_si"), vai.get("te_tu")), mo);
		Kiem.dung("Hiep Si gay thap thi doi van thieu nguoi danh", theThu.size() == 1 && theThu.getFirst().contains("đánh chính"), theThu);

		Man m = new Man("so2.vai", "Vai");
		vai.keySet().forEach(ma -> TrangVai.the(m, ma, ma.equals("hiep_si")));
		String json = m.json();
		int dai = json.getBytes(StandardCharsets.UTF_8).length;
		// chừa chỗ cho dòng đầu trang, gợi ý, tiêu đề nhóm và nút cuối
		Kiem.dung("muoi hai the con cach xa tran 30.000 byte", dai < 24_000, dai);
		Kiem.dung("hai nut moi the, duoi 32 nut", json.split("\"id\"", -1).length - 1 == 24, "");
		Kiem.dung("vai dang theo thi nut nhan bi mo", json.contains("\"id\":\"nhan:hiep_si\",\"chu\":\"Đang theo\",\"tat\":true"), "");
	}
}
