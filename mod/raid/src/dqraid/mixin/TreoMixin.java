package dqraid.mixin;

import dqraid.Chan;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Khung, tranh, nút dây không dùng vận tốc: bị đẩy là tự huỷ và rớt đồ, nên phải chặn ngay ở push. */
@Mixin(BlockAttachedEntity.class)
abstract class TreoMixin {
	@Inject(method = "push(DDD)V", at = @At("HEAD"), cancellable = true)
	private void dqraid$khongRot(double x, double y, double z, CallbackInfo c) {
		if (Chan.camDay((BlockAttachedEntity) (Object) this)) c.cancel();
	}
}
