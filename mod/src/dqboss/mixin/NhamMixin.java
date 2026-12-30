package dqboss.mixin;

import dqboss.SucBen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mã nhà và mod khác (trăng máu ssbm) chỉ thẳng mục tiêu, không hỏi canAttack. */
@Mixin(Mob.class)
abstract class NhamMixin {
	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$chua(LivingEntity muc, CallbackInfo c) {
		if (SucBen.phaiChua((Mob) (Object) this, muc)) c.cancel();
	}
}
