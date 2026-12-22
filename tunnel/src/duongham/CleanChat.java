package duongham;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/** Ở server example.com, khung chat chỉ có người chơi nói chuyện; thông báo khác hiện thoáng qua phía trên thanh đồ. */
public final class CleanChat {
	private static boolean showClientMods;

	private CleanChat() {}

	/** true: dòng này đã được xử lý, đừng thêm vào khung chat. */
	public static boolean divert(Component message, boolean fromClient) {
		Minecraft mc = Minecraft.getInstance();
		ServerData server = mc.getCurrentServer();
		if (server == null || server.ip == null || !server.ip.toLowerCase(java.util.Locale.ROOT).split(":")[0].equals(Tunnel.HOST)) return false;
		String mark = message.getStyle().getInsertion();
		if (mark != null && mark.startsWith("qt:cfg:client=")) {
			showClientMods = mark.endsWith("1");
			return true;
		}
		if ("qt:hien".equals(mark) || (fromClient && showClientMods) || mc.player == null) return false;
		mc.player.sendOverlayMessage(message);
		return true;
	}

	public static void reset() {
		showClientMods = false;
	}
}
