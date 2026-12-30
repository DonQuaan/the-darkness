package dq2vukhi;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Chặt Cây: chặt khúc gỗ gốc thì đổ cả cây. Chỉ cây tự nhiên: gốc mọc trên đất, thân có tán lá chưa từng bị người đặt. Cột gỗ, nhà gỗ
 * không có tán thì không đụng tới. Ngồi thì chặt một khúc.
 */
public final class DongChatCay implements Dong {
	/** Khoảng cách tối đa từ gốc theo chiều ngang và chiều cao. */
	static final int NGANG = 8, CAO = 32;
	/** Số khúc tối đa dò để xét tán: cây khổng lồ có tán tít trên cao, dò ít quá không thấy. */
	static final int XET = 256;

	/** Các khúc nối với gốc (kể cả chéo), không xuống thấp hơn gốc, gần gốc đứng trước; không gồm gốc. */
	static List<BlockPos> than(BlockPos goc, Predicate<BlockPos> laGo, int toiDa) {
		List<BlockPos> ra = new ArrayList<>();
		Set<BlockPos> thay = new HashSet<>();
		ArrayDeque<BlockPos> cho = new ArrayDeque<>();
		thay.add(goc);
		cho.add(goc);
		while (!cho.isEmpty()) {
			BlockPos c = cho.poll();
			for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
				BlockPos q = c.offset(dx, dy, dz);
				int cao = q.getY() - goc.getY();
				if (cao < 0 || cao > CAO || Math.abs(q.getX() - goc.getX()) > NGANG || Math.abs(q.getZ() - goc.getZ()) > NGANG) continue;
				if (ra.size() >= toiDa || !thay.add(q) || !laGo.test(q)) continue;
				ra.add(q);
				cho.add(q);
			}
		}
		return ra;
	}

	/** Đủ lá tự nhiên áp vào thân: ít nhất 3 ô, thân càng dài càng cần nhiều, để tường gỗ chạm một góc tán không bị coi là cây. */
	static boolean tuNhien(BlockPos goc, List<BlockPos> than, Predicate<BlockPos> laLa) {
		Set<BlockPos> la = new HashSet<>();
		int can = Math.max(3, (than.size() + 1) / 8);
		List<BlockPos> ds = new ArrayList<>(than);
		ds.add(goc);
		for (BlockPos o : ds) {
			for (Direction h : Direction.values()) {
				BlockPos q = o.relative(h);
				if (laLa.test(q)) la.add(q);
			}
			if (la.size() >= can) return true;
		}
		return false;
	}

	private static boolean datMoc(BlockState s) {
		return s.is(BlockTags.SUBSTRATE_OVERWORLD) || s.is(BlockTags.NYLIUM) || s.is(Blocks.MANGROVE_ROOTS);
	}

	private static boolean laTan(BlockState s) {
		return s.is(BlockTags.WART_BLOCKS) || s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT);
	}

	@Override
	public void phaKhoi(Dung d, BlockPos o, BlockState cu) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		if (p.isShiftKeyDown() || !cu.is(BlockTags.LOGS) || !datMoc(w.getBlockState(o.below()))) return;
		Block loai = cu.getBlock();
		List<BlockPos> than = than(o.immutable(), q -> w.isLoaded(q) && w.getBlockState(q).is(loai), XET);
		if (than.isEmpty() || !tuNhien(o, than, q -> w.isLoaded(q) && laTan(w.getBlockState(q)))) return;
		int toiDa = Math.min(than.size(), d.p().nguyen("toi_da"));
		for (int i = 0; i < toiDa; i++) {
			if (!DongDaoRong.conPhaDuoc(d)) return;
			BlockPos q = than.get(i);
			if (w.getBlockState(q).is(loai)) DongDaoRong.pha(p, q);
		}
	}
}
