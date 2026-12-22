package dqcanbang.mixin;

import dqcanbang.Tuong;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Kiếm dịch chuyển (portal, eclipse) chỉ kiểm chỗ đáp nên xuyên được tường: rút tầm lại tới trước vật cản đầu tiên. */
@Pseudo
@Mixin(targets = "net.mcreator.sharpenedswords.SharpenedSwordsMod$AbilitySword")
abstract class DichChuyenMixin {
	@ModifyVariable(method = "blink", at = @At("HEAD"), argsOnly = true)
	private static double dqcanbang$dungTruocTuong(double tam, ServerLevel w, Player p) {
		return Tuong.tamToi(w, p, tam);
	}
}
