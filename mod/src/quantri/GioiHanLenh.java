package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ContextChain;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqchung.CongTac;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Trần /fill, /setblock, /clone mỗi giây cho người có op. Chỉ soát lệnh do client gửi lên (mixin GioiHanLenhMixin), nên console, khối lệnh,
 * function, datapack và cổng quản trị không bị đụng. Công tắc "gioihanlenh", trần ở config/quantri-gioihanlenh.json. Chỉ chạy ở luồng chính.
 */
public final class GioiHanLenh {
	static final int LENH_MAC_DINH = 40;
	/** Trần chỉ là lưới an toàn: đủ cho công cụ dán đúng nhịp (20 lệnh/giây, mỗi lệnh 32.768 khối), dư chút cho lệch nhịp. */
	static final long KHOI_MAC_DINH = 700_000;
	static final String NHAC = "Bạn gõ lệnh xây nhanh quá, đợi một chút; cập nhật gói mod để công cụ dán chạy đúng nhịp.";
	private static final long GIAY = 1_000_000_000L;

	static int lenhMoiGiay = LENH_MAC_DINH;
	static long khoiMoiGiay = KHOI_MAC_DINH;

	/** Các lệnh đã cho chạy trong một giây gần nhất. */
	private static final class So {
		final ArrayDeque<long[]> da = new ArrayDeque<>(); // {lúc chạy, số khối}
		long khoi;
		long nhacLuc;
		boolean daNhac;
	}

	private static final Map<UUID, So> SO = new HashMap<>();

	private GioiHanLenh() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			SO.clear();
			doc(FabricLoader.getInstance().getConfigDir().resolve("quantri-gioihanlenh.json"));
		});
	}

	private static void doc(Path tep) {
		lenhMoiGiay = LENH_MAC_DINH;
		khoiMoiGiay = KHOI_MAC_DINH;
		if (!Files.exists(tep)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			if (o.has("lenhMoiGiay")) lenhMoiGiay = o.get("lenhMoiGiay").getAsInt();
			if (o.has("khoiMoiGiay")) khoiMoiGiay = o.get("khoiMoiGiay").getAsLong();
		} catch (Exception e) {
			Bridge.LOG.error("[GioiHanLenh] {} hong, dung tran mac dinh", tep, e);
			lenhMoiGiay = LENH_MAC_DINH;
			khoiMoiGiay = KHOI_MAC_DINH;
		}
	}

	static void xoa() {
		SO.clear();
	}

	/** true = lệnh vượt trần, đừng chạy. Người không op do {@link LenhNguoiChoi} lo. */
	public static boolean chan(ServerPlayer p, String lenh) {
		if (!CongTac.bat("gioihanlenh") || LenhNguoiChoi.biHan(p)) return false;
		if (!lenh.contains("fill") && !lenh.contains("setblock") && !lenh.contains("clone")) return false;
		long khoi = soKhoi(p, lenh);
		if (khoi < 0) return false;
		long bayGio = System.nanoTime();
		if (xet(p.getUUID(), khoi, bayGio)) return false;
		So so = SO.get(p.getUUID());
		if (!so.daNhac || bayGio - so.nhacLuc >= 2 * GIAY) {
			so.daNhac = true;
			so.nhacLuc = bayGio;
			p.sendSystemMessage(DoKho.hien(NHAC, ChatFormatting.RED));
		}
		return true;
	}

	/** true = còn trong trần thì ghi vào cửa sổ một giây của người này. Thời gian truyền vào để bộ tự kiểm giả được. */
	static boolean xet(UUID ai, long khoi, long bayGio) {
		So so = SO.computeIfAbsent(ai, k -> new So());
		while (!so.da.isEmpty() && bayGio - so.da.peekFirst()[0] >= GIAY) so.khoi -= so.da.pollFirst()[1];
		// cửa sổ trống thì luôn cho qua: một lệnh lớn hơn trần (gamerule nâng cao) không được bị từ chối mãi
		if (!so.da.isEmpty() && (so.da.size() >= lenhMoiGiay || so.khoi + khoi > khoiMoiGiay)) return false;
		so.da.addLast(new long[] {bayGio, khoi});
		so.khoi += khoi;
		return true;
	}

	/**
	 * Số khối lệnh này đụng tới; -1 = không phải lệnh xây. Lệnh gõ sai cũng -1: Minecraft tự báo lỗi.
	 * Đứng sau /execute (hay tiền tố khác) thì không biết gốc toạ độ và số lần chạy: /fill, /clone tính bằng trần khối một lệnh của game.
	 */
	private static long soKhoi(ServerPlayer p, String lenh) {
		CommandSourceStack nguon = p.createCommandSourceStack();
		ContextChain<CommandSourceStack> chuoi;
		try {
			chuoi = p.level().getServer().getCommands().parseBox().parse(lenh.startsWith("/") ? lenh.substring(1) : lenh, ParseContext.of(nguon)).unpack();
		} catch (CommandSyntaxException e) {
			return -1;
		}
		while (chuoi.nextStage() != null) chuoi = chuoi.nextStage();
		CommandContext<CommandSourceStack> c = chuoi.getTopContext();
		if (c.getNodes().isEmpty()) return -1;
		String ten = c.getNodes().get(0).getNode().getName();
		if (ten.equals("setblock")) return 1;
		if (!ten.equals("fill") && !ten.equals("clone")) return -1;
		String dong = lenh.startsWith("/") ? lenh.substring(1) : lenh;
		if (!dong.startsWith(ten + " ")) return p.level().getGameRules().get(GameRules.MAX_BLOCK_MODIFICATIONS);
		return ten.equals("fill") ? theTich(nguon, c, "from", "to") : theTich(nguon, c, "begin", "end");
	}

	private static long theTich(CommandSourceStack nguon, CommandContext<CommandSourceStack> c, String dau, String cuoi) {
		BlockPos x = c.getArgument(dau, Coordinates.class).getBlockPos(nguon), y = c.getArgument(cuoi, Coordinates.class).getBlockPos(nguon);
		long rong = Math.abs((long) x.getX() - y.getX()) + 1, cao = Math.abs((long) x.getY() - y.getY()) + 1, dai = Math.abs((long) x.getZ() - y.getZ()) + 1;
		// toạ độ bịa rất xa không được làm tràn số
		return (long) Math.min(1e15, (double) rong * cao * dai);
	}
}
