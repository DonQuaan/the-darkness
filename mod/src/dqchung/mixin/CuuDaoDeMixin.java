package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dqcuudao.ChanY;
import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Cửu Đạo: lấy món ở đe. Gốc xoá các ô và đặt giá về 0 nên đọc trước. */
@Mixin(AnvilMenu.class)
abstract class CuuDaoDeMixin {
	@WrapMethod(method = "onTake", require = 0)
	private void cuudao$de(Player player, ItemStack mon, Operation<Void> goc) {
		if (!NgheStat.dangBat || !(player instanceof ServerPlayer p)) {
			goc.call(player, mon);
			return;
		}
		AnvilMenu m = (AnvilMenu) (Object) this;
		int capTra = m.getCost();
		NgheViec.chay("de");
		NgheViec.de(p, m, capTra);
		goc.call(player, mon);
		ChanY.sauDe(p, capTra);
	}
}
