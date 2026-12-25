package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.commands.DeOpCommands;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import quantri.KhoaTen;

/** /deop gỡ được cả op đang bị treo quyền và mục op ghi tên viết hoa thường khác; PlayerList.deop dọn nốt các mục đó. */
@Mixin(DeOpCommands.class)
abstract class DeOpCommandsMixin {
	@WrapOperation(method = "deopPlayers", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;isOp(Lnet/minecraft/server/players/NameAndId;)Z"))
	private static boolean quantri$laOp(PlayerList ds, NameAndId ai, Operation<Boolean> goc) {
		return goc.call(ds, ai) || KhoaTen.laOp(ds, ai) || KhoaTen.trungOp(ds, ai.name());
	}
}
