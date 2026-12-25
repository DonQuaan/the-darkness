package dqcanbang.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Thùng gửi hàng (Farming for Blockheads) trả 1 ngọc lục bảo cho mọi chuyến vì bảng thưởng còn kiểu cũ: trả đúng 1 ngọc mỗi 128 điểm hàng. */
@Pseudo
@Mixin(targets = "net.blay09.mods.farmingforblockheads.block.entity.ShippingBinBlockEntity")
abstract class ThungGuiMixin {
	@ModifyArg(method = "rollSaleOutputs", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;Ljava/util/function/Consumer;)V"), index = 1)
	private Consumer<ItemStack> dqcanbang$theoGiaTri(Consumer<ItemStack> nhan, @Local(argsOnly = true) int giaTri) {
		return mon -> nhan.accept(mon.copyWithCount(Math.clamp(giaTri / 128, 1, mon.getMaxStackSize())));
	}
}
