package dqboss;

import dq2nen.Khoi2;
import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.Target;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bộ đi đường cho boss dữ liệu thân rộng. Game coi một ô đường đi là góc nhỏ nhất của khối ô mà thân chiếm, nhưng lại lấy ô ở giữa thân làm ô đầu, và
 * tính là đã tới ô khi giữa thân còn cách góc ấy nửa bề ngang. Thân một khối thì không sao; thân bảy khối thì đường tính cho chỗ lệch bốn khối so với
 * thân thật, rồi bị cắt góc tới bảy khối: đường vòng qua cột mà thân cứ húc thẳng vào cột, đứng đó tới lúc bộ chống kẹt dịch nó đi.
 * Ở đây ô đầu, ô đích và lúc tính là đã tới đều theo đúng thân.
 */
final class DuongRong extends GroundPathNavigation {
	/** Chạy thử ngoài game, người đứng sát sau cột: rộng 2,8 thì bộ của game đã có lần kẹt, 2,66 trở xuống thì chưa lần nào, nên để nguyên. */
	static final double TU_RONG = 2.7;
	/** Giữa thân cách điểm phải tới chừng này theo mỗi trục là tới. Lớn hơn nửa khối, vì ô đầu làm tròn lệch tới nửa khối, không thì boss lùi lại lấy đà. */
	private static final double TOI = 0.6;
	/** null khi game đổi tên trường: boss đi bằng bộ của game như cũ. */
	private static final @Nullable Field DUONG = duong();

	DuongRong(Mob m, Level w) {
		super(m, w);
	}

	/**
	 * Thay bộ đi đường của boss đi bộ vừa vào thế giới. rong: bề ngang thật, vì lúc này game chưa phóng thân theo SCALE. Thân bơi, leo tường, đi trên
	 * dung nham có bộ riêng của loài thì để nguyên.
	 */
	static void lap(Mob m, double rong) {
		PathNavigation cu = m.getNavigation();
		if (DUONG == null || rong < TU_RONG || cu.getClass() != GroundPathNavigation.class) return;
		DuongRong moi = new DuongRong(m, m.level());
		var a = cu.getNodeEvaluator();
		var b = moi.getNodeEvaluator();
		b.setCanFloat(a.canFloat());
		b.setCanPassDoors(a.canPassDoors());
		b.setCanOpenDoors(a.canOpenDoors());
		b.setCanWalkOverFences(a.canWalkOverFences());
		cu.stop();
		try {
			DUONG.set(m, moi);
		} catch (IllegalAccessException e) {
			Khoi2.LOG.error("[Boss2] khong thay duoc bo di duong cua boss than rong", e);
		}
	}

	private static @Nullable Field duong() {
		try {
			Field f = Mob.class.getDeclaredField("navigation");
			f.setAccessible(true);
			return f;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Khoi2.LOG.error("[Boss2] khong mo duoc bo di duong cua boss than rong", e);
			return null;
		}
	}

	/** Ô góc nhỏ nhất của khối rong ô ôm sát một thân có tâm ở x nhất. */
	static int goc(double x, int rong) {
		return Mth.floor(x - rong / 2.0 + 0.5);
	}

	@Override
	protected PathFinder createPathFinder(int toiDa) {
		nodeEvaluator = new Xet();
		return new PathFinder(nodeEvaluator, toiDa);
	}

	@Override
	protected void followThePath() {
		// ô đường lấy độ cao của chỗ cao nhất trong cả khối ô, thân hẹp hơn khối ấy nên có khi đứng thấp hơn một bậc
		Vec3 o = getTempMobPos(), toi = path.getNextEntityPos(mob);
		if (Math.abs(o.x - toi.x) < TOI && Math.abs(o.z - toi.z) < TOI && Math.abs(mob.getY() - toi.y) <= Math.max(1, mob.maxUpStep())) {
			path.advance();
			// như advancePath (private) của game: vừa tới một ô thì đếm lại lúc xét đứng im, không thì người chạy vòng làm boss bị coi là kẹt
			lastStuckCheck = tick;
			lastStuckCheckPos = o;
		}
		doStuckDetection(o);
	}

	private static final class Xet extends WalkNodeEvaluator {
		@Override
		public Node getStart() {
			int y = super.getStart().y; // cách game dò mặt đất dưới chân vẫn đúng
			return getStartNode(new BlockPos(goc(mob.getX(), entityWidth), y, goc(mob.getZ(), entityWidth)));
		}

		@Override
		public Target getTarget(double x, double y, double z) {
			return super.getTarget(goc(x + 0.5, entityWidth), y, goc(z + 0.5, entityWidth));
		}
	}
}
