package dqmay;

import java.util.List;

/** Cho mod khác (phím G, Bảng) hỏi máy farm. Gọi trên luồng game. */
public final class MayApi {
	private MayApi() {}

	/** Tên các máy đang bị tắt vì server nặng (kể cả đang nghỉ tới 6 giờ sáng); rỗng = không máy nào đang nghỉ. */
	public static List<String> dangNghi() {
		return So.may.values().stream().filter(m -> m.ngatLag).map(m -> Mau.tenHien(m.ten)).toList();
	}
}
