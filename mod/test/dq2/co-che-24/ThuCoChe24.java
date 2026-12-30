package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Phần tính của bốn cơ chế đồng đội: sư đồ, hộp thư, chia sẻ mục tiêu, trao tế lực. */
public class ThuCoChe24 {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		suDo();
		hopThu();
		chiaSe();
		teLuc();
		for (String ma : List.of("su_do", "hop_thu_va_gui_do", "chia_se_muc_tieu", "trao_te_luc")) {
			var o = Kho2.mot("coche", ma);
			Kiem.dung(ma + " het nhap va co so", o != null && !o.has("nhap") && o.getAsJsonObject("so").size() > 0, o == null ? "thieu" : o.get("so"));
		}
		Kiem.xong();
	}

	private static void suDo() {
		Kiem.dung("nguoi moi can ca bac thap va it gio", CcSuDo.nguoiMoi(0, 3, 4, 20) && !CcSuDo.nguoiMoi(5, 3, 4, 20) && !CcSuDo.nguoiMoi(0, 25, 4, 20), "");
		Kiem.dung("thay hon hoc tro ve bac hoac gio", CcSuDo.lamThay(false, 3, 0, 3, 15) && CcSuDo.lamThay(false, 0, 15, 3, 15) && !CcSuDo.lamThay(false, 2, 14, 3, 15), "");
		Kiem.dung("hai nguoi moi khong day nhau", !CcSuDo.lamThay(true, 3, 19, 3, 15), "");
		Kiem.dung("kinh nghiem them co tran va san", CcSuDo.xpThem(5, 0.5, 20) == 3 && CcSuDo.xpThem(1, 0.1, 20) == 1 && CcSuDo.xpThem(500, 0.5, 20) == 20, CcSuDo.xpThem(5, 0.5, 20));
		Kiem.dung("quai khong cho kinh nghiem thi thoi", CcSuDo.xpThem(0, 0.5, 20) == 0, "");
	}

	private static void hopThu() {
		Kiem.dung("loi nhan bo ma mau va xuong dong", CcHopThuVaGuiDo.loiGon("  §cchào\n\tbạn  ", 80).equals("chào bạn"), CcHopThuVaGuiDo.loiGon("  §cchào\n\tbạn  ", 80));
		Kiem.dung("loi nhan dai thi cat", CcHopThuVaGuiDo.loiGon("abcdefgh", 5).equals("abcde") && CcHopThuVaGuiDo.loiGon("abcd\uD83D\uDE00", 5).equals("abcd"), CcHopThuVaGuiDo.loiGon("abcdefgh", 5));
		Kiem.dung("khong tu gui, khong gui rong, hop day thi thoi", !CcHopThuVaGuiDo.chan(true, true, 0, 20).isEmpty() && !CcHopThuVaGuiDo.chan(false, false, 0, 20).isEmpty() && !CcHopThuVaGuiDo.chan(false, true, 20, 20).isEmpty(), "");
		Kiem.dung("con cho thi gui duoc", CcHopThuVaGuiDo.chan(false, true, 19, 20).isEmpty(), "");
		Kiem.dung("chi nhan khi ve gan giuong cung chieu", CcHopThuVaGuiDo.ganNha(true, 256, 16) && !CcHopThuVaGuiDo.ganNha(true, 257, 16) && !CcHopThuVaGuiDo.ganNha(false, 0, 16), "");
		JsonObject nguoi = new JsonObject();
		nguoi.addProperty("cu", "Lan");
		nguoi.addProperty("moi", "lan");
		Kiem.dung("trung ten thi lay nguoi gap gan nhat", CcHopThuVaGuiDo.maTheoTen(nguoi, "LAN").equals("moi") && CcHopThuVaGuiDo.maTheoTen(nguoi, "Minh").isEmpty(), CcHopThuVaGuiDo.maTheoTen(nguoi, "LAN"));
		JsonObject thu = new JsonObject();
		thu.addProperty("tu", "Lan");
		thu.addProperty("loi", "giữ nhé");
		String t = CcHopThuVaGuiDo.moTa(thu, ItemStack.EMPTY);
		Kiem.dung("thu chi co loi van doc duoc", t.equals("Từ Lan. Lời nhắn: “giữ nhé”"), t);
	}

	private static void chiaSe() {
		Kiem.dung("deo danh hieu hay khung vung van la dong doi", CcChiaSeMucTieu.cungDoi("dq2dh.dem", "") && CcChiaSeMucTieu.cungDoi("cc195_sa_mac", "dq2dh.gan") && CcChiaSeMucTieu.cungDoi("", ""), "");
		Kiem.dung("doi that thi chi nguoi cung doi", CcChiaSeMucTieu.cungDoi("do", "do") && !CcChiaSeMucTieu.cungDoi("do", "xanh") && !CcChiaSeMucTieu.cungDoi("do", "dq2dh.dem"), "");
		Kiem.dung("moi dong doi mot nac moi dau", CcChiaSeMucTieu.duocNac(false, false, true) && !CcChiaSeMucTieu.duocNac(true, false, true), "");
		Kiem.dung("nguoi danh dau chi duoc khi di mot minh", !CcChiaSeMucTieu.duocNac(false, true, true) && CcChiaSeMucTieu.duocNac(false, true, false), "");
		Kiem.dung("don quet cung tick khong an mat nac", !CcChiaSeMucTieu.tieuDuoc(100, 300, 100) && CcChiaSeMucTieu.tieuDuoc(101, 300, 100), "");
		Kiem.dung("nac het han hoac chua co thi thoi", !CcChiaSeMucTieu.tieuDuoc(300, 300, 100) && !CcChiaSeMucTieu.tieuDuoc(5, 0, 0), "");
		Kiem.dung("nac khong qua day", CcChiaSeMucTieu.themMot(0, 4) == 1 && CcChiaSeMucTieu.themMot(4, 4) == 4, CcChiaSeMucTieu.themMot(4, 4));
	}

	private static void teLuc() {
		Kiem.dung("con do kip khi dang guc hoac vua day", CcTraoTeLuc.conKip(true, 999999, 200) && CcTraoTeLuc.conKip(false, 200, 200) && !CcTraoTeLuc.conKip(false, 201, 200), "");
		Kiem.dung("guc lan hai trong cua so", CcTraoTeLuc.lanGuc(0, 0, 100, 12000) == 1 && CcTraoTeLuc.lanGuc(1, 100, 5000, 12000) == 2, CcTraoTeLuc.lanGuc(1, 100, 5000, 12000));
		Kiem.dung("lau khong guc thi dem lai", CcTraoTeLuc.lanGuc(3, 100, 12101, 12000) == 1, CcTraoTeLuc.lanGuc(3, 100, 12101, 12000));
		Kiem.dung("guc lan dau chua trao", !CcTraoTeLuc.chan(1, 2, true, 0, 200, false, 20, 4, 10).isEmpty(), "");
		Kiem.dung("dang guc lan hai thi trao duoc", CcTraoTeLuc.chan(2, 2, true, 999999, 200, false, 20, 4, 10).isEmpty(), "");
		Kiem.dung("vua dung day con trao duoc, lau qua thi het", CcTraoTeLuc.chan(2, 2, false, 200, 200, false, 20, 4, 10).isEmpty() && !CcTraoTeLuc.chan(2, 2, false, 201, 200, false, 20, 4, 10).isEmpty(), "");
		Kiem.dung("mot lan guc mot nguoi trao", !CcTraoTeLuc.chan(2, 2, true, 0, 200, true, 20, 4, 10).isEmpty(), "");
		Kiem.dung("nguoi trao giu lai it nhat nam tim", CcTraoTeLuc.chan(2, 2, true, 0, 200, false, 14, 4, 10).isEmpty() && !CcTraoTeLuc.chan(2, 2, true, 0, 200, false, 13, 4, 10).isEmpty(), "");
	}
}
