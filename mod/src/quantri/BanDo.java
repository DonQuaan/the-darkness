package quantri;

import dqchung.SuatTai;
import com.google.gson.JsonArray;
import dqchung.CongTac;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Bản đồ của trang quản trị và trang bạn bè, tính bằng chính bộ sinh thế giới đang chạy (kể cả biome, công trình của mod, datapack).
 * Lớp nền ở OBanDo, quái ở Nhiet, vùng đã tới ở DaToi; ở đây là công trình, điểm, và một luồng nền ưu tiên thấp dùng chung.
 * Công trình: ứng viên tính theo seed, gần tâm trước; chunk đã sinh thì lấy theo dữ liệu chunk. Việc dài tự cắt đoạn để mọi người cùng được phục vụ.
 * Ứng viên dùng chính StructureSet.tryGenerateStartInChunk như lúc sinh thế giới, không đụng StructureManager hay StructureCheck của server.
 */
final class BanDo {
	static final int R_TOI_DA = 8000;
	private static final int TOI_DA = 6000;
	/** Số lượt quét của quản trị giữ cùng lúc: mấy người xem vùng khác nhau không huỷ việc của nhau. */
	private static final int VIEC_TOI_DA = 4;
	private static final long CU_MS = 600_000;

	/** Một công trình tìm thấy. */
	record CongTrinh(String id, int x, int z, boolean daSinh) {}

	private record Cho(int bo, ChunkPos cp, double xa) {}

	private final class Viec implements Runnable {
		final ServerLevel w;
		final String chieu;
		final int x, z, r;
		/** Việc của trang bạn bè. */
		final boolean congKhai;
		/** Trang bạn bè đang mở cả bản đồ (công tắc bandomo); không thì việc công khai chỉ xét chunk đã có người tới. */
		final boolean moHet;
		final long luc = System.currentTimeMillis();
		final List<CongTrinh> ds = new CopyOnWriteArrayList<>();
		final ChunkGeneratorStructureState state;
		final Map<ConcentricRingsStructurePlacement, List<ChunkPos>> vong = new LinkedHashMap<>();
		volatile boolean huy, xong, cat;
		volatile int lam, tong = 1;
		// phần dưới chỉ luồng bản đồ đụng tới
		private List<StructureSet> bo;
		private List<Cho> cho;
		private Climate.Sampler sampler;

		Viec(ServerLevel w, int x, int z, int r, boolean congKhai, boolean moHet) {
			this.w = w;
			this.chieu = w.dimension().identifier().toString();
			this.x = x;
			this.z = z;
			this.r = r;
			this.congKhai = congKhai;
			this.moHet = moHet;
			this.state = w.getChunkSource().getGeneratorState();
			// vị trí thành trì (vòng tròn đồng tâm) lấy trên luồng chính, nơi trò chơi dựng bảng này
			for (var h : state.possibleStructureSets()) {
				if (h.value().placement() instanceof ConcentricRingsStructurePlacement p) {
					var ds = state.getRingPositionsFor(p);
					if (ds != null) vong.put(p, List.copyOf(ds));
				}
			}
		}

		@Override
		public void run() {
			if (huy) return;
			try {
				nhuong();
				if (cho == null) gom();
				long han = System.nanoTime() + 50_000_000L;
				while (!huy && lam < cho.size() && ds.size() < TOI_DA) {
					xet(cho.get(lam));
					lam++;
					if (System.nanoTime() > han) {
						luong.execute(this); // xếp lại cuối hàng cho ô bản đồ và người khác chen vào
						return;
					}
				}
				cat = lam < cho.size();
				xong = !huy;
			} catch (CancellationException | RejectedExecutionException e) {
				// server đang tắt
			} catch (Throwable e) {
				Bridge.LOG.error("[BanDo] quet loi", e);
				xong = true;
			}
		}

