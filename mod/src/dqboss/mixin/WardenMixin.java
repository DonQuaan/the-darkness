package dqboss.mixin;

import dqboss.SucBen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Warden tích giận theo người (nghe, ngửi) chứ không theo mục tiêu: không chặn ở đây thì hết lúc che là nó gầm ngay. */
@Mixin(Warden.class)
abstract class WardenMixin {
	@Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$chua(Entity muc, CallbackInfoReturnable<Boolean> c) {
		if (SucBen.phaiChua((Warden) (Object) this, muc)) c.setReturnValue(false);
	}
}
