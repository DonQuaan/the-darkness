package dqboss.mixin;

import dqboss.GiuThan;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.ai.control.MoveControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Trên cạn, mỗi tick rùa tự chia đôi tốc nên đi chưa tới bốn phần mười số khai. Dưới nước giữ như cũ. */
@Mixin(targets = "net.minecraft.world.entity.animal.turtle.Turtle$TurtleMoveControl")
abstract class RuaMixin extends MoveControl<Turtle> {
	private RuaMixin(Turtle m) {
		super(m);
	}

	@Inject(method = "updateSpeed", at = @At("HEAD"), cancellable = true, require = 0)
	private void dqboss$duToc(CallbackInfo c) {
		if (!mob.isInWater() && GiuThan.la(mob)) c.cancel();
	}
}
