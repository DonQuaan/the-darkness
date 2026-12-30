package quantri.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import quantri.NoiLai;

/**
 * Game hỏi client mỗi 15 giây và đá "Timed out" nếu câu trước chưa được trả lời, tức mạng khựng 15 tới 30 giây là mất phiên.
 * Ai có đường nối lại được (NoiLai) thì vẫn bị hỏi mỗi 15 giây, nhưng câu trả lời được chờ tới 60 giây.
 */
@Mixin(ServerCommonPacketListenerImpl.class)
abstract class HanChoMixin {
	@Shadow private boolean keepAlivePending;
	@Shadow @Final protected Connection connection;

	@ModifyExpressionValue(method = "keepConnectionAlive", at = @At(value = "CONSTANT", args = "longValue=15000"))
	private long quantri$choLau(long goc) {
		return keepAlivePending && ((NoiLai.Ket) connection).quantri$noiLai() ? NoiLai.CHO_MS : goc;
	}

	/**
	 * Game chỉ đóng kết nối sau khi lời đá đã ghi xong. Đường đang kẹt thì lời ấy không bao giờ ghi xong, người cũ ở lại thế giới và chính họ vào lại
	 * cũng bị treo ở màn đăng nhập. Quá 3 giây chưa đóng thì đóng thẳng. Đường nối lại được thì chờ 10 giây: mạng chậm mà
	 * còn sống thì lời đá phải xếp sau phần đất đang gửi, đóng sớm quá là họ không đọc được lý do.
	 */
	@Inject(method = "disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At("TAIL"))
	private void quantri$dongHan(DisconnectionDetails vi, CallbackInfo ci) {
		CompletableFuture.delayedExecutor(((NoiLai.Ket) connection).quantri$noiLai() ? 10 : 3, TimeUnit.SECONDS).execute(() -> {
			if (connection.isConnected()) connection.disconnect(vi);
		});
	}
}
