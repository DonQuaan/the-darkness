package quantri.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Runeforged còn cộng 25 % máu mỗi 25 cấp quái, file cấu hình không tắt được: bỏ với quái thường (máu gốc dưới 100), giữ cho boss. */
@Pseudo
@Mixin(targets = "com.ultimatearpg.monster.ArpgMonsterService")
abstract class RuneforgedHealthMixin {
	@ModifyArg(method = "applyLevelScaling", index = 1, at = @At(value = "INVOKE", ordinal = 1, target = "Lcom/ultimatearpg/combat/ArpgAttributeCaps;cappedLevelBonusHealthAmount(DD)D"))
	private static double quantri$khongCongMau(double base, double multiplier) {
		return base < 100 ? 0 : multiplier;
	}
}
