package quantri.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import quantri.VungBaoVe;

/** Thiên thạch (New Ores) chỉ né khối nhân tạo, còn đất trống trong căn cứ vẫn bị đào hố. Mod hỏi hàm này lúc chọn chỗ và lúc chạm đất: gần vùng bảo vệ thì cháy trên trời. */
@Pseudo
@Mixin(targets = "net.mcreator.newores.meteor.MeteorImpact")
abstract class VungBaoVeThienThachMixin {
	@Inject(method = "isUntouched", at = @At("HEAD"), cancellable = true)
	private static void quantri$tranhCanCu(ServerLevel w, BlockPos p, CallbackInfoReturnable<Boolean> c) {
		if (VungBaoVe.gan(w, p, 16)) c.setReturnValue(false);
	}
}
