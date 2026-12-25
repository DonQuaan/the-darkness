package dqcanbang.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dqcanbang.Rune;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * MCEndgame gom xong mọi chỉ số vào phiếu tính sát thương, chưa tính: lúc này cộng dòng vật lý của đá rune.
 * require = 0: jar này nằm cả ở máy người chơi; MCEndgame đổi hàm thì chỉ mất dòng vật lý (bài dq15-tukiem-rune sẽ báo), game không văng.
 */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.damage.DamageService")
abstract class RuneVatLyMixin {
	@ModifyExpressionValue(method = "createDamageSourceResult", require = 0, at = @At(value = "INVOKE", target = "Lde/maucon/mauconframework/command/CommandGateway;apply(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object dqcanbang$rune(Object phieu, LivingEntity nan, ServerLevel w, @Coerce DamageSource nguon, float goc) {
		Rune.themVatLy(phieu, nguon);
		return phieu;
	}
}
