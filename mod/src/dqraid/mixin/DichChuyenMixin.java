package dqraid.mixin;

import dqraid.Chan;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nổ dịch chuyển của Concussion Creeper không gây sát thương nên lọt rào: quái raid không được ném dân làng, giá treo, thú nuôi đi nơi khác. */
@Mixin(LivingEntity.class)
abstract class DichChuyenMixin {
	@Inject(method = "randomTeleport(DDDZLjava/util/function/Predicate;)Z", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongDoiCho(double x, double y, double z, boolean hat, Predicate<BlockState> cam, CallbackInfoReturnable<Boolean> c) {
		if (Chan.camDoiCho((LivingEntity) (Object) this)) c.setReturnValue(false);
	}
}
