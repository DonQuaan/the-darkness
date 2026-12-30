package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Nhảy Đập: bật lên với lực "cao", qua đỉnh thì cắm xuống, chạm đất đánh và hất mọi con trong "ban_kinh". */
public final class DongNhayDap implements Dong {
	/** Quá từng này tick chưa chạm đất thì bỏ chiêu (đang bay, mắc trên dây leo). */
	private static final int HAN = 60;
	/** Từng này tick mà chân chưa rời đất (trần thấp, bị giữ) thì nện ngay tại chỗ. */
	static final int KHONG_ROI = 20;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		if (!p.onGround() || p.isPassenger() || p.isInWater()) {
			Chu.nhanh(p, "Đứng trên mặt đất mới bật lên được", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		double cao = d.p().so("cao"), r = d.p().so("ban_kinh"), dame = GayDon.goc(p) * d.p().so("he");
		Vec3 huong = DongLaoChem.huongNgang(p.getLookAngle(), p.getYRot());
		DongLaoChem.day(p, huong.scale(0.35).add(0, cao, 0));
		DongLaoChem.tieng(w, p.position(), d, 1.2F);
		double batDau = p.getY();
		// dinh, đã rời đất, đã cắm xuống
		double[] dinh = {batDau};
		boolean[] roi = {false}, cam = {false};
		Nhip2.lap(1, HAN, i -> {
			if (!DongLaoChem.conDuoc(p, w) || p.isInWater()) return false;
			p.resetFallDistance();
			double y = p.getY();
			if (!p.onGround() || y > batDau + 0.5) roi[0] = true;
			DongLaoChem.hat(w, d.he().hat(), p.position(), 4, 0.2);
			if (chamDat(i, roi[0], p.onGround())) {
				nen(d, w, r, dame);
				return false;
			}
			if (!cam[0] && roi[0] && i >= 4 && y < dinh[0] - 0.05) {
				cam[0] = true;
				DongLaoChem.day(p, new Vec3(0, -1.5, 0));
				DongLaoChem.vong(w, d.he().hat(), p.position().add(0, batDau - y, 0), r);
			}
			dinh[0] = Math.max(dinh[0], y);
			return true;
		});
		return true;
	}

	private static void nen(Dung d, ServerLevel w, double r, double dame) {
		ServerPlayer p = d.nguoi();
		Vec3 tam = p.position();
		DongLaoChem.vong(w, d.he().hat(), tam, r);
		DongLaoChem.vong(w, ParticleTypes.CRIT, tam, r / 2);
		DongLaoChem.hat(w, ParticleTypes.EXPLOSION, tam.add(0, 0.3, 0), 1, 0);
		DongLaoChem.tieng(w, tam, d, 0.6F);
		for (LivingEntity e : DongLaoChem.quanh(p, tam, tam, r, p::hasLineOfSight)) {
			if (!GayDon.don(p, e, dame) || !e.isAlive()) continue;
			if (DongLaoChem.laTrum(e)) DongLaoChem.cham(p, e);
			else if (!e.isPassenger() && !DongMocKeo.nang(false, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), e.getBbWidth(), e.getBbHeight())) {
				Vec3 v = e.getDeltaMovement();
				e.setDeltaMovement(v.x, 0.45, v.z);
				e.needsSync = true;
			}
		}
	}

	/** Lúc nện: đã rời đất thì đợi chạm đất lại; chưa rời được thì hết KHONG_ROI tick là nện. */
	static boolean chamDat(int i, boolean daRoi, boolean dangDat) {
		return daRoi ? dangDat : i >= KHONG_ROI;
	}
}
