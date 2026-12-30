package dq2quai;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.skeleton.Skeleton;

/** Hàm chung chỉ mục tiêu: năm thân đọc não (trí não thật của game) và tầm ép được của từng thân. */
public class ThuNhamChung {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		chiMucTieu();
		tamEp();
		khuat();
		Kiem.xong();
	}

	private static void chiMucTieu() throws Exception {
		LivingEntity mot = dich(1), hai = dich(2);
		Mob[] than = {than(PiglinBrute.class, EntityTypes.PIGLIN_BRUTE), than(Piglin.class, EntityTypes.PIGLIN), than(Hoglin.class, EntityTypes.HOGLIN),
			than(Zoglin.class, EntityTypes.ZOGLIN), than(Breeze.class, EntityTypes.BREEZE)};
		for (Mob m : than) {
			boolean heo = m instanceof PiglinBrute || m instanceof Piglin;
			boolean dung = true;
			for (LivingEntity p : new LivingEntity[] {mot, hai, mot}) {
				SoQuai.nham(m, p);
				Object thu = m.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT);
				Object nho = m.getBrain().getMemoryInternal(MemoryModuleType.ATTACK_TARGET);
				// breeze chỉ đánh người và người sắt nên getTarget() bỏ đích giả: xét thẳng ô nhớ
				dung &= nho instanceof java.util.Optional<?> o && o.orElse(null) == p && (m instanceof Breeze || m.getTarget() == p)
					&& (heo ? java.util.Optional.of(p.getUUID()).equals(thu) : thu == null);
			}
			Kiem.dung(m.getClass().getSimpleName() + " đọc đúng người vừa được chỉ" + (heo ? ", mối thù đổi theo" : ""), dung, "đổi người ba lần");
		}
	}

	private static void tamEp() throws Exception {
		PiglinBrute brute = than(PiglinBrute.class, EntityTypes.PIGLIN_BRUTE);
		Kiem.gan("brute chỉ ép được trong 12 khối", SoQuai.tamNham(brute, 32), 12, 1e-9);
		Kiem.gan("xin gần hơn tầm nhìn thì giữ số xin", SoQuai.tamNham(brute, 8), 8, 1e-9);
		Kiem.gan("piglin thường 16 khối", SoQuai.tamNham(than(Piglin.class, EntityTypes.PIGLIN), 32), 16, 1e-9);
		Kiem.gan("breeze 24 khối", SoQuai.tamNham(than(Breeze.class, EntityTypes.BREEZE), 32), 24, 1e-9);
		Kiem.gan("hoglin giữ người ở xa được", SoQuai.tamNham(than(Hoglin.class, EntityTypes.HOGLIN), 32), 32, 0);
		Kiem.gan("zoglin giữ người ở xa được", SoQuai.tamNham(than(Zoglin.class, EntityTypes.ZOGLIN), 32), 32, 0);
		Kiem.gan("thân thường không bị cắt tầm", SoQuai.tamNham(than(Skeleton.class, EntityTypes.SKELETON), 32), 32, 0);
		brute.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48);
		Kiem.gan("thân được nới tầm nhìn thì ép được xa theo", SoQuai.tamNham(brute, 32), 32, 0);
	}

	/** Người gỗ chỉ giữ được người nó đang thấy: ép người khuất thì mục tiêu chớp tắt, câu báo "quay sang đánh bạn" lặp mỗi giây. */
	private static void khuat() throws Exception {
		ServerPlayer thay = rong(ServerPlayer.class), an = rong(ServerPlayer.class);
		thay.setId(3); // danh sách so hai thực thể bằng số này
		an.setId(4);
		Creaking go = than(CoAi.class, EntityTypes.CREAKING);
		Kiem.dung("người gỗ chưa thấy ai thì không ép được", !SoQuai.conThay(go, thay), "");
		go.getBrain().setMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYERS, List.of(thay));
		Kiem.dung("người gỗ thấy ai thì ép được người ấy, người khuất thì không", SoQuai.conThay(go, thay) && !SoQuai.conThay(go, an), "");
		Kiem.dung("heo và thân thường không xét khuất", SoQuai.conThay(than(Hoglin.class, EntityTypes.HOGLIN), an)
			&& SoQuai.conThay(than(PiglinBrute.class, EntityTypes.PIGLIN_BRUTE), an) && SoQuai.conThay(than(Skeleton.class, EntityTypes.SKELETON), an), "");
	}

	/** Người gỗ có trí khôn: con dựng rỗng không có dữ liệu đồng bộ để trả lời. */
	private static final class CoAi extends Creaking {
		private CoAi() {
			super(null, null);
		}

		@Override
		public boolean isNoAi() {
			return false;
		}
	}

	private static LivingEntity dich(long so) throws Exception {
		Skeleton s = rong(Bia.class);
		dat(Entity.class, "uuid", s, new UUID(0, so));
		dat(Entity.class, "type", s, EntityTypes.SKELETON); // Mob.canAttack hỏi loại của đích
		return s;
	}

	/** Đích giả: Mob.setTarget hỏi đích có coi được là kẻ địch không, con thật phải có đủ dữ liệu đồng bộ mới trả lời được. */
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
	private static <T extends LivingEntity> T than(Class<T> lop, EntityType<?> loai) throws Exception {
		T m = rong(lop);
		dat(Entity.class, "random", m, RandomSource.create(1));
		dat(Entity.class, "type", m, loai);
		dat(LivingEntity.class, "attributes", m, new AttributeMap(DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) loai)));
		if (m instanceof Skeleton) return m;
		Field nguon = (m instanceof Creaking ? Creaking.class : lop).getDeclaredField("BRAIN_PROVIDER");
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
