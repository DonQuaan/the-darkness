package dqmay.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dqmay.Slime;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Game hỏi hàm này cho từng con trong đàn, đúng ô nó sắp hiện ra. Không chặn lúc bốc loài: con đầu đàn đứng ngoài vùng thì
 * mấy con sau vẫn lệch vào trong. Lồng, raid, boss, lệnh không qua đây.
 */
@Mixin(NaturalSpawner.class)
abstract class SinhMixin {
	@ModifyReturnValue(method = "isValidSpawnPostitionForType", at = @At("RETURN"))
	private static boolean dqmay$chiSlime(boolean duoc, @Local(argsOnly = true) ServerLevel w, @Local(argsOnly = true) MobCategory nhom,
		@Local(argsOnly = true) MobSpawnSettings.SpawnerData con, @Local(argsOnly = true) BlockPos.MutableBlockPos p) {
		return duoc && !Slime.chan(w, nhom, con.type(), p);
	}
}
