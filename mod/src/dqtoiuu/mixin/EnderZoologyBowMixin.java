package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.CongTac;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ender Zoology chép lại goal bắn cung của game và cũng tìm đường ở mọi tick. Cho cùng nhịp như RangedBowAttackGoalMixin. */
@Mixin(targets = "fuzs.enderzoology.common.world.entity.ai.goal.RangedBowEasyAttackGoal", remap = false)
abstract class EnderZoologyBowMixin {
	@Unique
	private int dqtoiuu$cho;

	// lớp này không có start() riêng: xoá nhịp lúc dừng để lần sau tìm đường ngay
	@Inject(method = "stop", at = @At("HEAD"))
	private void dqtoiuu$nghi(CallbackInfo ci) {
		dqtoiuu$cho = 0;
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/entity/Entity;D)Z"))
	private boolean dqtoiuu$thua(PathNavigation nav, Entity dich, double tocDo, Operation<Boolean> goc) {
		if (CongTac.bat("toiuu") && dqtoiuu$cho-- > 0) return !nav.isDone();
		dqtoiuu$cho = 3 + ThreadLocalRandom.current().nextInt(7);
		return goc.call(nav, dich, tocDo);
	}
}
