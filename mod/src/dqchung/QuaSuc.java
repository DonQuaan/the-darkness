package dqchung;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Quà tăng sức cho người chơi mà boss và raid cùng phát. */
public final class QuaSuc {
	private static boolean daBao;
	private static final Set<String> thieuMon = new HashSet<>();

	private QuaSuc() {}

	/** n viên của món id (đá rune của mod Runeforged, gọi theo tên để không phụ thuộc mod). Không có món đó thì rỗng. */
	public static ItemStack da(String id, int n) {
		if (n <= 0) return ItemStack.EMPTY;
		Item mon = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElse(null);
		if (mon != null) return new ItemStack(mon, n);
		if (thieuMon.add(id)) DqChung.LOG.warn("[QuaSuc] khong co mon {}, khong phat", id);
		return ItemStack.EMPTY;
	}

	/** n cuốn Sách Cường Hoá quay từ bảng của datapack (tự dựng tay thì không xếp chồng được với sách sẵn có). Thiếu bảng thì rỗng. */
	public static List<ItemStack> sachCuongHoa(ServerPlayer p, int n) {
		List<ItemStack> ra = new ArrayList<>();
		if (n <= 0) return ra;
		LootTable t = p.level().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse("giap:sach/cuong_hoa")));
		if (t == LootTable.EMPTY) {
			if (!daBao) DqChung.LOG.warn("[QuaSuc] thieu bang giap:sach/cuong_hoa (datapack canbang), khong phat Sach Cuong Hoa");
			daBao = true;
			return ra;
		}
		LootParams g = new LootParams.Builder(p.level()).withParameter(LootContextParams.THIS_ENTITY, p).withParameter(LootContextParams.ORIGIN, p.position()).create(LootContextParamSets.GIFT);
		for (int i = 0; i < n; i++) for (ItemStack s : t.getRandomItems(g)) {
			for (ItemStack c : ra) {
				if (s.isEmpty() || !ItemStack.isSameItemSameComponents(c, s)) continue;
				int them = Math.min(s.getCount(), c.getMaxStackSize() - c.getCount());
				c.grow(them);
				s.shrink(them);
			}
			if (!s.isEmpty()) ra.add(s);
		}
		return ra;
	}
}
