package dqboss.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqboss.GiuThan;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Mất máu là phù thuỷ lôi thuốc ra uống: mỗi lần 32 tick bị trừ thẳng 0,25 tốc (gần như đứng im), tự hồi máu, uống xong thì tay trống trơn.
 * Các lượt bốc xác suất trong aiStep chỉ để quyết định uống hay không (và rắc ít hạt phép), nên boss dữ liệu luôn bốc trượt.
 */
@Mixin(Witch.class)
abstract class WitchMixin {
	@WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"), require = 0)
	private float dqboss$khongUongThuoc(RandomSource r, Operation<Float> goc) {
		return GiuThan.la((Witch) (Object) this) ? 1 : goc.call(r);
	}
}
