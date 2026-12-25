package quantri.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.VungBaoVe;

/** Mutant Enderman cầm bản sao khối TRƯỚC khi xét luật phá khối, nên gần căn cứ phải bỏ hẳn bước nhấc khối để không nhân đôi. */
@Pseudo
@Mixin(targets = "fuzs.mutantmonsters.common.world.entity.mutant.MutantEnderman")
abstract class VungBaoVeMutantMixin {
	@Inject(method = "updateBlockFrenzy", at = @At("HEAD"), cancellable = true)
	private void quantri$khongNhac(CallbackInfo c) {
		if (VungBaoVe.camPhaPhach()) c.cancel();
	}
}
