package dqmaiam;

import com.mojang.brigadier.context.CommandContext;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.HoSo;
import dqchung.SoDo;
import dqchung.TreoMay;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Mái Ấm (công tắc "maiam"): gọi từ NenChung nên chạy cả server riêng lẫn chơi đơn. */
public final class DqMaiAm {
	/** Câu trả cho chức năng chưa làm xong và cho hệ đang tắt. */
	static final String CHUA_MO = "Phần này chưa mở.";
	static final String CHUA_BAT = "Mái Ấm đang tắt.";
	private static final int DO_PHUT = 10;

	/** Khác null từ SERVER_STARTED tới lúc dừng; trước đó công tắc chưa đọc nên không được hỏi. */
	static @Nullable MinecraftServer may;
	static LongSupplier gio = System::currentTimeMillis;
	/** Số giây đồng hồ chạy mỗi nhịp giây; bài thử thay. */
	static int heSoThu = 1;

	/** Giây đã qua của phút đang đếm, và số phút đã qua của kỳ sổ đo. */
	private static int giayQua, phutQua;
	/** Mỗi người trong kỳ sổ đo: giây nghỉ, giây cày, giây cày còn Hơi Ấm. */
	private static final Map<UUID, int[]> DEM = new LinkedHashMap<>();

	private DqMaiAm() {}

	/** Cho nút ở phím G. */
	public static boolean coMan(ServerPlayer p) {
		return ManMaiAm.hienNut(p);
	}

	/** Chỗ các lò {x, y, z} ở Overworld, cho hệ khác tránh; rỗng khi maiam tắt. */
	public static java.util.List<int[]> choLo() {
		if (may == null || !CongTac.bat("maiam")) return java.util.List.of();
		return SoNha.so.lo.values().stream().map(l -> new int[] {l.x, l.y, l.z}).toList();
	}

	/**
	 * Đất Biết Hát nạp Hơi Ấm: giay giây ở đúng tốc độ lò bậc 1, không quá trần của người đó.
	 * false = không cộng gì (maiam tắt, chưa có nhà, đang nghỉ ở lò, đang cày hay chưa yên đủ như ở lò, đã đầy).
	 */
	public static boolean napTuDat(ServerPlayer p, int giay) {
		if (may == null || !CongTac.bat("maiam") || SoNha.so.ngung || giay <= 0) return false;
		if (SoNha.loCua(p.getUUID()) == null || HoiAm.dangNghi(p) || !HoiAm.yenDu(p)) return false;
		int tran = HoiAm.tranGiay(p);
		double co = HoiAm.giay(p);
		if (co >= tran) return false;
		HoSo.ghiThuc(p, "maiam.hoi", Math.min(tran, co + (double) NangLo.bang(1).nap() * giay));
		return true;
	}

