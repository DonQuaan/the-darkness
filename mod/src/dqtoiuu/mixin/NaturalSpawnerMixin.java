package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dqtoiuu.DqToiUu;
import java.util.List;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnerMixin {
	@ModifyReturnValue(method = "getFilteredSpawningCategories", at = @At("RETURN"))
	private static List<MobCategory> dqtoiuu$van(List<MobCategory> ds, @Local(argsOnly = true) NaturalSpawner.SpawnState st) {
		return DqToiUu.loc(st, ds);
	}
}
