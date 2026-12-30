package dq2nen.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pít tông không đẩy, không kéo khối tạm: sang ô khác là nó thành khối thật vĩnh viễn. require = 0: game đổi hàm thì chỉ mất lớp chặn này. */
@Mixin(PistonBaseBlock.class)
abstract class PitTongMixin {
	@Inject(method = "isPushable", require = 0, at = @At("HEAD"), cancellable = true)
	private static void dq2$khoiTam(BlockState khoi, Level w, BlockPos o, Direction huong, boolean phaDuoc, Direction mat, CallbackInfoReturnable<Boolean> c) {
		if (w instanceof ServerLevel l && KhoiTam.la(l, o)) c.setReturnValue(false);
	}
}
