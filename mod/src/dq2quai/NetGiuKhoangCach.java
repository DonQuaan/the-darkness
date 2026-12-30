package dq2quai;

import dqchung.Guc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Giữ khoảng cách: người lại gần hơn "tu" khối thì quay mặt vào người mà nhảy lùi, người đi xa hơn "den" khối thì bám theo.
 * Loài hiền bám theo người gần nhất; loài trung lập chỉ bám người đã gây với nó. Bị dồn vào tường hay mép vực thì đứng lại.
 * Lớp này cũng giữ mấy việc dùng chung của các nết cùng gói: chọn người, khựng báo trước, bỏ qua con đang cưỡi hay có chủ.
 */
public final class NetGiuKhoangCach implements Net {
	static final int DUNG = 0, LUI = 1, TIEN = 2;
	/** Xa quá chừng này thì thôi bám: quái đuổi 32, loài hiền chỉ đi theo trong 16. */
	private static final double DUOI = 32, THEO = 16;
	private static final double BUOC_LUI = 5, DA_NHAY = 0.42, DA_BAY = 0.3;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		// nết này chỉ có việc tự lái (lùi, bám), nên con đang bị khoá thì bỏ cả lượt
		if (SoQuai.dangKhoa(m) || boQua(m) || dangKhung(m)) return;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		boolean hien = l != null && l.loai().equals("hien");
		ServerPlayer gan = ganNhat(c, DUOI);
		if (gan == null) return;
		ServerPlayer theo = hien ? gan : mucTieu(c, DUOI);
		double tu = c.p.so("tu");
		int viec = quyetDinh(m.distanceTo(gan), theo == null ? Double.POSITIVE_INFINITY : m.distanceTo(theo), tu, c.p.so("den"), hien ? THEO : DUOI);
		if (viec == LUI) lui(c, gan);
		else if (theo == null) return;
		else if (viec == TIEN) tien(m, theo);
		else {
			// trong khoảng vừa ý: chỉ huỷ đường đang lao vào người, đường về chỗ canh của nết khác thì để yên
			BlockPos dich = m.getNavigation().getTargetPos();
			if (dich != null && dich.distSqr(theo.blockPosition()) <= 4) m.getNavigation().stop();
		}
	}

	/** xaGan: tới người gần nhất; xaTheo: tới người đang bám (vô cực khi không bám ai); duoi: xa hơn thì bỏ. */
	static int quyetDinh(double xaGan, double xaTheo, double tu, double den, double duoi) {
		if (xaGan < tu) return LUI;
		return xaTheo > Math.max(den, tu + 1) && xaTheo <= duoi ? TIEN : DUNG;
	}

	/** Véc tơ ngang dài 1 theo (dx, dz); trùng chỗ thì lấy góc dự phòng. */
	static double[] huong(double dx, double dz, double gocDuPhong) {
		double d = Math.hypot(dx, dz);
		return d < 1e-4 ? new double[] {Math.cos(gocDuPhong), Math.sin(gocDuPhong)} : new double[] {dx / d, dz / d};
	}

	private static void lui(Con c, ServerPlayer p) {
		Mob m = c.m;
		ServerLevel w = c.w();
		m.getLookControl().setLookAt(p, 30, 30);
		double[] h = huong(m.getX() - p.getX(), m.getZ() - p.getZ(), m.getId());
		boolean bay = bayDuoc(m);
		m.getNavigation().moveTo(m.getX() + h[0] * BUOC_LUI, m.getY(), m.getZ() + h[1] * BUOC_LUI, 1.3);
		// đòn đánh của thân hay dừng đường đi ngay tick sau, nên cần thêm một cú nhảy lùi
		if (bay || m.isInWater()) {
			m.setDeltaMovement(h[0] * DA_BAY, m.getDeltaMovement().y, h[1] * DA_BAY);
		} else if (m.onGround() && coDat(w, m.getX() + h[0] * 2.5, m.getY(), m.getZ() + h[1] * 2.5)) {
			m.setDeltaMovement(h[0] * DA_NHAY, 0.25, h[1] * DA_NHAY);
			w.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.1, m.getZ(), 4, 0.2, 0.05, 0.2, 0.01);
		} else return;
		m.needsSync = true;
	}

	private static void tien(Mob m, ServerPlayer p) {
		if (!m.getNavigation().moveTo(p, 1.1) && bayDuoc(m)) m.getMoveControl().setWantedPosition(p.getX(), p.getY() + 1, p.getZ(), 1);
	}

	// ---------- Dùng chung trong gói ----------
	static boolean bayDuoc(Mob m) {
		return m.isNoGravity() || m.getNavigation() instanceof FlyingPathNavigation;
	}

	/** Chỗ này có sàn ở ngay dưới (tối đa hụt 2 khối), không phải dung nham, không phải tường đặc. */
	static boolean coDat(ServerLevel w, double x, double y, double z) {
		BlockPos o = BlockPos.containing(x, y + 0.1, z);
		if (!w.isLoaded(o) || w.getBlockState(o.above()).isSuffocating(w, o.above())) return false;
		for (int i = 0; i <= 3; i++) {
			BlockPos duoi = o.below(i);
			var khoi = w.getBlockState(duoi);
			if (khoi.is(Blocks.LAVA)) return false;
			if (!khoi.getCollisionShape(w, duoi).isEmpty()) return true;
		}
		return false;
	}

	/** Con đang chở ai, đang cưỡi gì, bị dắt, đã có chủ hoặc bị tắt trí thì các nết không điều khiển. */
	static boolean boQua(Mob m) {
		return m.isVehicle() || m.isPassenger() || m.isLeashed() || m.isNoAi() || SoQuai.coChu(m);
	}

	static boolean danhDuoc(ServerPlayer p) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative() && !Guc.dangGuc(p);
	}

	/** Người còn đứng được gần nhất trong tam khối, kể cả người đang xây (creative). */
	static @Nullable ServerPlayer ganNhat(Con c, double tam) {
		ServerPlayer chon = null;
		double gan = tam * tam;
		for (ServerPlayer p : c.w().players()) {
			if (!p.isAlive() || p.isSpectator() || Guc.dangGuc(p)) continue;
			double d = c.m.distanceToSqr(p);
			if (d <= gan) {
				gan = d;
				chon = p;
			}
		}
		return chon;
	}

	/** Người con quái được phép ra đòn trong tam khối: loài hiền không ai, trung lập chỉ người đã gây với nó, thù địch thì mục tiêu hoặc người gần nhất. */
	static @Nullable ServerPlayer mucTieu(Con c, double tam) {
		SoQuai.Loai l = SoQuai.loai(c.ma);
		if (l == null || l.loai().equals("hien")) return null;
		Mob m = c.m;
		if (m.getTarget() instanceof ServerPlayer t && duDieuKien(c, t, tam)) return t;
		if (!l.dich()) return m.getLastHurtByMob() instanceof ServerPlayer t && duDieuKien(c, t, tam) ? t : null;
		ServerPlayer chon = null;
		for (ServerPlayer p : c.w().players()) if (duDieuKien(c, p, tam) && (chon == null || m.distanceToSqr(p) < m.distanceToSqr(chon))) chon = p;
		return chon;
	}

	private static boolean duDieuKien(Con c, ServerPlayer p, double tam) {
		return p.level() == c.m.level() && danhDuoc(p) && c.m.distanceToSqr(p) <= tam * tam;
	}

	/** Đứng khựng tick nhịp để người chơi kịp thấy đòn sắp tới. */
	static void khung(Mob m, int tick) {
		NetDayLui.cham(m, tick, NetDayLui.CAP_KHUNG);
		m.getNavigation().stop();
		Vec3 v = m.getDeltaMovement();
		m.setDeltaMovement(0, Math.min(0, v.y), 0);
		m.needsSync = true;
		NetDayLui.ghim(m, tick);
	}

	static boolean dangKhung(Mob m) {
		return NetDayLui.dangBan(m);
	}
}
