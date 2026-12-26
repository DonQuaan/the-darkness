package duongham;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Server đang nối có phải "server nhà" không, tức server chạy đúng mod này: chỉ ở đó mới bật cảm giác bay, khung chat gọn, lời nhắc máy chậm.
 * Mặc định: server có nhận kênh màn hình chung (dq:mo). Một bản dựng khác có thể thay cách xét bằng {@link #dat}.
 */
public final class ServerNha {
	/** Cách xét, gọi ở luồng của game. */
	public interface Cach {
		/** Lần kết nối hiện tại là tới server nhà. */
		boolean dangVao();

		/** Tên máy chủ này (chữ thường, không kèm cổng) là server nhà. */
		boolean laNha(String tenMay);
	}

	private static final Cach THEO_KENH = new Cach() {
		@Override
		public boolean dangVao() {
			try {
				return ClientPlayNetworking.canSend(Goi.GoiMo.TYPE);
			} catch (IllegalStateException e) { // chưa vào thế giới nào
				return false;
			}
		}

		@Override
		public boolean laNha(String tenMay) {
			return dangVao();
		}
	};
	private static volatile Cach cach = THEO_KENH;

	private ServerNha() {}

	public static void dat(Cach c) {
		cach = c;
	}

	public static boolean dangVao() {
		return cach.dangVao();
	}

	public static boolean laNha(String tenMay) {
		return tenMay != null && cach.laNha(tenMay);
	}
}
