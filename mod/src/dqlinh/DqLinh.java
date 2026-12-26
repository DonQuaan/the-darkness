package dqlinh;

import com.mojang.brigadier.context.CommandContext;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.SuKien;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;

/** Khí Linh (công tắc "linh"): gọi từ NenChung nên chạy cả server riêng lẫn chơi đơn. */
public final class DqLinh {
	/** Khác null từ SERVER_STARTED tới lúc dừng; trước đó công tắc chưa đọc nên không được hỏi. */
	private static MinecraftServer may;

	private DqLinh() {}

	/** Cho nút ở phím G: chỉ hiện khi người này đã có điểm hồn. */
	public static boolean coMan(ServerPlayer p) {
		return CongTac.bat("linh") && Arrays.stream(LoaiLinh.values()).anyMatch(l -> Hon.diem(p, l) > 0);
	}

	public static void dangKy() {
		ViecRuot.dangKy();
		SucLinh.dangKy();
		ThucTinh.dangKy();
		Chieu.dangKy();
		ManLinh.dangKy();
		TuKiemLinhNen.khoiDong();

		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc(tepCauHinh());
			may = s;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			Chieu.huyHet();
			Hon.quenHet();
			may = null;
		});
		ServerPlayerEvents.LEAVE.register(p -> ViecRuot.quenNguoi(p.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(DqLinh::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			if (may == null || !(nguon.getEntity() instanceof ServerPlayer p) || !CongTac.bat("linh")) return;
			try (var d = DemMs.do_("linh")) {
				haQuai(p, e, nguon);
			}
		});
		SuKien.ngheBossHa((ma, duCong, lanDau, trongRaid) -> {
			if (may == null || !CongTac.bat("linh")) return;
			try (var d = DemMs.do_("linh")) {
				haBoss(may, duCong);
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-linh")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("xem").then(Commands.argument("ten", StringArgument.word()).executes(DqLinh::xem)))
			.then(Commands.literal("dat").then(Commands.argument("ten", StringArgument.word())
				.then(Commands.argument("loai", StringArgument.word())
					.then(Commands.argument("diem", IntegerArgument.integer(0, 1_000_000)).executes(DqLinh::dat)))))));
	}

	/** Quái mà hồn và chiêu được tính: thù địch hoặc boss của dqboss (Thạch Vệ là golem); không người chơi, thú có chủ, dân làng. */
	static boolean laQuai(Entity e) {
		if (!(e instanceof Mob m) || m instanceof OwnableEntity o && o.getOwnerReference() != null) return false;
		return m instanceof Enemy || m.entityTags().stream().anyMatch(t -> t.startsWith("dqboss"));
	}

	/** Điểm hạ một con quái. Boss nhà (thẻ "dqboss") tính ở haBoss. */
	static void haQuai(ServerPlayer p, LivingEntity nan, DamageSource nguon) {
		if (Guc.dangGuc(p)) return;
		var the = nan.entityTags();
		if (!laQuai(nan) || the.contains("dqboss")) return;
		double diem = the.contains("dqquai.hang.tinhnhue") || the.contains("dqquai.hang.hungthan") ? CauHinh.diemManh : CauHinh.diemQuai;
		if (the.contains("quantri.spawner") || DungMay.itQuai(p) || DungMay.canQuai(p)) diem *= CauHinh.heFarm;
		for (LoaiLinh l : MonLinh.dangMang(p, nguon)) Hon.cong(p, l, diem * ViecRuot.heHa(p, l, nan, nguon), false);
	}

	/** Người đủ công đang online được điểm boss cho mọi loại đang mang, không tính trần phút. */
	static void haBoss(MinecraftServer s, Set<UUID> duCong) {
		for (UUID id : duCong) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p == null) continue;
			for (LoaiLinh l : MonLinh.dangMang(p, null)) Hon.cong(p, l, CauHinh.diemBoss, true);
		}
	}

	static Path tepCauHinh() {
		return FabricLoader.getInstance().getConfigDir().resolve("dq-linh.json");
	}

	private static void tick(MinecraftServer s) {
		if (may == null) return;
		try (var d = DemMs.do_("linh")) {
			if (!CongTac.bat("linh")) {
				Chieu.huyHet();
				return;
			}
			Chieu.tick(s);
			if (s.getTickCount() % 20 == 0) for (ServerPlayer p : s.getPlayerList().getPlayers()) ViecRuot.moiGiay(p);
		}
	}

	private static ServerPlayer nguoi(CommandContext<CommandSourceStack> c) {
		String ten = StringArgument.getString(c, "ten");
		ServerPlayer p = c.getSource().getServer().getPlayerList().getPlayerByName(ten);
		if (p == null) c.getSource().sendFailure(Component.literal(ten + " không online"));
		return p;
	}

	private static int xem(CommandContext<CommandSourceStack> c) {
		ServerPlayer p = nguoi(c);
		if (p == null) return 0;
		StringBuilder t = new StringBuilder("Hồn của " + p.getGameProfile().name() + ":");
		for (LoaiLinh l : LoaiLinh.values()) {
			t.append(String.format(Locale.ROOT, "%n%s: %.1f điểm, cấp %d/%d", l.ma, Hon.diem(p, l), Hon.cap(p, l), Hon.tranCap(p, l)));
		}
		String bao = t.toString();
		c.getSource().sendSuccess(() -> Component.literal(bao), false);
		return 1;
	}

	private static int dat(CommandContext<CommandSourceStack> c) {
		ServerPlayer p = nguoi(c);
		if (p == null) return 0;
		LoaiLinh l = LoaiLinh.theoMa(StringArgument.getString(c, "loai"));
		if (l == null) {
			c.getSource().sendFailure(Component.literal("Không có loại này: " + String.join(" ", Arrays.stream(LoaiLinh.values()).map(x -> x.ma).toList())));
			return 0;
		}
		int diem = IntegerArgument.getInteger(c, "diem");
		Hon.dat(p, l, diem);
		String bao = p.getGameProfile().name() + " " + l.ma + ": " + diem + " điểm, cấp " + Hon.cap(p, l);
		c.getSource().sendSuccess(() -> Component.literal(bao), true);
		return 1;
	}
}
