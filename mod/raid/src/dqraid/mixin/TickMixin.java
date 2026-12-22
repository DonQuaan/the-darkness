package dqraid.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqraid.Chan;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerLevel.class)
abstract class TickMixin {
	@WrapMethod(method = "tickNonPassenger")
	private void dqraid$tick(Entity e, Operation<Void> goc) {
		Entity cu = Chan.tac(e);
		try {
			goc.call(e);
		} finally {
			Chan.xong(cu);
		}
	}

	@WrapMethod(method = "tickPassenger")
	private void dqraid$tickKhach(Entity xe, Entity e, Operation<Void> goc) {
		Entity cu = Chan.tac(e);
		try {
			goc.call(xe, e);
		} finally {
			Chan.xong(cu);
		}
	}
}
