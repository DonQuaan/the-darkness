package dqraid.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Ghi riêng một chunk ngay bây giờ (kho chiến lợi phẩm vừa nhận quà), không đợi lượt tự lưu. */
@Mixin(ChunkMap.class)
public interface GhiChunkMixin {
	@Invoker("save")
	boolean dqraid$ghi(ChunkAccess c);
}
