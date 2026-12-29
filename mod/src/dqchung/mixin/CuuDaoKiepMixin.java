package dqchung.mixin;

import dqcuudao.NgheViec;
import net.minecraft.advancements.triggers.KilledTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: hạ boss võ kiếp không mở chiến tích nào. */
@Mixin(KilledTrigger.class)
abstract class CuuDaoKiepMixin {
	@Inject(method = "trigger", at = @At("HEAD"), cancellable = true, require = 0)
	private void cuudao$kiep(ServerPlayer p, Entity nan, DamageSource nguon, CallbackInfo ci) {
		NgheViec.chay("kiep");
		if (NgheViec.cuaKiep(nan)) ci.cancel();
	}
}
