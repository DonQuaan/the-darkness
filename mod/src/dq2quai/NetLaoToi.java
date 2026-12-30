package dq2quai;

import dq2nen.Nhip2;
import dqchung.Guc;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lao tới: khựng lại lấy đà, vạch hạt chỉ đường lao, rồi lao thẳng theo hướng đã khoá từ lúc khựng. Né ngang là trượt, lao xong con quái đứng
 * trơ một nhịp. Vài hàm tĩnh ở đây (chọn mục tiêu, giữ chân lúc lấy đà) dùng chung với nết ném vật.
 */
public final class NetLaoToi implements Net {
	/** Số tick khựng lấy đà. */
	static final int KHUNG = 16;
	/** Số tick đứng trơ sau cú lao; đâm vào tường thì gấp đôi. */
	static final int NGHI = 20;
	/** Gần hơn thế này thì đánh thường, không lấy đà. */
	static final double GAN_NHAT = 3;
	private static final double LECH_CAO = 3;
	private static final int LAO_IT = 3;
	static final int LAO_NHIEU = 20;
	/** Đòn của thân không có chỉ số đánh tay. */
	private static final float ST_KHONG_TAY = 4;
	private static final Identifier KHUNG_LAI = Identifier.fromNamespaceAndPath("dq2", "net_khung");

	/** nho[0]: tick hết hồi. nho[1]: 0 là rảnh, khác 0 là tick muộn nhất phải thả chân dù có gì xảy ra. */
	@Override
	public void nhip(Con c, int nay) {
		Mob m = c.m;
		if (c.nho[1] != 0) {
			if (nay >= c.nho[1]) ketThuc(c);
			return;
		}
		if (nay < c.nho[0] || SoQuai.dangKhoa(m) || boQua(m) || m.isPassenger() || ban(m)) return;
		ServerPlayer p = mucTieu(c, c.p.so("tam"));
		if (p == null || !m.hasLineOfSight(p)) return;
		boolean bay = m.isNoGravity() || m instanceof Phantom || m.isInWater();
		Vec3 toi = p.position().subtract(m.position());
		double xa = Math.hypot(toi.x, toi.z);
		if (!trongTam(xa, toi.y, c.p.so("tam"), bay)) return;
		Vec3 huong = (bay ? toi : new Vec3(toi.x, 0, toi.z)).normalize();
		int soTick = soTickLao(bay ? toi.length() : xa, c.p.so("luc"));
		c.nho[0] = nay + c.p.nguyen("nhip");
		c.nho[1] = nay + KHUNG + soTick + NGHI * 2 + 20;
		layDa(c, huong, soTick, bay);
	}

	private static void layDa(Con c, Vec3 huong, int soTick, boolean bay) {
		Mob m = c.m;
		ServerLevel w = c.w();
		giuChan(m);
		baoBan(m, KHUNG + soTick);
		NetDayLui.ghim(m, KHUNG);
		keu(w, m.position(), SoundEvents.GOAT_PREPARE_RAM, 1.6f, 0.8f);
		double dai = soTick * c.p.so("luc");
		Nhip2.lap(2, KHUNG / 2, i -> {
			if (!song(m, w) || boLao(m)) {
				ketThuc(c);
				return false;
			}
			dungYen(m, bay);
			quay(m, huong);
			for (int d = 1; d <= dai; d++)
				w.sendParticles(c.he.hat(), m.getX() + huong.x * d, m.getY() + 0.15 + huong.y * d, m.getZ() + huong.z * d, 2, 0.1, 0.05, 0.1, 0);
			w.sendParticles(ParticleTypes.ANGRY_VILLAGER, m.getX(), m.getY() + m.getBbHeight() + 0.2, m.getZ(), 1, 0.2, 0.1, 0.2, 0);
			if (i == KHUNG / 2 - 1) phong(c, huong, soTick, bay);
			return true;
		});
	}

