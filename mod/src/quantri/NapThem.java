package quantri;

import dqchung.SuatTai;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dqchung.CongTac;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Nút "Nạp thêm công trình và boss" (trang quản trị, bản đồ, trang hướng dẫn): quét công trình theo lô, từng vùng 2048 khối, cộng dồn vào SoCongTrinh.
 * Vị trí tính từ hạt giống bằng chính luật đặt đang nạp (kể cả của mod, chiều mới), không nạp hay sinh chunk nào. Riêng chunk đã công bố là "đã tới" thì
 * đọc bản trên đĩa để biết công trình có thật; chunk khác chỉ ghi "đoán", kẻo đất vừa sinh lộ chỗ người đang đứng.
 * Công tắc "napthem" (tắt sẵn): tắt thì không đọc sổ, không quét, mọi đường trả lời "đang tắt", bản đồ dùng lượt quét quanh tâm như cũ; sổ trên đĩa để nguyên.
 * Chạy trên luồng nền của bản đồ, mỗi lát 40 ms rồi nhường; server chậm thì đứng chờ. Trang công khai mỗi lần chỉ được một lô nhỏ, cả server chung một giãn cách.
 */
final class NapThem {
	/** Bán kính (vùng) tự quét quanh tâm mỗi chiều khi có người mở bản đồ: 7 x 7 vùng, ít nhất 6.000 khối mỗi phía. */
	static final int NEN = 3;
	/** Trang công khai: số vùng một lô, trần thời gian tính của lô, giãn cách giữa hai lô, bán kính (vùng) xa nhất. */
	static final int LO_CHUNG = 9, XA_CHUNG = 10;
	static final long HAN_CHUNG = 90_000_000_000L, CACH_MS = 180_000;
	/** Quản trị: xa nhất khoảng 100.000 khối. */
	static final int XA_QT = 48;
	private static final long LAT = 40_000_000L, CHAM = 40_000_000L;
	/** Bộ có công trình tính lỗi thì vùng đó chưa coi là đã xét; quá số lần này trong một lần bật server thì thôi. */
	private static final int THU = 3;

	/** Thứ tự là thứ tự ưu tiên: lô công khai nhỏ và có trần nên đi trước. */
	enum Loai { CHUNG, QUANTRI, DOICHIEU, TUDONG }

	private record Bo(StructureSet set, int so) {}

	private record Cho(Bo bo, ChunkPos cp) {}

	/** Những thứ của một chiều. */
	private static final class Chieu {
		final String id;
		final ServerLevel w;
		final ChunkGeneratorStructureState state;
		final SoCongTrinh so;
		/** Tâm chiều (khối) và vùng chứa nó. */
		final int x, z, tx, tz;
		/** Đọc sổ hay nhận mặt bộ công trình bị lỗi: chiều này nghỉ tới lần bật server sau. */
		volatile boolean hong;
		/** Vị trí thành trì; lấy trên luồng chính ngay trước lô đầu tiên. */
		volatile Map<ConcentricRingsStructurePlacement, List<ChunkPos>> vong;
		// phần dưới chỉ luồng bản đồ đụng tới
		Map<Integer, Bo> bo = Map.of();
		Climate.Sampler sampler;

		Chieu(String id, ServerLevel w, SoCongTrinh so, int x, int z) {
			this.id = id;
			this.w = w;
			this.so = so;
			state = w.getChunkSource().getGeneratorState();
			this.x = x;
			this.z = z;
			tx = SoCongTrinh.vungCua(x);
			tz = SoCongTrinh.vungCua(z);
		}

		String ma(Structure s) {
			var id = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(s);
			return id == null ? "?" : id.toString();
		}
	}

	private static final class Lo {
		final Chieu c;
		final Loai loai;
		final ConcurrentLinkedDeque<Long> cho;
		final long batDau = System.currentTimeMillis();
		volatile int tong, xong, them;
		volatile long tinh;
		Quet dang;

		Lo(Chieu c, Loai loai, Collection<Long> vung) {
			this.c = c;
			this.loai = loai;
			cho = new ConcurrentLinkedDeque<>(vung);
			tong = cho.size();
		}
	}

	private final MinecraftServer server;
	private final ExecutorService luong, ghi;
	private final DaToi daToi;
	private final Map<String, Chieu> chieu = new LinkedHashMap<>();
	/** Khoá là chính danh sách này. */
	private final List<Lo> hang = new ArrayList<>();
	private boolean dangXep, daMoSo;
	private volatile boolean nhuong, dong, dungTuDong;
	private volatile JsonObject cuoi;
	private long lucChung;
	/** Bộ tự kiểm thay đồng hồ để khỏi chờ thật. */
	LongSupplier gio = System::currentTimeMillis;
	/** Bộ tự kiểm bật để mọi ứng viên đều ném lỗi. */
	volatile boolean thuLoi;
	/** "chiều vùng" -> số lần quét gặp công trình tính lỗi; chỉ luồng bản đồ đụng tới. */
	private final Map<String, Integer> lanLoi = new java.util.HashMap<>();

