package dqquai;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Quái mạnh yếu theo ngày, xác sống người chơi, pháo hoa Elytra. */
public final class DqQuai implements DedicatedServerModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("dqquai");

	@Override
	public void onInitializeServer() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> CauHinh.doc());
		ServerLifecycleEvents.SERVER_STARTED.register(Ngay::doc);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			XepHang.quenHet();
			XacSong.quenHet();
			TheEnd.quenHet();
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			try (var d = dqchung.DemMs.do_("quai")) {
				int t = s.getTickCount();
				var end = s.getLevel(net.minecraft.world.level.Level.END);
				if (end != null) TheEnd.moiTick(end, t);
				if (t % 1200 == 0) Ngay.doc(s);
				if (t % 20 != 0) return;
				Ngay.tinh(s);
				XepHang.moiGiay();
				XacSong.moiGiay();
			}
		});
		ServerEntityEvents.ALLOW_LOAD.register((e, w, lyDo, tuDia) -> XacSong.choVao(e, w));
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			XepHang.khiVao(e);
			XacSong.khiVao(e);
			TheEnd.khiVao(e);
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
			XepHang.khiRa(e);
			XacSong.khiRa(e);
			TheEnd.khiRa(e);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, nguon, st) -> {
			XepHang.truocDon(e, nguon, st);
			XacSong.truocDon(e, nguon);
			return true;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, nguon, goc, nhan, chan) -> XepHang.sauDon(e, nguon, nhan, chan));
		ServerLivingEntityEvents.AFTER_DEATH.register((e, nguon) -> {
			XepHang.khiChet(e, nguon);
			XacSong.khiChet(e, nguon);
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((cu, moi, p) -> XepHang.veThuong(moi)); // con mới không thừa hưởng hạng
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> TuKiem.lenh(d));
	}
}
