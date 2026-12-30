package dq2congtrinh;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dq2nen.Kho2;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import org.jspecify.annotations.Nullable;

/**
 * Chỗ định mọc của một công trình 2.0 có đi bộ vào cửa được không. Game lấy độ cao ở giữa khuôn mà không nhìn cửa, nên trên sườn dốc
 * cửa bị vùi trong đất hoặc treo giữa vách; StructureSetMixin hỏi ở đây rồi để game bốc công trình khác.
 * Chạy trên nhiều luồng sinh chunk cùng lúc: chỉ đọc, không giữ trạng thái, mỗi lần hỏi đo đúng một cột đất.
 */
public final class DiaHinh {
	/** Đo đất ở chỗ cách cửa chừng này ô về phía ngoài. */
	static final int XA = 3;
	/** Đất trước cửa được cao hơn, thấp hơn chân cửa tối đa chừng này; khuôn được game đắp đất quanh thì chịu lệch nhiều hơn. */
	static final int CAO = 2, THAP = 2, CAO_DAP = 6, THAP_DAP = 4;

	private DiaHinh() {}

	/** Ô cửa trong thế giới, hướng đi ra ngoài, và cột đất cần đo. */
	record Cua(int x, int y, int z, int dx, int dz, int doX, int doZ) {}

	/** false khi đất trước cửa lệch quá mức. Công trình không phải của 2.0, hay không khai cửa, thì luôn true. */
	public static boolean hop(Holder<Structure> loai, StructureStart st, ChunkGenerator gen, LevelHeightAccessor cao, RandomState ngau) {
		Identifier id = loai.unwrapKey().map(ResourceKey::identifier).orElse(null);
		if (id == null || !id.getNamespace().equals("thapdem") || st.getPieces().isEmpty()) return true;
		JsonObject o = Kho2.mot("congtrinh", id.getPath());
		if (o == null) return true;
		var khuon = st.getPieces().getFirst();
		Cua c = cua(o, khuon.getBoundingBox(), ChiMuc.quay(khuon.getRotation()));
		if (c == null) return true;
		return vua(lech(c, gen, cao, ngau), st.getStructure().terrainAdaptation() != TerrainAdjustment.NONE);
	}

	/** Mặt đất gốc trước cửa cao hơn chân cửa mấy khối, âm là thấp hơn. Tính từ hàm sinh đất, không nạp chunk. */
	static int lech(Cua c, ChunkGenerator gen, LevelHeightAccessor cao, RandomState ngau) {
		return gen.getFirstFreeHeight(c.doX, c.doZ, Heightmap.Types.WORLD_SURFACE_WG, cao, ngau) - c.y;
	}

	/** Lệch chừng ấy khối thì còn nhận không. Thuần. */
	static boolean vua(int lech, boolean dapDat) {
		return dapDat ? lech <= CAO_DAP && lech >= -THAP_DAP : lech <= CAO && lech >= -THAP;
	}

	/** Cửa đầu tiên của khuôn sau khi đặt; đi ra bằng cạnh gần cửa nhất, bằng nhau thì cạnh nam. null khi tệp không khai cửa. Thuần. */
	static @Nullable Cua cua(JsonObject o, BoundingBox hop, int quay) {
		if (!(o.get("moc") instanceof JsonObject m) || !(m.get("cua") instanceof JsonArray ds) || ds.isEmpty()) return null;
		JsonArray a = ds.get(0).getAsJsonArray(), kt = o.getAsJsonArray("kich_thuoc");
		int x = a.get(0).getAsInt(), z = a.get(2).getAsInt(), dai = kt.get(0).getAsInt(), rong = kt.get(2).getAsInt();
		int mep = rong - 1 - z, dx = 0, dz = 1;
		if (dai - 1 - x < mep) {
			mep = dai - 1 - x;
			dx = 1;
			dz = 0;
		}
		if (x < mep) {
			mep = x;
			dx = -1;
			dz = 0;
		}
		if (z < mep) {
			mep = z;
			dx = 0;
			dz = -1;
		}
		for (int i = Math.floorMod(quay, 4); i > 0; i--) {
			int cu = dx;
			dx = -dz;
			dz = cu;
		}
		double[] v = KieuViec.doi(x, z, dai, rong, quay);
		int cx = hop.minX() + (int) v[0], cz = hop.minZ() + (int) v[1];
		int xa = Math.max(XA, mep + 1); // cửa thụt vào trong thì cột đo vẫn phải ở ngoài khuôn
		return new Cua(cx, hop.minY() + a.get(1).getAsInt(), cz, dx, dz, cx + dx * xa, cz + dz * xa);
	}
}
