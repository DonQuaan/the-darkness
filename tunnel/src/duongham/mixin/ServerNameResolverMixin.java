package duongham.mixin;

import duongham.Tunnel;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerNameResolver.class)
abstract class ServerNameResolverMixin {
	@Inject(method = "resolveAddress", at = @At("HEAD"), cancellable = true)
	private void duongham$viaTunnel(ServerAddress address, CallbackInfoReturnable<Optional<ResolvedServerAddress>> cir) {
		if (Tunnel.HOST.equalsIgnoreCase(address.getHost())) {
			duongham.CleanChat.reset();
			cir.setReturnValue(Tunnel.localAddress().map(ResolvedServerAddress::from));
		}
	}
}
