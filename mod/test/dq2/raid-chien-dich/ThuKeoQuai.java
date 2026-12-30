package dq2raid;

import chung.Kiem;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.phys.Vec3;

/** Kéo quái về lõi, về xe trong lúc nó thấy người: thân thật và bộ chọn việc thật của game, hai việc nhắm và cận chiến làm đúng như việc gốc. */
public class ThuKeoQuai {
	private static final Vec3 LOI = new Vec3(10, 64, 0);

	/** Chỉ nhớ đang đi đâu. */
	static class Duong extends GroundPathNavigation {
		Vec3 toi;

		Duong(Mob m) {
			super(m, null);
		}

		@Override
		public boolean moveTo(double x, double y, double z, double toc) {
			toi = new Vec3(x, y, z);
			return true;
		}

		@Override
		public void stop() {
			toi = null;
		}
	}

	/** Người đứng trước mặt quái: còn sống, thấy được. Thân dựng ngoài game không có máu nên trả lời thẳng. */
	static class Nguoi extends Skeleton {
		Nguoi() {
			super(null, null);
		}

		@Override
		public boolean canBeSeenAsEnemy() {
			return true;
		}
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

	/** Một con quái đứng trong tầm nhìn của người: lúc nào không có mục tiêu là nhắm người, có mục tiêu là chạy tới người. */
	private static final class Con {
		final Mob m = rong(Husk.class);
		final Duong duong = rong(Duong.class);
		final GoalSelector nham = new GoalSelector(), viec = new GoalSelector();
		final LivingEntity nguoi = rong(Nguoi.class);
		final Random ngau = new Random(3);
		int nhipCoMucTieu, tick, hoiLuc = -20;

		Con() throws Exception {
			dat(Entity.class, "tags", m, new HashSet<String>());
			dat(Entity.class, "random", m, RandomSource.create(1));
			dat(LivingEntity.class, "brain", m, new Brain<>());
			dat(Mob.class, "navigation", m, duong);
			dat(Entity.class, "uuid", nguoi, new UUID(1, 2));
			dat(Entity.class, "type", m, EntityTypes.HUSK);
			dat(Entity.class, "type", nguoi, EntityTypes.SKELETON);
			KeoQuai.CHON_MUC.set(m, nham);
			// NearestAttackableTargetGoal: mỗi lượt xét một phần năm là tìm người, mất mục tiêu thì dừng
			nham.addGoal(2, new Goal() {
				{
					setFlags(EnumSet.of(Goal.Flag.TARGET));
				}

				@Override public boolean canUse() { return ngau.nextInt(5) == 0; }

				@Override public boolean canContinueToUse() { return m.getTarget() != null; }

				@Override public void start() { m.setTarget(nguoi); }

				@Override public void stop() { m.setTarget(null); }
			});
			// MeleeAttackGoal: hai lần hỏi cách nhau ít nhất 20 tick, dừng là xoá đường đang đi
			viec.addGoal(2, new Goal() {
				{
					setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
				}

				@Override
				public boolean canUse() {
					if (tick - hoiLuc < 20) return false;
					hoiLuc = tick;
					return m.getTarget() != null;
				}

				@Override public boolean canContinueToUse() { return m.getTarget() != null; }

				@Override public void start() { duong.toi = Vec3.ZERO; }

				@Override public void stop() { duong.stop(); }
			});
		}

		/** Một nhịp raid: mười tick, thân xét việc mỗi hai tick như game. Trả số lượt xét mà nó đang đi về lõi. */
		int nhip() {
			int ve = 0;
			for (int i = 0; i < 5; i++) {
				tick += 2;
				nham.tick();
				viec.tick();
				if (m.getTarget() != null) nhipCoMucTieu++;
				if (LOI.equals(duong.toi)) ve++;
			}
			return ve;
		}
	}

	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		Kiem.dung("mở được bộ chọn mục tiêu của thân", KeoQuai.CHON_MUC != null, "");
		cachCu();
		keo();
		haiBen();
		triNho();
		chonNguoi();
		tuLai();
		Kiem.xong();
	}

	/**
	 * Bài phải thấy được lỗi đã xảy ra trên máy thử: chỉ xoá mục tiêu rồi chỉ đường thì con quái đứng lại hoặc đuổi người.
	 * Đây mới là phần do việc gốc của thân; khung quái và nết còn kéo thêm khi người ở gần, phần ấy chỉ đo được trong game.
	 * Việc cận chiến chỉ được hỏi mỗi 20 tick, nhịp raid 10 tick, nên lượt hỏi luôn rơi đúng một chỗ trong nhịp: thử đủ năm chỗ.
	 */
	private static void cachCu() throws Exception {
		int[] ve = new int[5];
		int tong = 0;
		for (int cho = 0; cho < 5; cho++) {
			Con c = new Con();
			c.hoiLuc = 2 + 2 * cho - 20;
			for (int i = 0; i < 200; i++) {
				c.m.setTarget(null);
				c.duong.moveTo(LOI.x, LOI.y, LOI.z, 1.1);
				ve[cho] += c.nhip();
			}
			tong += ve[cho];
		}
		Kiem.dung("cách cũ: rơi chỗ nào cũng mất hơn một phần mười số lượt đi về lõi, tính chung mất hơn một phần năm", tong < 4000 && Arrays.stream(ve).max().getAsInt() < 900,
			"số lượt trên 1000 theo chỗ rơi " + Arrays.toString(ve));
	}

