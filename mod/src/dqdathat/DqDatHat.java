package dqdathat;

import com.mojang.brigadier.context.CommandContext;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.SoVung;
import dqchung.TreoMay;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Đất Biết Hát (công tắc "dathat"): gọi từ NenChung nên chạy cả server riêng lẫn chơi đơn. */
public final class DqDatHat {
	private static final String CHUA_BAT = "Đất Biết Hát đang tắt.";

	/** Khác null từ SERVER_STARTED tới lúc dừng. */
	static @Nullable MinecraftServer may;
	/** Số giây đồng hồ chạy mỗi nhịp giây; bài thử thay. */
	static int heSoThu = 1;
	/** Hệ đang chạy (đã thấy công tắc bật ở nhịp trước). */
	static boolean dangBat;

	private static int giayQua;
	/** Người vừa vào: ghi tên và soát thưởng ở nhịp sau (người giả nạp hồ sơ sau JOIN). */
	private static final Set<UUID> CHO_SOAT = new LinkedHashSet<>();

	private DqDatHat() {}

	/** Cho nút ở phím G: hệ bật, và người này đã có công hoặc kho của nhóm còn trống. */
	public static boolean coMan(ServerPlayer p) {
		if (may == null || !CongTac.bat("dathat") || SoHat.so.ngung) return false;
		SoHat.So s = SoHat.so;
		UUID u = p.getUUID();
		if (s.congCau.containsKey(u) || s.congViec.containsKey(u)) return true;
		return s.dem.isEmpty() && s.viec.values().stream().allMatch(n -> n == 0) && s.o.values().stream().allMatch(o -> o.soNot == 0);
	}

	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc(tepCauHinh());
			may = s;
		});
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> {
			if (may != null && CongTac.bat("dathat")) SoHat.luu();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (may == null) return;
			if (dangBat) tatHe();
			may = null;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SoHat.dong();
			CHO_SOAT.clear();
			dangBat = false;
			giayQua = 0;
		});
		ServerPlayerEvents.JOIN.register(p -> {
			if (may == null || !CongTac.bat("dathat")) return;
			if (SoHat.so.ngung && may.getPlayerList().isOp(p.nameAndId())) bao(p, "Sổ Đất Biết Hát đang hỏng, hệ đang ngưng. Xem log server.");
			CHO_SOAT.add(p.getUUID());
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			if (may == null || !CongTac.bat("dathat")) return;
			UUID u = p.getUUID();
			Tieng.huy(u);
			Nghe.huy(u);
			Dien.huy(u);
			HieuUng.roi(u);
			SoHat.luu();
		});
		ServerTickEvents.END_SERVER_TICK.register(DqDatHat::tick);

		Tieng.dangKy();
		VungDat.dangKy();
		Nghe.dangKy();
		Dien.dangKy();
		Ngam.dangKy();
		Thuong.dangKy();
		HieuUng.dangKy();
		Soan.dangKy();
		ManDatHat.dangKy();
		TuKiemHatNen.khoiDong();
		TuKiemHatPhap.khoiDong();
		TuKiemHatNghe.khoiDong();
		TuKiemHatDien.khoiDong();
		TuKiemHatHieu.khoiDong();
		TuKiemHat.khoiDong();

		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-dathat")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("xem").executes(DqDatHat::xem))
			.then(Commands.literal("o").then(Commands.argument("i", IntegerArgument.integer())
				.then(Commands.argument("j", IntegerArgument.integer()).executes(DqDatHat::xemO))))
			.then(Commands.literal("xoa").then(Commands.argument("i", IntegerArgument.integer())
				.then(Commands.argument("j", IntegerArgument.integer()).executes(DqDatHat::xoaO))))
			.then(Commands.literal("xoabai").then(Commands.argument("ten", StringArgument.word()).executes(DqDatHat::xoaBai)))));
	}

	static Path tepCauHinh() {
		return FabricLoader.getInstance().getConfigDir().resolve("dq-dathat.json");
	}

	/** Overworld, còn sống, không sáng tạo, khán giả, gục, treo máy. */
	static boolean duDieuKien(ServerPlayer p) {
		return p.level().dimension() == Level.OVERWORLD && p.isAlive() && !p.isCreative() && !p.isSpectator() && !Guc.dangGuc(p) && !TreoMay.dangTreo(p);
	}

	static void bao(ServerPlayer p, String chu) {
		p.sendSystemMessage(Component.literal(chu).withStyle(x -> x.withInsertion("qt:hien")));
	}

	private static void tick(MinecraftServer s) {
		if (may == null) return;
		if (!CongTac.bat("dathat")) {
			if (dangBat) tatHe();
			return;
		}
		try (var d = DemMs.do_("dathat")) {
			if (!dangBat) batHe(s);
			if (SoHat.so.ngung) return;
			for (UUID u : CHO_SOAT) {
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				if (p == null) continue;
				SoHat.so.ten.put(u, p.getGameProfile().name());
				Thuong.soat(p);
			}
			CHO_SOAT.clear();
			Tieng.tick();
			Dien.tick(s);
			Nghe.tick(s);
			if (s.getTickCount() % 20 == 0) nhipGiay(s);
		}
	}

	private static void nhipGiay(MinecraftServer s) {
		HieuUng.moiGiay(s);
		if (!s.getPlayerList().getPlayers().stream().allMatch(TreoMay::dangTreo)) SoHat.so.giay += heSoThu;
		for (giayQua += heSoThu; giayQua >= 60; giayQua -= 60) {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) Thuong.soat(p);
		}
	}

	private static void batHe(MinecraftServer s) {
		dangBat = true;
		SoHat.mo(s);
		HieuUng.khaiLai();
		// bật giữa lúc chơi: người đang online không có sự kiện vào, phải tự xếp hàng để tên vào sổ
		for (ServerPlayer p : s.getPlayerList().getPlayers()) CHO_SOAT.add(p.getUUID());
	}

	private static void tatHe() {
		dangBat = false;
		Tieng.xoaHet();
		Nghe.xoaHet();
		Dien.xoaHet();
		HieuUng.xoaHet();
		Soan.xoaHet();
		ManDatHat.xoaHet();
		SoVung.khai("dathat", List.of());
		SoHat.luu();
		CHO_SOAT.clear();
	}

	// ---------- Lệnh quản trị ----------
	private static int tra(CommandContext<CommandSourceStack> c, String chu) {
		c.getSource().sendSuccess(() -> Component.literal(chu), false);
		return 1;
	}

	/** Lý do không thao tác được trên sổ; null = được. Hệ tắt thì không mở sổ. */
	private static @Nullable String chan() {
		if (!CongTac.bat("dathat") || !dangBat) return CHUA_BAT;
		return SoHat.so.ngung ? "Sổ đang hỏng, xử lý tệp .hong trước." : null;
	}

	private static int xem(CommandContext<CommandSourceStack> c) {
		String loi = chan();
		if (loi != null) return tra(c, loi);
		SoHat.So s = SoHat.so;
		return tra(c, "Đất Biết Hát: " + s.o.size() + " ô, " + s.o.values().stream().mapToInt(o -> o.nho.size()).sum() + " ô nhớ, "
			+ s.dem.size() + " khúc đệm, việc " + s.viec + ", " + s.bai.values().stream().mapToInt(List::size).sum() + " bài.");
	}

	private static String khoaO(CommandContext<CommandSourceStack> c) {
		return IntegerArgument.getInteger(c, "i") + "," + IntegerArgument.getInteger(c, "j");
	}

	private static int xemO(CommandContext<CommandSourceStack> c) {
		String loi = chan();
		if (loi != null) return tra(c, loi);
		String k = khoaO(c);
		SoHat.O o = SoHat.so.o.get(k);
		if (o == null) return tra(c, "Ô " + k + " chưa có trong sổ.");
		return tra(c, "Ô " + k + ": " + o.ho + ", " + o.soNot + " nốt, ngấm " + o.ngam.keySet() + ", ô nhớ " + o.nho.keySet() + ".");
	}

	private static int xoaO(CommandContext<CommandSourceStack> c) {
		String loi = chan();
		if (loi != null) return tra(c, loi);
		String k = khoaO(c);
		SoHat.O o = SoHat.so.o.get(k);
		if (o == null) return tra(c, "Ô " + k + " chưa có trong sổ.");
		o.ngam.clear();
		o.nho.clear();
		Ngam.doiNho.run();
		SoHat.luu();
		return tra(c, "Đã gỡ ô nhớ và Ngấm của ô " + k + ".");
	}

	private static int xoaBai(CommandContext<CommandSourceStack> c) {
		String loi = chan();
		if (loi != null) return tra(c, loi);
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		UUID u = p != null ? p.getUUID() : SoHat.so.ten.entrySet().stream().filter(e -> e.getValue().equalsIgnoreCase(ten)).map(Map.Entry::getKey).findFirst().orElse(null);
		var ds = u == null ? null : SoHat.so.bai.remove(u);
		if (ds == null) return tra(c, ten + " không có bài nào.");
		SoHat.luu();
		return tra(c, "Đã xoá " + ds.size() + " bài của " + ten + ".");
	}
}
