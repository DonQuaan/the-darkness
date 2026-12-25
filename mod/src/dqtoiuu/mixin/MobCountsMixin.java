package dqtoiuu.mixin;

import dqtoiuu.DemQuai;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.world.level.LocalMobCapCalculator$MobCounts")
abstract class MobCountsMixin implements DemQuai {
	@Shadow
	@Final
	private Object2IntMap<MobCategory> counts;

	@Override
	public int dqtoiuu$dem(MobCategory nhom) {
		return counts.getOrDefault(nhom, 0);
	}
}
