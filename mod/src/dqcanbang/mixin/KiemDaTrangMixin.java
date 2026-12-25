package dqcanbang.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Kiếm moonstone nhấc bổng mục tiêu 2,5 giây cấp II mỗi nhát, trùm cũng bị treo: còn 1 giây cấp I. */
@Pseudo
@Mixin(targets = "net.mcreator.newores.procedures.MoonstoneSwordLivingEntityIsHitWithToolProcedure")
abstract class KiemDaTrangMixin {
	private static final String TAO = "Lnet/minecraft/world/effect/MobEffectInstance;<init>(Lnet/minecraft/core/Holder;II)V";

	@ModifyArg(method = "execute", at = @At(value = "INVOKE", target = TAO), index = 1)
	private static int dqcanbang$thoiGian(int cu) {
		return 20;
	}

	@ModifyArg(method = "execute", at = @At(value = "INVOKE", target = TAO), index = 2)
	private static int dqcanbang$cap(int cu) {
		return 0;
	}
}
