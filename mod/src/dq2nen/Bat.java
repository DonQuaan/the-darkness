package dq2nen;

import dqchung.CongTac;

/** Công tắc của 2.0. Khác CongTac.bat: khoá CHƯA KHAI thì coi là tắt, nên gõ sai tên khoá không làm hệ tự bật. */
public final class Bat {
	private Bat() {}

	public static boolean co(String khoa) {
		return CongTac.coKhoa(khoa) && CongTac.bat(khoa);
	}
}
