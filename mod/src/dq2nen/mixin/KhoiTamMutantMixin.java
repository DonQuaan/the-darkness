package dq2nen.mixin;

import dq2nen.KhoiTam;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mutant Enderman và món Endersoul Hand của người chơi nhấc mọi khối đặc rồi ném ra thành khối thật hoặc món. Cả hai hỏi chung câu này trước khi nhấc:
 * khối tạm thì không nhấc được. require = 0: mod đổi hàm thì chỉ mất lớp chặn này.
 */
@Pseudo
@Mixin(targets = "fuzs.mutantmonsters.common.world.entity.mutant.MutantEnderman")
abstract class KhoiTamMutantMixin {
	@Inject(method = "canBlockBeHeld", require = 0, at = @At("HEAD"), cancellable = true)
	private static void dq2$khongNhac(Level w, BlockPos o, BlockState khoi, TagKey<Block> cam, CallbackInfoReturnable<Boolean> c) {
		if (KhoiTam.giu(w, o, khoi)) c.setReturnValue(false);
	}
}
