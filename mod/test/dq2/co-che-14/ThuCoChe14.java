package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2coche.CcBienDemCoHiem.HiemBien;
import dq2coche.CcHamNhieuTangCoLoiTat.ChotHam;
import dq2coche.CcPhongBayVaCoQuan.PhongCoQuan;
import dq2nen.CoChe;
import dq2nen.Kho2;
import dq2nen.KhungCoChe;
import java.util.Arrays;

/** Phần tính của bốn cơ chế: biển đêm, phòng cơ quan, rương cần chìa, hầm lối tắt; và cả bốn mở được từ dữ liệu thật. */
public final class ThuCoChe14 {
	public static void main(String[] args) {
		Kiem.moGame();
		Kiem.moKho();
		bienDem();
		coQuan();
		ruong();
		ham();
		mo();
		Kiem.xong();
	}

	static void bienDem() {
		Kiem.dung("muc dung o vong dau tien con thay bo", HiemBien.muc(i -> i != 1) == 1 && HiemBien.muc(i -> false) == 0 && HiemBien.muc(i -> true) == 3, "1,0,3");
		Kiem.gan("gan bo khong co hiem", HiemBien.tiLe(0, false, 0.05, 0.35), 0, 0);
		Kiem.gan("muc 3 khong den", HiemBien.tiLe(3, false, 0.05, 0.35), 0.15, 1e-9);
		Kiem.gan("muc 3 co den it hiem hon", HiemBien.tiLe(3, true, 0.05, 0.35), 0.0525, 1e-9);
		boolean chiMaDuoc = true, coThuyQuai = false;
		for (int i = 0; i < 6; i++) {
			chiMaDuoc &= HiemBien.loai(1, i) == 0;
			coThuyQuai |= HiemBien.loai(3, i) == 2;
		}
		Kiem.dung("muc 1 chi ma duoc, muc 3 co thuy quai", chiMaDuoc && coThuyQuai, chiMaDuoc + "," + coThuyQuai);
		double[] v = HiemBien.keo(10, 0, 0.12);
		Kiem.dung("xoay keo ve tam va cuon ngang", v[0] > 0.11 && v[1] > 0.05, Arrays.toString(v));
		Kiem.dung("o giua tam thi khong keo", Arrays.equals(HiemBien.keo(0, 0, 0.12), new double[2]), "0,0");
	}

	static void coQuan() {
		boolean trongKhoang = true;
		var loai = new java.util.HashSet<Integer>();
		for (int i = 0; i < 300; i++) {
			String khoa = "minecraft:overworld@" + i * 7919L;
			int c = PhongCoQuan.canNang(khoa);
			trongKhoang &= c >= 5 && c <= 40;
			loai.add(PhongCoQuan.kieu(khoa));
		}
		Kiem.dung("can nang luon trong 5..40", trongKhoang, trongKhoang);
		Kiem.dung("du ba kieu co quan", loai.equals(java.util.Set.of(0, 1, 2)), loai);
		int[] thu = PhongCoQuan.thuTu(12345, 4), xep = thu.clone();
		Arrays.sort(xep);
		Kiem.dung("thu tu den la hoan vi, cung hat thi giong", Arrays.equals(xep, new int[] {0, 1, 2, 3}) && Arrays.equals(thu, PhongCoQuan.thuTu(12345, 4)), Arrays.toString(thu));
		int buoc = 0;
		for (int i : thu) buoc = PhongCoQuan.tiep(thu, buoc, i);
		Kiem.dung("bam dung ca day thi xong", buoc == 4, buoc);
		Kiem.dung("bam sai thi ve dau", PhongCoQuan.tiep(thu, 2, thu[0]) == 0, PhongCoQuan.tiep(thu, 2, thu[0]));
		Kiem.dung("day da xong hoac rong thi bam them khong vang chi so", PhongCoQuan.tiep(thu, 4, thu[0]) == 0 && PhongCoQuan.tiep(new int[0], 0, 0) == 0, "0,0");
	}

