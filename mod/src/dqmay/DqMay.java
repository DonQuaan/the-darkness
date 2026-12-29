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
			Xuong.datLai();
			Doi.tiep(s);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			Doi.huy();
			Viec.huy();
			LongQuai.thaHet();
		});
		ServerLifecycleEvents.AFTER_SAVE.register((s, flush, force) -> So.daLuu(s));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> So.tatEm());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			sot.forEach(Entity::discard);
			sot.clear();
			So.quen(s.getTickCount());
			Viec.goTiep(s);
			Viec.tick(s);
			Doi.tick(s);
			LongQuai.tick(s);
			Xuong.tick(s);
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
		// lượt dời dang dở: đồ trong kho phải đứng yên tới khi xuống đĩa, kẻo làm tiếp thì nhân đôi hoặc mất
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((p, w, tay, hit) -> chanDoi(p, Doi.khoa(w, hit.getBlockPos()) || Doi.khoa(w, hit.getBlockPos().relative(hit.getDirection()))));
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((p, w, tay, e, hit) -> chanDoi(p, e instanceof net.minecraft.world.entity.vehicle.ContainerEntity && Doi.khoa(w, e.blockPosition())));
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
			goc.then(Commands.literal("doi").then(Commands.argument("id", StringArgument.word()).then(Commands.argument("x", IntegerArgument.integer()).then(Commands.argument("y", IntegerArgument.integer())
				.then(Commands.argument("z", IntegerArgument.integer()).executes(c -> tra(c, Doi.lenh(c.getSource().getServer(), StringArgument.getString(c, "id"),
					new BlockPos(IntegerArgument.getInteger(c, "x"), IntegerArgument.getInteger(c, "y"), IntegerArgument.getInteger(c, "z"))))))))));
			d.register(goc);
			TuKiem.lenh(d);
		});
	}

	private static int dat(CommandContext<CommandSourceStack> c, String viec, boolean ep) throws CommandSyntaxException {
		var w = DimensionArgument.getDimension(c, "chieu");
		var g = new BlockPos(IntegerArgument.getInteger(c, "x"), IntegerArgument.getInteger(c, "y"), IntegerArgument.getInteger(c, "z"));
		String ten = StringArgument.getString(c, "ten");
		return tra(c, viec.equals("thu") ? Lenh.thu(w, ten, g) : Doi.dang != null ? Lenh.kq("dang doi may, doi xong da") : Lenh.dat(w, ten, g, ep));
	}

	private static int tra(CommandContext<CommandSourceStack> c, JsonObject o) {
		String json = o.toString();
		c.getSource().sendSuccess(() -> Component.literal(json), false);
		return o.get("ok").getAsBoolean() ? 1 : 0;
	}

	private static net.minecraft.world.InteractionResult chanDoi(net.minecraft.world.entity.player.Player p, boolean khoa) {
		if (!khoa) return net.minecraft.world.InteractionResult.PASS;
		p.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Máy này đang dời dở nên tạm khoá. Chờ dời xong hoặc báo quản trị."));
		return net.minecraft.world.InteractionResult.FAIL;
	}
}
