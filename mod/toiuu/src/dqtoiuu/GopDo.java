package dqtoiuu;

import dqchung.CongTac;
import dqtoiuu.mixin.ItemEntityInvoker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * Vòng chunk ngoài cùng của tầm mô phỏng vẫn chạy khối (piston, máy phát đỏ, phễu) nhưng không chạy thực thể: đồ rơi ở đó không già đi, không tự gộp,
 * không bao giờ tan. Máy farm chạy ở vòng đó (người đứng cách máy đúng tầm ấy) làm đồ đầy lên mãi: đo được 4.100 khối rêu rời sau 15 phút.
 * Ở đây đồ mới sinh trong vòng đó gộp ngay vào món cùng loại nằm sát bên, theo đúng luật và tầm gộp của game. Không mất món nào.
 * Chỉ đồ do khối nhả ra (chờ nhặt tối đa 10 tick): đồ người chơi làm rơi (chờ 40) còn được nơi gọi đặt chủ, đánh dấu giả sau khi thêm vào thế giới.
 */
public final class GopDo {
	private GopDo() {}

	/** true: món mới đã nhập hết vào món cũ, không cần thêm vào thế giới. */
	public static boolean gop(ServerLevel w, ItemEntity moi) {
		if (w.isPositionEntityTicking(moi.blockPosition()) || !CongTac.bat("toiuu")) return false;
		ItemEntityInvoker m = (ItemEntityInvoker) moi;
		if (m.dqtoiuu$choNhat() > 10 || !m.dqtoiuu$gopDuoc()) return false;
		for (ItemEntity cu : w.getEntitiesOfClass(ItemEntity.class, moi.getBoundingBox().inflate(0.5, 0, 0.5), x -> x != moi && ((ItemEntityInvoker) x).dqtoiuu$gopDuoc())) {
			m.dqtoiuu$gop(cu);
			if (moi.isRemoved()) return true;
			if (!m.dqtoiuu$gopDuoc()) return false;
		}
		return false;
	}
}
