package duongham;

/** Toán lướt Elytra, không phụ thuộc Minecraft để mô phỏng được. Đơn vị: khối/tick, độ. */
public final class KhiDong {
	/** Lực cản ngang mong muốn thay cho 0.99 của vanilla. */
	static final double CAN = 0.9942;
	/** Dưới V1 hưởng trọn, trên V2 như vanilla: bổ nhào nhanh không được thêm gì. */
	static final double V1 = 1.0, V2 = 1.5;
	/** Góc nhìn trong khoảng này mới là lướt êm. */
	static final double EM = 8;
	/** Phải lướt êm đủ lâu mới được trợ lực, để vòng bổ nhào - ngóc lên không tích lũy được. */
	static final int CHO = 60, TANG = 20;
	/** Số tick giữ trợ lực khi ngóc lên mạnh sau một đoạn lướt êm ("một chút" động năng). */
	static final int DA = 20;

	private int em, da;

	public void datLai() {
		em = 0;
		da = 0;
	}

	/** Gọi đúng một lần mỗi tick; trả hệ số nhân vào vận tốc ngang mà vanilla vừa tính. */
	public double heSoNgang(double tocDo, double xRot) {
		double muc = 0;
		if (Math.abs(xRot) <= EM) {
			if (em < CHO + TANG) em++;
			if (em >= CHO) da = DA;
			muc = Math.max(0, (em - CHO) / (double) TANG);
		} else {
			em = 0;
			if (xRot < 0 && da > 0) {
				da--;
				muc = 1;
			}
		}
		double theoToc = Math.max(0, Math.min(1, (V2 - tocDo) / (V2 - V1)));
		return 1 + (CAN / 0.99 - 1) * muc * theoToc;
	}

	/** Vận tốc đứng sau luồng khí nóng; cach = số khối xuống tới nguồn nhiệt (1..20). */
	public static double nang(double vy, int cach) {
		if (cach < 1 || cach > 20 || vy >= 0.3) return vy;
		return Math.min(0.3, vy + 0.05 * (1 - (cach - 1) / 20.0));
	}
}
