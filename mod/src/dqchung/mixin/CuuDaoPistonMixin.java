package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dqcuudao.NgheViec;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cửu Đạo: pit-tông đẩy thật (không phải lúc chỉ dò) thì dấu đi theo khối. */
@Mixin(PistonBaseBlock.class)
abstract class CuuDaoPistonMixin {
	@WrapOperation(method = "moveBlocks", require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;resolve()Z"))
	private boolean cuudao$pittong(PistonStructureResolver do_, Operation<Boolean> goc, @Local(argsOnly = true) Level level,
			@Local(argsOnly = true) Direction huong, @Local(argsOnly = true) boolean duoi) {
		boolean duoc = goc.call(do_);
		if (duoc && !do_.getToPush().isEmpty()) NgheViec.pitTong(level, do_.getToPush(), duoi ? huong : huong.getOpposite());
		return duoc;
	}
}
