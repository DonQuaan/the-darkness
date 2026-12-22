package quantri;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import quantri.mixin.AbstractVillagerAccessor;

/** Dân làng có sẵn trong thế giới: khi nạp thì bỏ trao đổi ra đồ kim cương và nâng giá Mending. Trao đổi mới do datapack canbang lo. */
final class DanLang {
	static final int GIA_MENDING = 48;
	private static final int GIA_MENDING_CAO = 64;

	private DanLang() {}

	static void khiVaoTheGioi(Entity e) {
		if (!(e instanceof AbstractVillager v)) return;
		MerchantOffers ds = ((AbstractVillagerAccessor) v).quantri$traoDoi();
		if (ds != null) sua(ds);
	}

	static void sua(MerchantOffers ds) {
		ds.removeIf(o -> laDoKimCuong(o.getResult()));
		ds.replaceAll(o -> {
			if (!coMending(o.getResult()) || !o.getBaseCostA().is(Items.EMERALD) || o.getBaseCostA().getCount() >= GIA_MENDING) return o;
			int gia = ThreadLocalRandom.current().nextInt(GIA_MENDING, GIA_MENDING_CAO + 1);
			// hệ số giảm giá 0: danh tiếng không kéo giá xuống dưới mức này
			return new MerchantOffer(new ItemCost(Items.EMERALD, gia), o.getItemCostB(), o.getResult(), o.getUses(), o.getMaxUses(), o.getXp(), 0);
		});
	}

	static boolean laDoKimCuong(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("diamond")
			&& (s.has(DataComponents.EQUIPPABLE) || s.has(DataComponents.WEAPON) || s.has(DataComponents.TOOL));
	}

	static boolean coMending(ItemStack s) {
		var e = s.get(DataComponents.STORED_ENCHANTMENTS);
		return e != null && e.keySet().stream().anyMatch(h -> h.is(Enchantments.MENDING));
	}
}
