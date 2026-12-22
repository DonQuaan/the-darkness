package dqraid.mixin;

import dqraid.Chan;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Độc, héo... làm đau mà không mang tên kẻ gây ra: dân làng, thú nuôi không dính hiệu ứng từ quái raid. */
@Mixin(LivingEntity.class)
abstract class HieuUngMixin {
	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongDinh(MobEffectInstance e, CallbackInfoReturnable<Boolean> c) {
		if (Chan.camDot((LivingEntity) (Object) this)) c.setReturnValue(false);
	}
}
