package dq2uyhiep;

/**
 * Sổ sức của MỘT người chơi, thuần Java: đỉnh sát thương mỗi giây (trung bình 10 giây) và hai đỉnh độ bền. Đỉnh giữ nguyên 20 phút rồi tụt
 * 1,5 % mỗi phút, nên cởi đồ hay đánh nhẹ một lúc không hạ được điểm. Không đọc đồng hồ: mọi hàm nhận tick, tick lùi thì coi như đứng yên.
 * Lớp này không giữ trạng thái tĩnh; người gọi giữ một sổ cho mỗi người, bỏ khi họ thoát và cất đỉnh kèm tuổi để lần sau nối tiếp.
 */
public final class SoCong {
	private static final int TICK_GIAY = 20, TICK_PHUT = 1200;

	private final CongThuc.So so;
	private final double[] o;
	private long giay = Long.MIN_VALUE;
	/** Đỉnh ST/giây. */
	private final Dinh cong;
	/** Đỉnh độ bền (máu hiệu dụng). */
	private final Dinh thu;
	/** Đỉnh độ bền trước đòn giáp không đỡ được. */
	private final Dinh phep;

	public SoCong(CongThuc.So so) {
		this.so = so;
		o = new double[so.cuaSoGiay()];
		cong = new Dinh(so.giuPhut(), so.tutPhut());
		thu = new Dinh(so.giuPhut(), so.tutPhut());
		phep = new Dinh(so.giuPhut(), so.tutPhut());
	}

	/**
	 * Một đòn của người này trúng quái. st: số trước khi chia Dai (LopDon.nghe), đòn thừa vẫn tính đủ. mauDich: máu con quái ngay TRƯỚC đòn;
	 * còn 2 máu trở xuống thì bỏ (đòn vét ở máy farm không nói lên sức đánh). Trả về đòn có được ghi không.
	 */
	public boolean danh(long tick, double st, double mauDich) {
		if (!(st > 0 && st < 1e6) || !(mauDich > so.mauBoQua())) return false;
		toi(tick);
		o[(int) Math.floorMod(giay, (long) o.length)] += Math.min(st, so.donToiDa());
		cong.ghi(tick, trungBinh());
		return true;
	}

	/** Đo độ bền lúc này; gọi mỗi giây một lần là đủ. giam: phần giảm sát thương gộp (CongThuc.gopGiam), không tính thứ đồng đội cho. */
	public void doThu(long tick, double mauToiDa, double giam) {
		thu.ghi(tick, so.doBen(mauToiDa, giam));
	}

	/** Như doThu, cho đòn giáp không đỡ được: giam không gồm phần của giáp và độ cứng. */
	public void doPhep(long tick, double mauToiDa, double giam) {
		phep.ghi(tick, so.doBen(mauToiDa, giam));
	}

	/** ST/giây trung bình của cửa sổ 10 giây vừa rồi. */
	public double congLucNay(long tick) {
		toi(tick);
		return trungBinh();
	}

	public Dinh cong() {
		return cong;
	}

	public Dinh thu() {
		return thu;
	}

	public Dinh phep() {
		return phep;
	}

	private double trungBinh() {
		double t = 0;
		for (double v : o) t += v;
		return t / o.length;
	}

	private void toi(long tick) {
		long g = Math.floorDiv(tick, (long) TICK_GIAY);
		if (giay == Long.MIN_VALUE) giay = g;
		for (int i = 0; giay < g && i < o.length; i++) o[(int) Math.floorMod(++giay, (long) o.length)] = 0;
		giay = Math.max(giay, g);
	}

	/** Đỉnh trượt: số lớn nhất của từng phút trong thời gian giữ, cộng một cái đuôi tụt dần cho những phút đã ra khỏi đó. */
	public static final class Dinh {
		/** Thêm một ô so với số phút giữ, để đỉnh lập ở cuối phút cũng được giữ trọn. */
		private final double[] o;
		private final double con;
		private double duoi;
		private long phut = Long.MIN_VALUE;

		Dinh(int giuPhut, double tutPhut) {
			o = new double[giuPhut + 1];
			con = 1 - tutPhut;
		}

		void ghi(long tick, double v) {
			toi(tick);
			int i = cho(phut);
			o[i] = Math.max(o[i], CongThuc.duong(v));
		}

		public double lucNay(long tick) {
			toi(tick);
			double m = duoi;
			for (double v : o) m = Math.max(m, v);
			return m;
		}

		/** Đỉnh đang giữ lập cách đây mấy phút; lớn hơn số phút giữ là đang tụt. Cất cùng lucNay để thoát ra vào lại không đổi gì. */
		public int tuoi(long tick) {
			double m = lucNay(tick);
			for (int i = 0; i < o.length; i++) if (o[cho(phut - i)] == m) return i;
			return o.length;
		}

		/** Nối lại đỉnh đã cất lúc thoát. Đỉnh đứng im khi vắng mặt; số đã ghi từ lúc vào vẫn còn. */
		public void noiLai(long tick, double dinh, int tuoi) {
			toi(tick);
			double v = CongThuc.duong(dinh);
			if (tuoi >= o.length) duoi = Math.max(duoi, v);
			else {
				int i = cho(phut - Math.max(0, tuoi));
				o[i] = Math.max(o[i], v);
			}
		}

		private int cho(long p) {
			return (int) Math.floorMod(p, (long) o.length);
		}

		private void toi(long tick) {
			long p = Math.floorDiv(tick, (long) TICK_PHUT);
			if (phut == Long.MIN_VALUE) phut = p;
			for (int i = 0; phut < p && i < o.length; i++) {
				int k = cho(++phut);
				duoi = Math.max(duoi * con, o[k]);
				o[k] = 0;
			}
			if (phut < p) {
				duoi *= Math.pow(con, p - phut);
				phut = p;
			}
		}
	}
}
