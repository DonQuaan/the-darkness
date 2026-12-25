package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;

/**
 * Mật độ quái theo ô 64 x 64 khối, ba nguồn: đang sống, trọng số sinh của biome, lịch sử (kèm số người chết).
 * Lịch sử lưu ở world/quantri/nhiet.json, mỗi ngày game còn 0,9 nên số mới nặng hơn số cũ. Chỉ chạy ở luồng chính.
 * Số chỉ cộng ở ô quanh người chơi, nên bản công khai đọc ảnh chụp cũ (cùng nhịp với DaToi) thay vì số sống.
 */
final class Nhiet {
	private static final int O_TOI_DA = 20_000;
	private static final Set<String> NGUY_CAO = Set.of("creeper", "witch", "enderman", "blaze", "wither_skeleton", "ghast");
	private static final Set<String> NGUY_VUA = Set.of("evoker", "vindicator", "ravager", "piglin_brute");

	private static final class O {
		double tong, lan, chet;
	}

	private final Map<String, Map<Long, O>> so = new HashMap<>();
	private final Map<String, JsonObject> bangBiome = new HashMap<>();
	private final Map<String, JsonObject> vuaTra = new HashMap<>();
	private final Map<String, Long> luc = new HashMap<>();
	/** Dòng công khai theo chiều: ảnh đang công bố và ảnh chờ lượt sau. Mảng đã chụp thì không sửa nữa. */
	private Map<String, JsonArray> cong = new HashMap<>(), cho = new HashMap<>();
	private final Path file;
	private long ngay;

	Nhiet(Path file, long homNay) {
		this.file = file;
		ngay = homNay;
		if (!Files.exists(file)) return;
		try {
			JsonObject goc = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			for (var c : goc.getAsJsonObject("o").entrySet()) {
				var m = chieu(c.getKey());
				for (var e : c.getValue().getAsJsonArray()) {
					var a = e.getAsJsonArray();
					O o = o(m, a.get(0).getAsInt(), a.get(1).getAsInt());
					o.tong = a.get(2).getAsDouble();
					o.lan = a.get(3).getAsDouble();
					o.chet = a.get(4).getAsDouble();
				}
			}
			ngay = goc.get("ngay").getAsLong();
			if (goc.has("cong")) {
				goc.getAsJsonObject("cong").entrySet().forEach(e -> cong.put(e.getKey(), e.getValue().getAsJsonArray()));
				goc.getAsJsonObject("cho").entrySet().forEach(e -> cho.put(e.getKey(), e.getValue().getAsJsonArray()));
			}
		} catch (Exception e) {
			Bridge.LOG.error("[Nhiet] {} hong, bat dau lai", file, e);
			so.clear();
		}
	}

	private Map<Long, O> chieu(String id) {
		return so.computeIfAbsent(id, k -> new HashMap<>());
	}

	private static O o(Map<Long, O> m, int cx, int cz) {
		return m.computeIfAbsent(ChunkPos.pack(cx, cz), k -> new O());
	}

	/** Quái đang sống theo ô: {số con, số con hạng cao}. */
	private static Map<Long, int[]> dem(ServerLevel w) {
		Map<Long, int[]> d = new HashMap<>();
		for (var e : w.getAllEntities()) {
			if (!(e instanceof Mob m) || m.getType().getCategory() != MobCategory.MONSTER) continue;
			int[] n = d.computeIfAbsent(ChunkPos.pack(m.getBlockX() >> 6, m.getBlockZ() >> 6), k -> new int[2]);
			n[0]++;
			// cùng thẻ hạng của mod quai và mod boss
			if (m.entityTags().stream().anyMatch(t -> t.equals("dqquai.hang.tinhnhue") || t.equals("dqquai.hang.hungthan") || t.startsWith("dqboss"))) n[1]++;
		}
		return d;
	}

	/** Một lần ghi lịch sử: ô quanh người chơi (trong tầm mô phỏng) và ô đang có quái. */
	void ghi(ServerLevel w, String id) {
		var d = dem(w);
		Set<Long> nap = new HashSet<>(d.keySet());
		int r = w.getServer().getPlayerList().getSimulationDistance() * 16;
		for (var p : w.players()) {
			if (p.isSpectator()) continue;
			for (int a = p.getBlockX() - r >> 6; a <= p.getBlockX() + r >> 6; a++) {
				for (int b = p.getBlockZ() - r >> 6; b <= p.getBlockZ() + r >> 6; b++) nap.add(ChunkPos.pack(a, b));
			}
		}
		if (nap.isEmpty()) return;
		var m = chieu(id);
		for (long k : nap) {
			O o = m.computeIfAbsent(k, x -> new O());
			o.lan++;
			int[] n = d.get(k);
			if (n != null) o.tong += n[0];
		}
	}

