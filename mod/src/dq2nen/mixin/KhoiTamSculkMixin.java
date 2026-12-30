package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SculkVeinBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sculk lan từ xúc tác không ăn khối tạm (tường rêu của quái hệ Gai): ăn rồi thì sổ không nhận ra khối nữa, ô thành sculk vĩnh viễn.
 * BlockPos, BlockState thứ nhất là mạch sculk, thứ hai là khối sắp bị ăn. require = 0: game đổi hàm thì chỉ mất lớp chặn này.
 */
@Mixin(SculkVeinBlock.class)
abstract class KhoiTamSculkMixin {
	@ModifyExpressionValue(method = "attemptPlaceSculk", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean dq2$khongAn(boolean duoc, @Local(argsOnly = true) LevelAccessor w, @Local(ordinal = 1) BlockPos o, @Local(ordinal = 1) BlockState khoi) {
		return duoc && !KhoiTam.giu(w, o, khoi);
	}
}
