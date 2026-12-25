package duongham.mixin;

import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Để khoá tên quản trị biết chắc đang nói chuyện với server nào. */
@Mixin(ClientHandshakePacketListenerImpl.class)
public interface ClientLoginAccessor {
	@Accessor("connection")
	Connection duongham$connection();

	@Accessor("serverData")
	ServerData duongham$serverData();
}
