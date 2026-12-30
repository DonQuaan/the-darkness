package dq2vai;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Cuồng Chiến: nấc Khát, giá và trần hút của Đổi Máu, số đòn Lốc Thép, Bữa Tiệc Tro theo bậc, vạch theo máu mất; tệp dữ liệu khớp với mã. */
public class ThuCuongChien {
	public static void main(String[] a) {
		khat();
		doiMau();
		locThep();
		tiec();
		doi();
		vach();
		Kiem.moGame();
		dangTiec();
		Kiem.moKho();
		duLieu();
		Kiem.xong();
	}

	private static void khat() {
		Kiem.gan("day mau thi khong cong", VaiCuongChien.heKhat(1), 1, 1e-9);
		Kiem.gan("mat 9 % chua du mot nac", VaiCuongChien.heKhat(0.91), 1, 1e-9);
		Kiem.gan("mat dung 10 % duoc 3 %", VaiCuongChien.heKhat(0.90), 1.03, 1e-9);
		Kiem.gan("mat dung 30 % duoc 9 %", VaiCuongChien.heKhat(0.70), 1.09, 1e-9);
		Kiem.gan("mau kieu float van du nac", VaiCuongChien.heKhat((double) (14f / 20f)), 1.09, 1e-9);
		Kiem.gan("mat 60 % la tran", VaiCuongChien.heKhat(0.40), 1.18, 1e-9);
		Kiem.gan("sap guc cung khong qua 18 %", VaiCuongChien.heKhat(0.01), 1.18, 1e-9);
		Kiem.gan("mau vuot toi da khong tru", VaiCuongChien.heKhat(1.4), 1, 1e-9);
		Kiem.gan("so hong thi 1", VaiCuongChien.heKhat(Double.NaN), 1, 0);
		Kiem.gan("don chiu khong doi", VaiCuongChien.heDanh(false, 0.1, 0.35), 1, 0);
		Kiem.gan("Khat nhan voi Tiec", VaiCuongChien.heDanh(true, 0.1, 0.35), 1.18 * 1.35, 1e-9);
		double cao = VaiCuongChien.heDanh(true, 0.01, VaiCuongChien.themTiec(12));
		Kiem.gan("muc cao nhat khong bi khung cat", SoVai.heVai(1, cao), cao, 1e-9);
	}

	private static void doiMau() {
		Kiem.gan("mat 12 % mau dang co", VaiCuongChien.mauSauDoi(20), 17.6, 1e-5);
		Kiem.dung("con nua tim van song", VaiCuongChien.mauSauDoi(1) > 0.8f, VaiCuongChien.mauSauDoi(1));
		Kiem.gan("moi don 2 %", VaiCuongChien.phanHut(0, 1), 0.02, 1e-9);
		Kiem.gan("don cuoi chi lay phan con", VaiCuongChien.phanHut(0.09, 1), 0.01, 1e-9);
		Kiem.gan("het tran thi 0", VaiCuongChien.phanHut(0.10, 1), 0, 1e-9);
		double tong = 0;
		for (int i = 0; i < 40; i++) tong += VaiCuongChien.phanHut(tong, 1);
		Kiem.gan("danh lien tay van tran 10 %", tong, 0.10, 1e-9);
		double yeu = 0;
		for (int i = 0; i < 40; i++) yeu += VaiCuongChien.phanHut(yeu, 0.7);
		Kiem.gan("hieu qua 0,7 thi tran 7 %", yeu, 0.07, 1e-9);
	}

	private static void locThep() {
		int luot = 0;
		for (int k = 0; k < VaiCuongChien.LOC_TICK / 2; k++) if (VaiCuongChien.luotChem(k)) luot++;
		Kiem.dung("quay 2,5 giay chem 5 luot", luot == 5, luot);
		Kiem.dung("luot dau sau nua giay, luot cuoi dung luc dung", !VaiCuongChien.luotChem(0) && VaiCuongChien.luotChem(4) && VaiCuongChien.luotChem(24), "");
		Kiem.gan("tong 225 % don", luot * VaiCuongChien.LOC_HE, 2.25, 1e-9);
	}

	/** Hồi tự nhiên bị tiệc kéo về thì trả lại đúng phần đói game đã tính; hồi từ nguồn khác thì không. */
	private static void doi() {
		Kiem.gan("hoi nhanh luc no", VaiCuongChien.hoanDoi(10, 11, 20, 20, 8), 6, 1e-6);
		Kiem.gan("con it no lau thi tinh it", VaiCuongChien.hoanDoi(10, 10.5f, 20, 20, 3), 3, 1e-6);
		Kiem.gan("hoi cham khi no 18", VaiCuongChien.hoanDoi(10, 11, 20, 18, 0), 6, 1e-6);
		Kiem.gan("sap day mau van tra du", VaiCuongChien.hoanDoi(19.8f, 20, 20, 20, 8), 6, 1e-6);
		Kiem.gan("lua nho cua Te Tu khong phai hoi tu nhien", VaiCuongChien.hoanDoi(10, 10.12f, 20, 20, 8), 0, 0);
		Kiem.gan("thuoc hoi nhieu khong duoc tra", VaiCuongChien.hoanDoi(10, 14, 20, 20, 8), 0, 0);
		Kiem.gan("dang doi thi khong co hoi tu nhien", VaiCuongChien.hoanDoi(10, 11, 20, 17, 0), 0, 0);
		Kiem.gan("khong hoi gi thi khong tra", VaiCuongChien.hoanDoi(10, 10, 20, 20, 8), 0, 0);
	}

