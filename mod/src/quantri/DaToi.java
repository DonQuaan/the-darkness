package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.regex.Pattern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.ChunkScanAccess;

/**
 * Vùng người chơi đã tới, mỗi chunk một bit, lưu ở world/quantri/datoi.json. Bản đồ công khai chỉ trả những gì nằm trong đây.
 * Không suy từ tệp vùng vì thế giới được sinh trước (Chunky) rộng hơn nhiều chỗ đã đi. Phần chơi trước khi có sổ lấy lại từ InhabitedTime của chunk.
 * Ghi được từ nhiều luồng.
 * Bản công khai không đọc sổ sống: vùng "đã tới" nở theo bước chân nên hỏi liên tục là dõi được người chơi. Nó đọc ảnh chụp cũ, đổi mỗi TRE_MS.
 */
final class DaToi {
	/** Chunk quanh người chơi được tính là đã tới; tầm nhìn server nhỏ hơn thì theo tầm nhìn, kẻo lộ vành chưa ai thấy. */
	private static final int BAN_KINH = 8;
	/** Ảnh công bố là ảnh chụp ở lượt trước, nên dữ liệu công khai luôn cũ từ một đến hai lần chừng này (30-60 phút). */
	private static final long TRE_MS = 30 * 60_000;
	private static final Pattern TEN_VUNG = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");

	private final Map<String, Map<Long, AtomicLongArray>> so = new ConcurrentHashMap<>();
	private final Path file;
	private volatile boolean doi;
	/** Đã lấy xong lịch sử cũ. */
	private volatile boolean daNapCu;
	/** Ảnh đang công bố và ảnh chờ lượt sau; chỉ thay cả bảng, không sửa tại chỗ. */
	private volatile Map<String, Map<Long, long[]>> cong = Map.of(), cho = Map.of();
	private volatile long lucCho;

	DaToi(Path file) {
		this.file = file;
		if (!Files.exists(file)) return;
		try {
			JsonObject goc = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			mo(goc.getAsJsonObject("chieu")).forEach((c, m) -> m.forEach((k, a) -> so.computeIfAbsent(c, x -> new ConcurrentHashMap<>()).put(k, new AtomicLongArray(a))));
			if (goc.has("lucCho")) {
				cong = mo(goc.getAsJsonObject("cong"));
				cho = mo(goc.getAsJsonObject("cho"));
				lucCho = goc.get("lucCho").getAsLong();
			}
			daNapCu = goc.get("daNapCu").getAsBoolean();
		} catch (Exception e) {
			// sổ hỏng thì dựng lại từ InhabitedTime
			Bridge.LOG.error("[DaToi] {} hong, dung lai", file, e);
			so.clear();
		}
	}

	boolean co(String chieu, int cx, int cz) {
		var m = so.get(chieu);
		var a = m == null ? null : m.get(ChunkPos.pack(cx >> 5, cz >> 5));
		int i = (cz & 31) << 5 | cx & 31;
		return a != null && (a.get(i >> 6) & 1L << i) != 0;
	}

	/** Như co nhưng theo ảnh đang công bố. */
	boolean coCong(String chieu, int cx, int cz) {
		var m = cong.get(chieu);
		var a = m == null ? null : m.get(ChunkPos.pack(cx >> 5, cz >> 5));
		int i = (cz & 31) << 5 | cx & 31;
		return a != null && (a[i >> 6] & 1L << i) != 0;
	}

	/** Số chunk trong hình vuông n x n ô 32 chunk (góc rx, rz) có trong ảnh đang công bố. */
	int demCong(String chieu, int rx, int rz, int n) {
		var m = cong.get(chieu);
		int t = 0;
		if (m != null) for (int a = 0; a < n * n; a++) {
			long[] v = m.get(ChunkPos.pack(rx + a % n, rz + a / n));
			if (v != null) for (long x : v) t += Long.bitCount(x);
		}
		return t;
	}

	/** Cho bộ tự kiểm: nhớ ảnh đang công bố, chạy kết quả trả về là đặt lại như cũ. */
	Runnable giuAnh() {
		var c = cong;
		var h = cho;
		long l = lucCho;
		return () -> {
			cong = c;
			cho = h;
			lucCho = l;
			doi = true;
		};
	}

	/** Tới hạn thì công bố ảnh của lượt trước và chụp ảnh mới; trả true khi vừa đổi. */
	boolean xoay(long gio) {
		if (!daNapCu || gio - lucCho < TRE_MS) return false;
		var moi = chup();
		cong = lucCho == 0 ? moi : cho; // lượt đầu của thế giới: chưa có ảnh trước để so, công bố luôn lịch sử cũ
		cho = moi;
		lucCho = gio;
		doi = true;
		return true;
	}

	private Map<String, Map<Long, long[]>> chup() {
		Map<String, Map<Long, long[]>> ra = new HashMap<>();
		so.forEach((c, m) -> {
			Map<Long, long[]> o = new HashMap<>();
			m.forEach((k, a) -> {
				long[] b = new long[16];
				for (int i = 0; i < 16; i++) b[i] = a.get(i);
				o.put(k, b);
			});
			ra.put(c, o);
		});
		return ra;
	}