	void chet(String id, int x, int z) {
		o(chieu(id), x >> 6, z >> 6).chet++;
	}

	/** Sang ngày game mới thì mọi số còn 0,9 mỗi ngày đã qua; ô mờ hẳn thì bỏ. */
	void sangNgay(long homNay) {
		if (homNay == ngay) return;
		double he = homNay > ngay ? Math.pow(0.9, homNay - ngay) : 1;
		ngay = homNay;
		for (var m : so.values()) {
			m.values().removeIf(o -> {
				o.tong *= he;
				o.lan *= he;
				o.chet *= he;
				return o.lan < 0.5 && o.chet < 0.1;
			});
		}
	}

	/** Nội dung tệp để lưu; quá trần thì bỏ các ô ít được thấy nhất. */
	String json() {
		JsonObject chieu = new JsonObject();
		int tong = so.values().stream().mapToInt(Map::size).sum();
		if (tong > O_TOI_DA) {
			double nguong = so.values().stream().flatMap(m -> m.values().stream()).map(o -> o.lan + 100 * o.chet)
				.sorted(Comparator.reverseOrder()).skip(O_TOI_DA).findFirst().orElse(0.0);
			so.values().forEach(m -> m.values().removeIf(o -> o.lan + 100 * o.chet <= nguong));
		}
		so.forEach((id, m) -> {
			JsonArray a = new JsonArray();
			m.forEach((k, o) -> {
				JsonArray dong = new JsonArray();
				dong.add(ChunkPos.getX(k));
				dong.add(ChunkPos.getZ(k));
				dong.add(Math.round(o.tong * 100) / 100.0);
				dong.add(Math.round(o.lan * 100) / 100.0);
				dong.add(Math.round(o.chet * 100) / 100.0);
				a.add(dong);
			});
			chieu.add(id, a);
		});
		JsonObject goc = new JsonObject();
		goc.addProperty("ngay", ngay);
		goc.add("o", chieu);
		JsonObject dangCong = new JsonObject(), dangCho = new JsonObject();
		cong.forEach(dangCong::add);
		cho.forEach(dangCho::add);
		goc.add("cong", dangCong);
		goc.add("cho", dangCho);
		return goc.toString();
	}

	Path file() {
		return file;
	}

	/**
	 * {o:[[cx,cz,đangSống,hạngCao,tbLịchSử,sốChết]], biome:{id:{t,quai}}}.
	 * Bản công khai là ảnh chụp cũ, chỉ ô đã tới, không có quái đang sống (quái sinh quanh người chơi nên lộ chỗ họ đứng).
	 */
	JsonObject xem(OBanDo.Chieu c, boolean congKhai, boolean moHet) {
		if (congKhai) {
			JsonArray a = cong.getOrDefault(c.id, new JsonArray());
			return tra(c, moHet ? boChet(a) : a);
		}
		long gio = System.currentTimeMillis();
		if (gio - luc.getOrDefault(c.id, 0L) < 5000) return vuaTra.get(c.id);
		JsonObject ra = tra(c, dong(c.id, dem(c.w), null));
		vuaTra.put(c.id, ra);
		luc.put(c.id, gio);
		return ra;
	}

	/** Bản công khai đang mở cả bản đồ không kể chỗ chết; ô chỉ có chỗ chết thì bỏ luôn. Không sửa mảng gốc. */
	static JsonArray boChet(JsonArray goc) {
		JsonArray ra = new JsonArray();
		for (var e : goc) {
			JsonArray d = e.getAsJsonArray().deepCopy();
			if (d.get(2).getAsInt() == 0 && d.get(4).getAsDouble() == 0) continue;
			d.set(5, new JsonPrimitive(0));
			ra.add(d);
		}
		return ra;
	}

