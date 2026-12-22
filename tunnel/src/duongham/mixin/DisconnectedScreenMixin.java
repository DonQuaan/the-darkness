package duongham.mixin;

import com.mojang.blaze3d.Blaze3D;
import duongham.KiemMod;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vào server này mà bị ngắt thì có sẵn nút sửa bộ mod. */
@Mixin(DisconnectedScreen.class)
abstract class DisconnectedScreenMixin {
	@Shadow @Final private LinearLayout layout;

	@Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/LinearLayout;arrangeElements()V"))
	private void duongham$fixButton(CallbackInfo ci) {
		if (KiemMod.dangVao) layout.addChild(Button.builder(Component.literal("Không vào được? Cài lại mod tự động"), b -> Blaze3D.openUri(KiemMod.TRANG)).width(200).build());
	}
}
