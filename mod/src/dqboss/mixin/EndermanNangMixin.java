package dqboss.mixin;

import dqboss.GiuThan;
import net.minecraft.world.entity.monster.Enderman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ban ngày đứng dưới trời trống, enderman tự dịch chuyển ngẫu nhiên trong 32 khối: boss dữ liệu mang hình nó cứ thế bỏ trận. */
@Mixin(Enderman.class)
abstract class EndermanNangMixin {
	@Inject(method = "teleport()Z", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongBoTran(CallbackInfoReturnable<Boolean> c) {
		if (GiuThan.la((Enderman) (Object) this)) c.setReturnValue(false);
	}
}
