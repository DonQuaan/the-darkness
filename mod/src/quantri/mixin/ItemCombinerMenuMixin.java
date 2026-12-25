package quantri.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.ItemCombinerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.OKetQua;

@Mixin(ItemCombinerMenu.class)
abstract class ItemCombinerMenuMixin {
	@Shadow @Final protected Container inputSlots;

	/** Sau khi mọi mod tính xong kết quả bàn rèn. */
	@Inject(method = "slotsChanged", at = @At("RETURN"))
	private void quantri$che(Container container, CallbackInfo ci) {
		if (container == inputSlots) OKetQua.cheBanRen((ItemCombinerMenu) (Object) this);
	}
}
