package dq2nen;

/**
 * Một hệ của 2.0. Lớp cài đặt có hàm tạo không tham số, được khai trong mod/res/dq2/dangky/&lt;mã gói&gt;.json ("lop").
 * Khoi2 gọi dangKy() đúng một lần ở entrypoint main, cả trên server riêng lẫn game chơi đơn, khi thế giới CHƯA mở:
 * chỉ đăng ký sự kiện, lệnh, trang; đọc công tắc và đọc sổ thì để tới lúc sự kiện chạy.
 */
public interface Goi2 {
	void dangKy();

	/** Phần chỉ chạy ở máy người chơi; hầu hết hệ không cần. */
	default void phiaNguoiChoi() {}
}
