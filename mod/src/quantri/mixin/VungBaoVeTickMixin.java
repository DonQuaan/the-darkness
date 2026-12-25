package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import quantri.VungBaoVe;

@Mixin(ServerLevel.class)
abstract class VungBaoVeTickMixin {
	@WrapMethod(method = "tickNonPassenger")
	private void quantri$tick(Entity e, Operation<Void> goc) {
		Entity cu = VungBaoVe.tac(e);
		try {
			goc.call(e);
		} finally {
			VungBaoVe.xong(cu);
		}
	}

	@WrapMethod(method = "tickPassenger")
	private void quantri$tickKhach(Entity xe, Entity e, Operation<Void> goc) {
		Entity cu = VungBaoVe.tac(e);
		try {
			goc.call(xe, e);
		} finally {
			VungBaoVe.xong(cu);
		}
	}
}
