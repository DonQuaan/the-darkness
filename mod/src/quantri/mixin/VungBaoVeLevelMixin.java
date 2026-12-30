package quantri.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.VungBaoVe;

@Mixin(Level.class)
abstract class VungBaoVeLevelMixin {
	@Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
	private void quantri$dat(BlockPos p, BlockState s, int co, int sau, CallbackInfoReturnable<Boolean> c) {
		if (KhoiTam.dangTra()) return; // trả khối tạm của 2.0 về như cũ
		if (VungBaoVe.chanDat((Level) (Object) this, p, s)) c.setReturnValue(false);
	}

	@Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
	private void quantri$pha(BlockPos p, boolean roi, Entity e, int sau, CallbackInfoReturnable<Boolean> c) {
		if (VungBaoVe.chanPha((Level) (Object) this, p)) c.setReturnValue(false);
	}
}
