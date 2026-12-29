package dqchung.mixin;

import dqcuudao.NgheViec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cửu Đạo: đũa xây đặt một khối. */
@Pseudo
@Mixin(targets = "net.nicguzzo.wands.wand.Wand")
abstract class CuuDaoDuaMixin {
	// ghi đủ mô tả: bản mod đổi tham số thì chỉ mất nguồn đũa, không ném «Invalid descriptor» lúc cấy
	@Inject(method = "place_block(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/Item;Lnet/nicguzzo/wands/wand/BlockAccounting;)Z",
		at = @At("RETURN"), require = 0)
	private void cuudao$dua(BlockPos pos, BlockState khoi, Item mon, @Coerce Object so, CallbackInfoReturnable<Boolean> ci) {
		// không lọc dangBat: dấu ô phải ghi cả khi không người nào đang chơi đã khai mở
		if (ci.getReturnValueZ()) NgheViec.duaXay(this, pos, mon);
	}
}
