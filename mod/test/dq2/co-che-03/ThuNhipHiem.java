package dq2coche;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Kho2;

/** Nhịp hiểm: máu thấp được gấp đôi, Thế không vượt đỉnh, đỡ chuẩn và né chỉ tính khi đúng lúc. */
public class ThuNhipHiem {
	public static void main(String[] a) {
		Kiem.moKho();
		JsonObject so = Kho2.mot("coche", "nhip_hiem").getAsJsonObject("so");
		double nguong = so.get("nguong").getAsDouble(), tam = so.get("tam_ne").getAsDouble();
		int day = so.get("day").getAsInt(), cua = so.get("cua_do").getAsInt();
		Kiem.dung("con nhieu mau duoc mot nac", CcNhipHiem.nac(10, 20, nguong) == 1, CcNhipHiem.nac(10, 20, nguong));
		Kiem.dung("dung mot phan tu van la mot", CcNhipHiem.nac(5, 20, nguong) == 1, CcNhipHiem.nac(5, 20, nguong));
		Kiem.dung("duoi mot phan tu duoc hai", CcNhipHiem.nac(4.5, 20, nguong) == 2, CcNhipHiem.nac(4.5, 20, nguong));
		Kiem.dung("the khong vuot dinh", CcNhipHiem.cong(day - 1, 2, day) == day, CcNhipHiem.cong(day - 1, 2, day));
		Kiem.dung("do chuan", CcNhipHiem.doChuan(true, cua, 0, cua), cua);
		Kiem.dung("khien gio san lau thi khong tinh", !CcNhipHiem.doChuan(true, cua + 1, 0, cua), cua + 1);
		Kiem.dung("bi mat mau thi khong phai do", !CcNhipHiem.doChuan(true, 6, 3, cua), 3);
		Kiem.dung("khong gio khien", !CcNhipHiem.doChuan(false, 6, 0, cua), 0);
		Kiem.dung("lui han ra la ne", CcNhipHiem.neKip(tam + 1.2, tam, 2, false, false), tam);
		Kiem.dung("dung yen de quai lui thi khong", !CcNhipHiem.neKip(tam + 1.2, tam, 0.3, false, false), 0.3);
		Kiem.dung("vua bi cham thi khong", !CcNhipHiem.neKip(tam + 1.2, tam, 2, true, false), "cham");
		Kiem.dung("danh day quai ra thi khong", !CcNhipHiem.neKip(tam + 1.2, tam, 2, false, true), "day");
		Kiem.dung("vua o trong tam thi con tinh ne", CcNhipHiem.conMoi(100, 130), 30);
		Kiem.dung("o trong tam tu lau thi khong tinh", !CcNhipHiem.conMoi(100, 131), 31);
		Kiem.xong();
	}
}
