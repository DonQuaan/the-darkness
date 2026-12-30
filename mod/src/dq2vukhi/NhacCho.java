package dq2vukhi;

import dq2nen.Khoi2;

/**
 * Nhắc log cho bước chờ của bài thử trong game: cứ mười giây đồng hồ thật thì in một dòng nói đang chờ gì. Bộ chạy máy thử cắt bài nào im lâu,
 * và một bài im re thì không phân biệt được với một bài mà log của nó bị chặn.
 */
final class NhacCho {
	static final long CACH = 10_000_000_000L;
	private long luc = System.nanoTime();

	/** Gọi mỗi tick của một bước chờ: đã đợi "da" trên "han" tick. */
	void cho(String y, int da, int han) {
		if (denLuot(System.nanoTime())) Khoi2.LOG.info("[Thu] dang cho {}: da {}/{} tick", y, da, han);
	}

	/** Đã đủ mười giây từ dòng nhắc trước (nano giây); đúng thì tính lại từ đầu. */
	boolean denLuot(long nay) {
		if (nay - luc < CACH) return false;
		luc = nay;
		return true;
	}
}
