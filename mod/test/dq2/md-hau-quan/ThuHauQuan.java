package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.He;
import dq2nen.Kho2;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Hậu quân: chạy vật đúng luật thì kịp giờ và không trúng, đứng im thì trúng, ở mọi mức tham số; luật cầm, rơi, nộp; tìm chỗ đặt trên sân méo. */
public class ThuHauQuan {
	/** Quãng đi mỗi tick: đi bộ thường, không chạy nhanh; cầm vật thì chậm 15 %. */
	private static final double BUOC = 0.2158;
	/** Chạy nhanh. Ít người hơn vật thì đi bộ có thể trễ (đo được 261/260 và 310/240 tick), phải chạy mới kịp. */
	private static final double CHAY = 0.2806;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		JsonObject khai = Kho2.mot("modun", "hau_quan");
		int bao = khai.get("bao").getAsInt();
		for (String muc : new String[] {"tu", "mac", "den"}) {
			int so = so(khai, "so", muc), han = so(khai, "han", muc);
			choi(muc + ": mot minh", MdHauQuan.soVat(so, 1), 1, bao + han);
			choi(muc + ": du nguoi", so, Math.max(2, so), bao + han);
			MdHauQuan.Lo im = san(so, false, 0);
			for (int i = MdHauQuan.ROI; i <= bao + han; i++) im.buoc(Map.of(new UUID(9, 9), new double[] {0, 0, 0}));
			Kiem.dung(muc + ": dung im canh boss thi an tron don", MdHauQuan.phanDon(so, im.nop, bao + han) == 1, im.nop);
		}
		choi("nhieu vat nhat, gio ngan nhat", so(khai, "so", "den"), 4, bao + so(khai, "han", "tu"));
		choi("mac: mot nguoi nga, nguoi con lai lam het", so(khai, "so", "mac"), -1, bao + so(khai, "han", "mac"), CHAY);
		choi("hai nguoi ba vat, han 180", 3, 2, bao + 180, CHAY);
		choi("den: hai nguoi bon vat", so(khai, "so", "den"), 2, bao + so(khai, "han", "den"));
		luat();
		coMat();
		cho();
		Kiem.gan("thieu mot tren hai thi nua don", MdHauQuan.phanDon(2, 1, 200), 0.5, 1e-9);
		Kiem.gan("thieu mot tren bon thi mot phan tu", MdHauQuan.phanDon(4, 3, 200), 0.25, 1e-9);
		Kiem.dung("du vat thi yen", MdHauQuan.phanDon(2, 2, 200) == 0, 0);
		Kiem.dung("vua vao san thi chua trung", MdHauQuan.phanDon(2, 0, MdHauQuan.KIP_NHIN - 1) == 0 && MdHauQuan.phanDon(2, 0, MdHauQuan.KIP_NHIN) == 1, MdHauQuan.KIP_NHIN);
		Kiem.dung("khong co vat nao, nop du thua thi khong am, khong chia 0", MdHauQuan.phanDon(0, 0, 200) == 0 && MdHauQuan.phanDon(1, 3, 200) == 0, MdHauQuan.phanDon(0, 0, 200));
		Kiem.dung("mot minh thi mot vat, dong nguoi thi du so", MdHauQuan.soVat(4, 1) == 1 && MdHauQuan.soVat(4, 0) == 1 && MdHauQuan.soVat(4, 2) == 4, MdHauQuan.soVat(4, 2));
		LuotChieu l = new LuotChieu(khai, JsonParser.parseString("{\"ten\":\"Thử\",\"st\":10,\"so\":{\"so\":9,\"han\":160}}").getAsJsonObject(), He.cua("trieu"));
		Kiem.dung("luot chieu doc dung, so qua khoang bi ep", l.st == 10 && l.p.nguyen("so") == 4 && l.p.nguyen("han") == 160 && l.bao >= 24, l.p.nguyen("so"));
		Kiem.xong();
	}

	private static int so(JsonObject khai, String ten, String muc) {
		return khai.getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsInt();
	}

	/** Sân phẳng, boss ở gốc toạ độ, vật đặt xa nhất có thể. */
	private static MdHauQuan.Lo san(int so, boolean motMinh, int lech) {
		double[] xa = new double[MdHauQuan.CHIA];
		Arrays.fill(xa, MdHauQuan.XA_NHAT);
		int[] c = MdHauQuan.chon(xa, so, motMinh, lech);
		double[] be = cho(c[0], MdHauQuan.XA_BE);
		MdHauQuan.Lo lo = new MdHauQuan.Lo(be[0], 0, be[2]);
		for (int k = 1; k <= so; k++) {
			double[] v = cho(c[k], motMinh ? MdHauQuan.XA_VAT : MdHauQuan.XA_NHAT);
			lo.vat.add(new MdHauQuan.Vat(v[0], 0, v[2]));
		}
		return lo;
	}

	private static double[] cho(int huong, double r) {
		double g = Math.PI * 2 * huong / MdHauQuan.CHIA;
		return new double[] {Math.cos(g) * r, 0, Math.sin(g) * r};
	}

	private static void choi(String ten, int so, int nguoi, int het) {
		choi(ten, so, nguoi, het, BUOC);
	}

	/** Người chơi bắt đầu cách boss 16 khối (nguoiVao âm: vật đặt cho cả nhóm nhưng chỉ còn chừng ấy người chạy), thử đủ mọi hướng xuất phát; đi tới vật gần nhất rồi về bệ, toc khối mỗi tick. Không ai trúng đòn mới đạt. */
	private static void choi(String ten, int so, int nguoiVao, int het, double toc) {
		int nguoi = Math.abs(nguoiVao);
		int lau = 0;
		double don = 0;
		for (int huong = 0; huong < MdHauQuan.CHIA; huong++) {
			MdHauQuan.Lo lo = san(so, nguoiVao == 1, huong * 7);
			Map<UUID, double[]> cho = new HashMap<>();
			for (int k = 0; k < nguoi; k++) cho.put(new UUID(0, k + 1), cho(huong + k, 16));
			int i = 0;
			for (; i <= het && lo.nop < so; i++) {
				List<MdHauQuan.Vat> con = new ArrayList<>(lo.vat);
				for (var e : cho.entrySet()) {
					double[] p = e.getValue();
					boolean cam = lo.dangCam(e.getKey());
					double x = lo.x, z = lo.z;
					if (!cam) {
						MdHauQuan.Vat gan = null;
						for (MdHauQuan.Vat v : con) if (!v.nop && v.cam == null && (gan == null || Math.hypot(v.x - p[0], v.z - p[2]) < Math.hypot(gan.x - p[0], gan.z - p[2]))) gan = v;
						if (gan == null) continue;
						con.remove(gan);
						x = gan.x;
						z = gan.z;
					}
					double d = Math.hypot(x - p[0], z - p[2]), b = Math.min(d, cam ? toc * 0.85 : toc);
					if (d > 1e-6) {
						p[0] += (x - p[0]) / d * b;
						p[2] += (z - p[2]) / d * b;
					}
				}
				if (i >= MdHauQuan.ROI) lo.buoc(cho);
			}
			lau = Math.max(lau, i);
			don = Math.max(don, MdHauQuan.phanDon(so, lo.nop, het));
		}
		Kiem.dung(ten + ": " + nguoi + " nguoi " + so + (toc > BUOC ? " vat, chay nhanh thi kip" : " vat, di bo van kip"), don == 0, "lau nhat " + lau + "/" + het + " tick");
	}

	private static void luat() {
		UUID an = new UUID(1, 1), binh = new UUID(1, 2);
		MdHauQuan.Lo lo = new MdHauQuan.Lo(0, 0, 0);
		lo.vat.add(new MdHauQuan.Vat(10, 0, 0));
		lo.vat.add(new MdHauQuan.Vat(10.5, 0, 0));
		Kiem.dung("dung cach 1,3 khoi chua cam", lo.buoc(Map.of(an, new double[] {8.7, 0, 0})).isEmpty(), 1.3);
		Kiem.dung("tren cao 3 khoi khong cam", lo.buoc(Map.of(an, new double[] {10, 3, 0})).isEmpty(), 3);
		var v = lo.buoc(Map.of(an, new double[] {9.5, 0, 0}));
		Kiem.dung("toi gan thi cam, moi nguoi mot vat", v.size() == 1 && v.getFirst().loai() == MdHauQuan.Loai.CAM && lo.dangCam(an) && lo.conRoi(), v);
		lo.buoc(Map.of(an, new double[] {5, 0, 2}, binh, new double[] {30, 0, 0}));
		Kiem.dung("vat bay theo nguoi cam", lo.vat.getFirst().x == 5 && lo.vat.getFirst().z == 2, lo.vat.getFirst().x);
		v = lo.buoc(Map.of(binh, new double[] {30, 0, 0}));
		Kiem.dung("nguoi cam vang mat thi vat roi dung cho do", v.size() == 1 && v.getFirst().loai() == MdHauQuan.Loai.ROI && lo.vat.getFirst().x == 5 && !lo.dangCam(an), v);
		lo.buoc(Map.of(binh, new double[] {5, 0, 1.5}));
		Kiem.dung("nguoi khac nhat tiep duoc", lo.dangCam(binh), lo.vat.getFirst().cam);
		lo.buoc(Map.of(binh, new double[] {MdHauQuan.R_BE + 0.1, 0, 0}));
		Kiem.dung("ngoai be thi chua nop", lo.nop == 0, lo.nop);
		v = lo.buoc(Map.of(binh, new double[] {MdHauQuan.R_BE - 0.1, 0, 0}));
		Kiem.dung("vao be la nop", lo.nop == 1 && v.getFirst().loai() == MdHauQuan.Loai.NOP && !lo.dangCam(binh), v);
		Kiem.dung("vat da nop khong cam lai duoc", lo.buoc(Map.of(binh, new double[] {0, 0, 0})).isEmpty() && lo.nop == 1, lo.nop);
		MdHauQuan.Lo hai = new MdHauQuan.Lo(0, 0, 0);
		hai.vat.add(new MdHauQuan.Vat(10, 0, 0));
		hai.buoc(Map.of(an, new double[] {9, 0, 0}, binh, new double[] {10.4, 0, 0}));
		Kiem.dung("hai nguoi cung toi thi nguoi gan hon cam", hai.dangCam(binh) && !hai.dangCam(an), hai.vat.getFirst().cam);
	}

	/** Vắng mặt rồi quay lại sát giờ nổ thì chưa trúng; ở suốt thì trúng. */
	private static void coMat() {
		UUID an = new UUID(1, 1), binh = new UUID(1, 2);
		Map<UUID, Integer> tu = new HashMap<>();
		for (int i = 0; i <= 260; i++) MdHauQuan.diemDanh(tu, i < 50 || i > 250 ? Set.of(an, binh) : Set.of(an), i);
		Kiem.dung("o suot thi trung", MdHauQuan.phanDon(2, 0, 260 - tu.get(an)) == 1, tu.get(an));
		Kiem.dung("nga roi quay lai sat gio thi chua trung", MdHauQuan.phanDon(2, 0, 260 - tu.get(binh)) == 0, tu.get(binh));
		MdHauQuan.Lo lo = new MdHauQuan.Lo(0, 0, 0);
		lo.vat.add(new MdHauQuan.Vat(8, 0, 0));
		lo.vat.add(new MdHauQuan.Vat(1, 0, 0));
		lo.buoc(Map.of(an, new double[] {8, 0, 0}));
		Kiem.dung("san khong con ai thi vat nam lai, khong loi", lo.buoc(Map.of()).size() == 1 && lo.buoc(Map.of()).isEmpty() && lo.conRoi(), lo.nop);
		lo.buoc(Map.of(an, new double[] {8, 0, 0}));
		var v = lo.buoc(Map.of(an, new double[] {1, 0, 0}));
		Kiem.dung("nop xong moi cam duoc vat ke tiep", v.size() == 2 && v.get(0).loai() == MdHauQuan.Loai.NOP && v.get(1).loai() == MdHauQuan.Loai.CAM && v.get(1).vat() == 1, v);
	}

	private static void cho() {
		int hong = 0;
		for (int so = 1; so <= 4; so++) for (int lech = 0; lech < MdHauQuan.CHIA; lech++) {
			// sân méo: một nửa vòng bị vách chặn ở 2 khối, nửa kia đi được 7 khối
			double[] xa = new double[MdHauQuan.CHIA];
			for (int k = 0; k < xa.length; k++) xa[k] = MdHauQuan.lechO(k, 5) <= 6 ? 7 : 2;
			if (!hop(xa, MdHauQuan.chon(xa, so, so == 1, lech))) hong++;
			Arrays.fill(xa, 10);
			int[] c = MdHauQuan.chon(xa, so, false, lech);
			if (!hop(xa, c)) hong++;
			for (int k = 1; k <= so; k++) if (MdHauQuan.lechO(c[0], c[k]) < 8) hong++; // sân trống thì vật ở phía bên kia, lệch bệ từ 120 độ
		}
		Kiem.dung("cho dat: di toi duoc, khong chong nhau, vat o phia khac be", hong == 0, hong + " truong hop hong");
		double[] kin = new double[MdHauQuan.CHIA];
		Arrays.fill(kin, 3);
		Kiem.dung("san kin thi bo chieu", MdHauQuan.chon(kin, 1, true, 0) == null, "null");
		Kiem.dung("lech o di duong ngan", MdHauQuan.lechO(1, 23) == 2 && MdHauQuan.lechO(0, 12) == 12, MdHauQuan.lechO(1, 23));
	}

	private static boolean hop(double[] xa, int[] c) {
		if (c == null) return false;
		for (int i = 0; i < c.length; i++) {
			if (xa[c[i]] < MdHauQuan.GAN) return false;
			for (int j = 0; j < i; j++) if (MdHauQuan.lechO(c[i], c[j]) < (j == 0 ? 4 : 2)) return false;
		}
		return true;
	}
}
