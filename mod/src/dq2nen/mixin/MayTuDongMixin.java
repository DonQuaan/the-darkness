package dq2nen.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dq2nen.Mon2;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Phễu, máy thả không đưa được món 2.0 vào lò nung và máy chế tạo: ở đó món bị đốt, bị nung ra quặng vụn hoặc bị ghép sửa mất bậc.
 * Món đứng lại trong phễu, các món khác vẫn chảy qua. Người chơi tự tay bỏ vào thì ChanMon của dq2vukhi trả lại túi.
 */
@Mixin({AbstractFurnaceBlockEntity.class, CrafterBlockEntity.class})
abstract class MayTuDongMixin {
	@ModifyReturnValue(method = "canPlaceItem", require = 0, at = @At("RETURN"))
	private boolean dq2$giuMon(boolean duoc, int o, ItemStack mon) {
		return Mon2.vaoMayDuoc(duoc, mon);
	}
}
