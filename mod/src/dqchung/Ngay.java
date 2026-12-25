package dqchung;

import net.minecraft.server.MinecraftServer;

/** Ngày game theo đồng hồ gốc. Mọi chỗ "N ngày game" dùng số này, không dùng số ngày tính từ mốc /dokho. */
public final class Ngay {
	private static long truoc;

	private Ngay() {}

	/** Số ngày game hiện tại: floorDiv(đồng hồ overworld, 24000). */
	public static long homNay(MinecraftServer s) {
		return Math.floorDiv(s.overworld().getOverworldClockTime(), 24000L);
	}

	static void mo(MinecraftServer s) {
		truoc = homNay(s);
		SoDo.ngay = truoc;
	}

	/** Phát hiện sang ngày (kể cả do ngủ hay lệnh). Ai chỉnh giờ lùi thì chỉ ghi nhận lại, không phát. */
	static void tick(MinecraftServer s) {
		long nay = homNay(s);
		if (nay == truoc) return;
		boolean toi = nay > truoc;
		truoc = nay;
		SoDo.ngay = nay;
		if (!toi) return;
		NgayChoi.congNgay(s.getPlayerList().getPlayers()); // đếm trước để ai nghe sangNgay đọc được số mới
		SuKien.sangNgay(nay);
	}
}
