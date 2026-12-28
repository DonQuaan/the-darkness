package quantri;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/** Sổ thành viên: ai từng vào, lần đầu/lần cuối, các phiên chơi. Lưu trong thư mục world nên đi theo mọi bản sao lưu. */
final class Members {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path SEED_PLAYERS = Path.of("/seed/world/players/data"); // dữ liệu Paper gốc, còn tên và ngày vào lần đầu
	private static final int MAX_SESSIONS = 100;

	static final class Entry {
		String name;
		List<String> oldNames = new ArrayList<>();
		long first;
		long last;
		List<long[]> sessions = new ArrayList<>(); // {vào, ra}; ra = 0 khi đang chơi
	}

	private final MinecraftServer server;
	private final Path file;
	private final Map<String, Entry> all = new LinkedHashMap<>();
	static volatile Members dang;
	/** Số liệu của người vắng mặt, chỉ đọc lại khi tệp stats đổi. */
	private final Map<String, DaDoc> daDoc = new HashMap<>();

	private record DaDoc(FileTime luc, JsonObject so) {}

	Members(MinecraftServer server) {
		this.server = server;
		this.file = server.getWorldPath(LevelResource.ROOT).resolve("quantri/members.json");
		load();
		importOld(SEED_PLAYERS);
		importOld(server.getWorldPath(LevelResource.PLAYER_DATA_DIR));
		importNames();
		save();
		dang = this;
	}

	/** Người từng vào có tên này, không kể hoa thường (nhiều người thì ai vào gần nhất); chưa ai thì trả lại nguyên. */
	static NameAndId tim(NameAndId ai) {
		Members m = dang;
		if (m == null || m.all.containsKey(ai.id().toString())) return ai;
		return m.all.entrySet().stream().filter(e -> ai.name().equalsIgnoreCase(e.getValue().name)).max(Comparator.comparingLong(e -> e.getValue().last))
			.map(e -> new NameAndId(UUID.fromString(e.getKey()), e.getValue().name)).orElse(ai);
	}

	// ---------- Nạp / lưu ----------
	private void load() {
		if (!Files.exists(file)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			for (var e : o.entrySet()) {
				Entry m = GSON.fromJson(e.getValue(), Entry.class);
				// phiên còn mở nghĩa là lần trước server tắt đột ngột
				for (long[] s : m.sessions) if (s[1] == 0) s[1] = Math.max(s[0], m.last);
				all.put(e.getKey(), m);
			}
		} catch (Exception e) {
			Bridge.LOG.error("So thanh vien hong, giu lai ban cu va lap so moi", e);
			try {
				Files.move(file, file.resolveSibling("members-hong-" + System.currentTimeMillis() + ".json"));
			} catch (IOException ignored) {
				// không đổi tên được thì bản mới sẽ ghi đè
			}
		}
	}

