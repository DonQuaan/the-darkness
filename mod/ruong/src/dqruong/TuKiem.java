package dqruong;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.serialization.Codec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Random;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Bộ tự kiểm, chỉ trên server thử: dqruong-tukiem. Kết quả ở log, dòng [Thu]. */
final class TuKiem {
	private static final boolean BAT = List.of("thu", "local-test-token-000000").contains(Objects.toString(System.getenv("BRIDGE_TOKEN"), ""));
	/** Vùng trống trên cao, nằm giữa một chunk. */
	private static final BlockPos A = new BlockPos(2008, 240, 2008);
	private static final Deque<BooleanSupplier> viec = new ArrayDeque<>();
	private static int dat, hong, cho;
	private static boolean daNghe;

	private TuKiem() {}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		if (!daNghe) ServerTickEvents.END_SERVER_TICK.register(s -> tick());
		daNghe = true;
		d.register(Commands.literal("dqruong-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> {
				dat = hong = cho = 0;
				viec.clear();
				kichBan(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("{\"ok\":true}"), false);
				return 1;
			}));
	}

	private static void tick() {
		var v = viec.peek();
		if (v == null) return;
		try {
			if (v.getAsBoolean()) {
				viec.poll();
				cho = 0;
			} else if (++cho > 1200) throw new IllegalStateException("qua han");
		} catch (Exception e) {
			hong++;
			DqRuong.LOG.error("[Thu] HONG buoc dung giua chung", e);
			viec.poll(); // bỏ bước hỏng, vẫn chạy tiếp để dọn dẹp
			cho = 0;
		}
	}

	private static void xem(String ten, boolean dung) {
		if (dung) dat++;
		else hong++;
		DqRuong.LOG.info("[Thu] {} {}", dung ? "DAT" : "HONG", ten);
	}

	private static void lam(Runnable r) {
		viec.add(() -> {
			r.run();
			return true;
		});
	}

	private static void kichBan(MinecraftServer s) {
		ServerLevel w = s.overworld();
		var c = new ChunkPos(A.getX() >> 4, A.getZ() >> 4);
		lam(() -> {
			w.setChunkForced(c.x(), c.z(), true);
			w.getChunk(c.x(), c.z());
		});
		viec.add(() -> w.areEntitiesLoaded(c.pack()));
		lam(() -> don(w));
		lam(() -> duLieu(s, w));
		for (Bac b : Bac.values()) lam(() -> luuNap(w, b));
		pheu(w);
		for (Bac b : Bac.values()) lam(() -> comparator(w, b));
		lam(() -> chuoi(w));
		lam(() -> thungGo(w));
		lam(() -> ruongDoi(w));
		lam(() -> tuChoi(w));
		lam(() -> tuChoiThem(w));
		lam(() -> hongGiuaChung(w));
		lam(() -> moDong(w));
		lam(() -> nuoc(w));
		lam(() -> keoChuot(w));
		for (Bac b : Bac.values()) lam(() -> pha(w, b));
		for (Bac b : Bac.values()) lam(() -> chuyenNhanh(w, b));
		lam(() -> {
			don(w);
			w.setChunkForced(c.x(), c.z(), false);
			DqRuong.LOG.info("[Thu] XONG {} dat, {} hong", dat, hong);
		});
	}

	// ---------- Khung ----------
	private static void don(ServerLevel w) {
		for (BlockPos p : BlockPos.betweenClosed(A.offset(-5, -3, -5), A.offset(6, 3, 5)))
			w.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
		roi(w).forEach(ItemEntity::discard);
	}

	private static List<ItemEntity> roi(ServerLevel w) {
		return w.getEntitiesOfClass(ItemEntity.class, new AABB(A).inflate(10));
	}

	private static BaseContainerBlockEntity datKhoi(ServerLevel w, BlockPos p, BlockState s) {
		w.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		return (BaseContainerBlockEntity) w.getBlockEntity(p);
	}

	private static BlockState trangThai(Bac b) {
		return b.khoi.defaultBlockState().setValue(RuongBlock.FACING, Direction.EAST);
	}

	private static void datTen(BlockEntity be, String ten) {
		be.applyComponents(DataComponentMap.builder().set(DataComponents.CUSTOM_NAME, Component.literal(ten)).build(), DataComponentPatch.EMPTY);
	}

	private static final CustomData DAU = dau();

	/** Dữ liệu gắn kèm giả; để trong lớp riêng để chỉ đăng ký khi chạy tự kiểm. */
	private static final class Gan {
		static final AttachmentType<String> LOAI = AttachmentRegistry.createPersistent(DqRuong.ma("thu_gan"), Codec.STRING);
	}

	private static CustomData dau() {
		var t = new CompoundTag();
		t.putString("dqthu", "giu");
		return CustomData.of(t);
	}

	/** Tên "Kho cu" kèm một component phụ; phải gắn chung một lượt vì lượt sau thay lượt trước. */
	private static void danhDau(BlockEntity be) {
		// chỉ phần patch mới được khối giữ lại, phần map gốc thì không
		be.applyComponents(DataComponentMap.EMPTY, DataComponentPatch.builder().set(DataComponents.CUSTOM_NAME, Component.literal("Kho cu")).set(DataComponents.CUSTOM_DATA, DAU).build());
	}

	/** n món khác loại nhau, mỗi món có tên riêng và phù phép. */
	private static List<ItemStack> monKhac(ServerLevel w, int n) {
		var sac = w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
		List<ItemStack> ra = new ArrayList<>();
		for (Item loai : BuiltInRegistries.ITEM) {
			if (ra.size() == n) break;
			if (loai == Items.AIR) continue;
			ItemStack mon = new ItemStack(loai);
			mon.set(DataComponents.CUSTOM_NAME, Component.literal("mon " + ra.size()));
			mon.enchant(sac, 1 + ra.size() % 5);
			ra.add(mon);
		}
		return ra;
	}

	private static void bo(BaseContainerBlockEntity kho, List<ItemStack> mon) {
		for (int i = 0; i < mon.size(); i++) kho.setItem(i, mon.get(i).copy());
	}

	/** Ô 0..mong-1 đúng từng món, các ô còn lại rỗng. */
	private static boolean dungO(BaseContainerBlockEntity kho, List<ItemStack> mong) {
		for (int i = 0; i < kho.getContainerSize(); i++)
			if (!ItemStack.matches(kho.getItem(i), i < mong.size() ? mong.get(i) : ItemStack.EMPTY)) return false;
		return true;
	}

	private record Loai(ItemStack mau, int[] so) {}

	/** Gộp theo loại và components để so tổng. */
	private static List<Loai> gop(Iterable<ItemStack> mon) {
		List<Loai> ra = new ArrayList<>();
		for (ItemStack m : mon) {
			if (m.isEmpty()) continue;
			Loai co = ra.stream().filter(l -> ItemStack.isSameItemSameComponents(l.mau, m)).findFirst().orElse(null);
			if (co == null) ra.add(new Loai(m.copy(), new int[] {m.getCount()}));
			else co.so[0] += m.getCount();
		}
		return ra;
	}

	private static boolean cungTong(List<Loai> a, List<Loai> b) {
		return a.size() == b.size() && a.stream().allMatch(x -> b.stream().anyMatch(y -> ItemStack.isSameItemSameComponents(x.mau, y.mau) && x.so[0] == y.so[0]));
	}

	private static FakePlayer nguoi(ServerLevel w, String ten) {
		var p = FakePlayer.get(w, new GameProfile(UUID.nameUUIDFromBytes(ten.getBytes()), ten));
		p.setGameMode(GameType.SURVIVAL);
		p.getInventory().clearContent();
		p.containerMenu = p.inventoryMenu;
		p.snapTo(A.getX() + 0.5, A.getY() + 1, A.getZ() + 2.5);
		return p;
	}

	/** Ngồi rồi bấm vào khối ở o, qua đúng đường của gói tin bấm chuột phải. */
	private static void bam(ServerPlayer p, ServerLevel w, BlockPos o, Direction mat, ItemStack tay) {
		p.setItemInHand(InteractionHand.MAIN_HAND, tay);
		p.setShiftKeyDown(true);
		p.snapTo(o.getX() + 0.5, o.getY() + 1, o.getZ() + 2.5);
		p.gameMode.useItemOn(p, w, tay, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(o), mat, o, false));
		p.setShiftKeyDown(false);
	}

	private static int dem(ServerPlayer p, Item loai) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack m = p.getInventory().getItem(i);
			if (m.is(loai)) n += m.getCount();
		}
		return n;
	}

	// ---------- Các mục ----------
	/** JSON sai định dạng chỉ lộ ra lúc chạy: công thức, mở khoá sách, tag, chống nổ, chống lửa. */
	private static void duLieu(MinecraftServer s, ServerLevel w) {
		if (FabricLoader.getInstance().isModLoaded("dqmay")) xem("noi duoc voi mod may farm", RuongItem.May.HAM != null);
		Item[][] giua = {{Items.CHEST, Items.IRON_INGOT}, {Bac.SAT.vatPham, Items.GOLD_INGOT}, {Bac.VANG.vatPham, Items.DIAMOND}, {Bac.KIM_CUONG.vatPham, Items.OBSIDIAN}};
		for (Bac b : Bac.values()) {
			Item trong = giua[b.ordinal()][0], ngoai = giua[b.ordinal()][1];
			List<ItemStack> luoi = new ArrayList<>();
			for (int i = 0; i < 9; i++) {
				Item m = ngoai;
				if (i == 4) m = trong;
				else if (b == Bac.KIM_CUONG && i % 2 == 0) m = Items.GLASS;
				else if (b == Bac.NETHERITE && i == 1) m = Items.NETHERITE_INGOT;
				luoi.add(new ItemStack(m));
			}
			var vao = CraftingInput.of(3, 3, luoi);
			var ct = s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, vao, w);
			xem("cong thuc " + b.id, ct.isPresent() && ct.get().value().assemble(vao).is(b.vatPham));
			xem("mo cong thuc trong sach " + b.id, s.getAdvancements().get(DqRuong.ma("recipes/decorations/" + b.id)) != null);
			Identifier chung = Identifier.fromNamespaceAndPath("c", "chests");
			xem("piglin canh " + b.id, b.khoi.defaultBlockState().is(BlockTags.GUARDED_BY_PIGLINS));
			xem("tag c:chests va cup " + b.id, b.khoi.defaultBlockState().is(TagKey.create(Registries.BLOCK, chung))
				&& new ItemStack(b.vatPham).is(TagKey.create(Registries.ITEM, chung)) && b.khoi.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE));
			boolean bac4 = b == Bac.NETHERITE;
			xem("chong no, chong lua " + b.id, b.khoi.getExplosionResistance() == (bac4 ? 1200 : 6) && new ItemStack(b.vatPham).has(DataComponents.DAMAGE_RESISTANT) == bac4);
		}
	}

	private static void luuNap(ServerLevel w, Bac b) {
		don(w);
		var kho = datKhoi(w, A, trangThai(b));
		var mon = monKhac(w, b.soO());
		datTen(kho, "Kho " + b.id);
		bo(kho, mon);
		var nap = BlockEntity.loadStatic(A, kho.getBlockState(), kho.saveWithFullMetadata(w.registryAccess()), w.registryAccess());
		xem("luu roi nap lai " + b.id + " du " + b.soO() + " o", mon.size() == b.soO() && nap instanceof RuongBlockEntity r && r != kho && r.getContainerSize() == b.soO()
			&& dungO(r, mon) && ("Kho " + b.id).equals(r.getName().getString()));
		don(w);
	}

	/** Trạm x: rương được phễu đổ vào (chỉ còn trống ô cuối); trạm -x: phễu hút đồ từ ô cuối. */
	private static void pheu(ServerLevel w) {
		int[] con = {60};
		lam(() -> {
			don(w);
			for (Bac b : Bac.values()) {
				BlockPos vao = A.offset(b.ordinal() * 2 - 4, 0, -3), ra = A.offset(b.ordinal() * 2 - 4, 0, 2);
				var k = datKhoi(w, vao, trangThai(b));
				for (int i = 0; i < b.soO() - 1; i++) k.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
				datKhoi(w, vao.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN)).setItem(0, new ItemStack(Items.DIAMOND, 3));
				datKhoi(w, ra, trangThai(b)).setItem(b.soO() - 1, new ItemStack(Items.EMERALD, 3));
				datKhoi(w, ra.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
			}
		});
		viec.add(() -> --con[0] < 0);
		lam(() -> {
			for (Bac b : Bac.values()) {
				BlockPos vao = A.offset(b.ordinal() * 2 - 4, 0, -3), ra = A.offset(b.ordinal() * 2 - 4, 0, 2);
				var k = (BaseContainerBlockEntity) w.getBlockEntity(vao);
				var hut = (BaseContainerBlockEntity) w.getBlockEntity(ra.below());
				xem("pheu do vao o cuoi " + b.id, k.getItem(b.soO() - 1).is(Items.DIAMOND) && k.getItem(b.soO() - 1).getCount() == 3 && ((BaseContainerBlockEntity) w.getBlockEntity(vao.above())).isEmpty());
				xem("pheu hut tu o cuoi " + b.id, ((BaseContainerBlockEntity) w.getBlockEntity(ra)).isEmpty() && hut.getItem(0).is(Items.EMERALD) && hut.getItem(0).getCount() == 3);
			}
			don(w);
		});
	}

	private static void comparator(ServerLevel w, Bac b) {
		don(w);
		var k = datKhoi(w, A, trangThai(b));
		BlockState s = k.getBlockState();
		int rong = s.getAnalogOutputSignal(w, A, Direction.NORTH);
		k.setItem(b.soO() - 1, new ItemStack(Items.STONE));
		int mot = s.getAnalogOutputSignal(w, A, Direction.NORTH);
		for (int i = 0; i < b.soO(); i++) k.setItem(i, new ItemStack(Items.STONE, 64));
		int day = s.getAnalogOutputSignal(w, A, Direction.NORTH);
		xem("comparator " + b.id + ": " + rong + " " + mot + " " + day, s.hasAnalogOutputSignal() && rong == 0 && mot == 1 && day == 15);
		don(w);
	}

	/** Nâng tại A lên bậc b rồi kiểm mọi thứ; mong là đồ phải còn đúng ô. */
	private static void nangVaKiem(ServerLevel w, ServerPlayer p, Bac b, List<ItemStack> mong, String buoc) {
		Item cu = w.getBlockState(A).getBlock().asItem();
		p.getInventory().clearContent();
		bam(p, w, A, Direction.UP, new ItemStack(b.vatPham, 2));
		BlockState s = w.getBlockState(A);
		boolean khoi = s.is(b.khoi) && w.getBlockEntity(A) instanceof RuongBlockEntity;
		xem(buoc + ": dung khoi, dung huong", khoi && s.getValue(RuongBlock.FACING) == Direction.EAST && w.getBlockState(A.above()).isAir());
		xem(buoc + ": giu ten va do dung o", khoi && w.getBlockEntity(A) instanceof RuongBlockEntity r && "Kho cu".equals(r.getName().getString()) && dungO(r, mong));
		xem(buoc + ": giu component phu", khoi && DAU.equals(w.getBlockEntity(A).components().get(DataComponents.CUSTOM_DATA)));
		xem(buoc + ": khong roi do", roi(w).isEmpty());
		xem(buoc + ": tay con 1, tui nhan lai ruong cu", p.getMainHandItem().is(b.vatPham) && p.getMainHandItem().getCount() == 1 && dem(p, cu) == 1);
	}

	private static void chuoi(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		var goc = datKhoi(w, A, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST));
		var kho = monKhac(w, Bac.NETHERITE.soO());
		List<ItemStack> mong = new ArrayList<>(kho.subList(0, 27));
		danhDau(goc);
		bo(goc, mong);
		String truoc = "chest";
		for (Bac b : Bac.values()) {
			nangVaKiem(w, p, b, mong, truoc + " -> " + b.id);
			truoc = b.id;
			// thêm một món ở ô cuối của bậc này để bậc sau phải giữ đúng vị trí đó
			if (w.getBlockEntity(A) instanceof RuongBlockEntity r && r.getContainerSize() == b.soO()) {
				while (mong.size() < b.soO() - 1) mong.add(ItemStack.EMPTY);
				mong.add(kho.get(b.soO() - 1));
				r.setItem(b.soO() - 1, kho.get(b.soO() - 1).copy());
			}
		}
		don(w);
	}

	private static void thungGo(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		var goc = datKhoi(w, A, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.EAST));
		var mon = monKhac(w, 27);
		danhDau(goc);
		bo(goc, mon);
		nangVaKiem(w, p, Bac.SAT, mon, "barrel -> iron_chest");
		don(w);
		// sáng tạo: không tốn rương trên tay
		datKhoi(w, A, Blocks.CHEST.defaultBlockState());
		p.getInventory().clearContent();
		p.setGameMode(GameType.CREATIVE);
		bam(p, w, A, Direction.UP, new ItemStack(Bac.SAT.vatPham, 2));
		xem("che do sang tao khong ton ruong", w.getBlockState(A).is(Bac.SAT.khoi) && p.getMainHandItem().getCount() == 2);
		p.setGameMode(GameType.SURVIVAL);
		don(w);
	}

	private static void ruongDoi(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		BlockState trai = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST).setValue(ChestBlock.TYPE, ChestType.LEFT);
		BlockPos ben = A.relative(ChestBlock.getConnectedDirection(trai));
		var kt = datKhoi(w, A, trai);
		var kp = datKhoi(w, ben, trai.setValue(ChestBlock.TYPE, ChestType.RIGHT));
		var mon = monKhac(w, 54);
		var montrai = mon.subList(0, 27);
		var monphai = mon.subList(27, 54);
		danhDau(kt);
		bo(kt, montrai);
		bo(kp, monphai);
		var doi = ChestBlock.getContainer((ChestBlock) Blocks.CHEST, w.getBlockState(A), w, A, true);
		xem("doi chung: hai nua ghep thanh ruong doi", doi != null && doi.getContainerSize() == 54);
		// người khác mở rương đôi rồi thì không nâng được nửa nào
		var xemDo = nguoi(w, "DqXem");
		xemDo.containerMenu = w.getBlockState(A).getMenuProvider(w, A).createMenu(1, xemDo.getInventory(), xemDo);
		w.players().add(xemDo);
		try {
			bam(p, w, A, Direction.UP, new ItemStack(Bac.SAT.vatPham, 2));
		} finally {
			w.players().remove(xemDo);
			xemDo.containerMenu.removed(xemDo);
			xemDo.containerMenu = xemDo.inventoryMenu;
		}
		xem("ruong doi dang mo: khong nang", w.getBlockState(A).is(Blocks.CHEST) && p.getMainHandItem().getCount() == 2);
		nangVaKiem(w, p, Bac.SAT, montrai, "ruong doi, nua trai");
		BlockState s = w.getBlockState(ben);
		xem("nua kia thanh ruong don con nguyen do", s.is(Blocks.CHEST) && s.getValue(ChestBlock.TYPE) == ChestType.SINGLE
			&& w.getBlockEntity(ben) instanceof BaseContainerBlockEntity r && dungO(r, monphai));
		don(w);
	}

	private static void tuChoi(ServerLevel w) {
		var p = nguoi(w, "DqThu");
		var xemDo = nguoi(w, "DqXem");
		var mon = monKhac(w, 27);
		BlockState ruong = Blocks.CHEST.defaultBlockState();

		for (BlockState cu : new BlockState[] {ruong, trangThai(Bac.SAT)}) {
			don(w);
			var k = datKhoi(w, A, cu);
			bo(k, mon);
			String ten = cu.getBlock().getName().getString();
			xemDo.containerMenu = k.createMenu(1, xemDo.getInventory(), xemDo);
			w.players().add(xemDo);
			try {
				biTuChoi(w, p, Bac.VANG, "dang_mo", "dang mo " + ten);
			} finally {
				w.players().remove(xemDo);
				xemDo.containerMenu.removed(xemDo);
				xemDo.containerMenu = xemDo.inventoryMenu;
			}
			xem("dang mo " + ten + ": do con nguyen", dungO((BaseContainerBlockEntity) w.getBlockEntity(A), mon));
			p.getInventory().clearContent();
			bam(p, w, A, Direction.UP, new ItemStack(Bac.VANG.vatPham, 2));
			xem("doi chung: dong roi thi nang duoc " + ten, w.getBlockState(A).is(Bac.VANG.khoi));
		}

		don(w);
		var k = (RandomizableContainerBlockEntity) datKhoi(w, A, ruong);
		k.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
		biTuChoi(w, p, Bac.SAT, "chua_mo", "ruong chua sinh do");
		xem("ruong chua sinh do: con nguyen bang loot", w.getBlockEntity(A) instanceof RandomizableContainerBlockEntity r && r.getLootTable() == BuiltInLootTables.SIMPLE_DUNGEON);

		don(w);
		var khoa = datKhoi(w, A, ruong);
		CompoundTag nbt = khoa.saveWithoutMetadata(w.registryAccess());
		try {
			nbt.put("lock", TagParser.parseCompoundFully("{items:\"minecraft:tripwire_hook\"}"));
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(e);
		}
		khoa.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, w.registryAccess(), nbt));
		xem("doi chung: ruong da khoa", khoa.isLocked());
		biTuChoi(w, p, Bac.SAT, "khoa", "ruong co khoa");

		// Tom's Storage cất bộ lọc (vật phẩm thật) trong dữ liệu gắn kèm; thay khối là mất
		for (BlockState cu : new BlockState[] {ruong, Blocks.BARREL.defaultBlockState(), trangThai(Bac.SAT)}) {
			don(w);
			var co = datKhoi(w, A, cu);
			bo(co, mon);
			((AttachmentTarget) co).setAttached(Gan.LOAI, "loc");
			String ten = cu.getBlock().getName().getString();
			biTuChoi(w, p, Bac.VANG, "gan_them", ten + " co mod khac gan du lieu");
			xem(ten + " gan du lieu: do va du lieu con nguyen", w.getBlockEntity(A) == co && dungO(co, mon) && "loc".equals(((AttachmentTarget) co).getAttached(Gan.LOAI)));
			((AttachmentTarget) co).removeAttached(Gan.LOAI);
			p.getInventory().clearContent();
			bam(p, w, A, Direction.UP, new ItemStack(Bac.VANG.vatPham, 2));
			xem("doi chung: go du lieu roi thi nang duoc " + ten, w.getBlockState(A).is(Bac.VANG.khoi));
		}

		// tên đặt ở đe cho rương mới thắng tên cũ
		for (String cuTen : new String[] {null, "Kho cu"}) {
			don(w);
			var co = datKhoi(w, A, ruong);
			if (cuTen != null) datTen(co, cuTen);
			ItemStack tay = new ItemStack(Bac.SAT.vatPham, 2);
			tay.set(DataComponents.CUSTOM_NAME, Component.literal("Kho moi"));
			p.getInventory().clearContent();
			bam(p, w, A, Direction.UP, tay);
			xem("ten o de cua ruong moi duoc giu (ten cu " + cuTen + ")", w.getBlockEntity(A) instanceof RuongBlockEntity r && "Kho moi".equals(r.getName().getString()));
		}

		// cùng bậc, hạ bậc, rương bẫy: đặt khối bình thường như vanilla, khối bị bấm giữ nguyên
		Object[][] thu = {{trangThai(Bac.VANG), Bac.SAT}, {trangThai(Bac.VANG), Bac.VANG}, {Blocks.TRAPPED_CHEST.defaultBlockState(), Bac.SAT}};
		for (Object[] t : thu) {
			don(w);
			BlockState cu = (BlockState) t[0];
			Bac b = (Bac) t[1];
			bo(datKhoi(w, A, cu), mon);
			p.getInventory().clearContent();
			bam(p, w, A, Direction.UP, new ItemStack(b.vatPham, 2));
			xem("khong thay " + cu.getBlock().getName().getString() + " bang " + b.id + ", dat len tren", w.getBlockState(A).is(cu.getBlock()) && w.getBlockState(A.above()).is(b.khoi)
				&& dungO((BaseContainerBlockEntity) w.getBlockEntity(A), mon) && p.getMainHandItem().getCount() == 1);
		}
		don(w);
	}

	/** Ô của máy farm, người không được phép sửa, ngoài biên thế giới. */
	private static void tuChoiThem(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		var mon = monKhac(w, 27);
		bo(datKhoi(w, A, Blocks.CHEST.defaultBlockState()), mon);
		var that = RuongItem.oMay;
		RuongItem.oMay = (l, q) -> q.equals(A);
		try {
			biTuChoi(w, p, Bac.SAT, "may", "o cua may (vi tu thu)");
		} finally {
			RuongItem.oMay = that;
		}
		if (FabricLoader.getInstance().isModLoaded("dqmay")) voiMayTam(w, p);

		p.setGameMode(GameType.ADVENTURE);
		biTuChoi(w, p, Bac.SAT, "khong_duoc", "che do phieu luu");
		p.setGameMode(GameType.SURVIVAL);

		var bien = w.getWorldBorder();
		double x = bien.getCenterX(), z = bien.getCenterZ(), co = bien.getSize();
		try {
			bien.setCenter(A.getX() + 1000, A.getZ());
			bien.setSize(10);
			biTuChoi(w, p, Bac.SAT, "khong_duoc", "ngoai bien the gioi");
		} finally {
			bien.setCenter(x, z);
			bien.setSize(co);
		}
		xem("tu choi roi: do con nguyen", dungO((BaseContainerBlockEntity) w.getBlockEntity(A), mon));
		don(w);
	}

	/** Gọi thật sang mod máy: ghi một máy 1x1x1 vào sổ trong bộ nhớ rồi gỡ ngay, không lưu sổ. */
	@SuppressWarnings("unchecked")
	private static void voiMayTam(ServerLevel w, ServerPlayer p) {
		try {
			var so = Class.forName("dqmay.So").getDeclaredField("may");
			so.setAccessible(true);
			var may = (Map<String, Object>) so.get(null);
			Class<?> lop = Class.forName("dqmay.So$May");
			var tao = lop.getDeclaredConstructor();
			tao.setAccessible(true);
			Object m = tao.newInstance();
			Object[][] giaTri = {{"id", "dqruong-thu"}, {"ten", "thu"}, {"chieu", w.dimension().identifier().toString()}, {"trangThai", "thu"},
				{"x", A.getX()}, {"y", A.getY()}, {"z", A.getZ()}, {"dx", 1}, {"dy", 1}, {"dz", 1}};
			for (Object[] g : giaTri) {
				var f = lop.getDeclaredField((String) g[0]);
				f.setAccessible(true);
				f.set(m, g[1]);
			}
			may.put("dqruong-thu", m);
			try {
				biTuChoi(w, p, Bac.SAT, "may", "o cua may (mod may that)");
			} finally {
				may.remove("dqruong-thu");
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Thay khối thất bại giữa chừng: đồ về lại kho cũ, không tốn rương, không nhận gì. */
	private static void hongGiuaChung(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		var goc = datKhoi(w, A, Blocks.CHEST.defaultBlockState());
		var mon = monKhac(w, 27);
		danhDau(goc);
		bo(goc, mon);
		RuongItem.gaHongThay = true;
		try {
			bam(p, w, A, Direction.UP, new ItemStack(Bac.SAT.vatPham, 2));
		} finally {
			RuongItem.gaHongThay = false;
		}
		xem("thay khoi that bai: kho cu con nguyen", w.getBlockState(A).is(Blocks.CHEST) && w.getBlockEntity(A) instanceof BaseContainerBlockEntity r
			&& dungO(r, mon) && "Kho cu".equals(r.getName().getString()) && roi(w).isEmpty());
		xem("thay khoi that bai: khong ton ruong, khong nhan ruong cu", p.getMainHandItem().getCount() == 2 && dem(p, Items.CHEST) == 0);
		don(w);
	}

	/** Bấm tay không mở màn hình, bộ đếm người mở, stillValid. */
	private static void moDong(ServerLevel w) {
		for (Bac b : Bac.values()) {
			don(w);
			MenuProvider[] nhan = new MenuProvider[1];
			// FakePlayer bỏ qua openMenu nên phải ghi lại rồi tự tạo menu
			var p = new FakePlayer(w, new GameProfile(UUID.nameUUIDFromBytes("DqMo".getBytes()), "DqMo")) {
				@Override
				public OptionalInt openMenu(MenuProvider m) {
					nhan[0] = m;
					containerMenu = m.createMenu(1, getInventory(), this);
					return OptionalInt.of(1);
				}
			};
			p.setGameMode(GameType.SURVIVAL);
			p.snapTo(A.getX() + 0.5, A.getY() + 1, A.getZ() + 2.5);
			var be = (RuongBlockEntity) datKhoi(w, A, trangThai(b));
			BlockState s = be.getBlockState();
			p.gameMode.useItemOn(p, w, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(A), Direction.UP, A, false));
			xem("tay khong mo dung ruong " + b.id, nhan[0] == be && nhan[0] instanceof ExtendedMenuProvider<?> && p.containerMenu instanceof RuongMenu m && m.ruong == be && m.bac == b);
			if (!(p.containerMenu instanceof RuongMenu menu)) continue;
			xem("dem nguoi mo " + b.id + ": mo la 1, nhan dung kho cua minh", be.dem.getOpenerCount() == 1 && be.dem.isOwnContainer(p));
			menu.removed(p);
			p.containerMenu = p.inventoryMenu;
			xem("dem nguoi mo " + b.id + ": dong ve 0", be.dem.getOpenerCount() == 0 && !be.dem.isOwnContainer(p));
			// người giả không nằm trong thế giới, nên lượt kiểm lại của khối phải đưa bộ đếm về 0
			var mo = be.createMenu(2, p.getInventory(), p);
			int truoc = be.dem.getOpenerCount();
			s.tick(w, A, w.getRandom());
			xem("khoi kiem lai nguoi mo " + b.id, truoc == 1 && be.dem.getOpenerCount() == 0);
			xem("stillValid " + b.id + ": dung gan", mo.stillValid(p));
			p.snapTo(A.getX() + 30.5, A.getY() + 1, A.getZ() + 0.5);
			xem("stillValid " + b.id + ": di xa thi het", !mo.stillValid(p));
			p.snapTo(A.getX() + 0.5, A.getY() + 1, A.getZ() + 2.5);
			don(w);
			xem("stillValid " + b.id + ": mat khoi thi het", !mo.stillValid(p));
		}
	}

	private static boolean ngamNuoc(ServerLevel w, Bac b) {
		BlockState s = w.getBlockState(A);
		return s.is(b.khoi) && s.getValue(RuongBlock.WATERLOGGED) && s.getFluidState().getType() == Fluids.WATER;
	}

	private static void nuoc(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		datKhoi(w, A, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.WATERLOGGED, true));
		bam(p, w, A, Direction.UP, new ItemStack(Bac.SAT.vatPham, 2));
		xem("nang ruong ngam nuoc: giu nuoc", ngamNuoc(w, Bac.SAT));
		bam(p, w, A, Direction.UP, new ItemStack(Bac.VANG.vatPham, 2));
		xem("nang tiep bac sau: van giu nuoc", ngamNuoc(w, Bac.VANG));
		don(w);
		w.setBlock(A.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		w.setBlock(A, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		bam(p, w, A.below(), Direction.UP, new ItemStack(Bac.SAT.vatPham, 2));
		xem("dat ruong vao nuoc: ngam nuoc", ngamNuoc(w, Bac.SAT));
		don(w);
	}

	/** Kéo chuột giữa (sáng tạo) qua mọi ô: dừng đúng ở giới hạn gói tin, lượt sau đếm lại từ đầu. */
	private static void keoChuot(ServerLevel w) {
		don(w);
		var p = nguoi(w, "DqThu");
		p.setGameMode(GameType.CREATIVE);
		var k = datKhoi(w, A, trangThai(Bac.NETHERITE));
		AbstractContainerMenu m = k.createMenu(1, p.getInventory(), p);
		p.containerMenu = m; // Carpet trên máy thử bỏ mọi cú bấm vào menu mà người chơi không mở
		for (int luot = 1; luot <= 2; luot++) {
			for (Slot o : m.slots) o.set(ItemStack.EMPTY);
			m.setCarried(new ItemStack(Items.STONE));
			m.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 2), ContainerInput.QUICK_CRAFT, p);
			for (int i = 0; i < m.slots.size(); i++) m.clicked(i, AbstractContainerMenu.getQuickcraftMask(1, 2), ContainerInput.QUICK_CRAFT, p);
			m.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 2), ContainerInput.QUICK_CRAFT, p);
			long day = m.slots.stream().filter(Slot::hasItem).count();
			xem("keo qua " + m.slots.size() + " o netherite, luot " + luot + ": " + day + " o", m.slots.size() > RuongMenu.KEO_TOI_DA && day == RuongMenu.KEO_TOI_DA);
		}
		m.setCarried(ItemStack.EMPTY);
		m.removed(p);
		p.containerMenu = p.inventoryMenu;
		p.getInventory().clearContent();
		p.setGameMode(GameType.SURVIVAL);
		don(w);
	}

	/** Đúng lý do từ chối, khối không đổi, tay không mất rương, túi không nhận gì. */
	private static void biTuChoi(ServerLevel w, ServerPlayer p, Bac b, String lyDo, String ten) {
		BlockState cu = w.getBlockState(A);
		p.getInventory().clearContent();
		ItemStack tay = new ItemStack(b.vatPham, 2);
		p.setItemInHand(InteractionHand.MAIN_HAND, tay);
		String loi = RuongItem.tuChoi(w, p, (BaseContainerBlockEntity) w.getBlockEntity(A), Direction.UP, tay);
		bam(p, w, A, Direction.UP, tay);
		xem(ten + ": tu choi (" + loi + "), khong ton gi", lyDo.equals(loi) && w.getBlockState(A) == cu && w.getBlockState(A.above()).isAir()
			&& p.getMainHandItem().getCount() == 2 && dem(p, cu.getBlock().asItem()) == 0 && roi(w).isEmpty());
	}

	private static void pha(ServerLevel w, Bac b) {
		don(w);
		var p = nguoi(w, "DqThu");
		var k = datKhoi(w, A, trangThai(b));
		var mon = monKhac(w, b.soO());
		datTen(k, "Kho cu");
		bo(k, mon);
		p.gameMode.destroyBlock(A);
		List<ItemStack> roiRa = new ArrayList<>(), khoi = new ArrayList<>();
		for (ItemEntity e : roi(w)) (e.getItem().is(b.vatPham) ? khoi : roiRa).add(e.getItem());
		xem("pha " + b.id + ": roi du do", w.getBlockState(A).isAir() && cungTong(gop(mon), gop(roiRa)));
		xem("pha " + b.id + ": roi chinh no, giu ten", khoi.size() == 1 && khoi.get(0).getCount() == 1
			&& khoi.get(0).get(DataComponents.CUSTOM_NAME) instanceof Component t && "Kho cu".equals(t.getString()));
		don(w);
	}

	private static void chuyenNhanh(ServerLevel w, Bac b) {
		don(w);
		var p = nguoi(w, "DqThu");
		var k = datKhoi(w, A, trangThai(b));
		Random ngauNhien = new Random(20261224L + b.ordinal());
		Item[] loai = {Items.STONE, Items.DIRT, Items.ENDER_PEARL, Items.IRON_SWORD};
		for (int i = 0; i < k.getContainerSize(); i++) if (ngauNhien.nextInt(3) > 0) k.setItem(i, motMon(ngauNhien, loai));
		for (int i = 0; i < 36; i++) if (ngauNhien.nextBoolean()) p.getInventory().setItem(i, motMon(ngauNhien, loai));
		AbstractContainerMenu m = k.createMenu(1, p.getInventory(), p);
		var truoc = gop(m.slots.stream().map(Slot::getItem).toList());
		int chuyen = 0, lech = -1;
		boolean lap = false, nhamPhia = false;
		for (int lan = 0; lan < 200 && lech < 0; lan++) {
			int i = ngauNhien.nextInt(m.slots.size());
			ItemStack r = m.quickMoveStack(p, i);
			if (!r.isEmpty()) {
				chuyen++;
				// phần còn lại chỉ được nằm ở ô cũ khi phía kia hết chỗ cho loại đó
				ItemStack con = m.slots.get(i).getItem();
				int tu = i < b.soO() ? b.soO() : 0, den = i < b.soO() ? m.slots.size() : b.soO();
				for (int j = tu; !con.isEmpty() && j < den; j++) {
					ItemStack o = m.slots.get(j).getItem();
					if (o.isEmpty() || ItemStack.isSameItemSameComponents(o, con) && o.getCount() < o.getMaxStackSize()) nhamPhia = true;
				}
			}
			// vòng lặp của game khi giữ Shift bấm
			int vong = 0;
			while (!r.isEmpty() && ItemStack.isSameItem(m.slots.get(i).getItem(), r) && vong < 100) {
				r = m.quickMoveStack(p, i);
				vong++;
			}
			lap |= vong >= 100;
			if (!cungTong(truoc, gop(m.slots.stream().map(Slot::getItem).toList()))) lech = lan;
		}
		xem("quickMoveStack " + b.id + ": " + chuyen + " lan chuyen, tong giu nguyen (lech o lan " + lech + ")", m.slots.size() == b.soO() + 36 && chuyen > 40 && lech < 0);
		xem("quickMoveStack " + b.id + ": sang dung phia kia, khong lap vo han", !nhamPhia && !lap);
		m.removed(p);
		p.getInventory().clearContent();
		don(w);
	}

	private static ItemStack motMon(Random r, Item[] loai) {
		Item i = loai[r.nextInt(loai.length)];
		return new ItemStack(i, 1 + r.nextInt(new ItemStack(i).getMaxStackSize()));
	}
}
