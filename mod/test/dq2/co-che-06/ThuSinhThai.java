package dq2coche;

import chung.Kiem;
import dq2nen.Kho2;
import java.util.List;
import java.util.Set;

/** Phần tính của bốn cơ chế sinh thái (CC-055 đến CC-058), chạy ngoài game. */
public final class ThuSinhThai {
	public static void main(String[] args) {
		Kiem.moKho();

		// CC-055 tổ quái
		Kiem.dung("to: chua du 20 phut thi khong moc", CcToQuaiLanRong.capTo(19, 20, 20, 3) == 0, CcToQuaiLanRong.capTo(19, 20, 20, 3));
		Kiem.dung("to: cap tang theo thoi gian bo, co tran", CcToQuaiLanRong.capTo(20, 20, 20, 3) == 1 && CcToQuaiLanRong.capTo(45, 20, 20, 3) == 2 && CcToQuaiLanRong.capTo(100000, 20, 20, 3) == 3, "1,2,3");
		Kiem.dung("to: quai con manh dan", CcToQuaiLanRong.manh(1, 0) == 1 && CcToQuaiLanRong.manh(2, 5) > CcToQuaiLanRong.manh(2, 0), CcToQuaiLanRong.manh(2, 5));
		Kiem.gan("to: suc manh co tran", CcToQuaiLanRong.manh(3, 1000), 2, 0);
		Kiem.dung("to: o am toa do tach dung", !CcToQuaiLanRong.khoaO("a", -1, 0, 128).equals(CcToQuaiLanRong.khoaO("a", 1, 0, 128)), CcToQuaiLanRong.khoaO("a", -1, 0, 128));
		Kiem.dung("to: huong dong nam tay bac", CcToQuaiLanRong.huong(1, 0).equals("đông") && CcToQuaiLanRong.huong(0, 1).equals("nam") && CcToQuaiLanRong.huong(-1, 0).equals("tây") && CcToQuaiLanRong.huong(0, -1).equals("bắc"), CcToQuaiLanRong.huong(1, 1));
		Kiem.dung("to: moi vung co vat lieu rieng", dq2nen.Vung.TAT.stream().map(CcToQuaiLanRong::vatLieu).distinct().count() == dq2nen.Vung.TAT.size(), CcToQuaiLanRong.vatLieu("sa_mac"));

		var to = com.google.gson.JsonParser.parseString("{\"a\":{\"luc\":10},\"b\":{\"luc\":5},\"c\":{\"luc\":95}}").getAsJsonObject();
		Kiem.dung("to: day so thi to gia nhat khong ai dung nhuong cho", "b".equals(CcToQuaiLanRong.toBoDi(to, 100, 60, r -> false)) && "a".equals(CcToQuaiLanRong.toBoDi(to, 100, 60, r -> r.get("luc").getAsInt() == 5)), CcToQuaiLanRong.toBoDi(to, 100, 60, r -> false));
		Kiem.dung("to: to con tre hoac co nguoi dung thi giu", CcToQuaiLanRong.toBoDi(to, 50, 60, r -> false) == null && CcToQuaiLanRong.toBoDi(to, 100, 60, r -> true) == null && CcToQuaiLanRong.toBoDi(new com.google.gson.JsonObject(), 100, 60, r -> false) == null, "null");
		var da = com.google.gson.JsonParser.parseString("{\"a\":9,\"b\":2,\"c\":7}").getAsJsonObject();
		CcToQuaiLanRong.gioiHan(da, 2);
		Kiem.dung("to: so moc ghe co tran, bo o cu nhat", da.size() == 2 && !da.has("b"), da);
		CcToQuaiLanRong.gioiHan(da, -1);
		Kiem.dung("to: tran am thi so rong, khong vang loi", da.size() == 0, da);

		// CC-056 cân bằng loài
		Kiem.dung("loai: hoi mot con moi 3 phut, khong am", CcCanBangLoaiTheoVung.conLai(12, 8, 3) == 10 && CcCanBangLoaiTheoVung.conLai(2, 999, 3) == 0, CcCanBangLoaiTheoVung.conLai(12, 8, 3));
		Kiem.dung("loai: san lai rai van hoi (giu phut le)", CcCanBangLoaiTheoVung.mocMoi(10, 12, 3) == 10 && CcCanBangLoaiTheoVung.mocMoi(10, 17, 3) == 16, CcCanBangLoaiTheoVung.mocMoi(10, 17, 3));
		Kiem.dung("loai: thien dich khac con moi", List.of("minecraft:zombie", "minecraft:spider", "minecraft:husk", "minecraft:skeleton", "minecraft:enderman").stream().noneMatch(l -> CcCanBangLoaiTheoVung.thienDich(l, List.of()).equals(l)), CcCanBangLoaiTheoVung.thienDich("minecraft:spider", List.of()));
		List<String> cung = List.of("q_a", "q_b", "q_c");
		Kiem.dung("loai: loai 2.0 lay loai ke tiep trong vung, vong lai", CcCanBangLoaiTheoVung.thienDich("q_a", cung).equals("q_b") && CcCanBangLoaiTheoVung.thienDich("q_c", cung).equals("q_a"), CcCanBangLoaiTheoVung.thienDich("q_c", cung));
		Kiem.dung("loai: khong dung quai cua tran, raid, hang, spawner", CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dq2.quai.q_a", "dq2raid")) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("quantri.spawner")) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dqboss.thu")), true);
		Kiem.dung("loai: quai thuong va quai 2.0 tu nhien thi tinh", !CcCanBangLoaiTheoVung.cuaHeKhac(Set.of()) && !CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dq2.quai.q_a", "dq2.net.dung_tuong", "dq2.coche.xet")), false);
		Kiem.dung("loai: quai 2.0 da xet dot bien, dot bien, canh cho, co hang van la quai tu nhien", !CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dq2.quai.q_a", "dq2.db", "dq2.db.mua", "dq2.canh.1.2.3", "dq2.tach"))
			&& !CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dqquai.hang.khoe", "dqquai.roi.khoe")), false);
		Kiem.dung("loai: xac song giu do, quai duoc goi, ke thu co ten thi de yen", CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dqquai.xacsong")) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dq2.quai.q_a", "dq2.goibay")) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("dq2.coche.kethu")), true);
		Kiem.dung("loai: the do mod khac gan cho moi con (Fighting Styles gan svm_fs.setup cho ca the gioi) khong bien no thanh quai cua he khac", !CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("svm_fs.setup"))
			&& !CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("svm_fs.setup", "dq2.quai.q_a", "dqquai.hang.khoe")) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("svm_fs.setup", "dq2raid")) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("svm_fs.setup", "quantri.spawner")), CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("svm_fs.setup")));
		for (String t : List.of("elkonia.brynjar.mob", "rnt.minion", "blue.tr.rib.mob", "trueEnding_guardphantom", "collective.fromspawner"))
			Kiem.dung("loai: linh cua boss, quai duoc goi cua mod khac thi de yen: " + t, CcCanBangLoaiTheoVung.cuaHeKhac(Set.of(t)) && CcCanBangLoaiTheoVung.cuaHeKhac(Set.of("svm_fs.setup", t)), true);
		for (String l : List.of("zombie", "skeleton", "parched", "silverfish", "pillager", "evoker", "vex", "ravager", "breeze", "piglin", "piglin_brute", "zombified_piglin", "hoglin", "zoglin", "ghast", "guardian", "shulker", "creaking"))
			Kiem.dung("loai: co ten tieng Viet cho " + l, !CcCanBangLoaiTheoVung.ten("minecraft:" + l).equals("quái lạ"), CcCanBangLoaiTheoVung.ten("minecraft:" + l));
		String mot = Kho2.tatCa("quai").keySet().iterator().next();
		Kiem.dung("loai: ten loai 2.0 lay tu du lieu, ten goc la tieng Viet", !CcCanBangLoaiTheoVung.ten(mot).equals("loài lạ") && CcCanBangLoaiTheoVung.ten("minecraft:zombie").equals("Thây Ma"), CcCanBangLoaiTheoVung.ten(mot));

		// CC-057 lần dấu
		int[] q = CcLanDauSanThuLon.diemTiep(100, -50, 0, 24), q2 = CcLanDauSanThuLon.diemTiep(100, -50, Math.PI / 2, 24);
		Kiem.dung("dau: diem sau cach dung so khoi theo huong", q[0] == 124 && q[1] == -50 && q2[0] == 100 && q2[1] == -26, q[0] + "," + q[1] + " " + q2[0] + "," + q2[1]);
		Kiem.dung("dau: con dau dan theo vung, mac dinh khong chay nang", CcLanDauSanThuLon.loaiThu("nether").equals("minecraft:wither_skeleton") && CcLanDauSanThuLon.loaiThu("nghia_dia").equals("minecraft:husk"), CcLanDauSanThuLon.loaiThu("nether"));
		Kiem.dung("dau: ba dau roi toi thu", CcLanDauSanThuLon.TEN_DAU.length == 4, CcLanDauSanThuLon.TEN_DAU.length);

		var dau = com.google.gson.JsonParser.parseString("{\"p1\":{\"b\":1},\"p2\":{\"b\":3,\"con\":\"a\"}}").getAsJsonObject();
		Kiem.dung("dau: con khac doi dang thi so giu nguyen", !CcLanDauSanThuLon.theoMa(dau, "z", "b") && dau.getAsJsonObject("p2").get("con").getAsString().equals("a"), dau);
		Kiem.dung("dau: thu doi dang thi dau tro sang ma moi", CcLanDauSanThuLon.theoMa(dau, "a", "b") && dau.getAsJsonObject("p2").get("con").getAsString().equals("b") && !dau.getAsJsonObject("p1").has("con"), dau);

		// CC-058 kẻ thù có tên
		Kiem.dung("thu: cap tang moi lan ha, co tran", CcKeGietThanhKeThuCo.capMoi(0, 3) == 1 && CcKeGietThanhKeThuCo.capMoi(2, 3) == 3 && CcKeGietThanhKeThuCo.capMoi(3, 3) == 3, CcKeGietThanhKeThuCo.capMoi(3, 3));
		Kiem.gan("thu: mau theo cap tinh tu mau goc, khong chong dan", CcKeGietThanhKeThuCo.heMau(3, 0.5), 2.5, 1e-9);
		Kiem.dung("thu: danh hieu co loai, biet danh, so La Ma", CcKeGietThanhKeThuCo.danhHieu("Nhện", "Gai Đen", 2).equals("Nhện Gai Đen II"), CcKeGietThanhKeThuCo.danhHieu("Nhện", "Gai Đen", 2));

		var kt = com.google.gson.JsonParser.parseString("{\"u1\":{\"ten\":\"Nhện Gai Đen II\"},\"u2\":{}}").getAsJsonObject();
		Kiem.dung("thu: con hoa than tim lai duoc theo ten", "u1".equals(CcKeGietThanhKeThuCo.theoTen(kt, "Nhện Gai Đen II")) && CcKeGietThanhKeThuCo.theoTen(kt, "Nhện") == null && CcKeGietThanhKeThuCo.theoTen(new com.google.gson.JsonObject(), "") == null, CcKeGietThanhKeThuCo.theoTen(kt, "Nhện Gai Đen II"));

		for (String ma : List.of("to_quai_lan_rong", "can_bang_loai_theo_vung", "lan_dau_san_thu_lon", "ke_giet_thanh_ke_thu_co")) {
			var so = Kho2.mot("coche", ma).getAsJsonObject("so");
			Kiem.dung(ma + ": co tran thuong moi gio", so.has("tran_gio") && so.get("tran_gio").getAsInt() > 0, so.get("tran_gio"));
		}
		Kiem.xong();
	}
}
