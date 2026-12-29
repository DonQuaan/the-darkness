package dqchung;

import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Đồ người chơi tự tay ném ra (phím Q, thả ngoài khung túi) thì nam châm của chính người đó không được kéo về, nằm bao lâu cũng vậy:
 * Magnet Core chỉ cần nằm trong túi là hút mọi đồ rơi trong 8 khối ngay khi hết 2 giây chờ nhặt, không có nút tắt, nên ném bao nhiêu lần đồ cũng quay lại.
 * Đi tới chạm vào thì vẫn nhặt như game gốc; nam châm của người khác vẫn hút. Đồ rơi lúc chết hay tràn túi không mang tên người ném nên vẫn được hút.
 */
public final class DoNem {
	private DoNem() {}

	public static boolean cuaMinh(ItemEntity e, Player p) {
		Entity nem = e.getOwner();
		return nem != null && nem.getUUID().equals(p.getUUID());
	}

	/** Điều kiện chọn đồ của nam châm, bớt đi đồ p tự ném. */
	public static Predicate<ItemEntity> bot(Predicate<? super ItemEntity> goc, Player p) {
		return e -> goc.test(e) && !cuaMinh(e, p);
	}
}
