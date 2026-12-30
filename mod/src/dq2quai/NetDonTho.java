package dq2quai;

import dq2nen.Bat;
import dq2nen.He;
import dq2nen.Nhip2;
import dqchung.Guc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.LavaFluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Độn thổ: đứng khựng, đất bụi lên cả dưới chân nó lẫn chỗ nó sắp trồi, rồi trồi lên cạnh người. Thấy bụi thì bước khỏi chỗ đó và quay lại đánh
 * lúc nó vừa trồi còn đứng yên. Lớp này cũng giữ mấy hàm dùng chung của bốn nết: chọn đối thủ, khựng, hẹn lượt.
 */
public final class NetDonTho implements Net {
	/** Mỗi bước của màn chui xuống, và số bước: trồi lên ở tick NHIP_BUOC * SO_BUOC. */
	static final int NHIP_BUOC = 4;
	static final int SO_BUOC = 6;
	/** Đứng khựng từ lúc bắt đầu chui tới khi trồi xong một lúc. */
	static final int KHUNG = 36;
	/** Lần đầu gặp người, chờ chừng này tick mới ra chiêu. */
	private static final int CHO_DAU = 40;
	/** Người ở sát hơn thì đi bộ tới, khỏi chui. */
	private static final double SAT = 3.5;

	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (SoQuai.dangKhoa(m) || boQua(m) || m.isPassenger() || m.isVehicle() || NetDayLui.dangBan(m) || !toiLuot(c.nho, nay, CHO_DAU)) return;
		ServerPlayer p = doiThu(c, c.p.so("tam"));
		if (p == null || !m.onGround() || m.distanceToSqr(p) < SAT * SAT || !m.hasLineOfSight(p)) return;
		Vec3 cho = choTroi(c.w(), m, p);
		if (cho == null) {
			c.nho[0] = nay + CHO_DAU;
			return;
		}
		c.nho[0] = nay + c.p.nguyen("nhip");
		chui(c, cho);
	}

	private static void chui(Con c, Vec3 cho) {
		Mob m = c.m;
		ServerLevel w = c.w();
		NetDayLui.khoaChan(m, KHUNG);
		NetDayLui.ghim(m, NHIP_BUOC * SO_BUOC - 1); // buông trước lúc trồi sang chỗ mới, trồi xong ghim tiếp ở đó
		Vec3 dau = m.position();
		w.playSound(null, m.getX(), m.getY(), m.getZ(), He.tieng("block.gravel.break"), SoundSource.HOSTILE, 1.2f, 0.6f);
		bui(w, m.position(), 20);
		bui(w, cho, 20);
		Nhip2.lap(NHIP_BUOC, SO_BUOC, i -> {
			if (!conDien(m, w)) return false;
			// nết khác (lao tới, nhảy cao) hay cú đánh bật đã đưa nó đi, hoặc bên khác vừa khoá nó để lái: thôi chui, hiện hình ngay
			if (SoQuai.dangKhoa(m) || biKeo(m.getX() - dau.x, m.getZ() - dau.z)) {
				if (i >= SO_BUOC / 2) m.removeEffect(MobEffects.INVISIBILITY);
				return false;
			}
			bui(w, m.position(), 8);
			bui(w, cho, 8);
			w.sendParticles(c.he.hat(), cho.x, cho.y + 0.3, cho.z, 4, 0.3, 0.2, 0.3, 0.01);
			// nửa sau thì lặn mất, hiện lại đúng lúc trồi
			if (i == SO_BUOC / 2 - 1) m.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, NHIP_BUOC * (SO_BUOC / 2), 0, false, false));
			// giữa chừng bị cho lên thuyền, xe thì thôi, không giật ra
			if (i == SO_BUOC - 1 && !m.isPassenger() && !m.isVehicle() && trong(w, m, cho)) {
				m.teleportTo(cho.x, cho.y, cho.z);
				bui(w, cho, 40);
				w.playSound(null, cho.x, cho.y, cho.z, c.he.tieng(), SoundSource.HOSTILE, 1, 0.8f);
			}
			if (i == SO_BUOC - 1) NetDayLui.ghim(m, KHUNG - NHIP_BUOC * SO_BUOC);
			return true;
		});
	}

	/** Đang chui mà đã rời chỗ khựng quá xa theo phương ngang. */
	static boolean biKeo(double dx, double dz) {
		return dx * dx + dz * dz > 2.5 * 2.5;
	}

	private static void bui(ServerLevel w, Vec3 cho, int so) {
		BlockPos duoi = BlockPos.containing(cho.x, cho.y - 0.2, cho.z);
		var dat = w.getBlockState(duoi);
		if (!dat.isAir()) w.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, dat), cho.x, cho.y + 0.15, cho.z, so, 0.35, 0.1, 0.35, 0.05);
		else w.sendParticles(ParticleTypes.POOF, cho.x, cho.y + 0.15, cho.z, so / 4, 0.3, 0.1, 0.3, 0.02);
	}

	/** Chỗ đứng được cạnh người, ưu tiên sau lưng, và không cách người bởi một bức tường; null khi không có. */
	private static @Nullable Vec3 choTroi(ServerLevel w, Mob m, ServerPlayer p) {
		double xa = xaTroi(m.getBbWidth());
		for (double[] d : quanhNguoi(p.getYRot(), xa)) for (int cao : new int[] {0, 1, -1}) {
			double x = p.getX() + d[0], z = p.getZ() + d[1];
			BlockPos o = BlockPos.containing(x, p.getY() + cao, z);
			if (!w.isLoaded(o) || w.getBlockState(o.below()).getCollisionShape(w, o.below()).isEmpty()) continue;
			FluidState nuoc = w.getFluidState(o);
			if (!nuoc.isEmpty() && !(m.isInWater() && w.getBlockState(o).is(Blocks.WATER))) continue;
			Vec3 cho = new Vec3(x, o.getY(), z);
			if (trong(w, m, cho)
				&& w.clip(new ClipContext(cho.add(0, 0.5, 0), p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, m)).getType() == HitResult.Type.MISS) return cho;
		}
		return null;
	}

	/** Cả thân đặt vào chỗ ấy không kẹt tường, không ngập dung nham, không đứng trong lửa. */
	private static boolean trong(ServerLevel w, Mob m, Vec3 cho) {
		AABB hop = m.getBoundingBox().move(cho.x - m.getX(), cho.y - m.getY(), cho.z - m.getZ());
		return w.noCollision(m, hop) && w.getBlockStates(hop).noneMatch(s -> s.getFluidState().getType() instanceof LavaFluid || s.getBlock() instanceof BaseFireBlock);
	}

	/** Trồi cách người đủ xa để chéo góc cũng chưa nằm trong tầm cắn ngay, vẫn trong tầm người đánh trả. */
	static double xaTroi(double rong) {
		return Math.max(2.5, rong + 1.5);
	}

	/** Tám chỗ quanh người cách xa khối, theo thứ tự xét: sau lưng, chéo sau, hai bên, chéo trước, trước mặt. Mỗi chỗ là (dx, dz). */
	static double[][] quanhNguoi(float yaw, double xa) {
		int[] lech = {180, 135, 225, 90, 270, 45, 315, 0};
		double[][] ra = new double[lech.length][];
		for (int i = 0; i < lech.length; i++) {
			double r = Math.toRadians(yaw + lech[i]);
			ra[i] = new double[] {-Math.sin(r) * xa, Math.cos(r) * xa};
		}
		return ra;
	}

	// ---------- Dùng chung cho bốn nết ----------
	/** Tới lượt ra chiêu chưa. nho[0] là mốc lượt kế; lần đầu gặp chỉ đặt mốc sau cho tick. */
	static boolean toiLuot(int[] nho, int nay, int cho) {
		if (nho[0] == 0) {
			nho[0] = Math.max(1, nay + cho);
			return false;
		}
		return nay >= nho[0];
	}

	/** Đã thành thú có chủ hoặc đang có người cưỡi thì nết đứng yên. */
	static boolean boQua(Mob m) {
		return SoQuai.coChu(m) || m.getFirstPassenger() instanceof Player;
	}

	/** Việc hẹn lại còn nên làm tiếp không; vừa cắp được đồ thì bỏ hết mà chạy. */
	static boolean conDien(Mob m, ServerLevel w) {
		return m.isAlive() && m.level() == w && !boQua(m) && !DqQuai2.dangOm(m) && Bat.co("nd.quai");
	}

	/** Người còn đánh được, và con này có cớ để đánh: loài thù địch đánh ai cũng được, loài khác chỉ đánh người đã gây với nó. */
	static boolean gayDuoc(Con c, ServerPlayer p) {
		if (!p.isAlive() || p.isSpectator() || p.isCreative() || Guc.dangGuc(p)) return false;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		return l == null || l.dich() || c.m.getTarget() == p || c.m.getLastHurtByMob() == p;
	}

	/** Người gần nhất trong tầm mà con này đánh được. */
	static @Nullable ServerPlayer doiThu(Con c, double tam) {
		ServerPlayer gan = null;
		double nhat = tam * tam;
		for (ServerPlayer p : c.w().players()) {
			double d = c.m.distanceToSqr(p);
			if (d <= nhat && gayDuoc(c, p)) {
				nhat = d;
				gan = p;
			}
		}
		return gan;
	}

	/** Đứng khựng để lấy đà: chậm tới mức đứng yên, hết giờ tự đi tiếp kể cả khi server tắt giữa chừng. */
	static void khung(Mob m, int tick) {
		NetDayLui.khung(m, tick);
	}
}
