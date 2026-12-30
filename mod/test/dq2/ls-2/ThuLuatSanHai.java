package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import dq2nen.Khoi2;
import dq2nen.Kho2;
import dq2nen.loi.ThamSo;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Góc Khuất, Hai Tầng, Sân Trống, Phiến Trôi: xếp tường còn lối đi, chỗ sàn và bệ, sức bật, vận tốc phiến và cách chở người. */
public class ThuLuatSanHai {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		khai();
		sanTrong();
		gocKhuat();
		haiTang();
		phienTroi();
		Kiem.xong();
	}

	private static double muc(String ma, String ten, String muc) {
		return Kho2.mot("luatsan", ma).getAsJsonObject("so").getAsJsonObject(ten).get(muc).getAsDouble();
	}

	private static void khai() throws Exception {
		String[][] can = {{"goc_khuat", "so"}, {"hai_tang", "cao", "be"}, {"khong_luat"}, {"lang_troi", "so", "toc"}};
		for (String[] c : can) {
			JsonObject k = Kho2.mot("luatsan", c[0]);
			Kiem.dung(c[0] + ": dung duoc lop", Khoi2.dung(k.get("lop").getAsString()) instanceof LuatSan, k.get("lop"));
			ThamSo p = new ThamSo(k, new JsonObject(), 0);
			for (int i = 1; i < c.length; i++) Kiem.dung(c[0] + ": co tham so " + c[i], p.co(c[i]), c[i]);
		}
	}

	private static void sanTrong() {
		LuatSan.Dang d = new LsKhongLuat().dung(null, null);
		for (int i = 0; i < 100; i++) d.nhip(i);
		d.sangGd(2);
		d.chieu("vong_no", true);
		d.don();
		Kiem.dung("san trong khong dung toi tran", true, "nhip rong");
	}

	// ---------- Góc Khuất ----------
	private static void gocKhuat() {
		int tu = (int) muc("goc_khuat", "so", "tu"), den = (int) muc("goc_khuat", "so", "den");
		for (int so = tu; so <= den; so++) {
			boolean du = true, xa = true, ho = true, thong = true, huong = true;
			for (long hat = 0; hat < 1500; hat++) {
				List<LsGocKhuat.Tuong> ds = LsGocKhuat.boTri(hat * 0x9E3779B97F4A7C15L, so, LsGocKhuat.XA);
				du &= ds.size() == so;
				for (int i = 0; i < ds.size(); i++) {
					LsGocKhuat.Tuong c = ds.get(i);
					double d = Math.hypot(c.x(), c.z());
					xa &= d >= LsGocKhuat.GAN && d <= LsGocKhuat.XA;
					huong &= c.theoX() ? Math.abs(c.z()) >= Math.abs(c.x()) : Math.abs(c.x()) > Math.abs(c.z());
					for (int j = i + 1; j < ds.size(); j++) ho &= LsGocKhuat.khoangCach(c, ds.get(j)) >= LsGocKhuat.CACH;
				}
				thong &= thongSuot(ds);
			}
			Kiem.dung("goc khuat " + so + " tuong: luon xep du", du, so);
			Kiem.dung("goc khuat " + so + " tuong: cach tam 5 toi 10", xa, "");
			Kiem.dung("goc khuat " + so + " tuong: ho nhau it nhat 4 khoi", ho, "");
			Kiem.dung("goc khuat " + so + " tuong: moi o trong deu ra duoc ngoai", thong, "");
			Kiem.dung("goc khuat " + so + " tuong: quay mat ve tam", huong, "");
		}
		Kiem.dung("cung hat giong thi cung cho", LsGocKhuat.boTri(42, 5, 10).equals(LsGocKhuat.boTri(42, 5, 10)), "");
		Kiem.dung("khac hat giong thi khac cho", !LsGocKhuat.boTri(42, 5, 10).equals(LsGocKhuat.boTri(43, 5, 10)), "");
		LsGocKhuat.Tuong a = new LsGocKhuat.Tuong(0, 6, true), b = new LsGocKhuat.Tuong(7, 6, true);
		Kiem.gan("hai tuong thang hang ho 4 khoi", LsGocKhuat.khoangCach(a, b), 4, 1e-9);
		Kiem.gan("tuong cham nhau thi ho 0", LsGocKhuat.khoangCach(a, a), 0, 1e-9);
		Kiem.dung("tuong doc x chay theo x", a.o(0)[0] == -1 && a.o(2)[0] == 1 && a.o(0)[1] == 6, "");
	}

	/** Loang từ tâm trên mặt bằng: mọi ô không phải tường trong ô vuông bán kính 14 đều tới được. */
	private static boolean thongSuot(List<LsGocKhuat.Tuong> ds) {
		int r = 14;
		Set<Long> tuong = new HashSet<>();
		for (LsGocKhuat.Tuong c : ds) for (int i = 0; i < LsGocKhuat.RONG; i++) tuong.add(khoa(c.o(i)[0], c.o(i)[1]));
		Set<Long> da = new HashSet<>();
		ArrayDeque<int[]> hang = new ArrayDeque<>();
		hang.add(new int[] {0, 0});
		da.add(khoa(0, 0));
		while (!hang.isEmpty()) {
			int[] o = hang.poll();
			for (int[] h : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = o[0] + h[0], z = o[1] + h[1];
				if (Math.abs(x) > r || Math.abs(z) > r || tuong.contains(khoa(x, z)) || !da.add(khoa(x, z))) continue;
				hang.add(new int[] {x, z});
			}
		}
		return da.size() == (2 * r + 1) * (2 * r + 1) - tuong.size();
	}

	private static long khoa(int x, int z) {
		return (long) x << 32 ^ z & 0xffffffffL;
	}

	// ---------- Hai Tầng ----------
	private static void haiTang() {
		boolean xa = true, roi = true, beNgoai = true, beKhacNhau = true, beCoCho = true;
		int beDen = (int) muc("hai_tang", "be", "den");
		for (int g = 0; g < 360; g++) {
			int[][] san = LsHaiTang.choSan(Math.toRadians(g), LsHaiTang.XA);
			for (int i = 0; i < LsHaiTang.SAN; i++) {
				xa &= Math.abs(Math.hypot(san[i][0], san[i][1]) - LsHaiTang.XA) <= 0.75;
				for (int j = i + 1; j < LsHaiTang.SAN; j++) roi &= Math.max(Math.abs(san[i][0] - san[j][0]), Math.abs(san[i][1] - san[j][1])) >= 6;
			}
			Set<Long> da = new HashSet<>();
			for (int i = 0; i < beDen; i++) {
				int k = LsHaiTang.sanCuaBe(i);
				int[] lech = LsHaiTang.oBe(san[k], i / LsHaiTang.SAN);
				int x = san[k][0] + lech[0], z = san[k][1] + lech[1];
				beKhacNhau &= da.add(khoa(x, z));
				for (int[] s : san) beNgoai &= Math.max(Math.abs(x - s[0]), Math.abs(z - s[1])) >= 2;
				// giữa ô bệ phải bật được
				beCoCho &= LsHaiTang.trongBe(0, 0, lech[0], lech[1]);
			}
		}
		Kiem.dung("bon mang san cach tam 8", xa, "");
		Kiem.dung("cac mang san khong chong nhau", roi, "");
		Kiem.dung("be nam ngoai moi mang san", beNgoai, "");
		Kiem.dung("be khong trung nhau", beKhacNhau, beDen);
		Kiem.dung("dung giua be thi bat", beCoCho, "");
		Kiem.dung("hai be dau o hai mang doi nhau", LsHaiTang.sanCuaBe(0) == 0 && LsHaiTang.sanCuaBe(1) == 2, "");
		int[] trong = LsHaiTang.oBe(new int[] {8, 0}, 0), canh = LsHaiTang.oBe(new int[] {8, 0}, 1);
		Kiem.dung("be dau quay vao tam, be sau o canh", trong[0] == -2 && trong[1] == 0 && canh[0] == 0 && Math.abs(canh[1]) == 2, trong[0] + " " + canh[1]);
		Kiem.dung("dang o duoi mep san thi khong bat", !LsHaiTang.trongBe(-0.5, 0, 1.5, 0), "");
		Kiem.dung("ngoai vong be thi khong bat", !LsHaiTang.trongBe(0.8, 0, 2.8, 0), "");

		Kiem.gan("do cao mot cu nhay thuong", LsHaiTang.doCao(0.42), 1.25, 0.02);
		for (String m : new String[] {"tu", "mac", "den"}) {
			double cao = muc("hai_tang", "cao", m) + LsHaiTang.DU, v = LsHaiTang.vanTocDoc(cao), dat = LsHaiTang.doCao(v);
			Kiem.dung("cao " + muc("hai_tang", "cao", m) + ": bat vua du toi san", dat >= cao && dat < cao + 0.02, v + " -> " + dat);
		}
		Kiem.dung("cao hon thi bat manh hon", LsHaiTang.vanTocDoc(4) > LsHaiTang.vanTocDoc(3) && LsHaiTang.vanTocDoc(3) > LsHaiTang.vanTocDoc(2), "");
		Kiem.gan("khong can cao thi khong bat", LsHaiTang.vanTocDoc(0), 0, 0);
		Kiem.dung("nghi 20 tick moi nguoi", LsHaiTang.hetNghi(null, 5) && !LsHaiTang.hetNghi(100, 119) && LsHaiTang.hetNghi(100, 120), LsHaiTang.NGHI);
	}

	// ---------- Phiến Trôi ----------
	private static void phienTroi() {
		for (String m : new String[] {"tu", "mac", "den"}) {
			double toc = muc("lang_troi", "toc", m);
			int so = (int) muc("lang_troi", "so", m);
			boolean tron = true, dung = true;
			for (double r = LsLangTroi.GAN; r <= LsLangTroi.XA; r += 0.5) for (int dem = 0; dem < 2000; dem += 37) {
				double g = LsLangTroi.gocPhien(1, so, 0.7, toc, r, dem);
				double[] nay = LsLangTroi.viTri(g, r), sau = LsLangTroi.viTri(LsLangTroi.gocPhien(1, so, 0.7, toc, r, dem + 1), r);
				double[] v = LsLangTroi.vanToc(g, toc);
				tron &= Math.abs(Math.hypot(nay[0], nay[1]) - r) < 1e-9;
				dung &= Math.abs(Math.hypot(v[0], v[1]) - toc) < 1e-9 && Math.hypot(sau[0] - nay[0] - v[0], sau[1] - nay[1] - v[1]) < toc * 0.02;
			}
			Kiem.dung("toc " + toc + ": phien o dung ban kinh", tron, "");
			Kiem.dung("toc " + toc + ": van toc khop quang phien di", dung, "");
			// phiến sát nhau nhất khi đông phiến ở vòng nhỏ: vẫn không chồng
			double khe = 2 * LsLangTroi.GAN * Math.sin(Math.PI / so);
			Kiem.dung(so + " phien khong chong nhau", khe > LsLangTroi.RONG * Math.sqrt(2) - 0.3, khe);

			// người đứng yên: máy người chơi mỗi tick giảm còn 0,546, cứ CACH tick nhận một gói vận tốc
			for (double masat : new double[] {0.546, 0.8, 0.892}) {
				double d = 0, x = 0;
				for (int i = 0; i < 400; i++) {
					d = i % LsLangTroi.CACH == 0 ? LsLangTroi.dayNguoi(d, 0, masat, toc, 0)[0] : d * masat;
					x += d;
				}
				Kiem.gan("toc " + toc + " masat " + masat + ": troi cung van toc phien", x / 400, toc, toc * 0.05);
			}
			// đang đi 0,1 mỗi tick thì gói gửi giữ nguyên đà đi, chỉ cộng thêm phần của phiến
			double[] di = LsLangTroi.dayNguoi(0.1, 0, 0.546, 0, toc);
			Kiem.dung("toc " + toc + ": giu da dang di", Math.abs(di[0] - 0.0546) < 1e-9 && di[1] > 0 && di[1] <= toc * LsLangTroi.CACH, di[0] + " " + di[1]);
		}
		// phiến chỉ nhường khi có đòn hất: gói của chính nó khi người chơi đi hay chạy không được tự làm nó nhường
		double tocDen = muc("lang_troi", "toc", "den");
		boolean tuNhuong = false;
		for (double di : new double[] {0, 0.216, 0.281}) for (int g = 0; g < 360; g += 5) {
			double[] m = LsLangTroi.dayNguoi(di, 0, 0.546, tocDen * Math.cos(Math.toRadians(g)), tocDen * Math.sin(Math.toRadians(g)));
			tuNhuong |= LsGioThoi.biHat(m[0], -0.0784, m[1]);
		}
		Kiem.dung("goi cua phien khong bi tinh la don hat", !tuNhuong, tocDen);
		Kiem.dung("bi hat ngang hay hat bong thi phien nhuong", LsGioThoi.biHat(0.6, -0.0784, 0) && LsGioThoi.biHat(0, 0.6, 0), "");
		Kiem.dung("dung giua phien", LsLangTroi.tren(0, 0, 0), "");
		Kiem.dung("goc phien van la tren phien", LsLangTroi.tren(1.05, 0, -1.05), "");
		Kiem.dung("ngoai mep thi khong", !LsLangTroi.tren(1.2, 0, 0) && !LsLangTroi.tren(0, 0, -1.2), "");
		Kiem.dung("nhay qua dau thi khong", !LsLangTroi.tren(0, 1.1, 0) && !LsLangTroi.tren(0, -1, 0), "");
		Kiem.dung("hieu ung khong dut giua hai nhip", LsLangTroi.LAU > LsLangTroi.NHIP, LsLangTroi.LAU);
		List<Double> goc = new ArrayList<>();
		for (int i = 0; i < 5; i++) goc.add(LsLangTroi.gocPhien(i, 5, 0, 0.04, 7, 0));
		Kiem.gan("phien chia deu vong tron", goc.get(1) - goc.get(0), Math.PI * 2 / 5, 1e-9);
	}
}
