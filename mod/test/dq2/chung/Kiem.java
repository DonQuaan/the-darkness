package chung;

import dq2nen.Kho2;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/** Đồ dùng chung của bài thử ngoài game. Mỗi tệp Thu*.java có main, gọi Kiem.xong() ở cuối (mã thoát khác 0 khi có dòng HONG). */
public final class Kiem {
	private static final PrintStream RA = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
	private static int dat, hong;

	private Kiem() {}

	public static void dung(String y, boolean dung, Object thay) {
		if (dung) dat++;
		else hong++;
		RA.println((dung ? "DAT  " : "HONG ") + y + " (" + thay + ")");
	}

	public static void gan(String y, double thay, double can, double lech) {
		dung(y, Math.abs(thay - can) <= lech, thay + ", can " + can);
	}

	public interface Viec {
		void chay() throws Exception;
	}

	/** Đòi viec ném lỗi. */
	public static void nem(String y, Viec v) {
		try {
			v.chay();
			dung(y, false, "khong nem");
		} catch (Exception e) {
			dung(y, true, e.getMessage());
		}
	}

	/** Nạp sổ đăng ký của game (món, khối, thực thể); khoảng 3,5 giây. Chỉ gọi khi bài thử đụng lớp net.minecraft. */
	public static void moGame() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** Nạp dữ liệu thật ở mod/res/dq2 (đường dẫn do chay_thu_goi.sh truyền). */
	public static void moKho() {
		Kho2.nap(Path.of(System.getProperty("dq2.res")));
	}

	public static void xong() {
		RA.println("TONG: " + dat + " dat, " + hong + " hong");
		System.exit(hong > 0 || dat == 0 ? 1 : 0);
	}
}
