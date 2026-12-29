package quantri;

import dqchung.SuatTai;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cổng HTTP nội bộ (chỉ Worker gọi được, có khóa riêng mỗi lần bật) cho trang quản trị. */
public final class Bridge implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("QuanTri");
	private static final int PORT = 8081;
	private static final int LOG_CHUNK = 128 * 1024;
	private static final Path LOG_FILE = Path.of("logs/latest.log");
	private static final Gson GSON = new Gson();
	private static final Gson GSON_NULL = new com.google.gson.GsonBuilder().serializeNulls().create();

	/** Câu trả lời cần giữ các trường null (hợp đồng với trang quản trị ghi rõ "|null"). */
	private record CoNull(Object o) {}

	private MinecraftServer server;
	private HttpServer http;
	private BanDo banDo;
	private Members members;
	private byte[] token;
	/** Hàm xử lý theo đường, cho bộ tự kiểm gọi đúng đường của trang mà không mở kết nối. */
	private final java.util.Map<String, Handler> duong = new java.util.concurrent.ConcurrentHashMap<>();

	interface Handler {
		Object handle(JsonObject body) throws Exception;
	}

	@Override
	public void onInitializeServer() {
		NoiLai.dangKy();
		KhoaTen.dangKy(); // trước mọi lối thoát sớm: thiếu BRIDGE_TOKEN vẫn phải khoá
		String t = System.getenv("BRIDGE_TOKEN");
		if (t == null || t.length() < 16) {
			LOG.warn("Thieu BRIDGE_TOKEN, khong mo cong quan tri");
			return;
		}
		token = t.getBytes(StandardCharsets.UTF_8);
		ServerLifecycleEvents.SERVER_STARTED.register(this::open);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (http != null) http.stop(0);
			if (banDo != null) banDo.dong();
			if (members != null) members.closeAll();
		});
		CleanChat.configure(System.getenv("CHAT_SHOW"));
		ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
			members.joined(h.player);
			if (CleanChat.isOn("client")) CleanChat.tellClient(h.player);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> members.left(h.player));
	}

	private void open(MinecraftServer s) {
		server = s;
		members = new Members(s);
		var rules = s.getGameRules();
		rules.set(GameRules.KEEP_INVENTORY, !"false".equals(System.getenv("KEEP_INVENTORY")), s);
		// để nhật ký ở trang quản trị vẫn đủ và BuildPrint đọc được trả lời lệnh; khung chat đã có CleanChat lo
		rules.set(GameRules.SHOW_DEATH_MESSAGES, true, s);
		rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, true, s);
		rules.set(GameRules.SEND_COMMAND_FEEDBACK, true, s);
		try {
			http = HttpServer.create(new InetSocketAddress(PORT), 0);
		} catch (IOException e) {
			LOG.error("Khong mo duoc cong quan tri", e);
			return;
		}
		http.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		CommandDesk desk = new CommandDesk(s);
		route("/check", b -> onServer(() -> desk.check(str(b, "cmd"), b.has("cursor") ? b.get("cursor").getAsInt() : -1)));
		route("/run", b -> onServer(() -> desk.run(str(b, "cmd"), b.has("silent") && b.get("silent").getAsBoolean())));
		Backup backup = new Backup(s);
		route("/backup/prepare", b -> {
			var stored = new java.util.HashSet<String>();
			if (b.has("stored")) b.getAsJsonArray("stored").forEach(e -> stored.add(e.getAsString()));
			return backup.prepare(str(b, "id"), stored);
		});
		route("/backup/commit", b -> backup.commit(str(b, "id"), b.has("ok") && b.get("ok").getAsBoolean()));
		route("/backup/file", b -> backup.file(str(b, "what")));
		KhoDo kho = new KhoDo(s);
		banDo = new BanDo(s);
		TuKiemNapThem.mo(banDo, duong);
		route("/kho", b -> new CoNull(onServer(io(() -> kho.xem(kho.mo(str(b, "id")))))));
		route("/kho/chuyen", b -> onServer(io(() -> {
			java.util.List<String> o = null;
			if (b.has("o") && !b.get("o").isJsonNull()) o = b.getAsJsonArray("o").asList().stream().map(x -> x.getAsString()).toList();
			return kho.chuyen(str(b, "tu"), str(b, "den"), o, b.has("xp") && b.get("xp").getAsBoolean());
		})));
		route("/kho/banluu", b -> onServer(io(kho::banLuu)));
		route("/kho/hoantac", b -> onServer(io(() -> kho.hoanTac(str(b, "id")))));
		route("/dotkich", b -> new CoNull(onServer(() -> DotKich.chay(s, b.has("viec") ? str(b, "viec") : "trangthai"))));
		route("/may", b -> may(b));
		route("/congtac", b -> onServer(() -> TrangQt.congTac(s, b)));
		route("/bando", b -> onServer(() -> banDo.xem(b)));
		route("/bando/tam", b -> onServer(() -> banDo.tam(b)));
		route("/bando/o", banDo::o);
		route("/bando/nhiet", b -> onServer(() -> banDo.nhiet(b)));
		route("/bando/diem", banDo::diem);
		route("/bando/so", b -> onServer(() -> banDo.so(b)));
		route("/bando/nap", b -> onServer(() -> banDo.nap(b)));
		route("/bando/ct", banDo::ct);
		route("/bando/ds", banDo::ds);
		route("/health", b -> Map.of("players", s.getPlayerCount(), "draining", Files.exists(Path.of("/tmp/draining")),
			"bandoDs", dqchung.CongTac.bat("bandomo") && dqchung.CongTac.bat("napthem")));
		route("/chat", b -> onServer(() -> {
			boolean before = CleanChat.isOn("client");
			CleanChat.configure(str(b, "show"));
			if (before != CleanChat.isOn("client")) s.getPlayerList().getPlayers().forEach(CleanChat::tellClient);
			return Map.of("ok", true);
		}));
		route("/members", b -> onServer(members::list));
		route("/member", b -> onServer(() -> members.detail(str(b, "id"))));
		route("/stats", b -> onServer(this::stats));
		route("/rules", b -> onServer(this::rules));
		route("/mods", b -> mods());
		route("/log", b -> readLog(b.has("from") ? b.get("from").getAsLong() : -1, b.has("wait") ? b.get("wait").getAsInt() : 0));
		http.start();
		LOG.info("Cong quan tri da mo");
	}

	/** Thẻ "Máy farm". Xem thử và dán: chặn sai chiều, rồi nạp sẵn chunk của hộp máy để game không đứng chờ sinh đất. Luồng HTTP. */
	private JsonObject may(JsonObject b) throws Exception {
		String viec = str(b, "viec"), chieu = str(b, "chieu");
		if (!viec.equals("thu") && !viec.equals("dat")) return TrangQt.moTa(onServer(() -> TrangQt.may(server, b)));
		JsonObject mau = TrangQt.mau(str(b, "ten")), sai = TrangQt.saiChieu(b, mau);
		if (sai != null) return sai;
		var chunk = TrangQt.chunkHop(b, mau);
		try {
			onServer(() -> TrangQt.nap(server, chieu, chunk)).get(45, TimeUnit.SECONDS);
			return onServer(() -> TrangQt.may(server, b));
		} catch (java.util.concurrent.TimeoutException e) {
			throw new IllegalStateException("vùng đó tải lâu quá, thử lại sau vài giây");
		} finally {
			onServer(() -> {
				TrangQt.nha(server, chieu, chunk);
				return null;
			});
		}
	}

	/** Chạy trên luồng chính của game để không đụng dữ liệu đang tick. */
	private <T> T onServer(Supplier<T> job) throws Exception {
		CompletableFuture<T> f = new CompletableFuture<>();
		server.executeIfPossible(() -> {
			try {
				f.complete(job.get());
			} catch (Throwable e) {
				f.completeExceptionally(e);
			}
		});
		return f.get(120, TimeUnit.SECONDS); // save-all flush có thể lâu
	}

	static int so(JsonObject b, String k, int macDinh) {
		return b.has(k) && !b.get(k).isJsonNull() && !b.get(k).getAsString().isEmpty() ? (int) b.get(k).getAsDouble() : macDinh;
	}

	/** Việc đọc ghi tệp chạy trên luồng chính. */
	private static <T> Supplier<T> io(java.util.concurrent.Callable<T> viec) {
		return () -> {
			try {
				return viec.call();
			} catch (RuntimeException e) {
				throw e;
			} catch (Exception e) {
				throw new java.util.concurrent.CompletionException(e);
			}
		};
	}

	static String str(JsonObject b, String k) {
		return b.has(k) ? b.get(k).getAsString() : "";
	}

	private void route(String path, Handler h) {
		duong.put(path, h);
		http.createContext(path, x -> {
			int code = 200;
			Object out;
			try {
				String given = x.getRequestHeaders().getFirst("x-bridge-token");
				if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), token)) {
					code = 401;
					out = Map.of("error", "sai khóa nội bộ");
				} else {
					String body = new String(x.getRequestBody().readNBytes(64 * 1024), StandardCharsets.UTF_8);
					out = h.handle(body.isBlank() ? new JsonObject() : JsonParser.parseString(body).getAsJsonObject());
				}
			} catch (Exception e) {
				code = 500;
				Throwable c = e.getCause() != null ? e.getCause() : e;
				out = Map.of("error", c.getClass().getSimpleName() + ": " + c.getMessage());
			}
			if (out instanceof Path p) {
				x.getResponseHeaders().set("content-type", "application/octet-stream");
				x.sendResponseHeaders(200, Files.size(p));
				try (var o = x.getResponseBody()) {
					Files.copy(p, o);
				}
				return;
			}
			reply(x, code, out instanceof CoNull(Object o) ? GSON_NULL.toJson(o) : GSON.toJson(out));
		});
	}

	private static void reply(HttpExchange x, int code, String text) throws IOException {
		byte[] b = text.getBytes(StandardCharsets.UTF_8);
		x.getResponseHeaders().set("content-type", "application/json; charset=utf-8");
		x.sendResponseHeaders(code, b.length);
		try (var o = x.getResponseBody()) {
			o.write(b);
		}
	}

	// ---------- Số liệu ----------
	private JsonObject stats() {
		JsonObject o = new JsonObject();
		long[] t = SuatTai.nhipGanDay();
		double avg = SuatTai.nhipNs(server) / 1e6;
		double rate = server.tickRateManager().tickrate();
		o.addProperty("mspt", round(avg));
		o.addProperty("mspt95", t.length == 0 ? 0 : round(t[(int) ((t.length - 1) * 0.95)] / 1e6));
		o.addProperty("msptMax", t.length == 0 ? 0 : round(t[t.length - 1] / 1e6));
		o.addProperty("tps", round(Math.min(rate, 1000 / Math.max(avg, 0.001))));
		Runtime r = Runtime.getRuntime();
		o.addProperty("heapMB", (r.totalMemory() - r.freeMemory()) >> 20);
		o.addProperty("heapMaxMB", r.maxMemory() >> 20);
		var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
		o.addProperty("cpu", round(os.getProcessCpuLoad() * 100));
		o.addProperty("cpus", r.availableProcessors());
		o.addProperty("uptime", java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime());
		JsonArray worlds = new JsonArray();
		for (ServerLevel l : server.getAllLevels()) {
			JsonObject w = new JsonObject();
			int n = 0;
			for (var ignored : l.getAllEntities()) n++;
			w.addProperty("id", l.dimension().identifier().toString());
			w.addProperty("chunks", l.getChunkSource().getLoadedChunksCount());
			w.addProperty("entities", n);
			worlds.add(w);
		}
		o.add("worlds", worlds);
		ServerLevel main = server.overworld();
		o.addProperty("seed", Long.toString(main.getSeed()));
		o.addProperty("time", main.getOverworldClockTime());
		o.addProperty("weather", main.isThundering() ? "thunder" : main.isRaining() ? "rain" : "clear");
		o.addProperty("difficulty", main.getDifficulty().getSerializedName());
		JsonArray on = new JsonArray();
		server.getPlayerList().getPlayers().forEach(p -> {
			JsonObject q = new JsonObject();
			q.addProperty("name", p.getGameProfile().name());
			q.addProperty("ping", p.connection.latency());
			on.add(q);
		});
		o.add("online", on);
		o.add("choMay", KhoaTen.dangCho(server.getPlayerList()));
		return o;
	}

	static double round(double v) {
		return Math.round(v * 10) / 10.0;
	}

	private JsonArray rules() {
		JsonArray out = new JsonArray();
		var rules = server.getGameRules();
		rules.availableRules().sorted(java.util.Comparator.comparing(GameRule::id)).forEach(r -> {
			JsonObject o = new JsonObject();
			o.addProperty("id", r.getIdentifierWithFallback().toString());
			o.addProperty("type", r.valueClass() == Boolean.class ? "bool" : "int");
			o.addProperty("value", rules.getAsString(r));
			o.addProperty("default", defaultOf(r));
			out.add(o);
		});
		return out;
	}

	private static <T> String defaultOf(GameRule<T> r) {
		return r.serialize(r.defaultValue());
	}

	private static JsonArray mods() {
		JsonArray out = new JsonArray();
		FabricLoader.getInstance().getAllMods().stream()
			.filter(m -> m.getContainingMod().isEmpty())
			.sorted(java.util.Comparator.comparing(m -> m.getMetadata().getName().toLowerCase()))
			.forEach(m -> {
				JsonObject o = new JsonObject();
				o.addProperty("name", m.getMetadata().getName());
				o.addProperty("id", m.getMetadata().getId());
				o.addProperty("version", m.getMetadata().getVersion().getFriendlyString());
				out.add(o);
			});
		return out;
	}

	// ---------- Nhật ký: trả phần mới kể từ vị trí `from`, chờ tối đa `wait` ms nếu chưa có gì ----------
	private static JsonObject readLog(long from, int wait) throws Exception {
		long until = System.currentTimeMillis() + Math.min(wait, 15_000);
		long size = Files.size(LOG_FILE);
		while (from >= 0 && size == from && System.currentTimeMillis() < until) {
			Thread.sleep(100);
			size = Files.size(LOG_FILE);
		}
		boolean reset = from < 0 || from > size || size - from > LOG_CHUNK;
		long start = reset ? Math.max(0, size - LOG_CHUNK) : from;
		byte[] b = new byte[(int) (size - start)];
		try (var f = new RandomAccessFile(LOG_FILE.toFile(), "r")) {
			f.seek(start);
			f.readFully(b);
		}
		// chỉ trả tới hết dòng cuối cùng để không cắt đôi ký tự UTF-8
		int end = b.length;
		while (end > 0 && b[end - 1] != '\n') end--;
		int begin = 0;
		if (reset && start > 0) {
			while (begin < end && b[begin] != '\n') begin++;
			if (begin < end) begin++;
		}
		JsonObject o = new JsonObject();
		o.addProperty("text", new String(b, begin, end - begin, StandardCharsets.UTF_8));
		o.addProperty("next", start + end);
		o.addProperty("reset", reset);
		return o;
	}
}
