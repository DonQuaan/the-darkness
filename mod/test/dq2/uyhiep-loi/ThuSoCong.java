package dq2uyhiep;

import chung.Kiem;
import dq2nen.Kho2;

/** Sổ sức một người: đo đúng ST/giây, giữ đỉnh 20 phút, tụt 1,5 % mỗi phút, thoát ra vào lại không đổi. */
public class ThuSoCong {
	private static final int GIAY = 20, PHUT = 1200;
	private static CongThuc.So s;

	/** Chém đều: mỗi nhát st sát thương, cách nhau nhip tick. */
	private static long chem(SoCong c, long tu, int giay, double st, int nhip) {
		for (long t = tu; t < tu + giay * GIAY; t += nhip) c.danh(t, st, 100);
		return tu + giay * GIAY - 1;
	}

	public static void main(String[] a) {
		Kiem.moKho();
		s = CongThuc.So.doc(Kho2.mot("bang", "uyhiep"));

		SoCong c = new SoCong(s);
		Kiem.gan("chua danh gi thi 0", c.cong().lucNay(5), 0, 0);
		long het = chem(c, 0, 30, 8, 10); // hai nhát mỗi giây
		Kiem.gan("chem deu 16 moi giay do ra 16", c.cong().lucNay(het), 16, 1e-9);
		Kiem.gan("dung tay 10 giay thi luc nay ve 0", c.congLucNay(het + 10 * GIAY), 0, 0);
		Kiem.gan("dinh van con", c.cong().lucNay(het + 10 * GIAY), 16, 1e-9);

		SoCong mot = new SoCong(s);
		mot.danh(777, 50, 20);
		Kiem.gan("mot phat 50 chi la 5 moi giay", mot.cong().lucNay(777), 5, 1e-9);
		SoCong le = new SoCong(s);
		chem(le, 13 * GIAY + 7, 10, 8, 10);
		Kiem.dung("mot dot 10 giay lech nhip van do duoc tren 90 %", le.cong().lucNay(23 * GIAY + 7) >= 16 * 0.9, le.cong().lucNay(23 * GIAY + 7));

		// lọc đòn
		SoCong l = new SoCong(s);
		boolean bo = l.danh(0, 500, 2) | l.danh(0, 500, 0.5) | l.danh(0, 0, 20) | l.danh(0, -3, 20) | l.danh(0, Double.NaN, 20) | l.danh(0, 1e6, 20) | l.danh(0, 5, Double.NaN);
		Kiem.dung("bo don len con 2 mau tro xuong va so la", !bo && l.cong().lucNay(0) == 0, l.cong().lucNay(0));
		Kiem.dung("con 2,1 mau thi tinh, don thua tinh du", l.danh(0, 500, 2.1) && l.cong().lucNay(0) == 50, l.cong().lucNay(0));
		l.danh(400, 999_999, 1000);
		Kiem.gan("mot don hoang duong bi chan", l.cong().lucNay(400), s.donToiDa() / s.cuaSoGiay(), 1e-9);

		// cởi đồ: thử lập đỉnh ở mọi vị trí trong phút
		double giam = CongThuc.gopGiam(CongThuc.giamGiap(20, 12, s.donThu()), CongThuc.giamBaoVe(16));
		boolean giu = true, tut = true;
		for (int lech = 0; lech < PHUT; lech += 37) {
			SoCong d = new SoCong(s);
			d.doThu(lech, 40, giam);
			chem(d, lech, 1, 30, 10);
			double t0 = d.thu().lucNay(lech), c0 = d.cong().lucNay(lech + GIAY);
			for (int t = lech + GIAY; t <= lech + 20 * PHUT; t += GIAY) {
				d.doThu(t, 20, 0);
				d.danh(t, 1, 20);
				giu &= d.thu().lucNay(t) == t0 && d.cong().lucNay(t) >= c0;
			}
			// vài nhát nhẹ ngay sau đỉnh còn nằm chung cửa sổ 10 giây nên đỉnh công nhích lên chút ít: so với đỉnh thật lúc hết 20 phút
			double c1 = d.cong().lucNay(lech + 20 * PHUT);
			tut &= d.thu().lucNay(lech + 23 * PHUT) < t0 && d.cong().lucNay(lech + 23 * PHUT) < c1;
		}
		Kiem.dung("coi do, danh nhe: dinh khong doi trong 20 phut", giu, "moi vi tri trong phut");
		Kiem.dung("sau do moi bat dau tut", tut, "phut 23");

		SoCong d = new SoCong(s);
		d.doThu(0, 1000, 0);
		double p21 = d.thu().lucNay(21L * PHUT), p31 = d.thu().lucNay(31L * PHUT);
		Kiem.gan("ra khoi 20 phut con nguyen", p21, 1000, 1e-9);
		Kiem.gan("muoi phut sau con 0,985^10", p31, 1000 * Math.pow(0.985, 10), 1e-6);
		SoCong nhay = new SoCong(s);
		nhay.doThu(0, 1000, 0);
		Kiem.gan("nhay thang toi phut 31 cung ra so do", nhay.thu().lucNay(31L * PHUT), p31, 1e-6);
		for (long p = 32; p < 700; p++) d.doThu(p * PHUT, 20, 0);
		Kiem.gan("tut toi dung suc luc nay thi dung", d.thu().lucNay(699L * PHUT), 20, 1e-9);
		d.doThu(700L * PHUT, 300, 0);
		Kiem.gan("mac lai la len ngay", d.thu().lucNay(700L * PHUT), 300, 1e-9);

		// đỉnh cũ tụt xuống dưới một đỉnh mới hơn thì đỉnh mới vẫn được giữ đủ 20 phút của nó
		SoCong hai = new SoCong(s);
		hai.doThu(0, 100, 0);
		hai.doThu(19L * PHUT, 95, 0);
		Kiem.gan("phut 38 van giu 95 cua phut 19", hai.thu().lucNay(38L * PHUT), 95, 1e-9);

		// thoát ra vào lại
		boolean khop = true;
		for (int phut : new int[] {0, 7, 20, 21, 45}) {
			SoCong x = new SoCong(s), y = new SoCong(s);
			x.doThu(0, 500, 0);
			long luc = (long) phut * PHUT, vao = 9_000_000;
			y.thu().noiLai(vao, x.thu().lucNay(luc), x.thu().tuoi(luc));
			for (int sau = 0; sau < 60; sau += 5) khop &= Math.abs(x.thu().lucNay(luc + sau * PHUT) - y.thu().lucNay(vao + sau * PHUT)) < 1e-6;
		}
		Kiem.dung("thoat roi vao lai: dinh di tiep nhu chua thoat", khop, "5 thoi diem");
		SoCong z = new SoCong(s);
		z.thu().noiLai(100, Double.NaN, -4);
		Kiem.gan("so cat hong thi coi nhu 0", z.thu().lucNay(100), 0, 0);

		// tick lùi và nhảy rất xa
		SoCong w = new SoCong(s);
		w.danh(50_000, 80, 20);
		w.danh(10, 80, 20);
		Kiem.gan("tick lui khong lam mat so", w.cong().lucNay(0), 16, 1e-9);
		double xa = w.cong().lucNay(Long.MAX_VALUE / 2);
		Kiem.dung("nhay rat xa van ra so sach", xa >= 0 && xa < 1e-6, xa);
		Kiem.xong();
	}
}
