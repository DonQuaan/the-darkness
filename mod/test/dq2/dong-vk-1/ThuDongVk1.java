package dq2vukhi;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.loi.Json2;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Phần tính của sáu dòng vũ khí và việc khuôn, lớp, món trong dữ liệu thật khớp nhau; không cần người chơi. */
public class ThuDongVk1 {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		cuongMau();
		damLung();
		dauAn();
		daySet();
		dongCung();
		dungNhip();
		nhacNhip();
		duLieuThat();
		Kiem.xong();
	}

	static void cuongMau() {
		Kiem.gan("đầy máu không cộng", DongCuongMau.heSo(20, 20, 0.5), 1, 1e-9);
		Kiem.gan("mất nửa máu cộng nửa phần", DongCuongMau.heSo(10, 20, 0.5), 1.25, 1e-9);
		Kiem.gan("gần cạn máu cộng gần đủ", DongCuongMau.heSo(1, 20, 0.6), 1.57, 1e-9);
		Kiem.gan("máu vượt trần không trừ", DongCuongMau.heSo(30, 20, 0.5), 1, 1e-9);
		Kiem.gan("số lạ coi như đầy máu", DongCuongMau.heSo(Double.NaN, 20, 0.5) + DongCuongMau.heSo(5, 0, 0.5), 2, 1e-9);
	}

	static void damLung() {
		// yRot 0 là nhìn về +z, nên đứng ở -z là sau lưng
		Kiem.dung("đứng thẳng sau lưng", DongDamLung.sauLung(0, 0, -2), "");
		Kiem.dung("đứng trước mặt không tính", !DongDamLung.sauLung(0, 0, 2), "");
		Kiem.dung("đứng ngang hông không tính", !DongDamLung.sauLung(0, 2, 0) && !DongDamLung.sauLung(0, -2, 0), "");
		Kiem.dung("chéo sau vẫn tính", DongDamLung.sauLung(0, 1, -1), "");
		Kiem.dung("mục tiêu quay sang -x thì sau lưng là +x", DongDamLung.sauLung(90, 2, 0) && !DongDamLung.sauLung(90, -2, 0), "");
		Kiem.dung("góc quay quá một vòng vẫn đúng", DongDamLung.sauLung(360, 0, -2), "");
		Kiem.dung("đứng trùng chỗ hoặc số lạ không tính", !DongDamLung.sauLung(0, 0, 0) && !DongDamLung.sauLung(Float.NaN, 0, -2), "");
	}

	static void dauAn() {
		double[] n = new double[4];
		Kiem.dung("ba nhát đầu cộng dấu", DongDauAn.ghi(n, 7, 0, 4) == 1 && DongDauAn.ghi(n, 7, 12, 4) == 2 && DongDauAn.ghi(n, 7, 24, 4) == 3, n[1]);
		Kiem.dung("nhát thứ tư là đủ và đếm lại", DongDauAn.ghi(n, 7, 36, 4) == 4 && n[1] == 0, n[1]);
		Kiem.dung("sau khi bùng bắt đầu từ một", DongDauAn.ghi(n, 7, 48, 4) == 1, n[1]);
		Kiem.dung("con bị quét lan cùng tick không cướp dấu", DongDauAn.ghi(n, 9, 48, 4) == 0 && n[0] == 7 && n[1] == 1, n[0]);
		Kiem.dung("đổi mục tiêu là mất dấu cũ", DongDauAn.ghi(n, 9, 60, 4) == 1 && DongDauAn.ghi(n, 7, 72, 4) == 1, n[1]);
		Kiem.dung("còn trong hạn thì giữ", DongDauAn.ghi(n, 7, 72 + DongDauAn.NHO_LAU, 4) == 2, n[1]);
		Kiem.dung("bỏ lâu quá thì mất", DongDauAn.ghi(n, 7, 73 + 2 * DongDauAn.NHO_LAU, 4) == 1, n[1]);
	}

	static void daySet() {
		double[] goc = {0, 0, 0};
		double[][] vt = {{9, 0, 0}, {3, 0, 0}, {6, 0, 0}, {40, 0, 0}};
		int[] thu = DongDaySet.chuoi(vt, goc, 4, 6);
		Kiem.dung("nhảy nối tiếp từ con này sang con gần nhất", Arrays.equals(thu, new int[] {1, 2, 0}), Arrays.toString(thu));
		Kiem.dung("không quá số con của dòng", DongDaySet.chuoi(vt, goc, 4, 2).length == 2, "");
		Kiem.dung("con đầu ở ngoài tầm thì thôi", DongDaySet.chuoi(vt, goc, 2, 3).length == 0, "");
		double[][] dong = new double[12][];
		for (int i = 0; i < 12; i++) dong[i] = new double[] {i * 0.5, 0, 0};
		thu = DongDaySet.chuoi(dong, goc, 6, 20);
		Kiem.dung("nhiều nhất tám con, mỗi con một lần", thu.length == 8 && Arrays.stream(thu).distinct().count() == 8, Arrays.toString(thu));
		Kiem.dung("không có ai thì rỗng", DongDaySet.chuoi(new double[0][], goc, 6, 3).length == 0, "");
		Kiem.dung("số con bằng không hoặc âm thì không nhảy", DongDaySet.chuoi(vt, goc, 4, 0).length == 0 && DongDaySet.chuoi(vt, goc, 4, -3).length == 0, "");
	}

	static void dongCung() {
		Kiem.dung("nhãn trùm, trùm raid, quái giữ chỗ đều không đóng cứng", DongDongCung.laBoss(Set.of("dqboss"), "zombie") && DongDongCung.laBoss(Set.of("dqraid.boss.1"), "husk") && DongDongCung.laBoss(List.of("x", "dq2.giu.ct"), "zombie"), "");
		Kiem.dung("quái thường của raid vẫn đóng cứng được", !DongDongCung.laBoss(Set.of("dqraid", "dqraid.3.1"), "zombie"), "");
		Kiem.dung("trùm gốc của game cũng chỉ bị chậm", DongDongCung.laBoss(Set.of(), "wither") && DongDongCung.laBoss(Set.of(), "warden"), "");
		Kiem.dung("quái thường thì đóng được", !DongDongCung.laBoss(Set.of("dq2.thu"), "zombie"), "");
		double[] n = new double[4];
		Kiem.dung("ba nhát đủ thì đóng cứng", DongDongCung.dem(n, 7, 0, 3, 40) == 1 && DongDongCung.dem(n, 7, 12, 3, 40) == 2 && DongDongCung.dem(n, 7, 24, 3, 40) == 3 && n[3] == 64, n[3]);
		Kiem.dung("đang cứng thì nhát đánh không dồn", DongDongCung.dem(n, 7, 36, 3, 40) == 0, n[1]);
		Kiem.dung("con bị quét lan cùng nhát không giành chỗ", DongDongCung.dem(n, 9, 36, 3, 40) == 0 && n[0] == 7 && n[3] == 64, n[0]);
		Kiem.dung("con đang cứng vẫn chưa được đếm lại", DongDongCung.dem(n, 7, 50, 3, 40) == 0, n[1]);
		Kiem.dung("hết cứng thì đếm lại từ một", DongDongCung.dem(n, 7, 64, 3, 40) == 1 && n[3] == 0, n[1]);
		Kiem.dung("đổi sang con khác thì đếm từ một", DongDongCung.dem(n, 9, 76, 3, 40) == 1 && n[0] == 9, n[0]);
		Kiem.dung("không tra được món thì vẫn hiện chữ", !DongDongCung.nhuongChu(null) && !DongDongCung.nhuongChu(new JsonObject()), "");
	}

	static void dungNhip() {
		double[] n = new double[4];
		Kiem.dung("nhát mở đầu chưa có nấc", DongDungNhip.nac(n, 100, 16, 4, 3) == 0 && DongDungNhip.ghi(n, 100, 16, 4, 3) == 0, n[1]);
		Kiem.dung("đúng nhịp ở hai mép cửa đều lên nấc", DongDungNhip.ghi(n, 112, 16, 4, 3) == 1 && DongDungNhip.ghi(n, 132, 16, 4, 3) == 2, n[1]);
		Kiem.dung("hỏi trước không đổi trạng thái", DongDungNhip.nac(n, 148, 16, 4, 3) == 3 && n[1] == 2 && n[0] == 133, n[1]);
		Kiem.dung("không vượt nấc trần", DongDungNhip.ghi(n, 148, 16, 4, 3) == 3 && DongDungNhip.ghi(n, 164, 16, 4, 3) == 3, n[1]);
		Kiem.dung("quét lan cùng tick hưởng nấc, không chốt lại", DongDungNhip.nac(n, 164, 16, 4, 3) == 3 && DongDungNhip.ghi(n, 164, 16, 4, 3) == -1, n[1]);
		Kiem.dung("đánh dồn là lỡ nhịp", DongDungNhip.ghi(n, 170, 16, 4, 3) == 0, n[1]);
		Kiem.dung("đánh trễ cũng lỡ", DongDungNhip.ghi(n, 186, 16, 4, 3) == 1 && DongDungNhip.ghi(n, 207, 16, 4, 3) == 0, n[1]);
	}

	static void nhacNhip() {
		Kiem.dung("đều nhịp thì không nhắc", DongDungNhip.loiLech(12, 16, 4) == null && DongDungNhip.loiLech(20, 16, 4) == null, "");
		Kiem.dung("vội và chậm được nhắc khác nhau", DongDungNhip.loiLech(11, 16, 4).contains("vội") && DongDungNhip.loiLech(21, 16, 4).contains("chậm"), "");
		Kiem.dung("nhát đầu, cùng tick và sau quãng nghỉ dài không nhắc", DongDungNhip.loiLech(0, 16, 4) == null && DongDungNhip.loiLech(49, 16, 4) == null && DongDungNhip.loiLech(48, 16, 4) != null, "");
	}

	static void duLieuThat() throws Exception {
		Kiem.moKho();
		Kiem.dung("món thật có Dấu Ấn hay Đúng Nhịp thì Đóng Cứng nhường chữ", DongDongCung.nhuongChu(Kho2.mot("vukhi", "doc_the_end_vo_mau")) && DongDongCung.nhuongChu(Kho2.mot("vukhi", "doc_san_chuong_luoi_chuong")), "");
		Kiem.dung("món thật chỉ có Đóng Cứng đếm thì vẫn hiện chữ", !DongDongCung.nhuongChu(Kho2.mot("vukhi", "doc_sa_mac_tho_thuy_tinh")), "");
		String[][] khuon = {{"cuong_mau", "DongCuongMau"}, {"dam_lung", "DongDamLung"}, {"dau_an", "DongDauAn"}, {"day_set", "DongDaySet"}, {"dong_cung", "DongDongCung"}, {"dung_nhip", "DongDungNhip"}};
		for (String[] k : khuon) {
			JsonObject khai = Kho2.mot("dong", k[0]);
			Dong d = (Dong) Khoi2.dung(Json2.chu(khai, "lop", ""));
			int mon = 0;
			StringBuilder sai = new StringBuilder();
			for (var e : Kho2.tatCa("vukhi").entrySet()) for (JsonObject x : Json2.ds(e.getValue(), "dong")) {
				if (!k[0].equals(Json2.chu(x, "ma", ""))) continue;
				mon++;
				try {
					new ChayDong.DongCam(khai, x.has("so") ? x.getAsJsonObject("so") : new JsonObject(), d, 0);
				} catch (RuntimeException loi) {
					sai.append(' ').append(e.getKey());
				}
			}
			Kiem.dung(k[0] + ": khuôn trỏ đúng lớp, món thật dựng được tham số", d.getClass().getSimpleName().equals(k[1]) && mon > 0 && sai.isEmpty(), mon + " mon, sai:" + sai);
			Kiem.dung(k[0] + ": dòng bị động, không chiếm chuột phải", !ChayDong.coDung(d), "");
		}
	}
}
