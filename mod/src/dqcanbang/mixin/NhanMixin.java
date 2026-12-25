package dqcanbang.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Nhẫn đá quý: Sức mạnh II và Kháng III xuống cấp I; nhìn đêm giữ 15 giây để màn hình không nhấp nháy. */
@Pseudo
@Mixin(targets = "net.mcreator.newores.procedures.WhenRingIsInOffHandProcedure")
abstract class NhanMixin {
	private static final String TAO = "Lnet/minecraft/world/effect/MobEffectInstance;<init>(Lnet/minecraft/core/Holder;IIZZ)V";

	@ModifyArg(method = "apply", at = @At(value = "INVOKE", target = TAO), index = 2)
	private static int dqcanbang$cap(Holder<MobEffect> h, int tick, int cap, boolean a, boolean b) {
		return h.equals(MobEffects.STRENGTH) || h.equals(MobEffects.RESISTANCE) ? 0 : cap;
	}

	@ModifyArg(method = "apply", at = @At(value = "INVOKE", target = TAO), index = 1)
	private static int dqcanbang$thoiGian(Holder<MobEffect> h, int tick, int cap, boolean a, boolean b) {
		return h.equals(MobEffects.NIGHT_VISION) ? 300 : tick;
	}
}
