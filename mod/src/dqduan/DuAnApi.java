package dqduan;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Cửa công khai để hệ khác hỏi dự án chung. Gọi trên luồng game. */
public final class DuAnApi {
	private DuAnApi() {}

	/** Hộp các công trình đã khánh thành của một chiều, mỗi hộp {x1, y1, z1, x2, y2, z2}; rỗng nếu dự án không chạy. */
	public static List<int[]> hopCongTrinh(String chieu) {
		List<int[]> ds = new ArrayList<>();
		for (So.Xay x : So.d.xay) if (x.xong && x.chieu.equals(chieu)) ds.add(x.hop.clone());
		return ds;
	}

	/** Vẽ lại màn "viec"; false nếu phím G không chạy (chơi đơn). */
	public static boolean veLaiViec(ServerPlayer p) {
		if (DqDuan.may == null) return false;
		Viec.veLai(p);
		return true;
	}
}
