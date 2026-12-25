package quantri.mixin;

import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.LenhNguoiChoi;

/** Mọi lần gửi cây lệnh (vào game, đổi op, nạp lại datapack) đều qua đây. */
@Mixin(Commands.class)
abstract class CayLenhMixin {
	@Inject(method = "sendCommands", at = @At("HEAD"), cancellable = true)
	private void quantri$cay(ServerPlayer p, CallbackInfo c) {
		if (!LenhNguoiChoi.biHan(p)) return;
		p.connection.send(LenhNguoiChoi.cayLenh());
		c.cancel();
	}
}