	/** Dựng trên luồng chính. */
	NapThem(MinecraftServer server, Collection<OBanDo.Chieu> cac, Path thuMuc, DaToi daToi, ExecutorService luong, ExecutorService ghi) {
		this.server = server;
		this.daToi = daToi;
		this.luong = luong;
		this.ghi = ghi;
		var sinh = server.getRespawnData().pos();
		for (var o : cac) {
			boolean chinh = o.w.dimension() == Level.OVERWORLD, nether = o.w.dimension() == Level.NETHER;
			int x = chinh ? sinh.getX() : nether ? sinh.getX() >> 3 : 0, z = chinh ? sinh.getZ() : nether ? sinh.getZ() >> 3 : 0;
			chieu.put(o.id, new Chieu(o.id, o.w, new SoCongTrinh(thuMuc.resolve(o.id.replaceAll("[^a-z0-9_.-]", "_") + ".json"), o.w.getSeed(), BanDo::coBoss), x, z));
		}
		moSo();
	}

	private static boolean tat() {
		return !CongTac.bat("napthem");
	}

	/** Luồng chính, mỗi nhịp: lần đầu thấy công tắc bật thì đọc sổ và nhận mặt các bộ công trình. */
	void moSo() {
		if (daMoSo || tat()) return;
		daMoSo = true;
		luong.execute(() -> chieu.values().forEach(this::chuanBi));
	}

	// ---------- Chuẩn bị: đọc sổ, nhận mặt các bộ công trình đang có ----------
	private void chuanBi(Chieu c) {
		try {
			long t0 = System.nanoTime();
			c.so.doc();
			c.sampler = c.state.randomState().createClimateSampler(SamplerContext.builder().build());
			byte[] dat = datHinh(c);
			Moogs moogs = moogs();
			Map<String, StructureSet> co = new LinkedHashMap<>();
			for (var h : c.state.possibleStructureSets()) {
				StructureSet s = h.value();
				// bộ chỉ toàn mảnh trang trí dày đặc thì bỏ hẳn, một mình nó nhiều hơn mọi thứ khác cộng lại
				if (s.structures().stream().allMatch(e -> BanDo.boKhiMo(c.ma(e.structure().value())))) continue;
				co.put(h.unwrapKey().map(k -> k.identifier().toString()).orElse("?") + "#" + dau(c, s, dat, moogs), s);
			}
			int[] so = c.so.soBo(List.copyOf(co.keySet()));
			Map<Integer, Bo> m = new LinkedHashMap<>();
			int i = 0;
			for (StructureSet s : co.values()) m.put(so[i], new Bo(s, so[i++]));
			c.bo = m;
			c.so.datHienTai(List.copyOf(co.keySet()));
			Bridge.LOG.info("[NapThem] {}: {} bo cong trinh, so co {} vung, {} vung thieu loai moi, chuan bi {} ms", c.id, co.size(), c.so.soVung(), c.so.soThieu(), (System.nanoTime() - t0) / 1_000_000);
		} catch (Throwable e) {
			c.hong = true;
			Bridge.LOG.error("[NapThem] khong chuan bi duoc {}", c.id, e);
		}
	}

	/** Dấu của địa hình một chiều, đo bằng mẫu: biome ở 2.048 điểm và độ cao ở 64 điểm. Cấu hình hay bản mới của mod sinh đất đổi biome là dấu đổi, không cần biết tệp nào. */
	private static byte[] datHinh(Chieu c) throws Exception {
		var d = MessageDigest.getInstance("SHA-256");
		try {
			var sinh = c.w.getChunkSource().getGenerator();
			var biome = sinh.getBiomeSource().createResolver(c.sampler);
			for (int i = 0; i < 1024; i++) {
				int x = ((i & 31) - 16) * 1531, z = ((i >> 5) - 16) * 1531;
				for (int y : new int[] {64, -24}) d.update(biome.getNoiseBiome(x >> 2, y >> 2, z >> 2).getRegisteredName().getBytes(StandardCharsets.UTF_8));
			}
			var cao = LevelHeightAccessor.create(c.w.getMinY(), c.w.getHeight());
			for (int i = 0; i < 64; i++) d.update((sinh.getFirstFreeHeight(((i & 7) - 4) * 3067, ((i >> 3) - 4) * 3067, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, cao, c.state.randomState()) + ",").getBytes(StandardCharsets.UTF_8));
		} catch (Exception e) { // chỉ mất khả năng tự nhận khi địa hình đổi
			Bridge.LOG.warn("[NapThem] {}: khong lay duoc mau dia hinh: {}", c.id, e.toString());
			return new byte[0];
		}
		return d.digest();
	}

	/** Phần cấu hình của MoogsStructureLib không có trong dữ liệu công trình: công trình bị tắt (kể cả khi nằm trong bộ của datapack nhà) và công trình gốc bị thay. */
	private record Moogs(java.util.Set<String> tat, String thay) {}

