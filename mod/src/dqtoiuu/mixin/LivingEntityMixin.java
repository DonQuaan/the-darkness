package dqtoiuu.mixin;

import dqtoiuu.NhoBua;
import dqtoiuu.NhoThuocTinh;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin implements NhoThuocTinh, NhoBua {
	@Unique
	private long dqtoiuu$buaTick = Long.MIN_VALUE;
	@Unique
	private boolean dqtoiuu$coBua;
	@Unique
	private long dqtoiuu$tickRong = Long.MIN_VALUE;

	@Override
	public long dqtoiuu$tickRong() {
		return dqtoiuu$tickRong;
	}

	@Override
	public void dqtoiuu$datTickRong(long tick) {
		dqtoiuu$tickRong = tick;
	}

	@Override
	public long dqtoiuu$buaTick() {
		return dqtoiuu$buaTick;
	}

	@Override
	public boolean dqtoiuu$coBua() {
		return dqtoiuu$coBua;
	}

	@Override
	public void dqtoiuu$datBua(long tick, boolean co) {
		dqtoiuu$buaTick = tick;
		dqtoiuu$coBua = co;
	}
}
