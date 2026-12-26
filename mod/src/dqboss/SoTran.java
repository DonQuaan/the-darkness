package dqboss;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.Collections;
import java.util.Comparator;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Sổ các trận: nhận lại boss sau khi khởi động lại, dọn entity mồ côi, nhớ phần thưởng còn nợ. Lưu ở world/quantri/dqboss.json. */
final class SoTran {
	private static final long HAN_CHO = 15 * 60_000L;

	/** Trận đang dở lúc server tắt, chờ boss nạp lại. */
	private record Cho(LoaiBoss loai, int gd, int nguoi, Map<UUID, Float> gop, Vec3 nha, long luc, Map<UUID, Integer> coMat, Map<UUID, List<JsonElement>> leVat, Map<UUID, Integer> chet) {}

	/** Phần thưởng còn nợ. muc = null: kiểu cũ (boss trong raid, công tắc g10 tắt, sổ bản trước). sach: các cuốn đã bốc sẵn. */
	record No(LoaiBoss loai, boolean dau, PhanThuong.@Nullable Muc muc, List<JsonElement> sach) {
		No(LoaiBoss loai, boolean dau) {
			this(loai, dau, null, List.of());
		}
	}

	/** Một lượt chọn sách đang đợi: các cuốn đã bốc từ lúc boss chết, giữ dạng mã hoá để không bao giờ bốc lại. */
	record Chon(long id, LoaiBoss loai, List<JsonElement> sach) {}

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
	/** Ngày game gần nhất mỗi người nhận quà đủ của mỗi boss. */
	private static final Map<String, Map<UUID, Long>> quaCuoi = new HashMap<>();
	static final Map<UUID, List<Chon>> chon = new HashMap<>();
	/** Lễ vật phải trả lại (boss tan mà không bị hạ), chờ chủ online và còn sống. */
	static final Map<UUID, List<JsonElement>> hoan = new HashMap<>();
	private static long soChon;

	/**
	 * Những gì vừa đổi trong túi một người mà game chưa ghi túi xuống đĩa. Bộ nhớ đổi ngay (không bấm được hai lần),
	 * còn tệp vẫn ghi như cũ cho tới khi túi được ghi: sập giữa chừng thì sổ và túi cùng lùi, không mất, không nhân đôi.
	 */
	private static final class Treo {
		/** Lễ vật vừa lấy khỏi túi (so theo đúng đối tượng: hai món giống hệt nhau vẫn là hai phần). */
		final Set<JsonElement> leVat = Collections.newSetFromMap(new IdentityHashMap<>());
		/** Lễ vật vừa trả, phần thưởng vừa trao, lượt sách vừa lấy. */
		final List<JsonElement> hoan = new ArrayList<>();
		final List<No> no = new ArrayList<>();
		final List<Chon> daLay = new ArrayList<>();
		/** Lượt chọn sinh ra từ phần thưởng còn treo: sập thì phần thưởng trao lại và sinh lại lượt này. */
		final Set<Long> chonMoi = new HashSet<>();
		boolean phatSach;
	}

	private static final Map<UUID, Treo> treo = new HashMap<>();
	private static @Nullable MinecraftServer may;
	static long lanTuNhien;
	/** Người đã được phát Sổ Tay Săn Boss lúc vào lần đầu. */
	static final Set<UUID> phatSach = new HashSet<>();
	private static @Nullable Path tep;
	private static boolean tat;

	private SoTran() {}

	static void them(Tran t) {
		dang.put(t.id, t);
		t.suat = dqchung.SuatTai.demBoss(t.id.toString(), t.raid, () -> dang.get(t.id) == t);
	}

