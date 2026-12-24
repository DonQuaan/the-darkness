package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dqtoiuu.DemQuai;
import dqtoiuu.DqToiUu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.LocalMobCapCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Game hỏi hàm này cho từng chunk trước khi thử sinh quái tự nhiên: có người nào ở gần mà quanh họ chưa đủ quái không. Hạ trần theo từng
 * người ở đây thì chunk chỉ có họ ở gần khỏi thử sinh luôn. Lồng, công trình sinh sẵn, raid, boss, lệnh không qua đây.
 */
@Mixin(LocalMobCapCalculator.class)
abstract class LocalMobCapMixin {
	@WrapOperation(method = "canSpawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LocalMobCapCalculator$MobCounts;canSpawn(Lnet/minecraft/world/entity/MobCategory;)Z"))
	private boolean dqtoiuu$tranTungNguoi(@Coerce Object dem, MobCategory nhom, Operation<Boolean> goc, @Local ServerPlayer p) {
		return goc.call(dem, nhom) && DqToiUu.choSinh(p, nhom, ((DemQuai) dem).dqtoiuu$dem(nhom));
	}
}
