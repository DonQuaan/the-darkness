package dqquai.mixin;

import dqquai.XepHang;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Đường sinh tự nhiên chung; phantom, tuần tra, vây làng xem SinhRiengMixin. Lồng, trứng, lệnh, chuyển đổi, đột kích (raid) không qua đây nên không có hạng. */
@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnerMixin {
	@ModifyArg(
		method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private static Entity dqquai$quayHang(Entity e) {
		XepHang.sinhTuNhien(e);
		return e;
	}
}
