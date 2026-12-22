package quantri.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.OKetQua;

@Mixin(Item.class)
abstract class ItemMixin {
	@Inject(method = "onCraftedBy", at = @At("HEAD"))
	private void quantri$quayGiap(ItemStack stack, Player player, CallbackInfo ci) {
		OKetQua.cheTao(stack, player);
	}
}
