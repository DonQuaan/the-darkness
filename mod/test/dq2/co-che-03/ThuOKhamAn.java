package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import dq2nen.Mon2;

/** Ô khảm ấn: số ô theo phẩm, khảm và tháo đúng chuỗi, đòn xuyên chỉ trúng con đứng sau, trần xui. */
public class ThuOKhamAn {
	public static void main(String[] a) {
		Kiem.moKho();
		Kiem.dung("pham thap mot o", CcOKhamAn.soO(0) == 1 && CcOKhamAn.soO(6) == 1, CcOKhamAn.soO(6));
		Kiem.dung("pham bay hai o", CcOKhamAn.soO(7) == 2, CcOKhamAn.soO(7));
		Kiem.dung("kham vao o trong", "nay".equals(CcOKhamAn.kham("", "nay", 1)), CcOKhamAn.kham("", "nay", 1));
		Kiem.dung("het o", CcOKhamAn.kham("nay", "hut", 1) == null, "1 o");
		Kiem.dung("hai o nhan hai an", "nay,hut".equals(CcOKhamAn.kham("nay", "hut", 2)), CcOKhamAn.kham("nay", "hut", 2));
		Kiem.dung("khong trung an", CcOKhamAn.kham("nay", "nay", 2) == null, "nay");
		Kiem.dung("an la bi tu choi", CcOKhamAn.kham("", "lua", 2) == null, "lua");
		Kiem.dung("thao mot an", "hut".equals(CcOKhamAn.go("nay,hut", "nay")), CcOKhamAn.go("nay,hut", "nay"));
		Kiem.dung("chu rac bi bo", CcOKhamAn.doc(",x,nay,nay").size() == 1, CcOKhamAn.doc(",x,nay,nay"));
		Kiem.dung("con dung sau thi xuyen toi", CcOKhamAn.phiaSau(0, 0, 2, 0, 4, 0.5, 4), "sau");
		Kiem.dung("con dung truoc thi khong", !CcOKhamAn.phiaSau(0, 0, 2, 0, 1, 0, 4), "truoc");
		Kiem.dung("lech ngang qua thi khong", !CcOKhamAn.phiaSau(0, 0, 2, 0, 3, 2, 4), "lech");
		Kiem.dung("dung chong len nhau thi khong", !CcOKhamAn.phiaSau(1, 1, 1, 1, 2, 2, 4), "trung cho");
		Kiem.gan("hut mau theo mau mat that, khong theo suc don", CcOKhamAn.hutMau(100, 10, 0.08, 2), 0.8, 1e-9);
		Kiem.gan("chua do duoc thi theo suc don, co tran", CcOKhamAn.hutMau(100, -1, 0.08, 2), 2, 1e-9);
		Kiem.gan("don khong lam mat mau thi khong hoi", CcOKhamAn.hutMau(100, 0, 0.08, 2), 0, 0);
		JsonObject so = Kho2.mot("coche", "o_kham_an").getAsJsonObject("so");
		int chac = so.get("chac").getAsInt();
		Kiem.dung("truot du lan thi chac chan roi", Mon2.trung(0.999, so.get("ti_le").getAsDouble(), chac - 1, chac), chac);
		Kiem.xong();
	}
}
