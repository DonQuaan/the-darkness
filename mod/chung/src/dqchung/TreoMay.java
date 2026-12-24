package dqchung;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;

/** Treo máy: quá 10 phút không thao tác. Người bị nước hay xe mỏ đẩy đi vẫn tính là đang chơi. */
public final class TreoMay {
	static final long HAN_MS = 600_000;
	private static final Map<UUID, Boolean> EP = new ConcurrentHashMap<>();

	private TreoMay() {}

	/** Người này đang treo máy không. */
	public static boolean dangTreo(ServerPlayer p) {
		Boolean e = EP.get(p.getUUID());
		return e != null ? e : Util.getMillis() - p.getLastActionTime() > HAN_MS;
	}

	/** Chỉ cho bài thử: ép treo (true) hoặc không treo (false); null = đo thật như thường. */
	public static void ep(UUID id, Boolean treo) {
		if (treo == null) EP.remove(id);
		else EP.put(id, treo);
	}
}
