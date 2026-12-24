package quantri;

import dqchung.CongTac;
import dqchung.LenhChoi;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;

/**
 * /skin cho mọi người: đổi ngoại hình của CHÍNH MÌNH theo một tên Minecraft hoặc tên Ely.by, hoặc bỏ skin đang mang (vào lại thì mod lại lấy skin theo tên). Việc tải và lưu do mod SkinRestorer
 * làm (lưu trong world/). Chỉ chuyển sang đúng ba dạng lệnh của mod đó: không cho đặt cho người khác, không cho dán địa chỉ web. Công tắc "skin".
 */
final class Skin {
	private static final Pattern TEN = Pattern.compile("[A-Za-z0-9_]{3,16}");
	/** Lệnh con của SkinRestorer hoặc của ta: gõ thiếu chữ sau thì nhắc cách gõ, đừng hiểu là tên người. */
	private static final Set<String> KHONG_PHAI_TEN = Set.of("set", "web", "ely", "mojang", "collection", "refresh", "config", "clear", "reset");
	/** Mỗi lần đổi là một lượt hỏi Mojang hoặc Ely.by: đổi liên tục thì cả server bị họ chặn. */
	private static final long NGHI_MS = 15_000;
	private static final Map<UUID, Long> LAN_CUOI = new ConcurrentHashMap<>();
	/** Bài thử thay chỗ này để xem lệnh sẽ chạy mà không gọi ra mạng. */
	static BiConsumer<ServerPlayer, String> chay = (p, l) -> p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withSource(nghe(p, l.equals("skin reset") || l.equals("skin clear"))), l);

	private Skin() {}

	static void dangKy() {
		if (FabricLoader.getInstance().isModLoaded("skinrestorer")) LenhChoi.dang("skin", Skin::lenh);
	}

	/** Chữ gợi ý sau "/skin ". */
	static List<String> goiY() {
		return List.of("bo", "ely");
	}

	static void xoaNghi(UUID u) {
		LAN_CUOI.remove(u);
	}

	/** Lệnh của SkinRestorer ứng với các chữ người chơi gõ; null = gõ chưa đúng. Nhận cả cách gõ gốc của mod. */
	static String dich(String[] a) {
		if (a.length == 1 && (a[0].equals("bo") || a[0].equals("reset"))) return "skin reset";
		if (a.length == 1 && a[0].equals("clear")) return "skin clear";
		if (a.length == 1 && !KHONG_PHAI_TEN.contains(a[0]) && TEN.matcher(a[0]).matches()) return "skin set mojang " + a[0];
		if (a.length == 2 && a[0].equals("ely") && TEN.matcher(a[1]).matches()) return "skin set ely.by " + a[1];
		if (a.length == 3 && a[0].equals("set") && (a[1].equals("mojang") || a[1].equals("ely.by")) && TEN.matcher(a[2]).matches()) return "skin set " + a[1] + " " + a[2];
		return null;
	}

	/**
	 * CleanChat giấu mọi câu trả lời lệnh gốc, mà tải skin thì mất vài giây và có thể hỏng: nghe câu trả lời của SkinRestorer rồi nói lại bằng lời của server.
	 * Câu nào không nhận ra thì bỏ qua.
	 */
	private static CommandSource nghe(ServerPlayer p, boolean bo) {
		return new CommandSource() {
			@Override public void sendSystemMessage(Component c) {
				Loi t = traLoi(c, bo);
				if (t != null) bao(p, t.chu, t.mau);
			}
			@Override public boolean acceptsSuccess() { return true; }
			@Override public boolean acceptsFailure() { return true; }
			@Override public boolean shouldInformAdmins() { return false; }
		};
	}

	record Loi(String chu, ChatFormatting mau) {}

	/** Lời của server ứng với câu trả lời của SkinRestorer; null = không cần nói. */
	static Loi traLoi(Component c, boolean bo) {
		// lỗi được bọc thêm một lớp (sendFailure): tìm khoá ở cả các phần con
		if (!(c.getContents() instanceof TranslatableContents k)) return c.getSiblings().stream().map(x -> traLoi(x, bo)).filter(x -> x != null).findFirst().orElse(null);
		return switch (k.getKey()) {
			// mod chỉ tự lấy skin theo tên lúc vào, nên bỏ skin xong phải vào lại mới thấy như cũ
			case "skinrestorer.command.skin.ok" -> new Loi(bo ? "Đã bỏ skin đang mang. Thoát ra vào lại là về như cũ." : "Đã đổi skin. Mọi người đều thấy, vào lại vẫn còn.", ChatFormatting.GREEN);
			case "skinrestorer.command.skin.no_changes" -> new Loi(bo ? "Bạn đang không mang skin nào để bỏ." : "Bạn đang mang đúng skin này rồi.", ChatFormatting.GRAY);
			case "skinrestorer.command.skin.failed" -> new Loi("Không lấy được skin của tên này. Xem lại tên, hoặc đợi vài phút rồi thử lại.", ChatFormatting.RED);
			default -> null;
		};
	}

	private static void lenh(ServerPlayer p, String[] a) {
		if (!CongTac.bat("skin")) {
			bao(p, "Đổi skin đang tạm tắt.", ChatFormatting.GRAY);
			return;
		}
		String l = dich(a);
		if (l == null) {
			bao(p, "Gõ /skin <tên Minecraft> để mang skin của tên đó, /skin ely <tên> nếu dùng Ely.by, /skin bo để bỏ skin đang mang.", ChatFormatting.YELLOW);
			return;
		}
		long nay = System.currentTimeMillis(), con = LAN_CUOI.getOrDefault(p.getUUID(), 0L) + NGHI_MS - nay;
		if (con > 0) {
			bao(p, "Đợi " + (con + 999) / 1000 + " giây nữa rồi đổi tiếp nhé.", ChatFormatting.GRAY);
			return;
		}
		LAN_CUOI.put(p.getUUID(), nay);
		if (!l.equals("skin reset") && !l.equals("skin clear")) bao(p, "Đang tải skin…", ChatFormatting.GRAY);
		chay.accept(p, l);
	}

	private static void bao(ServerPlayer p, String t, ChatFormatting mau) {
		p.sendSystemMessage(DoKho.hien(t, mau));
	}
}
