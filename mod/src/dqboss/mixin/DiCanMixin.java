package dqboss.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dqboss.GiuThan;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Loài bơi lên cạn chỉ còn một phần tốc (ếch một phần mười, kỳ giông một nửa): boss đi bộ mang thân ấy gần như đứng im. */
@Mixin(SmoothSwimmingMoveControl.class)
abstract class DiCanMixin extends MoveControl<Mob> {
	private DiCanMixin(Mob m) {
		super(m);
	}

	@ModifyExpressionValue(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/ai/control/SmoothSwimmingMoveControl;outsideWaterSpeedModifier:F"), require = 0)
	private float dqboss$duToc(float he) {
		return GiuThan.la(mob) ? 1 : he;
	}
}
