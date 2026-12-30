package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.Nhip2;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Ném Rồi Về: lưỡi vũ khí bay vòng ra theo hướng nhìn rồi lượn về tay; mỗi con trúng một lần lúc đi, một lần lúc về. */
public final class DongNemVe implements Dong {
	/** Khối mỗi tick, tính trên cả đường đi và về. */
	private static final double TOC = 1.4;
	private static final double RONG = 1.3;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		Vec3 huong = p.getLookAngle(), goc = p.getEyePosition().add(0, -0.3, 0);
		Vec3 ben = DongLaoChem.huongNgang(huong, p.getYRot()).yRot((float) (-Math.PI / 2));
		double tam = Math.min(d.p().so("tam"), DongLaoChem.TAM_QUET);
		// có tường chắn thì lưỡi quay đầu ở đó
		Vec3 chan = DongLaoChem.chamKhoi(p, goc, goc.add(huong.scale(tam)));
		double xa = chan == null ? tam : chan.distanceTo(goc);
		int so = soTick(xa);
		double dame = GayDon.goc(p) * d.p().so("he");
		// bit 1: đã trúng lúc đi, bit 2: đã trúng lúc về
		Map<UUID, Integer> daTrung = new HashMap<>();
		Vec3[] truoc = {goc};
		DongLaoChem.tieng(w, goc, d, 1.1F);
		Nhip2.lap(1, so, i -> {
			if (!DongLaoChem.conDuoc(p, w)) return false;
			double t = (i + 1.0) / so;
			Vec3 nay = diem(t, goc, p.getEyePosition().add(0, -0.3, 0), huong, ben, xa);
			int luot = t <= 0.5 ? 1 : 2;
			for (int k = 0; k < 4; k++) {
				double quay = i * 1.1 + k * Math.PI / 2;
				DongLaoChem.hat(w, d.he().hat(), nay.add(Math.cos(quay) * 0.5, 0, Math.sin(quay) * 0.5), 1, 0.02);
			}
			DongLaoChem.hat(w, ParticleTypes.CRIT, nay, 2, 0.1);
			for (LivingEntity e : DongLaoChem.quanh(p, truoc[0], nay, RONG, p::hasLineOfSight)) {
				Integer cu = daTrung.get(e.getUUID());
				if (cu == null && daTrung.size() >= DongLaoChem.TOI_DA) continue;
				int bit = cu == null ? 0 : cu;
				if ((bit & luot) != 0) continue;
				daTrung.put(e.getUUID(), bit | luot);
				GayDon.don(p, e, dame);
			}
			truoc[0] = nay;
			if (i == so - 1) DongLaoChem.tieng(w, nay, d, 1.5F);
			return true;
		});
		return true;
	}

	// ---- tính toán, thử được ngoài game

	static int soTick(double xa) {
		return Math.max(10, (int) Math.round(2 * xa / TOC));
	}

	/**
	 * Lưỡi ở đâu khi đã đi được phần t của đường (0 tới 1): ra xa nhất ở giữa đường, lệch một bên lúc đi và bên kia lúc về.
	 * Nửa sau gốc đường trôi dần theo người ném, nên t = 1 là về đúng tay dù người đã đi chỗ khác.
	 */
	static Vec3 diem(double t, Vec3 goc, Vec3 nguoi, Vec3 huong, Vec3 ben, double xa) {
		Vec3 day = t <= 0.5 ? goc : goc.lerp(nguoi, Math.min(1, (t - 0.5) * 2));
		double toi = xa * Math.sin(Math.PI * t), lech = Math.min(3, xa * 0.2) * Math.sin(2 * Math.PI * t);
		return day.add(huong.scale(toi)).add(ben.scale(lech));
	}
}
