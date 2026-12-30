package dq2nen;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SculkSpreader;
import net.minecraft.world.level.block.SculkVeinBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Hai bài trong game: /dq20-thu-nen-khoi-tam phá khối tạm bằng mọi đường mà game có, /dq20-thu-nen-da-rune đếm đá rune rơi từ con quái không được rơi gì.
 * Phép nào cũng có một lượt đối chứng trên khối thật, con quái thường: đối chứng không vỡ, không rơi thì phép chặn không nói lên điều gì.
 */
final class Thu2A {
	/** Góc bể thử lơ lửng trên trời, trong một chunk; bể kín, đáy hai lớp để nước, cát không rơi xuống đất. */
	private static final BlockPos GIUA = new BlockPos(-2600 + 8, 240, 2600 + 8);
	private static final int NUA = 5, SO_CON = 800, MOI_TICK = 100;
	/** Ba cách một con quái mang bảng đồ rỗng: bảng rỗng có sẵn, tên bảng không tồn tại, bảng trong dữ liệu để trống (game để trống bảng của người khổng lồ). */
	private static final List<String> BANG_RONG = List.of("minecraft:empty", "dq2:khong_co_bang_nay", "minecraft:entities/giant");

	private Thu2A() {}

	static void khai() {
		BaiThu2.dang("nen-khoi-tam", Thu2A::khoiTam);
		BaiThu2.dang("nen-da-rune", Thu2A::daRune);
	}

	private static void giuChunk(BaiThu2.Bai b, ServerLevel w) {
		int cx = GIUA.getX() >> 4, cz = GIUA.getZ() >> 4;
		b.lam(() -> {
			if (w.setChunkForced(cx, cz, true)) b.don(() -> w.setChunkForced(cx, cz, false));
			w.getChunk(GIUA);
		});
		b.doi("vung thu chay nhip", 400, () -> w.isPositionEntityTicking(GIUA));
	}

	private static List<ItemEntity> mon(ServerLevel w) {
		return w.getEntitiesOfClass(ItemEntity.class, new AABB(GIUA).inflate(NUA + 4));
	}

	private static void donBe(ServerLevel w, boolean dung) {
		for (BlockPos o : BlockPos.betweenClosed(GIUA.offset(-NUA, -2, -NUA), GIUA.offset(NUA, 4, NUA))) {
			boolean vo = o.getY() < GIUA.getY() || Math.abs(o.getX() - GIUA.getX()) == NUA || Math.abs(o.getZ() - GIUA.getZ()) == NUA;
			w.setBlock(o, (dung && vo ? Blocks.BARRIER : Blocks.AIR).defaultBlockState(), 2 | 16);
		}
		mon(w).forEach(Entity::discard);
		w.getEntitiesOfClass(FallingBlockEntity.class, new AABB(GIUA).inflate(NUA + 4)).forEach(Entity::discard);
	}

