package dqmay.mixin;

import dqmay.BaoVe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Đũa xây (building-wands) hỏi hàm này trước mỗi khối nó đặt, thay, phá, hoàn tác. Không có mod đũa thì mixin này tự bỏ qua. */
@Pseudo
@Mixin(targets = "net.nicguzzo.wands.compat.claims.ClaimDispatch", remap = false)
abstract class DuaXayMixin {
	@Inject(method = "claimCanInteract", at = @At("HEAD"), cancellable = true, remap = false)
	private static void dqmay$khongDungMay(ServerLevel w, BlockPos p, @Coerce Object ai, @Coerce Object viec, @Coerce Object khoi, CallbackInfoReturnable<Boolean> c) {
		if (BaoVe.trongMay(w, p)) c.setReturnValue(false);
	}
}
