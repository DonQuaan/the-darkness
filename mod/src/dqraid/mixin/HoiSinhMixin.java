package dqraid.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqraid.DqRaid;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Người trong trận ở đấu trường chết thì hồi sinh trong sân. Cùng chỗ móc với bệ hồi sinh của dqboss: không phải người của trận thì để hàm sau quyết. */
@Mixin(PlayerList.class)
abstract class HoiSinhMixin {
	@WrapOperation(method = "respawn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)Lnet/minecraft/world/level/portal/TeleportTransition;"))
	private TeleportTransition dqraid$veSan(ServerPlayer p, boolean tieu, TeleportTransition.PostTeleportTransition sau, Operation<TeleportTransition> goc) {
		TeleportTransition san = tieu ? DqRaid.hoiSinh(p, sau) : null;
		return san != null ? san : goc.call(p, tieu, sau);
	}
}
