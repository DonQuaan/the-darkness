package dq2quai;

import dq2nen.Bat;
import dq2nen.Chu;
import dq2nen.Nhip2;
import dqchung.Guc;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Đẩy lùi: khựng lại lấy đà (hạt, tiếng gầm) rồi quật một cú hất người đi xa. Lùi khỏi tầm, nấp sau tường hoặc quay mặt giơ khiên thì không bị hất.
 * Vài hàm tĩnh ở đây các nết đánh gần khác dùng chung.
 */
public final class NetDayLui implements Net {
	/** Số tick khựng trước cú quật. */
	static final int KHUNG = 16;
	private static final double TAM = 3.0;

	@Override
	public void nhip(Con c, int nay) {
		if (nay < c.nho[0] || SoQuai.coChu(c.m) || c.m.isVehicle() || dangBan(c.m)) return;
		ServerPlayer p = doiThu(c, tam(c.m.getBbWidth()));
		if (p == null || !c.m.hasLineOfSight(p)) return;
		c.nho[0] = nay + Math.max(KHUNG * 2, c.p.nguyen("nhip"));
		khung(c.m, KHUNG);
		tieng(c.m, SoundEvents.RAVAGER_ROAR, 0.6f, 1.4f);
		vong(c, ParticleTypes.CRIT);
		Chu.nhanh(p, c.m.getName().getString() + " đang lấy đà, lùi ra hoặc giơ khiên!", ChatFormatting.GOLD);
		Nhip2.lap(4, 3, i -> {
			if (!c.m.isAlive()) return false;
			vong(c, ParticleTypes.CRIT);
			return true;
		});
		Nhip2.sau(KHUNG, () -> quat(c, p));
	}

