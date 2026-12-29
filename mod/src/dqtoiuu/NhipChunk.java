package dqtoiuu;

import java.util.ArrayDeque;

/**
 * Giữ hàng đợi chunk của một người ngắn khi mạng họ chậm. Game gốc cho tới 10 lượt chunk nằm trên đường: mạng 60 KB/giây thì đó là hàng chục giây dữ liệu,
 * mọi gói khác (đánh, mở rương, câu hỏi giữ nối) phải xếp sau. Ở đây đo thời gian từ lúc gửi một lượt tới lúc client báo nhận, trừ đi lượt nhanh nhất
 * gần đây (ping của họ), còn lại là thời gian xếp hàng: quá 1 giây thì bớt số chunk trên đường, dưới nửa giây thì nới dần.
 */
public final class NhipChunk {
	private static final long CHAM = 1000, MUC = 500;
	/** Hai lần hỏi cách nhau hơn chừng này là luồng game vừa đứng: báo nhận tới muộn không phải do mạng. */
	private static final long DUNG = 250;
	private static final int DAY = 2, DAU = 24, TRAN = 256;

	private record Luot(int so, int tren, long luc) {}

	private final ArrayDeque<Luot> cho = new ArrayDeque<>();
	private int bay;
	private float tran = DAU;
	private long nhip = Long.MIN_VALUE, hetDung = Long.MIN_VALUE;
	private double nen = -1;

	/** Còn được gửi thêm bao nhiêu chunk. */
	public int con() {
		return Math.max(0, (int) tran - bay);
	}

	/** Gọi mỗi nhịp game. */
	public void nhip(long ms) {
		if (nhip != Long.MIN_VALUE && ms - nhip > DUNG) hetDung = ms;
		nhip = ms;
	}

	public void gui(int so, long ms) {
		bay += so;
		cho.add(new Luot(so, bay, ms));
	}

	public void nhan(long ms) {
		Luot l = cho.poll();
		if (l == null) return;
		bay -= l.so;
		nhip(ms);
		if (l.luc < hetDung) return; // đang trên đường lúc luồng game đứng
		long mat = ms - l.luc;
		nen = nen < 0 ? mat : Math.min(mat, nen + 2); // nhích dần lên để theo kịp khi đường đi đổi
		double xep = mat - nen;
		if (xep > CHAM) tran = (float) Math.max(DAY, Math.min(tran, l.tren * (nen + MUC) / mat));
		else if (xep < MUC && l.tren * 2 >= tran) tran = Math.min(TRAN, tran * 1.25f + l.so);
	}
}
