package dqduan;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Cửa công khai để hệ khác hỏi dự án chung. Gọi trên luồng game. */
public final class DuAnApi {
	private DuAnApi() {}

	/** Hộp các công trình đã khánh thành của một chiều, mỗi hộp {x1, y1, z1, x2, y2, z2}; rỗng nếu dự án không chạy. */
	public static List<int[]> hopCongTrinh(String chieu) {
		List<int[]> ds = new ArrayList<>();
		for (So.Xay x : So.d.xay) if (x.xong && x.chieu.equals(chieu)) ds.add(x.hop.clone());
		return ds;
	}

	/** Một địa điểm của Bảng Dự Án. */
	public record DiaDiem(String chieu, BlockPos o) {}

	/** Thùng góp vật liệu; null nếu chưa đặt hoặc dự án không chạy. */
	public static @Nullable DiaDiem thungGop() {
		So.Diem t = DqDuan.may == null ? null : So.d.diaDiem.thung;
		return t == null ? null : new DiaDiem(t.chieu, new BlockPos(t.x, t.y, t.z));
	}

	/** Bảng, thùng góp, chuông đã đặt trong một chiều. */
	public static List<BlockPos> diaDiem(String chieu) {
		if (DqDuan.may == null) return List.of();
		List<BlockPos> ds = new ArrayList<>();
		for (So.Diem t : new So.Diem[] {So.d.diaDiem.bang, So.d.diaDiem.thung, So.d.diaDiem.chuong}) if (t != null && t.chieu.equals(chieu)) ds.add(new BlockPos(t.x, t.y, t.z));
		return ds;
	}

	/** Vẽ lại màn "viec"; false nếu phím G không chạy (chơi đơn). */
	public static boolean veLaiViec(ServerPlayer p) {
		if (DqDuan.may == null) return false;
		Viec.veLai(p);
		return true;
	}
}
