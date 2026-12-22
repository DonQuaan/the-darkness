package dqboss;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Sổ các trận: nhận lại boss sau khi khởi động lại, dọn entity mồ côi, nhớ phần thưởng còn nợ. Lưu ở world/quantri/dqboss.json. */
final class SoTran {
	private static final long HAN_CHO = 15 * 60_000L;

	/** Trận đang dở lúc server tắt, chờ boss nạp lại. */
	private record Cho(LoaiBoss loai, int gd, int nguoi, Map<UUID, Float> gop, Vec3 nha, long luc) {}

	record No(LoaiBoss loai, boolean dau) {}

	static final Map<UUID, Tran> dang = new LinkedHashMap<>();
	/** Quái phụ và vật trưng bày đang có chủ. Entity mang dấu của mod mà không ở đây là đồ mồ côi, phải dọn. */
	static final Set<UUID> song = new HashSet<>();
	private static final Map<UUID, Cho> cho = new HashMap<>();
	private static final List<Entity> huy = new ArrayList<>();
	private static final List<Entity> boSau = new ArrayList<>();
	/** Game đang duyệt entity của một chunk sắp gỡ nạp. */
	static boolean dangGo;
	static final Map<UUID, List<No>> no = new HashMap<>();
	private static final Map<String, Set<UUID>> daHa = new HashMap<>();
	static long lanTuNhien;
	/** Người đã được phát Sổ Tay Săn Boss lúc vào lần đầu. */
	static final Set<UUID> phatSach = new HashSet<>();
	private static @Nullable Path tep;
	private static boolean tat;

	private SoTran() {}

	static void them(Tran t) {
		dang.put(t.id, t);
	}

	static void bo(Tran t) {
		dang.remove(t.id);
		luu();
	}

	static @Nullable Tran cua(UUID u) {
		return dang.get(u);
	}

	// ---------- Entity vào ra thế giới ----------
	static void khiNap(Entity e, ServerLevel w) {
		Set<String> the = e.entityTags();
		if (the.isEmpty()) return;
		if (the.contains(DqBoss.THE)) {
			Tran t = dang.get(e.getUUID());
			if (t != null) {
				if (t.w != w) { // bị lệnh hay mod khác đưa sang chiều khác: sân ở lại bên kia nên thôi trận
					t.biXoa();
					huy.add(e);
				} else if (t.boss != e && e instanceof Mob m) {
					t.nhan(m);
				}
				return;
			}
			Cho c = cho.remove(e.getUUID());
			if (c == null || !(e instanceof Mob m) || System.currentTimeMillis() - c.luc > HAN_CHO || !CauHinh.cua(c.loai).bat()) {
				huy.add(e);
				return;
			}
			t = new Tran(c.loai, e.getUUID(), w, c.nha);
			t.gd = Math.min(c.gd, c.loai.soGd);
			t.nguoi = c.nguoi;
			t.gop.putAll(c.gop);
			them(t);
			t.nhan(m);
			DqBoss.LOG.info("[Boss] noi lai tran {} (giai doan {})", c.loai.ma, t.gd);
		} else if ((the.contains(DqBoss.LINH) || the.contains(DqBoss.VAT)) && !song.contains(e.getUUID())) {
			huy.add(e);
		}
	}

	static void khiGo(Entity e) {
		if (tat || e.entityTags().isEmpty()) return;
		Tran t = dang.get(e.getUUID());
		if (t != null) {
			if (t.boss != e || t.xong) return;
			var ly = e.getRemovalReason();
			if (ly == null || !ly.shouldDestroy()) t.roi();
			else t.biXoa(); // đổi sang Yên bình, bị lệnh hay mod khác xoá; chết thật thì khiChet đã bỏ trận khỏi sổ
			return;
		}
		song.remove(e.getUUID());
	}

	/** Cuối tick: xoá đồ mồ côi (không xoá ngay trong lúc chunk đang nạp). */
	static void don() {
		if (!boSau.isEmpty()) {
			for (Entity e : boSau) if (!e.isRemoved()) e.discard();
			boSau.clear();
		}
		if (huy.isEmpty()) return;
		for (Entity e : huy) if (!e.isRemoved()) {
			DqBoss.LOG.info("[Boss] don entity mo coi {} {}", e.getType(), e.blockPosition().toShortString());
			e.discard();
		}
		huy.clear();
	}

	/** Xoá một entity của mod. Giữa lúc chunk gỡ nạp thì để tới cuối tick: xoá ngay game sẽ bỏ sót, để lại bóng ma trên máy người chơi. */
	static void xoa(Entity e) {
		if (dangGo) boSau.add(e);
		else e.discard();
	}

	// ---------- Phần thưởng ----------
	/** Đúng một lần cho mỗi người với mỗi boss. */
	static boolean lanDau(LoaiBoss l, UUID u) {
		return daHa.computeIfAbsent(l.ma, k -> new HashSet<>()).add(u);
	}

	static boolean daHa(LoaiBoss l, UUID u) {
		return daHa.getOrDefault(l.ma, Set.of()).contains(u);
	}

	static void quenDaHa(UUID u) {
		daHa.values().forEach(s -> s.remove(u));
	}

	static void ghiNo(UUID u, No n) {
		no.computeIfAbsent(u, k -> new ArrayList<>()).add(n);
	}

