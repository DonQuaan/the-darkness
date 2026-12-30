package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.Arrays;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Đổi ô: đứng trong ô xanh thì yên, đứng ô đỏ thì trúng, ai trong lưới cũng có ô xanh đi kịp, ở mọi mức tham số. */
public class ThuDoiO {
	private static final String[] MUC = {"tu", "mac", "den"};

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "doi_o");
		luoi();
		bien();
		theoNguoi();
		diaHinh();
		int bao = khai.get("bao").getAsInt();
		for (String mo : MUC) {
			for (String ms : MUC) {
				double o = muc(khai, "o", mo), sang = muc(khai, "sang", ms);
				thu("o " + mo + ", sang " + ms, o, sang, MdDoiO.tamBuoc(bao));
			}
		}
		for (String m : MUC) {
			double sang = muc(khai, "sang", m);
			int dong = MdDoiO.soSang(sang, 3), mot = MdDoiO.soSang(sang, 1);
			Kiem.dung(m + ": it nhat 3 o xanh, mot minh nhieu hon, van con o do", dong >= 3 && mot > dong && mot < 25, dong + " / " + mot);
		}
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":9,\"so\":{\"o\":5,\"dot\":4,\"sang\":0.3}}").getAsJsonObject(), He.cua("tro"));
		Kiem.dung("tham so vao luot chieu", l.p.so("o") == 5 && l.p.nguyen("dot") == 4 && l.p.so("sang") == 0.3 && l.bao >= 24, l.bao);
		Kiem.xong();
	}

	private static double muc(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	/** Hình học của lưới: ô chứa, mép ô, ngoài lưới, nhảy và bay cao. */
	private static void luoi() {
		double o = 4;
		Kiem.dung("tam san la o giua", MdDoiO.oChua(0, 0, o) == 12 && MdDoiO.oChua(1.9, -1.9, o) == 12, MdDoiO.oChua(0, 0, o));
		Kiem.dung("bon goc", MdDoiO.oChua(-9.9, -9.9, o) == 0 && MdDoiO.oChua(9.9, -9.9, o) == 4 && MdDoiO.oChua(-9.9, 9.9, o) == 20 && MdDoiO.oChua(9.9, 9.9, o) == 24, "");
		Kiem.dung("qua mep luoi la -1", MdDoiO.oChua(10.1, 0, o) == -1 && MdDoiO.oChua(0, -10.1, o) == -1, "");
		boolean dungO = true;
		for (int n = 0; n < 25; n++) dungO &= MdDoiO.oChua(MdDoiO.giua(n % 5, o), MdDoiO.giua(n / 5, o), o) == n;
		Kiem.dung("tam cua o nao thuoc o ay", dungO, "");
		int bo = 1 << 12;
		Kiem.dung("trong o xanh thi yen", !MdDoiO.trung(0, 0, 0, o, bo), "");
		Kiem.dung("chan con cham o xanh thi yen", !MdDoiO.trung(2.2, 0, 0, o, bo) && !MdDoiO.trung(-2.2, -2.2, 0, o, bo), "");
		Kiem.dung("sang han o do thi trung", MdDoiO.trung(2.5, 0, 0, o, bo) && MdDoiO.trung(0, -4, 0, o, bo), "");
		Kiem.dung("nhay len van trung", MdDoiO.trung(4, 0, 1.25, o, bo), "");
		Kiem.dung("o tren cao thi khong toi", !MdDoiO.trung(4, 0, 5, o, bo), "");
		Kiem.dung("ngoai luoi khong co o de no", !MdDoiO.trung(11, 0, 0, o, bo), "");
		Kiem.dung("khong o nao xanh thi o nao cung trung", MdDoiO.trung(0, 0, 0, o, 0), "");
	}

	/** Lưới lấy tâm ở người bị nhắm: họ cách nhà 30 khối vẫn đứng trong ô giữa, và ô đỏ dưới chân vẫn trúng. */
	private static void theoNguoi() {
		for (double o : new double[] {3, 4, 6}) {
			Vec3 nguoi = new Vec3(130.4, 64, -77.9); // nhà ở (100, 64, -78)
			Kiem.dung("o " + o + ": lay tam o nha thi nguoi xa 30 khoi lot ra ngoai luoi", MdDoiO.oChua(nguoi.x - 100, nguoi.z + 78, o) == -1, 30.4);
			Vec3 giua = MdDoiO.choO(nguoi, 12, o);
			Kiem.dung("o " + o + ": nguoi bi nham dung giua o giua", giua.equals(nguoi) && MdDoiO.oChua(nguoi.x - giua.x, nguoi.z - giua.z, o) == 12, giua);
			Kiem.dung("o " + o + ": khong toi o xanh thi trung", MdDoiO.trung(nguoi.x - giua.x, nguoi.z - giua.z, 0, o, 1), o);
			boolean khop = true;
			for (int n = 0; n < 25; n++) {
				Vec3 c = MdDoiO.choO(nguoi, n, o);
				khop &= MdDoiO.oChua(c.x - nguoi.x, c.z - nguoi.z, o) == n;
			}
			Kiem.dung("o " + o + ": o ve ra trung voi o tinh don", khop, o);
		}
	}

	/** n người, ai cũng đứng được trên mọi ô. */
	private static int[] moiO(int n) {
		int[] ra = new int[n];
		Arrays.fill(ra, (1 << 25) - 1);
		return ra;
	}

	/** Các mức tận cùng: tham số quá đà, báo quá ngắn, không người, người ở xa lưới. */
	private static void bien() {
		Kiem.dung("so o xanh bi kep hai dau", MdDoiO.soSang(0, 0) == 3 && MdDoiO.soSang(-1, 5) == 3 && MdDoiO.soSang(2, 1) == 22 && MdDoiO.soSang(1, 40) == 22, MdDoiO.soSang(2, 1));
		Kiem.dung("bao qua ngan thi khong di duoc buoc nao", MdDoiO.tamBuoc(0) == 0 && MdDoiO.tamBuoc(10) == 0 && MdDoiO.tamBuoc(34) > 5, MdDoiO.tamBuoc(34));
		boolean oMinh = true, xa = true;
		for (long hat = 0; hat < 200; hat++) {
			oMinh &= MdDoiO.laXanh(MdDoiO.chonO(hat, 3, new double[][] {{-8, 8}}, moiO(1), 4, 0), 20);
			xa &= Integer.bitCount(MdDoiO.chonO(hat, 3, new double[][] {{60, -60}}, moiO(1), 4, 5)) == 3;
		}
		Kiem.dung("khong buoc duoc thi o dang dung sang", oMinh, "");
		Kiem.dung("nguoi o xa khong lam thua o", xa, "");
		Kiem.dung("khong con ai van du so o", Integer.bitCount(MdDoiO.chonO(1, 7, new double[0][], new int[0], 4, 5)) == 7, "");
	}

	/** Ô bảo đảm phải là ô đứng lên được: không nằm trong tường, trên vực hay cao quá một cú nhảy. */
	private static void diaHinh() {
		Kiem.dung("nhay len mot bac thi duoc, cao hon thi khong", MdDoiO.buocToi(65, 64) && !MdDoiO.buocToi(66, 64), "");
		Kiem.dung("tut xuong vai khoi thi duoc, ho sau thi khong", MdDoiO.buocToi(61, 64) && !MdDoiO.buocToi(58, 64), "");
		double[][] giuaSan = {{0, 0}};
		boolean chiO = true, ketHet = true;
		for (long hat = 0; hat < 300; hat++) {
			// chỉ một ô quanh người là đứng được thì đúng ô ấy phải sáng
			for (int n : new int[] {7, 11, 13, 17}) chiO &= MdDoiO.laXanh(MdDoiO.chonO(hat, 3, giuaSan, new int[] {1 << n}, 4, 5), n);
			// ô đứng được nằm ngoài tầm thì vẫn phải có ô sáng trong tầm
			int bo = MdDoiO.chonO(hat, 3, giuaSan, new int[] {1}, 4, 5);
			boolean trongTam = false;
			for (int n = 0; n < 25; n++) trongTam |= MdDoiO.laXanh(bo, n) && MdDoiO.voiToi(0, 0, 4, n, 5);
			ketHet &= trongTam;
		}
		Kiem.dung("o bao dam nam tren cho dung duoc", chiO, "");
		Kiem.dung("khong co cho dung nao trong tam thi van sang o gan", ketHet, "");
	}

	/** Nhiều hạt giống, người đứng rải khắp lưới: lối né luôn có thật và bộ ô đổi qua từng đợt. */
	private static void thu(String ten, double o, double sang, double tam) {
		Random r = new Random(7);
		boolean du = true, voi = true, ne = true, sai = true, doi = true, lap = true;
		for (int lan = 0; lan < 400; lan++) {
			double[][] nguoi = new double[1 + lan % 4][];
			for (int i = 0; i < nguoi.length; i++) nguoi[i] = new double[] {(r.nextDouble() - 0.5) * 5 * o * 0.999, (r.nextDouble() - 0.5) * 5 * o * 0.999};
			int so = MdDoiO.soSang(sang, nguoi.length);
			long hat = r.nextLong();
			int[] buoc = moiO(nguoi.length);
			int bo = MdDoiO.chonO(hat, so, nguoi, buoc, o, tam);
			lap &= bo == MdDoiO.chonO(hat, so, nguoi, buoc, o, tam);
			int dem = Integer.bitCount(bo);
			du &= dem >= so && dem <= Math.max(so, nguoi.length) && dem < 25 && (bo >>> 25) == 0;
			for (double[] p : nguoi) {
				boolean coLoi = false;
				for (int n = 0; n < 25; n++) {
					if (!MdDoiO.laXanh(bo, n) || !MdDoiO.voiToi(p[0], p[1], o, n, tam)) continue;
					// đi thẳng tới mép gần nhất của ô ấy
					double cx = MdDoiO.giua(n % 5, o), cz = MdDoiO.giua(n / 5, o), nua = o / 2 - 0.01;
					double x = Math.clamp(p[0], cx - nua, cx + nua), z = Math.clamp(p[1], cz - nua, cz + nua);
					coLoi |= !MdDoiO.trung(x, z, 0, o, bo) && Math.hypot(x - p[0], z - p[1]) <= tam + 0.02;
				}
				voi &= coLoi;
			}
			for (int n = 0; n < 25; n++) {
				boolean dinh = MdDoiO.trung(MdDoiO.giua(n % 5, o), MdDoiO.giua(n / 5, o), 0, o, bo);
				if (MdDoiO.laXanh(bo, n)) ne &= !dinh;
				else sai &= dinh;
			}
			doi &= MdDoiO.chonKhac(hat, bo, so, nguoi, buoc, o, tam) != bo;
		}
		Kiem.dung(ten + ": du so o xanh, khong phu kin san", du, sang);
		Kiem.dung(ten + ": moi nguoi co o xanh di bo kip", voi, tam);
		Kiem.dung(ten + ": dung o xanh thi yen", ne, o);
		Kiem.dung(ten + ": dung o do thi trung", sai, o);
		Kiem.dung(ten + ": dot sau doi bo o", doi, "");
		Kiem.dung(ten + ": cung hat giong cung bo o", lap, "");
	}
}
