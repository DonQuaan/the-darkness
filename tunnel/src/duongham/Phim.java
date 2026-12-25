package duongham;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Phím G "Giờ làm gì?": hỏi server màn hình chung. */
public final class Phim {
	static final KeyMapping VIEC = new KeyMapping("key.duongham.viec", InputConstants.KEY_G,
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath("duongham", "main")));

	private Phim() {}

	/**
	 * Lần lặp của phím G khi không mở màn nào: game đếm mỗi lần lặp là một lần bấm, giữ G sẽ gửi dq:mo liên tục
	 * và mở lại màn vừa đóng (mixin KeyboardHandlerMixin bỏ sự kiện này).
	 */
	public static boolean lapThua(Minecraft mc, KeyEvent e) {
		return e.repeat() && mc.gui.screen() == null && VIEC.matches(e);
	}

	static void khoiDong() {
		KeyMappingHelper.registerKeyMapping(VIEC);
		ClientTickEvents.END_CLIENT_TICK.register(Phim::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.player == null) {
			Goi.quen();
			MayCham.quen();
			return;
		}
		DonPhim.motLan(mc); // vào thế giới thì mọi mod đã đăng ký phím xong
		Goi.tick(mc);
		MayCham.tick(mc);
		boolean bam = false;
		while (VIEC.consumeClick()) bam = true; // nhiều lần bấm trong một tick cũng chỉ hỏi một lần
		if (bam && mc.gui.screen() == null && !Goi.mo()) mc.player.sendOverlayMessage(Component.literal("Server này chưa có màn \"Giờ làm gì?\""));
		TuKiem.tick(mc);
	}
}
