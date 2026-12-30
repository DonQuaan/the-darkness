package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.List;

/** Lốc đuổi: đứng trống thì bị cuốn, núp sau tường hay cột thì lốc vỡ và không với tới, ở mọi mức tham số. */
public class ThuLocDuoi {
	private static final MdLocDuoi.Diem TRONG = (x, z) -> false;
	/** Tường dày một khối ở x = 6, dài từ z = -4 tới z = 5. */
	private static final MdLocDuoi.Diem TUONG = (x, z) -> Math.floor(x) == 6 && z >= -4 && z < 5;
	/** Một cột đá đúng một khối ở ô (6, 0). */
	private static final MdLocDuoi.Diem COT = (x, z) -> Math.floor(x) == 6 && Math.floor(z) == 0;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "loc_duoi");
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double toc = so(khai, "toc", muc), r = so(khai, "ban_kinh", muc);
			int lau = (int) so(khai, "lau", muc);
			Kiem.dung(muc + ": dung trong thi bi cuon", chay(7.5, 0.5, toc, r, lau, TRONG) >= 0, chay(7.5, 0.5, toc, r, lau, TRONG));
			Kiem.dung(muc + ": dung lech huong van bi duoi toi", chay(3, 9, toc, r, lau, TRONG) >= 0, chay(3, 9, toc, r, lau, TRONG));
			Kiem.dung(muc + ": nup sau tuong thi yen", chay(7.5, 0.5, toc, r, lau, TUONG) < 0, r);
			Kiem.dung(muc + ": sat lung tuong van yen", chay(7.3, 0.5, toc, r, lau, TUONG) < 0, r);
			Kiem.dung(muc + ": nup sau cot mot khoi thi yen", chay(7.5, 0.5, toc, r, lau, COT) < 0, r);
			MdLocDuoi.Loc c = new MdLocDuoi.Loc(0, 0, 0.5, 0);
			int di = 0;
			while (di < lau && c.buoc(new double[] {7.5, 0.5}, toc, COT)) di++;
			Kiem.dung(muc + ": dam vao cot thi loc vo", di < lau && c.x < 6, c.x);
			Kiem.dung(muc + ": tam cuon dung ban kinh", MdLocDuoi.cham(r - 0.05, 0, 0, r) && !MdLocDuoi.cham(0, 0, r + 0.05, r), r);
		}
		Kiem.dung("rao cao mot khoi ruoi thi chan loc", MdLocDuoi.quaNguc(65.5, 64), 65.5);
		Kiem.dung("bac mot khoi, nua khoi thi loc leo qua", !MdLocDuoi.quaNguc(65, 64) && !MdLocDuoi.quaNguc(64.5, 64), 65.0);
		Kiem.dung("san dat mon: tuong rao van chan", MdLocDuoi.quaNguc(65 + 1.5, 64.9375) && !MdLocDuoi.quaNguc(66, 64.9375), 64.9375);
		Kiem.dung("cao bon khoi", MdLocDuoi.cham(0, 3.9, 0, 2) && !MdLocDuoi.cham(0, 4.1, 0, 2) && !MdLocDuoi.cham(0, -2, 0, 2), MdLocDuoi.CAO);
		Kiem.gan("be lai toi da 6 do", Math.abs(MdLocDuoi.quay(0, 180)), 6, 1e-9);
		Kiem.gan("be theo duong ngan qua 180", MdLocDuoi.quay(170, -170), 176, 1e-9);
		Kiem.gan("lech it thi be vua du", MdLocDuoi.quay(10, 12), 12, 1e-9);
		Kiem.dung("20 tick moi trung lai", MdLocDuoi.duocTrung(null, 3) && !MdLocDuoi.duocTrung(10, 29) && MdLocDuoi.duocTrung(10, 30), MdLocDuoi.NHIP);
		List<double[]> hai = List.of(new double[] {0, 0}, new double[] {8, 0});
		Kiem.dung("duoi nguoi gan nhat", MdLocDuoi.ganNhat(6, 0, hai) == 1 && MdLocDuoi.ganNhat(1, 1, hai) == 0 && MdLocDuoi.ganNhat(0, 0, List.of()) == -1, hai.size());
		boolean xa = true;
		for (int g = 0; g < 360; g += 15) {
			double[] o = MdLocDuoi.choSinh(hai, 0, 0, g, (x, z) -> true);
			xa &= o != null && Math.hypot(o[0], o[1]) >= MdLocDuoi.CACH && Math.hypot(o[0] - 8, o[1]) >= MdLocDuoi.CACH;
		}
		Kiem.dung("sinh cach moi nguoi tu 6 khoi", xa, MdLocDuoi.CACH);
		Kiem.dung("khong co cho thi thoi", MdLocDuoi.choSinh(hai, 0, 0, 0, (x, z) -> false) == null, "null");
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":7,\"so\":{\"so\":3,\"toc\":9}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung", l.st == 7 && l.p.nguyen("so") == 3 && l.p.so("toc") == so(khai, "toc", "den") && l.bao >= 24, l.p.so("toc"));
		Kiem.xong();
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Lốc xuất phát ở (0; 0,5) đuổi một người đứng yên. Trả tick chạm đầu tiên, -1 nếu lốc vỡ hay hết giờ mà chưa chạm. */
	private static int chay(double px, double pz, double toc, double r, int lau, MdLocDuoi.Diem tuong) {
		MdLocDuoi.Loc c = new MdLocDuoi.Loc(0, 0, 0.5, MdLocDuoi.huong(px, pz - 0.5));
		for (int i = 0; i < lau; i++) {
			if (!c.buoc(new double[] {px, pz}, toc, tuong)) return -1;
			if (MdLocDuoi.trung(c, px, 0, pz, r, tuong)) return i;
		}
		return -1;
	}
}
