package dq2nen.loi;

/**
 * Luật nhân các lớp sát thương 2.0 của một đòn. Thuần Java để thử ngoài game. Thứ tự lớp (số nhỏ trước):
 * BAC, VAI, DOI, UY_HIEP, KHE (khế, raid, nết của quái), CO_CHE, NEN. Riêng lớp CO_CHE của mọi cơ chế gộp lại rồi ép vào [0,70; 1,35] khi người đánh,
 * [0,70; 1,30] khi người chịu; lớp ĐỘI ép [1; 1,35] và [0,69; 1]. Lớp NEN chặn trần một đòn lên người theo phần máu.
 */
public final class LuatDon {
	public static final int BAC = 10, VAI = 20, DOI = 30, UY_HIEP = 40, KHE = 50, CO_CHE = 60, NEN = 90;
	/** Một đòn thường lấy tối đa phần này của máu tối đa. */
	public static final double TRAN_DON = 0.60;

	private final boolean nguoiDanh;
	private final double goc;
	private final double mauToiDa;
	private double he = 1;
	private double coChe = 1;
	private double doi = 1;
	private double tran = Double.POSITIVE_INFINITY;

	public LuatDon(boolean nguoiDanh, double goc, double mauToiDa) {
		this.nguoiDanh = nguoiDanh;
		this.goc = goc;
		this.mauToiDa = mauToiDa;
	}

	/** Số được tính: dương, hữu hạn, dưới một triệu (lệnh /kill và đòn đặc biệt dùng số khổng lồ, để nguyên). */
	public static boolean hopLe(double v) {
		return v > 0 && v < 1e6;
	}

	public void nhan(int bac, double h) {
		if (!Double.isFinite(h) || h < 0) return;
		switch (bac) {
			case CO_CHE -> coChe *= h;
			case DOI -> doi *= h;
			case NEN -> tran = Math.min(tran, h); // lớp nén trả phần máu tối đa được mất, không phải hệ số
			default -> he *= h;
		}
	}

	/** Số sát thương với các lớp đã nhân tới giờ. */
	public double hienTai() {
		double v = goc * he * kep(coChe, 0.70, nguoiDanh ? 1.35 : 1.30) * (nguoiDanh ? kep(doi, 1, 1.35) : kep(doi, 0.69, 1));
		return v <= Float.MAX_VALUE ? v : goc; // nhiều lớp quá lớn nhân nhau tràn số (game tính bằng float) hoặc ra NaN thì coi như không có lớp nào
	}

	public double xong() {
		double v = hienTai();
		if (nguoiDanh || tran == Double.POSITIVE_INFINITY) return v;
		// chỉ nén phần 2.0 cộng thêm: đòn vốn đã nặng hơn trần từ trước thì không được nhẹ đi
		return Math.min(v, Math.max(goc, tran * mauToiDa));
	}

	public static double kep(double v, double tu, double den) {
		return Math.max(tu, Math.min(den, v));
	}
}
