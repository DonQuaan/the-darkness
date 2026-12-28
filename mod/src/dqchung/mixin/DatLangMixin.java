package dqchung.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dqchung.SoVung;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Đất Lặng: quái không tự sinh ngoài trời trong vùng đã khai. Nối chuỗi được với SinhMixin của gói máy vì cả hai chỉ sửa giá trị trả về.
 * require = 0: jar này nằm cả ở máy người chơi; hàm đổi thì chỉ mất luật, game không văng.
 */
@Mixin(NaturalSpawner.class)
abstract class DatLangMixin {
	@ModifyReturnValue(method = "isValidSpawnPostitionForType", require = 0, at = @At("RETURN"))
	private static boolean dqchung$datLang(boolean duoc, @Local(argsOnly = true) ServerLevel w, @Local(argsOnly = true) MobCategory nhom,
		@Local(argsOnly = true) BlockPos.MutableBlockPos p) {
		return duoc && !SoVung.chanSinh(w, nhom, p);
	}
}
