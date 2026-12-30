package dq2coche;

import chung.Kiem;
import dq2nen.Kho2;
import dq2nen.Vung;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Phần tính của bốn cơ chế: lịch trăng, đền linh, mạch đất, mạch quặng sống. */
public class ThuCoChe12 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		trang();
		den();
		machDat();
		machSong();
		for (String ma : List.of("lich_trang_la", "den_linh_khoi_phuc", "mach_dat_can_va_hoi", "mach_quang_song")) {
			var o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " het nhap va co so", o != null && !o.has("nhap") && o.getAsJsonObject("so").size() > 0, o == null ? "thieu" : o.get("so"));
		}
		Kiem.xong();
	}

	private static void trang() {
		Kiem.dung("ngay 3 trang bac, ngay 7 trang xanh", CcLichTrangLa.loai(3, 8, 3, 7).equals("bac") && CcLichTrangLa.loai(15, 8, 3, 7).equals("xanh"), CcLichTrangLa.loai(15, 8, 3, 7));
		Kiem.dung("ngay thuong khong co trang la", CcLichTrangLa.loai(0, 8, 3, 7).isEmpty() && CcLichTrangLa.loai(4, 8, 3, 7).isEmpty(), "");
		Kiem.dung("con may ngay", CcLichTrangLa.conLai(3, 8, 3) == 0 && CcLichTrangLa.conLai(4, 8, 3) == 7 && CcLichTrangLa.conLai(9, 8, 3) == 2, CcLichTrangLa.conLai(4, 8, 3));
		Kiem.dung("chi tinh ban dem", !CcLichTrangLa.dem(6000) && CcLichTrangLa.dem(13000) && CcLichTrangLa.dem(24000L * 5 + 22999) && !CcLichTrangLa.dem(23000), "");
		Kiem.dung("han mot phan tu, khong am", CcLichTrangLa.suaXong(200, 250, 0.25) == 137 && CcLichTrangLa.suaXong(10, 250, 0.25) == 0, CcLichTrangLa.suaXong(200, 250, 0.25));
		long d3 = 24000L * 3;
		Kiem.dung("het dem thi xem sang ngay sau", CcLichTrangLa.ngayToi(6000) == 0 && CcLichTrangLa.ngayToi(d3 + 22999) == 3 && CcLichTrangLa.ngayToi(d3 + 23000) == 4, CcLichTrangLa.ngayToi(d3 + 23000));
		for (String i : List.of("cod", "nautilus_shell", "iron_ingot", "gold_ingot", "copper_ingot")) coMon(i);
	}

	private static void den() {
		int[] can = {16, 8, 6};
		Kiem.dung("lay dung phan con thieu", CcDenLinhKhoiPhuc.nhan(10, 16, 64) == 6 && CcDenLinhKhoiPhuc.nhan(0, 16, 5) == 5 && CcDenLinhKhoiPhuc.nhan(16, 16, 5) == 0, "");
		Kiem.dung("thieu mot mon thi chua sang", !CcDenLinhKhoiPhuc.du(new int[] {16, 8, 5}, can) && CcDenLinhKhoiPhuc.du(new int[] {16, 8, 6}, can), "");
		String t = CcDenLinhKhoiPhuc.tienDo(new int[] {10, 8, 0}, can);
		Kiem.dung("bao phan con thieu", t.contains("6 bánh mì") && t.contains("0 thỏi vàng") && t.contains("6 thạch anh"), t);
		Kiem.dung("trong ban kinh theo mat bang", CcDenLinhKhoiPhuc.trong(0, 0, 48, 0, 48) && !CcDenLinhKhoiPhuc.trong(0, 0, 40, 40, 48), "");
		for (String v : Vung.TAT) {
			String id = CcDenLinhKhoiPhuc.phuc(v)[0];
			Kiem.dung("phuc vung " + v + " co trong game", BuiltInRegistries.MOB_EFFECT.get(Identifier.withDefaultNamespace(id)).isPresent(), id);
		}
		Kiem.dung("khong dung quai cua he khac", !CcDenLinhKhoiPhuc.thuong(List.of("dqboss")) && !CcDenLinhKhoiPhuc.thuong(List.of("dqraid.boss"))
			&& CcDenLinhKhoiPhuc.thuong(List.of("dqquai.hang.khoe", "dq2.quai.q_long_dat")), "");
		// thẻ thật của các hệ: quái raid 2.0 và quái trận mang "dq2raid", boss 2.0 mang "dq2.boss"
		for (String the : List.of("dq2raid", "dq2.boss", "dqboss.linh", "dqboss.khongqua", "dqkhu.quai", "dq2.giu.ct"))
			Kiem.dung("khong dung quai mang the " + the, !CcDenLinhKhoiPhuc.thuong(List.of("dq2.quai.q_long_dat", the)), the);
		String khoa = "minecraft:overworld|-10|30|5";
		Kiem.dung("doc lai cho cua den", CcDenLinhKhoiPhuc.cho(khoa).getX() == -10 && CcDenLinhKhoiPhuc.cho(khoa).getY() == 30 && CcDenLinhKhoiPhuc.cho(khoa).getZ() == 5, CcDenLinhKhoiPhuc.cho(khoa));
		Kiem.dung("den gan tinh theo chieu va khoang cach", CcDenLinhKhoiPhuc.gan(khoa, "minecraft:overworld", 86, 5, 96) && !CcDenLinhKhoiPhuc.gan(khoa, "minecraft:overworld", 87, 5, 96)
			&& !CcDenLinhKhoiPhuc.gan(khoa, "minecraft:the_nether", -10, 5, 96), "");
	}

	private static void machDat() {
		Kiem.gan("can sau mot lan dao", CcMachDatCanVaHoi.sauDao(100, 6), 94, 0.001);
		Kiem.gan("can khong am", CcMachDatCanVaHoi.sauDao(3, 6), 0, 0.001);
		Kiem.gan("mot ngay hoi nua", CcMachDatCanVaHoi.hoi(0, 24000, 2), 50, 0.001);
		Kiem.gan("hoi khong qua day", CcMachDatCanVaHoi.hoi(80, 240000, 2), 100, 0.001);
		Kiem.gan("gio lui thi giu nguyen", CcMachDatCanVaHoi.hoi(40, -500, 2), 40, 0.001);
		Kiem.dung("o am lam tron xuong", CcMachDatCanVaHoi.o("w", -1, 63, 64).equals("w|-1,0"), CcMachDatCanVaHoi.o("w", -1, 63, 64));
		Kiem.dung("mach day thi theo ti le", CcMachDatCanVaHoi.duoc(100, 0.24, 0.25, 0, 8) && !CcMachDatCanVaHoi.duoc(40, 0.24, 0.25, 0, 8), "");
		Kiem.dung("tran xui chi khi con tu nua", CcMachDatCanVaHoi.duoc(50, 0.99, 0.25, 7, 8) && !CcMachDatCanVaHoi.duoc(49, 0.99, 0.25, 70, 8), "");
		Kiem.dung("het mach thi khong co", !CcMachDatCanVaHoi.duoc(0, 0, 0.25, 70, 8), "");
	}

	private static void machSong() {
		int dot = 0;
		for (int cuoc = 1; cuoc <= 100; cuoc++) if (CcMachQuangSong.coDot(cuoc, 8, dot, 3)) dot++;
		Kiem.dung("toi da ba dot moi mach", dot == 3, dot);
		Kiem.dung("dot dau o nhat thu tam", !CcMachQuangSong.coDot(7, 8, 0, 3) && CcMachQuangSong.coDot(8, 8, 0, 3), "");
		Kiem.dung("than giu mach la quai di bo", CcMachQuangSong.giuMach("husk") && !CcMachQuangSong.giuMach("ghast") && !CcMachQuangSong.giuMach("allay"), "");
		// hầm thẳng theo trục x (hai ô cao), phía sau vách có một hốc kín
		var ham = CcMachQuangSong.toi(5, 2, o -> o[2] == 0 && (o[1] == 0 || o[1] == 1) || o[2] == 3 && o[1] == 0);
		Kiem.dung("di het ham trong hop", ham.stream().anyMatch(o -> o[0] == 5) && ham.stream().anyMatch(o -> o[0] == -5) && ham.size() == 22, ham.size());
		Kiem.dung("khong lay hoc kin sau vach", ham.stream().noneMatch(o -> o[2] == 3), "");
		Kiem.dung("bit kin thi chi con o dang dung", CcMachQuangSong.toi(5, 2, o -> false).size() == 1, "");
		Kiem.dung("khong ra ngoai hop", CcMachQuangSong.toi(2, 1, o -> true).size() == 5 * 3 * 5, CcMachQuangSong.toi(2, 1, o -> true).size());
		int kimCuong = 0;
		for (int i = 0; i < 1000; i++) {
			String q = CcMachQuangSong.quang(i / 1000.0, false);
			if (q.equals("minecraft:diamond")) kimCuong++;
		}
		Kiem.dung("kim cuong hiem, duoi 5 %", kimCuong > 0 && kimCuong <= 50, kimCuong);
		for (double r : new double[] {0, 0.5, 0.65, 0.8, 0.9, 0.99}) {
			coMon(CcMachQuangSong.quang(r, false).substring(10));
			coMon(CcMachQuangSong.quang(r, true).substring(10));
		}
	}

	private static void coMon(String id) {
		Kiem.dung("co mon " + id, BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id)), id);
	}
}
