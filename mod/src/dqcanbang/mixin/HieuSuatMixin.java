package dqcanbang.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Cuốc, xẻng, rìu đá quý vừa chế có sẵn Efficiency XX (đập đá tức thì): còn V, mức cao nhất của bàn phù phép. */
@Pseudo
@Mixin(targets = "net.mcreator.newores.procedures.Efficiency20WhenCraftedProcedure")
abstract class HieuSuatMixin {
	@ModifyConstant(method = "execute", constant = @Constant(intValue = 20))
	private static int dqcanbang$capNam(int cu) {
		return 5;
	}
}