		/** Chọn chunk sẽ xét: lọc theo luật đặt ngay từ đầu, kẻo mỏ bỏ hoang (spacing 1) đẻ cả triệu bản ghi. */
		private void gom() {
			bo = state.possibleStructureSets().stream().map(h -> h.value()).toList();
			cho = new ArrayList<>();
			int c1 = (x - r) >> 4, c2 = (x + r) >> 4, d1 = (z - r) >> 4, d2 = (z + r) >> 4;
			long seed = state.getLevelSeed();
			for (int i = 0; i < bo.size() && !huy; i++) {
				var p = bo.get(i).placement();
				if (p instanceof RandomSpreadStructurePlacement rs) {
					int s = Math.max(1, rs.spacing());
					for (int a = Math.floorDiv(c1, s); a <= Math.floorDiv(c2, s) && !huy; a++) {
						for (int b = Math.floorDiv(d1, s); b <= Math.floorDiv(d2, s); b++) them(i, rs.getPotentialStructureChunk(seed, a * s, b * s));
						nhuong();
					}
				} else if (p instanceof ConcentricRingsStructurePlacement v) {
					for (ChunkPos cp : vong.getOrDefault(v, List.of())) them(i, cp);
				} else {
					// kiểu đặt riêng của mod: hỏi từng chunk, chỉ trong bán kính nhỏ cho đỡ tốn
					for (int a = Math.max(c1, (x >> 4) - 128); a <= Math.min(c2, (x >> 4) + 128) && !huy; a++) {
						for (int b = Math.max(d1, (z >> 4) - 128); b <= Math.min(d2, (z >> 4) + 128); b++) them(i, new ChunkPos(a, b));
						nhuong();
					}
				}
			}
			cho.sort(Comparator.comparingDouble(Cho::xa));
			tong = Math.max(1, cho.size());
			sampler = state.randomState().createClimateSampler(SamplerContext.builder().build());
		}

		private void them(int i, ChunkPos cp) {
			if (Math.abs(cp.getMiddleBlockX() - x) > r || Math.abs(cp.getMiddleBlockZ() - z) > r) return;
			if (congKhai && !moHet && !daToi.coCong(chieu, cp.x(), cp.z())) return;
			if (!bo.get(i).placement().isStructureChunk(state, cp.x(), cp.z())) return;
			cho.add(new Cho(i, cp, xepHang(Math.hypot(cp.getMiddleBlockX() - x, cp.getMiddleBlockZ() - z), moHet, moHet && daToi.coCong(chieu, cp.x(), cp.z()))));
		}

		private void xet(Cho c) {
			try {
				String nho = c.bo + "@" + chieu + "@" + c.cp.x() + "," + c.cp.z();
				// mở cả bản đồ: chunk ngoài vùng công khai chỉ đoán theo seed, chunk vừa sinh trên đĩa lộ chỗ người đang đứng
				CompoundTag chunk = moHet && !daToi.coCong(chieu, c.cp.x(), c.cp.z()) ? null : docChunk(c.cp);
				List<CongTrinh> kq;
				boolean that = chunk != null && daQuaBuocCongTrinh(chunk);
				if (that) {
					kq = trongChunk(chunk, bo.get(c.bo), c.cp);
				} else if ((kq = daTinh.get(nho)) == null) {
					// chỉ nhớ kết quả tính theo seed; chunk đã sinh thì lần nào cũng đọc lại
					kq = List.of();
					ChunkGenerator sinh = w.getChunkSource().getGenerator();
					StructureTemplateManager mau = w.getServer().getStructureTemplateManager();
					LevelHeightAccessor cao = LevelHeightAccessor.create(w.getMinY(), w.getHeight());
					StructureStart s = bo.get(c.bo).tryGenerateStartInChunk(sinh, w.registryAccess(), state, c.cp, cao, mau, w.dimension(), sampler);
					if (s != null && !s.getPieces().isEmpty()) {
						var vt = bo.get(c.bo).placement().getLocatePos(c.cp);
						kq = List.of(new CongTrinh(ma(s.getStructure()), vt.getX(), vt.getZ(), false));
					}
					if (daTinh.size() > 200_000) daTinh.clear();
					daTinh.put(nho, kq);
				}
				if (moHet) kq = kq.stream().filter(t -> !boKhiMo(t.id)).toList();
				if (congKhai) capNhat(bo.get(c.bo), c.cp, kq, that);
				else ds.addAll(kq);
			} catch (Exception e) {
				Bridge.LOG.debug("[BanDo] bo qua chunk {}: {}", c.cp, e.toString());
			}
		}

		/** Bản công khai mang theo danh sách của lượt trước: sửa tại chỗ (giữ thứ tự cho `tu`), bỏ dấu đoán theo seed mà chunk thật không có. */
		private void capNhat(StructureSet bo, ChunkPos cp, List<CongTrinh> kq, boolean that) {
			var vt = bo.placement().getLocatePos(cp);
			if (that) {
				var cuaBo = bo.structures().stream().map(e -> ma(e.structure().value())).toList();
				ds.removeIf(u -> u.x == vt.getX() && u.z == vt.getZ() && cuaBo.contains(u.id) && !kq.contains(new CongTrinh(u.id, u.x, u.z, true)));
			}
			for (CongTrinh t : kq) {
				int i = 0;
				while (i < ds.size() && !(ds.get(i).x == t.x && ds.get(i).z == t.z && ds.get(i).id.equals(t.id))) i++;
				if (i == ds.size()) ds.add(t);
				else if (t.daSinh && !ds.get(i).daSinh) ds.set(i, t);
			}
		}

		private String ma(Structure s) {
			Identifier id = w.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(s);
			return id == null ? "?" : id.toString();
		}

