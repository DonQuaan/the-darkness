import com.google.gson.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;
import java.util.stream.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.*;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.attribute.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.material.FluidState;

/**
 * Nạp thử hai chiều và 13 quần xã bằng mã của game, dựa trên KiemGoi (khảo sát 3), rồi dựng đất, trồng cây và thử luật sinh thú thật ở từng vùng.
 *   java -cp "<mod/lib/*.jar>;<ra>" KiemChieu <thư mục gói có pack.mcmeta> <mod/res/dq2/quai>
 * Dòng cuối 'CHIEU: DAT' và mã thoát 0 là đạt.
 */
public class KiemChieu {
	static final String NS = "thapdem";
	static final Set<String> VUNG = new TreeSet<>(List.of("bai_trieu", "bien_sau", "long_dat", "nether", "nui_bang", "phe_tich", "rung_dam", "sa_mac", "san_chuong",
		"the_end", "bau_troi", "co_may", "nghia_dia"));
	/** Khối cho thấy vùng đã có cây trang trí của riêng nó. */
	static final Map<String, List<String>> CAY = Map.ofEntries(Map.entry("bai_trieu", List.of("mangrove_log")), Map.entry("bien_sau", List.of("kelp_plant", "seagrass")),
		Map.entry("long_dat", List.of("red_mushroom_block", "brown_mushroom_block", "azalea_leaves")), Map.entry("nether", List.of("crimson_stem", "warped_stem")),
		Map.entry("nui_bang", List.of("spruce_log")), Map.entry("phe_tich", List.of("poplar_log", "mossy_cobblestone")), Map.entry("rung_dam", List.of("oak_log", "mangrove_log")),
		Map.entry("sa_mac", List.of("cactus")), Map.entry("san_chuong", List.of("cherry_log")), Map.entry("the_end", List.of("chorus_plant")),
		Map.entry("bau_troi", List.of("oak_log", "birch_log", "short_grass")), Map.entry("co_may", List.of("acacia_log")), Map.entry("nghia_dia", List.of("pale_oak_log")));
	/** Thân có trong mod/res/dq2/quai nhưng cố ý không cho sinh tự nhiên ở vùng ấy, kèm lý do. */
	static final Map<String, String> BO = Map.ofEntries(Map.entry("*/iron_golem", "game không cho golem sinh tự nhiên"),
		Map.entry("*/copper_golem", "như trên"), Map.entry("*/snow_golem", "như trên"), Map.entry("the_end/ghast", "bắn nát công trình"),
		Map.entry("sa_mac/donkey", "vùng không có cỏ"), Map.entry("the_end/goat", "vùng không có cỏ"), Map.entry("the_end/sheep", "vùng không có cỏ"), Map.entry("nether/frog", "vùng không có cỏ, bùn"),
		Map.entry("bien_sau/zombie_nautilus", "game không có luật chỗ đứng cho nó, sẽ hiện giữa hang khô"),
		Map.entry("phe_tich/turtle", "chỉ đứng trên bãi cát"),
		Map.entry("bien_sau/elder_guardian", "bùa mỏi tay phủ cả vùng"), Map.entry("long_dat/ghast", "không lọt hang, ra mặt đất thì bắn nát công trình"),
		Map.entry("nether/skeleton_horse", "chỉ đứng trên cỏ, vùng không có cỏ"), Map.entry("bau_troi/camel", "chỉ đứng trên cát"), Map.entry("the_end/camel", "chỉ đứng trên cát"),
		Map.entry("the_end/turtle", "chỉ đứng trên bãi cát"), Map.entry("co_may/turtle", "chỉ đứng trên bãi cát"), Map.entry("bien_sau/turtle", "chỉ đứng trên bãi cát khô"));

	static int loi;
	static net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager mau;
	static synchronized void sai(String s) { loi++; in("LOI " + s); }
	static void in(String s) { System.out.println(s); }
	static void doi(boolean dung, String s) { if (!dung) sai(s); }
	static String ma(Holder<?> h) { return h.unwrapKey().map(k -> k.identifier().toString()).orElse("?"); }
	static String ten(BlockState b) { return BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath(); }

