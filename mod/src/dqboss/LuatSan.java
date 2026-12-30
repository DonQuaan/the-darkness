package dqboss;

import dq2nen.loi.ThamSo;

/**
 * Một luật sân (dq2/luatsan): cái làm chỗ đánh boss này khác chỗ đánh boss kia. Như CachPha, mỗi trận một đối tượng mới. Khối đứng được đặt bằng
 * dq2nen.KhoiTam (chủ là t.id, có sổ hoàn lại), không sửa địa hình thật; tối đa 120 khối tạm cùng lúc mỗi trận.
 */
interface LuatSan {
	Dang dung(Tran t, ThamSo p);

	interface Dang {
		void nhip(int tuoi);

		/** Boss sang giai đoạn gd. */
		default void sangGd(int gd) {}

		/** Boss bắt đầu (mo) hoặc kết thúc chiêu của khuôn này. */
		default void chieu(String modun, boolean mo) {}

		default void don() {}
	}
}
