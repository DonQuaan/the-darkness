package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dq2nen.LopDon;
import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Lớp hệ số 2.0 trên đường tính của MCEndgame; priority cao hơn dqchung (1100) để là bước cuối. require = 0: MCEndgame đổi hàm thì chỉ mất hệ số. */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService", priority = 1200)
abstract class McEndgame2Mixin {
	@ModifyReturnValue(method = "applyDamage", require = 0, at = @At("RETURN"))
	private Optional<Float> dq2$lopDon(Optional<Float> v, LivingEntity victim, DamageSource source) {
		if (v.isEmpty()) return v;
		float moi = LopDon.ap(victim, source, v.get());
		return moi != v.get() ? Optional.of(moi) : v;
	}
}
