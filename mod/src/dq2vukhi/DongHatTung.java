package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.Nhip2;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Cứ đủ số nhát thì hất kẻ vừa trúng lên không. Trùm, kẻ đang được giữ chỗ, con quá to hay quá nặng không bay, chỉ chậm lại một chút. */
public final class DongHatTung implements Dong {
	/** nho: [0] số nhát đã đếm, [1] tick của nhát đếm gần nhất cộng 1. */
	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		ServerPlayer p = d.nguoi();
		if (!GayDon.duoc(p, nan) || !toiLuot(d.nho(), Nhip2.tick(), d.p().nguyen("moi"))) return;
		DongGaiChong.hien(nan, d.he(), 16, 0.8f);
		// cùng một cách xét "trùm" và "quá nặng" với các dòng kéo, hất khác, kể cả Wither, Warden, Rồng
		if (khongBay(DongLaoChem.laTrum(nan), nan.isPassenger(), nan.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), nan.getBbWidth(), nan.getBbHeight())) {
			DongLaoChem.cham(p, nan);
			return;
		}
		double luc = d.p().so("luc");
		// đợi một tick để lực đẩy lùi của chính nhát này xong rồi mới hất, không thì bị nó đè mất
		Nhip2.sau(1, () -> {
			if (!DongGaiChong.conDanh(p, nan)) return;
			Vec3 v = nan.getDeltaMovement();
			nan.setDeltaMovement(v.x, luc, v.z);
			nan.needsSync = true;
		});
	}

	/** Đếm một nhát; true ở nhát thứ moi. Nhiều kẻ trúng trong cùng một tick (quét ngang) chỉ tính một nhát. */
	static boolean toiLuot(double[] n, int nay, int moi) {
		if (n[1] == nay + 1) return false;
		n[1] = nay + 1;
		if (++n[0] < moi) return false;
		n[0] = 0;
		return true;
	}

	/** Không hất được: trùm, con đang cưỡi con khác, con gần như không thể đẩy, con to xác. */
	static boolean khongBay(boolean trum, boolean dangCuoi, double khangDay, double rong, double cao) {
		return dangCuoi || DongMocKeo.nang(trum, khangDay, rong, cao);
	}
}
