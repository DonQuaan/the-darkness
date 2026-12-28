package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.context.CommandContext;
import dqchung.CongTac;
import dqchung.Dia;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Sinh trước chunk Overworld theo hình xoắn ốc khi server vắng: lệnh dq15-sinhchunk, công tắc "sinhchunk", tiến độ ở world/quantri/sinhchunk.json.
 * Chunk xin bằng vé chỉ nạp, sinh xong thì gỡ. Chỉ chạy ở luồng chính.
 */
public final class SinhChunk {
	static final int BAN_KINH_TOI_DA = 320;
	private static final int CHO_TOI_DA = 8, MOI_NHIP = 2;
	private static final long NGAN_SACH = 5_000_000L;
	private static final float MSPT_CHAM = 45;

	/** Bộ tự kiểm thay cửa này để coi như có hoặc không có người. */
	static ToIntFunction<MinecraftServer> soNguoi = MinecraftServer::getPlayerCount;
	/** Bộ tự kiểm giữ nhịp chạy trong lúc kiểm. */
	static boolean giuThuc;

	private static MinecraftServer server;
	private static boolean chay;
	private static int x, z, r, tiep;
	/** Chỉ số xoắn ốc đang chờ sinh, theo thứ tự: mọi chỉ số trước phần tử đầu đã xong. */
	private static final ArrayDeque<Integer> CHO = new ArrayDeque<>();
	private static boolean giuVe;
	/** Số chunk xong và số nhịp đã sinh từ lúc mở server, để ước lượng phần còn lại. */
	private static long xong, nhip;
	private static int daGhi;
	private static int soLanLuu;

