package dqchung;

import net.fabricmc.api.ModInitializer;

/**
 * Nền chung của các hệ từ 1.5: đăng ký ở entrypoint main nên chạy cả trên server riêng lẫn server tích hợp của chơi đơn.
 * Mỗi phần tự đăng ký sự kiện của mình trong dangKy(); không phần nào ở đây được dựa vào hạ tầng của một server riêng.
 */
public final class NenChung implements ModInitializer {
	@Override
	public void onInitialize() {
		HoSo.dangKy();
		SuatTai.dangKy();
		ThoiQuen.dangKy();
	}
}
