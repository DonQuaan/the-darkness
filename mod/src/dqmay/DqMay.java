package dqmay;

import com.google.gson.JsonObject;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Dán sẵn máy farm, hoàn tác được, tự tắt máy khi lag. */
public final class DqMay implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqmay");
	/** Thực thể của máy đã gỡ vừa được nạp; bỏ ở cuối tick, không bỏ ngay giữa lúc game đang nạp. */
	private static final java.util.List<Entity> sot = new java.util.ArrayList<>();

	@Override
	public void onInitializeServer() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			CauHinh.doc();
			So.mo(s);
			Canh.datLai();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> Viec.huy());
		ServerLifecycleEvents.AFTER_SAVE.register((s, flush, force) -> So.daLuu(s));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> So.tatEm());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			sot.forEach(Entity::discard);
			sot.clear();
			So.quen(s.getTickCount());
			Viec.goTiep(s);
			Viec.tick(s);
			try {
				Canh.tick(s);
				Slime.tick(s);
				QuayDoi.tick(s);
			} catch (RuntimeException e) {
				LOG.error("[May] bo canh loi", e); // không kéo sập server
			}
		});
		PlayerBlockBreakEvents.BEFORE.register((w, p, o, s, be) -> {
			if (!BaoVe.chanNguoi(w, p, o, s)) return true;
			p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Khối này là của máy farm nên không đập được."));
			return false;
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			BaoVe.khiVaoTheGioi(e);
			if (So.sotLai(e)) sot.add(e);
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			var goc = Commands.literal("dqmay").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
			goc.then(Commands.literal("ds").executes(c -> tra(c, Lenh.ds(c.getSource().getServer()))));
			for (String viec : new String[] {"thu", "dat"}) {
				var z = Commands.argument("z", IntegerArgument.integer()).executes(c -> dat(c, viec, false));
				if (viec.equals("dat")) z.then(Commands.literal("ep").executes(c -> dat(c, viec, true)));
				goc.then(Commands.literal(viec).then(Commands.argument("ten", StringArgument.word()).then(Commands.argument("chieu", DimensionArgument.dimension())
					.then(Commands.argument("x", IntegerArgument.integer()).then(Commands.argument("y", IntegerArgument.integer()).then(z))))));
			}
			for (String viec : new String[] {"go", "bat", "tat"}) goc.then(Commands.literal(viec).then(Commands.argument("id", StringArgument.word()).executes(c -> {
				String id = StringArgument.getString(c, "id");
				var s = c.getSource().getServer();
				return tra(c, viec.equals("go") ? Lenh.go(s, id) : Lenh.gat(s, id, viec.equals("bat")));
			})));
			d.register(goc);
			TuKiem.lenh(d);
		});
	}

	private static int dat(CommandContext<CommandSourceStack> c, String viec, boolean ep) throws CommandSyntaxException {
		var w = DimensionArgument.getDimension(c, "chieu");
		var g = new BlockPos(IntegerArgument.getInteger(c, "x"), IntegerArgument.getInteger(c, "y"), IntegerArgument.getInteger(c, "z"));
		String ten = StringArgument.getString(c, "ten");
		return tra(c, viec.equals("thu") ? Lenh.thu(w, ten, g) : Lenh.dat(w, ten, g, ep));
	}

	private static int tra(CommandContext<CommandSourceStack> c, JsonObject o) {
		String json = o.toString();
		c.getSource().sendSuccess(() -> Component.literal(json), false);
		return o.get("ok").getAsBoolean() ? 1 : 0;
	}
}
