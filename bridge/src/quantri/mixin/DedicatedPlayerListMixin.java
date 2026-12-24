package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.dedicated.DedicatedPlayerList;
import net.minecraft.server.players.NameAndId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import quantri.KhoaTen;

/** Treo quyền không được chặn cửa: op đang treo vẫn qua danh sách trắng khi vào lại lúc phiên cũ chưa kịp thoát. */
@Mixin(DedicatedPlayerList.class)
abstract class DedicatedPlayerListMixin {
	@WrapOperation(method = "isWhiteListed", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/dedicated/DedicatedPlayerList;isOp(Lnet/minecraft/server/players/NameAndId;)Z"))
	private boolean quantri$laOp(DedicatedPlayerList ds, NameAndId ai, Operation<Boolean> goc) {
		return goc.call(ds, ai) || KhoaTen.laOp(ds, ai);
	}
}
