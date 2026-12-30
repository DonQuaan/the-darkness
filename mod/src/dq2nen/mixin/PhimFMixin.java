package dq2nen.mixin;

import dq2nen.Moc;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Phím đổi tay (F) dùng làm phím chiêu của vai khi đang cầm đúng vũ khí. Chèn sau resetLastActionTime nên đã ở luồng server. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class PhimFMixin {
	@Shadow public ServerPlayer player;

	@Inject(method = "handlePlayerAction", cancellable = true, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V", shift = At.Shift.AFTER))
	private void dq2$phimF(ServerboundPlayerActionPacket goi, CallbackInfo c) {
		if (goi.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND && !player.isSpectator() && Moc.phimF(player)) {
			player.inventoryMenu.sendAllDataToRemote(); // máy người chơi đã tự đổi tay trên hình, gửi lại cho khớp
			c.cancel();
		}
	}
}
