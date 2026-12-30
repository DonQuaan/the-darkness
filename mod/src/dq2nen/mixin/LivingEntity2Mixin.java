package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dq2nen.LopDon;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Đường tính của Minecraft, chỉ dùng khi không có MCEndgame. */
@Mixin(value = LivingEntity.class, priority = 1200)
abstract class LivingEntity2Mixin {
	@Unique private static final boolean DQ2$CO_MCENDGAME = FabricLoader.getInstance().isModLoaded("mcendgame");

	@ModifyReturnValue(method = "getDamageAfterMagicAbsorb", require = 0, at = @At("RETURN"))
	private float dq2$lopDon(float v, DamageSource source, float damage) {
		return DQ2$CO_MCENDGAME || ((LivingEntity) (Object) this).level().isClientSide() ? v : LopDon.ap((LivingEntity) (Object) this, source, v);
	}
}
