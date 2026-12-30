import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Nạp công trình 2.0 bằng chính mã của game rồi ghép thử jigsaw từng cái trong Miền Thắp Đêm.
 *   java -cp "<thư viện game>;<ra>" KiemGoi <thư mục gói có pack.mcmeta> <mod/res/dq2/congtrinh>
 * Dòng cuối 'GOI: DAT, <n> cong trinh' và mã thoát 0 là đạt.
 */
public class KiemGoi {
	static final String NS = "thapdem";
	static final List<String> VUNG = List.of("bai_trieu", "bien_sau", "long_dat", "nether", "nui_bang", "phe_tich", "rung_dam", "sa_mac", "san_chuong",
		"the_end", "bau_troi", "co_may", "nghia_dia");
	static final long HAT = 12345L;
	/** Số chỗ ghép thử cho mỗi công trình: đủ để gặp nhiều hướng xoay. */
	static final int CHO = 8;
	static final int LOI_IN_TOI_DA = 60;

	static int loi;
	static synchronized void sai(String s) {
		if (++loi <= LOI_IN_TOI_DA) in("LOI " + s);
	}
	static void in(String s) { System.out.println(s); }

	/** Công trình phải có trong game: đọc từ tệp dữ liệu, đếm khuôn trong gói. */
	record Mau(String ma, String vung, int manh, int chim, int rong, int cao, int sau) {}

	static ResourceManager rm;
	static HolderLookup.Provider so;
	static HolderLookup.RegistryLookup<net.minecraft.world.level.storage.loot.LootTable> bang;
	static StructureTemplateManager khuon;

