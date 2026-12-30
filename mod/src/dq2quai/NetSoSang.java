package dq2quai;

import dq2nen.Nhip2;
import dqchung.Guc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Nết "sợ ánh sáng": đứng chỗ sáng từ muc trở lên thì ăn đòn nặng hơn (chiu) và lùi vào chỗ tối. Người chơi phải đổi cách đánh: cắm đuốc, dụ nó ra
 * chỗ sáng. Lớp này cũng giữ vài hàm dùng chung cho các nết cạnh nó.
 */
public final class NetSoSang implements Net {
	/** Các ô thử làm chỗ trốn: tám hướng, hai quãng. */
	private static final int HUONG = 8;
	private static final int[] XA = {4, 7};
	private static final int[] LECH_Y = {0, 1, -1, 2, -2};
	private static final double NGUOI = 16;
	private static final double TOC_LUI = 1.25;

	// nho[0]: tick bị sáng gần nhất; lởn vởn ở mép sáng thì không báo dồn
	@Override
	public void nhip(Con c, int nay) {
		if (boQua(c.m)) return;
		int sang = doSang(c.w(), c.m);
		if (!biSang(sang, c.p.nguyen("muc"))) return;
		if (c.nho[0] == 0 || nay - c.nho[0] > 60) {
			c.w().sendParticles(ParticleTypes.LARGE_SMOKE, c.m.getX(), c.m.getY(0.6), c.m.getZ(), 14, 0.3, 0.4, 0.3, 0.02);
			c.w().playSound(null, c.m.getX(), c.m.getY(), c.m.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.6f, 1.5f);
		}
		c.nho[0] = nay;
		if (!SoQuai.dangKhoa(c.m)) lui(c, sang);
	}

	@Override
	public double chiu(Con c, DamageSource s) {
		if (!biSang(doSang(c.w(), c.m), c.p.nguyen("muc"))) return 1;
		c.w().sendParticles(ParticleTypes.CRIT, c.m.getX(), c.m.getY(0.7), c.m.getZ(), 6, 0.3, 0.3, 0.3, 0.2);
		return c.p.so("chiu");
	}

	private static int doSang(ServerLevel w, Mob m) {
		return w.getMaxLocalRawBrightness(BlockPos.containing(m.getX(), m.getEyeY(), m.getZ()));
	}

	private static void lui(Con c, int sangGio) {
		ServerLevel w = c.w();
		Mob m = c.m;
		ServerPlayer p = nguoiGan(c, NGUOI);
		BlockPos[] cho = new BlockPos[HUONG * XA.length];
		int[] sang = new int[cho.length];
		double[] xa = new double[cho.length];
		for (int i = 0; i < cho.length; i++) {
			double goc = (i % HUONG) * Math.PI * 2 / HUONG;
			int r = XA[i / HUONG];
			cho[i] = choDung(w, m, m.getX() + Math.cos(goc) * r, m.getZ() + Math.sin(goc) * r);
			sang[i] = cho[i] == null ? -1 : w.getMaxLocalRawBrightness(cho[i]);
			xa[i] = cho[i] == null || p == null ? 0 : p.distanceToSqr(Vec3.atBottomCenterOf(cho[i]));
		}
		int chon = chonCho(sang, xa, sangGio, c.p.nguyen("muc"));
		if (chon < 0) return;
		BlockPos o = cho[chon];
		Path duong = m.getNavigation().createPath(o, 0);
		if (duong == null) {
			m.getMoveControl().setWantedPosition(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, TOC_LUI);
			return;
		}
		m.getNavigation().moveTo(duong, TOC_LUI);
		// đòn đuổi của thân tính lại đường liên tục, phải nhắc lại thì con quái mới lùi thật
		Nhip2.lap(2, 4, i -> {
			if (!m.isAlive() || m.isRemoved() || SoQuai.dangKhoa(m)) return false;
			m.getNavigation().moveTo(duong, TOC_LUI);
			return true;
		});
	}

	/** Ô gần độ cao con quái mà nó đứng được (hoặc bơi, bay được); null khi không có hay chunk chưa nạp. */
	private static @Nullable BlockPos choDung(ServerLevel w, Mob m, double x, double z) {
		boolean nuoc = m.isInWater();
		for (int dy : LECH_Y) {
			BlockPos o = BlockPos.containing(x, m.getY() + dy, z);
			if (!w.isLoaded(o)) return null;
			if (!rong(w, o)) continue;
			if (nuoc ? w.isWaterAt(o) : w.getFluidState(o).isEmpty() && (m.isNoGravity() && !m.entityTags().contains(SoQuai.THE_TRAN) || !rong(w, o.below()))) return o; // quái trận biết bay cũng chỉ trốn vào ô có sàn: ô lơ lửng quanh sân đấu là ngoài sân
		}
		return null;
	}

	private static boolean rong(ServerLevel w, BlockPos o) {
		return w.getBlockState(o).getCollisionShape(w, o).isEmpty();
	}

	static boolean biSang(int doSang, int muc) {
		return doSang >= muc;
	}

	/**
	 * Chọn ô trốn, chỉ lấy ô tối hơn chỗ đang đứng: trong các ô tối hẳn (dưới muc) lấy ô xa người nhất; không có thì lấy ô tối nhất, bằng nhau thì
	 * xa hơn. sang -1 là ô không đứng được. Trả -1 khi không ô nào đáng đi.
	 */
	static int chonCho(int[] sang, double[] xa, int sangGio, int muc) {
		int tot = -1;
		for (int i = 0; i < sang.length; i++) {
			if (sang[i] < 0 || sang[i] >= sangGio) continue;
			if (tot < 0) {
				tot = i;
				continue;
			}
			boolean toi = sang[i] < muc, toiTot = sang[tot] < muc;
			boolean hon = toi != toiTot ? toi : !toi && sang[i] != sang[tot] ? sang[i] < sang[tot] : xa[i] > xa[tot];
			if (hon) tot = i;
		}
		return tot;
	}

	// ---------- Dùng chung ----------
	/** Đang cưỡi, đang bị cưỡi hoặc đã có chủ: các nết không điều khiển con này. */
	static boolean boQua(Mob m) {
		return m.isPassenger() || m.isVehicle() || m.isNoAi() || SoQuai.coChu(m);
	}

	/** Người gần nhất còn đánh được trong r khối: bỏ người đang xem, người sáng tạo, người đang gục. */
	static @Nullable ServerPlayer nguoiGan(Con c, double r) {
		return (ServerPlayer) c.w().getNearestPlayer(c.m.getX(), c.m.getY(), c.m.getZ(), r,
			e -> e instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && !p.isCreative() && !Guc.dangGuc(p));
	}

	/** Đứng khựng tại chỗ trong chừng này tick. */
	static void khung(Mob m, int lau) {
		NetDayLui.khung(m, lau);
	}
}
