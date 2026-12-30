package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import dqchung.NgayChoi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;

/** Độ khó tăng dần: cứ 4 đến 6 ngày trong game (đồng hồ Overworld) thêm 1 bậc, tối đa 10. Độ dài từng bậc tính từ seed thế giới nên không cần lưu. Mốc lưu ở world/quantri/dokho.json.
 * Công tắc "g8": mỗi người chỉ chịu bậc ứng với số ngày game chính họ có mặt (dqchung.NgayChoi), không quá bậc thế giới. */
final class DoKho {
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
	private static long seed;
	/** Bộ tự kiểm ép mọi người cùng một bậc; -1 là tính thật. */
	private static int ep = -1;
	/** Bậc riêng đã báo cho từng người, chỉ giữ trong lúc server chạy. */
	private static final Map<UUID, Integer> DA_BAO = new HashMap<>();

	private DoKho() {}

	static int bac() {
		return bac;
	}

	/** Chỉ cho bộ tự kiểm; giây sau moiGiay() tính lại. Ép cả bậc riêng, để các bài thử cũ với người giả vẫn đúng. */
	static void epBac(int b) {
		bac = b;
		ep = b;
	}

	/** Chỉ cho bộ tự kiểm: ép bậc thế giới, bậc riêng vẫn tính theo ngày của từng người. */
	static void epBacTheGioi(int b) {
		bac = b;
		ep = -1;
	}

	/** Bậc áp cho người này: số nhỏ hơn giữa bậc thế giới và bậc ứng với số ngày họ có mặt. */
	static int bacCua(Player p) {
		if (ep >= 0) return ep;
		if (dq2nen.Bat.co("uyhiep")) return 0; // Uy Hiếp thay bậc khó cũ, không cộng chồng
		return CongTac.bat("g8") ? bacRieng(bac, NgayChoi.cua(p.getUUID()), seed) : bac;
	}

	static int bacRieng(int bacTheGioi, long ngayCoMat, long seed) {
		return Math.min(bacTheGioi, tinhBac(ngayCoMat, 0, seed));
	}

	/** Còn ít nhất mấy ngày game thì bậc riêng lên tiếp: cả thế giới lẫn số ngày có mặt đều phải đủ. */
	static long conLaiRieng(long ngayTheGioi, long ngayCoMat, long seed) {
		int b = Math.min(tinhBac(ngayTheGioi, 0, seed), tinhBac(ngayCoMat, 0, seed));
		return b >= BAC_TOI_DA ? 0 : ngayLen(seed, b + 1) - Math.max(0, Math.min(ngayTheGioi, ngayCoMat));
	}

	/** Số ngày để từ bậc i lên bậc i + 1: 4, 5 hoặc 6, cố định theo seed thế giới (trộn SplitMix64). */
	static int soNgay(long seed, int i) {
		long x = seed + (i + 1) * 0x9E3779B97F4A7C15L;
		x = (x ^ x >>> 30) * 0xBF58476D1CE4E5B9L;
		x = (x ^ x >>> 27) * 0x94D049BB133111EBL;
		return 4 + (int) Math.floorMod(x ^ x >>> 31, 3L);
	}

	/** Số ngày tính từ mốc thì đạt bậc b. */
	static long ngayLen(long seed, int b) {
		long n = 0;
		for (int i = 0; i < b; i++) n += soNgay(seed, i);
		return n;
	}

	static int tinhBac(long ngay, long moc, long seed) {
		int b = 0;
		while (b < BAC_TOI_DA && ngay - moc >= ngayLen(seed, b + 1)) b++;
		return b;
	}

	/** Còn mấy ngày nữa lên bậc (0 khi đã cao nhất). */
	static long conLai(long ngay, long moc, long seed) {
		int b = tinhBac(ngay, moc, seed);
		return b >= BAC_TOI_DA ? 0 : ngayLen(seed, b + 1) - Math.max(0, ngay - moc);
	}

	private static long homNay(MinecraftServer s) {
		return Math.floorDiv(s.overworld().getOverworldClockTime(), 24000L);
	}

