package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.LuatDon;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/** Phép tính của Phong Ấn Sư: cộng ấn, hệ số ấn qua trần đội, phần gặt, trần hồi máu, thời gian giữ, chọn mục tiêu; dữ liệu khớp với mã. */
public class ThuPhongAnSu {
	public static void main(String[] a) {
		an();
		gatVaHoi();
		giu();
		giuCho();
		chonVaThay();
		motMinh();
		duLieu();
		Kiem.xong();
	}

	private static void an() {
		int so = 0;
		for (int i = 1; i <= 7; i++) {
			so = VaiPhongAnSu.congAn(so, true, 1);
			Kiem.dung("nhat thu " + i, so == Math.min(i, 5), so);
		}
		Kiem.dung("an da tan thi dem lai", VaiPhongAnSu.congAn(5, false, 1) == 1, VaiPhongAnSu.congAn(5, false, 1));
		Kiem.dung("xich khac hai an, khong qua tran", VaiPhongAnSu.congAn(4, true, 2) == 5 && VaiPhongAnSu.congAn(0, false, 2) == 2, "");
		Kiem.dung("so am khong bot an", VaiPhongAnSu.congAn(3, true, -2) == 3, "");
		Kiem.gan("du an: ca doi danh dau them 7,5 %", VaiPhongAnSu.heAn(5, true), 1.075, 1e-9);
		Kiem.gan("du an: con quai danh nhe di 7,5 %", VaiPhongAnSu.heAn(5, false), 0.925, 1e-9);
		Kiem.gan("khong an thi khong doi", VaiPhongAnSu.heAn(0, true) * VaiPhongAnSu.heAn(0, false), 1, 1e-9);
		Kiem.dung("hai nguoi khac mot con: lay bo nhieu nhat", VaiPhongAnSu.anTinh(3, 4) == 4 && VaiPhongAnSu.anTinh() == 0, VaiPhongAnSu.anTinh(3, 4));
		LuatDon c = new LuatDon(false, 10, 100);
		c.nhan(LuatDon.DOI, VaiPhongAnSu.heAn(5, false) * VaiPhongAnSu.BOSS_VUONG);
		Kiem.gan("boss vuong xich: don con 69 %, khong lot tran doi", c.xong(), 6.9, 1e-9);
	}

	private static void gatVaHoi() {
		Kiem.gan("gat 5 an bang 90 % mot nhat", VaiPhongAnSu.phanGat(5), 0.9, 1e-9);
		Kiem.gan("gat 0 an thi khong gay gi", VaiPhongAnSu.phanGat(0), 0, 1e-9);
		Kiem.gan("hoi it thi du", VaiPhongAnSu.hoiDuoc(1, 20, 0), 1, 1e-9);
		Kiem.gan("dong quai thi chi 25 % mau", VaiPhongAnSu.hoiDuoc(12, 20, 0), 5, 1e-9);
		Kiem.gan("da hoi 4 thi con 1", VaiPhongAnSu.hoiDuoc(3, 20, 4), 1, 1e-9);
		Kiem.gan("het phan thi khong am", VaiPhongAnSu.hoiDuoc(3, 20, 9), 0, 1e-9);
		// hồi liên tục mỗi nửa giây suốt một phút: mọi khoảng 10 giây đều không vượt trần
		ArrayDeque<double[]> so = new ArrayDeque<>();
		double[] luc = new double[1200];
		for (int t = 0; t < 1200; t += 10) {
			double h = VaiPhongAnSu.hoiDuoc(0.7, 20, VaiPhongAnSu.tongHoi(so, t));
			if (h > 0) so.addLast(new double[] {t, h});
			luc[t] = h;
		}
		double nhieu = 0, tong = 0;
		for (int t = 0; t < 1200; t++) {
			double s = 0;
			for (int k = t; k < Math.min(1200, t + 200); k++) s += luc[k];
			nhieu = Math.max(nhieu, s);
			tong += luc[t];
		}
		Kiem.dung("khoang 10 giay nao cung khong qua 5 mau", nhieu <= 5 + 1e-9, nhieu);
		Kiem.dung("qua 10 giay thi hoi tiep duoc", tong > 25, tong);
	}

