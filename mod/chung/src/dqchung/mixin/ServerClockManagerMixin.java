package dqchung.mixin;

import dqchung.DongHo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Đồng hồ nghỉ: bỏ cả lần tick. Không dùng setPaused hay gamerule vì hai thứ đó lưu vào thế giới. */
@Mixin(ServerClockManager.class)
abstract class ServerClockManagerMixin {
	@Shadow private MinecraftServer server;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void dqchung$nghi(CallbackInfo c) {
		if (DongHo.buoc(server)) c.cancel();
	}
}
