package dqboss.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqboss.DqBoss;
import dqduan.DqDuan;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mọi đường ghi túi (tự lưu, thoát game, tắt server, mod khác gọi) đều qua đây: lúc này sổ boss, phần góp Bảng Dự Án mới được ghi theo. */
@Mixin(PlayerList.class)
abstract class PlayerListMixin {
	@Inject(method = "save", at = @At("TAIL"))
	private void dqboss$daGhiTui(ServerPlayer p, CallbackInfo c) {
		DqBoss.daGhiTui(p.getUUID());
		DqDuan.daGhiTui(p.getUUID());
	}

	/**
	 * Người đã vào trận boss chết thì hồi sinh ở bệ cạnh sân. Chỉ thay chỗ đến: cấu hình hồi sinh vẫn được game chép sang người mới,
	 * neo hồi sinh không mất nấc vì hàm gốc không chạy. tieu = false là lúc còn sống (ra khỏi The End): giữ nguyên.
	 */
	@WrapOperation(method = "respawn", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerPlayer;findRespawnPositionAndUseSpawnBlock(ZLnet/minecraft/world/level/portal/TeleportTransition$PostTeleportTransition;)Lnet/minecraft/world/level/portal/TeleportTransition;"))
	private TeleportTransition dqboss$veBe(ServerPlayer p, boolean tieu, TeleportTransition.PostTeleportTransition sau, Operation<TeleportTransition> goc) {
		TeleportTransition be = tieu ? DqBoss.hoiSinh(p, sau) : null;
		return be != null ? be : goc.call(p, tieu, sau);
	}
}
