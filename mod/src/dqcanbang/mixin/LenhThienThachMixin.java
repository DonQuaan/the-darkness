package dqcanbang.mixin;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandPermissionLevels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Lệnh /meteors on|off vốn ai cũng gõ được: chỉ còn quản trị viên. */
@Pseudo
@Mixin(targets = "net.mcreator.newores.meteor.MeteorImpact")
abstract class LenhThienThachMixin {
	@ModifyArg(method = "onRegisterToggleCommand", at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/CommandDispatcher;register(Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;)Lcom/mojang/brigadier/tree/LiteralCommandNode;", remap = false))
	private static LiteralArgumentBuilder<CommandSourceStack> dqcanbang$chiQuanTri(LiteralArgumentBuilder<CommandSourceStack> lenh) {
		return lenh.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
	}
}
