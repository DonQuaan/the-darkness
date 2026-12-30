package dq2raid;

import dq2nen.Khoi2;
import java.lang.reflect.Field;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Quái bỏ người để đi tới một chỗ (lõi, xe). ChienDich và LoiThanh cùng dùng, có lúc kéo cùng một con.
 * Chỉ setTarget(null) là chưa đủ: vài tick sau thân tự nhắm lại người, việc cận chiến chạy tiếp, rồi lúc bị xoá mục tiêu lần nữa thì việc ấy
 * dừng và xoá luôn đường vừa chỉ. Nên trong lúc kéo phải khoá hẳn bộ chọn mục tiêu của thân.
 */
final class KeoQuai {
	/** Thẻ trên con đang bị kéo, nối thêm tên bên kéo. Khung quái nhìn chính cái khoá (SoQuai.dangKhoa) mà thôi chỉ mục tiêu. */
	static final String THE = "dq2raid.keo.";
	private static final float TOC = 1.1f;
	/** null khi game đổi tên trường: quái vẫn được chỉ đường mỗi nhịp, chỉ là hay quay lại đuổi người. */
	static final @Nullable Field CHON_MUC = chonMuc();

	private KeoQuai() {}

	/** Gọi lại mỗi nhịp. toiNoi: đã đứng ở chỗ cần tới thì dừng chân. */
	static void keo(Mob m, String ben, Vec3 cho, boolean toiNoi) {
		if (!theoDuong(m)) return;
		m.addTag(THE + ben);
		khoa(m, true);
		m.setTarget(null);
		quen(m.getBrain());
		if (toiNoi) {
			m.getNavigation().stop();
			return;
		}
		m.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(cho, TOC, 1));
		m.getNavigation().moveTo(cho.x, cho.y, cho.z, TOC);
	}

	/** Thân tự lái, không theo đường được chỉ: khoá nó lại thì nó chỉ lượn vô định, chẳng tới đích mà cũng chẳng đánh ai. Để nó đánh người như thường. */
	static boolean theoDuong(Mob m) {
		return !(m instanceof AbstractCubeMob || m instanceof Phantom || m instanceof Vex || m instanceof Bat || m instanceof Shulker);
	}

	/** Bên này thôi kéo; không còn bên nào kéo thì con quái lại tự nhắm người. */
	static void tha(Mob m, String ben) {
		if (!m.removeTag(THE + ben)) return;
		for (String t : m.entityTags()) if (t.startsWith(THE)) return;
		khoa(m, false);
	}

	/** Heo, zoglin nhắm bằng trí nhớ chứ không bằng bộ chọn mục tiêu; ô nhớ mà thân không có thì game bỏ qua. Quên cả người vừa thấy, không thì tick sau nó nhắm lại. */
	static void quen(Brain<?> b) {
		b.eraseMemory(MemoryModuleType.ATTACK_TARGET);
		b.eraseMemory(MemoryModuleType.ANGRY_AT);
		b.eraseMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER);
		b.eraseMemory(MemoryModuleType.NEAREST_TARGETABLE_PLAYER_NOT_WEARING_GOLD); // piglin chọn người ở ô này
		b.eraseMemory(MemoryModuleType.NEAREST_ATTACKABLE); // breeze ở ô này
		b.eraseMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
	}

	private static void khoa(Mob m, boolean khoa) {
		if (CHON_MUC == null) return;
		try {
			((GoalSelector) CHON_MUC.get(m)).setControlFlag(Goal.Flag.TARGET, !khoa);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.error("[Raid2] khong khoa duoc bo chon muc tieu cua quai", e);
		}
	}

	private static @Nullable Field chonMuc() {
		try {
			Field f = Mob.class.getDeclaredField("targetSelector");
			f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Khoi2.LOG.error("[Raid2] khong mo duoc bo chon muc tieu cua quai", e);
			return null;
		}
	}
}
