package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Bài thử phần tính thuần và dữ liệu của bia chiến tích, gói tiếp sức, chương thế giới và điểm Ấn Ký. */
public final class ThuCoChe25 {
	public static void main(String[] args) {
		// Bia chiến tích
		Kiem.dung("ky luc dau tien duoc ghi", CcChienTichHoiTrenBia.Luat.nhanhHon(90, 0), "");
		Kiem.dung("chi nhanh hon moi thay ky luc", CcChienTichHoiTrenBia.Luat.nhanhHon(59, 60) && !CcChienTichHoiTrenBia.Luat.nhanhHon(60, 60), "");
		Kiem.dung("do cho dong doi yeu nhat", CcChienTichHoiTrenBia.Luat.nguoiDuocDo(0.8, new double[] {0.6, 0.3, 0.9}) == 1, "");
		Kiem.dung("khong ai yeu hon thi khong tinh", CcChienTichHoiTrenBia.Luat.nguoiDuocDo(0.5, new double[] {0.5, 1}) == -1
			&& CcChienTichHoiTrenBia.Luat.nguoiDuocDo(0.5, new double[0]) == -1, "");
		var dau = CcChienTichHoiTrenBia.Luat.dau(Map.of("a", 2, "b", 9, "c", 5), 2);
		Kiem.dung("bang do don xep nhieu truoc", dau.equals(List.of("b", "c")), dau);
		Kiem.dung("doc ma boss tu the", CcChienTichHoiTrenBia.Luat.maBoss(Set.of("dqboss", "dqboss.khongqua", "dqboss.nu_tuong")).equals("nu_tuong")
			&& CcChienTichHoiTrenBia.Luat.maBoss(Set.of("dqboss.nu_tuong")).isEmpty(), "");
		Kiem.dung("thoi gian de doc", CcChienTichHoiTrenBia.Luat.thoiGian(45).equals("45 giây") && CcChienTichHoiTrenBia.Luat.thoiGian(125).equals("2 phút 5 giây"),
			CcChienTichHoiTrenBia.Luat.thoiGian(125));
		int khong = CcChienTichHoiTrenBia.Luat.KHONG;
		Kiem.dung("bam gio tu don dau len boss day mau", CcChienTichHoiTrenBia.Luat.batDau(null, 100, 1) == 100, "");
		Kiem.dung("ngung danh roi danh tiep van giu moc cu", CcChienTichHoiTrenBia.Luat.batDau(100, 5000, 0.04) == 100, "");
		Kiem.dung("thay boss khi da mat mau thi khong tinh gio", CcChienTichHoiTrenBia.Luat.batDau(null, 5000, 0.04) == khong
			&& CcChienTichHoiTrenBia.Luat.batDau(khong, 5100, 0.02) == khong, "");
		Kiem.dung("boss hoi day mau thi dem lai", CcChienTichHoiTrenBia.Luat.batDau(100, 900, 1) == 900 && CcChienTichHoiTrenBia.Luat.batDau(khong, 900, 1) == 900, "");
		Kiem.dung("doi it nguoi thi ghi du ten", CcChienTichHoiTrenBia.Luat.ke(List.of("a", "b", "c", "d")).equals("a, b, c, d") && CcChienTichHoiTrenBia.Luat.ke(List.of()).isEmpty(), "");
		Kiem.dung("doi dong thi gop ten", CcChienTichHoiTrenBia.Luat.ke(List.of("a", "b", "c", "d", "e")).equals("a, b, c và 2 người nữa"), "");

		// Gói tiếp sức
		JsonArray goi = new JsonArray();
		for (int i = 1; i <= 3; i++) {
			JsonObject g = new JsonObject();
			g.addProperty("n", i * 10);
			g.addProperty("u", i == 2 ? "kia" : "toi");
			goi.add(g);
		}
		Kiem.dung("dem goi cua mot nguoi", CcTiepSucNguoiVang.So.demCua(goi, "toi") == 2 && CcTiepSucNguoiVang.So.demCua(goi, "la") == 0, "");
		Kiem.dung("tim goi theo so hieu, khong theo vi tri", CcTiepSucNguoiVang.So.viTri(goi, 20) == 1 && CcTiepSucNguoiVang.So.viTri(goi, 2) == -1, "");
		Kiem.dung("chi dung goi cua nguoi dang vang", CcTiepSucNguoiVang.So.lyDoKhongNhan(false, false) == null
			&& CcTiepSucNguoiVang.So.lyDoKhongNhan(false, true) != null && CcTiepSucNguoiVang.So.lyDoKhongNhan(true, false) != null, "");
		for (int[] h : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
			int[][] o = CcTiepSucNguoiVang.Coc.o(h[0], h[1]);
			boolean truoc = o.length == 3, rieng = true;
			for (int i = 0; i < o.length; i++) {
				truoc &= o[i][0] * h[0] + o[i][1] * h[1] == 2 && Math.abs(o[i][0] * h[1] - o[i][1] * h[0]) <= 1;
				for (int j = 0; j < i; j++) rieng &= o[i][0] != o[j][0] || o[i][1] != o[j][1];
			}
			Kiem.dung("ba coc nam ngang truoc mat, huong " + h[0] + "," + h[1], truoc && rieng, "");
		}

		// Chương thế giới
		var c = new CcChuongTheGioi.Luat.Chuong("x", "y", "phe_tich", "q", 2, 50, 1);
		Kiem.dung("khep chuong khi du ca boss lan quai", CcChuongTheGioi.Luat.xong(c, 2, 50), "");
		Kiem.dung("thieu mot ve thi chua khep", !CcChuongTheGioi.Luat.xong(c, 1, 999) && !CcChuongTheGioi.Luat.xong(c, 9, 49), "");
		Kiem.dung("moi chuong nhan thuong mot lan", CcChuongTheGioi.Luat.duocNhan(0, 1) && !CcChuongTheGioi.Luat.duocNhan(1, 1) && !CcChuongTheGioi.Luat.duocNhan(0, 0), "");

		// Điểm Ấn Ký
		int[] moc = {20, 60, 140};
		Kiem.dung("diem bang so moc da qua", CcDiemAnKyThienPhu.Luat.diem(19, moc) == 0 && CcDiemAnKyThienPhu.Luat.diem(60, moc) == 2 && CcDiemAnKyThienPhu.Luat.diem(9999, moc) == 3, "");
		Kiem.dung("moc ke tiep", CcDiemAnKyThienPhu.Luat.mocTiep(20, moc) == 60 && CcDiemAnKyThienPhu.Luat.mocTiep(140, moc) == -1, "");
		Kiem.dung("khong dat qua diem hay qua bac", CcDiemAnKyThienPhu.Luat.datDuoc(0, 4, 0, 1) && !CcDiemAnKyThienPhu.Luat.datDuoc(4, 4, 4, 12) && !CcDiemAnKyThienPhu.Luat.datDuoc(1, 4, 3, 3), "");
		Kiem.gan("sac tang don danh", CcDiemAnKyThienPhu.Luat.heSo(true, 4, 0.02), 1.08, 1e-9);
		Kiem.gan("da day giam don chiu", CcDiemAnKyThienPhu.Luat.heSo(false, 4, 0.02), 0.92, 1e-9);

		Kiem.moKho();
		for (String ma : List.of("chien_tich_hoi_tren_bia", "tiep_suc_nguoi_vang", "chuong_the_gioi", "diem_an_ky_thien_phu")) {
			var o = Kho2.mot("coche", ma);
			boolean du = o != null && !o.has("nhap") && !o.getAsJsonObject("so").entrySet().isEmpty() && o.get("cach_choi").getAsString().length() >= 40;
			Kiem.dung("du lieu " + ma, du, o == null ? "thieu tep" : o.get("lop").getAsString());
		}
		var tiep = Kho2.mot("coche", "tiep_suc_nguoi_vang").getAsJsonObject("so");
		Kiem.dung("phan chia nho hon gia gui goi", Json2.nguyen(tiep, "chia", 0) < Json2.nguyen(tiep, "cong_su", 0) && Json2.nguyen(tiep, "chia", 0) < Json2.nguyen(tiep, "vat_lieu", 0), "");
		var chuong = CcChuongTheGioi.Luat.doc(Kho2.mot("coche", "chuong_the_gioi").getAsJsonObject("so"));
		Kiem.dung("co nam chuong", chuong.size() == 5, chuong.size());
		Kiem.dung("moi chuong co doan truyen rieng", chuong.stream().allMatch(x -> x.truyen().length() >= 40) && chuong.stream().map(x -> x.truyen()).distinct().count() == chuong.size(), "");
		for (var x : chuong) {
			var q = Kho2.mot("quai", x.loai());
			Kiem.dung("quai chuong co that va dung vung: " + x.loai(), q != null && !Json2.co(q, "nhap", false) && Json2.chu(q, "vung", "").equals(x.vung()) && Vung.TAT.contains(x.vung()), x.vung());
		}
		var an = Kho2.mot("coche", "diem_an_ky_thien_phu").getAsJsonObject("so");
		int tong = CcDiemAnKyThienPhu.Luat.moc(an, "moc_ha").length + CcDiemAnKyThienPhu.Luat.moc(an, "moc_boss").length;
		Kiem.dung("diem toi da it hon so bac, phai chon", tong == 12 && tong < 4 * Json2.nguyen(an, "bac_toi_da", 0), tong);
		Kiem.xong();
	}
}
