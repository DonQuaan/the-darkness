package dq2nen;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;

/** Lệnh quản trị của 2.0: /dq20 &lt;nhánh&gt; [thêm...]. Lệnh cho người chơi thì dùng dqchung.LenhChoi.dang. */
public final class Lenh2 {
	private static final Map<String, BiConsumer<CommandSourceStack, String[]>> NHANH = new TreeMap<>();

	private Lenh2() {}

	/** Gọi trong Goi2.dangKy(). */
	public static void dang(String nhanh, BiConsumer<CommandSourceStack, String[]> ham) {
		if (NHANH.putIfAbsent(nhanh, ham) != null) throw new IllegalStateException("nhanh lenh dq20 dang ky hai lan: " + nhanh);
	}

	static void dangKy() {
		dang("tinhtrang", (n, a) -> {
			tra(n, Khoi2.HONG.isEmpty() ? "Mọi hệ mở được." : "Hỏng: " + Khoi2.HONG);
			for (String l : Kho2.cacLoai()) tra(n, l + ": " + Kho2.tatCa(l).size());
			tra(n, "Cơ chế tự ngắt vì lỗi: " + KhungCoChe.daNgat());
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			var goc = Commands.literal("dq20").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
			NHANH.forEach((ten, ham) -> goc.then(Commands.literal(ten).executes(c -> chay(ham, c.getSource(), new String[0]))
				.then(Commands.argument("them", StringArgument.greedyString()).executes(c -> chay(ham, c.getSource(), StringArgument.getString(c, "them").strip().split("\\s+"))))));
			d.register(goc);
		});
	}

	private static int chay(BiConsumer<CommandSourceStack, String[]> ham, CommandSourceStack n, String[] a) {
		ham.accept(n, a);
		return 1;
	}

	public static void tra(CommandSourceStack n, String chu) {
		n.sendSuccess(() -> Chu.hien(chu, ChatFormatting.GRAY), false);
	}
}
