package quantri;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.minecraft.world.level.ChunkPos;

/**
 * Sổ công trình của một chiều, chia theo vùng vuông 2048 khối, lưu ở world/quantri/congtrinh/<chiều>.json. Chỉ luồng bản đồ ghi, luồng nào cũng đọc được.
 * Mỗi vùng nhớ đã xét những bộ công trình nào. Khoá bộ mang theo dấu nội dung nên bản mới thêm hay đổi bộ thì vùng cũ tự thành "thiếu loại".
 */
final class SoCongTrinh {
	static final int CANH = 2048, CHUNK = CANH >> 4;
	/** Số ô nguyên cho một công trình trong Vung.d: mã * 2 + (chunk thật đã xác nhận ? 1 : 0), bộ, x, z. */
	static final int O = 4;

	/** boDaXet xếp tăng dần; congKhai = số chunk đã công bố là "đã tới" ở lần đối chiếu gần nhất. Không sửa tại chỗ. */
	record Vung(int[] boDaXet, int[] d, int congKhai) {}

	interface Nhan {
		void nhan(String id, int x, int z, boolean that);
	}

	final Path file;
	private final long seed;
	private final Map<Long, Vung> vung = new ConcurrentHashMap<>();
	private final Bang bo = new Bang(), ct = new Bang();
	/** Bộ đang có trong trò chơi, xếp tăng dần; null khi chưa đọc xong registry. */
	private volatile int[] hienTai;
	private volatile BitSet conDung = new BitSet();
	private final AtomicInteger ban = new AtomicInteger();
	private volatile int daLuu;
	/** Nơi có boss, để đếm sẵn: trang hỏi số đếm ở luồng chính nên không được duyệt lại cả sổ. */
	private final Predicate<String> laBoss;
	private volatile int soCt, soBoss;

	/** Chuỗi <-> số, chỉ thêm. */
	private static final class Bang {
		final List<String> ten = new CopyOnWriteArrayList<>();
		final Map<String, Integer> so = new ConcurrentHashMap<>();

		synchronized int so(String s) {
			Integer i = so.get(s);
			if (i != null) return i;
			ten.add(s);
			so.put(s, ten.size() - 1);
			return ten.size() - 1;
		}
	}

	SoCongTrinh(Path file, long seed, Predicate<String> laBoss) {
		this.file = file;
		this.seed = seed;
		this.laBoss = laBoss;
	}

	static long khoa(int vx, int vz) {
		return ChunkPos.pack(vx, vz);
	}

	/** Toạ độ khối -> chỉ số vùng. */
	static int vungCua(int khoi) {
		return Math.floorDiv(khoi, CANH);
	}

	int[] soBo(List<String> khoaBo) {
		return khoaBo.stream().mapToInt(bo::so).toArray();
	}

	int soCt(String id) {
		return ct.so(id);
	}

	/** Báo những bộ đang có trong trò chơi (khoá kèm dấu nội dung). */
	void datHienTai(List<String> khoaBo) {
		int[] m = Arrays.stream(soBo(khoaBo)).sorted().distinct().toArray();
		BitSet b = new BitSet();
		for (int i : m) b.set(i);
		conDung = b;
		int[] t = new int[2];
		vung.values().forEach(v -> dem(v, t, 1));
		soCt = t[0];
		soBoss = t[1];
		hienTai = m;
		ban.incrementAndGet();
	}

	private void dem(Vung v, int[] t, int dau) {
		if (v != null) for (int i = 0; i < v.d.length; i += O) if (conDung.get(v.d[i + 1])) {
			t[0] += dau;
			if (laBoss.test(ct.ten.get(v.d[i] >> 1))) t[1] += dau;
		}
	}

	int soCt() {
		return soCt;
	}

	int soBoss() {
		return soBoss;
	}

	int[] hienTai() {
		return hienTai;
	}

	Vung vung(long k) {
		return vung.get(k);
	}

	int soVung() {
		return vung.size();
	}

	List<Long> cacVung() {
		return new ArrayList<>(vung.keySet());
	}

	int ban() {
		return ban.get();
	}

	/** Bộ còn phải xét ở vùng này; rỗng = đủ. */
	int[] thieu(long k) {
		int[] h = hienTai;
		if (h == null) return new int[0];
		Vung v = vung.get(k);
		if (v == null) return h;
		if (v.boDaXet == h || Arrays.equals(v.boDaXet, h)) return new int[0];
		return Arrays.stream(h).filter(i -> Arrays.binarySearch(v.boDaXet, i) < 0).toArray();
	}

