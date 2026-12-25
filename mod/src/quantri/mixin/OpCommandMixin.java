package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.OpCommand;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import quantri.KhoaTen;

/** /op cấp cho đúng người; console hoặc trang quản trị cấp thì xác nhận luôn máy người đó đang chơi, op trong game cấp thì vẫn chờ xác nhận. */
@Mixin(OpCommand.class)
abstract class OpCommandMixin {
	@ModifyVariable(method = "opPlayers", at = @At("HEAD"), argsOnly = true)
	private static Collection<NameAndId> quantri$dungTen(Collection<NameAndId> ai, @Local(argsOnly = true) CommandSourceStack nguon) {
		return KhoaTen.dungTen(nguon.getServer().getPlayerList(), ai);
	}

	@WrapOperation(method = "opPlayers", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;op(Lnet/minecraft/server/players/NameAndId;)V"))
	private static void quantri$xacNhan(PlayerList ds, NameAndId ai, Operation<Void> goc, @Local(argsOnly = true) CommandSourceStack nguon) {
		if (nguon.getEntity() == null) KhoaTen.traoQuyen(ai);
		goc.call(ds, ai);
	}
}
