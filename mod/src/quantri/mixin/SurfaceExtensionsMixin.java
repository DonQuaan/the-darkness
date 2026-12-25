package quantri.mixin;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.SurfaceExtensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Cột đá Badlands dừng ở khối đặc (null). NoiseColumnMixin đổi null thành đá cho mod công trình, nên ở đây trả lại null như bản gốc. */
@Mixin(SurfaceExtensions.class)
abstract class SurfaceExtensionsMixin {
	@Redirect(method = "extendErodedBadlands", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseColumn;getBlock(I)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState quantri$khoiGoc(NoiseColumn cot, int y) {
		return cot.isSolid(y) ? null : cot.getBlock(y);
	}
}
