package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Nhịp hẹn giờ của khối (cát, sỏi, giàn giáo rơi thành thực thể rồi nằm lại thành khối thật): khối tạm không chạy nhịp nào.
 * require = 0: game đổi hàm thì chỉ mất lớp chặn này.
 */
@Mixin(ServerLevel.class)
abstract class KhoiTamNhipMixin {
	@WrapWithCondition(method = "tickBlock", require = 0, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/state/BlockState;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
	private boolean dq2$khoiTamDungYen(BlockState khoi, ServerLevel w, BlockPos o, RandomSource r) {
		return !KhoiTam.giu(w, o, khoi);
	}
}
