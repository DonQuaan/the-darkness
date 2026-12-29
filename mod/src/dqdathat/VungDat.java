package dqdathat;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Ô, họ đất của ô và của chỗ đứng, nguồn việc, kho câu. Cạnh ô lấy ở SoHat.canhO(). */
final class VungDat {
	/** Số nốt của Câu Đất và của Câu Việc. */
	static final int NOT_DAT = 5, NOT_VIEC = 4;
	private static final int TAM_QUAI = 24, TAM_ONG = 8, TAM_LUA = 4, SOI_Y = 20;

	private VungDat() {}

	static void dangKy() {}

	static String khoa(BlockPos p) {
		int canh = SoHat.canhO();
		return Math.floorDiv(p.getX(), canh) + "," + Math.floorDiv(p.getZ(), canh);
	}

	/** Sổ đã ghi thì theo sổ; chưa thì hỏi quần xã từ hạt giống ở lưới 5×5, không nạp chunk. */
	static HoDat hoO(ServerLevel w, int i, int j) {
		SoHat.O o = SoHat.so.o.get(i + "," + j);
		if (o != null) {
			for (HoDat h : HoDat.values()) if (h.ma.equals(o.ho)) return h;
			throw new IllegalStateException("ho dat la trong so: " + o.ho);
		}
		int canh = SoHat.canhO();
		var nguon = w.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(w.getChunkSource().randomState());
		Map<HoDat, Integer> dem = new EnumMap<>(HoDat.class);
		for (int a = 0; a < 5; a++) {
			for (int b = 0; b < 5; b++) {
				// cạnh 512: từ góc ô +64, cách nhau 96
				int x = i * canh + canh / 8 + a * canh * 3 / 16, z = j * canh + canh / 8 + b * canh * 3 / 16;
				dem.merge(HoDat.cua(nguon.getNoiseBiome(x >> 2, w.getSeaLevel() >> 2, z >> 2)), 1, Integer::sum);
			}
		}
		HoDat nhat = null;
		// EnumMap duyệt theo thứ tự khai nên hoà thì họ đứng trước thắng
		for (var e : dem.entrySet()) if (nhat == null || e.getValue() > dem.get(nhat)) nhat = e.getKey();
		return nhat;
	}

	static HoDat hoCho(ServerLevel w, BlockPos p) {
		return HoDat.cua(w.getBiome(p));
	}

	/** canSeeSky đòi độ sáng trời 15 mà nước cản 1 bậc: đi lên khỏi chất lỏng rồi mới hỏi, để trên thuyền hay lội nước vẫn là thấy trời. */
	static boolean thayTroi(Level w, BlockPos p) {
		BlockPos.MutableBlockPos q = p.mutable();
		// ô chân ngậm nước thì lên một ô dù có va chạm (phiến, bậc thang ngậm nước ngoài trời)
		if (!w.getFluidState(q).isEmpty()) q.move(Direction.UP);
		while (!w.getFluidState(q).isEmpty() && w.getBlockState(q).getCollisionShape(w, q).isEmpty()) q.move(Direction.UP);
		return w.canSeeSky(q);
	}

	/** Việc đầu tiên còn thiếu nốt mà chỗ này là nguồn. Soi cần dưới sâu không thấy trời, ba việc kia cần thấy trời. */
	static @Nullable Viec4 nguon(ServerLevel w, ServerPlayer p, Set<Viec4> chuaDu) {
		BlockPos o = p.blockPosition();
		boolean troi = thayTroi(w, o);
		for (Viec4 v : Viec4.values()) {
			if (!chuaDu.contains(v)) continue;
			boolean co = switch (v) {
				case LANG -> troi && w.isDarkOutside() && w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TAM_QUAI),
					e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(p) <= TAM_QUAI * TAM_QUAI).isEmpty();
				case TU -> troi && coKhoi(w, o, TAM_ONG, st -> st.is(BlockTags.BEEHIVES));
				case SOI -> !troi && o.getY() <= SOI_Y;
				case AM -> troi && coKhoi(w, o, TAM_LUA, st -> st.is(BlockTags.CAMPFIRES) && st.getValue(CampfireBlock.LIT));
			};
			if (co) return v;
		}
		return null;
	}

	/** Chỉ quét chunk đã nạp. */
	private static boolean coKhoi(ServerLevel w, BlockPos giua, int r, java.util.function.Predicate<BlockState> dung) {
		for (BlockPos q : BlockPos.betweenClosed(giua.offset(-r, -r, -r), giua.offset(r, r, r))) {
			var chunk = w.getChunkSource().getChunkNow(q.getX() >> 4, q.getZ() >> 4);
			if (chunk != null && dung.test(chunk.getBlockState(q))) return true;
		}
		return false;
	}

	/** Chỉ câu đã đủ nốt. */
	static NguPhap.Kho kho(ServerLevel w, BlockPos p) {
		SoHat.O o = SoHat.so.o.get(khoa(p));
		Map<Viec4, int[]> viec = new LinkedHashMap<>();
		for (Viec4 v : Viec4.values()) {
			if (SoHat.so.viec.getOrDefault(v.ma, 0) >= NOT_VIEC) viec.put(v, Cau.cauViec(w.getSeed(), v));
		}
		Map<HoDat, int[]> dem = new LinkedHashMap<>();
		for (HoDat h : HoDat.values()) if (SoHat.so.dem.contains(h.ma)) dem.put(h, Cau.cauDem(w.getSeed(), h));
		return new NguPhap.Kho(o != null && o.soNot >= NOT_DAT ? o.cau : null, viec, dem);
	}
}
