package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Xích kéo: chém đủ nhát hay đứng ngoài tầm thì không ăn đòn, đứng trơ để bị lôi tới thì ăn; một mình ghì và chém kịp;
 * khớp xích nằm trong tầm tay; ở mọi mức tham số. Cách người bị kéo được mô phỏng bằng ma sát nền (hay sức cản nước) và sức đi của game.
 */
public class ThuXichKeo {
	private static final String[] MUC = {"tu", "mac", "den"};
	/** Số tick để kiếm hồi đủ lực cho một nhát đầy (VatCham đòi 0,85). */
	private static final int HOI_KIEM = 11;
	/** Phản ứng chậm nhất sau khi bị móc. */
	private static final int PHAN_UNG = 10;
	private static final double RONG_BOSS = 0.6;
	/** Muốn chém khớp xích thì phải quay mặt về boss, nên ghì lại chỉ là đi lùi (không chạy nước rút được). */
	private static final double MA_SAT = 0.546, DI_LUI = 0.098, TAY = 3;
	/** Trong nước: {sức cản giữ lại mỗi tick, sức bơi lùi}: bơi lùi, bơi nhanh, đứng yên. */
	private static final double[][] NUOC = {{0.8, 0.02}, {0.9, 0.02}, {0.8, 0}};

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "xich_keo");

		for (String mm : MUC) {
			int mau = (int) so(khai, "mau", mm);
			for (int soNguoi : new int[] {1, 4}) {
				int can = MdXichKeo.canChem(mau, soNguoi);
				double du = 0, thieu = 0;
				for (int i = 0; i < can; i++) du += VatCham.nhat(1);
				for (int i = 0; i < can - 1; i++) thieu += VatCham.nhat(1);
				Vec3 sat = new Vec3(1, 0, 0);
				String y = "mau " + mm + ", " + soNguoi + " nguoi";
				Kiem.dung(y + ": chem du thi khong trung du dung sat", MdXichKeo.daDut(du, can) && !MdXichKeo.trung(du, can, MdXichKeo.CHO + 40, sat, RONG_BOSS, false), du);
				Kiem.dung(y + ": thieu mot nhat ma dung sat thi trung", MdXichKeo.trung(thieu, can, MdXichKeo.CHO, sat, RONG_BOSS, false), thieu);
			}
		}
		Kiem.dung("mot minh khong qua ba nhat", MdXichKeo.canChem(5, 1) == 3 && MdXichKeo.canChem(2, 1) == 2 && MdXichKeo.canChem(5, 2) == 5, MdXichKeo.canChem(5, 1));
		Kiem.dung("con lai dem dung", MdXichKeo.conLai(0, 3) == 3 && MdXichKeo.conLai(1.35, 3) == 2 && MdXichKeo.conLai(4, 3) == 0, MdXichKeo.conLai(1.35, 3));

		// Vùng chém: ngoài tầm thì yên, trong tầm thì trúng, mới móc thì chưa chém
		for (double rong : new double[] {RONG_BOSS, 1.4, 3}) {
			double tam = MdXichKeo.tamChem(rong);
			for (int goc = 0; goc < 360; goc += 45) {
				double c = Math.cos(Math.toRadians(goc)), s = Math.sin(Math.toRadians(goc));
				Vec3 trong = new Vec3(c * (tam - 0.1), 0.5, s * (tam - 0.1)), ngoai = new Vec3(c * (tam + 0.1), 0, s * (tam + 0.1));
				Kiem.dung("rong " + rong + " goc " + goc + ": trong tam trung, ngoai tam yen", MdXichKeo.trung(0, 3, MdXichKeo.CHO, trong, rong, false)
					&& !MdXichKeo.trung(0, 3, MdXichKeo.CHO + 80, ngoai, rong, false) && !MdXichKeo.trung(0, 3, MdXichKeo.CHO - 1, trong, rong, false), tam);
			}
		}
		Kiem.dung("lech cao qua thi khong chem", !MdXichKeo.toi(new Vec3(1, 6, 0), RONG_BOSS, false) && !MdXichKeo.toi(new Vec3(1, -6, 0), RONG_BOSS, false), 6);
		Kiem.dung("duoi nuoc tinh ba chieu", !MdXichKeo.toi(new Vec3(1, 3.5, 0), RONG_BOSS, true) && MdXichKeo.toi(new Vec3(1, 2, 0), RONG_BOSS, true), 3);

		// Khớp xích giữa dây: nằm ngoài thân boss, trong tầm cao của người bị xích
		Vec3 chan = new Vec3(8, 64, 0);
		for (double rong : new double[] {RONG_BOSS, 3}) {
			for (double caoNguc : new double[] {0.8, 2.4, 6}) {
				Vec3 dau = MdXichKeo.dauBoss(new Vec3(0, 64 + caoNguc, 0), chan, rong);
				Vec3 m = MdXichKeo.giua(dau, chan, false);
				Kiem.dung("rong " + rong + " nguc " + caoNguc + ": khop giua day, voi toi", Math.abs(dau.x - rong / 2) < 1e-9 && Math.abs(m.x - (dau.x + chan.x) / 2) < 1e-9
					&& m.y - chan.y >= 0.8 && m.y - chan.y <= 1.5 && m.x > rong / 2, m);
			}
		}
		Kiem.dung("duoi nuoc khop dung trung diem", MdXichKeo.giua(new Vec3(0, 70, 0), chan, true).distanceTo(new Vec3(4, 67.5, 0)) < 1e-9, MdXichKeo.giua(new Vec3(0, 70, 0), chan, true));
		Kiem.dung("nguoi trung boss thi dau xich khong loi", MdXichKeo.dauBoss(new Vec3(8, 65, 0), chan, 3).equals(new Vec3(8, 65, 0)), chan);

		Vec3 v = MdXichKeo.keo(Vec3.ZERO, new Vec3(-10, 0, 0), 0.4, false, true);
		Kiem.dung("keo ve phia boss dung suc", Math.abs(v.x + 0.4) < 1e-9 && v.z == 0 && Math.abs(v.y - 0.06) < 1e-9, v);
		Kiem.dung("giu nua da dang di", Math.abs(MdXichKeo.keo(new Vec3(0, 0, 0.2), new Vec3(-10, 0, 0), 0.4, false, false).z - 0.1) < 1e-9, 0.1);

		List<Integer> xa = List.of(3, 12, 1, 9, 7);
		Kiem.dung("chon nguoi xa nhat truoc", MdXichKeo.xaNhat(xa, x -> x, 3).equals(List.of(12, 9, 7)), MdXichKeo.xaNhat(xa, x -> x, 3));
		Kiem.dung("it nguoi thi lay het, khong ai thi thoi", MdXichKeo.xaNhat(List.of(4), x -> x, 3).equals(List.of(4)) && MdXichKeo.xaNhat(List.<Integer>of(), x -> x, 3).isEmpty(), 1);

		for (String ml : MUC) {
			double luc = so(khai, "luc", ml);
			for (String mu : MUC) {
				int lau = (int) so(khai, "lau", mu);
				Kiem.dung("luc " + ml + " lau " + mu + ": dung tro thi bi loi toi va an chem", keoThu(luc, lau, 3, 6, false, 0), luc);
				for (String mm : MUC) {
					int mau = (int) so(khai, "mau", mm);
					boolean motMinh = true, haiNguoi = true;
					for (double d = 1.5; d <= 24; d += 0.5) {
						motMinh &= !keoThu(luc, lau, MdXichKeo.canChem(mau, 1), d, true, 1);
						if (d >= 6) haiNguoi &= !keoThu(luc, lau, MdXichKeo.canChem(mau, 2), d, true, 2);
					}
					Kiem.dung("luc " + ml + " lau " + mu + " mau " + mm + ": mot minh ghi va chem thi khong trung tu moi cho dung", motMinh, mau);
					Kiem.dung("luc " + ml + " lau " + mu + " mau " + mm + ": co dong doi chem giup thi khong trung", haiNguoi, mau);
					boolean trongNuoc = true;
					for (double[] n : NUOC)
						for (double d = 1.5; d <= 24; d += 0.5) trongNuoc &= !keoThu(luc, lau, MdXichKeo.canChem(mau, 1), d, true, 1, n[0], n[1], true);
					Kiem.dung("luc " + ml + " lau " + mu + " mau " + mm + ": trong nuoc mot minh chem kip tu moi cho dung", trongNuoc, mau);
				}
			}
		}

		Kiem.dung("keo manh nhat: chi ghi ma khong chem thi van bi loi toi", keoThu(so(khai, "luc", "den"), (int) so(khai, "lau", "den"), 3, 6, true, 0), so(khai, "luc", "den"));
		Kiem.dung("trong nuoc khong chem thi van bi loi toi va an chem", keoThu(so(khai, "luc", "mac"), (int) so(khai, "lau", "mac"), 3, 10, false, 0, 0.8, 0, true), so(khai, "luc", "mac"));
		Kiem.dung("chi trong nuoc xich moi chung, du lau cho mot lan hoi kiem", MdXichKeo.chung(false) == 0 && MdXichKeo.chung(true) > HOI_KIEM, MdXichKeo.chung(true));
		Kiem.dung("lau ngan nhat van dai hon thoi gian cho chem", so(khai, "lau", "tu") > MdXichKeo.CHO, MdXichKeo.CHO);
		Kiem.dung("duoi 40 vat mot chieu", so(khai, "so", "den") * 2 < 40, so(khai, "so", "den") * 2);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":10,\"so\":{\"so\":2,\"mau\":4,\"luc\":0.4,\"lau\":90}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung", l.st == 10 && l.p.nguyen("so") == 2 && l.p.nguyen("mau") == 4 && l.p.so("luc") == 0.4 && l.p.nguyen("lau") == 90 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	/** Trên nền phẳng. */
	private static boolean keoThu(double luc, int lau, int can, double d, boolean ghi, int nguoiChem) {
		return keoThu(luc, lau, can, d, ghi, nguoiChem, MA_SAT, DI_LUI, false);
	}

	/**
	 * Một người bị xích, d khối từ tâm boss. ghi: đang trong tầm chém thì đi ngược ra; nguoiChem: số người cùng chém
	 * (mỗi người một nhát đầy mỗi lần kiếm hồi, chỉ khi khớp xích trong tầm tay). Trả true nếu ăn chém.
	 */
	private static boolean keoThu(double luc, int lau, int can, double d, boolean ghi, int nguoiChem, double maSat, double diLui, boolean nuoc) {
		double van = 0, buoc = 0, nhat = 0;
		int sau = PHAN_UNG, chung = 0;
		for (int tuoi = 0; tuoi < lau; tuoi++) {
			Vec3 lech = new Vec3(-d, 0, 0);
			if (MdXichKeo.trung(nhat, can, tuoi, lech, RONG_BOSS, false)) return true;
			if (MdXichKeo.daDut(nhat, can)) return false;
			if (chung > 0) chung--;
			else if (tuoi % MdXichKeo.NHIP_KEO == 0 && d > 1.5) van = MdXichKeo.keo(new Vec3(buoc, 0, 0), lech, luc, false, false).x;
			if (ghi && d < 7) van += diLui;
			d = Math.max(0.6, d + van);
			buoc = van;
			van *= maSat;
			if (tuoi >= sau && (d - RONG_BOSS / 2) / 2 <= TAY) {
				nhat += nguoiChem * VatCham.nhat(1);
				sau = tuoi + HOI_KIEM;
				if (nguoiChem > 0 && !MdXichKeo.daDut(nhat, can)) {
					chung = MdXichKeo.chung(nuoc);
					if (chung > 0) van = buoc = 0;
				}
			}
		}
		return false;
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}
}
