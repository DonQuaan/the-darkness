package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.Arrays;

/** Phần tính của bốn cơ chế CC-187 tới CC-190 và dữ liệu thật của chúng. */
public class ThuCoChe28 {
	public static void main(String[] a) {
		// CC-187
		Kiem.dung("cua va cua sap khac nhau", CcNguNgonTheoGiuong.loaiDo("oak_door") == 1 && CcNguNgonTheoGiuong.loaiDo("oak_trapdoor") == -1, "");
		Kiem.dung("tham, chau hoa, tu do, ke sach", CcNguNgonTheoGiuong.loaiDo("red_carpet") == 2 && CcNguNgonTheoGiuong.loaiDo("potted_poppy") == 3
			&& CcNguNgonTheoGiuong.loaiDo("barrel") == 4 && CcNguNgonTheoGiuong.loaiDo("ender_chest") == 4 && CcNguNgonTheoGiuong.loaiDo("bookshelf") == 5, "");
		Kiem.dung("chau rong va khoi thuong khong tinh", CcNguNgonTheoGiuong.loaiDo("flower_pot") == -1 && CcNguNgonTheoGiuong.loaiDo("stone") == -1, "");
		Kiem.dung("khong mai thi khong co bac", CcNguNgonTheoGiuong.bac(false, 0b111111, 2, 3) == 0, "");
		Kiem.dung("cu hai mon mot bac, co tran", CcNguNgonTheoGiuong.bac(true, 0b1, 2, 3) == 0 && CcNguNgonTheoGiuong.bac(true, 0b101, 2, 3) == 1
			&& CcNguNgonTheoGiuong.bac(true, 0b111111, 2, 3) == 3 && CcNguNgonTheoGiuong.bac(true, 0b111111, 1, 3) == 3, "");
		// CC-188
		Kiem.dung("ke xoay vong", CcQuanRuouCoKhachKeTin.chon(0, 3) == 0 && CcQuanRuouCoKhachKeTin.chon(4, 3) == 1 && CcQuanRuouCoKhachKeTin.chon(5, 0) == -1, "");
		String nho = CcQuanRuouCoKhachKeTin.nhoThem("b\nc", "a", 2);
		Kiem.dung("tin moi len dau, bo tin cu nhat", nho.equals("a\nb"), nho);
		Kiem.dung("tin dau tien khong co dong trong", CcQuanRuouCoKhachKeTin.nhoThem("", "a", 5).equals("a"), "");
		String chua = CcQuanRuouCoKhachKeTin.tinChua("Sa Mạc", -120, 48, 6);
		Kiem.dung("tin chua vung co toa do va kho", chua.contains("Sa Mạc") && chua.contains("-120, 48") && chua.contains("6"), chua);
		// CC-189
		Kiem.dung("phan loai don", CcPhaTraChongAnKy.loai("zombie", false, 3) == 0 && CcPhaTraChongAnKy.loai("stray", false, 9) == 1
			&& CcPhaTraChongAnKy.loai("zombie", true, 3) == 1 && CcPhaTraChongAnKy.loai("ravager", false, 5) == 2, "");
		Kiem.dung("nap theo suc don, co tran", CcPhaTraChongAnKy.nap(2) == 16 && CcPhaTraChongAnKy.nap(100) == 34 && CcPhaTraChongAnKy.nap(-1) == 8, "");
		Kiem.dung("giu 6 giay roi tut, khong am", CcPhaTraChongAnKy.con(60, 120) == 60 && CcPhaTraChongAnKy.con(60, 160) == 50 && CcPhaTraChongAnKy.con(10, 100000) == 0, "");
		Kiem.gan("tra lam day con mot nua", CcPhaTraChongAnKy.heTra(0), 0.5, 1e-9);
		Kiem.gan("giong khang do them", CcPhaTraChongAnKy.heTra(20), 0.3, 1e-9);
		Kiem.gan("co san duoi", CcPhaTraChongAnKy.heTra(90), 0.1, 1e-9);
		// CC-190
		int[] dau = {0, 0, 0};
		int[] mot = CcVuonDuocLaiGiong.lai(dau, 1, 4, 40, 60);
		Kiem.dung("lai tang dung giong me, khong sua mang cu", Arrays.equals(mot, new int[] {0, 4, 0}) && dau[1] == 0, Arrays.toString(mot));
		int[] day = CcVuonDuocLaiGiong.lai(new int[] {38, 0, 0}, 0, 4, 40, 60);
		Kiem.dung("khong qua tran mot giong", day[0] == 40, Arrays.toString(day));
		int[] tong = CcVuonDuocLaiGiong.lai(new int[] {32, 28, 0}, 2, 4, 40, 60);
		Kiem.dung("vuot tong thi bot o giong khac dang cao nhat", tong[2] == 4 && tong[0] + tong[1] + tong[2] == 60 && Math.abs(tong[0] - tong[1]) <= 1, Arrays.toString(tong));
		Kiem.dung("cha thuan giup con tien xa hon", CcVuonDuocLaiGiong.buocLai(4, 0) == 4 && CcVuonDuocLaiGiong.buocLai(4, 40) == 6, "");
		// ca biên: số 0, âm, rỗng, vượt trần
		Kiem.dung("so mon moi bac bang 0 khong chia 0, tran 0 thi khong co bac", CcNguNgonTheoGiuong.bac(true, 0b11, 0, 3) == 2 && CcNguNgonTheoGiuong.bac(true, 0b111111, 2, 0) == 0, "");
		Kiem.dung("khong co ke nao thi khong chon, luot am van trong khoang", CcQuanRuouCoKhachKeTin.chon(3, -1) == -1 && CcQuanRuouCoKhachKeTin.chon(-1, 3) == 2, "");
		Kiem.dung("giu 0 dong thi rong", CcQuanRuouCoKhachKeTin.nhoThem("a\nb", "c", 0).isEmpty(), "");
		Kiem.dung("don 0 mau va tick lui khong lam vach am hay tang", CcPhaTraChongAnKy.nap(0) == 8 && CcPhaTraChongAnKy.con(40, -5) == 40 && CcPhaTraChongAnKy.con(0, 500) == 0, "");
		Kiem.gan("khang am coi nhu khong", CcPhaTraChongAnKy.heTra(-50), 0.5, 1e-9);
		int[] mot60 = CcVuonDuocLaiGiong.lai(new int[] {0, 0, 0}, 0, 100, 100, 60);
		Kiem.dung("hai giong khac bang 0 thi vong bot van dung", mot60[1] == 0 && mot60[2] == 0, Arrays.toString(mot60));
		Kiem.dung("kha nang cha am khong lam giam buoc", CcVuonDuocLaiGiong.buocLai(4, -40) == 4, "");
		// dữ liệu thật
		Kiem.moKho();
		for (String ma : new String[] {"ngu_ngon_theo_giuong", "quan_ruou_co_khach_ke_tin", "pha_tra_chong_an_ky", "vuon_duoc_lai_giong"}) {
			JsonObject o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " da xong va tro dung lop", o != null && !o.has("nhap") && lopCo(o.get("lop").getAsString()), o == null ? "thieu tep" : o.get("lop"));
			Kiem.dung(ma + " co tran moi gio", o != null && o.getAsJsonObject("so").get("tran_gio").getAsInt() > 0, "");
		}
		Kiem.xong();
	}

	private static boolean lopCo(String lop) {
		try {
			return dq2nen.CoChe.class.isAssignableFrom(Class.forName(lop, false, ThuCoChe28.class.getClassLoader()));
		} catch (ClassNotFoundException e) {
			return false;
		}
	}
}
