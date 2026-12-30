package dq2nen.loi;

/** Trần theo giờ chơi, gói vào một số: giờ thứ mấy x một triệu + đã nhận trong giờ ấy. Thuần Java. */
public final class TranGio {
	private static final long O = 1_000_000;

	private TranGio() {}

	/** Được nhận bao nhiêu trong số so xin thêm. */
	public static int duoc(long cu, int gio, int so, int tran) {
		return (int) Math.max(0, Math.min(so, tran - da(cu, gio)));
	}

	public static long moi(long cu, int gio, int nhan) {
		return (gio + 1L) * O + da(cu, gio) + nhan;
	}

	private static long da(long cu, int gio) {
		return cu / O == gio + 1L ? cu % O : 0;
	}
}
