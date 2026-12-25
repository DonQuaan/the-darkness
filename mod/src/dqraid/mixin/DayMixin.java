package dqraid.mixin;

import dqraid.Chan;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chỗ duy nhất đổi vận tốc: mọi kiểu đẩy (nổ, đánh bật, chen, phép) đều qua đây. */
@Mixin(Entity.class)
abstract class DayMixin {
	@Inject(method = "setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongDay(Vec3 v, CallbackInfo c) {
		if (Chan.camDay((Entity) (Object) this)) c.cancel();
	}
}
