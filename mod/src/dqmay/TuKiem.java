package dqmay;

import com.mojang.brigadier.CommandDispatcher;
import dqchung.CongTac;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Bộ tự kiểm, chỉ trên server thử: dqmay-tukiem, khởi động lại rồi dqmay-tukiem sau. Kết quả ở log, dòng [Thu]. */
final class TuKiem {
	private static final boolean BAT = List.of("thu", "local-test-token-000000").contains(Objects.toString(System.getenv("BRIDGE_TOKEN"), ""));
	private static final BlockPos A = new BlockPos(1000, 200, 1000), B = new BlockPos(1008, 200, 1000);
	private static final int DX = 16, DY = 8, DZ = 8;
	private static final Deque<BooleanSupplier> viec = new ArrayDeque<>();
	private static int dat, hong, cho;
	private static Khoi truoc;

	private TuKiem() {}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		mauGia();
		TuKiemXuong.mauGia();
		ServerTickEvents.END_SERVER_TICK.register(TuKiem::tick);
		d.register(Commands.literal("dqmay-tukiem").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.executes(c -> {
				dat = hong = cho = 0;
				viec.clear();
				kichBan(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("{\"ok\":true}"), false);
				return 1;
			})
			.then(Commands.literal("sau").executes(c -> {
				dat = hong = cho = 0;
				viec.clear();
				sauKhoiDong(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("{\"ok\":true}"), false);
				return 1;
			})));
	}

	/** Hai máy giả: sàn gạch, cần gạt, đèn; máy to thêm rương 12 ngọc, dân làng và cột dịch chuyển. */
	private static void mauGia() {
		String chung = "\"chieu\":\"minecraft:overworld\",\"cachDung\":\"máy giả để tự kiểm\",\"choDung\":[0,1,0],";
		for (boolean to : new boolean[] {true, false}) {
			Khoi k = to ? new Khoi(5, 3, 5) : new Khoi(3, 2, 3);
			Arrays.fill(k.o, Blocks.AIR.defaultBlockState());
			Arrays.fill(k.o, 0, k.dx * k.dz, Blocks.STONE_BRICKS.defaultBlockState());
			k.o[0] = Blocks.STRIPPED_OAK_LOG.defaultBlockState(); // gỗ vẽ sẵn, như quầy nhà sách
			int gat = (k.dz + (to ? 1 : 0)) * k.dx + (to ? 1 : 0); // cần gạt ở (1,1,1) hoặc (0,1,0), đèn cách nó một ô dây hay sát bên
			k.o[gat] = Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
			if (to) {
				k.o[gat + 1] = Blocks.REDSTONE_WIRE.defaultBlockState();
				k.o[(k.dz + 3) * k.dx + 4] = Blocks.CHEST.defaultBlockState();
				k.be.put((k.dz + 3) * k.dx + 4, nbt("{id:\"minecraft:chest\",Items:[{Slot:0b,id:\"minecraft:emerald\",count:12}]}"));
				k.thucThe.add(nbt("{pos:[1.5d,1.0d,3.5d],blockPos:[1,1,3],nbt:{id:\"minecraft:villager\",NoAI:1b,PersistenceRequired:1b}}"));
			}
			k.o[gat + (to ? 2 : 1)] = Blocks.REDSTONE_LAMP.defaultBlockState();
			String tt = to ? "\"kichThuoc\":[5,3,5],\"canGat\":[1,1,1],\"cot\":[2,1,4],\"lenhSauDan\":[\"setblock ~4 ~1 ~ minecraft:gold_block\"],\"msptThem\":5" : "\"kichThuoc\":[3,2,3],\"canGat\":[0,1,0],\"msptThem\":1";
			Mau.gia(new Mau(to ? "thu_gat" : "thu_nho", com.google.gson.JsonParser.parseString("{" + chung + tt + "}").getAsJsonObject(), k));
		}
	}

	private static net.minecraft.nbt.CompoundTag nbt(String s) {
		try {
			return net.minecraft.nbt.TagParser.parseCompoundFully(s);
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(e);
		}
	}

	static boolean coWaystones() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("waystones");
	}

	/** Có cột dịch chuyển mang tên này, dùng chung, và người chưa từng chạm vào nó cũng thấy trong danh sách. */
	static boolean coCot(MinecraftServer s, String ten) {
		return net.blay09.mods.waystones.api.WaystonesAPI.getAllWaystones(s).stream().anyMatch(c -> c.getName().getString().equals(ten) && c.getVisibility() == net.blay09.mods.waystones.api.WaystoneVisibility.GLOBAL
			&& net.blay09.mods.waystones.core.WaystoneIndexManager.getTargets(net.fabricmc.fabric.api.entity.FakePlayer.get(s.overworld())).stream().anyMatch(d -> d.getWaystoneUid().equals(c.getWaystoneUid())));
	}

	/** Hỏi mod đũa xây như lúc nó sắp thay khối này. */
	private static boolean duaDuoc(ServerLevel w, BlockPos p, net.minecraft.world.entity.player.Player ai) {
		try {
			Class<?> viec = Class.forName("net.nicguzzo.wands.compat.claims.ClaimDispatch$Action");
			for (var h : Class.forName("net.nicguzzo.wands.compat.claims.ClaimDispatch").getMethods())
				if (h.getName().equals("claimCanInteract")) return (Boolean) h.invoke(null, w, p, ai, viec.getEnumConstants()[0], Blocks.STONE.defaultBlockState());
			throw new IllegalStateException("doi ten ham");
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Người giả cầm đũa kim cương bấm mép đông mặt trên khối kính ở p (đũa nối thêm về phía đông), qua đúng hàm nhận gói tin bấm của mod đũa. Trả về số kính thêm được trong và ngoài hộp máy. */
	private static int[] duaBam(ServerLevel w, BlockPos p, net.minecraft.server.level.ServerPlayer ai) {
		try {
			ai.setPos(p.getX() + 0.5, p.getY() + 2, p.getZ() + 0.5);
			ai.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("wands:diamond_wand"))));
			ai.getInventory().setSelectedSlot(0);
			ai.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(Blocks.GLASS, 64));
			Class.forName("net.nicguzzo.wands.wand.PlayerWand").getMethod("add_player", net.minecraft.world.entity.player.Player.class).invoke(null, ai);
			var truoc = new java.util.HashSet<BlockPos>();
			for (BlockPos q : BlockPos.betweenClosed(p.offset(-9, -9, -9), p.offset(9, 9, 9))) if (w.getBlockState(q).is(Blocks.GLASS)) truoc.add(q.immutable());
			for (var h : Class.forName("net.nicguzzo.wands.networking.Networking").getMethods())
				if (h.getName().equals("ReceivePosPacket")) h.invoke(null, ai, net.minecraft.core.Direction.UP, true, false, p, null, new net.minecraft.world.phys.Vec3(p.getX() + 0.9, p.getY() + 1, p.getZ() + 0.5), 0L);
			int[] them = new int[2];
			for (BlockPos q : BlockPos.betweenClosed(p.offset(-9, -9, -9), p.offset(9, 9, 9))) if (w.getBlockState(q).is(Blocks.GLASS) && !truoc.contains(q)) {
				them[BaoVe.trongMay(w, q) ? 0 : 1]++;
				w.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
			}
			return them;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void tick(MinecraftServer s) {
		var v = viec.peek();
		if (v == null) return;
		try {
			if (v.getAsBoolean()) {
				viec.poll();
				cho = 0;
			} else if (++cho > 1200) throw new IllegalStateException("qua han");
		} catch (Exception e) {
			DqMay.LOG.error("[Thu] HONG buoc dung giua chung", e);
			viec.clear();
			Canh.giaMspt = -1;
			Canh.giaGio = -1;
			LongQuai.giaNguoi = -1;
			CongTac.dat("g5.may", true);
			CongTac.dat("may", false);
			CauHinh.doc();
		}
	}

	private static void xem(String ten, boolean dung) {
		if (dung) dat++;
		else hong++;
		DqMay.LOG.info("[Thu] {} {}", dung ? "DAT" : "HONG", ten);
	}

	private static void lam(Runnable r) {
		viec.add(() -> {
			r.run();
			return true;
		});
	}

	private static void doi(BooleanSupplier b) {
		viec.add(b);
	}

	private static void ket() {
		lam(() -> { // 24/12: máy quái mất khoá canQuai nên quanh người đứng máy chỉ sinh 12 con, sản lượng còn 1/5
			var can = Mau.thongTin().keySet().stream().filter(Mau::canQuai).sorted().toList();
			xem("chi may quai va may slime song nho quai tu nhien " + can, can.equals(java.util.List.of("may-quai", "slime")));
		});
		lam(() -> DqMay.LOG.info("[Thu] XONG dat={} hong={}", dat, hong));
	}

	private static Khoi chup(ServerLevel w) {
		Khoi k = new Khoi(DX, DY, DZ);
		for (int i = 0; i < k.o.length; i++) k.chup(w, A, i);
		k.chupThucThe(w, A);
		return k;
	}

	/** Khớp 100%: từng khối, từng block entity, từng thực thể (theo UUID và loại). */
	private static boolean khop(Khoi a, Khoi b) {
		var ea = a.thucThe.stream().map(n -> n.getStringOr("id", "") + Arrays.toString(n.getIntArray("UUID").orElse(null))).sorted().toList();
		var eb = b.thucThe.stream().map(n -> n.getStringOr("id", "") + Arrays.toString(n.getIntArray("UUID").orElse(null))).sorted().toList();
		int khac = 0;
		for (int i = 0; i < a.o.length; i++) if (a.o[i] != b.o[i]) khac++;
		if (khac > 0 || !a.be.equals(b.be) || !ea.equals(eb)) DqMay.LOG.info("[Thu] lech: khoi={} be={} thucThe={} / {}", khac, a.be.equals(b.be), ea, eb);
		return khac == 0 && a.be.equals(b.be) && ea.equals(eb);
	}

	/** Một góc có đá, đất, ván, rương của người chơi và giá áo giáp. */
	private static void dungNen(ServerLevel w) {
		int co = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
		for (int x = -1; x <= DX; x++)
			for (int z = -1; z <= DZ; z++)
				for (int y = -1; y < DY; y++) w.setBlock(A.offset(x, y, z), (y == -1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), co);
		for (int x = 0; x < DX; x++) w.setBlock(A.offset(x, 0, 6), Blocks.DIRT.defaultBlockState(), co);
		w.setBlock(A.offset(1, 0, 1), Blocks.CHEST.defaultBlockState(), co);
		((ChestBlockEntity) w.getBlockEntity(A.offset(1, 0, 1))).setItem(3, new ItemStack(Items.DIAMOND, 7));
		w.setBlock(A.offset(3, 1, 3), Blocks.OAK_PLANKS.defaultBlockState(), co);
		Entity gia = EntityTypes.ARMOR_STAND.create(w, EntitySpawnReason.COMMAND);
		gia.snapTo(A.getX() + 2.5, A.getY(), A.getZ() + 2.5);
		gia.setNoGravity(true);
		w.addFreshEntity(gia);
	}

	private static BlockState o(ServerLevel w, BlockPos g, int x, int y, int z) {
		return w.getBlockState(g.offset(x, y, z));
	}

	private static boolean sang(ServerLevel w) {
		BlockState s = o(w, A, 3, 1, 1);
		return s.is(Blocks.REDSTONE_LAMP) && s.getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT);
	}

	private static String id(String ten) {
		return So.may.values().stream().filter(m -> m.ten.equals(ten) && m.x >= 1000 && m.x < 1100).map(m -> m.id).findFirst().orElse("?");
	}

	private static boolean ranh() {
		return Viec.dang == null;
	}

	private static int soNgat() {
		return (int) So.may.values().stream().filter(m -> m.ngatLag).count();
	}

	private static boolean chay(MinecraftServer s, String ten) {
		return Boolean.TRUE.equals(Canh.dangBat(s, So.may.get(id(ten))));
	}

	private static com.google.gson.JsonObject muc(MinecraftServer s, String id) {
		for (var e : Lenh.ds(s).getAsJsonArray("may")) if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
		throw new IllegalStateException("ds thieu may " + id);
	}

	private static void cho(int tick) {
		int[] n = {tick};
		doi(() -> --n[0] < 0);
	}

	/** Bộ ngắt chạy với số nhỏ cho nhanh; mspt do giaMspt đặt. */
	private static void nhip(double quaTai, double ngatHet) {
		Canh.datLai();
		CauHinh.giayQuaTai = quaTai;
		CauHinh.giayNgatHet = ngatHet;
		CauHinh.giayGiua = 1;
		CauHinh.giayOnDinh = 2;
	}

	/** G5: tắt hết khi quá nặng, nghỉ tới 6 giờ sáng từ lần ngắt thứ hai, công tắc, quyền, hỏi qua MayApi. */
	private static void g5(MinecraftServer s, ServerLevel w) {
		long[] sang6 = new long[1];
		lam(() -> {
			long vn = java.time.LocalDateTime.of(2026, 12, 24, 6, 0).toInstant(java.time.ZoneOffset.ofHours(7)).toEpochMilli();
			xem("toi doi dung 6:00 gio Viet Nam", Canh.toi(vn) == Canh.toi(vn - 1) + 1 && Canh.toi(vn) == Canh.toi(vn + 86_399_999) && Canh.toi(vn - 86_400_000) == Canh.toi(vn - 1));
			sang6[0] = vn;
			Canh.giaGio = vn - 8 * 3_600_000L; // 22:00 tối hôm trước
			CauHinh.doc();
			xem("cau hinh: ngat tren 48 trong 45 giay, bat lai duoi 45, tat het tren 62 trong 20 giay",
				CauHinh.msptNgat == 48 && CauHinh.giayQuaTai == 45 && CauHinh.msptBatLai == 45 && CauHinh.msptNgatHet == 62 && CauHinh.giayNgatHet == 20);
			long[] tick = new long[100];
			Arrays.fill(tick, 40_000_000L);
			for (int i = 0; i < 6; i++) tick[i * 9] = 300_000_000L; // mười người vào cùng lúc: trung bình 55,6 ms
			xem("khung vai tick: van tinh la 40 ms", Canh.giua(tick) == 40);
			Arrays.fill(tick, 0, 60, 70_000_000L);
			xem("nang that qua nua so tick: thay ngay", Canh.giua(tick) == 70);
			for (int i = 0; i < 100; i++) tick[i] = i % 3 == 0 ? 250_000_000L : 30_000_000L;
			xem("tick nhe xen tick rat nang: van thay la nang", Canh.giua(tick) > 62);
			Lenh.dat(w, "thu_gat", A, true);
		});
		doi(TuKiem::ranh);
		lam(() -> Lenh.dat(w, "thu_nho", B, true));
		doi(TuKiem::ranh);
		lam(() -> {
			Lenh.gat(s, id("thu_gat"), true);
			Lenh.gat(s, id("thu_nho"), true);
			// người không phải op gõ lệnh: không đụng được máy
			var la = net.fabricmc.fabric.api.entity.FakePlayer.get(w);
			var nguon = la.createCommandSourceStack();
			for (String l : new String[] {"dqmay tat " + id("thu_gat"), "dqmay go " + id("thu_nho"), "dqmay dat thu_gat minecraft:overworld 1000 210 1000 ep"}) s.getCommands().performPrefixedCommand(nguon, l);
			xem("nguoi khong phai op: khong tat, go, dat duoc may", !s.getPlayerList().isOp(la.nameAndId()) && chay(s, "thu_gat") && So.may.size() >= 2 && ranh() && So.may.values().stream().noneMatch(m -> m.y == 210));
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "dqmay tat " + id("thu_gat"));
			xem("doi chung: console thi tat duoc", !chay(s, "thu_gat"));
			Lenh.gat(s, id("thu_gat"), true);
			nhip(1000, 1);
			Canh.giaMspt = 52; // trên 48, dưới 62
		});
		cho(60);
		lam(() -> {
			xem("52 ms: khong tat het", soNgat() == 0 && chay(s, "thu_gat") && chay(s, "thu_nho") && MayApi.dangNghi().isEmpty());
			nhip(1000, 1);
			Canh.giaMspt = 70;
		});
		doi(() -> soNgat() > 0);
		lam(() -> {
			xem("70 ms suot: moi may tat cung mot tick: " + Canh.nhatKy, soNgat() == 2 && !chay(s, "thu_gat") && !chay(s, "thu_nho") && Canh.nhatKy.toString().equals("-" + id("thu_gat") + " -" + id("thu_nho") + " "));
			xem("MayApi bao hai may dang nghi: " + MayApi.dangNghi(), MayApi.dangNghi().equals(List.of("thu_gat", "thu_nho")));
			xem("lan ngat dau chua nghi toi sang", So.may.values().stream().noneMatch(Canh::nghiToiSang));
			Canh.giaMspt = 42; // thu_nho thêm 1 ms là 43, thu_gat thêm 5 ms là 47: chỉ máy nhỏ đủ chỗ
		});
		doi(() -> soNgat() < 2);
		cho(80);
		lam(() -> {
			xem("42 ms: may nho duoc bat lai, may to (them 5 ms) con doi", chay(s, "thu_nho") && !chay(s, "thu_gat"));
			Canh.giaMspt = 20;
		});
		doi(() -> soNgat() == 0);
		lam(() -> {
			xem("lan dau: het nang thi tu chay lai", chay(s, "thu_gat") && chay(s, "thu_nho") && MayApi.dangNghi().isEmpty());
			nhip(1000, 1);
			Canh.giaMspt = 70;
		});
		doi(() -> soNgat() == 2);
		lam(() -> {
			xem("lan hai: nghi toi sang", So.may.values().stream().filter(m -> m.ngatLag).allMatch(Canh::nghiToiSang));
			Canh.giaMspt = 20;
		});
		cho(120);
		lam(() -> {
			var ds = Lenh.ds(s).getAsJsonArray("may");
			xem("lan hai: muot 6 giay van khong bat lai", soNgat() == 2 && !chay(s, "thu_gat") && !chay(s, "thu_nho") && MayApi.dangNghi().size() == 2);
			xem("ds ghi ly do cho trang quan tri: " + ds.get(0), ds.asList().stream().filter(e -> e.getAsJsonObject().has("lyDo")).count() == 2);
			xem("so may luu so lan ngat", docSo(s).contains("\"soNgat\":2"));
			Canh.giaGio = sang6[0] - 60_000;
			xem("05:59 van nghi", So.may.values().stream().filter(m -> m.ngatLag).allMatch(Canh::nghiToiSang));
			Canh.giaGio = sang6[0];
		});
		doi(() -> soNgat() == 0);
		lam(() -> {
			xem("toi 6:00 thi tu chay lai", chay(s, "thu_gat") && chay(s, "thu_nho"));
			// công tắc tắt: không tắt hết, không nghỉ tới sáng
			CongTac.dat("g5.may", false);
			nhip(1000, 1);
			Canh.giaMspt = 70;
		});
		cho(60);
		lam(() -> {
			xem("tat g5.may: 70 ms khong tat het mot luot", soNgat() == 0 && chay(s, "thu_gat") && chay(s, "thu_nho"));
			nhip(1, 1000);
		});
		doi(() -> soNgat() == 2);
		lam(() -> Canh.giaMspt = 20);
		doi(() -> soNgat() == 0);
		lam(() -> {
			nhip(1, 1000);
			Canh.giaMspt = 70;
		});
		doi(() -> soNgat() == 2);
		lam(() -> Canh.giaMspt = 20);
		doi(() -> soNgat() == 0);
		lam(() -> {
			xem("tat g5.may: ngat hai lan van tu chay lai nhu cu", chay(s, "thu_gat") && chay(s, "thu_nho"));
			nhip(1, 1000);
			CauHinh.giayOnDinh = 6;
			Canh.giaMspt = 20;
		});
		cho(160); // 8 giây êm: đồng hồ êm đã đầy trước khi nặng
		lam(() -> Canh.giaMspt = 70);
		doi(() -> soNgat() == 2);
		lam(() -> Canh.giaMspt = 20);
		cho(60);
		lam(() -> xem("em lau roi moi nang: sau khi ngat van phai em du 6 giay moi bat lai", soNgat() == 2));
		doi(() -> soNgat() == 0);
		lam(() -> {
			CongTac.dat("g5.may", true);
			Canh.giaMspt = -1;
			Canh.giaGio = -1;
			CauHinh.doc();
			Lenh.go(s, id("thu_gat"));
		});
		doi(TuKiem::ranh);
		lam(() -> Lenh.go(s, id("thu_nho")));
		doi(TuKiem::ranh);
		// máy không cần gạt, khai đủ biển, chỗ đứng, hộp phụ (mẫu thu_nho, đổi phần khai)
		lam(() -> {
			try {
				var goc = Mau.doc(s, "thu_nho");
				var tt = com.google.gson.JsonParser.parseString("{\"canGat\":null,\"congTac\":[0,1,0],\"bien\":[\"Đứng đây\",\"Cầm kiếm\",\"Lấy đồ ở rương\"],\"cho\":[1,0,-2],\"hop2\":[8,2,1,6,0,0],\"msptThem\":1}").getAsJsonObject();
				xem("dat may khong can gat", Lenh.dat(w, new Mau("thu_nho", tt, goc.khoi()), B, true).get("ok").getAsBoolean());
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
		doi(TuKiem::ranh);
		lam(() -> {
			var m = So.may.get(id("thu_nho"));
			BlockPos cho = B.offset(1, 0, -2);
			var p = net.fabricmc.fabric.api.entity.FakePlayer.get(w);
			p.setPos(cho.getX() + 0.5, cho.getY(), cho.getZ() + 40);
			w.players().add(p);
			com.google.gson.JsonObject vang, gan;
			try {
				vang = muc(s, m.id);
				p.setPos(cho.getX() + 0.5, cho.getY(), cho.getZ() + 10);
				gan = muc(s, m.id);
			} finally {
				w.players().remove(p);
			}
			xem("may khong can gat: trang thai theo nguoi dung gan: " + gan, m.congTac == null && !gan.get("canGat").getAsBoolean() && gan.get("congTac").getAsString().equals("khong-co")
				&& !vang.get("coNguoi").getAsBoolean() && gan.get("coNguoi").getAsBoolean());
			xem("ds tra bien, cho, hop2", gan.getAsJsonArray("bien").size() == 3 && gan.getAsJsonArray("cho").toString().equals("[" + cho.getX() + "," + cho.getY() + "," + cho.getZ() + "]")
				&& gan.getAsJsonArray("hop2").toString().equals("[" + (B.getX() + 6) + "," + B.getY() + "," + B.getZ() + "," + (B.getX() + 8) + "," + (B.getY() + 2) + "," + (B.getZ() + 1) + "]"));
			xem("ds tra thong tin mau", Lenh.ds(s).getAsJsonObject("thongTin").getAsJsonObject("thu_gat").has("cachDung"));
			xem("bo ngat khong dung may khong can gat", !Lenh.gat(s, m.id, false).get("ok").getAsBoolean() && MayApi.dangNghi().isEmpty());
			// khối đá trong hộp phụ (ngoài hộp máy) và một khối ngoài cả hai hộp
			BlockPos trong = B.offset(7, 0, 0), ngoai = B.offset(7, 0, 2);
			w.setBlockAndUpdate(trong, Blocks.GLASS.defaultBlockState());
			w.setBlockAndUpdate(ngoai, Blocks.GLASS.defaultBlockState());
			Entity creeper = EntityTypes.CREEPER.create(w, EntitySpawnReason.COMMAND);
			creeper.snapTo(B.getX() + 7.5, B.getY(), B.getZ() + 1.5);
			w.explode(creeper, creeper.getX(), creeper.getY(), creeper.getZ(), 2, Level.ExplosionInteraction.MOB);
			w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(ngoai).inflate(8)).forEach(Entity::discard);
			xem("hop2 duoc bao ve, ngoai hop thi khong", w.getBlockState(trong).is(Blocks.GLASS) && w.getBlockState(ngoai).isAir());
			if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("wands"))
				xem("dua xay khong dung duoc hop may va hop2, ngoai hop thi duoc", !duaDuoc(w, B, p) && !duaDuoc(w, trong, p) && duaDuoc(w, ngoai, p));
			if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("wands")) {
				w.setBlockAndUpdate(ngoai, Blocks.GLASS.defaultBlockState());
				int[] a = duaBam(w, trong, p), b = duaBam(w, ngoai, p);
				xem("nguoi gia bam dua vao may khong them duoc khoi nao trong hop, bam ngoai hop thi them duoc: " + a[0] + "+" + a[1] + ", " + b[0] + "+" + b[1], a[0] == 0 && b[0] == 0 && b[1] > 0);
				w.setBlockAndUpdate(ngoai, Blocks.AIR.defaultBlockState());
			}
			// TNT vô chủ hiện ra trong máy: chỉ được phá trong máy; TNT của người chơi thì phá được cả ngoài
			for (boolean cuaMay : new boolean[] {true, false}) {
				w.setBlockAndUpdate(ngoai, Blocks.GLASS.defaultBlockState());
				var tnt = new net.minecraft.world.entity.item.PrimedTnt(w, B.getX() + 7.5, B.getY(), B.getZ() + 1.5, cuaMay ? null : p);
				w.addFreshEntity(tnt);
				w.explode(tnt, tnt.getX(), tnt.getY(), tnt.getZ(), 2, Level.ExplosionInteraction.TNT);
				tnt.discard();
				xem(cuaMay ? "TNT cua may khong pha ngoai may" : "doi chung: TNT nguoi choi thi pha", w.getBlockState(ngoai).is(Blocks.GLASS) == cuaMay);
			}
			w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(ngoai).inflate(8)).forEach(Entity::discard);
			w.setBlockAndUpdate(ngoai, Blocks.AIR.defaultBlockState());
			// người chơi đập bằng tay: khối của máy giữ, khúc gỗ mọc ra và đồ họ đặt thêm thì vỡ, chế độ sáng tạo đập được hết
			BlockPos san = B.offset(1, 0, 1), o = B.offset(1, 1, 2);
			boolean trongLuc = w.getBlockState(o).isAir();
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			p.gameMode.destroyBlock(san);
			xem("nguoi choi khong dap duoc khoi cua may", w.getBlockState(san).is(Blocks.STONE_BRICKS));
			p.gameMode.destroyBlock(B);
			xem("nguoi choi khong dap duoc go ve san trong may", w.getBlockState(B).is(Blocks.STRIPPED_OAK_LOG));
			for (Block k : new Block[] {Blocks.OAK_LOG, Blocks.OAK_SAPLING, Blocks.DIRT}) {
				w.setBlock(o, k.defaultBlockState(), Block.UPDATE_CLIENTS);
				p.gameMode.destroyBlock(o);
				xem("nguoi choi dap duoc trong hop may: " + k.getName().getString(), trongLuc && w.getBlockState(o).isAir());
			}
			p.gameMode.destroyBlock(trong);
			xem("khoi la trong hop phu dap duoc", w.getBlockState(trong).isAir());
			p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			p.gameMode.destroyBlock(san);
			xem("che do sang tao dap duoc khoi cua may", w.getBlockState(san).isAir());
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(san).inflate(8)).forEach(Entity::discard);
			xem("khong dat may de len hop2", !Lenh.dat(w, "thu_nho", B.offset(6, 0, 0), true).get("ok").getAsBoolean() && ranh());
			w.setBlockAndUpdate(trong, Blocks.AIR.defaultBlockState());
			Lenh.go(s, m.id);
		});
		doi(TuKiem::ranh);
	}

	private static String docSo(MinecraftServer s) {
		try {
			return java.nio.file.Files.readString(So.banChup("x").resolveSibling("so.json"));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** Đào một khối đầu dãy 4 quặng sắt khi đang ngồi (đúng cách mod đào mạch bắt); trả số quặng còn lại. */
	private static void daoMach(ServerLevel w, boolean batCongTac, String ten) {
		BlockPos dau = A.offset(0, 4, 0);
		int[] con = new int[1];
		lam(() -> {
			CongTac.dat("g5.veinminer", batCongTac);
			for (int x = 0; x < 4; x++) w.setBlock(dau.offset(x, 0, 0), Blocks.IRON_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
			var p = net.fabricmc.fabric.api.entity.FakePlayer.get(w, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DaoMach"));
			p.snapTo(dau.getX() - 0.5, dau.getY(), dau.getZ() + 0.5);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
			p.setPose(net.minecraft.world.entity.Pose.CROUCHING); // mod đào mạch xem tư thế cúi, người giả không tick nên đặt tay
			p.gameMode.destroyBlock(dau);
		});
		cho(20);
		lam(() -> {
			for (int x = 0; x < 4; x++) if (w.getBlockState(dau.offset(x, 0, 0)).is(Blocks.IRON_ORE)) con[0]++;
			xem(ten + " (con " + con[0] + "/4 quang)", con[0] == (batCongTac ? 0 : 3));
			for (int x = 0; x < 4; x++) w.setBlock(dau.offset(x, 0, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(dau).inflate(8)).forEach(Entity::discard);
			CongTac.dat("g5.veinminer", true);
		});
	}

	/** Quầy cây 2x2 của máy gỗ: 25/12 đứng hẳn khi còn 3 mầm, đổ thêm mầm vào rương vẫn đứng vì không gì kích dropper nhả. */
	private static void quayDoi(MinecraftServer s, ServerLevel w) {
		Khoi k;
		try {
			k = Mau.doc(s, QuayDoi.MAY).khoi();
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		for (var q : QuayDoi.QUAY) {
			java.util.function.ToIntFunction<BlockPos> i = p -> (p.getY() * k.dz + p.getZ()) * k.dx + p.getX();
			String ten = q.mam().getName().getString(), id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(q.mam()).toString();
			xem("toa do quay khop go.nbt: " + ten, q.goc().stream().allMatch(p -> k.o[i.applyAsInt(p)] != null && k.o[i.applyAsInt(p)].is(q.mam()))
				&& q.nha().stream().allMatch(p -> k.o[i.applyAsInt(p)].is(Blocks.DROPPER) && k.be.get(i.applyAsInt(p)).getListOrEmpty("Items").getCompoundOrEmpty(0).getStringOr("id", "").equals(id)));
			// dựng riêng bốn ô bùn và bốn dropper trong vùng thử, dời quầy về đó
			BlockPos g = A.offset(4, 0, 2).subtract(q.goc().get(0));
			for (BlockPos p : q.goc()) {
				w.setBlock(g.offset(p).below(), Blocks.MUD.defaultBlockState(), Block.UPDATE_CLIENTS);
				w.setBlock(g.offset(p), q.mam().defaultBlockState(), Block.UPDATE_CLIENTS);
			}
			for (BlockPos p : q.nha()) w.setBlock(g.offset(p), Blocks.DROPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
			var nha = q.nha().stream().map(p -> (net.minecraft.world.Container) w.getBlockEntity(g.offset(p))).toList();
			java.util.function.IntSupplier nhip = () -> QuayDoi.nhip(w, g, q, "thu"), con = () -> nha.stream().mapToInt(c -> c.countItem(q.mam().asItem())).sum(),
				mam = () -> (int) q.goc().stream().filter(p -> w.getBlockState(g.offset(p)).is(q.mam())).count();
			java.util.function.IntUnaryOperator nhieu = n -> java.util.stream.IntStream.range(0, n).map(x -> nhip.getAsInt()).sum();
			nha.get(1).setItem(2, new ItemStack(q.mam(), 5));
			xem(ten + " du mam thi khong dung toi dropper", nhieu.applyAsInt(8) == 0 && con.getAsInt() == 5);
			w.setBlock(g.offset(q.goc().get(3)), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			xem(ten + " trong 4 giay chua trong bu (de mod chat cay tu trong)", nhieu.applyAsInt(4) == 0 && mam.getAsInt() == 3);
			xem(ten + " trong 5 giay thi bu mot, tru dung mot mam", nhip.getAsInt() == 1 && mam.getAsInt() == 4 && con.getAsInt() == 4);
			w.setBlock(g.offset(q.goc().get(0)), Blocks.DARK_OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
			w.setBlock(g.offset(q.goc().get(1)), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			xem(ten + " con than cay o goc thi khong trong", nhieu.applyAsInt(8) == 0 && con.getAsInt() == 4);
			for (BlockPos p : q.goc()) w.setBlock(g.offset(p), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			nha.get(1).setItem(2, new ItemStack(q.mam(), 3));
			xem(ten + " thieu 4 ma chi con 3 mam: doi, khong lay gi", nhieu.applyAsInt(8) == 0 && con.getAsInt() == 3 && mam.getAsInt() == 0);
			nha.get(0).setItem(0, new ItemStack(q.mam(), 1));
			xem(ten + " du 4 mam tro lai thi trong du ngay", nhip.getAsInt() == 4 && mam.getAsInt() == 4 && con.getAsInt() == 0);
			for (BlockPos p : q.nha()) w.setBlock(g.offset(p), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			for (BlockPos p : q.goc()) w.setBlock(g.offset(p), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			for (BlockPos p : q.goc()) w.setBlock(g.offset(p).below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private static void kichBan(MinecraftServer s) {
		ServerLevel w = s.overworld();
		var ve = new net.minecraft.world.level.ChunkPos(A.getX() >> 4, A.getZ() >> 4);
		lam(() -> {
			w.setChunkForced(ve.x(), ve.z(), true);
			w.setChunkForced(ve.x() + 1, ve.z(), true);
			w.getChunk(ve.x(), ve.z());
			w.getChunk(ve.x() + 1, ve.z());
		});
		doi(() -> w.areEntitiesLoaded(ve.pack()) && w.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(ve.x() + 1, ve.z()).pack()));
		// dọn máy còn sót của lần trước
		doi(() -> {
			if (!ranh()) return false;
			var m = So.may.values().stream().filter(x -> x.x >= 1000 && x.x < 1100).findFirst().orElse(null);
			if (m == null) return true;
			Lenh.go(s, m.id);
			return false;
		});
		lam(() -> {
			Khoi.trongHop(w, new Khoi(DX + 2, DY, DZ + 2).hop(A.offset(-1, 0, -1))).forEach(Entity::discard);
			dungNen(w);
			// sàn đá ở y 199, hỏi từ sát trần: phải tìm được dù cách hơn 384 khối
			BlockPos sat = new BlockPos(A.getX() + 10, w.getMaxY() - 2, A.getZ() + 3), cho = Viec.choGan(w, EntityTypes.ARMOR_STAND.create(w, EntitySpawnReason.COMMAND), sat);
			xem("tim cho dung tu y " + sat.getY() + " xuong san y 199: " + (cho == null ? "khong thay" : "y " + cho.getY()), cho != null && cho.getY() == A.getY());
		});
		viec.add(new BooleanSupplier() {
			int t;

			public boolean getAsBoolean() {
				return ++t > 20;
			}
		});
		lam(() -> {
			truoc = chup(w);
			var thu = Lenh.thu(w, "thu_gat", A);
			xem("thu thay ruong va khoi nguoi choi " + thu, !thu.get("ok").getAsBoolean() && thu.get("ruongCoDo").getAsInt() == 1 && thu.get("khoiNguoiChoi").getAsInt() >= 2);
			xem("thu khong sua gi", khop(truoc, chup(w)));
			xem("tu choi dat khi khong ep", !Lenh.dat(w, "thu_gat", A, false).get("ok").getAsBoolean() && So.may.values().stream().noneMatch(m -> m.x == A.getX()) && khop(truoc, chup(w)));
			xem("tu choi vuot do cao", !Lenh.dat(w, "thu_gat", A.atY(w.getMaxY()), true).get("ok").getAsBoolean());
			xem("dat ep", Lenh.dat(w, "thu_gat", A, true).get("ok").getAsBoolean());
		});
		doi(TuKiem::ranh);
		lam(() -> {
			xem("khoi dung mau", o(w, A, 0, 0, 0).is(Blocks.STRIPPED_OAK_LOG) && o(w, A, 1, 0, 0).is(Blocks.STONE_BRICKS) && o(w, A, 1, 1, 1).is(Blocks.LEVER) && o(w, A, 2, 1, 1).is(Blocks.REDSTONE_WIRE) && o(w, A, 3, 1, 3).isAir());
			xem("ruong cua may co do", w.getBlockEntity(A.offset(4, 1, 3)) instanceof ChestBlockEntity r && r.getItem(0).is(Items.EMERALD) && r.getItem(0).getCount() == 12);
			xem("co dan lang cua may", Khoi.trongHop(w, new Khoi(5, 3, 5).hop(A)).stream().anyMatch(e -> e.getType() == EntityTypes.VILLAGER && e.entityTags().contains("dqmay." + id("thu_gat"))));
			xem("lenh sau dan chay dung cho", o(w, A, 4, 1, 0).is(Blocks.GOLD_BLOCK));
			if (coWaystones()) xem("co cot dich chuyen dung chung", coCot(s, "thu_gat") && !o(w, A, 2, 1, 4).isAir() && !o(w, A, 2, 2, 4).isAir());
			xem("tu choi de len may khac", !Lenh.dat(w, "thu_gat", A, true).get("ok").getAsBoolean());
			xem("dat may thu hai", Lenh.dat(w, "thu_nho", B, true).get("ok").getAsBoolean());
		});
		doi(TuKiem::ranh);
		lam(() -> xem("bat", Lenh.gat(s, id("thu_gat"), true).get("ok").getAsBoolean() && Lenh.gat(s, id("thu_nho"), true).get("ok").getAsBoolean()));
		lam(() -> {
			xem("den sang khi bat", sang(w));
			Lenh.gat(s, id("thu_gat"), false);
		});
		viec.add(new BooleanSupplier() {
			int t;

			public boolean getAsBoolean() {
				return ++t > 10;
			}
		});
		lam(() -> {
			xem("den tat khi tat", !sang(w));
			Lenh.gat(s, id("thu_gat"), true);
			Entity creeper = EntityTypes.CREEPER.create(w, EntitySpawnReason.COMMAND);
			creeper.snapTo(A.getX() + 2.5, A.getY() + 1, A.getZ() + 2.5);
			w.explode(creeper, creeper.getX(), creeper.getY(), creeper.getZ(), 4, Level.ExplosionInteraction.MOB);
			xem("no cua quai khong pha may", o(w, A, 0, 0, 0).is(Blocks.STRIPPED_OAK_LOG) && o(w, A, 1, 0, 0).is(Blocks.STONE_BRICKS) && o(w, A, 2, 0, 2).is(Blocks.STONE_BRICKS));
			Canh.datLai();
			CauHinh.giayQuaTai = 1;
			CauHinh.giayGiua = 1;
			CauHinh.giayOnDinh = 2;
			Canh.giaMspt = 60;
		});
		doi(() -> So.may.values().stream().filter(m -> m.ngatLag).count() == 2);
		lam(() -> {
			xem("lag thi ngat may nang truoc: " + Canh.nhatKy, Canh.nhatKy.toString().equals("-" + id("thu_gat") + " -" + id("thu_nho") + " ") && !sang(w));
			Canh.nhatKy.setLength(0);
			Canh.giaMspt = 20;
		});
		doi(() -> So.may.values().stream().noneMatch(m -> m.ngatLag));
		lam(() -> {
			xem("het lag thi bat lai: " + Canh.nhatKy, Canh.nhatKy.toString().equals("+" + id("thu_nho") + " +" + id("thu_gat") + " ") && sang(w));
			Canh.giaMspt = -1;
			CauHinh.doc();
			xem("go may mot", Lenh.go(s, id("thu_gat")).get("ok").getAsBoolean());
		});
		doi(TuKiem::ranh);
		lam(() -> Lenh.go(s, id("thu_nho")));
		doi(TuKiem::ranh);
		lam(() -> {
			xem("hoan tac khop 100%", khop(truoc, chup(w)));
			if (coWaystones()) xem("go may thi het cot dich chuyen", !coCot(s, "thu_gat"));
		});
		g5(s, w);
		lam(() -> quayDoi(s, w));
		daoMach(w, false, "tat g5.veinminer: dao mot ra mot");
		daoMach(w, true, "bat g5.veinminer: dao mot khoi vo ca mach");
		TuKiemXuong.kichBan(s, w, TuKiem::xem, TuKiem::lam, TuKiem::doi);
		lam(() -> {
			xem("hoan tac sau g5 khop 100%", khop(truoc, chup(w)));
			// để lại một máy cho bước khởi động lại
			try {
				truoc.ghi(So.banChup("tukiem"));
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			Lenh.dat(w, "thu_gat", A, true);
		});
		doi(TuKiem::ranh);
		lam(() -> Lenh.gat(s, id("thu_gat"), true));
		ket();
	}

	private static void sauKhoiDong(MinecraftServer s) {
		ServerLevel w = s.overworld();
		var c = new net.minecraft.world.level.ChunkPos(A.getX() >> 4, A.getZ() >> 4);
		lam(() -> {
			w.getChunk(c.x(), c.z());
			w.getChunk(c.x() + 1, c.z());
		});
		doi(() -> w.areEntitiesLoaded(c.pack()));
		lam(() -> {
			xem("so con sau khoi dong lai", !id("thu_gat").equals("?"));
			xem("may con nguyen va dang bat", o(w, A, 1, 1, 1).is(Blocks.LEVER) && sang(w));
			xem("go sau khoi dong lai", Lenh.go(s, id("thu_gat")).get("ok").getAsBoolean());
		});
		doi(TuKiem::ranh);
		lam(() -> {
			try {
				xem("khop ban truoc khi dat", khop(Khoi.doc(s, So.banChup("tukiem")), chup(w)));
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
			w.setChunkForced(c.x(), c.z(), false);
			w.setChunkForced(c.x() + 1, c.z(), false);
		});
		ket();
	}
}