	private static void phong(Con c, Vec3 huong, int soTick, boolean bay) {
		Mob m = c.m;
		ServerLevel w = c.w();
		double luc = c.p.so("luc");
		keu(w, m.position(), c.he.tieng(), 1.2f, 0.7f);
		Nhip2.lap(1, soTick + 1, i -> {
			if (!song(m, w) || boLao(m)) {
				ketThuc(c);
				return false;
			}
			// hộp kéo ngược về chỗ tick trước: lao nhanh không xuyên qua người
			AABB quet = m.getBoundingBox().expandTowards(huong.scale(-luc)).inflate(0.3);
			for (ServerPlayer p : w.players()) {
				if (!danhDuoc(p, m) || m.hasPassenger(p) || !quet.intersects(p.getBoundingBox())) continue;
				huc(m, p, w, huong);
				nghi(c, NGHI);
				return false;
			}
			if (i > 0 && m.horizontalCollision) {
				keu(w, m.position(), SoundEvents.GOAT_RAM_IMPACT, 1.2f, 0.9f);
				w.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 20, 0.4, 0.4, 0.4, 0.02);
				nghi(c, NGHI * 2);
				return false;
			}
			if (i >= soTick) {
				nghi(c, NGHI);
				return false;
			}
			m.setDeltaMovement(huong.x * luc, bay ? huong.y * luc : m.getDeltaMovement().y, huong.z * luc);
			m.needsSync = true;
			w.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
			return true;
		});
	}

	private static void huc(Mob m, ServerPlayer p, ServerLevel w, Vec3 huong) {
		DamageSource nguon = w.damageSources().mobAttack(m);
		AttributeInstance tay = m.getAttribute(Attributes.ATTACK_DAMAGE);
		float st = tay != null && tay.getValue() > 0 ? (float) tay.getValue() : ST_KHONG_TAY;
		boolean trung = tay != null && danhBangThan(m.getType(), tay.getValue()) ? m.doHurtTarget(w, p) : DqQuai2.gay(m, p, st);
		keu(w, p.position(), SoundEvents.GOAT_RAM_IMPACT, 1.2f, 1);
		if (!trung) return;
		p.knockback(0.9, -huong.x, -huong.z, nguon, ST_KHONG_TAY);
		p.syncVelocity = true;
	}

	/** Vừa cắp được đồ, hoặc bên khác vừa khoá nó để lái đi: bỏ cú lao đang lấy đà hay đang phóng. */
	private static boolean boLao(Mob m) {
		return DqQuai2.dangOm(m) || SoQuai.dangKhoa(m);
	}

	/** Dừng cú lao, đứng trơ một lúc cho người chơi đánh trả. */
	private static void nghi(Con c, int tick) {
		c.m.setDeltaMovement(0, Math.min(c.m.getDeltaMovement().y, 0), 0);
		c.m.needsSync = true;
		baoBan(c.m, tick);
		NetDayLui.ghim(c.m, tick);
		Nhip2.sau(tick, () -> ketThuc(c));
	}

	// ---------- Dùng chung ----------
	/** Con đang được cưỡi, bị dắt, bị tắt trí, có chủ, đã chết thì không ra đòn riêng. */
	static boolean boQua(Mob m) {
		return !m.isAlive() || m.isNoAi() || m.isLeashed() || SoQuai.coChu(m) || dangCuoi(m);
	}

	static boolean dangCuoi(Mob m) {
		for (Entity e : m.getPassengers()) if (e instanceof Player) return true;
		return false;
	}

	/** Đang khựng cho một đòn khác, hoặc đang ôm đồ vừa cắp mà chạy: không chen thêm đòn. */
	static boolean ban(Mob m) {
		return NetDayLui.dangBan(m) || DqQuai2.dangOm(m);
	}

	/** Dấu "đang bận" chung của các nết (chậm cấp cao), để không nết nào ra đòn chen ngang. Không ghim thân tự lái: dấu này phủ cả quãng đang lao. */
	static void baoBan(Mob m, int tick) {
		NetDayLui.khoaChan(m, tick);
	}

	static boolean song(Mob m, ServerLevel w) {
		return m.isAlive() && m.level() == w;
	}

	static boolean danhDuoc(ServerPlayer p, Mob m) {
		return p.isAlive() && !p.isSpectator() && !p.isCreative() && p.level() == m.level() && !Guc.dangGuc(p);
	}

	/**
	 * Loài thù địch: mục tiêu đang đuổi, không có thì người gần nhất trong tam (nhiều thân như người tuyết, ngựa xương không tự nhắm người).
	 * Loài còn lại, kể cả loài hiền: chỉ người nó đang nhắm hoặc vừa đánh nó, không tự gây với người đi ngang.
	 */
	static @Nullable ServerPlayer mucTieu(Net.Con c, double tam) {
		SoQuai.Loai l = SoQuai.loai(c.ma);
		if (l != null && l.dich()) return NetGiuKhoangCach.mucTieu(c, tam);
		Mob m = c.m;
		if (m.getTarget() instanceof ServerPlayer p && danhDuoc(p, m)) return p;
		return m.getLastHurtByMob() instanceof ServerPlayer p && danhDuoc(p, m) ? p : null;
	}

	/** Khoá tốc độ bằng chỉ số tạm (không lưu theo con) và bỏ đường đang đi. */
	static void giuChan(Mob m) {
		AttributeModifier x = new AttributeModifier(KHUNG_LAI, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		AttributeInstance di = m.getAttribute(Attributes.MOVEMENT_SPEED), bay = m.getAttribute(Attributes.FLYING_SPEED);
		if (di != null) di.addOrUpdateTransientModifier(x);
		if (bay != null) bay.addOrUpdateTransientModifier(x);
		m.getNavigation().stop();
	}

	static void dungYen(Mob m, boolean bay) {
		m.getNavigation().stop();
		m.setDeltaMovement(0, bay ? 0 : Math.min(m.getDeltaMovement().y, 0), 0);
		m.needsSync = true;
	}

	static void ketThuc(Con c) {
		AttributeInstance di = c.m.getAttribute(Attributes.MOVEMENT_SPEED), bay = c.m.getAttribute(Attributes.FLYING_SPEED);
		if (di != null) di.removeModifier(KHUNG_LAI);
		if (bay != null) bay.removeModifier(KHUNG_LAI);
		c.nho[1] = 0;
	}

	static void quay(Mob m, Vec3 huong) {
		float goc = gocNhin(huong.x, huong.z);
		m.setYRot(goc);
		m.setYBodyRot(goc);
		m.setYHeadRot(goc);
	}

	static void keu(ServerLevel w, Vec3 o, SoundEvent tieng, float to, float cao) {
		w.playSound(null, o.x, o.y, o.z, tieng, SoundSource.HOSTILE, to, cao);
	}

	// ---------- Phần tính ----------
	/** Thân creeper báo "đánh trúng" mà không trừ máu nào (nó chỉ biết nổ), nên cú lao của nó phải gây đòn thẳng. */
	static boolean danhBangThan(EntityType<?> than, double tay) {
		return tay > 0 && than != EntityTypes.CREEPER;
	}

	/** Góc quay (độ, theo game: 0 là nhìn về +z) để nhìn theo hướng (x, z). */
	static float gocNhin(double x, double z) {
		return (float) (Math.toDegrees(Math.atan2(z, x)) - 90);
	}

	/** Có đáng lấy đà không: đủ xa, trong tầm, và con đi bộ thì người không quá cao hay thấp hơn. */
	static boolean trongTam(double xaNgang, double lechCao, double tam, boolean bay) {
		return xaNgang >= GAN_NHAT && xaNgang <= tam && Math.abs(lechCao) <= (bay ? tam : LECH_CAO);
	}

	/** Số tick lao: đủ tới chỗ người đứng rồi trớn thêm hai khối. */
	static int soTickLao(double xa, double luc) {
		return Math.max(LAO_IT, Math.min(LAO_NHIEU, (int) Math.ceil((xa + 2) / luc)));
	}
}
