package dq2congtrinh;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.mojang.brigadier.StringReader;
import com.mojang.serialization.MapCodec;
import dq2nen.Kho2;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.commands.arguments.selector.EntitySelectorParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** Kiểm dốc trước cửa công trình 2.0 (DiaHinh), chiều đi ra của bài the-gioi-1, và bộ lọc đếm bệ đang cháy. */
public class ThuDiaHinh {
	/** Đất phẳng cao y mọi nơi, đếm số lần bị hỏi. */
	static final class DatPhang extends ChunkGenerator {
		int cao, hoi, x, z;

		DatPhang() {
			super(null, h -> null);
		}

		@Override public int getFirstFreeHeight(int x, int z, Heightmap.Types t, LevelHeightAccessor c, RandomState r) {
			hoi++;
			this.x = x;
			this.z = z;
			return t == Heightmap.Types.WORLD_SURFACE_WG ? cao : -999;
		}

		@Override protected MapCodec<? extends ChunkGenerator> codec() { return null; }

		@Override public void spawnOriginalMobs(WorldGenRegion w) {}

		@Override public int getGenDepth() { return 384; }

		@Override public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess c, Blender b, RandomState r, StructureManager m, WorldGenRegion w, Set<Holder<Biome>> s) { return null; }

		@Override public int getSeaLevel() { return 63; }

		@Override public int getMinY() { return -64; }

