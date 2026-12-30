package duongham.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Mutant Monsters rung hình Endersoul bằng nguồn ngẫu nhiên của chính thực thể ngay trên luồng vẽ; client có báo cáo crash
 * "Accessing LegacyRandomSource from multiple threads" đúng chỗ ấy. Số rung lấy từ nguồn riêng của luồng vẽ, nhìn như cũ.
 */
@Pseudo
@Mixin(targets = {"fuzs.mutantmonsters.common.client.renderer.entity.EndersoulCloneRenderer",
	"fuzs.mutantmonsters.common.client.renderer.entity.MutantEndermanRenderer"}, remap = false)
abstract class EndersoulVeMixin {
	@Unique
	private static final RandomSource dq$nguonVe = RandomSource.createThreadLocalInstance();

	@WrapOperation(method = "extractRenderState", require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextGaussian()D"))
	private double dq$rung(RandomSource cuaThucThe, Operation<Double> goc) {
		return dq$nguonVe.nextGaussian();
	}
}
