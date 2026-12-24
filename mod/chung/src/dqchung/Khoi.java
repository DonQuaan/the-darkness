package dqchung;

import java.util.ArrayList;
import java.util.List;

/** Một khối trong màn hình chung. Màu là tên màu chat ("gold", "green", "gray"...). */
public final class Khoi {
	final String loai;
	final String chu;
	final Double tyLe;
	String mau;
	String mon;
	final List<Nut> nut = new ArrayList<>();

	private Khoi(String loai, String chu, Double tyLe) {
		this.loai = loai;
		this.chu = chu;
		this.tyLe = tyLe;
	}

	/** Thẻ (ô nổi bật có nút). */
	public static Khoi the(String chu) {
		return new Khoi("the", chu, null);
	}

	/** Một dòng chữ. */
	public static Khoi dong(String chu) {
		return new Khoi("dong", chu, null);
	}

	/** Thanh tiến độ, tyLe từ 0 tới 1. */
	public static Khoi thanh(String chu, double tyLe) {
		return new Khoi("thanh", chu, Double.isNaN(tyLe) ? 0 : Math.max(0, Math.min(1, tyLe)));
	}

	/** Một mục trong danh sách. */
	public static Khoi muc(String chu) {
		return new Khoi("muc", chu, null);
	}

	public Khoi mau(String mau) {
		this.mau = mau;
		return this;
	}

	/** Biểu tượng vật phẩm, ví dụ "minecraft:oak_log". */
	public Khoi mon(String id) {
		mon = id;
		return this;
	}

	public Khoi nut(String id, String chu) {
		return nut(new Nut(id, chu));
	}

	public Khoi nut(Nut n) {
		nut.add(n);
		return this;
	}
}
