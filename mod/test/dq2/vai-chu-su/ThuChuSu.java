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

/** Chú Sư: cộng tầng Dư Âm, chia phần sát thương lửa, trần điểm vạch, khống chế lên boss, vùng trúng, đứt niệm, tuyệt kỹ theo bậc; tệp dữ liệu khớp với mã. */
public class ThuChuSu {
	public static void main(String[] a) {
		duAm();
		chiaPhan();
		vach();
		khongChe();
		vung();
		niem();
		Kiem.moGame();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void duAm() {
		thuDuAm("chieu dau tien khong co gi", VaiChuSu.duAm("", 0, false, VaiChuSu.LUA_CAM), 0, false);
		thuDuAm("cung he lan hai len tang 1", VaiChuSu.duAm(VaiChuSu.LUA_CAM, 0, true, VaiChuSu.LUA_CAM), 1, false);
		thuDuAm("tang dung o 3", VaiChuSu.duAm(VaiChuSu.LUA_CAM, 3, true, VaiChuSu.LUA_CAM), 3, false);
		thuDuAm("doi he thi no va ve 0", VaiChuSu.duAm(VaiChuSu.LUA_CAM, 2, true, VaiChuSu.SUONG_CAM), 0, true);
		thuDuAm("qua han thi khong no", VaiChuSu.duAm(VaiChuSu.LUA_CAM, 2, false, VaiChuSu.SUONG_CAM), 0, false);
		thuDuAm("qua han thi dem lai", VaiChuSu.duAm(VaiChuSu.SUONG_CAM, 2, false, VaiChuSu.SUONG_CAM), 0, false);
		Kiem.gan("khong tang", VaiChuSu.manhDuAm(0), 1, 1e-9);
		Kiem.gan("moi tang 8 %", VaiChuSu.manhDuAm(1), 1.08, 1e-9);
		Kiem.gan("tran 24 %", VaiChuSu.manhDuAm(9), 1.24, 1e-9);
		Kiem.gan("tang am coi nhu khong", VaiChuSu.manhDuAm(-2), 1, 1e-9);
		// dùng liền năm lần một chiêu
		String he = "";
		int tang = 0;
		double tong = 0;
		for (int i = 0; i < 5; i++) {
			VaiChuSu.DuAm d = VaiChuSu.duAm(he, tang, !he.isEmpty(), VaiChuSu.LUA_CAM);
			he = VaiChuSu.LUA_CAM;
			tang = d.tang();
			tong += VaiChuSu.manhDuAm(tang);
		}
		Kiem.gan("nam lan: 1 + 1,08 + 1,16 + 1,24 + 1,24", tong, 5.72, 1e-9);
	}

	private static void thuDuAm(String y, VaiChuSu.DuAm d, int tang, boolean no) {
		Kiem.dung(y, d.tang() == tang && d.no() == no, d);
	}

	private static void chiaPhan() {
		int nhip = VaiChuSu.LUA_SONG / VaiChuSu.LUA_NHIP;
		Kiem.dung("vet lua 4 giay, tam nhip", VaiChuSu.LUA_SONG == 80 && nhip == 8, nhip);
		Kiem.gan("dung ca vet an du 180 %", VaiChuSu.phanNhipLua() * nhip, 1.80, 1e-9);
		// một nhịp lúc bấm, rồi mỗi LUA_NHIP tick trong lúc vòng lặp chạy như trong luaCam
		int lan = 1;
		for (int i = 0; i < VaiChuSu.LUA_SONG / 2; i++) {
			int tick = (i + 1) * 2;
			if (tick % VaiChuSu.LUA_NHIP == 0 && tick < VaiChuSu.LUA_SONG) lan++;
		}
		Kiem.dung("lich nhip cua vong lap khop so nhip da chia", lan == nhip, lan);
	}

	private static void vach() {
		Kiem.dung("chua trung thi 0", VaiChuSu.vachChieu(0) == 0 && VaiChuSu.vachChieu(-3) == 0, "");
		Kiem.dung("moi muc tieu 6", VaiChuSu.vachChieu(1) == 6 && VaiChuSu.vachChieu(2) == 12, "");
		Kiem.dung("tran 18", VaiChuSu.vachChieu(3) == 18 && VaiChuSu.vachChieu(40) == 18 && VaiChuSu.vachChieu(Integer.MAX_VALUE) == 18, "");
		int dan = 0;
		for (int con = 1; con <= 7; con++) dan += VaiChuSu.vachChieu(con) - VaiChuSu.vachChieu(con - 1);
		Kiem.dung("cong dan tung con van ra 18", dan == 18, dan);
		int bac = SoVai.BAC_TUYET_KY;
		Kiem.dung("nhich them thi hien vach", VaiChuSu.baoVach(0, 6, bac) == 1, VaiChuSu.baoVach(0, 6, bac));
		Kiem.dung("vua day thi bao san sang", VaiChuSu.baoVach(96, 100, bac) == 2, VaiChuSu.baoVach(96, 100, bac));
		Kiem.dung("day san roi thi khong bao lai", VaiChuSu.baoVach(100, 100, bac) == 0, VaiChuSu.baoVach(100, 100, bac));
		Kiem.dung("chua du bac dung tuyet ky thi im", VaiChuSu.baoVach(96, 100, bac - 1) == 0 && VaiChuSu.baoVach(0, 6, 0) == 0, "");
	}

	private static void khongChe() {
		Kiem.dung("quai thuong cham 3 giay, dong bang 1 giay", VaiChuSu.thoiGian(VaiChuSu.CHAM, 1, false) == 60 && VaiChuSu.thoiGian(VaiChuSu.BANG, 1, false) == 20, "");
		Kiem.dung("boss chi chiu mot phan tu", VaiChuSu.thoiGian(VaiChuSu.CHAM, 1, true) == 15, VaiChuSu.thoiGian(VaiChuSu.CHAM, 1, true));
		Kiem.dung("hieu qua 0,7 thi ngan lai", VaiChuSu.thoiGian(VaiChuSu.CHAM, 0.7, false) == 42, VaiChuSu.thoiGian(VaiChuSu.CHAM, 0.7, false));
		Kiem.dung("hieu qua qua 1 khong keo dai khong che", VaiChuSu.thoiGian(VaiChuSu.BANG, 3, false) == 20, VaiChuSu.thoiGian(VaiChuSu.BANG, 3, false));
		Kiem.dung("khong bao gio bang 0", VaiChuSu.thoiGian(1, 0, true) == 1, "");
	}

	private static void vung() {
		Kiem.dung("dung tren vet thi chay", VaiChuSu.chamLua(0.3, 0, 0.3, 0.6), "");
		Kiem.dung("con to cham mep van chay", VaiChuSu.chamLua(1.5, 0, 0, 2) && !VaiChuSu.chamLua(1.5, 0, 0, 0.6), "");
		Kiem.dung("bay tren cao thi khong", !VaiChuSu.chamLua(0, 2, 0, 0.6), "");
		Kiem.dung("trong 5 khoi quanh minh", VaiChuSu.trongVung(3, 1, 4, 0, VaiChuSu.TAM_SUONG), "");
		Kiem.dung("ngoai 5 khoi", !VaiChuSu.trongVung(4, 0, 4, 0.6, VaiChuSu.TAM_SUONG), "");
		Kiem.dung("lech tang qua 3 khoi thi khong", !VaiChuSu.trongVung(1, 3.5, 0, 0.6, VaiChuSu.TAM_SUONG), "");
		Kiem.dung("con ngay tam ngam hon thi duoc chon", VaiChuSu.diemNgam(0.99, 10) > VaiChuSu.diemNgam(0.93, 4), "");
		Kiem.dung("lech tam hoac qua xa thi bo", VaiChuSu.diemNgam(0.5, 3) < 0 && VaiChuSu.diemNgam(1, VaiChuSu.TAM_THA + 1) < 0, "");
	}

	private static void niem() {
		Kiem.dung("dung 8 % mau thi con giu duoc", !VaiChuSu.dutNiem(1.6, 20, 0), "");
		Kiem.dung("qua 8 % mau la dut", VaiChuSu.dutNiem(1.7, 20, 0), "");
		Kiem.dung("nhich nhe khong sao, buoc di la dut", !VaiChuSu.dutNiem(0, 20, 1.5) && VaiChuSu.dutNiem(0, 20, 2.5), "");
		VaiChuSu.ThienThach du = VaiChuSu.thienThach(8), yeu = VaiChuSu.thienThach(7);
		Kiem.dung("ban du tu bac VIII: 6 khoi, 420 %", du.rong() == 6 && du.he() == 4.2 && VaiChuSu.thienThach(12).equals(du), du);
		Kiem.dung("ban yeu nho va nhe hon", yeu.rong() == 4 && yeu.he() == 3 && VaiChuSu.thienThach(5).equals(yeu), yeu);
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "chu_su");
		Kiem.dung("co tep vai/chu_su.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiChuSu.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("so nen theo de xuat", Json2.so(o, "gay", 0) == 1.32 && Json2.so(o, "chiu", 0) == 1.06 && Json2.so(o, "ban_cong", 0) == 0.035 && Json2.so(o, "ban_song", 0) == 0.03, "");
		double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
		Kiem.dung("vach trong khoang", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + ", " + bi);
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean lua = m.equals(VaiChuSu.LUA_CAM);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(lua ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (lua ? 180 : 200), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiChuSu.LUA_CAM, VaiChuSu.SUONG_CAM)), ma);
		Kiem.dung("du 3 loi dung va 3 meo", Json2.ds(o, "loi_dung").size() >= 3 && Json2.dsChu(o, "meo").size() >= 3, "");
		for (String t : List.of(VaiChuSu.TIENG_PHUT, VaiChuSu.TIENG_KINH, VaiChuSu.TIENG_TUYET))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
	}
}
