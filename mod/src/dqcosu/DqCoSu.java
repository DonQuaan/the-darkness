package dqcosu;

import com.mojang.brigadier.context.CommandContext;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.SoVung;
import dqchung.TreoMay;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cổ Sử (công tắc "cosu"): gọi từ NenChung nên chạy cả server riêng lẫn chơi đơn. */
public final class DqCoSu {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final String CHUA_BAT = "Cổ Sử đang tắt.";
	/** Kịch bản còn chờ thì sau chừng này phút có người chơi thử đặt lại. */
	private static final int DAT_LAI_PHUT = 5;

	/** Khác null từ SERVER_STARTED tới lúc dừng. */
	static @Nullable MinecraftServer may;
	/** Số giây đồng hồ chạy mỗi nhịp giây; bài thử thay. */
	static int heSoThu = 1;
	/** Báo cả nhóm; bài thử tráo để đếm. */
	static Consumer<Component> loa = c -> {
		if (may != null) may.getPlayerList().broadcastSystemMessage(c, false);
	};

	/** Hệ đang chạy (đã thấy công tắc bật ở nhịp trước). */
	private static boolean dangBat;
	/** VietSu còn việc để làm ở nhịp tới. */
	private static boolean conViec;
	/** Người quản trị đã bảo dừng quét: không tự quét lại. */
	private static boolean ngungQuet;
	private static int giayQua, phutQua;
	private static final Set<UUID> CHO_SOAT = new LinkedHashSet<>();

	private DqCoSu() {}