		private CompoundTag docChunk(ChunkPos cp) {
			try {
				return w.getChunkSource().chunkMap.read(cp).get(20, TimeUnit.SECONDS).orElse(null);
			} catch (Exception e) {
				return null;
			}
		}

		/** Công trình thật sự bắt đầu ở chunk đã sinh này, thuộc bộ đang xét. */
		private List<CongTrinh> trongChunk(CompoundTag chunk, StructureSet bo, ChunkPos cp) {
			CompoundTag starts = chunk.getCompoundOrEmpty("structures").getCompoundOrEmpty("starts");
			List<CongTrinh> kq = new ArrayList<>();
			var vt = bo.placement().getLocatePos(cp);
			for (var e : bo.structures()) {
				String id = ma(e.structure().value());
				// công trình thật luôn có mảnh; bản không sinh được thì không có
				if (!starts.getCompoundOrEmpty(id).getListOrEmpty("Children").isEmpty()) kq.add(new CongTrinh(id, vt.getX(), vt.getZ(), true));
			}
			return kq;
		}
	}

	static boolean daQuaBuocCongTrinh(CompoundTag t) {
		String s = t.getStringOr("status", t.getStringOr("Status", ""));
		return !s.isEmpty() && !s.endsWith("empty");
	}

	/** Thứ tự xét: gần trước. Mở cả bản đồ thì vùng đã tới đi hết rồi mới tới phần còn lại, kẻo chạm trần TOI_DA mà thiếu chỗ đã khám phá. */
	static double xepHang(double xa, boolean moHet, boolean daToi) {
		return moHet && !daToi ? xa + 1e9 : xa;
	}

	/** Trang trí cấp 0 dày đặc, mở cả bản đồ thì một mình nó đã lấp đầy trần. */
	static boolean boKhiMo(String id) {
		return id.startsWith("formationsnether:ore_shard");
	}

	/** Lượt mở bị cắt vì trần mà chép sang thì lượt sau đầy sẵn, không xét thêm được gì. */
	static boolean chepCu(boolean moHet, boolean biCat) {
		return !(moHet && biCat);
	}

