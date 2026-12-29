package dqchung.mixin;

import dqcuudao.NgheViec;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: BEFORE_SAVE của Fabric chạy sau khi tệp người chơi đã ghi, nên xả điểm ngay trước saveAll. */
@Mixin(PlayerList.class)
abstract class CuuDaoLuuMixin {
	@Inject(method = "saveAll", at = @At("HEAD"), require = 0)
	private void cuudao$luu(CallbackInfo ci) {
		NgheViec.truocKhiLuu((PlayerList) (Object) this);
	}
}
