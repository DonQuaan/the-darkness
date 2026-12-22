package dqboss;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Nơi nào gọi được boss nào, chỗ nào phải tránh vì có nhà người chơi. */
final class DiaDiem {
	private static final String[] HUONG = {"Nam", "Tây Nam", "Tây", "Tây Bắc", "Bắc", "Đông Bắc", "Đông", "Đông Nam"};

	private DiaDiem() {}

	/** loi: trả null nếu hợp, ngược lại là câu giải thích cho người chơi. */
	enum Noi {
		RUNG("trong rừng, rừng nhiệt đới hoặc rừng taiga, trên mặt đất", true) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				var b = w.getBiome(p);
				if (!thuong(w) || !(b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA))) return "phải ở trong rừng";
				return matDat(w, p) ? null : "phải ở trên mặt đất, không phải dưới hang";
			}
		},
		HANG("trong hang dưới độ cao Y 40", false) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				if (!thuong(w) || p.getY() >= 40) return "phải ở dưới độ cao Y 40 của Overworld";
				return w.canSeeSky(p) ? "phải ở trong hang, không thấy trời" : null;
			}
		},
		SA_MAC("ở sa mạc hoặc badlands, trên mặt đất", true) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				var b = w.getBiome(p);
				if (!thuong(w) || !(b.is(BiomeTags.IS_BADLANDS) || b.is(BiomeTags.HAS_DESERT_PYRAMID))) return "phải ở sa mạc hoặc badlands";
				return matDat(w, p) ? null : "phải ở trên mặt đất, không phải dưới hang";
			}
		},
		DEM("trên mặt đất Overworld lúc trời tối", true) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				if (!thuong(w) || !matDat(w, p)) return "phải ở trên mặt đất Overworld";
				if (Ve.nuoc(w, Vec3.atCenterOf(p.below()))) return "phải ở trên cạn";
				return w.isDarkOutside() ? null : "phải đợi trời tối";
			}
		},
		RUNG_DO("trong rừng đỏ (Crimson Forest) ở Nether", false) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				return w.dimension() == Level.NETHER && w.getBiome(p).is(net.minecraft.world.level.biome.Biomes.CRIMSON_FOREST) ? null : "phải ở rừng đỏ (Crimson Forest) trong Nether";
			}
		},
		TUYET("ở vùng tuyết phủ, trên mặt đất", true) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				if (!thuong(w) || !w.getBiome(p).value().coldEnoughToSnow(p, w.getSeaLevel())) return "phải ở vùng lạnh có tuyết rơi";
				return matDat(w, p) ? null : "phải ở trên mặt đất, không phải dưới hang";
			}
		},
		GIONG("ngoài trời Overworld từ độ cao Y 80 trở lên, lúc đang mưa hoặc giông", true) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				if (!thuong(w) || p.getY() < 80 || !w.canSeeSky(p)) return "phải ở ngoài trời, từ độ cao Y 80 trở lên";
				return w.isRaining() ? null : "phải đợi trời mưa hoặc giông";
			}
		},
		DAY_BIEN("dưới đáy đại dương, sâu ít nhất 12 khối nước", false) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				if (!thuong(w) || !w.getBiome(p).is(BiomeTags.IS_OCEAN)) return "phải ở đại dương";
				for (int i = 1; i <= 12; i += 2) if (!Ve.nuoc(w, Vec3.atCenterOf(p.above(i)))) return "phải có ít nhất 12 khối nước ở trên";
				return null;
			}
		},
		END_NGOAI("ở đảo ngoài của The End, cách đảo Rồng hơn 700 khối", true) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				return w.dimension() == Level.END && Math.hypot(p.getX(), p.getZ()) > 700 ? null : "phải ở đảo ngoài của The End, cách đảo Rồng hơn 700 khối";
			}
		},
		HANG_SAU("trong hang sâu dưới Y 0", false) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				if (!thuong(w) || p.getY() >= 0) return "phải ở dưới độ cao Y 0 của Overworld";
				return w.canSeeSky(p) ? "phải ở trong hang, không thấy trời" : null;
			}
		},
		NETHER("ở bất cứ đâu trong Nether", false) {
			@Override
			@Nullable String loi(ServerLevel w, BlockPos p) {
				return w.dimension() == Level.NETHER ? null : "phải ở trong Nether";
			}
		};

		final String moTa;
		/** Tự xuất hiện thì đứng trên mặt đất cao nhất, còn lại tìm sàn quanh độ cao người chơi. */
		final boolean mat;

		Noi(String moTa, boolean mat) {
			this.moTa = moTa;
			this.mat = mat;
		}

		abstract @Nullable String loi(ServerLevel w, BlockPos p);
	}

	private static boolean thuong(ServerLevel w) {
		return w.dimension() == Level.OVERWORLD;
	}

	private static boolean matDat(ServerLevel w, BlockPos p) {
		return p.getY() >= w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 3;
	}

	// ---------- Tránh nhà ----------
	/** Có nhà người chơi, làng hay điểm hồi sinh trong bán kính r không; trả lý do. Chỉ xem chunk đang nạp. */
	static @Nullable String ganNha(ServerLevel w, BlockPos c, int r) {
		if (r <= 0) return null;
		long r2 = (long) r * r;
		var sinh = w.getRespawnData();
		if (sinh.dimension() == w.dimension() && ngang(sinh.pos(), c) < r2) return "quá gần điểm hồi sinh chung";
		for (ServerPlayer p : w.getServer().getPlayerList().getPlayers()) {
			var g = p.getRespawnConfig();
			if (g != null && g.respawnData().dimension() == w.dimension() && ngang(g.respawnData().pos(), c) < r2) return "quá gần giường của " + p.getGameProfile().name();
		}
		int nhieu = 0;
		int cr = (r >> 4) + 1;
		for (int x = (c.getX() >> 4) - cr; x <= (c.getX() >> 4) + cr; x++) {
			for (int z = (c.getZ() >> 4) - cr; z <= (c.getZ() >> 4) + cr; z++) {
				LevelChunk k = w.getChunkSource().getChunkNow(x, z);
				if (k == null) continue;
				for (BlockEntity e : k.getBlockEntities().values()) if (cuaNguoi(e) && ngang(e.getBlockPos(), c) < r2 && ++nhieu >= CauHinh.nhieuKhoi) return "có công trình của người chơi quanh đây";
			}
		}
		if (w.getPoiManager().getInRange(h -> h.value() == PoiTypes.HOME.value(), c, r, PoiManager.Occupancy.ANY).findAny().isPresent()) return "có giường ngủ quanh đây";
		if (w.getEntitiesOfClass(AbstractVillager.class, new AABB(c).inflate(r, Math.min(r, 64), r), Entity::isAlive).size() >= CauHinh.nhieuDanLang) return "có dân làng quanh đây";
		return null;
	}

	private static long ngang(BlockPos a, BlockPos b) {
		long x = a.getX() - b.getX();
		long z = a.getZ() - b.getZ();
		return x * x + z * z;
	}

	private static Set<BlockEntityType<?>> tuNhien;

	/** Block entity do người chơi đặt; loại những thứ thế giới tự sinh. */
	private static boolean cuaNguoi(BlockEntity e) {
		if (tuNhien == null) tuNhien = Set.of(net.minecraft.world.level.block.entity.BlockEntityTypes.MOB_SPAWNER, net.minecraft.world.level.block.entity.BlockEntityTypes.TRIAL_SPAWNER, net.minecraft.world.level.block.entity.BlockEntityTypes.VAULT,
			net.minecraft.world.level.block.entity.BlockEntityTypes.BRUSHABLE_BLOCK, net.minecraft.world.level.block.entity.BlockEntityTypes.BEEHIVE, net.minecraft.world.level.block.entity.BlockEntityTypes.SCULK_CATALYST,
			net.minecraft.world.level.block.entity.BlockEntityTypes.SCULK_SENSOR, net.minecraft.world.level.block.entity.BlockEntityTypes.SCULK_SHRIEKER, net.minecraft.world.level.block.entity.BlockEntityTypes.DECORATED_POT,
			net.minecraft.world.level.block.entity.BlockEntityTypes.END_GATEWAY, net.minecraft.world.level.block.entity.BlockEntityTypes.END_PORTAL, net.minecraft.world.level.block.entity.BlockEntityTypes.CREAKING_HEART);
		if (e instanceof RandomizableContainerBlockEntity r && r.getLootTable() != null) return false;
		return !tuNhien.contains(e.getType());
	}

	// ---------- Tìm chỗ ----------
	static boolean duCho(ServerLevel w, LoaiBoss l, Vec3 c) {
		AABB b = l.than.getDimensions().scale((float) l.co).makeBoundingBox(c).deflate(0.05).move(0, 0.06, 0);
		if (!w.noCollision(b)) return false;
		if (l.kieu == LoaiBoss.Kieu.BOI) return Ve.nuoc(w, c) && Ve.nuoc(w, new Vec3(c.x, b.maxY + 1, c.z));
		return !w.containsAnyLiquid(b);
	}

	/** Chỗ trống cho boss quanh c, cách từ tu đến den khối; null nếu chật. */
	static @Nullable Vec3 quanh(ServerLevel w, LoaiBoss l, Vec3 c, double tu, double den, int lan) {
		RandomSource r = w.getRandom();
		for (int i = 0; i < lan; i++) {
			double g = r.nextDouble() * Math.PI * 2;
			double xa = tu + r.nextDouble() * (den - tu);
			Vec3 x = choDung(w, l, c.add(Math.cos(g) * xa, 0, Math.sin(g) * xa));
			if (x != null) return x;
		}
		return null;
	}

	private static @Nullable Vec3 choDung(ServerLevel w, LoaiBoss l, Vec3 c) {
		if (!Ve.nap(w, c.x, c.z)) return null;
		Vec3 x;
		if (l.kieu == LoaiBoss.Kieu.BOI) {
			x = c.add(0, w.getRandom().nextInt(4), 0);
		} else {
			x = Ve.tren(w, c);
			if (!Ve.ran(w, x.x, x.y - 0.2, x.z)) return null;
			if (l.kieu == LoaiBoss.Kieu.BAY) x = x.add(0, 6, 0);
		}
		return duCho(w, l, x) ? x : null;
	}

	/** Chỗ tự xuất hiện hợp với loài này, cách người chơi 24 tới 36 khối; null nếu quanh đây không có. */
	static @Nullable Vec3 choTuNhien(LoaiBoss l, ServerPlayer p) {
		ServerLevel w = p.level();
		RandomSource r = w.getRandom();
		// ngay chỗ người chơi mà đã sai chiều không gian thì khỏi tìm
		for (int i = 0; i < 10; i++) {
			double g = r.nextDouble() * Math.PI * 2;
			double xa = 24 + r.nextDouble() * 12;
			double x = p.getX() + Math.cos(g) * xa;
			double z = p.getZ() + Math.sin(g) * xa;
			BlockPos o = BlockPos.containing(x, p.getY(), z);
			if (!Ve.nap(w, x, z)) continue;
			double y;
			if (l.kieu == LoaiBoss.Kieu.BOI) y = w.getHeight(Heightmap.Types.OCEAN_FLOOR, o.getX(), o.getZ()) + 2;
			else if (l.noi.mat) y = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o.getX(), o.getZ());
			else y = p.getY() + r.nextInt(9) - 4;
			if (y <= w.getMinY() + 4 || l.noi.mat && Math.abs(y - p.getY()) > 24) continue;
			Vec3 c = choDung(w, l, new Vec3(x, y, z));
			if (c == null || l.noi.loi(w, BlockPos.containing(c)) != null) continue;
			if (ganNha(w, BlockPos.containing(c), CauHinh.tranhBanKinh) == null) return c;
			return null; // gần nhà thì chỗ khác cách vài chục khối cũng gần nhà
		}
		return null;
	}

	static String huong(Vec3 tu, Vec3 den) {
		return HUONG[Math.floorMod(Math.round(Mth.wrapDegrees(Ve.yaw(den.subtract(tu))) / 45), 8)];
	}
}
