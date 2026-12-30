package dqboss.mixin;

import dqboss.KhongBat;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dây buộc quái (moblassos) không bắt con trong {@link KhongBat}. */
@Pseudo
@Mixin(targets = "fuzs.moblassos.common.world.item.LassoType")
abstract class LassoTypeMixin {
	/** Chỗ duy nhất mọi loại dây hỏi "bắt được không" (hàm final, chỉ gọi ở server). */
	@Inject(method = "canPlayerPickUp", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongBatQuaiLon(Player ai, Mob m, CallbackInfoReturnable<Boolean> c) {
		if (!KhongBat.la(m)) return;
		KhongBat.bao(ai, m, "Con này mạnh quá, dây không trói được.");
		c.setReturnValue(false);
	}
}
