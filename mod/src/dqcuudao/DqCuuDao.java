package dqcuudao;

import com.mojang.brigadier.context.CommandContext;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.HoSo;
import dqchung.LenhChoi;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.CampfireBlock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cửu Đạo (công tắc "cuudao"): gọi từ NenChung nên chạy cả server riêng lẫn chơi đơn. */
public final class DqCuuDao {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	static final String CHUA_MO = "Phần này chưa mở.";
	static final String CHUA_BAT = "Cửu Đạo đang tắt.";
	/** Phút chơi thật để nút hiện ra với người chưa khai mở. */
	private static final int PHUT_HIEN_NUT = 30;
	private static final int LUA_XA = 8;

	/** Khác null từ SERVER_STARTED tới lúc dừng. */
	static @Nullable MinecraftServer may;
	/** Số giây đồng hồ chạy mỗi nhịp giây của một người; bài thử thay. */
	static int heSoThu = 1;
	private static boolean bat;
	/** Giây đã đếm của phút đang chạy, theo người. */
	private static final Map<UUID, Integer> GIAY = new HashMap<>();
	/** Người đã nhận lời mời trong phiên này. */
	static final Set<UUID> DA_MOI = new HashSet<>();
	/** Số dòng mời đã gửi; bài thử đọc. */
	static int soMoi;

	private DqCuuDao() {}

