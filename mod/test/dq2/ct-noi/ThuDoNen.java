package dq2congtrinh;

import chung.Kiem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * Dò công trình không cần chunk (ChiMuc.doNen) có ra đúng công trình mà game sẽ đặt không: dựng Miền Thắp Đêm từ dữ liệu thật, rồi so với
 * ChunkGenerator.createStructures, bước STRUCTURE_STARTS của game, trên cùng các chunk và chạy cùng lúc ở luồng khác.
 */
public class ThuDoNen {
	private static final long HAT = 20261229L;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		Path goc = Path.of(System.getProperty("dq2.res")).getParent();
		var mod = new PathPackResources(new PackLocationInfo("thapdem", Component.literal("thapdem"), PackSource.BUILT_IN, Optional.empty()), goc);
		var tep = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources(), mod));
		var lop = RegistryLayer.createRegistryAccess();
		var the = TagLoader.loadTagsForExistingRegistries(tep, lop.getLayer(RegistryLayer.STATIC));
		var cha = TagLoader.buildUpdatedLookups(lop.getAccessForLoading(RegistryLayer.WORLD), the);
		Executor nen = net.minecraft.util.Util.backgroundExecutor();
		RegistryAccess.Frozen gioi = RegistryDataLoader.load(tep, cha, RegistryDataLoader.WORLD_REGISTRIES, nen).join();
		RegistryAccess.Frozen chieu = RegistryDataLoader.load(tep, Stream.concat(cha.stream(), gioi.listRegistries()).toList(), RegistryDataLoader.DIMENSION_REGISTRIES, nen).join();
		the.forEach(t -> t.apply());
		RegistryAccess so = lop.replaceFrom(RegistryLayer.WORLD, gioi, chieu).compositeAccess();

		var mien = so.lookupOrThrow(Registries.LEVEL_STEM).getValue(Identifier.parse(ChiMuc.MIEN));
		var gen = mien.generator();
		var cao = LevelHeightAccessor.create(mien.type().value().minY(), mien.type().value().height());
		var ngau = RandomState.createForGenerator(so.lookupOrThrow(Registries.NOISE), HAT, gen, cao);
		var rai = gen.createState(so.lookupOrThrow(Registries.STRUCTURE_SET), ngau, HAT);
		Path thuMuc = Files.createTempDirectory(Path.of("").toAbsolutePath(), "do-nen");
		var kho = LevelStorageSource.createDefault(thuMuc).createAccess("thu");
		var khuon = new StructureTemplateManager(tep, kho, DataFixers.getDataFixer(), so.lookupOrThrow(Registries.BLOCK));
		var khoaChieu = ResourceKey.create(Registries.DIMENSION, Identifier.parse(ChiMuc.MIEN));
		var nguon = new ChiMuc.Nguon(gen, rai, so, khuon, cao, khoaChieu);

		Set<String> tatCa = new HashSet<>();
		for (var id : so.lookupOrThrow(Registries.STRUCTURE).keySet()) if (id.getNamespace().equals("thapdem")) tatCa.add(id.getPath());
		Kiem.dung("mien co du cong trinh 2.0 trong sinh the gioi", tatCa.size() == dq2nen.Kho2.tatCa("congtrinh").size(), tatCa.size());

		var quanLy = new StructureManager(null, new WorldOptions(HAT, true, false), null);
		var hop = PalettedContainerFactory.create(so);
		var ten = so.lookupOrThrow(Registries.STRUCTURE);
		List<String> sai = new ArrayList<>();
		int coNoi = 0, oCo = 0, oXem = 0;
		double lau = 0, tong = 0, lauHet = 0;
		int lan = 12;
		for (int i = 0; i < lan; i++) {
			BlockPos gan = new BlockPos(i * 3000 - 15000, 80, i * 1700 - 9000);
			var o = ChiMuc.oXem(rai, gan, tatCa);
			// phần đối chiếu chạy trên các luồng sinh đất của game, cùng lúc với phép dò
			List<CompletableFuture<ProtoChunk>> game = o.stream().map(x -> {
				var c = new ProtoChunk(x.chunk(), UpgradeData.EMPTY, cao, hop, null);
				return gen.createStructures(so, rai, quanLy, c, khuon, khoaChieu).thenApply(k -> c);
			}).toList();
			long t = System.nanoTime();
			ChiMuc.Thay thay = ChiMuc.doNen(nguon, gan, tatCa, () -> false);
			double ms = (System.nanoTime() - t) / 1e6;
			lau = Math.max(lau, ms);
			tong += ms;
			ChiMuc.Thay can = null, cuoi = null;
			Set<String> daThay = new HashSet<>();
			for (var f : game) {
				oXem++;
				for (var e : f.join().getAllStarts().entrySet()) {
					Identifier id = ten.getKey(e.getKey());
					if (id == null || !id.getNamespace().equals("thapdem")) continue;
					oCo++;
					BlockPos tam = tam(e.getValue());
					if (Math.hypot(tam.getX() - gan.getX(), tam.getZ() - gan.getZ()) > ChiMuc.XA_CHUNK * 16) continue;
					var thu = new ChiMuc.Thay(id.getPath(), tam);
					if (can == null) can = thu;
					if (daThay.add(thu.ma())) cuoi = thu;
				}
			}
			if (can != null) coNoi++;
			// hỏi đúng một mã nằm ở ô xa nhất, rồi hỏi những mã không có quanh đây: phải xem hết các ô
			if (cuoi != null) {
				t = System.nanoTime();
				ChiMuc.Thay xa = ChiMuc.doNen(nguon, gan, Set.of(cuoi.ma()), () -> false);
				lauHet = Math.max(lauHet, (System.nanoTime() - t) / 1e6);
				if (!cuoi.equals(xa)) sai.add(gan.toShortString() + " ma " + cuoi.ma() + ": game " + cuoi + ", do " + xa);
				Set<String> vang = new HashSet<>(tatCa);
				vang.removeAll(daThay);
				ChiMuc.Thay khong = ChiMuc.doNen(nguon, gan, vang, () -> false);
				if (khong != null) sai.add(gan.toShortString() + ": khong co ma nao trong so hoi ma do ra " + khong);
			}
			if (!java.util.Objects.equals(can, thay)) sai.add(gan.toShortString() + ": game " + can + ", do " + thay);
		}
		Kiem.dung("noi do ra dung bang noi game dat, ca ma lan toa do", sai.isEmpty() && coNoi > 0, coNoi + "/" + lan + " cho co cong trinh, " + oCo + "/" + oXem + " o co cong trinh, sai " + sai);
		Kiem.dung("mot lan do khong qua 5 giay o luong nen", lau < 5000 && lauHet < 5000, "trung binh " + Math.round(tong / lan) + " ms, lau nhat " + Math.round(lau) + " ms, xem het cac o lau nhat " + Math.round(lauHet) + " ms");

		BlockPos gan = new BlockPos(0, 80, 0);
		Kiem.dung("bi bo thi thoi ngay", ChiMuc.doNen(nguon, gan, tatCa, () -> true) == null, "null");
		Kiem.dung("ma khong co that thi khong co o nao de xem", ChiMuc.oXem(rai, gan, Set.of("x99_9")).isEmpty(), "rong");
		kho.close();
		try (var ds = Files.walk(thuMuc)) {
			for (Path p : ds.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
		}
		Kiem.xong();
	}

	private static BlockPos tam(StructureStart st) {
		return net.minecraft.world.level.levelgen.structure.BoundingBox.encapsulatingBoxes(st.getPieces().stream().map(p -> p.getBoundingBox()).toList()).orElseThrow().getCenter();
	}
}
