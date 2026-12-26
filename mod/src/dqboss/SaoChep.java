package dqboss;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/** Đồ huyền thoại của boss (dấu dq_boss) không được sao chép bằng Imitation Crystal của MCEndgame. */
public final class SaoChep {
	private SaoChep() {}

	/** null: cho làm tiếp. Khác null: từ chối, người đang mở lò đã được báo. */
	public static @Nullable MutableComponent chan(AbstractContainerMenu lo, Item vien, ItemStack mon) {
		if (!BuiltInRegistries.ITEM.getKey(vien).toString().equals("mcendgame:imitation_crystal")) return null;
		CustomData d = mon.get(DataComponents.CUSTOM_DATA);
		if (d == null || !d.copyTag().contains("dq_boss")) return null;
		MutableComponent loi = DqBoss.hien("Đồ huyền thoại của boss không thể sao chép.", ChatFormatting.RED);
		for (Slot o : lo.slots) if (o.container instanceof Inventory tui && tui.player instanceof ServerPlayer p) {
			p.sendSystemMessage(loi, false);
			break;
		}
		return loi;
	}
}