	static void ruong() {
		Kiem.dung("ruong doi luon khoa", CcRuongCanChiaVung.lon(true, 99, 3), "doi");
		int khoa = 0;
		for (int i = 0; i < 3000; i++) if (CcRuongCanChiaVung.lon(false, i * 274177L, 3)) khoa++;
		Kiem.gan("ruong don khoa khoang mot phan ba", khoa / 3000.0, 1.0 / 3, 0.05);
		Kiem.dung("tinh nhue chac chan roi chia", CcRuongCanChiaVung.rot(true, 0.99, 0.08, 0, 12), "tinh");
		Kiem.dung("quai thuong truot khi chua toi tran xui", !CcRuongCanChiaVung.rot(false, 0.99, 0.08, 10, 12), 10);
		Kiem.dung("lan thu 12 chac chan roi", CcRuongCanChiaVung.rot(false, 0.99, 0.08, 11, 12), 11);
		String dinh = CcRuongCanChiaVung.vungTai("minecraft:overworld", "minecraft:jagged_peaks", 130);
		String thap = CcRuongCanChiaVung.vungTai("minecraft:overworld", "minecraft:jagged_peaks", 80);
		String sau = CcRuongCanChiaVung.vungTai("minecraft:overworld", "minecraft:plains", 20);
		Kiem.dung("vung cua chia theo do cao, khong theo mai che hay gio", dinh.equals("bau_troi") && thap.equals("nui_bang") && sau.equals("long_dat")
			&& CcRuongCanChiaVung.vungTai("minecraft:overworld", "minecraft:plains", 70).equals("phe_tich"), dinh + "," + thap + "," + sau);
	}

	static void ham() {
		Kiem.dung("o luoi 8 khoi gom dung, ca toa do am", ChotHam.oLuoi(0, 64, 0) == ChotHam.oLuoi(7, 71, 7) && ChotHam.oLuoi(-1, 64, 0) != ChotHam.oLuoi(0, 64, 0), "luoi");
		Kiem.dung("so o can ep trong khoang", ChotHam.can(100, 6, 24) == 6 && ChotHam.can(1_000_000, 6, 24) == 24 && ChotHam.can(512 * 6 * 10, 6, 24) == 10, "6,24,10");
		Kiem.dung("o cua ham thi di tat", ChotHam.duoc(true, 5, 12, -1, 12000, 500, 200), "cua");
		Kiem.dung("xa cua va chua chet thi khong", !ChotHam.duoc(true, 80, 12, -1, 12000, 500, 200), "xa");
		Kiem.dung("vua chet thi di tu xa duoc, qua han thi khong", ChotHam.duoc(true, 80, 12, 100, 12000, 500, 200) && !ChotHam.duoc(true, 80, 12, 12001, 12000, 500, 200), "chet");
		Kiem.dung("dang giao chien hoac khac chieu thi khong", !ChotHam.duoc(true, 5, 12, -1, 12000, 20, 200) && !ChotHam.duoc(false, 5, 12, -1, 12000, 500, 200), "chan");
	}

	static void mo() {
		for (String ma : new String[] {"bien_dem_co_hiem", "phong_bay_va_co_quan", "ruong_can_chia_vung", "ham_nhieu_tang_co_loi_tat"}) {
			String thay = "mo duoc";
			try {
				JsonObject o = Kho2.mot("coche", ma);
				var dung = KhungCoChe.class.getDeclaredConstructor(String.class, JsonObject.class);
				dung.setAccessible(true);
				((CoChe) Class.forName(o.get("lop").getAsString()).getConstructor().newInstance()).mo(dung.newInstance(ma, o));
				if (o.has("nhap")) thay = "con nhap";
			} catch (Exception | LinkageError e) {
				thay = String.valueOf(e.getCause() != null ? e.getCause() : e);
			}
			Kiem.dung("co che " + ma + " dang ky moc va trang", thay.equals("mo duoc"), thay);
		}
	}
}
