package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/** Phần tính của bốn cơ chế CC-191 tới CC-194 và dữ liệu thật của chúng. */
public class ThuCoChe29 {
	// Nhắc bốn lớp chính trước để javac nạp tệp nguồn của chúng, nhờ đó thấy cả các lớp phụ nằm cùng tệp.
	private static final Class<?>[] NAP = {CcBeCaTrungVaNhanGiong.class, CcChuongVatNuoiChoSan.class, CcThuPhongChepChienTich.class, CcTauNhacHoiSiKhi.class};

	public static void main(String[] a) {
		// CC-191
		int[] me = {1, 2, 3}, bo = {4, 5, 6};
		int[] con = LuatBeCa.lai(me, bo, new double[] {0.2, 0.9, 0, 0}, 0.15, false, Set.of());
		Kiem.dung("con lay nen me, van bo, dang me", LuatBeCa.ma(con).equals("1,5,3"), LuatBeCa.ma(con));
		con = LuatBeCa.lai(me, bo, new double[] {0.7, 0.1, 0.8, 0.5}, 0.15, false, Set.of());
		Kiem.dung("dot bien doi mau van, dang cua bo", LuatBeCa.ma(con).equals("1,8,6"), LuatBeCa.ma(con));
		con = LuatBeCa.lai(me, bo, new double[] {0.2, 0.9, 0, 0}, 0.15, true, Set.of("1,5,3", "0,0,3"));
		Kiem.dung("tran xui: ra kieu chua gap, giu dang", !Set.of("1,5,3", "0,0,3").contains(LuatBeCa.ma(con)) && con[2] == 3, LuatBeCa.ma(con));
		Set<String> het = new java.util.HashSet<>();
		for (int i = 0; i < 256; i++) het.add(i / 16 + "," + i % 16 + ",3");
		con = LuatBeCa.lai(me, bo, new double[] {0.2, 0.9, 0, 0.999}, 0.15, true, het);
		Kiem.dung("da gap het mau cua dang nay thi van ra con binh thuong", LuatBeCa.ma(con).equals("1,5,3"), LuatBeCa.ma(con));
		Kiem.dung("ghi ra doc lai y nguyen", LuatBeCa.ma(LuatBeCa.so("15,0,11")).equals("15,0,11"), "");
		Kiem.dung("mo ta co ten mau", LuatBeCa.moTa("14,0,0").equals("nền đỏ, vân trắng, dáng 1"), LuatBeCa.moTa("14,0,0"));
		Kiem.dung("diem dep co tran 14", LuatBeCa.diemBe(9, 9, 100) == 14 && LuatBeCa.diemBe(0, 1, 7) == 1 && LuatBeCa.diemBe(2, 3, 8) == 9, LuatBeCa.diemBe(9, 9, 100));
		Kiem.dung("ba hang be", LuatBeCa.hang(10).equals("Bể đẹp") && LuatBeCa.hang(5).equals("Bể dễ nhìn") && LuatBeCa.hang(4).equals("Bể còn trống trải"), "");
		// CC-192
		Kiem.dung("du dieu kien thi khong vuong", LuatChuong.vuong(true, true, true, true, false, 0).isEmpty(), "");
		Kiem.dung("tung dieu kien deu co loi giai thich", !LuatChuong.vuong(false, true, true, true, false, 0).isEmpty() && !LuatChuong.vuong(true, false, true, true, false, 0).isEmpty()
			&& !LuatChuong.vuong(true, true, false, true, false, 0).isEmpty() && !LuatChuong.vuong(true, true, true, false, false, 0).isEmpty() && !LuatChuong.vuong(true, true, true, true, true, 0).isEmpty(), "");
		Kiem.dung("cho them lam tron len phut", LuatChuong.vuong(true, true, true, true, false, 1201).contains("2 phút"), LuatChuong.vuong(true, true, true, true, false, 1201));
		Kiem.dung("chua cham lan nao thi khong phai cho", LuatChuong.conNghi(0, 50, 6000) == 0 && LuatChuong.conNghi(100, 1100, 6000) == 5000 && LuatChuong.conNghi(100, 9000, 6000) == 0, "");
		Set<String> the = Set.of("dq2.cham.2", "dq2.chanluc.900", "khac");
		Kiem.dung("doc so tren the cua con vat", LuatChuong.docThe(the, "dq2.cham.") == 2 && LuatChuong.docThe(the, "dq2.chanluc.") == 900 && LuatChuong.docThe(Set.of("dq2.cham.x"), "dq2.cham.") == 0, "");
		// CC-193
		JsonObject boss = JsonParser.parseString("{\"cach_pha\":[{\"loi\":\"Chặt xích.\"},{\"loi\":\"Dụ vào cột.\"}],\"meo\":\"Chặt xích.\"}").getAsJsonObject();
		Kiem.dung("loi cach pha roi toi meo, bo cau trung", LuatSach.goiY(boss).equals(List.of("Chặt xích.", "Dụ vào cột.")), LuatSach.goiY(boss));
		Kiem.dung("boss thieu du lieu thi khong co goi y", LuatSach.goiY(new JsonObject()).isEmpty(), "");
		JsonObject thieu = JsonParser.parseString("{\"cach_pha\":[{\"ma\":\"x\"},{\"loi\":\"\"}],\"meo\":\"Né sang bên.\"}").getAsJsonObject();
		Kiem.dung("cach pha khong co loi thi chi con meo", LuatSach.goiY(thieu).equals(List.of("Né sang bên.")), LuatSach.goiY(thieu));
		Kiem.dung("moc sach chi tinh khi tron", LuatSach.datMoc(5, 5) && LuatSach.datMoc(10, 5) && !LuatSach.datMoc(6, 5) && !LuatSach.datMoc(0, 5) && !LuatSach.datMoc(5, 0), "");
		// CC-194
		Deque<Integer> ds = new ArrayDeque<>();
		boolean som = CcTauNhacHoiSiKhi.them(ds, 100, 600, 4, 3) | CcTauNhacHoiSiKhi.them(ds, 102, 600, 4, 3) | CcTauNhacHoiSiKhi.them(ds, 110, 600, 4, 3);
		Kiem.dung("not don sat qua thi bo", !som && ds.size() == 2, ds);
		Kiem.dung("du not thi xong va bat dau lai", CcTauNhacHoiSiKhi.them(ds, 120, 600, 4, 3) && ds.isEmpty(), ds);
		CcTauNhacHoiSiKhi.them(ds, 0, 600, 4, 3);
		CcTauNhacHoiSiKhi.them(ds, 50, 600, 4, 3);
		Kiem.dung("not qua cu roi khoi ban nhac", !CcTauNhacHoiSiKhi.them(ds, 620, 600, 4, 3) && ds.size() == 2, ds);
		Kiem.dung("chua vao tran thi giu nguyen", CcTauNhacHoiSiKhi.conLai(2400, 2400, 10_000, 10) == 2400, "");
		Kiem.dung("trong tran thi hao dan toi 0", CcTauNhacHoiSiKhi.conLai(2400, 2400, 0, 10) == 2390 && CcTauNhacHoiSiKhi.conLai(5, 2400, 20, 10) == 0, "");
		Kiem.dung("tran tan thi phan dung do mat", CcTauNhacHoiSiKhi.conLai(2390, 2400, 600, 10) == 0 && CcTauNhacHoiSiKhi.conLai(0, 2400, 0, 10) == 0, "");
		// du lieu that
		Kiem.moGame();
		Kiem.moKho();
		for (String ma : List.of("be_ca_trung_va_nhan_giong", "chuong_vat_nuoi_cho_san", "thu_phong_chep_chien_tich", "tau_nhac_hoi_si_khi")) {
			JsonObject o = Kho2.mot("coche", ma);
			boolean dung = false;
			try {
				dung = o != null && !o.has("nhap") && Class.forName(o.get("lop").getAsString()).getDeclaredConstructor().newInstance() instanceof dq2nen.CoChe;
			} catch (ReflectiveOperationException e) {
				dung = false;
			}
			Kiem.dung("lop dung duoc: " + ma, dung, "");
		}
		JsonObject tau = Kho2.mot("coche", "tau_nhac_hoi_si_khi").getAsJsonObject("so");
		Kiem.dung("ban nhac go kip trong cua so", tau.get("not").getAsInt() * tau.get("cach").getAsInt() < tau.get("cua_so").getAsInt(), tau);
		long khongGoiY = Kho2.tatCa("boss").values().stream().filter(b -> b.has("cach_pha") && LuatSach.goiY(b).isEmpty()).count();
		Kiem.dung("boss nao co cach pha cung chep duoc loi", khongGoiY == 0, khongGoiY);
		Kiem.xong();
	}
}
