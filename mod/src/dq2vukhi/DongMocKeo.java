package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Móc Kéo: kéo con đang nhìn về trước mặt; con quá nặng thì kéo mình tới nó. */
public final class DongMocKeo implements Dong {
	/** Dừng cách nhau chừng này khối để còn chỗ vung vũ khí. */
	private static final double DUNG_CACH = 1.8;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		double tam = Math.min(d.p().so("tam"), DongLaoChem.TAM_QUET);
		LivingEntity e = nham(p, tam);
		if (e == null) {
			Chu.nhanh(p, "Nhìn thẳng vào quái trong " + (int) tam + " khối để móc", ChatFormatting.GRAY);
			return false;
		}
		boolean trum = DongLaoChem.laTrum(e);
		boolean nang = e.isPassenger() || nang(trum, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), e.getBbWidth(), e.getBbHeight());
		if (nang && p.isPassenger()) {
			Chu.nhanh(p, "Con này quá nặng, xuống thú cưỡi để tự đu tới", ChatFormatting.GRAY);
			return false;
		}
		Vec3 a = DongLaoChem.giua(p), b = DongLaoChem.giua(e);
		int diem = Math.clamp((int) (a.distanceTo(b) * 2), 4, 32);
		for (int i = 1; i <= diem; i++) DongLaoChem.hat(w, d.he().hat(), a.lerp(b, (double) i / diem), 1, 0.02);
		DongLaoChem.tieng(w, a, d, 0.8F);
		// đánh trước rồi mới đặt vận tốc, nếu không cú hất lùi của đòn đè mất lực kéo
		GayDon.don(p, e, GayDon.goc(p) * d.p().so("he"));
		if (trum) DongLaoChem.cham(p, e);
		if (nang) {
			Chu.nhanh(p, "Nó nặng quá, móc kéo bạn tới chỗ nó", ChatFormatting.GRAY);
			DongLaoChem.day(p, vanToc(e.position().subtract(p.position()), DUNG_CACH + e.getBbWidth() / 2));
			Nhip2.lap(1, 20, i -> {
				if (!DongLaoChem.conDuoc(p, w)) return false;
				p.resetFallDistance();
				return i < 5 || !p.onGround();
			});
		} else if (e.isAlive()) {
			e.setDeltaMovement(vanToc(p.position().subtract(e.position()), DUNG_CACH));
			e.needsSync = true;
		}
		return true;
	}

	/** Con gần nhất nằm trên đường nhìn, trong tầm và không bị tường che. */
	static @Nullable LivingEntity nham(ServerPlayer p, double tam) {
		Vec3 mat = p.getEyePosition(), nhin = p.getLookAngle();
		LivingEntity chon = null;
		double gan = Double.MAX_VALUE;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(Math.min(tam, DongLaoChem.TAM_QUET)), x -> GayDon.duoc(p, x))) {
			double t = doc(mat, nhin, DongLaoChem.giua(e), Math.max(e.getBbWidth(), e.getBbHeight()) / 2 + 0.4, tam);
			if (t >= 0 && t < gan && p.hasLineOfSight(e)) {
				chon = e;
				gan = t;
			}
		}
		return chon;
	}

	// ---- tính toán, thử được ngoài game

	/** Khoảng cách dọc tia nhìn tới mục tiêu tâm c bán kính r; -1 khi nhìn lệch, ở sau lưng hoặc ngoài tầm. */
	static double doc(Vec3 mat, Vec3 nhin, Vec3 c, double r, double tam) {
		Vec3 toi = c.subtract(mat);
		double t = toi.dot(nhin);
		if (t < 0 || t > tam + r) return -1;
		return toi.subtract(nhin.scale(t)).length() <= r ? t : -1;
	}

	/** Quá nặng để kéo: trùm, con gần như không thể đẩy, con to xác. Không xét máu: độ khó nhân máu cả quái thường. */
	static boolean nang(boolean trum, double khangDay, double rong, double cao) {
		return trum || khangDay >= 0.5 || rong > 2 || cao > 3;
	}

	/** Vận tốc ném một thân đi theo độ lệch d, dừng cách đích "cach" khối; đi xa thì nhanh hơn nhưng có trần. */
	static Vec3 vanToc(Vec3 d, double cach) {
		double ngang = Math.hypot(d.x, d.z);
		double cao = Math.clamp(0.35 + d.y * 0.09, 0.2, 1.1);
		if (ngang < 1e-6) return new Vec3(0, cao, 0);
		double v = Math.min(Math.max(0, ngang - cach) / 6, 2.2);
		return new Vec3(d.x / ngang * v, cao, d.z / ngang * v);
	}
}
