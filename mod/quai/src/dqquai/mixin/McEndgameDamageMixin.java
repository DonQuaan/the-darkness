package dqquai.mixin;

import dqquai.XepHang;
import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MCEndgame thay cách tính sát thương của Minecraft; chỉnh ở con số cuối cùng nó trả về (đã trừ giáp, bùa, và đã qua SatThuong của quantri). */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService")
abstract class McEndgameDamageMixin {
	@Inject(method = "applyDamage", at = @At("RETURN"), cancellable = true)
	private void dqquai$sauTru(LivingEntity victim, DamageSource source, CallbackInfoReturnable<Optional<Float>> cir) {
		Optional<Float> v = cir.getReturnValue();
		if (v.isEmpty()) return;
		float moi = XepHang.sauTru(victim, source, v.get());
		if (moi != v.get()) cir.setReturnValue(Optional.of(moi));
	}
}
