package dqraid.mixin;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Quái mutant bị thứ không phải người chơi đánh trúng: NhamMixin không cho nó nhắm kẻ đó, nên goal trả đòn của Mutant Monsters bắt đầu với mục tiêu rỗng,
 * bị đánh thêm lần nữa là đo khoảng cách tới rỗng và sập server. Mục tiêu rỗng thì lấy kẻ nó đang nhắm.
 */
@Pseudo
@Mixin(targets = "fuzs.mutantmonsters.common.world.entity.ai.goal.HurtByNearestTargetGoal")
abstract class TraDonMixin extends HurtByTargetGoal {
	private TraDonMixin(PathfinderMob m) {
		super(m);
	}

	@Inject(method = "canContinueToUse", at = @At("HEAD"))
	private void dqraid$mucRong(CallbackInfoReturnable<Boolean> c) {
		if (targetMob == null) targetMob = mob.getTarget();
	}
}
