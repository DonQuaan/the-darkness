package dqboss;

import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Giữ thân boss dữ liệu đúng là boss: loài thú làm thân vẫn chạy mã gốc của nó mỗi tick, và vài loài tự đổi tốc, tự đứng sững hay tự co mình.
 * Mỗi trận một bản, Tran gọi. Thứ nào chỉ chặn được ngay trong mã của game thì ở các mixin hỏi {@link #la}. Mười hai boss gốc không qua đây.
 */
public final class GiuThan {
	/** Tốc chạy gốc Tran để lại ở cuối nhịp trước; chưa có trận nào chạm vào thì là NaN. */
	private double toc = Double.NaN;

	GiuThan() {}

	/** Thân của một boss dữ liệu đang có trận. Mixin hỏi mỗi tick nên xét thẻ trước. */
	public static boolean la(Entity e) {
		if (!e.entityTags().contains(DqBoss.THE)) return false;
		Tran t = SoTran.cua(e.getUUID());
		return t != null && t.loai.laDuLieu();
	}

	/** Boss, hoặc lính của boss: không bao giờ được đổi sang loài khác, vì đổi là con cũ biến mất. */
	public static boolean khongDoiLoai(Entity e) {
		return e.entityTags().contains(DqBoss.THE) || e.entityTags().contains(DqBoss.LINH);
	}

	/** Boss vừa vào thế giới, chỉ số đã đặt xong. */
	void nhan(Mob m) {
		Tran.dat(m, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1); // cầu gió và thuốc nổ không hỏi KNOCKBACK_RESISTANCE: thổi boss văng khỏi sân được
		cuoi(m);
	}

	/** Đầu nhịp trận: trả lại những gì mã gốc của thân vừa đổi từ cuối nhịp trước. */
	void dau(Mob m) {
		switch (m) {
			// mỗi tick ravager kéo tốc gốc về 0,3 (0 khi khựng); trả đúng số Tran để lại, kể cả phần luật sân vừa nhân thêm
			case Ravager r -> {
				if (!Double.isNaN(toc) && r.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) != toc) Tran.dat(r, Attributes.MOVEMENT_SPEED, toc);
			}
			// ăn đòn thì một phần ba số lần ngựa chồm lên, đứng trên cỏ thì cúi gặm: cả hai đều đứng sững một hai giây
			case AbstractHorse h -> {
				if (h.isStanding()) h.clearStanding();
				if (h.isEating()) h.setEating(false);
			}
			// ăn đòn là cuộn mình, từ đó chỉ còn nhận nửa sát thương; ý chí đã gỡ nên nó không bao giờ tự duỗi ra
			case Armadillo a -> {
				if (a.isScared()) a.switchToState(Armadillo.ArmadilloState.IDLE);
			}
			// trúng đòn dưới nước thì giả chết; ý chí đã gỡ nên không có gì đếm lùi, nó nằm im mãi
			case Axolotl x -> {
				if (x.getBrain().hasMemoryValue(MemoryModuleType.PLAY_DEAD_TICKS)) x.getBrain().eraseMemory(MemoryModuleType.PLAY_DEAD_TICKS);
				if (x.isPlayingDead()) x.setPlayingDead(false);
			}
			default -> {}
		}
	}

	/** Cuối nhịp trận: nhớ tốc mà Tran, chiêu và luật sân đã chốt. */
	void cuoi(Mob m) {
		if (m instanceof Ravager) toc = m.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
	}

	/**
	 * Chỗ kéo boss về: giữa sân. Giữa sân bị lấp khối hay bị đào mất sàn thì chỗ dùng được gần nhất trong 8 khối quanh đó; không có thì vẫn giữa sân, bộ xét kẹt lo tiếp.
	 * san: đưa một điểm về chỗ thân này đứng (bay, bơi) được, null là không được. duoc: đủ chỗ cho cả thân và còn sàn (hay nước) đỡ.
	 */
	static Vec3 choVe(Vec3 nha, UnaryOperator<@Nullable Vec3> san, Predicate<Vec3> duoc) {
		if (duoc.test(nha)) return nha;
		for (int r = 0; r <= 8; r += 2) for (int i = 0; i < (r == 0 ? 1 : 8); i++) {
			double g = Math.PI * i / 4;
			Vec3 c = san.apply(nha.add(Math.cos(g) * r, 0, Math.sin(g) * r));
			if (c != null && Math.abs(c.y - nha.y) <= 5 && duoc.test(c)) return c;
		}
		return nha;
	}
}
