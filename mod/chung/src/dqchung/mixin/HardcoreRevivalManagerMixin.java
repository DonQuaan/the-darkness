package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.Guc;
import net.minecraft.network.chat.Component;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Mới gục mà mod đã báo cả server "X đã chết", ngược hẳn dòng "X vừa gục, tới cứu" của Guc. Chết thật thì game vẫn báo như thường. */
@Pseudo
@Mixin(targets = "net.blay09.mods.hardcorerevival.HardcoreRevivalManager")
abstract class HardcoreRevivalManagerMixin {
	@WrapOperation(method = "knockout", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
	private static void dqchung$chuaChet(PlayerList ds, Component cau, boolean trenThanh, Operation<Void> goc) {
		Guc.ghiDo(cau);
	}
}
