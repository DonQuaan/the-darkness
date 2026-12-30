package dqchung;

import java.util.concurrent.CompletableFuture;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;

/**
 * Nền chung của các hệ từ 1.5: đăng ký ở entrypoint main nên chạy cả trên server riêng lẫn server tích hợp của chơi đơn.
 * Mỗi phần tự đăng ký sự kiện của mình trong dangKy(); không phần nào ở đây được dựa vào hạ tầng của một server riêng.
 */
public final class NenChung implements ModInitializer {
	@Override
	public void onInitialize() {
		TranCao.dangKy(); // đứng đầu: thế giới mở bằng trần thấp hơn thì phải dừng trước mọi việc khác
		HoSo.dangKy();
		SuatTai.dangKy();
		ThoiQuen.dangKy();
		AnhDem.dangKy();
		dqkhu.DqKhu.dangKy();
		dqlinh.DqLinh.dangKy();
		dqmaiam.DqMaiAm.dangKy();
		dqcosu.DqCoSu.dangKy();
		dqcuudao.DqCuuDao.dangKy();
		CongThuc.dangKy();
		dqdathat.DqDatHat.dangKy();
		dq2nen.Khoi2.main(); // trước choiDon: công tắc và lệnh của 2.0 phải có mặt khi dựng cây lệnh
		choiDon();
	}

	/** Hoàn thành khi mọi việc ghi đĩa đã xếp tới giờ chạy xong; dùng lúc lưu thế giới để sổ nằm chung bản lưu với chunk và túi đồ. */
	public static CompletableFuture<Void> diaXong() {
		CompletableFuture<Void> f = new CompletableFuture<>();
		Dia.sau(() -> f.complete(null));
		return f;
	}

	/** Chơi đơn: entrypoint server không chạy nên công tắc và lệnh người chơi được mở ở đây. */
	private static void choiDon() {
		if (FabricLoader.getInstance().getEnvironmentType() != EnvType.CLIENT) return;
		ManHinh.lenhBam();
		Ten2.dangKy(); // server riêng thì DqChung đăng ký
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			if (!s.isDedicatedServer()) CongTac.mo(s);
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			if (moi != Commands.CommandSelection.INTEGRATED) return;
			CongTac.lenh(d);
			LenhChoi.lenh(d);
		});
	}
}
