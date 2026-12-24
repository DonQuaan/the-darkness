package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** Số ngày game mỗi người có mặt (online, không treo máy, lúc sang ngày), lưu world/quantri/ngaychoi.json. */
public final class NgayChoi {
	private static final Map<UUID, Integer> SO = new ConcurrentHashMap<>();
	private static Path tep;

	private NgayChoi() {}

	/** Số ngày game người này từng có mặt. */
	public static int cua(UUID id) {
		return SO.getOrDefault(id, 0);
	}

	static void mo(MinecraftServer s) {
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ngaychoi.json");
		SO.clear();
		if (Files.exists(tep)) {
			try {
				for (var e : JsonParser.parseString(Files.readString(tep)).getAsJsonObject().entrySet()) SO.put(UUID.fromString(e.getKey()), e.getValue().getAsInt());
				return;
			} catch (Exception e) {
				DqChung.LOG.error("[NgayChoi] {} hong, quy doi lai tu gio choi", tep, e);
				SO.clear();
				try {
					Files.move(tep, tep.resolveSibling("ngaychoi.json.hong"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// không đổi tên được thì bản mới ghi đè
				}
			}
		}
		// chưa có sổ: quy đổi một lần phần đã chơi trước bản này
		SO.putAll(quyDoi(s.getWorldPath(LevelResource.PLAYER_STATS_DIR)));
		luu();
		DqChung.LOG.info("[NgayChoi] quy doi gio choi cu cho {} nguoi", SO.size());
	}

	/** floor(3 x giờ chơi), đọc play_time (tick) trong thống kê của từng người. */
	static Map<UUID, Integer> quyDoi(Path thuMuc) {
		Map<UUID, Integer> m = new ConcurrentHashMap<>();
		if (!Files.isDirectory(thuMuc)) return m;
		try (Stream<Path> ds = Files.list(thuMuc)) {
			for (Path p : ds.filter(f -> f.toString().endsWith(".json")).toList()) {
				try {
					UUID id = UUID.fromString(p.getFileName().toString().replace(".json", ""));
					var tg = JsonParser.parseString(Files.readString(p)).getAsJsonObject().getAsJsonObject("stats")
						.getAsJsonObject("minecraft:custom").get("minecraft:play_time").getAsLong();
					m.put(id, (int) (tg * 3 / 72_000));
				} catch (Exception e) {
					DqChung.LOG.warn("[NgayChoi] bo qua thong ke {}: {}", p.getFileName(), e.toString());
				}
			}
		} catch (IOException e) {
			DqChung.LOG.warn("[NgayChoi] khong doc duoc {}", thuMuc);
		}
		return m;
	}

	static void congNgay(List<ServerPlayer> ds) {
		boolean doi = false;
		for (ServerPlayer p : ds) {
			if (TreoMay.dangTreo(p)) continue;
			SO.merge(p.getUUID(), 1, Integer::sum);
			doi = true;
		}
		if (doi) luu();
	}

	private static void luu() {
		if (tep == null) return;
		JsonObject o = new JsonObject();
		SO.forEach((k, v) -> o.addProperty(k.toString(), v));
		Dia.viet(tep, o.toString());
	}
}
