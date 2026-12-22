package duongham.mixin;

import duongham.CleanChat;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
	@Inject(method = "addServerSystemMessage", at = @At("HEAD"), cancellable = true)
	private void duongham$server(Component message, CallbackInfo ci) {
		if (CleanChat.divert(message, false)) ci.cancel();
	}

	@Inject(method = "addClientSystemMessage", at = @At("HEAD"), cancellable = true)
	private void duongham$client(Component message, CallbackInfo ci) {
		if (CleanChat.divert(message, true)) ci.cancel();
	}
}
