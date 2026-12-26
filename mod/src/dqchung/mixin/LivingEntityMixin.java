package dqchung.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqchung.HeSoMoi;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Đường tính của Minecraft, chỉ dùng khi không có MCEndgame (xem McEndgameDamageMixin). */
@Mixin(value = LivingEntity.class, priority = 1100)
abstract class LivingEntityMixin {
	@Unique private static final boolean DQCHUNG$CO_MCENDGAME = FabricLoader.getInstance().isModLoaded("mcendgame");

	@ModifyReturnValue(method = "getDamageAfterMagicAbsorb", require = 0, at = @At("RETURN"))
	private float dqchung$heSoMoi(float v, DamageSource source, float damage) {
		HeSoMoi.mixinDaAp = true;
		return DQCHUNG$CO_MCENDGAME || !HeSoMoi.co() ? v : HeSoMoi.sauTru((LivingEntity) (Object) this, source, v);
	}
}
