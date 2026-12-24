package duongham.mixin;

import duongham.CleanChat;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bỏ vài khung thông báo thừa khi ở server của mình. */
@Mixin(ToastManager.class)
abstract class ToastManagerMixin {
	@Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
	private void duongham$loc(Toast toast, CallbackInfo ci) {
		if (CleanChat.boThongBao(toast)) ci.cancel();
	}
}
