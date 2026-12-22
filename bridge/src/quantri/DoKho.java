package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Độ khó tăng dần: cứ 7 ngày trong game (đồng hồ Overworld) thêm 1 bậc, tối đa 10. Mốc lưu ở world/quantri/dokho.json. */
final class DoKho {
	private static final int NGAY_MOI_BAC = 7;
	private static final int BAC_TOI_DA = 10;
	private static final String[] LOI = {
		"Lũ quái vừa ăn sáng đủ chất, hôm nay đánh đau hơn đấy!",
		"Bầy xác sống mới đăng ký phòng gym.",
		"Bọn xương đã học xong khoá bắn cung nâng cao.",
		"Creeper dạo này tập thiền, nổ có tâm hơn.",
		"Nhện đổi thực đơn, giờ thích ăn người chơi.",
		"Quái vật họp tổng kết: chỉ tiêu tăng, bạn là chỉ tiêu.",
		"Phù thuỷ đổi công thức, thuốc đắng hơn hẳn.",
		"Đêm nay quái tăng ca, nhớ mang khiên.",
		"Enderman bảo: nhìn đi, thử xem.",
		"Bậc cuối rồi! Quái hết bài, tới lượt bạn trổ tài."
	};

	private static Path file;
	private static long moc;
	private static int daBao;
	private static int bac;

	private DoKho() {}

	static int bac() {
		return bac;
	}

	/** Chỉ cho bộ tự kiểm; giây sau moiGiay() tính lại. */
	static void epBac(int b) {
		bac = b;
	}

	static int tinhBac(long ngay, long moc) {
		return (int) Math.clamp((ngay - moc) / NGAY_MOI_BAC, 0, BAC_TOI_DA);
	}

	private static long homNay(MinecraftServer s) {
		return Math.floorDiv(s.overworld().getOverworldClockTime(), 24000L);
	}

	static void mo(MinecraftServer s) {
		file = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dokho.json");
		moc = homNay(s);
		daBao = 0;
		if (Files.exists(file)) {
			try {
				JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				moc = o.get("moc").getAsLong();
				daBao = o.get("bac").getAsInt();
			} catch (Exception e) {
				Bridge.LOG.error("[DoKho] {} hong, dat moc ve hom nay", file, e);
				luu();
			}
		} else {
			luu();
		}
		bac = tinhBac(homNay(s), moc);
	}

	private static void luu() {
		JsonObject o = new JsonObject();
		o.addProperty("moc", moc);
		o.addProperty("bac", daBao);
		try {
			Files.createDirectories(file.getParent());
			Path tam = file.resolveSibling("dokho.json.tmp");
			Files.writeString(tam, o.toString());
			Files.move(tam, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Bridge.LOG.error("[DoKho] khong luu duoc {}", file, e);
		}
	}

	static void moiGiay(MinecraftServer s) {
		bac = tinhBac(homNay(s), moc);
		if (bac == daBao) return;
		if (bac > daBao) {
			s.getPlayerList().broadcastSystemMessage(hien("☠ Độ khó lên bậc " + bac + "/" + BAC_TOI_DA + ". " + LOI[bac - 1], ChatFormatting.GOLD), false);
		}
		daBao = bac;
		luu();
	}

	/** Có dấu CleanChat.SHOW để được hiện trong khung chat. */
	static Component hien(String t, ChatFormatting mau) {
		return Component.literal(t).withStyle(x -> x.withColor(mau).withInsertion(CleanChat.SHOW));
	}

	private static String tinhHinh(MinecraftServer s) {
		long ngay = Math.max(0, homNay(s) - moc);
		return "Độ khó: bậc " + bac + "/" + BAC_TOI_DA + ", ngày thứ " + (ngay + 1) + " kể từ mốc. "
			+ (bac < BAC_TOI_DA ? "Còn " + (NGAY_MOI_BAC * (bac + 1) - ngay) + " ngày nữa lên bậc. " : "Đã là bậc cao nhất. ")
			+ "Quái đánh bạn đau thêm " + 4 * bac + " %, bạn đánh quái yếu đi " + GiapHenXui.so(2.5 * bac).substring(1) + " % (trừ quái từ lồng sinh quái).";
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("dokho")
			.executes(c -> {
				String t = tinhHinh(c.getSource().getServer());
				c.getSource().sendSuccess(() -> hien(t, ChatFormatting.YELLOW), false);
				return bac;
			})
			.then(Commands.literal("datlai").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				moc = homNay(c.getSource().getServer());
				bac = 0;
				daBao = 0;
				luu();
				c.getSource().sendSuccess(() -> hien("Đã đặt mốc độ khó về hôm nay (bậc 0).", ChatFormatting.YELLOW), true);
				return 1;
			})));
	}
}
