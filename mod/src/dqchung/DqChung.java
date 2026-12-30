package dqchung;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
import net.minecraft.server.MinecraftServer;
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

	/** Nhịp mỗi phút của sổ đo: "ai" là người không treo máy, "tre" là độ trễ mạng (mili giây) của mọi người, kể cả người treo. */
	static void ghiPhut(MinecraftServer s) {
		List<UUID> ai = new ArrayList<>();
		Map<String, Integer> tre = new LinkedHashMap<>();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (!TreoMay.dangTreo(p)) ai.add(p.getUUID());
			// số game đã làm mượt (3 phần cũ, 1 phần mới), khoảng 15 giây mới có một mẫu; vừa vào chưa có mẫu thì là 0
			if (p.connection != null) tre.put(p.getStringUUID(), p.connection.latency());
		}
		if (!ai.isEmpty()) SoDo.ghi("phut", null, Map.of("ai", ai, "tre", tre)); // một phút chơi thật cho mỗi người trong "ai"
		else if (!tre.isEmpty()) SoDo.ghi("tre", null, Map.of("tre", tre)); // chỉ có người treo: không tính là phút chơi
	}

	@Override
	public void onInitializeServer() {
		ManHinh.khoiDong();
		TuKiem.khoiDong();
		Ten2.dangKy();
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
				ghiPhut(s);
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
