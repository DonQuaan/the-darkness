package dqraid;

import com.mojang.brigadier.CommandDispatcher;
import dqboss.SucBen;
import dqchung.DemMs;
import dqchung.LenhChoi;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Raid quái: đủ số ngày trong game (10, mỗi raid đã đánh thêm 2, trần 30) thì chuông ở nhà sáng, rung chuông là đánh. */
public final class DqRaid implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqraid");

	/** Cho LevelMixin, NoMixin: ô thuộc đấu trường hay kho chiến lợi phẩm. */
	public static boolean khoa(net.minecraft.world.level.Level w, net.minecraft.core.BlockPos p) {
		return DauTruong.khoa(w, p);
	}

	/** Cho HoiSinhMixin. */
	public static net.minecraft.world.level.portal.@org.jspecify.annotations.Nullable TeleportTransition hoiSinh(ServerPlayer p, net.minecraft.world.level.portal.TeleportTransition.PostTeleportTransition sau) {
		return DauTruong.hoiSinh(p, sau);
	}

	/** Cho LuuNguoiMixin. */
	public static void daLuuNguoi(ServerPlayer p) {
		Raid.daLuu(p);
	}

	@Override
	public void onInitializeServer() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc();
			BeQuai.nap(s.overworld());
			Raid.mo(s);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> Raid.dong());
		ServerLifecycleEvents.BEFORE_SAVE.register((s, flush, force) -> Raid.luu());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			try (var d = DemMs.do_("raid")) {
				Raid.tick(s);
			} catch (RuntimeException e) {
				LOG.error("[Raid] loi, huy raid", e); // raid hỏng không được kéo sập server
				Raid.huy();
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> Chan.khiNap(e));
		SucBen.raid = Raid::sucCua;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, nguon, st) -> Chan.duocDanh(e, nguon));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> Raid.sauDon(e, nguon, nhan, chan));
		UseBlockCallback.EVENT.register((p, w, tay, cham) -> {
			// chỉ tay chính (tay kia gửi thêm một lần); cúi mà bấm là đang đặt khối. Trả PASS để chuông vẫn kêu.
			if (tay == InteractionHand.MAIN_HAND && p instanceof ServerPlayer x && !x.isSpectator() && !x.isSecondaryUseActive()
				&& RaidApi.chuongSang() && Chuong.laChuong(x.level(), cham.getBlockPos())) Chuong.rung(x);
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((p, w, tay, cham) -> {
			if (!(p instanceof ServerPlayer x)) return InteractionResult.PASS;
			if (Kho.giu(w, cham.getBlockPos()) && Kho.dangGhi()) {
				x.sendSystemMessage(Raid.hien("Kho đang cất chiến lợi phẩm, đợi một chút rồi mở.", net.minecraft.ChatFormatting.YELLOW), true);
				return InteractionResult.FAIL;
			}
			if (!DauTruong.nuaLot(x, tay, cham)) return InteractionResult.PASS;
			x.sendSystemMessage(Raid.hien("Sát đấu trường quá, không đủ chỗ cho nửa còn lại.", net.minecraft.ChatFormatting.RED), true);
			return InteractionResult.FAIL;
		});
		LenhChoi.dang("dq cancu", (p, a) -> Chuong.toiCanCu(p, false));
		LenhChoi.dang("dq desau", (p, a) -> Chuong.deSau(p));
		LenhChoi.dang("dq danhtiep", (p, a) -> Chuong.danhTiep(p));
		LenhChoi.dang("dq thamgia", (p, a) -> DauTruong.thamGia(p));
		LenhChoi.dang("dq roitran", (p, a) -> DauTruong.roiTran(p));
		PlayerBlockBreakEvents.BEFORE.register((w, p, o, s, be) -> {
			if (!DauTruong.khoa(w, o)) return true;
			if (p instanceof ServerPlayer x) x.sendSystemMessage(Raid.hien(Kho.giu(w, o) ? "Kho chiến lợi phẩm không phá được." : "Đấu trường không phá được.", net.minecraft.ChatFormatting.RED), true);
			return false;
		});
		dqboss.RaidApi.khoRaid = (p, m) -> DauTruong.dungDuoc() && Kho.co() && Kho.cat(p.level().getServer(), java.util.List.of(m)).isEmpty();
		ServerLivingEntityEvents.AFTER_DEATH.register(Raid::khiChet);
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, p) -> Raid.doiXac(cu, moi));
		ServerPlayConnectionEvents.JOIN.register((h, gui, s) -> s.execute(() -> Thuong.traNo(h.player)));
		ServerPlayConnectionEvents.JOIN.register((h, gui, s) -> s.execute(() -> {
			if (DauTruong.coPhien() && !DauTruong.laThanhVien(h.player)) h.player.sendSystemMessage(DauTruong.loiMoi("⚔ Đang có raid ở đấu trường. "), false);
		}));
		ServerPlayerEvents.AFTER_RESPAWN.register((cu, moi, conSong) -> Raid.veSan(moi));
		ServerPlayerEvents.AFTER_RESPAWN.register((cu, moi, conSong) -> moi.level().getServer().execute(() -> Thuong.traNo(moi)));
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			lenh(d);
			XayDau.lenh(d);
			TuKiem.lenh(d);
		});
	}

	private static void lenh(CommandDispatcher<CommandSourceStack> d) {
		var goc = Commands.literal("dqraid").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
		for (String viec : new String[] {"trangthai", "batdau", "xoa", "boqua"}) goc.then(Commands.literal(viec).executes(c -> {
			String loi = switch (viec) {
				case "batdau" -> Raid.batDauTay(c.getSource().getServer());
				case "xoa" -> Raid.huy();
				case "boqua" -> Raid.boQua();
				default -> null;
			};
			String json = Raid.trangThai(c.getSource().getServer(), loi).toString();
			c.getSource().sendSuccess(() -> Component.literal(json), false);
			return loi == null ? 1 : 0;
		}));
		// không đặt dưới nút gốc "raid": tên ấy là lệnh của người chơi trong LenhChoi, hai nút trùng tên bị gộp thì lẫn điều kiện quyền
		goc.then(Commands.literal("chuong").executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			HitResult nhin = p.pick(6, 1, false);
			if (!(nhin instanceof BlockHitResult b) || !(p.level().getBlockState(b.getBlockPos()).getBlock() instanceof BellBlock)) {
				c.getSource().sendFailure(Raid.hien("Hãy nhìn vào một cái chuông rồi gõ lại.", net.minecraft.ChatFormatting.RED));
				return 0;
			}
			Chuong.dat(p.level(), b.getBlockPos());
			c.getSource().sendSuccess(() -> Raid.hien("Đã đặt chuông raid ở " + b.getBlockPos().toShortString() + ".", net.minecraft.ChatFormatting.GREEN), false);
			return 1;
		}));
		d.register(goc);
	}
}
