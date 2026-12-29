package dqmay.mixin;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Tệp vùng của thực thể, để lệnh dời đọc lại xem đồ rơi, xe, thú đã xuống đĩa đúng chưa. */
@Mixin(EntityStorage.class)
public interface KhoThucTheAccessor {
	@Accessor("simpleRegionStorage")
	SimpleRegionStorage dqmay$kho();

	/** Chunk game tin là đã ghi rỗng rồi nên không ghi lại. */
	@Accessor("emptyChunks")
	LongSet dqmay$rong();
}
