package quantri.mixin;

import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** respawn_radius = 0: hồi sinh đúng điểm đã đặt. Minecraft chỉ lấy X, Z rồi tìm mặt trên cùng của cột, nên điểm trong tháp thành nóc tháp. */
@Mixin(PlayerSpawnFinder.class)
abstract class HoiSinhMixin {
	@Shadow
	private static Vec3 fixupSpawnHeight(CollisionGetter w, BlockPos p) {
		throw new AssertionError();
	}

	@Inject(method = "findSpawn", at = @At("HEAD"), cancellable = true)
	private static void quantri$dungCho(ServerLevel w, BlockPos p, CallbackInfoReturnable<CompletableFuture<Vec3>> c) {
		if (w.getGameRules().get(GameRules.RESPAWN_RADIUS) != 0) return;
		w.getChunk(p); // chưa nạp thì cả cột coi như trống, người chơi rơi xuống tận đáy thế giới rồi kẹt trong đá
		c.setReturnValue(CompletableFuture.completedFuture(fixupSpawnHeight(w, p)));
	}
}
