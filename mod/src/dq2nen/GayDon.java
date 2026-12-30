package dq2nen;

import dq2nen.mixin.LivingEntity2Accessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Cửa duy nhất để chiêu, dòng vũ khí, cơ chế gây sát thương thay người chơi. Vẫn qua giáp, kháng, MCEndgame và LopDon như một đòn thường. */
public final class GayDon {
	private static final ResourceKey<DamageType> GIU_NGUYEN = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("mcendgame", "generic_attack"));
	private static final boolean CO_MCE = FabricLoader.getInstance().isModLoaded("mcendgame");
	private static int sau;

	private GayDon() {}

	/** Đang trong một đòn do GayDon phát: móc danhTrung phải bỏ qua, nếu không chiêu gọi lại chiêu mãi. */
	public static boolean dang() {
		return sau > 0;
	}

	/**
	 * Một đòn ghi công cho p; dame là số trước giáp. Không bị nuốt vì nửa giây bất tử, nên bên gọi tự giới hạn nhịp.
	 * Khung bất tử của e được trả lại như trước đòn: chiêu không nuốt nhát kế tiếp của cả đội, đòn phụ nhỏ cũng không mở đường cho bấm loạn.
	 * Đòn này không tự hất: vận tốc của e giữ như trước đòn. Chiêu nào muốn đẩy hay kéo thì tự đặt vận tốc, SAU khi gọi don cho chắc.
	 * Trả false khi e không phải mục tiêu đánh được (người chơi, thú có chủ, dân làng).
	 */
	public static boolean don(ServerPlayer p, LivingEntity e, double dame) {
		if (!duoc(p, e) || !(dame > 0) || sau > 3) return false;
		ServerLevel w = (ServerLevel) e.level();
		var loai = w.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
		var kieu = loai.get(GIU_NGUYEN).orElseGet(() -> loai.getOrThrow(DamageTypes.PLAYER_ATTACK));
		var khung = (LivingEntity2Accessor) e;
		int hoi = e.damageCooldownTime;
		float cuoi = khung.dq2$lastHurt();
		Vec3 vanToc = e.getDeltaMovement(); // nguồn không có vị trí nên game hất về một hướng ngẫu nhiên
		sau++;
		try {
			e.damageCooldownTime = 0;
			return e.hurtServer(w, new DamageSource(kieu, null, p), (float) (CO_MCE ? dame / heSoThuoc(p) : dame));
		} finally {
			sau--;
			e.damageCooldownTime = hoi;
			khung.dq2$lastHurt(cuoi);
			if (e.isAlive()) e.setDeltaMovement(vanToc);
		}
	}

	/** Mục tiêu hợp lệ của chiêu người chơi. */
	public static boolean duoc(ServerPlayer p, Entity e) {
		if (!(e instanceof LivingEntity l) || !l.isAlive() || l instanceof Player || l.level() != p.level()) return false;
		if (l instanceof OwnableEntity o && o.getOwnerReference() != null) return false;
		for (String t : l.entityTags()) if (t.startsWith("dqmay.")) return false;
		if (l instanceof Enemy) return true;
		if (l instanceof Mob m && m.getTarget() instanceof Player) return true;
		// "dq2raid": thú không thuộc loài địch (dê, sói, vẹt, ngựa xác) mà trận dùng làm quái, lúc chưa kịp nhắm ai
		// Dân làng và lái buôn thì không bao giờ, dù còn sót thẻ ấy từ lúc là xác dân.
		for (String t : l.entityTags()) if (t.startsWith("dqboss") || t.startsWith("dq2.thu") || t.equals("dq2raid") && !(l instanceof Npc)) return true;
		return false;
	}

	/** Sát thương cơ bản của món đang cầm, gồm phần cộng thẳng, chưa gồm phù phép. Dùng làm gốc cho chiêu của vai. */
	public static double goc(ServerPlayer p) {
		double v = p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
		for (AttributeModifier m : p.getAttribute(Attributes.ATTACK_DAMAGE).getModifiers()) if (m.operation() == AttributeModifier.Operation.ADD_VALUE) v += m.amount();
		return v;
	}

	/** Phần MCEndgame nhân thêm từ thuộc tính của người đánh; chia trước để đòn ra đúng số. */
	private static double heSoThuoc(ServerPlayer p) {
		double cong = 1, nhan = 1;
		for (AttributeModifier m : p.getAttribute(Attributes.ATTACK_DAMAGE).getModifiers()) {
			if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) cong += m.amount();
			else if (m.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) nhan *= 1 + m.amount();
		}
		double he = cong * nhan;
		return he > 0 ? he : 1;
	}
}
