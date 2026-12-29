package dqcuudao;

import dqchung.CongTac;
import dqchung.HeSoMoi;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Sát thương, tim và mọi modifier của người và thú cưỡi. Modifier đều tạm: không lưu, tắt thì gỡ. */
final class SucDao {
	private static final String HE = "cuudao";
	private static final double SUAT = 0.08;
	private static final Identifier MA_TIM = ma("tim");

	private record Muc(Dao d, int thu, Holder<Attribute> thuocTinh, double so, Operation phep) {
		Identifier id() {
			return ma(d.ma + "_" + thu);
		}
	}

	private static final List<Muc> NGUOI = List.of(
		phanTram(Dao.KHAISON, 1, Attributes.BLOCK_BREAK_SPEED, 0.04),
		cong(Dao.KHAISON, 2, Attributes.SUBMERGED_MINING_SPEED, 0.2),
		phanTram(Dao.KHAISON, 3, Attributes.BLOCK_BREAK_SPEED, 0.04),
		cong(Dao.SATPHAT, 1, Attributes.KNOCKBACK_RESISTANCE, 0.1),
		cong(Dao.VIENDU, 1, Attributes.SAFE_FALL_DISTANCE, 2),
		phanTram(Dao.VIENDU, 2, Attributes.MOVEMENT_SPEED, 0.03),
		cong(Dao.VIENDU, 3, Attributes.STEP_HEIGHT, 0.4),
		cong(Dao.KIENTAO, 1, Attributes.BLOCK_INTERACTION_RANGE, 0.5),
		cong(Dao.KIENTAO, 2, Attributes.SNEAKING_SPEED, 0.15),
		cong(Dao.KIENTAO, 3, Attributes.BLOCK_INTERACTION_RANGE, 0.5),
		cong(Dao.DIENVIEN, 2, Attributes.MOVEMENT_EFFICIENCY, 0.3),
		cong(Dao.DIENVIEN, 3, Attributes.LUCK, 0.5),
		phanTram(Dao.HOATHUC, 3, Attributes.BURNING_TIME, -0.2),
		cong(Dao.NGUAN, 1, Attributes.OXYGEN_BONUS, 1),
		cong(Dao.NGUAN, 2, Attributes.WATER_MOVEMENT_EFFICIENCY, 0.2),
		cong(Dao.NGUAN, 3, Attributes.LUCK, 1),
		cong(Dao.PHUKHI, 2, Attributes.LUCK, 0.5));

	/** Huyệt của Ngự Thú đặt lên con đang cưỡi. */
	private static final List<Muc> THU = List.of(
		phanTram(Dao.NGUTHU, 1, Attributes.MOVEMENT_SPEED, 0.08),
		phanTram(Dao.NGUTHU, 2, Attributes.JUMP_STRENGTH, 0.1),
		cong(Dao.NGUTHU, 2, Attributes.SAFE_FALL_DISTANCE, 3));

	/** Phần sát thương của cảnh giới và huyệt, tính ở nhịp giây để đường đánh không đọc HoSo. */
	private static final Map<UUID, Double> GAY = new HashMap<>();
	/** Con thú đang mang modifier của từng người. */
	private static final Map<UUID, UUID> CUOI = new HashMap<>();
	private static boolean daDangKy;
	/** Phần sát thương của chân ý; bài thử tráo. */
	static ToDoubleFunction<ServerPlayer> chanY = ChanY::gay;

	private SucDao() {}

	private static Identifier ma(String ten) {
		return Identifier.fromNamespaceAndPath("the-darkness", "cuudao/" + ten);
	}

	private static Muc cong(Dao d, int thu, Holder<Attribute> a, double so) {
		return new Muc(d, thu, a, so, Operation.ADD_VALUE);
	}

	private static Muc phanTram(Dao d, int thu, Holder<Attribute> a, double so) {
		return new Muc(d, thu, a, so, Operation.ADD_MULTIPLIED_BASE);
	}

