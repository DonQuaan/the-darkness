package dqmay;

import com.google.gson.JsonParser;
import dqchung.CongTac;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Phần thử dời máy, lồng chạy xa và các máy có "xuong". Chạy trong dqmay-tukiem, bước nào cũng nối vào hàng việc của TuKiem. */
final class TuKiemXuong {
	private static final BlockPos C = new BlockPos(1200, 200, 1000), D = new BlockPos(1200, 200, 1080), L = new BlockPos(1200, 200, 1160), M = new BlockPos(1400, 200, 1000);
	private static final int DX = 7, DY = 4, DZ = 5, LE = 4;
	private static final int CO = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
	private static final List<String> MOI = List.of("bo", "cuu", "ca-rot-vang", "sat", "ender", "phu-thuy", "canh-bien", "vuon");

	private TuKiemXuong() {}

	private static int o(int x, int y, int z) {
		return (y * DZ + z) * DX + x;
	}

	/** Máy giả có kho: sàn gạch, tường kính một phía, rương ở (2,1,1), phễu lọc ở (4,1,1), cần gạt, cột dịch chuyển. */
	static void mauGia() {
		Khoi k = new Khoi(DX, DY, DZ);
		Arrays.fill(k.o, Blocks.AIR.defaultBlockState());
		Arrays.fill(k.o, 0, DX * DZ, Blocks.STONE_BRICKS.defaultBlockState());
		for (int x = 0; x < DX; x++) for (int y = 1; y < DY; y++) k.o[o(x, y, 0)] = Blocks.GLASS.defaultBlockState();
		k.o[o(2, 1, 1)] = Blocks.CHEST.defaultBlockState();
		k.be.put(o(2, 1, 1), nbt("{id:\"minecraft:chest\"}"));
		k.o[o(4, 1, 1)] = Blocks.HOPPER.defaultBlockState().setValue(net.minecraft.world.level.block.HopperBlock.ENABLED, false);
		k.be.put(o(4, 1, 1), nbt("{id:\"minecraft:hopper\",Items:[{Slot:0b,id:\"minecraft:slime_ball\",count:41}]}"));
		k.o[o(1, 1, 2)] = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
		Mau.gia(new Mau("thu_kho", JsonParser.parseString("{\"chieu\":\"minecraft:overworld\",\"cachDung\":\"máy giả\",\"kichThuoc\":[7,4,5],\"canGat\":[1,1,2],\"choDung\":[3,1,3],\"cot\":[5,1,3],\"tenHien\":\"Kho thử\"}").getAsJsonObject(), k));
		Khoi l = new Khoi(7, 7, 7);
		Arrays.fill(l.o, Blocks.AIR.defaultBlockState());
		for (int n = 0; n < l.o.length; n++) {
			int x = n % 7, y = n / 49, z = n / 7 % 7;
			if (x == 0 || x == 6 || y == 0 || y == 6 || z == 0 || z == 6) l.o[n] = Blocks.STONE_BRICKS.defaultBlockState();
		}
		l.o[(2 * 7 + 3) * 7 + 3] = Blocks.SPAWNER.defaultBlockState();
		l.be.put((2 * 7 + 3) * 7 + 3, nbt("{id:\"minecraft:mob_spawner\",SpawnData:{entity:{id:\"minecraft:cow\"},custom_spawn_rules:{block_light_limit:[0,15],sky_light_limit:[0,15]}},Delay:5s,MinSpawnDelay:20s,MaxSpawnDelay:30s,SpawnCount:4s,MaxNearbyEntities:60s,RequiredPlayerRange:16s,SpawnRange:2s}"));
		l.o[(1 * 7 + 1) * 7 + 1] = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
		Mau.gia(new Mau("thu_long", JsonParser.parseString("{\"chieu\":\"minecraft:overworld\",\"cachDung\":\"máy giả\",\"kichThuoc\":[7,7,7],\"canGat\":[1,1,1],\"choDung\":[1,1,2],\"chayXa\":true}").getAsJsonObject(), l));
	}

	private static net.minecraft.nbt.CompoundTag nbt(String s) {
		try {
			return net.minecraft.nbt.TagParser.parseCompoundFully(s);
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(e);
		}
	}

	private static So.May o(String ten, BlockPos g) {
		return So.may.values().stream().filter(m -> m.ten.equals(ten) && m.goc().equals(g)).findFirst().orElse(null);
	}

	/** Nền thử: lớp đất dày hai khối, bên trên trống; đất nằm cả trong hộp máy để thấy máy có trả lại không. */
	private static void nen(ServerLevel w, BlockPos g) {
		for (BlockPos p : BlockPos.betweenClosed(g.offset(-LE, -LE, -LE), g.offset(DX + LE, DY + LE, DZ + LE)))
			w.setBlock(p, (p.getY() <= g.getY() + 1 ? Blocks.DIRT : Blocks.AIR).defaultBlockState(), CO);
	}

	private static Map<BlockPos, BlockState> quanh(ServerLevel w, BlockPos g) {
		Map<BlockPos, BlockState> r = new HashMap<>();
		for (BlockPos p : BlockPos.betweenClosed(g.offset(-LE, -LE, -LE), g.offset(DX + LE, DY + LE, DZ + LE))) r.put(p.immutable(), w.getBlockState(p));
		return r;
	}

	/** Bò đặt tên đứng yên trong hộp ở C. */
	private static java.util.UUID bo(ServerLevel w) {
		var con = net.minecraft.world.entity.EntityTypes.COW.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		con.setPos(C.getX() + 1.5, C.getY() + 2, C.getZ() + 3.5);
		con.setCustomName(net.minecraft.network.chat.Component.literal("Bò thử"));
		con.setNoAi(true);
		con.setNoGravity(true);
		w.addFreshEntity(con);
		return con.getUUID();
	}

