package dqmay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Quầy sồi đen, sồi nhạt của máy gỗ. Cây 2x2 thiếu một mầm là không lớn, mà mod Tree Harvester chỉ trồng lại trong 2 giây đồng hồ thật
 * sau khi cây đổ. Hết mầm, server khựng đúng lúc đó hay người chơi lỡ đập mầm là còn ô trống: không khối nào đổi nữa nên mắt quan sát
 * không bắn, dropper không nhả, đổ thêm mầm vào rương quầy vẫn đứng. Ô trống quá 5 giây thì lấy mầm trong dropper của quầy trồng bù.
 */
final class QuayDoi {
	/** Toạ độ trong bản vẽ "go": bốn ô mầm, bốn dropper mầm. Đổi chỗ quầy trong may_go.py thì sửa ở đây; bộ tự kiểm so với go.nbt. */
	record Quay(Block mam, List<BlockPos> goc, List<BlockPos> nha) {
		private static Quay tai(Block mam, int x) {
			return new Quay(mam, List.of(new BlockPos(x, 13, 29), new BlockPos(x + 1, 13, 29), new BlockPos(x, 13, 30), new BlockPos(x + 1, 13, 30)),
				List.of(new BlockPos(x - 2, 13, 29), new BlockPos(x - 2, 13, 30), new BlockPos(x, 13, 32), new BlockPos(x + 3, 14, 29)));
		}
	}

	static final String MAY = "go";
	static final List<Quay> QUAY = List.of(Quay.tai(Blocks.DARK_OAK_SAPLING, 22), Quay.tai(Blocks.PALE_OAK_SAPLING, 33));
	private static final int NHIP = 20, DU = 5;
	/** Số nhịp liền nhau quầy còn ô trống, theo mã máy và loại mầm. */
	private static final Map<String, Integer> trong = new HashMap<>();

	private QuayDoi() {}

	static void tick(MinecraftServer s) {
		if (s.getTickCount() % NHIP != 0) return;
		for (So.May m : So.may.values()) {
			if (!MAY.equals(m.ten) || !"xong".equals(m.trangThai) || !Boolean.TRUE.equals(Canh.dangBat(s, m))) continue;
			for (Quay q : QUAY) nhip(Canh.chieu(s, m.chieu), m.goc(), q, m.id);
		}
	}

	/** Một nhịp của một quầy; trả số mầm vừa trồng bù. */
	static int nhip(ServerLevel w, BlockPos g, Quay q, String id) {
		String khoa = id + " " + q.mam.getDescriptionId();
		List<BlockPos> thieu = thieu(w, g, q);
		if (thieu.isEmpty()) {
			trong.remove(khoa);
			return 0;
		}
		if (trong.merge(khoa, 1, Integer::sum) < DU || !lay(w, g, q, thieu.size())) return 0;
		trong.remove(khoa);
		for (BlockPos p : thieu) w.setBlock(p, q.mam.defaultBlockState(), Block.UPDATE_ALL);
		DqMay.LOG.info("[May] {} trong bu {} mam {} o {}", id, thieu.size(), q.mam.getDescriptionId(), thieu);
		return thieu.size();
	}

	/** Các ô mầm còn trống; rỗng khi đủ mầm, khi còn thân cây ở gốc (đang chặt, chặt dở) hoặc chunk chưa nạp. */
	private static List<BlockPos> thieu(ServerLevel w, BlockPos g, Quay q) {
		List<BlockPos> ra = new ArrayList<>(4);
		for (BlockPos o : q.goc) {
			BlockPos p = g.offset(o);
			if (!w.isLoaded(p)) return List.of();
			BlockState b = w.getBlockState(p);
			if (b.is(q.mam)) continue;
			// không khí, hoặc "chỗ đào" mod Little Joys mọc lên trên bùn trống
			if (!b.canBeReplaced() || !b.getFluidState().isEmpty() || !q.mam.defaultBlockState().canSurvive(w, p)) return List.of();
			ra.add(p);
		}
		return ra;
	}

	/** Lấy đúng n mầm trong các dropper của quầy; không đủ thì không lấy gì: trồng lẻ làm mắt quan sát bắn, dropper nhả mất số còn lại. */
	private static boolean lay(ServerLevel w, BlockPos g, Quay q, int n) {
		List<Container> nha = new ArrayList<>(4);
		int co = 0;
		for (BlockPos o : q.nha) {
			BlockPos p = g.offset(o);
			if (!w.isLoaded(p) || !(w.getBlockEntity(p) instanceof Container c)) continue;
			nha.add(c);
			co += c.countItem(q.mam.asItem());
		}
		if (co < n) return false;
		for (Container c : nha)
			for (int i = 0; i < c.getContainerSize() && n > 0; i++)
				if (c.getItem(i).is(q.mam.asItem())) n -= c.removeItem(i, n).getCount();
		return true;
	}
}
