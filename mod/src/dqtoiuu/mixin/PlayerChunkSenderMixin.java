package dqtoiuu.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dqchung.CongTac;
import dqtoiuu.NhipChunk;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerChunkSender.class)
abstract class PlayerChunkSenderMixin {
	@Unique private final NhipChunk dqtoiuu$nhip = new NhipChunk();

	@Inject(method = "sendNextChunks", at = @At("HEAD"), cancellable = true)
	private void dqtoiuu$day(ServerPlayer p, CallbackInfo ci) {
		dqtoiuu$nhip.nhip(Util.getMillis());
		if (dqtoiuu$nhip.con() == 0 && CongTac.bat("toiuu.nhipchunk")) ci.cancel();
	}

	@ModifyExpressionValue(method = "collectChunksToSend", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;floor(F)I"))
	private int dqtoiuu$vua(int goc) {
		return CongTac.bat("toiuu.nhipchunk") ? Math.min(goc, dqtoiuu$nhip.con()) : goc;
	}

	@ModifyArg(method = "sendNextChunks", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundChunkBatchFinishedPacket;<init>(I)V"))
	private int dqtoiuu$gui(int so) {
		dqtoiuu$nhip.gui(so, Util.getMillis());
		return so;
	}

	@Inject(method = "onChunkBatchReceivedByClient", at = @At("HEAD"))
	private void dqtoiuu$nhan(float mong, CallbackInfo ci) {
		dqtoiuu$nhip.nhan(Util.getMillis());
	}
}
