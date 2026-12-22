package quantri;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Khung chat chỉ dành cho người chơi nói chuyện. Mọi thông báo hệ thống được xếp loại, loại nào chưa bật thì không gửi.
 * Trả lời lệnh của chính người chơi vẫn gửi (BuildPrint cần đọc), mod duongham ở máy họ đưa nó ra khỏi khung chat.
 */
public final class CleanChat {
	/** Dấu cho mod duongham biết dòng này được phép hiện trong khung chat. */
	static final String SHOW = "qt:hien";
	private static final Set<String> on = ConcurrentHashMap.newKeySet();
	/** Đang phát cho cả server (luồng chính). */
	public static boolean broadcasting;
	/** Quản trị viên chủ động nhắn bằng tellraw: luôn cho hiện. */
	static boolean explicit;

	private CleanChat() {}

	/** Danh sách loại được bật, cách nhau bằng dấu phẩy: join,death,advancement,admin,other,reply,client. */
	static void configure(String enabled) {
		on.clear();
		for (String s : (enabled == null ? "" : enabled).split(",")) if (!s.isBlank()) on.add(s.trim());
	}

	static boolean isOn(String kind) {
		return on.contains(kind);
	}

	static String classify(Component c) {
		String key = c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
		if (key.equals("chat.type.admin")) return "admin";
		if (key.startsWith("multiplayer.player.")) return "join";
		if (key.startsWith("death.")) return "death";
		if (key.startsWith("chat.type.advancement.")) return "advancement";
		return broadcasting ? "other" : "reply";
	}

	/** Trả về true nếu đã xử lý xong (bỏ hoặc gửi bản có dấu), false nếu để Minecraft gửi như thường. */
	public static boolean handle(ServerPlayer p, Component c, boolean overlay) {
		if (overlay || SHOW.equals(c.getStyle().getInsertion()) || isConfig(c)) return false;
		String kind = classify(c);
		if (explicit || on.contains(kind)) {
			p.sendSystemMessage(c.copy().withStyle(s -> s.withInsertion(SHOW)), false);
			return true;
		}
		return !kind.equals("reply");
	}

	private static boolean isConfig(Component c) {
		String i = c.getStyle().getInsertion();
		return i != null && i.startsWith("qt:cfg:");
	}

	/** Báo cho mod duongham có cho phép thông báo của mod phía máy người chơi (BuildPrint...) hiện trong chat không. */
	static void tellClient(ServerPlayer p) {
		p.sendSystemMessage(Component.empty().withStyle(s -> s.withInsertion("qt:cfg:client=" + (on.contains("client") ? 1 : 0))), false);
	}
}
