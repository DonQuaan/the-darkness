package quantri.mixin;

import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.LenhNguoiChoi;

/** Lệnh và gợi ý lệnh do client gửi lên, xem {@link LenhNguoiChoi}. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class LenhNguoiChoiMixin {
	@Shadow public ServerPlayer player;

	@Inject(method = "performUnsignedChatCommand", at = @At("HEAD"), cancellable = true)
	private void quantri$lenh(String lenh, CallbackInfo c) {
		if (quantri$daRa() || LenhNguoiChoi.xuLy(player, lenh)) c.cancel();
	}

	@Inject(method = "performSignedChatCommand", at = @At("HEAD"), cancellable = true)
	private void quantri$lenhKy(ServerboundChatCommandSignedPacket goi, LastSeenMessages da, CallbackInfo c) {
		if (quantri$daRa() || LenhNguoiChoi.xuLy(player, goi.command())) c.cancel();
	}

	/** Lệnh xếp hàng trước lúc ngắt kết nối vẫn chạy sau khi người đó đã bị gỡ khỏi thế giới: bỏ, đừng để ai lợi dụng khe này. */
	@Unique
	private boolean quantri$daRa() {
		return player.hasDisconnected();
	}

	/** Gói này tới trên luồng mạng nên chuyển về luồng chính rồi mới đọc danh sách người chơi. */
	@Inject(method = "handleCustomCommandSuggestions", at = @At("HEAD"), cancellable = true)
	private void quantri$goiY(ServerboundCommandSuggestionPacket goi, CallbackInfo c) {
		ServerPlayer p = player;
		if (!LenhNguoiChoi.biHan(p)) return;
		c.cancel();
		p.level().getServer().execute(() -> p.connection.send(new ClientboundCommandSuggestionsPacket(goi.id(), LenhNguoiChoi.goiY(p, goi.command()))));
	}
}
