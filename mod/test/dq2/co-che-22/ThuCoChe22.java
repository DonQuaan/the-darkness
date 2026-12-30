package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

/** Phần tính của bốn cơ chế: lõi máy, sự cố máy, trưng bày công trình, đội hành quân. */
public class ThuCoChe22 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		loiMay();
		suCo();
		trungBay();
		doi();
		duLieu();
		Kiem.xong();
	}

	private static void loiMay() {
		int[] gan = {0, 60, 0, 9, 70, 9}, ke = {14, 60, 0, 20, 70, 9};
		List<int[]> ds = List.of(gan, ke);
		Kiem.dung("dung trong hop thi lay hop ay truoc hop noi rong", CcNangCapMayBangLoi.may(ds, 15, 64, 3, 12) == ke, "");
		Kiem.dung("dung ngoai hop trong le", CcNangCapMayBangLoi.may(ds, -12, 64, 0, 12) == gan, "");
		Kiem.dung("xa qua le thi khong co may", CcNangCapMayBangLoi.may(ds, -13, 64, 0, 12) == null && CcNangCapMayBangLoi.may(ds, 5, 90, 5, 12) == null, "");
		String khoa = CcNangCapMayBangLoi.khoaMay("minecraft:overworld", gan);
		Kiem.dung("may con trong so", CcNangCapMayBangLoi.conMay(khoa, c -> c.equals("minecraft:overworld") ? ds : List.of()), khoa);
		Kiem.dung("may da go hoac khoa rong", !CcNangCapMayBangLoi.conMay(khoa, c -> List.of(ke)) && !CcNangCapMayBangLoi.conMay("", c -> List.of()), "");
		Kiem.dung("server khong co may nao", CcNangCapMayBangLoi.may(List.of(), 0, 0, 0, 12) == null, "");
		Kiem.dung("phu pham mot loai va lan 0", CcNangCapMayBangLoi.phuPham("a", 7).equals("a") && CcNangCapMayBangLoi.phuPham("a,b", 0).equals("a"), "");
		String phu = "a, b,c";
		Kiem.dung("phu pham xoay vong du loai", CcNangCapMayBangLoi.phuPham(phu, 1).equals("b") && CcNangCapMayBangLoi.phuPham(phu, 2).equals("c") && CcNangCapMayBangLoi.phuPham(phu, 3).equals("a"), "");
		AABB to = CcNangCapMayBangLoi.vungGom(new int[] {0, 0, 0, 99, 3, 9});
		Kiem.dung("vung gom khong qua 32 khoi, may nho giu nguyen", to.getXsize() == 32 && to.getYsize() == 4 && to.getZsize() == 10 && to.minX == 34, to);
	}

	private static void suCo() {
		Kiem.dung("ket va chuot luan phien", CcSuCoMayCanNguoiSua.suCo(0, false).equals("ket") && CcSuCoMayCanNguoiSua.suCo(1, false).equals("chuot"), "");
		Kiem.dung("hoa binh chi co ket", CcSuCoMayCanNguoiSua.suCo(1, true).equals("ket"), "");
		BlockPos q = new BlockPos(5, 64, -5);
		Kiem.dung("bam sat cho ket thi tinh", CcSuCoMayCanNguoiSua.sat(q, 5, 64, -5) && CcSuCoMayCanNguoiSua.sat(q, 6, 63, -4), "");
		Kiem.dung("bam xa hai khoi thi khong", !CcSuCoMayCanNguoiSua.sat(q, 7, 64, -5) && !CcSuCoMayCanNguoiSua.sat(q, 5, 66, -5), "");
	}

	private static void trungBay() {
		Kiem.dung("ten co dau, gon khoang trang", CcTrungBayVaChamCong.tenSach("  Lâu   đài Sương ", 24).equals("Lâu đài Sương"), "");
		Kiem.dung("ten ngan, dai, ky tu la deu bo", CcTrungBayVaChamCong.tenSach("ab", 24).isEmpty() && CcTrungBayVaChamCong.tenSach("a".repeat(25), 24).isEmpty()
			&& CcTrungBayVaChamCong.tenSach("nhà <đỏ>", 24).isEmpty() && CcTrungBayVaChamCong.tenSach(null, 24).isEmpty(), "");
		Kiem.dung("ten dung 3 va 24 ky tu thi nhan", CcTrungBayVaChamCong.tenSach("abc", 24).equals("abc") && CcTrungBayVaChamCong.tenSach("a".repeat(24), 24).length() == 24
			&& CcTrungBayVaChamCong.tenSach("   ", 24).isEmpty(), "");
		Kiem.dung("du dau nho khach va dan lang", CcTrungBayVaChamCong.du(3, 0, 3) && CcTrungBayVaChamCong.du(1, 2, 3) && CcTrungBayVaChamCong.du(0, 9, 3), "");
		Kiem.dung("chua du dau", !CcTrungBayVaChamCong.du(1, 1, 3) && !CcTrungBayVaChamCong.du(0, 0, 3), "");
		Kiem.dung("tam tham quan la hinh cau", CcTrungBayVaChamCong.gan(24, 0, 0, 0, 0, 0, 24) && !CcTrungBayVaChamCong.gan(20, 20, 0, 0, 0, 0, 24), "");
	}

	private static void doi() {
		JsonObject ds = new JsonObject();
		Kiem.dung("moi nguoi dau lap doi", CcLapDoiHanhQuan.vao(ds, "a", "b", 3) && "a".equals(CcLapDoiHanhQuan.doiCua(ds, "b")), ds);
		Kiem.dung("khong tu moi minh, khong keo nguoi da co doi", !CcLapDoiHanhQuan.vao(ds, "c", "c", 3) && !CcLapDoiHanhQuan.vao(ds, "c", "b", 3) && ds.size() == 1, ds);
		Kiem.dung("thanh vien moi tiep duoc, day thi thoi", CcLapDoiHanhQuan.vao(ds, "b", "c", 3) && !CcLapDoiHanhQuan.vao(ds, "a", "d", 3) && ds.getAsJsonArray("a").size() == 3, ds);
		CcLapDoiHanhQuan.roi(ds, "a");
		Kiem.dung("truong doi roi thi doi van con", "b".equals(CcLapDoiHanhQuan.doiCua(ds, "c")) && CcLapDoiHanhQuan.doiCua(ds, "a") == null, ds);
		CcLapDoiHanhQuan.roi(ds, "c");
		CcLapDoiHanhQuan.roi(ds, "khong_co");
		Kiem.dung("con mot nguoi thi giai tan", ds.size() == 0, ds);
		Kiem.dung("toi da mot nguoi thi khong lap doi rong", !CcLapDoiHanhQuan.vao(ds, "x", "y", 1) && ds.size() == 0, ds);
		Kiem.dung("tam huong", CcLapDoiHanhQuan.huong(10, 0).equals("Đông") && CcLapDoiHanhQuan.huong(0, 10).equals("Nam") && CcLapDoiHanhQuan.huong(0, -10).equals("Bắc")
			&& CcLapDoiHanhQuan.huong(-10, 0).equals("Tây") && CcLapDoiHanhQuan.huong(-7, -7).equals("Tây Bắc") && CcLapDoiHanhQuan.huong(7, -7).equals("Đông Bắc"), "");
		Kiem.dung("bao nguy khi con duoi ba phan muoi", CcLapDoiHanhQuan.nguy(6, 20, 0.3) && !CcLapDoiHanhQuan.nguy(7, 20, 0.3), "");
		Kiem.dung("het mau la nguy, day mau thi khong", CcLapDoiHanhQuan.nguy(0, 20, 0.3) && !CcLapDoiHanhQuan.nguy(20, 20, 0.3), "");
	}

	private static void duLieu() {
		for (String ma : List.of("nang_cap_may_bang_loi", "su_co_may_can_nguoi_sua", "trung_bay_va_cham_cong", "lap_doi_hanh_quan")) {
			JsonObject o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " het nhap va co so", o != null && !o.has("nhap") && o.getAsJsonObject("so").size() > 0, o == null ? "thieu" : o.get("so"));
		}
		for (String khoa : List.of("nang_cap_may_bang_loi.phu_pham", "trung_bay_va_cham_cong.phuc")) {
			String[] x = khoa.split("\\.");
			for (String id : Kho2.mot("coche", x[0]).getAsJsonObject("so").get(x[1]).getAsString().split(","))
				Kiem.dung("mon " + id + " co trong game", BuiltInRegistries.ITEM.containsKey(Identifier.parse(id.strip())), id);
		}
	}
}
