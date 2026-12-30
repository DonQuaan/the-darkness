package dq2vukhi;

import dq2nen.Chu;
import dq2nen.GayDon;
import dq2nen.Nhip2;
import dqchung.Guc;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lao Chém: lướt tới "xa" khối và chém mỗi con trên đường một lần.
 * Các hàm tĩnh dùng chung cho những dòng chiêu (quét mục tiêu, đẩy người, nhận ra trùm) cũng đặt ở đây.
 */
public final class DongLaoChem implements Dong {
	/** Vùng và đường chém nhiều nhất từng này mục tiêu; quét không quá TAM_QUET khối. */
	static final int TOI_DA = 8;
	static final double TAM_QUET = 16;
	/** Mỗi tick lướt nhiều nhất từng này khối; lớn hơn thì máy người chơi giật. */
	private static final double BUOC = 1.5;
	/** Bề ngang đường chém tính từ giữa người. */
	private static final double RONG = 1.6;
	/** Máy người chơi báo vị trí về trễ, quét thêm ít tick sau khi đã thôi đẩy. */
	private static final int TRE = 3;

	@Override
	public boolean dung(Dung d) {
		ServerPlayer p = d.nguoi();
		if (p.isPassenger()) {
			Chu.nhanh(p, "Xuống thú cưỡi rồi mới lao được", ChatFormatting.GRAY);
			return false;
		}
		ServerLevel w = p.level();
		double xa = d.p().so("xa");
		int buoc = soBuoc(xa);
		Vec3 huong = huongNgang(p.getLookAngle(), p.getYRot());
		Vec3 v = huong.scale(xa / buoc);
		double dame = GayDon.goc(p) * d.p().so("he");
		Set<UUID> daChem = new HashSet<>();
		Vec3[] truoc = {giua(p)};
		tieng(w, p.position(), d, 1.3F);
		// không đẩy ngay ở đây: nhịp đầu của vòng lặp chạy cuối chính tick này, hai gói trong một tick thì máy người chơi chỉ đi một bước
		Nhip2.lap(1, buoc + 1 + tickTre(p.connection == null ? 0 : p.connection.latency()), i -> {
			if (!conDuoc(p, w)) return false;
			Vec3 nay = giua(p);
			if (i <= buoc + TRE) p.resetFallDistance();
			if (i <= buoc) day(p, vanTocNhip(v, i, buoc));
			if (i <= buoc || nay.distanceToSqr(truoc[0]) > 0.01) {
				hat(w, ParticleTypes.SWEEP_ATTACK, nay.add(huong), 1, 0.1);
				hat(w, d.he().hat(), nay, 6, 0.4);
			}
			for (LivingEntity e : quanh(p, truoc[0], nay, RONG, p::hasLineOfSight)) {
				if (daChem.size() >= TOI_DA) break;
				if (daChem.add(e.getUUID()) && GayDon.don(p, e, dame)) hat(w, d.he().hat(), giua(e), 10, 0.3);
			}
			truoc[0] = nay;
			return true;
		});
		return true;
	}

	// ---- tính toán, thử được ngoài game

	/** Số tick đẩy để đi hết "xa" khối mà mỗi tick không quá BUOC. */
	static int soBuoc(double xa) {
		return Math.max(1, (int) Math.ceil(xa / BUOC - 1e-9));
	}

	/** Nhịp i của lượt lao: đủ buoc nhịp đi đều, rồi một nhịp hãm. */
	static Vec3 vanTocNhip(Vec3 v, int i, int buoc) {
		return i < buoc ? v : v.scale(0.2);
	}

	/** Số tick còn quét sau khi thôi đẩy: mạng càng trễ thì vị trí người chơi về càng muộn, nhiều nhất 20 tick. */
	static int tickTre(int ms) {
		return TRE + Math.clamp(ms / 50, 0, 20 - TRE);
	}

	/** Hướng nhìn ép xuống mặt ngang; nhìn thẳng lên hay xuống thì lấy hướng mặt đang quay. */
	static Vec3 huongNgang(Vec3 nhin, float yaw) {
		double dai = Math.hypot(nhin.x, nhin.z);
		if (dai > 0.05) return new Vec3(nhin.x / dai, 0, nhin.z / dai);
		double goc = Math.toRadians(yaw);
		return new Vec3(-Math.sin(goc), 0, Math.cos(goc));
	}