	void danh(String chieu, int cx, int cz) {
		var a = so.computeIfAbsent(chieu, k -> new ConcurrentHashMap<>()).computeIfAbsent(ChunkPos.pack(cx >> 5, cz >> 5), k -> new AtomicLongArray(16));
		int i = (cz & 31) << 5 | cx & 31;
		long bit = 1L << i;
		if ((a.getAndAccumulate(i >> 6, bit, (x, y) -> x | y) & bit) == 0) doi = true;
	}

	/** Đánh dấu hình tròn quanh chỗ người chơi đứng. */
	void quanh(String chieu, int cx, int cz, int tamNhin) {
		int r = Math.min(BAN_KINH, tamNhin);
		for (int a = -r; a <= r; a++) {
			for (int b = -r; b <= r; b++) if (a * a + b * b <= r * r) danh(chieu, cx + a, cz + b);
		}
	}

	synchronized void luu() {
		if (!doi) return;
		doi = false;
		JsonObject goc = new JsonObject();
		goc.addProperty("daNapCu", daNapCu);
		goc.add("chieu", goi(chup()));
		goc.addProperty("lucCho", lucCho);
		goc.add("cong", goi(cong));
		goc.add("cho", goi(cho));
		if (!ghiAnToan(file, goc.toString())) doi = true;
	}

	private static JsonObject goi(Map<String, Map<Long, long[]>> bang) {
		JsonObject chieu = new JsonObject();
		bang.forEach((c, m) -> {
			JsonObject o = new JsonObject();
			m.forEach((k, a) -> {
				var bit = java.nio.ByteBuffer.allocate(128);
				for (long v : a) bit.putLong(v);
				o.addProperty(Long.toString(k), Base64.getEncoder().encodeToString(bit.array()));
			});
			chieu.add(c, o);
		});
		return chieu;
	}

	private static Map<String, Map<Long, long[]>> mo(JsonObject chieu) {
		Map<String, Map<Long, long[]>> ra = new HashMap<>();
		for (var c : chieu.entrySet()) {
			Map<Long, long[]> m = new HashMap<>();
			for (var v : c.getValue().getAsJsonObject().entrySet()) {
				var bit = java.nio.ByteBuffer.wrap(Base64.getDecoder().decode(v.getValue().getAsString()));
				long[] a = new long[16];
				for (int i = 0; i < 16; i++) a[i] = bit.getLong();
				m.put(Long.parseLong(v.getKey()), a);
			}
			ra.put(c.getKey(), m);
		}
		return ra;
	}

	/** Ghi qua tệp tạm rồi đổi tên một phát, mất điện giữa chừng vẫn còn bản cũ nguyên. */
	static boolean ghiAnToan(Path file, String chu) {
		try {
			Files.createDirectories(file.getParent());
			Path tam = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tam, chu);
			Files.move(tam, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			return true;
		} catch (IOException e) {
			Bridge.LOG.error("[BanDo] khong luu duoc {}", file, e);
			return false;
		}
	}

	// ---------- Lịch sử trước khi có sổ ----------
	private record Vung(String chieu, ChunkScanAccess doc, int x, int z) {}

	private final ArrayDeque<Vung> conNap = new ArrayDeque<>();
	private int viTri;

	/** Gọi trên luồng chính lúc mở: xếp các tệp vùng của một chiều vào hàng chờ đọc. */
	void xepNapCu(String chieu, Path thuMucVung, ChunkScanAccess doc) {
		if (daNapCu || !Files.isDirectory(thuMucVung)) return;
		try (var ds = Files.list(thuMucVung)) {
			ds.forEach(p -> {
				var m = TEN_VUNG.matcher(p.getFileName().toString());
				if (m.matches()) conNap.add(new Vung(chieu, doc, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))));
			});
		} catch (IOException e) {
			Bridge.LOG.error("[DaToi] khong liet ke duoc {}", thuMucVung, e);
		}
	}

	/** Đọc một đoạn ngắn (khoảng 50 ms) trên luồng bản đồ; trả true khi còn việc. */
	boolean napCu() {
		if (daNapCu) return false;
		long han = System.nanoTime() + 50_000_000L;
		while (!conNap.isEmpty() && System.nanoTime() < han) {
			Vung v = conNap.peek();
			int cx = v.x * 32 + (viTri & 31), cz = v.z * 32 + (viTri >> 5);
			if (!co(v.chieu, cx, cz) && coNguoiO(v.doc, cx, cz)) danh(v.chieu, cx, cz);
			if (++viTri == 1024) {
				viTri = 0;
				conNap.poll();
			}
		}
		if (!conNap.isEmpty()) return true;
		daNapCu = true;
		doi = true;
		luu();
		int vung = so.values().stream().mapToInt(Map::size).sum();
		Bridge.LOG.info("[DaToi] da lay lich su cu, {} vung co dau chan", vung);
		return false;
	}

	private static boolean coNguoiO(ChunkScanAccess doc, int cx, int cz) {
		try {
			var thu = new CollectFields(new FieldSelector(LongTag.TYPE, "InhabitedTime"));
			doc.scanChunk(new ChunkPos(cx, cz), thu).get(20, TimeUnit.SECONDS);
			return thu.getResult() instanceof CompoundTag t && t.getLongOr("InhabitedTime", 0) > 0;
		} catch (InterruptedException e) {
			throw new java.util.concurrent.CancellationException();
		} catch (Exception e) {
			return false;
		}
	}
}