	public static void main(String[] a) throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		try { chay(Path.of(a[0]), Path.of(a[1])); }
		catch (Throwable e) { e.printStackTrace(System.out); sai("ném lỗi: " + e); }
		in(loi == 0 ? "CHIEU: DAT" : "CHIEU: HONG " + loi);
		System.out.flush();
		Runtime.getRuntime().halt(loi == 0 ? 0 : 1);
	}

	static void chay(Path goi, Path quai) throws Exception {
		var tin = new PackLocationInfo("goi", net.minecraft.network.chat.Component.literal("goi"), PackSource.DEFAULT, Optional.empty());
		var rm = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources(), new PathPackResources(tin, goi)));
		// 1. Nạp đúng thứ tự của WorldLoader.load. Sai khoá bắt buộc hay mã lạ là ném lỗi ở đây, server thật cũng không lên.
		Executor ex = ForkJoinPool.commonPool();
		var lop = RegistryLayer.createRegistryAccess();
		var the = TagLoader.loadTagsForExistingRegistries(rm, lop.getLayer(RegistryLayer.STATIC));
		var tra = TagLoader.buildUpdatedLookups(lop.getAccessForLoading(RegistryLayer.WORLD), the);
		var tg = RegistryDataLoader.load(rm, tra, RegistryDataLoader.WORLD_REGISTRIES, ex).join();
		var tat = Stream.concat(tra.stream(), tg.listRegistries()).toList();
		var ch = RegistryDataLoader.load(rm, tat, RegistryDataLoader.DIMENSION_REGISTRIES, ex).join();
		HolderLookup.Provider p = HolderLookup.Provider.create(Stream.concat(tat.stream(), ch.listRegistries()));
		the.forEach(TagLoaderApply::ap);
		var so = lop.replaceFrom(RegistryLayer.WORLD, tg, ch).compositeAccess();

		// 2. Hai chiều, đúng 13 quần xã, thứ tự cây cối không vòng.
		var chieu = ch.lookupOrThrow(Registries.LEVEL_STEM);
		var cua = chieu.listElements().map(x -> x.key().identifier().toString()).filter(x -> x.startsWith(NS + ":")).sorted().toList();
		doi(cua.equals(List.of(NS + ":mien", NS + ":san")), "chiều nạp được: " + cua);
		var bio = p.lookupOrThrow(Registries.BIOME);
		var nap = bio.listElements().map(x -> x.key().identifier()).filter(x -> x.getNamespace().equals(NS)).map(Identifier::getPath).collect(Collectors.toCollection(TreeSet::new));
		var can = new TreeSet<>(VUNG);
		can.add("san");
		doi(nap.equals(can), "quần xã nạp được: " + nap);
		var mien = chieu.getOrThrow(ResourceKey.create(Registries.LEVEL_STEM, Identifier.parse(NS + ":mien"))).value();
		var san = chieu.getOrThrow(ResourceKey.create(Registries.LEVEL_STEM, Identifier.parse(NS + ":san"))).value();
		var trong = mien.generator().getBiomeSource().possibleBiomes().stream().map(KiemChieu::ma).collect(Collectors.toCollection(TreeSet::new));
		doi(trong.equals(VUNG.stream().map(v -> NS + ":" + v).collect(Collectors.toCollection(TreeSet::new))), "quần xã trong miền: " + trong);
		doi(mien.generator().getBiomeSource() instanceof MultiNoiseBiomeSource, "miền phải dùng multi_noise");
		for (var s : List.of(mien, san)) {
			s.generator().validate();   // game gọi hàm này lúc bật server; hai quần xã trái thứ tự nhau thì ném lỗi
			doi(ma(s.type()).startsWith(NS + ":"), "kiểu chiều phải là của mình: " + ma(s.type()));
			var kc = s.type().value();
			var rs = RandomState.createForGenerator(p.lookupOrThrow(Registries.NOISE), 1L, s.generator(), LevelHeightAccessor.create(kc.minY(), kc.height()));
			int bo = s.generator().createState(p.lookupOrThrow(Registries.STRUCTURE_SET), rs, 1L).possibleStructureSets().size();
			in(ma(s.type()) + ": y " + kc.minY() + " tới " + (kc.minY() + kc.height()) + ", " + bo + " bộ công trình gốc lọt vào");
			doi(bo == 0, "công trình của game lọt vào " + ma(s.type()));
		}

		luatChieu(p.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD).value(), mien.type().value(), san.type().value());

		// 3. Mười ba vùng khác nhau thật: màu, cây, dân. Dân khớp thân của các loài 2.0.
		khacNhau(goi);
		dan(quai, bio);

		// 4. Vùng nào cũng tới được, với nhiều hạt giống.
		khiHau(p, mien);

		// 5. Dựng đất, trồng cây, thử luật sinh thú.
		try (var kho = net.minecraft.world.level.storage.LevelStorageSource.createDefault(Files.createDirectories(Path.of("kho"))).createAccess("w")) {
			mau = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager(rm, kho, net.minecraft.util.datafix.DataFixers.getDataFixer(), p.lookupOrThrow(Registries.BLOCK));
			dungThu(p, so, mien);
		}
		sanTrong(p, so, san);
	}

	static <V> V luat(net.minecraft.world.level.dimension.DimensionType k, EnvironmentAttribute<V> t) { return k.attributes().applyModifier(t, t.defaultValue()); }

	/** Luật riêng của hai chiều, đọc bằng mã của game sau khi nạp. */
	static void luatChieu(net.minecraft.world.level.dimension.DimensionType goc, net.minecraft.world.level.dimension.DimensionType mien, net.minecraft.world.level.dimension.DimensionType san) {
		for (var k : List.of(mien, san)) {
			String n = k == mien ? "miền" : "sân";
			for (var g : List.of(EnvironmentAttributes.BED_RULE, EnvironmentAttributes.STRAW_BED_RULE)) {
				var l = luat(k, g);
				doi(l.canSetSpawn() == BedRule.Rule.NEVER, n + ": giường đặt được điểm hồi sinh");
				doi(l.errorMessage().isPresent(), n + ": không ngủ được mà không báo gì cho người chơi");
			}
			doi(!luat(k, EnvironmentAttributes.RESPAWN_ANCHOR_WORKS), n + ": neo hồi sinh dùng được");
			doi(!luat(k, EnvironmentAttributes.CAN_START_RAID), n + ": raid của game nổ ra được");
			doi(!luat(k, EnvironmentAttributes.PIGLINS_ZOMBIFY), n + ": piglin, hoglin hoá xác giữa trận");
		}
		var rom = luat(mien, EnvironmentAttributes.STRAW_BED_RULE);
		var romGoc = luat(goc, EnvironmentAttributes.STRAW_BED_RULE);
		doi(rom.destroyOnLeave() == romGoc.destroyOnLeave() && rom.destroyOnUse() == romGoc.destroyOnUse(), "miền: giường rơm không hỏng như ở overworld");
		doi(luat(san, EnvironmentAttributes.BED_RULE).canSleep() == BedRule.Rule.NEVER, "sân: ngủ được giữa trận");
		doi(!luat(san, EnvironmentAttributes.MONSTERS_BURN), "sân: quái cháy nắng");
		// cùng phép tính với Level.updateSkyBrightness và LevelReader.getLightLevelDependentMagicValue; từ 0,5 trở lên thì nhện không tự đánh và hay bỏ mục tiêu
		int toi = (int) (15f - luat(san, EnvironmentAttributes.SKY_LIGHT_LEVEL));
		float l = (15 - toi) / 15f, sang = net.minecraft.util.Mth.lerp(san.ambientLight(), l / (4f - 3f * l), 1f);
		doi(sang < 0.5f, "sân sáng quá (" + sang + "): nhện đứng yên giữa trận");
	}

	/** Gắn thẻ vào sổ khối, vật phẩm, thực thể (game làm sau khi nạp xong); thiếu bước này thì mọi thẻ khối đều rỗng. */
	static final class TagLoaderApply {
		static void ap(Object o) {
			for (Method m : o.getClass().getMethods()) if (m.getName().equals("apply") && m.getParameterCount() == 0) {
				try { m.setAccessible(true); m.invoke(o); } catch (ReflectiveOperationException e) { sai("gắn thẻ: " + e.getCause()); }
				return;
			}
			sai("không có apply() trong " + o.getClass());
		}
	}

	static JsonObject doc(Path f) throws Exception { return JsonParser.parseString(Files.readString(f)).getAsJsonObject(); }

	static void khacNhau(Path goi) throws Exception {
		String[] mau = {"visual/sky_color", "visual/fog_color", "visual/water_fog_color"}, mau2 = {"grass_color", "foliage_color", "water_color"};
		var thay = new HashMap<String, String>();
		for (String v : VUNG) {
			var o = doc(goi.resolve("data/" + NS + "/worldgen/biome/" + v + ".json"));
			var tt = o.getAsJsonObject("attributes");
			for (String k : mau) mot(thay, v, k, tt.get("minecraft:" + k));
			for (String k : mau2) mot(thay, v, k, o.getAsJsonObject("effects").get(k));
			mot(thay, v, "cây", o.get("features"));
			mot(thay, v, "dân", tt.getAsJsonObject("minecraft:gameplay/natural_mob_spawns").getAsJsonObject("argument").get("spawns_by_category"));
		}
	}

	static void mot(Map<String, String> thay, String v, String k, JsonElement gt) {
		if (gt == null) { sai(v + " thiếu " + k); return; }
		String cu = thay.put(k + "=" + gt, v);
		if (cu != null) sai(v + " và " + cu + " trùng " + k);
	}

	static void dan(Path quai, HolderLookup.RegistryLookup<Biome> bio) throws Exception {
		var loai = new TreeMap<String, Map<String, Integer>>();
		try (var ds = Files.list(quai)) {
			for (Path f : ds.filter(x -> x.toString().endsWith(".json")).sorted().toList()) {
				JsonObject o;
				try { o = doc(f); } catch (Exception e) { in("  bỏ qua tệp quái đang ghi dở: " + f.getFileName()); continue; }
				loai.computeIfAbsent(o.get("vung").getAsString(), k -> new TreeMap<>()).merge(o.get("than").getAsString(), 1, Integer::sum);
			}
		}
		int khop = 0, tong = 0;
		for (String v : VUNG) {
			var s = bang(bio.getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse(NS + ":" + v))));
			var co = new TreeSet<String>();
			int dich = 0;
			for (var nhom : s.definedCategories()) for (var w : s.getMobsInCategory(nhom).unwrap()) {
				var t = w.value().type();
				String n = BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath();
				co.add(n);
				if (nhom == MobCategory.MONSTER) dich++;
				doi(t.getCategory() == nhom, v + ": " + n + " khai nhầm nhóm " + nhom + ", đúng là " + t.getCategory());
			}
			doi(dich >= 8, v + " chỉ có " + dich + " loại quái");
			int cua = 0, thieu = 0;
			for (var e : loai.getOrDefault(v, Map.of()).entrySet()) {
				tong += e.getValue();
				cua += e.getValue();
				if (co.contains(e.getKey())) khop += e.getValue();
				else if (!BO.containsKey(v + "/" + e.getKey()) && !BO.containsKey("*/" + e.getKey())) {
					thieu += e.getValue();
					in("CHÚ Ý " + v + " chưa có thân " + e.getKey() + ": " + e.getValue() + " loài không thay da được, thêm vào QX của sinh_chieu.py");
				}
			}
			// gói quái còn thêm bớt loài: hụt lẻ tẻ thì nhắc, hụt quá một phần mười là hỏng
			doi(cua > 0, v + " chưa có loài 2.0 nào");
			doi(thieu * 10 <= cua, v + " hụt " + thieu + " trên " + cua + " loài");
		}
		in("quái 2.0 có thân sinh tự nhiên đúng vùng: " + khop + " trên " + tong + " loài");
	}

	static MobSpawnSettings bang(Holder<Biome> b) {
		return b.value().getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
	}

	/** Phần đất mỗi vùng và khoảng cách từ tâm tới chỗ gần nhất, trong bán kính 3.000 khối, 40 hạt giống. */
	static void khiHau(HolderLookup.Provider p, net.minecraft.world.level.dimension.LevelStem mien) {
		final int HAT = 40, BK = 3000, BUOC = 48;
		var g = mien.generator();
		var kc = mien.type().value();
		var dien = new TreeMap<String, Integer>();
		var gan = new TreeMap<String, List<Integer>>();
		int o = 0, duMuoiBa = 0;
		for (long hat = 1; hat <= HAT; hat++) {
			var rs = RandomState.createForGenerator(p.lookupOrThrow(Registries.NOISE), hat * 7919L, g, LevelHeightAccessor.create(kc.minY(), kc.height()));
			var r = g.getBiomeSource().createResolver(rs.createClimateSampler(SamplerContext.builder().build()));
			var nho = new HashMap<String, Integer>();
			for (int x = -BK; x <= BK; x += BUOC) for (int z = -BK; z <= BK; z += BUOC) {
				int d = (int) Math.hypot(x, z);
				if (d > BK) continue;
				String b = ma(r.getNoiseBiome(x >> 2, 17, z >> 2)).substring(NS.length() + 1);
				o++;
				dien.merge(b, 1, Integer::sum);
				nho.merge(b, d, Math::min);
			}
			if (nho.size() == VUNG.size()) duMuoiBa++;
			nho.forEach((k, d) -> gan.computeIfAbsent(k, x -> new ArrayList<>()).add(d));
		}
		for (String v : VUNG) {
			var ds = gan.getOrDefault(v, List.of()).stream().sorted().toList();
			double pt = 100.0 * dien.getOrDefault(v, 0) / o;
			in(String.format("  %-10s %4.1f %% đất, có mặt ở %d/%d hạt giống, gần nhất: giữa %d, xa nhất %d khối", v, pt, ds.size(), HAT, ds.isEmpty() ? -1 : ds.get(ds.size() / 2), ds.isEmpty() ? -1 : ds.getLast()));
			doi(pt >= 3 && pt <= 26, v + " chiếm " + pt + " % đất, ngoài khoảng 3 tới 26");
			doi(ds.size() >= HAT * 9 / 10, v + " vắng mặt quanh tâm ở " + (HAT - ds.size()) + " hạt giống");
		}
		in("đủ 13 vùng trong 3.000 khối: " + duMuoiBa + "/" + HAT + " hạt giống");
		doi(duMuoiBa >= HAT * 9 / 10, "chỉ " + duMuoiBa + " hạt giống có đủ 13 vùng");
	}

	// ------------------------------------------------------------ thế giới giả, chỉ đủ cho sinh đất và luật sinh thú

	/** Các chunk dựng bằng bộ sinh của game, đọc ghi qua một WorldGenLevel giả. Hàm nào game gọi mà chưa có ở đây thì ném lỗi, không trả bừa. */
	static final class TheGioi implements InvocationHandler {
		final ChunkGenerator g;
		final RandomState rs;
		final RegistryAccess so;
		final net.minecraft.world.level.dimension.DimensionType kc;
		final NoiseBiomeResolver bio;
		final PalettedContainerFactory khuon;
		final Map<Long, ProtoChunk> chunk = new HashMap<>();
		final Map<String, Integer> dat = new TreeMap<>();
		final RandomSource rnd = RandomSource.create(5);
		final long hat;
		final WorldGenLevel w;
		final StructureManager ct;
		final net.minecraft.world.level.border.WorldBorder bien = new net.minecraft.world.level.border.WorldBorder();
		final net.minecraft.server.level.ServerLevel serverLevel;
		int sang = 15;

		TheGioi(HolderLookup.Provider p, RegistryAccess so, net.minecraft.world.level.dimension.LevelStem s, long hat) {
			this.g = s.generator();
			this.so = so;
			this.kc = s.type().value();
			this.hat = hat;
			this.rs = RandomState.createForGenerator(p.lookupOrThrow(Registries.NOISE), hat, g, LevelHeightAccessor.create(kc.minY(), kc.height()));
			this.bio = g.getBiomeSource().createResolver(rs.createClimateSampler(SamplerContext.builder().build()));
			this.khuon = PalettedContainerFactory.create(so);
			this.w = (WorldGenLevel) Proxy.newProxyInstance(KiemChieu.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class}, this);
			this.ct = new StructureManager(w, new WorldOptions(hat, false, false), null);
			this.serverLevel = voServer(g, rs, s.type());
		}

		/** Vỏ ServerLevel rỗng: khuôn cây hỏi bộ sinh để biết độ cao, khuôn hoá thạch hỏi kho mẫu, luật quái hỏi kiểu chiều; không ai đụng gì khác. */
		static net.minecraft.server.level.ServerLevel voServer(ChunkGenerator g, RandomState rs, Holder<net.minecraft.world.level.dimension.DimensionType> kieu) {
			try {
				var uf = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
				uf.setAccessible(true);
				var u = uf.get(null);
				var moi = u.getClass().getMethod("allocateInstance", Class.class);
				var lv = (net.minecraft.server.level.ServerLevel) moi.invoke(u, net.minecraft.server.level.ServerLevel.class);
				var nguon = moi.invoke(u, net.minecraft.server.level.ServerChunkCache.class);
				var ban = moi.invoke(u, net.minecraft.server.level.ChunkMap.class);
				gan(net.minecraft.server.level.ChunkMap.class, ban, "worldGenContext", new net.minecraft.world.level.chunk.status.WorldGenContext(lv, g, null, null, null, null));
				gan(net.minecraft.server.level.ChunkMap.class, ban, "randomState", rs);
				gan(net.minecraft.server.level.ServerChunkCache.class, nguon, "chunkMap", ban);
				gan(net.minecraft.server.level.ServerLevel.class, lv, "chunkSource", nguon);
				gan(Level.class, lv, "dimensionTypeRegistration", kieu);
				var sv = moi.invoke(u, net.minecraft.server.dedicated.DedicatedServer.class);
				gan(MinecraftServer.class, sv, "structureTemplateManager", mau);
				gan(net.minecraft.server.level.ServerLevel.class, lv, "server", sv);
				return lv;
			} catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
		}

		static void gan(Class<?> c, Object o, String ten, Object gt) throws ReflectiveOperationException {
			var f = c.getDeclaredField(ten);
			f.setAccessible(true);
			f.set(o, gt);
		}

		ProtoChunk lay(int x, int z) {
			long k = ChunkPos.pack(x, z);
			var c = chunk.get(k);
			if (c != null) return c;
			c = new ProtoChunk(new ChunkPos(x, z), UpgradeData.EMPTY, LevelHeightAccessor.create(kc.minY(), kc.height()), khuon, null);
			chunk.put(k, c);
			g.createNoiseBiomes(rs, Blender.empty(), c, khuon).join();
			c.setPersistedStatus(ChunkStatus.NOISE_BIOMES);
			g.createBiomes(bio, rs, c).join();
			c.setPersistedStatus(ChunkStatus.BIOMES);
			g.buildTerrain(c, Blender.empty(), rs, ct, null, g.getBiomeSource().possibleBiomes()).join();
			c.setPersistedStatus(ChunkStatus.FEATURES);
			Heightmap.primeHeightmaps(c, EnumSet.allOf(Heightmap.Types.class));
			return c;
		}

		BlockState khoi(BlockPos o) {
			if (o.getY() < kc.minY() || o.getY() >= kc.minY() + kc.height()) return Blocks.VOID_AIR.defaultBlockState();
			return lay(o.getX() >> 4, o.getZ() >> 4).getBlockState(o);
		}

		int cao(Heightmap.Types t, int x, int z) { return lay(x >> 4, z >> 4).getHeight(t, x & 15, z & 15) + 1; }

		String vung(int x, int z) { return ma(bio.getNoiseBiome(x >> 2, 17, z >> 2)).substring(NS.length() + 1); }

		@Override public Object invoke(Object w, Method m, Object[] a) throws Throwable {
			switch (m.getName()) {
				case "getBlockState": return khoi((BlockPos) a[0]);
				case "getFluidState": return khoi((BlockPos) a[0]).getFluidState();
				case "getChunk":
					if (a.length == 1) return lay(((BlockPos) a[0]).getX() >> 4, ((BlockPos) a[0]).getZ() >> 4);
					return lay((int) a[0], (int) a[1]);
				case "getChunkForCollisions": return lay((int) a[0], (int) a[1]);
				case "hasChunk", "ensureCanWrite", "hasChunkAt", "hasChunksAt": return true;
				case "setBlock": {
					var o = (BlockPos) a[0];
					if (o.getY() < kc.minY() || o.getY() >= kc.minY() + kc.height()) return false;
					var c = lay(o.getX() >> 4, o.getZ() >> 4);
					c.setBlockState(o, (BlockState) a[1], (int) a[2]);
					if (((BlockState) a[1]).getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb && eb.newBlockEntity(o.immutable(), (BlockState) a[1]) instanceof net.minecraft.world.level.block.entity.BlockEntity be)
						c.setBlockEntity(be);
					dat.merge(ten((BlockState) a[1]), 1, Integer::sum);
					return true;
				}
				case "removeBlock", "destroyBlock": lay(((BlockPos) a[0]).getX() >> 4, ((BlockPos) a[0]).getZ() >> 4).setBlockState((BlockPos) a[0], Blocks.AIR.defaultBlockState(), 0); return true;
				case "isStateAtPosition": return hoi(a[1], khoi((BlockPos) a[0]));
				case "isFluidAtPosition": return hoi(a[1], khoi((BlockPos) a[0]).getFluidState());
				case "getBlockEntity": {
					var be = lay(((BlockPos) a[0]).getX() >> 4, ((BlockPos) a[0]).getZ() >> 4).getBlockEntity((BlockPos) a[0]);
					return a.length == 1 ? be : Optional.ofNullable(be);
				}
				case "getHeight":
					if (a == null) return kc.height();
					if (a.length == 2) return cao((Heightmap.Types) a[0], ((BlockPos) a[1]).getX(), ((BlockPos) a[1]).getZ());
					return cao((Heightmap.Types) a[0], (int) a[1], (int) a[2]);
				case "getHeightmapPos": { var o = (BlockPos) a[1]; return new BlockPos(o.getX(), cao((Heightmap.Types) a[0], o.getX(), o.getZ()), o.getZ()); }
				case "getMinY": return kc.minY();
				case "getSeaLevel": return g.getSeaLevel();
				case "getSeed": return hat;
				case "getRandom": return rnd;
				case "getSkyDarken": return 0;
				case "isClientSide": return false;
				case "dimensionType": return kc;
				case "registryAccess": return so;
				case "enabledFeatures": return net.minecraft.world.flag.FeatureFlags.VANILLA_SET;
				case "getBiome": {
					if (a.length == 1) { var o = (BlockPos) a[0]; return bio.getNoiseBiome(o.getX() >> 2, o.getY() >> 2, o.getZ() >> 2); }
					return bio.getNoiseBiome((int) a[0] >> 2, (int) a[1] >> 2, (int) a[2] >> 2);
				}
				case "getNoiseBiome": return bio.getNoiseBiome((int) a[0], (int) a[1], (int) a[2]);
				case "getUncachedBiome": return bio.getNoiseBiome((int) a[0] >> 2, (int) a[1] >> 2, (int) a[2] >> 2);
				case "getLevel": return serverLevel;
				case "getWorldBorder": return bien;
				case "getCurrentDifficultyAt": return new DifficultyInstance(Difficulty.NORMAL, 0, 0, 0);
				case "getDifficulty": return Difficulty.NORMAL;
				case "getRawBrightness", "getMaxLocalRawBrightness", "getBrightness", "getEffectiveSkyBrightness": return sang;
				case "canSeeSky", "canSeeSkyFromBelowWater": return ((BlockPos) a[0]).getY() >= cao(Heightmap.Types.MOTION_BLOCKING, ((BlockPos) a[0]).getX(), ((BlockPos) a[0]).getZ());
				case "getBlockTicks", "getFluidTicks": return net.minecraft.world.ticks.BlackholeTickAccess.emptyLevelList();
				case "getEntities", "players", "getEntityCollisions", "getEntitiesOfClass": return List.of();
				case "getNearestPlayer", "getServer": return null;
				case "hasNearbyAlivePlayer": return false;
				case "environmentAttributes": return moiTruong();
				case "nextSubTickCount": return 0L;
				case "scheduleTick", "addFreshEntity", "addFreshEntityWithPassengers", "playSound", "levelEvent", "gameEvent", "addParticle", "setCurrentlyGenerating", "updateNeighborsAt", "neighborShapeChanged":
					return m.getReturnType() == boolean.class ? (Object) true : null;
				case "toString": return "TheGioi";
				case "hashCode": return System.identityHashCode(w);
				case "equals": return w == a[0];
				default:
					if (m.isDefault()) return InvocationHandler.invokeDefault(w, m, a);
					throw new UnsupportedOperationException(m.toString());
			}
		}

		@SuppressWarnings("unchecked") static <T> boolean hoi(Object dk, T x) { return ((Predicate<T>) dk).test(x); }

		/** Giá trị mặc định, rồi kiểu chiều, rồi quần xã đè lên: đúng thứ tự của game, bỏ phần theo giờ. */
		EnvironmentAttributeReader moiTruong() {
			return new EnvironmentAttributeReader() {
				@Override public <V> V getDimensionValue(EnvironmentAttribute<V> t) { return kc.attributes().applyModifier(t, t.defaultValue()); }
				@Override public <V> V getValue(EnvironmentAttribute<V> t, net.minecraft.world.phys.Vec3 o, SpatialAttributeInterpolator n) {
					return bio.getNoiseBiome((int) Math.floor(o.x) >> 2, (int) Math.floor(o.y) >> 2, (int) Math.floor(o.z) >> 2).value().getAttributes().applyModifier(t, getDimensionValue(t));
				}
			};
		}
	}

	/** Bốn vùng một lúc; game cũng sinh đất trên nhiều luồng, mỗi vùng có thế giới giả riêng. */
	static void dungThu(HolderLookup.Provider p, RegistryAccess so, net.minecraft.world.level.dimension.LevelStem mien) throws Exception {
		try (var tho = Executors.newFixedThreadPool(4)) {
			var cho = new ArrayList<Future<String>>();
			for (String v : VUNG) cho.add(tho.submit(() -> motVung(p, so, mien, v)));
			for (var f : cho) in(f.get());
		}
	}

	static String motVung(HolderLookup.Provider p, RegistryAccess so, net.minecraft.world.level.dimension.LevelStem mien, String v) {
		var top = new HashMap<String, Integer>();
		var trong = new TreeMap<String, Integer>();
		var duoc = new TreeMap<String, Integer>();
		long ns = 0, nsDat = 0;
		int so0 = 0, thap = 999, cao = -99;
		var bang = bang(p.lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse(NS + ":" + v))));
		for (long hat : new long[] {11, 222, 3333}) {
			var tg = new TheGioi(p, so, mien, hat);
			for (int[] c : timCho(tg, v, 3)) {
				// đất của 5 x 5 chunk trước, rồi trồng cây 3 x 3 chunk giữa theo đúng thứ tự game cho phép
				long t0 = System.nanoTime();
				for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) tg.lay(c[0] + x, c[1] + z);
				nsDat += System.nanoTime() - t0;
				for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
					int bx = c[0] * 16 + x, bz = c[1] * 16 + z, y = tg.cao(Heightmap.Types.OCEAN_FLOOR_WG, bx, bz) - 1;
					top.merge(ten(tg.khoi(new BlockPos(bx, y, bz))), 1, Integer::sum);
					thap = Math.min(thap, y);
					cao = Math.max(cao, y);
				}
				tg.dat.clear();
				t0 = System.nanoTime();
				for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) tg.g.applyBiomeDecoration(tg.w, tg.lay(c[0] + x, c[1] + z), tg.ct);
				ns += System.nanoTime() - t0;
				so0 += 9;
				tg.dat.forEach((k, n) -> trong.merge(k, n, Integer::sum));
				sinhThu(tg, c, bang, duoc, v);
			}
		}
		if (so0 == 0) { sai("không tìm được chunk nào nằm gọn trong " + v); return "  " + v; }
		int cay = CAY.get(v).stream().mapToInt(k -> trong.getOrDefault(k, 0)).sum();
		String ra = String.format("  %-10s mặt y %d..%d: %s", v, thap, cao, dau(top, 6));
		ra += "\n             trồng: " + dau(loc(trong), 12) + String.format("; đất %.0f ms, cây %.0f ms mỗi chunk", nsDat / 1e6 / (so0 / 9 * 25), ns / 1e6 / so0);
		doi(cay > 0, v + " không mọc cây riêng nào trong " + CAY.get(v));
		var hut = new TreeSet<String>();
		for (var nhom : bang.definedCategories()) for (var w : bang.getMobsInCategory(nhom).unwrap()) {
			String n = BuiltInRegistries.ENTITY_TYPE.getKey(w.value().type()).getPath();
			if (duoc.getOrDefault(n, 0) == 0 && !n.equals("slime")) hut.add(n);   // slime theo ô slime (một phần mười chunk, dưới y 40), mẫu nhỏ dễ hụt
		}
		doi(hut.isEmpty(), v + ": luật của game không cho sinh ở chỗ nào đã thử: " + hut);
		return ra + "\n             chỗ sinh được: " + dau(duoc, 40);
	}

	static Map<String, Integer> loc(Map<String, Integer> m) {
		var r = new TreeMap<>(m);
		r.keySet().removeIf(k -> k.contains("_ore") || List.of("stone", "dirt", "granite", "diorite", "andesite", "tuff", "gravel", "air", "water", "lava", "cave_air", "deepslate", "snow", "clay",
			"cobblestone", "glow_lichen", "calcite", "smooth_basalt", "amethyst_block", "infested_stone", "budding_amethyst").contains(k));
		return r;
	}

	static String dau(Map<String, Integer> m, int n) {
		return m.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(n).map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(", "));
	}

	/** Vài chunk nằm gọn trong vùng (bốn phía 40 khối vẫn là vùng ấy), tìm xoáy ra từ tâm, cách nhau ít nhất 12 chunk. */
	static List<int[]> timCho(TheGioi tg, String v, int can) {
		var ra = new ArrayList<int[]>();
		for (int r = 0; r < 220 && ra.size() < can; r += 4) for (int x = -r; x <= r && ra.size() < can; x += 4) for (int z = -r; z <= r && ra.size() < can; z += (Math.abs(x) == r || r == 0) ? 4 : 2 * r) {
			int bx = x * 16 + 8, bz = z * 16 + 8;
			if (!tg.vung(bx, bz).equals(v) || !tg.vung(bx + 40, bz).equals(v) || !tg.vung(bx - 40, bz).equals(v) || !tg.vung(bx, bz + 40).equals(v) || !tg.vung(bx, bz - 40).equals(v)) continue;
			int cx = x, cz = z;
			if (ra.stream().anyMatch(o -> Math.abs(o[0] - cx) + Math.abs(o[1] - cz) < 12)) continue;
			ra.add(new int[] {x, z});
		}
		return ra;
	}

	/** Hỏi chính luật đặt chỗ và luật sinh của game cho từng loài ở mọi độ cao trong 3 x 3 chunk đã trồng cây. Đếm số chỗ được. */
	static void sinhThu(TheGioi tg, int[] c, MobSpawnSettings bang, Map<String, Integer> duoc, String v) {
		var r = RandomSource.create(9);
		for (var nhom : bang.definedCategories()) for (var w : bang.getMobsInCategory(nhom).unwrap()) {
			var t = w.value().type();
			String n = BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath();
			tg.sang = nhom == MobCategory.CREATURE || nhom == MobCategory.WATER_CREATURE || nhom == MobCategory.WATER_AMBIENT ? 15 : 0;
			int dem = 0;
			for (int x = -16; x < 32 && dem < 60; x += 2) for (int z = -16; z < 32 && dem < 60; z++) {
				int bx = c[0] * 16 + x, bz = c[1] * 16 + z;
				int tran = tg.cao(Heightmap.Types.WORLD_SURFACE, bx, bz);
				for (int i = 0; i < 12; i++) {
					int y = i == 0 ? tran : i == 1 ? tg.cao(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) : i < 5 ? tran - i : tg.kc.minY() + 1 + r.nextInt(tran - tg.kc.minY());
					var o = new BlockPos(bx, y, bz);
					try { if (SpawnPlacements.isSpawnPositionOk(t, tg.w, o) && SpawnPlacements.checkSpawnRules(t, tg.w, EntitySpawnReason.NATURAL, o, r)) dem++; }
					catch (NullPointerException | UnsupportedOperationException e) {
						if (duoc.put(n, 1_000_000) == null) in("    " + v + "/" + n + ": luật cần server thật, không thử được (" + e.getMessage() + ")");
						x = 99;
						z = 99;
						break;
					}
				}
			}
			duoc.merge(n, dem, Integer::sum);
		}
		tg.sang = 15;
	}

	static void sanTrong(HolderLookup.Provider p, RegistryAccess so, net.minecraft.world.level.dimension.LevelStem san) {
		var tg = new TheGioi(p, so, san, 1);
		doi(bang(p.lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse(NS + ":san")))).definedCategories().isEmpty(), "sân còn quái tự sinh");
		int dac = 0;
		for (int cx : new int[] {-32, 0, 32}) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = 0; y < 256; y++)
			if (!tg.lay(cx, cx).getBlockState(new BlockPos(cx * 16 + x, y, cx * 16 + z)).isAir()) dac++;
		doi(dac == 0, "sân có " + dac + " khối tự sinh");
		tg.g.applyBiomeDecoration(tg.w, tg.lay(0, 0), tg.ct);
		tg.dat.remove("air");   // bộ sinh phẳng ghi lại đúng lớp không khí của nó
		doi(tg.dat.isEmpty(), "sân tự mọc: " + tg.dat);
		in("sân: trống hoàn toàn, không quái, không công trình");
	}
}
