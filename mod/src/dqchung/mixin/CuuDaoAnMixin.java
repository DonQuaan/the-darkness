package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqcuudao.ChanY;
import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Cửu Đạo: ăn xong một món. Chép món trước vì gốc trừ chồng đồ. */
@Mixin(ServerPlayer.class)
abstract class CuuDaoAnMixin {
	@WrapMethod(method = "completeUsingItem", require = 0)
	private void cuudao$an(Operation<Void> goc) {
		if (!NgheStat.dangBat) {
			goc.call();
			return;
		}
		ServerPlayer p = (ServerPlayer) (Object) this;
		NgheViec.chay("an");
		ItemStack mon = p.getUseItem().copy();
		goc.call();
		if (!mon.isEmpty()) ChanY.anXong(p, mon);
	}
}