	private void save() {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling("members.json.tmp");
			Files.writeString(tmp, GSON.toJson(all));
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Bridge.LOG.error("Khong luu duoc so thanh vien", e);
		}
	}

	private void importOld(Path dir) {
		if (!Files.isDirectory(dir)) return;
		try (Stream<Path> files = Files.list(dir)) {
			for (Path p : files.filter(f -> f.toString().endsWith(".dat")).toList()) {
				String id = p.getFileName().toString().replace(".dat", "");
				try {
					UUID.fromString(id);
					CompoundTag bukkit = NbtIo.readCompressed(p, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("bukkit");
					Entry m = all.computeIfAbsent(id, k -> new Entry());
					if (m.name == null) m.name = blankToNull(bukkit.getStringOr("lastKnownName", ""));
					long first = bukkit.getLongOr("firstPlayed", 0);
					if (first > 0 && (m.first == 0 || first < m.first)) m.first = first;
					m.last = Math.max(m.last, bukkit.getLongOr("lastPlayed", 0));
				} catch (Exception e) {
					Bridge.LOG.warn("Bo qua ho so nguoi choi {}: {}", id, e.toString());
				}
			}
		} catch (IOException e) {
			Bridge.LOG.warn("Khong doc duoc {}", dir);
		}
	}

	private void importNames() {
		try {
			for (JsonElement e : JsonParser.parseString(Files.readString(Path.of("usercache.json"))).getAsJsonArray()) {
				Entry m = all.get(e.getAsJsonObject().get("uuid").getAsString());
				if (m != null && m.name == null) m.name = e.getAsJsonObject().get("name").getAsString();
			}
		} catch (Exception ignored) {
			// chưa có usercache là bình thường
		}
	}

	private static String blankToNull(String s) {
		return s.isBlank() ? null : s;
	}

	// ---------- Vào / ra ----------
	void joined(ServerPlayer p) {
		long now = System.currentTimeMillis();
		String name = p.getGameProfile().name();
		Entry m = all.computeIfAbsent(p.getUUID().toString(), k -> new Entry());
		if (m.name != null && !m.name.equals(name) && !m.oldNames.contains(m.name)) m.oldNames.add(m.name);
		m.name = name;
		if (m.first == 0) m.first = now;
		m.last = now;
		m.sessions.add(new long[] {now, 0});
		while (m.sessions.size() > MAX_SESSIONS) m.sessions.removeFirst();
		save();
	}

	void left(ServerPlayer p) {
		if (close(all.get(p.getUUID().toString()))) save();
	}

	void closeAll() {
		all.values().forEach(Members::close);
		save();
	}

	private static boolean close(Entry m) {
		if (m == null || m.sessions.isEmpty() || m.sessions.getLast()[1] != 0) return false;
		m.last = m.sessions.getLast()[1] = System.currentTimeMillis();
		return true;
	}

	// ---------- Xem ----------
	JsonObject list() {
		var pl = server.getPlayerList();
		JsonArray out = new JsonArray();
		all.forEach((id, m) -> {
			UUID uuid = UUID.fromString(id);
			ServerPlayer live = pl.getPlayer(uuid);
			JsonObject o = new JsonObject();
			o.addProperty("id", id);
			o.addProperty("name", m.name);
			o.addProperty("first", m.first);
			o.addProperty("last", live != null ? System.currentTimeMillis() : m.last);
			o.addProperty("sessions", m.sessions.size());
			o.addProperty("online", live != null);
			if (live != null) o.addProperty("ping", live.connection.latency());
			if (m.name != null) {
				NameAndId who = new NameAndId(uuid, m.name);
				o.addProperty("op", KhoaTen.laOp(pl, who));
				o.addProperty("may", KhoaTen.trangThai(pl, who));
				o.addProperty("maMay", KhoaTen.maCho(pl, who));
				o.addProperty("banned", pl.getBans().isBanned(who));
				o.addProperty("white", pl.isWhiteListed(who) && pl.getWhiteList().get(who) != null);
			}
			JsonObject c = soLieu(id, live);
			o.addProperty("playTicks", num(c, "play_time"));
			o.addProperty("deaths", num(c, "deaths"));
			o.addProperty("mobKills", num(c, "mob_kills"));
			o.addProperty("playerKills", num(c, "player_kills"));
			out.add(o);
		});
		JsonObject r = new JsonObject();
		r.add("members", out);
		JsonArray extra = new JsonArray(); // có trong danh sách trắng/cấm/quản trị nhưng chưa từng vào
		Stream.of(pl.getOps().getUserList(), pl.getBans().getUserList(), pl.getWhiteListNames()).flatMap(Stream::of).distinct()
			.filter(n -> all.values().stream().noneMatch(m -> n.equals(m.name))).forEach(extra::add);
		r.add("never", extra);
		r.addProperty("whitelistOn", pl.isUsingWhitelist());
		return r;
	}

	JsonObject detail(String id) {
		Entry m = all.get(id);
		if (m == null) throw new IllegalArgumentException("không có thành viên này");
		UUID uuid = UUID.fromString(id);
		ServerPlayer live = server.getPlayerList().getPlayer(uuid);
		JsonObject o = new JsonObject();
		o.addProperty("id", id);
		o.addProperty("name", m.name);
		o.add("oldNames", GSON.toJsonTree(m.oldNames));
		o.addProperty("first", m.first);
		o.addProperty("last", m.last);
		o.add("sessions", GSON.toJsonTree(m.sessions.reversed()));
		JsonArray items = new JsonArray();
		if (live != null) {
			o.addProperty("dimension", live.level().dimension().identifier().toString());
			o.addProperty("pos", live.getBlockX() + " " + live.getBlockY() + " " + live.getBlockZ());
			o.addProperty("health", Bridge.round(live.getHealth()));
			o.addProperty("food", live.getFoodData().getFoodLevel());
			o.addProperty("xp", live.experienceLevel);
			o.addProperty("mode", live.gameMode().getName());
			for (int i = 0; i < live.getInventory().getContainerSize(); i++) {
				ItemStack s = live.getInventory().getItem(i);
				if (!s.isEmpty()) items.add(BuiltInRegistries.ITEM.getKey(s.getItem()) + " x" + s.getCount());
			}
		} else {
			try {
				CompoundTag t = NbtIo.readCompressed(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id + ".dat"), NbtAccounter.unlimitedHeap());
				var pos = t.getListOrEmpty("Pos");
				o.addProperty("dimension", t.getStringOr("Dimension", ""));
				if (pos.size() == 3) o.addProperty("pos", (int) Math.floor(pos.getDoubleOr(0, 0)) + " " + (int) Math.floor(pos.getDoubleOr(1, 0)) + " " + (int) Math.floor(pos.getDoubleOr(2, 0)));
				o.addProperty("health", Bridge.round(t.getFloatOr("Health", 0)));
				o.addProperty("food", t.getIntOr("foodLevel", 0));
				o.addProperty("xp", t.getIntOr("XpLevel", 0));
				o.addProperty("mode", net.minecraft.world.level.GameType.byId(t.getIntOr("playerGameType", 0)).getName());
				var inv = t.getListOrEmpty("Inventory");
				for (int i = 0; i < inv.size(); i++) {
					CompoundTag s = inv.getCompoundOrEmpty(i);
					items.add(s.getStringOr("id", "?") + " x" + s.getIntOr("count", 1));
				}
				CompoundTag worn = t.getCompoundOrEmpty("equipment");
				for (String slot : List.of("head", "chest", "legs", "feet", "offhand")) {
					CompoundTag s = worn.getCompoundOrEmpty(slot);
					if (!s.isEmpty()) items.add(s.getStringOr("id", "?") + " x" + s.getIntOr("count", 1));
				}
			} catch (IOException e) {
				// chưa có hồ sơ lưu
			}
		}
		o.add("items", items);
		o.add("stats", custom(id, live));
		o.addProperty("advancements", advancements(id));
		return o;
	}

	/** Cho danh sách (trang quản trị gọi vài giây một lần): không ghi tệp, chỉ đọc khi tệp đổi. */
	JsonObject soLieu(String id, ServerPlayer live) {
		if (live != null) {
			JsonObject o = new JsonObject();
			for (var k : List.of(Stats.PLAY_TIME, Stats.DEATHS, Stats.MOB_KILLS, Stats.PLAYER_KILLS))
				o.addProperty(k.toString(), live.getStats().getValue(Stats.CUSTOM.get(k)));
			return o;
		}
		FileTime luc;
		try {
			luc = Files.getLastModifiedTime(server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(id + ".json"));
		} catch (IOException e) {
			return new JsonObject(); // chưa có tệp stats
		}
		DaDoc d = daDoc.get(id);
		if (d == null || !d.luc.equals(luc)) daDoc.put(id, d = new DaDoc(luc, custom(id, null)));
		return d.so;
	}

	private JsonObject custom(String id, ServerPlayer live) {
		if (live != null) live.getStats().save();
		try {
			JsonObject s = JsonParser.parseString(Files.readString(server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(id + ".json")))
				.getAsJsonObject().getAsJsonObject("stats");
			JsonObject c = s.getAsJsonObject("minecraft:custom");
			return c == null ? new JsonObject() : c;
		} catch (Exception e) {
			return new JsonObject();
		}
	}

	private static long num(JsonObject c, String key) {
		JsonElement e = c.get("minecraft:" + key);
		return e == null ? 0 : e.getAsLong();
	}

	private int advancements(String id) {
		int n = 0;
		try {
			JsonObject a = JsonParser.parseString(Files.readString(server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(id + ".json"))).getAsJsonObject();
			for (var e : a.entrySet()) {
				if (!e.getKey().contains("recipes/") && e.getValue().isJsonObject() && e.getValue().getAsJsonObject().has("done")
					&& e.getValue().getAsJsonObject().get("done").getAsBoolean()) n++;
			}
		} catch (Exception e) {
			// chưa có tiến trình
		}
		return n;
	}
}
