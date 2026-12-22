package dqraid.mixin;

import dqraid.Chan;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelMixin {
	@Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
	private void dqraid$dat(BlockPos p, BlockState s, int co, int sau, CallbackInfoReturnable<Boolean> c) {
		if (Chan.chanKhoi() && !((Level) (Object) this).isClientSide()) c.setReturnValue(false);
	}

	@Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
	private void dqraid$pha(BlockPos p, boolean roi, Entity ai, int sau, CallbackInfoReturnable<Boolean> c) {
		if (Chan.chanKhoi() && !((Level) (Object) this).isClientSide()) c.setReturnValue(false);
	}
}
