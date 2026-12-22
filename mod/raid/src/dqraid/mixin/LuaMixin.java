package dqraid.mixin;

import dqraid.Chan;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quái raid không châm lửa được dân làng, thú nuôi, thuyền... */
@Mixin(Entity.class)
abstract class LuaMixin {
	@Inject(method = "igniteForTicks", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongDot(int tick, CallbackInfo c) {
		if (Chan.camDot((Entity) (Object) this)) c.cancel();
	}
}
