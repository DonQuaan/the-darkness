package dqboss.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dqboss.DqBoss;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Runeforged tự quay đá rune cho mọi quái bị người chơi giết, không nhìn bảng đồ của con đó. Con đã định là không rơi gì thì hàm ấy coi như luật rơi đồ tắt. */
@Pseudo
@Mixin(targets = "com.ultimatearpg.monster.ArpgMonsterService")
abstract class RuneforgedDaMixin {
	@ModifyExpressionValue(method = "onAfterDeath", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private static Object dqboss$khongRoi(Object luat, @Local(argsOnly = true) LivingEntity e) {
		return e.entityTags().contains(DqBoss.KHONG_ROI) ? Boolean.FALSE : luat;
	}
}
