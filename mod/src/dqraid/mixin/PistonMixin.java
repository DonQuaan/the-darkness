package dqraid.mixin;

import dqraid.DqRaid;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Piston không kéo, đẩy khối nào vào hay ra khỏi đấu trường và kho: chỉ chặn đổi khối thì khối bị kéo sẽ nhân đôi, khối bị đẩy vào sẽ mất. */
@Mixin(PistonStructureResolver.class)
abstract class PistonMixin {
	@Shadow @Final private Level level;
	@Shadow @Final private boolean extending;
	@Shadow @Final private BlockPos startPos;
	@Shadow @Final private Direction pushDirection;
	@Shadow @Final private List<BlockPos> toPush;
	@Shadow @Final private List<BlockPos> toDestroy;

	@Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
	private void dqraid$khoa(CallbackInfoReturnable<Boolean> c) {
		if (!c.getReturnValueZ() || level.isClientSide()) return;
		boolean dinh = extending && DqRaid.khoa(level, startPos);
		for (BlockPos p : toPush) dinh |= DqRaid.khoa(level, p) || DqRaid.khoa(level, p.relative(pushDirection));
		for (BlockPos p : toDestroy) dinh |= DqRaid.khoa(level, p);
		if (dinh) c.setReturnValue(false);
	}
}
