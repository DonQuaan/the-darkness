package quantri.mixin;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.VungBaoVe;

@Mixin(ServerExplosion.class)
abstract class VungBaoVeNoMixin {
	@Inject(method = {"interactWithBlocks", "createFire"}, at = @At("HEAD"))
	private void quantri$loc(List<BlockPos> khoi, CallbackInfo c) {
		VungBaoVe.locNo((ServerExplosion) (Object) this, khoi);
	}
}
