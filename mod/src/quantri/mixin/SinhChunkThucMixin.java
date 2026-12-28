package quantri.mixin;

import net.minecraft.server.dedicated.DedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.SinhChunk;

/** Server vắng quá lâu thì Minecraft ngừng chạy nhịp; đang sinh chunk thì giữ nhịp chạy. */
@Mixin(DedicatedServer.class)
abstract class SinhChunkThucMixin {
	@Inject(method = "pauseWhenEmptySeconds", at = @At("HEAD"), cancellable = true, require = 0)
	private void quantri$thuc(CallbackInfoReturnable<Integer> c) {
		if (SinhChunk.canThuc()) c.setReturnValue(0);
	}
}
