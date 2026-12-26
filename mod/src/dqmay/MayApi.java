package dqmay;

import java.util.ArrayList;
import java.util.List;

/** Cho mod khác (phím G, Bảng) hỏi máy farm. Gọi trên luồng game. */
public final class MayApi {
	private MayApi() {}

	/** Hộp các máy của một chiều, mỗi hộp {x1, y1, z1, x2, y2, z2} tính cả hai đầu; rỗng nếu hệ máy không chạy. */
	public static List<int[]> hopMay(String chieu) {
		List<int[]> ds = new ArrayList<>();
		for (So.May m : So.may.values()) {
			if (!m.chieu.equals(chieu)) continue;
			ds.add(new int[] {m.x, m.y, m.z, m.x + m.dx - 1, m.y + m.dy - 1, m.z + m.dz - 1});
			if (m.hop2 != null) ds.add(m.hop2.clone());
		}
		return ds;
	}

	/** Tên các máy đang bị tắt vì server nặng (kể cả đang nghỉ tới 6 giờ sáng); rỗng = không máy nào đang nghỉ. */
	public static List<String> dangNghi() {
		return So.may.values().stream().filter(m -> m.ngatLag).map(m -> Mau.tenHien(m.ten)).toList();
	}
}
