package dqraid;

import java.util.ArrayList;
import java.util.List;

/**
 * Bản vẽ đấu trường raid, sinh bằng mã (không dùng tệp bản vẽ nào). Hình bát giác đều, toạ độ tính từ tâm sàn: x, z trong [-R, R],
 * y = 0 là lớp khối của mặt sàn. Lớp này không đụng tới trò chơi nên xuất ra ảnh xem trước được mà không cần bật server.
 *
 * Vòng theo khoảng cách bát giác d (làm tròn): 0-26 sàn đấu phẳng, 27 tường quanh sàn, 28-31 bậc khán đài, 32 lối đi trên cao, 33 tường ngoài, 34 trụ áp tường.
 * Bốn cổng ở bốn hướng, tám tháp ở tám đỉnh, mỗi tháp mọc một vuốt đá cong vào trong.
 */
final class BanVe {
	/** Nửa bề rộng của phần chạm đất. */
	static final int R = 34;
	/** Mũ tháp chìa ra thêm một khối ở trên cao. */
	private static final int LE = R + 2;
	static final int SAN = 26;
	static final int THAP = -1, CAO = 44;
	static final int RONG = 2 * LE + 1;
	/** Ô để nguyên đất đá cũ, và ô phải trống. */
	static final short GIU = 0, TRONG = 1;
	/** Bậc cửa của mỗi cổng so với mặt sàn: 1 tới 6. */
	static final int BAC_IT = 1, BAC_NHIEU = 6;
	/** Tháp ở tám đỉnh. */
	private static final int[][] THAP_O = {{13, 31}, {31, 13}, {31, -13}, {13, -31}, {-13, -31}, {-31, -13}, {-31, 13}, {-13, 31}};
	private static final String[] HUONG = {"north", "east", "south", "west"};

	final List<String> bang = new ArrayList<>(List.of("", "minecraft:air"));
	private final java.util.Map<String, Short> so = new java.util.HashMap<>();
	final short[] o = new short[RONG * RONG * (CAO - THAP + 1)];
	/** Các ô song sắt của bốn cổng {x, y, z}: hạ xuống khi có trận, kéo lên khi xong. */
	final List<int[]> song = new ArrayList<>();
	private final int[] bac;

	/** bac: độ cao bậc cửa ngoài của cổng bắc, đông, nam, tây so với mặt sàn. */
	BanVe(int[] bac) {
		this.bac = new int[4];
		for (int i = 0; i < 4; i++) this.bac[i] = Math.clamp(bac[i], BAC_IT, BAC_NHIEU);
		so.put("minecraft:air", TRONG);
		ve();
	}

	/** Khoảng cách bát giác tới tâm. */
	static double cach(double x, double z) {
		double a = Math.abs(x), b = Math.abs(z);
		return Math.max(Math.max(a, b), (a + b) * Math.sqrt(0.5));
	}

	static int vong(int x, int z) {
		return (int) Math.round(cach(x, z));
	}

	private static int chiSo(int x, int y, int z) {
		return ((y - THAP) * RONG + z + LE) * RONG + x + LE;
	}

	static boolean trong(int x, int y, int z) {
		return Math.abs(x) <= LE && Math.abs(z) <= LE && y >= THAP && y <= CAO;
	}

	short lay(int x, int y, int z) {
		return trong(x, y, z) ? o[chiSo(x, y, z)] : GIU;
	}

	private void dat(int x, int y, int z, String ten) {
		if (!trong(x, y, z)) return;
		o[chiSo(x, y, z)] = ma(ten);
	}

	private short ma(String ten) {
		String t = "minecraft:" + ten;
		return so.computeIfAbsent(t, k -> {
			bang.add(k);
			return (short) (bang.size() - 1);
		});
	}

	/** Số giả ngẫu nhiên 0..99 cố định theo ô: dựng lại lần nào cũng ra đúng một hình. */
	private static int xuc(int x, int y, int z) {
		int h = x * 73428767 ^ y * 91227153 ^ z * 43828193;
		h = (h ^ h >>> 13) * 1274126177;
		return Math.floorMod(h ^ h >>> 16, 100);
	}

	private static String daTuong(int x, int y, int z) {
		int n = xuc(x, y, z);
		return n < 62 ? "deepslate_bricks" : n < 82 ? "cracked_deepslate_bricks" : n < 94 ? "deepslate_tiles" : "cobbled_deepslate";
	}

	private static String daThap(int x, int y, int z) {
		int n = xuc(x, y, z);
		return n < 60 ? "polished_blackstone_bricks" : n < 80 ? "cracked_polished_blackstone_bricks" : n < 92 ? "blackstone" : "polished_blackstone";
	}

