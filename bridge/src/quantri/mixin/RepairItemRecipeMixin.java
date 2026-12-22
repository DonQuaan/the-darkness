package quantri.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.OKetQua;

/** Ghép hai vũ khí để sửa: giữ cấp Cường Hoá cao nhất. */
@Mixin(RepairItemRecipe.class)
abstract class RepairItemRecipeMixin {
	@Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
	private void quantri$giuCap(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
		OKetQua.giuCapVuKhi(cir.getReturnValue(), input.items());
	}
}
