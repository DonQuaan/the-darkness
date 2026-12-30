package dq2quai;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Mạnh trong mưa: ướt (dính mưa hoặc ngâm nước) thì nước bắn quanh người, máu tự liền và đòn nặng hơn. Dụ lên chỗ khô, vào dưới mái hay chờ
 * tạnh là hết.
 */
public final class NetManhMua implements Net {
	static final Identifier DANH = Identifier.fromNamespaceAndPath("dq2", "net_mua_danh");

	/** nho[0]: đang ướt. */
	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		ServerLevel w = c.w();
		if (NetLaoToi.dangCuoi(m) || !m.isInWaterOrRain()) {
			if (c.nho[0] == 0) return;
			c.nho[0] = 0;
			NetManhDem.go(m, DANH, Attributes.ATTACK_DAMAGE);
			return;
		}
		NetManhDem.congDanh(m, DANH, c.p.so("gay"));
		if (c.nho[0] == 0) {
			c.nho[0] = 1;
			NetLaoToi.keu(w, m.position(), SoundEvents.GENERIC_SPLASH, 1.2f, 0.6f);
		}
		w.sendParticles(ParticleTypes.SPLASH, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 16, 0.35, 0.2, 0.35, 0.02);
		float hoi = luongHoi(m.getMaxHealth(), c.p.so("hoi"), DqQuai2.CHU_KY);
		if (hoi > 0 && m.getHealth() < m.getMaxHealth()) {
			m.heal(hoi);
			w.sendParticles(ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + m.getBbHeight() * 0.6, m.getZ(), 5, 0.4, 0.4, 0.4, 0);
		}
	}

	@Override
	public void danhTrung(Con c, LivingEntity nan, float st) {
		if (c.nho[0] != 0) NetManhDem.boi(c, nan, st, c.p.so("gay"));
	}

	/** Máu hồi mỗi lượt xét: tỉ lệ máu tối đa mỗi giây, chia theo số tick giữa hai lượt. */
	static float luongHoi(double mauToiDa, double tiLeMoiGiay, int tick) {
		return (float) (mauToiDa * tiLeMoiGiay * tick / 20);
	}
}
