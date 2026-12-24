package dqtoiuu.mixin;

import dqchung.CongTac;
import noobanidus.mods.lootr.common.api.LootrAPI;
import noobanidus.mods.lootr.common.api.data.ILootrContainerInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lootr tra sổ của từng rương, từng xe mỏ ở mọi tick rồi mới xem đã tới nhịp xử lý chưa; chưa tới nhịp thì bỏ kết quả vừa tra.
 * Ở đây xét nhịp trước. Việc làm ở đúng nhịp giữ nguyên; mở rương vẫn tra sổ như cũ.
 */
@Mixin(value = LootrAPI.class, remap = false)
abstract class LootrApiMixin {
	@Inject(method = "handleInstanceTick", at = @At("HEAD"), cancellable = true)
	private static void dqtoiuu$xetNhipTruoc(ILootrContainerInstance c, CallbackInfo ci) {
		if (c != null && CongTac.bat("toiuu") && LootrAPI.getCurrentTicks() % (LootrAPI.getTickDelay() + c.getRandomOffset()) != 0) ci.cancel();
	}
}
