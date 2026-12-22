package dqquai.mixin;

import dqquai.XepHang;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Phantom, đội tuần tra cướp bóc và zombie vây làng cũng sinh tự nhiên nhưng có bộ sinh riêng. require = 0: mod khác thay mất bộ sinh thì chỉ mất hạng ở đó, server vẫn chạy. */
@Mixin({PhantomSpawner.class, PatrolSpawner.class, VillageSiege.class})
abstract class SinhRiengMixin {
	@ModifyArg(method = {"tick", "spawnPatrolMember", "trySpawn"}, require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private Entity dqquai$quayHang(Entity e) {
		XepHang.sinhTuNhien(e);
		return e;
	}
}
