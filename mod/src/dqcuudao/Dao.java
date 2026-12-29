package dqcuudao;

import org.jspecify.annotations.Nullable;

/** Chín Đạo. Thứ tự KHÔNG bao giờ đổi sau khi phát hành (mặt nạ huyệt dựa vào nó), chỉ được thêm vào cuối. */
public enum Dao {
	KHAISON("khaison", "Khai Sơn"),
	SATPHAT("satphat", "Sát Phạt"),
	VIENDU("viendu", "Viễn Du"),
	KIENTAO("kientao", "Kiến Tạo"),
	DIENVIEN("dienvien", "Điền Viên"),
	HOATHUC("hoathuc", "Hoả Thực"),
	NGUAN("nguan", "Ngư Ẩn"),
	NGUTHU("nguthu", "Ngự Thú"),
	PHUKHI("phukhi", "Phù Khí");

	static final int CAP_TOI_DA = 30;

	public final String ma, ten;

	Dao(String ma, String ten) {
		this.ma = ma;
		this.ten = ten;
	}

	/** Cấp n cần 10n² điểm; kẹp 0..30. */
	static int cap(double diem) {
		return diem > 0 ? (int) Math.min(CAP_TOI_DA, Math.sqrt(diem / 10)) : 0;
	}

	static double diemCap(int cap) {
		return 10.0 * cap * cap;
	}

	static @Nullable Dao cua(String ma) {
		for (Dao d : values()) if (d.ma.equals(ma)) return d;
		return null;
	}
}