	public static void main(String[] a) throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		int n = 0;
		try { n = chay(Path.of(a[0]), Path.of(a[1])); }
		catch (Throwable e) { e.printStackTrace(System.out); sai("ném lỗi: " + e); }
		if (loi > LOI_IN_TOI_DA) in("... còn " + (loi - LOI_IN_TOI_DA) + " lỗi nữa");
		in(loi == 0 ? "GOI: DAT, " + n + " cong trinh" : "GOI: HONG " + loi);
		System.out.flush();
		Runtime.getRuntime().halt(loi == 0 ? 0 : 1);
	}

	static int chay(Path goi, Path duLieu) throws Exception {
		var tin = new PackLocationInfo("goi", net.minecraft.network.chat.Component.literal("goi"), PackSource.DEFAULT, Optional.empty());
		rm = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources(), new PathPackResources(tin, goi)));
		// 1. Nạp đúng thứ tự của WorldLoader.load. Sai khoá bắt buộc, mã lạ hay số ngoài khoảng là ném lỗi ở đây, server thật cũng không lên.
		Executor ex = ForkJoinPool.commonPool();
		var lop = RegistryLayer.createRegistryAccess();
		var the = TagLoader.loadTagsForExistingRegistries(rm, lop.getLayer(RegistryLayer.STATIC));
		var tra = TagLoader.buildUpdatedLookups(lop.getAccessForLoading(RegistryLayer.WORLD), the);
		var tg = RegistryDataLoader.load(rm, tra, RegistryDataLoader.WORLD_REGISTRIES, ex).join();
		var tat = Stream.concat(tra.stream(), tg.listRegistries()).toList();
		var ch = RegistryDataLoader.load(rm, tat, RegistryDataLoader.DIMENSION_REGISTRIES, ex).join();
		so = HolderLookup.Provider.create(Stream.concat(tat.stream(), ch.listRegistries()));
		bang = ReloadableServerResources.loadResources(rm, lop.replaceFrom(RegistryLayer.WORLD, tg, ch), the, net.minecraft.world.flag.FeatureFlags.VANILLA_SET,
			net.minecraft.commands.Commands.CommandSelection.DEDICATED, net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS, ex, ex).join()
			.fullRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE);
		try (var kho = net.minecraft.world.level.storage.LevelStorageSource.createDefault(Files.createTempDirectory(goi.getParent(), "kho")).createAccess("w")) {
			khuon = new StructureTemplateManager(rm, kho, net.minecraft.util.datafix.DataFixers.getDataFixer(), so.lookupOrThrow(Registries.BLOCK));
			var biome = so.lookupOrThrow(Registries.BIOME);
			for (String v : VUNG) if (biome.get(ResourceKey.create(Registries.BIOME, id(v))).isEmpty()) sai("thiếu quần xã " + NS + ":" + v);
			Set<String> slime = biome.get(net.minecraft.tags.TagKey.create(Registries.BIOME, Identifier.withDefaultNamespace("allows_surface_slime_spawns")))
				.map(t -> t.stream().map(KiemGoi::ten).collect(Collectors.toCollection(TreeSet::new))).orElseGet(TreeSet::new);
			in("slime trên mặt đất ở: " + slime);
			if (!slime.containsAll(List.of("minecraft:swamp", NS + ":rung_dam", NS + ":nghia_dia"))) sai("thẻ allows_surface_slime_spawns thiếu vùng của miền hoặc mất vùng gốc");
			soatBang(goi);
			soatKhuon(goi);
			List<Mau> ds = docMau(goi, duLieu);
			if (ds.isEmpty()) sai("không có công trình nào đã dựng khuôn");
			soatCongTrinh(ds);
			soatBo(goi, ds);
			// 2. Hai chiều: bộ của ta chỉ được lọt vào Miền Thắp Đêm, sân đấu và chiều khác không có gì.
			boolean coMien = false, coSan = false;
			for (var stem : ch.lookupOrThrow(Registries.LEVEL_STEM).listElements().toList()) {
				String chieu = stem.key().identifier().toString();
				coSan |= chieu.equals(NS + ":san");
				var d = stem.value().type().value();
				var g = stem.value().generator();
				var cao = LevelHeightAccessor.create(d.minY(), d.height());
				var rs = RandomState.createForGenerator(so.lookupOrThrow(Registries.NOISE), HAT, g, cao);
				var tt = g.createState(so.lookupOrThrow(Registries.STRUCTURE_SET), rs, HAT);
				Set<String> co = tt.possibleStructureSets().stream().map(b -> ten(b)).filter(t -> t.startsWith(NS + ":")).collect(Collectors.toCollection(TreeSet::new));
				Set<String> can = chieu.equals(NS + ":mien") ? Set.of(NS + ":" + BO) : Set.of();
				if (!co.equals(can)) sai(chieu + ": bộ công trình nhận được " + co + ", cần " + can);
				if (!chieu.equals(NS + ":mien")) continue;
				coMien = true;
				var ngu = new Ngu(ResourceKey.create(Registries.DIMENSION, stem.key().identifier()), g, rs, tt, cao);
				ghepThu(ds, ngu);
				datThat(ngu.chieu(), g, cao, ds.stream().collect(Collectors.toMap(m -> NS + ":" + m.ma(), Mau::vung)));
			}
			if (!coMien || !coSan) sai("thiếu chiều " + NS + ":mien hoặc " + NS + ":san");
			return ds.size();
		}
	}

	static Identifier id(String duong) { return Identifier.fromNamespaceAndPath(NS, duong); }
	static String ten(Holder<?> h) { return h.unwrapKey().map(k -> k.identifier().toString()).orElse("?"); }

	static Optional<? extends Holder<net.minecraft.world.level.storage.loot.LootTable>> bangRoi(String ma) {
		return bang.get(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(ma)));
	}

	static List<Path> tep(Path goi, String con, String duoi) throws Exception {
		Path g = goi.resolve("data/" + NS + "/" + con);
		if (!Files.isDirectory(g)) return List.of();
		try (var ds = Files.walk(g)) {
			return ds.filter(f -> f.toString().endsWith(duoi)).sorted().toList();
		}
	}

	static String maTep(Path goi, String con, Path f, String duoi) {
		String s = goi.resolve("data/" + NS + "/" + con).relativize(f).toString().replace('\\', '/');
		return s.substring(0, s.length() - duoi.length());
	}

	// ---- bảng rơi: tệp hỏng phải lộ ra, khoá kiểu cũ và bảng lồng thiếu thì game im lặng bỏ qua
	static void soatBang(Path goi) throws Exception {
		for (Path f : tep(goi, "loot_table", ".json")) {
			String ma = NS + ":" + maTep(goi, "loot_table", f, ".json");
			if (bangRoi(ma).isEmpty()) sai(ma + ": bảng rơi không nạp được");
			soatMuc(ma, JsonParser.parseString(Files.readString(f)));
		}
	}

	static void soatMuc(String ma, JsonElement e) {
		if (e.isJsonArray()) for (var x : e.getAsJsonArray()) soatMuc(ma, x);
		if (!e.isJsonObject()) return;
		var o = e.getAsJsonObject();
		for (String cu : List.of("functions", "conditions")) if (o.has(cu)) sai(ma + ": khoá kiểu cũ \"" + cu + "\" bị game bỏ qua");
		if (o.has("type") && o.get("type").isJsonPrimitive() && o.get("type").getAsString().endsWith("loot_table") && o.has("value")
			&& o.get("value").isJsonPrimitive() && bangRoi(o.get("value").getAsString()).isEmpty()) sai(ma + ": thiếu bảng lồng " + o.get("value").getAsString());
		for (var x : o.entrySet()) soatMuc(ma, x.getValue());
	}

	// ---- khuôn: khối lạ, thuộc tính lạ, bảng rơi và pool thiếu đều bị game nuốt im lặng
	static void soatKhuon(Path goi) throws Exception {
		var pool = so.lookupOrThrow(Registries.TEMPLATE_POOL);
		for (Path f : tep(goi, "structure", ".nbt")) {
			String ma = maTep(goi, "structure", f, ".nbt");
			if (khuon.get(id(ma)).isEmpty()) { sai(ma + ": game không nạp được khuôn"); continue; }
			CompoundTag t = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
			for (var e : t.getListOrEmpty("palette")) soatKhoi(ma, (CompoundTag) e);
			for (var e : t.getListOrEmpty("blocks")) ((CompoundTag) e).getCompound("nbt").ifPresent(n -> {
				n.getString("LootTable").ifPresent(m -> { if (bangRoi(m).isEmpty()) sai(ma + ": thiếu bảng rơi " + m); });
				// ô nối đổi thành final_state lúc đặt; chuỗi hỏng thì game chỉ ghi nhật ký, chỗ đó thủng
				n.getString("final_state").ifPresent(m -> {
					try { BlockStateParser.parseForBlock(so.lookupOrThrow(Registries.BLOCK), m, true); }
					catch (Exception x) { sai(ma + ": final_state hỏng '" + m + "'"); }
				});
				n.getString("pool").ifPresent(m -> {
					if (!m.equals("minecraft:empty") && pool.get(ResourceKey.create(Registries.TEMPLATE_POOL, Identifier.parse(m))).isEmpty()) sai(ma + ": thiếu pool " + m);
				});
			});
		}
		for (var pl : pool.listElements().filter(x -> x.key().identifier().getNamespace().equals(NS)).toList())
			for (var e : pl.value().getTemplates())
				if (e.getFirst() instanceof SinglePoolElement s && khuon.get(s.getTemplateLocation()).isEmpty())
					sai(pl.key().identifier() + ": thiếu khuôn " + s.getTemplateLocation());
	}

	static void soatKhoi(String ma, CompoundTag muc) {
		String ten = muc.getStringOr("id", "");
		Identifier khoi = ten.isEmpty() ? null : Identifier.tryParse(ten);
		if (khoi == null || !BuiltInRegistries.BLOCK.containsKey(khoi)) { sai(ma + ": khối lạ '" + ten + "' " + muc); return; }
		var dn = BuiltInRegistries.BLOCK.getValue(khoi).getStateDefinition();
		CompoundTag tt = muc.getCompoundOrEmpty("properties");
		for (String k : tt.keySet()) {
			var p = dn.getProperty(k);
			if (p == null || p.getValue(tt.getStringOr(k, "")).isEmpty()) sai(ma + ": " + ten + " không có thuộc tính " + k + "=" + tt.getStringOr(k, ""));
		}
	}

	// ---- công trình và bộ
	static List<Mau> docMau(Path goi, Path duLieu) throws Exception {
		List<Mau> ra = new ArrayList<>();
		List<String> chua = new ArrayList<>();
		List<Path> ds;
		try (var s = Files.list(duLieu)) {
			ds = s.filter(f -> f.toString().endsWith(".json")).sorted().toList();
		}
		Path g = goi.resolve("data/" + NS + "/structure");
		for (Path f : ds) {
			var o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			String ma = o.get("ma").getAsString();
			int manh = Files.isRegularFile(g.resolve(ma + ".nbt")) ? 1 : tep(goi, "structure/" + ma, ".nbt").size();
			if (manh == 0) { chua.add(ma); continue; }
			var k = o.getAsJsonArray("kich_thuoc");
			ra.add(new Mau(ma, o.get("vung").getAsString(), manh, o.has("chim") ? o.get("chim").getAsInt() : 0, k.get(0).getAsInt(), k.get(1).getAsInt(), k.get(2).getAsInt()));
		}
		if (!chua.isEmpty()) in("LƯU Ý chưa có khuôn: " + chua.size() + " " + chua.subList(0, Math.min(8, chua.size())));
		return ra;
	}

	static void soatCongTrinh(List<Mau> ds) throws Exception {
		var sr = so.lookupOrThrow(Registries.STRUCTURE);
		// đọc đúng trường game đã nạp: khoá gõ sai thì bộ giải mã bỏ qua và dùng mặc định
		var nuoc = JigsawStructure.class.getDeclaredField("liquidSettings");
		nuoc.setAccessible(true);
		for (Mau m : ds) {
			var h = sr.get(ResourceKey.create(Registries.STRUCTURE, id(m.ma())));
			if (h.isEmpty()) { sai(m.ma() + ": chưa có trong sổ công trình (chạy gom.py)"); continue; }
			List<String> qx = h.get().value().biomes().stream().map(KiemGoi::ten).toList();
			if (!qx.equals(List.of(NS + ":" + m.vung()))) sai(m.ma() + ": mọc ở " + qx + ", cần đúng " + NS + ":" + m.vung());
			if (!(h.get().value() instanceof JigsawStructure j) || nuoc.get(j) != LiquidSettings.IGNORE_WATERLOGGING)
				sai(m.ma() + ": phải là jigsaw có liquid_settings ignore_waterlogging, không thì phòng ngầm bị ngập");
		}
		Set<String> co = ds.stream().map(m -> NS + ":" + m.ma()).collect(Collectors.toSet());
		sr.listElements().map(KiemGoi::ten).filter(t -> t.startsWith(NS + ":") && !co.contains(t)).forEach(t -> sai(t + ": công trình thừa, không có dữ liệu hay khuôn"));
	}

	/** Tên bộ công trình duy nhất: cả 13 vùng chung một bộ thì một chỗ đặt không bao giờ mọc hai công trình. */
	static final String BO = "mien";

	static void soatBo(Path goi, List<Mau> ds) throws Exception {
		var bs = so.lookupOrThrow(Registries.STRUCTURE_SET);
		bs.listElements().map(KiemGoi::ten).filter(t -> t.startsWith(NS + ":") && !t.equals(NS + ":" + BO)).forEach(t -> sai(t + ": bộ thừa, hai bộ là lại mọc chồng"));
		var h = bs.get(ResourceKey.create(Registries.STRUCTURE_SET, id(BO)));
		if (h.isEmpty()) { sai("thiếu bộ công trình " + NS + ":" + BO); return; }
		StructureSet bo = h.get().value();
		if (!(bo.placement() instanceof RandomSpreadStructurePlacement p) || p.spacing() != 20 || p.separation() != 8) sai(BO + ": lưới phải là random_spread 20/8");
		// salt không đọc được qua mã game nên đọc thẳng tệp
		int salt = JsonParser.parseString(Files.readString(goi.resolve("data/" + NS + "/worldgen/structure_set/" + BO + ".json")))
			.getAsJsonObject().getAsJsonObject("placement").get("salt").getAsInt();
		if (salt != 20261230) sai(BO + ": salt " + salt + ", cần 20261230");
		List<String> co = bo.structures().stream().map(e -> ten(e.structure())).sorted().toList();
		List<String> can = ds.stream().map(m -> NS + ":" + m.ma()).sorted().toList();
		if (!co.equals(can)) sai(BO + ": bộ có " + co.size() + " mục không khớp " + can.size() + " công trình");
		if (bo.structures().stream().mapToInt(StructureSet.StructureSelectionEntry::weight).distinct().count() > 1) sai(BO + ": trọng số không đều");
	}

	// ---- ghép thử
	record Ngu(ResourceKey<Level> chieu, net.minecraft.world.level.chunk.ChunkGenerator g, RandomState rs, ChunkGeneratorStructureState tt, LevelHeightAccessor cao) {}

	static StructureStart sinh(Holder<Structure> ct, Ngu n, ChunkPos cho, boolean dungVung) {
		return ct.value().generate(ct, n.chieu(), so, n.g(), n.g().getBiomeSource(), n.rs().createClimateSampler(SamplerContext.builder().build()), n.rs(), khuon, HAT,
			cho, n.cao(), b -> !dungVung || ct.value().biomes().contains(b));
	}

	/** Từng công trình ở CHO chỗ, không xét quần xã: đủ mảnh, hộp bằng đúng kich_thuoc (mốc việc tính từ góc hộp), mảnh đầu nằm đúng độ sâu. */
	static void ghepThu(List<Mau> ds, Ngu n) {
		var sr = so.lookupOrThrow(Registries.STRUCTURE);
		Map<Rotation, Integer> huong = new ConcurrentHashMap<>();
		long t0 = System.nanoTime();
		ds.parallelStream().forEach(m -> {
			var h = sr.get(ResourceKey.create(Registries.STRUCTURE, id(m.ma())));
			if (h.isEmpty()) return;
			for (int i = 0; i < CHO; i++) {
				ChunkPos cho = new ChunkPos(i * 41 - 140, i * 67 - 230);
				StructureStart s = sinh(h.get(), n, cho, false);
				if (s == null || s.getPieces().isEmpty()) { sai(m.ma() + ": không ghép được tại " + cho); return; }
				if (s.getPieces().size() != m.manh()) { sai(m.ma() + ": ghép được " + s.getPieces().size() + "/" + m.manh() + " mảnh tại " + cho); return; }
				var dau = (PoolElementStructurePiece) s.getPieces().getFirst();
				Rotation q = dau.getRotation();
				huong.merge(q, 1, Integer::sum);
				BoundingBox hop = BoundingBox.encapsulatingBoxes(s.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow();
				boolean ngang = q == Rotation.CLOCKWISE_90 || q == Rotation.COUNTERCLOCKWISE_90;
				int rong = ngang ? m.sau() : m.rong(), sau = ngang ? m.rong() : m.sau();
				if (hop.getXSpan() != rong || hop.getYSpan() != m.cao() || hop.getZSpan() != sau)
					{ sai(m.ma() + ": hộp " + hop.getXSpan() + "x" + hop.getYSpan() + "x" + hop.getZSpan() + " khác kich_thuoc " + rong + "x" + m.cao() + "x" + sau + " (" + q + ")"); return; }
				BoundingBox d = dau.getBoundingBox();
				int dat = n.g().getFirstFreeHeight((d.minX() + d.maxX()) / 2, (d.minZ() + d.maxZ()) / 2, Heightmap.Types.WORLD_SURFACE_WG, n.cao(), n.rs());
				if (d.minY() != dat - 1 - m.chim()) { sai(m.ma() + ": đáy ở " + d.minY() + ", mặt đất " + (dat - 1) + " chim " + m.chim()); return; }
			}
		});
		in("ghép thử " + ds.size() + " công trình x " + CHO + " chỗ, hướng xoay " + new TreeMap<>(huong) + ", " + (System.nanoTime() - t0) / 1_000_000 + " ms");
	}

	/**
	 * Gọi đúng hàm game gọi lúc sinh chunk, ở ba hạt giống: mỗi vùng phải mọc được, công trình phải thuộc đúng vùng ở chỗ nó mọc, và không hai công
	 * trình nào (kể cả ở hai chỗ đặt cạnh nhau) đè hộp lên nhau.
	 */
	static void datThat(ResourceKey<Level> chieu, net.minecraft.world.level.chunk.ChunkGenerator g, LevelHeightAccessor cao, Map<String, String> vungCua) {
		Map<String, Integer> dem = new TreeMap<>();
		for (String v : vungCua.values()) dem.put(v, 0);
		record Moc(ChunkPos cho, String ma, BoundingBox hop) {}
		for (long hat : new long[] {HAT, 20261230L, -7770777L}) {
			var rs = RandomState.createForGenerator(so.lookupOrThrow(Registries.NOISE), hat, g, cao);
			var tt = g.createState(so.lookupOrThrow(Registries.STRUCTURE_SET), rs, hat);
			var bo = tt.possibleStructureSets().stream().filter(b -> ten(b).startsWith(NS + ":")).toList();
			List<ChunkPos> cho = new ArrayList<>();
			for (int x = -160; x < 160; x++) for (int z = -160; z < 160; z++) {
				int fx = x, fz = z;
				if (bo.stream().anyMatch(b -> b.value().placement().isStructureChunk(tt, fx, fz))) cho.add(new ChunkPos(x, z));
			}
			long t0 = System.nanoTime();
			List<List<Moc>> tung = cho.parallelStream().map(c -> {
				List<Moc> ra = new ArrayList<>();
				for (var b : bo) {
					if (!b.value().placement().isStructureChunk(tt, c.x(), c.z())) continue;
					StructureStart s = b.value().tryGenerateStartInChunk(g, so, tt, c, cao, khuon, chieu, rs.createClimateSampler(SamplerContext.builder().build()));
					if (s == null || s.getPieces().isEmpty()) continue;
					String ma = so.lookupOrThrow(Registries.STRUCTURE).listElements().filter(x -> x.value() == s.getStructure()).findFirst().map(KiemGoi::ten).orElse("?");
					ra.add(new Moc(c, ma, BoundingBox.encapsulatingBoxes(s.getPieces().stream().map(StructurePiece::getBoundingBox).toList()).orElseThrow()));
				}
				return ra;
			}).toList();
			long ms = (System.nanoTime() - t0) / 1_000_000;
			int trong = 0, nhieu = 0;
			List<Moc> moc = new ArrayList<>();
			for (var t : tung) {
				if (t.isEmpty()) trong++;
				if (t.size() > 1) nhieu++;
				moc.addAll(t);
			}
			List<String> de = new ArrayList<>();
			for (int i = 0; i < moc.size(); i++) {
				dem.merge(vungCua.getOrDefault(moc.get(i).ma(), "?"), 1, Integer::sum);
				for (int j = i + 1; j < moc.size(); j++) if (moc.get(i).hop().intersects(moc.get(j).hop()))
					de.add(moc.get(i).ma() + " ở " + moc.get(i).hop() + " với " + moc.get(j).ma() + " ở " + moc.get(j).hop());
			}
			in("hạt giống " + hat + ", 320 x 320 chunk: " + cho.size() + " chỗ đặt, " + trong + " chỗ trống, " + nhieu + " chỗ mọc quá một, " + de.size() + " cặp đè nhau, " + ms + " ms");
			if (nhieu > 0) sai("hạt giống " + hat + ": " + nhieu + " chỗ đặt mọc quá một công trình");
			if (!de.isEmpty()) sai("hạt giống " + hat + ": " + de.size() + " cặp công trình đè nhau, ví dụ " + de.getFirst());
		}
		in("mọc theo vùng, cộng ba hạt giống: " + dem);
		for (var e : dem.entrySet()) if (e.getValue() == 0) sai(e.getKey() + ": không mọc lần nào");
	}
}