	static void bo(Tran t) {
		dang.remove(t.id);
		dqchung.SuatTai.tra(t.suat);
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
				if (c != null) {
					hoanLai(c.leVat);
					luu();
				}
				return;
			}
			t = new Tran(c.loai, e.getUUID(), w, c.nha);
			t.gd = Math.min(c.gd, c.loai.soGd);
			t.nguoi = c.nguoi;
			t.gop.putAll(c.gop);
			t.coMat.putAll(c.coMat);
			t.leVat.putAll(c.leVat);
			c.chet.forEach(t.suc::datLan);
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
		// xoá một con có thể sinh con khác mang cùng dấu (slime đang chết thì tách) và ghi thêm vào chính sổ đang duyệt: chép ra rồi mới duyệt
		for (int i = 0; i < 16 && !(boSau.isEmpty() && huy.isEmpty()); i++) {
			List<Entity> sau = List.copyOf(boSau), coi = List.copyOf(huy);
			boSau.clear();
			huy.clear();
			for (Entity e : sau) if (!e.isRemoved()) e.discard();
			for (Entity e : coi) if (!e.isRemoved()) {
				DqBoss.LOG.info("[Boss] don entity mo coi {} {}", e.getType(), e.blockPosition().toShortString());
				e.discard();
			}
		}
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

	/** Ai đã hạ boss này (bản chép). */
	static Set<UUID> daHaBoi(LoaiBoss l) {
		return Set.copyOf(daHa.getOrDefault(l.ma, Set.of()));
	}

	/** Chỉ cho bộ tự kiểm: quên sạch một người. */
	static void quen(UUID u) {
		daHa.values().forEach(s -> s.remove(u));
		quaCuoi.values().forEach(m -> m.remove(u));
		chon.remove(u);
		hoan.remove(u);
		no.remove(u);
		treo.remove(u);
	}

	// ---------- Chờ túi được ghi ----------
	private static Treo treoCua(UUID u) {
		return treo.computeIfAbsent(u, k -> new Treo());
	}

	static void daLayLeVat(UUID u, List<JsonElement> ds) {
		treoCua(u).leVat.addAll(ds);
	}

	static void daTraLeVat(UUID u, List<JsonElement> ds) {
		treoCua(u).hoan.addAll(ds);
	}

	static void daTrao(UUID u, No n) {
		treoCua(u).no.add(n);
	}

	static void daPhatSach(UUID u) {
		treoCua(u).phatSach = true;
	}

	/** Game vừa ghi túi người này (tự lưu, thoát game, tắt server): phần còn treo vào tệp. */
	static void chot(UUID u) {
		if (treo.remove(u) != null) luu();
	}

	static void chotHet() {
		treo.clear();
		luu();
	}

	/** Cho tệp: sổ trong bộ nhớ cộng lại những gì đã đưa vào túi mà túi chưa được ghi. */
	private static <T> Map<UUID, List<T>> conGhi(Map<UUID, List<T>> so, Function<Treo, List<T>> daDua) {
		Map<UUID, List<T>> ra = new HashMap<>(so);
		treo.forEach((u, t) -> {
			List<T> them = daDua.apply(t);
			if (!them.isEmpty()) ra.put(u, Stream.concat(them.stream(), ra.getOrDefault(u, List.of()).stream()).toList());
		});
		return ra;
	}

	static void ghiNo(UUID u, No n) {
		no.computeIfAbsent(u, k -> new ArrayList<>()).add(n);
	}

	// ---------- Quà đủ, lượt chọn sách, lễ vật ----------
	/** Còn mấy ngày game nữa người này mới có quà đủ của boss; 0 = có ngay. Đồng hồ bị chỉnh lùi thì coi như đủ. */
	static int conNgay(LoaiBoss l, UUID u, long homNay) {
		Long cu = quaCuoi.getOrDefault(l.ma, Map.of()).get(u);
		if (cu == null) return 0;
		long qua = homNay - cu;
		return qua < 0 || qua >= CauHinh.ngayQuaDu ? 0 : (int) (CauHinh.ngayQuaDu - qua);
	}

	static void ghiQua(LoaiBoss l, UUID u, long homNay) {
		quaCuoi.computeIfAbsent(l.ma, k -> new HashMap<>()).put(u, homNay);
	}

	static void themChon(UUID u, LoaiBoss l, List<JsonElement> sach) {
		chon.computeIfAbsent(u, k -> new ArrayList<>()).add(new Chon(++soChon, l, sach));
		treoCua(u).chonMoi.add(soChon);
	}

