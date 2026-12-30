package dq2nen;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.jspecify.annotations.Nullable;

/** Các móc cần mixin, gom một chỗ để không gói nào phải viết mixin riêng. */
public final class Moc {
	/** Người chơi bấm phím đổi tay (mặc định F). Trả true là đã dùng phím này, game không đổi tay nữa. Hỏi lần lượt, gặp true thì dừng. */
	public static final List<Predicate<ServerPlayer>> PHIM_F = new CopyOnWriteArrayList<>();
	/** Người chết sắp hồi sinh: trả chỗ hồi sinh riêng, null là để như thường. */
	public static final List<BiFunction<ServerPlayer, TeleportTransition.PostTeleportTransition, @Nullable TeleportTransition>> HOI_SINH = new CopyOnWriteArrayList<>();

	private Moc() {}

	static void dangKy() {}

	public static boolean phimF(ServerPlayer p) {
		for (var f : PHIM_F) {
			try {
				if (f.test(p)) return true;
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi khi xu ly phim F", e);
			}
		}
		return false;
	}

	public static @Nullable TeleportTransition hoiSinh(ServerPlayer p, TeleportTransition.PostTeleportTransition sau) {
		for (var f : HOI_SINH) {
			try {
				TeleportTransition t = f.apply(p, sau);
				if (t != null) return t;
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi khi chon cho hoi sinh", e);
			}
		}
		return null;
	}
}
