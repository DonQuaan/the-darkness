package dq2vai;

import chung.Kiem;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.WritableLevelData;

/** Thiết Vệ ép mục tiêu trên trí não thật: họ piglin giữ được vì có cả mối thù, breeze và warden vẫn được ghi mục tiêu. */
public class ThuThietVeNham {
	public static void main(String[] a) throws Exception {
		Kiem.moGame();
		ServerPlayer mot = nguoi(1), hai = nguoi(2);
		for (Class<? extends Mob> lop : java.util.List.of(PiglinBrute.class, Piglin.class, Hoglin.class, Zoglin.class, Breeze.class, Warden.class)) {
			Mob m = than(lop);
			boolean heo = m instanceof PiglinBrute || m instanceof Piglin;
			boolean dung = true;
			for (ServerPlayer p : new ServerPlayer[] {mot, hai, mot}) {
				VaiThietVe.nham(m, p);
				Object dich = m.getBrain().getMemoryInternal(MemoryModuleType.ATTACK_TARGET), thu = m.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT);
				dung &= dich instanceof Optional<?> o && o.orElse(null) == p && (!heo || Optional.of(p.getUUID()).equals(thu));
			}
			Kiem.dung(lop.getSimpleName() + " quay sang đúng người được ép" + (heo ? ", mối thù đổi theo" : ""), dung, m.getBrain().getMemoryInternal(MemoryModuleType.ATTACK_TARGET) != null);
		}
		// đã nhắm đúng người thì nhịp giữ mắt vẫn kéo mối thù về: não còn thù người khác thì sớm muộn nó bỏ người đang đánh
		for (Class<? extends Mob> lop : java.util.List.of(PiglinBrute.class, Piglin.class, Hoglin.class, Zoglin.class, Breeze.class)) {
			Mob m = than(lop);
			boolean heo = m instanceof PiglinBrute || m instanceof Piglin;
			m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, mot);
			if (heo) m.getBrain().setMemory(MemoryModuleType.ANGRY_AT, hai.getUUID());
			VaiThietVe.giuMat(m, mot);
			Object thu = m.getBrain().getMemoryInternal(MemoryModuleType.ANGRY_AT);
			Kiem.dung(lop.getSimpleName() + " đang nhắm Thiết Vệ: giữ nguyên mục tiêu" + (heo ? ", mối thù theo về người ấy" : ""),
				m.getTarget() == mot && (!heo || Optional.of(mot.getUUID()).equals(thu)), thu);
		}
		Kiem.xong();
	}

	private static ServerPlayer nguoi(long so) throws Exception {
		ServerPlayer p = rong(Nguoi.class);
		dat(Entity.class, "uuid", p, new UUID(0, so));
		dat(Entity.class, "type", p, EntityTypes.PLAYER);
		ServerPlayerGameMode che = rong(ServerPlayerGameMode.class);
		dat(ServerPlayerGameMode.class, "gameModeForPlayer", che, GameType.SURVIVAL);
		dat(ServerPlayer.class, "gameMode", p, che);
		return p;
	}

	/** Người giả: Mob.setTarget hỏi đích có coi được là kẻ địch không. */
	private static final class Nguoi extends ServerPlayer {
		private Nguoi() {
			super(null, null, null, null);
		}

		@Override
		public boolean canBeSeenAsEnemy() {
			return true;
		}
	}

	/** Thế giới rỗng ở độ khó thường, đủ cho luật "được đánh người chơi" của game. */
	private static ServerLevel theGioi() throws Exception {
		ServerLevel w = rong(ServerLevel.class);
		dat(Level.class, "levelData", w, Proxy.newProxyInstance(ThuThietVeNham.class.getClassLoader(), new Class<?>[] {WritableLevelData.class},
			(o, viec, so) -> viec.getName().equals("getDifficulty") ? Difficulty.NORMAL : null));
		return w;
	}

	private static String maLoai(Class<?> lop) {
		return lop == PiglinBrute.class ? "PIGLIN_BRUTE" : lop.getSimpleName().toUpperCase(Locale.ROOT);
	}

	@SuppressWarnings("unchecked")
	private static <T extends LivingEntity> T than(Class<T> lop) throws Exception {
		T m = rong(lop);
		dat(Entity.class, "random", m, RandomSource.create(1));
		dat(Entity.class, "level", m, theGioi());
		dat(LivingEntity.class, "attributes", m, new AttributeMap(DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) EntityTypes.class.getField(maLoai(lop)).get(null))));
		dat(Entity.class, "type", m, EntityTypes.class.getField(maLoai(lop)).get(null));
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
