package quantri.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import quantri.SatThuong;

/** Đánh dấu quái sinh từ lồng để miễn độ khó theo ngày. */
@Mixin(TrialSpawner.class)
abstract class TrialSpawnerMixin {
	@ModifyArg(method = "spawnMob", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private Entity quantri$danhDau(Entity e) {
		return SatThuong.danhDauSpawner(e);
	}
}
