package duongham;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Phần phía người chơi: cấu hình, màn hình chung (phím G), mẹo trên vật phẩm. Không nối ra ngoài, không đọc ghi gì ngoài thư mục config của game. */
public final class DqClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		CauHinh.doc(FabricLoader.getInstance().getConfigDir().resolve("duongham.json"));
		Goi.khoiDong();
		Phim.khoiDong();
		MeoDo.khoiDong();
		dq2nen.Khoi2.client();
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> CleanChat.reset());
	}
}
