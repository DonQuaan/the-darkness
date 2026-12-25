package dqchung;

import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * G7: đồng hồ ngày đứng khi không ai online, hoặc khi mọi người treo máy giữa ban ngày (đêm thì chạy tới sáng rồi đứng,
 * để không kẹt ở đêm trăng máu). Công tắc "g7".
 */
public final class DongHo {
	static final long TOI = 13000;
	private static boolean nghi;

	private DongHo() {}

	/** Đồng hồ ngày đang đứng. */
	public static boolean nghi() {
		return nghi;
	}

	/** Gọi ở đầu mỗi lần đồng hồ sắp tick (ServerClockManagerMixin). true = đứng. */
	public static boolean buoc(MinecraftServer s) {
		boolean moi = CongTac.bat("g7") && tinh(s.getPlayerList().getPlayers(), s.overworld().getOverworldClockTime());
		if (moi != nghi) {
			nghi = moi;
			// forceGameTimeSynchronization() của 26.4.1 gửi danh sách đồng hồ rỗng, nên phải gửi gói đầy đủ thì client mới đổi tốc độ
			s.getPlayerList().broadcastAll(s.clockManager().createFullSyncPacket());
		}
		return nghi;
	}

	static boolean tinh(List<ServerPlayer> ds, long gio) {
		if (ds.isEmpty()) return true;
		if (Math.floorMod(gio, 24000L) >= TOI) return false;
		for (ServerPlayer p : ds) if (!TreoMay.dangTreo(p)) return false;
		return true;
	}

	static void dong() {
		nghi = false;
	}
}
