package quantri.mixin;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.CleanChat;
import quantri.KhoaTen;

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

	@Shadow
	public abstract ServerPlayer getPlayer(UUID id);

	@Inject(method = "placeNewPlayer", at = @At("HEAD"))
	private void quantri$vao(Connection noi, ServerPlayer p, CommonListenerCookie cookie, CallbackInfo ci) {
		KhoaTen.vao((PlayerList) (Object) this, noi, p);
	}

	@Inject(method = "remove(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("RETURN"))
	private void quantri$ra(ServerPlayer p, CallbackInfo ci) {
		KhoaTen.ra((PlayerList) (Object) this, p.nameAndId());
	}

	/** Mức quyền, cây lệnh, spawn và mọi mod đều hỏi qua đây. */
	@Inject(method = "isOp", at = @At("HEAD"), cancellable = true)
	private void quantri$treo(NameAndId ai, CallbackInfoReturnable<Boolean> ci) {
		if (KhoaTen.treo(ai)) ci.setReturnValue(false);
	}

	@Inject(method = "op(Lnet/minecraft/server/players/NameAndId;Ljava/util/Optional;Ljava/util/Optional;)V", at = @At("RETURN"))
	private void quantri$nhac(NameAndId ai, Optional<LevelBasedPermissionSet> muc, Optional<Boolean> vuot, CallbackInfo ci) {
		KhoaTen.nhac((PlayerList) (Object) this, getPlayer(ai.id()));
	}

	/** Gỡ op từ đâu cũng qua đây (trang quản trị, console, lệnh). */
	@Inject(method = "deop", at = @At("RETURN"))
	private void quantri$goOp(NameAndId ai, CallbackInfo ci) {
		KhoaTen.goOp((PlayerList) (Object) this, ai);
	}
}
