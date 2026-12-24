package dqraid.mixin;

import dqraid.DqRaid;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mọi đường ghi túi người chơi (tự lưu, save-all, thoát game) đều qua đây: lúc đó quà raid mới chắc đã còn. */
@Mixin(PlayerList.class)
abstract class LuuNguoiMixin {
	@Inject(method = "save", at = @At("TAIL"))
	private void dqraid$daLuu(ServerPlayer p, CallbackInfo ci) {
		DqRaid.daLuuNguoi(p);
	}
}
