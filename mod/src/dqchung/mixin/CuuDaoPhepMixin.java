package dqchung.mixin;

import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cửu Đạo: phù phép ở bàn; dong = 1..3. */
@Mixin(ServerPlayer.class)
abstract class CuuDaoPhepMixin {
	@Inject(method = "onEnchantmentPerformed", at = @At("TAIL"), require = 0)
	private void cuudao$phep(ItemStack mon, int dong, CallbackInfo ci) {
		if (!NgheStat.dangBat) return;
		NgheViec.chay("phep");
		NgheViec.phuPhep((ServerPlayer) (Object) this, dong);
	}
}
