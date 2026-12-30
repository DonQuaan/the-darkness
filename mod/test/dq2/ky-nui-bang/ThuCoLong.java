package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.function.IntPredicate;

/** Giấc ngủ đông: không sưởi thì cóng, sưởi vừa đủ thì không mất máu mà băng vẫn dày, thắp bừa thì rồng thoát; băng vỡ thì ai cũng đi bộ kịp tới lò. */
public class ThuCoLong {
	/** Đi bộ thường, khối mỗi tick, đã trừ phần chậm nhiều nhất do sương phủ (80 trên 140 nấc đóng băng, mỗi nấc đầy trừ một nửa tốc). */
	private static final double DI_BO = 0.2158 * (1 - 0.5 * 80 / 140);

	private static final double CHAY = DI_BO * 1.3;

	/** Rồng cách giữa sân xa khối bay về trong bao tick thì còn cách bao nhiêu; chép cách Tran.luot và Tran.dung cộng dồn đà. */
	private static double conXa(double xa, int bao) {
		double toc = MdKyNuiBangCoLong.tocVe(xa), da = 0;
		for (int i = 0; i < bao; i++) {
			da += (Math.clamp(xa, -1, 1) * toc - da) * 0.2;
			xa -= da;
			da *= 0.7;
		}
		return Math.abs(xa);
	}

	private static double so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static int nguyen(JsonObject khai, String ten, String muc) {
		return (int) Math.round(so(khai, ten, muc));
	}

	/** Kết cục của một người chơi thử: số lần cóng, băng còn, tick băng tan hết (-1 là không tan). */
	private record Ket(int cong, double bang, int vo) {}

	private interface Nguoi {
		/** Có đứng cạnh lò đang cháy ở tick này không, khi đang lạnh từng ấy. */
		boolean suoi(int i, double lanh, boolean dangSuoi);
	}

