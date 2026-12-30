package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Bổ nhào: bước ra sau khi bóng khoá thì yên, đứng lại thì trúng, ở mọi mức tham số; tham số JSON vào đúng lượt chiêu. */
public class ThuBoNhao {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "bo_nhao");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double r = khai.getAsJsonObject("so").getAsJsonObject("ban_kinh").get(muc).getAsDouble();
			// đứng giữa bóng lúc khoá, chậm PHAN_XA tick rồi đi bộ thẳng ra tới lúc boss chạm đất
			double di = MdBoNhao.DI_BO * (MdBoNhao.KHOA + MdBoNhao.tickBo(r) - MdBoNhao.PHAN_XA);
			Kiem.dung(muc + ": di bo ra khoi bong thi yen", !MdBoNhao.trung(di, 0, r) && !MdBoNhao.trung(0, -di, r), di + " / " + r);
			Kiem.dung(muc + ": dung yen giua bong thi trung", MdBoNhao.trung(0, 0, r), r);
			Kiem.dung(muc + ": con trong vanh thi trung", MdBoNhao.trung(r * 0.7, r * 0.7, r), r);
			Kiem.dung(muc + ": ngoai vanh thi yen", !MdBoNhao.trung(r * 0.75, r * 0.75, r), r);
			Kiem.dung(muc + ": boss van bo xuong nhanh", MdBoNhao.tickBo(r) >= 4 && MdBoNhao.tickBo(r) <= 20, MdBoNhao.tickBo(r));
		}
		Kiem.dung("khoa bong ngan hon phan bao", MdBoNhao.KHOA < Mau.BAO_IT_NHAT, MdBoNhao.KHOA);
		Kiem.dung("ban kinh 0 van con vai tick bo", MdBoNhao.tickBo(0) == 4, MdBoNhao.tickBo(0));
		Kiem.dung("vuong tren cho khoa thi ha toi cho khoa", MdBoNhao.caoHa(70, 64, 70) == 6, MdBoNhao.caoHa(70, 64, 70));
		Kiem.dung("treo ngang cho khoa ma san thap hon thi ha toi san", MdBoNhao.caoHa(69, 69, 64) == 5, MdBoNhao.caoHa(69, 69, 64));
		Kiem.dung("da nam tren san thi dung yen", MdBoNhao.caoHa(64, 64, 64) == 0, MdBoNhao.caoHa(64, 64, 64));
		Kiem.dung("thap hon cho khoa thi khong bi keo len", MdBoNhao.caoHa(64, 69, 64) == 0, MdBoNhao.caoHa(64, 69, 64));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"lan\":3,\"ban_kinh\":9,\"dau_dat\":40}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung", l.st == 9 && l.p.nguyen("lan") == 3 && l.p.nguyen("dau_dat") == 40 && l.bao >= 24, l.bao);
		Kiem.dung("ban kinh bi ep vao khoang", l.p.so("ban_kinh") == 5, l.p.so("ban_kinh"));
		Kiem.xong();
	}
}
