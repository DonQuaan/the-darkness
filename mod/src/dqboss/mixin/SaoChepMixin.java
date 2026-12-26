package dqboss.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dqboss.SaoChep;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Lò pha lê của MCEndgame hỏi canForge trước khi làm: trả lời từ chối thì món và pha lê còn nguyên.
 * require = 0: MCEndgame đổi hàm thì chỉ mất lớp chặn (bài dqboss-tukiem saochep sẽ báo), game không văng.
 */
@Pseudo
@Mixin(targets = "de.fuballer.mcendgame.main.component.block.blocks.crystalforge.CrystalForgeScreenHandler")
abstract class SaoChepMixin {
	@WrapOperation(method = "forge", require = 0, at = @At(value = "INVOKE",
		target = "Lde/fuballer/mcendgame/main/component/item/custom/crystal/CrystalItem;canForge(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/network/chat/MutableComponent;"))
	private MutableComponent dqboss$khongSaoChep(@Coerce Item vien, ItemStack mon, boolean daDay, Operation<MutableComponent> goc) {
		MutableComponent loi = goc.call(vien, mon, daDay);
		return loi != null ? loi : SaoChep.chan((AbstractContainerMenu) (Object) this, vien, mon);
	}
}
