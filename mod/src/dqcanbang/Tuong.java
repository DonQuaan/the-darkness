package dqcanbang;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Tuong {
	private static final double BUOC = 0.25;

	private Tuong() {}

	/** Đoạn đi ngang được theo hướng nhìn mà thân người không chạm khối nào, tối đa "tam". */
	public static double tamToi(Level w, Player p, double tam) {
		Vec3 huong = p.getLookAngle();
		var than = p.getBoundingBox().deflate(0.05);
		for (double d = BUOC; d <= tam; d += BUOC) {
			if (!w.noBlockCollision(p, than.move(huong.x * d, 0, huong.z * d))) return d - BUOC;
		}
		return tam;
	}
}