	/** Trang hỏi mỗi vài giây ở luồng chính: đếm một lần cho mỗi số bản. */
	private record Dem(int ban, int so) {}

	private volatile Dem demThieu, demVong;

	/** Số vùng đã có trong sổ nhưng còn thiếu bộ. */
	int soThieu() {
		int b = ban.get();
		Dem d = demThieu;
		if (d != null && d.ban == b) return d.so;
		int[] h = hienTai;
		int n = 0;
		if (h != null) {
			Map<int[], Boolean> da = new IdentityHashMap<>(); // phần lớn vùng dùng chung một danh sách bộ
			for (Vung v : vung.values()) if (da.computeIfAbsent(v.boDaXet, x -> Arrays.stream(h).anyMatch(i -> Arrays.binarySearch(x, i) < 0))) n++;
		}
		demThieu = new Dem(b, n);
		return n;
	}

	boolean can(long k) {
		return thieu(k).length > 0;
	}

	/** Công trình của vùng, bỏ những cái thuộc bộ không còn trong trò chơi. */
	List<int[]> dong(long k) {
		Vung v = vung.get(k);
		List<int[]> ra = new ArrayList<>();
		if (v != null) for (int i = 0; i < v.d.length; i += O) if (conDung.get(v.d[i + 1])) ra.add(Arrays.copyOfRange(v.d, i, i + O));
		return ra;
	}

	void ghi(long k, int[] boDaXet, List<int[]> dong, int congKhai) {
		int[] d = new int[dong.size() * O];
		for (int i = 0; i < dong.size(); i++) System.arraycopy(dong.get(i), 0, d, i * O, O);
		Vung moi = new Vung(boDaXet, d, congKhai);
		int[] t = {soCt, soBoss};
		dem(vung.put(k, moi), t, -1);
		dem(moi, t, 1);
		soCt = t[0];
		soBoss = t[1];
		ban.incrementAndGet();
	}

	void duyet(long k, Nhan n) {
		Vung v = vung.get(k);
		if (v == null) return;
		BitSet con = conDung;
		for (int i = 0; i < v.d.length; i += O) if (con.get(v.d[i + 1])) n.nhan(ct.ten.get(v.d[i] >> 1), v.d[i + 2], v.d[i + 3], (v.d[i] & 1) == 1);
	}

	/** Vùng còn phải xét trong hình vuông bán kính bk vùng quanh (tx, tz), gần (gx, gz) trước, tối đa toiDa vùng. */
	List<Long> chon(int tx, int tz, int bk, int gx, int gz, int toiDa) {
		List<int[]> ds = new ArrayList<>();
		for (int a = tx - bk; a <= tx + bk; a++) for (int b = tz - bk; b <= tz + bk; b++) if (can(khoa(a, b))) ds.add(new int[] {a, b});
		ds.sort(java.util.Comparator.comparingLong(v -> (long) (v[0] - gx) * (v[0] - gx) + (long) (v[1] - gz) * (v[1] - gz)));
		return ds.stream().limit(toiDa).map(v -> khoa(v[0], v[1])).toList();
	}

	/** Số vòng vùng liền nhau đã đủ quanh tâm: 0 = chưa có gì, 1 = riêng vùng tâm, 2 = thêm một vòng... Mỗi sổ chỉ hỏi với một tâm nên nhớ theo số bản. */
	int vongDu(int tx, int tz) {
		int b = ban.get();
		Dem d = demVong;
		if (d == null || d.ban != b) demVong = d = new Dem(b, demVong(tx, tz));
		return d.so;
	}

	private int demVong(int tx, int tz) {
		if (hienTai == null || hienTai.length == 0) return 0; // chưa đọc xong, hoặc chiều không có công trình nào
		for (int k = 0;; k++) {
			for (int a = -k; a <= k; a++) {
				if (can(khoa(tx + a, tz - k)) || can(khoa(tx + a, tz + k)) || can(khoa(tx - k, tz + a)) || can(khoa(tx + k, tz + a))) return k;
			}
		}
	}

	// ---------- Tệp ----------
	boolean canLuu() {
		return ban.get() != daLuu;
	}

