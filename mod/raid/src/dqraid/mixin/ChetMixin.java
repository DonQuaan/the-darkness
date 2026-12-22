package dqraid.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqraid.Chan;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Hiệu ứng lúc chết (quái mod) cũng không được đổi khối: chết xảy ra trong tick của người đánh chứ không phải của nó. */
@Mixin(LivingEntity.class)
abstract class ChetMixin {
	@WrapMethod(method = "die")
	private void dqraid$chet(DamageSource s, Operation<Void> goc) {
		Entity cu = Chan.tac((Entity) (Object) this);
		try {
			goc.call(s);
		} finally {
			Chan.xong(cu);
		}
	}
}
