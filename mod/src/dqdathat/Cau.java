package dqdathat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/** Sinh câu, mẫu bước, lật, dịch giọng, ghép tên nốt. Hàm thuần, không đụng Level. */
final class Cau {
	/** Số nốt của game theo bậc 0..10: ngũ cung hai quãng tám. */
	private static final int[] NOT = {0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24};
	private static final String THANH = "▁▂▃▄▅▆▇█";
	/** Câu Việc không theo họ đất nên được mọi bước. */
	private static final int[] BUOC_VIEC = {-3, -2, -1, 0, 1, 2, 3};
	static final int CAO_NHAT = NOT.length - 1;
	private static final int BIEN_DO = 5;
	private static final long MUOI_DAT = 1, MUOI_BANG = 2;

	private Cau() {}

	static int[] cauDat(long seed, int i, int j, HoDat h) {
		return sinh(RandomSource.create(tron(tron(tron(tron(seed, MUOI_DAT), i), j), h.ordinal())), h.buoc, 5);
	}

	static int[] cauViec(long seed, Viec4 v) {
		return bang(seed)[v.ordinal()];
	}

	static int[] cauDem(long seed, HoDat h) {
		return bang(seed)[Viec4.values().length + h.ordinal()];
	}

	/** Hiệu giữa hai bậc liền nhau. */
	static int[] mau(int[] cau) {
		int[] m = new int[Math.max(0, cau.length - 1)];
		for (int i = 0; i < m.length; i++) m[i] = cau[i + 1] - cau[i];
		return m;
	}

	/** Đổi dấu mọi bước, giữ nốt đầu; lọt ra ngoài thang thì dịch cả câu vào. */
	static int[] lat(int[] cau) {
		int[] ra = new int[cau.length];
		if (cau.length == 0) return ra;
		for (int i = 0; i < cau.length; i++) ra[i] = 2 * cau[0] - cau[i];
		int thap = Arrays.stream(ra).min().getAsInt(), cao = Arrays.stream(ra).max().getAsInt();
		int lech = thap < 0 ? -thap : cao > CAO_NHAT ? CAO_NHAT - cao : 0;
		for (int i = 0; i < ra.length; i++) ra[i] += lech;
		return ra;
	}

	/** Cả bài lên (lech > 0) hay xuống; null nếu có nốt ra ngoài thang. */
	static @Nullable List<int[]> dich(List<int[]> bai, int lech) {
		List<int[]> ra = new ArrayList<>(bai.size());
		for (int[] c : bai) {
			int[] m = new int[c.length];
			for (int i = 0; i < c.length; i++) {
				m[i] = c[i] + lech;
				if (m[i] < 0 || m[i] > CAO_NHAT) return null;
			}
			ra.add(m);
		}
		return ra;
	}

	static int not(int bac) {
		return NOT[bac];
	}

	/** Mỗi nốt một thanh cao thấp. */
	static String thanh(int[] cau) {
		StringBuilder b = new StringBuilder(cau.length);
		for (int bac : cau) b.append(THANH.charAt((bac * (THANH.length() - 1) + CAO_NHAT / 2) / CAO_NHAT));
		return b.toString();
	}

	/** 4 Câu Việc rồi 7 Khúc Đệm: 11 mẫu và 11 bản lật đôi một khác; trùng thì bốc lại với muối tăng dần. */
	private static int[][] bang(long seed) {
		Viec4[] viec = Viec4.values();
		HoDat[] ho = HoDat.values();
		int[][] ra = new int[viec.length + ho.length][];
		Set<String> da = new HashSet<>();
		for (int k = 0; k < ra.length; k++) {
			int[] buoc = k < viec.length ? BUOC_VIEC : ho[k - viec.length].buoc;
			for (int muoi = 0; ra[k] == null; muoi++) {
				int[] c = sinh(RandomSource.create(tron(tron(tron(seed, MUOI_BANG), k), muoi)), buoc, 4);
				int[] m = mau(c);
				String thuan = Arrays.toString(m), nguoc = Arrays.toString(Arrays.stream(m).map(x -> -x).toArray());
				if (thuan.equals(nguoc) || da.contains(thuan) || da.contains(nguoc)) continue;
				da.add(thuan);
				da.add(nguoc);
				ra[k] = c;
			}
		}
		return ra;
	}

	/** Nốt đầu 3..7, không hai bước 0 liền, biên độ cả câu không quá 5, ra ngoài thang thì đổi dấu bước. */
	private static int[] sinh(RandomSource r, int[] buoc, int dai) {
		int[] c = new int[dai];
		c[0] = 3 + r.nextInt(5);
		int thap = c[0], cao = c[0];
		for (int i = 1; i < dai;) {
			int s = buoc[r.nextInt(buoc.length)];
			if (c[i - 1] + s < 0 || c[i - 1] + s > CAO_NHAT) s = -s;
			int n = c[i - 1] + s;
			if (s == 0 && i > 1 && c[i - 1] == c[i - 2]) continue;
			if (Math.max(cao, n) - Math.min(thap, n) > BIEN_DO) continue;
			thap = Math.min(thap, n);
			cao = Math.max(cao, n);
			c[i++] = n;
		}
		return c;
	}

	/** Trộn kiểu splitmix64: hạt giống gần nhau vẫn ra dãy khác hẳn. */
	private static long tron(long a, long b) {
		long z = a + 0x9E3779B97F4A7C15L + b * 0xD1B54A32D192ED03L;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}
}
