package dqchung.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.DonDung;
import dqchung.HeSoMoi;
import java.util.Optional;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Hệ số của HeSoMoi trên đường tính của MCEndgame; priority lớn hơn để chạy sau hạng quái (dqquai).
 * require = 0: jar này nằm cả ở máy người chơi; MCEndgame đổi hàm thì chỉ mất hệ số (bài dq15-tukiem-khu-nen sẽ báo), game không văng.
 */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService", priority = 1100)
abstract class McEndgameDamageMixin {
	/** Đòn chiêu ra đúng số (DonDung): thay ở bước nhân của MCEndgame, trước giáp và giảm trừ, nên nạn nhân vẫn được giảm như thường. */
	@WrapOperation(method = "createDamageSourceResult", require = 0, at = @At(value = "INVOKE",
		target = "Lde/fuballer/mcendgame/main/component/damage/DamageCategory;calculate(FLnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lde/fuballer/mcendgame/main/messaging/damage/DamageCalculationCommand;)F"))
	private float dqchung$donDung(@Coerce Object loai, float vao, LivingEntity victim, DamageSource source, @Coerce Object lenh, Operation<Float> goc) {
		return DonDung.tinh(victim, source.getEntity(), goc.call(loai, vao, victim, source, lenh));
	}

	@ModifyReturnValue(method = "applyDamage", require = 0, at = @At("RETURN"))
	private Optional<Float> dqchung$heSoMoi(Optional<Float> v, LivingEntity victim, DamageSource source) {
		HeSoMoi.mixinDaAp = true;
		if (!HeSoMoi.co() || v.isEmpty()) return v;
		float moi = HeSoMoi.sauTru(victim, source, v.get());
		return moi != v.get() ? Optional.of(moi) : v;
	}
}
