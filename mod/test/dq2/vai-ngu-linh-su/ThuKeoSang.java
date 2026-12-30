package dq2vai;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.skeleton.Skeleton;

/** Hồn sói kéo quái sang mình: họ piglin giữ được sói, breeze và người gỗ (chỉ đánh được người) không bị mất mục tiêu đang có. */
public class ThuKeoSang {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		LivingEntity soi = dich(Soi.class, 1), nguoiCu = dich(Bia.class, 2);
		dat(Entity.class, "type", soi, EntityTypes.WOLF); // Mob.canAttack hỏi loại của đích
		dat(Entity.class, "type", nguoiCu, EntityTypes.SKELETON);
		for (Class<? extends Mob> lop : java.util.List.of(PiglinBrute.class, Piglin.class, Hoglin.class, Zoglin.class)) {
			Mob m = than(lop);
			VaiNguLinhSu.keoSang(m, soi);
			boolean heo = m instanceof PiglinBrute || m instanceof Piglin;
			Object thu = m.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT);
			Kiem.dung(lop.getSimpleName() + " quay sang hồn sói" + (heo ? " và thù đúng con sói" : ""),
				m.getTarget() == soi && (!heo || java.util.Optional.of(soi.getUUID()).equals(thu)), thu);
		}
		for (Class<? extends Mob> lop : java.util.List.of(Breeze.class, Creaking.class)) {
			Mob m = than(lop);
			m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, nguoiCu);
			VaiNguLinhSu.keoSang(m, soi);
			Object nho = m.getBrain().getMemoryInternal(MemoryModuleType.ATTACK_TARGET);
			Kiem.dung(lop.getSimpleName() + " giữ nguyên người đang đánh", nho instanceof java.util.Optional<?> o && o.orElse(null) == nguoiCu, "ô mục tiêu");
		}
		Breeze breeze = rong(Breeze.class);
		Kiem.dung("luật của game: breeze không đánh được sói", !breeze.canAttack(soi), "");
		Kiem.xong();
	}

	private static LivingEntity dich(Class<? extends LivingEntity> lop, long so) throws Exception {
		LivingEntity e = rong(lop);
		dat(Entity.class, "uuid", e, new UUID(0, so));
		return e;
	}

	/** Hồn sói và người giả: Mob.setTarget hỏi đích có coi được là kẻ địch không, con thật phải có đủ dữ liệu đồng bộ mới trả lời được. */
	private static final class Soi extends Wolf {
		private Soi() {
			super(null, null);
		}

		@Override
		public boolean canBeSeenAsEnemy() {
			return true;
		}
	}

	private static final class Bia extends Skeleton {
		private Bia() {
			super(null, null);
		}

		@Override
		public boolean canBeSeenAsEnemy() {
			return true;
		}
	}

	@SuppressWarnings("unchecked")
	private static <T extends LivingEntity> T than(Class<T> lop) throws Exception {
		T m = rong(lop);
		dat(Entity.class, "random", m, RandomSource.create(1));
		dat(Entity.class, "type", m, EntityTypes.class.getField(lop == PiglinBrute.class ? "PIGLIN_BRUTE" : lop.getSimpleName().toUpperCase(java.util.Locale.ROOT)).get(null));
		Field nguon = lop.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		dat(LivingEntity.class, "brain", m, ((Brain.Provider<T>) nguon.get(null)).makeBrain(m, Brain.Packed.EMPTY));
		return m;
	}

	@SuppressWarnings("unchecked")
	private static <T> T rong(Class<T> lop) throws Exception {
		Field f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
		f.setAccessible(true);
		return (T) ((sun.misc.Unsafe) f.get(null)).allocateInstance(lop);
	}

	private static void dat(Class<?> lop, String ten, Object cua, Object gt) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		f.set(cua, gt);
	}
}