	/** Vị trí dọc theo cạnh, 0 ở giữa cạnh. */
	private static double doc(int x, int z) {
		int a = Math.abs(x), b = Math.abs(z);
		return (a + b) * Math.sqrt(0.5) > Math.max(a, b) ? (a - b) * Math.sqrt(0.5) : a > b ? z : x;
	}

	private static boolean canhXeo(int x, int z) {
		int a = Math.abs(x), b = Math.abs(z);
		return (a + b) * Math.sqrt(0.5) > Math.max(a, b);
	}

	/** Hướng ra ngoài của một ô trên cạnh thẳng. */
	private static String raNgoai(int x, int z) {
		return Math.abs(x) > Math.abs(z) ? x > 0 ? "east" : "west" : z > 0 ? "south" : "north";
	}

	private void ve() {
		for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
			int v = vong(x, z);
			if (v > R) continue;
			int t = (int) Math.round(doc(x, z));
			if (v <= SAN) cotSan(x, z, v);
			else if (v == SAN + 1) cotVanh(x, z, t);
			else if (v <= 32) cotKhanDai(x, z, v, t);
			else if (v == 33) cotTuong(x, z, t);
			else cotTru(x, z, t);
		}
		for (int[] c : THAP_O) thap(c[0], c[1]);
		for (int i = 0; i < 8; i++) vuot(i);
		for (int i = 0; i < 4; i++) cong(i);
		for (int[] s : List.of(new int[] {1, 1}, new int[] {1, -1}, new int[] {-1, 1}, new int[] {-1, -1})) hocXeo(s[0], s[1]);
	}

	private void trongTu(int x, int tu, int z) {
		for (int y = tu; y <= CAO; y++) dat(x, y, z, "air");
	}

	// ---------- Sàn ----------
	private void cotSan(int x, int z, int v) {
		dat(x, -1, z, "deepslate");
		dat(x, 0, z, hoaVan(x, z, v));
		trongTu(x, 1, z);
	}

	/** Ấn chú khắc trên sàn: ba vòng, tám tia, ngôi sao tám cánh ở giữa. Toàn khối đầy nên mặt sàn phẳng tuyệt đối. */
	private static String hoaVan(int x, int z, int v) {
		double r = Math.hypot(x, z);
		double g = Math.atan2(z, x);
		if (r < 1.2) return "pearlescent_froglight";
		if (denSan(x, z)) return "pearlescent_froglight";
		if (v == SAN) return "polished_blackstone";
		if (Math.abs(r - 23) < 0.55 || Math.abs(r - 13) < 0.55) return "polished_blackstone_bricks";
		if (Math.abs(r - 14.2) < 0.55) return xuc(x, 0, z) < 30 ? "gilded_blackstone" : "polished_blackstone";
		// sao tám cánh: hai hình vuông lồng nhau
		double a = Math.max(Math.abs(x), Math.abs(z)), b = (Math.abs(x) + Math.abs(z)) * Math.sqrt(0.5);
		if (r < 13 && (Math.abs(a - 8) < 0.5 || Math.abs(b - 8) < 0.4)) return "crying_obsidian";
		if (r < 13 && a < 8 && b < 8) return r < 4 ? "amethyst_block" : xuc(x, 0, z) < 70 ? "obsidian" : "blackstone";
		// tia: nối vòng trong ra vòng ngoài theo tám hướng của tháp
		double k = Math.floorMod((int) Math.round(Math.toDegrees(g) * 100) + 2250, 4500) / 100.0;
		double lech = Math.min(k, 45 - k) * Math.PI / 180 * r;
		if (r > 14 && r < 23 && lech < 0.6) return "polished_blackstone";
		int n = xuc(x, 0, z);
		return n < 66 ? "deepslate_tiles" : n < 84 ? "cracked_deepslate_tiles" : "polished_deepslate";
	}

	private static boolean denSan(int x, int z) {
		int a = Math.max(Math.abs(x), Math.abs(z)), b = Math.min(Math.abs(x), Math.abs(z));
		return a == 18 && (b == 0 || b == 7) || a == 13 && b == 13 || a == 10 && b == 4;
	}

	// ---------- Tường quanh sàn, khán đài ----------
	private void cotVanh(int x, int z, int t) {
		boolean tru = Math.floorMod(t, 5) == 0;
		dat(x, -1, z, "deepslate");
		for (int y = 0; y <= 6; y++)
			dat(x, y, z, y == 6 ? "chiseled_polished_blackstone" : y == 0 ? "polished_blackstone" : tru ? "polished_blackstone_bricks" : daTuong(x, y, z));
		trongTu(x, 7, z);
		dat(x, 7, z, "polished_blackstone_brick_wall");
		if (tru) dat(x, 8, z, "soul_lantern");
	}

	private void cotKhanDai(int x, int z, int v, int t) {
		int cao = Math.min(10, 6 + v - 27);
		for (int y = -1; y < cao; y++) dat(x, y, z, "deepslate");
		boolean loi = Math.floorMod(t + 2, 8) == 2 && v < 32;
		String mat = v == 32 ? "polished_deepslate" : canhXeo(x, z) ? loi ? "polished_blackstone" : "deepslate_tiles"
			: (loi ? "polished_blackstone_stairs" : "deepslate_tile_stairs") + "[facing=" + raNgoai(x, z) + "]";
		dat(x, cao, z, mat);
		if (v == 32 && Math.floorMod(t, 6) == 0) dat(x, cao, z, "pearlescent_froglight");
		trongTu(x, cao + 1, z);
	}

	// ---------- Mặt ngoài ----------
	private void cotTuong(int x, int z, int t) {
		int m = Math.floorMod(t, 6);
		for (int y = -1; y <= 14; y++) dat(x, y, z, y == 14 || y == 10 ? "polished_blackstone" : daTuong(x, y, z));
		if (m == 3) for (int y = 12; y <= 13; y++) dat(x, y, z, "iron_bars");
		trongTu(x, 15, z);
		if (Math.floorMod(t, 4) < 2) {
			dat(x, 15, z, "polished_blackstone_bricks");
			dat(x, 16, z, "polished_blackstone_brick_slab[type=bottom]");
		}
	}

	private void cotTru(int x, int z, int t) {
		boolean tru = Math.floorMod(t, 6) == 0;
		int cao = tru ? 12 : 4;
		for (int y = -1; y <= cao; y++) dat(x, y, z, tru ? daThap(x, y, z) : "polished_blackstone_bricks");
		trongTu(x, cao + 1, z);
		if (tru && !canhXeo(x, z)) dat(x, cao + 1, z, "polished_blackstone_brick_stairs[facing=" + nguoc(raNgoai(x, z)) + "]");
		else dat(x, cao + 1, z, "polished_blackstone_brick_slab[type=bottom]");
	}

	private static String nguoc(String h) {
		return switch (h) {
			case "north" -> "south";
			case "south" -> "north";
			case "east" -> "west";
			default -> "east";
		};
	}

	// ---------- Tháp và vuốt ----------
	private void thap(int cx, int cz) {
		for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
			int m = Math.max(Math.abs(a), Math.abs(b)), n = Math.abs(a) + Math.abs(b);
			int x = cx + a, z = cz + b;
			if (m <= 2 && n <= 3) for (int y = -1; y <= 24; y++) {
				boolean dai = y == 11 || y == 20;
				boolean khe = n == 2 && m == 2 && (y >= 16 && y <= 18); // khe sáng ở giữa bốn mặt
				dat(x, y, z, khe ? y == 17 ? "pearlescent_froglight" : "amethyst_block" : dai ? "chiseled_polished_blackstone" : daThap(x, y, z));
			}
			if (m <= 3 && n <= 4) dat(x, 25, z, "polished_blackstone");
			if (m <= 3 && n <= 4 && (n >= 4 || m == 3)) dat(x, 26, z, "polished_blackstone_brick_wall");
			// mái nhọn
			for (int y = 26; y <= 34; y++) {
				double r = 2.6 * (1 - (y - 26) / 8.5);
				if (Math.hypot(a, b) <= r) dat(x, y, z, y > 32 ? "crying_obsidian" : xuc(x, y, z) < 75 ? "deepslate_tiles" : "cracked_deepslate_tiles");
			}
		}
	}

	/** Vuốt đá mọc từ tháp, cong vào trong trên đầu sàn đấu: đường cong bậc hai, thon dần, đầu vuốt là hắc diện thạch khóc. */
	private void vuot(int i) {
		double g = Math.PI / 8 + i * Math.PI / 4, c = Math.cos(g), s = Math.sin(g);
		for (int k = 0; k <= 160; k++) {
			double u = k / 160.0, w = 1 - u;
			double d = w * w * 32 + 2 * w * u * 33 + u * u * 15;
			double y = w * w * 17 + 2 * w * u * 37 + u * u * 41;
			double r = 1.75 - 1.2 * u;
			int bx = (int) Math.round(d * c), by = (int) Math.round(y), bz = (int) Math.round(d * s);
			for (int x = bx - 2; x <= bx + 2; x++) for (int z = bz - 2; z <= bz + 2; z++) for (int h = by - 2; h <= by + 2; h++) {
				if (Math.sqrt(sq(x - d * c) + sq(z - d * s) + sq(h - y)) > r) continue;
				if (cach(x, z) > R + 0.49 || lay(x, h, z) > TRONG) continue;
				dat(x, h, z, u > 0.86 ? "crying_obsidian" : xuc(x, h, z) < 55 ? "blackstone" : xuc(x, h, z) < 85 ? "polished_blackstone" : "obsidian");
			}
		}
	}

	private static double sq(double v) {
		return v * v;
	}

	// ---------- Cổng ----------
	/** Ô (r ra ngoài, t dọc cạnh) của cổng i đổi ra x, z. */
	private static int[] xz(int i, int r, int t) {
		return switch (i) {
			case 0 -> new int[] {t, -r};
			case 1 -> new int[] {r, t};
			case 2 -> new int[] {-t, r};
			default -> new int[] {-r, -t};
		};
	}

	private void datCong(int i, int r, int t, int y, String ten) {
		int[] c = xz(i, r, t);
		dat(c[0], y, c[1], ten);
	}

	/** Mặt lối đi trong cổng ở vòng r. */
	private int matLoi(int i, int r) {
		return (int) Math.round(bac[i] * (r - 27) / 7.0);
	}

	private void cong(int i) {
		// mặt cổng cao, chóp nhọn
		for (int r = 33; r <= 34; r++) for (int t = -6; t <= 6; t++) {
			int dinh = 21 - Math.abs(t);
			for (int y = -1; y <= dinh; y++) datCong(i, r, t, y, Math.abs(t) >= 5 || y == dinh ? "polished_blackstone" : daThap(r, y, t));
			for (int y = dinh + 1; y <= 24; y++) datCong(i, r, t, y, "air");
			if (r == 34) { // ấn chú trên cổng
				int n = Math.abs(t);
				for (int y = 11; y <= 17; y++) {
					int m = n + Math.abs(y - 14);
					if (m == 3) datCong(i, r, t, y, "crying_obsidian");
					else if (m < 3) datCong(i, r, t, y, m == 0 ? "pearlescent_froglight" : "amethyst_block");
				}
			}
		}
		// đường hầm từ ngoài vào sàn
		for (int r = 27; r <= R; r++) {
			int m = matLoi(i, r), truoc = r == 27 ? 0 : matLoi(i, r - 1);
			for (int t = -3; t <= 3; t++) {
				boolean khung = Math.abs(t) == 3;
				for (int y = -1; y < m; y++) datCong(i, r, t, y, "deepslate");
				datCong(i, r, t, m, !khung && m > truoc ? "polished_blackstone_brick_stairs[facing=" + HUONG[i] + "]" : "polished_blackstone_bricks");
				for (int y = m + 1; y <= m + 5; y++) {
					boolean vom = y == m + 5 || y == m + 4 && Math.abs(t) == 2;
					datCong(i, r, t, y, khung || vom ? r == 27 || r == R ? "polished_blackstone" : daThap(r, y, t) : "air");
				}
			}
			if (r == 30) for (int t : new int[] {-3, 3}) datCong(i, r, t, m + 3, "pearlescent_froglight");
		}
		for (int t : new int[] {-3, 3}) for (int y = matLoi(i, 27) + 1; y <= 5; y++) datCong(i, 27, t, y, "gilded_blackstone");
		// thang lên khán đài, ở hông phải lối vào
		int m = matLoi(i, 31);
		datCong(i, 31, 3, m + 1, "air");
		datCong(i, 31, 3, m + 2, "air");
		for (int y = m; y <= 10; y++) datCong(i, 31, 5, y, "polished_blackstone");
		datCong(i, 31, 4, m, "polished_blackstone");
		for (int y = m + 1; y <= 10; y++) datCong(i, 31, 4, y, "ladder[facing=" + HUONG[(i + 3) % 4] + "]");
		// song sắt ở miệng sàn
		for (int t = -2; t <= 2; t++) for (int y = 1; y <= 4; y++) {
			int[] c = xz(i, 27, t);
			if (lay(c[0], y, c[1]) == TRONG) song.add(new int[] {c[0], y, c[1]});
		}
	}

	/** Hốc song sắt ở bốn cạnh xéo, có ánh lửa hồn phía sau: chỉ để trang trí. */
	private void hocXeo(int sx, int sz) {
		for (int x = 0; x <= R; x++) for (int z = 0; z <= R; z++) {
			int v = vong(x, z), t = (int) Math.round(doc(x, z));
			if (!canhXeo(x, z) || Math.abs(t) > 2 || v < 27 || v > 28) continue;
			for (int y = 1; y <= 4; y++) {
				if (y == 4 && Math.abs(t) == 2) continue;
				dat(x * sx, y, z * sz, v == 27 ? "iron_bars" : y == 1 && t == 0 ? "pearlescent_froglight" : "crying_obsidian");
			}
		}
	}

	/** Chỗ đứng của người vào trận và người hồi sinh: tám điểm quanh sàn {x, z}, chân đặt ở y = 1. */
	static int[][] choDung() {
		return new int[][] {{20, 8}, {8, 20}, {-8, 20}, {-20, 8}, {-20, -8}, {-8, -20}, {8, -20}, {20, -8}};
	}
}
