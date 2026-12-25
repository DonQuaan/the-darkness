package dqcanbang;

import dqchung.CongTac;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Nạp trước đất quanh chỗ sắp dịch chuyển tới. Công tắc "g4.naptruoc". Chỉ chạy ở luồng chính. */
public final class NapTruoc {
	private static final Logger LOG = LoggerFactory.getLogger("dqcanbang");
	/** Bán kính ô nạp trước, tính bằng chunk: 3 là 7x7 = 49 chunk. */
	public static final int BAN_KINH = 3;
	/** Chỉ cho bài tự kiểm: số lần điểm móc Waystones đã chạy và đích của lần gần nhất. */
	static int soLanMoc;
	static BlockPos oMoc;

	private NapTruoc() {}

	/**
	 * Xin nạp ô quanh chỗ này bằng vé PLAYER_SPAWN của game: chỉ có cờ nạp (không chạy thực thể, không giữ chiều hoạt động, không lưu),
	 * tự hết sau 20 tick kể từ lúc chunk nạp xong. Còn đợi thì gọi lại để giữ; không gọi nữa là chunk được cất như thường.
	 */
	public static void xin(ServerLevel w, BlockPos o) {
		if (!CongTac.bat("g4.naptruoc")) return;
		w.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, ChunkPos.containing(o), BAN_KINH);
	}

	static void khoiDong() {
		if (!FabricLoader.getInstance().isModLoaded("waystones")) return;
		boolean[] daMoc = {false};
		ServerLifecycleEvents.SERVER_STARTING.register(s -> { // lúc này mọi mod đã nạp xong
			Ws.server = s;
			if (!daMoc[0]) Ws.moc();
			daMoc[0] = true;
		});
	}

	/** Lớp riêng để server không có Waystones không phải nạp lớp của mod đó. */
	private static final class Ws {
		static MinecraftServer server;

		/** Prepare chạy trước lúc Waystones đưa người đi; chỉ xin vé, không huỷ, không hoãn, không thêm việc cho nó đợi. */
		static void moc() {
			WaystoneTeleportEvent.Prepare.EVENT.register(e -> {
				Waystone dich = dich(e.getContext());
				ServerLevel w = dich == null ? null : server.getLevel(dich.getDimension());
				if (w == null) return;
				soLanMoc++;
				oMoc = dich.getPos();
				xin(w, dich.getPos());
			});
		}

		/** Gọi qua reflection: kiểu ngữ cảnh kế thừa thư viện shogi nằm lồng trong jar Waystones, không có trên classpath biên dịch. */
		private static Waystone dich(Object nguCanh) {
			try {
				return (Waystone) Class.forName("net.blay09.mods.waystones.api.WaystoneTeleportContext").getMethod("getTargetWaystone").invoke(nguCanh);
			} catch (ReflectiveOperationException ex) {
				LOG.error("[NapTruoc] khong doc duoc dich cua Waystones", ex); // chỉ mất nạp trước, chuyến đi vẫn chạy
				return null;
			}
		}
	}
}
