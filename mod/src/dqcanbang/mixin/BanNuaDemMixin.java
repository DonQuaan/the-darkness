package dqcanbang.mixin;

import java.util.Collection;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Bàn Nửa Đêm của Arcana Novum bày bán mọi phép trong game: giấu phép bậc 2, 3 của gói phuphep. Món đã có phép ấy thì vẫn nâng cấp được. */
@Pseudo
@Mixin(targets = "net.borisshoes.arcananovum.gui.midnightenchanter.MidnightEnchanterGui")
abstract class BanNuaDemMixin {
	@Unique private static final TagKey<Enchantment> BAC2 = TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("dq", "bac2"));
	@Unique private static final TagKey<Enchantment> BAC3 = TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("dq", "bac3"));

	@Redirect(method = "getEnchantsForItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;isEnchantmentCompatible(Ljava/util/Collection;Lnet/minecraft/core/Holder;)Z"))
	private boolean dqcanbang$giauBacCao(Collection<Holder<Enchantment>> dangCo, Holder<Enchantment> h) {
		return !h.is(BAC2) && !h.is(BAC3) && EnchantmentHelper.isEnchantmentCompatible(dangCo, h);
	}
}
