package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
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

/**
 * Bản đồ công trình tính bằng chính bộ sinh thế giới đang chạy (kể cả công trình của mod, datapack), thay cho các trang dò seed.
 * Ứng viên tính theo seed, gần tâm trước; chunk đã sinh thì lấy theo dữ liệu chunk. Một luồng nền ưu tiên thấp, một việc một lúc.
 * Ứng viên dùng chính StructureSet.tryGenerateStartInChunk như lúc sinh thế giới, không đụng StructureManager hay StructureCheck của server.
 */
final class BanDo {
	static final int R_TOI_DA = 8000;
	private static final int TOI_DA = 6000;

	/** Một công trình tìm thấy. */
	record CongTrinh(String id, int x, int z, boolean daSinh) {}

	private record Cho(int bo, ChunkPos cp, double xa) {}

	private final class Viec implements Runnable {
		final String khoa;
		final ServerLevel w;
		final int x, z, r;
		final List<CongTrinh> ds = new CopyOnWriteArrayList<>();
		final ChunkGeneratorStructureState state;
		final Map<ConcentricRingsStructurePlacement, List<ChunkPos>> vong = new LinkedHashMap<>();
		volatile boolean huy, xong;
		volatile int lam, tong = 1;

		Viec(String khoa, ServerLevel w, int x, int z, int r) {
			this.khoa = khoa;
			this.w = w;
			this.x = x;
			this.z = z;
			this.r = r;
			this.state = w.getChunkSource().getGeneratorState();
			// vị trí thành trì (vòng tròn đồng tâm) lấy trên luồng chính, nơi trò chơi dựng bảng này
			for (var h : state.possibleStructureSets()) {
				if (h.value().placement() instanceof ConcentricRingsStructurePlacement p) {
					var ds = state.getRingPositionsFor(p);
					if (ds != null) vong.put(p, List.copyOf(ds));
				}
			}
		}

		private boolean trongVung(ChunkPos c) {
			return Math.abs(c.getMiddleBlockX() - x) <= r && Math.abs(c.getMiddleBlockZ() - z) <= r;
		}

		@Override
		public void run() {
			try {
				quet();
				if (!huy) xong = true;
			} catch (Throwable e) {
				Bridge.LOG.error("[BanDo] quet loi", e);
				xong = true;
			}
		}