	static void mo(MinecraftServer s) {
		file = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dokho.json");
		seed = s.overworld().getSeed();
		moc = homNay(s);
		daBao = 0;
		DA_BAO.clear();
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
		bac = tinhBac(homNay(s), moc, seed);
		TuiNhapHoi.mo(s);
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
		ep = -1;
		bac = tinhBac(homNay(s), moc, seed);
		baoRieng(s.getPlayerList().getPlayers());
		TuiNhapHoi.moiGiay(s);
		if (bac == daBao) return;
		if (bac > daBao && !CongTac.bat("g8") && !dq2nen.Bat.co("uyhiep")) { // có g8 thì mỗi người được báo theo bậc của mình
			s.getPlayerList().broadcastSystemMessage(hien("☠ Độ khó lên bậc " + bac + "/" + BAC_TOI_DA + ". " + LOI[bac - 1], ChatFormatting.GOLD), false);
		}
		daBao = bac;
		luu();
	}

	/** Báo cho từng người khi bậc của chính họ tăng; lần đầu thấy ai thì chỉ ghi nhớ. */
	static void baoRieng(Collection<ServerPlayer> ds) {
		if (!CongTac.bat("g8") || dq2nen.Bat.co("uyhiep")) { // Uy Hiếp bật thì bậc riêng là 0; quên đi để lúc tắt không báo lên bậc giả
			DA_BAO.clear();
			return;
		}
		for (ServerPlayer p : ds) {
			int b = bacCua(p);
			Integer cu = DA_BAO.put(p.getUUID(), b);
			if (cu != null && b > cu) p.sendSystemMessage(hien("☠ Độ khó của bạn lên bậc " + b + "/" + BAC_TOI_DA + ". " + LOI[b - 1], ChatFormatting.GOLD));
		}
	}

	/** Có dấu CleanChat.SHOW để được hiện trong khung chat. */
	static Component hien(String t, ChatFormatting mau) {
		return Component.literal(t).withStyle(x -> x.withColor(mau).withInsertion(CleanChat.SHOW));
	}

	private static String tinhHinh(MinecraftServer s) {
		if (dq2nen.Bat.co("uyhiep")) return "Độ khó đang tính theo Uy Hiếp: quái mạnh theo sức của từng người, không theo bậc ngày. Xem Uy Hiếp của bạn trong Sổ Thắp Đêm.";
		long ngay = Math.max(0, homNay(s) - moc);
		return (CongTac.bat("g8") ? "Bậc thế giới " : "Độ khó: bậc ") + bac + "/" + BAC_TOI_DA + ", ngày thứ " + (ngay + 1) + " kể từ mốc. "
			+ (bac < BAC_TOI_DA ? "Còn " + conLai(homNay(s), moc, seed) + " ngày nữa lên bậc. " : "Đã là bậc cao nhất. ")
			+ manhThem(bac);
	}

	/** Phần quái mạnh thêm ở một bậc, câu dùng chung. */
	private static String manhThem(int b) {
		return "Quái đánh bạn đau thêm " + 4 * b + " %, bạn đánh quái yếu đi " + GiapHenXui.so(2.5 * b).substring(1) + " % (trừ quái từ lồng sinh quái).";
	}

	/** Độ khó của chính người này, cho /dokho. */
	static String dongCuaToi(ServerPlayer p) {
		if (!CongTac.bat("g8") || dq2nen.Bat.co("uyhiep")) return tinhHinh(p.level().getServer());
		int b = bacCua(p);
		long nay = Math.max(0, homNay(p.level().getServer()) - moc);
		int coMat = NgayChoi.cua(p.getUUID());
		return "Độ khó của bạn: bậc " + b + "/" + BAC_TOI_DA + " (bậc thế giới: " + bac + "). Bạn đã có mặt " + coMat + " ngày game. "
			+ (b < BAC_TOI_DA ? "Còn ít nhất " + conLaiRieng(nay, coMat, seed) + " ngày nữa bạn lên bậc. " : "Đã là bậc cao nhất. ")
			+ manhThem(b);
	}

