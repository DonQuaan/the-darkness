package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Ảnh Sát: phía đứng, hệ số một đòn, "đòn kế", ngưỡng Kết Liễu, thứ tự Bảy Bước, điểm vạch, thẻ boss; tệp dữ liệu khớp với mã. */
public class ThuAnhSat {
	public static void main(String[] a) {
		phiaDung();
		heSo();
		donKe();
		ketLieu();
		bayBuoc();
		vachVaBoss();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	/** Mục tiêu quay yaw 0 là nhìn về +z. */
	private static void phiaDung() {
		Kiem.dung("thang sau lung", VaiAnhSat.phia(0, 0, -2) == 1, VaiAnhSat.phia(0, 0, -2));
		Kiem.dung("thang truoc mat", VaiAnhSat.phia(0, 0, 2) == -1, VaiAnhSat.phia(0, 0, 2));
		Kiem.dung("ben hong", VaiAnhSat.phia(0, 2, 0) == 0 && VaiAnhSat.phia(0, -2, 0) == 0, "");
		Kiem.dung("lech 59 do khoi sau lung van la sau lung", cung(121) == 1 && cung(-121) == 1, cung(121));
		Kiem.dung("lech 61 do khoi sau lung la ben hong", cung(119) == 0, cung(119));
		Kiem.dung("lech 59 do khoi truoc mat la truc dien", cung(59) == -1 && cung(61) == 0, cung(59));
		Kiem.dung("xoay yaw 90 (nhin -x) thi sau lung la +x", VaiAnhSat.phia(90, 3, 0) == 1 && VaiAnhSat.phia(90, -3, 0) == -1, "");
		Kiem.dung("yaw qua mot vong van dung", VaiAnhSat.phia(-270, 3, 0) == 1, "");
		Kiem.dung("dung trung cho thi khong tinh", VaiAnhSat.phia(0, 0, 0) == 0 && VaiAnhSat.phia(0, Double.NaN, 1) == 0, "");
	}

	/** Phía của người đứng lệch do độ so với hướng nhìn của mục tiêu quay yaw 0. */
	private static int cung(double doLech) {
		double a = Math.toRadians(doLech);
		return VaiAnhSat.phia(0, -Math.sin(a) * 3, Math.cos(a) * 3);
	}

	private static void heSo() {
		Kiem.gan("sau lung +22 %", VaiAnhSat.heGay(1, 0), 1.22, 1e-9);
		Kiem.gan("truc dien -8 %", VaiAnhSat.heGay(-1, 0), 0.92, 1e-9);
		Kiem.gan("ben hong khong doi", VaiAnhSat.heGay(0, 0), 1, 0);
		Kiem.gan("don ke ben hong +60 %", VaiAnhSat.heGay(0, 0.6), 1.6, 1e-9);
		Kiem.gan("don ke truc dien", VaiAnhSat.heGay(-1, 0.6), 1.472, 1e-9);
		Kiem.gan("don ke sau lung dung tran cua khung", VaiAnhSat.heGay(1, 0.6), 1.6, 1e-9);
		Kiem.gan("phan cong am thi bo", VaiAnhSat.heGay(0, -1), 1, 0);
	}

	private static void donKe() {
		UUID x = new UUID(0, 1), y = new UUID(0, 2);
		VaiAnhSat.Nguoi n = new VaiAnhSat.Nguoi();
		Kiem.gan("chua ra chieu thi khong cong", VaiAnhSat.anKe(n, 0, x), 0, 0);
		n.keDen = 220;
		n.keHq = 1;
		Kiem.gan("don ke an 60 %", VaiAnhSat.anKe(n, 130, x), 0.6, 1e-9);
		Kiem.gan("tinh lai cung don van ra mot so", VaiAnhSat.anKe(n, 130, x), 0.6, 1e-9);
		Kiem.gan("con thu hai cung nhat khong an", VaiAnhSat.anKe(n, 130, y), 0, 0);
		Kiem.gan("nhat sau khong an", VaiAnhSat.anKe(n, 140, x), 0, 0);
		n.keDen = 320;
		Kiem.gan("het han thi mat", VaiAnhSat.anKe(n, 320, x), 0, 0);
		n.keDen = 420;
		n.keHq = 0.7;
		Kiem.gan("truoc khi chon nhanh chi 70 %", VaiAnhSat.anKe(n, 400, y), 0.42, 1e-9);
	}

	private static void ketLieu() {
		Kiem.dung("duoi 20 % thi duoc", VaiAnhSat.sapGuc(19.9, 100), "");
		Kiem.dung("dung 20 % thi chua", !VaiAnhSat.sapGuc(20, 100), "");
		Kiem.dung("da guc hay mau hong thi khong", !VaiAnhSat.sapGuc(0, 100) && !VaiAnhSat.sapGuc(5, 0) && !VaiAnhSat.sapGuc(Double.NaN, 100), "");
		Kiem.gan("quai thuong gap doi", VaiAnhSat.phanKetLieu(false), 2, 0);
		Kiem.gan("boss gap 1,4", VaiAnhSat.phanKetLieu(true), 1.4, 0);
		double gan = VaiAnhSat.diemNgam(0.99, 2, 5);
		Kiem.dung("ngam: gan tam hon thi diem cao hon", gan > VaiAnhSat.diemNgam(0.8, 2, 5) && gan > VaiAnhSat.diemNgam(0.99, 4, 5), gan);
		Kiem.dung("ngoai tam hay ngoai goc thi bo", VaiAnhSat.diemNgam(0.5, 1, 5) < 0 && VaiAnhSat.diemNgam(1, 5.1, 5) < 0, "");
		// boss cao to đứng sát: tâm thân lệch hẳn khỏi tâm ngắm nhưng tia ngắm chạm chân
		Kiem.dung("ngam: tia cham than thi trung du tam than o tit tren", VaiAnhSat.diemNgam(1.5, 0.2, 7, 5) > 0, VaiAnhSat.diemNgam(1.5, 0.2, 7, 5));
		Kiem.dung("ngam: con bi tia cham hon con chi gan tam ngam", VaiAnhSat.diemNgam(4.9, 0.2, 7, 5) > VaiAnhSat.diemNgam(-1, 1, 0, 5), "");
		Kiem.dung("ngam: hai con deu cham thi lay con gan", VaiAnhSat.diemNgam(1, 1, 1, 5) > VaiAnhSat.diemNgam(3, 1, 3, 5), "");
		Kiem.dung("ngam: cham ngoai tam thi khong tinh", VaiAnhSat.diemNgam(5.1, 0.2, 7, 5) < 0 && VaiAnhSat.diemNgam(-1, 0.2, 2, 5) < 0, "");
	}

	private static void bayBuoc() {
		Kiem.dung("bac V toi VII bon buoc, tu VIII bay buoc", VaiAnhSat.soBuoc(5) == 4 && VaiAnhSat.soBuoc(7) == 4 && VaiAnhSat.soBuoc(8) == 7 && VaiAnhSat.soBuoc(12) == 7, "");
		cho("sau lung khi nhin +z la -z", VaiAnhSat.choSau(0, 2, 0), 0, -2);
		cho("sau lung khi nhin -x la +x", VaiAnhSat.choSau(90, 2, 0), 2, 0);
		for (float yaw = -180; yaw <= 180; yaw += 45) for (double lech : new double[] {0, 35, -35}) {
			double[] d = VaiAnhSat.choSau(yaw, 1.4, lech);
			Kiem.dung("cho dung o yaw " + yaw + " lech " + lech + " van la sau lung", VaiAnhSat.phia(yaw, d[0], d[1]) == 1, d[0] + ", " + d[1]);
		}
		List<double[]> cho = List.of(new double[] {10, 0, 0}, new double[] {2, 0, 0}, new double[] {5, 0, 0}, new double[] {-4, 0, 0});
		List<Integer> ra = VaiAnhSat.thuTu(new double[] {0, 0, 0}, cho);
		Kiem.dung("nhay tu con gan toi con ke no, khong lap con nao", ra.equals(List.of(1, 2, 0, 3)), ra);
		// boss một mình: 1 nhát của chuỗi cộng phần thêm
		Kiem.dung("mot boss: 4 nhat tu bac VIII, 2 nhat truoc do", 1 + VaiAnhSat.nhatThem(1, 8) == 4 && 1 + VaiAnhSat.nhatThem(1, 12) == 4 && 1 + VaiAnhSat.nhatThem(1, 5) == 2 && 1 + VaiAnhSat.nhatThem(1, 7) == 2, "");
		for (int bac : new int[] {5, 7, 8, 12}) for (int so = 1; so <= VaiAnhSat.soBuoc(bac); so++)
			Kiem.dung("bac " + bac + ", " + so + " muc tieu: khong qua so buoc", so + VaiAnhSat.nhatThem(so, bac) <= VaiAnhSat.soBuoc(bac) && VaiAnhSat.nhatThem(so, bac) >= 0, VaiAnhSat.nhatThem(so, bac));
		Kiem.dung("boss va 4 linh o bac VIII: con du 2 nhat them", VaiAnhSat.nhatThem(5, 8) == 2 && VaiAnhSat.nhatThem(7, 8) == 0, VaiAnhSat.nhatThem(5, 8));
		Kiem.dung("lan dau thang lung, lan sau ben nay, lan nua ben kia", VaiAnhSat.thuLech(0)[0] == 0 && VaiAnhSat.thuLech(1)[0] == 35 && VaiAnhSat.thuLech(2)[0] == -35 && VaiAnhSat.thuLech(3)[0] == 0, "");
		Kiem.dung("khong muc tieu thi chuoi rong", VaiAnhSat.thuTu(new double[] {0, 0, 0}, List.of()).isEmpty(), "");
	}

	private static void cho(String y, double[] d, double x, double z) {
		Kiem.dung(y, Math.abs(d[0] - x) < 1e-9 && Math.abs(d[1] - z) < 1e-9, d[0] + ", " + d[1]);
	}

	private static void vachVaBoss() {
		Kiem.gan("ha hai con", VaiAnhSat.vachThem(VaiAnhSat.vachThem(0, VaiAnhSat.VACH_HA), VaiAnhSat.VACH_HA), 30, 1e-9);
		Kiem.gan("diem cho khong qua 100", VaiAnhSat.vachThem(95, 15), 100, 0);
		Kiem.gan("so am khong tru", VaiAnhSat.vachThem(10, -5), 10, 0);
		Kiem.dung("than boss va boss raid", VaiAnhSat.laBoss(Set.of("dqboss")) && VaiAnhSat.laBoss(Set.of("dqraid.boss")) && VaiAnhSat.laBoss(Set.of("dqquai.hang.hungthan")), "");
		Kiem.dung("linh cua boss va quai thuong thi khong", !VaiAnhSat.laBoss(Set.of("dqboss.linh", "dqboss")) && !VaiAnhSat.laBoss(Set.of("khac")) && !VaiAnhSat.laBoss(Set.of()), "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "anh_sat");
		Kiem.dung("co tep vai/anh_sat.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiAnhSat.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen", Json2.so(o, "gay", 0) == 1.52 && Json2.so(o, "chiu", 0) == 1.08 && Json2.so(o, "ban_cong", 0) == 0.03 && Json2.so(o, "ban_song", -1) == 0, "");
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean tan = m.equals(VaiAnhSat.TAN);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(tan ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (tan ? 400 : 240), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiAnhSat.TAN, VaiAnhSat.KET_LIEU)), ma);
		double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
		Kiem.dung("vach trong khoang", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + ", " + bi);
		Kiem.dung("du 3 loi dung va 3 meo", Json2.ds(o, "loi_dung").size() >= 3 && Json2.dsChu(o, "meo").size() >= 3, "");
	}
}