	private static void giu() {
		Kiem.dung("xich giu quai thuong 3 giay", VaiPhongAnSu.thoiGian(VaiPhongAnSu.GIU, 1, false) == 60, "");
		Kiem.dung("boss chi mot phan tu", VaiPhongAnSu.thoiGian(VaiPhongAnSu.GIU, 1, true) == 15 && VaiPhongAnSu.thoiGian(VaiPhongAnSu.KHOA, 1, true) == 20, "");
		Kiem.dung("chua du bac thi ngan hon", VaiPhongAnSu.thoiGian(VaiPhongAnSu.GIU, 0.7, false) == 42, VaiPhongAnSu.thoiGian(VaiPhongAnSu.GIU, 0.7, false));
		Kiem.dung("hieu qua la van trong khoang", VaiPhongAnSu.thoiGian(80, 9, false) == 80 && VaiPhongAnSu.thoiGian(80, 0, false) == 20, "");
		Kiem.dung("ngam thang thang dung gan", VaiPhongAnSu.diemNgam(0.99, 9, 10) > VaiPhongAnSu.diemNgam(0.65, 2, 10), "");
		Kiem.dung("cung huong thi lay con gan", VaiPhongAnSu.diemNgam(0.95, 3, 10) > VaiPhongAnSu.diemNgam(0.95, 8, 10), "");
		Kiem.dung("sau lung hoac qua xa thi khong", VaiPhongAnSu.diemNgam(-1, 3, 10) < 0 && VaiPhongAnSu.diemNgam(1, 10.5, 10) < 0, "");
		double cach = 10;
		int buoc = 0;
		while (VaiPhongAnSu.tocKeo(cach) > 0 && buoc < 99) {
			cach -= VaiPhongAnSu.tocKeo(cach);
			buoc++;
		}
		Kiem.dung("keo tu 10 khoi: dung truoc mat, khong vuot qua nguoi", cach > 2 && cach <= VaiPhongAnSu.CHO_DUNG && buoc <= 24, cach + " sau " + buoc);
		Kiem.dung("than boss khong bi keo", VaiPhongAnSu.laBoss(Set.of("dqboss")) && VaiPhongAnSu.laBoss(Set.of("dqraid.boss", "dqraid")) && VaiPhongAnSu.laBoss(List.of("dqquai.hang.hungthan")), "");
		Kiem.dung("linh, tinh nhue, quai raid thi troi duoc", !VaiPhongAnSu.laBoss(Set.of("dqboss.linh", "dqboss")) && !VaiPhongAnSu.laBoss(Set.of("dqquai.hang.tinhnhue")) && !VaiPhongAnSu.laBoss(Set.of("dqraid")) && !VaiPhongAnSu.laBoss(Set.of()), "");
	}

	/** Phantom trôi từng chút, enderman biến đi: đứng yên đủ ba giây thì mỗi tick phải về đúng chỗ, mà con đang rơi vẫn rơi. */
	private static void giuCho() {
		Vec3 neo = new Vec3(3, 64, 0);
		Kiem.dung("dung yen thi khong doi gi", VaiPhongAnSu.choGiu(neo, neo, true, false).equals(neo), "");
		Vec3 cho = neo;
		for (int t = 0; t < 60; t++) cho = VaiPhongAnSu.choGiu(cho, cho.add(0.2, -0.15, 0.1), true, true);
		Kiem.dung("phantom tu bay 60 tick van o cho cu", cho.equals(neo), cho);
		cho = VaiPhongAnSu.choGiu(neo, new Vec3(3.3, 63.6, 0.2), true, false);
		Kiem.dung("con di bo: keo ngang ve, van cho roi", cho.equals(new Vec3(3, 63.6, 0)), cho);
		cho = VaiPhongAnSu.choGiu(neo, new Vec3(3, 64.4, 0), true, false);
		Kiem.dung("con di bo: khong nhay len duoc", cho.equals(neo), cho);
		Vec3 xa = new Vec3(20, 50, -11);
		Kiem.dung("enderman bien di thi bat ve, luc dang keo cung vay", VaiPhongAnSu.choGiu(neo, xa, true, false).equals(neo) && VaiPhongAnSu.choGiu(neo, xa, false, false).equals(neo), "");
		Vec3 keo = neo.add(-1.1, 0.5, 0);
		Kiem.dung("dang keo thi de no di theo xich", VaiPhongAnSu.choGiu(neo, keo, false, false).equals(keo), "");
	}

