package dqboss.mixin;

import dqboss.DqBoss;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mọi đường ghi túi (tự lưu, thoát game, tắt server, mod khác gọi) đều qua đây: lúc này sổ boss mới được ghi theo. */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@Inject(method = "save", at = @At("TAIL"))
	private void dqboss$daGhiTui(ServerPlayer p, CallbackInfo c) {
		DqBoss.daGhiTui(p.getUUID());
	}
}
