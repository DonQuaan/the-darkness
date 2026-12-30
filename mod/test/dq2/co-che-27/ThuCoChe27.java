package dq2coche;

import chung.Kiem;
import dq2nen.Kho2;
import java.util.List;

/** Bài thử phần tính thuần của tước hiệu nghề, lời thề, đêm lửa trại và suối dưỡng thương. */
public final class ThuCoChe27 {
	public static void main(String[] args) {
		Kiem.dung("do ren la do kim loai co do ben", CcTuocHieuNgheTuSan.laDoRen("iron_pickaxe", true) && CcTuocHieuNgheTuSan.laDoRen("netherite_chestplate", true), "");
		Kiem.dung("do go, thoi kim loai khong tinh la ren", !CcTuocHieuNgheTuSan.laDoRen("wooden_sword", true) && !CcTuocHieuNgheTuSan.laDoRen("iron_ingot", false), "");
		Kiem.dung("dao da va quang, khong tinh dat", CcTuocHieuNgheTuSan.laDaDao("deepslate_iron_ore") && CcTuocHieuNgheTuSan.laDaDao("stone") && !CcTuocHieuNgheTuSan.laDaDao("dirt"), "");
		Kiem.dung("mon song ra mon chin", "cooked_cod".equals(CcTuocHieuNgheTuSan.chin("cod")) && "baked_potato".equals(CcTuocHieuNgheTuSan.chin("potato")) && CcTuocHieuNgheTuSan.chin("cooked_beef") == null, "");
		Kiem.dung("sua hoi mot phan tu do ben, khong am", CcTuocHieuNgheTuSan.suaLai(200, 250) == 138 && CcTuocHieuNgheTuSan.suaLai(10, 250) == 0, CcTuocHieuNgheTuSan.suaLai(200, 250));
		Kiem.dung("huong toi dung nham", CcTuocHieuNgheTuSan.huong(5, 1, 2).equals("hướng đông") && CcTuocHieuNgheTuSan.huong(1, 0, -4).equals("hướng bắc") && CcTuocHieuNgheTuSan.huong(1, -5, 1).equals("phía dưới"), CcTuocHieuNgheTuSan.huong(5, 1, 2));
		long[] moc = {30, 128, 1500};
		Kiem.dung("du moc nao nhan tuoc nay", CcTuocHieuNgheTuSan.nhanTuoc(0, new long[] {30, 127, 1600}, moc) == 5, CcTuocHieuNgheTuSan.nhanTuoc(0, new long[] {30, 127, 1600}, moc));
		Kiem.dung("tuoc da nhan thi giu", CcTuocHieuNgheTuSan.nhanTuoc(2, new long[] {0, 0, 0}, moc) == 2, "");

		int[] m = CcNgaReLoiThe.moc("10, 25,50");
		Kiem.dung("doc moc tu chuoi", m.length == 3 && m[1] == 25, m.length);
		Kiem.dung("dem buoc da xong", CcNgaReLoiThe.buoc(9, m) == 0 && CcNgaReLoiThe.buoc(25, m) == 2 && CcNgaReLoiThe.buoc(999, m) == 3, CcNgaReLoiThe.buoc(25, m));
		Kiem.dung("du pham bang cap hoac bac", CcNgaReLoiThe.duPham(15, 0, 15, 3) && CcNgaReLoiThe.duPham(0, 3, 15, 3) && !CcNgaReLoiThe.duPham(14, 2, 15, 3), "");
		Kiem.dung("san ban dem ngoai troi hoac loai la", CcNgaReLoiThe.sanDuoc(true, true, false) && CcNgaReLoiThe.sanDuoc(false, false, true) && !CcNgaReLoiThe.sanDuoc(true, false, false), "");

		Kiem.dung("phuoc 10 phut khi ngoi mot minh", CcDemLuaTrai.lau(0, 10, 2, 3) == 12000, CcDemLuaTrai.lau(0, 10, 2, 3));
		Kiem.dung("them nguoi thi lau hon va co tran", CcDemLuaTrai.lau(2, 10, 2, 3) == 16800 && CcDemLuaTrai.lau(20, 10, 2, 3) == 19200, CcDemLuaTrai.lau(20, 10, 2, 3));
		Kiem.dung("chia deu, phan le o lai", CcDemLuaTrai.chia(10, 2) == 3 && CcDemLuaTrai.chia(2, 2) == 0 && CcDemLuaTrai.chia(9, 0) == 0, CcDemLuaTrai.chia(10, 2));
		Kiem.dung("tay khong thi khong chia", CcDemLuaTrai.chia(0, 3) == 0 && CcDemLuaTrai.chia(1, -1) == 0, "");
		Kiem.dung("dung day thi dem lai", CcDemLuaTrai.ngoi(5, true) == 6 && CcDemLuaTrai.ngoi(5, false) == 0, "");

		Kiem.dung("be dung mau", CcSuoiNuocDuongThuong.duMau(be(99, 0, 0, 0)), "");
		Kiem.dung("goc de trong van dung mau", CcSuoiNuocDuongThuong.duMau(be(2, 0, 2, 0)), "");
		Kiem.dung("thieu mot o nuoc la hong", !CcSuoiNuocDuongThuong.duMau(be(1, 0, 1, 0)), "");
		Kiem.dung("thieu thanh la hong", !CcSuoiNuocDuongThuong.duMau(be(2, 0, 0, 0)), "");
		Kiem.dung("thanh bang magma van la thanh", CcSuoiNuocDuongThuong.duMau(be(2, 0, 0, CcSuoiNuocDuongThuong.NHIET)), "");
		Kiem.dung("day thung la hong", !CcSuoiNuocDuongThuong.duMau(be(0, -1, 0, CcSuoiNuocDuongThuong.KHAC)), "");
		Kiem.dung("thieu nguon nhiet la hong", !CcSuoiNuocDuongThuong.duMau(be(0, -2, 0, 0)), "");
		Kiem.dung("vet nho hon mot luot thi lanh han, khong am", CcSuoiNuocDuongThuong.con(1, 2) == 0 && CcSuoiNuocDuongThuong.con(0, 2) == 0, "");
		Kiem.dung("vet thuong lanh dan", CcSuoiNuocDuongThuong.con(5, 2) == 3 && CcSuoiNuocDuongThuong.con(2.2, 2) == 0, CcSuoiNuocDuongThuong.con(5, 2));
		Kiem.dung("chi go loi nguyen nhe", CcSuoiNuocDuongThuong.goDuoc("poison", 1) && !CcSuoiNuocDuongThuong.goDuoc("poison", 2) && !CcSuoiNuocDuongThuong.goDuoc("wither", 0) && !CcSuoiNuocDuongThuong.goDuoc("speed", 0), "");

		Kiem.moKho();
		for (String ma : List.of("tuoc_hieu_nghe_tu_san", "nga_re_loi_the", "dem_lua_trai", "suoi_nuoc_duong_thuong")) {
			var o = Kho2.mot("coche", ma);
			boolean du = o != null && !o.has("nhap") && !o.getAsJsonObject("so").entrySet().isEmpty() && o.get("cach_choi").getAsString().length() >= 40;
			Kiem.dung("du lieu " + ma, du, o == null ? "thieu tep" : o.get("lop").getAsString());
		}
		var so = Kho2.mot("coche", "nga_re_loi_the").getAsJsonObject("so");
		for (String x : List.of("moc_bao_ho", "moc_san_duoi", "moc_tri_thuc")) {
			int[] b = CcNgaReLoiThe.moc(so.get(x).getAsString());
			Kiem.dung("ba buoc tang dan " + x, b.length == 3 && b[0] < b[1] && b[1] < b[2], so.get(x).getAsString());
		}
		Kiem.xong();
	}

	/** Bể mẫu đúng, rồi đổi ô (x, y, z) thành loại khác; x = 99 là không đổi. */
	private static CcSuoiNuocDuongThuong.MauBe be(int x, int y, int z, int thanh) {
		return (dx, dy, dz) -> dx == x && dy == y && dz == z ? thanh
			: dy == -2 ? CcSuoiNuocDuongThuong.NHIET : dy == 0 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? CcSuoiNuocDuongThuong.NUOC
			: Math.abs(dx) == 2 && Math.abs(dz) == 2 ? CcSuoiNuocDuongThuong.KHAC : CcSuoiNuocDuongThuong.DAC;
	}
}
