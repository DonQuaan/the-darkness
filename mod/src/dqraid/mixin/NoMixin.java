package dqraid.mixin;

import dqraid.Chan;
import dqraid.DqRaid;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nổ của quái raid: bỏ hết khối ngay từ đầu, không thì TNT của nhà bị châm và nhân đôi. */
@Mixin(ServerExplosion.class)
abstract class NoMixin {
	@Shadow @Final private ServerLevel level;

	@Inject(method = {"interactWithBlocks", "createFire"}, at = @At("HEAD"))
	private void dqraid$giuKhoi(List<BlockPos> khoi, CallbackInfo c) {
		if (Chan.chanKhoi()) khoi.clear();
		else khoi.removeIf(p -> DqRaid.khoa(level, p));
	}
}
