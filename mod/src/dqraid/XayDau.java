package dqraid;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dqduan.DuAnApi;
import dqmay.MayApi;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Dựng đấu trường: soát nền, chép lại đất đá cũ ra tệp (để gỡ được), đặt khối dần dần, rồi đặt rương.
 * Nền có bất cứ khối nào không phải đất đá, cây cỏ tự nhiên thì TỪ CHỐI dựng. Nhà cũng có thể xây toàn gỗ nguyên cây, đất, đá: có dấu người (đuốc, khúc gỗ không thuộc cây nào, hố sâu,
 * đất từng có người ở lâu) thì tự tìm chỗ phải bỏ qua, còn lệnh tay phải xem từng dấu kèm toạ độ rồi xác nhận riêng. Đuốc lẻ thì nhặt lên, trả vào rương.
 */
final class XayDau {
	/** Ô đang có khối tạm của một trận (RaidApi.khaiKhoiTam): không được chép làm đất đá cũ. */
	static final List<BiPredicate<ServerLevel, BlockPos>> KHOI_TAM = new CopyOnWriteArrayList<>();

	private static final int CO = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	/** Thời gian dựng mỗi tick, nano giây. */
	private static final long NGAN_SACH = 6_000_000;
	/** Móng ăn xuống tới nền cứng, sâu nhất chừng này khối. */
	private static final int MONG = 24;
	private static final Set<String> TU_NHIEN = Set.of("grass_block", "dirt", "coarse_dirt", "podzol", "mycelium", "rooted_dirt", "mud", "gravel", "clay", "stone", "granite", "diorite", "andesite",
		"tuff", "deepslate", "calcite", "dripstone_block", "pointed_dripstone", "sandstone", "red_sandstone", "moss_block", "moss_carpet", "pale_moss_block", "pale_moss_carpet", "snow_block", "powder_snow", "obsidian",
		"magma_block", "smooth_basalt", "basalt", "blackstone", "netherrack", "amethyst_block", "budding_amethyst", "amethyst_cluster", "large_amethyst_bud", "medium_amethyst_bud", "small_amethyst_bud",
		"brown_mushroom", "red_mushroom", "brown_mushroom_block", "red_mushroom_block", "mushroom_stem", "sugar_cane", "cactus", "cactus_flower", "pumpkin", "melon", "bamboo", "bee_nest", "sweet_berry_bush",
		"cocoa", "vine", "glow_lichen", "lily_pad", "water", "lava", "bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass", "azalea", "flowering_azalea", "big_dripleaf", "big_dripleaf_stem",
		"small_dripleaf", "spore_blossom", "hanging_roots", "mangrove_roots", "muddy_mangrove_roots", "cave_vines", "cave_vines_plant", "dig_spot", "fishing_spot");
	private static final Set<Block> DUOC = Set.of(Blocks.TORCH, Blocks.WALL_TORCH);

	/** Một ô phải đổi. */
	private record O(BlockPos p, BlockState s) {}

	/** Kết quả soát một chỗ đặt. */
	/** dau: các dấu người để đọc, mỗi loại vài toạ độ; du: đủ mọi toạ độ, để ghi log và so lúc xác nhận; cay: gỗ của cây còn lá, chỉ nêu cho biết. */
	record Soat(int y, int[] bac, List<String> vuong, int doi, int duoc, List<String> dau, List<String> du, List<String> cay) {}

	/** Chunk đã có người ở quanh quá chừng này tick thì coi như đất có chủ. */
	private static final long CO_NGUOI = 24000;
	/** Móng phải lấp sâu hơn chừng này khối thì coi như lấp hố, giếng của ai đó. */
	private static final int HO_SAU = 6;

	/** Khối tự nhiên mà người chơi hay trồng, hay xếp: cũng tính là dấu người. */
	private static final Set<String> HAY_TRONG = Set.of("sugar_cane", "cactus", "bamboo", "pumpkin", "melon", "bee_nest", "sweet_berry_bush", "cocoa", "snow_block", "moss_block", "amethyst_block", "obsidian", "smooth_basalt");

	private static final Deque<O> viec = new ArrayDeque<>();
	private static final List<BlockPos> noiHinh = new ArrayList<>();
	private static int tong;
	private static @Nullable Path tepGoc;
	private static int nhip;
	/** Chỗ đang chờ nạp chunk để dựng tiếp (lần bật lại sau khi tắt giữa chừng). */
	private static @Nullable CompletableFuture<?> nap;
	/** Đang vá lại những ô chưa kịp ghi xuống đĩa trước lần sập. */
	private static boolean va;
	private static int xongLuc;
	/** Sổ ghi đã dựng xong: vừa bật server thì phải nhìn khối thật xem có đúng là đấu trường không, rồi mới dùng. */
	private static boolean xem;

	/** Lệnh đang đợi chunk và thực thể ở chỗ đó nạp xong. */
	private record Doi(ServerLevel w, int x, int z, int han, Runnable lam) {}

	private static final List<Doi> doi = new ArrayList<>();
	/** Chỗ vừa soát bằng lệnh và mọi dấu người lúc đó: phải xem kết quả soát rồi mới đặt được. */
	private record DaSoat(String chieu, int x, int z, List<String> du) {}

	private static @Nullable DaSoat daSoat;

	private XayDau() {}

	static void mo(MinecraftServer s) {
		quen();
		xem = DauTruong.cho != null && DauTruong.cho.xong;
		va = xem && DauTruong.cho.kiem;
		tepGoc = DauTruong.tep.resolveSibling(DauTruong.tep.getFileName().toString().replace(".json", "-goc.bin.gz"));
	}

