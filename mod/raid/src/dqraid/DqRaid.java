package dqraid;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Raid quái mỗi 10 ngày trong game. */
public final class DqRaid implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqraid");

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
			try {
				Raid.tick(s);
			} catch (RuntimeException e) {
				LOG.error("[Raid] loi, huy raid", e); // raid hỏng không được kéo sập server
				Raid.xoa();
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> Chan.khiNap(e));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, nguon, st) -> Chan.duocDanh(e, nguon));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> Raid.sauDon(e, nguon, nhan));
		ServerLivingEntityEvents.AFTER_DEATH.register(Raid::khiChet);
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, p) -> Raid.doiXac(cu, moi));
		ServerPlayConnectionEvents.JOIN.register((h, gui, s) -> s.execute(() -> Thuong.traNo(h.player)));
		ServerPlayerEvents.AFTER_RESPAWN.register((cu, moi, conSong) -> moi.level().getServer().execute(() -> Thuong.traNo(moi)));
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			lenh(d);
			TuKiem.lenh(d);
		});
	}

	private static void lenh(CommandDispatcher<CommandSourceStack> d) {
		var goc = Commands.literal("dqraid").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
		for (String viec : new String[] {"trangthai", "batdau", "xoa", "boqua"}) goc.then(Commands.literal(viec).executes(c -> {
			String loi = switch (viec) {
				case "batdau" -> Raid.batDauTay(c.getSource().getServer());
				case "xoa" -> Raid.xoa();
				case "boqua" -> Raid.boQua();
				default -> null;
			};
			String json = Raid.trangThai(c.getSource().getServer(), loi).toString();
			c.getSource().sendSuccess(() -> Component.literal(json), false);
			return loi == null ? 1 : 0;
		}));
		d.register(goc);
	}
}
