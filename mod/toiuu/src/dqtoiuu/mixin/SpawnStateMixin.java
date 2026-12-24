package dqtoiuu.mixin;

import dqtoiuu.DqToiUu;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.SpawnState.class)
abstract class SpawnStateMixin {
	@Inject(method = "canSpawnForCategoryLocal", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$soLe(MobCategory nhom, ChunkPos o, CallbackInfoReturnable<Boolean> cir) {
		if (!DqToiUu.toiLuot(nhom, o.x(), o.z())) cir.setReturnValue(false);
	}
}
