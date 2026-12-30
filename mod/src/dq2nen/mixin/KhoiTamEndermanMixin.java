package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Enderman không bê khối tạm (tường rêu của quái hệ Gai): bê đi là hạ nó nhặt được khối thật. require = 0: game đổi hàm thì chỉ mất lớp chặn này. */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanTakeBlockGoal")
abstract class KhoiTamEndermanMixin {
	@ModifyExpressionValue(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean dq2$khongBe(boolean duoc, @Local Level w, @Local BlockPos o, @Local BlockState khoi) {
		return duoc && !KhoiTam.giu(w, o, khoi);
	}
}
