package quantri.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import quantri.LuuNen;

/** Ba chỗ luồng game đứng chờ ghi đĩa khi lưu: dữ liệu chung, chunk, entity. Xem LuuNen. */
@Mixin({SavedDataStorage.class, ChunkMap.class, EntityStorage.class})
abstract class LuuNenMixin {
	@WrapOperation(method = {"saveAndJoin", "saveAllChunks", "flush"}, at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"))
	private Object quantri$khongCho(CompletableFuture<?> f, Operation<Object> goc) {
		return LuuNen.choHo(f) ? null : goc.call(f);
	}
}
