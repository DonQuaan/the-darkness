package dqmay.mixin;

import dqmay.BaoVe;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerExplosion.class)
abstract class NoMixin {
	@Inject(method = {"interactWithBlocks", "createFire"}, at = @At("HEAD"))
	private void dqmay$loc(List<BlockPos> khoi, CallbackInfo c) {
		BaoVe.locNo((ServerExplosion) (Object) this, khoi);
	}
}
