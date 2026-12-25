package dqcanbang.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Mảnh creeper đột biến: vẫn nổ gây sát thương nhưng không phá khối. */
@Pseudo
@Mixin(targets = "fuzs.mutantmonsters.common.world.item.CreeperShardItem")
abstract class CreeperShardMixin {
	@Redirect(method = "use", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;mayBuild()Z"))
	private boolean dqcanbang$khongPhaKhoi(Player p) {
		return false;
	}
}
