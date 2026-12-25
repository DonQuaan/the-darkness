package dqraid.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enderman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Trời mưa không được giết hộ quái raid. */
@Mixin({Enderman.class, Blaze.class})
abstract class NuocMixin {
	@Inject(method = "isSensitiveToWater", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongSoNuoc(CallbackInfoReturnable<Boolean> c) {
		if (((Entity) (Object) this).entityTags().contains("dqraid")) c.setReturnValue(false);
	}
}