		@Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor c, RandomState r) { return null; }

		@Override public void addDebugScreenInfo(BiConsumer<String, String> c, RandomState r, BlockPos o, SamplerContext s) {}
	}

	static StructureStart dung(BoundingBox hop, Rotation quay, TerrainAdjustment dap) {
		Structure s = new Structure(new Structure.StructureSettings(HolderSet.empty(), Map.of(), GenerationStep.Decoration.SURFACE_STRUCTURES, dap)) {
			@Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) { return Optional.empty(); }

			@Override public StructureType<?> type() { return StructureType.JIGSAW; }
		};
		StructurePiece m = new StructurePiece(StructurePieceType.JIGSAW, 0, hop) {
			@Override public Rotation getRotation() { return quay; }

			@Override protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {}

			@Override public void postProcess(WorldGenLevel w, StructureManager q, ChunkGenerator g, RandomSource r, BoundingBox b, ChunkPos c, BlockPos o) {}
		};
		return new StructureStart(s, new ChunkPos(0, 0), 0, new PiecesContainer(List.of(m)));
	}

	static Holder<Structure> ma(String id) {
		return Holder.Reference.createStandAlone(new HolderOwner<>() {}, ResourceKey.create(Registries.STRUCTURE, Identifier.parse(id)));
	}

	static BoundingBox hop(JsonObject o, int quay) {
		var kt = o.getAsJsonArray("kich_thuoc");
		int d = kt.get(0).getAsInt(), c = kt.get(1).getAsInt(), r = kt.get(2).getAsInt();
		return quay % 2 == 0 ? new BoundingBox(100, 60, -300, 99 + d, 59 + c, -301 + r) : new BoundingBox(100, 60, -300, 99 + r, 59 + c, -301 + d);
	}

	public static void main(String[] z) throws Exception {
		Kiem.moGame();
		Kiem.moKho();
		var tat = Kho2.tatCa("congtrinh");
		Rotation[] cacQuay = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

		// hình học: mọi khuôn, bốn hướng quay
		String sai = "";
		int cuaNam = 0, thut = 0, canhKhac = 0;
		for (var e : tat.entrySet()) for (int q = 0; q < 4; q++) {
			JsonObject o = e.getValue();
			BoundingBox h = hop(o, q);
			DiaHinh.Cua c = DiaHinh.cua(o, h, q);
			var moc = new KieuViec.Cho(null, "", e.getKey(), o, h, q).moc("cua");
			if (c == null) {
				if (!moc.isEmpty()) sai += e.getKey() + ":mat cua ";
				continue;
			}
			boolean dung = BlockPos.containing(moc.getFirst()).equals(new BlockPos(c.x(), c.y(), c.z()));
			dung &= Math.abs(c.dx()) + Math.abs(c.dz()) == 1;
			int xa = (c.doX() - c.x()) * c.dx() + (c.doZ() - c.z()) * c.dz();
			dung &= xa >= DiaHinh.XA && c.doX() - c.x() == xa * c.dx() && c.doZ() - c.z() == xa * c.dz();
			dung &= c.doX() < h.minX() || c.doX() > h.maxX() || c.doZ() < h.minZ() || c.doZ() > h.maxZ();
			int[] nam = Thu2A.huongNam(q);
			boolean namKhong = c.dx() == nam[0] && c.dz() == nam[1];
			if (Thu2A.cuaNam(o)) {
				cuaNam++;
				dung &= namKhong && xa == DiaHinh.XA;
			} else if (namKhong) thut++;
			else canhKhac++;
			if (!dung) sai += e.getKey() + ":" + q + " ";
		}
		Kiem.dung("o cua va huong ra ngoai dung o moi khuon, bon huong quay; cot do nam ngoai khuon", sai.isEmpty() && cuaNam > 0 && thut > 0 && canhKhac > 0,
			tat.size() + " khuon, mep nam " + cuaNam + ", thut vao " + thut + ", canh khac " + canhKhac + " " + sai);

		// ngưỡng
		boolean nguong = true;
		for (int l = -20; l <= 40; l++) nguong &= DiaHinh.vua(l, false) == (l >= -2 && l <= 2) && DiaHinh.vua(l, true) == (l >= -4 && l <= 6);
		Kiem.dung("nguong: khong dap dat thi -2 toi 2, co dap thi -4 toi 6", nguong, "");

		// cả hàm, đúng đường StructureSetMixin gọi
		JsonObject o = tat.get("b06_1");
		boolean ca = true;
		int hoi = 0;
		DatPhang g = new DatPhang();
		for (int q = 0; q < 4; q++) for (TerrainAdjustment dap : new TerrainAdjustment[] {TerrainAdjustment.NONE, TerrainAdjustment.BEARD_THIN}) for (int l = -6; l <= 10; l++) {
			BoundingBox h = hop(o, q);
			DiaHinh.Cua c = DiaHinh.cua(o, h, q);
			g.cao = c.y() + l;
			ca &= DiaHinh.hop(ma("thapdem:b06_1"), dung(h, cacQuay[q], dap), g, null, null) == DiaHinh.vua(l, dap != TerrainAdjustment.NONE) && g.x == c.doX() && g.z == c.doZ();
			hoi++;
		}
		Kiem.dung("hop: dung nguong theo khai bao dap dat, do dung cot, moi lan hoi dung mot cot", ca && g.hoi == hoi, g.hoi + " cot cho " + hoi + " lan hoi");
		g.hoi = 0;
		g.cao = 250;
		boolean khac = DiaHinh.hop(ma("minecraft:village_plains"), dung(hop(o, 0), Rotation.NONE, TerrainAdjustment.NONE), g, null, null)
			&& DiaHinh.hop(ma("minecraft:b06_1"), dung(hop(o, 0), Rotation.NONE, TerrainAdjustment.NONE), g, null, null)
			&& DiaHinh.hop(ma("thapdem:khong_co"), dung(hop(o, 0), Rotation.NONE, TerrainAdjustment.NONE), g, null, null)
			&& DiaHinh.hop(Holder.direct(dung(hop(o, 0), Rotation.NONE, TerrainAdjustment.NONE).getStructure()), dung(hop(o, 0), Rotation.NONE, TerrainAdjustment.NONE), g, null, null);
		Kiem.dung("cong trinh cua game va mod khac: luon nhan, khong do dat", khac && g.hoi == 0, g.hoi + " cot");

		// chiều đi ra
		Kiem.dung("dat bang: di ra duoc", Thu2A.diRa(ThuCuaVao.dat(c -> 64), 64), "");
		Kiem.dung("dat truoc cua cao hon 1: ra duoc", Thu2A.diRa(ThuCuaVao.dat(c -> c > 0 ? 65 : 64), 64), "");
		Kiem.dung("cua nam duoi ho sau 3: vao duoc ma khong ra duoc", Thu2A.diVao(ThuCuaVao.dat(c -> c > 0 ? 67 : 64), 64) && !Thu2A.diRa(ThuCuaVao.dat(c -> c > 0 ? 67 : 64), 64), "");
		Kiem.dung("cua treo cao 2: ra duoc ma khong vao duoc", Thu2A.diRa(ThuCuaVao.dat(c -> c > 0 ? 62 : 64), 64) && !Thu2A.diVao(ThuCuaVao.dat(c -> c > 0 ? 62 : 64), 64), "");
		Kiem.dung("tuong kin: khong ra duoc", !Thu2A.diRa((a, y, c) -> y < 64 || c == 1 && y < 80 ? CongMien.SAN : CongMien.TRONG, 64), "");

		// chọn chỗ đặt: đất gốc có lối thẳng tới cửa
		boolean loi = coLoi(c -> 64) && coLoi(c -> 63 + Math.max(1, c)) && coLoi(c -> 64 - c) && coLoi(c -> 63);
		Kiem.dung("co loi thang: dat bang, doc deu mot khoi moi buoc len hay xuong", loi, "");
		boolean vach = coLoi(c -> c > 0 ? 66 : 64) || coLoi(c -> c > 0 ? 65 : 64) || coLoi(c -> c > 0 ? 62 : 64) || coLoi(c -> c > 3 ? 66 : 64) || coLoi(c -> c % 2 == 0 ? 63 : 65);
		Kiem.dung("khong co loi thang: vach hai khoi, go ghe hai khoi, hay phai nhay len ngay trong cua", !vach, "");
		Thu2A.O nuoc = (a, y, c) -> c > 0 ? y < 60 ? CongMien.SAN : y < 63 ? CongMien.NUOC : CongMien.TRONG : y < 63 ? CongMien.SAN : CongMien.TRONG;
		Kiem.dung("mat nuoc: cua ngang mat nuoc thi len duoc, cao hon mot khoi thi khong", Thu2A.coLoi(nuoc, c -> 63, 63) && !Thu2A.coLoi(nuoc, c -> 63, 64), "");
		Thu2A.O la = (a, y, c) -> y < 64 ? CongMien.SAN : c == 2 && y == 65 ? CongMien.LA : CongMien.TRONG;
		Kiem.dung("la cay che ngang nguoi: khong tinh la co loi", !Thu2A.coLoi(la, c -> 64, 64), "");

		// bệ đang cháy: ghi khối như khối trưng bày của game rồi so như bộ chọn nbt= của game
		String[] nua = Thu2A.BE_CHAY.split("nbt=!");
		CompoundTag loc = TagParser.parseCompoundFully(nua[1]);
		boolean chay = !khop(loc, "campfire[lit=true]"), tatRoi = !khop(loc, "campfire[lit=false]");
		Kiem.dung("bo loc be chay: dang chay thi dem, da tat thi khong", chay && !tatRoi, "chay " + chay + ", tat " + tatRoi);
		Kiem.dung("bo loc cu khong bao gio thay be chay", !khop(TagParser.parseCompoundFully("{block_state:{properties:{lit:\"true\"}}}"), "campfire[lit=true]"), "");
		boolean doc;
		try {
			new EntitySelectorParser(new StringReader("@e[tag=a" + Thu2A.BE_CHAY + "]"), true).parse();
			doc = true;
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			doc = false;
		}
		Kiem.dung("bo chon cua game doc duoc bo loc", doc, Thu2A.BE_CHAY);
		Kiem.xong();
	}

	/** Đất đặc dưới độ cao cho sẵn. Chỗ nào nhận thì đi thử cả hai chiều cũng phải được, nếu không là bài tự mâu thuẫn. */
	private static boolean coLoi(java.util.function.IntUnaryOperator cao) {
		Thu2A.O o = ThuCuaVao.dat(cao::applyAsInt);
		boolean co = Thu2A.coLoi(o, cao, 64);
		if (co && !(Thu2A.diVao(o, 64) && Thu2A.diRa(o, 64))) throw new AssertionError("co loi thang ma khong di duoc hai chieu");
		return co;
	}

	private static boolean khop(CompoundTag loc, String khoi) {
		CompoundTag t = new CompoundTag();
		t.put("block_state", BlockState.CODEC.encodeStart(NbtOps.INSTANCE, ViecCT.khoi(khoi)).getOrThrow());
		return NbtUtils.compareNbt(loc, t, true);
	}
}
