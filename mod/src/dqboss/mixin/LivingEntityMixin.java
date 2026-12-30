package dqboss.mixin;

import dqboss.DqBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Phần thưởng do PhanThuong chia riêng từng người; xác boss không rơi gì cả, kể cả đồ mod khác nhét thêm. Ưu tiên thấp = chạy trước mod khác. */
@Mixin(value = LivingEntity.class, priority = 100)
abstract class LivingEntityMixin {
	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongRoiDo(ServerLevel w, DamageSource nguon, CallbackInfo c) {
		var the = ((LivingEntity) (Object) this).entityTags();
		if (the.contains(DqBoss.THE) || the.contains(DqBoss.LINH)) c.cancel();
	}
}