	/** /dokho datlai không kèm số: cho chủ server xem trước khi quyết. */
	static String deNghi(long homNay, long moc, long seed, long tickNhieuNhat) {
		long gio10 = tickNhieuNhat / 7200; // phần mười giờ
		return "Ngày game hôm nay: " + homNay + ". Đang là ngày thứ " + (Math.max(0, homNay - moc) + 1) + " kể từ mốc, bậc "
			+ tinhBac(homNay, moc, seed) + "/" + BAC_TOI_DA + ". Người chơi lâu nhất: " + gio10 / 10 + "," + gio10 % 10 + " giờ. Đề nghị: /dokho datlai "
			+ tickNhieuNhat * 3 / 72_000;
	}

	/** Giờ chơi (tick) của người chơi lâu nhất, kể cả người đang offline. Lệnh chủ server hiếm khi chạy nên đọc đĩa tại chỗ. */
	private static long tickNhieuNhat(MinecraftServer s) {
		long max = 0;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) max = Math.max(max, p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)));
		Path thuMuc = s.getWorldPath(LevelResource.PLAYER_STATS_DIR);
		if (!Files.isDirectory(thuMuc)) return max;
		try (Stream<Path> ds = Files.list(thuMuc)) {
			for (Path f : ds.filter(x -> x.toString().endsWith(".json")).toList()) {
				try {
					max = Math.max(max, JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonObject("stats")
						.getAsJsonObject("minecraft:custom").get("minecraft:play_time").getAsLong());
				} catch (Exception e) {
					Bridge.LOG.warn("[DoKho] bo qua thong ke {}: {}", f.getFileName(), e.toString());
				}
			}
		} catch (IOException e) {
			Bridge.LOG.warn("[DoKho] khong doc duoc {}", thuMuc);
		}
		return max;
	}

	/** Đặt mốc để hôm nay là "n ngày kể từ mốc". Mốc cũ được ghi ra log và dokho.json.truoc để đổi về. */
	static int datLai(MinecraftServer s, long n) {
		try {
			if (Files.exists(file)) Files.copy(file, file.resolveSibling("dokho.json.truoc"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Bridge.LOG.error("[DoKho] khong sao luu duoc {}", file, e);
			return -1; // không giữ được số cũ thì không đổi
		}
		long cu = moc;
		moc = homNay(s) - n;
		bac = tinhBac(homNay(s), moc, seed);
		daBao = bac; // đặt lại không phải là "lên bậc"
		luu();
		Bridge.LOG.info("[DoKho] datlai: moc {} -> {}, bac {}", cu, moc, bac);
		return bac;
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("dokho")
			.executes(c -> {
				ServerPlayer p = c.getSource().getPlayer();
				String t = p != null ? dongCuaToi(p) : tinhHinh(c.getSource().getServer());
				c.getSource().sendSuccess(() -> hien(t, ChatFormatting.YELLOW), false);
				return bac;
			})
			.then(Commands.literal("datlai").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				MinecraftServer s = c.getSource().getServer();
				if (CongTac.bat("g7")) { // chỉ cho xem, đặt lại phải kèm số ngày
					String t = deNghi(homNay(s), moc, seed, tickNhieuNhat(s));
					c.getSource().sendSuccess(() -> hien(t, ChatFormatting.YELLOW), false);
					return 1;
				}
				if (datLai(s, 0) < 0) return 0;
				c.getSource().sendSuccess(() -> hien("Đã đặt mốc độ khó về hôm nay (bậc 0).", ChatFormatting.YELLOW), true);
				return 1;
			}).then(Commands.argument("ngay", IntegerArgument.integer(0, 100_000)).executes(c -> {
				if (!CongTac.bat("g7")) {
					c.getSource().sendFailure(hien("Mục g7 đang tắt. Bật bằng /congtac g7 bat.", ChatFormatting.RED));
					return 0;
				}
				int n = IntegerArgument.getInteger(c, "ngay");
				int b = datLai(c.getSource().getServer(), n);
				if (b < 0) {
					c.getSource().sendFailure(hien("Không sao lưu được mốc cũ nên chưa đổi gì.", ChatFormatting.RED));
					return 0;
				}
				c.getSource().sendSuccess(() -> hien("Đã đặt: hôm nay là " + n + " ngày kể từ mốc, bậc " + b + "/" + BAC_TOI_DA + ".", ChatFormatting.YELLOW), true);
				return 1;
			}))));
	}
}
