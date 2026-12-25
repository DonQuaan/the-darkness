package dqcanbang.mixin;

import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Loot của mod khác ghi "phép bất kỳ" (không có options) là bốc cả phép bậc 2, 3 của gói phuphep: bỏ hai bậc đó ra, chúng chỉ tới từ dq:sach/bac2, bac3. */
@Mixin(EnchantRandomlyFunction.class)
abstract class BocPhepMixin {
	@Unique private static final TagKey<Enchantment> BAC2 = TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("dq", "bac2"));
	@Unique private static final TagKey<Enchantment> BAC3 = TagKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("dq", "bac3"));

	@Shadow @Final private Optional<HolderSet<Enchantment>> options;

	@ModifyVariable(method = "run", at = @At("STORE"))
	private Stream<Holder<Enchantment>> dqcanbang$boBacCao(Stream<Holder<Enchantment>> ds) {
		return options.isPresent() ? ds : ds.filter(h -> !h.is(BAC2) && !h.is(BAC3));
	}
}
