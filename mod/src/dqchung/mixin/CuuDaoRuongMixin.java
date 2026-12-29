package dqchung.mixin;

import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: rương công trình đổ đồ lần đầu cho người mở. */
@Mixin(LootTable.class)
abstract class CuuDaoRuongMixin {
	@Inject(method = "fill", at = @At("TAIL"), require = 0)
	private void cuudao$ruong(Container ruong, LootParams thamSo, long hat, CallbackInfo ci) {
		if (NgheStat.dangBat && thamSo.contextMap().getOrDefault(LootContextParams.THIS_ENTITY, null) instanceof ServerPlayer p) {
			NgheViec.chay("ruong");
			NgheViec.moRuong(p);
		}
	}
}
