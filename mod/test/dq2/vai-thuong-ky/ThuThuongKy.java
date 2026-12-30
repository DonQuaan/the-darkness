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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Thương Kỵ: tầm đâm, cộng dấu vạch, khống chế boss, đường lao, cú đẩy, độ cao Cột Sáng; tệp dữ liệu khớp với mã. */
public class ThuThuongKy {
	public static void main(String[] a) {
		tam();
		vach();
		khongChe();
		lao();
		quet();
		cotSang();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void tam() {
		Kiem.gan("dau mui 2,8 khoi", VaiThuongKy.heTam(2.8), 1.12, 1e-9);
		Kiem.gan("cuoi tam 4 khoi", VaiThuongKy.heTam(4), 1.12, 1e-9);
		Kiem.gan("giua hai moc khong cong khong tru", VaiThuongKy.heTam(2), 1, 0);
		Kiem.gan("qua tam thi thuong", VaiThuongKy.heTam(4.2), 1, 0);
		Kiem.gan("1,5 khoi chua tinh la sat", VaiThuongKy.heTam(1.5), 1, 0);
		Kiem.gan("di sat thi yeu 10 %", VaiThuongKy.heTam(0.6), 0.90, 1e-9);
	}

	private static void vach() {
		VaiThuongKy.Thuong t = new VaiThuongKy.Thuong();
		Kiem.gan("trung dung tam duoc them 2", VaiThuongKy.diemTam(t, 3, 100), 2, 0);
		Kiem.gan("con thu hai cung nhat quet khong tinh", VaiThuongKy.diemTam(t, 3, 100), 0, 0);
		Kiem.gan("3 tick sau van chua", VaiThuongKy.diemTam(t, 3, 103), 0, 0);
		Kiem.gan("4 tick sau thi duoc", VaiThuongKy.diemTam(t, 3, 104), 2, 0);
		Kiem.gan("sai tam khong duoc diem", VaiThuongKy.diemTam(t, 2, 200), 0, 0);
		t.vachCho += VaiThuongKy.VACH_NGAT;
		t.vachCho += VaiThuongKy.VACH_NGAT;
		Kiem.gan("hai lan ngat cho 50 diem", t.rut(), 50, 0);
		Kiem.gan("lay roi thi het", t.rut(), 0, 0);
	}

	private static void khongChe() {
		Kiem.dung("quai thuong choang 1 giay", VaiThuongKy.thoiGian(VaiThuongKy.CHOANG, 1, false) == 20, "");
		Kiem.dung("boss chi mot phan tu", VaiThuongKy.thoiGian(VaiThuongKy.CHOANG, 1, true) == 5, VaiThuongKy.thoiGian(VaiThuongKy.CHOANG, 1, true));
		Kiem.dung("ghim chan boss mot phan tu", VaiThuongKy.thoiGian(VaiThuongKy.KHOANG_TRONG, 1, true) == 8, VaiThuongKy.thoiGian(VaiThuongKy.KHOANG_TRONG, 1, true));
		Kiem.dung("hieu qua 0,7 thi ngan hon", VaiThuongKy.thoiGian(VaiThuongKy.CHOANG, 0.7, false) == 14, "");
		Kiem.dung("khong bao gio 0 tick", VaiThuongKy.thoiGian(1, 0.25, true) == 1, "");
		Kiem.dung("than boss la boss", VaiThuongKy.theBoss(Set.of("dqboss")) && VaiThuongKy.theBoss(Set.of("dqraid.boss.x")), "");
		Kiem.dung("linh cua boss khong phai boss", !VaiThuongKy.theBoss(Set.of("dqboss", "dqboss.linh")), "");
		Kiem.dung("quai thuong khong phai boss", !VaiThuongKy.theBoss(Set.of("dq2.quai")) && !VaiThuongKy.theBoss(Set.of()), "");
	}

	private static void lao() {
		for (double xa : new double[] {VaiThuongKy.XA_BO, VaiThuongKy.XA_CUOI}) {
			int n = VaiThuongKy.soBuoc(xa);
			Kiem.dung("lao " + xa + " khoi moi tick khong qua 1,5", xa / n <= 1.5 + 1e-9 && xa / (n - 1) > 1.5, n + " tick");
		}
		Vec3 h = VaiThuongKy.huongNgang(new Vec3(0.6, -0.8, 0), 0);
		Kiem.dung("nhin cheo xuong van lao ngang, dai 1", h.y == 0 && Math.abs(h.length() - 1) < 1e-9, h);
		Vec3 thang = VaiThuongKy.huongNgang(new Vec3(0, -1, 0), 90);
		Kiem.dung("nhin thang xuong thi theo huong mat", Math.abs(thang.x + 1) < 1e-9 && Math.abs(thang.z) < 1e-9, thang);
		// người đứng trên mặt đất y = 0: giữa người ở 0,9
		Vec3 a = new Vec3(0, 0.9, 0), b = new Vec3(8, 0.9, 0);
		Kiem.dung("con dung canh duong lao", VaiThuongKy.chamDuong(than(4, 1.6, 0.6, 2), a, b), "");
		Kiem.dung("lech ngang qua mui lao thi truot", !VaiThuongKy.chamDuong(than(4, 1.8, 0.6, 2), a, b), "");
		Kiem.dung("con dung xa sau lung khong dinh", !VaiThuongKy.chamDuong(than(-3, 0, 0.6, 2), a, b), "");
		Kiem.dung("boss cao 7 khoi dung giua duong van trung", VaiThuongKy.chamDuong(than(4, 0, 1.5, 7), a, b), "");
		Kiem.dung("con vat thap duoi chan van trung", VaiThuongKy.chamDuong(than(4, 0, 0.4, 0.3), a, b), "");
		Kiem.dung("doan dai 0 van xet duoc con dung sat", VaiThuongKy.chamDuong(than(1, 0, 0.6, 2), a, a) && !VaiThuongKy.chamDuong(than(3, 0, 0.6, 2), a, a), "");
	}

	/** Khối thân của con quái đứng trên mặt đất ở (x, z). */
	private static AABB than(double x, double z, double rong, double cao) {
		return new AABB(x - rong / 2, 0, z - rong / 2, x + rong / 2, cao, z + rong / 2);
	}

	private static void quet() {
		Kiem.dung("trong vong tinh ca be ngang con quai", VaiThuongKy.trongVong(4.8, 0, 0.6, 4.5) && !VaiThuongKy.trongVong(4.9, 0, 0.6, 4.5), "");
		Vec3 v = VaiThuongKy.vanDay(0, -2, new Vec3(1, 0, 0));
		Kiem.dung("day ra xa nguoi quet", v.z < 0 && v.x == 0 && v.y > 0, v);
		Vec3 trung = VaiThuongKy.vanDay(0, 0, new Vec3(1, 0, 0));
		Kiem.dung("dung trung cho thi day ve phia truoc", trung.x > 0 && trung.z == 0, trung);
		// quãng lùi theo vật lý của game: trên không còn 91 % mỗi tick, chạm đất còn 54,6 %
		double y = 0, uy = v.y, ux = Math.abs(v.z), x = 0;
		int tick = 0;
		do {
			x += ux;
			y += uy;
			ux *= 0.91;
			uy = (uy - 0.08) * 0.98;
			tick++;
		} while (y > 0 && tick < 100);
		for (int i = 0; i < 20; i++) x += ux *= 0.546;
		Kiem.dung("lui chung 3 khoi", x > 2.5 && x < 3.8, x);
	}

	private static void cotSang() {
		for (int bac : new int[] {5, 7, 8, 12}) {
			VaiThuongKy.Cot c = VaiThuongKy.cot(bac);
			boolean du = bac >= 8;
			Kiem.dung("bac " + bac + (du ? " ban du" : " ban yeu"), c.he() == (du ? 3 : 2) && c.cao() == (du ? 10 : 6) && c.tam() == (du ? 4 : 3), c);
		}
		for (double cao : new double[] {2, 6, 10}) {
			double v = VaiThuongKy.vanNhay(cao);
			Kiem.gan("bat len dung " + cao + " khoi", VaiThuongKy.dinhNhay(v), cao, 0.01);
			int n = VaiThuongKy.tickLenDinh(v);
			Kiem.dung("len dinh trong duoi 2 giay", n > 3 && n < 40, n);
		}
		Kiem.dung("khong bat thi khong len", VaiThuongKy.tickLenDinh(0) == 0 && VaiThuongKy.dinhNhay(0) == 0, "");
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "thuong_ky");
		Kiem.dung("co tep vai/thuong_ky.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiThuongKy.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen theo de xuat", Json2.so(o, "gay", 0) == 1.18 && Json2.so(o, "chiu", 0) == 0.92 && Json2.so(o, "ban_cong", 0) == 0.03 && Json2.so(o, "ban_song", 0) == 0.02, "");
		double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
		Kiem.dung("vach trong khoang", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + ", " + bi);
		Kiem.gan("trung dung tam tong 3 diem", danh + VaiThuongKy.VACH_TAM, 3, 0);
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean lao = m.equals(VaiThuongKy.DAM_LAO);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(lao ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (lao ? 240 : 220), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiThuongKy.DAM_LAO, VaiThuongKy.VONG_KICH)), ma);
		for (String t : List.of(VaiThuongKy.TIENG_LAO, VaiThuongKy.TIENG_DAM, VaiThuongKy.TIENG_NGAT, VaiThuongKy.TIENG_QUET, VaiThuongKy.TIENG_GIO,
			VaiThuongKy.TIENG_VOT, VaiThuongKy.TIENG_CAM, VaiThuongKy.TIENG_SAM))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
	}
}
