package quantri.mixin;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseColumn;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Từ 26.4 cột địa hình ghi khối đặc là null, nên mod công trình viết cho bản cũ (Formations) gọi getBlock(y).isAir() là sập server.
 * Trả về đá thay cho null khi mod hỏi; isSolid của Minecraft vẫn đọc thẳng dữ liệu gốc.
 */
@Mixin(NoiseColumn.class)
abstract class NoiseColumnMixin {
	@Shadow @Final BlockState[] blocks;
	@Shadow @Final private int minBlockY;

	@Inject(method = "getBlock", at = @At("RETURN"), cancellable = true)
	private void quantri$solidIsStone(int y, CallbackInfoReturnable<BlockState> cir) {
		if (cir.getReturnValue() == null) cir.setReturnValue(Blocks.STONE.defaultBlockState());
	}

	@Inject(method = "isSolid", at = @At("HEAD"), cancellable = true)
	private void quantri$readRaw(int y, CallbackInfoReturnable<Boolean> cir) {
		int i = y - minBlockY;
		cir.setReturnValue(i >= 0 && i < blocks.length && blocks[i] == null);
	}
}
