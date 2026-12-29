package dqchung;

import dqduan.DuAnApi;
import dqmaiam.DqMaiAm;
import dqmay.MayApi;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import quantri.VungBaoVe;

/** Sổ vùng chung: các hệ khai lãnh thổ tròn kèm luật. Mỗi loại tác dụng chỉ lấy nguồn mạnh nhất, không cộng. Chỉ dùng trên luồng server. */
public final class SoVung {
	public enum Loai { TAM_VOI, KHOM, BUOC, ROI, LANG, SANG, CANH, DO, TU, SOI, AM_DAT }

	/** Hình tròn trên mặt bằng. */
	public record Vung(String chieu, int x, int z, int r, Map<Loai, Double> luat) {}

	/** Người đứng máy ăn quái trong tầm này thì Đất Lặng không áp. */
	private static final int TAM_MAY_QUAI = 128;

	/** Các cửa hỏi hệ khác; bài thử tráo. */
	public static Function<String, List<int[]>> cacVung = VungBaoVe::cacVung;
	public static Function<String, List<int[]>> hopMay = MayApi::hopMay;
	public static Function<String, List<int[]>> hopCongTrinh = DuAnApi::hopCongTrinh;
	public static Supplier<List<int[]>> loNha = DqMaiAm::choLo;

	private static final Map<String, List<Vung>> SO = new LinkedHashMap<>();
	private static boolean coLang;

	private SoVung() {}

	/** Thay trọn bộ vùng của một hệ; rỗng = rút. */
	public static void khai(String he, List<Vung> ds) {
		if (ds.isEmpty()) SO.remove(he);
		else SO.put(he, List.copyOf(ds));
		coLang = SO.values().stream().anyMatch(x -> x.stream().anyMatch(v -> v.luat().containsKey(Loai.LANG)));
	}

	/** Mức mạnh nhất của loại l tại điểm này; 0 = không có. */
	public static double manh(String chieu, double x, double z, Loai l) {
		double max = 0;
		for (List<Vung> ds : SO.values()) {
			for (Vung v : ds) {
				double dx = x - v.x(), dz = z - v.z();
				if (!v.chieu().equals(chieu) || dx * dx + dz * dz > (double) v.r() * v.r()) continue;
				max = Math.max(max, v.luat().getOrDefault(l, 0.0));
			}
		}
		return max;
	}

	/** Mixin gọi cho từng con sắp tự sinh. */
	public static boolean chanSinh(ServerLevel w, MobCategory nhom, BlockPos p) {
		if (!coLang || nhom != MobCategory.MONSTER || w.dimension() != Level.OVERWORLD || !w.canSeeSky(p)) return false;
		if (manh(w.dimension().identifier().toString(), p.getX(), p.getZ(), Loai.LANG) <= 0) return false;
		if (DungMay.coMayQuai()) {
			for (ServerPlayer x : w.players()) {
				double dx = x.getX() - p.getX(), dz = x.getZ() - p.getZ();
				if (DungMay.canQuai(x) && dx * dx + dz * dz <= TAM_MAY_QUAI * TAM_MAY_QUAI) return false;
			}
		}
		return true;
	}

	/** Lý do tiếng Việt nếu chỗ này cách nhà, máy, vùng của người khác không quá le khối; null = trống. Không nạp chunk. */
	public static @Nullable String vuong(ServerLevel w, BlockPos p, int le) {
		String chieu = w.dimension().identifier().toString();
		for (int[] v : cacVung.apply(chieu)) if (gan(p, le, v[0], v[1], v[2], v[3])) return "quá gần vùng bảo vệ";
		for (int[] h : hopMay.apply(chieu)) if (gan(p, le, h[0], h[2], h[3], h[5])) return "quá gần máy farm";
		for (int[] h : hopCongTrinh.apply(chieu)) if (gan(p, le, h[0], h[2], h[3], h[5])) return "quá gần công trình đã khánh thành";
		if (w.dimension() == Level.OVERWORLD) {
			for (int[] o : loNha.get()) if (gan(p, le, o[0], o[2], o[0], o[2])) return "quá gần lò Mái Ấm";
		}
		for (BlockPos g : giuong(w)) if (gan(p, le, g.getX(), g.getZ(), g.getX(), g.getZ())) return "quá gần giường người chơi";
		return null;
	}

	/** Giường của người đang online, cộng sổ Ảnh đêm khi nó đã nạp. */
	private static List<BlockPos> giuong(ServerLevel w) {
		List<BlockPos> ds = new ArrayList<>();
		for (ServerPlayer p : w.getServer().getPlayerList().getPlayers()) {
			var g = p.getRespawnConfig();
			if (g != null && g.respawnData().dimension() == w.dimension()) ds.add(g.respawnData().pos());
		}
		String chieu = w.dimension().identifier().toString();
		for (AnhDem.Giuong g : AnhDem.soGiuong.values()) if (g.chieu().equals(chieu)) ds.add(g.cho());
		return ds;
	}

	private static boolean gan(BlockPos p, int le, int x1, int z1, int x2, int z2) {
		return p.getX() >= (long) x1 - le && p.getX() <= (long) x2 + le && p.getZ() >= (long) z1 - le && p.getZ() <= (long) z2 + le;
	}
}
