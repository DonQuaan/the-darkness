package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.TranCao;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * Vùng bảo vệ căn cứ (config/quantri-vungbaove.json): quái và sinh vật không phá, không đổi khối; người chơi, máy redstone, TNT của người chơi như thường.
 * Cách làm: nhớ thực thể đang tick ({@link #tac}), mọi lần đổi khối trong lúc một con quái đang tick mà rơi vào vùng thì phải qua {@link #voHai}.
 * Vụ nổ lọc riêng theo kẻ gây ra. Chỉ chạy ở luồng chính của server.
 */
public final class VungBaoVe {
	private record Vung(String chieu, int x1, int y1, int z1, int x2, int y2, int z2) {
		boolean chua(BlockPos p, int le) {
			return p.getX() >= x1 - le && p.getX() <= x2 + le && p.getY() >= y1 - le && p.getY() <= y2 + le && p.getZ() >= z1 - le && p.getZ() <= z2 + le;
		}
	}

	/** Đang bảo vệ: vùng trong tệp cấu hình đứng trước, rồi tới vùng nhà mới. */
	private static List<Vung> vung = List.of();
	private static List<Vung> goc = List.of();
	/** world/quantri/vungnha.json do mod duan ghi (cùng khung tệp cấu hình); đọc ở luồng riêng. */
	private static volatile List<Vung> nha = List.of();
	private static String dauNha = "", dauHong = "";
	/** Mod có thực thể không phải Mob vẫn phá khối (đầu lâu, sóng chấn động...). */
	private static Set<String> modPha = Set.of();
	/** Chỗ cố định ở Căn cứ cho /nha ("nha" trong tệp cấu hình); null = tệp không ghi. */
	record ChoNha(Vec3 cho, float yaw) {}

	private static ChoNha choNha;
	/** Dấu trên đạn và TNT do quái tạo ra: chủ chết rồi thì trò chơi quên mất ai bắn. */
	private static final String DAU = "dq_do_quai";
	/** Quái chịu trách nhiệm cho thực thể đang tick (null nếu không phải quái) và chính thực thể đó. */
	private static Entity dangTick, thucThe;

	private VungBaoVe() {}

	static void doc() {
		doc(FabricLoader.getInstance().getConfigDir().resolve("quantri-vungbaove.json"));
	}

	static void doc(Path file) {
		goc = List.of();
		modPha = Set.of();
		choNha = null;
		gop();
		if (!Files.exists(file)) return;
		try {
			JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
			List<Vung> v = phan(json);
			Set<String> m = new HashSet<>();
			if (json.has("modPha")) json.getAsJsonArray("modPha").forEach(e -> m.add(e.getAsString()));
			goc = v;
			modPha = Set.copyOf(m);
			gop();
			Bridge.LOG.info("[VungBaoVe] {} vung", goc.size());
			// đọc sau cùng: dòng này viết sai thì vùng bảo vệ vẫn đã có hiệu lực
			if (json.has("nha")) {
				JsonObject n = json.getAsJsonObject("nha");
				JsonArray c = n.getAsJsonArray("cho");
				choNha = new ChoNha(new Vec3(c.get(0).getAsDouble(), c.get(1).getAsDouble(), c.get(2).getAsDouble()), n.has("yaw") ? n.get("yaw").getAsFloat() : 0);
			}
		} catch (Exception e) {
			Bridge.LOG.error("[VungBaoVe] khong doc duoc {}, CAN CU KHONG DUOC BAO VE: {}", file, e.toString());
		}
	}

	static ChoNha choNha() {
		return choNha;
	}

	private static List<Vung> phan(JsonObject json) {
		List<Vung> v = new ArrayList<>();
		for (JsonElement e : json.getAsJsonArray("vung")) {
			JsonObject o = e.getAsJsonObject();
			int[] a = so(o.getAsJsonArray("tu")), b = so(o.getAsJsonArray("den"));
			v.add(new Vung(o.get("chieu").getAsString(), Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]), Math.max(a[0], b[0]), TranCao.dinhVung(Math.max(a[1], b[1])), Math.max(a[2], b[2])));
		}
		return List.copyOf(v);
	}

	static Path tepNha(MinecraftServer s) {
		return s.getWorldPath(LevelResource.ROOT).resolve("quantri/vungnha.json");
	}

	/** Đọc lại khi tệp đổi; đọc không được thì giữ bản đang có, báo một lần và lần sau thử lại (lúc mới bật thì chưa có bản nào). */
	static synchronized void docNha(Path file) {
		String dau = "?";
		try {
			if (!Files.exists(file)) {
				nha = List.of();
				dauNha = dauHong = "";
				return;
			}
			dau = Files.getLastModifiedTime(file).toMillis() + ":" + Files.size(file);
			if (dau.equals(dauNha)) return;
			nha = phan(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
			dauNha = dau; // chỉ nhớ khi đọc xong: lỗi thoáng qua thì không bỏ luôn tệp này
			dauHong = "";
			Bridge.LOG.info("[VungBaoVe] {} vung nha", nha.size());
		} catch (Exception e) {
			if (dau.equals(dauHong)) return;
			dauHong = dau;
			Bridge.LOG.error("[VungBaoVe] khong doc duoc {}, vung nha dang bao ve: {}: {}", file, nha.size(), e.toString());
		}
	}

	/** Lúc mở thế giới: đọc ngay, và để mod duan bảo đọc lại liền sau khi nó ghi tệp. */
	static void moNha(MinecraftServer s) {
		Path f = tepNha(s);
		docNha(f);
		gop();
		FabricLoader.getInstance().getObjectShare().put("dqquantri:docVungNha", (Runnable) () -> Thread.startVirtualThread(() -> docNha(f)));
	}

	/** Ghép hai nguồn; công tắc g2 tắt thì chỉ còn vùng trong tệp cấu hình. */
	static void gop() {
		List<Vung> n = CongTac.bat("g2") ? nha : List.of();
		vung = n.isEmpty() ? goc : Stream.concat(goc.stream(), n.stream()).toList();
	}

	/** Gọi mỗi giây ở luồng game; 20 giây một lần ngó tệp vùng nhà ở luồng riêng. */
	static void moiGiay(MinecraftServer s) {
		if (s.getTickCount() % 400 == 0) {
			Path f = tepNha(s);
			Thread.startVirtualThread(() -> docNha(f));
		}
		gop();
	}

	private static int[] so(JsonArray a) {
		if (a.size() != 3) throw new IllegalArgumentException("toa do phai co 3 so");
		return new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
	}

	private static boolean trong(Level w, BlockPos p, int le) {
		for (Vung v : vung) if (v.chua(p, le) && w.dimension().identifier().toString().equals(v.chieu)) return true;
		return false;
	}

	/** Các vùng của một chiều, mỗi vùng {x1, z1, x2, z2}. */
	public static List<int[]> cacVung(String chieu) {
		return vung.stream().filter(v -> v.chieu.equals(chieu)).map(v -> new int[] {v.x1, v.z1, v.x2, v.z2}).toList();
	}

	/** Cách vùng bảo vệ không quá "le" khối? */
	public static boolean gan(Level w, BlockPos p, int le) {
		return trong(w, p, le);
	}

	/** Trả về quái chịu trách nhiệm cho thực thể này, null nếu là người chơi hoặc vật vô chủ (cát rơi, xe mỏ, TNT từ máy bắn...). */
	private static Entity thuPham(Entity e) {
		if (e == null || e instanceof Player) return null;
		if (e instanceof Mob) return e;
		if (e instanceof TraceableEntity t) {
			Entity chu = t.getOwner();
			if (chu instanceof Player) return null;
			if (chu instanceof LivingEntity) return chu;
			if (e.entityTags().contains(DAU)) return e;
		}
		return modPha.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace()) ? e : null;
	}

	/** Đánh dấu đạn và TNT của quái lúc vào thế giới. */
	static void khiVaoTheGioi(Entity e) {
		if (vung.isEmpty() || !(e instanceof Projectile || e instanceof PrimedTnt)) return;
		Entity chu = ((TraceableEntity) e).getOwner();
		if (!(chu instanceof Player) && (thuPham(chu) != null || dangTick != null)) e.addTag(DAU);
	}

	/** Bắt đầu tick một thực thể; trả giá trị cũ để {@link #xong} trả lại (hành khách tick lồng trong vật chở). */
	public static Entity tac(Entity e) {
		Entity cu = thucThe;
		thucThe = e;
		dangTick = vung.isEmpty() ? null : thuPham(e);
		return cu;
	}

	public static void xong(Entity cu) {
		thucThe = cu;
		dangTick = cu == null || vung.isEmpty() ? null : thuPham(cu);
	}

	/** Chặn setBlock này? */
	public static boolean chanDat(Level w, BlockPos p, BlockState moi) {
		return dangTick != null && !w.isClientSide() && trong(w, p, 0) && !voHai(dangTick, w.getBlockState(p), moi);
	}

	/** Chặn destroyBlock (phải chặn từ đầu: khối rơi đồ trước khi setBlock). */
	public static boolean chanPha(Level w, BlockPos p) {
		return dangTick != null && !w.isClientSide() && trong(w, p, 0) && !voHai(dangTick, w.getBlockState(p), w.getFluidState(p).createLegacyBlock());
	}

	/** Enderman (và quái của modPha) giữ khối đã nhấc dù removeBlock bị chặn, nên phải thấy luật mobGriefing tắt để không nhân đôi khối. */
	public static boolean camPhaPhach() {
		Entity e = dangTick;
		return e != null && (e instanceof Enderman || modPha.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace())) && (trong(e.level(), e.blockPosition(), 48) || trong(thucThe.level(), thucThe.blockPosition(), 48));
	}

	/** Bỏ khối trong vùng khỏi vụ nổ do quái gây ra (kể cả creeper bị người chơi châm lửa). */
	public static void locNo(ServerExplosion no, List<BlockPos> khoi) {
		if (vung.isEmpty()) return;
		Entity goc = no.getDirectSourceEntity();
		Entity chu = no.getIndirectSourceEntity();
		if (dangTick == null && thuPham(goc) == null && thuPham(chu) == null && thuPham(no.getDamageSource().getEntity()) == null) return;
		khoi.removeIf(p -> trong(no.level(), p, 0));
	}

	private static boolean voHai(Entity ai, BlockState cu, BlockState moi) {
		if (cu.getBlock() instanceof FarmlandBlock && !cu.is(moi.getBlock())) return false; // giẫm nát ruộng, kể cả dân làng
		if (ai instanceof Villager) return true; // gặt, gieo, mở cửa
		if (cu.is(moi.getBlock())) { // cửa, tấm áp suất, nút, tổ ong, ong thụ phấn, cáo hái quả...
			return !giam(cu, moi, "eggs") && !(ai instanceof Rabbit && giam(cu, moi, "age"));
		}
		if (cu.getBlock() instanceof TntBlock) return true; // đã châm rồi: giữ khối lại là nhân đôi TNT; vụ nổ của quái được lọc riêng
		if (ai instanceof Sheep) return cu.is(Blocks.GRASS_BLOCK) && moi.is(Blocks.DIRT) || cu.is(net.minecraft.tags.BlockTags.EDIBLE_FOR_SHEEP) && moi.isAir();
		// Thêm vật nhỏ vào ô trống (tuyết của người tuyết, trứng rùa/ếch, tượng đồng, hoa): không hại. Lửa, chất lỏng, tơ nhện, khối đặc: không.
		return cu.isAir() && !(ai instanceof Enderman) && !(moi.getBlock() instanceof BaseFireBlock) && moi.getFluidState().isEmpty() && !moi.is(Blocks.COBWEB)
			&& !moi.isSolidRender() || cu.is(Blocks.WATER) && moi.is(Blocks.FROGSPAWN);
	}

	private static boolean giam(BlockState cu, BlockState moi, String ten) {
		for (Property<?> p : cu.getProperties()) if (p.getName().equals(ten) && cu.getValue(p) instanceof Integer truoc) return (Integer) moi.getValue(p) < truoc;
		return false;
	}
}
