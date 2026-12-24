package dqduan;

import dqchung.CongTac;
import dqchung.SoDo;
import dqchung.TreoMay;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Hai số đo của Đợt 1: quặng kim cương mỗi người đào được, và ai chơi gần ai. Chỉ chạy trên luồng game. */
final class SoLieu {
	/** Cùng chiều và cách nhau tối đa chừng này khối thì tính là chơi gần nhau. */
	private static final double GAN = 128;
	private static final int GIU_NGAY = 28;
	/** Quặng kim cương đã đào, chưa ghi sổ. */
	private static final Map<UUID, Integer> KIM_CUONG = new HashMap<>();

	private SoLieu() {}

	static void dao(Player p, BlockState khoi) {
		if (p instanceof ServerPlayer && !p.isCreative() && (khoi.is(Blocks.DIAMOND_ORE) || khoi.is(Blocks.DEEPSLATE_DIAMOND_ORE))) KIM_CUONG.merge(p.getUUID(), 1, Integer::sum);
	}

	/** Gộp số của một người thành một dòng sổ đo. */
	static void xa(UUID u) {
		Integer so = KIM_CUONG.remove(u);
		if (so != null) SoDo.ghi("kimCuong", u, Map.of("so", so));
	}

	static void xaHet() {
		for (UUID u : List.copyOf(KIM_CUONG.keySet())) xa(u);
	}

	/**
	 * Mỗi phút. Ai chơi gần ai chỉ ghi khi cả hai đã xem Có gì mới. Để trong duan.json chứ không trong sodo.jsonl
	 * vì chi tiết này phải xoá được sau 4 tuần.
	 */
	static void phut(List<ServerPlayer> ds, long nay) {
		xaHet();
		So.d.gan.keySet().removeIf(k -> nay - Long.parseLong(k) >= GIU_NGAY);
		if (!CongTac.bat("sodo")) return;
		List<ServerPlayer> co = ds.stream().filter(p -> !p.isSpectator() && !TreoMay.dangTreo(p) && So.d.coGiMoi.containsKey(p.getStringUUID())).toList();
		for (int i = 0; i < co.size(); i++) {
			for (int j = i + 1; j < co.size(); j++) {
				ServerPlayer a = co.get(i), b = co.get(j);
				double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
				if (a.level() != b.level() || dx * dx + dz * dz > GAN * GAN) continue;
				String u = a.getStringUUID(), v = b.getStringUUID();
				So.d.gan.computeIfAbsent(Long.toString(nay), k -> new LinkedHashMap<>()).merge(u.compareTo(v) < 0 ? u + "|" + v : v + "|" + u, 1, Integer::sum);
				So.doi = true;
			}
		}
	}
}
