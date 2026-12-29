package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Exposure ghi tên công trình vào ảnh. Từ 26.4.1 game trả về null khi chỗ đứng nằm ngoài khung của công trình mà chunk có nhắc tới, mod không xét:
 * chụp gần một công trình là lỗi giữa chừng, bấm máy xong mất tấm ảnh. null nghĩa là không đứng trong công trình đó.
 * require = 0: mod kia đổi hàm thì chỉ mất bản sửa (dqchung-tukiem sẽ báo), game không văng.
 */
@Pseudo
@Mixin(targets = "io.github.mortuusars.exposure.world.level.LevelUtil")
abstract class ExposureCongTrinhMixin {
	@WrapOperation(method = "lambda$getStructuresAt$0", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/structure/StructureStart;getPieces()Ljava/util/List;"))
	private static List<StructurePiece> dqchung$ngoaiKhung(StructureStart o, Operation<List<StructurePiece>> goc) {
		return o == null ? List.of() : goc.call(o);
	}
}
