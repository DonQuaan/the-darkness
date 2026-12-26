package duongham;

import duongham.mixin.AdvancementToastAccessor;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** Ở server nhà (xem ServerNha), khung chat chỉ có người chơi nói chuyện; thông báo khác hiện thoáng qua phía trên thanh đồ. */
public final class CleanChat {
	private static boolean showClientMods;

	private CleanChat() {}

	/** Câu mod khác tự bắn ra lúc vào server, không ai cần: bỏ hẳn. */
	private static final Set<String> THUA = Set.of("meteor.new_ores_26_3_neo.hint_on", "meteor.new_ores_26_3_neo.hint_off", "blue.tr.tutorial.new_player");
	private static final String TIEN_DO_THUA = "blue:tr/display/trims_overhaul";

	/** Đang nối tới server của mình (kể cả lúc còn đang vào, chưa có thế giới). */
	static boolean serverMinh() {
		ServerData server = Minecraft.getInstance().getCurrentServer();
		return server != null && server.ip != null && ServerNha.laNha(server.ip.toLowerCase(java.util.Locale.ROOT).split(":")[0]);
	}

	/** true: ở server của mình, đừng hiện khung nhỏ góc màn này. */
	public static boolean boThongBao(Toast t) {
		if (!serverMinh()) return false;
		boolean bo = t instanceof SystemToast s && s.getToken() == SystemToast.SystemToastId.UNSECURE_SERVER_WARNING
				|| t instanceof AdvancementToast && ((AdvancementToastAccessor) t).duongham$tienDo().id().toString().equals(TIEN_DO_THUA);
		if (bo) System.out.println("[duongham] bo thong bao " + t.getClass().getSimpleName());
		return bo;
	}

	private static boolean thua(Component c) {
		if (c.getContents() instanceof TranslatableContents t && THUA.contains(t.getKey())) return true;
		for (Component con : c.getSiblings()) if (thua(con)) return true;
		return false;
	}

	/** Dấu "qt:hien" có thể nằm ở phần con: Chat Heads bọc dòng có tên người chơi vào một thành phần mới, mất dấu ở gốc. */
	private static boolean coDau(Component c) {
		if ("qt:hien".equals(c.getStyle().getInsertion())) return true;
		for (Component con : c.getSiblings()) if (coDau(con)) return true;
		return false;
	}

	/** true: dòng này đã được xử lý, đừng thêm vào khung chat. */
	public static boolean divert(Component message, boolean fromClient) {
		Minecraft mc = Minecraft.getInstance();
		if (!serverMinh()) return false;
		if (thua(message)) {
			System.out.println("[duongham] bo cau thua: " + message.getString().strip());
			return true;
		}
		String mark = message.getStyle().getInsertion();
		if (mark != null && mark.startsWith("qt:cfg:client=")) {
			showClientMods = mark.endsWith("1");
			return true;
		}
		if (coDau(message) || (fromClient && showClientMods) || mc.player == null) return false;
		mc.player.sendOverlayMessage(message);
		return true;
	}

	public static void reset() {
		showClientMods = false;
	}
}
