package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import net.minecraft.ChatFormatting;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Kéo lại gần: thấy người đứng xa trong "tam" khối thì khựng lại, căng một dây hạt tới người ấy rồi giật về phía mình với sức "luc",
 * mỗi "nhip" tick một lần. Lúc dây đang căng, nấp sau vật cản hoặc chạy ra ngoài tầm là thoát.
 */
public final class NetKeoGan implements Net {
	private static final int KHUNG = 20;
	/** Đã đứng gần hơn thế này thì không cần kéo. */
	static final double GAN = 4.5;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		// nho[0]: tick sớm nhất được kéo lần sau
		if (nay < c.nho[0] || NetGiuKhoangCach.boQua(m) || NetGiuKhoangCach.dangKhung(m)) return;
		double tam = c.p.so("tam");
		ServerPlayer p = NetGiuKhoangCach.mucTieu(c, tam);
		if (p == null || p.isPassenger() || !trongTam(m.distanceTo(p), tam) || !m.hasLineOfSight(p)) return;
		c.nho[0] = nay + c.p.nguyen("nhip");
		ServerLevel w = c.w();
		NetGiuKhoangCach.khung(m, KHUNG);
		m.getLookControl().setLookAt(p, 60, 60);
		w.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.EVOKER_PREPARE_ATTACK, SoundSource.HOSTILE, 1.1f, 1.2f);
		w.playSound(null, p.getX(), p.getY(), p.getZ(), c.he.tieng(), SoundSource.HOSTILE, 0.8f, 1.4f);
		Chu.nhanh(p, "Sắp bị lôi đi! Nấp sau vật cản hoặc chạy khỏi tầm.", ChatFormatting.GOLD);
		Nhip2.lap(4, KHUNG / 4, i -> {
			if (!conKeoDuoc(m, p, w)) return false;
			m.getNavigation().stop();
			// đang nấp hay đã ra ngoài tầm thì dây biến mất, để biết là mình đang thoát
			if (dayToi(m, p, tam)) day(c, p);
			return true;
		});
		Nhip2.sau(KHUNG + 1, () -> {
			if (!conKeoDuoc(m, p, w) || DqQuai2.dangOm(m) || !Bat.co("nd.quai") || NetGiuKhoangCach.boQua(m) || !dayToi(m, p, tam)) return;
			keo(c, p);
		});
	}

	static boolean trongTam(double xa, double tam) {
		return xa >= GAN && xa <= tam;
	}

	/** Vận tốc đặt lên người bị kéo; (dx, dy, dz) chỉ từ người tới quái. Ở gần thì kéo nhẹ hơn để không bay quá đầu nó. */
	static double[] vanTocKeo(double dx, double dy, double dz, double luc) {
		double ngang = Math.hypot(dx, dz);
		double cao = Math.max(0.25, Math.min(0.6, 0.35 + dy * 0.05));
		if (ngang < 1e-4) return new double[] {0, cao, 0};
		double v = Math.min(luc, ngang * 0.2);
		return new double[] {dx / ngang * v, cao, dz / ngang * v};
	}

	private static boolean conKeoDuoc(Mob m, ServerPlayer p, ServerLevel w) {
		return m.isAlive() && !m.isRemoved() && m.level() == w && p.level() == w && !p.hasDisconnected() && NetGiuKhoangCach.danhDuoc(p);
	}

	/** Dây còn tới được người: không ngồi trên gì, chưa ra quá tầm, không bị vật cản che. */
	private static boolean dayToi(Mob m, ServerPlayer p, double tam) {
		return !p.isPassenger() && m.distanceTo(p) <= tam + 1 && m.hasLineOfSight(p);
	}

	/** Dây hạt từ quái tới người. */
	private static void day(Con c, ServerPlayer p) {
		Mob m = c.m;
		Vec3 a = m.position().add(0, m.getBbHeight() * 0.6, 0), b = p.position().add(0, p.getBbHeight() * 0.5, 0);
		for (int i = 1; i < 12; i++) {
			Vec3 o = a.lerp(b, i / 12.0);
			c.w().sendParticles(c.he.hat(), o.x, o.y, o.z, 1, 0, 0, 0, 0);
		}
	}

	private static void keo(Con c, ServerPlayer p) {
		Mob m = c.m;
		double[] v = vanTocKeo(m.getX() - p.getX(), m.getY() - p.getY(), m.getZ() - p.getZ(), c.p.so("luc"));
		Vec3 toc = new Vec3(v[0], v[1], v[2]);
		p.setDeltaMovement(toc);
		if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), toc));
		day(c, p);
		c.w().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.HOSTILE, 1.2f, 0.6f);
	}
}
