package dq2nen.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nước, dung nham chảy tới khối tạm dễ trôi (mạng nhện, bụi khô) thì dừng ở ngoài: game phá khối rồi đổ nước vào ô bất kể có phá được hay không, nên chặn ở
 * Level.destroyBlock chưa đủ. Khối ngậm được nước (đèn, tường, hàng rào) theo luật thường. require = 0: game đổi hàm thì chỉ mất lớp chặn này.
 */
@Mixin(FlowingFluid.class)
abstract class KhoiTamNuocMixin {
	@Inject(method = "spreadTo", require = 0, at = @At("HEAD"), cancellable = true)
	private void dq2$khongTroi(LevelAccessor w, BlockPos o, BlockState khoi, Direction huong, FluidState nuoc, CallbackInfo c) {
		if (!khoi.isAir() && !(khoi.getBlock() instanceof LiquidBlockContainer) && KhoiTam.giu(w, o, khoi)) c.cancel();
	}
}
