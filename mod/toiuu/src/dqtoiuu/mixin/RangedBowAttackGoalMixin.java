package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quái bắn cung tìm đường lại ở mọi tick khi chưa thấy hoặc chưa tới tầm bắn. Cho nó cùng nhịp với quái đánh gần: 4 tới 10 tick một lần. */
@Mixin(RangedBowAttackGoal.class)
abstract class RangedBowAttackGoalMixin {
	@Unique
	private int dqtoiuu$cho;

	@Inject(method = "start", at = @At("HEAD"))
	private void dqtoiuu$batDau(CallbackInfo ci) {
		dqtoiuu$cho = 0;
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/entity/Entity;D)Z"))
	private boolean dqtoiuu$thua(PathNavigation nav, Entity dich, double tocDo, Operation<Boolean> goc) {
		if (dqtoiuu$cho-- > 0) return !nav.isDone();
		dqtoiuu$cho = 3 + ThreadLocalRandom.current().nextInt(7);
		return goc.call(nav, dich, tocDo);
	}
}
