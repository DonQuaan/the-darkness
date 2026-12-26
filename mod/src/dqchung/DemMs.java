package dqchung;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.Util;

/**
 * Đếm mili giây từng hệ tiêu trong mỗi nhịp: try (var d = DemMs.do_("raid")) { ... }.
 * Mỗi phút ghi trung bình vào sổ đo (sự kiện "ms"). Chỉ gọi trên luồng server.
 */
public final class DemMs {
	/** Một đồng hồ cho mỗi tên hệ, dùng lại mãi nên đường nóng không cấp phát. */
	public static final class Do implements AutoCloseable {
		private long dau;
		private long cong;
		private int sau;

		private Do(String he) {}

		@Override
		public void close() {
			if (--sau == 0) cong += System.nanoTime() - dau;
		}
	}

	private static final Map<String, Do> HE = new LinkedHashMap<>();
	private static int soNhip;
	private static long phutTruoc;
	private static Map<String, Double> phutCu = Map.of();

	private DemMs() {}

	public static Do do_(String he) {
		Do d = HE.computeIfAbsent(he, Do::new);
		if (d.sau++ == 0) d.dau = System.nanoTime(); // lồng cùng tên chỉ tính lớp ngoài
		return d;
	}

	public static void do_(String he, Runnable viec) {
		try (Do d = do_(he)) {
			viec.run();
		}
	}

	static void nhip() {
		soNhip++;
		if (phutTruoc == 0) phutTruoc = Util.getMillis();
		else if (Util.getMillis() - phutTruoc >= 60_000) {
			phutTruoc = Util.getMillis();
			ghiPhut();
		}
	}

	/** Chốt một kỳ: trung bình ms mỗi nhịp của từng hệ, ghi sổ đo rồi đếm lại từ đầu. */
	static void ghiPhut() {
		if (soNhip == 0) return;
		Map<String, Double> m = dangDo();
		phutCu = m;
		int n = soNhip;
		soNhip = 0;
		HE.values().forEach(d -> d.cong = 0);
		// chơi đơn không mở sổ đo: đừng xếp dòng vào hàng đợi không ai xả
		if (SoDo.tep != null && !m.isEmpty()) SoDo.ghi("ms", null, Map.of("nhip", n, "he", m));
	}

	private static Map<String, Double> dangDo() {
		Map<String, Double> m = new LinkedHashMap<>();
		HE.forEach((he, d) -> m.put(he, d.cong / 1e6 / Math.max(1, soNhip)));
		return m;
	}

	/** Kỳ đã chốt gần nhất; chưa chốt kỳ nào thì số đang đo. */
	static Map<String, Double> bang() {
		return phutCu.isEmpty() ? dangDo() : phutCu;
	}

	static void quen() {
		HE.clear();
		soNhip = 0;
		phutTruoc = 0;
		phutCu = Map.of();
	}

	/** Cho bài thử: cộng một khoảng biết trước. */
	static void thuCong(String he, long ns) {
		HE.computeIfAbsent(he, Do::new).cong += ns;
	}

	static void thuBo(String tienTo) {
		HE.keySet().removeIf(k -> k.startsWith(tienTo));
		phutCu = Map.of();
	}
}
