package dq2nen.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lửa không thiêu khối tạm (rơm, len, hàng rào): cháy hết thì ô thành lửa thật, sổ không trả về được nữa. require = 0: game đổi hàm thì chỉ mất lớp chặn này. */
@Mixin(FireBlock.class)
abstract class KhoiTamLuaMixin {
	@Inject(method = "checkBurnOut", require = 0, at = @At("HEAD"), cancellable = true)
	private void dq2$khongChay(Level w, BlockPos o, int hiem, RandomSource r, int tuoi, CallbackInfo c) {
		if (KhoiTam.giu(w, o, w.getBlockState(o))) c.cancel();
	}
}
