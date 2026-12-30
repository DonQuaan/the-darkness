package dq2vukhi;

import dq2nen.Chu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Soi Quái: chuột phải thì những con quái gần nhất quanh mình sáng viền, nhìn thấy xuyên tường cho tới khi hết soi. */
public final class DongSoiQuai implements Dong {
	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		ServerLevel w = p.level();
		Vec3 tam = DongLaoChem.giua(p);
		List<LivingEntity> ds = DongLaoChem.quanh(p, tam, tam, banKinh(d.p().so("ban_kinh")));
		if (ds.isEmpty()) {
			Chu.nhanh(p, "Quanh đây không có quái", ChatFormatting.GRAY);
			return false;
		}
		int lau = d.p().nguyen("lau");
		for (LivingEntity e : ds) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, lau, 0, false, false), p);
			DongLaoChem.hat(w, d.he().hat(), DongLaoChem.giua(e), 8, 0.3);
		}
		DongLaoChem.vong(w, d.he().hat(), p.position(), 2);
		DongLaoChem.tieng(w, tam, d, 1.5F);
		Chu.nhanh(p, "Lộ diện " + ds.size() + " con quái, nhìn các viền sáng", ChatFormatting.YELLOW);
		return true;
	}

	/** Bán kính thật sự quét: số trong tệp, không quá tầm quét chung của các dòng. */
	static double banKinh(double khai) {
		return Math.clamp(khai, 0, DongLaoChem.TAM_QUET);
	}
}