	private static void khoiTam(BaiThu2.Bai b) {
		ServerLevel w = b.s.overworld();
		UUID chu = UUID.randomUUID();
		giuChunk(b, w);
		b.don(() -> {
			KhoiTam.go(chu);
			donBe(w, false);
		});
		BlockPos o = GIUA;
		BlockState mang = Blocks.COBWEB.defaultBlockState(), den = Blocks.SOUL_LANTERN.defaultBlockState();
		duong(b, w, chu, "mat cho tua", 2, den, () -> w.setBlock(o.below(), Blocks.STONE.defaultBlockState(), 2), () -> w.setBlock(o.below(), Blocks.AIR.defaultBlockState(), 3));
		duong(b, w, chu, "bi pha bang Level.destroyBlock", 2, den, () -> {}, () -> w.destroyBlock(o, true));
		duong(b, w, chu, "nuoc chay toi mang nhen", 30, mang, () -> {}, () -> w.setBlock(o.east(), Blocks.WATER.defaultBlockState(), 3));
		duong(b, w, chu, "dung nham chay toi bui kho", 80, Blocks.DEAD_BUSH.defaultBlockState(), () -> w.setBlock(o.below(), Blocks.DIRT.defaultBlockState(), 2), () -> w.setBlock(o.east(), Blocks.LAVA.defaultBlockState(), 3));
		duong(b, w, chu, "pit tong dap", 10, mang, () -> {}, () -> {
			w.setBlock(o.west(), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST), 2);
			w.setBlock(o.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
		});
		duong(b, w, chu, "no sat ben", 5, den, () -> {}, () -> w.explode(null, o.getX() + 0.5, o.getY() + 1.5, o.getZ() + 0.5, 3, Level.ExplosionInteraction.BLOCK));
		duong(b, w, chu, "cat het cho do", 30, Blocks.SAND.defaultBlockState(), () -> w.setBlock(o.below(), Blocks.STONE.defaultBlockState(), 2), () -> w.setBlock(o.below(), Blocks.AIR.defaultBlockState(), 3));
		duong(b, w, chu, "bot be tong gap nuoc", 5, Blocks.CONCRETE_POWDER.white().defaultBlockState(), () -> {}, () -> w.setBlock(o.east(), Blocks.WATER.defaultBlockState(), 3));
		duong(b, w, chu, "lua thieu rom", 2, Blocks.HAY_BLOCK.defaultBlockState(), () -> {}, () -> {
			var ham = FireBlock.class.getDeclaredMethod("checkBurnOut", Level.class, BlockPos.class, int.class, RandomSource.class, int.class);
			ham.setAccessible(true);
			ham.invoke(Blocks.FIRE, w, o, 1, w.getRandom(), 0);
		});
		duong(b, w, chu, "enderman be khoi reu", 2, Blocks.MOSS_BLOCK.defaultBlockState(), () -> {}, () -> {
			Enderman e = EntityTypes.ENDERMAN.create(w, EntitySpawnReason.COMMAND);
			e.setPos(o.getX() + 1.5, o.getY(), o.getZ() + 0.5);
			var viec = e.getGoalSelector().getAvailableGoals().stream().map(x -> x.getGoal()).filter(x -> x.getClass().getSimpleName().equals("EndermanTakeBlockGoal")).findFirst().orElseThrow();
			for (int i = 0; i < 3000 && e.getCarriedBlock() == null; i++) viec.tick();
			if (e.getCarriedBlock() != null) nho = "enderman cam " + e.getCarriedBlock();
		});
		duong(b, w, chu, "tu nha do roi tu xoa", 2, den, () -> {}, () -> {
			Block.dropResources(w.getBlockState(o), w, o);
			w.removeBlock(o, false);
		});
		duong(b, w, chu, "hoi danh sach mon roi moi pha", 2, den, () -> {}, () -> {
			Block.getDrops(w.getBlockState(o), w, o, null, null, ItemStack.EMPTY).forEach(x -> Block.popResource(w, o, x));
			w.destroyBlock(o, false);
		});
		duong(b, w, chu, "sculk an khoi reu", 2, Blocks.MOSS_BLOCK.defaultBlockState(), () -> {}, () -> {
			w.setBlock(o.east(), Blocks.SCULK_VEIN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true), 2 | 16);
			var ham = SculkVeinBlock.class.getDeclaredMethod("attemptPlaceSculk", SculkSpreader.class, LevelAccessor.class, BlockPos.class, RandomSource.class);
			ham.setAccessible(true);
			ham.invoke(Blocks.SCULK_VEIN, SculkSpreader.createLevelSpreader(), w, o.east(), w.getRandom());
		});
		if (FabricLoader.getInstance().isModLoaded("mutantmonsters")) duong(b, w, chu, "mutant enderman nhac khoi", 2, Blocks.STONE_BRICKS.defaultBlockState(), () -> {}, () -> {
			var ham = Class.forName("fuzs.mutantmonsters.common.world.entity.mutant.MutantEnderman").getMethod("canBlockBeHeld", Level.class, BlockPos.class, BlockState.class, TagKey.class);
			if (!(boolean) ham.invoke(null, w, o, w.getBlockState(o), BlockTags.WITHER_IMMUNE)) return;
			nho = "nhac duoc " + w.getBlockState(o);
			w.removeBlock(o, false);
		});
		else b.lam(() -> Khoi2.LOG.info("[Thu] BO QUA nen-khoi-tam: may nay khong co Mutant Monsters"));
		bonXuong(b, w, chu);
	}

	/** Bột xương rắc lên rêu thật thì đá quanh đó thành rêu; rắc lên rêu tạm thì không ăn, không mất bột, không khối nào đổi. */
	private static void bonXuong(BaiThu2.Bai b, ServerLevel w, UUID chu) {
		for (boolean tam : new boolean[] {false, true}) b.lam(() -> {
			donBe(w, true);
			for (BlockPos x : BlockPos.betweenClosed(GIUA.offset(-3, 0, -3), GIUA.offset(3, 0, 3))) w.setBlock(x, Blocks.STONE.defaultBlockState(), 2 | 16);
			if (tam) {
				w.setBlock(GIUA, Blocks.SHORT_GRASS.defaultBlockState(), 2 | 16);
				b.kiem("bot xuong rac len reu: dat duoc khoi tam", KhoiTam.dat(w, GIUA, Blocks.MOSS_BLOCK.defaultBlockState(), 2000, chu), w.getBlockState(GIUA));
			} else w.setBlock(GIUA, Blocks.MOSS_BLOCK.defaultBlockState(), 2 | 16);
			ItemStack bot = new ItemStack(Items.BONE_MEAL, 5);
			for (int i = 0; i < 5; i++) BoneMealItem.growCrop(bot, w, GIUA);
			int reu = 0;
			for (BlockPos x : BlockPos.betweenClosed(GIUA.offset(-3, 0, -3), GIUA.offset(3, 0, 3))) if (!x.equals(GIUA) && !w.getBlockState(x).is(Blocks.STONE)) reu++;
			String thay = "da doi " + reu + " o, con " + bot.getCount() + " bot";
			if (tam) b.kiem("bot xuong rac len reu: khoi tam khong lan ra", reu == 0 && bot.getCount() == 5, thay);
			else b.kiem("bot xuong rac len reu: doi chung, reu that thi lan", reu > 0 && bot.getCount() < 5, thay);
			KhoiTam.go(chu);
			if (tam) b.kiem("bot xuong rac len reu: tra xong o ve khoi cu", w.getBlockState(GIUA).is(Blocks.SHORT_GRASS), w.getBlockState(GIUA));
		});
	}

	/** Việc phá để lại dấu ngoài thế giới (khối enderman đang cầm). */
	private static String nho = "";

	/** Phá khối thật rồi phá khối tạm bằng cùng một cách; khối tạm: không món, không thực thể rơi, trả xong thì ô về đúng khối cũ là bụi cỏ. */
	private static void duong(BaiThu2.Bai b, ServerLevel w, UUID chu, String ten, int doi, BlockState khoi, BaiThu2.Viec truoc, BaiThu2.Viec pha) {
		BlockState cu = Blocks.SHORT_GRASS.defaultBlockState();
		for (boolean tam : new boolean[] {false, true}) {
			b.lam(() -> {
				donBe(w, true);
				nho = "";
				truoc.chay();
				if (tam) {
					w.setBlock(GIUA, cu, 2 | 16);
					b.kiem(ten + ": dat duoc khoi tam", KhoiTam.dat(w, GIUA, khoi, 2000, chu), w.getBlockState(GIUA));
				} else w.setBlock(GIUA, khoi, 2 | 16);
				pha.chay();
			});
			b.nghi(doi);
			b.lam(() -> {
				BlockState nay = w.getBlockState(GIUA);
				int roi = mon(w).size(), bay = w.getEntitiesOfClass(FallingBlockEntity.class, new AABB(GIUA).inflate(NUA + 4)).size();
				String thay = nay + ", mon " + roi + ", khoi dang roi " + bay + (nho.isEmpty() ? "" : ", " + nho);
				if (!tam) {
					b.kiem(ten + ": doi chung, khoi that thi vo", nay.getBlock() != khoi.getBlock(), thay);
					return;
				}
				b.kiem(ten + ": khoi tam khong cho ai mon nao", roi == 0 && bay == 0 && nho.isEmpty(), thay);
				KhoiTam.go(chu);
				b.kiem(ten + ": tra xong o ve khoi cu", w.getBlockState(GIUA) == cu && !KhoiTam.la(w, GIUA), w.getBlockState(GIUA));
			});
		}
	}

	// ---------- đá rune ----------
	private static void daRune(BaiThu2.Bai b) {
		if (!FabricLoader.getInstance().isModLoaded("runeforged")) {
			b.lam(() -> Khoi2.LOG.info("[Thu] BO QUA nen-da-rune: may nay khong co Runeforged"));
			return;
		}
		ServerLevel w = b.s.overworld();
		giuChunk(b, w);
		b.don(() -> donBe(w, false));
		dem(b, w, "quai thuong", true, false);
		dem(b, w, "con cua long sinh quai, bang do thuong", true, false, "quantri.spawner");
		dem(b, w, "con cua long sinh quai, bang do rong", false, true, "quantri.spawner");
		dem(b, w, "linh cua boss", false, true, "dqboss.linh");
		dem(b, w, "quai trong tran 2.0", false, false, "dq2raid");
		dem(b, w, "con duoc goi bay", false, false, "dq2.goibay");
		dem(b, w, "con phan than", false, false, "dq2.con");
		dem(b, w, "con mang the khong roi", false, false, "dqboss.khongroi");
	}

	/** Hạ SO_CON xác sống rồi đếm đá. Cấp 0 rơi trung bình 1,6 viên mỗi trăm con: 800 con thường mà không viên nào thì chỉ có ba phần triệu là do rủi. */
	private static void dem(BaiThu2.Bai b, ServerLevel w, String ten, boolean phaiRoi, boolean bangRong, String... the) {
		List<ItemEntity> da = new ArrayList<>();
		Consumer<ItemEntity> xem = e -> {
			if (BuiltInRegistries.ITEM.getKey(e.getItem().getItem()).getNamespace().equals("runeforged")) da.add(e);
			e.discard();
		};
		for (int k = 0; k < SO_CON / MOI_TICK; k++) b.lam(() -> {
			if (w.getBlockState(GIUA.below()).isAir()) donBe(w, true);
			for (int i = 0; i < MOI_TICK; i++) {
				CompoundTag t = new CompoundTag();
				if (bangRong) t.putString("DeathLootTable", BANG_RONG.get(i % BANG_RONG.size()));
				Entity e = EntityType.loadEntityRecursive(EntityTypes.ZOMBIE, t, w, EntitySpawnReason.COMMAND, x -> x);
				e.setPos(GIUA.getX() + 0.5, GIUA.getY(), GIUA.getZ() + 0.5);
				w.addFreshEntity(e);
				for (String x : the) e.addTag(x); // gắn sau khi vào thế giới: gắn trước thì sổ trận tưởng là quái mồ côi
				e.kill(w);
				e.discard();
			}
			mon(w).forEach(xem);
		});
		b.lam(() -> b.kiem(ten + (phaiRoi ? ": van roi da rune" : ": khong roi vien da rune nao"), phaiRoi != da.isEmpty(), da.size() + " vien / " + SO_CON + " con"));
	}
}
