package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.loi.ThamSo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Cây Hồi, Cột Sụp, Đèn Giữ Sáng, Gió Thổi: chọn chỗ, đếm nhát, vết nứt, đèn tắt, nhịp gió và phép cộng gió. */
public class ThuLuatSanMot {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		choNgoi();
		cay();
		cot();
		den();
		gio();
		Kiem.xong();
	}

	private static double muc(String ma, String ten, String muc) {
		return Kho2.mot("luatsan", ma).getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void khai() throws Exception {
		String[][] can = {{"cay_hoi", "so", "hoi"}, {"cot_sup", "so", "ben"}, {"den_giu_sang", "so", "ban_kinh"}, {"gio_thoi", "nhip", "luc"}};
		for (String[] c : can) {
			JsonObject k = Kho2.mot("luatsan", c[0]);
			Kiem.dung(c[0] + ": dung duoc lop", Khoi2.dung(k.get("lop").getAsString()) instanceof LuatSan, k.get("lop"));
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			Kiem.dung(c[0] + ": du tham so", p.co(c[1]) && p.co(c[2]), c[1] + ", " + c[2]);
		}
		for (String id : new String[] {"oak_log", "flowering_azalea_leaves", "stone_brick_wall", "shroomlight", "redstone_lamp"})
			Kiem.dung("co khoi " + id, BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(id)), id);
	}

	private static void choNgoi() {
		boolean trongPhan = true, trongKhoang = true, khacNhau = true;
		for (int so = 1; so <= 6; so++) for (int i = 0; i < so; i++) {
			java.util.Set<Long> da = new java.util.HashSet<>();
			for (int thu = 0; thu < LsCayHoi.THU; thu++) {
				double phan = (LsCayHoi.goc(i, so, 1.3, thu) - 1.3) / (Math.PI * 2 / so);
				trongPhan &= Math.abs(phan - i) <= 0.401;
				khacNhau &= da.add(Math.round(phan * 1e6));
				double r = LsCayHoi.xa(7.5, 8.5, i, thu);
				trongKhoang &= r >= 7.5 && r <= 8.5;
			}
		}
		Kiem.dung("goc thu khong lan sang phan vat ben canh", trongPhan, "");
		Kiem.dung("moi lan thu mot goc khac", khacNhau, "");
		Kiem.dung("cach tam trong khoang", trongKhoang, "");
		// chỗ tốt ngay lần đầu: 6 cột ở bán kính nhỏ nhất vẫn chừa lối rộng
		double khe = 2 * 7.5 * Math.sin(Math.PI / muc("cot_sup", "so", "den"));
		Kiem.dung("cot chua loi di", khe - 1 > 4, khe);
		double cay = 2 * 8 * Math.sin(Math.PI / muc("cay_hoi", "so", "den"));
		Kiem.dung("hai quang cay khong chong nhau", cay > LsCayHoi.TAM * 2, cay);
	}

	private static void cay() {
		LsCayHoi.So s = new LsCayHoi.So();
		int nhat = 0;
		while (!s.chat(1)) nhat++;
		Kiem.dung("4 nhat day thi heo", nhat + 1 == 4 && !s.tuoi(), nhat + 1);
		Kiem.dung("dang heo thi chem khong an", !s.chat(1) && s.heo == LsCayHoi.HEO, s.heo);
		int tick = 1;
		while (!s.nhip()) tick++;
		Kiem.dung("heo dung 30 giay roi moc lai", tick == 600 && s.tuoi() && s.con() == 4, tick);
		Kiem.dung("cay dang tuoi khong bao moc lai", !s.nhip(), s.heo);
		s.chat(1);
		Kiem.dung("con 3 nhat", s.con() == 3, s.con());
		LsCayHoi.So v = new LsCayHoi.So();
		int voi = 1;
		while (!v.chat(VatCham.nhat(0.2))) voi++;
		Kiem.dung("bam voi khong loi hon danh dung nhip", voi >= 10, voi);
		Kiem.dung("trong 3 khoi", LsCayHoi.gan(2.9, 0, 0, 3, 0) && !LsCayHoi.gan(3.1, 0, 0, 3, 0), "");
		Kiem.dung("boss to tinh tu mep than", LsCayHoi.gan(4, 0, 0, 3, 1.5) && !LsCayHoi.gan(5, 0, 0, 3, 1.5), "");
		Kiem.dung("bay cao tren cay thi khong hoi", !LsCayHoi.gan(0, 6, 0, 3, 1.5), "");
	}

	private static void cot() {
		for (String m : new String[] {"tu", "mac", "den"}) {
			int ben = (int) muc("cot_sup", "ben", m);
			LsCotSup.So s = new LsCotSup.So(ben);
			Kiem.dung("ben " + ben + ": chua nut", s.vet() == -1 && !s.nhip(), s.vet());
			int truoc = -1, lan = 0;
			boolean tang = true;
			while (s.con > 0) {
				s.nut();
				lan++;
				tang &= s.vet() > truoc && s.vet() <= 9;
				truoc = s.vet();
			}
			Kiem.dung("ben " + ben + ": nut dan, het bac thi nut kin", tang && lan == ben && truoc == 9, truoc);
			Kiem.dung("ben " + ben + ": dang sap thi khong nut them", !s.nut() && s.sap == LsCotSup.BAO_SAP, s.sap);
			int tick = 1;
			while (!s.nhip()) tick++;
			Kiem.dung("ben " + ben + ": bao du 24 tick", tick == 24, tick);
			Kiem.dung("ben " + ben + ": chi sap mot lan", !s.nhip(), s.sap);
		}
		double[] v = LsCotSup.vang(3, 4, 0.35, 0), tam = LsCotSup.vang(0, 0, 0.35, 1);
		Kiem.dung("vang ra xa cot", v[0] > 0 && v[1] > 0, v[0] + " " + v[1]);
		Kiem.gan("do dai cu vang", Math.hypot(v[0], v[1]), 0.35, 1e-9);
		Kiem.gan("dung dung tam van vang duoc", Math.hypot(tam[0], tam[1]), 0.35, 1e-9);
	}

	private static void den() {
		double[] xa = {9, 4, 7};
		boolean[] sang = {true, true, true};
		StringBuilder thuTu = new StringBuilder();
		for (int k; (k = LsDenGiuSang.chonTat(xa, sang)) >= 0; sang[k] = false) thuTu.append(k);
		Kiem.dung("tat tu ngon gan boss nhat, moi ngon mot lan", thuTu.toString().equals("120"), thuTu);
		Kiem.dung("khong co den thi thoi", LsDenGiuSang.chonTat(new double[0], new boolean[0]) == -1, "");
		Kiem.dung("tran moi thi den sang het", LsDenGiuSang.tatSan(4, 1) == 0, LsDenGiuSang.tatSan(4, 1));
		Kiem.dung("nap lai o giai doan 3 thi hai den da tat", LsDenGiuSang.tatSan(4, 3) == 2, LsDenGiuSang.tatSan(4, 3));
		Kiem.dung("dung giua tran van con mot den", LsDenGiuSang.tatSan(2, 4) == 1, LsDenGiuSang.tatSan(2, 4));
		Kiem.dung("dat duoc it den hon thi van con mot ngon", LsDenGiuSang.tatSan(1, 3) == 0 && LsDenGiuSang.tatSan(0, 3) == 0, LsDenGiuSang.tatSan(1, 3));
		Kiem.dung("hieu ung khong dut giua hai nhip", LsDenGiuSang.LAU > LsDenGiuSang.NHIP, LsDenGiuSang.LAU);
	}

	private static void gio() {
		for (String m : new String[] {"tu", "mac", "den"}) {
			int nhip = (int) muc("gio_thoi", "nhip", m), bao = 0, lang = 0, dau = -1;
			for (int d = 1; d <= 80; d++) if (dau < 0 && LsGioThoi.pha(d, nhip) == LsGioThoi.Pha.THOI) dau = d;
			for (int d = 61; d <= 60 + nhip; d++) {
				LsGioThoi.Pha p = LsGioThoi.pha(d, nhip);
				if (p == LsGioThoi.Pha.BAO) bao++;
				if (p != LsGioThoi.Pha.THOI) lang++;
			}
			Kiem.dung("nhip " + nhip + ": bao 40, nghi 60 moi vong", bao == 40 && lang == 60, bao + " " + lang);
			Kiem.dung("nhip " + nhip + ": con gio dau cung co bao truoc", dau == 80 && LsGioThoi.pha(20, nhip) == LsGioThoi.Pha.BAO, dau);
			Kiem.dung("nhip " + nhip + ": truoc khi thoi luon la lang", LsGioThoi.pha(79, nhip) == LsGioThoi.Pha.LANG && LsGioThoi.pha(59 + nhip, nhip) == LsGioThoi.Pha.BAO, "");
		}
		boolean lech = true;
		for (int i = 0; i <= 20; i++) lech &= Math.cos(LsGioThoi.huongMoi(1, i / 20.0) - 1) <= 0.5 + 1e-9;
		Kiem.dung("huong moi lech it nhat 60 do", lech, "");

		double luc = muc("gio_thoi", "luc", "den");
		boolean tran = true;
		for (double v = 0; v < 0.25; v += 0.01) for (double g = 0; g < 6.28; g += 0.3) {
			double[] m = LsGioThoi.congGio(v, 0, Math.cos(g) * luc, Math.sin(g) * luc);
			tran &= m != null && Math.hypot(m[0], m[1]) <= LsGioThoi.TRAN + 1e-9;
		}
		Kiem.dung("khong bao gio day qua 0,25", tran, "");
		Kiem.dung("dang luot nhanh thi gio de yen", LsGioThoi.congGio(0.4, 0, -luc, 0) == null, "");
		double[] m = LsGioThoi.congGio(0.1, 0, 0, luc);
		Kiem.dung("cong dung huong gio", m != null && m[0] == 0.1 && m[1] == luc, luc);
		// vừa bị hất thì gió nhường, kể cả khi server đã trừ ma sát một tick (ngang x 0,546, dọc trừ trọng lực); nhảy thường và chính gió thì không
		double[][] hat = {{0.9, 0.35}, {0.45, 0.2}, {0.4, 0.36}, {0, 0.6}};
		for (double[] h : hat) Kiem.dung("nhan ra cu hat " + h[0] + " / " + h[1],
			LsGioThoi.biHat(-h[0], h[1], 0) && LsGioThoi.biHat(0, (h[1] - 0.08) * 0.98, h[0] * 0.546), "");
		Kiem.dung("dung yen khong tinh la bi hat", !LsGioThoi.biHat(0, -0.0784, 0), "");
		Kiem.dung("gio khong tu coi minh la cu hat", !LsGioThoi.biHat(LsGioThoi.TRAN, -0.0784, 0), "");
		Kiem.dung("nhay thuong khong tinh la bi hat", !LsGioThoi.biHat(0.11, 0.42, 0) && !LsGioThoi.biHat(0.11, 0.333, 0), "");
		// người đứng yên trên đất, máy người chơi giảm tốc 0,546 mỗi tick: 10 giây gió phải trôi thấy được mà không cuốn đi
		for (String ten : new String[] {"tu", "mac", "den"}) {
			double l = muc("gio_thoi", "luc", ten), v = 0, x = 0;
			for (int i = 0; i < 200; i++) {
				if (i % LsGioThoi.CACH == 0) v = LsGioThoi.congGio(v, 0, l, 0)[0];
				x += v;
				v *= 0.546;
			}
			Kiem.dung("luc " + l + ": 10 giay troi 1 toi 8 khoi", x > 1 && x < 8, x);
		}
	}
}
