package dqraid.mixin;

import dqraid.Chan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nổ của quái raid: bỏ hết khối ngay từ đầu, không thì TNT của nhà bị châm và nhân đôi. */
@Mixin(ServerExplosion.class)
abstract class NoMixin {
	@Inject(method = {"interactWithBlocks", "createFire"}, at = @At("HEAD"))
	private void dqraid$giuKhoi(List<BlockPos> khoi, CallbackInfo c) {
		if (Chan.chanKhoi()) khoi.clear();
	}
}