	private void quat(Con c, ServerPlayer p) {
		Mob m = c.m;
		if (!m.isAlive() || SoQuai.coChu(m) || DqQuai2.dangOm(m) || !Bat.co("nd.quai") || !danhDuoc(p) || p.level() != m.level()) return;
		if (m.distanceTo(p) > tam(m.getBbWidth()) || !m.hasLineOfSight(p)) {
			tieng(m, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7f); // quật hụt
			return;
		}
		ServerLevel w = c.w();
		double dx = m.getX() - p.getX(), dz = m.getZ() - p.getZ();
		Vec3 nhin = p.getLookAngle();
		boolean chan = p.isBlocking() && quayMat(nhin.x, nhin.z, dx, dz);
		DamageSource nguon = w.damageSources().mobAttack(m);
		// lấy số đang có trên thân: con nhỏ phân thân quật nhẹ hơn mẹ
		double danh = NetNhayCao.satThuong(c);
		float st = danh <= 0 ? 2 : (float) danh;
		DqQuai2.gay(m, p, st);
		// đòn vừa làm gục hay giết thì thôi, không hất người đang nằm
		if (chan || !danhDuoc(p)) return;
		// người vừa trúng đòn khác còn đang được miễn sát thương thì vẫn bị hất: cú hất mới là thứ phải né
		p.knockback(c.p.so("luc"), dx, dz, nguon, st);
		if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), p.getDeltaMovement()));
		tieng(m, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 0.8f);
	}

	/** Tầm quật: thân càng to với càng xa. */
	static double tam(double beNgang) {
		return TAM + beNgang / 2;
	}

	/** Hướng nhìn (nx, nz) có quay về phía đòn tới (dx, dz: từ người sang con quái) không. */
	static boolean quayMat(double nx, double nz, double dx, double dz) {
		return nx * dx + nz * dz > 0;
	}

	// ---------- Dùng chung ----------
	static boolean danhDuoc(Player p) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && !(p instanceof ServerPlayer x && Guc.dangGuc(x));
	}

	/** Người con quái đang đối đầu trong tầm: mục tiêu hoặc người vừa đánh nó; loài thù địch thì thêm người gần nhất. */
	static @Nullable ServerPlayer doiThu(Con c, double tam) {
		Mob m = c.m;
		LivingEntity dich = m.getTarget() instanceof ServerPlayer t ? t : m.getLastHurtByMob();
		if (dich instanceof ServerPlayer p && p.level() == m.level() && danhDuoc(p) && m.distanceTo(p) <= tam) return p;
		SoQuai.Loai l = SoQuai.loai(c.ma);
		if (l == null || !l.dich()) return null;
		ServerPlayer gan = null;
		double xa = tam * tam;
		for (ServerPlayer p : c.w().players()) {
			double d = m.distanceToSqr(p);
			if (d <= xa && danhDuoc(p)) {
				gan = p;
				xa = d;
			}
		}
		return gan;
	}

	/** Cấp chậm khi đứng khựng ra chiêu, và khi chỉ đứng rình (đứng yên nhưng vẫn rảnh tay). */
	static final int CAP_KHUNG = 9, CAP_RINH = 7;
	/** Từ cấp này là đứng yên hẳn. Đòn choáng, đóng băng của người chơi dùng đúng cấp này (CongSu, CcSoTrangThai) hoặc cao hơn. */
	private static final int CAP_DUNG = 6;

	/**
	 * Làm chậm tới mức đứng yên. Creeper thì thôi: nó nổ là để lại đám mây mang theo mọi hiệu ứng trên người, người đứng gần sẽ bị chôn chân oan.
	 */
	static void cham(Mob m, int tick, int cap) {
		if (m.getType() != EntityTypes.CREEPER) m.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, tick, cap, false, false));
	}

	/** Đang khựng vì một chiêu, bị người chơi làm choáng, hoặc bị tắt trí: không mở thêm chiêu. */
	static boolean dangBan(Mob m) {
		MobEffectInstance e = m.getEffect(MobEffects.SLOWNESS);
		return m.isNoAi() || e != null && capBan(e.getAmplifier());
	}

	/** Cấp chậm này có khoá tay con quái không: mọi cấp đứng yên, trừ đúng cấp của tư thế rình. */
	static boolean capBan(int cap) {
		return cap >= CAP_DUNG && cap != CAP_RINH;
	}

	/** Đứng chôn chân trong tick tick: dấu báo trước mọi đòn đặc biệt. */
	static void khung(Mob m, int tick) {
		khoaChan(m, tick);
		ghim(m, tick);
	}

	/** Phần khựng bằng chỉ số, đủ cho thân đi bộ. Dùng riêng khi trong tick tick ấy con quái còn phải tự bật đi (lao tới) hay dịch chỗ (độn thổ). */
	static void khoaChan(Mob m, int tick) {
		m.getNavigation().stop();
		cham(m, tick, CAP_KHUNG);
	}

	/** Bị dời xa hơn chừng này khối trong một tick là do dịch chuyển, không phải tự trôi: thôi ghim, không kéo ngược về. */
	private static final double DOI = 2;

	/**
	 * Thân mà làm chậm không giữ yên được: tự cộng vận tốc mỗi tick (phantom, vex, dơi, mực, quỷ lửa bay lên theo người), bay bằng chỉ số tốc độ
	 * bay (ghast, ong, vẹt, allay), hoặc tự phóng đi bằng vận tốc đặt thẳng (breeze nhảy, ốc anh vũ húc).
	 */
	static boolean tuLai(Mob m) {
		return m instanceof Phantom || m instanceof Vex || m instanceof Ghast || m instanceof Blaze || m instanceof net.minecraft.world.entity.ambient.Bat || m instanceof Bee || m instanceof Allay || m instanceof Parrot
			|| m instanceof Breeze || m instanceof Squid || m instanceof AbstractNautilus;
	}

	static void ghim(Mob m, int tick) {
		ghim(m, tick, () -> true);
	}

	/**
	 * Giữ thân tự lái đứng yên một chỗ trong tick tick, thân khác thì thôi. Tự dừng khi con quái chết, bị gỡ, đổi chiều, lên lưng hay chở ai, bị
	 * dịch đi chỗ khác, vừa cắp được đồ, bị bên khác khoá để lái đi (không ghim từ đầu), hệ bị tắt, hoặc khi con trả false. Không để lại gì trên
	 * con quái.
	 */
	static void ghim(Mob m, int tick, BooleanSupplier con) {
		if (!tuLai(m) || SoQuai.dangKhoa(m)) return;
		Level w = m.level();
		Vec3 goc = m.position();
		m.needsSync = true;
		Nhip2.lap(1, tick, i -> {
			if (SoQuai.dangKhoa(m) || !m.isAlive() || m.isRemoved() || m.level() != w || m.isPassenger() || m.isVehicle() || DqQuai2.dangOm(m) || !Bat.co("nd.quai") || !con.getAsBoolean()) return false;
			boolean cao = giuCao(m);
			Vec3 o = choGhim(goc, m.position(), cao);
			if (o == null) return false;
			m.setPos(o);
			m.setDeltaMovement(0, cao ? 0 : Math.min(0, m.getDeltaMovement().y), 0);
			return true;
		});
	}

	/** Breeze trên không, mực và ốc anh vũ mắc cạn thì vẫn phải rơi, chỉ giữ theo mặt ngang; các thân còn lại treo yên tại chỗ. */
	private static boolean giuCao(Mob m) {
		return !(m instanceof Breeze || m instanceof Squid || m instanceof AbstractNautilus) || m.isInWater();
	}

	/** Chỗ phải đặt lại: đúng chỗ đã ghim, riêng độ cao thì theo hiện tại khi không giữ cao. null khi con quái đã bị dời đi hẳn. */
	static @Nullable Vec3 choGhim(Vec3 goc, Vec3 nay, boolean giuCao) {
		Vec3 o = giuCao ? goc : new Vec3(goc.x, nay.y, goc.z);
		return o.distanceToSqr(nay) > DOI * DOI ? null : o;
	}

	static void vong(Con c, ParticleOptions hat) {
		Mob m = c.m;
		double r = m.getBbWidth() * 0.6, cao = m.getBbHeight();
		c.w().sendParticles(hat, m.getX(), m.getY() + cao * 0.6, m.getZ(), 6, r, cao * 0.3, r, 0.05);
		c.w().sendParticles(c.he.hat(), m.getX(), m.getY() + cao + 0.3, m.getZ(), 4, r, 0.1, r, 0.02);
	}

	static void tieng(LivingEntity m, SoundEvent t, float to, float cao) {
		m.level().playSound(null, m.getX(), m.getY(), m.getZ(), t, SoundSource.HOSTILE, to, cao);
	}
}
