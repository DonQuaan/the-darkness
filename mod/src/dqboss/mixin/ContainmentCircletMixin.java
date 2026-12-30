package dqboss.mixin;

import dqboss.KhongBat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Vòng nhốt (Containment Circlet của Arcana Novum) cầm tay: chỉ tự chừa Enemy và vài loài, vẫn nhốt được boss golem sắt. */
@Pseudo
@Mixin(targets = "net.borisshoes.arcananovum.items.ContainmentCirclet")
abstract class ContainmentCircletMixin {
	@Inject(method = "useOnEntity", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$khongNhotQuaiLon(Player ai, LivingEntity m, InteractionHand tay, CallbackInfoReturnable<InteractionResult> c) {
		if (!KhongBat.la(m)) return;
		KhongBat.bao(ai, m, "Con này mạnh quá, vòng không nhốt được.");
		c.setReturnValue(InteractionResult.SUCCESS_SERVER);
	}
}
