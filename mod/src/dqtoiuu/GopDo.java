package dqtoiuu;

import dqchung.CongTac;
import dqtoiuu.mixin.ItemEntityInvoker;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Vòng chunk ngoài cùng của tầm mô phỏng vẫn chạy khối (piston, máy phát đỏ, phễu) nhưng không chạy thực thể: đồ rơi ở đó không già đi, không tự gộp,
 * không bao giờ tan. Máy farm chạy ở vòng đó (người đứng cách máy đúng tầm ấy) làm đồ đầy lên mãi: đo được 2.551 cục sau 150 giây, tăng đều.
 * Ở đây đồ mới sinh trong vòng đó gộp ngay vào món cùng loại nằm sát bên, theo đúng luật và tầm gộp của game; món nằm đó quá 5 phút mà vẫn bị đồ
 * cùng loại rơi chồng lên thì tan, như nó đã tan nếu chunk chạy đủ. Nhờ vậy số cục có trần: mỗi chỗ rơi giữ một chồng dở cho mỗi loại, chồng đầy
 * chỉ sống thêm 5 phút.
 * Chỉ đồ do khối nhả ra (chờ nhặt tối đa 10 tick): đồ người chơi làm rơi (chờ 40) còn được nơi gọi đặt chủ, đánh dấu giả sau khi thêm vào thế giới,
 * và không bao giờ bị làm tan ở đây.
 */
public final class GopDo {
	/** Tuổi đồ rơi tan trong game: 5 phút. */
	static final int HAN = 6000;

	private GopDo() {}

	/** true: món mới đã nhập hết vào món cũ, không cần thêm vào thế giới. */
	public static boolean gop(ServerLevel w, ItemEntity moi) {
		if (w.isPositionEntityTicking(moi.blockPosition()) || !CongTac.bat("toiuu")) return false;
		ItemEntityInvoker m = (ItemEntityInvoker) moi;
		if (m.dqtoiuu$choNhat() > 10 || moi.getItem().isEmpty()) return false;
		long nay = w.getGameTime();
		((DungHinh) moi).dqtoiuu$luc(nay);
		List<ItemEntity> canh = w.getEntitiesOfClass(ItemEntity.class, moi.getBoundingBox().inflate(0.5, 0, 0.5), x -> x != moi);
		for (ItemEntity cu : canh) {
			long luc = ((DungHinh) cu).dqtoiuu$luc();
			if (luc != 0 && nay - luc > HAN && ItemStack.isSameItemSameComponents(cu.getItem(), moi.getItem())) cu.discard();
		}
		for (ItemEntity cu : canh) {
			if (!m.dqtoiuu$gopDuoc()) return false;
			if (cu.isRemoved() || !((ItemEntityInvoker) cu).dqtoiuu$gopDuoc()) continue;
			m.dqtoiuu$gop(cu);
			boolean nhan = ((DungHinh) cu).dqtoiuu$luc() != 0; // món cũ không do ở đây nhận (người chơi làm rơi) thì cả chồng được giữ
			if (moi.isRemoved()) {
				if (nhan) ((DungHinh) cu).dqtoiuu$luc(nay);
				return true;
			}
			if (cu.isRemoved() && !nhan) ((DungHinh) moi).dqtoiuu$luc(0);
		}
		return false;
	}
}
