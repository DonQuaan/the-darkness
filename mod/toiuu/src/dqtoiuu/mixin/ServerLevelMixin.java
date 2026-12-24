package dqtoiuu.mixin;

import dqtoiuu.DqToiUu;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Thú ở xa mọi người chạy 1 trong 4 tick. Đa số thú trong tầm mô phỏng cách người hơn 64 khối. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$thua(Entity e, CallbackInfo ci) {
		if (DqToiUu.boLuot(e)) ci.cancel();
	}
}
