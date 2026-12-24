package dqmay;

import com.google.gson.JsonArray;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/**
 * Máy slime (mẫu có "chiSinh"). Quái hang và quái đêm chiếm hết chỗ trong trần 70 con nên slime không ra được:
 * lúc máy bật và có người đứng cạnh thì quanh đó chỉ slime được sinh tự nhiên.
 */
public final class Slime {
	private record Vung(ServerLevel w, int x, int y, int z, EntityType<?> loai) {}

	/** Game bỏ mọi quái cách người quá 128 khối, nên chặn tới đó là đủ. */
	private static final int XA = 128;
	/** Cách Căn cứ: 96 khối chiến trường raid cộng 64 khối thả quái. */
	private static final int CACH_CAN_CU = 160;
	private static List<Vung> dang = List.of();

	private Slime() {}

	/** Tính lại mỗi tick: rời chỗ hay gạt tắt là quái thường sinh lại ngay. */
	static void tick(MinecraftServer s) {
		List<Vung> moi = null;
		for (So.May m : So.may.values()) {
			String loai = "xong".equals(m.trangThai) && m.cho != null ? Mau.chiSinh(m.ten) : null;
			if (loai == null || !Boolean.TRUE.equals(Canh.dangBat(s, m)) || !Canh.coNguoi(s, m)) continue;
			if (moi == null) moi = new ArrayList<>(1);
			moi.add(new Vung(Canh.chieu(s, m.chieu), m.cho[0], m.cho[1], m.cho[2], BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(loai))));
		}
		dang = moi == null ? List.of() : moi;
	}

	/** Chỉ gọi từ đường sinh quái tự nhiên theo chunk; quái riêng của công trình (tiền đồn, đền biển...) vẫn sinh. */
	public static boolean chan(ServerLevel w, MobCategory nhom, EntityType<?> loai, BlockPos p) {
		if (dang.isEmpty() || nhom != MobCategory.MONSTER) return false;
		for (Vung v : dang) {
			if (v.w != w || loai == v.loai) continue;
			long dx = p.getX() - v.x, dy = p.getY() - v.y, dz = p.getZ() - v.z;
			if (dx * dx + dy * dy + dz * dz <= XA * XA) return !cuaCongTrinh(w, p);
		}
		return false;
	}

	/** Danh sách quái ở ô này khác danh sách thường của vùng đất, tức là đang nằm trong công trình có quái riêng. */
	private static boolean cuaCongTrinh(ServerLevel w, BlockPos p) {
		var thuong = w.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, p).getMobsToSpawn(MobCategory.MONSTER);
		return w.getChunkSource().getGenerator().getMobsAt(w, w.structureManager(), MobCategory.MONSTER, p) != thuong;
	}

	private static boolean oSlime(ServerLevel w, int cx, int cz) {
		return WorldgenRandom.seedSlimeChunk(cx, cz, w.getSeed(), 987234911L).nextInt(10) == 0; // số cố định của game
	}

	/** Vùng đất dưới y 40 có slime theo tỉ lệ thường (khoảng 1/5) không: hang lưu huỳnh chỉ 1/12 nên máy ra nửa số đồ, đo thật 3.630/giờ. */
	private static boolean nhieuSlime(ServerLevel w, int x, int z) {
		var nguon = w.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(w.getChunkSource().randomState()); // tính từ hạt giống, không sinh chunk
		for (int y = -20; y <= 36; y += 8) for (int i = 2; i < 16; i += 6) for (int k = 2; k < 16; k += 6) {
			var ds = nguon.getNoiseBiome(x + i >> 2, y >> 2, z + k >> 2).value().getAttributes()
				.applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY).getMobsToSpawn(MobCategory.MONSTER).unwrap();
			int tong = 0, slime = 0;
			for (var q : ds) {
				tong += q.weight();
				if (q.value().type() == net.minecraft.world.entity.EntityTypes.SLIME) slime += q.weight();
			}
			if (slime * 8 < tong || tong == 0) return false;
		}
		return true;
	}

	/** Câu báo khi chỗ đặt không ra slime, null nếu đúng chỗ. Mẫu không khai "slimeChunk" thì chỗ nào cũng được. */
	static String saiCho(ServerLevel w, Mau mau, BlockPos g) {
		int[][] o = mau.slimeChunk();
		if (o == null) return null;
		int y = mau.yGoc();
		boolean dung = w.dimension() == net.minecraft.world.level.Level.OVERWORLD, nhieu = true;
		for (int[] c : o) {
			int x = g.getX() + c[0], z = g.getZ() + c[1];
			dung = dung && (x & 15) == 0 && (z & 15) == 0 && oSlime(w, x >> 4, z >> 4);
			nhieu = nhieu && dung && nhieuSlime(w, x, z);
		}
		if (dung && nhieu && g.getY() == y) return null;
		if (!dung) return "Chỗ này không phải slime chunk nên máy không ra slime.";
		return nhieu ? "Máy slime phải đặt ở y = " + y + "." : "Dưới đất chỗ này là vùng hang ít slime, máy sẽ ra ít đồ.";
	}

	/** Chỗ đặt được gần nhất: đúng slime chunk, đất khô, xa Căn cứ, không đè máy khác. Tính từ hạt giống nên không sinh chunk mới. */
	static JsonArray goiY(ServerLevel w, Mau mau, BlockPos g) {
		if (w.dimension() != net.minecraft.world.level.Level.OVERWORLD) return null;
		int[][] o = mau.slimeChunk();
		int gx = (g.getX() + o[0][0]) >> 4, gz = (g.getZ() + o[0][1]) >> 4;
		for (int r = 0; r <= 64; r++)
			for (int i = -r; i <= r; i++)
				for (int k = -r; k <= r; k += Math.abs(i) == r ? 1 : Math.max(1, 2 * r)) {
					BlockPos goc = new BlockPos(((gx + i) << 4) - o[0][0], mau.yGoc(), ((gz + k) << 4) - o[0][1]);
					if (saiCho(w, mau, goc) != null || !choTot(w, mau, goc, o)) continue;
					JsonArray a = new JsonArray();
					a.add(goc.getX());
					a.add(goc.getY());
					a.add(goc.getZ());
					return a;
				}
		return null;
	}

	private static boolean choTot(ServerLevel w, Mau mau, BlockPos g, int[][] o) {
		String chieu = w.dimension().identifier().toString();
		Khoi k = mau.khoi();
		for (var v : CauHinh.canCu) if (v.chieu().equals(chieu) && g.getX() <= v.x2() + CACH_CAN_CU && g.getX() + k.dx > v.x1() - CACH_CAN_CU
			&& g.getZ() <= v.z2() + CACH_CAN_CU && g.getZ() + k.dz > v.z1() - CACH_CAN_CU) return false;
		for (So.May m : So.may.values()) if (m.de(chieu, g, k)) return false;
		var sinh = w.getChunkSource().getGenerator();
		var ngau = w.getChunkSource().randomState();
		for (int[] c : o) {
			int x = g.getX() + c[0] + 8, z = g.getZ() + c[1] + 8;
			int cao = sinh.getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, w, ngau);
			if (cao < 63 || cao > 90 || cao != sinh.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, w, ngau)) return false;
		}
		return true;
	}
}
