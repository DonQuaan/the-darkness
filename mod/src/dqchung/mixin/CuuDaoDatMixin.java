package dqchung.mixin;

import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cửu Đạo: người chơi đặt được một khối thật. */
@Mixin(BlockItem.class)
abstract class CuuDaoDatMixin {
	@Inject(method = "place", at = @At("RETURN"), require = 0)
	private void cuudao$dat(BlockPlaceContext c, CallbackInfoReturnable<InteractionResult> ci) {
		// không lọc dangBat: dấu ô phải ghi cả khi không người nào đang chơi đã khai mở
		if (ci.getReturnValue().consumesAction() && c.getPlayer() instanceof ServerPlayer p)
			NgheViec.datKhoi(p, c.getClickedPos(), ((BlockItem) (Object) this).getBlock());
	}
}
