package quantri.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.CleanChat;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@Inject(method = "sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V", at = @At("HEAD"), cancellable = true)
	private void quantri$cleanChat(Component message, boolean overlay, CallbackInfo ci) {
		if (CleanChat.handle((ServerPlayer) (Object) this, message, overlay)) ci.cancel();
	}
}
