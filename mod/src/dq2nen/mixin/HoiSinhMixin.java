package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dq2nen.Moc;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Chỗ hồi sinh riêng của raid mới và các sân đấu; chồng lên mixin cùng chỗ của dqboss, ai trả chỗ trước thì dùng chỗ đó. */
@Mixin(PlayerList.class)
abstract class HoiSinhMixin {
	@WrapOperation(method = "respawn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)Lnet/minecraft/world/level/portal/TeleportTransition;"))
	private TeleportTransition dq2$hoiSinh(ServerPlayer p, boolean tieu, TeleportTransition.PostTeleportTransition sau, Operation<TeleportTransition> goc) {
		TeleportTransition t = tieu ? Moc.hoiSinh(p, sau) : null;
		return t != null ? t : goc.call(p, tieu, sau);
	}
}
