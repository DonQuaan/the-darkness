package duongham.mixin;

import com.mojang.blaze3d.Blaze3D;
import duongham.KiemMod;
import duongham.Tunnel;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Thiếu mod thì hỏi trước khi nối, thay vì để game báo lỗi khó hiểu. */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin {
	@Inject(method = "startConnecting", at = @At("HEAD"), cancellable = true)
	private static void duongham$check(Screen parent, Minecraft mc, ServerAddress address, ServerData data, boolean quickPlay, TransferState transfer, CallbackInfo ci) {
		KiemMod.dangVao = Tunnel.HOST.equalsIgnoreCase(address.getHost());
		if (!KiemMod.dangVao) return;
		List<String> thieu = KiemMod.canHoi();
		if (thieu.isEmpty()) return;
		ci.cancel();
		String ds = String.join("\n", thieu.subList(0, Math.min(6, thieu.size()))) + (thieu.size() > 6 ? "\n... và " + (thieu.size() - 6) + " mod nữa" : "");
		mc.gui.setScreen(new ConfirmScreen(cai -> {
			if (cai) {
				Blaze3D.openUri(KiemMod.TRANG);
				mc.gui.setScreen(parent);
			} else {
				KiemMod.vanVao();
				mc.gui.setScreen(parent);
				ConnectScreen.startConnecting(parent, mc, address, data, quickPlay, transfer);
			}
		}, Component.literal("Thiếu " + thieu.size() + " mod để vào server"),
				Component.literal(ds + "\n\nBấm Cài tự động rồi mở file vừa tải. Game sẽ tắt để cài, xong vào lại."),
				Component.literal("Cài tự động"), Component.literal("Vẫn thử vào")));
	}
}
