package quantri.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Runeforged biến 2-6 % quái thường thành bản khổng lồ thêm 20 máu, làm hỏng farm rơi. Gỡ modifier không đủ vì nó gắn lại mỗi khi tính cấp quái,
 * nên chặn ở gốc: không quay ra con mới, con cũ khi nạp lại được chính Runeforged gỡ modifier.
 */
@Pseudo
@Mixin(targets = "com.ultimatearpg.monster.ArpgEliteMonsterService")
abstract class RuneforgedGiantMixin {
	@Inject(method = {"rollGiantVariant", "isGiantVariant"}, at = @At("HEAD"), cancellable = true)
	private static void quantri$khongKhongLo(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
}
