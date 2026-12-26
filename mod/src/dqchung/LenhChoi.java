package dqchung;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lệnh cho mọi người chơi, không cần op: "viec", "nha", "dq quaylai"... Hàm tự kiểm quyền và điều kiện mỗi lần chạy,
 * vì ai cũng gõ tay được, kể cả lệnh chỉ định dùng cho chữ bấm được.
 */
public final class LenhChoi {
	private static final Map<String, BiConsumer<ServerPlayer, String[]>> SO = new ConcurrentSkipListMap<>();

	/** Lệnh chỉ mở khi điều kiện đúng (công tắc của hệ); tắt thì coi như không có lệnh. */
	private static final Map<String, BooleanSupplier> KHI = new ConcurrentSkipListMap<>();

	private LenhChoi() {}

	/** Đăng ký "ten" hoặc "dq ten"; gọi trong onInitializeServer (muộn hơn thì không vào được cây lệnh). */
	public static void dang(String ten, BiConsumer<ServerPlayer, String[]> ham) {
		if (SO.putIfAbsent(ten, ham) != null) throw new IllegalStateException("lenh dang ky hai lan: " + ten);
	}

	public static void dang(String ten, BiConsumer<ServerPlayer, String[]> ham, BooleanSupplier khi) {
		dang(ten, ham);
		KHI.put(ten, khi);
	}

	private static boolean mo(String khoa) {
		BooleanSupplier khi = KHI.get(khoa);
		return khi == null || khi.getAsBoolean();
	}

	/** Lệnh này (có hoặc không có "/") có trong bảng không. */
	public static boolean co(String lenh) {
		return tim(tach(lenh)) != null;
	}

	/** Chạy nếu lệnh có trong bảng; true = đã nhận, bên gọi không xử lý nữa. */
	public static boolean chay(ServerPlayer p, String lenh) {
		String[] tu = tach(lenh);
		String khoa = tim(tu);
		if (khoa == null) return false;
		if (Guc.dangGuc(p)) { // nút của màn hình và lệnh op gõ không qua cửa lệnh của quantri nên phải hỏi lại ở đây
			p.sendSystemMessage(DqChung.hien(Guc.CHUA_DUNG, ChatFormatting.RED));
			return true;
		}
		try {
			SO.get(khoa).accept(p, Arrays.copyOfRange(tu, khoa.indexOf(' ') < 0 ? 1 : 2, tu.length));
		} catch (RuntimeException e) {
			DqChung.LOG.error("[LenhChoi] loi khi chay {}", lenh, e);
			p.sendSystemMessage(DqChung.hien("Lệnh bị lỗi, thử lại sau nhé.", ChatFormatting.RED));
		}
		return true;
	}

	/** Tên lệnh cho người thường thấy trong gợi ý (các lệnh "dq ..." chỉ để bấm chữ nên không gợi ý). */
	public static List<String> goiY() {
		return SO.keySet().stream().filter(LenhChoi::mo).map(k -> k.split(" ")[0]).filter(k -> !k.equals("dq")).distinct().toList();
	}

	private static String[] tach(String lenh) {
		String s = lenh.startsWith("/") ? lenh.substring(1) : lenh;
		return s.isBlank() ? new String[0] : s.strip().split("\\s+");
	}

	private static String tim(String[] tu) {
		if (tu.length >= 2 && SO.containsKey(tu[0] + " " + tu[1]) && mo(tu[0] + " " + tu[1])) return tu[0] + " " + tu[1];
		return tu.length >= 1 && SO.containsKey(tu[0]) && mo(tu[0]) ? tu[0] : null;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		for (String goc : SO.keySet().stream().map(k -> k.split(" ")[0]).distinct().toList()) {
			// không gắn requires theo công tắc: 26.4.1 chỉ nhận kiểu kiểm quyền có sẵn, hàm tự viết làm server không khởi động;
			// lệnh của hệ đang tắt vẫn có trong cây lệnh nhưng trả lời "Không có lệnh này."
			d.register(Commands.literal(goc).executes(c -> quaBrigadier(c, goc))
				.then(Commands.argument("them", StringArgument.greedyString()).executes(c -> quaBrigadier(c, goc + " " + StringArgument.getString(c, "them")))));
		}
	}

	private static int quaBrigadier(CommandContext<CommandSourceStack> c, String lenh) throws CommandSyntaxException {
		if (chay(c.getSource().getPlayerOrException(), lenh)) return 1;
		c.getSource().sendFailure(DqChung.hien("Không có lệnh này.", ChatFormatting.RED));
		return 0;
	}
}
