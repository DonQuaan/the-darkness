package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;

/** Theo nhịp: đúng việc của phách thì không trúng, làm ngược thì trúng, và ở nhịp nhanh nhất vẫn kịp đổi giữa đi và đứng. */
public class ThuTheoNhip {
	/** Đi bộ thường: 4,317 khối mỗi giây; chạy: 5,612. */
	private static final double DI = 4.317 / 20, CHAY = 5.612 / 20;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "theo_nhip");
		int n = MdTheoNhip.CUA_SO;
		Kiem.dung("phach dau la buoc, roi xen ke", MdTheoNhip.laBuoc(0) && !MdTheoNhip.laBuoc(1) && MdTheoNhip.laBuoc(2) && MdTheoNhip.laBuoc(-2) && !MdTheoNhip.laBuoc(-1), "");
		Kiem.dung("phach buoc: di bo va chay deu thoat", !MdTheoNhip.trung(true, DI * n) && !MdTheoNhip.trung(true, CHAY * n), DI * n);
		Kiem.dung("phach buoc: dung im thi trung", MdTheoNhip.trung(true, 0), 0);
		Kiem.dung("phach dung: dung im thi thoat, truot nhe cung thoat", !MdTheoNhip.trung(false, 0) && !MdTheoNhip.trung(false, 0.5), 0.5);
		Kiem.dung("phach dung: con di thi trung", MdTheoNhip.trung(false, DI * n) && MdTheoNhip.trung(false, CHAY * n), DI * n);
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int nhip = khai.getAsJsonObject("so").getAsJsonObject("nhip").get(muc).getAsInt();
			// nghe phách trước xong 5 tick mới đổi việc: đủ thì tới lúc điểm vẫn đúng
			int dung = nhip - 5;
			double conDi = Math.max(0, n - dung) * CHAY, daDi = Math.min(n, dung) * DI;
			Kiem.dung(muc + ": phan xa cham 5 tick van kip dung", !MdTheoNhip.trung(false, conDi), conDi);
			Kiem.dung(muc + ": phan xa cham 5 tick van kip buoc", !MdTheoNhip.trung(true, daDi), daDi);
		}
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":7,\"so\":{\"so\":8,\"nhip\":12}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("tham so vao luot chieu", l.p.nguyen("so") == 8 && l.p.nguyen("nhip") == 12 && l.bao >= 24, l.bao);
		Kiem.xong();
	}
}