	static void dangKy() {
		ServerPlayerEvents.LEAVE.register(p -> {
			GAY.remove(p.getUUID());
			UUID thu = CUOI.remove(p.getUUID());
			if (thu != null) goThu(p.level().getServer(), thu);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			GAY.clear();
			CUOI.clear();
		});
	}

	/** Mỗi giây cho người đã khai mở: chỉ sửa phần khác với đang có. */
	static void soat(ServerPlayer p) {
		if (!daDangKy) {
			HeSoMoi.dangKyGay(HE, SUAT, (q, nan) -> {
				Double g = CongTac.bat("cuudao.suc") ? GAY.get(q.getUUID()) : null;
				return g == null ? 0 : g + chanY.applyAsDouble(q);
			});
			daDangKy = true;
		}
		boolean suc = CongTac.bat("cuudao.suc");
		int canh = suc ? CanhGioi.cua(p) : 0;
		if (suc) GAY.put(p.getUUID(), 0.01 * (canh >= 2 ? 1 : 0) + 0.01 * (canh >= 3 ? 1 : 0) + 0.01 * Huyet.gay(p));
		else GAY.remove(p.getUUID());
		dat(p, Attributes.MAX_HEALTH, MA_TIM, canh >= 3 ? 4 : canh >= 2 ? 2 : 0, Operation.ADD_VALUE);
		for (Muc m : NGUOI) dat(p, m.thuocTinh, m.id(), Huyet.mo(p, m.d, m.thu) ? m.so : 0, m.phep);
		kepMau(p);
		soatThu(p);
	}

	private static void soatThu(ServerPlayer p) {
		Mob thu = p.isAlive() && p.getVehicle() instanceof Mob m && m.getFirstPassenger() == p ? m : null;
		UUID cu = CUOI.get(p.getUUID());
		if (cu != null && (thu == null || !cu.equals(thu.getUUID()))) {
			goThu(p.level().getServer(), cu);
			CUOI.remove(p.getUUID());
		}
		if (thu == null) return;
		boolean co = false;
		for (Muc m : THU) {
			boolean mo = Huyet.mo(p, m.d, m.thu);
			co |= mo;
			dat(thu, m.thuocTinh, m.id(), mo ? m.so : 0, m.phep);
		}
		if (co) CUOI.put(p.getUUID(), thu.getUUID());
		else CUOI.remove(p.getUUID());
	}

	/** Gỡ mọi modifier của người này (hệ tắt, server dừng). */
	static void go(ServerPlayer p) {
		HeSoMoi.go(HE);
		daDangKy = false;
		boNguoi(p);
	}

	/** Gỡ phần của riêng một người, không đụng nguồn sát thương chung của cả server. */
	static void boNguoi(ServerPlayer p) {
		GAY.remove(p.getUUID());
		dat(p, Attributes.MAX_HEALTH, MA_TIM, 0, Operation.ADD_VALUE);
		for (Muc m : NGUOI) dat(p, m.thuocTinh, m.id(), 0, m.phep);
		kepMau(p);
		UUID thu = CUOI.remove(p.getUUID());
		if (thu != null) goThu(p.level().getServer(), thu);
	}

	/** Thú đã rời bộ nhớ thì thôi: modifier tạm không theo nó xuống đĩa. */
	private static void goThu(MinecraftServer s, UUID thu) {
		for (ServerLevel w : s.getAllLevels()) {
			if (w.getEntity(thu) instanceof LivingEntity e) {
				for (Muc m : THU) dat(e, m.thuocTinh, m.id(), 0, m.phep);
			}
		}
	}

	private static void kepMau(ServerPlayer p) {
		if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
	}

	private static void dat(LivingEntity e, Holder<Attribute> thuocTinh, Identifier id, double so, Operation phep) {
		AttributeInstance a = e.getAttribute(thuocTinh);
		if (a == null) return;
		AttributeModifier cu = a.getModifier(id);
		if (so == 0) {
			if (cu != null) a.removeModifier(id);
		} else if (cu == null || cu.amount() != so) {
			a.addOrUpdateTransientModifier(new AttributeModifier(id, so, phep));
		}
	}
}
