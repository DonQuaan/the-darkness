import dqtoiuu.NhipChunk;
import java.util.ArrayDeque;

/**
 * Mô phỏng một đường truyền để xem hàng đợi chunk dài bao nhiêu, luật gửi của game gốc so với NhipChunk. Chunk 4,5 KB (đo bằng client thật ở máy thử:
 * 150 KB/giây khi bay 33 khối/giây). Mã thoát 1 khi có ca trượt: mạng đủ nhanh thì đất không được hiện chậm hơn hẳn game gốc, mạng yếu thì hàng đợi phải ngắn đi.
 *   javac -d <ra> mod/src/dqtoiuu/NhipChunk.java tools/thu_ham/ThuNhipChunk.java && java -cp <ra> ThuNhipChunk
 */
public class ThuNhipChunk {
	private static final int SAN = 289;
	private static int hong;

	/** {giây tới khi đủ chunk đầu, ms gói khác phải đợi trung bình, dài nhất}. Luồng game đứng từ giây `dung` trong 3 giây (âm: không đứng). */
	static double[] chay(double kb, double moiGiay, int ping, double dung, boolean moi) {
		NhipChunk n = new NhipChunk();
		ArrayDeque<double[]> duong = new ArrayDeque<>(); // {lúc client báo nhận tới server, số chunk}
		double ranh = 0, can = SAN, treMax = 0, tong = 0, giao = 0, xong = 120;
		int lan = 0, lo = 0, loMax = 1;
		for (int t = 0; t < 120_000; t += 50) {
			if (dung >= 0 && t >= dung * 1000 && t < dung * 1000 + 3000) continue;
			while (!duong.isEmpty() && duong.peek()[0] <= t) {
				giao += duong.poll()[1];
				lo--;
				loMax = 10;
				n.nhan(t);
			}
			if (xong == 120 && giao >= SAN) xong = t / 1000.0;
			can += moiGiay / 20;
			n.nhip(t);
			int gui = (int) Math.min(can, loMax == 1 ? 9 : 128); // C2ME nhân đôi tốc độ client xin
			if (moi) gui = Math.min(gui, n.con());
			if (gui > 0 && lo < loMax) {
				n.gui(gui, t);
				ranh = Math.max(ranh, t) + gui * 4.5 / kb * 1000;
				duong.add(new double[] {ranh + ping, gui});
				can -= gui;
				lo++;
			}
			double tre = Math.max(0, ranh - t);
			treMax = Math.max(treMax, tre);
			tong += tre;
			lan++;
		}
		return new double[] {xong, tong / lan, treMax};
	}

	static void ca(String ten, double kb, double moiGiay, int ping, double dung, boolean yeu) {
		double[] cu = chay(kb, moiGiay, ping, dung, false), moi = chay(kb, moiGiay, ping, dung, true);
		boolean dat = yeu ? moi[1] < cu[1] / 2 && moi[0] < cu[0] * 1.3 : moi[0] < cu[0] * 2 + 3;
		if (!dat) hong++;
		System.out.printf("%s %-46s 289 chunk dau %5.1f -> %5.1f giay | goi khac doi tb %6.0f -> %5.0f ms, dai nhat %6.0f -> %5.0f ms%n", dat ? "DAT " : "HONG", ten, cu[0], moi[0], cu[1], moi[1], cu[2], moi[2]);
	}

	public static void main(String[] a) {
		ca("60 KB/s, ping 60, bay elytra", 60, 35, 60, -1, true);
		ca("80 KB/s, ping 250, bay elytra", 80, 35, 250, -1, true);
		ca("100 KB/s, ping 60, bay elytra", 100, 35, 60, -1, true);
		ca("60 KB/s, ping 60, game dung 3 giay", 60, 35, 60, 2, true);
		for (int ping : new int[] {60, 250, 600, 1200}) {
			ca("2000 KB/s, ping " + ping, 2000, 0, ping, -1, false);
			ca("2000 KB/s, ping " + ping + ", game dung 3 giay", 2000, 0, ping, 1, false);
			ca("300 KB/s, ping " + ping + ", bay elytra", 300, 35, ping, -1, false);
		}
		System.out.println("KET QUA: " + hong + " hong");
		System.exit(hong == 0 ? 0 : 1);
	}
}