	/** Cho nút ở phím G. */
	public static boolean coMan(ServerPlayer p) {
		return may != null && CongTac.bat("cosu") && ManCoSu.hienNut(p);
	}

	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc(tepCauHinh());
			may = s;
		});
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> {
			if (may != null && CongTac.bat("cosu")) SoSu.luu();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (may == null) return;
			QuetDiTich.dung();
			if (dangBat) {
				VatSu.goHet();
				for (ServerPlayer p : s.getPlayerList().getPlayers()) CoPhap.go(p);
				SoSu.luu();
			}
			SoVung.khai("cosu", List.of());
			may = null;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SoSu.dong();
			QuetDiTich.xoa();
			CHO_SOAT.clear();
			dangBat = false;
			conViec = false;
			ngungQuet = false;
			giayQua = 0;
			phutQua = 0;
		});
		ServerPlayerEvents.JOIN.register(p -> {
			if (may == null || !CongTac.bat("cosu")) return;
			if (SoSu.so.ngung && may.getPlayerList().isOp(p.nameAndId())) {
				p.sendSystemMessage(Component.literal("Sổ Cổ Sử đang hỏng, hệ đang ngưng. Xem log server.").withStyle(x -> x.withInsertion("qt:hien")));
			}
			// người giả nạp hồ sơ sau JOIN nên soát ở nhịp sau
			CHO_SOAT.add(p.getUUID());
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			if (may == null || !CongTac.bat("cosu")) return;
			CoPhap.go(p);
			SoSu.luu();
		});
		ServerChunkEvents.CHUNK_LOAD.register((w, k, moi) -> {
			if (may == null || !CongTac.bat("cosu") || SoSu.so.ngung || SoSu.so.vu.size() >= KichBan.tatCa().size()) return;
			QuetDiTich.nap(w, k);
		});
		UseEntityCallback.EVENT.register((p, w, tay, e, cham) -> {
			if (w.isClientSide() || !(p instanceof ServerPlayer sp) || may == null || !CongTac.bat("cosu") || tay != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
			return VatSu.cham(sp, e) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(DqCoSu::tick);

		HoKhai.dangKy();
		VatSu.dangKy();
		Thuong.dangKy();
		CoPhap.dangKy();
		ManCoSu.dangKy();
		TuKiemCoSuNen.khoiDong();
		TuKiemCoSuViet.khoiDong();
		TuKiemCoSuDao.khoiDong();
		TuKiemCoSuLuan.khoiDong();
		TuKiemCoSuChu.khoiDong();
		TuKiemCoSu.khoiDong();

		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-cosu")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("dem").executes(c -> dem(c, false))
				.then(Commands.literal("chitiet").executes(c -> dem(c, true)))
				.then(Commands.literal("lai").executes(DqCoSu::demLai)))
			.then(Commands.literal("dung").executes(DqCoSu::dungQuet))
			.then(Commands.literal("xem").executes(DqCoSu::xem))
			.then(Commands.literal("viet").executes(DqCoSu::viet))
			.then(Commands.literal("giai").then(Commands.argument("ma", StringArgument.word()).executes(DqCoSu::giai)))
			.then(Commands.literal("luulai").then(Commands.literal("xacnhan").executes(DqCoSu::luuLai)))));
	}

	static Path tepCauHinh() {
		return FabricLoader.getInstance().getConfigDir().resolve("dq-cosu.json");
	}

	/** Hướng đi bằng chữ: bắc là -z, đông là +x. */
	static String huong(double dx, double dz) {
		String[] ten = {"bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc"};
		double goc = Math.toDegrees(Math.atan2(dx, -dz));
		return ten[Math.floorMod((int) Math.round(goc / 45), 8)];
	}

	private static void tick(MinecraftServer s) {
		if (may == null) return;
		try (var d = DemMs.do_("cosu")) {
			if (!CongTac.bat("cosu")) {
				if (dangBat) tatHe(s);
				return;
			}
			if (!dangBat) batHe(s);
			if (SoSu.so.ngung) return;
			if (!QuetDiTich.kho.xong) {
				if (!ngungQuet && !QuetDiTich.kho.vo && (!QuetDiTich.dangQuet() || QuetDiTich.chiDem)) QuetDiTich.batDau(s, false);
			} else if (conViec) {
				QuetDiTich.sinh = s.overworld().getRespawnData().pos();
				conViec = VietSu.tiep(s);
			}
			HoKhai.tick(s);
			VatSu.tick(s);
			for (UUID u : CHO_SOAT) {
				ServerPlayer p = s.getPlayerList().getPlayer(u);
				if (p != null) Thuong.soat(p);
			}
			CHO_SOAT.clear();
			if (s.getTickCount() % 20 == 0) nhipGiay(s);
		}
	}

	private static void nhipGiay(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) CoPhap.moiGiay(p);
		giayQua += heSoThu;
		while (giayQua >= 60) {
			giayQua -= 60;
			if (s.getPlayerList().getPlayers().stream().allMatch(TreoMay::dangTreo)) continue;
			SoSu.so.phut++;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) Thuong.soat(p);
			if (++phutQua >= DAT_LAI_PHUT) {
				phutQua = 0;
				conViec = true;
			}
		}
	}

	private static void batHe(MinecraftServer s) {
		dangBat = true;
		SoSu.mo(s);
		if (!SoSu.so.ngung) QuetDiTich.batLai(SoSu.so.vu.size() < KichBan.tatCa().size());
		conViec = true;
		ngungQuet = false;
		CoPhap.khaiLai();
	}

	private static void tatHe(MinecraftServer s) {
		dangBat = false;
		if (!QuetDiTich.chiDem) QuetDiTich.dung();
		VatSu.goHet();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) CoPhap.go(p);
		SoVung.khai("cosu", List.of());
		SoSu.luu();
		CHO_SOAT.clear();
	}

	// ---------- Lệnh quản trị ----------
	private static int bao(CommandSourceStack nguon, String chu) {
		nguon.sendSuccess(() -> Component.literal(chu), false);
		return 1;
	}

	private static int demLai(CommandContext<CommandSourceStack> c) {
		QuetDiTich.dung();
		QuetDiTich.kho = new QuetDiTich.Kho();
		QuetDiTich.kho.doi = true;
		ngungQuet = false;
		QuetDiTich.batDau(c.getSource().getServer(), true);
		return bao(c.getSource(), "Đếm lại từ đầu. Gõ dq15-cosu dem để xem tiến độ.");
	}

	private static int dem(CommandContext<CommandSourceStack> c, boolean chiTiet) {
		CommandSourceStack nguon = c.getSource();
		MinecraftServer s = nguon.getServer();
		QuetDiTich.sinh = s.overworld().getRespawnData().pos();
		QuetDiTich.Kho k = QuetDiTich.kho;
		if (!k.xong) {
			boolean dang = QuetDiTich.dangQuet();
			ngungQuet = false;
			if (!dang) QuetDiTich.batDau(s, true);
			return bao(nguon, dang ? "Đang đếm: " + QuetDiTich.kho.vungXong.size() + "/" + QuetDiTich.kho.vung + " vùng." : "Bắt đầu đếm. Gõ lại lệnh để xem tiến độ.");
		}
		QuetDiTich.BangDem b = QuetDiTich.bang();
		bao(nguon, "Vùng " + b.vungXong() + "/" + b.vung() + ", chunk đủ " + b.chunkDu() + ", dở " + b.chunkDo() + ", đọc lỗi " + k.loi + ".");
		bao(nguon, "Theo họ: " + b.theoHo());
		bao(nguon, "20 loại nhiều nhất: " + b.theoLoai().entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(20)
			.map(e -> e.getKey() + " " + e.getValue()).toList());
		bao(nguon, "Dùng được sau lọc: " + b.dungDuoc() + ".");
		List<QuetDiTich.Thay> ds = new ArrayList<>(QuetDiTich.dungDuoc());
		if (chiTiet) for (QuetDiTich.Thay t : ds) {
			SoSu.DiTich d = QuetDiTich.diTich(t);
			LOG.info("[CoSu] di tich {} moc {} {}", d.ct, d.mx, d.mz);
		}
		long hat = s.overworld().getSeed();
		int tong = KichBan.tatCa().size();
		Thread t = new Thread(() -> {
			int n = VietSu.demDuoc(hat, ds);
			s.execute(() -> bao(nguon, n < 0 ? "Viết được mấy vụ: chưa tính." : "Viết được " + n + "/" + tong + " vụ."));
		}, "cosu-dem");
		t.setDaemon(true);
		t.start();
		return 1;
	}

	private static int dungQuet(CommandContext<CommandSourceStack> c) {
		ngungQuet = true;
		QuetDiTich.dung();
		return bao(c.getSource(), "Đã dừng đếm.");
	}

	private static int xem(CommandContext<CommandSourceStack> c) {
		CommandSourceStack nguon = c.getSource();
		if (!CongTac.bat("cosu")) return bao(nguon, CHUA_BAT);
		bao(nguon, "Cổ Sử " + (SoSu.so.ngung ? "ngưng vì sổ hỏng" : "đang chạy") + "; quét " + (QuetDiTich.kho.xong ? "xong" : "chưa xong")
			+ "; " + SoSu.so.vu.size() + "/" + KichBan.tatCa().size() + " vụ đã viết.");
		for (SoSu.Vu v : SoSu.so.vu) bao(nguon, v.ma + ": " + v.tt);
		return 1;
	}

	private static int viet(CommandContext<CommandSourceStack> c) {
		if (!CongTac.bat("cosu")) return bao(c.getSource(), CHUA_BAT);
		conViec = true;
		ngungQuet = false;
		QuetDiTich.kho.vo = false;
		return bao(c.getSource(), "Sẽ thử viết ở các nhịp tới.");
	}

	private static int giai(CommandContext<CommandSourceStack> c) {
		if (!CongTac.bat("cosu")) return bao(c.getSource(), CHUA_BAT);
		SoSu.Vu v = SoSu.vu(StringArgument.getString(c, "ma"));
		if (v == null) return bao(c.getSource(), "Không có vụ đó.");
		return bao(c.getSource(), v.ma + ": " + v.that + "; chỗ chôn x " + v.cx + ", z " + v.cz + ".");
	}

	/** Cất sổ cũ rồi viết lại; không làm khi đã có người luận đúng. */
	private static int luuLai(CommandContext<CommandSourceStack> c) {
		if (!CongTac.bat("cosu") || SoSu.tep == null || SoSu.so.ngung) return bao(c.getSource(), CHUA_BAT);
		if (SoSu.so.vu.stream().anyMatch(v -> v.tt == SoSu.TrangThai.LUAN || v.tt == SoSu.TrangThai.XONG)) {
			return bao(c.getSource(), "Đã có vụ luận đúng hoặc đã khép, không viết lại được.");
		}
		dqchung.Dia.viet(SoSu.tep.resolveSibling(SoSu.tep.getFileName() + ".cu-" + System.currentTimeMillis()), SoSu.ghi(SoSu.so));
		VatSu.goHet();
		SoSu.So cu = SoSu.so;
		SoSu.so = new SoSu.So();
		SoSu.so.phut = cu.phut;
		SoSu.so.ten = cu.ten;
		SoSu.luu();
		CoPhap.khaiLai();
		conViec = true;
		return bao(c.getSource(), "Đã cất sổ cũ, sẽ viết lại.");
	}
}
