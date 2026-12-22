package quantri.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import quantri.OKetQua;

@Mixin(CrafterBlock.class)
abstract class CrafterBlockMixin {
	/** Lần gọi đầu là món vừa chế tạo (nguyên liệu chưa bị trừ), các lần sau là đồ thừa. */
	@ModifyArg(method = "dispenseFrom", index = 3, at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/level/block/CrafterBlock;dispenseItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/CrafterBlockEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/item/crafting/RecipeHolder;)V"))
	private ItemStack quantri$quayGiap(ServerLevel level, BlockPos pos, CrafterBlockEntity crafter, ItemStack result, BlockState state, RecipeHolder<?> recipe) {
		OKetQua.vuaCheTao(result, crafter.getItems());
		return result;
	}
}
