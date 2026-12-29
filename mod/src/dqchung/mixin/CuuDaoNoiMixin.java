package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dqcuudao.NgheStat;
import dqcuudao.NgheViec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Cửu Đạo: múc món từ nồi của Farmer's Delight bằng bát. */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.CookingPotBlock")
abstract class CuuDaoNoiMixin {
	@WrapOperation(method = "useItemOn", require = 0, at = @At(value = "INVOKE",
		target = "Lvectorwing/farmersdelight/common/block/entity/CookingPotBlockEntity;useHeldItemOnMeal(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack cuudao$noi(@Coerce Object noi, ItemStack tay, Operation<ItemStack> goc, @Local(argsOnly = true) Player player) {
		ItemStack ra = goc.call(noi, tay);
		if (NgheStat.dangBat && !ra.isEmpty() && player instanceof ServerPlayer p) {
			NgheViec.chay("noi");
			NgheViec.mucNoi(p, ra);
		}
		return ra;
	}
}
