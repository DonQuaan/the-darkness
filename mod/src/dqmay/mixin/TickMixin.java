package dqmay.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqmay.BaoVe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerLevel.class)
abstract class TickMixin {
	@WrapMethod(method = "tickNonPassenger")
	private void dqmay$tick(Entity e, Operation<Void> goc) {
		Entity cu = BaoVe.tac(e);
		try {
			goc.call(e);
		} finally {
			BaoVe.xong(cu);
		}
	}

	@WrapMethod(method = "tickPassenger")
	private void dqmay$tickKhach(Entity xe, Entity e, Operation<Void> goc) {
		Entity cu = BaoVe.tac(e);
		try {
			goc.call(xe, e);
		} finally {
			BaoVe.xong(cu);
		}
	}
}
