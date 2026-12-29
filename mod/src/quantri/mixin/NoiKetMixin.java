package quantri.mixin;

import io.netty.channel.Channel;
import io.netty.handler.timeout.ReadTimeoutHandler;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import quantri.NoiLai;

/** Kết nối nhớ mình có nối lại được không. Hạn đọc 30 giây của game cũng nới cho khớp. */
@Mixin(Connection.class)
abstract class NoiKetMixin implements NoiLai.Ket {
	@Shadow private Channel channel;
	@Unique private volatile boolean quantri$noiLai;

	@Override
	public boolean quantri$noiLai() {
		return quantri$noiLai;
	}

	@Override
	public void quantri$batNoiLai() {
		quantri$noiLai = true;
		channel.eventLoop().execute(() -> {
			if (channel.pipeline().get("timeout") != null) channel.pipeline().replace("timeout", "timeout", new ReadTimeoutHandler(NoiLai.DOC_GIAY));
		});
	}
}
