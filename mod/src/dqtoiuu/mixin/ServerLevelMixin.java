package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqtoiuu.ChanSap;
import dqtoiuu.DqToiUu;
import dqtoiuu.GopDo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thú ở xa mọi người chạy 1 trong 4 tick (đa số thú trong tầm mô phỏng cách người hơn 64 khối). Vật ném lỗi thì chặn tại chỗ, xem ChanSap. Đồ rơi ở vòng chunk không chạy thực thể: xem GopDo. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$thua(Entity e, CallbackInfo ci) {
		if (DqToiUu.boLuot(e)) ci.cancel();
	}

	@Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$gopDo(Entity e, CallbackInfoReturnable<Boolean> cir) {
		if (e.getClass() == ItemEntity.class && GopDo.gop((ServerLevel) (Object) this, (ItemEntity) e)) cir.setReturnValue(true);
	}

	@WrapMethod(method = "tickNonPassenger")
	private void dqtoiuu$chanSap(Entity e, Operation<Void> goc) {
		if (ChanSap.nghi(e)) return;
		try {
			goc.call(e);
		} catch (RuntimeException | Error loi) {
			if (!ChanSap.nhan(e, loi)) throw loi;
		}
	}

	@WrapMethod(method = "tickPassenger")
	private void dqtoiuu$chanSapKhach(Entity xe, Entity e, Operation<Void> goc) {
		if (ChanSap.nghi(e)) return;
		try {
			goc.call(xe, e);
		} catch (RuntimeException | Error loi) {
			if (!ChanSap.nhan(e, loi)) throw loi;
		}
	}
}
