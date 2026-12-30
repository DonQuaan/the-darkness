package dqboss.mixin;

import dqboss.GiuThan;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Giơ khiên đỡ là ravager khựng 3 giây rồi gầm một cú không báo trước. Boss chỉ choáng theo luật của trận. */
@Mixin(Ravager.class)
abstract class RavagerMixin {
	@Inject(method = "blockedByItem", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongKhung(LivingEntity nguoi, DamageSource nguon, float st, boolean x, CallbackInfo c) {
		if (GiuThan.la((Ravager) (Object) this)) c.cancel();
	}
}
