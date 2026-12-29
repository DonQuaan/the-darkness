package dqmay.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dqmay.LongQuai;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lồng quái trong hộp máy farm: chạy khi không ai đứng gần, nghỉ khi cần gạt tắt. Lồng ở nơi khác giữ nguyên cách của game. */
@Mixin(BaseSpawner.class)
abstract class LongQuaiMixin {
	@ModifyReturnValue(method = "isNearPlayer", at = @At("RETURN"))
	private boolean dqmay$ganNguoi(boolean goc, @Local(argsOnly = true) Level w, @Local(argsOnly = true) BlockPos p) {
		return LongQuai.hoi(goc, w, p);
	}

	@ModifyArg(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
	private Entity dqmay$danhDau(Entity e) {
		return LongQuai.danhDau(e);
	}
}
