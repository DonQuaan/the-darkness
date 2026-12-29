package dqmay;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;

/** Mẫu máy đóng trong jar: data/dqmay/may/<ten>.nbt + .json. */
record Mau(String ten, JsonObject tt, Khoi khoi) {
	private static JsonObject thongTin;

	private static Path thuMuc() {
		return FabricLoader.getInstance().getModContainer("dqmay").orElseThrow().findPath("data/dqmay/may").orElse(null);
	}

	/** Mẫu giả chỉ có trên server thử, bộ tự kiểm dựng bằng mã nên không nằm trong bản phát hành. */
	private static final Map<String, Mau> GIA = new LinkedHashMap<>();

	static void gia(Mau m) {
		GIA.put(m.ten, m);
		thongTin = null;
	}

	static List<String> ds() {
		return Stream.concat(trongJar().stream(), GIA.keySet().stream()).toList();
	}

	private static List<String> trongJar() {
		Path d = thuMuc();
		if (d == null) return List.of();
		try (var s = Files.list(d)) {
			return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".nbt")).map(n -> n.substring(0, n.length() - 4)).sorted().toList();
		} catch (IOException e) {
			DqMay.LOG.error("[May] khong liet ke duoc mau", e);
			return List.of();
		}
	}

	static Mau doc(MinecraftServer s, String ten) throws IOException {
		if (GIA.containsKey(ten)) return GIA.get(ten);
		if (!trongJar().contains(ten)) throw new IOException("khong co mau '" + ten + "'");
		Path d = thuMuc();
		JsonObject tt = JsonParser.parseString(Files.readString(d.resolve(ten + ".json"))).getAsJsonObject();
		try (InputStream in = Files.newInputStream(d.resolve(ten + ".nbt"))) {
			return new Mau(ten, tt, Khoi.mau(s, NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap())));
		}
	}

	/** Cần gạt: "canGat" (tên cũ "congTac"); khai null hoặc bỏ trống là máy không có cần gạt. */
	BlockPos congTac(BlockPos goc) {
		int[] a = so(tt.has("canGat") ? "canGat" : "congTac", 3);
		return a == null ? null : goc.offset(a[0], a[1], a[2]);
	}

	/** Chỗ đứng: "cho" (tên cũ "choDung"), toạ độ thật; null nếu không khai. */
	int[] cho(BlockPos goc) {
		int[] a = so(tt.has("cho") ? "cho" : "choDung", 3);
		return a == null ? null : new int[] {goc.getX() + a[0], goc.getY() + a[1], goc.getZ() + a[2]};
	}

	/** Hộp bảo vệ phụ "hop2": [x1,y1,z1,x2,y2,z2] tính từ gốc máy (được âm, được nằm ngoài máy), toạ độ thật đã xếp nhỏ trước. */
	int[] hop2(BlockPos goc) {
		int[] a = so("hop2", 6);
		if (a == null) return null;
		int[] g = {goc.getX(), goc.getY(), goc.getZ()}, r = new int[6];
		for (int i = 0; i < 3; i++) {
			r[i] = g[i] + Math.min(a[i], a[i + 3]);
			r[i + 3] = g[i] + Math.max(a[i], a[i + 3]);
		}
		return r;
	}

	/** Chân cột dịch chuyển "cot", toạ độ thật; null nếu không khai. */
	int[] cot(BlockPos goc) {
		int[] a = so("cot", 3);
		return a == null ? null : new int[] {goc.getX() + a[0], goc.getY() + a[1], goc.getZ() + a[2]};
	}

	/** "slimeChunk": góc (x, z tính từ gốc máy) của từng chunk phải là slime chunk; null nếu máy không cần. */
	int[][] slimeChunk() {
		if (!tt.has("slimeChunk")) return null;
		return tt.getAsJsonArray("slimeChunk").asList().stream().map(e -> new int[] {e.getAsJsonArray().get(0).getAsInt(), e.getAsJsonArray().get(1).getAsInt()}).toArray(int[][]::new);
	}

	/** "yGoc": cao độ duy nhất máy chạy được (chỉ máy có slimeChunk). */
	int yGoc() {
		return tt.get("yGoc").getAsInt();
	}

	List<String> lenhSauDan() {
		return tt.has("lenhSauDan") ? tt.getAsJsonArray("lenhSauDan").asList().stream().map(e -> e.getAsString()).toList() : List.of();
	}

	/** Loài duy nhất được sinh tự nhiên quanh máy lúc chạy ("chiSinh"), null = không chặn gì. */
	static String chiSinh(String ten) {
		return thongTin().get(ten) instanceof JsonObject o && o.has("chiSinh") ? o.get("chiSinh").getAsString() : null;
	}

	/** Máy sống nhờ quái sinh tự nhiên ("canQuai", hoặc có "chiSinh"). */
	static boolean canQuai(String ten) {
		return thongTin().get(ten) instanceof JsonObject o && (o.has("canQuai") && o.get("canQuai").getAsBoolean() || o.has("chiSinh"));
	}

	/** Máy có lồng quái chạy cả khi không ai đứng gần ("chayXa"). */
	static boolean chayXa(String ten) {
		return thongTin().get(ten) instanceof JsonObject o && o.has("chayXa") && o.get("chayXa").getAsBoolean();
	}

	/** Phần "xuong" (xem Xuong), null nếu máy chạy bằng đá đỏ. */
	static JsonObject xuong(String ten) {
		return thongTin().get(ten) instanceof JsonObject o && o.has("xuong") ? o.getAsJsonObject("xuong") : null;
	}

	/** Ba dòng biển "bien"; null nếu không khai. */
	String[] bien() {
		if (!tt.has("bien") || tt.get("bien").isJsonNull()) return null;
		return tt.getAsJsonArray("bien").asList().stream().map(e -> e.getAsString()).toArray(String[]::new);
	}

	/** Mảng số nguyên dài n; khai sai thì báo lỗi ngay lúc đặt, không đặt máy thiếu bảo vệ. */
	private int[] so(String khoa, int n) {
		if (!tt.has(khoa) || tt.get(khoa).isJsonNull()) return null;
		JsonArray a = tt.getAsJsonArray(khoa);
		if (a.size() != n) throw new IllegalArgumentException(ten + ".json: '" + khoa + "' can " + n + " so");
		int[] r = new int[n];
		for (int i = 0; i < n; i++) r[i] = a.get(i).getAsInt();
		return r;
	}

	/** <ten>.json của mọi mẫu; jar không đổi lúc chạy nên chỉ đọc một lần. */
	static JsonObject thongTin() {
		if (thongTin == null) {
			JsonObject o = new JsonObject();
			Path d = thuMuc();
			GIA.forEach((t, m) -> o.add(t, m.tt));
			for (String t : trongJar()) try {
				o.add(t, JsonParser.parseString(Files.readString(d.resolve(t + ".json"))));
			} catch (Exception e) {
				DqMay.LOG.error("[May] khong doc duoc {}.json", t, e);
			}
			thongTin = o;
		}
		return thongTin;
	}

	/** Tên cho người chơi đọc: "tenHien" trong json, không có thì tên mẫu. */
	static String tenHien(String ten) {
		return thongTin().get(ten) instanceof JsonObject o && o.has("tenHien") ? o.get("tenHien").getAsString() : ten;
	}

	double msptThem() {
		return tt.has("msptThem") ? tt.get("msptThem").getAsDouble() : 0;
	}
}
