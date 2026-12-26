package dqquai.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqquai.XepHang;
import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** MCEndgame thay cách tính sát thương của Minecraft; chỉnh ở con số cuối cùng nó trả về (đã trừ giáp, bùa, và đã qua SatThuong của quantri). */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService")
abstract class McEndgameDamageMixin {
	@ModifyReturnValue(method = "applyDamage", at = @At("RETURN"))
	private Optional<Float> dqquai$sauTru(Optional<Float> v, LivingEntity victim, DamageSource source) {
		if (v.isEmpty()) return v;
		float moi = XepHang.sauTru(victim, source, v.get());
		return moi != v.get() ? Optional.of(moi) : v;
	}
}