	private static Moogs moogs() {
		var tat = new java.util.HashSet<String>();
		var thay = new java.util.TreeSet<String>();
		Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("moogs_structures.json");
		try {
			if (java.nio.file.Files.exists(f)) {
				JsonObject o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(f)).getAsJsonObject();
				if (o.has("disabled_structures")) for (var e : o.getAsJsonArray("disabled_structures")) tat.add(e.getAsString());
				if (o.has("presets")) for (var m : o.getAsJsonObject("presets").entrySet()) for (var e : m.getValue().getAsJsonObject().entrySet()) thay.add(m.getKey() + "." + e.getKey() + "=" + e.getValue());
			}
		} catch (Exception e) {
			Bridge.LOG.warn("[NapThem] khong doc duoc {}: {}", f, e.toString());
		}
		return new Moogs(tat, thay.toString());
	}

	/** Dấu nội dung của một bộ: địa hình, luật đặt, công trình bên trong, biome được mọc. Đổi một trong các thứ đó là vị trí đổi, phải xét lại. */
	private static String dau(Chieu c, StructureSet s, byte[] dat, Moogs moogs) {
		try {
			return dauThat(c, s, dat, moogs);
		} catch (Exception e) { // codec của một mod lỗi: chỉ bộ đó mất khả năng tự nhận khi bị đổi
			Bridge.LOG.warn("[NapThem] {}: khong tinh duoc dau noi dung cua mot bo: {}", c.id, e.toString());
			return "?";
		}
	}

	private static String dauThat(Chieu c, StructureSet s, byte[] dat, Moogs moogs) throws Exception {
		var ops = RegistryOps.create(JsonOps.INSTANCE, c.w.registryAccess());
		var d = MessageDigest.getInstance("SHA-256");
		d.update(dat);
		d.update(moogs.thay.getBytes(StandardCharsets.UTF_8));
		for (var e : s.structures()) d.update((byte) (moogs.tat.contains(c.ma(e.structure().value())) ? 1 : 0));
		// luật đặt còn có phần không nằm trong dữ liệu (mod tắt công trình bằng tệp cấu hình): hỏi thử 256 chỗ
		if (s.placement() instanceof RandomSpreadStructurePlacement rs) {
			int kc = Math.max(1, rs.spacing());
			for (int i = 0; i < 256; i++) {
				ChunkPos cp = rs.getPotentialStructureChunk(c.state.getLevelSeed(), ((i & 15) - 8) * kc, ((i >> 4) - 8) * kc);
				d.update((byte) (rs.isStructureChunk(c.state, cp.x(), cp.z()) ? 1 : 0));
			}
		}
		d.update(chu(StructureSet.DIRECT_CODEC.encodeStart(ops, s)));
		for (var e : s.structures()) {
			Structure t = e.structure().value();
			d.update(chu(Structure.DIRECT_CODEC.encodeStart(ops, t)));
			t.biomes().stream().map(b -> b.unwrapKey().map(k -> k.identifier().toString()).orElse("?")).sorted().forEach(b -> d.update(b.getBytes(StandardCharsets.UTF_8)));
		}
		return HexFormat.of().formatHex(d.digest(), 0, 6);
	}

	private static byte[] chu(com.mojang.serialization.DataResult<com.google.gson.JsonElement> r) {
		return r.result().map(Object::toString).orElse("?").getBytes(StandardCharsets.UTF_8);
	}

	/** Luồng chính: vị trí vòng tròn đồng tâm do trò chơi dựng một lần rồi nhớ. */
	private static void layVong(Chieu c) {
		if (c.vong != null) return;
		Map<ConcentricRingsStructurePlacement, List<ChunkPos>> m = new LinkedHashMap<>();
		for (var h : c.state.possibleStructureSets()) {
			if (h.value().placement() instanceof ConcentricRingsStructurePlacement p) {
				var ds = c.state.getRingPositionsFor(p);
				if (ds != null) m.put(p, List.copyOf(ds));
			}
		}
		c.vong = m;
	}

	// ---------- Quét một vùng (luồng bản đồ) ----------
	private final class Quet {
		final Chieu c;
		final long k;
		final boolean doiChieu;
		/** Vùng trong sổ lúc bắt đầu; lô khác ghi đè giữa chừng thì phải làm lại. */
		final SoCongTrinh.Vung cu;
		final int[] boDaXet;
		final int congKhai, truoc;
		boolean docLoi;
		/** Bộ có công trình tính lỗi ở vùng này. */
		final java.util.Set<Integer> boLoi = new java.util.HashSet<>();
		final List<Cho> cho = new ArrayList<>();
		final List<int[]> dong;
		int i;

		/** doiChieu: chỉ soát lại chunk đã công bố là "đã tới"; không thì xét những bộ vùng này chưa xét. */
		Quet(Chieu c, long k, boolean doiChieu) {
			this.c = c;
			this.k = k;
			this.doiChieu = doiChieu;
			cu = c.so.vung(k);
			int[] co = c.so.hienTai();
			// chỉ ghi "đã xét" những bộ còn giữ dòng: bộ của bản cũ bị bỏ dòng thì lùi bản sẽ quét lại
			int[] giu = doiChieu ? java.util.Arrays.stream(cu.boDaXet()).filter(i -> java.util.Arrays.binarySearch(co, i) >= 0).toArray() : co;
			boDaXet = java.util.Arrays.equals(giu, co) ? co : giu;
			dong = c.so.dong(k);
			truoc = dong.size();
			int vx = ChunkPos.getX(k), vz = ChunkPos.getZ(k), c1 = vx * SoCongTrinh.CHUNK, d1 = vz * SoCongTrinh.CHUNK, n = SoCongTrinh.CHUNK;
			congKhai = daToi.demCong(c.id, c1 >> 5, d1 >> 5, n >> 5);
			for (int so : doiChieu ? boDaXet : c.so.thieu(k)) {
				Bo b = c.bo.get(so);
				if (b == null) continue;
				try {
					gom(b, c1, d1, n);
				} catch (Exception | LinkageError | StackOverflowError e) { // luật đặt của một mod lỗi: bỏ bộ đó ở vùng này, kẻo cả hàng đứng mãi trước nó
					boLoi.add(so);
					Bridge.LOG.warn("[NapThem] {}: bo qua mot bo o vung {} {}: {}", c.id, vx, vz, e.toString());
				}
			}
		}

		private void gom(Bo b, int c1, int d1, int n) {
			var p = b.set.placement();
			if (p instanceof RandomSpreadStructurePlacement rs) {
				int s = Math.max(1, rs.spacing());
				long seed = c.state.getLevelSeed();
				for (int a = Math.floorDiv(c1, s); a <= Math.floorDiv(c1 + n - 1, s); a++) {
					for (int e = Math.floorDiv(d1, s); e <= Math.floorDiv(d1 + n - 1, s); e++) them(b, rs.getPotentialStructureChunk(seed, a * s, e * s), c1, d1);
				}
			} else if (p instanceof ConcentricRingsStructurePlacement v) {
				for (ChunkPos cp : c.vong.getOrDefault(v, List.of())) them(b, cp, c1, d1);
			} else {
				for (int a = c1; a < c1 + n; a++) for (int e = d1; e < d1 + n; e++) them(b, new ChunkPos(a, e), c1, d1);
			}
		}

		private void them(Bo b, ChunkPos cp, int c1, int d1) {
			if (cp.x() < c1 || cp.x() >= c1 + SoCongTrinh.CHUNK || cp.z() < d1 || cp.z() >= d1 + SoCongTrinh.CHUNK) return;
			if (doiChieu && !daToi.coCong(c.id, cp.x(), cp.z())) return;
			if (b.set.placement().isStructureChunk(c.state, cp.x(), cp.z())) cho.add(new Cho(b, cp));
		}

		/** Trả false khi hết việc. */
		boolean buoc() {
			if (i >= cho.size()) return false;
			Cho x = cho.get(i++);
			LoiCongTrinh.lay();
			try {
				if (thuLoi) throw new StackOverflowError("thu");
				var vt = x.bo.set.placement().getLocatePos(x.cp);
				CompoundTag chunk = daToi.coCong(c.id, x.cp.x(), x.cp.z()) ? docChunk(x.cp) : null;
				List<String> co = new ArrayList<>();
				boolean that = chunk != null && BanDo.daQuaBuocCongTrinh(chunk);
				if (that) {
					CompoundTag starts = chunk.getCompoundOrEmpty("structures").getCompoundOrEmpty("starts");
					for (var e : x.bo.set.structures()) {
						String id = c.ma(e.structure().value());
						if (!starts.getCompoundOrEmpty(id).getListOrEmpty("Children").isEmpty()) co.add(id);
					}
				} else if (doiChieu) {
					return true; // đọc đĩa lỗi hoặc chunk chưa sinh tới bước công trình: giữ kết quả đoán
				} else {
					StructureStart s = x.bo.set.tryGenerateStartInChunk(c.w.getChunkSource().getGenerator(), c.w.registryAccess(), c.state, x.cp,
						LevelHeightAccessor.create(c.w.getMinY(), c.w.getHeight()), c.w.getServer().getStructureTemplateManager(), c.w.dimension(), c.sampler);
					if (LoiCongTrinh.lay()) boLoi.add(x.bo.so);
					if (s != null && !s.getPieces().isEmpty()) co.add(c.ma(s.getStructure()));
				}
				if (truoc > 0) dong.removeIf(d -> d[1] == x.bo.so && d[2] == vt.getX() && d[3] == vt.getZ());
				for (String id : co) if (!BanDo.boKhiMo(id)) dong.add(new int[] {c.so.soCt(id) * 2 + (that ? 1 : 0), x.bo.so, vt.getX(), vt.getZ()});
			} catch (Exception | LinkageError | StackOverflowError e) {
				boLoi.add(x.bo.so);
				Bridge.LOG.debug("[NapThem] bo qua chunk {}: {}", x.cp, e.toString());
			}
			return true;
		}

		private CompoundTag docChunk(ChunkPos cp) {
			try {
				return c.w.getChunkSource().chunkMap.read(cp).get(20, TimeUnit.SECONDS).orElse(null);
			} catch (Exception e) {
				docLoi = true;
				return null;
			}
		}
	}

	// ---------- Hàng lô ----------
	private void xep(Lo l) {
		synchronized (hang) {
			hang.add(l);
			hang.sort(java.util.Comparator.comparing(x -> x.loai)); // cùng loại giữ thứ tự vào
			if (dangXep) return;
			dangXep = true;
		}
		hen(0);
	}

	private void hen(long ms) {
		try {
			if (ms <= 0) luong.execute(this::lat);
			else CompletableFuture.delayedExecutor(ms, TimeUnit.MILLISECONDS, luong).execute(this::lat);
		} catch (RejectedExecutionException e) {
			// server đang tắt
		}
	}

	/** Một lát trên luồng bản đồ. Có người chơi thì nghỉ bằng lúc làm; ô bản đồ và người khác chen vào giữa hai lát. */
	private void lat() {
		Lo l;
		boolean boHet = tat();
		if (boHet) luuNen(); // vùng đang quét dở thì bỏ, những vùng đã xong thì ghi
		synchronized (hang) {
			if (boHet) hang.clear();
			l = dong || hang.isEmpty() ? null : hang.getFirst();
			if (l == null) {
				dangXep = false;
				return;
			}
		}
		nhuong = SuatTai.nhipNs(server) > CHAM;
		if (nhuong) {
			hen(1000);
			return;
		}
		long t0 = System.nanoTime();
		boolean con = true;
		try {
			while (con && System.nanoTime() - t0 < LAT) con = lam(l);
		} catch (Throwable e) {
			Bridge.LOG.error("[NapThem] lo {} o {} loi", l.loai, l.c.id, e);
			con = false;
		}
		l.tinh += System.nanoTime() - t0;
		if (!con) xongLo(l);
		hen(server.getPlayerCount() > 0 ? LAT / 1_000_000 : 0);
	}

	private boolean lam(Lo l) {
		if (l.dang == null) {
			if (l.loai == Loai.CHUNG && l.tinh > HAN_CHUNG) return false;
			Long k = l.cho.peek(); // còn trong hàng tới lúc xong: lô bị thay giữa chừng thì vùng này theo sang lô mới
			if (k == null) return false;
			if (l.loai == Loai.DOICHIEU ? l.c.so.vung(k) == null : !l.c.so.can(k)) { // lô khác vừa quét mất
				l.cho.poll();
				l.xong++;
				return true;
			}
			l.dang = new Quet(l.c, k, l.loai == Loai.DOICHIEU);
			return true;
		}
		if (l.dang.buoc()) return true;
		Quet q = l.dang;
		l.dang = null;
		if (l.c.so.vung(q.k) != q.cu) return true; // lô khác vừa ghi vùng này: xét lại từ bản mới
		l.cho.poll();
		int[] bo = q.boDaXet;
		if (!q.doiChieu && !q.boLoi.isEmpty()) {
			if (lanLoi.merge(l.c.id + " " + q.k, 1, Integer::sum) < THU) bo = java.util.Arrays.stream(bo).filter(i -> !q.boLoi.contains(i)).toArray();
			else Bridge.LOG.warn("[NapThem] {}: vung {} {} con {} bo cong trinh tinh loi sau {} lan, bo qua", l.c.id, ChunkPos.getX(q.k), ChunkPos.getZ(q.k), q.boLoi.size(), THU);
		}
		// đọc đĩa lỗi: lần đối chiếu sau phải soát lại vùng này
		l.c.so.ghi(q.k, bo, q.dong, !q.docLoi ? q.congKhai : q.doiChieu ? q.cu.congKhai() : 0);
		l.xong++;
		l.them += q.dong.size() - q.truoc;
		return true;
	}

	private void xongLo(Lo l) {
		synchronized (hang) {
			hang.remove(l);
		}
		long ms = System.currentTimeMillis() - l.batDau;
		if (l.loai != Loai.DOICHIEU || l.them != 0) {
			JsonObject o = moTa(l);
			o.addProperty("tinhMs", l.tinh / 1_000_000);
			o.addProperty("ms", ms);
			o.addProperty("luc", System.currentTimeMillis());
			cuoi = o;
			Bridge.LOG.info("[NapThem] xong lo {} {}: {}/{} vung, them {} cong trinh, tinh {} ms, tu luc xep {} ms", l.loai, l.c.id, l.xong, l.tong, l.them, l.tinh / 1_000_000, ms);
		}
		luuNen();
	}

	/** Gọi định kỳ và khi xong lô: ghi sổ ở luồng ghi tệp. */
	void luuNen() {
		for (Chieu c : chieu.values()) {
			if (!c.so.canLuu()) continue;
			try {
				ghi.execute(c.so::luu);
			} catch (RejectedExecutionException e) {
				return; // đang tắt: dong() ghi bản cuối
			}
		}
	}

	/** Gọi sau khi luồng bản đồ và luồng ghi đã dừng. */
	void ghiCuoi() {
		dong = true;
		chieu.values().forEach(c -> c.so.luu());
	}

	/** Luồng chính, lúc ảnh "đã tới" vừa đổi: soát lại những vùng có thêm chunk được công bố. */
	void doiChieu() {
		if (tat()) return;
		for (Chieu c : chieu.values()) if (c.so.soVung() > 0) layVong(c);
		luong.execute(() -> {
			for (Chieu c : chieu.values()) {
				if (c.vong == null || c.so.hienTai() == null) continue; // sổ trống, hoặc chưa biết đang có bộ nào
				List<Long> ds = c.so.cacVung().stream().filter(k -> {
					var v = c.so.vung(k);
					return daToi.demCong(c.id, ChunkPos.getX(k) * 4, ChunkPos.getZ(k) * 4, 4) > v.congKhai();
				}).toList();
				if (!ds.isEmpty()) xep(new Lo(c, Loai.DOICHIEU, ds));
			}
		});
	}

	// ---------- Yêu cầu từ trang ----------
	private Lo dangCo(Loai loai, Chieu c) {
		synchronized (hang) {
			return hang.stream().filter(l -> l.loai == loai && (c == null || l.c == c)).findFirst().orElse(null);
		}
	}

	private void khoi(Chieu c, Loai loai, Collection<Long> vung) {
		layVong(c);
		xep(new Lo(c, loai, vung));
	}

	/** Có người mở bản đồ: quét nốt phần quanh tâm và bù loại công trình mới cho mọi vùng đã quét. Tự hết việc nên bấm tải trang bao nhiêu lần cũng vậy. */
	private void tuBu(String id) {
		if (dungTuDong || dangCo(Loai.TUDONG, null) != null) return;
		for (Chieu c : id.isEmpty() ? chieu.values() : List.of(chieu.get(id))) {
			if (c.so.hienTai() == null) continue;
			var ds = new LinkedHashSet<>(c.so.chon(c.tx, c.tz, NEN, c.tx, c.tz, Integer.MAX_VALUE));
			if (c.so.soThieu() > 0) c.so.cacVung().stream().filter(c.so::can).forEach(ds::add);
			if (ds.isEmpty()) continue;
			khoi(c, Loai.TUDONG, ds);
			return;
		}
	}

	private String chieuHoi(JsonObject b) {
		String id = Bridge.str(b, "chieu");
		if (!id.isEmpty() && !chieu.containsKey(id)) throw new IllegalArgumentException("không có chiều " + id);
		return id;
	}

	private static JsonObject tuChoi(String loi) {
		JsonObject o = new JsonObject();
		o.addProperty("ok", false);
		o.addProperty("loi", loi);
		return o;
	}

	private static JsonObject dangTat() {
		JsonObject o = new JsonObject();
		o.addProperty("mo", false);
		o.addProperty("tat", true);
		return o;
	}

	private static JsonObject chuaSan(Chieu c) {
		return tuChoi(c.hong ? "Không đọc được công trình của chiều này, xem nhật ký server." : "Server vừa bật, đang đọc sổ công trình. Bấm lại sau vài giây.");
	}

	private long conCho() {
		return lucChung == 0 ? 0 : Math.max(0, (lucChung + CACH_MS - gio.getAsLong() + 999) / 1000);
	}

	/** /bando/nap, luồng chính. */
	JsonObject nap(JsonObject b, boolean ck, boolean mo) {
		if (tat()) {
			JsonObject o = tuChoi(ck ? "Chủ server đang tắt phần nạp thêm công trình." : "Nạp thêm công trình đang tắt. Bật khoá napthem ở tab Công tắc.");
			o.add("so", dangTat());
			return o;
		}
		String id = chieuHoi(b);
		if (ck && !mo) return tuChoi("Chủ server đang tắt phần xem trước vùng chưa tới nên không nạp thêm được.");
		JsonObject o = ck ? napChung(b, id) : Bridge.str(b, "viec").equals("dung") ? dung() : napQuanTri(b, id);
		o.add("so", so(b, ck, mo));
		return o;
	}

	private JsonObject napChung(JsonObject b, String id) {
		JsonObject o = new JsonObject();
		o.addProperty("ok", true);
		if (dangCo(Loai.CHUNG, null) != null) {
			o.addProperty("gop", true);
			return o;
		}
		if (conCho() > 0) return tuChoi("Vừa có người nạp một lô. Đợi " + conCho() + " giây nữa rồi bấm lại.");
		Chieu c = null;
		List<Long> ds = List.of();
		if (!id.isEmpty()) {
			c = chieu.get(id);
			boolean coTam = b.has("x") && b.has("z");
			int gx = coTam ? Math.clamp(SoCongTrinh.vungCua(BanDo.toaDo(b, "x")), c.tx - XA_CHUNG, c.tx + XA_CHUNG) : c.tx;
			int gz = coTam ? Math.clamp(SoCongTrinh.vungCua(BanDo.toaDo(b, "z")), c.tz - XA_CHUNG, c.tz + XA_CHUNG) : c.tz;
			ds = c.so.chon(c.tx, c.tz, XA_CHUNG, gx, gz, LO_CHUNG);
		} else {
			// trang hướng dẫn: chiều nào đang quét hẹp nhất thì nới chiều đó
			for (Chieu x : chieu.values()) {
				if (x.so.hienTai() == null || c != null && x.so.vongDu(x.tx, x.tz) >= c.so.vongDu(c.tx, c.tz)) continue;
				var y = x.so.chon(x.tx, x.tz, XA_CHUNG, x.tx, x.tz, LO_CHUNG);
				if (y.isEmpty()) continue;
				c = x;
				ds = y;
			}
		}
		if (c != null && c.so.hienTai() == null) return chuaSan(c);
		if (c == null) for (Chieu x : chieu.values()) if (x.so.hienTai() == null && !x.hong) return chuaSan(x);
		if (ds.isEmpty()) {
			o = tuChoi("Đã quét hết khoảng " + (XA_CHUNG * SoCongTrinh.CANH / 1000) + ".000 khối quanh tâm, phần trang này được quét. Muốn xa hơn thì nạp ở trang quản trị.");
			o.addProperty("het", true);
			return o;
		}
		lucChung = gio.getAsLong();
		khoi(c, Loai.CHUNG, ds);
		o.addProperty("vung", ds.size());
		return o;
	}

	private JsonObject napQuanTri(JsonObject b, String id) {
		int bk = Math.clamp(Math.ceilDiv(Bridge.so(b, "r", 6000), SoCongTrinh.CANH), 1, XA_QT), tong = 0;
		// mọi chiều: chờ đọc sổ xong hết rồi mới xếp, kẻo có chiều bị bỏ mà người bấm không biết
		if (id.isEmpty()) for (Chieu c : chieu.values()) if (c.so.hienTai() == null && !c.hong) return chuaSan(c);
		dungTuDong = false;
		for (Chieu c : id.isEmpty() ? chieu.values() : List.of(chieu.get(id))) {
			if (c.so.hienTai() == null) {
				if (id.isEmpty()) continue;
				return chuaSan(c);
			}
			boolean coTam = !id.isEmpty() && b.has("x") && b.has("z");
			int gx = coTam ? Math.clamp(SoCongTrinh.vungCua(BanDo.toaDo(b, "x")), c.tx - XA_QT, c.tx + XA_QT) : c.tx;
			int gz = coTam ? Math.clamp(SoCongTrinh.vungCua(BanDo.toaDo(b, "z")), c.tz - XA_QT, c.tz + XA_QT) : c.tz;
			var ds = new LinkedHashSet<>(c.so.chon(gx, gz, bk, gx, gz, Integer.MAX_VALUE));
			if (ds.isEmpty()) continue;
			tong += ds.size();
			// bấm nhiều lần: lô cũ cùng chiều nhập vào lô mới
			synchronized (hang) {
				for (Lo l : List.copyOf(hang)) {
					if (l.loai != Loai.QUANTRI || l.c != c) continue;
					hang.remove(l);
					ds.addAll(l.cho);
				}
			}
			khoi(c, Loai.QUANTRI, ds);
		}
		if (tong == 0) return tuChoi("Phạm vi này đã quét đủ mọi loại công trình. Chọn phạm vi rộng hơn để nạp thêm.");
		JsonObject o = new JsonObject();
		o.addProperty("ok", true);
		o.addProperty("vung", tong);
		return o;
	}

	private JsonObject dung() {
		dungTuDong = true; // tới lần bấm nạp sau hoặc lần bật server sau
		synchronized (hang) {
			hang.removeIf(l -> l.loai != Loai.DOICHIEU);
		}
		luuNen();
		JsonObject o = new JsonObject();
		o.addProperty("ok", true);
		o.addProperty("daDung", true);
		return o;
	}

	private static JsonObject moTa(Lo l) {
		JsonObject o = new JsonObject();
		o.addProperty("loai", l.loai.name().toLowerCase(java.util.Locale.ROOT));
		o.addProperty("chieu", l.c.id);
		o.addProperty("xong", l.xong);
		o.addProperty("tong", l.tong);
		o.addProperty("them", l.them);
		return o;
	}

	/** /bando/so, luồng chính: đã quét tới đâu, lô đang chạy, còn bao lâu mới bấm tiếp được. */
	JsonObject so(JsonObject b, boolean ck, boolean mo) {
		if (tat()) return dangTat();
		String id = chieuHoi(b);
		JsonObject o = new JsonObject();
		o.addProperty("mo", !ck || mo);
		if (ck && !mo) return o;
		tuBu(id);
		JsonArray a = new JsonArray();
		for (Chieu c : chieu.values()) {
			JsonObject m = new JsonObject();
			m.addProperty("chieu", c.id);
			m.addProperty("ban", c.so.ban());
			m.addProperty("vung", c.so.soVung());
			m.addProperty("thieu", c.so.soThieu());
			m.addProperty("ct", c.so.soCt());
			m.addProperty("boss", c.so.soBoss());
			m.addProperty("xa", xa(c));
			if (c.so.hienTai() == null) m.addProperty("cho", true);
			a.add(m);
		}
		o.add("chieu", a);
		JsonArray ds = new JsonArray();
		synchronized (hang) {
			for (Lo l : hang) if (l.loai != Loai.DOICHIEU) ds.add(moTa(l));
		}
		o.add("lo", ds);
		o.addProperty("nhuong", nhuong && !ds.isEmpty());
		o.addProperty("dung", dungTuDong);
		o.addProperty("choGiay", conCho());
		if (cuoi != null) o.add("cuoi", cuoi);
		return o;
	}

	/** Bán kính (khối) quanh tâm đã quét đủ: từ tâm tới mép gần nhất của khối vùng đã đủ. */
	private static int xa(Chieu c) {
		int v = c.so.vongDu(c.tx, c.tz), n = SoCongTrinh.CANH;
		return v == 0 ? 0 : Math.min(Math.min(c.x - (c.tx - v + 1) * n, (c.tx + v) * n - c.x), Math.min(c.z - (c.tz - v + 1) * n, (c.tz + v) * n - c.z));
	}

	/** Mức 0: ô 4.096 khối, mọi công trình. Mức 1: ô 16.384 khối, chỉ nơi có boss và cấp 4 trở lên, cho lúc thu nhỏ. */
	static int canhO(int muc) {
		return muc == 0 ? 2 : 8;
	}

	/** /bando/ct, luồng HTTP: công trình trong một ô. */
	JsonObject ct(JsonObject b, boolean ck, boolean mo) {
		if (tat()) return dangTat();
		JsonObject o = new JsonObject();
		o.addProperty("mo", !ck || mo);
		if (ck && !mo) return o;
		Chieu c = chieu.get(Bridge.str(b, "chieu"));
		if (c == null) throw new IllegalArgumentException("không có chiều " + Bridge.str(b, "chieu"));
		int muc = Bridge.so(b, "muc", 0) == 0 ? 0 : 1, n = canhO(muc), tx = Math.clamp(Bridge.so(b, "tx", 0), -20_000, 20_000), tz = Math.clamp(Bridge.so(b, "tz", 0), -20_000, 20_000);
		o.addProperty("ban", c.so.ban());
		Map<String, Integer> loai = new LinkedHashMap<>();
		JsonArray ds = new JsonArray();
		int quet = 0;
		for (int i = 0; i < n * n; i++) {
			long k = SoCongTrinh.khoa(tx * n + i % n, tz * n + i / n);
			if (c.so.vung(k) == null) continue;
			quet++;
			c.so.duyet(k, (id, x, z, that) -> {
				if (muc == 1 && !BanDo.coBoss(id) && BanDo.cap(id) < 4) return;
				JsonArray m = new JsonArray(4);
				m.add(loai.computeIfAbsent(id, y -> loai.size()));
				m.add(x);
				m.add(z);
				m.add(that ? 1 : 0);
				ds.add(m);
			});
		}
		JsonArray l = new JsonArray();
		for (String id : loai.keySet()) {
			JsonObject m = new JsonObject();
			m.addProperty("id", id);
			m.addProperty("ten", BanDo.ten(id));
			m.addProperty("nhom", BanDo.nhom(id, c.id));
			m.addProperty("cap", BanDo.cap(id));
			m.addProperty("boss", BanDo.coBoss(id));
			l.add(m);
		}
		o.add("loai", l);
		o.add("ds", ds);
		o.addProperty("quet", quet);
		o.addProperty("tong", n * n);
		return o;
	}

	private static final class Gom {
		int so, x, z;
		long gan = Long.MAX_VALUE;
	}

	/** /bando/ds, luồng HTTP, cho trang hướng dẫn: mỗi loại công trình một dòng kèm chỗ gần tâm nhất, và danh sách boss kèm nơi gặp. */
	JsonObject ds(boolean ck, boolean moCk) {
		boolean tat = tat(), mo = !tat && (!ck || moCk);
		JsonObject o = tat ? dangTat() : new JsonObject();
		o.addProperty("mo", mo);
		JsonArray ct = new JsonArray();
		// lấy trước khi duyệt: trang so với số bản ở /bando/so để biết danh sách này đã cũ
		String ban = mo ? String.join(",", chieu.values().stream().map(c -> "" + c.so.ban()).toList()) : "";
		if (mo) {
			for (Chieu c : chieu.values()) {
				Map<String, Gom> m = new LinkedHashMap<>();
				long gx = c.x, gz = c.z;
				for (long k : c.so.cacVung()) {
					c.so.duyet(k, (id, x, z, that) -> {
						Gom g = m.computeIfAbsent(id, y -> new Gom());
						g.so++;
						long xa = (x - gx) * (x - gx) + (z - gz) * (z - gz);
						if (xa >= g.gan) return;
						g.gan = xa;
						g.x = x;
						g.z = z;
					});
				}
				m.forEach((id, g) -> {
					JsonArray a = new JsonArray(8);
					a.add(id);
					a.add(BanDo.ten(id));
					a.add(BanDo.cap(id));
					a.add(BanDo.coBoss(id) ? 1 : 0);
					a.add(c.id);
					a.add(g.so);
					a.add(g.x);
					a.add(g.z);
					ct.add(a);
				});
			}
		}
		o.add("ct", ct);
		o.addProperty("ban", ban);
		o.add("boss", BanDo.dsBoss());
		return o;
	}

	/** Cho bộ tự kiểm: sổ của một chiều. */
	SoCongTrinh soCua(String id) {
		return chieu.get(id).so;
	}

	/** Tâm một chiều (khối). */
	int[] tam(String id) {
		return new int[] {chieu.get(id).x, chieu.get(id).z};
	}

	int soLo() {
		synchronized (hang) {
			return hang.size();
		}
	}
}
