package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public class ThuCoChe19 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		xuong();
		bangKheUoc();
		chuoi();
		uyTin();
		Kiem.xong();
	}

	private static boolean monCo(String mon) {
		if (mon.startsWith("nl:")) return Kho2.mot("bang", "nguyenlieu").getAsJsonObject("muc").has(mon.substring(3));
		return BuiltInRegistries.ITEM.containsKey(Identifier.parse(mon));
	}

	/** Trang xưởng và bảng khế ước đọc tên thành phẩm từ bảng nguyên liệu nên thành phẩm phải là "nl:". */
	private static boolean nguyenLieu(JsonObject o) {
		String mon = Json2.chu(o, "mon", "");
		return mon.startsWith("nl:") && monCo(mon);
	}

	/** Món có thật, số dương, món của game có tên tiếng Việt, không lặp trong một danh sách giá. */
	private static boolean hopLe(List<JsonObject> ds) {
		Set<String> da = new HashSet<>();
		return !ds.isEmpty() && ds.stream().allMatch(g -> {
			String mon = Json2.chu(g, "mon", "");
			return da.add(mon) && monCo(mon) && Json2.nguyen(g, "so", 0) > 0 && (mon.startsWith("nl:") || !Json2.chu(g, "ten", "").isEmpty());
		});
	}

	private static void xuong() {
		boolean cay = CcXuongGiaCongTheoGio.theCay(Set.of("dq2.quai.x", "dq2.coche.con")), that = true;
		// boss dữ liệu nào cũng mang thẻ khongqua (DlGoi gọi qua goiKhongQua), nên thẻ ấy không được coi là con cày
		for (String t : new String[] {"dq2.quai.x", "dqquai.hang.tinhnhue", "dq2raid", "dq2.coche.to", "dqboss", "dqboss.khongqua"}) that &= !CcXuongGiaCongTheoGio.theCay(Set.of(t));
		Kiem.dung("con cua to khong tinh viec", cay, cay);
		Kiem.dung("quai moc tu nhien, quai raid, to quai, boss du lieu van tinh", that && !CcXuongGiaCongTheoGio.theCay(Set.of()), that);
		Kiem.dung("chưa tới giờ thì còn đúng phần thiếu, quá giờ thì bằng 0", CcXuongGiaCongTheoGio.conLai(1000, 400) == 600 && CcXuongGiaCongTheoGio.conLai(1000, 5000) == 0, CcXuongGiaCongTheoGio.conLai(1000, 400));
		String t = CcXuongGiaCongTheoGio.thoiGian(61) + "|" + CcXuongGiaCongTheoGio.thoiGian(3600) + "|" + CcXuongGiaCongTheoGio.thoiGian(5400);
		Kiem.dung("đọc thời gian làm tròn lên phút", t.equals("2 phút|1 giờ|1 giờ 30 phút"), t);
		JsonObject o = Kho2.mot("coche", "xuong_gia_cong_theo_gio");
		boolean dung = true;
		for (JsonObject m : Json2.ds(o, "me")) dung &= Json2.nguyen(m, "phut", 0) > 0 && hopLe(Json2.ds(m, "gia")) && nguyenLieu(m.getAsJsonObject("duoc"));
		Kiem.dung("mẻ nào cũng có giá và thành phẩm dùng được", dung && Json2.ds(o, "me").size() >= 3, Json2.ds(o, "me").size());
		Kiem.dung("chữ giá ghép đủ số và tên", CcXuongGiaCongTheoGio.chu(Json2.ds(o, "me").getFirst().getAsJsonArray("gia")).equals("32 thỏi đồng, 16 cục than"), CcXuongGiaCongTheoGio.chu(Json2.ds(o, "me").getFirst().getAsJsonArray("gia")));
	}

	private static void bangKheUoc() {
		List<JsonObject> viec = Json2.ds(Kho2.mot("coche", "bang_khe_uoc"), "viec");
		Kiem.dung("bậc cao thì việc nhiều hơn, bậc 0 giữ nguyên", CcBangKheUoc.canLam(40, 0, 0.08) == 40 && CcBangKheUoc.canLam(40, 12, 0.08) == 78, CcBangKheUoc.canLam(40, 12, 0.08));
		JsonObject t = viec.getFirst().getAsJsonObject("thuong");
		Kiem.dung("thưởng tăng theo số việc đã nhận", CcBangKheUoc.thuong(t, 40, 40) == 4 && CcBangKheUoc.thuong(t, 40, 80) == 8 && CcBangKheUoc.thuong(t, 40, 1) == 1, CcBangKheUoc.thuong(t, 40, 80));
		boolean hopVai = true;
		for (double r = 0; r < 1; r += 0.05) hopVai &= Json2.dsChu(viec.get(CcBangKheUoc.rut(viec, "tien_thu", Set.of(), r)), "vai").contains("tien_thu");
		Kiem.dung("ô đầu chỉ rút việc hợp vai", hopVai, "");
		Set<String> tranh = new HashSet<>(List.of("diet", "xa", "dem"));
		boolean ne = true;
		for (double r = 0; r <= 1; r += 0.05) ne &= !tranh.contains(Json2.chu(viec.get(CcBangKheUoc.rut(viec, "", tranh, r)), "ma", ""));
		viec.forEach(v -> tranh.add(Json2.chu(v, "ma", "")));
		Kiem.dung("không rút việc đang treo, hết việc thì thôi", ne && CcBangKheUoc.rut(viec, "", tranh, 0.5) == -1, "");
		Set<String> dau = CcBangKheUoc.dau(true, false, false, false, 40, 40, "long_dat");
		Kiem.dung("một con quái tính đúng những loại việc", dau.equals(Set.of("quai", "xa", "to", "sau")) && CcBangKheUoc.dau(false, true, false, false, 20, 40, "nether").equals(Set.of("quai", "dem")), dau);
		Set<String> ngat = CcBangKheUoc.dau(false, false, true, true, 39.9, 40, "sa_mac");
		Kiem.dung("thế ngặt và chỗ cao tính riêng, thiếu chút máu thì chưa là quái to", ngat.equals(Set.of("quai", "nguy", "cao")), ngat);
		Set<String> kieu = Set.of("quai", "xa", "dem", "to", "sau", "quang", "nguy", "cao");
		boolean dung = viec.size() >= 4;
		for (JsonObject v : viec) dung &= kieu.contains(Json2.chu(v, "kieu", "")) && Json2.nguyen(v, "can", 0) > 0 && nguyenLieu(v.getAsJsonObject("thuong"));
		Kiem.dung("khế ước nào cũng làm được và có thưởng thật", dung, viec.size());
		long khac = viec.stream().map(v -> Json2.chu(v, "kieu", "")).distinct().count();
		Kiem.dung("không có hai khế ước chỉ khác nhau con số", khac == viec.size(), khac);
		Kiem.dung("bậc âm không giảm việc, chưa làm thì thưởng vẫn ít nhất 1", CcBangKheUoc.canLam(40, -3, 0.08) == 40 && CcBangKheUoc.thuong(t, 0, 0) == 1, CcBangKheUoc.canLam(40, -3, 0.08));
		Kiem.dung("hết giờ thì ghi 0 phút, không ra số âm", CcXuongGiaCongTheoGio.thoiGian(-5).equals("0 phút") && CcXuongGiaCongTheoGio.thoiGian(0).equals("0 phút"), CcXuongGiaCongTheoGio.thoiGian(-5));
		List<String> thieu = java.util.Arrays.stream("hiep_si thiet_ve tien_thu chu_su te_tu cuong_chien anh_sat thuong_ky trong_tran hoa_khi_su ngu_linh_su phong_an_su".split(" "))
			.filter(vai -> viec.stream().noneMatch(v -> Json2.dsChu(v, "vai").contains(vai))).toList();
		Kiem.dung("vai nào cũng có khế ước hợp", thieu.isEmpty(), thieu);
	}

	private static void chuoi() {
		JsonObject hoi = Kho2.mot("coche", "chuoi_nhiem_vu_nhieu_hoi").getAsJsonObject("hoi");
		Kiem.dung("hạ sai vùng không tính, hồi không đòi vùng thì đâu cũng tính", CcChuoiNhiemVuNhieuHoi.dungVung("sa_mac", "sa_mac") && !CcChuoiNhiemVuNhieuHoi.dungVung("sa_mac", "nui_bang")
			&& CcChuoiNhiemVuNhieuHoi.dungVung("", "nether"), "");
		JsonObject mo = hoi.getAsJsonObject("mo");
		Kiem.dung("chỉ đi được nhánh nối từ hồi đang làm", CcChuoiNhiemVuNhieuHoi.tiep(mo, "lua").equals("lua") && CcChuoiNhiemVuNhieuHoi.tiep(mo, "lua2").isEmpty(), "");
		List<String> cuoi = new ArrayList<>();
		boolean dung = di(hoi, "mo", new HashSet<>(), cuoi);
		Kiem.dung("mọi đường đều tới đích, có ngã rẽ, không vòng", dung && new HashSet<>(cuoi).size() >= 2, cuoi);
		boolean thuong = true;
		for (String ma : cuoi) {
			JsonObject c = hoi.getAsJsonObject(ma), ct = c.getAsJsonObject("cong_thuc");
			thuong &= monCo(Json2.chu(c.getAsJsonObject("vat"), "mon", "")) && hopLe(Json2.ds(ct, "gia")) && monCo(Json2.chu(ct.getAsJsonObject("duoc"), "mon", ""));
		}
		Kiem.dung("cuối nhánh nào cũng có thánh vật và công thức", thuong, "");
	}

	private static boolean di(JsonObject hoi, String ma, Set<String> duong, List<String> cuoi) {
		JsonObject h = hoi.getAsJsonObject(ma);
		if (h == null || !duong.add(ma) || Json2.nguyen(h, "can", 0) <= 0 || !Vung.TAT.contains(Json2.chu(h, "vung", ""))) return false;
		List<String> toi = Json2.dsChu(h, "toi");
		if (toi.isEmpty()) cuoi.add(ma);
		boolean dung = toi.isEmpty() == h.has("cong_thuc");
		for (String t : toi) dung &= di(hoi, t, duong, cuoi);
		duong.remove(ma);
		return dung;
	}

	private static void uyTin() {
		int[] moc = {40, 120, 300};
		Kiem.dung("lên bậc đúng mốc, không quá bậc 3", CcUyTinVoiPhe.bac(39, moc) == 0 && CcUyTinVoiPhe.bac(40, moc) == 1 && CcUyTinVoiPhe.bac(120, moc) == 2 && CcUyTinVoiPhe.bac(9999, moc) == 3, "");
		Kiem.dung("ngang bậc hay hơn bậc thì giá gốc", CcUyTinVoiPhe.gia(12, 0.25, 2, 2) == 12 && CcUyTinVoiPhe.gia(12, 0.25, 3, 1) == 12, "");
		Kiem.dung("phe khác được thân hơn thì giá cao theo bậc chênh, làm tròn lên", CcUyTinVoiPhe.gia(12, 0.25, 1, 3) == 18 && CcUyTinVoiPhe.gia(3, 0.25, 0, 1) == 4, CcUyTinVoiPhe.gia(12, 0.25, 1, 3));
		List<JsonObject> phe = Json2.ds(Kho2.mot("coche", "uy_tin_voi_phe"), "phe");
		boolean dung = phe.stream().map(f -> Json2.chu(f, "ma", "")).toList().equals(List.of("san", "ren", "hoc"));
		for (JsonObject f : phe) for (JsonObject h : Json2.ds(f, "quay")) {
			dung &= Json2.nguyen(h, "bac", 0) >= 1 && Json2.nguyen(h, "bac", 0) <= 3 && Json2.nguyen(h, "gia", 0) > 0 && hopLe(List.of(h.getAsJsonObject("duoc")));
		}
		Kiem.dung("ba phe, quầy bán món có thật ở bậc 1 tới 3", dung, phe.size());
	}
}