	private SinhChunk() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(SinhChunk::mo);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (tiep > 0 || chay) ghi();
			nha();
			chay = false;
			server = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(SinhChunk::moiNhip);
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("dq15-sinhchunk")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS))
			.then(Commands.literal("bat").then(Commands.argument("bankinh", IntegerArgument.integer(0, BAN_KINH_TOI_DA))
				.executes(c -> {
					BlockPos o = c.getSource().getServer().overworld().getRespawnData().pos();
					return batDau(c, o.getX(), o.getZ());
				})
				// x z nhận chuỗi rồi tự đọc số
				.then(Commands.argument("x", StringArgument.word())
					.then(Commands.argument("z", StringArgument.word()).executes(SinhChunk::batTai)))))
			.then(Commands.literal("dung").executes(c -> {
				nha();
				// chunk đang chờ chưa sinh xong: trả về hàng chưa làm, lần chạy tiếp xin lại
				tiep = da();
				CHO.clear();
				if (chay) luuTheGioi(c.getSource().getServer());
				chay = false;
				ghi();
				return bao(c, "Đã dừng sinh chunk ở " + da() + "/" + tong() + ".");
			}))
			.then(Commands.literal("xem").executes(c -> bao(c, moTa())))));
	}

	static Path tep(MinecraftServer s) {
		return s.getWorldPath(LevelResource.ROOT).resolve("quantri/sinhchunk.json");
	}

	static int da() {
		return tiep - CHO.size();
	}

	/** Số chunk đã xin vé mà chưa sinh xong, cho bộ tự kiểm. */
	static int dangCho() {
		return CHO.size();
	}

	static int tong() {
		return r < 0 ? 0 : (2 * r + 1) * (2 * r + 1);
	}

	static boolean dangChay() {
		return chay;
	}

	/** Đang cần server chạy nhịp dù không có ai. */
	public static boolean canThuc() {
		return giuThuc || chay && CongTac.bat("sinhchunk");
	}

	/** Lưu như lúc game tự lưu: xong phiên là server vắng ngủ ngay, không còn lượt tự lưu nào. */
	private static void luuTheGioi(MinecraftServer s) {
		soLanLuu++;
		s.saveEverything(true, false, false);
	}

	/** Số lần đã lưu khi kết thúc phiên sinh, cho bộ tự kiểm. */
	static int soLanLuu() {
		return soLanLuu;
	}

	/** Quên mọi tiến độ trong bộ nhớ (bộ tự kiểm dọn sau khi chạy). */
	static void quen() {
		nha();
		CHO.clear();
		chay = false;
		x = z = r = tiep = daGhi = 0;
		xong = nhip = 0;
	}

	private static void mo(MinecraftServer s) {
		server = s;
		CHO.clear();
		quen();
		Path t = tep(s);
		if (!Files.exists(t)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(t)).getAsJsonObject();
			x = o.get("x").getAsInt();
			z = o.get("z").getAsInt();
			r = Math.clamp(o.get("r").getAsInt(), 0, BAN_KINH_TOI_DA);
			tiep = daGhi = Math.clamp(o.get("da").getAsInt(), 0, tong());
			chay = o.get("chay").getAsBoolean();
		} catch (Exception e) {
			Bridge.LOG.error("[SinhChunk] {} hong, bo qua tien do cu", t, e);
			quen();
		}
	}

	private static void ghi() {
		if (server == null) return;
		JsonObject o = new JsonObject();
		o.addProperty("x", x);
		o.addProperty("z", z);
		o.addProperty("r", r);
		o.addProperty("da", da());
		o.addProperty("chay", chay);
		daGhi = da();
		Dia.viet(tep(server), o.toString());
	}

	private static int batTai(CommandContext<CommandSourceStack> c) {
		int khoiX, khoiZ;
		try {
			khoiX = Integer.parseInt(StringArgument.getString(c, "x"));
			khoiZ = Integer.parseInt(StringArgument.getString(c, "z"));
			if (Math.abs((long) khoiX) > 29_000_000 || Math.abs((long) khoiZ) > 29_000_000) throw new NumberFormatException();
		} catch (NumberFormatException e) {
			c.getSource().sendFailure(Component.literal("Cách dùng: dq15-sinhchunk bat <bán kính 0..320> [x z], x z là số nguyên trong khoảng 29 triệu."));
			return 0;
		}
		return batDau(c, khoiX, khoiZ);
	}

	private static int batDau(CommandContext<CommandSourceStack> c, int khoiX, int khoiZ) {
		if (!CongTac.bat("sinhchunk")) {
			c.getSource().sendFailure(Component.literal("Công tắc sinhchunk đang tắt: /congtac sinhchunk bat trước."));
			return 0;
		}
		quen();
		x = khoiX >> 4;
		z = khoiZ >> 4;
		r = IntegerArgument.getInteger(c, "bankinh");
		chay = true;
		ghi();
		Bridge.LOG.info("[SinhChunk] bat dau: tam chunk {} {}, ban kinh {}, {} chunk", x, z, r, tong());
		return bao(c, "Bắt đầu sinh " + tong() + " chunk. Có người chơi thì tạm dừng.");
	}

	private static String moTa() {
		if (tiep == 0 && !chay) return "Sinh chunk: đang dừng, chưa sinh gì" + (tong() > 1 ? " (0/" + tong() + ")." : ".");
		String viec = !chay ? "đang dừng"
			: !CongTac.bat("sinhchunk") ? "tạm dừng (công tắc tắt)"
			: soNguoi.applyAsInt(server) > 0 ? "tạm dừng (có người chơi)" : "đang chạy";
		long con = tong() - da();
		String uoc = con <= 0 ? "xong" : xong <= 0 ? "chưa ước được" : "khoảng " + Math.max(1, con * nhip / xong / 20 / 60) + " phút chạy";
		return "Sinh chunk: " + viec + ", " + da() + "/" + tong() + ", còn lại " + uoc + ".";
	}

	private static int bao(CommandContext<CommandSourceStack> c, String t) {
		c.getSource().sendSuccess(() -> Component.literal(t), false);
		return 1;
	}

	/** Chunk thứ i của đường xoắn ốc quanh tâm: vòng k gồm 8k chunk, bốn cạnh dài 2k. */
	static ChunkPos oXoan(int i) {
		if (i == 0) return new ChunkPos(x, z);
		int k = (int) Math.ceil((Math.sqrt(i + 1.0) - 1) / 2);
		int t = i - (2 * k - 1) * (2 * k - 1), u = t % (2 * k);
		return switch (t / (2 * k)) {
			case 0 -> new ChunkPos(x + k, z - k + 1 + u);
			case 1 -> new ChunkPos(x + k - 1 - u, z + k);
			case 2 -> new ChunkPos(x - k, z + k - 1 - u);
			default -> new ChunkPos(x - k + 1 + u, z - k);
		};
	}

	/** Gỡ vé của các chunk đang chờ; chúng vẫn nằm trong hàng để xin lại khi chạy tiếp. */
	private static void nha() {
		if (giuVe && server != null) {
			ServerChunkCache kho = server.overworld().getChunkSource();
			for (int i : CHO) kho.removeTicketWithRadius(TicketType.PLAYER_SPAWN, oXoan(i), 0);
		}
		giuVe = false;
	}

	private static void moiNhip(MinecraftServer s) {
		if (!chay) {
			CHO.clear();
			return;
		}
		if (!CongTac.bat("sinhchunk") || soNguoi.applyAsInt(s) > 0) {
			if (giuVe) {
				nha();
				ghi();
			}
			return;
		}
		long dau = System.nanoTime();
		nhip++;
		ServerChunkCache kho = s.overworld().getChunkSource();
		while (!CHO.isEmpty()) {
			ChunkPos o = oXoan(CHO.peekFirst());
			if (kho.getChunkNow(o.x(), o.z()) == null) break;
			kho.removeTicketWithRadius(TicketType.PLAYER_SPAWN, o, 0);
			CHO.pollFirst();
			xong++;
		}
		// vé tự hết hạn sau 20 nhịp nên nhịp nào cũng xin lại cho các chunk còn chờ
		for (int i : CHO) kho.addTicketWithRadius(TicketType.PLAYER_SPAWN, oXoan(i), 0);
		if (s.getCurrentSmoothedTickTime() <= MSPT_CHAM) {
			for (int n = 0; n < MOI_NHIP && CHO.size() < CHO_TOI_DA && tiep < tong() && System.nanoTime() - dau < NGAN_SACH; n++) {
				kho.addTicketWithRadius(TicketType.PLAYER_SPAWN, oXoan(tiep), 0);
				CHO.addLast(tiep++);
			}
		}
		giuVe = !CHO.isEmpty();
		if (CHO.isEmpty() && tiep >= tong()) {
			luuTheGioi(s);
			chay = false;
			ghi();
			Bridge.LOG.info("[SinhChunk] xong {} chunk", tong());
		} else if (da() != daGhi && s.getTickCount() % 100 == 0) ghi();
	}
}
