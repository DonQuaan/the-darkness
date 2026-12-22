package quantri.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.Sach;

/**
 * Sách của giáp hên xui ở đe. Đe của Easy Anvils so kết quả Minecraft (có mixin) với bản gốc, thấy khác thì gọi lại hàm này nên không cần vá riêng.
 * priority 1500: chạy sau kiểm tra "không sửa được" của MCEndgame.
 */
@Mixin(value = AnvilMenu.class, priority = 1500)
abstract class AnvilMenuMixin extends ItemCombinerMenu {
	@Shadow private int repairItemCountCost;
	@Shadow private boolean onlyRenaming;
	@Shadow @Final private DataSlot cost;

	private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
		super(type, id, inventory, access, slots);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void quantri$dungSach(CallbackInfo ci) {
		ItemStack mon = inputSlots.getItem(0);
		ItemStack sach = inputSlots.getItem(1);
		// sách đặt nhầm ô trái cũng chặn, để không bị ép phù phép vào sách
		if (Sach.cua(sach) == null && (Sach.cua(mon) == null || sach.isEmpty())) return;
		ci.cancel();
		var kq = Sach.thu(mon, sach);
		onlyRenaming = false;
		repairItemCountCost = kq == null ? 0 : kq.soSach();
		cost.set(kq == null ? 0 : kq.xp());
		resultSlots.setItem(0, kq == null ? ItemStack.EMPTY : kq.mon());
		broadcastChanges();
	}
}
