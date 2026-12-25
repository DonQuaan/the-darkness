package quantri.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import quantri.SatThuong;

/** MCEndgame bỏ hẳn cách tính sát thương của Minecraft, nên phải chỉnh ở bước cuối của nó (đã trừ giáp, trước khi so với đòn vừa trúng). */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService")
abstract class McEndgameDamageMixin {
	@Redirect(method = "applyDamage", at = @At(value = "INVOKE", ordinal = 0, target = "Lkotlin/ranges/RangesKt;coerceAtLeast(FF)F"))
	private float quantri$satThuong(float damage, float min, LivingEntity victim, DamageSource source) {
		return SatThuong.tinh(victim, source, Math.max(damage, min));
	}
}
