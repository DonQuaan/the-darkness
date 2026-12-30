package dq2nen.loi;

import java.util.HashMap;
import java.util.Map;

/** Hồi chiêu theo khoá ("vai.hiep_si|uuid"), đơn vị tick của Nhip2.tick(). Thuần Java. Xoá sạch khi đóng server. */
public final class HoiChieu {
	private final Map<String, Integer> toi = new HashMap<>();

	/** Dùng được thì đặt hồi và trả true; chưa hết hồi thì false. */
	public boolean dung(String khoa, int nay, int hoi) {
		if (con(khoa, nay) > 0) return false;
		toi.put(khoa, nay + hoi);
		return true;
	}

	public int con(String khoa, int nay) {
		return Math.max(0, toi.getOrDefault(khoa, 0) - nay);
	}

	/** Bớt hồi còn lại; không xuống dưới 0. */
	public void bot(String khoa, int nay, int tick) {
		if (con(khoa, nay) > 0) toi.merge(khoa, -tick, Integer::sum);
	}

	public void don(int nay) {
		toi.values().removeIf(t -> t <= nay);
	}

	public void xoa() {
		toi.clear();
	}
}
