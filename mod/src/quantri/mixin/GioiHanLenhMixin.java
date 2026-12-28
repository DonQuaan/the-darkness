package quantri.mixin;

import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.GioiHanLenh;

/** Trần lệnh xây của người có op, xem {@link GioiHanLenh}. require = 0: lệch bản thì chỉ mất trần, server vẫn chạy. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class GioiHanLenhMixin {
	@Shadow public ServerPlayer player;

	@Inject(method = "performUnsignedChatCommand", at = @At("HEAD"), cancellable = true, require = 0)
	private void quantri$tran(String lenh, CallbackInfo c) {
		if (!player.hasDisconnected() && GioiHanLenh.chan(player, lenh)) c.cancel();
	}

	@Inject(method = "performSignedChatCommand", at = @At("HEAD"), cancellable = true, require = 0)
	private void quantri$tranKy(ServerboundChatCommandSignedPacket goi, LastSeenMessages da, CallbackInfo c) {
		if (!player.hasDisconnected() && GioiHanLenh.chan(player, goi.command())) c.cancel();
	}
}
