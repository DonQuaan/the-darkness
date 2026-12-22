package quantri.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.OKetQua;

@Mixin(AbstractContainerMenu.class)
abstract class ContainerMenuMixin {
	@Inject(method = "clicked", at = @At("HEAD"))
	private void quantri$truoc(int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
		OKetQua.truocKhiBam((AbstractContainerMenu) (Object) this, slot, player);
	}

	@Inject(method = "clicked", at = @At("RETURN"))
	private void quantri$sau(int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
		OKetQua.sauKhiBam((AbstractContainerMenu) (Object) this, slot, player);
	}
}