	/** Công bố ảnh của lượt trước và chụp ảnh mới, gọi ngay sau DaToi.xoay. */
	void xoay(DaToi daToi) {
		cong = cho;
		cho = new HashMap<>();
		so.keySet().forEach(id -> cho.put(id, dong(id, Map.of(), daToi)));
	}

	/** Các dòng của một chiều; daToi != null thì chỉ giữ ô đã tới (bản công khai). */
	private JsonArray dong(String id, Map<Long, int[]> song, DaToi daToi) {
		var m = so.getOrDefault(id, Map.of());
		Set<Long> ds = new HashSet<>(m.keySet());
		ds.addAll(song.keySet());
		JsonArray a = new JsonArray();
		for (long k : ds) {
			int cx = ChunkPos.getX(k), cz = ChunkPos.getZ(k);
			if (daToi != null && !coToi(daToi, id, cx, cz)) continue;
			int[] n = song.getOrDefault(k, new int[2]);
			O o = m.get(k);
			double tb = o == null || o.lan <= 0 ? 0 : Math.round(10 * o.tong / o.lan) / 10.0;
			long chet = o == null ? 0 : (long) Math.ceil(o.chet - 0.01);
			if (n[0] == 0 && tb == 0 && chet == 0) continue; // không có gì để tô
			JsonArray dong = new JsonArray();
			dong.add(cx);
			dong.add(cz);
			dong.add(n[0]);
			dong.add(n[1]);
			dong.add(tb);
			dong.add(chet);
			a.add(dong);
		}
		return a;
	}

	private JsonObject tra(OBanDo.Chieu c, JsonArray o) {
		JsonObject ra = new JsonObject();
		ra.add("o", o);
		ra.add("biome", bangBiome.computeIfAbsent(c.id, id -> tiemNang(c)));
		return ra;
	}

	/** Ô 64 khối gồm 4 x 4 chunk; có một chunk đã tới là tính. */
	private static boolean coToi(DaToi daToi, String chieu, int cx, int cz) {
		for (int i = 0; i < 16; i++) if (daToi.co(chieu, cx * 4 + i % 4, cz * 4 + i / 4)) return true;
		return false;
	}

	// ---------- Tiềm năng sinh quái của biome ----------
	static List<Weighted<MobSpawnSettings.SpawnerData>> quai(Holder<Biome> b) {
		return b.value().getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY).getMobsToSpawn(MobCategory.MONSTER).unwrap();
	}

	/** Tổng trọng số x độ nguy x cỡ bầy trung bình. */
	private static double nguy(List<Weighted<MobSpawnSettings.SpawnerData>> ds) {
		double t = 0;
		for (var e : ds) {
			Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(e.value().type());
			double he = NGUY_CAO.contains(id.getPath()) ? 1.5 : NGUY_VUA.contains(id.getPath()) || !id.getNamespace().equals("minecraft") ? 1.3 : 1;
			t += e.weight() * he * (e.value().count().minInclusive() + e.value().count().maxInclusive()) / 2.0;
		}
		return t;
	}

	/** {id biome: {t: so với plains = 1, quai: [[id, trọng số]] tối đa 12 loài nặng nhất}} cho mọi biome chiều này có thể sinh. */
	private static JsonObject tiemNang(OBanDo.Chieu c) {
		var dong = c.w.registryAccess().lookupOrThrow(Registries.BIOME).get(Identifier.withDefaultNamespace("plains"));
		double chuan = dong.map(h -> nguy(quai(h))).filter(v -> v > 0).orElse(500.0);
		JsonObject ra = new JsonObject();
		for (Holder<Biome> b : c.sinh.getBiomeSource().possibleBiomes()) {
			var ds = new ArrayList<>(quai(b));
			ds.sort(Comparator.<Weighted<MobSpawnSettings.SpawnerData>>comparingInt(Weighted::weight).reversed());
			JsonObject o = new JsonObject();
			o.addProperty("t", Math.round(100 * nguy(ds) / chuan) / 100.0);
			JsonArray q = new JsonArray();
			for (var e : ds.subList(0, Math.min(12, ds.size()))) {
				JsonArray m = new JsonArray();
				m.add(BuiltInRegistries.ENTITY_TYPE.getKey(e.value().type()).toString());
				m.add(e.weight());
				q.add(m);
			}
			o.add("quai", q);
			ra.add(OBanDo.ten(b), o);
		}
		return ra;
	}
}
