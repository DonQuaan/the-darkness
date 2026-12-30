package dq2vukhi;

import dq2nen.GayDon;
import dq2nen.He;
import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Đánh trúng một con thì con đứng gần nó nhất cũng ăn một phần đòn. nho: [0] tick chia gần nhất. */
public final class DongPhanDoi implements Dong {
	/** Một nhát quét trúng nhiều con vẫn chỉ chia một lần. */
	static final int GIAN = 5;

	@Override
	public void trung(Dung d, LivingEntity nan, DamageSource s, float st) {
		if (GayDon.duoc(d.nguoi(), nan)) chia(d, nan);
	}

	/** Nhát kết liễu không đi qua trung, nên vẫn chia đòn từ con vừa ngã. */
	@Override
	public void ha(Dung d, LivingEntity nan) {
		if (!GayDon.dang() && nan.level() == d.nguoi().level() && DongNoLan.laDich(nan)) chia(d, nan);
	}

	private static void chia(Dung d, LivingEntity nan) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		Vec3 tu = nan.getBoundingBox().getCenter();
		List<LivingEntity> gan = DongNoLan.quanh(w, p, tu, d.p().so("tam"), nan);
		if (gan.isEmpty() || !DongNoLan.nhip(d.nho(), 0, Nhip2.tick(), GIAN)) return;
		LivingEntity hai = gan.getFirst();
		double dame = GayDon.goc(p) * d.p().so("he");
		He he = d.he();
		Nhip2.sau(1, () -> {
			if (!DongNoLan.conDo(p, w) || !DongNoLan.danhPhu(p, hai, dame)) return;
			Vec3 den = hai.getBoundingBox().getCenter();
			// vệt hạt nối hai con cho thấy đòn đi đâu
			for (int i = 1; i <= 8; i++) {
				Vec3 c = tu.lerp(den, i / 8.0);
				w.sendParticles(he.hat(), c.x, c.y, c.z, 1, 0.02, 0.02, 0.02, 0);
			}
			w.playSound(null, den.x, den.y, den.z, he.tieng(), SoundSource.PLAYERS, 0.6f, 1.3f);
		});
	}
}
