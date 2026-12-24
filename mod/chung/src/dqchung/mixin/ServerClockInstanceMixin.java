package dqchung.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqchung.DongHo;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Đồng hồ nghỉ thì báo client tốc độ 0, nếu không mặt trời bên client chạy rồi giật lùi mỗi lần đồng bộ. */
@Mixin(ServerClockManager.ServerClockInstance.class)
abstract class ServerClockInstanceMixin {
	@ModifyReturnValue(method = "packNetworkState", at = @At("RETURN"))
	private ClockNetworkState dqchung$dung(ClockNetworkState goc) {
		return DongHo.nghi() ? new ClockNetworkState(goc.totalTicks(), goc.partialTick(), 0F) : goc;
	}
}
