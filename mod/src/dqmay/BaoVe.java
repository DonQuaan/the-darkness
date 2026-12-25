package dqmay;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Người chơi không đập được khối của máy; quái, vụ nổ của quái và đũa xây không phá khối trong hộp máy đã đặt; TNT của máy không phá gì ngoài máy. Cùng cách làm với quantri.VungBaoVe. Chỉ chạy ở luồng chính. */
public final class BaoVe {
	private static final String DAU = "dqmay_do_quai", TNT = "dqmay_tnt";
	private static Entity dangTick, thucThe;
	private static final Set<Block> MOC = Set.of(Blocks.SHROOMLIGHT, Blocks.MANGROVE_ROOTS, Blocks.VINE, Blocks.MOSS_CARPET, Blocks.PALE_MOSS_CARPET, Blocks.PALE_HANGING_MOSS,
		Blocks.CREAKING_HEART, Blocks.BEE_NEST, Blocks.COCOA, Blocks.CRIMSON_FUNGUS, Blocks.WARPED_FUNGUS, Blocks.WEEPING_VINES, Blocks.WEEPING_VINES_PLANT);

	private BaoVe() {}

	private static boolean trong(Level w, BlockPos p, int le) {
		for (So.May m : So.may.values()) if (m.chua(p, le) && w.dimension().identifier().toString().equals(m.chieu)) return true;
		return false;
	}

	/** Ô nằm trong hộp của một máy, kể cả hộp phụ. */
	public static boolean trongMay(Level w, BlockPos p) {
		return !So.may.isEmpty() && trong(w, p, 0);
	}

	/** Mẫu đã đọc: loại khối máy dùng và hình vẽ. */
	private record Ve(Set<Block> loai, Khoi khoi) {}
	private static final Map<String, Ve> VE = new HashMap<>();

	/** Người chơi (trừ chế độ sáng tạo) không đập được khối của máy; cây, nấm mọc ra và đồ họ tự đặt thì đập như thường. */
	static boolean chanNguoi(Level w, Player ai, BlockPos p, BlockState s) {
		if (ai.isCreative() || So.may.isEmpty()) return false;
		for (So.May m : So.may.values()) if (m.chua(p, 0) && w.dimension().identifier().toString().equals(m.chieu) && cuaMay(w.getServer(), m, p, s)) return true;
		return false;
	}

