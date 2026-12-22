package dqquai.mixin;

import dqquai.XepHang;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Đường tính của Minecraft, chỉ dùng khi không có MCEndgame (xem McEndgameDamageMixin). */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Unique private static final boolean DQQUAI$CO_MCENDGAME = FabricLoader.getInstance().isModLoaded("mcendgame");

	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
	private void dqquai$sauTru(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		if (!DQQUAI$CO_MCENDGAME) cir.setReturnValue(XepHang.sauTru((LivingEntity) (Object) this, source, cir.getReturnValueF()));
	}
}
