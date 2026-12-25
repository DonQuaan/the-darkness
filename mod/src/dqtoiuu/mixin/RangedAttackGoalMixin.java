package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.CongTac;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Phù thuỷ (và quái ném, bắn khác dùng goal này) tìm đường lại ở mọi tick khi chưa tới tầm. Gặp người không tới được (trên đài cao, sau tường) thì
 * mỗi tick là một lần dò hết tầm: mười con trong raid ăn khoảng 3 ms. Cho nghỉ đúng như quái đánh gần của game (MeleeAttackGoal): 4 tới 10 tick,
 * thêm 5 hoặc 10 tick khi đích ở xa, thêm 15 khi không ra đường.
 */
@Mixin(RangedAttackGoal.class)
abstract class RangedAttackGoalMixin {
	@Shadow
	@Final
	private Mob mob;
	@Unique
	private int dqtoiuu$cho;

	// lớp này không có start() riêng: xoá nhịp lúc dừng để lần sau tìm đường ngay
	@Inject(method = "stop", at = @At("HEAD"))
	private void dqtoiuu$nghi(CallbackInfo ci) {
		dqtoiuu$cho = 0;
	}

	// đang trong tầm thì game cho đứng lại: ra khỏi tầm là phải đuổi ngay, không đợi hết nhịp cũ
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"))
	private void dqtoiuu$trongTam(CallbackInfo ci) {
		dqtoiuu$cho = 0;
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/entity/Entity;D)Z"))
	private boolean dqtoiuu$thua(PathNavigation nav, Entity dich, double tocDo, Operation<Boolean> goc) {
		if (CongTac.bat("toiuu") && dqtoiuu$cho-- > 0) return !nav.isDone();
		boolean duoc = goc.call(nav, dich, tocDo);
		double xa = mob.distanceToSqr(dich);
		dqtoiuu$cho = 3 + ThreadLocalRandom.current().nextInt(7) + (xa > 1024 ? 10 : xa > 256 ? 5 : 0) + (duoc || !mob.onGround() ? 0 : 15); // đang rơi thì chưa tìm được đường, không phải là đích không tới được
		return duoc;
	}
}
