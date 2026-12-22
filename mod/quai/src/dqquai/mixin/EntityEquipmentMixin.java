package dqquai.mixin;

import dqquai.XacSong;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEquipment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Đồ sao trên người xác sống không được chạy mã riêng của món đồ mỗi tick (nhẫn, giáp mod tự phát hiệu ứng cho bất kỳ ai đang mang). */
@Mixin(EntityEquipment.class)
abstract class EntityEquipmentMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void dqquai$doSaoDungYen(Entity owner, CallbackInfo ci) {
		if (XacSong.la(owner)) ci.cancel();
	}
}
