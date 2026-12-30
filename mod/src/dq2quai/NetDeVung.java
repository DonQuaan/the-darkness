package dq2quai;

import dq2nen.He;
import dq2nen.Nhip2;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Để lại vũng: đi tới đâu rớt một vũng hạt mang màu của hệ, đứng trong đó thì đau. Vũng mới hiện một giây mới bắt đầu đau, nhảy qua hay bước
 * vòng đều được, và hạ con quái thì vũng tan. Vũng chỉ là hạt và phép đo khoảng cách, không đặt khối.
 */
public final class NetDeVung implements Net {
	/** Vũng được vẽ và xét mỗi chừng này tick. */
	static final int NHIP_VUNG = 10;
	/** Tuổi vũng (tick) trước khi bắt đầu gây đau. */
	static final int CHO_DAU = 20;
	/** Giãn cách ngắn nhất giữa hai vũng của một con, theo giờ và theo đường đi. */
	static final int HOI = 20;
	private static final double CACH = 1.5;
	/** Con đang bay hay nhảy thì vũng rơi xuống mặt đất cách chân không quá chừng này khối. */
	private static final double ROI = 4;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (NetDonTho.boQua(m) || m.isPassenger()) return;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		// loài hiền hay trung lập chỉ rải khi đã bị chọc
		if (l != null && !l.dich() && !(m.getTarget() instanceof Player) && !(m.getLastHurtByMob() instanceof Player)) return;
		Vec3 cho = choRoi(c.w(), m);
		if (cho != null && nenDe(c.nho, nay, m.getBlockX(), m.getBlockZ())) vung(c, cho);
	}

	/** Ngay chân con quái; đang lơ lửng (quỷ lửa bay, ếch đang nhảy) thì là mặt đất hay mặt nước bên dưới, cao quá thì thôi. */
	private static @Nullable Vec3 choRoi(ServerLevel w, Mob m) {
		if (m.onGround() || m.isInWater()) return m.position();
		var h = w.clip(new ClipContext(m.position(), m.position().add(0, -ROI, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, m));
		return h.getType() == HitResult.Type.MISS ? null : h.getLocation();
	}

	/** Đã đủ lâu và đủ xa vũng trước chưa; đủ thì ghi luôn vũng mới. nho: mốc giờ kế, x, z, đã có vũng nào chưa. */
	static boolean nenDe(int[] nho, int nay, int x, int z) {
		if (nay < nho[0] || nho[3] == 1 && Math.hypot(x - nho[1], z - nho[2]) < CACH) return false;
		nho[0] = nay + HOI;
		nho[1] = x;
		nho[2] = z;
		nho[3] = 1;
		return true;
	}

	/** Người đứng lệch (dx, dy, dz) so với tâm có đang dính vũng không; nhảy cao hơn một khối là qua. */
	static boolean trongVung(double dx, double dy, double dz, double banKinh) {
		return dy > -1 && dy < 1 && dx * dx + dz * dz <= banKinh * banKinh;
	}

	/** Số nhịp một vũng tồn tại: luôn còn ít nhất một nhịp đau sau lúc báo. */
	static int soNhip(int lau) {
		return Math.max(CHO_DAU / NHIP_VUNG, lau / NHIP_VUNG);
	}

	private static void vung(Con c, Vec3 cho) {
		Mob m = c.m;
		ServerLevel w = c.w();
		double r = c.p.so("ban_kinh");
		float st = (float) DqQuai2.phanCon(m, c.p.so("st"));
		ve(w, c.he, cho, r, 0);
		w.playSound(null, cho.x, cho.y, cho.z, c.he.tieng(), SoundSource.HOSTILE, 0.5f, 1.2f);
		Nhip2.lap(NHIP_VUNG, soNhip(c.p.nguyen("lau")), i -> {
			if (!NetDonTho.conDien(m, w)) return false;
			ve(w, c.he, cho, r, i + 1);
			if ((i + 1) * NHIP_VUNG >= CHO_DAU) for (ServerPlayer p : List.copyOf(w.players())) {
				if (trongVung(p.getX() - cho.x, p.getY() - cho.y, p.getZ() - cho.z, r) && NetDonTho.gayDuoc(c, p)) danh(w, m, p, st);
			}
			return true;
		});
	}

	/** Viền tám đốm bụi màu hệ xoay dần cho thấy đúng mép vũng (hạt riêng của vài hệ tắt quá nhanh hay quá mờ), giữa là hạt của hệ. */
	private static void ve(ServerLevel w, He he, Vec3 cho, double r, int lan) {
		var bui = new DustParticleOptions(he.rgb(), 1.4f);
		for (int i = 0; i < 8; i++) {
			double goc = Math.PI / 4 * i + lan * 0.3;
			w.sendParticles(bui, cho.x + Math.cos(goc) * r, cho.y + 0.15, cho.z + Math.sin(goc) * r, 1, 0, 0, 0, 0);
		}
		w.sendParticles(he.hat(), cho.x, cho.y + 0.15, cho.z, 6, r * 0.35, 0.05, r * 0.35, 0.01);
	}

	/** Vũng đốt không phải cú đánh của con quái: khoá móc đánh trúng để nết khác (cắp đồ, hút máu) không ăn theo từ xa. */
	private static void danh(ServerLevel w, Mob m, ServerPlayer p, float st) {
		// giơ khiên về phía nó thì đằng nào cũng đỡ được; bỏ hẳn cú này, kẻo lợn rừng hất người hay rìu đánh văng khiên từ xa
		if (p.isBlocking() && NetGiapTruoc.phiaTruoc(p.getYRot(), m.getX() - p.getX(), m.getZ() - p.getZ(), 180)) return;
		SoQuai.Song s = SoQuai.cua(m);
		if (s != null) s.dangTrung = true;
		try {
			DqQuai2.gay(m, p, st);
		} finally {
			if (s != null) s.dangTrung = false;
		}
	}
}
