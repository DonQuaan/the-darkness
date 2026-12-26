package dqquai.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqquai.XepHang;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Đường tính của Minecraft, chỉ dùng khi không có MCEndgame (xem McEndgameDamageMixin). */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Unique private static final boolean DQQUAI$CO_MCENDGAME = FabricLoader.getInstance().isModLoaded("mcendgame");

	// ModifyReturnValue chứ không Inject: đặt giá trị bằng Inject sẽ thoát sớm, mixin chạy sau (dqchung) bị bỏ qua
	@ModifyReturnValue(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
	private float dqquai$sauTru(float goc, DamageSource source, float damage) {
		return DQQUAI$CO_MCENDGAME ? goc : XepHang.sauTru((LivingEntity) (Object) this, source, goc);
	}
}
