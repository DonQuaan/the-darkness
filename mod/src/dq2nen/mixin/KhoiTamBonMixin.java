package dq2nen.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bột xương (tay người lẫn máy phóng) không ăn vào khối tạm: rắc lên tường rêu là đá quanh đó thành rêu, đỗ quyên thật, đào lấy được.
 * require = 0: game đổi hàm thì chỉ mất lớp chặn này.
 */
@Mixin(BoneMealItem.class)
abstract class KhoiTamBonMixin {
	@Inject(method = "growCrop", require = 0, at = @At("HEAD"), cancellable = true)
	private static void dq2$khongBon(ItemStack bot, Level w, BlockPos o, CallbackInfoReturnable<Boolean> c) {
		if (!w.isClientSide() && KhoiTam.giu(w, o, w.getBlockState(o))) c.setReturnValue(false);
	}
}
