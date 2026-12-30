package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Đũa xây (Building Wands) tự xoá khối rồi tự nhả món, nhả kinh nghiệm của khối sculk mà không qua cửa nào của game: với khối tạm thì đũa coi như ô trống
 * nên bỏ qua. require = 0: mod đổi hàm thì chỉ mất lớp chặn này.
 */
@Pseudo
@Mixin(targets = "net.nicguzzo.wands.wand.Wand")
abstract class KhoiTamDuaMixin {
	@WrapOperation(method = "changeMinedBlock", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState dq2$khongDao(Level w, BlockPos o, Operation<BlockState> goc) {
		BlockState khoi = goc.call(w, o);
		return KhoiTam.giu(w, o, khoi) ? Blocks.AIR.defaultBlockState() : khoi;
	}
}
