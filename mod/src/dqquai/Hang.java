package dqquai;

import java.util.Locale;

/** Năm hạng quái. Số liệu lấy từ cấu hình; THUONG luôn là 1 và không gắn gì lên quái. */
enum Hang {
	YEU, THUONG, KHOE, TINHNHUE, HUNGTHAN;

	static final String DAU = "dqquai.hang.";
	/** Tag lưu theo quái. */
	final String the = DAU + ten();
	/** Gắn khi bỏ hạng vì rơi trong farm: chỉ còn phần thưởng. */
	final String theRoi = "dqquai.roi." + ten();
	double mau = 1;
	double satThuong = 1;
	double tocDo = 1;
	double co = 1;
	/** XP nhận thêm = max(XP gốc x (xpHeSo - 1), xpSan). */
	double xpHeSo = 1;
	int xpSan;
	/** Số lượt đồ thêm; phần lẻ là xác suất. */
	double rot;
	double qua;
	double kimCuong;
	double sach;
	net.minecraft.resources.@org.jspecify.annotations.Nullable Identifier sachBang;
	/** Xác suất đòn trúng kèm hiệu ứng xấu. */
	double docDon;

	String ten() {
		return name().toLowerCase(Locale.ROOT);
	}
}