	synchronized void luu() {
		int b = ban.get();
		if (b == daLuu) return;
		try {
			Files.createDirectories(file.getParent());
			Path tam = file.resolveSibling(file.getFileName() + ".tmp");
			try (var w = new JsonWriter(Files.newBufferedWriter(tam))) {
				var chup = new LinkedHashMap<>(vung);
				// phần lớn vùng xét cùng một danh sách bộ: chép danh sách một lần, vùng chỉ ghi số thứ tự
				Map<String, Integer> nhom = new LinkedHashMap<>();
				List<int[]> dsNhom = new ArrayList<>();
				chup.values().forEach(v -> nhom.computeIfAbsent(Arrays.toString(v.boDaXet), x -> {
					dsNhom.add(v.boDaXet);
					return dsNhom.size() - 1;
				}));
				w.beginObject().name("v").value(1).name("seed").value(Long.toString(seed));
				w.name("bo").beginArray();
				for (String s : bo.ten) w.value(s);
				w.endArray().name("ct").beginArray();
				for (String s : ct.ten) w.value(s);
				w.endArray().name("nhom").beginArray();
				for (int[] n : dsNhom) mang(w, n);
				w.endArray().name("vung").beginArray();
				for (var e : chup.entrySet()) {
					Vung v = e.getValue();
					w.beginArray().value(e.getKey().longValue()).value(nhom.get(Arrays.toString(v.boDaXet))).value(v.congKhai);
					mang(w, v.d);
					w.endArray();
				}
				w.endArray().endObject();
			}
			Files.move(tam, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			daLuu = b;
		} catch (IOException e) {
			Bridge.LOG.error("[NapThem] khong luu duoc {}", file, e);
		}
	}

	private static void mang(JsonWriter w, int[] a) throws IOException {
		w.beginArray();
		for (int i : a) w.value(i);
		w.endArray();
	}

	/** Tệp hỏng, khác hạt giống thì bắt đầu sổ trống: mọi thứ trong sổ đều tính lại được. */
	void doc() {
		if (!Files.exists(file)) return;
		try (var r = new JsonReader(Files.newBufferedReader(file))) {
			String hat = null;
			List<String> b = new ArrayList<>(), c = new ArrayList<>();
			List<int[]> nhom = new ArrayList<>();
			Map<Long, Vung> m = new HashMap<>();
			r.beginObject();
			while (r.hasNext()) {
				switch (r.nextName()) {
					case "seed" -> hat = r.nextString();
					case "bo" -> chuoi(r, b);
					case "ct" -> chuoi(r, c);
					case "nhom" -> {
						r.beginArray();
						while (r.hasNext()) nhom.add(mang(r));
						r.endArray();
					}
					case "vung" -> {
						r.beginArray();
						while (r.hasNext()) {
							r.beginArray();
							long k = r.nextLong();
							int n = r.nextInt(), ck = r.nextInt();
							int[] d = mang(r);
							r.endArray();
							if (d.length % O != 0) throw new IOException("vung le o");
							for (int i = 0; i < d.length; i += O) if (d[i] < 0 || d[i] >> 1 >= c.size() || d[i + 1] < 0 || d[i + 1] >= b.size()) throw new IOException("chi so sai");
							m.put(k, new Vung(nhom.get(n), d, ck));
						}
						r.endArray();
					}
					default -> r.skipValue();
				}
			}
			r.endObject();
			if (!Long.toString(seed).equals(hat)) {
				Bridge.LOG.warn("[NapThem] {} cua hat giong khac, bo qua", file);
				return;
			}
			b.forEach(bo::so);
			c.forEach(ct::so);
			vung.putAll(m);
			daLuu = ban.incrementAndGet();
		} catch (Exception e) {
			Bridge.LOG.error("[NapThem] {} hong, bat dau so trong", file, e);
		}
	}

	private static void chuoi(JsonReader r, List<String> ra) throws IOException {
		r.beginArray();
		while (r.hasNext()) ra.add(r.nextString());
		r.endArray();
	}

	private static int[] mang(JsonReader r) throws IOException {
		int[] a = new int[64];
		int n = 0;
		r.beginArray();
		while (r.hasNext()) {
			if (n == a.length) a = Arrays.copyOf(a, n * 2);
			a[n++] = r.nextInt();
		}
		r.endArray();
		return Arrays.copyOf(a, n);
	}
}
