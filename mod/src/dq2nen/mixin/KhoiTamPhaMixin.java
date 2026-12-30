package dq2nen.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cửa chung mà game đi qua khi một khối bị phá không do người chơi đào: mất chỗ tựa, wither, thú phá, mod chặt cây. Khối tạm đứng yên tới khi sổ trả.
 * require = 0: game đổi hàm thì chỉ mất lớp chặn này.
 */
@Mixin(Level.class)
abstract class KhoiTamPhaMixin {
	@Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", require = 0, at = @At("HEAD"), cancellable = true)
	private void dq2$giuKhoiTam(BlockPos o, boolean roi, Entity ai, int sau, CallbackInfoReturnable<Boolean> c) {
		Level w = (Level) (Object) this;
		if (!w.isClientSide() && KhoiTam.giu(w, o, w.getBlockState(o))) c.setReturnValue(false);
	}
}