	static void quen() {
		viec.clear();
		noiHinh.clear();
		doi.clear();
		daSoat = null;
		tong = 0;
		nap = null;
		va = xem = false;
		TimCho.quen();
	}

	/** -1 = không dựng; không thì phần trăm. */
	static int tienDo() {
		return tong == 0 ? -1 : 100 - (int) (100L * viec.size() / tong);
	}

	static boolean dangXem() {
		return xem;
	}

	static boolean dangVa() {
		return va;
	}

	// ---------- Soát ----------
	/** Thực thể (giá treo, khung, tranh) nạp sau chunk: phải đợi đủ mới soát được. */
	private static boolean duThucThe(ServerLevel w, int x, int z) {
		for (int cx = (x - BanVe.R) >> 4; cx <= (x + BanVe.R) >> 4; cx++) for (int cz = (z - BanVe.R) >> 4; cz <= (z + BanVe.R) >> 4; cz++)
			if (!w.areEntitiesLoaded(new ChunkPos(cx, cz).pack())) return false;
		return true;
	}

	static boolean tuNhien(BlockState s) {
		if (s.isAir() || s.canBeReplaced() || s.is(BlockTags.DIRT) || s.is(BlockTags.OVERWORLD_NATURAL_LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.SAND) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
			|| s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.ORES) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(BlockTags.BADLANDS_TERRACOTTA)) return true;
		String t = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
		return TU_NHIEN.contains(t) || t.endsWith("_ore") || t.startsWith("infested_");
	}

	/** Mặt đất thật ở cột này: bỏ qua cây, cỏ. */
	private static int matDat(ServerLevel w, int x, int z) {
		BlockPos.MutableBlockPos o = new BlockPos.MutableBlockPos(x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
		while (o.getY() > w.getMinY()) {
			BlockState s = w.getBlockState(o);
			if (!s.isAir() && !s.canBeReplaced() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.getCollisionShape(w, o).isEmpty()) break;
			if (!s.getFluidState().isEmpty()) break;
			o.move(0, -1, 0);
		}
		return o.getY();
	}

	/** Mọi ô phải đổi, theo thứ tự từ dưới lên. */
	private static List<O> cacO(ServerLevel w, int cx, int cy, int cz, BanVe v) throws CommandSyntaxException {
		BlockState[] bang = new BlockState[v.bang.size()];
		for (int i = 1; i < bang.length; i++) bang[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, v.bang.get(i), false).blockState();
		BlockState mong = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
		List<O> ds = new ArrayList<>();
		int le = BanVe.RONG / 2;
		for (int x = -BanVe.R; x <= BanVe.R; x++) for (int z = -BanVe.R; z <= BanVe.R; z++) {
			int r = BanVe.vong(x, z);
			if (r > BanVe.R || r <= BanVe.SAN) continue;
			for (int y = BanVe.THAP - 1; y >= BanVe.THAP - MONG; y--) {
				BlockPos p = new BlockPos(cx + x, cy + y, cz + z);
				BlockState s = w.getBlockState(p);
				if (s.isSolidRender() && !s.is(BlockTags.LEAVES)) break;
				ds.add(new O(p, mong));
			}
		}
		for (int y = BanVe.THAP; y <= BanVe.CAO; y++) for (int z = -le; z <= le; z++) for (int x = -le; x <= le; x++) {
			short k = v.lay(x, y, z);
			if (k == BanVe.GIU) continue;
			ds.add(new O(new BlockPos(cx + x, cy + y, cz + z), bang[k]));
		}
		ds.sort(Comparator.comparingInt(o -> o.p.getY()));
		return ds;
	}

	/** Khúc gỗ này là của một cây còn lá mọc tự nhiên. Đi theo gỗ chạm nhau; xem hết đám gỗ mà không thấy lá nào thì là cột, tường, chòi người dựng (hoặc cây đổ, cây trụi lá: thà hỏi thừa). */
	private static boolean thuocCay(ServerLevel w, BlockPos p, Map<BlockPos, Boolean> da) {
		Boolean k = da.get(p);
		if (k != null) return k;
		List<BlockPos> dam = new ArrayList<>(List.of(p));
		Set<BlockPos> thay = new java.util.HashSet<>(dam);
		boolean cay = false;
		for (int i = 0; i < dam.size() && dam.size() < 2048; i++)
			for (BlockPos o : BlockPos.betweenClosed(dam.get(i).offset(-1, -1, -1), dam.get(i).offset(1, 1, 1))) {
				BlockState s = w.getBlockState(o);
				if (s.is(BlockTags.LEAVES)) cay |= !s.getValueOrElse(LeavesBlock.PERSISTENT, false);
				else if (s.is(BlockTags.OVERWORLD_NATURAL_LOGS) && thay.add(o.immutable())) dam.add(o.immutable());
			}
		for (BlockPos o : dam) da.put(o, cay);
		return cay;
	}

	/** dau: vài toạ độ đầu, còn lại thì đếm; du: đủ hết. */
	private static void neu(List<String> dau, @Nullable List<String> du, String ten, List<BlockPos> o) {
		if (o.isEmpty()) return;
		if (du != null) du.add(o.size() + " " + ten + " ở " + String.join("; ", o.stream().map(BlockPos::toShortString).toList()));
		dau.add(o.size() + " " + ten + " ở " + String.join("; ", o.stream().limit(8).map(BlockPos::toShortString).toList()) + (o.size() > 8 ? " và " + (o.size() - 8) + " chỗ nữa" : ""));
	}

	private static boolean satNha(ServerLevel w, int x, int z) {
		String chieu = w.dimension().identifier().toString();
		return CauHinh.vung.stream().anyMatch(v -> v.chieu().equals(chieu) && v.cach(x, z) < BanVe.R * 1.5 + 16);
	}

	/** Chunk từng có người ở quanh lâu, lâu nhất trước: bắt được cả nhà chỉ xây bằng đất, gỗ, đá. */
	private static List<ChunkAccess> coNguoi(ServerLevel w, int x, int z) {
		List<ChunkAccess> ds = new ArrayList<>();
		for (int cx = (x - BanVe.R) >> 4; cx <= (x + BanVe.R) >> 4; cx++) for (int cz = (z - BanVe.R) >> 4; cz <= (z + BanVe.R) >> 4; cz++) {
			ChunkAccess c = w.getChunk(cx, cz);
			if (c.getInhabitedTime() > CO_NGUOI) ds.add(c);
		}
		ds.sort(Comparator.comparingLong(c -> -c.getInhabitedTime()));
		return ds;
	}

	/** Soát chỗ đặt có tâm (x, z). Các chunk quanh đó phải đã nạp. */
	static Soat soat(ServerLevel w, int x, int z) {
		int[] cao = new int[(2 * BanVe.R + 1) * (2 * BanVe.R + 1)];
		int n = 0;
		for (int dx = -BanVe.R; dx <= BanVe.R; dx++) for (int dz = -BanVe.R; dz <= BanVe.R; dz++) if (BanVe.vong(dx, dz) <= BanVe.R) cao[n++] = matDat(w, x + dx, z + dz);
		Arrays.sort(cao, 0, n);
		int y = cao[n / 2] - 3; // sàn chìm ba khối: tường quanh sàn vừa tầm mắt, từ ngoài nhìn vào vẫn thấy khán đài
		int[] bac = new int[4];
		int[][] cua = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
		for (int i = 0; i < 4; i++) bac[i] = Math.clamp(matDat(w, x + cua[i][0] * (BanVe.R + 1), z + cua[i][1] * (BanVe.R + 1)) - y, BanVe.BAC_IT, BanVe.BAC_NHIEU);
		List<String> vuong = new ArrayList<>();
		int doi = 0, nuoc = 0;
		List<String> dau = new ArrayList<>(), du = new ArrayList<>(), rung = new ArrayList<>();
		List<BlockPos> duoc = new ArrayList<>(), goCay = new ArrayList<>(), go = new ArrayList<>(), ho = new ArrayList<>();
		Map<String, List<BlockPos>> nghi = new java.util.TreeMap<>();
		Map<BlockPos, Boolean> cay = new HashMap<>();
		if (!duThucThe(w, x, z)) vuong.add("đất ở đây chưa nạp xong, thử lại sau vài giây");
		String chieu = w.dimension().identifier().toString();
		if (y + BanVe.CAO >= w.getMaxY() || y + BanVe.THAP - MONG <= w.getMinY()) vuong.add("quá cao hoặc quá thấp");
		for (int[] h : MayApi.hopMay(chieu)) if (cham(h, x, z, 3)) vuong.add("máy farm ở " + h[0] + " " + h[2]);
		for (int[] h : DuAnApi.hopCongTrinh(chieu)) if (cham(h, x, z, 3)) vuong.add("công trình đã khánh thành ở " + h[0] + " " + h[2]);
		if (cao[n * 19 / 20] - cao[n / 20] > 14) vuong.add("đất dốc " + (cao[n * 19 / 20] - cao[n / 20]) + " khối");
		try {
			for (O o : cacO(w, x, y, z, new BanVe(bac))) {
				BlockState s = w.getBlockState(o.p);
				if (vuong.size() < 20 && KHOI_TAM.stream().anyMatch(f -> f.test(w, o.p))) vuong.add("khối tạm của một trận ở " + o.p.toShortString());
				if (s == o.s) continue;
				doi++;
				String t = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
				if (HAY_TRONG.contains(t) || s.is(BlockTags.SAPLINGS)) nghi.computeIfAbsent(t, k -> new ArrayList<>()).add(o.p);
				if (s.is(BlockTags.OVERWORLD_NATURAL_LOGS)) (thuocCay(w, o.p, cay) ? goCay : go).add(o.p);
				if (o.p.getY() == y + BanVe.THAP - HO_SAU) ho.add(o.p);
				if (DUOC.contains(s.getBlock())) duoc.add(o.p);
				else if (!tuNhien(s) && vuong.size() < 20) vuong.add(BlockStateParser.serialize(s) + " ở " + o.p.toShortString());
				else if (o.p.getY() >= y && o.p.getY() <= y + 3 && s.is(Blocks.WATER)) nuoc++;
			}
			if (nuoc > 0) vuong.add("nước ở sàn đấu, " + nuoc + " ô");
		} catch (CommandSyntaxException e) {
			vuong.add("bản vẽ hỏng: " + e.getMessage());
		}
		for (Entity e : w.getEntities((Entity) null, hop(x, y, z), e -> e instanceof ArmorStand || e instanceof BlockAttachedEntity || e instanceof VehicleEntity))
			if (vuong.size() < 20 && BanVe.cach(e.getX() - x - 0.5, e.getZ() - z - 0.5) <= BanVe.R + 0.5) vuong.add(e.getType().toShortString() + " ở " + e.blockPosition().toShortString());
		neu(dau, du, "đuốc", duoc);
		neu(dau, du, "khúc gỗ không thuộc cây nào (cột, tường, chòi?)", go);
		neu(dau, du, "hố hay giếng sâu sẽ bị lấp", ho);
		nghi.forEach((t, o) -> neu(dau, du, t + " (có thể do người trồng, xếp)", o));
		if (satNha(w, x, z)) {
			dau.add("nằm sát vùng nhà trong cấu hình");
			du.add("sat vung nha");
		}
		List<ChunkAccess> cu = coNguoi(w, x, z);
		if (!cu.isEmpty()) {
			dau.add(cu.size() + " mảnh đất 16x16 từng có người ở lâu, nên đất, đá, gỗ ở đó có thể là tường, chòi, bậc thang người xây; lâu nhất: "
				+ String.join("; ", cu.stream().limit(8).map(c -> "quanh " + c.getPos().getMiddleBlockX() + " " + c.getPos().getMiddleBlockZ() + " (" + c.getInhabitedTime() / 1200 + " phút)").toList()));
			du.add("chunk co nguoi: " + String.join("; ", cu.stream().map(c -> c.getPos().toString()).sorted().toList())); // không ghi số phút: đứng xem thì nó tăng
		}
		neu(rung, null, "khúc gỗ của cây còn lá sẽ bị chặt (chòi dựng dính vào cây cũng bị tính vào đây)", goCay);
		return new Soat(y, bac, vuong, doi, duoc.size(), dau, du, rung);
	}

	private static boolean cham(int[] h, int x, int z, int le) {
		int r = BanVe.R + le;
		return h[0] <= x + r && h[3] >= x - r && h[2] <= z + r && h[5] >= z - r;
	}

	private static AABB hop(int x, int y, int z) {
		return new AABB(x - BanVe.R, y + BanVe.THAP, z - BanVe.R, x + BanVe.R + 1, y + BanVe.CAO, z + BanVe.R + 1);
	}

	static CompletableFuture<?> xinNap(ServerLevel w, int x, int z) {
		return w.getChunkSource().addTicketAndLoadWithRadius(TicketType.PORTAL, ChunkPos.containing(new BlockPos(x, 0, z)), 4);
	}

	// ---------- Dựng ----------
	/** Bắt đầu dựng ở tâm (x, z) sau khi đã soát sạch. chapNhan: các dấu người mà người ra lệnh đã xem và chịu mất; khác với lúc này thì không dựng. Trả lời báo lỗi, null nếu bắt đầu được. */
	static @Nullable String dung(ServerLevel w, int x, int z, List<String> chapNhan) {
		if (DauTruong.hong) return "Sổ đấu trường (world/quantri/dautruong.json) bị hỏng, có thể đang có một đấu trường ngoài kia. Sửa hoặc dời tệp ấy đi rồi bật lại server.";
		if (DauTruong.cho != null) return DauTruong.cho.xong ? "Đã có đấu trường rồi. Muốn dời thì gỡ trước: /dautruong go" : "Đấu trường đang dựng dở, đợi xong đã.";
		Soat k = soat(w, x, z);
		if (!k.vuong.isEmpty()) return "Chỗ này vướng: " + String.join("; ", k.vuong);
		if (!k.du.equals(chapNhan)) return k.du.isEmpty() ? "Nền đã khác lúc soát" : "Chỗ này có dấu người: " + String.join(" | ", k.dau);
		if (!w.getEntitiesOfClass(Player.class, hop(x, k.y, z).inflate(3)).isEmpty()) return "Đang có người đứng trong nền đấu trường, đợi họ ra đã.";
		DauTruong.Cho c = new DauTruong.Cho();
		c.chieu = w.dimension().identifier().toString();
		c.x = x;
		c.y = k.y;
		c.z = z;
		c.bac = k.bac;
		c.duoc = k.duoc;
		try {
			List<O> ds = cacO(w, x, k.y, z, new BanVe(k.bac));
			chepGoc(w, ds);
			DauTruong.cho = c;
			DauTruong.luu();
			xep(w, ds);
		} catch (IOException | CommandSyntaxException e) {
			DauTruong.cho = null;
			DqRaid.LOG.error("[DauTruong] khong bat dau dung duoc", e);
			return "Không chép được đất đá cũ nên chưa dựng: " + e.getMessage();
		}
		DqRaid.LOG.info("[DauTruong] bat dau dung, {} o phai doi, {} duoc", tong, k.duoc);
		return null;
	}

	/**
	 * Trước khi dựng tiếp hay vá sau khi bật lại server: sổ có đúng là của chỗ này không, và mỗi ô sắp đè có còn là đất đá đã chép, là khối của bản vẽ, là khối tự nhiên không.
	 * Sổ sửa tay sai toạ độ hay chép từ thế giới khác thì dừng ở đây. Trả lời báo lỗi, null nếu làm tiếp được.
	 */
	private static @Nullable String ngoRa(ServerLevel w, DauTruong.Cho c, BanVe v, List<O> ds) {
		if (!Files.exists(tepGoc)) return "khong co ban chep dat da cu " + tepGoc.getFileName();
		Long2ObjectMap<BlockState> cu;
		try {
			cu = docGoc();
		} catch (IOException | CommandSyntaxException | RuntimeException e) {
			return "ban chep dat da cu hong: " + e.getMessage();
		}
		if (!gocKhop(c, cu)) return "ban chep dat da cu la cua cho khac";
		Set<BlockPos> song = new java.util.HashSet<>();
		for (int[] o : v.song) song.add(c.o(o[0], o[1], o[2]));
		// nền đặc dưới chân tường bị đào đi lúc đang dựng thì móng tính ra thêm ô mới, bản chép không có: để nguyên như người ta đào
		ds.removeIf(o -> o.p.getY() < c.y + BanVe.THAP && !cu.containsKey(o.p.asLong()) && tuNhien(w.getBlockState(o.p)));
		for (O o : ds) {
			BlockState s = w.getBlockState(o.p);
			BlockState goc = cu.get(o.p.asLong());
			// ô phải đổi mà bản chép không có thì sổ sai chỗ (gõ nhầm toạ độ, độ cao), dù khối ở đó chỉ là đất đá
			if (s.is(o.s.getBlock()) || goc != null && (s == goc || tuNhien(s)) || s.is(Blocks.IRON_BARS) && song.contains(o.p)) continue;
			return (goc == null ? "ban chep khong co o nay: " : "co khoi la ") + BlockStateParser.serialize(s) + " o " + o.p.toShortString();
		}
		return null;
	}

	private static boolean gocKhop(DauTruong.Cho c, Long2ObjectMap<BlockState> cu) {
		int le = BanVe.RONG / 2;
		for (long l : cu.keySet()) {
			BlockPos p = BlockPos.of(l);
			if (Math.abs(p.getX() - c.x) > le || Math.abs(p.getZ() - c.z) > le || p.getY() < c.y + BanVe.THAP - MONG || p.getY() > c.y + BanVe.CAO) return false;
		}
		return true;
	}

	/** Sổ ghi đã xong thì ít nhất ba phần tư khối của bản vẽ phải đang nằm đó (chủ server có thể đã mở khoá sửa tay một phần). */
	private static boolean coThat(ServerLevel w, DauTruong.Cho c) throws CommandSyntaxException {
		BanVe v = new BanVe(c.bac);
		Block[] bang = new Block[v.bang.size()];
		for (int i = 1; i < bang.length; i++) bang[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, v.bang.get(i), false).blockState().getBlock();
		int le = BanVe.RONG / 2, co = 0, het = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int y = BanVe.THAP; y <= BanVe.CAO; y++) for (int z = -le; z <= le; z++) for (int x = -le; x <= le; x++) {
			short k = v.lay(x, y, z);
			if (k <= BanVe.TRONG) continue;
			het++;
			if (w.getBlockState(p.set(c.x + x, c.y + y, c.z + z)).is(bang[k])) co++;
		}
		DqRaid.LOG.info("[DauTruong] doi chieu so voi the gioi: {}/{} khoi dung cho", co, het);
		return co * 4L >= het * 3L;
	}

	private static void xep(ServerLevel w, List<O> ds) {
		viec.clear();
		noiHinh.clear();
		for (O o : ds) {
			if (w.getBlockState(o.p) != o.s) viec.add(o);
			Block b = o.s.getBlock();
			if (b instanceof WallBlock || b instanceof IronBarsBlock || b instanceof StairBlock) noiHinh.add(o.p);
		}
		tong = Math.max(1, viec.size());
	}

	static void tick(MinecraftServer s) {
		DauTruong.Cho c = DauTruong.cho;
		nhip++;
		for (Doi d : List.copyOf(doi)) {
			if (!duThucThe(d.w, d.x, d.z) && s.getTickCount() < d.han) continue;
			doi.remove(d);
			d.lam.run();
		}
		if (c == null) {
			TimCho.tick(s);
			return;
		}
		if (c.xong && c.kiem && !va && xongLuc > 0 && s.getTickCount() - xongLuc > 6000) { // năm phút: game đã ghi mọi chunk của đấu trường
			c.kiem = false;
			DauTruong.luu();
		}
		if (c.xong && !va && !xem) return;
		ServerLevel w = Raid.san(s, c.chieu);
		if (w == null) return;
		if (c.xong && !va) {
			if (nap == null) nap = xinNap(w, c.x, c.z);
			if (!nap.isDone()) return;
			nap = null;
			xem = false;
			boolean that = false;
			try {
				that = coThat(w, c);
			} catch (CommandSyntaxException e) {
				DqRaid.LOG.error("[DauTruong] ban ve hong", e);
			}
			if (!that) {
				DqRaid.LOG.error("[DauTruong] so ghi da dung xong nhung cho do khong co dau truong, bo qua so, khong doi khoi nao. Xem lai {}", DauTruong.tep);
				DauTruong.boSo();
			}
			return;
		}
		if (tong == 0) { // tắt giữa chừng: tính lại từ sổ rồi làm tiếp, ô nào đúng rồi thì bỏ qua
			if (nap == null) nap = xinNap(w, c.x, c.z);
			if (!nap.isDone()) return;
			nap = null;
			try {
				BanVe v = new BanVe(c.bac);
				List<O> ds = cacO(w, c.x, c.y, c.z, v);
				String loi = ngoRa(w, c, v, ds);
				if (loi != null) {
					DqRaid.LOG.error("[DauTruong] KHONG {} tiep, khong doi khoi nao: {}. Xem lai {}", va ? "va" : "dung", loi, DauTruong.tep);
					va = false;
					if (!c.xong) DauTruong.boSo(); // còn sổ đã xong thì tick sau nhìn khối thật rồi quyết
					return;
				}
				xep(w, ds);
			} catch (CommandSyntaxException e) {
				DqRaid.LOG.error("[DauTruong] ban ve hong", e);
				return;
			}
			DqRaid.LOG.info("[DauTruong] dung tiep, con {} o", viec.size());
		}
		if (nhip % 100 == 0) xinNap(w, c.x, c.z);
		if (nhip % 10 == 0) donNguoi(w, c);
		long het = System.nanoTime() + NGAN_SACH;
		DauTruong.duocDoi = true;
		try {
			while (!viec.isEmpty() && System.nanoTime() < het) for (int i = 0; i < 64 && !viec.isEmpty(); i++) {
				O o = viec.poll();
				w.setBlock(o.p, o.s, CO);
			}
			if (!viec.isEmpty()) return;
			for (BlockPos p : noiHinh) {
				BlockState cu = w.getBlockState(p), moi = Block.updateFromNeighbourShapes(cu, w, p);
				if (moi != cu && !moi.isAir()) w.setBlock(p, moi, CO);
			}
		} finally {
			DauTruong.duocDoi = false;
		}
		noiHinh.clear();
		tong = 0;
		boolean laVa = va;
		va = xem = false;
		c.xong = c.kiem = true;
		xongLuc = Math.max(1, s.getTickCount());
		DauTruong.luu();
		String loi = Kho.dat(s);
		if (loi != null) DqRaid.LOG.error("[DauTruong] chua dat duoc ruong: {}", loi);
		if (c.duoc > 0) {
			ItemStack d = new ItemStack(Items.TORCH, c.duoc);
			List<ItemStack> chia = new ArrayList<>();
			while (!d.isEmpty()) chia.add(d.split(64));
			for (ItemStack m : Kho.cat(s, chia)) Block.popResource(w, c.o(0, 1, 0), m);
			Kho.quen();
			c.duoc = 0;
			DauTruong.luu();
		}
		DqRaid.LOG.info("[DauTruong] DUNG XONG{}", laVa ? " (soat lai sau khi sap)" : "");
		if (laVa) return;
		if (DauTruong.bat()) Raid.noi(s, "🏟 Đấu trường raid đã dựng xong. Từ nay raid nào cũng đánh ở đây.", ChatFormatting.GOLD);
		else s.createCommandSourceStack().sendSuccess(() -> Raid.hien("🏟 Đấu trường đã dựng xong nhưng công tắc còn tắt, raid vẫn đánh ở nhà. Bật: /congtac g3.dautruong bat", ChatFormatting.GOLD), true);
	}

	/** Người, thú lọt vào nền lúc đang dựng thì đưa ra ngoài mép, kẻo bị xây vào tường. */
	private static void donNguoi(ServerLevel w, DauTruong.Cho c) {
		for (LivingEntity e : w.getEntitiesOfClass(LivingEntity.class, hop(c.x, c.y, c.z))) {
			double x = e.getX() - c.x - 0.5, z = e.getZ() - c.z - 0.5, d = BanVe.cach(x, z);
			if (d > BanVe.R + 1 || e.isSpectator()) continue;
			if (d < 1) {
				x = 0;
				z = 1;
				d = 1;
			}
			double k = (BanVe.R + 3) / d;
			int nx = (int) Math.floor(c.x + 0.5 + x * k), nz = (int) Math.floor(c.z + 0.5 + z * k);
			double ny = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nx, nz);
			if (e instanceof ServerPlayer p) {
				p.teleportTo(w, nx + 0.5, ny, nz + 0.5, Set.of(), p.getYRot(), p.getXRot(), true);
				p.sendSystemMessage(Raid.hien("Đấu trường đang được dựng ở đây, đứng ngoài một lát nhé.", ChatFormatting.YELLOW), true);
			} else e.teleportTo(nx + 0.5, ny, nz + 0.5);
			e.resetFallDistance();
		}
	}

	// ---------- Đất đá cũ ----------
	private static void chepGoc(ServerLevel w, List<O> ds) throws IOException {
		Files.createDirectories(tepGoc.getParent());
		Map<BlockState, Integer> bang = new LinkedHashMap<>();
		List<O> cu = new ArrayList<>();
		for (O o : ds) {
			BlockState s = w.getBlockState(o.p);
			if (s == o.s) continue;
			bang.putIfAbsent(s, bang.size());
			cu.add(new O(o.p, s));
		}
		Path tam = tepGoc.resolveSibling("dautruong-goc.tmp");
		try (var ra = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tam))))) {
			ra.writeInt(bang.size());
			for (BlockState s : bang.keySet()) ra.writeUTF(BlockStateParser.serialize(s));
			ra.writeInt(cu.size());
			for (O o : cu) {
				ra.writeLong(o.p.asLong());
				ra.writeInt(bang.get(o.s));
			}
		}
		Files.move(tam, tepGoc, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	private static Long2ObjectMap<BlockState> docGoc() throws IOException, CommandSyntaxException {
		Long2ObjectMap<BlockState> cu = new Long2ObjectOpenHashMap<>();
		try (var vao = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(tepGoc))))) {
			BlockState[] bang = new BlockState[vao.readInt()];
			for (int i = 0; i < bang.length; i++) bang[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, vao.readUTF(), false).blockState();
			for (int n = vao.readInt(); n > 0; n--) {
				long p = vao.readLong();
				cu.put(p, bang[vao.readInt()]);
			}
		}
		return cu;
	}

	/** Trả đất đá cũ về đúng từng ô rồi quên đấu trường. Đuốc cũ đã trả vào kho lúc dựng xong thì ô ấy để trống, kẻo mỗi lần dựng rồi gỡ lại thêm một mớ đuốc. */
	static @Nullable String go(MinecraftServer s) {
		DauTruong.Cho c = DauTruong.cho;
		if (c == null) return "Chưa có đấu trường.";
		if (Raid.so.phien != null) return "Đang có raid, xong đã rồi gỡ.";
		if (xem || va) return "Đang đối chiếu đấu trường sau khi bật server, thử lại sau vài giây.";
		if (Kho.dangGhi()) return "Kho đang cất chiến lợi phẩm, thử lại sau vài giây.";
		if (!Kho.rong(s)) return "Trong kho còn đồ, lấy hết ra đã rồi gỡ.";
		ServerLevel w = Raid.san(s, c.chieu);
		if (w == null || !Files.exists(tepGoc)) return "Không còn bản chép đất đá cũ nên không gỡ được.";
		Long2ObjectMap<BlockState> cu;
		try {
			cu = docGoc();
		} catch (IOException | CommandSyntaxException | RuntimeException e) {
			return "Bản chép đất đá cũ bị hỏng: " + e.getMessage();
		}
		if (!gocKhop(c, cu)) return "Bản chép đất đá cũ là của chỗ khác nên không gỡ được.";
		for (ServerPlayer p : s.getPlayerList().getPlayers()) if (DauTruong.trongVung(p)) return "Đang có người trong đấu trường.";
		List<Long2ObjectMap.Entry<BlockState>> ds = new ArrayList<>();
		for (var e : cu.long2ObjectEntrySet()) {
			BlockPos p = BlockPos.of(e.getLongKey());
			if (w.getBlockEntity(p) instanceof net.minecraft.world.Container r && !r.isEmpty()) return "Có thùng còn đồ của ai đó ở " + p.toShortString() + ", lấy ra đã rồi gỡ.";
			if (p.getY() < c.y + BanVe.THAP && !w.getBlockState(p).is(Blocks.DEEPSLATE_BRICKS)) continue; // ô móng đã bị đào, có người dùng: để yên
			ds.add(e);
		}
		quen();
		Kho.go(s);
		DauTruong.duocDoi = true;
		try {
			ds.sort(Comparator.comparingInt(e -> BlockPos.getY(e.getLongKey())));
			for (var e : ds) w.setBlock(BlockPos.of(e.getLongKey()), c.xong && DUOC.contains(e.getValue().getBlock()) ? Blocks.AIR.defaultBlockState() : e.getValue(), CO);
		} finally {
			DauTruong.duocDoi = false;
		}
		DauTruong.cho = null;
		DauTruong.luu();
		TimCho.het = true; // vừa gỡ thì đừng tự dựng lại; tắt rồi bật công tắc mới tìm chỗ khác
		return null;
	}

	// ---------- Tự tìm chỗ ----------
	/** Ở thế giới khác: bật công tắc mà chưa ai chỉ chỗ thì tự tìm khoảng đất trống gần chuông raid hoặc điểm hồi sinh, mỗi lượt xét một chỗ. */
	static final class TimCho {
		/** Đợi sau khi bật công tắc, để chủ server kịp tự chỉ chỗ bằng lệnh. */
		static final int DOI = 1200;
		private static final int BUOC = 40, GAN = 72, XA = 640;
		static final List<int[]> ds = new ArrayList<>();
		private static int bat, thu, doiThucThe;
		private static @Nullable CompletableFuture<?> dang;
		static boolean het;

		private TimCho() {}

		static void quen() {
			ds.clear();
			bat = thu = 0;
			dang = null;
			het = false;
		}

		static void tick(MinecraftServer s) {
			if (!DauTruong.bat()) {
				if (bat > 0 || het) quen();
				return;
			}
			if (het || DauTruong.hong) return;
			if (++bat < DOI || Raid.so.phien != null || Raid.online(s).isEmpty()) return;
			ServerLevel w = s.overworld();
			if (ds.isEmpty()) lap(tam(w));
			if (thu >= ds.size()) {
				het = true;
				DqRaid.LOG.warn("[DauTruong] khong tim duoc cho phang va trong trong {} khoi; raid van dien ra o nha. Tu chi cho: /dautruong dat <x> <z>", XA);
				return;
			}
			int[] c = ds.get(thu);
			if (dang == null) dang = xinNap(w, c[0], c[1]);
			if (!dang.isDone()) return;
			if (!duThucThe(w, c[0], c[1]) && ++doiThucThe < 100) return;
			doiThucThe = 0;
			dang = null;
			thu++;
			xet(w, c[0], c[1]);
		}

		private static BlockPos tam(ServerLevel w) {
			Chuong.ViTri c = Raid.so.chuong;
			return c != null && c.chieu().equals("minecraft:overworld") ? c.o() : w.getRespawnData().pos();
		}

		/** Các tâm thử, gần trước xa sau. */
		static void lap(BlockPos t) {
			for (int x = -XA; x <= XA; x += BUOC) for (int z = -XA; z <= XA; z += BUOC) {
				double d = Math.hypot(x, z);
				if (d >= GAN && d <= XA) ds.add(new int[] {t.getX() + x, t.getZ() + z});
			}
			ds.sort(Comparator.comparingDouble(c -> Math.hypot(c[0] - t.getX(), c[1] - t.getZ())));
		}

		/** Lọc nhanh bằng vài cột trước, còn đạt mới soát từng ô. Không ai ra lệnh nên có bất cứ dấu người nào cũng bỏ qua. true = đã bắt đầu dựng. */
		static boolean xet(ServerLevel w, int x, int z) {
			int thap = Integer.MAX_VALUE, cao = Integer.MIN_VALUE;
			for (int dx = -BanVe.R; dx <= BanVe.R; dx += 6) for (int dz = -BanVe.R; dz <= BanVe.R; dz += 6) {
				if (BanVe.vong(dx, dz) > BanVe.R) continue;
				int y = matDat(w, x + dx, z + dz);
				if (!w.getFluidState(new BlockPos(x + dx, y, z + dz)).isEmpty()) return false;
				thap = Math.min(thap, y);
				cao = Math.max(cao, y);
			}
			if (cao - thap > 10 || satNha(w, x, z) || !coNguoi(w, x, z).isEmpty()) return false;
			String loi = dung(w, x, z, List.of());
			if (loi != null) DqRaid.LOG.info("[DauTruong] bo qua mot cho: {}", loi.length() > 160 ? loi.substring(0, 160) : loi);
			return loi == null;
		}
	}

	// ---------- Lệnh ----------
	private static int noi(CommandSourceStack n, @Nullable String loi, String duoc) {
		if (loi != null) n.sendFailure(Raid.hien(loi, ChatFormatting.RED));
		else n.sendSuccess(() -> Raid.hien(duoc, ChatFormatting.GREEN), true);
		return loi == null ? 1 : 0;
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Integer> oXZ(Command<CommandSourceStack> lam, @Nullable LiteralArgumentBuilder<CommandSourceStack> sau) {
		var z = Commands.argument("z", IntegerArgument.integer()).executes(lam);
		if (sau != null) z.then(sau);
		return Commands.argument("x", IntegerArgument.integer()).then(z);
	}

	private static int lenhCho(CommandContext<CommandSourceStack> c, String viec) {
		CommandSourceStack n = c.getSource();
		ServerLevel w = n.getLevel();
		int x = IntegerArgument.getInteger(c, "x"), z = IntegerArgument.getInteger(c, "z");
		n.sendSuccess(() -> Raid.hien("Đang nạp đất quanh chỗ đó...", ChatFormatting.GRAY), false);
		xinNap(w, x, z).thenRunAsync(() -> doi.add(new Doi(w, x, z, n.getServer().getTickCount() + 200, () -> {
			String[] t = lamLenh(w, x, z, viec);
			if (t[0] != null && !viec.equals("soat")) DqRaid.LOG.warn("[DauTruong] khong dat: {}", t[0]);
			noi(n, t[0], t[1]);
		})), n.getServer());
		return 1;
	}

	/** Việc của "soat", "dat", "xacnhan" khi đất đã nạp. Trả về {lỗi hoặc null, lời báo khi được}. */
	static @Nullable String[] lamLenh(ServerLevel w, int x, int z, String viec) {
		String o = x + " " + z, chieu = w.dimension().identifier().toString();
		if (viec.equals("soat")) {
			Soat k = soat(w, x, z);
			daSoat = k.vuong.isEmpty() ? new DaSoat(chieu, x, z, k.du) : null;
			for (String d : k.du) DqRaid.LOG.info("[DauTruong] dau nguoi, du toa do: {}", d);
			DqRaid.LOG.info("[DauTruong] soat: san y {}, bac cong {}, {} o phai doi, {} duoc, dau nguoi {}, vuong {}", k.y, k.bac, k.doi, k.duoc, k.dau, k.vuong);
			if (!k.vuong.isEmpty()) return new String[] {"Vướng: " + String.join("; ", k.vuong), ""};
			String so = "mặt sàn y=" + k.y + ", đổi " + k.doi + " ô";
			String cay = k.cay.isEmpty() ? "" : "\n- " + String.join("\n- ", k.cay), cuoi = "\nTới tận nơi xem. Chắc chắn không phải nhà của ai và chịu mất hết khối trong nền thì gõ /dautruong dat " + o + " xacnhan";
			if (k.dau.isEmpty()) return new String[] {null, "Nền không có dấu người: " + so + "." + cay + cuoi};
			return new String[] {"⚠ CHƯA đặt được, nền có dấu người (" + so + "):\n- " + String.join("\n- ", k.dau) + cay + "\nĐủ mọi toạ độ nằm trong log của server, các dòng \"dau nguoi, du toa do\"." + cuoi, ""};
		}
		DaSoat d = daSoat;
		if (d == null || d.x != x || d.z != z || !d.chieu.equals(chieu)) return new String[] {"Soát chỗ này trước đã rồi mới đặt: /dautruong soat " + o, ""};
		if (!viec.equals("xacnhan")) return new String[] {"Đặt là xoá mọi khối trong nền" + (d.du.isEmpty() ? "" : ", và nền CÓ DẤU NGƯỜI") + ". Xem lại kết quả soát, chắc chắn rồi thì gõ /dautruong dat " + o + " xacnhan", ""};
		String loi = dung(w, x, z, d.du);
		if (loi != null) daSoat = null; // khác lúc soát: phải soát, xem lại từ đầu
		return new String[] {loi == null ? null : loi + ". Soát lại: /dautruong soat " + o, "Bắt đầu dựng đấu trường, mất chừng một phút."};
	}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		var goc = Commands.literal("dautruong").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> {
				String t = DauTruong.xem(c.getSource().getServer()).toString();
				c.getSource().sendSuccess(() -> Component.literal(t), false);
				return 1;
			});
		goc.then(Commands.literal("soat").then(oXZ(c -> lenhCho(c, "soat"), null)));
		goc.then(Commands.literal("dat").then(oXZ(c -> lenhCho(c, "dat"), Commands.literal("xacnhan").executes(c -> lenhCho(c, "xacnhan")))));
		goc.then(Commands.literal("go").executes(c -> noi(c.getSource(), go(c.getSource().getServer()), "Đã gỡ đấu trường, trả lại đất đá cũ.")));
		goc.then(Commands.literal("ruong").executes(c -> noi(c.getSource(), Kho.dat(c.getSource().getServer()), "Kho chiến lợi phẩm đã đủ bốn rương.")));
		goc.then(Commands.literal("mokhoa").executes(c -> {
			if (DauTruong.cho == null) return noi(c.getSource(), "Chưa có đấu trường.", "");
			DauTruong.moKhoa = true;
			DauTruong.cho.kiem = false; // sửa tay rồi thì bật lại server không được vá về bản vẽ
			DauTruong.luu();
			return noi(c.getSource(), null, "Đã mở khoá, sửa tay được. Sửa xong gõ /dautruong khoa.");
		}));
		goc.then(Commands.literal("khoa").executes(c -> {
			DauTruong.moKhoa = false;
			return noi(c.getSource(), null, "Đã khoá lại.");
		}));
		d.register(goc);
	}
}
