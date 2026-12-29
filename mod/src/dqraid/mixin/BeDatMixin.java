package dqraid.mixin;

import dqraid.DqRaid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Carry On đặt khối đang bê mà không xem setBlock có được không: trong đấu trường thì rương đầy đồ biến mất. Ô nào nó sắp đặt cũng hỏi canReplace trước, nên chặn ở đây là đủ (vẫn bê tiếp);
 * chết trong sân thì không còn ô nào đặt được, nó rơi thành món đồ còn nguyên bên trong.
 */
@Pseudo
@Mixin(targets = "tschipp.carryon.common.carry.PlacementHandler")
abstract class BeDatMixin {
	@Inject(method = "canReplace", at = @At("HEAD"), cancellable = true)
	private static void dqraid$khongThay(Level w, BlockPos p, BlockPlaceContext n, CallbackInfoReturnable<Boolean> c) {
		if (DqRaid.khoa(w, p)) c.setReturnValue(false);
	}
}
