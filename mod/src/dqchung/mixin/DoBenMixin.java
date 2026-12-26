package dqchung.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqmaiam.Nep;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Nếp Xưởng: chặn bớt độ bền sắp hao. Mọi món hao độ bền đều đi qua đây nên Nep.doBen phải thoát sớm khi tắt.
 * require = 0: jar này nằm cả ở máy người chơi; hàm đổi thì chỉ mất Nếp, game không văng.
 */
@Mixin(ItemStack.class)
abstract class DoBenMixin {
	@ModifyReturnValue(method = "processDurabilityChange", require = 0, at = @At("RETURN"))
	private int dqchung$doBen(int v, int hao, ServerLevel level, ServerPlayer p) {
		return p == null || v <= 0 ? v : Nep.doBen(p, v);
	}
}
