package dq2nen.mixin;

import dq2nen.KhoiTam;
import dq2nen.Noi;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nổ không phá khối tạm (phá là rơi ra món thật) và những khối có bên giữ trong Noi.CHAN_NO. require = 0: game đổi hàm thì chỉ mất lớp chặn này. */
@Mixin(ServerExplosion.class)
abstract class NoKhoiTamMixin {
	@Shadow @Final private ServerLevel level;

	@Inject(method = "interactWithBlocks", require = 0, at = @At("HEAD"))
	private void dq2$boKhoiTam(List<BlockPos> khoi, CallbackInfo c) {
		khoi.removeIf(o -> KhoiTam.la(level, o) || Noi.chanNo(level, o));
	}
}
