package dqraid.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Quái raid không cháy nắng. */
@Mixin(Mob.class)
abstract class NangMixin {
	@Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongChay(CallbackInfoReturnable<Boolean> c) {
		if (((Mob) (Object) this).entityTags().contains("dqraid")) c.setReturnValue(false);
	}
}
