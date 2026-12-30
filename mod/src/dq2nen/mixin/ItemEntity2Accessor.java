package dq2nen.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Số tick còn chờ nhặt và đường gộp đồ rơi của chính game. Gắn ở cả hai bên, nên chơi đơn và server riêng chạy cùng một đường. */
@Mixin(ItemEntity.class)
public interface ItemEntity2Accessor {
	@Accessor("pickupDelay")
	int dq2$choNhat();

	@Invoker("tryToMerge")
	void dq2$gop(ItemEntity khac);
}
