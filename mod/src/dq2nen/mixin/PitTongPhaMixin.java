package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dq2nen.KhoiTam;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Khối dễ vỡ (đèn lồng, mạng nhện) sát mặt pít tông bị đập vỡ mà không hỏi isPushable: có khối tạm trong số sắp vỡ thì pít tông đứng yên. */
@Mixin(PistonStructureResolver.class)
abstract class PitTongPhaMixin {
	@Shadow @Final private Level level;
	@Shadow @Final private List<BlockPos> toDestroy;

	@ModifyReturnValue(method = "resolve", require = 0, at = @At("RETURN"))
	private boolean dq2$giuKhoiTam(boolean duoc) {
		return duoc && !(level instanceof ServerLevel w && toDestroy.stream().anyMatch(o -> KhoiTam.la(w, o)));
	}
}
