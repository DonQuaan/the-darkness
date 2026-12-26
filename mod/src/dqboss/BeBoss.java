package dqboss;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.blay09.mods.waystones.api.MutableWaystone;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.core.WaystoneIndexManager;
import net.blay09.mods.waystones.core.WaystoneSyncManager;
import net.blay09.mods.waystones.store.SavedDataWaystonesStore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Bệ hồi sinh ngoài sân và cột dịch chuyển (mod Waystones, vắng thì bỏ qua) mang tên boss. */
final class BeBoss {
	static final boolean CO_COT = FabricLoader.getInstance().isModLoaded("waystones");
	/** Cách mép sân, thử lần lượt; chừa biên vì toạ độ làm tròn về giữa khối. */
	private static final int[] XA = {32, 28, 36, 26, 38, 25, 39};
	/** Cột cùng tên trong tầm này quanh giữa sân là cột của chỗ boss này. */
	private static final int CHUNG_CHO = 128;
	/** Từ bệ phải đi bộ tới được ít nhất chừng này ô (kể cả ô bệ), không thì là hốc kín. */
	private static final int LOI_CAN = 16;

	private BeBoss() {}

	/** Chỗ đứng được cách mép sân 24-40 khối, gần độ cao giữa sân; null nếu quanh đây không có. */
	static @Nullable Vec3 tim(ServerLevel w, Vec3 nha, int banKinh) {
		for (int cao : new int[] {24, 48}) for (int xa : XA) for (int i = 0; i < 16; i++) {
			double g = i * Math.PI / 8;
			double r = banKinh + xa;
			BlockPos o = BlockPos.containing(nha.x + Math.cos(g) * r, nha.y, nha.z + Math.sin(g) * r);
			w.getChunk(o); // chưa nạp thì cả cột coi như trống
			for (int k = 0; k <= cao; k++) {
				if (dungBe(w, o.above(k))) return Vec3.atBottomCenterOf(o.above(k));
				if (dungBe(w, o.below(k))) return Vec3.atBottomCenterOf(o.below(k));
			}
		}
		return null;
	}

	/** Đứng được và có lối đi ra. */
	static boolean dungBe(ServerLevel w, BlockPos p) {
		return anToan(w, p) && coLoi(w, p);
	}

	/** Loang qua các ô đứng được kề ngang, chênh cao tối đa 1; đủ LOI_CAN ô thì dừng. */
	private static boolean coLoi(ServerLevel w, BlockPos dau) {
		Set<BlockPos> da = new HashSet<>();
		Deque<BlockPos> cho = new ArrayDeque<>();
		da.add(dau);
		cho.add(dau);
		while (!cho.isEmpty()) {
			BlockPos p = cho.poll();
			for (Direction d : Direction.Plane.HORIZONTAL) for (int cao = -1; cao <= 1; cao++) {
				BlockPos q = p.relative(d).above(cao);
				// bước lên cần trống trên đầu chỗ đang đứng, bước xuống cần trống trên đầu chỗ tới
				if (da.contains(q) || cao > 0 && !trong(w, p.above(2)) || cao < 0 && !trong(w, q.above(2)) || !anToan(w, q)) continue;
				da.add(q);
				if (da.size() >= LOI_CAN) return true;
				cho.add(q);
			}
		}
		return false;
	}

	private static boolean trong(ServerLevel w, BlockPos p) {
		return w.getBlockState(p).getCollisionShape(w, p).isEmpty();
	}

