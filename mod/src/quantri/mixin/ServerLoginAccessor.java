package quantri.mixin;

import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Tên người đang đăng nhập, trước khi game tạo hồ sơ người chơi. */
@Mixin(ServerLoginPacketListenerImpl.class)
public interface ServerLoginAccessor {
	@Accessor("requestedUsername")
	String quantri$ten();
}
