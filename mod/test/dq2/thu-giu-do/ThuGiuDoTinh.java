package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.List;
import java.util.TreeSet;

/** Phần của bốn bài giu-do tính được ngoài game: điều kiện chạy từng bài, phép so mốc, và các con số trong dữ liệu mà bài dựa vào. */
public class ThuGiuDoTinh {
	private static JsonObject o(String chu) { return JsonParser.parseString(chu).getAsJsonObject(); }

	private static JsonObject so(String ma) { return Kho2.mot("coche", ma).getAsJsonObject("so"); }

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();

		// thứ tự bài
		Kiem.dung("bai 1 luc nao cung chay duoc", Thu2GiuDo.tuChoi(null, 1, "p").isEmpty() && Thu2GiuDo.tuChoi(o("{chang:3,phien:\"p\"}"), 1, "p").isEmpty(), "");
		for (int i = 2; i <= 4; i++) {
			String thieu = Thu2GiuDo.tuChoi(null, i, "p"), sai = Thu2GiuDo.tuChoi(o("{chang:" + i + ",phien:\"cu\"}"), i, "p");
			Kiem.dung("bai " + i + ": thieu tep thi tu choi, chi ro bai phai chay", thieu.contains("dq20-thu-giu-do-" + (i - 1)), thieu);
			Kiem.dung("bai " + i + ": tep cua bai khac thi tu choi", sai.contains("cua bai " + i), sai);
			Kiem.dung("bai " + i + ": cung tien trinh thi tu choi", !Thu2GiuDo.tuChoi(o("{chang:" + (i - 1) + ",phien:\"p\"}"), i, "p").isEmpty(), "");
			Kiem.dung("bai " + i + ": tien trinh moi thi chay", Thu2GiuDo.tuChoi(o("{chang:" + (i - 1) + ",phien:\"cu\"}"), i, "p").isEmpty(), "");
		}
		Kiem.dung("bai 2, 3 can bi giet; bai 4 can tat thuong", Thu2GiuDo.dungKieuDung(2, false) && !Thu2GiuDo.dungKieuDung(2, true) && !Thu2GiuDo.dungKieuDung(3, true) && Thu2GiuDo.dungKieuDung(4, true) && !Thu2GiuDo.dungKieuDung(4, false), "");
		Kiem.dung("loi dan sau bai 1", Thu2GiuDo.viecNguoiLam(1).equals("giet tien trinh ngay (kill -9), mo lai, chay dq20-thu-giu-do-2"), Thu2GiuDo.viecNguoiLam(1));
		Kiem.dung("loi dan sau bai 2", Thu2GiuDo.viecNguoiLam(2).equals("giet tien trinh ngay (kill -9), mo lai, chay dq20-thu-giu-do-3"), Thu2GiuDo.viecNguoiLam(2));
		Kiem.dung("loi dan sau bai 3", Thu2GiuDo.viecNguoiLam(3).equals("dung may binh thuong (stop), mo lai, chay dq20-thu-giu-do-4"), Thu2GiuDo.viecNguoiLam(3));

		// phép so mốc
		JsonObject moc = o("{\"cup sat\":1,\"thoi sat\":10}"), hao = o("{\"thoi sat\":3}");
		Kiem.dung("dung moc thi khong lech", Thu2GiuDo.lech(moc, o("{\"cup sat\":1,\"thoi sat\":10}"), null, true).isEmpty(), "");
		Kiem.dung("thieu thi bao MAT dung so", Thu2GiuDo.lech(moc, o("{\"cup sat\":0,\"thoi sat\":10}"), null, true).equals(List.of("cup sat phai 1 ma co 0, MAT 1")), Thu2GiuDo.lech(moc, o("{\"cup sat\":0,\"thoi sat\":10}"), null, true));
		Kiem.dung("nhan doi thi bao THUA", Thu2GiuDo.lech(moc, o("{\"cup sat\":2,\"thoi sat\":10}"), null, false).getFirst().endsWith("THUA 1"), "");
		Kiem.dung("khong dem duoc cung la lech", Thu2GiuDo.lech(moc, o("{\"cup sat\":1}"), null, false).size() == 1, "");
		Kiem.dung("da rut: tru phan cong tho", Thu2GiuDo.lech(moc, o("{\"cup sat\":1,\"thoi sat\":7}"), hao, true).isEmpty() && !Thu2GiuDo.lech(moc, o("{\"cup sat\":1,\"thoi sat\":10}"), hao, true).isEmpty(), "");
		Kiem.dung("luot rut chua xuong dia: khong tru gi", Thu2GiuDo.lech(moc, o("{\"cup sat\":1,\"thoi sat\":10}"), hao, false).isEmpty() && !Thu2GiuDo.lech(moc, o("{\"cup sat\":1,\"thoi sat\":7}"), hao, false).isEmpty(), "");