	/** Cho nút ở phím G. */
	public static boolean coMan(ServerPlayer p) {
		return CongTac.bat("cuudao") && (TuVi.daMo(p) || HoSo.phut(p) >= PHUT_HIEN_NUT);
	}

	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc(tepCauHinh());
			NgheStat.dungBang(s);
			DauViTri.doc(s);
			may = s;
			daAp().forEach((ten, ok) -> {
				if (!ok) LOG.warn("[CuuDao] lop dich cua moc {} khong nhan mixin, nguon nay se khong chay", ten);
			});
		});
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((s, res, ok) -> {
			if (may != null) NgheStat.dungBang(s);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			if (may == null) return;
			xaKhiDung(s);
			if (bat) tatHet(s);
			may = null;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			TuVi.xoaHet();
			DoTuoi.xoaHet();
			DauViTri.xoaHet();
			GIAY.clear();
			DA_MOI.clear();
		});
		ServerPlayerEvents.LEAVE.register(p -> {
			if (may == null) return;
			TuVi.xa(p);
			TuVi.quen(p.getUUID());
			DA_MOI.remove(p.getUUID());
		});
		ServerTickEvents.END_SERVER_TICK.register(DqCuuDao::tick);

		NgheStat.dangKy();
		NgheViec.dangKy();
		BuocChan.dangKy();
		CanhGioi.dangKy();
		VanKiep.dangKy();
		VoKiep.dangKy();
		Huyet.dangKy();
		SucDao.dangKy();
		ChanY.dangKy();
		ManTuVi.dangKy();
		LenhChoi.dang("tuvi", ManTuVi::lenh, () -> CongTac.bat("cuudao"));

		TuKiemCuuDaoNen.khoiDong();
		TuKiemCuuDaoNguon.khoiDong();
		TuKiemCuuDaoCanh.khoiDong();
		TuKiemCuuDaoVo.khoiDong();
		TuKiemCuuDaoSuc.khoiDong();
		TuKiemCuuDaoChanY.khoiDong();
		TuKiemCuuDao.khoiDong();

		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-cuudao")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("xem").then(Commands.argument("ten", StringArgument.word()).executes(c -> lenh(c, "xem"))))
			.then(Commands.literal("dat").then(Commands.argument("ten", StringArgument.word()).then(Commands.argument("dao", StringArgument.word())
				.then(Commands.argument("diem", IntegerArgument.integer(0, 1_000_000)).executes(c -> lenh(c, "dat"))))))
			.then(Commands.literal("canh").then(Commands.argument("ten", StringArgument.word())
				.then(Commands.argument("so", IntegerArgument.integer(0, 3)).executes(c -> lenh(c, "canh")))))
			.then(Commands.literal("tailai").executes(c -> {
				CauHinh.doc(tepCauHinh());
				NgheStat.dungBang(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("Đã đọc lại cấu hình Cửu Đạo."), true);
				return 1;
			}))));
	}

	/** Lần ghi duy nhất lúc tắt: saveAll của stopServer chạy sau khi may đã null. */
	static void xaKhiDung(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) TuVi.xa(p);
		DauViTri.ghi();
	}

	static Path tepCauHinh() {
		return FabricLoader.getInstance().getConfigDir().resolve("dq-cuudao.json");
	}

	/** Móc nào có phương thức trong lớp đích (chưa chứng tỏ đã cấy được, xem NgheViec.DA_CHAY); móc vào mod khác chỉ có mặt khi mod đó có mặt. */
	static Map<String, Boolean> daAp() {
		Map<String, Boolean> m = new LinkedHashMap<>();
		moc(m, "stat", "net.minecraft.server.level.ServerPlayer");
		moc(m, "de", "net.minecraft.world.inventory.AnvilMenu");
		moc(m, "phep", "net.minecraft.server.level.ServerPlayer");
		moc(m, "sinh", "net.minecraft.advancements.triggers.BredAnimalsTrigger");
		moc(m, "thuan", "net.minecraft.advancements.triggers.TameAnimalTrigger");
		moc(m, "kiep", "net.minecraft.advancements.triggers.KilledTrigger");
		moc(m, "ruong", "net.minecraft.world.level.storage.loot.LootTable");
		moc(m, "an", "net.minecraft.server.level.ServerPlayer");
		moc(m, "dat", "net.minecraft.world.item.BlockItem");
		moc(m, "pittong", "net.minecraft.world.level.block.piston.PistonBaseBlock");
		moc(m, "luu", "net.minecraft.server.players.PlayerList");
		moc(m, "noi", "vectorwing.farmersdelight.common.block.CookingPotBlock");
		moc(m, "dua", "net.nicguzzo.wands.wand.Wand");
		return m;
	}

	private static void moc(Map<String, Boolean> m, String ten, String lop) {
		try {
			boolean co = false;
			for (var f : Class.forName(lop, false, DqCuuDao.class.getClassLoader()).getDeclaredMethods()) co |= f.getName().contains("cuudao$" + ten);
			m.put(ten, co);
		} catch (ClassNotFoundException e) {
			// mod đích không có mặt: không có gì để móc
		}
	}

	private static void tick(MinecraftServer s) {
		if (may == null) return;
		int nhip = s.getTickCount();
		boolean nhipGiay = nhip % 20 == 0;
		if (nhipGiay) {
			boolean moi = CongTac.bat("cuudao");
			if (bat && !moi) tatHet(s);
			bat = moi;
		}
		if (!bat) return;
		try (var d = DemMs.do_("cuudao")) {
			VoKiep.moiNhip(s);
			// người chia theo nhịp trong giây để không dồn vào một nhịp
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				if (Math.floorMod(p.getUUID().hashCode(), 20) != nhip % 20) continue;
				boolean truoc = TuVi.daMo(p);
				TuVi.nap(p);
				if (TuVi.daMo(p)) giay(p);
				else {
					// hồ sơ bị nhập đè bằng bản chưa khai mở: gỡ tác dụng cũ, bỏ điểm đang đệm
					if (truoc) {
						SucDao.boNguoi(p);
						ChanY.go(p);
						TuVi.quen(p.getUUID());
					}
					moi(p);
				}
			}
			if (nhipGiay) {
				NgheStat.dangBat = TuVi.coAiMo(s.getPlayerList().getPlayers());
				VoKiep.nhip(s);
			}
		}
	}

	/** Lời mời khai mở: một lần mỗi phiên, không ghi hồ sơ. */
	private static void moi(ServerPlayer p) {
		if (!coMan(p) || !DA_MOI.add(p.getUUID())) return;
		soMoi++;
		p.sendSystemMessage(Component.literal("Cửu Đạo đã mở: gõ /tuvi để xem và khai mở."));
	}

	private static void giay(ServerPlayer p) {
		NgheStat.dangBat = true;
		BuocChan.giay(p);
		ChanY.giay(p);
		SucDao.soat(p);
		TuVi.xa(p);
		int g = GIAY.getOrDefault(p.getUUID(), 0) + heSoThu;
		for (; g >= 60; g -= 60) phut(p);
		GIAY.put(p.getUUID(), g);
	}

	private static void phut(ServerPlayer p) {
		TuVi.docLaiBatKip(p.getUUID());
		boolean lua = DoTuoi.coMet(p.getUUID()) && benLua(p);
		DoTuoi.phut(p, lua, Huyet.mo(p, Dao.HOATHUC, 2) ? 40 : CauHinh.hoiLua);
	}

	/** Có lửa trại đang cháy trong 8 khối; có bạn cùng ngồi thì rắc hạt quanh lửa. */
	private static boolean benLua(ServerPlayer p) {
		ServerLevel w = p.level();
		BlockPos o = p.blockPosition();
		for (BlockPos q : BlockPos.betweenClosed(o.offset(-LUA_XA, -LUA_XA, -LUA_XA), o.offset(LUA_XA, LUA_XA, LUA_XA))) {
			if (q.distSqr(o) > LUA_XA * LUA_XA || !w.isLoaded(q)) continue;
			var st = w.getBlockState(q);
			if (!(st.getBlock() instanceof CampfireBlock) || !st.getValue(CampfireBlock.LIT)) continue;
			if (w.players().stream().anyMatch(b -> b != p && !b.isSpectator() && b.distanceToSqr(q.getX() + 0.5, q.getY(), q.getZ() + 0.5) <= LUA_XA * LUA_XA))
				w.sendParticles(ParticleTypes.SMALL_FLAME, q.getX() + 0.5, q.getY() + 0.8, q.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
			return true;
		}
		return false;
	}

	/** Hệ vừa tắt: ngừng nghe, gỡ mọi tác dụng, huỷ trận, vứt bộ đệm. */
	private static void tatHet(MinecraftServer s) {
		bat = false;
		NgheStat.dangBat = false;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			SucDao.go(p);
			ChanY.go(p);
		}
		ChanY.XAY.clear();
		VoKiep.huy("tat", false);
		TuVi.vutBoDem();
	}

	private static int lenh(CommandContext<net.minecraft.commands.CommandSourceStack> c, String viec) {
		String ten = StringArgument.getString(c, "ten");
		var nguon = c.getSource();
		if (!viec.equals("xem") && !CongTac.bat("cuudao")) return loi(c, CHUA_BAT);
		ServerPlayer p = nguon.getServer().getPlayerList().getPlayerByName(ten);
		if (p == null) return loi(c, ten + " không online");
		if (HoSo.docSo(p, TuVi.KHOA_MO) <= 0) return loi(c, ten + " chưa khai mở");
		if (viec.equals("dat")) {
			Dao d = Dao.cua(StringArgument.getString(c, "dao"));
			if (d == null) return loi(c, "Không có Đạo đó.");
			int diem = IntegerArgument.getInteger(c, "diem");
			TuVi.dat(p, d, diem);
			LOG.info("[CuuDao] {} dat {} {} = {}", nguon.getTextName(), ten, d.ma, diem);
		} else if (viec.equals("canh")) {
			int so = IntegerArgument.getInteger(c, "so");
			HoSo.ghiSo(p, "cuudao.canh", so);
			LOG.info("[CuuDao] {} dat canh {} = {}", nguon.getTextName(), ten, so);
		}
		String bao = ten + ": " + TuVi.tomTat(p);
		nguon.sendSuccess(() -> Component.literal(bao), false);
		return 1;
	}

	private static int loi(CommandContext<net.minecraft.commands.CommandSourceStack> c, String t) {
		c.getSource().sendFailure(Component.literal(t));
		return 0;
	}
}
