package dqcuudao;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

/** Viễn Du: mẫu di chuyển mỗi giây của người đã khai mở. Chỉ nằm trong RAM. */
final class BuocChan {
	private static final int NHO = 256;
	private static final double DICH_CHUYEN = 64;

	private record O(String chieu, long chunk) {}

	private static final class Dau {
		String chieu;
		Vec3 cho;
		/** Chunk đã qua, cũ nhất đứng đầu. */
		final LinkedHashSet<O> qua = new LinkedHashSet<>();
	}

	private static final Map<UUID, Dau> DAU = new HashMap<>();

	private BuocChan() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> DAU.clear());
	}

	static void quen(UUID id) {
		DAU.remove(id);
	}

	static void giay(ServerPlayer p) {
		Dau d = DAU.computeIfAbsent(p.getUUID(), k -> new Dau());
		String chieu = p.level().dimension().identifier().toString();
		Vec3 cho = p.position();
		boolean lien = chieu.equals(d.chieu) && cho.distanceToSqr(d.cho) <= DICH_CHUYEN * DICH_CHUYEN;
		d.chieu = chieu;
		d.cho = cho;
		O o = new O(chieu, (long) (p.getBlockX() >> 4) << 32 | (p.getBlockZ() >> 4) & 0xFFFFFFFFL);
		boolean moi = !d.qua.remove(o);
		d.qua.add(o);
		if (d.qua.size() > NHO) d.qua.removeFirst();
		if (!moi || !lien) return;
		Entity xe = p.getVehicle();
		if (xe instanceof AbstractMinecart) return;
		if (xe instanceof AbstractBoat) cong(p, Dao.VIENDU, "thuyen", "thuyen");
		else if (xe instanceof LivingEntity) cong(p, Dao.NGUTHU, "cuoi", "cuoi");
		else if (p.isFallFlying()) cong(p, Dao.VIENDU, "bay", "bay");
		else if (p.isSwimming() || p.isUnderWater() || p.isInWater() && !p.onGround()) cong(p, Dao.NGUAN, "boi", "boi");
		else cong(p, Dao.VIENDU, "di", "di");
	}

	private static void cong(ServerPlayer p, Dao d, String loai, String khoa) {
		TuVi.cong(p, d, loai, CauHinh.diem(d, khoa), false);
	}
}
