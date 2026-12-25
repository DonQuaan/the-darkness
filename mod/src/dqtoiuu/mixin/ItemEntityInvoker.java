package dqtoiuu.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Luật gộp đồ rơi của chính game, dùng cho GopDo. */
@Mixin(ItemEntity.class)
public interface ItemEntityInvoker {
	@Invoker("isMergable")
	boolean dqtoiuu$gopDuoc();

	@Accessor("pickupDelay")
	int dqtoiuu$choNhat();

	@Invoker("tryToMerge")
	void dqtoiuu$gop(ItemEntity khac);
}
