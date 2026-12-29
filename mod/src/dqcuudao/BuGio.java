package dqcuudao;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Bù giờ: đọc thống kê cũ đúng một lần lúc khai mở. Trả điểm cộng thẳng của từng Đạo (đã kẹp). */
final class BuGio {
	/** Quãng đường đi và chạy (cm) tính một chunk. */
	private static final double CM_MOI_CHUNK = 1600;

	private BuGio() {}

	static Map<Dao, Double> tinh(ServerPlayer p) {
		Map<Dao, Double> m = new EnumMap<>(Dao.class);
		cong(m, Dao.SATPHAT, "quai", rieng(p, Stats.MOB_KILLS));
		cong(m, Dao.VIENDU, "di", (rieng(p, Stats.WALK_ONE_CM) + (double) rieng(p, Stats.SPRINT_ONE_CM)) / CM_MOI_CHUNK);
		cong(m, Dao.NGUAN, "ca", rieng(p, Stats.FISH_CAUGHT));
		cong(m, Dao.NGUTHU, "sinh", rieng(p, Stats.ANIMALS_BRED));
		cong(m, Dao.PHUKHI, "ban", rieng(p, Stats.ENCHANT_ITEM));
		for (Block b : BuiltInRegistries.BLOCK) {
			int n = p.getStats().getValue(Stats.BLOCK_MINED.get(b));
			if (n > 0) dao(m, b, n);
		}
		for (Item i : BuiltInRegistries.ITEM) {
			if (i instanceof BlockItem bi && datDuoc(bi.getBlock())) {
				// đặt rồi đào lại không tính là xây
				int n = p.getStats().getValue(Stats.ITEM_USED.get(i)) - p.getStats().getValue(Stats.BLOCK_MINED.get(bi.getBlock()));
				if (n > 0) cong(m, Dao.KIENTAO, "dat", n);
			}
			String khoa = NgheStat.khoaMon(i);
			if (khoa != null) cong(m, Dao.HOATHUC, khoa, p.getStats().getValue(Stats.ITEM_CRAFTED.get(i)));
		}
		return kep(m);
	}

	private static int rieng(ServerPlayer p, Identifier khoa) {
		return p.getStats().getValue(Stats.CUSTOM.get(khoa));
	}

	private static void cong(Map<Dao, Double> m, Dao d, String khoa, double viec) {
		if (viec > 0) m.merge(d, viec * CauHinh.diem(d, khoa), Double::sum);
	}

	/** Phân loại khối đã đào. */
	private static void dao(Map<Dao, Double> m, Block b, int n) {
		BlockState st = b.defaultBlockState();
		String quang = st.is(the("coal_ores")) ? "than" : st.is(the("iron_ores")) ? "sat" : st.is(the("copper_ores")) ? "dong"
			: b == Blocks.NETHER_GOLD_ORE ? "vangnether" : st.is(the("gold_ores")) ? "vang" : st.is(the("redstone_ores")) ? "dado"
			: st.is(the("lapis_ores")) ? "lapis" : st.is(the("diamond_ores")) ? "kimcuong" : st.is(the("emerald_ores")) ? "ngoc"
			: b == Blocks.NETHER_QUARTZ_ORE ? "thachanh" : b == Blocks.ANCIENT_DEBRIS ? "codai"
			: CauHinh.quangThem.contains(BuiltInRegistries.BLOCK.getKey(b).toString()) ? "khac"
			: st.is(BlockTags.BASE_STONE_OVERWORLD) || st.is(BlockTags.BASE_STONE_NETHER) ? "da" : null;
		if (quang != null) cong(m, Dao.KHAISON, quang, n);
		else if (st.is(BlockTags.LOGS)) cong(m, Dao.DIENVIEN, "go", n);
		else if (b == Blocks.PUMPKIN || b == Blocks.MELON) cong(m, Dao.DIENVIEN, "bidua", n);
		else if (mia(b)) cong(m, Dao.DIENVIEN, "mia", n);
		else if (b instanceof CropBlock || b instanceof NetherWartBlock || b instanceof CocoaBlock) cong(m, Dao.DIENVIEN, "cay", n);
	}

	private static TagKey<Block> the(String ma) {
		return TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace(ma));
	}

	private static boolean mia(Block b) {
		return b == Blocks.SUGAR_CANE || b == Blocks.BAMBOO || b == Blocks.CACTUS;
	}

	/** Đặt khối này có tính là xây không: bỏ cây trồng, hạt, thực vật và khối bị loại. */
	private static boolean datDuoc(Block b) {
		return !(b instanceof VegetationBlock || b instanceof CocoaBlock || mia(b)) && !CauHinh.loaiTruDat.contains(BuiltInRegistries.BLOCK.getKey(b).toString());
	}

	/** Nhân hệ số bù, kẹp mỗi Đạo, vượt trần tổng thì co đều. */
	private static Map<Dao, Double> kep(Map<Dao, Double> m) {
		m.replaceAll((d, v) -> Math.min(CauHinh.buGioTranDao, v * CauHinh.buGioHeSo));
		double tong = 0;
		for (double v : m.values()) tong += v;
		if (tong > CauHinh.buGioTranTong) {
			double co = CauHinh.buGioTranTong / tong;
			m.replaceAll((d, v) -> v * co);
		}
		m.values().removeAll(List.of(0.0));
		return m;
	}
}
