package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqtoiuu.ChanSap;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Rương, lò, máy của mod ném lỗi trong tick: chặn tại chỗ, xem ChanSap. */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class TickKhoiMixin {
	@Shadow
	@Final
	private BlockEntity blockEntity;

	@WrapMethod(method = "tick")
	private void dqtoiuu$chanSap(Operation<Void> goc) {
		if (ChanSap.nghi(blockEntity)) return;
		try {
			goc.call();
		} catch (RuntimeException | Error loi) {
			if (!ChanSap.nhan(blockEntity, loi)) throw loi;
		}
	}
}
