package dq2congtrinh;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.debug.LevelDebugSynchronizers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.Strategy;

/**
 * Đổi sân ở ô vừa nạp lại từ đĩa: cờ và rương của sân cũ còn là dữ liệu chờ (pendingBlockEntities) trong chunk.
 * Chạy đúng hàm xoa, dat của DanSan trên LevelChunk thật; thế giới giả chỉ chuyển lời gọi vào chunk ấy.
 */
public class ThuRuotSan {
	private static final int NEN = 4;

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		BlockState co = Blocks.WALL_BANNER.red().defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH);
		BlockState coKhac = co.setValue(WallBannerBlock.FACING, Direction.SOUTH);
		BlockState ruong = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
		thu("san moi de trong", co, "banner", null, null);
		thu("san moi dat da", co, "banner", Blocks.STONE.defaultBlockState(), null);
		thu("san moi dat co quay huong khac", co, "banner", coKhac, null);
		thu("ruong cu, san moi dat sa thach do", ruong, "chest", Blocks.RED_SANDSTONE.defaultBlockState(), null);
		// cùng một loại rương mà khuôn có ghi dữ liệu: đồ của trận trước không được sống lại
		thu("ruong cu, san moi dat ruong", ruong, "chest", ruong, new CompoundTag());
		Kiem.xong();
	}

	private static void thu(String ten, BlockState cu, String loai, BlockState moi, CompoundTag ruotMoi) throws Exception {
		TheGioi w = cap(TheGioi.class);
		w.chunk = new LevelChunk(w, new ChunkPos(0, 0));
		w.chunk.setLoaded(true);
		int n = DanSan.o(0, 3, 4, 5);
		BlockPos o = new BlockPos(3, NEN + 4, 5);
		w.chunk.getSection(w.chunk.getSectionIndex(o.getY())).setBlockState(0, 0, 0, Blocks.STONE.defaultBlockState(), false);
		w.chunk.getSection(w.chunk.getSectionIndex(o.getY())).setBlockState(o.getX(), o.getY() & 15, o.getZ(), cu, false);
		CompoundTag ruot = new CompoundTag();
		ruot.putString("id", "minecraft:" + loai);
		ruot.putInt("x", o.getX());
		ruot.putInt("y", o.getY());
		ruot.putInt("z", o.getZ());
		ruot.putString("CustomName", "do cua tran truoc");
		w.chunk.setBlockEntityNbt(ruot);
		Kiem.dung(ten + ": dau bai co du lieu cho", cho(w.chunk).containsKey(o), cho(w.chunk).keySet());

		DanSan d = cap(DanSan.class);
		DanSan.Khuon k = new DanSan.Khuon(new BlockState[DanSan.TONG], new HashMap<>());
		k.o()[n] = moi;
		if (ruotMoi != null) k.be().put(n, ruotMoi);
		dat(d, "w", w);
		dat(d, "goc", new BlockPos(0, NEN, 0));
		dat(d, "p", new BlockPos.MutableBlockPos());
		dat(d, "khuon", k);
		for (String ham : new String[] {"xoa", "dat"}) {
			var m = DanSan.class.getDeclaredMethod(ham, int.class);
			m.setAccessible(true);
			try {
				m.invoke(d, n);
			} catch (java.lang.reflect.InvocationTargetException e) {
				throw new IllegalStateException(ten + ", " + ham, e.getCause());
			}
		}
		BlockState nay = w.chunk.getBlockState(o);
		BlockEntity be = w.chunk.getBlockEntities().get(o);
		Kiem.dung(ten + ": khoi dung nhu khuon", moi == null ? nay.isAir() : nay == moi, nay);
		Kiem.dung(ten + ": khong con du lieu cho cua khoi cu", !cho(w.chunk).containsKey(o), cho(w.chunk).get(o));
		Kiem.dung(ten + ": du lieu dang song hop voi khoi", nay.hasBlockEntity() ? be != null && be.isValidBlockState(nay) : be == null, be);
		if (be != null) Kiem.dung(ten + ": khong giu do cua tran truoc", !be.saveWithoutMetadata(w.registryAccess()).contains("CustomName"), be.saveWithoutMetadata(w.registryAccess()));
	}

	@SuppressWarnings("unchecked")
	private static Map<BlockPos, CompoundTag> cho(LevelChunk c) throws Exception {
		Field f = net.minecraft.world.level.chunk.ChunkAccess.class.getDeclaredField("pendingBlockEntities");
		f.setAccessible(true);
		return (Map<BlockPos, CompoundTag>) f.get(c);
	}

	private static void dat(Object o, String ten, Object gia) throws Exception {
		Field f = o.getClass().getDeclaredField(ten);
		f.setAccessible(true);
		f.set(o, gia);
	}

	@SuppressWarnings("unchecked")
	static <T> T cap(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	/** Đổi khối thì chunk báo cho bộ ánh sáng; bài này không xét ánh sáng nên bộ ấy không làm gì. */
	static final class Kho extends ServerChunkCache {
		private Kho() {
			super(null, null, null, null, null, null, 0, 0, false, null);
		}

		@Override
		public ThreadedLevelLightEngine getLightEngine() {
			try {
				return cap(AnhSang.class);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}
	}

	static final class AnhSang extends ThreadedLevelLightEngine {
		private AnhSang() {
			super(null, null, false, null, null);
		}

		@Override
		public void checkBlock(BlockPos o) {}
	}

	/** Không qua hàm dựng; chỉ các hàm mà chunk và DanSan gọi tới là có thật. */
	static final class TheGioi extends ServerLevel {
		LevelChunk chunk;

		private TheGioi() {
			super(null, null, null, null, null, null, null, false);
		}

		@Override
		public PalettedContainerFactory palettedContainerFactory() {
			IdMapper<Holder<Biome>> quanXa = new IdMapper<>();
			Holder<Biome> mot = Holder.direct(null);
			quanXa.add(mot);
			return new PalettedContainerFactory(Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY), Blocks.AIR.defaultBlockState(), null, mot,
				Strategy.createForNoiseBiomes(quanXa), null, Strategy.createForBiomes(quanXa), null);
		}

		@Override
		public int getMinY() {
			return 0;
		}

		@Override
		public int getHeight() {
			return 64;
		}

		@Override
		public boolean isClientSide() {
			return false;
		}

		@Override
		public RegistryAccess registryAccess() {
			return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
		}

		@Override
		public ServerChunkCache getChunkSource() {
			try {
				return cap(Kho.class);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public LevelDebugSynchronizers debugSynchronizers() {
			try {
				LevelDebugSynchronizers x = cap(LevelDebugSynchronizers.class);
				dat(x, "sleeping", true);
				return x;
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public void onBlockEntityAdded(BlockEntity b) {}

		@Override
		public void blockEntityChanged(BlockPos o) {}

		@Override
		public void updateNeighbourForOutputSignal(BlockPos o, Block b) {}

		@Override
		public BlockState getBlockState(BlockPos o) {
			return chunk.getBlockState(o);
		}

		@Override
		public BlockEntity getBlockEntity(BlockPos o) {
			return chunk.getBlockEntity(o, LevelChunk.EntityCreationType.IMMEDIATE);
		}

		@Override
		public boolean setBlock(BlockPos o, BlockState s, int co) {
			return chunk.setBlockState(o, s, co) != null;
		}
	}
}
