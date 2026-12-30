package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Chuột phải để lại một vùng dưới chân: mỗi NHIP tick, kẻ đứng trong đó ăn một đòn theo hệ. Dụ quái vào thì lợi. */
public final class DongVungHe implements Dong {
	static final int NHIP = 10;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		Vec3 tam = p.position();
		He he = d.he();
		double r = d.p().so("ban_kinh"), dame = GayDon.goc(p) * d.p().so("he");
		DongNoLan.vongHat(w, he, tam, r);
		w.playSound(null, tam.x, tam.y, tam.z, he.tieng(), SoundSource.PLAYERS, 1f, 0.9f);
		Nhip2.lap(NHIP, soNhip(d.p().nguyen("lau")), i -> {
			if (!DongNoLan.conDo(p, w) || !w.isLoaded(BlockPos.containing(tam))) return false;
			DongNoLan.vongHat(w, he, tam, r);
			w.sendParticles(he.hat(), tam.x, tam.y + 0.2, tam.z, 6, r / 2, 0.1, r / 2, 0.01);
			if (i % 2 == 1) w.playSound(null, tam.x, tam.y, tam.z, he.tieng(), SoundSource.PLAYERS, 0.4f, 1.1f);
			for (LivingEntity e : trong(w, p, tam, r)) DongNoLan.danhPhu(p, e, dame);
			return true;
		});
		return true;
	}

	/** Số nhịp gây đòn trong lau tick, ít nhất một. */
	static int soNhip(int lau) {
		return Math.max(1, lau / NHIP);
	}

	/** Cách tâm (dx, dz) theo mặt ngang có nằm trong vùng bán kính r không. */
	static boolean trongVung(double dx, double dz, double r) {
		return dx * dx + dz * dz <= r * r;
	}

	private static List<LivingEntity> trong(ServerLevel w, ServerPlayer p, Vec3 tam, double r) {
		AABB hop = new AABB(tam.x - r, tam.y - 1, tam.z - r, tam.x + r, tam.y + 2.5, tam.z + r);
		List<LivingEntity> ds = w.getEntitiesOfClass(LivingEntity.class, hop, e -> GayDon.duoc(p, e) && trongVung(e.getX() - tam.x, e.getZ() - tam.z, r));
		return DongNoLan.ganNhat(ds, e -> e.distanceToSqr(tam), DongNoLan.TRAN_MUC_TIEU);
	}
}