	private static boolean cuaMay(MinecraftServer sv, So.May m, BlockPos p, BlockState s) {
		if (m.cot != null && p.getX() == m.cot[0] && p.getZ() == m.cot[2] && (p.getY() == m.cot[1] || p.getY() == m.cot[1] + 1)
			&& BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("waystones")) return true;
		Ve v = VE.get(m.ten);
		if (v == null) try {
			Khoi k = Mau.doc(sv, m.ten).khoi();
			v = new Ve(Arrays.stream(k.o).filter(Objects::nonNull).map(BlockState::getBlock).collect(Collectors.toSet()), k);
			VE.put(m.ten, v);
		} catch (IOException e) {
			return true; // mẫu không còn trong jar: giữ cả hộp
		}
		int x = p.getX() - m.x, y = p.getY() - m.y, z = p.getZ() - m.z;
		boolean trong = x >= 0 && y >= 0 && z >= 0 && x < v.khoi.dx && y < v.khoi.dy && z < v.khoi.dz;
		BlockState t = trong ? v.khoi.o[(y * v.khoi.dz + z) * v.khoi.dx + x] : null;
		// gỗ, lá có sẵn trong bản vẽ (quầy nhà sách) là của máy; cùng loại mà ở ô khác thì là cây mọc ra
		if (mocRa(s)) return t != null && t.is(s.getBlock()) && (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES));
		if (v.loai.contains(s.getBlock())) return true; // cả khối piston đẩy sang ô khác
		// khối lạ nằm đúng ô máy vẽ khối đặc: rễ đước lấp vào bùn, nylium hoá netherrack
		return t != null && !t.isAir() && t.getFluidState().isEmpty() && !mocRa(t);
	}

	/** Thứ mọc từ mầm người chơi trồng (và chính cái mầm). Tre không tính: gốc tre là một phần của tháp. */
	private static boolean mocRa(BlockState s) {
		return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.WART_BLOCKS) || MOC.contains(s.getBlock());
	}

	private static boolean modPha(Entity e) {
		return CauHinh.modPha.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace());
	}

	/** Quái chịu trách nhiệm cho thực thể này; null nếu là người chơi hoặc vật vô chủ (TNT máy bắn, xe mỏ...). */
	private static Entity thuPham(Entity e) {
		if (e == null || e instanceof Player) return null;
		if (e instanceof Mob) return e;
		if (e instanceof TraceableEntity t) {
			Entity chu = t.getOwner();
			if (chu instanceof Player) return null;
			if (chu instanceof LivingEntity) return chu;
			if (e.entityTags().contains(DAU)) return e;
		}
		return modPha(e) ? e : null;
	}

	/** Đạn và TNT của quái: đánh dấu vì chủ chết rồi thì trò chơi quên ai bắn. TNT vô chủ hiện ra trong máy là của máy. */
	static void khiVaoTheGioi(Entity e) {
		if (So.may.isEmpty() || !(e instanceof Projectile || e instanceof PrimedTnt)) return;
		Entity chu = ((TraceableEntity) e).getOwner();
		if (!(chu instanceof Player) && (thuPham(chu) != null || dangTick != null)) e.addTag(DAU);
		else if (chu == null && e instanceof PrimedTnt && trongMay(e.level(), e.blockPosition())) e.addTag(TNT);
	}

	public static Entity tac(Entity e) {
		Entity cu = thucThe;
		thucThe = e;
		dangTick = So.may.isEmpty() ? null : thuPham(e);
		return cu;
	}

	public static void xong(Entity cu) {
		thucThe = cu;
		dangTick = cu == null || So.may.isEmpty() ? null : thuPham(cu);
	}

	public static boolean chanDat(Level w, BlockPos p, BlockState moi) {
		return dangTick != null && !w.isClientSide() && trong(w, p, 0) && !voHai(dangTick, w.getBlockState(p), moi);
	}

	public static boolean chanPha(Level w, BlockPos p) {
		return dangTick != null && !w.isClientSide() && trong(w, p, 0) && !voHai(dangTick, w.getBlockState(p), w.getFluidState(p).createLegacyBlock());
	}

	/** Enderman giữ khối đã nhấc dù removeBlock bị chặn, nên gần máy phải thấy mobGriefing tắt. */
	public static boolean camPhaPhach() {
		Entity e = dangTick;
		return e != null && (e instanceof Enderman || modPha(e)) && (trong(e.level(), e.blockPosition(), 48) || trong(thucThe.level(), thucThe.blockPosition(), 48));
	}

	public static void locNo(ServerExplosion no, List<BlockPos> khoi) {
		if (So.may.isEmpty()) return;
		Entity nguon = no.getDirectSourceEntity();
		if (nguon != null && nguon.entityTags().contains(TNT)) { // TNT của máy chỉ được phá trong máy, lỡ trôi ra ngoài cũng vậy
			khoi.removeIf(p -> !trong(no.level(), p, 0));
			return;
		}
		if (dangTick == null && thuPham(nguon) == null && thuPham(no.getIndirectSourceEntity()) == null && thuPham(no.getDamageSource().getEntity()) == null) return;
		khoi.removeIf(p -> trong(no.level(), p, 0));
	}

	private static boolean voHai(Entity ai, BlockState cu, BlockState moi) {
		if (cu.getBlock() instanceof FarmlandBlock && !cu.is(moi.getBlock())) return false;
		if (ai instanceof Villager) return true; // dân làng của máy phải gặt, gieo được
		if (cu.is(moi.getBlock())) return !giam(cu, moi, "eggs") && !(ai instanceof Rabbit && giam(cu, moi, "age"));
		if (cu.getBlock() instanceof TntBlock) return true; // đã châm rồi, giữ lại là nhân đôi TNT
		if (ai instanceof Sheep) return cu.is(Blocks.GRASS_BLOCK) && moi.is(Blocks.DIRT) || cu.is(BlockTags.EDIBLE_FOR_SHEEP) && moi.isAir();
		return cu.isAir() && !(ai instanceof Enderman) && !(moi.getBlock() instanceof BaseFireBlock) && moi.getFluidState().isEmpty() && !moi.is(Blocks.COBWEB)
			&& !moi.isSolidRender() || cu.is(Blocks.WATER) && moi.is(Blocks.FROGSPAWN);
	}

	private static boolean giam(BlockState cu, BlockState moi, String ten) {
		for (Property<?> p : cu.getProperties()) if (p.getName().equals(ten) && cu.getValue(p) instanceof Integer truoc) return (Integer) moi.getValue(p) < truoc;
		return false;
	}
}
