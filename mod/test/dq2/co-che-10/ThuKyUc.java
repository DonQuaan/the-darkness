package dq2coche;

import chung.Kiem;
import dq2coche.CcKyUcTranDanh.LuatKyUc;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.Set;
import java.util.UUID;

/** Ký ức trận đánh: chỗ vào từng giai đoạn, kỷ lục ít dính đòn. */
public class ThuKyUc {
	public static void main(String[] a) {
		Kiem.gan("giai doan 1 vao day mau", LuatKyUc.mucVao(1, 3), 1, 0);
		Kiem.gan("boss hai giai doan vao gd 2", LuatKyUc.mucVao(2, 2), 0.5, 1e-9);
		Kiem.gan("boss ba giai doan vao gd 3", LuatKyUc.mucVao(3, 3), 1 / 3.0, 1e-9);
		Kiem.gan("xin qua so giai doan thi vao giai doan cuoi", LuatKyUc.mucVao(9, 2), 0.5, 1e-9);
		Kiem.gan("boss mot giai doan", LuatKyUc.mucVao(2, 1), 1, 0);
		Kiem.dung("lan dau ghi so dinh cong 1", LuatKyUc.kyLuc(0, true, 7) == 8, LuatKyUc.kyLuc(0, true, 7));
		Kiem.dung("it hon thi thay", LuatKyUc.kyLuc(8, true, 0) == 1, LuatKyUc.kyLuc(8, true, 0));
		Kiem.dung("bang hoac nhieu hon thi giu", LuatKyUc.kyLuc(8, true, 7) == 8 && LuatKyUc.kyLuc(8, true, 20) == 8, "");
		Kiem.dung("khong du dieu kien thi giu nguyen, ke ca khi chua co", LuatKyUc.kyLuc(8, false, 0) == 8 && LuatKyUc.kyLuc(0, false, 0) == 0, "");
		Kiem.dung("dang tap binh thuong thi khong tan", LuatKyUc.viSao(false, false, false, 2, 3, 599, 600).isEmpty(), LuatKyUc.viSao(false, false, false, 2, 3, 599, 600));
		Kiem.dung("nga du ba lan thi tan, noi ro so lan", LuatKyUc.viSao(false, false, true, 3, 3, 10, 600).equals("Ngã đủ 3 lần"), LuatKyUc.viSao(false, false, true, 3, 3, 10, 600));
		Set<String> cau = Set.of(LuatKyUc.viSao(true, false, false, 0, 3, 1, 600), LuatKyUc.viSao(false, true, false, 0, 3, 1, 600), LuatKyUc.viSao(false, false, true, 0, 3, 1, 600), LuatKyUc.viSao(false, false, false, 0, 3, 600, 600));
		Kiem.dung("cho dung, tam nghi, vang nguoi, het gio: moi ly do mot cau rieng", cau.size() == 4 && !cau.contains(""), cau);
		UUID toi = new UUID(0, 1), ban = new UUID(0, 2);
		Kiem.dung("mot minh, tu giai doan 1, khong nga thi duoc ky luc", LuatKyUc.duKyLuc(1, 0, toi, Set.of(toi), Set.of(toi)) && LuatKyUc.duKyLuc(1, 0, toi, Set.of(toi), Set.of()), "");
		Kiem.dung("vao giua chung hoac da nga thi khong", !LuatKyUc.duKyLuc(2, 0, toi, Set.of(toi), Set.of(toi)) && !LuatKyUc.duKyLuc(1, 1, toi, Set.of(toi), Set.of(toi)), "");
		Kiem.dung("co ban trong vong, hoac ban ban tu ngoai vong thi khong", !LuatKyUc.duKyLuc(1, 0, toi, Set.of(toi, ban), Set.of(toi)) && !LuatKyUc.duKyLuc(1, 0, toi, Set.of(toi), Set.of(toi, ban)), "");
		Kiem.moKho();
		int sai = 0;
		for (String ma : Kho2.tatCa("boss").keySet()) {
			int n = CcKyUcTranDanh.soGd(ma);
			if (n < 1 || !(LuatKyUc.mucVao(n, n) > 0)) sai++;
			if (n != Json2.nguyen(Kho2.mot("boss", ma).getAsJsonObject("chi_so"), "so_gd", 1)) sai++;
		}
		Kiem.dung("moi boss du lieu vao duoc giai doan cuoi", sai == 0 && CcKyUcTranDanh.soGd("khong_co") == 1, sai);
		Kiem.xong();
	}
}
