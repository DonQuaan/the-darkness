package dqchung;

import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ai đang đứng ở máy farm đang chạy. Mod may tính, mod toiuu đọc lúc sinh quái tự nhiên: người đứng máy không cần quái thì quanh họ
 * sinh ít thôi, người đứng máy ăn quái thì van quái không được chặn. Chỉ luồng game đụng tới.
 */
public final class DungMay {
	private static Set<ServerPlayer> it = Set.of(), du = Set.of();

	private DungMay() {}

	/** it: đang đứng máy không cần quái tự nhiên; du: đang đứng máy sống nhờ quái tự nhiên. */
	public static void dat(Set<ServerPlayer> itMoi, Set<ServerPlayer> duMoi) {
		it = itMoi;
		du = duMoi;
	}

	public static boolean itQuai(ServerPlayer p) {
		return !it.isEmpty() && it.contains(p);
	}

	public static boolean canQuai(ServerPlayer p) {
		return !du.isEmpty() && du.contains(p);
	}

	/** Có ai đang đứng máy ăn quái không. */
	public static boolean coMayQuai() {
		return !du.isEmpty();
	}
}
