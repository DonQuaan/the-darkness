package quantri.mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.Backup;

/**
 * Game tự lưu mỗi 5 phút, khựng 0,1-0,3 giây. Bản lưu lên R2 (mỗi 3 phút khi có người) đã ghi đủ mọi thứ ra đĩa rồi, nên vừa chụp xong thì bỏ lượt này.
 * Bản lưu hỏng hoặc đã tắt thì quá hạn, game tự lưu ngay như thường.
 */
@Mixin(MinecraftServer.class)
abstract class TuLuuMixin {
	@Inject(method = "autoSave", at = @At("HEAD"), cancellable = true)
	private void quantri$vuaChup(CallbackInfo ci) {
		if (Backup.vuaChup()) ci.cancel();
	}
}
