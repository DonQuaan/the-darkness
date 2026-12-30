package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import dq2nen.loi.ThamSo;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Sáu dòng vũ khí: phần tính thuần, và tệp khai trỏ đúng lớp, đúng chuyện dòng nào chiếm chuột phải. */
public class ThuDongVk2 {
	private static final List<String> MA = List.of("gai_chong", "ghi_no", "goi_bong", "hat_tung", "hut_mau", "ket_lieu");

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		gai();
		ghiNo();
		bong();
		hatTung();
		hutMau();
		ketLieu();
		Kiem.xong();
	}

	private static void khai() throws ReflectiveOperationException {
		Set<String> bam = Set.of("ghi_no", "goi_bong");
		for (String ma : MA) {
			JsonObject k = Kho2.mot("dong", ma);
			Object d = Khoi2.dung(Json2.chu(k, "lop", ""));
			Kiem.dung(ma + ": lop dung duoc va la Dong", d instanceof Dong, d);
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			boolean coHoi = p.co("hoi") && ChayDong.coDung((Dong) d);
			Kiem.dung(ma + ": chuot phai dung nhu khai", coHoi == bam.contains(ma), coHoi);
		}
		int so = 0;
		for (Map.Entry<String, JsonObject> m : Kho2.tatCa("vukhi").entrySet()) for (JsonObject x : Json2.ds(m.getValue(), "dong")) {
			String ma = Json2.chu(x, "ma", "");
			if (!MA.contains(ma)) continue;
			ThamSo p = new ThamSo(Kho2.mot("dong", ma), x.has("so") ? x.getAsJsonObject("so") : new JsonObject(), 0);
			so++;
			// cửa sổ ghi nợ và bóng phải tan trước khi hồi xong, không thì bấm lại đè lên lượt cũ
			if (bam.contains(ma) && p.nguyen("lau") >= p.nguyen("hoi")) Kiem.dung(m.getKey() + "/" + ma + ": lau ngan hon hoi", false, p.nguyen("lau") + " / " + p.nguyen("hoi"));
		}
		Kiem.dung("tham so cua moi mon dung sau dong nay doc duoc", so > 0, so);
	}

	private static void gai() {
		double[] n = new double[4];
		Kiem.dung("gai: nhat dau mo vong rut", DongGaiChong.ghi(n, 7, 100, 100, 3) && n[1] == 1 && n[3] == 1, n[1]);
		Kiem.dung("gai: quet ngang cung tick khong cuop gai", !DongGaiChong.ghi(n, 8, 100, 100, 3) && n[0] == 7 && n[1] == 1, n[0]);
		Kiem.dung("gai: nhat tiep them tang, khong mo vong moi", !DongGaiChong.ghi(n, 7, 112, 100, 3) && n[1] == 2 && n[2] == 112, n[1]);
		DongGaiChong.ghi(n, 7, 124, 100, 3);
		DongGaiChong.ghi(n, 7, 136, 100, 3);
		Kiem.dung("gai: khong qua so tang toi da", n[1] == 3, n[1]);
		Kiem.dung("gai: doi muc tieu thi chong lai, vong moi", DongGaiChong.ghi(n, 8, 150, 100, 3) && n[0] == 8 && n[1] == 1 && n[3] == 2, n[3]);
		Kiem.dung("gai: ngung qua lau thi chong lai", DongGaiChong.ghi(n, 8, 251, 100, 3) && n[1] == 1 && n[3] == 3, n[1]);
		double[] m = new double[4];
		DongGaiChong.ghi(m, 3, 10, 100, 6);
		Kiem.dung("gai: dung het han van giu tang", !DongGaiChong.ghi(m, 3, 110, 100, 6) && m[1] == 2, m[1]);
		Kiem.gan("gai: mau rut = goc x he x tang", DongGaiChong.rut(10, 0.08, 6), 4.8, 1e-9);
	}

	private static void ghiNo() {
		double[] n = {200, 0, 0, 0};
		Kiem.dung("no: ke dau tien la con no", DongGhiNo.ghi(n, 5, 6) && n[1] == 5 && n[2] == 6, n[2]);
		Kiem.dung("no: don vao ke khac khong tinh", !DongGhiNo.ghi(n, 9, 50) && n[2] == 6, n[2]);
		DongGhiNo.ghi(n, 5, 4);
		Kiem.gan("no: cong don", n[2], 10, 1e-9);
		Kiem.dung("no: so la khong vao so", !DongGhiNo.ghi(n, 5, Double.NaN) && !DongGhiNo.ghi(n, 5, Double.POSITIVE_INFINITY) && !DongGhiNo.ghi(n, 5, -3) && n[2] == 10, n[2]);
		Kiem.gan("no: doi them mot phan", DongGhiNo.tien(40, 0.3, 10), 12, 1e-9);
		Kiem.gan("no: co tran theo sat thuong goc", DongGhiNo.tien(1e9, 0.5, 10), 10 * DongGhiNo.TRAN, 1e-9);
		Kiem.dung("no: chua ghi gi thi khong doi", DongGhiNo.tien(0, 0.3, 10) == 0, DongGhiNo.tien(0, 0.3, 10));
	}

	private static void bong() {
		double[] n = {1, 300, 100, 0};
		Kiem.dung("bong: danh theo roi nghi mot nhip", DongGoiBong.toiNhip(n, 100) && !DongGoiBong.toiNhip(n, 105) && DongGoiBong.toiNhip(n, 110), n[2]);
		Kiem.dung("bong: het gio thi thoi", !DongGoiBong.toiNhip(n, 300), n[1]);
		Kiem.dung("bong: chua goi thi khong danh", !DongGoiBong.toiNhip(new double[4], 0), "");
		// yaw 0 là nhìn về +Z: sau lưng là -Z, bên phải là -X
		double[] c = DongGoiBong.choBong(10, 20, 0);
		Kiem.dung("bong: dung sau lung ben phai", Math.abs(c[0] - 9.2) < 1e-6 && Math.abs(c[1] - 19.2) < 1e-6, c[0] + " " + c[1]);
		double[] e = DongGoiBong.choBong(0, 0, 90);
		Kiem.dung("bong: xoay theo huong nhin", Math.abs(e[0] - 0.8) < 1e-6 && Math.abs(e[1] + 0.8) < 1e-6, e[0] + " " + e[1]);
	}

	private static void hatTung() {
		double[] n = new double[4];
		StringBuilder ra = new StringBuilder();
		for (int t = 0; t < 8; t++) ra.append(DongHatTung.toiLuot(n, t * 12, 4) ? 'x' : '.');
		Kiem.dung("hat: cu 4 nhat mot lan", ra.toString().equals("...x...x"), ra);
		double[] m = new double[4];
		DongHatTung.toiLuot(m, 0, 3);
		Kiem.dung("hat: quet ngang cung tick chi tinh mot nhat", !DongHatTung.toiLuot(m, 0, 3) && !DongHatTung.toiLuot(m, 0, 3) && m[0] == 1, m[0]);
		Kiem.dung("hat: the trum, quai tran, ke duoc giu la trum", DongLaoChem.theTrum(Set.of("dqboss")) && DongLaoChem.theTrum(Set.of("a", "dqraid.boss")) && DongLaoChem.theTrum(Set.of("dq2.giu.ct")), "");
		Kiem.dung("hat: the cua quai thuong khong la trum", !DongLaoChem.theTrum(Set.of()) && !DongLaoChem.theTrum(Set.of("dq2.quai.x", "dqquai.hang.tinhnhue")), "");
		// thây ma 0,6 x 1,95 và người ender 0,6 x 2,9 thì bay
		Kiem.dung("hat: quai co nguoi thi bay", !DongHatTung.khongBay(false, false, 0, 0.6, 1.95) && !DongHatTung.khongBay(false, false, 0.05, 0.6, 2.9), "");
		Kiem.dung("hat: trum khong bay", DongHatTung.khongBay(true, false, 0, 0.6, 1.95), "");
		Kiem.dung("hat: con dang cuoi khong bay", DongHatTung.khongBay(false, true, 0, 0.6, 1.95), "");
		Kiem.dung("hat: con nang, con to khong bay", DongHatTung.khongBay(false, false, 0.75, 1.95, 2.2) && DongHatTung.khongBay(false, false, 0, 4, 4) && DongHatTung.khongBay(false, false, 0, 0.9, 3.5), "");
	}

	private static void hutMau() {
		double[] n = new double[4];
		Kiem.gan("hut: mot phan sat thuong", DongHutMau.luong(n, 100, 10, 0.06, 2), 0.6, 1e-9);
		Kiem.gan("hut: bi tran chan", DongHutMau.luong(n, 105, 100, 0.06, 2), 1.4, 1e-9);
		Kiem.gan("hut: het tran trong giay do", DongHutMau.luong(n, 119, 100, 0.06, 2), 0, 1e-9);
		Kiem.gan("hut: sang giay sau lai duoc", DongHutMau.luong(n, 120, 100, 0.06, 2), 2, 1e-9);
		Kiem.dung("hut: so la thi khong hoi", DongHutMau.luong(n, 200, Double.NaN, 0.06, 2) == 0 && DongHutMau.luong(n, 200, Double.POSITIVE_INFINITY, 0.06, 2) == 0 && DongHutMau.luong(n, 200, -1, 0.06, 2) == 0, "");
		Kiem.dung("hut: hoi theo mau mat that, khong do duoc thi lay so truoc giap", DongHutMau.that(3, 10) == 3 && DongHutMau.that(0, 10) == 0 && DongHutMau.that(-1, 10) == 10, "");
		double tong = 0;
		double[] m = new double[4];
		for (int t = 1000; t < 1100; t++) tong += DongHutMau.luong(m, t, 500, 0.12, 4);
		Kiem.gan("hut: 5 giay danh lien tuc khong qua 5 lan tran", tong, 20, 1e-9);
	}

	private static void ketLieu() {
		Kiem.dung("ket lieu: dung nguong la tinh", DongKetLieu.sapGuc(5, 20, 0.25), "");
		Kiem.dung("ket lieu: tren nguong thi khong", !DongKetLieu.sapGuc(5.1, 20, 0.25), "");
		Kiem.dung("ket lieu: da chet, mau la thi khong", !DongKetLieu.sapGuc(0, 20, 0.25) && !DongKetLieu.sapGuc(Double.NaN, 20, 0.25) && !DongKetLieu.sapGuc(1, 0, 0.25), "");
	}
}