		// đủ 17 cơ chế của mục 4.3 trong CONG-TAC-2.0.0.md, mỗi mã có tệp dữ liệu đang chạy
		var can = new TreeSet<>(List.of(("be_ca_trung_va_nhan_giong cho_nguoi_choi_ky_gui cong_truong_gop_khoi_theo cong_va_cau_sap_dong_mo day_che_tao_lien_hoan don_dat_hang_giua_ban hop_thu_va_gui_do huy_hoi "
			+ "khoi_phuc_nha_sau_ton_hai lenh_truy_na_giua_ban_be sanh_hoi_nang_cap so_kho_bau_ca_nhan tiep_suc_nguoi_vang tram_bien tram_sua_do tuyen_goong_cho_hang_giua xuong_gia_cong_theo_gio").split(" ")));
		List<Thu2GiuDoMuc.Muc> muc = new Thu2GiuDoMuc(null).tatCa();
		Kiem.dung("bai thu du 17 co che, khong trung", muc.size() == 17 && new TreeSet<>(muc.stream().map(Thu2GiuDoMuc.Muc::ma).toList()).equals(can), muc.size());
		List<String> thieu = can.stream().filter(m -> Kho2.mot("coche", m) == null || !Kho2.mot("coche", m).has("lop") || Json2.co(Kho2.mot("coche", m), "nhap", false)).toList();
		Kiem.dung("moi ma co tep co che dang chay", thieu.isEmpty(), thieu);
		Kiem.dung("moi co che co buoc gui; khong co duong rut thi phai noi ly do", muc.stream().allMatch(m -> !m.gui().isEmpty() && m.rut().theo(2).isEmpty() == !m.khongRut().isEmpty() && m.rut().theo(4).isEmpty() == !m.khongRut().isEmpty()), "");

		// số trong dữ liệu mà lượng đồ phát ra dựa vào: đổi số thì sửa cả bài
		Kiem.dung("tiep suc, truy na: 40 Tro Canh du gui", Json2.nguyen(so("tiep_suc_nguoi_vang"), "vat_lieu", 0) <= 40 && Json2.nguyen(so("lenh_truy_na_giua_ban_be"), "muc1", 0) <= 40, "");
		Kiem.dung("huy hoi: mot lan gui rut het trong mot lan", Json2.nguyen(so("huy_hoi"), "moi_lan", 0) <= Math.min(25, Json2.nguyen(so("huy_hoi"), "tran_rut", 0)), "");
		int trangSu = Json2.nguyen(so("sanh_hoi_nang_cap"), "bia_trang_su", 0);
		Kiem.dung("sanh hoi: bia can trang su", trangSu > 0, trangSu);
		Kiem.dung("cong truong: cho xay cach mau 26 khoi la du xa, van trong tam", Json2.nguyen(so("cong_truong_gop_khoi_theo"), "cach_mau", 99) <= 26 && Json2.nguyen(so("cong_truong_gop_khoi_theo"), "xa", 0) >= 10, "");
		JsonObject me = Json2.ds(Kho2.mot("coche", "xuong_gia_cong_theo_gio"), "me").stream().filter(x -> Json2.chu(x, "ma", "").equals("dong")).findFirst().orElseThrow();
		List<JsonObject> gia = Json2.ds(me, "gia");
		Kiem.dung("me dong: 32 dong, 16 than ra 3 Dong An", gia.size() == 2 && Json2.nguyen(gia.get(0), "so", 0) == 32 && Json2.nguyen(gia.get(1), "so", 0) == 16 && Json2.nguyen(me.getAsJsonObject("duoc"), "so", 0) == 3 && Json2.chu(me.getAsJsonObject("duoc"), "mon", "").equals("nl:dong_an"), me);
		Kiem.xong();
	}
}
