package dq2coche;

import chung.Kiem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Set;

/** Cây lạ: công thức ổn định, tìm được, không bắt trồng cạnh chính nó. Đặt tên đất: tên sạch, nơi chốn đúng chiều và đúng bán kính. */
public class ThuCayVaTen {
	public static void main(String[] a) {
		Kiem.moKho();
		cayLa();
		datTen();
		Kiem.xong();
	}

	private static void cayLa() {
		boolean hopLe = true, onDinh = true, motDapAn = true;
		Set<Integer> nen = new HashSet<>(), tang = new HashSet<>();
		for (long hat = -500; hat < 500; hat += 7)
			for (int g = 0; g < 4; g++) {
				int[] ct = CcCayLaTheoThoNhuong.congThuc(hat, g);
				hopLe &= ct[0] >= 0 && ct[0] < CcCayLaTheoThoNhuong.NEN.size() && ct[1] >= 0 && ct[1] < 3 && ct[2] >= 0 && ct[2] < 4 && ct[2] != g;
				onDinh &= java.util.Arrays.equals(ct, CcCayLaTheoThoNhuong.congThuc(hat, g));
				nen.add(ct[0]);
				tang.add(ct[1]);
				int dung = 0;
				for (int n = 0; n < CcCayLaTheoThoNhuong.NEN.size(); n++)
					for (int t = 0; t < 3; t++)
						for (int b = 0; b < 4; b++)
							if (b != g && CcCayLaTheoThoNhuong.soDung(ct, n, t, 1 << b) == 3) dung++;
				motDapAn &= dung == 1;
			}
		Kiem.dung("cong thuc nam trong bang, cay ban la giong khac", hopLe, hopLe);
		Kiem.dung("cung hat the gioi thi cong thuc khong doi", onDinh, onDinh);
		Kiem.dung("moi giong co dung mot cach trong dat ca ba", motDapAn, motDapAn);
		Kiem.dung("the gioi khac nhau dung du loai dat va tang", nen.size() == CcCayLaTheoThoNhuong.NEN.size() && tang.size() == 3, nen.size() + "/" + tang.size());
		int[] ct = {1, 2, 3};
		Kiem.dung("dem dieu kien", CcCayLaTheoThoNhuong.soDung(ct, -1, 0, 0) == 0 && CcCayLaTheoThoNhuong.soDung(ct, 1, 0, 0b0110) == 1
			&& CcCayLaTheoThoNhuong.soDung(ct, 1, 2, 0) == 2 && CcCayLaTheoThoNhuong.soDung(ct, 1, 2, 0b1010) == 3, "0,1,2,3");
		Kiem.dung("moc tang", CcCayLaTheoThoNhuong.tang(63) == 0 && CcCayLaTheoThoNhuong.tang(64) == 1 && CcCayLaTheoThoNhuong.tang(99) == 1 && CcCayLaTheoThoNhuong.tang(100) == 2, "63/64/99/100");
		JsonObject so = Kho2.mot("coche", "cay_la_theo_tho_nhuong").getAsJsonObject("so");
		int chac = so.get("chac").getAsInt();
		Kiem.dung("qua la co tran xui va tran gio", chac >= 2 && so.get("tran_gio").getAsInt() > 0 && dq2nen.Mon2.trung(0.999, so.get("ti_le").getAsDouble(), chac - 1, chac), chac);
	}

	private static void datTen() {
		Kiem.dung("ten tieng Viet duoc giu", CcDatTenDatDoChienCong.lamSach("  Đồi   Tàn Lửa ", 24).equals("Đồi Tàn Lửa"), CcDatTenDatDoChienCong.lamSach("  Đồi   Tàn Lửa ", 24));
		String roi = Normalizer.normalize("Bãi Bình Minh", Normalizer.Form.NFD);
		Kiem.dung("go dau roi van nhan", CcDatTenDatDoChienCong.lamSach(roi, 24).equals("Bãi Bình Minh"), roi.length());
		boolean chan = true;
		for (String x : new String[] {"", "ab", "§cTên đỏ", "a".repeat(25), "tên <b>", "/op ai", "...", "- - -", "123", "a\u00a0b", null}) chan &= CcDatTenDatDoChienCong.lamSach(x, 24).isEmpty();
		Kiem.dung("ten ngan, dai, ky tu la bi chan", chan, chan);
		boolean goi = true;
		for (int id = 1; id <= 60; id++) {
			Set<String> ba = new HashSet<>();
			for (int i = 0; i < 3; i++) {
				String t = CcDatTenDatDoChienCong.goiY(id, i);
				goi &= t.equals(CcDatTenDatDoChienCong.lamSach(t, 24));
				ba.add(t);
			}
			goi &= ba.size() == 3;
		}
		Kiem.dung("ba goi y khac nhau va dat luat ten", goi, goi);
		JsonObject cho = CcDatTenDatDoChienCong.noiCho(3, "minecraft:overworld", -7, 12, "sa_mac", java.util.List.of("a", "b"));
		Kiem.dung("noi dang doi giu du truong", cho.get("id").getAsInt() == 3 && cho.get("x").getAsInt() == -7 && cho.getAsJsonArray("ai").contains(new com.google.gson.JsonPrimitive("b"))
			&& JsonParser.parseString(cho.toString()).equals(cho), cho);
		var moi = CcDatTenDatDoChienCong.themQuyen(cho, java.util.List.of("b", "c"));
		Kiem.dung("nguoi toi sau vao chung noi dang doi, khong ghi trung", moi.equals(java.util.List.of("c")) && cho.getAsJsonArray("ai").size() == 3
			&& CcDatTenDatDoChienCong.themQuyen(cho, java.util.List.of("a", "c")).isEmpty(), cho);
		JsonArray ds = JsonParser.parseString("[{\"chieu\":\"minecraft:overworld\",\"x\":100,\"z\":-50,\"ten\":\"A\"}]").getAsJsonArray();
		Kiem.dung("trong ban kinh thi thay", CcDatTenDatDoChienCong.tim(ds, "minecraft:overworld", 160, -50, 64) != null, "60 khoi");
		Kiem.dung("ngoai ban kinh thi khong", CcDatTenDatDoChienCong.tim(ds, "minecraft:overworld", 165, -50, 64) == null, "65 khoi");
		Kiem.dung("chieu khac thi khong", CcDatTenDatDoChienCong.tim(ds, "minecraft:the_nether", 100, -50, 64) == null, "nether");
	}
}
