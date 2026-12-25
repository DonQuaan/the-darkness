package dqcanbang.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Tượng rơm gõ tên một bạn đã từng vào server thì ra skin mặc định: server không xác thực tài khoản nên tên đó tra ra UUID offline, không có skin.
 * Bạn đó đang online thì lấy luôn hồ sơ đang dùng (có skin đặt bằng /skin); tượng lưu lại skin nên bạn thoát ra vẫn còn. Tượng đã có skin thì để yên:
 * hàm này chạy lại mỗi lần nạp mảnh đất, thay nữa là tượng đổi theo skin mới của bạn đó.
 */
@Pseudo
@Mixin(targets = "fuzs.strawstatues.common.world.entity.decoration.StrawStatue")
abstract class TuongRomMixin {
	@ModifyVariable(method = "updateProfile", at = @At("HEAD"), argsOnly = true)
	private ResolvableProfile dqcanbang$skinDangDung(ResolvableProfile cu, ServerLevel w) {
		if (cu.partialProfile().properties().containsKey("textures")) return cu;
		String ten = cu.partialProfile().name();
		ServerPlayer p = ten == null || ten.isEmpty() ? null : w.getServer().getPlayerList().getPlayerByName(ten);
		return p == null || !p.getGameProfile().properties().containsKey("textures") ? cu : ResolvableProfile.createResolved(p.getGameProfile());
	}
}