	private final MinecraftServer server;
	/** Chiều hiện trên bản đồ; dựng một lần trên luồng chính, sau đó chỉ đọc. */
	private final Map<String, OBanDo.Chieu> cacChieu = new LinkedHashMap<>();
	private final Map<String, List<CongTrinh>> daTinh = new ConcurrentHashMap<>();
	private final ExecutorService luong = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "quantri-bando");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	/** Ghi tệp ở luồng riêng: luồng bản đồ đứng chờ không hạn khi server chậm, đúng lúc dễ sập và cần lưu nhất. */
	private final ExecutorService ghi = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "quantri-ghi");
		t.setDaemon(true);
		return t;
	});
	final DaToi daToi;
	private final OBanDo nen;
	private final Nhiet nhiet;
	/** Nút nạp thêm công trình: sổ cộng dồn, quét theo lô. */
	final NapThem nap;
	private final LinkedHashMap<String, Viec> viec = new LinkedHashMap<>(16, 0.75f, true);
	private final Map<String, Viec> viecChung = new HashMap<>();
	private final Object motDiem = new Object();

	/** Dựng trên luồng chính lúc server đã mở xong. */
	BanDo(MinecraftServer server) {
		this.server = server;
		Path goc = server.getWorldPath(LevelResource.ROOT);
		daToi = new DaToi(goc.resolve("quantri/datoi.json"));
		soDuAn = goc.resolve("quantri/duan.json");
		nhiet = new Nhiet(goc.resolve("quantri/nhiet.json"), homNay());
		nen = new OBanDo(luong, this::nhuong, daToi);
		for (ServerLevel l : server.getAllLevels()) {
			Identifier id = l.dimension().identifier();
			if (id.getNamespace().equals("mcendgame") || id.toString().equals("thapdem:san")) continue; // phòng dungeon dựng tạm và chiều sân đấu của 2.0, không phải thế giới để xem
			cacChieu.put(id.toString(), new OBanDo.Chieu(l));
			daToi.xepNapCu(id.toString(), goc.resolve("dimensions/" + id.getNamespace() + "/" + id.getPath() + "/region"), l.getChunkSource().chunkScanner());
		}
		nap = new NapThem(server, cacChieu.values(), goc.resolve("quantri/congtrinh"), daToi, luong, ghi);
		luong.execute(this::napCu);
		ServerTickEvents.END_SERVER_TICK.register(this::moiTick);
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (e instanceof ServerPlayer p) nhiet.chet(p.level().dimension().identifier().toString(), p.getBlockX(), p.getBlockZ());
		});
	}

	void dong() {
		viec.values().forEach(v -> v.huy = true);
		viecChung.values().forEach(v -> v.huy = true);
		luong.shutdownNow();
		ghi.shutdown();
		try {
			luong.awaitTermination(5, TimeUnit.SECONDS);
			ghi.awaitTermination(5, TimeUnit.SECONDS); // đợi lượt ghi dở xong rồi mới ghi bản cuối
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		daToi.luu();
		nap.ghiCuoi();
		DaToi.ghiAnToan(nhiet.file(), nhiet.json());
	}

	/** Server đang chậm thì luồng bản đồ đứng chờ. */
	private void nhuong() {
		while (SuatTai.nhipNs(server) > 40_000_000L) {
			try {
				Thread.sleep(1000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new CancellationException();
			}
		}
	}

	private void napCu() {
		try {
			nhuong();
			if (daToi.napCu()) luong.execute(this::napCu);
		} catch (CancellationException | RejectedExecutionException e) {
			// server đang tắt, lần sau làm tiếp
		} catch (Throwable e) {
			Bridge.LOG.error("[DaToi] lay lich su cu loi", e);
		}
	}

	private long homNay() {
		return Math.floorDiv(server.overworld().getOverworldClockTime(), 24000L);
	}

	private void moiTick(MinecraftServer s) {
		int t = s.getTickCount();
		if (t % 20 != 0 || luong.isShutdown()) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			String chieu = p.level().dimension().identifier().toString();
			if (!p.isSpectator() && cacChieu.containsKey(chieu)) daToi.quanh(chieu, p.getBlockX() >> 4, p.getBlockZ() >> 4, s.getPlayerList().getViewDistance());
		}
		if (t % 600 == 0) {
			nhiet.sangNgay(homNay());
			cacChieu.values().forEach(c -> nhiet.ghi(c.w, c.id));
		}
		nap.moSo();
		boolean doiAnh = daToi.xoay(System.currentTimeMillis());
		if (doiAnh) {
			nhiet.xoay(daToi);
			nap.doiChieu();
		}
		if (doiAnh || t % 1200 == 0) {
			ghi.execute(daToi::luu);
			nap.luuNen();
		}
		if (doiAnh || t % 6000 == 0) {
			String chu = nhiet.json();
			ghi.execute(() -> DaToi.ghiAnToan(nhiet.file(), chu));
		}
	}

	// ---------- Yêu cầu từ Worker ----------
	/** Thiếu hay là false/0/rỗng mới là quản trị; giá trị lạ coi như công khai cho chắc. */
	private static boolean congKhai(JsonObject b) {
		var v = b.get("congKhai");
		if (v == null || v.isJsonNull()) return false;
		String s = v.getAsString();
		return !(s.isEmpty() || s.equals("false") || s.equals("0"));
	}

	/** Trang công khai được xem cả vùng chưa ai tới; người chơi, căn cứ, chỗ chết vẫn giấu. */
	private static boolean moHet(JsonObject b) {
		return congKhai(b) && CongTac.bat("bandomo");
	}

	private OBanDo.Chieu chieu(JsonObject b) {
		String id = Bridge.str(b, "chieu");
		var c = cacChieu.get(id.isEmpty() ? "minecraft:overworld" : id);
		if (c == null) throw new IllegalArgumentException("không có chiều " + id);
		return c;
	}

	static int toaDo(JsonObject b, String k) {
		return Math.clamp(Bridge.so(b, k, 0), -29_999_999, 29_999_999);
	}

	private JsonArray chieuCo() {
		JsonArray a = new JsonArray();
		cacChieu.keySet().forEach(a::add);
		return a;
	}

	private JsonObject diemSinh() {
		JsonObject o = new JsonObject();
		var p = server.getRespawnData().pos();
		o.addProperty("x", p.getX());
		o.addProperty("z", p.getZ());
		return o;
	}

	private static void canCu(JsonArray a, String chieu) {
		for (int[] v : VungBaoVe.cacVung(chieu)) {
			JsonObject m = new JsonObject();
			m.addProperty("chieu", chieu);
			m.addProperty("x1", v[0]);
			m.addProperty("z1", v[1]);
			m.addProperty("x2", v[2]);
			m.addProperty("z2", v[3]);
			a.add(m);
		}
	}

	/** Người chơi: cả server (kèm chiều) khi chieu == null, không thì chỉ người ở chiều đó. */
	private JsonArray nguoi(String chieu) {
		JsonArray a = new JsonArray();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			String o = p.level().dimension().identifier().toString();
			if (chieu != null && !chieu.equals(o)) continue;
			JsonObject m = new JsonObject();
			m.addProperty("ten", p.getGameProfile().name());
			if (chieu == null) m.addProperty("chieu", o);
			m.addProperty("x", p.getBlockX());
			m.addProperty("z", p.getBlockZ());
			a.add(m);
		}
		return a;
	}

	private final Path soDuAn;
	private long dauDuAn;
	private List<JsonObject> khanhThanh = List.of();
	private JsonObject kyQuan = new JsonObject();

	private void docSoDuAn() {
		try {
			long dau = java.nio.file.Files.exists(soDuAn) ? java.nio.file.Files.getLastModifiedTime(soDuAn).toMillis() : 0;
			if (dau == dauDuAn) return;
			dauDuAn = dau;
			JsonObject so = dau == 0 ? new JsonObject() : com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(soDuAn)).getAsJsonObject();
			khanhThanh = docKhanhThanh(so);
			kyQuan = docKyQuan(so);
		} catch (Exception e) { // tệp đang thay hoặc hỏng: giữ danh sách cũ, chờ tệp đổi rồi đọc lại
			Bridge.LOG.warn("[BanDo] khong doc duoc duan.json: {}", e.toString());
		}
	}

	/** Thưởng của Kỳ Quan là "tên lên bản đồ": {ten: [...], chieu, x, z (chỗ đặt Bảng)}; {} khi chưa xong Kỳ Quan nào. */
	static JsonObject docKyQuan(JsonObject so) {
		JsonObject m = new JsonObject();
		if (!so.has("kyQuanXong") || so.getAsJsonArray("kyQuanXong").isEmpty()) return m;
		m.add("ten", so.getAsJsonArray("kyQuanXong"));
		var cho = so.has("diaDiem") ? so.getAsJsonObject("diaDiem").get("bang") : null;
		if (cho != null && cho.isJsonObject()) for (String k : new String[] {"chieu", "x", "z"}) m.add(k, cho.getAsJsonObject().get(k));
		return m;
	}

	/** Trang công khai chỉ nhận tên: Bảng nằm ở căn cứ, không chỉ đường tới nhà. Chưa đặt Bảng thì trang quản trị ghim vào giữa căn cứ. */
	JsonObject kyQuan(boolean ck) {
		docSoDuAn();
		JsonObject m = kyQuan.deepCopy();
		if (ck) {
			m.remove("chieu");
			m.remove("x");
			m.remove("z");
		} else if (m.has("ten") && !m.has("x")) {
			for (int[] v : VungBaoVe.cacVung("minecraft:overworld")) {
				m.addProperty("chieu", "minecraft:overworld");
				m.addProperty("x", (v[0] + v[2]) / 2);
				m.addProperty("z", (v[1] + v[3]) / 2);
				break;
			}
		}
		return m;
	}

	/** Công trình đã khánh thành (sổ quantri/duan.json do mod duan ghi), đọc lại khi tệp đổi. Trang công khai không kể nhà nằm trong căn cứ. */
	JsonArray khanhThanh(boolean ck) {
		docSoDuAn();
		JsonArray a = new JsonArray();
		for (JsonObject m : khanhThanh) {
			int x = m.get("x").getAsInt(), z = m.get("z").getAsInt();
			if (ck && VungBaoVe.cacVung(m.get("chieu").getAsString()).stream().anyMatch(v -> x >= v[0] && x <= v[2] && z >= v[1] && z <= v[3])) continue;
			a.add(m);
		}
		return a;
	}

	static List<JsonObject> docKhanhThanh(JsonObject so) {
		List<JsonObject> kq = new java.util.ArrayList<>();
		if (!so.has("xay")) return kq;
		for (var e : so.getAsJsonArray("xay")) {
			JsonObject c = e.getAsJsonObject();
			if (!c.has("xong") || !c.get("xong").getAsBoolean()) continue;
			JsonArray h = c.getAsJsonArray("hop");
			JsonObject m = new JsonObject();
			m.addProperty("chieu", c.get("chieu").getAsString());
			m.addProperty("x", Math.floorDiv(h.get(0).getAsInt() + h.get(3).getAsInt(), 2));
			m.addProperty("z", Math.floorDiv(h.get(2).getAsInt() + h.get(5).getAsInt(), 2));
			m.addProperty("ten", c.get("ten").getAsString());
			kq.add(m);
		}
		return kq;
	}

	/** /bando/tam, luồng chính: những thứ trang cần để chọn tâm, không đụng việc quét. */
	JsonObject tam(JsonObject b) {
		boolean ck = congKhai(b);
		JsonObject o = new JsonObject();
		if (!ck) o.addProperty("hatGiong", Long.toString(server.overworld().getSeed()));
		if (ck) o.addProperty("mo", moHet(b));
		o.add("chieuCo", chieuCo());
		o.add("diemSinh", diemSinh());
		JsonArray canCu = new JsonArray();
		if (!ck) cacChieu.keySet().forEach(c -> canCu(canCu, c)); // trang công khai ai cũng mở được: không chỉ đường tới nhà
		o.add("canCu", canCu);
		o.add("khanhThanh", khanhThanh(ck));
		o.add("kyQuan", kyQuan(ck));
		o.add("nguoi", ck ? new JsonArray() : nguoi(null));
		o.addProperty("ngay", homNay());
		JsonObject kho = new JsonObject();
		kho.addProperty("bac", DoKho.bac());
		kho.addProperty("toiDa", 10); // bằng DoKho.BAC_TOI_DA
		o.add("doKho", kho);
		return o;
	}

	/** /bando/o, luồng HTTP. */
	JsonObject o(JsonObject b) {
		return nen.xem(chieu(b), Bridge.so(b, "buoc", 16), Bridge.so(b, "tx", 0), Bridge.so(b, "tz", 0), congKhai(b), moHet(b));
	}

	/** /bando/nhiet, luồng chính. */
	JsonObject nhiet(JsonObject b) {
		return nhiet.xem(chieu(b), congKhai(b), moHet(b));
	}

	/** /bando/diem, luồng HTTP: một cột, độ cao chính xác; mỗi lúc một yêu cầu cho khỏi ăn nhiều lõi. */
	JsonObject diem(JsonObject b) {
		var c = chieu(b);
		int x = toaDo(b, "x"), z = toaDo(b, "z");
		boolean toi = congKhai(b) ? daToi.coCong(c.id, x >> 4, z >> 4) : daToi.co(c.id, x >> 4, z >> 4);
		int y = OBanDo.KHONG;
		String biome = "";
		if (toi || !congKhai(b) || moHet(b)) {
			synchronized (motDiem) {
				y = c.caoCot(x, z);
				biome = OBanDo.ten(c.boPhanGiai().getBiome(x, c.yBiome(y), z));
			}
		}
		JsonObject o = new JsonObject();
		o.addProperty("x", x);
		o.addProperty("z", z);
		o.addProperty("y", y);
		o.addProperty("biome", biome);
		o.addProperty("daToi", toi);
		return o;
	}

	/**
	 * /bando, luồng chính: khởi việc nếu đổi vùng, trả phần đã tìm được kể từ mục `tu`.
	 * Công khai: tâm và bán kính cố định, chỉ vùng đã tới (trừ khi bật bandomo), dùng lại 10 phút, không đụng việc của quản trị.
	 */
	JsonObject xem(JsonObject b) {
		var c = chieu(b);
		boolean ck = congKhai(b);
		int tu = Math.max(0, Bridge.so(b, "tu", 0));
		long gio = System.currentTimeMillis();
		Viec v;
		if (ck) {
			boolean mo = moHet(b);
			// hai chế độ hai danh sách: tắt công tắc là không còn thấy gì của lượt mở
			String khoa = mo ? c.id + " mo" : c.id;
			v = viecChung.get(khoa);
			if (v == null || v.xong && gio - v.luc > CU_MS) {
				var p = server.getRespawnData().pos();
				boolean chinh = c.w.dimension() == Level.OVERWORLD;
				var cu = v;
				v = new Viec(c.w, chinh ? p.getX() : 0, chinh ? p.getZ() : 0, R_TOI_DA, true, mo);
				// vùng đã tới chỉ rộng thêm: giữ thứ tự cũ, mục mới nối đuôi, để chỉ số `tu` trang đang cầm vẫn đúng
				if (cu != null && chepCu(mo, cu.cat)) v.ds.addAll(cu.ds);
				viecChung.put(khoa, v);
				luong.execute(v);
			}
		} else {
			int r = Math.clamp(Bridge.so(b, "r", 3000), 64, R_TOI_DA);
			int x = toaDo(b, "x"), z = toaDo(b, "z");
			String khoa = c.id + " " + x + " " + z + " " + r;
			v = viec.get(khoa);
			// kết quả cũ quá 10 phút thì quét lại khi trang hỏi lại từ đầu
			if (v == null || tu == 0 && v.xong && gio - v.luc > CU_MS) {
				v = new Viec(c.w, x, z, r, false, false);
				viec.put(khoa, v);
				while (viec.size() > VIEC_TOI_DA) viec.pollFirstEntry().getValue().huy = true;
				luong.execute(v);
			}
		}
		boolean xong = v.xong; // đọc trước danh sách, để "xong" không đi kèm danh sách thiếu
		JsonObject o = new JsonObject();
		if (!ck) o.addProperty("seed", Long.toString(c.w.getSeed()));
		o.addProperty("chieu", c.id);
		o.add("chieuCo", chieuCo());
		o.addProperty("x", v.x);
		o.addProperty("z", v.z);
		o.addProperty("r", v.r);
		o.addProperty("xong", xong);
		o.addProperty("tienDo", xong ? 1 : Math.min(0.99, Math.round(100.0 * v.lam / v.tong) / 100.0));
		JsonArray ds = new JsonArray();
		var chup = List.copyOf(v.ds); // luồng bản đồ có thể vừa bớt dấu nên đọc trên bản sao
		int tong = chup.size();
		for (int i = tu; i < tong; i++) {
			CongTrinh t = chup.get(i);
			JsonObject m = new JsonObject();
			m.addProperty("id", t.id);
			m.addProperty("ten", ten(t.id));
			m.addProperty("nhom", nhom(t.id, c.id));
			m.addProperty("x", t.x);
			m.addProperty("z", t.z);
			m.addProperty("boss", coBoss(t.id));
			m.addProperty("daSinh", t.daSinh);
			ds.add(m);
		}
		o.add("ds", ds);
		o.addProperty("tong", tong);
		o.addProperty("cat", v.cat);
		o.add("nguoi", ck ? new JsonArray() : nguoi(c.id));
		JsonArray canCu = new JsonArray();
		if (!ck) canCu(canCu, c.id);
		o.add("canCu", canCu);
		o.add("diemSinh", diemSinh());
		return o;
	}

	/** Đường /bando/so, nap: luồng chính; ct, ds: luồng HTTP. */
	JsonObject so(JsonObject b) {
		return nap.so(b, congKhai(b), moHet(b));
	}

	JsonObject nap(JsonObject b) {
		return nap.nap(b, congKhai(b), moHet(b));
	}

	JsonObject ct(JsonObject b) {
		return nap.ct(b, congKhai(b), moHet(b));
	}

	JsonObject ds(JsonObject b) {
		return nap.ds(congKhai(b), moHet(b));
	}

	// ---------- Tên và nhóm ----------
	/** Bảng src/congtrinh.json đóng trong jar: cùng nguồn với trang bản đồ. */
	private static final Map<String, JsonObject> CT = docBang();

	private static Map<String, JsonObject> docBang() {
		Map<String, JsonObject> m = new HashMap<>();
		try (var in = BanDo.class.getResourceAsStream("/congtrinh.json")) {
			JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("ct")
				.entrySet().forEach(e -> m.put(e.getKey(), e.getValue().getAsJsonObject()));
		} catch (Exception e) {
			Bridge.LOG.error("[BanDo] khong doc duoc congtrinh.json, thieu ten va co boss: {}", e.toString());
		}
		for (JsonObject c : docThuMuc("dq2/congtrinh")) {
			JsonObject o = new JsonObject();
			o.add("ten", c.get("ten"));
			o.add("cap", c.get("hang_ruong"));
			o.addProperty("boss", c.get("kieu").getAsString().equals("san_boss"));
			m.putIfAbsent("thapdem:" + c.get("ma").getAsString(), o);
		}
		return m;
	}

	/** Tệp dữ liệu .json trong một thư mục của jar (công trình, boss của Miền Thắp Đêm); chưa có thư mục đó thì rỗng. */
	private static List<JsonObject> docThuMuc(String duong) {
		List<JsonObject> ra = new ArrayList<>();
		var tm = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("the-darkness").flatMap(m -> m.findPath(duong));
		if (tm.isEmpty()) return ra;
		try (var ds = java.nio.file.Files.list(tm.get())) {
			for (Path p : ds.filter(x -> x.toString().endsWith(".json")).sorted().toList()) ra.add(JsonParser.parseString(java.nio.file.Files.readString(p)).getAsJsonObject());
		} catch (Exception e) {
			Bridge.LOG.error("[BanDo] doc {} loi, thieu ten va co boss cua mot so cong trinh", duong, e);
		}
		return ra;
	}

	/** Cấp khó 0-5 trong bảng, -1 nếu chưa có. */
	static int cap(String id) {
		var c = CT.get(id);
		return c != null && c.has("cap") ? c.get("cap").getAsInt() : -1;
	}

	/**
	 * Mọi boss cho trang hướng dẫn: [tên, tim thêm, nơi gặp bằng chữ, [mã công trình có boss đó]]. Đọc từ dữ liệu đang chạy: danh sách tim,
	 * bảng công trình, boss của Miền Thắp Đêm. Thêm boss vào các tệp ấy là trang có, không phải sửa ở đây.
	 */
	static JsonArray dsBoss() {
		JsonArray ra = new JsonArray();
		var co = new java.util.HashSet<String>();
		Map<String, String> goi = new HashMap<>();
		dqboss.BossApi.danhSach().forEach(b -> goi.put(b.ten(), "Gọi ra " + b.noiGoi()));
		for (var b : TimBoss.cacBoss()) {
			JsonArray noi = new JsonArray();
			CT.forEach((id, c) -> {
				if (coBoss(id) && bossTrong(c).stream().anyMatch(t -> b.hien().contains(t) || t.contains(b.hien()))) noi.add(id);
			});
			JsonArray m = new JsonArray();
			m.add(b.hien());
			m.add(b.mau() / 2.0);
			m.add(goi.getOrDefault(b.hien(), ""));
			m.add(noi);
			ra.add(m);
			co.add(b.hien());
		}
		for (JsonObject b : BOSS2) {
			String ten = b.get("ten").getAsString();
			if (!co.add(ten)) continue;
			JsonArray m = new JsonArray();
			m.add(ten);
			m.add(0);
			m.add(b.has("noi_gap") ? b.get("noi_gap").getAsString() : "Miền Thắp Đêm");
			m.add(new JsonArray());
			ra.add(m);
		}
		return ra;
	}

	/** Tên boss trong ghi chú của bảng: "Boss: A, B. câu khác". */
	private static List<String> bossTrong(JsonObject c) {
		String g = c.has("ghiChu") ? c.get("ghiChu").getAsString() : "";
		if (!g.startsWith("Boss: ")) return List.of();
		int het = g.indexOf('.');
		return List.of(g.substring(6, het < 0 ? g.length() : het).split(", "));
	}

	private static final List<JsonObject> BOSS2 = docThuMuc("dq2/boss");

	/** Dự phòng cho công trình chưa có trong bảng: khớp theo đường dẫn của mã, mục đầu tiên chứa chuỗi là lấy. */
	private static final String[][] TEN = {
		{"village_plains", "Làng đồng bằng"}, {"village_desert", "Làng sa mạc"}, {"village_savanna", "Làng thảo nguyên"}, {"village_snowy", "Làng tuyết"}, {"village_taiga", "Làng rừng thông"},
		{"village", "Làng"}, {"pillager_outpost", "Tiền đồn kẻ cướp"}, {"outpost", "Tiền đồn"}, {"mansion", "Biệt phủ rừng"}, {"ancient_city", "Thành cổ (Warden)"}, {"trial_chambers", "Phòng thử thách"},
		{"stronghold", "Thành trì (cổng End)"}, {"mineshaft", "Mỏ bỏ hoang"}, {"buried_treasure", "Kho báu chôn"}, {"shipwreck", "Tàu đắm"}, {"ocean_ruin", "Phế tích đáy biển"},
		{"monument", "Đền đại dương"}, {"desert_pyramid", "Kim tự tháp sa mạc"}, {"jungle_pyramid", "Đền rừng rậm"}, {"swamp_hut", "Lều phù thuỷ"}, {"igloo", "Nhà tuyết"},
		{"ruined_portal", "Cổng Nether đổ"}, {"trail_ruins", "Phế tích lối mòn"}, {"fortress", "Pháo đài Nether"}, {"bastion", "Tàn tích Bastion"}, {"nether_fossil", "Hoá thạch Nether"}, {"end_city", "Thành phố End"}};

	static String ten(String id) {
		var c = CT.get(id);
		if (c != null && c.has("ten")) return c.get("ten").getAsString();
		String duong = id.substring(id.indexOf(':') + 1);
		if (id.startsWith("minecraft:")) for (String[] t : TEN) if (duong.startsWith(t[0])) return t[1];
		String dep = duong.substring(duong.lastIndexOf('/') + 1).replace('_', ' ');
		dep = dep.isEmpty() ? id : Character.toUpperCase(dep.charAt(0)) + dep.substring(1);
		for (String[] t : TEN) if (duong.contains(t[0])) return t[1] + ": " + dep;
		return dep;
	}

	static String nhom(String id, String chieu) {
		String d = id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT);
		if (d.contains("village")) return "lang";
		if (chua(d, "fortress", "bastion")) return "dia_nguc";
		if (chua(d, "ship", "boat")) return "tau";
		if (chua(d, "tower", "outpost", "spire")) return "thap";
		if (chua(d, "ocean", "monument", "underwater", "aquatic", "reef")) return "bien";
		if (chua(d, "mineshaft", "stronghold", "ancient_city", "trial", "dungeon", "crypt", "cave", "catacomb", "underground", "buried")) return "duoi_dat";
		if (chieu.endsWith("the_nether")) return "nether";
		if (chieu.endsWith("the_end")) return "end";
		return "khac";
	}

	/** Công trình có boss thật, theo bảng (không đoán theo tên). */
	static boolean coBoss(String id) {
		var c = CT.get(id);
		return c != null && c.has("boss") && c.get("boss").getAsBoolean();
	}

	private static boolean chua(String s, String... tu) {
		for (String t : tu) if (s.contains(t)) return true;
		return false;
	}
}