	private static void chonVaThay() {
		// nhìn thẳng con ở xa trong khi có con khác đứng sát bên, lệch 32 độ: phải trúng con đang nhìn
		Kiem.dung("con dang nhin thang con dung sat ben", VaiPhongAnSu.diemChon(8.7, 0.99, 9, 10) > VaiPhongAnSu.diemChon(-1, 0.85, 1, 10), "");
		Kiem.dung("hai con cung tren tia nhin: con dung truoc", VaiPhongAnSu.diemChon(2, 0.9, 2, 10) > VaiPhongAnSu.diemChon(6, 1, 6, 10), "");
		Kiem.dung("boss cao dung sat, nhin vao chan van trung", VaiPhongAnSu.diemChon(1.5, 0.4, 3, 10) > 0 && VaiPhongAnSu.diemNgam(0.4, 3, 10) < 0, "");
		Kiem.dung("khong cham thi theo tam ngam", VaiPhongAnSu.diemChon(-1, 0.9, 4, 10) == VaiPhongAnSu.diemNgam(0.9, 4, 10) && VaiPhongAnSu.diemChon(11, 0.1, 11, 10) < 0, "");
		Kiem.dung("khoa ngan khong cat khoa dai", !VaiPhongAnSu.thayGiu(180, 0, 140, 0, 100) && VaiPhongAnSu.thayGiu(140, 0, 180, 0, 100), "");
		Kiem.dung("khoa thay xich, xich khong thay khoa", VaiPhongAnSu.thayGiu(170, 1, 140, 0, 100) && !VaiPhongAnSu.thayGiu(140, 0, 170, 1, 100), "");
		Kiem.dung("het han dung luc thi thay duoc", VaiPhongAnSu.thayGiu(100, 0, 170, 1, 100), "");
		Map<UUID, VaiPhongAnSu.An> so = new HashMap<>();
		for (int i = 0; i < VaiPhongAnSu.SO_CON; i++) them(so, i, 200 + i);
		VaiPhongAnSu.nhuongCho(so, 100);
		Kiem.dung("so day: chi bo con sap tan nhat", so.size() == VaiPhongAnSu.SO_CON - 1 && !so.containsKey(new UUID(0, 0)), so.size());
		VaiPhongAnSu.nhuongCho(so, 210);
		Kiem.dung("con cho thi khong bo ai", so.size() == VaiPhongAnSu.SO_CON - 1, so.size());
		them(so, 99, 300);
		VaiPhongAnSu.nhuongCho(so, 210);
		Kiem.dung("so day: bo het an da tan truoc", so.size() == VaiPhongAnSu.SO_CON - 10 && so.containsKey(new UUID(0, 11)), so.size());
	}

	private static void them(Map<UUID, VaiPhongAnSu.An> so, int ma, int het) {
		VaiPhongAnSu.An a = new VaiPhongAnSu.An();
		a.het = het;
		so.put(new UUID(0, ma), a);
	}

	private static void motMinh() {
		Kiem.gan("mot minh gay them 22 %, khung nhan du", SoVai.heVai(1, VaiPhongAnSu.heRieng(true, true)), 1.22, 1e-9);
		Kiem.gan("mot minh chiu bot 12 %, khung nhan du", SoVai.heVai(1, VaiPhongAnSu.heRieng(true, false)), 0.88, 1e-9);
		Kiem.gan("co ban o gan thi khong bu", VaiPhongAnSu.heRieng(false, true) * VaiPhongAnSu.heRieng(false, false), 1, 1e-9);
	}

	private static void duLieu() {
		Kiem.moKho();
		JsonObject o = Kho2.mot("vai", "phong_an_su");
		Kiem.dung("co tep vai, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("lop tro dung", o.get("lop").getAsString().equals(VaiPhongAnSu.class.getName()), o.get("lop"));
		Kiem.gan("ban_cong bang du nam an", o.get("ban_cong").getAsDouble(), VaiPhongAnSu.heAn(5, true) - 1, 1e-9);
		Kiem.dung("so nen theo de xuat", o.get("gay").getAsDouble() == 0.88 && o.get("chiu").getAsDouble() == 0.94 && o.get("ban_song").getAsDouble() == 0.09, "");
		for (var c : o.getAsJsonArray("chieu")) {
			JsonObject k = c.getAsJsonObject();
			boolean a = k.get("nhanh").getAsString().equals("a");
			Kiem.dung("chieu " + k.get("ma"), k.get("ma").getAsString().equals(a ? "xich_troi" : "gat") && k.get("hoi").getAsInt() == (a ? 280 : 240), k.get("hoi"));
		}
		JsonObject v = o.getAsJsonObject("vach");
		Kiem.dung("vach trong khoang", v.get("danh").getAsInt() == 2 && v.get("bi_danh").getAsInt() >= 1 && v.get("bi_danh").getAsInt() <= 6, v);
	}
}