	static List<Chon> chonCua(UUID u) {
		return chon.getOrDefault(u, List.of());
	}

	static void boChon(UUID u, Chon c) {
		List<Chon> ds = chon.get(u);
		if (ds == null || !ds.remove(c)) return;
		treoCua(u).daLay.add(c);
		if (ds.isEmpty()) chon.remove(u);
	}

	/** Chuyển lễ vật của một trận sang sổ trả lại; dọn luôn bản trong trận để không bao giờ trả hai lần. */
	static void hoanLai(Map<UUID, List<JsonElement>> leVat) {
		leVat.forEach((u, ds) -> hoan.computeIfAbsent(u, k -> new ArrayList<>()).addAll(ds));
		leVat.clear();
	}

	/** Trận chờ quá hạn thì coi như boss đã tan: lễ vật về chủ. Trả true nếu sổ đổi. */
	static boolean hetHan() {
		long nay = System.currentTimeMillis();
		boolean doi = false;
		for (var i = cho.values().iterator(); i.hasNext();) {
			Cho c = i.next();
			if (nay - c.luc <= HAN_CHO) continue;
			hoanLai(c.leVat);
			i.remove();
			doi = true;
		}
		return doi;
	}

	/** Chỉ cho bộ tự kiểm: một tệp sổ phụ cạnh sổ thật. */
	static Path tamThu() {
		return tep.resolveSibling("dqboss-thu.json");
	}

	/** Chỉ cho bộ tự kiểm. */
	static int soCho() {
		return cho.size();
	}

	static JsonElement ghiMon(ItemStack s) {
		return ItemStack.CODEC.encodeStart(may.registryAccess().createSerializationContext(JsonOps.INSTANCE), s).getOrThrow();
	}

	/** Món đã mã hoá; rỗng nếu không còn đọc được (mod hay datapack đổi), lúc đó sổ vẫn giữ nguyên chữ. */
	static ItemStack docMon(JsonElement x) {
		return ItemStack.CODEC.parse(may.registryAccess().createSerializationContext(JsonOps.INSTANCE), x).result().orElse(ItemStack.EMPTY);
	}

	// ---------- Tệp ----------
	static void mo(MinecraftServer s) {
		may = s;
		tat = false;
		dang.clear();
		song.clear();
		huy.clear();
		boSau.clear();
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dqboss.json");
		doc();
	}

	/** Chỉ cho bộ tự kiểm: chuyển sang sổ ở tệp khác rồi đọc nó; trả về tệp đang dùng trước đó. */
	static Path doiSo(Path moi) {
		Path cu = tep;
		tep = moi;
		doc();
		return cu;
	}