	/** Khoảng cách từ điểm c tới đoạn thẳng ab. */
	static double cachDoan(Vec3 c, Vec3 a, Vec3 b) {
		Vec3 ab = b.subtract(a);
		double dai2 = ab.lengthSqr();
		double t = dai2 < 1e-9 ? 0 : Math.clamp(c.subtract(a).dot(ab) / dai2, 0, 1);
		return c.distanceTo(a.add(ab.scale(t)));
	}

	/** Thẻ của trùm và của con đang được hệ khác giữ: không kéo, không hất, không đóng cứng. Lính trùm gọi ra và quái thường của raid thì được. */
	static boolean theTrum(Set<String> the) {
		for (String t : the) if (!t.equals("dqboss.linh") && (t.startsWith("dqboss") || t.startsWith("dqraid.boss") || t.startsWith("dq2.giu"))) return true;
		return false;
	}

	// ---- đụng game, dùng chung cho các dòng chiêu

	static boolean laTrum(LivingEntity e) {
		return theTrum(e.entityTags()) || e.getType() == EntityTypes.WITHER || e.getType() == EntityTypes.ENDER_DRAGON || e.getType() == EntityTypes.WARDEN;
	}

	/** Trùm chỉ bị chậm nhẹ trong 2 giây. */
	static void cham(ServerPlayer p, LivingEntity e) {
		e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), p);
	}

	/** Người ra chiêu còn đứng được để chiêu chạy tiếp ở chiều w. */
	static boolean conDuoc(ServerPlayer p, ServerLevel w) {
		return p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.level() == w && !Guc.dangGuc(p);
	}

	/** Mục tiêu đánh được cách đoạn ab không quá r, gần a trước, nhiều nhất TOI_DA con. */
	static List<LivingEntity> quanh(ServerPlayer p, Vec3 a, Vec3 b, double r) {
		return quanh(p, a, b, r, e -> true);
	}

	/** Như trên, chỉ lấy con qua được "loc". Lọc trước khi cắt còn TOI_DA, để con khuất sau tường không chiếm chỗ. */
	static List<LivingEntity> quanh(ServerPlayer p, Vec3 a, Vec3 b, double r, Predicate<LivingEntity> loc) {
		// người bị dịch chuyển giữa hai tick thì đoạn nối dài vô lý, bỏ lượt quét ấy
		if (a.distanceTo(b) > TAM_QUET) return List.of();
		AABB hop = new AABB(a, b).inflate(Math.min(r + 2, TAM_QUET));
		return p.level().getEntitiesOfClass(LivingEntity.class, hop, e -> GayDon.duoc(p, e) && cachDoan(giua(e), a, b) <= r + e.getBbWidth() / 2 && loc.test(e))
			.stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(a))).limit(TOI_DA).toList();
	}

	static Vec3 giua(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() / 2, 0);
	}

	/** Vận tốc người chơi do máy họ giữ nên phải gửi gói riêng. */
	static void day(ServerPlayer p, Vec3 v) {
		p.setDeltaMovement(v);
		if (p.connection != null) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), v));
	}

	/** Chỗ tia từ a tới b chạm khối đầu tiên; không chạm gì thì null. */
	static Vec3 chamKhoi(ServerPlayer p, Vec3 a, Vec3 b) {
		var hit = p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
	}

	static void hat(ServerLevel w, ParticleOptions h, Vec3 c, int so, double toa) {
		w.sendParticles(h, c.x, c.y, c.z, so, toa, toa, toa, 0.02);
	}

	static void tieng(ServerLevel w, Vec3 c, Dung d, float cao) {
		w.playSound(null, c.x, c.y, c.z, d.he().tieng(), SoundSource.PLAYERS, 1.0F, cao);
	}

	/** Vòng hạt trên mặt ngang, báo trước hoặc đánh dấu tầm của chiêu vùng. */
	static void vong(ServerLevel w, ParticleOptions h, Vec3 tam, double r) {
		int so = Math.clamp((int) (r * 8), 12, 48);
		for (int i = 0; i < so; i++) {
			double goc = Math.PI * 2 * i / so;
			hat(w, h, tam.add(Math.cos(goc) * r, 0.15, Math.sin(goc) * r), 1, 0.02);
		}
	}
}