		private void quet() {
			List<StructureSet> bo = state.possibleStructureSets().stream().map(h -> h.value()).toList();
			List<Cho> cho = new ArrayList<>();
			int c1 = (x - r) >> 4, c2 = (x + r) >> 4, d1 = (z - r) >> 4, d2 = (z + r) >> 4;
			long seed = state.getLevelSeed();
			for (int i = 0; i < bo.size() && !huy; i++) {
				var p = bo.get(i).placement();
				List<ChunkPos> ung = new ArrayList<>();
				if (p instanceof RandomSpreadStructurePlacement rs) {
					int s = Math.max(1, rs.spacing());
					for (int a = Math.floorDiv(c1, s); a <= Math.floorDiv(c2, s); a++) {
						for (int b = Math.floorDiv(d1, s); b <= Math.floorDiv(d2, s); b++) ung.add(rs.getPotentialStructureChunk(seed, a * s, b * s));
					}
				} else if (p instanceof ConcentricRingsStructurePlacement v) {
					ung.addAll(vong.getOrDefault(v, List.of()));
				} else {
					// kiểu đặt riêng của mod: hỏi từng chunk, chỉ trong bán kính nhỏ cho đỡ tốn
					for (int a = Math.max(c1, (x >> 4) - 128); a <= Math.min(c2, (x >> 4) + 128) && !huy; a++) {
						for (int b = Math.max(d1, (z >> 4) - 128); b <= Math.min(d2, (z >> 4) + 128); b++) {
							if (p.isStructureChunk(state, a, b)) ung.add(new ChunkPos(a, b));
						}
					}
				}
				for (ChunkPos cp : ung) {
					if (trongVung(cp)) cho.add(new Cho(i, cp, Math.hypot(cp.getMiddleBlockX() - x, cp.getMiddleBlockZ() - z)));
				}
			}
			cho.sort(Comparator.comparingDouble(Cho::xa));
			tong = Math.max(1, cho.size());

			ChunkGenerator sinh = w.getChunkSource().getGenerator();
			StructureTemplateManager mau = w.getServer().getStructureTemplateManager();
			Climate.Sampler sampler = state.randomState().createClimateSampler(SamplerContext.builder().build());
			LevelHeightAccessor cao = LevelHeightAccessor.create(w.getMinY(), w.getHeight());
			for (Cho c : cho) {
				if (huy || ds.size() >= TOI_DA) return;
				lam++;
				try {
					String nho = c.bo + "@" + w.dimension().identifier() + "@" + c.cp.x() + "," + c.cp.z();
					var p = bo.get(c.bo).placement();
					CompoundTag chunk = docChunk(c.cp);
					List<CongTrinh> kq;
					if (chunk != null && daQuaBuocCongTrinh(chunk)) {
						kq = trongChunk(chunk, bo.get(c.bo), c.cp);
					} else if ((kq = daTinh.get(nho)) == null) {
						// chỉ nhớ kết quả tính theo seed; chunk đã sinh thì lần nào cũng đọc lại
						kq = List.of();
						if (p.isStructureChunk(state, c.cp.x(), c.cp.z())) {
							StructureStart s = bo.get(c.bo).tryGenerateStartInChunk(sinh, w.registryAccess(), state, c.cp, cao, mau, w.dimension(), sampler);
							if (s != null && !s.getPieces().isEmpty()) {
								var vt = p.getLocatePos(c.cp);
								kq = List.of(new CongTrinh(ma(s.getStructure()), vt.getX(), vt.getZ(), false));
							}
						}
						if (daTinh.size() > 200_000) daTinh.clear();
						daTinh.put(nho, kq);
					}
					ds.addAll(kq);
				} catch (Exception e) {
					Bridge.LOG.debug("[BanDo] bo qua chunk {}: {}", c.cp, e.toString());
				}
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

		private static boolean daQuaBuocCongTrinh(CompoundTag t) {
			String s = t.getStringOr("status", t.getStringOr("Status", ""));
			return !s.isEmpty() && !s.endsWith("empty");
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

	private final MinecraftServer server;
	private final Map<String, List<CongTrinh>> daTinh = new ConcurrentHashMap<>();
	private final ExecutorService luong = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "quantri-bando");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	private Viec viec;

	BanDo(MinecraftServer server) {
		this.server = server;
	}

	void dong() {
		if (viec != null) viec.huy = true;
		luong.shutdownNow();
	}

	/** Gọi trên luồng chính: khởi việc nếu đổi vùng, trả phần đã tìm được. */
	JsonObject xem(String chieu, int x, int z, int r) {
		ServerLevel w = null;
		JsonArray chieuCo = new JsonArray();
		for (ServerLevel l : server.getAllLevels()) {
			String id = l.dimension().identifier().toString();
			chieuCo.add(id);
			if (id.equals(chieu)) w = l;
		}
		if (w == null) throw new IllegalArgumentException("không có chiều " + chieu);
		r = Math.clamp(r, 256, R_TOI_DA);
		x = Math.clamp(x, -30_000_000, 30_000_000);
		z = Math.clamp(z, -30_000_000, 30_000_000);
		String khoa = chieu + " " + x + " " + z + " " + r;
		if (viec == null || !viec.khoa.equals(khoa)) {
			if (viec != null) viec.huy = true;
			viec = new Viec(khoa, w, x, z, r);
			luong.execute(viec);
		}
		boolean xong = viec.xong; // đọc trước danh sách, để "xong" không đi kèm danh sách thiếu
		JsonObject o = new JsonObject();
		o.addProperty("seed", Long.toString(w.getSeed()));
		o.addProperty("chieu", chieu);
		o.add("chieuCo", chieuCo);
		o.addProperty("x", x);
		o.addProperty("z", z);
		o.addProperty("r", r);
		o.addProperty("xong", xong);
		o.addProperty("tienDo", xong ? 1 : Math.min(0.99, Math.round(100.0 * viec.lam / viec.tong) / 100.0));
		JsonArray ds = new JsonArray();
		for (CongTrinh c : viec.ds) {
			JsonObject m = new JsonObject();
			m.addProperty("id", c.id);
			m.addProperty("ten", ten(c.id));
			m.addProperty("nhom", nhom(c.id, chieu));
			m.addProperty("x", c.x);
			m.addProperty("z", c.z);
			m.addProperty("boss", coBoss(c.id));
			m.addProperty("daSinh", c.daSinh);
			ds.add(m);
		}
		o.add("ds", ds);
		JsonArray nguoi = new JsonArray();
		for (var p : w.players()) {
			JsonObject m = new JsonObject();
			m.addProperty("ten", p.getGameProfile().name());
			m.addProperty("x", p.getBlockX());
			m.addProperty("z", p.getBlockZ());
			nguoi.add(m);
		}
		o.add("nguoi", nguoi);
		JsonArray canCu = new JsonArray();
		for (int[] v : VungBaoVe.cacVung(chieu)) {
			JsonObject m = new JsonObject();
			m.addProperty("x1", v[0]);
			m.addProperty("z1", v[1]);
			m.addProperty("x2", v[2]);
			m.addProperty("z2", v[3]);
			canCu.add(m);
		}
		o.add("canCu", canCu);
		JsonObject dau = new JsonObject();
		var sinh = server.getRespawnData().pos();
		dau.addProperty("x", sinh.getX());
		dau.addProperty("z", sinh.getZ());
		o.add("diemSinh", dau);
		return o;
	}

	// ---------- Tên và nhóm ----------
	/** Khớp theo đường dẫn của mã, mục đầu tiên chứa chuỗi là lấy. */
	private static final String[][] TEN = {
		{"village_plains", "Làng đồng bằng"}, {"village_desert", "Làng sa mạc"}, {"village_savanna", "Làng thảo nguyên"}, {"village_snowy", "Làng tuyết"}, {"village_taiga", "Làng rừng thông"},
		{"village", "Làng"}, {"pillager_outpost", "Tiền đồn kẻ cướp"}, {"outpost", "Tiền đồn"}, {"mansion", "Biệt phủ rừng"}, {"ancient_city", "Thành cổ (Warden)"}, {"trial_chambers", "Phòng thử thách"},
		{"stronghold", "Thành trì (cổng End)"}, {"mineshaft", "Mỏ bỏ hoang"}, {"buried_treasure", "Kho báu chôn"}, {"shipwreck", "Tàu đắm"}, {"ocean_ruin", "Phế tích đáy biển"},
		{"monument", "Đền đại dương"}, {"desert_pyramid", "Kim tự tháp sa mạc"}, {"jungle_pyramid", "Đền rừng rậm"}, {"swamp_hut", "Lều phù thuỷ"}, {"igloo", "Nhà tuyết"},
		{"ruined_portal", "Cổng Nether đổ"}, {"trail_ruins", "Phế tích lối mòn"}, {"fortress", "Pháo đài Nether"}, {"bastion", "Tàn tích Bastion"}, {"nether_fossil", "Hoá thạch Nether"}, {"end_city", "Thành phố End"}};

	static String ten(String id) {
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

	private static final Set<String> MOD_BOSS = Set.of("elkonia", "elkonia_pc", "illager_arena", "mcendgame", "roguelike", "roguelike_dungeons");

	/** Nơi gặp boss hoặc quái trùm: theo mod trong quantri-boss.json và loại công trình của trò chơi. */
	static boolean coBoss(String id) {
		int i = id.indexOf(':');
		return i > 0 && (MOD_BOSS.contains(id.substring(0, i))
			|| chua(id.substring(i + 1), "fortress", "bastion", "monument", "ancient_city", "stronghold", "end_city", "trial_chamber", "mansion", "boss", "arena"));
	}

	private static boolean chua(String s, String... tu) {
		for (String t : tu) if (s.contains(t)) return true;
		return false;
	}
}
