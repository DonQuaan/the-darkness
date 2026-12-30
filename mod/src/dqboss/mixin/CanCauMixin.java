package dqboss.mixin;

import dqboss.GiuThan;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Giật cần câu kéo con mồi mạnh theo khoảng cách, không hỏi sức chống đẩy: đứng xa giật là lôi được boss khỏi sân. */
@Mixin(FishingHook.class)
abstract class CanCauMixin {
	@Inject(method = "pullEntity", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongKeo(Entity e, CallbackInfo c) {
		if (GiuThan.la(e)) c.cancel();
	}
}
