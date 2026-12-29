package dqraid;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Tìm chỗ cho quái ra: vòng 24-48 khối quanh người chơi, ưu tiên đất tự nhiên ngoài vùng nhà. */
final class Canh {
	private static final Set<String> DAT = Set.of("grass_block", "dirt", "coarse_dirt", "podzol", "mycelium", "rooted_dirt", "moss_block", "mud", "sand", "red_sand", "gravel",
		"stone", "deepslate", "granite", "diorite", "andesite", "tuff", "snow_block", "snow", "netherrack", "soul_sand", "soul_soil", "basalt", "blackstone", "end_stone", "crimson_nylium", "warped_nylium", "terracotta", "clay");
	static final double GAN_NHAT = 16;

	private Canh() {}

	/** Mốc game của lần ghi log gần nhất về việc phải thả quái trong vùng nhà. */
	private static long ghiLuc = Long.MIN_VALUE / 2;

	/** Không thả trong vùng bảo vệ khi bên ngoài còn chỗ; bị vây kín mới thả bên trong để raid vẫn chạy. */
	static @Nullable Vec3 tim(ServerLevel w, ServerPlayer muc, List<ServerPlayer> nguoi, EntityType<?> loai, RandomSource r) {
		if (DauTruong.coPhien()) return DauTruong.choTha(w, nguoi, loai, r);
		Vec3 ra = haiVong(w, muc, nguoi, loai, r, true);
		if (ra != null || CauHinh.vung.isEmpty()) return ra;
		ra = haiVong(w, muc, nguoi, loai, r, false);
		if (ra != null && trongVung(w, ra) && Math.abs(w.getGameTime() - ghiLuc) >= 1200) {
			ghiLuc = w.getGameTime();
			DqRaid.LOG.info("[Raid] khong con cho ngoai vung bao ve, tha quai ben trong tai {}", BlockPos.containing(ra).toShortString());
		}
		return ra;
	}

	private static @Nullable Vec3 haiVong(ServerLevel w, ServerPlayer muc, List<ServerPlayer> nguoi, EntityType<?> loai, RandomSource r, boolean chiNgoai) {
		Vec3 ra = tim(w, muc, nguoi, loai, r, 24, 48, 32, chiNgoai);
		return ra != null ? ra : tim(w, muc, nguoi, loai, r, GAN_NHAT, 64, 48, chiNgoai);
	}

	/** Xét theo ô khối: ô ở mép x2, z2 vẫn là trong vùng. */
	static boolean trongVung(ServerLevel w, Vec3 c) {
		String chieu = w.dimension().identifier().toString();
		return CauHinh.vung.stream().anyMatch(v -> v.chieu().equals(chieu) && v.cach(Math.floor(c.x), Math.floor(c.z)) == 0);
	}

	private static @Nullable Vec3 tim(ServerLevel w, ServerPlayer muc, List<ServerPlayer> nguoi, EntityType<?> loai, RandomSource r, double tu, double den, int lan, boolean chiNgoai) {
		Vec3 tot = null;
		int diem = -1;
		boolean tren = !w.dimensionType().hasCeiling() && w.canSeeSky(muc.blockPosition().above());
		BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos();
		for (int i = 0; i < lan; i++) {
			double g = r.nextDouble() * Math.PI * 2;
			double xa = tu + r.nextDouble() * (den - tu);
			int x = (int) Math.floor(muc.getX() + Math.cos(g) * xa);
			int z = (int) Math.floor(muc.getZ() + Math.sin(g) * xa);
			if (!w.isLoaded(o.set(x, muc.getBlockY(), z))) continue;
			// người chơi ở ngoài trời thì lấy mặt đất; trong hang, Nether thì tìm sàn gần độ cao của họ
			int y = tren || !w.dimensionType().hasCeiling() && i % 2 == 0 ? w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : san(w, x, muc.getBlockY(), z);
			if (y <= w.getMinY() + 1) continue;
			Vec3 c = new Vec3(x + 0.5, y, z + 0.5);
			if (chiNgoai && trongVung(w, c)) continue;
			var duoi = w.getBlockState(o.set(x, y - 1, z));
			if (duoi.getCollisionShape(w, o).isEmpty() || !duoi.getFluidState().isEmpty()) continue;
			int d = (DAT.contains(BuiltInRegistries.BLOCK.getKey(duoi.getBlock()).getPath()) ? 2 : 0) + (CauHinh.vung.stream().noneMatch(v -> v.cach(c.x, c.z) == 0) ? 1 : 0);
			if (d <= diem || !w.getFluidState(o.set(x, y, z)).isEmpty()) continue;
			if (!w.noCollision(loai.getDimensions().makeBoundingBox(c))) continue;
			if (nguoi.stream().anyMatch(p -> p.position().distanceTo(c) < GAN_NHAT)) continue;
			diem = d;
			tot = c;
			if (d == 3) break;
		}
		return tot;
	}

	/** Chỗ có hai ô trống trên một khối, gần độ cao cho trước. */
	private static int san(ServerLevel w, int x, int quanh, int z) {
		BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos();
		for (int y = quanh + 12; y >= quanh - 14; y--) {
			if (!w.getBlockState(o.set(x, y - 1, z)).getCollisionShape(w, o).isEmpty()
				&& w.getBlockState(o.set(x, y, z)).getCollisionShape(w, o).isEmpty()
				&& w.getBlockState(o.set(x, y + 1, z)).getCollisionShape(w, o).isEmpty()) return y;
		}
		return w.getMinY();
	}
}
