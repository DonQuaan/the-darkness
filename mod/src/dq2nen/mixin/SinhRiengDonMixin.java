package dq2nen.mixin;

import dq2nen.Nhip2;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Phantom, đội tuần tra cướp bóc và zombie vây làng ở chơi đơn: ba bộ sinh riêng, cùng chỗ gắn với dqquai.mixin.SinhRiengMixin.
 * Chạm quái thường như SinhDonMixin; không làm gì trên server riêng hay khi công tắc nd.quai tắt. require = 0: mất bộ sinh nào thì chỉ mất ở đó.
 */
@Mixin({PhantomSpawner.class, PatrolSpawner.class, VillageSiege.class})
abstract class SinhRiengDonMixin {
	@ModifyArg(method = {"tick", "spawnPatrolMember", "trySpawn"}, require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private Entity dq2$quaiChoiDon(Entity e) {
		return Nhip2.sinhDon(e);
	}
}