	private static void tiec() {
		Kiem.dung("ban du 8 giay", VaiCuongChien.tickTiec(8) == 160 && VaiCuongChien.tickTiec(12) == 160, VaiCuongChien.tickTiec(8));
		Kiem.dung("ban yeu 6 giay", VaiCuongChien.tickTiec(5) == 120 && VaiCuongChien.tickTiec(7) == 120, VaiCuongChien.tickTiec(7));
		Kiem.gan("ban du them 35 %", VaiCuongChien.themTiec(8), 0.35, 1e-9);
		Kiem.gan("ban yeu them 20 %", VaiCuongChien.themTiec(7), 0.20, 1e-9);
		Kiem.gan("ba quai hoi 18 %", VaiCuongChien.hoiTiec(3, 8), 0.18, 1e-9);
		Kiem.gan("ban yeu ba quai 12 %", VaiCuongChien.hoiTiec(3, 7), 0.12, 1e-9);
		Kiem.gan("khong ha con nao", VaiCuongChien.hoiTiec(0, 8), 0, 0);
		Kiem.gan("qua nhieu quai cung chi day mau", VaiCuongChien.hoiTiec(50, 8), 1, 0);
	}

	private static void vach() {
		Kiem.gan("mat 30 % mau la 30 diem ke ca 1 diem chung", VaiCuongChien.vachThem(6, 20, 1) + 1, 30, 1e-9);
		Kiem.gan("don nhe hon phan chung thi khong tru", VaiCuongChien.vachThem(0.1, 20, 1), 0, 0);
		Kiem.gan("bi chan het thi 0", VaiCuongChien.vachThem(0, 20, 1), 0, 0);
		Kiem.gan("mau toi da 0 khong lam hong vach", VaiCuongChien.vachThem(1, 0, 1), 0, 0);
		Kiem.gan("Doi Mau luc day mau 12 diem", VaiCuongChien.vachThem(20 - VaiCuongChien.mauSauDoi(20), 20, 0), 12, 1e-4);
	}

	/** Tế Tư hỏi câu này để khỏi hồi cho người máu đang bị kéo về. */
	private static void dangTiec() {
		UUID ai = new UUID(7, 7);
		Kiem.dung("chua co trang thai thi khong trong tiec", !VaiCuongChien.dangTiec(ai), "");
		VaiCuongChien.Trang t = new VaiCuongChien.Trang();
		VaiCuongChien.NGUOI.put(ai, t);
		Kiem.dung("la Cuong Chien nhung chua mo tiec thi van hoi duoc", !VaiCuongChien.dangTiec(ai), "");
		t.tiec = new VaiCuongChien.Tiec(8, 5);
		Kiem.dung("dang tiec thi bao dang tiec", VaiCuongChien.dangTiec(ai), "");
		t.tiec = null;
		Kiem.dung("tiec tan thi hoi lai duoc", !VaiCuongChien.dangTiec(ai), "");
		VaiCuongChien.NGUOI.remove(ai);
	}

	private static void duLieu() {
		JsonObject o = Kho2.mot("vai", "cuong_chien");
		Kiem.dung("co tep vai/cuong_chien.json, het nhap", o != null && !o.has("nhap"), o != null);
		if (o == null) return;
		Kiem.dung("tro dung lop", Json2.chu(o, "lop", "").equals(VaiCuongChien.class.getName()), Json2.chu(o, "lop", ""));
		Kiem.dung("dung duoc lop qua khung", DqVai.moLop("cuong_chien", o) instanceof VaiCuongChien, "");
		Kiem.dung("so nen", Json2.so(o, "gay", 0) == 1.42 && Json2.so(o, "chiu", 0) == 1.0 && Json2.so(o, "ban_cong", 0) == 0.01 && Json2.so(o, "ban_song", -1) == 0, "");
		Set<String> ma = new HashSet<>();
		for (JsonObject c : Json2.ds(o, "chieu")) {
			String m = Json2.chu(c, "ma", "");
			ma.add(m);
			boolean doi = m.equals(VaiCuongChien.DOI_MAU);
			Kiem.dung(m + ": nhanh, hoi", Json2.chu(c, "nhanh", "").equals(doi ? "a" : "b") && Json2.nguyen(c, "hoi", 0) == (doi ? 320 : 300), c.get("hoi"));
		}
		Kiem.dung("ma chieu khop voi ma Java", ma.equals(Set.of(VaiCuongChien.DOI_MAU, VaiCuongChien.LOC_THEP)), ma);
		double danh = SoVai.diem(o, "danh"), bi = SoVai.diem(o, "bi_danh");
		Kiem.dung("vach trong khoang", danh >= 1 && danh <= 3 && bi >= 1 && bi <= 6, danh + ", " + bi);
		for (String t : List.of(VaiCuongChien.TIENG_DOI, VaiCuongChien.TIENG_HUT, VaiCuongChien.TIENG_LOC, VaiCuongChien.TIENG_CHEM, VaiCuongChien.TIENG_TIEC, VaiCuongChien.TIENG_TAN))
			Kiem.dung("co tieng " + t, BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(t)), "");
	}
}
