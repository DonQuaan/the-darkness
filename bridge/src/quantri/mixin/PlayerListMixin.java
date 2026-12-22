package quantri.mixin;

import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.CleanChat;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	private static final String TARGET = "broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Ljava/util/function/Function;Z)V";

	@Inject(method = TARGET, at = @At("HEAD"))
	private void quantri$begin(Component message, Function<ServerPlayer, Component> each, boolean overlay, CallbackInfo ci) {
		CleanChat.broadcasting = true;
	}

	@Inject(method = TARGET, at = @At("RETURN"))
	private void quantri$end(Component message, Function<ServerPlayer, Component> each, boolean overlay, CallbackInfo ci) {
		CleanChat.broadcasting = false;
	}
}
