package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Hiệp Sĩ: cộng dấu, cửa đỡ đúng nhịp, chia phần đòn gánh, khiên máu, chọn bạn và mục tiêu, Thành Luỹ theo bậc; tệp dữ liệu khớp với mã. */
public class ThuHiepSi {
	public static void main(String[] a) {
		dau();
		doNhip();
		ganh();
		khienVaVach();
		chon();
		tuyenAn();
		thanhLuy();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void dau() {
		Kiem.dung("dau dau tien", VaiHiepSi.congDau(0, 0, 100) == 1, VaiHiepSi.congDau(0, 0, 100));
		Kiem.dung("cong them khi con hieu luc", VaiHiepSi.congDau(2, 200, 100) == 3, VaiHiepSi.congDau(2, 200, 100));
		Kiem.dung("toi da ba dau", VaiHiepSi.congDau(3, 200, 100) == 3, VaiHiepSi.congDau(3, 200, 100));
		Kiem.dung("dau da tan thi dem lai tu dau", VaiHiepSi.congDau(3, 100, 100) == 1, VaiHiepSi.congDau(3, 100, 100));
		Kiem.dung("het dung tick thi mat", VaiHiepSi.soDau(3, 260, 259) == 3 && VaiHiepSi.soDau(3, 260, 260) == 0, "");
		Kiem.dung("8 giay", VaiHiepSi.SONG_DAU == 160, VaiHiepSi.SONG_DAU);
		Kiem.gan("ba dau cong 12 %", VaiHiepSi.heDau(3, true), 1.12, 1e-9);
		Kiem.gan("dau khong doi don nhan vao", VaiHiepSi.heDau(3, false), 1, 0);
		Kiem.gan("so la bi ep", VaiHiepSi.heDau(99, true), 1.12, 1e-9);
	}

	private static void doNhip() {
		// khiên thường: chắn được từ tick thứ 5 sau khi giơ
		Kiem.dung("chua qua do tre thi chua phai do", !VaiHiepSi.dungNhip(4, 5), "");
		Kiem.dung("vua chan duoc", VaiHiepSi.dungNhip(5, 5), "");
		Kiem.dung("cuoi cua", VaiHiepSi.dungNhip(9, 5), "");
		Kiem.dung("gio san tu lau thi khong co dau", !VaiHiepSi.dungNhip(10, 5) && !VaiHiepSi.dungNhip(100, 5), "");
		Kiem.dung("khien khong tre: dung 0,4 giay", VaiHiepSi.dungNhip(8, 0) && !VaiHiepSi.dungNhip(9, 0), "");
		Kiem.dung("khien tre lau van con cua", VaiHiepSi.dungNhip(12, 12) && VaiHiepSi.dungNhip(16, 12) && !VaiHiepSi.dungNhip(17, 12), "");
		Kiem.dung("truoc mat thi do duoc", VaiHiepSi.truocMat(0, 1, 0.3, 4), "");
		Kiem.dung("sau lung thi khong", !VaiHiepSi.truocMat(0, 1, 0, -4), "");
	}

	private static void ganh() {
		Kiem.gan("ganh du 35 %", VaiHiepSi.phanGanh(1, 1), 0.35, 1e-9);
		Kiem.gan("truoc bac VII con 70 %", VaiHiepSi.phanGanh(0.7, 1), 0.245, 1e-9);
		Kiem.gan("Hiep Si thu hai chi 45 %", VaiHiepSi.phanGanh(1, 0.45), 0.1575, 1e-9);
		Kiem.gan("so la khong vuot 35 %", VaiHiepSi.phanGanh(4, 4), 0.35, 1e-9);
		// đòn 20: bạn còn chịu 13, Hiệp Sĩ nhận đúng 7 phần còn lại
		Kiem.gan("phan chuyen sang tu mau ban mat that", VaiHiepSi.ganhChuyen(13, 0.35), 7, 1e-9);
		Kiem.gan("ban khong mat gi thi khong chuyen", VaiHiepSi.ganhChuyen(0, 0.35), 0, 0);
		Kiem.gan("ban duoc hoi giua chung (so am)", VaiHiepSi.ganhChuyen(-3, 0.35), 0, 0);
		Kiem.gan("khong co loi the thi 0", VaiHiepSi.ganhChuyen(13, 0), 0, 0);
		Kiem.gan("qua he so chiu cua Hiep Si", VaiHiepSi.ganhTra(7, 0.88, 20, 0), 6.16, 1e-9);
		Kiem.gan("khong bao gio xuong duoi 1 mau", VaiHiepSi.ganhTra(50, 0.88, 10, 0), 9, 1e-9);
		Kiem.gan("khien do truoc nen ganh duoc nhieu hon", VaiHiepSi.ganhTra(50, 0.88, 10, 4), 13, 1e-9);
		Kiem.gan("con 1 mau thi thoi", VaiHiepSi.ganhTra(7, 0.88, 1, 0), 0, 0);
		Kiem.gan("so hong thi 0", VaiHiepSi.ganhTra(Double.NaN, 0.88, 20, 0), 0, 0);
		Kiem.dung("noi 6 giay trong 12 khoi", VaiHiepSi.SONG_GANH == 120 && VaiHiepSi.TAM_GANH == 12, "");
	}

	private static void khienVaVach() {
		Kiem.gan("khien mot minh 12 % mau", VaiHiepSi.mauKhien(40, 1), 4.8, 1e-9);
		Kiem.gan("hieu qua 0,7", VaiHiepSi.mauKhien(20, 0.7), 1.68, 1e-9);
		Kiem.gan("tran khien khong qua 12 %", VaiHiepSi.mauKhien(20, 3), 2.4, 1e-9);
		Kiem.gan("ganh 1 % mau la 1 diem", VaiHiepSi.vachGanh(0.4, 40), 1, 1e-9);
		Kiem.gan("khong co mau toi da thi 0", VaiHiepSi.vachGanh(5, 0), 0, 0);
		Kiem.gan("do dung nhip 12 diem", VaiHiepSi.vachSau(0, VaiHiepSi.VACH_DO), 12, 1e-9);
		Kiem.gan("giu toi da 100", VaiHiepSi.vachSau(95, 12), 100, 1e-9);
		Kiem.gan("so am khong tru vach", VaiHiepSi.vachSau(10, -4), 10, 1e-9);
	}

	private static void chon() {
		Kiem.dung("khong ai thi -1", VaiHiepSi.chonBan(new double[0], new double[0]) == -1, "");
		Kiem.dung("khong ngam ai thi chon nguoi yeu nhat", VaiHiepSi.chonBan(new double[] {0.1, -0.5, 0.8}, new double[] {0.9, 0.3, 0.6}) == 1, "");
		Kiem.dung("ngam ai thi chon nguoi do", VaiHiepSi.chonBan(new double[] {0.1, 0.97, 0.8}, new double[] {0.2, 1, 0.6}) == 1, "");
		Kiem.dung("ngam hai nguoi thi lay nguoi giua tam hon", VaiHiepSi.chonBan(new double[] {0.93, 0.99}, new double[] {0.2, 1}) == 1, "");
		Kiem.dung("ngoai tam chem", VaiHiepSi.diemChem(1, 5.1) < 0, "");
		Kiem.dung("lech tam ngam", VaiHiepSi.diemChem(0.4, 1) < 0, "");
		Kiem.dung("giua tam hon thang gan hon", VaiHiepSi.diemChem(1, 4) > VaiHiepSi.diemChem(0.6, 1), "");
		Kiem.dung("cung huong thi gan hon thang", VaiHiepSi.diemChem(0.9, 2) > VaiHiepSi.diemChem(0.9, 4), "");
	}

	private static void tuyenAn() {
		Kiem.gan("khong dau la mot nhat thuong", VaiHiepSi.heChem(0), 1, 1e-9);
		Kiem.gan("moi dau them 25 %", VaiHiepSi.heChem(1), 1.25, 1e-9);
		Kiem.gan("ba dau", VaiHiepSi.heChem(3), 1.75, 1e-9);
		Kiem.gan("khong qua ba dau", VaiHiepSi.heChem(9), 1.75, 1e-9);
		Kiem.gan("ca doi dau hon 5 %", VaiHiepSi.heAnDoi(1, 1), 1.05, 1e-9);
		Kiem.gan("Hiep Si thu tu chi 25 %", VaiHiepSi.heAnDoi(1, 0.25), 1.0125, 1e-9);
		Kiem.dung("an giu 5 giay", VaiHiepSi.SONG_AN == 100, VaiHiepSi.SONG_AN);
	}

	private static void thanhLuy() {
		Kiem.dung("ban yeu duoi bac VIII", VaiHiepSi.tamLuy(5) == 5 && VaiHiepSi.songLuy(7) == 80, "");
		Kiem.dung("ban du 6 giay trong 7 khoi", VaiHiepSi.tamLuy(8) == 7 && VaiHiepSi.songLuy(12) == 120, "");
		Kiem.dung("ban duoc che du khi mot Hiep Si", VaiHiepSi.songLuyBan(120, 1) == 120, "");
		Kiem.dung("Hiep Si thu hai che ngan hon", VaiHiepSi.songLuyBan(120, 0.45) == 54, VaiHiepSi.songLuyBan(120, 0.45));
		Kiem.dung("khong cam dung mon thi khong che ban", VaiHiepSi.songLuyBan(120, 0) == 0, "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "hiep_si");
		Kiem.dung("co tep vai/hiep_si.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiHiepSi.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen theo de xuat", Json2.so(o, "gay", 0) == 1.02 && Json2.so(o, "chiu", 0) == 0.88 && Json2.so(o, "ban_cong", 0) == 0.025 && Json2.so(o, "ban_song", 0) == 0.065, "");
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean ganh = m.equals(VaiHiepSi.GANH_THE);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(ganh ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (ganh ? 480 : 280), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiHiepSi.GANH_THE, VaiHiepSi.TUYEN_AN)), ma);
		JsonObject vach = o.getAsJsonObject("vach");
		double danh = Json2.so(vach, "danh", 0), bi = Json2.so(vach, "bi_danh", 0);
		Kiem.dung("vach trong khoang", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + ", " + bi);
		Kiem.dung("ba loi dung, ba meo", Json2.ds(o, "loi_dung").size() >= 3 && Json2.dsChu(o, "meo").size() >= 3, "");
		for (String t : List.of(VaiHiepSi.TIENG_DAU, VaiHiepSi.TIENG_XICH, VaiHiepSi.TIENG_KHIEN, VaiHiepSi.TIENG_CHEM, VaiHiepSi.TIENG_AN, VaiHiepSi.TIENG_TU_VA, VaiHiepSi.TIENG_LUY, VaiHiepSi.TIENG_CUU))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
	}
}
