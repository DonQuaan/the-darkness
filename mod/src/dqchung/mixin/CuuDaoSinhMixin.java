package dqchung.mixin;

import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.advancements.triggers.BredAnimalsTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: cho sinh sản. Con non có thể null (đẻ trứng) nên đưa con bố mẹ. */
@Mixin(BredAnimalsTrigger.class)
abstract class CuuDaoSinhMixin {
	@Inject(method = "trigger", at = @At("HEAD"), require = 0)
	private void cuudao$sinh(ServerPlayer p, Animal me, Animal ban, AgeableMob con, CallbackInfo ci) {
		if (!NgheStat.dangBat) return;
		NgheViec.chay("sinh");
		NgheViec.sinh(p, me);
	}
}
