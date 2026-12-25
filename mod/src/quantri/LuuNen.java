package quantri;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Khi tự lưu, game gốc bắt luồng chính đứng chờ ổ đĩa ghi xong (đo với 10 người: 0,4 giây mỗi 3 phút, 7/10 là chờ).
 * Trong lúc chụp bản lưu, các chỗ chờ đó được gom vào đây để luồng sao lưu chờ thay; dữ liệu đã được chụp xong trước khi game chạy tiếp.
 * Mọi lần lưu khác (tắt server, /save-all) vẫn chờ như gốc.
 */
public final class LuuNen {
	private static List<CompletableFuture<?>> cho; // chỉ luồng game đọc, ghi
	private static Thread luong;

	private LuuNen() {}

	static void mo() {
		cho = new ArrayList<>();
		luong = Thread.currentThread();
	}

	static CompletableFuture<Void> dong() {
		var ds = cho.toArray(CompletableFuture[]::new);
		cho = null;
		return CompletableFuture.allOf(ds);
	}

	/** true: đã nhận chờ hộ, người gọi không phải đợi nữa. */
	public static boolean choHo(CompletableFuture<?> f) {
		if (cho == null || Thread.currentThread() != luong) return false;
		cho.add(f);
		return true;
	}
}
