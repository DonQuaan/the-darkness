package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.SoTG;
import java.util.List;

/** Bài thử phần tính thuần của bốn cơ chế công trình và bản đồ. */
public final class ThuCoChe15 {
	public static void main(String[] args) {
		Kiem.dung("lang va bia khong phai cong trinh lon", !CcCongTrinhMangLoiNguyen.lon("lang") && !CcCongTrinhMangLoiNguyen.lon("bia") && !CcCongTrinhMangLoiNguyen.lon(""), "");
		Kiem.dung("o quai, san boss la cong trinh lon", CcCongTrinhMangLoiNguyen.lon("o_quai") && CcCongTrinhMangLoiNguyen.lon("san_boss"), "");
		String khoa = "thapdem:mien|-12|64|300";
		int a = CcCongTrinhMangLoiNguyen.luat(khoa, 0);
		Kiem.dung("loi nguyen giu nguyen theo cong trinh", a == CcCongTrinhMangLoiNguyen.luat(khoa, 0) && a >= 0 && a < 3, a);
		Kiem.dung("go xong thi doi loi nguyen khac", a != CcCongTrinhMangLoiNguyen.luat(khoa, 1), CcCongTrinhMangLoiNguyen.luat(khoa, 1));
		Kiem.dung("yen trong thoi gian nghi", CcCongTrinhMangLoiNguyen.conYen(100, 72099, 72000) && !CcCongTrinhMangLoiNguyen.conYen(100, 72100, 72000), "");
		Kiem.dung("thuong hang cao hon thi nhieu hon", CcCongTrinhMangLoiNguyen.thuong(0) == 8 && CcCongTrinhMangLoiNguyen.thuong(4) == 24, CcCongTrinhMangLoiNguyen.thuong(4));

		Kiem.dung("da don khi ha du quai", CcTramBien.daDon("k1", 12, 12), "");
		Kiem.dung("chua du quai va chua xong viec thi chua don", !CcTramBien.daDon("k1", 11, 12) && !CcTramBien.daDon("k1", 0, 1), "");
		SoTG.so("ctviec").addProperty("k_viec", 5);
		SoTG.so("cc_cong_trinh_mang_loi_nguyen").add("k_nguyen", new JsonObject());
		Kiem.dung("xong viec hoac go loi nguyen cung la da don", CcTramBien.daDon("k_viec", 0, 12) && CcTramBien.daDon("k_nguyen", 0, 12) && !CcTramBien.daDon("k_khac", 0, 12), "");
		Kiem.dung("o dung nam tren mat dang dung", CcTramBien.cao(64) == 64 && CcTramBien.cao(64.5) == 65 && CcTramBien.cao(64.0625) == 65 && CcTramBien.cao(-12) == -12 && CcTramBien.cao(-11.5) == -11, CcTramBien.cao(-11.5));
		Kiem.dung("kho tram co 9 ngan", CcTramBien.NGAN == 9, CcTramBien.NGAN);

		Kiem.dung("bo du lau moi bi chiem", !CcCongTrinhTaiChiem.biChiem(1000, 72999, 72000) && CcCongTrinhTaiChiem.biChiem(1000, 73000, 72000), "");
		Kiem.dung("dot quai tang theo cap va co tran", CcCongTrinhTaiChiem.soQuai(1) == 6 && CcCongTrinhTaiChiem.soQuai(3) == 10 && CcCongTrinhTaiChiem.soQuai(9) == 12, CcCongTrinhTaiChiem.soQuai(9));
		Kiem.dung("thuong theo cap co tran", CcCongTrinhTaiChiem.thuong(1) == 3 && CcCongTrinhTaiChiem.thuong(99) == 7, CcCongTrinhTaiChiem.thuong(99));

		Kiem.dung("cap dot tang tung bac va dung o nam", CcCongTrinhTaiChiem.capDot(0) == 1 && CcCongTrinhTaiChiem.capDot(3) == 4 && CcCongTrinhTaiChiem.capDot(5) == 5
			&& CcCongTrinhTaiChiem.capDot(Integer.MAX_VALUE) == 5 && CcCongTrinhTaiChiem.capDot(-7) == 1, CcCongTrinhTaiChiem.capDot(5));
		boolean trongKhoang = true;
		for (int i = -50; i < 50; i++) {
			int l = CcCongTrinhMangLoiNguyen.luat("thapdem:mien|" + i + "|-64|" + i * 977, Math.abs(i));
			trongKhoang &= l >= 0 && l < CcCongTrinhMangLoiNguyen.TEN.length;
		}
		Kiem.dung("loi nguyen luon nam trong danh sach", trongKhoang, "");

		Kiem.dung("nhan ra quang", CcManhBanDoCo.laQuang("deepslate_iron_ore") && CcManhBanDoCo.laQuang("ancient_debris") && !CcManhBanDoCo.laQuang("stone"), "");
		var ds = List.of("a", "b", "c");
		Kiem.dung("moi lan ghep sang dich ke tiep", CcManhBanDoCo.chon(ds, 0).equals("a") && CcManhBanDoCo.chon(ds, 4).equals("b"), CcManhBanDoCo.chon(ds, 4));
		Kiem.dung("khong co cong trinh hiem thi khong chon", CcManhBanDoCo.chon(List.of(), 3) == null, "");

		Kiem.moKho();
		for (String ma : List.of("cong_trinh_mang_loi_nguyen", "tram_bien", "cong_trinh_tai_chiem", "manh_ban_do_co")) {
			var o = Kho2.mot("coche", ma);
			boolean du = o != null && !o.has("nhap") && !o.getAsJsonObject("so").entrySet().isEmpty() && o.get("cach_choi").getAsString().length() >= 40;
			Kiem.dung("du lieu " + ma, du, o == null ? "thieu tep" : o.get("lop").getAsString());
		}
		Kiem.xong();
	}
}