	// ---------- Tệp ----------
	static void mo(MinecraftServer s) {
		tat = false;
		dang.clear();
		song.clear();
		cho.clear();
		huy.clear();
		boSau.clear();
		no.clear();
		daHa.clear();
		phatSach.clear();
		lanTuNhien = System.currentTimeMillis();
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dqboss.json");
		if (!Files.exists(tep)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			lanTuNhien = Math.min(o.get("lanTuNhien").getAsLong(), System.currentTimeMillis());
			for (JsonElement x : o.getAsJsonArray("tran")) {
				JsonObject t = x.getAsJsonObject();
				LoaiBoss l = LoaiBoss.theoMa(t.get("ma").getAsString());
				if (l == null) continue;
				Map<UUID, Float> g = new HashMap<>();
				t.getAsJsonObject("gop").entrySet().forEach(e -> g.put(UUID.fromString(e.getKey()), e.getValue().getAsFloat()));
				JsonArray n = t.getAsJsonArray("nha");
				cho.put(UUID.fromString(t.get("id").getAsString()), new Cho(l, t.get("gd").getAsInt(), t.get("nguoi").getAsInt(), g, new Vec3(n.get(0).getAsDouble(), n.get(1).getAsDouble(), n.get(2).getAsDouble()), t.get("luc").getAsLong()));
			}
			if (o.has("phatSach")) o.getAsJsonArray("phatSach").forEach(x -> phatSach.add(UUID.fromString(x.getAsString())));
			o.getAsJsonObject("no").entrySet().forEach(e -> e.getValue().getAsJsonArray().forEach(x -> {
				LoaiBoss l = LoaiBoss.theoMa(x.getAsJsonObject().get("ma").getAsString());
				if (l != null) ghiNo(UUID.fromString(e.getKey()), new No(l, x.getAsJsonObject().get("dau").getAsBoolean()));
			}));
			o.getAsJsonObject("daHa").entrySet().forEach(e -> e.getValue().getAsJsonArray().forEach(x -> daHa.computeIfAbsent(e.getKey(), k -> new HashSet<>()).add(UUID.fromString(x.getAsString()))));
		} catch (Exception e) {
			DqBoss.LOG.error("[Boss] khong doc duoc {}, giu ban hong o .hong: {}", tep, e.toString());
			try {
				Files.copy(tep, tep.resolveSibling("dqboss.json.hong"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException x) {
				// không chép được thì thôi, lỗi gốc đã ghi ở trên
			}
		}
	}

	static void luu() {
		if (tep == null || tat) return;
		long nay = System.currentTimeMillis();
		cho.values().removeIf(c -> nay - c.luc > HAN_CHO);
		JsonObject o = new JsonObject();
		o.addProperty("lanTuNhien", lanTuNhien);
		JsonArray tr = new JsonArray();
		dang.values().stream().filter(t -> !t.raid).forEach(t -> tr.add(tran(t.id, t.loai, t.gd, t.nguoi, t.gop, t.nha, nay)));
		cho.forEach((u, c) -> tr.add(tran(u, c.loai, c.gd, c.nguoi, c.gop, c.nha, c.luc)));
		o.add("tran", tr);
		JsonObject n = new JsonObject();
		no.forEach((u, ds) -> {
			JsonArray a = new JsonArray();
			for (No x : ds) {
				JsonObject y = new JsonObject();
				y.addProperty("ma", x.loai.ma);
				y.addProperty("dau", x.dau);
				a.add(y);
			}
			n.add(u.toString(), a);
		});
		o.add("no", n);
		JsonObject h = new JsonObject();
		daHa.forEach((ma, us) -> {
			JsonArray a = new JsonArray();
			us.forEach(u -> a.add(u.toString()));
			h.add(ma, a);
		});
		o.add("daHa", h);
		JsonArray ps = new JsonArray();
		phatSach.forEach(u -> ps.add(u.toString()));
		o.add("phatSach", ps);
		try {
			Files.createDirectories(tep.getParent());
			Path tam = tep.resolveSibling("dqboss.json.tmp");
			Files.writeString(tam, o.toString());
			try {
				Files.move(tam, tep, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			DqBoss.LOG.error("[Boss] khong ghi duoc {}: {}", tep, e.toString());
		}
	}

	private static JsonObject tran(UUID id, LoaiBoss l, int gd, int nguoi, Map<UUID, Float> gop, Vec3 nha, long luc) {
		JsonObject t = new JsonObject();
		t.addProperty("id", id.toString());
		t.addProperty("ma", l.ma);
		t.addProperty("gd", gd);
		t.addProperty("nguoi", nguoi);
		t.addProperty("luc", luc);
		JsonObject g = new JsonObject();
		gop.forEach((u, st) -> g.addProperty(u.toString(), st));
		t.add("gop", g);
		JsonArray n = new JsonArray();
		n.add(nha.x);
		n.add(nha.y);
		n.add(nha.z);
		t.add("nha", n);
		return t;
	}

	/** Server tắt: ghi sổ, dọn quái phụ và vật trưng bày để không bị lưu vào thế giới. Boss ở lại, bật lên đánh tiếp. */
	static void dong() {
		luu();
		tat = true;
		for (Tran t : List.copyOf(dang.values())) if (t.raid) t.ketThuc();
		else t.roi();
		don();
		dang.clear();
		song.clear();
	}
}
