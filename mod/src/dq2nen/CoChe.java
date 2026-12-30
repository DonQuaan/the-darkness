package dq2nen;

/**
 * Một cơ chế (luật chơi nhỏ). Khai ở mod/res/dq2/coche/&lt;mã&gt;.json, trường "lop" trỏ tới lớp này; công tắc là "cc.&lt;mã&gt;".
 * Nhiều cơ chế dùng chung một lớp, khác nhau ở "so" (đọc bằng k.so) thì được, nhưng chỉ tính là biến thể.
 */
public interface CoChe {
	/** Gắn vào các móc của khung. Khung tự xét công tắc trước mỗi lần gọi nên bên trong không cần hỏi lại. */
	void mo(KhungCoChe k);
}
