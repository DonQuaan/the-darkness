package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Chuông Nuốt Hồn: từng khúc trúng đúng chỗ, lúc nào cũng còn đường né, và chạy thử cả chiêu với một người đi bộ vừa né vừa dẫn hồn. */
public class ThuVanHonChung {
	/** Đi bộ khi đang dẫn hồn; tay không thì chạy (người thật: 0,216 và 0,28). */
	private static final double DI = 0.2, CHAY = 0.26;
	private static final int CHAM = 5;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "ky_nether_van_hon_chung"), so = khai.getAsJsonObject("so");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			double trong = lay(so, "trong", muc), ngoai = lay(so, "ngoai", muc);
			int tia = (int) lay(so, "so_tia", muc), nhip = (int) lay(so, "nhip", muc), hoi = MdKyNetherVanHonChung.soHoi(bao, nhip);
			khuc(muc, trong, ngoai, tia);
			int dai = bao + hoi * nhip + MdKyNetherVanHonChung.KET;
			Kiem.dung(muc + ": ca chieu 8 toi 14 giay", dai >= 160 && dai <= 280, dai);
			Kiem.dung(muc + ": bao tu 24 tick", nhip - 1 >= 24 && MdKyNetherVanHonChung.KHOA_TEN >= 24 && MdKyNetherVanHonChung.KHOA_TEN < nhip, nhip);
			int[] biet = chayThu(trong, ngoai, tia, nhip, hoi, bao, true), im = chayThu(trong, ngoai, tia, nhip, hoi, bao, false);
			Kiem.dung(muc + ": mot minh biet choi thi thuong lap du ba mo", biet[0] >= 160, biet[0] + "/200 luot du ba mo");
			Kiem.dung(muc + ": mot minh biet choi luon tat duoc it nhat hai khuc", biet[1] >= 2, biet[1]);
			Kiem.dung(muc + ": vua dan hon vua ne duoc, trung duoi 1 phan 50 so hoi", biet[2] * 50 <= biet[3], biet[2] + "/" + biet[3]);
			Kiem.dung(muc + ": dung im thi khong mo nao lap, chuong nuot hon va danh trung nhieu", im[0] == 0 && im[2] * 2 > im[3] && im[4] >= 3, im[2] + "/" + im[3] + ", nuot " + im[4]);
		}
		neDuoc(so);
		hon();
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Ấn Chung\",\"st\":13,\"so\":{}}").getAsJsonObject(), He.cua("tich"));
		Kiem.dung("tep khai doc duoc, bao tu 30", l.bao >= 30 && l.p.nguyen("so_tia") == 5, l.bao);
		Kiem.dung("chu ky cua dung con", "nether_van_hon_chung".equals(khai.get("rieng").getAsString()), khai.get("rieng"));
		Kiem.xong();
	}

	private static double lay(JsonObject so, String ten, String muc) {
		return so.getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void khuc(String muc, double trong, double ngoai, int tia) {
		double g = 0.3, khe = g + Math.PI / tia;
		Kiem.dung(muc + ": dia do trung sat tam, ngoai dia thi yen", MdKyNetherVanHonChung.trungKhuc(0, trong * 0.9, 0, trong, ngoai, tia, g) && !MdKyNetherVanHonChung.trungKhuc(0, trong + 0.4, 0, trong, ngoai, tia, g), trong);
		Kiem.dung(muc + ": vanh lam trung o ria, trong vanh thi yen", MdKyNetherVanHonChung.trungKhuc(1, 0, ngoai + 1, trong, ngoai, tia, g) && !MdKyNetherVanHonChung.trungKhuc(1, 0, ngoai - 0.4, trong, ngoai, tia, g), ngoai);
		boolean tren = true, giua = true;
		for (double xa = trong + 0.4; xa < ngoai; xa += 0.5) {
			tren &= MdKyNetherVanHonChung.trungKhuc(2, Math.cos(g) * xa, Math.sin(g) * xa, trong, ngoai, tia, g);
			giua &= !MdKyNetherVanHonChung.trungKhuc(2, Math.cos(khe) * xa, Math.sin(khe) * xa, trong, ngoai, tia, g);
		}
		Kiem.dung(muc + ": dung tren tia vang thi trung, giua hai tia thi yen", tren && giua, tia);
		boolean[] lap = {false, false, true};
		double x = Math.cos(g) * 7, z = Math.sin(g) * 7;
		Kiem.dung(muc + ": lap mo vang thi tia vang het trung", MdKyNetherVanHonChung.trungHoi(new boolean[3], List.of(), x, z, trong, ngoai, tia, g) && !MdKyNetherVanHonChung.trungHoi(lap, List.of(), x, z, trong, ngoai, tia, g), 7);
		double xa = MdKyNetherVanHonChung.DAI_TIA + 0.1;
		Kiem.dung(muc + ": qua dau vet tia da ke thi tia khong voi toi", !MdKyNetherVanHonChung.trungKhuc(2, Math.cos(g) * xa, Math.sin(g) * xa, trong, ngoai, tia, g), xa);
	}

	/** Ở mọi góc ghép của tham số, đủ ba khúc cộng hai khúc học thêm: từ bất kỳ đâu trong vành đứng được, lúc vòng gọi tên khoá chỗ vẫn đi bộ kịp ra chỗ yên. */
	private static void neDuoc(JsonObject so) {
		Random r = new Random(3);
		int xet = 0, ket = 0;
		double tam = (MdKyNetherVanHonChung.KHOA_TEN - CHAM) * DI;
		for (double trong : new double[] {lay(so, "trong", "tu"), lay(so, "trong", "den")}) for (double ngoai : new double[] {lay(so, "ngoai", "tu"), lay(so, "ngoai", "den")}) for (int tia = 4; tia <= 6; tia++) for (int n = 0; n < 400; n++) {
			double g = r.nextDouble() * 6.28, xa = trong + 0.3 + r.nextDouble() * (ngoai - trong - 0.6), h = r.nextDouble() * 6.28, m = r.nextDouble() * 6.28;
			double[] p = {Math.cos(h) * xa, Math.sin(h) * xa};
			xet++;
			if (choYen(new boolean[3], vong(p, new boolean[3], m, 2), p, trong, ngoai, tia, g, tam) == null) ket++;
		}
		Kiem.dung("du nam khuc van co cho yen trong tam di bo", ket == 0, ket + " ket tren " + xet);
	}

	private static List<double[]> vong(double[] p, boolean[] lap, double goc0, int nuot) {
		List<double[]> ra = new ArrayList<>();
		if (nuot >= 1) ra.add(new double[] {p[0], p[1], MdKyNetherVanHonChung.VONG_TEN});
		if (nuot >= 2) for (int i = 0; i < 3; i++) if (!lap[i]) ra.add(new double[] {moX(goc0, i), moZ(goc0, i), MdKyNetherVanHonChung.VONG_MO, i});
		return ra;
	}

	private static double moX(double goc0, int i) {
		return Math.cos(MdKyNetherVanHonChung.gocMo(goc0, i)) * MdKyNetherVanHonChung.XA_MO;
	}

	private static double moZ(double goc0, int i) {
		return Math.sin(MdKyNetherVanHonChung.gocMo(goc0, i)) * MdKyNetherVanHonChung.XA_MO;
	}

	private static double[] choYen(boolean[] lap, List<double[]> v, double[] p, double trong, double ngoai, int tia, double g, double tam) {
		for (double xa = 0; xa <= tam + 1e-9; xa += 0.2) for (int h = 0; h < 48; h++) {
			double x = p[0] + Math.cos(h * Math.PI / 24) * xa, z = p[1] + Math.sin(h * Math.PI / 24) * xa;
			if (!MdKyNetherVanHonChung.trungHoi(lap, v, x, z, trong, ngoai, tia, g)) return new double[] {x, z};
		}
		return null;
	}

	private static void hon() {
		double[][] hai = {{0, 0}, {2, 0}};
		Kiem.dung("hon bam nguoi gan nhat trong tam den", MdKyNetherVanHonChung.chonDen(1.5, 0, -1, hai, new int[2]) == 1 && MdKyNetherVanHonChung.chonDen(6, 0, -1, hai, new int[2]) == -1, 1);
		Kiem.dung("dang theo ai thi giu, xa qua thi tuot", MdKyNetherVanHonChung.chonDen(2, 0, 0, hai, new int[] {1, 0}) == 0 && MdKyNetherVanHonChung.chonDen(9, 0, 0, hai, new int[] {1, 0}) == -1, 0);
		Kiem.dung("mot nguoi dan toi da hai hon", MdKyNetherVanHonChung.chonDen(0.5, 0, -1, new double[][] {{0, 0}}, new int[] {2}) == -1, 2);
		Kiem.dung("nguoi guc (null) khong giu duoc hon", MdKyNetherVanHonChung.chonDen(0, 0, 0, new double[][] {null}, new int[1]) == -1, 0);
		double[] b = MdKyNetherVanHonChung.buoc(3, 0, 0, 0, 0.2, 1.2), c = MdKyNetherVanHonChung.buoc(1, 0, 0, 0, 0.2, 1.2);
		Kiem.dung("hon di toi roi dung cach nguoi", Math.abs(b[0] - 2.8) < 1e-9 && c[0] == 1, b[0]);
		Kiem.dung("so hon theo so nguoi, co tran", MdKyNetherVanHonChung.soHon(1) == 4 && MdKyNetherVanHonChung.soHon(9) == 6 && MdKyNetherVanHonChung.soHon(0) == 4, 4);
		Kiem.dung("hoi chuong nang dan tu hon thu ba", MdKyNetherVanHonChung.nang(2) == 0.8 && MdKyNetherVanHonChung.nang(4) > 0.99, MdKyNetherVanHonChung.nang(4));
		boolean[] het = {true, true, true};
		List<double[]> mo = vong(new double[] {0, 0}, new boolean[3], 0, 2);
		Kiem.dung("mo lap giua hoi thi vong no cua mo ay tat, vong duoi chan van con", !MdKyNetherVanHonChung.trungHoi(het, mo, MdKyNetherVanHonChung.XA_MO, 0, 4, 11, 5, 0.6)
			&& MdKyNetherVanHonChung.trungHoi(new boolean[3], mo, MdKyNetherVanHonChung.XA_MO, 0, 4, 11, 5, 0.6) && MdKyNetherVanHonChung.trungHoi(het, mo, 0, 0, 4, 11, 5, 0.6), mo.size());
		double[] im = MdKyNetherVanHonChung.buoc(0, 0, 0, 0, 0.075, 0);
		Kiem.dung("hon dung ngay tam chuong khong ra so hong; khong con ai thi khong ai cam den", im[0] == 0 && im[1] == 0 && MdKyNetherVanHonChung.chonDen(0, 0, -1, new double[0][], new int[0]) == -1 && MdKyNetherVanHonChung.chonDen(0, 0, 3, new double[0][], new int[0]) == -1, im[0]);
		Kiem.dung("so hoi luon tu 1 toi tran", MdKyNetherVanHonChung.soHoi(1000, 42) == 1 && MdKyNetherVanHonChung.soHoi(24, 20) == MdKyNetherVanHonChung.HOI_NHIEU_NHAT, 1);
		String s = MdKyNetherVanHonChung.loi(2, 5, new boolean[] {true, false, false}, 1);
		Kiem.dung("cau nhac chi neu khuc con danh", !s.contains("ĐỎ") && s.contains("LAM") && s.contains("dưới chân"), s);
	}

	/** Trả {số lượt đủ ba mộ, ít nhất mấy mộ, số hồi trúng, số hồi, hồn bị nuốt ở lượt cuối}. */
	private static int[] chayThu(double trong, double ngoai, int tia, int nhip, int hoi, int bao, boolean biet) {
		Random r = new Random(11);
		int du = 0, it = 3, trung = 0, tong = 0, nuotCuoi = 0;
		for (int lan = 0; lan < 200; lan++) {
			double goc0 = r.nextDouble() * 6.28, g = 0, h0 = r.nextDouble() * 6.28;
			double[] p = {Math.cos(h0) * 7, Math.sin(h0) * 7};
			boolean[] lap = new boolean[3];
			List<double[]> hon = new ArrayList<>(), v = List.of(); // hồn: x, z, 0 nếu đang theo đèn hoặc -1
			int soLap = 0, nuot = 0, hien = 0;
			for (int i = 0; i < bao + hoi * nhip && soLap < 3; i++) {
				if (hien < MdKyNetherVanHonChung.soHon(1) && i >= bao / 2 + MdKyNetherVanHonChung.CACH_HON * hien) {
					double gh = MdKyNetherVanHonChung.gocHon(goc0, hien++);
					hon.add(new double[] {Math.cos(gh) * MdKyNetherVanHonChung.XA_HON, Math.sin(gh) * MdKyNetherVanHonChung.XA_HON, -1});
				}
				for (double[] h : List.copyOf(hon)) {
					int dan = (int) hon.stream().filter(x -> x[2] == 0).count();
					h[2] = MdKyNetherVanHonChung.chonDen(h[0], h[1], (int) h[2], new double[][] {p}, new int[] {dan});
					double[] b = h[2] == 0 ? MdKyNetherVanHonChung.buoc(h[0], h[1], p[0], p[1], MdKyNetherVanHonChung.THEO, 1.2) : MdKyNetherVanHonChung.buoc(h[0], h[1], 0, 0, MdKyNetherVanHonChung.TROI, 0);
					h[0] = b[0];
					h[1] = b[1];
					for (int m = 0; m < 3 && h[2] == 0; m++) if (!lap[m] && Math.hypot(h[0] - moX(goc0, m), h[1] - moZ(goc0, m)) <= MdKyNetherVanHonChung.VAO_MO) {
						lap[m] = true;
						soLap++;
						hon.remove(h);
						break;
					}
					if (h[2] != 0 && Math.hypot(h[0], h[1]) <= MdKyNetherVanHonChung.NUOT) {
						hon.remove(h);
						nuot++;
					}
				}
				int j = (i - bao) % nhip;
				if (i >= bao && j == 0) {
					g = r.nextDouble() * 6.28;
					v = List.of();
				}
				if (i >= bao && j == nhip - MdKyNetherVanHonChung.KHOA_TEN) v = vong(p, lap, goc0, nuot);
				if (biet) {
					double[] toi = dich(p, hon, lap, goc0);
					if (i >= bao && j >= nhip - MdKyNetherVanHonChung.KHOA_TEN + CHAM) {
						double[] yen = choYen(lap, v, p, trong, ngoai, tia, g, 14); // tới gần giờ điểm thì về chỗ yên gần nhất, còn dư giờ thì dẫn tiếp
						if (yen != null && Math.hypot(yen[0] - p[0], yen[1] - p[1]) >= (nhip - j - 3) * DI - 0.4) toi = yen;
						else if (yen != null && MdKyNetherVanHonChung.trungHoi(lap, v, p[0], p[1], trong, ngoai, tia, g) && j > nhip - 8) toi = yen;
						else if (j > nhip - 5) toi = p;
					}
					if (toi != null) p = MdKyNetherVanHonChung.buoc(p[0], p[1], toi[0], toi[1], hon.stream().anyMatch(h -> h[2] == 0) ? DI : CHAY, 0);
				}
				if (i >= bao && j == nhip - 1) {
					tong++;
					if (MdKyNetherVanHonChung.trungHoi(lap, v, p[0], p[1], trong, ngoai, tia, g)) trung++;
				}
			}
			if (soLap == 3) du++;
			it = Math.min(it, soLap);
			nuotCuoi = nuot;
		}
		return new int[] {du, it, trung, tong, nuotCuoi};
	}

	/** Đang dẫn hồn thì tới mộ trống gần nhất, chưa thì tới hồn gần nhất. */
	private static double[] dich(double[] p, List<double[]> hon, boolean[] lap, double goc0) {
		boolean dan = hon.stream().anyMatch(h -> h[2] == 0);
		double gan = 1e9;
		double[] ra = null;
		for (int i = 0; dan && i < 3; i++) if (!lap[i]) {
			double d = Math.hypot(moX(goc0, i) - p[0], moZ(goc0, i) - p[1]);
			if (d < gan) {
				gan = d;
				ra = new double[] {moX(goc0, i), moZ(goc0, i)};
			}
		}
		for (double[] h : hon) if (!dan) {
			double d = Math.hypot(h[0] - p[0], h[1] - p[1]);
			if (d < gan) {
				gan = d;
				ra = new double[] {h[0], h[1]};
			}
		}
		return ra;
	}
}