	private static void keo() throws Exception {
		Con c = new Con();
		c.nhip();
		c.nhipCoMucTieu = 0;
		int ve = 0;
		for (int i = 0; i < 200; i++) {
			KeoQuai.keo(c.m, "x", LOI, false);
			ve += c.nhip();
		}
		Kiem.dung("kéo: từ nhịp thứ hai lúc nào cũng đi về lõi, không nhắm ai", ve >= 995 && c.nhipCoMucTieu == 0, ve + " trên 1000, có mục tiêu " + c.nhipCoMucTieu);
		KeoQuai.keo(c.m, "x", LOI, true);
		Kiem.dung("tới nơi thì dừng chân", c.duong.toi == null && c.nhip() == 0 && c.m.getTarget() == null, c.duong.toi);
		KeoQuai.tha(c.m, "x");
		for (int i = 0; i < 5; i++) c.nhip();
		Kiem.dung("thả ra thì quay lại nhắm người, không sót thẻ", c.m.getTarget() == c.nguoi && c.m.entityTags().isEmpty(), c.m.entityTags());
	}

	private static void haiBen() throws Exception {
		Con c = new Con();
		KeoQuai.keo(c.m, "x", LOI, false);
		KeoQuai.keo(c.m, "y", LOI, false);
		KeoQuai.tha(c.m, "x");
		for (int i = 0; i < 5; i++) c.nhip();
		Kiem.dung("hai bên cùng kéo, một bên thả thì vẫn còn bị kéo", c.m.getTarget() == null, c.m.entityTags());
		KeoQuai.tha(c.m, "y");
		for (int i = 0; i < 5; i++) c.nhip();
		Kiem.dung("bên cuối cùng thả thì nhắm lại người", c.m.getTarget() == c.nguoi, c.m.entityTags());
		Con k = new Con();
		KeoQuai.CHON_MUC.set(k.m, k.nham);
		k.nham.setControlFlag(Goal.Flag.TARGET, false); // nết cắp đồ đang khoá
		KeoQuai.tha(k.m, "x");
		for (int i = 0; i < 5; i++) k.nhip();
		Kiem.dung("con không bị kéo thì thả không mở khoá của nết khác", k.m.getTarget() == null, "");
	}

	@SuppressWarnings("unchecked")
	private static void triNho() throws Exception {
		PiglinBrute heo = rong(PiglinBrute.class);
		dat(Entity.class, "random", heo, RandomSource.create(1));
		Field nguon = PiglinBrute.class.getDeclaredField("BRAIN_PROVIDER");
		nguon.setAccessible(true);
		Brain<?> b = ((Brain.Provider<PiglinBrute>) nguon.get(null)).makeBrain(heo, Brain.Packed.EMPTY);
		LivingEntity nguoi = rong(Nguoi.class);
		b.setMemory(MemoryModuleType.ATTACK_TARGET, nguoi);
		b.setMemory(MemoryModuleType.ANGRY_AT, new UUID(1, 2));
		KeoQuai.quen(b);
		Kiem.dung("thân nhắm bằng trí nhớ cũng quên người", !b.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && !b.hasMemoryValue(MemoryModuleType.ANGRY_AT), "");
	}

	/** Mỗi thân đọc một ô khác nhau để chọn người: hỏi đúng hàm chọn mục tiêu của game trước và sau khi quên. */
	private static void chonNguoi() throws Exception {
		LivingEntity nguoi = rong(Nguoi.class);
		for (Class<? extends Mob> lop : List.of(Piglin.class, Breeze.class)) {
			Mob m = rong(lop);
			dat(Entity.class, "random", m, RandomSource.create(1));
			Field nguon = lop.getDeclaredField("BRAIN_PROVIDER");
			nguon.setAccessible(true);
			@SuppressWarnings("unchecked")
			Brain<?> b = ((Brain.Provider<Mob>) nguon.get(null)).makeBrain(m, Brain.Packed.EMPTY);
			var o = lop == Piglin.class ? MemoryModuleType.NEAREST_TARGETABLE_PLAYER_NOT_WEARING_GOLD : MemoryModuleType.NEAREST_ATTACKABLE;
			nho(b, o, nguoi);
			boolean co = b.hasMemoryValue(o);
			KeoQuai.quen(b);
			Kiem.dung(lop.getSimpleName() + " quên cả người nó vừa chọn", co && !b.hasMemoryValue(o), o + " trước " + co);
		}
	}

	@SuppressWarnings("unchecked")
	private static <T> void nho(Brain<?> b, MemoryModuleType<T> o, Object gt) {
		b.setMemory(o, (T) gt);
	}

	/** Thân không theo đường được chỉ thì không khoá: nó phải còn nhắm được người. */
	private static void tuLai() throws Exception {
		for (Class<? extends Mob> lop : List.of(Slime.class, Vex.class, Shulker.class)) {
			Mob m = rong(lop);
			GoalSelector nham = new GoalSelector();
			boolean[] chay = {false};
			nham.addGoal(1, new Goal() {
				{
					setFlags(EnumSet.of(Goal.Flag.TARGET));
				}

				@Override public boolean canUse() { return true; }

				@Override public void start() { chay[0] = true; }
			});
			dat(Entity.class, "tags", m, new HashSet<String>());
			KeoQuai.CHON_MUC.set(m, nham);
			KeoQuai.keo(m, "x", LOI, false);
			nham.tick();
			Kiem.dung(lop.getSimpleName() + " tự lái: không bị khoá, vẫn đánh người", !KeoQuai.theoDuong(m) && chay[0] && m.entityTags().isEmpty(), m.entityTags());
		}
		Kiem.dung("thân đi bộ và bay theo đường thì vẫn kéo được", KeoQuai.theoDuong(rong(Husk.class)) && KeoQuai.theoDuong(rong(Blaze.class)) && KeoQuai.theoDuong(rong(Breeze.class)), "");
	}
}
