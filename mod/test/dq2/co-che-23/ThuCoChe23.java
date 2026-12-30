package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
// Bốn dòng dưới để javac nạp sớm tệp nguồn: các lớp tính (SoHoi, LuatSanh, LuatHopKich, DauChieu, LuatChiaPhan) nằm chung tệp với lớp cơ chế.
import dq2coche.CcDonHopKichTheoVai;
import dq2coche.CcHuyHoi;
import dq2coche.CcNhiemVuChiaPhanBat;
import dq2coche.CcSanhHoiNangCap;
import dq2nen.Kho2;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ThuCoChe23 {
	public static void main(String[] a) {
		huyHoi();
		sanh();
		hopKich();
		chiaPhan();
		duLieu();
		Kiem.xong();
	}

	private static void huyHoi() {
		Kiem.dung("cấp hội theo mốc 100, 300, 600", SoHoi.cap(0, 100, 8) == 1 && SoHoi.cap(99, 100, 8) == 1 && SoHoi.cap(100, 100, 8) == 2 && SoHoi.cap(299, 100, 8) == 2 && SoHoi.cap(300, 100, 8) == 3 && SoHoi.cap(600, 100, 8) == 4, "");
		Kiem.dung("cấp dừng ở trần", SoHoi.cap(10_000_000, 100, 8) == 8, SoHoi.cap(10_000_000, 100, 8));
		Kiem.dung("tên hội bỏ khoảng thừa, chặn ngắn, dài và ký tự lạ", SoHoi.tenHopLe("  Đèn   Đêm ").equals("Đèn Đêm") && SoHoi.tenHopLe("ab").isEmpty() && SoHoi.tenHopLe("x".repeat(25)).isEmpty() && SoHoi.tenHopLe("§cHội đỏ").isEmpty(), SoHoi.tenHopLe("  Đèn   Đêm "));
		JsonObject so = new JsonObject();
		SoHoi.lap(so, "Đèn Đêm", "a", "An");
		String id = SoHoi.hoiCua(so, "a");
		SoHoi.cua(so, "a").getAsJsonObject("tv").addProperty("b", "Bình");
		Kiem.dung("lập hội, người lập làm hội trưởng, tên không trùng", id.equals("h1") && SoHoi.cua(so, "b").get("chu").getAsString().equals("a") && SoHoi.trungTen(so, "đèn đêm"), id);
		Kiem.dung("người ngoài không thuộc hội nào", SoHoi.hoiCua(so, "c").isEmpty() && SoHoi.cua(so, "c") == null, "");
		SoHoi.cua(so, "a").getAsJsonObject("tv").addProperty("d", "Dũng");
		Kiem.dung("mời một người ra thì hội còn nguyên, hội trưởng không đổi", !SoHoi.roi(so, id, "d") && SoHoi.hoiCua(so, "d").isEmpty() && SoHoi.cua(so, "b").get("chu").getAsString().equals("a"), SoHoi.ds(so));
		Kiem.dung("hội trưởng rời thì người kế thay", !SoHoi.roi(so, id, "a") && SoHoi.cua(so, "b").get("chu").getAsString().equals("b"), "");
		Kiem.dung("người cuối rời thì hội giải tán", SoHoi.roi(so, id, "b") && SoHoi.ds(so).isEmpty(), SoHoi.ds(so));
		Kiem.dung("không lặp chữ hội khi ghép tên", SoHoi.khongHoi("Hội An").equals("An") && SoHoi.khongHoi("hội đèn").equals("đèn") && SoHoi.khongHoi("Đèn Đêm").equals("Đèn Đêm") && SoHoi.khongHoi("Hội").equals("Hội"), SoHoi.khongHoi("Hội An"));
		Kiem.dung("trận chung đông người được nhiều hơn", SoHoi.diemChung(20, 1) == 20 && SoHoi.diemChung(20, 3) == 90, SoHoi.diemChung(20, 3));
		Kiem.dung("gửi kho không quá số có và chỗ còn", SoHoi.chuyen(10, 4, 50) == 4 && SoHoi.chuyen(10, 40, 3) == 3 && SoHoi.chuyen(10, 40, -5) == 0, "");
	}

	private static void sanh() {
		Kiem.dung("cấp hội giảm giá 5 phần trăm mỗi cấp, không quá nửa", LuatSanh.giaSau(60, 1, 0.05) == 60 && LuatSanh.giaSau(60, 3, 0.05) == 54 && LuatSanh.giaSau(60, 30, 0.05) == 30, LuatSanh.giaSau(60, 3, 0.05));
		Kiem.dung("góp không quá phần thiếu, số có và một lần", LuatSanh.gopDuoc(60, 0, 100, 10) == 10 && LuatSanh.gopDuoc(60, 55, 100, 10) == 5 && LuatSanh.gopDuoc(60, 0, 3, 10) == 3 && LuatSanh.gopDuoc(54, 60, 9, 10) == 0, "");
		Map<String, Integer> can = new LinkedHashMap<>(Map.of("tro_canh", 80, "dong_an", 6));
		JsonObject gop = new JsonObject();
		gop.addProperty("bai.tro_canh", 80);
		boolean thieu = LuatSanh.daMo(can, gop, "bai");
		gop.addProperty("bai.dong_an", 6);
		Kiem.dung("lò chỉ nhận món gốc của game", "iron_ingot".equals(LuatSanh.nungRa("minecraft", "raw_iron")) && LuatSanh.nungRa("modkhac", "raw_iron") == null && LuatSanh.nungRa("minecraft", "diamond") == null, "");
		Kiem.dung("phòng chỉ mở khi đủ mọi nguyên liệu", !thieu && LuatSanh.daMo(can, gop, "bai"), gop);
	}

	private static void hopKich() {
		Kiem.dung("cặp vai cho đúng kiểu, không phụ thuộc thứ tự", LuatHopKich.capCua("hiep_si", "chu_su") == 2 && LuatHopKich.capCua("chu_su", "hiep_si") == 2 && LuatHopKich.capCua("anh_sat", "te_tu") == 4, LuatHopKich.capCua("hiep_si", "chu_su"));
		Kiem.dung("cùng một vai hay mã lạ thì không nổ", LuatHopKich.capCua("te_tu", "te_tu") < 0 && LuatHopKich.capCua("te_tu", "") < 0, "");
		int[] dem = new int[3];
		String[] vai = {"hiep_si", "thiet_ve", "trong_tran", "cuong_chien", "anh_sat", "tien_thu", "thuong_ky", "chu_su", "te_tu", "hoa_khi_su", "ngu_linh_su", "phong_an_su"};
		for (String v : vai) if (LuatHopKich.nhom(v) >= 0) dem[LuatHopKich.nhom(v)]++;
		Kiem.dung("mười hai vai đều có lối", dem[0] + dem[1] + dem[2] == 12, dem[0] + "/" + dem[1] + "/" + dem[2]);
		UUID an = new UUID(0, 1), binh = new UUID(0, 2);
		DauChieu d = LuatHopKich.don(null, an, "te_tu", 100, true);
		Kiem.dung("người thứ hai kịp trong hai giây, chính mình thì không tính", LuatHopKich.giu(d, binh, 140, 40) && !LuatHopKich.giu(d, binh, 141, 40) && !LuatHopKich.giu(d, an, 110, 40), "");
		d = LuatHopKich.don(d, an, "te_tu", 101, false);
		Kiem.dung("đòn trúng liên tiếp chỉ tính một nhịp", d.lan() == 1 && d.cuoi() == 101, d.lan());
		Kiem.dung("đòn thường sau chiêu không làm mới chiêu", d.chieu() == 100 && !LuatHopKich.giu(d, binh, 141, 40), d.chieu());
		for (int t = 120; t <= 160; t += 20) d = LuatHopKich.don(d, an, "te_tu", t, false);
		Kiem.dung("bốn nhịp cách một giây đủ cho người đi một mình", d.lan() == 4, d.lan());
		Kiem.dung("bỏ quá mười giây thì đếm lại", LuatHopKich.don(d, an, "te_tu", 500, false).lan() == 1, "");
		DauChieu thuong = LuatHopKich.don(null, an, "te_tu", 10, false);
		Kiem.dung("đòn thường một mình không mở được hợp kích đôi", !LuatHopKich.giu(thuong, binh, 11, 40) && !LuatHopKich.giu(null, binh, 11, 40), "");
		Kiem.dung("một mình xoay đủ ba kiểu của lối mình", LuatHopKich.capMotMinh(2, 0) == 2 && LuatHopKich.capMotMinh(2, 1) == 4 && LuatHopKich.capMotMinh(2, 2) == 5 && LuatHopKich.capMotMinh(2, 3) == 2, "");
	}

	private static void chiaPhan() {
		int[] m = LuatChiaPhan.diem(10, -20, 0, 48, 0), n = LuatChiaPhan.diem(10, -20, 0, 48, 1), z = LuatChiaPhan.diem(10, -20, 1, 48, 0);
		Kiem.dung("hai ngọn đối nhau, cách 96 khối", m[0] - n[0] == 96 && m[1] == n[1] && z[0] == 10 && z[1] == 28, m[0] + " " + n[0]);
		JsonObject so = new JsonObject(), v = LuatChiaPhan.moi(0, 0, 0, "minecraft:overworld");
		so.add("chu", v);
		Kiem.dung("một mình thắp được cả hai, mỗi giây một nhịp", LuatChiaPhan.toc(false, v, 0, "chu") == 1 && LuatChiaPhan.toc(false, v, 1, "chu") == 1, "");
		LuatChiaPhan.vao(v, "ban");
		Kiem.dung("người làm cùng thấy đúng việc, người ngoài không", LuatChiaPhan.viecCua(so, "ban").equals("chu") && LuatChiaPhan.viecCua(so, "chu").equals("chu") && LuatChiaPhan.viecCua(so, "la").isEmpty(), "");
		int dau = LuatChiaPhan.toc(true, v, 0, "chu");
		v.addProperty("ai_a", "chu");
		Kiem.dung("hai người nhanh gấp ba, đã nhận ngọn này thì không nhận ngọn kia", dau == 3 && LuatChiaPhan.toc(true, v, 1, "chu") == 0 && LuatChiaPhan.toc(true, v, 0, "ban") == 0 && LuatChiaPhan.toc(true, v, 1, "ban") == 3, dau);
		LuatChiaPhan.roi(v);
		Kiem.dung("bạn rời thì phần chia được xoá", !v.has("ban") && !v.has("ai_a") && LuatChiaPhan.viecCua(so, "ban").isEmpty(), v);
		LuatChiaPhan.vao(v, "ban");
		Kiem.dung("bạn chưa góp công thì chỉ chủ được thưởng", LuatChiaPhan.duocThuong("chu", v).equals(Set.of("chu")), LuatChiaPhan.duocThuong("chu", v));
		v.addProperty("ban_gop", true);
		LuatChiaPhan.tach(v);
		Kiem.dung("chủ đi riêng thì người đã góp vẫn được thưởng", !v.has("ban") && LuatChiaPhan.duocThuong("chu", v).equals(Set.of("chu", "ban")) && LuatChiaPhan.toc(false, v, 0, "chu") == 1, v);
		LuatChiaPhan.vao(v, "ban");
		v.addProperty("ban_gop", true);
		Kiem.dung("vào lại cũng chỉ thưởng một lần", LuatChiaPhan.duocThuong("chu", v).size() == 2, LuatChiaPhan.duocThuong("chu", v));
	}

	private static void duLieu() {
		Kiem.moKho();
		for (String ma : new String[] {"huy_hoi", "sanh_hoi_nang_cap", "don_hop_kich_theo_vai", "nhiem_vu_chia_phan_bat"}) {
			JsonObject o = Kho2.mot("coche", ma);
			boolean co = false;
			try {
				co = o != null && !o.has("nhap") && Class.forName(o.get("lop").getAsString(), false, ThuCoChe23.class.getClassLoader()) != null;
			} catch (ClassNotFoundException e) {
				co = false;
			}
			Kiem.dung("tệp " + ma + " hết nháp và trỏ đúng lớp", co, ma);
		}
		JsonObject s = Kho2.mot("coche", "sanh_hoi_nang_cap").getAsJsonObject("so");
		boolean du = true;
		for (String phong : LuatSanh.PHONG) {
			boolean coGia = false;
			for (String v : SoHoi.VAT) coGia |= s.has(phong + "_" + v);
			du &= coGia;
		}
		Kiem.dung("phòng nào cũng có giá, không mở miễn phí", du, s);
	}
}
