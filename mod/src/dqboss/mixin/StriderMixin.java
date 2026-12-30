package dqboss.mixin;

import dqboss.GiuThan;
import net.minecraft.world.entity.monster.Strider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Rời dung nham là strider run lên và mất 34 % tốc mỗi tick; boss đi trên sàn sân thì phải chạy đúng số của nó. */
@Mixin(Strider.class)
abstract class StriderMixin {
	@ModifyVariable(method = "setSuffocating", at = @At("HEAD"), argsOnly = true, require = 0)
	private boolean dqboss$khongRun(boolean lanh) {
		return lanh && !GiuThan.la((Strider) (Object) this);
	}
}
