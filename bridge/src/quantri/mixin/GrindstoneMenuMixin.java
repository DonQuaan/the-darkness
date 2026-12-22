package quantri.mixin;

import java.util.List;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.OKetQua;

/** Đá mài ghép hai vũ khí: giữ cấp Cường Hoá cao nhất, kể cả của món ở ô dưới. */
@Mixin(GrindstoneMenu.class)
abstract class GrindstoneMenuMixin {
	@Inject(method = "mergeItems", at = @At("RETURN"))
	private void quantri$giuCap(ItemStack tren, ItemStack duoi, CallbackInfoReturnable<ItemStack> cir) {
		OKetQua.giuCapVuKhi(cir.getReturnValue(), List.of(tren, duoi));
	}
}
