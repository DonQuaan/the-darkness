package dq2quai;

import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ném vật: khựng lại giơ vật lên, ném theo đường cong xuống đúng chỗ người đang đứng lúc buông tay, có vòng hạt đánh dấu chỗ rơi. Vật chỉ là
 * hạt (không sinh thực thể): bước khỏi vòng là tránh được, khối đặc chắn đường thì vỡ tại đó, đứng sát chân nó thì nó không ném được.
 */
public final class NetNemVat implements Net {
	static final int KHUNG = 16;
	static final double GAN_NHAT = 3.5;
	/** Vật rơi trúng ai cách tâm chừng này khối (theo mặt ngang). */
	static final double BAN_KINH = 1.5;
	static final int BAY_IT = 16;
	private static final int BAY_NHIEU = 32;

	/** nho[0]: tick hết hồi. nho[1]: 0 là rảnh, khác 0 là tick muộn nhất phải thả chân. */
	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (c.nho[1] != 0) {
			if (nay >= c.nho[1]) NetLaoToi.ketThuc(c);
			return;
		}
		if (nay < c.nho[0] || NetLaoToi.boQua(m) || NetLaoToi.ban(m)) return;
		ServerPlayer p = NetLaoToi.mucTieu(c, c.p.so("tam"));
		// không thấy thì không giơ vật lên: khỏi ném vào tường, vào trần hang theo người ở phía bên kia
		if (p == null || !tamNem(Math.hypot(p.getX() - m.getX(), p.getZ() - m.getZ()), c.p.so("tam")) || !m.hasLineOfSight(p)) return;
		c.nho[0] = nay + c.p.nguyen("nhip");
		c.nho[1] = nay + KHUNG + 10;
		layDa(c, p);
	}

	private static void layDa(Con c, ServerPlayer p) {
		Mob m = c.m;
		ServerLevel w = c.w();
		boolean bay = m.isNoGravity() || m.isInWater();
		NetLaoToi.giuChan(m);
		NetLaoToi.baoBan(m, KHUNG);
		NetDayLui.ghim(m, KHUNG);
		NetLaoToi.keu(w, m.position(), c.he.tieng(), 1.5f, 1.4f);
		Nhip2.lap(2, KHUNG / 2, i -> {
			if (!NetLaoToi.song(m, w) || !NetLaoToi.danhDuoc(p, m)) {
				NetLaoToi.ketThuc(c);
				return false;
			}
			NetLaoToi.dungYen(m, bay);
			NetLaoToi.quay(m, p.position().subtract(m.position()));
			w.sendParticles(c.he.hat(), m.getX(), m.getY() + m.getBbHeight() + 0.5, m.getZ(), 8, 0.2, 0.2, 0.2, 0);
			if (i == KHUNG / 2 - 1) {
				NetLaoToi.ketThuc(c);
				nem(c, m.getEyePosition(), p.position().add(0, 0.2, 0));
			}
			return true;
		});
	}

	private static void nem(Con c, Vec3 dau, Vec3 dich) {
		Mob m = c.m;
		ServerLevel w = c.w();
		double ngang = Math.hypot(dich.x - dau.x, dich.z - dau.z), cao = doVong(ngang);
		int lau = tickBay(ngang);
		NetLaoToi.keu(w, dau, SoundEvents.WITCH_THROW, 1.4f, 0.8f);
		Nhip2.lap(1, lau, i -> {
			if (!NetLaoToi.song(m, w)) return false;
			Vec3 o = diem(dau, dich, cao, (i + 1.0) / lau);
			BlockPos b = BlockPos.containing(o);
			if (!w.isLoaded(b)) return false;
			VoxelShape khoi = w.getBlockState(b).getCollisionShape(w, b);
			if (!khoi.isEmpty() && khoi.bounds().move(b).contains(o)) {
				vo(c, diem(dau, dich, cao, (double) i / lau));
				return false;
			}
			if (i % 4 == 0) vong(c, dich);
			w.sendParticles(c.he.hat(), o.x, o.y, o.z, 6, 0.1, 0.1, 0.1, 0);
			w.sendParticles(ParticleTypes.CRIT, o.x, o.y, o.z, 3, 0.05, 0.05, 0.05, 0);
			boolean cham = i == lau - 1;
			for (ServerPlayer p : w.players()) cham |= NetLaoToi.danhDuoc(p, m) && p.getBoundingBox().inflate(0.3).contains(o);
			if (cham) vo(c, o);
			return !cham;
		});
	}

	/** Vòng ở chỗ vật sẽ rơi: bụi màu hệ cho thấy đúng mép (hạt riêng của hệ gai, hệ sương quá mờ), xen hạt của hệ. */
	private static void vong(Con c, Vec3 tam) {
		var bui = new DustParticleOptions(c.he.rgb(), 1.4f);
		for (int i = 0; i < 12; i++) {
			double x = tam.x + BAN_KINH * Math.cos(i * Math.PI / 6), z = tam.z + BAN_KINH * Math.sin(i * Math.PI / 6);
			c.w().sendParticles(bui, x, tam.y, z, 1, 0, 0, 0, 0);
			if (i % 2 == 0) c.w().sendParticles(c.he.hat(), x, tam.y, z, 1, 0, 0, 0, 0);
		}
	}

	private static void vo(Con c, Vec3 o) {
		Mob m = c.m;
		ServerLevel w = c.w();
		w.sendParticles(ParticleTypes.POOF, o.x, o.y + 0.2, o.z, 14, 0.4, 0.2, 0.4, 0.03);
		w.sendParticles(c.he.hat(), o.x, o.y + 0.2, o.z, 30, 0.6, 0.3, 0.6, 0.05);
		NetLaoToi.keu(w, o, SoundEvents.GOAT_RAM_IMPACT, 1, 1.4f);
		double st = DqQuai2.phanCon(m, c.p.so("st"));
		for (ServerPlayer p : List.copyOf(w.players())) {
			if (!NetLaoToi.danhDuoc(p, m) || !trongVung(p.getX() - o.x, p.getY() - o.y, p.getZ() - o.z)) continue;
			NetManhDem.donNem = true;
			try {
				DqQuai2.gay(m, p, st);
			} finally {
				NetManhDem.donNem = false;
			}
		}
	}

	// ---------- Phần tính ----------
	static boolean tamNem(double xaNgang, double tam) {
		return xaNgang >= GAN_NHAT && xaNgang <= tam;
	}

	/** Thời gian bay: xa hơn thì lâu hơn, luôn đủ để người đi bộ bước khỏi vòng. */
	static int tickBay(double xa) {
		return Math.max(BAY_IT, Math.min(BAY_NHIEU, (int) Math.round(xa * 1.6)));
	}

	/** Đỉnh đường cong cao hơn đường thẳng nối hai đầu chừng này khối. */
	static double doVong(double xa) {
		return Math.max(2, Math.min(4.5, xa * 0.25));
	}

	/** Điểm trên đường ném ở phần u (0 là tay ném, 1 là chỗ rơi). */
	static Vec3 diem(Vec3 dau, Vec3 dich, double cao, double u) {
		return dau.lerp(dich, u).add(0, 4 * cao * u * (1 - u), 0);
	}

	/** Chân người cách điểm vỡ (dx, dy, dz): trong vòng và không lệch tầng. */
	static boolean trongVung(double dx, double dy, double dz) {
		return dx * dx + dz * dz <= BAN_KINH * BAN_KINH && dy >= -2.2 && dy <= 1.5;
	}
}
