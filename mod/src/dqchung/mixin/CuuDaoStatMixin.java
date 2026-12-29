package dqchung.mixin;

import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: phễu thống kê. */
@Mixin(ServerPlayer.class)
abstract class CuuDaoStatMixin {
	@Inject(method = "awardStat", at = @At("TAIL"), require = 0)
	private void cuudao$stat(Stat<?> s, int n, CallbackInfo ci) {
		if (!NgheStat.dangBat) return;
		NgheViec.chay("stat");
		NgheStat.nhan((ServerPlayer) (Object) this, s, n);
	}
}
