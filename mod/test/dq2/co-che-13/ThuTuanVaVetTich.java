package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;

/** Đại nạn: đủ bảy ngày mới sang tuần, đạt thì có luật, trượt thì không mất gì. Vết tích: tan đúng hạn, không thả quái vô hạn. */
public class ThuTuanVaVetTich {
	public static void main(String[] a) {
		Kiem.moKho();
		daiNan();
		vetTich();
		Kiem.xong();
	}

	private static void daiNan() {
		JsonObject so = new JsonObject();
		Kiem.dung("the gioi moi chua co luat", CcDaiNanTheoTuan.so(so, "luat") == -1 && CcDaiNanTheoTuan.so(so, "tuan") == 0, so);
		boolean som = false;
		for (int i = 0; i < 6; i++) som |= CcDaiNanTheoTuan.sangNgay(so, 7);
		Kiem.dung("sau ngay chua sang tuan", !som, so);
		int lan = 0;
		for (int i = 0; i < 100; i++) if (CcDaiNanTheoTuan.gop(so, 1, 40)) lan++;
		Kiem.dung("bao dat dung mot lan, khong vuot muc", lan == 1 && CcDaiNanTheoTuan.so(so, "tienDo") == 40, lan);
		Kiem.dung("ngay thu bay sang tuan, luat la muc tieu vua dat", CcDaiNanTheoTuan.sangNgay(so, 7) && CcDaiNanTheoTuan.so(so, "luat") == 0
			&& CcDaiNanTheoTuan.so(so, "tuan") == 1 && CcDaiNanTheoTuan.so(so, "tienDo") == 0 && CcDaiNanTheoTuan.so(so, "dat") == 0, so);
		CcDaiNanTheoTuan.gop(so, 39, 40);
		for (int i = 0; i < 7; i++) CcDaiNanTheoTuan.sangNgay(so, 7);
		Kiem.dung("truot thi tuan sau khong co luat", CcDaiNanTheoTuan.so(so, "luat") == -1 && CcDaiNanTheoTuan.so(so, "tuan") == 2, so);
		JsonObject am = new JsonObject();
		Kiem.dung("gop so am hay 0 khong lui tien do", !CcDaiNanTheoTuan.gop(am, -5, 10) && !CcDaiNanTheoTuan.gop(am, 0, 10) && CcDaiNanTheoTuan.so(am, "tienDo") == 0, am);
		Kiem.dung("tuan 0 ngay trong du lieu khong chia cho 0", CcDaiNanTheoTuan.sangNgay(am, 0), am);
		Kiem.dung("ba muc tieu xoay vong", CcDaiNanTheoTuan.loai(0) == 0 && CcDaiNanTheoTuan.loai(2) == 2 && CcDaiNanTheoTuan.loai(3) == 0, "0,2,3");
		Kiem.dung("dem yen chi giam don phai chiu", CcDaiNanTheoTuan.he(0, false, 1.08, 0.9) == 0.9 && CcDaiNanTheoTuan.he(0, true, 1.08, 0.9) == 1, 0.9);
		Kiem.dung("tay vung chi tang don danh ra", CcDaiNanTheoTuan.he(1, true, 1.08, 0.9) == 1.08 && CcDaiNanTheoTuan.he(1, false, 1.08, 0.9) == 1, 1.08);
		Kiem.dung("khong luat thi khong doi", CcDaiNanTheoTuan.he(-1, true, 1.08, 0.9) == 1 && CcDaiNanTheoTuan.he(2, false, 1.08, 0.9) == 1, 1);
		JsonObject cau = Kho2.mot("coche", "dai_nan_theo_tuan").getAsJsonObject("so");
		int can = cau.get("can").getAsInt(), tran = cau.get("tran_gio").getAsInt();
		Kiem.dung("mot nguoi lam du trong vai gio choi", tran > 0 && can <= tran * 3, can + " cong, " + tran + " moi gio");
	}

	private static void vetTich() {
		Kiem.dung("khong biet noi boss nga thi lay nguoi vua danh", CcVetTichSauTran.conDanh(new int[] {900, 40, 12, 199}, 200) == 2, 2);
		Kiem.dung("moi nguoi da roi tran thi bo qua", CcVetTichSauTran.conDanh(new int[] {200, Integer.MAX_VALUE}, 200) == -1 && CcVetTichSauTran.conDanh(new int[0], 200) == -1, -1);
		Kiem.dung("con han trong ba ngay choi", !CcVetTichSauTran.hetHan(12, 10, 3), "2 ngay");
		Kiem.dung("het ba ngay thi tan", CcVetTichSauTran.hetHan(13, 10, 3), "3 ngay");
		Kiem.dung("tha theo dot", CcVetTichSauTran.canTha(8, 0, 3) == 3, 3);
		Kiem.dung("khong tha qua so con phai ha", CcVetTichSauTran.canTha(2, 0, 3) == 2 && CcVetTichSauTran.canTha(0, 0, 3) == 0, 2);
		Kiem.dung("con dang dung do thi khong tha them", CcVetTichSauTran.canTha(3, 3, 3) == 0 && CcVetTichSauTran.canTha(2, 5, 3) == 0, 0);
		JsonObject v = CcVetTichSauTran.vetMoi(4, "minecraft:overworld", -3, 70, 9);
		v.getAsJsonArray("ai").add("a");
		Kiem.dung("vet tich moi giu du truong, them duoc nguoi gop tay", v.get("y").getAsInt() == 70 && v.getAsJsonArray("ai").size() == 1 && JsonParser.parseString(v.toString()).equals(v), v);
		JsonArray ds = JsonParser.parseString("[{\"id\":1,\"chieu\":\"minecraft:overworld\",\"x\":0,\"z\":0}]").getAsJsonArray();
		Kiem.dung("tran moi sat cho cu thi gop mot", CcVetTichSauTran.gan(ds, "minecraft:overworld", 20, 20, 32) != null, "28 khoi");
		JsonArray hai = JsonParser.parseString("[{\"id\":1,\"chieu\":\"minecraft:overworld\",\"x\":0,\"z\":0},{\"id\":2,\"chieu\":\"minecraft:overworld\",\"x\":36,\"z\":0}]").getAsJsonArray();
		Kiem.dung("hai vet tich gan nhau thi lay cai gan nguoi hon", CcVetTichSauTran.gan(hai, "minecraft:overworld", 35, 0, 40).get("id").getAsInt() == 2
			&& CcVetTichSauTran.gan(hai, "minecraft:overworld", 1, 0, 40).get("id").getAsInt() == 1, "cach nhau 36 khoi");
		Kiem.dung("xa hoac khac chieu thi rieng", CcVetTichSauTran.gan(ds, "minecraft:overworld", 33, 0, 32) == null && CcVetTichSauTran.gan(ds, "minecraft:the_end", 0, 0, 32) == null, "33 khoi");
	}
}