	private static Ket choi(int lau, int day, int bang, boolean loGan, Nguoi n, int loBoHoang) {
		double lanh = 0, con = 1;
		int cong = 0;
		boolean suoi = false;
		for (int i = 0; i < lau; i++) {
			suoi = n.suoi(i, lanh, suoi);
			con = MdKyNuiBangCoLong.tan(con, suoi && loGan ? 1 : 0, (suoi && !loGan ? 1 : 0) + loBoHoang, bang);
			lanh = MdKyNuiBangCoLong.lanh(lanh, suoi, day);
			if (lanh >= MdKyNuiBangCoLong.LANH_DAY) {
				cong++;
				lanh = MdKyNuiBangCoLong.SAU_CONG;
				con = MdKyNuiBangCoLong.congTan(con, 1);
			}
			if (con <= 0) return new Ket(cong, 0, i);
		}
		return new Ket(cong, con, -1);
	}

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_nui_bang_co_long");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double am = so(khai, "am", muc), xa = so(khai, "xa", muc);
			Kiem.dung(muc + ": trong vong am thi yen", MdKyNuiBangCoLong.trongAm(am * 0.9, 0, am) && MdKyNuiBangCoLong.trongAm(0, -am, am), am);
			Kiem.dung(muc + ": ngoai vong am thi trung", !MdKyNuiBangCoLong.trongAm(am + 0.6, 0, am) && !MdKyNuiBangCoLong.trongAm(am, am, am), am + 0.6);
			int tong = MdKyNuiBangCoLong.tong(bao, nguyen(khai, "lau", muc)), it = bao + nguyen(khai, "lau", muc);
			Kiem.dung(muc + ": dai 8 toi 14 giay", it >= 160 && tong <= 280, it + " toi " + tong + " tick");
			for (String m2 : new String[] {"tu", "mac", "den"}) for (String m3 : new String[] {"tu", "mac", "den"}) {
				int lau = nguyen(khai, "lau", muc), day = nguyen(khai, "day", m2), bang = nguyen(khai, "bang", m3);
				String ten = "lau " + lau + ", day " + day + ", bang " + bang + ": ";
				// một mình: lạnh tới 65 mới vào lò xa, ấm hẳn thì dập
				Nguoi gioi = (i, lanh, dang) -> dang ? lanh > 0 : lanh >= 65;
				Ket k = choi(lau, day, bang, false, gioi, 0);
				Kiem.dung(ten + "suoi dung luc thi khong cong, bang du day", k.cong == 0 && MdKyNuiBangCoLong.duChoang(k.bang), k);
				Ket g = choi(lau, day, bang, true, gioi, 0);
				Kiem.dung(ten + "cung cach ay o lo gan thi bang mong hon, van khong cong", g.cong == 0 && g.bang < k.bang, g);
				Ket khong = choi(lau, day, bang, false, (i, lanh, dang) -> false, 0);
				Kiem.dung(ten + "khong suoi thi cong, khong duoc loi hon nguoi gioi", khong.cong >= 1 && khong.bang < k.bang, khong);
				Ket oM = choi(lau, day, bang, true, (i, lanh, dang) -> true, 0);
				Kiem.dung(ten + "om lo gan suot thi rong thoat", oM.vo >= 0 && oM.cong == 0, oM);
				Ket bua = choi(lau, day, bang, false, (i, lanh, dang) -> true, 2);
				Kiem.dung(ten + "thap bua ba lo xa thi rong thoat", bua.vo >= 0, bua);
			}
			for (int n = nguyen(khai, "lo", "tu"); n <= nguyen(khai, "lo", "den"); n++) {
				double lauNhat = 0, lauXa = 0;
				for (double goc = 0; goc < Math.PI * 2; goc += 0.4) for (double x = -10; x <= 10; x += 0.5) for (double z = -10; z <= 10; z += 0.5) {
					if (Math.hypot(x, z) > 10) continue;
					double gan = 99;
					for (int k = 0; k < n; k++) {
						double[] c = MdKyNuiBangCoLong.choLo(k, n, goc, xa);
						gan = Math.min(gan, Math.hypot(x - c[0], z - c[1]) - am);
					}
					lauNhat = Math.max(lauNhat, gan);
				}
				for (double goc = 0; goc < Math.PI * 2; goc += 0.4) for (double r = 10; r <= MdKyNuiBangCoLong.TAM_NO; r += 0.5) {
					double gan = MdKyNuiBangCoLong.TAM_NO - r; // người đứng xa: vào lò hoặc lùi hẳn ra ngoài ranh, đường nào gần hơn
					for (int k = 0; k < n; k++) {
						double[] c = MdKyNuiBangCoLong.choLo(k, n, goc, xa);
						gan = Math.min(gan, Math.hypot(r - c[0], c[1]) - am);
					}
					lauXa = Math.max(lauXa, gan);
				}
				Kiem.dung(muc + ", " + n + " lo: dung xa thi chay kip vao lo hoac ra khoi ranh", lauXa / CHAY <= MdKyNuiBangCoLong.BUNG, lauXa / CHAY + " tick");
				Kiem.dung(muc + ", " + n + " lo: bang vo thi di bo van kip toi lo", lauNhat / DI_BO <= MdKyNuiBangCoLong.BUNG, lauNhat / DI_BO + " tick");
			}
		}
		Kiem.dung("trong ranh thi gio ret toi, ngoai ranh thi khong", MdKyNuiBangCoLong.trongNo(20, 10) && !MdKyNuiBangCoLong.trongNo(-20, 20), MdKyNuiBangCoLong.TAM_NO);
		for (double xa : new double[] {0, 5, 12, 25, 48}) Kiem.dung("rong cach " + xa + " khoi ve kip giua san", conXa(xa, bao) < 1.5, conXa(xa, bao));
		int xaLo = 0;
		for (int k = 0; k < 4; k++) if (!MdKyNuiBangCoLong.loGan(k)) xaLo++;
		Kiem.dung("bon lo thi co ca lo gan lan lo xa", xaLo == 2, xaLo);
		Kiem.dung("lo gan tan gap doi lo xa", Math.abs((1 - MdKyNuiBangCoLong.tan(1, 1, 0, 100)) - 2 * (1 - MdKyNuiBangCoLong.tan(1, 0, 1, 100))) < 1e-9, MdKyNuiBangCoLong.tan(1, 1, 0, 100));
		double doi = 1;
		for (int k = 0; k < 6; k++) doi = MdKyNuiBangCoLong.congTan(doi, 6);
		Kiem.gan("sau nguoi cung cong thi tan bang mot nguoi di mot minh", doi, MdKyNuiBangCoLong.congTan(1, 1), 1e-9);
		IntPredicate dungKhoi = n -> MdKyNuiBangCoLong.khoiBang((double) n / MdKyNuiBangCoLong.SO_BANG) == n;
		Kiem.dung("so khoi bang noi dung phan bang con", dungKhoi.test(0) && dungKhoi.test(3) && dungKhoi.test(8) && MdKyNuiBangCoLong.khoiBang(0.01) == 1, 8);
		Kiem.dung("mau mat theo bang con, khong qua muc khai", MdKyNuiBangCoLong.mauMat(0.5, 0.04) == 0.02 && MdKyNuiBangCoLong.mauMat(3, 0.04) == 0.04, 0.04);
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Niên\",\"st\":13,\"so\":{\"lo\":9}}").getAsJsonObject(), He.cua("suong"));
		Kiem.dung("luot chieu doc dung, so qua tay bi ep", l.st == 13 && l.p.nguyen("lo") == 5 && l.bao == bao && l.phep, l.p.nguyen("lo"));
		Kiem.xong();
	}
}