	public static void dangKy() {
		// đăng ký trước các lát để cấu hình, sổ và may đã sẵn khi chúng nghe SERVER_STARTED
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc(tepCauHinh());
			CauHinh.dungBang();
			SoNha.mo(s);
			may = s;
		});
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> {
			if (may != null) SoNha.luu();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (may == null) return;
			DoNha.huyHet();
			Vat.goHet();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) Nep.go(p);
			SoNha.luu();
			may = null;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SoNha.dong();
			DEM.clear();
			giayQua = 0;
			phutQua = 0;
		});
		ServerPlayerEvents.JOIN.register(p -> {
			if (may == null) return;
			SoNha.nhacHong(may, p);
			HoiAm.vao(p);
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			if (may == null) return;
			dauThay(p);
			ghiDo(p.getUUID());
			HoiAm.quen(p.getUUID());
			SoNha.luu();
		});
		ServerTickEvents.END_SERVER_TICK.register(DqMaiAm::tick);

		Bep.dangKy();
		DoNha.dangKy();
		NangLo.dangKy();
		HoiAm.dangKy();
		Nep.dangKy();
		ChuyenNha.dangKy();
		KhachGhe.dangKy();
		MonKhoe.dangKy();
		Vat.dangKy();
		ManMaiAm.dangKy();
		TuKiemMaiAmNen.khoiDong();
		TuKiemMaiAmLo.khoiDong();
		TuKiemMaiAmChuyen.khoiDong();
		TuKiemMaiAmKhach.khoiDong();
		TuKiemMaiAm.khoiDong();

		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-maiam")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("xem").executes(DqMaiAm::xemChung)
				.then(Commands.argument("ten", StringArgument.word()).executes(DqMaiAm::xem)))
			.then(Commands.literal("dat").then(Commands.argument("ten", StringArgument.word())
				.then(Commands.literal("bac").then(Commands.argument("so", IntegerArgument.integer(0, 10)).executes(c -> dat(c, "bac"))))
				.then(Commands.literal("hoi").then(Commands.argument("so", IntegerArgument.integer(0, 1_000_000)).executes(c -> dat(c, "hoi"))))))
			.then(Commands.literal("xoaloi").then(Commands.argument("ten", StringArgument.word()).executes(DqMaiAm::xoaLoi)))
			.then(Commands.literal("xoalo").then(Commands.argument("id", IntegerArgument.integer(1)).executes(DqMaiAm::xoaLo)))));
	}

	static Path tepCauHinh() {
		return FabricLoader.getInstance().getConfigDir().resolve("dq-maiam.json");
	}

	private static void tick(MinecraftServer s) {
		if (may == null) return;
		boolean nhipGiay = s.getTickCount() % 20 == 0;
		try (var d = DemMs.do_("maiam")) {
			if (nhipGiay) SoNha.moc(CongTac.bat("maiam.vang"), gio.getAsLong());
			if (!CongTac.bat("maiam") || SoNha.so.ngung) {
				if (!nhipGiay) return;
				DoNha.huyHet();
				Vat.goHet();
				for (ServerPlayer p : s.getPlayerList().getPlayers()) Nep.go(p);
				return;
			}
			DoNha.tick(s);
			KhachGhe.tick(s);
			Vat.tick(s);
			if (nhipGiay) giay(s);
		}
	}

	private static void giay(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			HoiAm.moiGiay(p);
			Nep.moiGiay(p);
			ChuyenNha.moiGiay(p);
			boolean nghi = HoiAm.dangNghi(p), cay = HoiAm.dangCay(p);
			if (!nghi && !cay) continue;
			int[] dem = DEM.computeIfAbsent(p.getUUID(), k -> new int[3]);
			if (nghi) dem[0] += heSoThu;
			if (cay) {
				dem[1] += heSoThu;
				if (HoiAm.giay(p) > 0) dem[2] += heSoThu;
			}
		}
		for (giayQua += heSoThu; giayQua >= 60; giayQua -= 60) phut(s);
		lua(s);
	}

	/** Hạt lửa trên lò đang cháy có người trong 24 khối: từ bậc 4 thì nhẹ, từ bậc 8 thì nhiều hơn (bậc cao nhất của người trong nhà đang online). */
	private static void lua(MinecraftServer s) {
		ServerLevel w = s.overworld();
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			if (w.players().stream().noneMatch(p -> p.distanceToSqr(l.x + 0.5, l.y, l.z + 0.5) <= 24 * 24)) continue;
			int bac = 0;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) if (SoNha.loCua(p.getUUID()) == l) bac = Math.max(bac, NangLo.bac(p));
			if (bac < 4 || !Boolean.TRUE.equals(Bep.chay(l))) continue;
			w.sendParticles(ParticleTypes.SMALL_FLAME, l.x + 0.5, l.y + 0.8, l.z + 0.5, bac >= 8 ? 12 : 4, 0.3, 0.3, 0.3, 0.01);
		}
	}

	/**
	 * Đóng dấu "lần cuối thấy". Chỉ người đã có bậc lò mới cần dấu này (tích lúc vắng), và chỉ khi hệ bật:
	 * người chưa dùng Mái Ấm thì hồ sơ không có khoá nào của hệ, để hồ sơ rỗng vẫn là rỗng.
	 */
	static void dauThay(ServerPlayer p) {
		if (CongTac.bat("maiam") && NangLo.bac(p) >= 1) HoSo.ghiSo(p, "maiam.thay", gio.getAsLong());
	}

	private static void phut(MinecraftServer s) {
		boolean coNguoi = false;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			coNguoi |= !TreoMay.dangTreo(p);
			dauThay(p);
		}
		if (coNguoi) SoNha.so.phut++;
		if (++phutQua < DO_PHUT) return;
		phutQua = 0;
		for (UUID u : java.util.List.copyOf(DEM.keySet())) ghiDo(u);
	}

	/** Chốt số đo của một người: nghỉ, cày, cày còn Hơi Ấm (giây). */
	private static void ghiDo(UUID u) {
		int[] dem = DEM.remove(u);
		if (dem != null && SoDo.dangMo()) SoDo.ghi("maiam", u, Map.of("nghi", dem[0], "cay", dem[1], "coHoi", dem[2]));
	}

	private static int tra(CommandContext<CommandSourceStack> c, String t) {
		c.getSource().sendSuccess(() -> Component.literal(t), false);
		return 1;
	}

	private static int loi(CommandContext<CommandSourceStack> c, String t) {
		c.getSource().sendFailure(Component.literal(t));
		return 0;
	}

	private static int xemChung(CommandContext<CommandSourceStack> c) {
		SoNha.So so = SoNha.so;
		StringBuilder t = new StringBuilder("maiam: " + (CongTac.bat("maiam") ? "bật" : "tắt") + (so.ngung ? "\nSổ đang hỏng, hệ ngưng." : "")
			+ "\nLò: " + so.lo.size() + ", người có nhà: " + so.o.size() + ", phút có người chơi: " + so.phut);
		for (SoNha.Lo l : so.lo.values()) t.append("\n#").append(l.id).append(' ').append(l.ten).append(": ").append(SoNha.cuDan(l).size()).append(" người, ").append(l.x).append(' ').append(l.y).append(' ').append(l.z);
		return tra(c, t.toString());
	}

	private static int xem(CommandContext<CommandSourceStack> c) {
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		if (p == null) {
			for (var e : SoNha.so.o.entrySet()) {
				if (e.getValue().ten().equalsIgnoreCase(ten)) return tra(c, e.getValue().ten() + " (vắng): lò #" + e.getValue().lo());
			}
			return loi(c, ten + " không online và chưa có nhà");
		}
		SoNha.Lo l = SoNha.loCua(p.getUUID());
		return tra(c, p.getGameProfile().name() + ": bậc " + HoSo.docSo(p, "maiam.bac") + ", Hơi Ấm " + (long) HoSo.docThuc(p, "maiam.hoi") + " giây, Nếp ["
			+ HoSo.docChu(p, "maiam.nep") + "], " + (l == null ? "chưa có nhà" : "lò #" + l.id));
	}

	private static int dat(CommandContext<CommandSourceStack> c, String viec) {
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		if (p == null) return loi(c, ten + " không online");
		int so = IntegerArgument.getInteger(c, "so");
		if (viec.equals("bac")) HoSo.ghiSo(p, "maiam.bac", so);
		else HoSo.ghiThuc(p, "maiam.hoi", so);
		return tra(c, p.getGameProfile().name() + " maiam." + viec + " = " + so);
	}

	private static int xoaLoi(CommandContext<CommandSourceStack> c) {
		if (SoNha.so.ngung) return loi(c, "Sổ đang hỏng, xử lý tệp .hong trước.");
		String ten = StringArgument.getString(c, "ten");
		int n = 0;
		for (SoNha.Lo l : SoNha.so.lo.values()) {
			int truoc = l.loi.size();
			l.loi.values().removeIf(x -> x.ten().equalsIgnoreCase(ten));
			n += truoc - l.loi.size();
		}
		SoNha.luu();
		return tra(c, "Đã gỡ " + n + " lời nhắn của " + ten + ".");
	}

	private static int xoaLo(CommandContext<CommandSourceStack> c) {
		if (SoNha.so.ngung) return loi(c, "Sổ đang hỏng, xử lý tệp .hong trước.");
		int id = IntegerArgument.getInteger(c, "id");
		if (SoNha.so.lo.remove(id) == null) return loi(c, "Không có lò #" + id);
		SoNha.so.o.values().removeIf(o -> o.lo() == id);
		Vat.goHet(); // nhịp sau dựng lại cho các lò còn lại
		SoNha.luu();
		return tra(c, "Đã xoá lò #" + id + ".");
	}
}
