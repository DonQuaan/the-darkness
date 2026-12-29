package dqcuudao;

import net.minecraft.world.item.Item;
import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.HoSo;
import dqchung.SuKien;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nguồn điểm của Cửu Đạo, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cuudao-nguon, kết quả ở log, dòng [Thu]. */
final class TuKiemCuuDaoNguon {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "ThuNguon1";
	private static final List<String> KHOA = List.of("cuudao", "cuudao.suc", "cuudao.kiep", "cuudao.chany");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCuuDaoNguon() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cuudao-nguon")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cuudao-nguon: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static boolean gan(double a, double b) {
		return Math.abs(a - b) <= 0.01;
	}

	/** Đặt lại mọi trạng thái RAM và biến tráo trước một nhóm câu kiểm điểm. */
	private static void sach(ServerPlayer p) {
		TuVi.xa(p);
		DoTuoi.xoaHet();
		TuVi.docLaiBatKip(p.getUUID());
		TuVi.batKipThu = 1.0;
		TuVi.nhanThu = 1.0;
		CauHinh.tranPhutDao = 1_000_000;
		CauHinh.tranPhutTong = 1_000_000;
		DungMay.dat(Set.of(), Set.of());
		p.setGameMode(GameType.SURVIVAL);
	}

	/** Điểm Đạo d tăng bao nhiêu khi làm việc v. */
	private static double them(ServerPlayer p, Dao d, Viec v) throws Exception {
		double truoc = TuVi.diem(p, d);
		v.chay();
		return TuVi.diem(p, d) - truoc;
	}

	private static void cam(ServerPlayer p, ItemStack mon) {
		p.setItemSlot(EquipmentSlot.MAINHAND, mon);
	}

	/** Đặt một khối lên trên ô nen bằng đường thật của người chơi. */
	private static void datKhoi(ServerPlayer p, BlockPos nen, ItemStack mon) {
		cam(p, mon);
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(nen).add(0, 0.5, 0), Direction.UP, nen, false));
	}

	private static void pha(ServerPlayer p, BlockPos o, ItemStack cu) {
		cam(p, cu);
		p.gameMode.destroyBlock(o);
	}

	private static void duaDat(ServerLevel w, ServerPlayer p, BlockPos o, Block khoi, boolean pha) throws Exception {
		Object dua = duaMoi(w, p);
		Class<?> lop = dua.getClass();
		lop.getField("destroy").setBoolean(dua, pha);
		goiDua(dua, o, khoi);
	}

	private static Object duaMoi(ServerLevel w, ServerPlayer p) throws Exception {
		Class<?> lop = Class.forName("net.nicguzzo.wands.wand.Wand");
		Object dua = lop.getConstructor().newInstance();
		lop.getField("level").set(dua, w);
		lop.getField("player").set(dua, p);
		truong(lop, "creative").setBoolean(dua, true);
		Object[] kieu = Class.forName("net.nicguzzo.wands.wand.WandProps$Mode").getEnumConstants();
		lop.getField("mode").set(dua, kieu[0]);
		return dua;
	}

	private static void goiDua(Object dua, BlockPos o, Block khoi) throws Exception {
		var dat = dua.getClass().getDeclaredMethod("place_block", BlockPos.class, net.minecraft.world.level.block.state.BlockState.class, Item.class,
			Class.forName("net.nicguzzo.wands.wand.BlockAccounting"));
		dat.setAccessible(true);
		dat.invoke(dua, o, khoi.defaultBlockState(), khoi.asItem(), null);
	}

	private static <T extends Entity> T tao(ServerLevel w, EntityType<T> loai, BlockPos o) {
		T e = loai.create(w, EntitySpawnReason.COMMAND);
		e.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
		if (e instanceof Mob m) m.setNoAi(true);
		w.addFreshEntity(e);
		for (String t : List.copyOf(e.entityTags())) if (t.startsWith("dqquai.hang.")) e.removeTag(t);
		return e;
	}

	private static double giet(ServerLevel w, ServerPlayer p, BlockPos o, String the, DamageSource nguon) throws Exception {
		return them(p, Dao.SATPHAT, () -> {
			Mob m = tao(w, EntityTypes.ZOMBIE, o);
			if (the != null) m.addTag(the);
			m.setHealth(0.01f); // MCEndgame tính lại đòn theo chỉ số người đánh: tay không vẫn phải hạ được
			m.hurtServer(w, nguon, 100_000);
		});
	}

	private static void sang(ServerPlayer p, BlockPos goc, int chunk) {
		p.teleportTo(goc.getX() + 16 * chunk + 0.5, goc.getY() + 1, goc.getZ() + 0.5);
		BuocChan.giay(p);
	}

	private static void donVat(ServerLevel w, BlockPos san) {
		w.getEntitiesOfClass(Entity.class, new AABB(san).inflate(12), e -> !(e instanceof Player)).forEach(Entity::discard);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 40, 200, sinh.getZ() + 40);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		var spawn = "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival";
		// ô phá và đặt nằm cạnh chỗ đứng; nen là khối đỡ ngay dưới
		BlockPos nen = san.offset(2, 0, 0), o = nen.above();

		DON.add(buoc(() -> {
			DauViTri.boBen(DauViTri.Cho.cua(w, o));
			NgheStat.dangBat = true;
			TuVi.batKipThu = null;
			TuVi.nhanThu = null;
			DoTuoi.xoaHet();
			CauHinh.doc(DqCuuDao.tepCauHinh());
			DungMay.dat(Set.of(), Set.of());
			CongTac.dat("cuudao", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("cuudao", cu[0]);
			donVat(w, san);
			ServerPlayer p = ai.get();
			if (p == null) return;
			id[0] = p.getUUID();
			p.stopRiding();
			p.getInventory().clearContent();
			TreoMay.ep(id[0], null);
			TuVi.quen(id[0]);
			BuocChan.quen(id[0]);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			TuKiemCuuDaoNen.xoaThongKe(p);
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id[0] + ".json"));
			}
			donVat(w, san);
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = 1; y >= 0; y--) w.setBlock(san.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("cuudao");
			CongTac.dat("cuudao", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) w.setBlock(san.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 18);
			lenhMc(s, spawn);
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		cho(105); // đồ phát lúc vào tới muộn
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			TreoMay.ep(id[0], false);
			p.getInventory().clearContent();
			TuKiemCuuDaoNen.xoaThongKe(p);
			TuVi.khaiMo(p);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			ItemStack cuoc = new ItemStack(Items.IRON_PICKAXE);
			ItemStack mem = new ItemStack(Items.IRON_PICKAXE);
			mem.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
			double[] r = new double[4];
			ItemStack[] dungCu = {cuoc, mem, ItemStack.EMPTY, new ItemStack(Items.IRON_SHOVEL)};
			for (int i = 0; i < 4; i++) {
				ItemStack c = dungCu[i].copy();
				w.setBlock(o, Blocks.DIAMOND_ORE.defaultBlockState(), 18);
				r[i] = them(p, Dao.KHAISON, () -> pha(p, o, c));
			}
			kiem("kim cuong: cuoc sat 8; silk, tay khong, xeng 0", gan(r[0], 8) && r[1] == 0 && r[2] == 0 && r[3] == 0, r[0] + " " + r[1] + " " + r[2] + " " + r[3]);

			sach(p);
			double tuNhien = them(p, Dao.KHAISON, () -> {
				for (int i = 0; i < 20; i++) {
					w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
					pha(p, o, cuoc.copy());
				}
			});
			// đá cuội tự rơi ra chính nó: đặt lại rồi đào không bao giờ ra điểm
			int[] daDat = new int[1];
			double datLai = them(p, Dao.KHAISON, () -> {
				for (int i = 0; i < 20; i++) {
					datKhoi(p, nen, new ItemStack(Items.COBBLESTONE));
					if (w.getBlockState(o).is(Blocks.COBBLESTONE)) daDat[0]++;
					pha(p, o, cuoc.copy());
				}
			});
			kiem("20 da: +1; dat lai da cuoi roi dao: +0", gan(tuNhien, 1) && daDat[0] == 20 && datLai == 0, tuNhien + " " + daDat[0] + " " + datLai);

			sach(p);
			ItemStack lua = new ItemStack(Items.IRON_PICKAXE);
			lua.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
			w.setBlock(o, Blocks.DIAMOND_ORE.defaultBlockState(), 18);
			double silk = them(p, Dao.KHAISON, () -> pha(p, o, lua.copy()));
			double phaThat = them(p, Dao.KHAISON, () -> {
				datKhoi(p, nen, new ItemStack(Items.DIAMOND_ORE));
				pha(p, o, cuoc.copy());
			});
			kiem("silk touch roi dat lai roi pha that: dung mot lan diem", silk == 0 && gan(phaThat, 8), silk + " " + phaThat);

			// nến: bốn cây một ô là bốn lần đặt, một lần phá trả lại cả bốn
			sach(p);
			BlockPos neNen = san.offset(2, 0, 2);
			int[] cay = new int[2];
			double[] nen4 = new double[2];
			for (int lan = 0; lan < 2; lan++) {
				int l = lan;
				nen4[l] = them(p, Dao.KIENTAO, () -> {
					for (int i = 0; i < 4; i++) datKhoi(p, neNen, new ItemStack(Items.CANDLE));
					var st = w.getBlockState(neNen.above());
					cay[l] = st.is(Blocks.CANDLE) ? st.getValue(net.minecraft.world.level.block.CandleBlock.CANDLES) : 0;
					pha(p, neNen.above(), ItemStack.EMPTY);
				});
			}
			kiem("nen 4 cay mot o: chi mot lan diem, dat lai o do +0", cay[0] == 4 && cay[1] == 4 && gan(nen4[0], 0.4) && nen4[1] == 0,
				cay[0] + " " + cay[1] + " " + nen4[0] + " " + nen4[1]);

			// mía, tre, xương rồng: đốt tự mọc có điểm, gốc người đặt thì không, trồng lại vẫn thu được
			sach(p);
			w.setBlock(nen, Blocks.SAND.defaultBlockState(), 18);
			double[] thu = new double[4];
			for (int lan = 0; lan < 2; lan++) {
				datKhoi(p, nen, new ItemStack(Items.CACTUS));
				w.setBlock(o.above(), Blocks.CACTUS.defaultBlockState(), 18); // như cây tự mọc thêm một đốt
				thu[2 * lan] = them(p, Dao.DIENVIEN, () -> pha(p, o.above(), ItemStack.EMPTY));
				thu[2 * lan + 1] = them(p, Dao.DIENVIEN, () -> pha(p, o, ItemStack.EMPTY));
			}
			kiem("xuong rong trong lai: dot moc them co diem, goc dat thi khong", gan(thu[0], 0.1) && thu[1] == 0 && gan(thu[2], 0.1) && thu[3] == 0,
				thu[0] + " " + thu[1] + " " + thu[2] + " " + thu[3]);
			w.setBlock(nen, Blocks.STONE.defaultBlockState(), 18);

			// đũa xây thật của Building Wands: dựng một đũa sáng tạo rồi gọi place_block
			if (FabricLoader.getInstance().getAllMods().stream().anyMatch(m -> m.getMetadata().getName().toLowerCase().contains("wand"))) {
				sach(p);
				double dua = them(p, Dao.KIENTAO, () -> duaDat(w, p, o, Blocks.STONE, false));
				kiem("dua xay that dat mot khoi: +0,1 va moc chay", w.getBlockState(o).is(Blocks.STONE) && gan(dua, 0.1) && NgheViec.DA_CHAY.contains("dua"),
					w.getBlockState(o) + " " + dua + " " + NgheViec.DA_CHAY);
				w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);

				// chế độ phá: không phải đặt, không đóng dấu đặt
				sach(p);
				w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
				double go = them(p, Dao.KIENTAO, () -> duaDat(w, p, o, Blocks.STONE, true));
				kiem("dua che do pha: +0 va khong dong dau dat", w.getBlockState(o).isAir() && go == 0 && !DauViTri.daDat(DauViTri.Cho.cua(w, o)),
					w.getBlockState(o) + " " + go + " " + DauViTri.daDat(DauViTri.Cho.cua(w, o)));

				// phá quặng người đặt bằng đũa gỡ cả dấu ghi đĩa; thay khối cũng vậy
				DauViTri.Cho oDua = DauViTri.Cho.cua(w, o);
				int[] so = new int[2];
				for (boolean thay : new boolean[] {false, true}) {
					sach(p);
					DauViTri.boBen(oDua);
					w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
					so[0] = DauViTri.soBen();
					duaDat(w, p, o, Blocks.ANCIENT_DEBRIS, false);
					boolean co = DauViTri.ben(oDua);
					Object dua2 = duaMoi(w, p);
					dua2.getClass().getField(thay ? "replace" : "destroy").setBoolean(dua2, true);
					goiDua(dua2, o, Blocks.STONE);
					so[1] = DauViTri.soBen();
					kiem("dua " + (thay ? "thay khoi" : "pha") + " quang nguoi dat: go dau ben", co && !DauViTri.ben(oDua) && so[1] == so[0]
						&& (thay ? w.getBlockState(o).is(Blocks.STONE) : w.getBlockState(o).isAir()), co + " " + so[0] + " " + so[1] + " " + w.getBlockState(o));
				}
				// chế độ dùng công cụ: không phải đặt
				sach(p);
				w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
				Object congCu = duaMoi(w, p);
				congCu.getClass().getField("use").setBoolean(congCu, true);
				double dung = them(p, Dao.KIENTAO, () -> NgheViec.duaXay(congCu, o, Items.STONE));
				kiem("dua dung cong cu: +0 va khong dong dau dat", dung == 0 && !DauViTri.daDat(oDua), dung + " " + DauViTri.daDat(oDua));

				// đũa đặt lúc không người đã khai mở nào đang chơi vẫn ghi dấu
				sach(p);
				DauViTri.boBen(DauViTri.Cho.cua(w, o));
				NgheStat.dangBat = false;
				duaDat(w, p, o, Blocks.ANCIENT_DEBRIS, false);
				NgheStat.dangBat = true;
				kiem("dua dat luc khong ai khai mo: van ghi dau ben", DauViTri.ben(DauViTri.Cho.cua(w, o)), w.getBlockState(o));
				DauViTri.boBen(DauViTri.Cho.cua(w, o));
				w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			} else LOG.info("[Thu] bo qua cuudao-nguon: khong co Building Wands");
		});
		if (FabricLoader.getInstance().isModLoaded("veinminer")) lam(() -> LOG.info("[Thu] bo qua cuudao-nguon: Veinminer can phim kich hoat cua client"));
		else lam(() -> LOG.info("[Thu] bo qua cuudao-nguon: khong co Veinminer"));
		cho(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			double[] r = new double[2];
			int[] tuoi = {7, 3};
			for (int i = 0; i < 2; i++) {
				w.setBlock(nen, Blocks.FARMLAND.defaultBlockState(), 18);
				w.setBlock(o, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, tuoi[i]), 18);
				r[i] = them(p, Dao.DIENVIEN, () -> pha(p, o, ItemStack.EMPTY));
			}
			double[] kt = new double[1];
			double gieo = them(p, Dao.DIENVIEN, () -> kt[0] = them(p, Dao.KIENTAO, () -> datKhoi(p, nen, new ItemStack(Items.WHEAT_SEEDS))));
			boolean moc = w.getBlockState(o).is(Blocks.WHEAT);
			kiem("lua tuoi 7: +0,3; tuoi 3: +0; gieo hat: +0", gan(r[0], 0.3) && r[1] == 0 && moc && gieo == 0 && kt[0] == 0, r[0] + " " + r[1] + " " + gieo + " " + kt[0] + " " + moc);
			w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			w.setBlock(nen, Blocks.STONE.defaultBlockState(), 18);
		});
		cho(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			double[] kt = new double[1];
			double dv = them(p, Dao.DIENVIEN, () -> kt[0] = them(p, Dao.KIENTAO, () -> {
				p.awardStat(Stats.BLOCK_MINED.get(Blocks.WHEAT), 1);
				p.awardStat(Stats.ITEM_USED.get(Items.DIRT), 1);
			}));
			kiem("gat khong su kien roi ITEM_USED cung nhip: Dien Vien +0,3, Kien Tao +0", gan(dv, 0.3) && kt[0] == 0, dv + " " + kt[0]);
		});
		cho(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			double[] r = new double[2];
			// mười ô khác nhau: đặt hết rồi mới phá, sau đó đặt lại đúng mười ô đó
			List<BlockPos> muoi = new ArrayList<>();
			for (int z = -4; z <= 4; z++) muoi.add(san.offset(2, 0, z));
			muoi.add(san.offset(3, 0, 0));
			for (int lan = 0; lan < 2; lan++) {
				r[lan] = them(p, Dao.KIENTAO, () -> {
					for (BlockPos n : muoi) datKhoi(p, n, new ItemStack(Items.BRICKS));
					for (BlockPos n : muoi) pha(p, n.above(), new ItemStack(Items.IRON_PICKAXE));
				});
			}
			kiem("10 gach: +4; pha va dat lai: +0", gan(r[0], 4) && r[1] == 0, r[0] + " " + r[1]);

			double khoai = them(p, Dao.HOATHUC, () -> p.awardStat(Stats.ITEM_CRAFTED.get(Items.BAKED_POTATO), 8));
			// Blockus ép bánh quy thành khối rồi tháo lại được, nên có mod này thì bánh quy không tính
			double quy = them(p, Dao.HOATHUC, () -> p.awardStat(Stats.ITEM_CRAFTED.get(Items.COOKIE), 8));
			boolean ep = FabricLoader.getInstance().isModLoaded("blockus");
			double bien = them(p, Dao.HOATHUC, () -> {
				for (int i = 0; i < 10; i++) {
					p.awardStat(Stats.ITEM_CRAFTED.get(Items.DRIED_KELP_BLOCK), 1);
					p.awardStat(Stats.ITEM_CRAFTED.get(Items.DRIED_KELP), 9);
				}
			});
			kiem("8 khoai nuong: +4; rong bien kho va banh quy thao nguoc: +0", gan(khoai, 4) && bien == 0 && gan(quy, ep ? 0 : 4), khoai + " " + bien + " " + quy);

			sach(p);
			var ca = Stats.CUSTOM.get(Stats.FISH_CAUGHT);
			BlockPos cho = p.blockPosition();
			double dau = them(p, Dao.NGUAN, () -> p.awardStat(ca, 1));
			for (int i = 0; i < 125; i++) p.awardStat(ca, 1);
			double met = them(p, Dao.NGUAN, () -> p.awardStat(ca, 1));
			p.teleportTo(cho.getX() + 128.5, cho.getY(), cho.getZ() + 0.5);
			double moi = them(p, Dao.NGUAN, () -> p.awardStat(ca, 1));
			p.teleportTo(cho.getX() + 0.5, cho.getY(), cho.getZ() + 0.5);
			kiem("ben met thi giam, sang ben khac lai du 4", gan(dau, 4) && met < 4 && gan(moi, 4), dau + " " + met + " " + moi);

			sach(p);
			double sinhSan = them(p, Dao.NGUTHU, () -> {
				Animal a = (Animal) tao(w, EntityTypes.COW, san.offset(-2, 1, 0)), b = (Animal) tao(w, EntityTypes.COW, san.offset(-2, 1, 1));
				a.setInLove(p);
				a.spawnChildFromBreeding(w, b);
			});
			double thuan = them(p, Dao.NGUTHU, () -> ((TamableAnimal) tao(w, EntityTypes.WOLF, san.offset(-3, 1, 0))).tame(p));
			kiem("bo sinh san +4 mot lan; thuan soi +15", gan(sinhSan, 4) && gan(thuan, 15), sinhSan + " " + thuan);
			donVat(w, san);

			sach(p);
			p.setExperienceLevels(100);
			int[] gia = new int[1];
			Viec ghep = () -> {
				AnvilMenu m = new AnvilMenu(0, p.getInventory(), ContainerLevelAccess.create(w, o));
				ItemStack a = new ItemStack(Items.IRON_PICKAXE);
				a.setDamageValue(100);
				m.getSlot(0).set(a);
				m.getSlot(1).set(a.copy());
				m.createResult();
				gia[0] = m.getCost();
				m.getSlot(2).onTake(p, m.getSlot(2).getItem().copy());
			};
			double deGhep = them(p, Dao.PHUKHI, ghep);
			int k = gia[0];
			double doiTen = them(p, Dao.PHUKHI, () -> {
				AnvilMenu m = new AnvilMenu(0, p.getInventory(), ContainerLevelAccess.create(w, o));
				m.getSlot(0).set(new ItemStack(Items.IRON_PICKAXE));
				m.setItemName("Ten moi");
				m.createResult();
				m.getSlot(2).onTake(p, m.getSlot(2).getItem().copy());
			});
			p.setGameMode(GameType.CREATIVE);
			double sangTao = them(p, Dao.PHUKHI, ghep);
			p.setGameMode(GameType.SURVIVAL);
			kiem("de: ghep +k, doi ten +0, sang tao +0", k > 0 && gan(deGhep, k) && doiTen == 0 && sangTao == 0, k + " " + deGhep + " " + doiTen + " " + sangTao);

			sach(p);
			p.setExperienceLevels(100);
			double phep = them(p, Dao.PHUKHI, () -> p.onEnchantmentPerformed(new ItemStack(Items.IRON_PICKAXE), 3));
			kiem("ban phu phep dong 3: +12", gan(phep, 12), phep);

			sach(p);
			BlockPos q = san.offset(0, 1, 3);
			DamageSource tay = w.damageSources().playerAttack(p);
			double thuong = giet(w, p, q, null, tay), long_ = giet(w, p, q, "quantri.spawner", tay), boss = giet(w, p, q, "dqboss.x", tay);
			kiem("zombie +3, quai long +0,6, the dqboss +0", gan(thuong, 3) && gan(long_, 0.6) && boss == 0, thuong + " " + long_ + " " + boss);
			TamableAnimal soi = (TamableAnimal) tao(w, EntityTypes.WOLF, san.offset(-3, 1, 0));
			soi.tame(p);
			double boiSoi = giet(w, p, q, null, w.damageSources().mobAttack(soi));
			LOG.info("[Thu] ghi nhan cuudao-nguon: zombie do soi nha giet cho chu {} diem", boiSoi);
			donVat(w, san);

			sach(p);
			CauHinh.tranPhutDao = 40;
			CauHinh.tranPhutTong = 60;
			for (int i = 0; i < 60; i++) TuVi.cong(p, Dao.SATPHAT, "day", 1, false);
			double ha = them(p, Dao.SATPHAT, () -> SuKien.bossHa("moc_tinh", Set.of(id[0]), Set.of(), false));
			kiem("boss ha: +200 ke ca khi tran phut da day", gan(ha, 200), ha);
		});
		cho(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			BlockPos goc = p.blockPosition().below();
			BuocChan.quen(id[0]);
			BuocChan.giay(p);
			double di = them(p, Dao.VIENDU, () -> {
				for (int i = 1; i <= 10; i++) sang(p, goc, i);
			});
			double ve = them(p, Dao.VIENDU, () -> {
				for (int i = 9; i >= 0; i--) sang(p, goc, i);
			});
			double xaTit = them(p, Dao.VIENDU, () -> sang(p, goc, 32));
			kiem("10 chunk moi +10; quay lai +0; dich chuyen 500 khoi +0", gan(di, 10) && ve == 0 && xaTit == 0, di + " " + ve + " " + xaTit);

			Entity xe = tao(w, EntityTypes.MINECART, san.offset(-2, 1, -2));
			sang(p, goc, 0);
			BuocChan.quen(id[0]);
			BuocChan.giay(p);
			p.startRiding(xe, true, false);
			double[] thu = new double[1];
			double xeMo = them(p, Dao.VIENDU, () -> thu[0] = them(p, Dao.NGUTHU, () -> {
				for (int i = 1; i <= 3; i++) {
					xe.snapTo(goc.getX() + 16 * i + 0.5, goc.getY() + 1, goc.getZ() + 0.5, 0, 0);
					xe.positionRider(p);
					BuocChan.giay(p);
				}
			}));
			boolean dangXe = p.getVehicle() == xe;
			p.stopRiding();
			kiem("ngoi xe mo +0", dangXe && xeMo == 0 && thu[0] == 0, dangXe + " " + xeMo + " " + thu[0]);

			sang(p, goc, 0);
			BuocChan.quen(id[0]);
			BuocChan.giay(p);
			double[] boi = new double[1];
			double diBo = them(p, Dao.VIENDU, () -> boi[0] = them(p, Dao.NGUAN, () -> {
				for (int i = 1; i <= 3; i++) {
					p.setSwimming(true);
					sang(p, goc, i);
				}
			}));
			p.setSwimming(false);
			sang(p, goc, 0);
			kiem("boi: vao Ngu An, khong vao Vien Du", gan(boi[0], 3) && diBo == 0, boi[0] + " " + diBo);
			donVat(w, san);

		});
		// ---- vòng «đặt rồi lấy lại» và ITEM_USED không đặt khối ----
		cho(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			ItemStack cuoc = new ItemStack(Items.DIAMOND_PICKAXE);
			DauViTri.boBen(DauViTri.Cho.cua(w, o));
			w.setBlock(o, Blocks.ANCIENT_DEBRIS.defaultBlockState(), 18);
			double tuNhien = them(p, Dao.KHAISON, () -> pha(p, o, cuoc.copy()));
			double datLai = them(p, Dao.KHAISON, () -> {
				for (int i = 0; i < 3; i++) {
					datKhoi(p, nen, new ItemStack(Items.ANCIENT_DEBRIS));
					pha(p, o, cuoc.copy());
				}
			});
			kiem("manh vo co dai: tu nhien +20, dat roi dao lai +0", gan(tuNhien, 20) && datLai == 0, tuNhien + " " + datLai);

			sach(p);
			w.setBlock(nen, Blocks.SAND.defaultBlockState(), 18);
			w.setBlock(o, Blocks.CACTUS.defaultBlockState(), 18);
			double moc = them(p, Dao.DIENVIEN, () -> pha(p, o, ItemStack.EMPTY));
			boolean[] co = new boolean[1];
			double trong = them(p, Dao.DIENVIEN, () -> {
				datKhoi(p, nen, new ItemStack(Items.CACTUS));
				co[0] = w.getBlockState(o).is(Blocks.CACTUS);
				pha(p, o, ItemStack.EMPTY);
			});
			kiem("xuong rong: moc san +0,1, vua dat roi pha +0", gan(moc, 0.1) && co[0] && trong == 0, moc + " " + co[0] + " " + trong);
			w.setBlock(nen, Blocks.STONE.defaultBlockState(), 18);

			sach(p);
			boolean[] tuyet = new boolean[1];
			double bot = them(p, Dao.KIENTAO, () -> {
				datKhoi(p, nen, new ItemStack(Items.POWDER_SNOW_BUCKET));
				tuyet[0] = w.getBlockState(o).is(Blocks.POWDER_SNOW);
			});
			kiem("xo tuyet bot: do ra khong tinh la xay", tuyet[0] && bot == 0, tuyet[0] + " " + bot);

			sach(p);
			// mỗi ca phải thật sự ghi ITEM_USED, không thì câu kiểm không đo gì
			Item[] mon = {Items.COBBLESTONE, Items.MOSS_BLOCK, Items.GLOW_BERRIES};
			int[] dung = new int[3];
			double nhoi = them(p, Dao.KIENTAO, () -> {
				for (int i = 0; i < 3; i++) {
					int truocDung = p.getStats().getValue(Stats.ITEM_USED.get(mon[i]));
					cam(p, new ItemStack(mon[i], 4));
					if (i < 2) {
						w.setBlock(o, (i == 0 ? Blocks.DECORATED_POT : Blocks.COMPOSTER).defaultBlockState(), 18);
						p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false));
					} else p.getMainHandItem().finishUsingItem(w, p);
					dung[i] = p.getStats().getValue(Stats.ITEM_USED.get(mon[i])) - truocDung;
				}
			});
			kiem("binh gom, thung u, an qua: co ITEM_USED ma khong ra diem xay", dung[0] == 1 && dung[1] == 1 && dung[2] == 1 && nhoi == 0,
				dung[0] + " " + dung[1] + " " + dung[2] + " " + nhoi);
			w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
		});
		if (FabricLoader.getInstance().isModLoaded("farmersdelight")) {
			cho(2);
			lam(() -> {
				w.setBlock(o, BuiltInRegistries.BLOCK.getValue(Identifier.parse("farmersdelight:cooking_pot")).defaultBlockState(), 18);
				lenhMc(s, "data merge block " + o.getX() + " " + o.getY() + " " + o.getZ() + " {Inventory:{Items:[{Slot:6b,id:\"farmersdelight:beef_stew\",count:4}]},Container:{id:\"minecraft:bowl\",count:1}}");
			});
			cho(5);
			lam(() -> {
				ServerPlayer p = ai.get();
				sach(p);
				cam(p, new ItemStack(Items.BOWL));
				double muc = them(p, Dao.HOATHUC, () -> p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND,
					new BlockHitResult(Vec3.atCenterOf(o), Direction.UP, o, false)));
				kiem("muc noi bang bat qua duong that: +0,5", gan(muc, 0.5) && NgheViec.DA_CHAY.contains("noi"), muc + " " + NgheViec.DA_CHAY + " bat " + p.getMainHandItem() + " noi " + (w.getBlockEntity(o) == null ? w.getBlockState(o) : w.getBlockEntity(o).saveWithoutMetadata(w.registryAccess())));
				w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			});
		} else lam(() -> LOG.info("[Thu] bo qua cuudao-nguon: khong co Farmers Delight"));
		// ---- đũa trong tay, gỗ bí dưa, ô vừa phá ----
		cho(2);
		lam(() -> {
			ServerPlayer p = ai.get();
			sach(p);
			Item dua = BuiltInRegistries.ITEM.getValue(Identifier.parse("wands:iron_wand"));
			var chat = Stats.BLOCK_MINED.get(Blocks.OAK_LOG);
			cam(p, new ItemStack(dua));
			double cam = them(p, Dao.DIENVIEN, () -> p.awardStat(chat, 1)); // đúng như đũa phá: chỉ ghi thống kê
			cam(p, new ItemStack(Items.IRON_AXE));
			double riu = them(p, Dao.DIENVIEN, () -> p.awardStat(chat, 1)); // mod chặt cả cây cũng chỉ ghi thống kê
			kiem("pha khi cam dua: +0; cam riu khong qua su kien: +0,25", dua != Items.AIR && cam == 0 && gan(riu, 0.25), dua + " " + cam + " " + riu);

			ItemStack lua = new ItemStack(Items.IRON_AXE);
			lua.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
			Item[] mon = {Items.OAK_LOG, Items.PUMPKIN, Items.MELON};
			Block[] khoi = {Blocks.OAK_LOG, Blocks.PUMPKIN, Blocks.MELON};
			double[] diem = {0.25, 0.5, 0.5};
			for (int i = 0; i < 3; i++) {
				int l = i;
				sach(p);
				w.setBlock(o, khoi[i].defaultBlockState(), 18);
				double moc = them(p, Dao.DIENVIEN, () -> pha(p, o, new ItemStack(Items.IRON_AXE)));
				boolean[] co = new boolean[1];
				double dat = them(p, Dao.DIENVIEN, () -> {
					datKhoi(p, nen, new ItemStack(mon[l]));
					co[0] = w.getBlockState(o).is(khoi[l]);
					pha(p, o, lua.copy());
				});
				kiem("moc san pha thuong co diem, nguoi dat pha bang riu silk touch +0: " + mon[i], gan(moc, diem[i]) && co[0] && dat == 0, moc + " " + co[0] + " " + dat);
			}
			sach(p);
			w.setBlock(o, Blocks.MELON.defaultBlockState(), 18);
			double duaLua = them(p, Dao.DIENVIEN, () -> pha(p, o, lua.copy()));
			kiem("dua moc san dao silk touch tra lai ca qua: +0", duaLua == 0, duaLua);

			// đặt vào ô vừa phá khối tự nhiên: dấu phá (không phải dấu đặt) chặn
			sach(p);
			w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
			pha(p, o, new ItemStack(Items.IRON_PICKAXE));
			double vuaPha = them(p, Dao.KIENTAO, () -> datKhoi(p, nen, new ItemStack(Items.BRICKS)));
			boolean nam = w.getBlockState(o).is(Blocks.BRICKS);
			BlockPos khac = san.offset(2, 0, -2);
			double chuaDung = them(p, Dao.KIENTAO, () -> datKhoi(p, khac, new ItemStack(Items.BRICKS)));
			kiem("o vua pha khoi tu nhien: dat lai +0; o chua ai dung +0,4", nam && vuaPha == 0 && gan(chuaDung, 0.4), nam + " " + vuaPha + " " + chuaDung);
			w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
			w.setBlock(khac.above(), Blocks.AIR.defaultBlockState(), 18);

			// đốt do người đặt đã bị phá: đốt TỰ MỌC lại đúng ô đó có điểm
			sach(p);
			w.setBlock(nen, Blocks.SAND.defaultBlockState(), 18);
			datKhoi(p, nen, new ItemStack(Items.CACTUS));
			datKhoi(p, o, new ItemStack(Items.CACTUS));
			boolean cao = w.getBlockState(o.above()).is(Blocks.CACTUS);
			double nguoi = them(p, Dao.DIENVIEN, () -> pha(p, o.above(), ItemStack.EMPTY));
			w.setBlock(o.above(), Blocks.CACTUS.defaultBlockState(), 18);
			double lai = them(p, Dao.DIENVIEN, () -> pha(p, o.above(), ItemStack.EMPTY));
			kiem("dot nguoi dat +0, dot tu moc lai dung o do +0,1", cao && nguoi == 0 && gan(lai, 0.1), cao + " " + nguoi + " " + lai);
			pha(p, o, ItemStack.EMPTY);
			w.setBlock(nen, Blocks.STONE.defaultBlockState(), 18);
		});
		// ---- chuột phải thật của Right Click Harvest trên mía, xương rồng ----
		if (FabricLoader.getInstance().isModLoaded("rightclickharvest")) {
			cho(2);
			lam(() -> {
				ServerPlayer p = ai.get();
				BlockPos nuoc = nen.offset(0, 0, 1);
				for (Block cay : new Block[] {Blocks.SUGAR_CANE, Blocks.CACTUS}) {
					sach(p);
					w.setBlock(o.above(), Blocks.AIR.defaultBlockState(), 18);
					w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
					w.setBlock(nen, Blocks.SAND.defaultBlockState(), 18);
					if (cay == Blocks.SUGAR_CANE) w.setBlock(nuoc, Blocks.WATER.defaultBlockState(), 18);
					datKhoi(p, nen, new ItemStack(cay.asItem()));
					datKhoi(p, o, new ItemStack(cay.asItem()));
					boolean cao = w.getBlockState(o).is(cay) && w.getBlockState(o.above()).is(cay);
					Viec gat = () -> {
						cam(p, ItemStack.EMPTY);
						p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND,
							new BlockHitResult(Vec3.atCenterOf(o).add(0.5, 0, 0), Direction.EAST, o, false));
					};
					double nguoi = them(p, Dao.DIENVIEN, gat);
					boolean matNguoi = w.getBlockState(o.above()).isAir();
					w.setBlock(o.above(), cay.defaultBlockState(), 18); // như cây tự mọc lại đúng ô đó
					double moc = them(p, Dao.DIENVIEN, gat);
					boolean matMoc = w.getBlockState(o.above()).isAir();
					kiem("chuot phai gat: dot nguoi dat +0, dot tu moc +0,1: " + BuiltInRegistries.BLOCK.getKey(cay).getPath(),
						cao && matNguoi && matMoc && nguoi == 0 && gan(moc, 0.1), cao + " " + matNguoi + " " + nguoi + " " + matMoc + " " + moc);
					w.setBlock(o.above(), Blocks.AIR.defaultBlockState(), 18);
					w.setBlock(o, Blocks.AIR.defaultBlockState(), 18);
					w.setBlock(nuoc, Blocks.STONE.defaultBlockState(), 18);
					w.setBlock(nen, Blocks.STONE.defaultBlockState(), 18);
					donVat(w, san);
				}
			});
		} else lam(() -> LOG.info("[Thu] bo qua cuudao-nguon: khong co Right Click Harvest"));
		// rương công trình đi đúng đường người chơi mở: Lootr chặn unpackLootTable và đổ đồ riêng cho từng người lúc mở
		BlockPos hom = san.offset(3, 1, 3);
		lam(() -> {
			sach(ai.get());
			w.setBlock(hom, Blocks.CHEST.defaultBlockState(), 18);
			((RandomizableContainer) w.getBlockEntity(hom)).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			cam(p, ItemStack.EMPTY);
			Viec moRa = () -> {
				p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(hom), Direction.UP, hom, false));
				p.closeContainer();
			};
			double mo = them(p, Dao.VIENDU, moRa);
			double moLai = them(p, Dao.VIENDU, moRa);
			kiem("ruong cong trinh +15, mo lai +0", gan(mo, 15) && moLai == 0, mo + " " + moLai + " " + w.getBlockState(hom));
			if (w.getBlockEntity(hom) instanceof Container c) c.clearContent();

			List<String> can = List.of("stat", "de", "phep", "sinh", "thuan", "ruong", "dat", "kiep");
			kiem("moc da chay that qua duong cua game", NgheViec.DA_CHAY.containsAll(can), NgheViec.DA_CHAY);

			uocTinh();
		});
		lam(TuKiemCuuDaoNguon::sangDon);
	}

	/** Điểm mỗi giờ theo trọng số đang dùng và nhịp làm giả định; chỉ để người điều phối đối chiếu với SoDo, chưa tính độ tươi và trần. */
	private static void uocTinh() {
		Object[][] bang = {
			{Dao.KHAISON, "kimcuong", 30, "sat", 200, "than", 250, "da", 3000},
			{Dao.SATPHAT, "quai", 250, "hang", 15},
			{Dao.VIENDU, "di", 900, "ruong", 6},
			{Dao.KIENTAO, "dat", 2000},
			{Dao.DIENVIEN, "cay", 2000, "go", 600},
			{Dao.HOATHUC, "mon", 1600},
			{Dao.NGUAN, "ca", 150, "boi", 100},
			{Dao.NGUTHU, "sinh", 120, "thuan", 4, "cuoi", 300},
			{Dao.PHUKHI, "ban", 60, "de", 300},
		};
		for (Object[] dong : bang) {
			Dao d = (Dao) dong[0];
			double t = 0;
			for (int i = 1; i < dong.length; i += 2) t += CauHinh.diem(d, (String) dong[i]) * (int) dong[i + 1];
			LOG.info("[Thu] uoc tinh cuudao-nguon: {} {} diem/gio", d.ma, Math.round(t));
		}
	}
}
