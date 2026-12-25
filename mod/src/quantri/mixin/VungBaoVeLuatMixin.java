package quantri.mixin;

import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.VungBaoVe;

@Mixin(GameRules.class)
abstract class VungBaoVeLuatMixin {
	@Inject(method = "get", at = @At("HEAD"), cancellable = true)
	private void quantri$luat(GameRule<?> r, CallbackInfoReturnable<Object> c) {
		if (r == GameRules.MOB_GRIEFING && VungBaoVe.camPhaPhach()) c.setReturnValue(false);
	}
}
