package dq2nen.mixin;

import dq2nen.Nhip2;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Đường sinh tự nhiên chung ở chơi đơn (cùng chỗ gắn với dqquai.mixin.NaturalSpawnerMixin); phantom, tuần tra, vây làng xem SinhRiengDonMixin.
 * Chạm quái thường vì việc thay da diễn ra trước khi quái có thẻ; Nhip2.sinhDon không làm gì trên server riêng, công tắc nd.quai tắt thì không đổi gì.
 * require = 0: mod khác sửa mất chỗ này thì chỉ mất quái 2.0 ra tự nhiên, game vẫn mở được.
 */
@Mixin(NaturalSpawner.class)
abstract class SinhDonMixin {
	@ModifyArg(
		method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
		require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private static Entity dq2$quaiChoiDon(Entity e) {
		return Nhip2.sinhDon(e);
	}
}
