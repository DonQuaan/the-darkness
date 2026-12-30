package dq2nen.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Đồ quái nhả trong sân đấu bị xoá lúc dọn sân. Game gộp hai chồng cùng loại mà không xét thẻ, nên chồng quái to hơn nuốt món người chơi ném
 * hay rơi lúc chết (cả chồng bị xoá theo), còn chồng người chơi to hơn thì giữ lại cả đồ quái. Hai loại không bao giờ gộp với nhau.
 */
@Mixin(ItemEntity.class)
abstract class DoQuaiGopMixin {
	/** Cùng chữ với DanSan.DO_QUAI. */
	@Inject(method = "tryToMerge", at = @At("HEAD"), cancellable = true, require = 0)
	private void dq2$khongTronDoQuai(ItemEntity khac, CallbackInfo ci) {
		if (((ItemEntity) (Object) this).entityTags().contains("dq2.san.doquai") != khac.entityTags().contains("dq2.san.doquai")) ci.cancel();
	}
}
