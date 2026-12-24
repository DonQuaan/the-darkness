package dqtoiuu.mixin;

import dqtoiuu.DqToiUu;
import dqtoiuu.Xa;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Mob.class)
abstract class MobMixin implements Xa {
	@Unique
	private boolean dqtoiuu$xa;
	@Unique
	private long dqtoiuu$xetLuc = Long.MIN_VALUE;

	@Override
	public boolean dqtoiuu$xa() {
		Mob m = (Mob) (Object) this;
		long nay = m.level().getGameTime();
		if (nay >= dqtoiuu$xetLuc) {
			dqtoiuu$xetLuc = nay + 20;
			dqtoiuu$xa = DqToiUu.chayThua(m);
		} else if (dqtoiuu$xa && m.hurtTime > 0) dqtoiuu$xa = false; // vừa bị đánh từ xa: chạy đủ ngay
		return dqtoiuu$xa;
	}
}
