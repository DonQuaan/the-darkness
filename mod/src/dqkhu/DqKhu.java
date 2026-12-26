package dqkhu;

import dqchung.CongTac;
import dqchung.DemMs;
import dqquai.XepHang;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.slf4j.LoggerFactory;

/** Màn Đêm (công tắc "khu"): gọi từ NenChung nên chạy cả server riêng lẫn chơi đơn. */
public final class DqKhu {
	/** Từ SERVER_STARTED tới lúc dừng; trước đó công tắc chưa đọc nên không được hỏi. */
	private static boolean dangChay;

	/** Số ngày bù của quái sinh tự nhiên theo ô; gắn vào XepHang.bu khi khu.quai bật. */
	private static final ToIntFunction<Entity> BU = DqKhu::bu;
	private static ToIntFunction<Entity> buCu;

	private DqKhu() {}

	/** Cho nút ở phím G. */
	public static boolean coMan() {
		return CongTac.bat("khu");
	}

	public static void dangKy() {
		BanCo.dangKy();
		Re.dangKy();
		TranKhu.dangKy();
		GopHang.dangKy();
		Tinh.dangKy();
		HaiDang.dangKy();
		Den.dangKy();
		ManKhu.dangKy();
		TuKiemNen.khoiDong();

		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc(tepCauHinh());
			BanCo.mo(s);
			dangChay = true;
		});
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> {
			if (dangChay) BanCo.luu();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			TranKhu.huyHet();
			BanCo.luu();
			dangChay = false;
			quai();
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			if (dangChay) BanCo.luuKhiThoat(p.level().getServer());
		});
		ServerTickEvents.END_SERVER_TICK.register(DqKhu::tick);
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-khu")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("xem").executes(c -> tra(c.getSource(), xem())))
			.then(Commands.literal("tam").then(Commands.argument("x", IntegerArgument.integer(-29_000_000, 29_000_000))
				.then(Commands.argument("z", IntegerArgument.integer(-29_000_000, 29_000_000))
					.executes(c -> tra(c.getSource(), tam(IntegerArgument.getInteger(c, "x"), IntegerArgument.getInteger(c, "z")))))))
			.then(Commands.literal("khoitao").then(Commands.literal("xacnhan").executes(c -> tra(c.getSource(), khoiTaoLai()))))));
	}

	private static int tra(CommandSourceStack s, String t) {
		s.sendSuccess(() -> Component.literal(t), false);
		return 1;
	}

	private static String xem() {
		BanCo.So so = BanCo.so;
		List<String> moDuoc = new ArrayList<>();
		for (BanCo.O o : so.o.keySet()) if (BanCo.moDuoc(o)) moDuoc.add(o.i() + "," + o.j());
		long sang = so.o.values().stream().filter(os -> !os.sang.isEmpty()).count();
		TranKhu.Tran t = TranKhu.dang;
		return "khu: " + chu(CongTac.bat("khu")) + ", khu.quai: " + chu(CongTac.bat("khu.quai")) + ", khu.phuc: " + chu(CongTac.bat("khu.phuc"))
			+ (so.ngung ? "\nSổ đang hỏng, hệ ngưng." : "")
			+ "\nTâm: " + (so.coTam ? so.tx + " " + so.tz : "chưa đặt") + (so.daKhoiTao ? "" : " (bàn cờ chưa khởi tạo)")
			+ "\nÔ sáng: " + sang + "/" + so.o.size() + ", mở được: " + (moDuoc.isEmpty() ? "không có" : String.join(" ", moDuoc))
			+ "\nTrận: " + (t == null ? "không có" : (t.thu ? "Thủ Khu" : "Chiến") + " ở ô " + t.o.i() + "," + t.o.j())
			+ "\nNợ: " + so.no.size() + " người, " + so.no.values().stream().mapToLong(Long::longValue).sum() + " Tàn Tinh";
	}

	private static String tam(int x, int z) {
		if (BanCo.so.ngung) return "Sổ đang hỏng, xử lý tệp .hong trước.";
		if (BanCo.so.daKhoiTao) return "Bàn cờ đã khởi tạo. Muốn đổi tâm: tắt khu, chạy dq15-khu khoitao xacnhan, đặt tâm rồi bật lại.";
		BanCo.datTam(x, z);
		BanCo.luu();
		return "Đã đặt tâm " + x + " " + z + ".";
	}

	/** Cất bàn cờ cũ sang tệp .cu-<lúc>, giữ tâm và nợ; khu đang bật thì nhịp sau khởi tạo lại. */
	private static String khoiTaoLai() {
		if (BanCo.tep == null || BanCo.so.ngung) return "Sổ đang hỏng hoặc chưa mở, không khởi tạo lại được.";
		if (!BanCo.so.daKhoiTao) return "Bàn cờ chưa khởi tạo.";
		Path cu = BanCo.tep.resolveSibling(BanCo.tep.getFileName() + ".cu-" + System.currentTimeMillis());
		try {
			Files.createDirectories(cu.getParent());
			Files.writeString(cu, BanCo.ghi().toString());
		} catch (IOException e) {
			LoggerFactory.getLogger("dqkhu").error("[Khu] khong cat duoc ban co cu vao {}", cu, e);
			return "Không cất được bàn cờ cũ, giữ nguyên.";
		}
		TranKhu.huyHet();
		TranKhu.CHO.clear();
		Tinh.xoaHet();
		Re.goHet();
		HaiDang.goHet();
		BanCo.So moi = new BanCo.So();
		moi.coTam = BanCo.so.coTam;
		moi.tx = BanCo.so.tx;
		moi.tz = BanCo.so.tz;
		moi.no.putAll(BanCo.so.no);
		BanCo.so = moi;
		BanCo.luu();
		return "Đã cất bàn cờ cũ vào " + cu.getFileName() + "; bàn cờ mới sẽ khởi tạo khi khu bật.";
	}

	/** Quái sinh trong ô chìm cộng ngày theo vành, chỗ khác cộng 0. */
	private static int bu(Entity e) {
		if (e.level().dimension() != Level.OVERWORLD) return 0;
		BanCo.O o = BanCo.oCua(e.blockPosition().getX(), e.blockPosition().getZ());
		BanCo.OSo os = o == null ? null : BanCo.oSo(o);
		return os == null || !os.sang.isEmpty() ? 0 : CauHinh.buNgay[Math.clamp(os.sau, 1, 2) - 1];
	}

	private static void quai() {
		boolean bat = dangChay && CongTac.bat("khu.quai");
		if (bat && XepHang.bu != BU) {
			buCu = XepHang.bu;
			XepHang.bu = BU;
		} else if (!bat && XepHang.bu == BU) {
			XepHang.bu = buCu;
		}
	}

	static java.nio.file.Path tepCauHinh() {
		return FabricLoader.getInstance().getConfigDir().resolve("dq-khu.json");
	}

	private static String chu(boolean bat) {
		return bat ? "bật" : "tắt";
	}

	private static void tick(MinecraftServer s) {
		if (!dangChay || s.getTickCount() % 20 != 0) return;
		try (var d = DemMs.do_("khu")) {
			if (CongTac.bat("khu")) {
				BanCo.khoiTao(s);
				TranKhu.tick(s);
				Tinh.tick(s);
			} else {
				TranKhu.huyHet();
			}
			// cả lúc tắt: tim phúc phải được gỡ
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				Den.capNhatTim(p);
				ManKhu.chiHuong(p);
			}
			quai();
		}
	}
}
