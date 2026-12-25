package dqchung.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqchung.SoDo;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sổ đo nguồn "ruong": fill() là chỗ rương sinh sẵn đổ đồ (game gốc lẫn Lootr), mỗi rương mỗi người đúng một lần, nên không phải quét gì.
 * Món quý: cùng danh sách raid đang ghi, thêm đồ huyền thoại.
 */
@Mixin(LootTable.class)
abstract class LootTableMixin {
	@WrapOperation(method = "fill", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<ItemStack> dqchung$monQuy(LootTable bang, LootContext c, Operation<ObjectArrayList<ItemStack>> goc) {
		ObjectArrayList<ItemStack> ra = goc.call(bang, c);
		if (!(c.getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p)) return ra; // phễu hút, không ai mở
		Map<String, Integer> quy = new LinkedHashMap<>(); // đếm trước khi game chia nhỏ ra các ô
		for (ItemStack s : ra) {
			var dau = s.get(DataComponents.CUSTOM_DATA);
			if (s.is(Items.DIAMOND) || s.is(Items.NETHERITE_SCRAP) || s.is(Items.NETHERITE_INGOT) || s.is(Items.ENCHANTED_GOLDEN_APPLE)
				|| dau != null && dau.copyTag().getBooleanOr("huyen_thoai", false))
				quy.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), s.getCount(), Integer::sum);
		}
		quy.forEach((mon, so) -> SoDo.ghi("monquy", p.getUUID(), Map.of("nguon", "ruong", "mon", mon, "so", so)));
		return ra;
	}
}
