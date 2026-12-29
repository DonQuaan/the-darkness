package dqchung.mixin;

import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.advancements.triggers.TameAnimalTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: thuần hoá. */
@Mixin(TameAnimalTrigger.class)
abstract class CuuDaoThuanMixin {
	@Inject(method = "trigger", at = @At("HEAD"), require = 0)
	private void cuudao$thuan(ServerPlayer p, Animal con, CallbackInfo ci) {
		if (!NgheStat.dangBat) return;
		NgheViec.chay("thuan");
		NgheViec.thuan(p, con);
	}
}
