package quantri.mixin;

import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Đọc thẳng danh sách trao đổi: getOffers() sẽ tự sinh trao đổi nếu chưa có. */
@Mixin(AbstractVillager.class)
public interface AbstractVillagerAccessor {
	@Accessor("offers")
	@Nullable MerchantOffers quantri$traoDoi();
}
