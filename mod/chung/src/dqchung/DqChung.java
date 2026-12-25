package dqchung;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Phần dùng chung của các mod nhà. */
public final class DqChung implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqchung");
	/** Cùng dấu với CleanChat.SHOW của mod quản trị: dòng này được hiện trong khung chat. */
	static final String HIEN = "qt:hien";
	private static long phutTruoc;
	private static boolean dangTat;

	static MutableComponent hien(String t, ChatFormatting mau) {
		return Component.literal(t).withStyle(x -> x.withColor(mau).withInsertion(HIEN));
	}

	@Override
	public void onInitializeServer() {
		ManHinh.khoiDong();
		TuKiem.khoiDong();
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			Dia.mo();
			CongTac.mo(s);
			SoDo.mo(s);
		});
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			Ngay.mo(s);
			NgayChoi.mo(s);
			phutTruoc = Util.getMillis();
			dangTat = false;
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			// tắt server thì không chắc ai cũng được báo ngắt kết nối, nên ghi "ra" ngay ở đây
			dangTat = true;
			for (ServerPlayer p : s.getPlayerList().getPlayers()) SoDo.ghi("ra", p.getUUID(), null);
			DongHo.dong();
			SuKien.dong();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> Dia.dong()); // ghi nốt những gì còn đợi
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			Ngay.tick(s);
			Guc.tick(s);
			if (Util.getMillis() - phutTruoc >= 60_000) {
				phutTruoc = Util.getMillis();
				List<UUID> ai = s.getPlayerList().getPlayers().stream().filter(p -> !TreoMay.dangTreo(p)).map(ServerPlayer::getUUID).toList();
				if (!ai.isEmpty()) SoDo.ghi("phut", null, Map.of("ai", ai)); // một phút chơi thật cho mỗi người trong danh sách
			}
		});
		// ServerPlayerEvents móc ở PlayerList nên bắt được cả kick và người giả của máy thử; sự kiện ngắt kết nối thì không
		ServerPlayerEvents.JOIN.register(p -> SoDo.ghi("vao", p.getUUID(), null));
		ServerPlayerEvents.LEAVE.register(p -> {
			if (!dangTat) SoDo.ghi("ra", p.getUUID(), null);
			ManHinh.quen(p.getUUID());
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			CongTac.lenh(d);
			TuKiem.lenh(d); // đăng ký lệnh thử trước để chúng vào cây lệnh người chơi
			LenhChoi.lenh(d);
		});
	}
}
