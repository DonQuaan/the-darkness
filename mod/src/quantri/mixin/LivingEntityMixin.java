package quantri.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import quantri.SatThuong;

/** Đường tính của Minecraft; có MCEndgame thì McEndgameDamageMixin lo, không chỉnh hai lần. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float quantri$satThuong(float damage, ServerLevel level, DamageSource source) {
		return SatThuong.CO_MCENDGAME ? damage : SatThuong.tinh((LivingEntity) (Object) this, source, damage);
	}
}