	/** Đọc sổ; bản trước thiếu trường nào thì coi như chưa có gì ở trường đó. */
	private static void doc() {
		cho.clear();
		no.clear();
		daHa.clear();
		quaCuoi.clear();
		chon.clear();
		hoan.clear();
		phatSach.clear();
		treo.clear(); // đọc sổ khác thì bộ nhớ là của sổ đó, không còn gì treo
		soChon = 0;
		lanTuNhien = System.currentTimeMillis();
		if (!Files.exists(tep)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			lanTuNhien = Math.min(o.get("lanTuNhien").getAsLong(), System.currentTimeMillis());
			if (o.has("hoan")) o.getAsJsonObject("hoan").entrySet().forEach(e -> hoan.put(UUID.fromString(e.getKey()), ds(e.getValue())));
			for (JsonElement x : o.getAsJsonArray("tran")) {
				JsonObject t = x.getAsJsonObject();
				Map<UUID, List<JsonElement>> le = new LinkedHashMap<>();
				if (t.has("leVat")) t.getAsJsonObject("leVat").entrySet().forEach(e -> le.put(UUID.fromString(e.getKey()), ds(e.getValue())));
				LoaiBoss l = LoaiBoss.theoMa(t.get("ma").getAsString());
				if (l == null) { // boss không còn nữa: trả lễ vật chứ không bỏ
					hoanLai(le);
					continue;
				}
				Map<UUID, Float> g = new HashMap<>();
				t.getAsJsonObject("gop").entrySet().forEach(e -> g.put(UUID.fromString(e.getKey()), e.getValue().getAsFloat()));
				Map<UUID, Integer> co = new HashMap<>();
				if (t.has("coMat")) t.getAsJsonObject("coMat").entrySet().forEach(e -> co.put(UUID.fromString(e.getKey()), e.getValue().getAsInt()));
				Map<UUID, Integer> chet = new HashMap<>();
				if (t.has("chet")) t.getAsJsonObject("chet").entrySet().forEach(e -> chet.put(UUID.fromString(e.getKey()), e.getValue().getAsInt()));
				JsonArray n = t.getAsJsonArray("nha");
				UUID id = UUID.fromString(t.get("id").getAsString());
				if (dang.containsKey(id)) continue; // trận đang sống giữ lễ vật của nó, chép thêm thì thành hai phần
				cho.put(id, new Cho(l, t.get("gd").getAsInt(), t.get("nguoi").getAsInt(), g, new Vec3(n.get(0).getAsDouble(), n.get(1).getAsDouble(), n.get(2).getAsDouble()), t.get("luc").getAsLong(), co, le, chet));
			}
			if (o.has("phatSach")) o.getAsJsonArray("phatSach").forEach(x -> phatSach.add(UUID.fromString(x.getAsString())));
			o.getAsJsonObject("no").entrySet().forEach(e -> e.getValue().getAsJsonArray().forEach(x -> {
				JsonObject y = x.getAsJsonObject();
				LoaiBoss l = LoaiBoss.theoMa(y.get("ma").getAsString());
				if (l != null) ghiNo(UUID.fromString(e.getKey()), new No(l, y.get("dau").getAsBoolean(), y.has("muc") ? PhanThuong.Muc.valueOf(y.get("muc").getAsString()) : null, y.has("sach") ? ds(y.get("sach")) : List.of()));
			}));
			o.getAsJsonObject("daHa").entrySet().forEach(e -> e.getValue().getAsJsonArray().forEach(x -> daHa.computeIfAbsent(e.getKey(), k -> new HashSet<>()).add(UUID.fromString(x.getAsString()))));
			if (o.has("quaCuoi")) o.getAsJsonObject("quaCuoi").entrySet().forEach(e -> e.getValue().getAsJsonObject().entrySet().forEach(x -> quaCuoi.computeIfAbsent(e.getKey(), k -> new HashMap<>()).put(UUID.fromString(x.getKey()), x.getValue().getAsLong())));
			if (o.has("chon")) o.getAsJsonObject("chon").entrySet().forEach(e -> e.getValue().getAsJsonArray().forEach(x -> {
				JsonObject y = x.getAsJsonObject();
				LoaiBoss l = LoaiBoss.theoMa(y.get("ma").getAsString());
				if (l != null) chon.computeIfAbsent(UUID.fromString(e.getKey()), k -> new ArrayList<>()).add(new Chon(y.get("id").getAsLong(), l, ds(y.get("sach"))));
			}));
			if (o.has("soChon")) soChon = o.get("soChon").getAsLong();
		} catch (Exception e) {
			DqBoss.LOG.error("[Boss] khong doc duoc {}, giu ban hong o .hong: {}", tep, e.toString());
			try {
				Files.copy(tep, tep.resolveSibling("dqboss.json.hong"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException x) {
				// không chép được thì thôi, lỗi gốc đã ghi ở trên
			}
		}
	}

	private static List<JsonElement> ds(JsonElement a) {
		List<JsonElement> ra = new ArrayList<>();
		a.getAsJsonArray().forEach(ra::add);
		return ra;
	}

	static void luu() {
		if (tep == null || tat) return;
		long nay = System.currentTimeMillis();
		hetHan();
		JsonObject o = new JsonObject();
		o.addProperty("lanTuNhien", lanTuNhien);
		JsonArray tr = new JsonArray();
		dang.values().stream().filter(t -> !t.raid).forEach(t -> tr.add(tran(t.id, t.loai, t.gd, t.nguoi, t.gop, t.nha, nay, t.coMat, t.leVat, t.suc.soLan())));
		cho.forEach((u, c) -> tr.add(tran(u, c.loai, c.gd, c.nguoi, c.gop, c.nha, c.luc, c.coMat, c.leVat, c.chet)));
		o.add("tran", tr);
		JsonObject n = new JsonObject();
		conGhi(no, t -> t.no).forEach((u, ds) -> {
			JsonArray a = new JsonArray();
			for (No x : ds) {
				JsonObject y = new JsonObject();
				y.addProperty("ma", x.loai.ma);
				y.addProperty("dau", x.dau);
				if (x.muc != null) y.addProperty("muc", x.muc.name());
				if (!x.sach.isEmpty()) y.add("sach", mang(x.sach));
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
		phatSach.stream().filter(u -> !treo.containsKey(u) || !treo.get(u).phatSach).forEach(u -> ps.add(u.toString()));
		o.add("phatSach", ps);
		JsonObject q = new JsonObject();
		quaCuoi.forEach((ma, m) -> {
			JsonObject x = new JsonObject();
			m.forEach((u, ngay) -> x.addProperty(u.toString(), ngay));
			q.add(ma, x);
		});
		o.add("quaCuoi", q);
		JsonObject ch = new JsonObject();
		conGhi(chon, t -> t.daLay).forEach((u, ds) -> {
			Treo dangTreo = treo.get(u);
			JsonArray a = new JsonArray();
			for (Chon x : ds.stream().sorted(Comparator.comparingLong(Chon::id)).toList()) {
				if (dangTreo != null && dangTreo.chonMoi.contains(x.id)) continue;
				JsonObject y = new JsonObject();
				y.addProperty("id", x.id);
				y.addProperty("ma", x.loai.ma);
				y.add("sach", mang(x.sach));
				a.add(y);
			}
			if (!a.isEmpty()) ch.add(u.toString(), a);
		});
		o.add("chon", ch);
		o.add("hoan", theoNguoi(conGhi(hoan, t -> t.hoan)));
		o.addProperty("soChon", soChon);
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

	private static JsonArray mang(List<JsonElement> ds) {
		JsonArray a = new JsonArray();
		ds.forEach(a::add);
		return a;
	}

	/** Bỏ ra phần lễ vật còn nằm trong túi trên đĩa (vừa trừ, túi chưa được ghi). */
	private static JsonObject theoNguoi(Map<UUID, List<JsonElement>> m) {
		JsonObject o = new JsonObject();
		m.forEach((u, ds) -> {
			Treo t = treo.get(u);
			JsonArray a = mang(t == null ? ds : ds.stream().filter(x -> !t.leVat.contains(x)).toList());
			if (!a.isEmpty()) o.add(u.toString(), a);
		});
		return o;
	}

	private static JsonObject tran(UUID id, LoaiBoss l, int gd, int nguoi, Map<UUID, Float> gop, Vec3 nha, long luc, Map<UUID, Integer> coMat, Map<UUID, List<JsonElement>> leVat, Map<UUID, Integer> chet) {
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
		JsonObject c = new JsonObject();
		coMat.forEach((u, so) -> c.addProperty(u.toString(), so));
		t.add("coMat", c);
		JsonObject h = new JsonObject();
		chet.forEach((u, so) -> h.addProperty(u.toString(), so));
		t.add("chet", h);
		t.add("leVat", theoNguoi(leVat));
		return t;
	}

	static boolean dangTat() {
		return tat;
	}

	/** Server tắt: ghi sổ, dọn quái phụ và vật trưng bày để không bị lưu vào thế giới. Boss ở lại, bật lên đánh tiếp. */
	static void dong() {
		chotHet(); // ngay sau đây game ghi túi mọi người
		tat = true;
		for (Tran t : List.copyOf(dang.values())) if (t.raid) t.ketThuc();
		else t.roi();
		don();
		dang.clear();
		song.clear();
	}
}
