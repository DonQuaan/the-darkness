package dqmay.mixin;

import dqmay.BaoVe;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRules.class)
abstract class LuatMixin {
	@Inject(method = "get", at = @At("HEAD"), cancellable = true)
	private void dqmay$luat(GameRule<?> r, CallbackInfoReturnable<Object> c) {
		if (r == GameRules.MOB_GRIEFING && BaoVe.camPhaPhach()) c.setReturnValue(false);
	}
}
