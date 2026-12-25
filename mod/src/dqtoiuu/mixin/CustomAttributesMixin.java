package dqtoiuu.mixin;

import dqtoiuu.NhoThuocTinh;
import java.util.Map;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MCEndgame gom lại thuộc tính từ mọi món đồ mỗi lần xét va chạm với một khối (hasBlockPhasing), hàng trăm lần một tick cho mỗi con quái.
 * Quái không có thuộc tính nào (gần như mọi con) thì chỉ tính một lần mỗi tick. Người chơi và quái có thuộc tính tính như cũ.
 */
@Mixin(targets = "de.fuballer.mcendgame.main.component.custom_attribute.CustomAttributesExtensions", remap = false)
abstract class CustomAttributesMixin {
	@Inject(method = "getAllCustomAttributes(Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/Map;", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$daBiet(LivingEntity e, CallbackInfoReturnable<Map<?, ?>> cir) {
		if (((NhoThuocTinh) e).dqtoiuu$tickRong() == e.level().getGameTime()) cir.setReturnValue(Map.of());
	}

	@Inject(method = "getAllCustomAttributes(Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/Map;", at = @At("RETURN"))
	private void dqtoiuu$nho(LivingEntity e, CallbackInfoReturnable<Map<?, ?>> cir) {
		// tickCount 0: con vừa sinh, có thể sắp được mặc đồ trong chính tick này
		if (e.tickCount > 0 && cir.getReturnValue().isEmpty() && !(e instanceof Player)) ((NhoThuocTinh) e).dqtoiuu$datTickRong(e.level().getGameTime());
	}
}
