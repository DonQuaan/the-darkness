package duongham.mixin;

import duongham.Phim;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Giữ phím G: xem Phim.lapThua. */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
	private void duongham$boLapG(long cua, int thaoTac, KeyEvent e, CallbackInfo ci) {
		if (Phim.lapThua(Minecraft.getInstance(), e)) ci.cancel();
	}
}