	private static net.fabricmc.fabric.api.entity.FakePlayer nguoi(ServerLevel w) {
		return net.fabricmc.fabric.api.entity.FakePlayer.get(w, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("ThuMay".getBytes()), "ThuMay"));
	}

	/** Xe rương mang dấu của máy ở C, có năm món. */
	private static void xe(ServerLevel w, So.May cu, Item mon) {
		var xe = net.minecraft.world.entity.EntityTypes.CHEST_MINECART.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		xe.setPos(C.getX() + 1.5, C.getY() + 1, C.getZ() + 3.5);
		xe.setItem(0, new ItemStack(mon, 5));
		xe.addTag("dqmay." + cu.id);
		w.addFreshEntity(xe);
	}

	private static int xeCon(ServerLevel w) {
		return w.getEntitiesOfClass(net.minecraft.world.entity.vehicle.minecart.MinecartChest.class, new AABB(C).expandTowards(DX, DY, DZ).inflate(3)).size();
	}

	private static boolean bamXe(ServerLevel w, BlockPos p) {
		var xe = net.minecraft.world.entity.EntityTypes.CHEST_MINECART.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		xe.setPos(net.minecraft.world.phys.Vec3.atCenterOf(p));
		return net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(nguoi(w), w, net.minecraft.world.InteractionHand.MAIN_HAND, xe, new net.minecraft.world.phys.EntityHitResult(xe)) == net.minecraft.world.InteractionResult.FAIL;
	}

	/** Người chơi bấm chuột phải vào ô p có bị chặn không. */
	private static boolean bam(ServerLevel w, BlockPos p) {
		var n = nguoi(w);
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p), net.minecraft.core.Direction.UP, p, false);
		return net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(n, w, net.minecraft.world.InteractionHand.MAIN_HAND, hit) == net.minecraft.world.InteractionResult.FAIL;
	}

	private static Container thung(ServerLevel w, BlockPos p) {
		return w.getBlockEntity(p) instanceof Container c ? c : null;
	}

	private static int dem(ServerLevel w, BlockPos g, Item mon) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(g, g.offset(DX - 1, DY - 1, DZ - 1))) if (thung(w, p) instanceof Container c) n += c.countItem(mon);
		return n;
	}

	static void kichBan(MinecraftServer s, ServerLevel w, BiConsumer<String, Boolean> xem, Consumer<Runnable> lam, Consumer<BooleanSupplier> doi) {
		List<net.minecraft.world.level.ChunkPos> giu = new ArrayList<>();
		lam.accept(() -> {
			for (BlockPos g : List.of(C, D, C.east(60), D.east(60), L)) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
				var c = new net.minecraft.world.level.ChunkPos((g.getX() >> 4) + x, (g.getZ() >> 4) + z);
				if (w.setChunkForced(c.x(), c.z(), true)) giu.add(c);
				w.getChunk(c.x(), c.z());
			}
		});
		doi.accept(() -> giu.stream().allMatch(c -> w.areEntitiesLoaded(c.pack())));
		doiMay(s, w, xem, lam, doi);
		long1(s, w, xem, lam, doi);
		mayMoi(s, w, xem, lam, doi);
		lam.accept(() -> giu.forEach(c -> w.setChunkForced(c.x(), c.z(), false)));
	}

	private static void doiMay(MinecraftServer s, ServerLevel w, BiConsumer<String, Boolean> xem, Consumer<Runnable> lam, Consumer<BooleanSupplier> doi) {
		BlockPos toi = C.east(60), toi2 = D.east(60);
		String[] id = new String[2];
		List<Map<BlockPos, BlockState>> truoc = new ArrayList<>();
		java.util.UUID[] bo = new java.util.UUID[1];
		BlockPos van = C.offset(3, 2, 3), vang = C.offset(6, 0, 4), ruong = C.offset(5, 1, 2), da = C.offset(4, 2, 3);
		lam.accept(() -> {
			nen(w, C);
			nen(w, D);
			nen(w, toi);
			nen(w, toi2);
			// đất cũ có bò đặt tên và rương có đồ
			w.setBlock(vang, Blocks.CHEST.defaultBlockState(), CO);
			thung(w, vang).setItem(0, new ItemStack(Items.APPLE, 7));
			bo[0] = bo(w);
			xem.accept("dat may co kho", Lenh.dat(w, "thu_kho", C, true).get("ok").getAsBoolean());
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> Lenh.dat(w, "thu_kho", D, true));
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> {
			xem.accept("dat may thi bo vao ban chup", w.getEntity(bo[0]) == null);
			id[0] = o("thu_kho", C).id;
			id[1] = o("thu_kho", D).id;
			Container k = thung(w, C.offset(2, 1, 1)), p = thung(w, C.offset(4, 1, 1));
			ItemStack ten = new ItemStack(Items.DIAMOND_SWORD);
			ten.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Kiếm thử"));
			k.setItem(0, new ItemStack(Items.DIAMOND, 64));
			k.setItem(26, ten);
			p.setItem(0, new ItemStack(Items.SLIME_BALL, 50)); // 41 có sẵn trong bản vẽ, 9 đang chạy dở
			p.setItem(1, new ItemStack(Items.EMERALD, 5));
			// chủ server xây đè: ván ở khoảng trống, khối vàng thay gạch sàn, rương riêng có đồ
			w.setBlock(van, Blocks.OAK_PLANKS.defaultBlockState(), CO);
			w.setBlock(vang, Blocks.GOLD_BLOCK.defaultBlockState(), CO);
			w.setBlock(ruong, Blocks.CHEST.defaultBlockState(), CO);
			thung(w, ruong).setItem(4, new ItemStack(Items.NETHERITE_INGOT, 3));
			w.setBlock(da, Blocks.COBBLESTONE.defaultBlockState(), CO);
			w.addFreshEntity(new ItemEntity(w, C.getX() + 1.5, C.getY() + 1, C.getZ() + 3.5, new ItemStack(Items.EMERALD, 2), 0, 0, 0));
			Lenh.gat(s, id[0], true);
			// máy thứ hai bị xây đè gần hết: chỉ còn hàng gạch đầu
			for (int n = 7; n < DX * DZ; n++) w.setBlock(D.offset(n % DX, 0, n / DX), Blocks.QUARTZ_BLOCK.defaultBlockState(), CO);
			for (int x = 0; x < DX; x++) for (int y = 1; y < DY; y++) w.setBlock(D.offset(x, y, 0), Blocks.AIR.defaultBlockState(), CO);
			for (BlockPos q : List.of(D.offset(2, 1, 1), D.offset(4, 1, 1), D.offset(1, 1, 2))) w.setBlock(q, Blocks.AIR.defaultBlockState(), CO);
			// chỗ mới có rương của người chơi thì từ chối
			w.setBlock(toi.offset(1, 2, 1), Blocks.CHEST.defaultBlockState(), CO);
			thung(w, toi.offset(1, 2, 1)).setItem(0, new ItemStack(Items.DIRT));
			var r = Doi.lenh(s, id[0], toi);
			xem.accept("doi: cho moi co ruong nguoi choi thi tu choi " + r, !r.get("ok").getAsBoolean() && Doi.dang == null);
			w.setBlock(toi.offset(1, 2, 1), Blocks.AIR.defaultBlockState(), CO);
			xem.accept("doi: may khong co thi bao loi", !Doi.lenh(s, "m999", toi).get("ok").getAsBoolean());
			truoc.add(quanh(w, C));
			truoc.add(quanh(w, D));
			xem.accept("doi: nhan lenh", Doi.lenh(s, id[0], toi).get("ok").getAsBoolean());
			xem.accept("doi: dang doi thi khong nhan lenh doi khac, khong cho gat", !Doi.lenh(s, id[1], toi2).get("ok").getAsBoolean() && !Lenh.gat(s, id[1], true).get("ok").getAsBoolean());
			xem.accept("doi: sao luu biet dang doi may ma doi", id[0].equals(dangLam()));
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			So.May m = o("thu_kho", toi);
			xem.accept("doi: so tro sang cho moi " + Doi.ketQua, m != null && id[0].equals(m.tuMay) && m.daChuyen && !So.may.containsKey(id[0]) && Doi.ketQua.get("ok").getAsBoolean());
			Container k = thung(w, toi.offset(2, 1, 1)), p = thung(w, toi.offset(4, 1, 1));
			xem.accept("doi: ruong moi giu dung o va ten rieng", k.getItem(0).is(Items.DIAMOND) && k.getItem(0).getCount() == 64 && k.getItem(26).getHoverName().getString().equals("Kiếm thử"));
			xem.accept("doi: do chay do trong pheu vao ruong, pheu giu phan co san", p.getItem(0).getCount() == 41 && dem(w, toi, Items.SLIME_BALL) == 50 && dem(w, toi, Items.EMERALD) == 7);
			Entity con = w.getEntity(bo[0]);
			xem.accept("doi: thu o dat cu tro lai dung cho, giu ten " + con, con != null && con.hasCustomName() && con.blockPosition().closerThan(C.offset(1, 2, 3), 4) && Doi.ketQua.get("thuTraLai").getAsInt() == 1);
			if (con != null) con.discard();
			xem.accept("doi: ruong dat cu bi xay de thi bao cho", Doi.ketQua.has("ruongDatCuChuaTra") && Doi.ketQua.getAsJsonArray("ruongDatCuChuaTra").size() == 1 && Doi.ketQua.getAsJsonArray("ruongDatCuChuaTra").get(0).getAsString().equals(vang.toShortString()));
			xem.accept("doi: may moi nghi, cho nguoi bat", Boolean.FALSE.equals(Canh.dangBat(s, m)));
			xem.accept("doi: vat nguoi choi xay de con nguyen", w.getBlockState(van).is(Blocks.OAK_PLANKS) && w.getBlockState(vang).is(Blocks.GOLD_BLOCK) && w.getBlockState(ruong).is(Blocks.CHEST) && thung(w, ruong).countItem(Items.NETHERITE_INGOT) == 3);
			xem.accept("doi: da cuoi nguoi choi dat trong may khong lam ra da thi con nguyen", w.getBlockState(da).is(Blocks.COBBLESTONE));
			int ngoai = 0, conMay = 0;
			for (var e : truoc.get(0).entrySet()) {
				BlockPos q = e.getKey().subtract(C);
				boolean trong = q.getX() >= 0 && q.getY() >= 0 && q.getZ() >= 0 && q.getX() < DX && q.getY() < DY && q.getZ() < DZ;
				BlockState nay = w.getBlockState(e.getKey());
				if (!trong && nay != e.getValue()) ngoai++;
				if (trong && (nay.is(Blocks.STONE_BRICKS) || nay.is(Blocks.GLASS) || nay.is(Blocks.HOPPER) || nay.is(Blocks.LEVER))) conMay++;
			}
			xem.accept("doi: khong o nao ngoai hop bi doi, khong con khoi cua may: " + ngoai + ", " + conMay, ngoai == 0 && conMay == 0);
			xem.accept("doi: dat cu tra lai o xa cho xay de", w.getBlockState(C.offset(0, 0, 0)).is(Blocks.DIRT) && w.getBlockState(C.offset(0, 1, 0)).is(Blocks.DIRT));
			if (TuKiem.coWaystones()) xem.accept("doi: cot dich chuyen giu ten, o cho moi", TuKiem.coCot(s, "Kho thử") && !w.getBlockState(toi.offset(5, 1, 3)).isAir());
			var r = Doi.lenh(s, id[0], toi);
			xem.accept("doi: goi lai lenh thi khong lam gi " + r, r.get("ok").getAsBoolean() && r.get("trangThai").getAsString().equals("da-doi") && Doi.dang == null);
			Doi.lenh(s, id[1], toi2);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			int doiKhac = 0, gach = 0;
			for (var e : truoc.get(1).entrySet()) {
				BlockState nay = w.getBlockState(e.getKey());
				if (e.getValue().is(Blocks.STONE_BRICKS)) gach += nay.is(Blocks.STONE_BRICKS) ? 1 : 0;
				else if (nay != e.getValue() && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(e.getValue().getBlock()).getNamespace().equals("waystones")) doiKhac++;
			}
			xem.accept("doi may da bi xay de: chi bo khoi cua may, khong lap dat vao nha: " + doiKhac + ", " + gach + " " + Doi.ketQua, doiKhac == 0 && gach == 0 && o("thu_kho", toi2) != null);
			// sập đúng lúc ghi đĩa: máy cũ trên đĩa còn đồ, máy mới trống, tệp chuyển kho đã có
			So.May m = o("thu_kho", toi);
			xem.accept("dung lai canh sap giua chung", Lenh.dat(w, "thu_kho", C, true).get("ok").getAsBoolean() && m != null);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> {
			So.May m = o("thu_kho", toi), cu = o("thu_kho", C);
			try {
				java.nio.file.Files.copy(So.banChup("doi-" + id[0]), So.banChup("doi-" + cu.id), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			thung(w, C.offset(2, 1, 1)).setItem(0, new ItemStack(Items.DIAMOND, 63));
			thung(w, C.offset(4, 1, 1)).setItem(2, new ItemStack(Items.DIAMOND, 1)); // server vừa bật, phễu đã kịp chuyền một viên
			xe(w, cu, Items.DIAMOND);
			ItemStack ten = new ItemStack(Items.DIAMOND_SWORD);
			ten.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Kiếm thử"));
			thung(w, C.offset(2, 1, 1)).setItem(26, ten);
			thung(w, C.offset(4, 1, 1)).setItem(0, new ItemStack(Items.SLIME_BALL, 50));
			thung(w, C.offset(4, 1, 1)).setItem(1, new ItemStack(Items.EMERALD, 5));
			thung(w, toi.offset(2, 1, 1)).clearContent();
			m.tuMay = cu.id;
			m.daChuyen = false;
			Doi.tiep(s);
			xem.accept("bat lai thi tu lam tiep", Doi.dang != null);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			xem.accept("lam tiep sau khi sap: khong mat, khong nhan doi: " + dem(w, toi, Items.DIAMOND) + " " + dem(w, toi, Items.EMERALD), dem(w, toi, Items.DIAMOND) == 64 && dem(w, toi, Items.EMERALD) == 7 && o("thu_kho", C) == null && !w.getBlockState(C.offset(2, 1, 1)).is(Blocks.CHEST) && !w.getBlockState(C.offset(4, 1, 1)).is(Blocks.HOPPER) && xeCon(w) == 0);
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		doiDo(s, w, xem, lam, doi, toi);
		lam.accept(() -> Lenh.go(s, o("thu_kho", toi2).id));
		doi.accept(() -> Viec.dang == null);
	}

	/** Các cảnh lượt trước dừng giữa chừng: máy cũ ở C còn đồ, máy mới ở toi đã dựng mà chưa nhận đồ. */
	private static void doiDo(MinecraftServer s, ServerLevel w, BiConsumer<String, Boolean> xem, Consumer<Runnable> lam, Consumer<BooleanSupplier> doi, BlockPos toi) {
		BlockPos kC = C.offset(2, 1, 1), kT = toi.offset(2, 1, 1);
		java.nio.file.Path[] chan = new java.nio.file.Path[1];
		java.util.UUID[] bo = new java.util.UUID[1];
		BlockPos tao = C.offset(6, 0, 4);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kC).setItem(3, new ItemStack(Items.DIAMOND, 10));
			thung(w, kT).clearContent();
			thung(w, toi.offset(4, 1, 1)).setItem(1, ItemStack.EMPTY);
			thung(w, kT).setItem(3, new ItemStack(Items.GOLD_INGOT, 3)); // người chơi đã bỏ đồ vào máy mới
			m.tuMay = cu.id;
			m.daChuyen = false;
			chan[0] = So.banChup("doi-" + cu.id).resolveSibling("doi-" + cu.id + ".nbt.tmp");
			try {
				java.nio.file.Files.createDirectories(chan[0].resolve("x")); // thư mục nằm chắn: ghi tệp chuyển kho sẽ hỏng
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			var r = Doi.lenh(s, cu.id, toi);
			xem.accept("doi do: go lai lenh thi lam tiep, khong dung may thu ba " + r, r.get("ok").getAsBoolean() && r.get("trangThai").getAsString().equals("lam-tiep"));
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			xem.accept("doi do: khong ghi duoc tep chuyen kho thi khong mon nao doi cho " + Doi.ketQua, !Doi.ketQua.get("ok").getAsBoolean() && thung(w, kC).countItem(Items.DIAMOND) == 10 && dem(w, toi, Items.DIAMOND) == 0 && dem(w, toi, Items.GOLD_INGOT) == 3);
			try {
				java.nio.file.Files.delete(chan[0].resolve("x"));
				java.nio.file.Files.delete(chan[0]);
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			xem.accept("doi do: hai may cua luot doi do khong cho gat, khong cho go", !Lenh.gat(s, cu.id, true).get("ok").getAsBoolean() && !Lenh.gat(s, m.id, true).get("ok").getAsBoolean() && !Lenh.go(s, m.id).get("ok").getAsBoolean() && !Lenh.go(s, cu.id).get("ok").getAsBoolean() && Viec.dang == null);
			String tu = Doi.lenh(s, m.id, toi.east(60)).toString();
			xem.accept("doi do: khong cho doi tiep may moi cua luot dang do " + tu, tu.contains("go lai lenh doi cho " + cu.id) && Doi.dang == null);
			// máy mới đã chạy trước khi làm tiếp: phễu của nó đầy hơn bản vẽ (41), phễu cũ có 50
			thung(w, C.offset(4, 1, 1)).setItem(0, new ItemStack(Items.SLIME_BALL, 50));
			thung(w, toi.offset(4, 1, 1)).setItem(0, new ItemStack(Items.SLIME_BALL, 60));
			Doi.giaBuoc = "CHOT";
			Doi.giaHong = 2;
			Doi.lenh(s, cu.id, toi);
		});
		int[] lau = {0, 2};
		BooleanSupplier hetDoi = () -> {
			lau[0]++;
			w.noSave = Doi.dang != null && Doi.giaHong != lau[1]; // từ lần giả hỏng đầu tiên: game mà tự lưu chen vào thì đĩa đúng thật, bài thử hết nghĩa
			return Doi.dang == null;
		};
		doi.accept(hetDoi);
		lam.accept(() -> {
			xem.accept("doi do: do khong xuong dia thi doc lai biet ngay, chua go may cu, thu lai: " + lau[0] + " tick", Doi.giaHong == 0 && lau[0] >= 200);
			xem.accept("doi do: may moi da chay truoc thi phan doi cua pheu cu van sang du: " + dem(w, toi, Items.SLIME_BALL), dem(w, toi, Items.SLIME_BALL) == 69);
			xem.accept("doi do: do bo them vao may moi khong bi de mat " + Doi.ketQua, Doi.ketQua.get("ok").getAsBoolean() && dem(w, toi, Items.DIAMOND) == 10 && dem(w, toi, Items.GOLD_INGOT) == 3 && o("thu_kho", C) == null
				&& Doi.ketQua.get("monTruoc").getAsLong() == Doi.ketQua.get("monSau").getAsLong());
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // đĩa hỏng mãi: phải nhả ra để sao lưu chạy được, gõ lại thì không xếp đồ lần hai
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kT).clearContent();
			thung(w, kC).setItem(3, new ItemStack(Items.DIAMOND, 10));
			m.tuMay = cu.id;
			m.daChuyen = m.daXep = false;
			lau[0] = 0;
			lau[1] = Doi.giaHong = 99;
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			xem.accept("doi do: dia hong mai thi dung va bao, may cu con do " + lau[0] + " tick " + Doi.ketQua, !Doi.ketQua.get("ok").getAsBoolean() && Doi.giaHong == 94 && cu != null && w.getBlockState(C).is(Blocks.STONE_BRICKS) && dem(w, toi, Items.DIAMOND) == 10 && dangLam() == null);
			xem.accept("doi do: trong luc cho thi ca hai may khoa, ngoai hop thi khong", bam(w, kT) && bam(w, kC) && !bam(w, kC.offset(0, 20, 0)));
			xem.accept("doi do: xe cho do trong hop cung khoa, ngoai hop thi khong", bamXe(w, kC) && !bamXe(w, kC.offset(0, 20, 0)));
			lau[0] = 0;
			Doi.lenh(s, cu.id, toi); // đĩa vẫn hỏng
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			xem.accept("doi do: go lai luc dia con hong thi van bao do da sang " + Doi.ketQua, Doi.giaHong == 89 && Doi.ketQua.toString().contains("do da sang") && dem(w, toi, Items.DIAMOND) == 10);
			Doi.giaHong = 0;
			thung(w, kT).setItem(3, new ItemStack(Items.DIAMOND, 6)); // có người lấy bớt trong lúc chờ
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			xem.accept("doi do: go lai sau khi dia on thi xong, khong nhan doi: " + dem(w, toi, Items.DIAMOND) + " " + Doi.ketQua, Doi.ketQua.get("ok").getAsBoolean() && dem(w, toi, Items.DIAMOND) == 6 && o("thu_kho", C) == null);
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // chỉ vùng máy cũ không ghi được: chưa được coi là đã chuyển
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kT).clearContent();
			thung(w, C.offset(4, 1, 1)).setItem(2, new ItemStack(Items.DIAMOND, 10)); // chỉ phễu có đồ, rương trống sẵn
			m.tuMay = cu.id;
			m.daChuyen = m.daXep = false;
			lau[0] = 0;
			lau[1] = Doi.giaHong = 2;
			Doi.giaMay = cu.id;
			Doi.giaBuoc = "CHOT";
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			xem.accept("doi do: kho cu con day tren dia thi chua go may cu: " + lau[0] + " tick " + Doi.ketQua, Doi.giaHong == 0 && lau[0] >= 200 && Doi.ketQua.get("ok").getAsBoolean() && dem(w, toi, Items.DIAMOND) == 10 && o("thu_kho", C) == null);
			Doi.giaMay = null;
			nen(w, C);
			w.setBlock(tao, Blocks.CHEST.defaultBlockState(), CO);
			thung(w, tao).setItem(0, new ItemStack(Items.APPLE, 7));
			bo[0] = bo(w);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // hỏng ở lần ghi cuối: đất cũ đã trả, máy cũ còn trong sổ
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kC).clearContent();
			thung(w, C.offset(4, 1, 1)).clearContent();
			xe(w, cu, Items.DIAMOND); // bản cũ trên đĩa của xe đã chuyển đồ
			m.tuMay = cu.id;
			m.daChuyen = true;
			lau[0] = 0;
			lau[1] = Doi.giaHong = 5;
			Doi.giaBuoc = "XONG";
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			Entity con = w.getEntity(bo[0]);
			xem.accept("doi do: dat cu chua xuong dia thi chua xoa so " + lau[0] + " tick " + Doi.ketQua, Doi.giaHong == 0 && !Doi.ketQua.get("ok").getAsBoolean() && cu != null && cu.daTraDat && con != null && xeCon(w) == 0 && cu.thuTrenDia && thung(w, tao) != null && thung(w, tao).countItem(Items.APPLE) == 7);
			cu.daTraThu = false; // như server vừa bật lại
			if (con != null) con.discard();
			if (thung(w, tao) != null) thung(w, tao).clearContent();
			Doi.tiep(s);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			xem.accept("doi do: lam tiep thi khong tra ruong va thu lan hai " + Doi.ketQua, Doi.ketQua.get("ok").getAsBoolean() && w.getEntity(bo[0]) == null && thung(w, tao) != null && thung(w, tao).isEmpty() && o("thu_kho", C) == null);
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // đĩa hỏng rồi tự hồi, server bật lại trước khi gõ lệnh; trong lúc đó có đồ vào thêm máy cũ
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kT).clearContent();
			thung(w, kC).setItem(3, new ItemStack(Items.DIAMOND, 10));
			m.tuMay = cu.id;
			m.daChuyen = m.daXep = false;
			lau[0] = 0;
			lau[1] = Doi.giaHong = 5;
			Doi.giaBuoc = "CHOT";
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			xem.accept("doi do: dung o lan ghi kho " + Doi.ketQua, Doi.giaHong == 0 && !Doi.ketQua.get("ok").getAsBoolean() && thung(w, kC).isEmpty());
			Doi.giaBuoc = null;
			thung(w, kC).setItem(0, new ItemStack(Items.IRON_INGOT, 2));
			var que = new ItemEntity(w, C.getX() + 1.5, C.getY() + 1, C.getZ() + 3.5, new ItemStack(Items.STICK, 3), 0, 0, 0);
			w.addFreshEntity(que);
			bo[0] = que.getUUID();
			o("thu_kho", toi).daXep = false;
			Doi.tiep(s);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			Entity que = w.getEntity(bo[0]);
			xem.accept("doi do: bat lai thi do vao sau o may cu khong mat, do da sang khong nhan doi " + Doi.ketQua, Doi.ketQua.get("ok").getAsBoolean() && dem(w, toi, Items.DIAMOND) == 10 && thung(w, kC) != null && thung(w, kC).countItem(Items.IRON_INGOT) == 2 && que != null && o("thu_kho", C) == null);
			xem.accept("doi do: xong thi het khoa", !bam(w, kT));
			if (que != null) que.discard();
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // kho mới không đủ chỗ: phải lấy bớt ra được
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kT).clearContent();
			for (int n = 0; n < 27; n++) thung(w, kC).setItem(n, new ItemStack(Items.DIRT, 64));
			thung(w, C.offset(4, 1, 1)).setItem(2, new ItemStack(Items.DIAMOND, 10));
			m.tuMay = cu.id;
			m.daChuyen = m.daXep = false;
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			xem.accept("doi do: kho day thi khong mon nao doi cho va khong khoa " + Doi.ketQua, Doi.ketQua.toString().contains("lay bot") && !bam(w, kC) && !bam(w, kT) && dem(w, C, Items.DIAMOND) == 10 && dem(w, C, Items.DIRT) == 27 * 64 && dem(w, toi, Items.DIRT) == 0);
			thung(w, kC).clearContent();
			lau[0] = 0;
			lau[1] = Doi.giaHong = 1; // vùng máy cũ ngừng ghi từ trước lượt dời
			Doi.giaBuoc = "CHUYEN";
			Doi.giaMay = cu.id;
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			xem.accept("doi do: kho cu tren dia cu hon thi chua xep " + Doi.ketQua, Doi.giaHong == 0 && Doi.ketQua.toString().contains("chua dong vao kho") && dem(w, C, Items.DIAMOND) == 10 && dem(w, toi, Items.DIAMOND) == 0 && !bam(w, kC));
			Doi.giaMay = null;
			// có người đứng trong máy cũ, đang mở rương; xe của máy có đồ đã nằm trên đĩa
			var n = nguoi(w);
			n.setPos(C.getX() + 3.5, C.getY() + 1, C.getZ() + 3.5);
			n.containerMenu = net.minecraft.world.inventory.ChestMenu.threeRows(1, n.getInventory(), new net.minecraft.world.SimpleContainer(27));
			Doi.giaNguoi.add(n);
			xe(w, cu, Items.EMERALD);
			lau[0] = 0;
			lau[1] = Doi.giaHong = 2;
			Doi.giaBuoc = "CHOT";
			Doi.giaThucThe = true;
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			var n = nguoi(w);
			xem.accept("doi do: xe tren dia con do thi chua coi la da chuyen: " + lau[0] + " tick", Doi.giaHong == 0 && lau[0] >= 600 && dem(w, toi, Items.EMERALD) == 5 && o("thu_kho", toi).daChuyen);
			xem.accept("doi do: dong ruong dang mo truoc khi chuyen", n.containerMenu == n.inventoryMenu);
			xem.accept("doi do: co nguoi dung trong may cu thi chua go " + Doi.ketQua, Doi.ketQua.toString().contains("nguoi dung trong may cu") && w.getBlockState(C).is(Blocks.STONE_BRICKS));
			Doi.giaNguoi.clear();
			Doi.giaThucThe = false;
			Doi.giaBuoc = null;
			Doi.lenh(s, o("thu_kho", C).id, toi);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			xem.accept("doi do: nguoi di roi thi go not " + Doi.ketQua, Doi.ketQua.get("ok").getAsBoolean() && o("thu_kho", C) == null && dem(w, toi, Items.DIAMOND) == 10 && xeCon(w) == 0);
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // đồ rơi đã sang mà đĩa vẫn giữ, gõ lại lệnh lúc đĩa còn hỏng
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kT).clearContent();
			w.addFreshEntity(new ItemEntity(w, C.getX() + 1.5, C.getY() + 1, C.getZ() + 3.5, new ItemStack(Items.EMERALD, 2), 0, 0, 0));
			m.tuMay = cu.id;
			m.daChuyen = m.daXep = false;
			lau[0] = 0;
			lau[1] = Doi.giaHong = 5;
			Doi.giaBuoc = "CHOT";
			Doi.giaThucThe = true;
			Lenh.gat(s, cu.id, true);
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			xem.accept("doi do: do roi da sang ma con tren dia thi chua coi la da chuyen " + Doi.ketQua, Doi.giaHong == 0 && !Doi.ketQua.get("ok").getAsBoolean() && dem(w, toi, Items.EMERALD) == 2);
			lau[0] = 0;
			lau[1] = Doi.giaHong = 1;
			Doi.lenh(s, o("thu_kho", C).id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			xem.accept("doi do: go lai lenh van doi do roi mat tren dia: " + lau[0] + " tick", Doi.giaHong == 0 && lau[0] >= 100 && Doi.ketQua.get("ok").getAsBoolean() && dem(w, toi, Items.EMERALD) == 2 && o("thu_kho", C) == null);
			Doi.giaThucThe = false;
			Doi.giaBuoc = null;
			nen(w, C);
			bo[0] = bo(w);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // khối đất cũ xuống đĩa mà thú vừa trả thì không
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, C.offset(4, 1, 1)).clearContent();
			m.tuMay = cu.id;
			m.daChuyen = true;
			lau[0] = 0;
			lau[1] = Doi.giaHong = 5;
			Doi.giaBuoc = "XONG";
			Doi.giaThucThe = true;
			Doi.lenh(s, cu.id, toi);
		});
		doi.accept(hetDoi);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			Entity con = w.getEntity(bo[0]);
			xem.accept("doi do: thu vua tra chua xuong dia thi chua xong " + Doi.ketQua, Doi.giaHong == 0 && !Doi.ketQua.get("ok").getAsBoolean() && cu != null && cu.daTraDat && !cu.thuTrenDia && con != null);
			Doi.giaThucThe = false;
			Doi.giaBuoc = null;
			if (con != null) con.discard(); // server sập: thú chưa kịp ghi nên không còn
			if (cu != null) cu.daTraThu = false;
			Doi.tiep(s);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			Entity con = w.getEntity(bo[0]);
			xem.accept("doi do: bat lai thi tra lai thu chua kip ghi " + Doi.ketQua, Doi.ketQua.get("ok").getAsBoolean() && con != null && o("thu_kho", C) == null);
			if (con != null) con.discard();
			nen(w, C);
			Lenh.dat(w, "thu_kho", C, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // sập lúc đang dựng máy mới
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kC).setItem(3, new ItemStack(Items.DIAMOND, 12));
			m.tuMay = cu.id;
			m.daChuyen = false;
			m.trangThai = "dang-dat";
			Doi.tiep(s);
		});
		doi.accept(() -> Doi.dang == null && Viec.dang == null);
		lam.accept(() -> {
			xem.accept("doi do: sap luc dang dung thi bo ban dung do, may cu nguyen", o("thu_kho", toi) == null && o("thu_kho", C) != null && thung(w, kC).countItem(Items.DIAMOND) == 12 && !Doi.doDang(o("thu_kho", C)));
			nen(w, toi);
			Lenh.dat(w, "thu_kho", toi, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // sổ có máy mới mà thế giới không có: sập trước lần lưu đầu tiên
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kC).setItem(3, new ItemStack(Items.DIAMOND, 12));
			for (BlockPos p : BlockPos.betweenClosed(toi, toi.offset(DX - 1, DY - 1, DZ - 1))) w.setBlock(p, Blocks.AIR.defaultBlockState(), CO);
			m.tuMay = cu.id;
			m.daChuyen = false;
			Doi.tiep(s);
		});
		doi.accept(() -> Doi.dang == null && Viec.dang == null);
		lam.accept(() -> {
			So.May cu = o("thu_kho", C);
			xem.accept("doi do: may moi chua xuong dia thi giu may cu va do " + Doi.ketQua, cu != null && o("thu_kho", toi) == null && !Doi.ketQua.get("ok").getAsBoolean() && thung(w, kC).countItem(Items.DIAMOND) == 12);
			nen(w, toi);
			Lenh.dat(w, "thu_kho", toi, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> { // sập giữa lúc gỡ: nửa dưới máy cũ đã trả đất, đồ đã sang
			So.May cu = o("thu_kho", C), m = o("thu_kho", toi);
			thung(w, kC).clearContent();
			for (int n = 0; n < DX * DZ * 2; n++) {
				BlockPos p = C.offset(n % DX, n / (DX * DZ), n / DX % DZ);
				w.setBlock(p, Blocks.AIR.defaultBlockState(), CO);
				w.setBlock(p, Blocks.DIRT.defaultBlockState(), CO);
			}
			cu.conNguyen = true;
			m.tuMay = cu.id;
			m.daChuyen = true;
			Doi.tiep(s);
		});
		doi.accept(() -> Doi.dang == null);
		lam.accept(() -> {
			int ho = 0;
			for (BlockPos p : BlockPos.betweenClosed(C, C.offset(DX - 1, DY - 1, DZ - 1))) if (!w.getBlockState(p).is(p.getY() <= C.getY() + 1 ? Blocks.DIRT : Blocks.AIR)) ho++;
			xem.accept("doi do: go do dang thi go not, tra du dat cu, o sai: " + ho, ho == 0 && o("thu_kho", C) == null);
			// rương của máy như lúc chunk vừa nạp từ đĩa: đồ còn nằm trong dữ liệu chờ, chưa thành block entity
			var ch = w.getChunkAt(kT);
			var cu = thung(w, kT) instanceof net.minecraft.world.level.block.entity.BlockEntity b ? b.saveWithFullMetadata(w.registryAccess()) : null;
			Lenh.go(s, o("thu_kho", toi).id);
			ch.removeBlockEntity(kT);
			ch.setBlockEntityNbt(cu);
			boolean cho = ch.getBlockEntityNbt(kT) != null;
			for (int n = 0; n < 200 && Viec.dang != null; n++) Viec.tick(s); // gỡ trọn ngay tại đây: để qua tick thì có thứ khác hỏi tới rương và tự dọn dữ liệu chờ
			xem.accept("go may o chunk vua nap: du lieu ruong cu khong con sot o o do " + cho, cho && Viec.dang == null && !w.getBlockState(kT).is(Blocks.CHEST) && ch.getBlockEntityNbt(kT) == null);
		});
	}

	/** Máy mà bộ sao lưu của trang quản trị thấy đang làm dở. */
	private static String dangLam() {
		try {
			var m = Class.forName("quantri.TrangQt").getDeclaredMethod("mayDangLam");
			m.setAccessible(true);
			return (String) m.invoke(null);
		} catch (ReflectiveOperationException e) {
			return e.toString();
		}
	}

	private static int quai(ServerLevel w, BlockPos g, int r) {
		return w.getEntitiesOfClass(Mob.class, new AABB(g.getX(), g.getY(), g.getZ(), g.getX() + r, g.getY() + r, g.getZ() + r)).size();
	}

	private static void nghi(Consumer<BooleanSupplier> doi, int tick) {
		int[] n = {tick};
		doi.accept(() -> --n[0] < 0);
	}

	private static void long1(MinecraftServer s, ServerLevel w, BiConsumer<String, Boolean> xem, Consumer<Runnable> lam, Consumer<BooleanSupplier> doi) {
		BlockPos hoang = L.offset(20, 0, 0);
		String[] id = new String[1];
		lam.accept(() -> {
			xem.accept("cong tac moi tat san", !CongTac.bat("may.long") && !CongTac.bat("may.xuong"));
			Lenh.dat(w, "thu_long", L, true);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> {
			id[0] = o("thu_long", L).id;
			w.setBlock(hoang, Blocks.SPAWNER.defaultBlockState(), CO); // lồng hoang ngoài hộp máy, làm đối chứng
			w.getBlockEntity(hoang).loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, w.registryAccess(),
				nbt("{SpawnData:{entity:{id:\"minecraft:cow\"},custom_spawn_rules:{block_light_limit:[0,15],sky_light_limit:[0,15]}},Delay:5s,MinSpawnDelay:20s,MaxSpawnDelay:30s,SpawnCount:4s,MaxNearbyEntities:60s,RequiredPlayerRange:16s,SpawnRange:2s}")));
			Lenh.gat(s, id[0], true);
			LongQuai.giaNguoi = 1;
		});
		nghi(doi, 100);
		lam.accept(() -> {
			xem.accept("cong tac tat: khong ai gan thi long dung nhu game goc", quai(w, L, 7) == 0 && !LongQuai.dangGiu(id[0]));
			CongTac.dat("may", true);
			CongTac.dat("may.long", true);
			LongQuai.giaNguoi = 0;
		});
		nghi(doi, 60);
		lam.accept(() -> {
			xem.accept("server khong co nguoi: khong giu chunk, long khong sinh", !LongQuai.dangGiu(id[0]) && quai(w, L, 7) == 0);
			LongQuai.giaNguoi = 1;
			CauHinh.tranLong = 6;
		});
		doi.accept(() -> quai(w, L, 7) > 0);
		nghi(doi, 200);
		lam.accept(() -> {
			int n = quai(w, L, 7);
			// một lượt thả tối đa 4 con nên có thể quá trần 3
			xem.accept("co nguoi online, khong ai dung gan: long van sinh, co tran: " + n, LongQuai.dangGiu(id[0]) && n >= 6 && n <= 9);
			var bo = w.getEntitiesOfClass(Mob.class, new AABB(L).inflate(8), q -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(q.getType()).getPath().equals("cow"));
			xem.accept("quai long mang dau cua may va khong tu bien mat: " + bo.size(), !bo.isEmpty() && bo.stream().allMatch(q -> q.entityTags().contains("dqmay." + id[0]) && q.isPersistenceRequired()));
			xem.accept("long ngoai hop may khong duoc chay ke", quai(w, hoang.offset(-4, -4, -4), 9) == 0);
			Lenh.gat(s, id[0], false);
		});
		nghi(doi, 30);
		lam.accept(() -> {
			xem.accept("tat can: tha chunk", !LongQuai.dangGiu(id[0]));
			Khoi.trongHop(w, new AABB(L).inflate(8)).forEach(Entity::discard);
		});
		nghi(doi, 80);
		lam.accept(() -> {
			xem.accept("tat can: long nghi", quai(w, L, 7) == 0);
			w.setBlock(hoang, Blocks.AIR.defaultBlockState(), CO);
			CauHinh.doc();
			Lenh.go(s, id[0]);
		});
		doi.accept(() -> Viec.dang == null);
		// hai máy chung một chunk, không ai ép chunk này nạp
		BlockPos a = new BlockPos(1408, 200, 1408), b = a.east(8);
		lam.accept(() -> Lenh.dat(w, "thu_long", a, true));
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> Lenh.dat(w, "thu_long", b, true));
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> {
			Lenh.gat(s, o("thu_long", a).id, true);
			Lenh.gat(s, o("thu_long", b).id, true);
		});
		doi.accept(() -> LongQuai.dangGiu(o("thu_long", a).id) && LongQuai.dangGiu(o("thu_long", b).id));
		lam.accept(() -> Lenh.gat(s, o("thu_long", a).id, false));
		nghi(doi, 300);
		lam.accept(() -> {
			xem.accept("hai may chung chunk: tat may nay thi may kia van chay", !LongQuai.dangGiu(o("thu_long", a).id) && LongQuai.dangGiu(o("thu_long", b).id) && w.getChunkSource().hasChunk(b.getX() >> 4, b.getZ() >> 4) && quai(w, b, 7) > 0);
			Lenh.gat(s, o("thu_long", b).id, false);
		});
		nghi(doi, 300);
		lam.accept(() -> {
			xem.accept("tat ca hai thi chunk nha ra", !w.getChunkSource().hasChunk(b.getX() >> 4, b.getZ() >> 4));
			Lenh.go(s, o("thu_long", a).id);
		});
		doi.accept(() -> Viec.dang == null);
		lam.accept(() -> Lenh.go(s, o("thu_long", b).id));
		doi.accept(() -> Viec.dang == null);
	}

	/** Góc máy mới thứ i. */
	private static BlockPos cho(int i) {
		return M.offset(i % 4 * 64, 0, i / 4 * 64);
	}

	private static Map<Item, Integer> kho(ServerLevel w, So.May m) {
		Map<Item, Integer> r = new HashMap<>();
		for (BlockPos p : BlockPos.betweenClosed(m.goc(), m.goc().offset(m.dx - 1, m.dy - 1, m.dz - 1))) if (thung(w, p) instanceof Container c)
			for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) r.merge(c.getItem(i).getItem(), c.getItem(i).getCount(), Integer::sum);
		return r;
	}

	private static long soMau(Map<Item, Integer> k) {
		return k.keySet().stream().filter(v -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(v).getPath().endsWith("_wool")).count();
	}

	/** Mỗi rương chỉ được chứa đúng một loại của ngăn nó. */
	private static boolean dungNgan(ServerLevel w, So.May m) {
		for (var e : Mau.xuong(m.ten).getAsJsonArray("ngan")) {
			var n = e.getAsJsonObject();
			List<String> vat = n.getAsJsonArray("vat").asList().stream().map(v -> v.getAsString()).toList();
			for (var a : n.getAsJsonArray("o")) {
				var p = a.getAsJsonArray();
				Container c = thung(w, m.goc().offset(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()));
				if (c == null) return false;
				for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty() && !vat.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.getItem(i).getItem()).toString())) return false;
			}
		}
		return true;
	}

	private static void chin(ServerLevel w, So.May m) {
		for (BlockPos p : BlockPos.betweenClosed(m.goc(), m.goc().offset(m.dx - 1, m.dy - 1, m.dz - 1))) {
			BlockState b = w.getBlockState(p);
			if (b.getBlock() instanceof CropBlock c) w.setBlock(p, c.getStateForAge(c.getMaxAge()), Block.UPDATE_CLIENTS);
			else if (b.getBlock() instanceof NetherWartBlock) w.setBlock(p, b.setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE), Block.UPDATE_CLIENTS);
			else if ((b.is(Blocks.SUGAR_CANE) || b.is(Blocks.CACTUS)) && w.getBlockState(p.above()).isAir() && !w.getBlockState(p.below()).is(b.getBlock())) w.setBlock(p.above(), b, Block.UPDATE_CLIENTS);
			else if (b.is(Blocks.MELON_STEM) && w.getBlockState(p.north()).isAir()) w.setBlock(p.north(), Blocks.MELON.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private static void mayMoi(MinecraftServer s, ServerLevel w, BiConsumer<String, Boolean> xem, Consumer<Runnable> lam, Consumer<BooleanSupplier> doi) {
		Map<String, List<Item>> can = Map.of("bo", List.of(Items.BEEF, Items.LEATHER), "cuu", List.of(Items.MUTTON), "ca-rot-vang", List.of(Items.GOLDEN_CARROT, Items.CARROT), "sat", List.of(Items.IRON_INGOT),
			"ender", List.of(Items.ENDER_PEARL), "phu-thuy", List.of(Items.REDSTONE), "canh-bien", List.of(Items.PRISMARINE_SHARD), "vuon", List.of(Items.SUGAR_CANE, Items.WHEAT, Items.POTATO, Items.NETHER_WART, Items.MELON_SLICE, Items.CACTUS));
		for (int i = 0; i < MOI.size(); i++) {
			int n = i;
			lam.accept(() -> xem.accept("dat may " + MOI.get(n), Lenh.dat(w, MOI.get(n), cho(n), true).get("ok").getAsBoolean()));
			doi.accept(() -> Viec.dang == null);
		}
		lam.accept(() -> {
			CongTac.dat("may.xuong", true);
			LongQuai.giaNguoi = 1;
			for (int i = 0; i < MOI.size(); i++) {
				So.May m = o(MOI.get(i), cho(i));
				xem.accept("bat may " + m.ten, Lenh.gat(s, m.id, true).get("ok").getAsBoolean());
				m.bat = true;
			}
			So.May c = o("ca-rot-vang", cho(MOI.indexOf("ca-rot-vang")));
			var vang = Mau.xuong(c.ten).getAsJsonArray("ngan").get(3).getAsJsonObject().getAsJsonArray("o").get(0).getAsJsonArray();
			thung(w, c.goc().offset(vang.get(0).getAsInt(), vang.get(1).getAsInt(), vang.get(2).getAsInt())).setItem(0, new ItemStack(Items.GOLD_INGOT, 8));
		});
		nghi(doi, 60); // chunk của máy được giữ rồi mới cho cây chín
		lam.accept(() -> {
			List.of("ca-rot-vang", "vuon").forEach(t -> chin(w, o(t, cho(MOI.indexOf(t)))));
			BlockPos g = cho(0);
			w.addFreshEntity(new ItemEntity(w, g.getX() + 4.5, g.getY() + 3, g.getZ() + 3.5, new ItemStack(Items.DIAMOND_SWORD), 0, 0, 0));
		});
		// lồng ra chậm: đợi tới khi máy nào cũng có đủ món cần xem, tối đa sáu lượt (mỗi bước của TuKiem chỉ được đợi 1200 tick)
		nghi(doi, 1000);
		for (int luot = 0; luot < 5; luot++) {
			int[] con = {1000};
			doi.accept(() -> --con[0] < 0 || con[0] % 20 == 0 && MOI.stream().allMatch(t -> {
				Map<Item, Integer> k = kho(w, o(t, cho(MOI.indexOf(t))));
				return can.get(t).stream().allMatch(v -> k.getOrDefault(v, 0) > 0) && (!t.equals("cuu") || soMau(k) >= 8);
			}));
		}
		for (int i = 0; i < MOI.size(); i++) {
			int n = i;
			lam.accept(() -> {
				So.May m = o(MOI.get(n), cho(n));
				Map<Item, Integer> k = kho(w, m);
				xem.accept("may " + m.ten + " ra dung do, khong ai dung gan: " + k, can.get(m.ten).stream().allMatch(v -> k.getOrDefault(v, 0) > 0));
				xem.accept("may " + m.ten + " chia dung ngan, quai khong don: " + LongQuai.soQuai(m.id), dungNgan(w, m) && LongQuai.soQuai(m.id) <= CauHinh.tranLong + 4);
				if (m.ten.equals("cuu")) {
					long mau = soMau(k);
					xem.accept("may cuu co nhieu mau len: " + mau, mau >= 8);
				}
				if (m.ten.equals("vuon")) {
					int trong = 0;
					Khoi mau;
					try {
						mau = Mau.doc(s, m.ten).khoi();
					} catch (java.io.IOException e) {
						throw new java.io.UncheckedIOException(e);
					}
					for (int j = 0; j < mau.o.length; j++) if (mau.o[j] != null && (mau.o[j].getBlock() instanceof CropBlock || mau.o[j].is(Blocks.NETHER_WART) || mau.o[j].is(Blocks.SUGAR_CANE) || mau.o[j].is(Blocks.CACTUS)) && !w.getBlockState(mau.vi(m.goc(), j)).is(mau.o[j].getBlock())) trong++;
					xem.accept("vuon gat xong trong lai du, o trong: " + trong, trong == 0);
				}
			});
		}
		lam.accept(() -> {
			So.May m = o("bo", cho(0));
			xem.accept("do nguoi choi roi trong buong khong bi huy", w.getEntitiesOfClass(ItemEntity.class, new AABB(m.x, m.y, m.z, m.x + m.dx, m.y + m.dy, m.z + m.dz), e -> e.getItem().is(Items.DIAMOND_SWORD)).size() == 1);
			// kho đầy: phần thừa nằm lại buồng, lồng nghỉ
			for (BlockPos p : BlockPos.betweenClosed(m.goc(), m.goc().offset(m.dx - 1, m.dy - 1, m.dz - 1))) if (thung(w, p) instanceof Container c) for (int i = 0; i < c.getContainerSize(); i++) c.setItem(i, new ItemStack(Items.LEATHER, 64));
		});
		nghi(doi, 60);
		lam.accept(() -> {
			So.May m = o("bo", cho(0));
			xem.accept("kho day thi long nghi", Xuong.day(m.id) && !LongQuai.hoi(true, w, m.goc().offset(4, 3, 3)));
			CongTac.dat("may.xuong", false);
			xem.accept("tat may.xuong: long cua may moi nghi", !LongQuai.hoi(true, w, o("cuu", cho(1)).goc().offset(3, 3, 3)));
		});
		for (int i = 0; i < MOI.size(); i++) {
			int n = i;
			lam.accept(() -> Lenh.go(s, o(MOI.get(n), cho(n)).id));
			doi.accept(() -> Viec.dang == null);
		}
		lam.accept(() -> {
			LongQuai.giaNguoi = -1;
			CongTac.dat("may.long", false);
			CongTac.dat("may", false);
			xem.accept("go het may moi, khong con quai mang dau", So.may.values().stream().noneMatch(m -> MOI.contains(m.ten) && m.y == 200));
		});
	}
}
