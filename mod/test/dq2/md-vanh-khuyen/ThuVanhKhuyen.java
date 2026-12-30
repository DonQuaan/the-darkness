package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Vành khuyên: đứng sát trong thì yên, đứng ngoài thì trúng, ở mọi mức tham số; tham số JSON vào đúng lượt chiêu. */
public class ThuVanhKhuyen {
	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "vanh_khuyen");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double trong = khai.getAsJsonObject("so").getAsJsonObject("trong").get(muc).getAsDouble();
			double ngoai = khai.getAsJsonObject("so").getAsJsonObject("ngoai").get(muc).getAsDouble();
			Kiem.dung(muc + ": sat boss thi yen", !MdVanhKhuyen.trung(trong * 0.9, 0, trong, ngoai) && !MdVanhKhuyen.trung(0, trong, trong, ngoai), trong);
			Kiem.dung(muc + ": giua vanh thi trung", MdVanhKhuyen.trung((trong + ngoai) / 2, 0, trong, ngoai), ngoai);
			Kiem.dung(muc + ": ngoai vanh thi yen", !MdVanhKhuyen.trung(ngoai + 1, 0, trong, ngoai), ngoai);
		}
		// boss bay lượn cao hơn người 7,5 khối: dò sàn từ chân boss (xuống 7 khối) thì hụt, dò từ ngang đầu người thì tới
		double tu = MdHut.doTu(107.5, 100);
		Kiem.dung("boss bay cao thi van do toi san cua nguoi", 107.5 - 7 > 100 && tu - 7 <= 100 && tu >= 100, tu);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":7,\"so\":{\"trong\":6},\"hieu_ung\":\"slowness:40:1\"}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung", l.st == 7 && l.p.so("trong") == 6 && l.bao >= 24 && l.rgb == He.cua("trieu").rgb(), l.bao);
		Kiem.nem("hieu ung la bi tu choi", () -> new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"x\",\"hieu_ung\":\"khong_co:1\"}").getAsJsonObject(), He.cua("tro")));
		Kiem.xong();
	}
}
