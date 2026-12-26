package dqchung.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqchung.HeSoMoi;
import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Hệ số của HeSoMoi trên đường tính của MCEndgame; priority lớn hơn để chạy sau hạng quái (dqquai).
 * require = 0: jar này nằm cả ở máy người chơi; MCEndgame đổi hàm thì chỉ mất hệ số (bài dq15-tukiem-khu-nen sẽ báo), game không văng.
 */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService", priority = 1100)
abstract class McEndgameDamageMixin {
	@ModifyReturnValue(method = "applyDamage", require = 0, at = @At("RETURN"))
	private Optional<Float> dqchung$heSoMoi(Optional<Float> v, LivingEntity victim, DamageSource source) {
		HeSoMoi.mixinDaAp = true;
		if (!HeSoMoi.co() || v.isEmpty()) return v;
		float moi = HeSoMoi.sauTru(victim, source, v.get());
		return moi != v.get() ? Optional.of(moi) : v;
	}
}
