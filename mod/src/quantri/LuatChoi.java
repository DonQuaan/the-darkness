package quantri;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

/** Đăng ký các luật chơi riêng (giáp hên xui, độ khó, cân bằng, dân làng). Tách khỏi Bridge để thiếu BRIDGE_TOKEN vẫn chạy. */
public final class LuatChoi implements DedicatedServerModInitializer {
	@Override
	public void onInitializeServer() {
		DonTheGioi.run(); // phải trước khi thế giới được nạp
		Skin.dangKy();
		DiChuyen.dangKy(); // /nha phải có trong LenhChoi trước khi dựng cây lệnh
		TuKiemG4.khoiDong();
		TuKiemSoat.khoiDong();
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			CanBang.doc();
			VungBaoVe.doc();
			VungBaoVe.moNha(s);
		});
		ServerLifecycleEvents.SERVER_STARTED.register(DoKho::mo);
		ServerLifecycleEvents.SERVER_STARTED.register(TimBoss::mo);
		TimBoss.dangKy();
		// màn "Của tôi" (mod dqduan) hỏi bậc riêng qua ObjectShare, không cần jar của nhau
		net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare().put("dqquantri:bacCua", (java.util.function.ToIntFunction<ServerPlayer>) DoKho::bacCua);
		ManGiap.dangKy();
		ChuanDo.coGiap = true;
		TenCongTrinh.dangKy();
		GioiHanLenh.dangKy();
		SinhChunk.dangKy();
		TuKiemLenh.dangKy();
		ServerLifecycleEvents.SERVER_STARTED.register(DonTheGioi::datDiemHoiSinh);
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 20 != 0) return;
			DoKho.moiGiay(s);
			VungBaoVe.moiGiay(s);
			for (ServerPlayer p : s.getPlayerList().getPlayers()) HieuUngGiap.moiGiay(p);
		});
		ServerEntityEvents.EQUIPMENT_CHANGE.register((e, o, cu, moi) -> {
			if (e instanceof ServerPlayer p && o.isArmor()) HieuUngGiap.capNhat(p);
		});
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			CanBang.khiVaoTheGioi(e);
			DanLang.khiVaoTheGioi(e);
			VungBaoVe.khiVaoTheGioi(e);
		});
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> {
			DoKho.lenh(d);
			TimBoss.lenh(d);
			TuKiem.lenh(d);
			TuKiemG4.lenh(d);
			TuKiemKho.lenh(d);
			TuKiemTienDo.lenh(d);
			TuKiemWeb.lenh(d);
			TuKiemGhep.lenh(d);
			TuKiemSoat.lenh(d);
		});
	}
}
