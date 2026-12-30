package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Phần tính của bốn cơ chế giao thương: chợ ký gửi, đơn đặt hàng, giá thu mua, thương nhân lang thang. */
public class ThuCoChe18 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		cho();
		don();
		gia();
		thuongNhan();
		for (String ma : List.of("cho_nguoi_choi_ky_gui", "don_dat_hang_giua_ban", "gia_thu_mua_theo_cung", "thuong_nhan_lang_thang_co")) {
			var o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " het nhap va co so", o != null && !o.has("nhap") && o.getAsJsonObject("so").size() > 0, o == null ? "thieu" : o.get("so"));
		}
		Kiem.xong();
	}

	private static void cho() {
		JsonObject bang = JsonParser.parseString("{\"muc\":{\"enchantment.minecraft.sharpness\":\"Sắc bén\"}}").getAsJsonObject();
		Kiem.dung("phu phep hien tieng Viet kem cap", CcChoNguoiChoiKyGui.ghepPhep(bang, "enchantment.minecraft.sharpness", 5, 5, "Sharpness V").equals("Sắc bén 5"), "");
		Kiem.dung("phep mot cap thi khong ghi so", CcChoNguoiChoiKyGui.ghepPhep(bang, "enchantment.minecraft.sharpness", 1, 1, "x").equals("Sắc bén"), "");
		Kiem.dung("phep la hay thieu bang thi giu ten cu", CcChoNguoiChoiKyGui.ghepPhep(bang, "enchantment.mod.la", 2, 3, "Strange II").equals("Strange II")
			&& CcChoNguoiChoiKyGui.ghepPhep(null, "enchantment.minecraft.sharpness", 1, 5, "cu").equals("cu"), "");
		JsonObject that = Kho2.mot("bang", "ten_mon");
		Kiem.dung("bang that co phep cua game", that != null && !CcChoNguoiChoiKyGui.ghepPhep(that, "enchantment.minecraft.mending", 1, 1, "?").equals("?"), "");
		Kiem.dung("gia ep trong 1 toi tran", CcGiaThuMuaTheoCung.chinhSo(4, -10, 640) == 1 && CcGiaThuMuaTheoCung.chinhSo(635, 10, 640) == 640
			&& CcGiaThuMuaTheoCung.chinhSo(4, 1, 640) == 5, "");
		JsonObject so = JsonParser.parseString("{\"1\":{\"chu\":\"b\"},\"2\":{\"chu\":\"a\"},\"3\":{\"chu\":\"b\"},\"4\":{\"chu\":\"a\"}}").getAsJsonObject();
		Kiem.dung("dem mon cua tung nguoi", CcGiaThuMuaTheoCung.cuaAi(so, "a") == 2 && CcGiaThuMuaTheoCung.cuaAi(so, "c") == 0, CcGiaThuMuaTheoCung.cuaAi(so, "a"));
		List<String> x = CcGiaThuMuaTheoCung.xep(so, "a", 0, 3);
		Kiem.dung("mon cua minh len truoc, cat theo tran", x.equals(List.of("2", "4", "1")), x);
		Kiem.dung("so trong thi trang trong", CcGiaThuMuaTheoCung.xep(new JsonObject(), "a", 0, 23).isEmpty(), "");
		Kiem.dung("trang sau co mon con lai", CcGiaThuMuaTheoCung.xep(so, "a", 3, 3).equals(List.of("3")), CcGiaThuMuaTheoCung.xep(so, "a", 3, 3));
		Kiem.dung("qua cuoi thi ve trang dau", CcGiaThuMuaTheoCung.xep(so, "a", 9, 3).equals(x), CcGiaThuMuaTheoCung.xep(so, "a", 9, 3));
		java.util.Set<String> thay = new java.util.HashSet<>();
		int tu = 0, lan = 0;
		do {
			thay.addAll(CcGiaThuMuaTheoCung.xep(so, "a", tu, 3));
			tu = CcGiaThuMuaTheoCung.trangSau(tu, 3, so.size());
		} while (tu != 0 && ++lan < 10);
		Kiem.dung("lat trang thay du moi mon", thay.size() == 4 && CcGiaThuMuaTheoCung.trangSau(0, 3, 0) == 0 && CcGiaThuMuaTheoCung.trangSau(0, 3, 3) == 0, thay);
	}

	private static void don() {
		int tong = 0, da = 0;
		for (int them : new int[] {1, 5, 20, 3, 35}) {
			tong += CcDonDatHangGiuaBan.traPhan(10, 64, da, them);
			da += them;
		}
		Kiem.dung("giao tung phan cong lai dung thu lao", da == 64 && tong == 10, tong);
		Kiem.dung("giao it qua thi chua co ngoc", CcDonDatHangGiuaBan.traPhan(4, 64, 0, 1) == 0, "");
		Kiem.dung("luot cuoi luon co thuong", CcDonDatHangGiuaBan.traPhan(1, 576, 575, 1) == 1, CcDonDatHangGiuaBan.traPhan(1, 576, 575, 1));
		Kiem.dung("huy giua chung nhan lai phan chua tra", CcDonDatHangGiuaBan.traPhan(10, 64, 32, 32) == 5, CcDonDatHangGiuaBan.traPhan(10, 64, 32, 32));
	}

	private static void gia() {
		Kiem.dung("gia tut dan roi dung o san", CcGiaThuMuaTheoCung.gia(4, 0, 2, 1) == 4 && CcGiaThuMuaTheoCung.gia(4, 1, 2, 1) == 4
			&& CcGiaThuMuaTheoCung.gia(4, 2, 2, 1) == 3 && CcGiaThuMuaTheoCung.gia(4, 500, 2, 1) == 1, CcGiaThuMuaTheoCung.gia(4, 2, 2, 1));
		Kiem.dung("moi sang hoi, khong am", CcGiaThuMuaTheoCung.hoi(10, 4) == 6 && CcGiaThuMuaTheoCung.hoi(3, 4) == 0, "");
		Kiem.dung("du tran thi thu ca lo", CcGiaThuMuaTheoCung.soMon(64, 4, 4) == 64 && CcGiaThuMuaTheoCung.soMon(16, 1, 1) == 16, CcGiaThuMuaTheoCung.soMon(64, 4, 4));
		Kiem.dung("tran le thi thu theo phan, khong qua lo", CcGiaThuMuaTheoCung.soMon(64, 1, 4) == 16 && CcGiaThuMuaTheoCung.soMon(16, 2, 5) == 7
			&& CcGiaThuMuaTheoCung.soMon(64, 2, 3) == 43, CcGiaThuMuaTheoCung.soMon(16, 2, 5));
		List<JsonObject> hang = hang("gia_thu_mua_theo_cung");
		Kiem.dung("quay co hang va toi da 24 mon", !hang.isEmpty() && hang.size() <= 24, hang.size());
		for (JsonObject h : hang) {
			Kiem.dung("thu mua " + Json2.chu(h, "mon", "?"), coMon(h) && Json2.nguyen(h, "lo", 0) > 0 && Json2.nguyen(h, "lo", 0) <= 64 && Json2.nguyen(h, "gia", 0) > 0, h);
		}
	}

	private static void thuongNhan() {
		List<JsonObject> hang = hang("thuong_nhan_lang_thang_co");
		int dau = CcThuongNhanLangThangCo.banDuoc(hang, 0).size();
		Kiem.dung("chua ha boss van co hang", dau > 0, dau);
		Kiem.dung("ha boss thi them hang", CcThuongNhanLangThangCo.banDuoc(hang, 1).size() > dau && CcThuongNhanLangThangCo.banDuoc(hang, 100).size() == hang.size(), hang.size());
		for (JsonObject h : hang) {
			Kiem.dung("ban " + Json2.chu(h, "mon", "?"), coMon(h) && Json2.nguyen(h, "sl", 0) > 0 && Json2.nguyen(h, "gia", 0) > 0 && Json2.nguyen(h, "gia", 0) <= 64
				&& Json2.nguyen(h, "ton", 0) > 0, h);
		}
		Kiem.dung("phut con lai lam tron len", CcThuongNhanLangThangCo.phutCon(9600, 0) == 8 && CcThuongNhanLangThangCo.phutCon(100, 99) == 1, "");
		Kiem.dung("het luot thi bang 0", CcThuongNhanLangThangCo.phutCon(100, 100) == 0 && CcThuongNhanLangThangCo.phutCon(0, 500000) == 0, "");
	}

	private static List<JsonObject> hang(String ma) {
		return Json2.ds(Kho2.mot("coche", ma).getAsJsonObject("so"), "hang");
	}

	private static boolean coMon(JsonObject h) {
		return BuiltInRegistries.ITEM.containsKey(Identifier.parse(Json2.chu(h, "mon", "minecraft:khong_co")));
	}
}
