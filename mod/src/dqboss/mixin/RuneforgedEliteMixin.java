package dqboss.mixin;

import dqboss.DqBoss;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Runeforged luôn biến Warden (và quay ngẫu nhiên quái khác) thành "tinh anh" thêm máu, đổi cỡ, thêm chiêu, rơi đồ. Boss và lính của mod này thì không. */
@Pseudo
@Mixin(targets = "com.ultimatearpg.monster.ArpgEliteMonsterService")
abstract class RuneforgedEliteMixin {
	@Inject(method = {"canUseEliteState", "isGuaranteedElite"}, at = @At("HEAD"), cancellable = true, require = 0)
	private static void dqboss$khongTinhAnh(LivingEntity e, CallbackInfoReturnable<Boolean> c) {
		if (e.entityTags().contains(DqBoss.THE) || e.entityTags().contains(DqBoss.LINH)) c.setReturnValue(false);
	}
}
