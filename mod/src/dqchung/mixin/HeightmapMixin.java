package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.TranCao;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Nâng trần thì bảng độ cao trong chunk cũ có cỡ khác, game tự tính lại và ghi bốn dòng cảnh báo cho MỖI chunk ở MỖI lần nạp, tới khi chunk được lưu lại.
 * Giữ dòng đầu, các dòng sau chỉ đếm. require = 0: hàm đổi thì chỉ mất việc bớt log.
 */
@Mixin(Heightmap.class)
abstract class HeightmapMixin {
	@WrapOperation(method = "setRawData", require = 0, at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;[Ljava/lang/Object;)V"))
	private void dqchung$botLog(Logger log, String chu, Object[] so, Operation<Void> goc) {
		if (TranCao.ghiLechCo()) goc.call(log, chu, so);
	}
}