	/** Sàn chắc, thân và đầu trống, không lửa, không dung nham kề bên; nước chỉ được ngập tới chân. */
	static boolean anToan(ServerLevel w, BlockPos p) {
		if (p.getY() <= w.getMinY() + 1 || p.getY() >= w.getMaxY() - 1 || w.dimension() == Level.NETHER && p.getY() >= 127) return false;
		BlockState san = w.getBlockState(p.below());
		if (!san.isFaceSturdy(w, p.below(), Direction.UP) || san.is(Blocks.MAGMA_BLOCK)) return false;
		for (BlockPos o : new BlockPos[] {p, p.above()}) {
			BlockState s = w.getBlockState(o);
			if (!s.getCollisionShape(w, o).isEmpty() || s.is(BlockTags.FIRE) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.LAVA)) return false;
		}
		if (!w.getFluidState(p.above()).isEmpty()) return false;
		for (Direction d : Direction.Plane.HORIZONTAL) if (w.getBlockState(p.relative(d)).is(Blocks.LAVA)) return false;
		return true;
	}

	/** Mọc cột cạnh bệ nếu chỗ boss này chưa có. Hỏng cột thì trận vẫn chạy. */
	static void moc(ServerLevel w, Vec3 nha, Vec3 be, String ten) {
		if (!CO_COT) return;
		try {
			// sân rộng thì bệ ở xa: nới tầm tìm cột cũ để không mọc thêm cột mỗi trận
			if (!Ws.ds(w, nha, ten, Math.max(CHUNG_CHO, Math.hypot(be.x - nha.x, be.z - nha.z) + 24)).isEmpty()) return;
			BlockPos p = choCot(w, BlockPos.containing(be));
			if (p == null) DqBoss.LOG.warn("[Boss] khong co cho moc cot dich chuyen cua {}", ten);
			else Ws.moc(w, p, ten);
		} catch (RuntimeException | LinkageError e) {
			DqBoss.LOG.error("[Boss] khong dat duoc cot dich chuyen cua {}", ten, e);
		}
	}

	/** Cột đứng sát bệ chứ không đè lên chỗ người hồi sinh. */
	private static @Nullable BlockPos choCot(ServerLevel w, BlockPos be) {
		for (int xa = 1; xa <= 3; xa++) for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos p = be.relative(d, xa);
			if (w.getBlockState(p).canBeReplaced() && w.getBlockState(p.above()).canBeReplaced() && w.getFluidState(p).isEmpty() && w.getBlockState(p.below()).isFaceSturdy(w, p.below(), Direction.UP)) return p;
		}
		return null;
	}

	/** Chỉ cho bộ tự kiểm: tên các cột của chỗ boss này. */
	static List<String> tenCot(ServerLevel w, Vec3 nha, String ten) {
		return CO_COT ? Ws.ds(w, nha, ten, CHUNG_CHO).stream().map(c -> c.getName().getString()).toList() : List.of();
	}

	/** Chỉ cho bộ tự kiểm: gỡ các cột của chỗ boss này. */
	static void goCot(ServerLevel w, Vec3 nha, String ten) {
		if (CO_COT) Ws.go(w, nha, ten);
	}

	/** Lớp riêng để server không có Waystones không phải nạp lớp của mod đó. */
	private static final class Ws {
		static List<Waystone> ds(ServerLevel w, Vec3 nha, String ten, double tam) {
			return WaystonesAPI.getAllWaystones(w.getServer()).stream().filter(c -> c.getDimension() == w.dimension()
				&& Math.hypot(c.getPos().getX() - nha.x, c.getPos().getZ() - nha.z) < tam
				&& (c.getName().getString().equals(ten) || c.getName().getString().startsWith(ten + " "))).map(c -> (Waystone) c).toList();
		}

		static void moc(ServerLevel w, BlockPos p, String ten) {
			MinecraftServer s = w.getServer();
			UUID id = WaystonesAPI.placeWaystone(w, p, WaystoneTypes.ANDESITE).orElseThrow().getWaystoneUid();
			var kho = SavedDataWaystonesStore.get(s);
			Waystone c = kho.getWaystoneById(id).orElseThrow();
			String moi = ten;
			for (int i = 2; kho.findWaystoneByName(moi).isPresent(); i++) moi = ten + " " + i;
			WaystoneVisibility cu = c.getVisibility();
			((MutableWaystone) c).setName(Component.literal(moi));
			((MutableWaystone) c).setVisibility(WaystoneVisibility.GLOBAL);
			kho.updateWaystone(c);
			WaystoneIndexManager.visibilityChanged(s, c, cu);
			WaystoneSyncManager.sendWaystoneUpdateToAll(s, c);
		}

		static void go(ServerLevel w, Vec3 nha, String ten) {
			MinecraftServer s = w.getServer();
			for (Waystone c : ds(w, nha, ten, CHUNG_CHO)) {
				w.getChunk(c.getPos());
				w.setBlock(c.getPos().above(), Blocks.AIR.defaultBlockState(), 2 | 16);
				w.setBlock(c.getPos(), Blocks.AIR.defaultBlockState(), 2 | 16);
				WaystonesAPI.removeWaystoneFromDatabase(s, c);
				WaystoneIndexManager.waystoneRemoved(c);
				WaystoneSyncManager.sendWaystoneRemovalToAll(s, c, true);
			}
		}
	}
}
