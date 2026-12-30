package dqtoiuu;

import dqchung.CongTac;
import dqchung.DungMay;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import noobanidus.mods.lootr.common.api.LootrAPI;
import noobanidus.mods.lootr.common.api.data.ILootrContainerInstance;

/** Bộ tự kiểm, chỉ có trên server thử: lệnh console dqtoiuu-tukiem (chạy lúc chưa ai online), kết quả ở log, dòng [Thu]. */
final class TuKiemToiUu {
	private static int dat;
	private static int hong;

	private TuKiemToiUu() {}

	/** Phép thử cần qua nhiều tick: mỗi tick chạy một bước. */
	/** Mức van lúc mod vừa nạp, trước mọi nhịp và mọi bộ tự kiểm. */
	private static final double LUC_BAT = DqToiUu.muc();
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();

	private interface Buoc {
		void chay() throws Exception;
	}

	static void khoiDong() {
		if (!"local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"))) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			Buoc b = VIEC.poll();
			if (b == null) return;
			try {
				b.chay();
			} catch (Throwable e) {
				hong++;
				DqToiUu.LOG.error("[Thu] HONG: nem loi", e);
			}
		});
		// bật tắt ba chỗ tối ưu giữa lúc đang đo, để so trên cùng một thế giới cùng đàn quái
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			var goc = Commands.literal("dqtoiuu-nhanh").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS));
			for (String viec : new String[] {"bat", "tat"}) goc.then(Commands.literal(viec).executes(c -> {
				CongTac.dat("toiuu", viec.equals("bat"));
				c.getSource().sendSuccess(() -> Component.literal("toiuu " + CongTac.bat("toiuu")), false);
				return 1;
			}));
			d.register(goc);
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dqtoiuu-tukiem")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				MinecraftServer s = c.getSource().getServer();
				VIEC.add(() -> thuVan(s));
				VIEC.add(() -> dungMay(s));
				VIEC.add(() -> oDangCam(s));
				VIEC.add(() -> {
					boolean giuTam = s.overworld().setChunkForced(0, 0, true);
					choQuai(s, s.getTickCount() + 200, giuTam);
				});
				VIEC.add(TuKiemToiUu::khoKhuon);
				VIEC.add(() -> thuaLuot(s.overworld()));
				VIEC.add(() -> doNam(s.overworld()));
				int han = s.getTickCount() + 1200;
				VIEC.add(() -> gopDo(s, han));
				chanSap(s);
				if (co("enderzoology")) VIEC.add(() -> cungThu(s.overworld()));
				if (co("lootr")) VIEC.add(() -> nhipLootr(s.overworld()));
				if (co("lost_relics")) bua(s.overworld());
				VIEC.add(() -> DqToiUu.LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong));
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	/** Kho khuôn: có và lành thì dùng; thiếu, hỏng, tắt công tắc hay kho của bản game khác thì phải ra đúng kết quả của game. */
	private static void khoKhuon() throws Exception {
		var that = KhoKhuon.kho;
		boolean khoa = CongTac.bat("toiuu.khuon");
		CompoundTag lanh = khuonThu(1), hong2 = khuonThu(2), thieu = khuonThu(3), game = khuonThu(100), nang = khuonThu(200);
		var tep = java.nio.file.Files.createTempFile("khuon-thu", ".zip");
		var tepCu = java.nio.file.Files.createTempFile("khuon-cu", ".zip");
		try {
			var b = new java.io.ByteArrayOutputStream();
			NbtIo.writeCompressed(nang, b);
			java.util.Map<String, byte[]> muc = Map.of(KhoKhuon.tenCua(lanh), b.toByteArray(), KhoKhuon.tenCua(hong2), java.util.Arrays.copyOf(b.toByteArray(), b.size() / 2));
			for (var t : List.of(tep, tepCu)) try (var z = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(t))) {
				for (var e : muc.entrySet()) {
					z.putNextEntry(new java.util.zip.ZipEntry(t == tep ? e.getKey() : "1" + e.getKey().substring(e.getKey().indexOf('-'))));
					z.write(e.getValue());
					z.closeEntry();
				}
			}
			KhoKhuon.kho = KhoKhuon.mo(tep);
			CongTac.dat("toiuu.khuon", true);
			kiem("kho khuon: khuon co trong kho thi lay ban nang cap san", KhoKhuon.nangCap(lanh, 100, () -> game).equals(nang), "");
			kiem("kho khuon: muc trong kho bi cut thi ra ket qua cua game", KhoKhuon.nangCap(hong2, 100, () -> game) == game, "");
			kiem("kho khuon: khuon khong co trong kho thi ra ket qua cua game", KhoKhuon.nangCap(thieu, 100, () -> game) == game, "");
			kiem("kho khuon: khuon da dung ban thi khong dung kho", KhoKhuon.nangCap(lanh, Integer.MAX_VALUE, () -> game) == game, "");
			CongTac.dat("toiuu.khuon", false);
			kiem("kho khuon: tat cong tac thi nhu game goc", KhoKhuon.nangCap(lanh, 100, () -> game) == game, "");
			kiem("kho khuon: kho cua ban game khac thi khong nhan", KhoKhuon.mo(tepCu) == null, "");
		} finally {
			if (KhoKhuon.kho != that && KhoKhuon.kho != null) KhoKhuon.kho.close();
			KhoKhuon.kho = that;
			CongTac.dat("toiuu.khuon", khoa);
			java.nio.file.Files.deleteIfExists(tep);
			java.nio.file.Files.deleteIfExists(tepCu);
		}
		int[] xay = {0};
		DqToiUu.trongHan(java.util.stream.IntStream.range(0, 50).boxed(), 5_000_000).forEach(i -> {
			xay[0]++;
			long han = System.nanoTime() + 2_000_000;
			while (System.nanoTime() < han) Thread.onSpinWait();
		});
		int[] cham = {0};
		DqToiUu.trongHan(java.util.stream.Stream.of(1, 2, 3), 5_000_000).forEach(i -> {
			cham[0]++;
			long han = System.nanoTime() + 10_000_000;
			while (System.nanoTime() < han) Thread.onSpinWait();
		});
		kiem("Roguelike: moi nhip chi xay trong 5 ms roi nghi", xay[0] >= 2 && xay[0] <= 4, xay[0] + "/50 phong");
		kiem("Roguelike: phong nang hon ca han thi van xay mot phong moi nhip, khong dung hinh", cham[0] == 1, cham[0]);
	}

	private static CompoundTag khuonThu(int so) {
		CompoundTag t = new CompoundTag();
		t.putInt("so", so);
		t.putString("chu", "khuon thu ".repeat(40) + so);
		return t;
	}

	private static boolean co(String mod) {
		boolean c = FabricLoader.getInstance().isModLoaded(mod);
		if (!c) DqToiUu.LOG.warn("[Thu] BO QUA: khong co mod {}", mod);
		return c;
	}

	/** Con vật, khối ném lỗi giữa tick: server không sập, quái hoang bị bỏ, vật của người chơi chỉ nghỉ rồi thử lại. */
	private static void chanSap(MinecraftServer s) {
		int[] n = new int[4];
		LivingEntity[] con = new LivingEntity[3];
		net.minecraft.world.level.block.entity.TickingBlockEntity[] khoi = new net.minecraft.world.level.block.entity.TickingBlockEntity[1];
		BlockPos cho = new BlockPos(8, 200, 8);
		VIEC.add(() -> {
			ServerLevel w = s.overworld();
			ChanSap.quen();
			con[0] = new net.minecraft.world.entity.monster.zombie.Zombie(w) {
				@Override public void tick() {
					n[0]++;
					throw new IllegalStateException("thu chan sap: quai hoang");
				}
			};
			con[1] = new net.minecraft.world.entity.monster.zombie.Zombie(w) {
				@Override public void tick() {
					n[1]++;
					throw new NoSuchMethodError("thu chan sap: quai co ten");
				}
			};
			con[1].setCustomName(Component.literal("Thu"));
			con[2] = new net.minecraft.world.entity.monster.zombie.Zombie(w) {
				@Override public void tick() {
					throw new IllegalStateException("boc ngoai", new OutOfMemoryError("thu chan sap: het bo nho"));
				}
			};
			for (LivingEntity e : con) e.setPos(cho.getX(), cho.getY(), cho.getZ());
			w.tickNonPassenger(con[0]);
			kiem("chan sap: quai hoang nem loi thi bi bo, server chay tiep", n[0] == 1 && con[0].isRemoved() && con[0].entityTags().contains(ChanSap.THE), n[0] + " " + con[0].isRemoved());
			w.tickNonPassenger(con[1]);
			w.tickNonPassenger(con[1]);
			kiem("chan sap: con co ten khong bi xoa, dang nghi thi khong tick", n[1] == 1 && !con[1].isRemoved(), n[1] + " " + con[1].isRemoved());
			boolean nem = false;
			try {
				w.tickNonPassenger(con[2]);
			} catch (IllegalStateException e) {
				nem = true;
			}
			kiem("chan sap: het bo nho thi van nem nhu game goc", nem && !con[2].isRemoved(), nem);
			// con vật bị cưỡi: lỗi của nó thì người cưỡi được thả xuống, lỗi của người cưỡi thì không đổ cho nó
			boolean[] loiXe = {true};
			var ngua = new net.minecraft.world.entity.animal.pig.Pig(EntityTypes.PIG, w) {
				@Override public void tick() {
					if (loiXe[0]) throw new IllegalStateException("thu chan sap: con vat bi cuoi");
				}
			};
			var nguoi = FakePlayer.get(w);
			ngua.setPos(cho.getX(), cho.getY(), cho.getZ());
			nguoi.setPos(cho.getX(), cho.getY(), cho.getZ());
			boolean len = cuoi(nguoi, ngua);
			w.tickNonPassenger(ngua);
			kiem("chan sap: con vat bi loi thi tha nguoi cuoi xuong, con vat con nguyen", len && !nguoi.isPassenger() && !ngua.isRemoved() && ChanSap.nghi(ngua), len + " " + nguoi.isPassenger());
			cuoi(nguoi, ngua);
			w.tickNonPassenger(ngua);
			kiem("chan sap: leo len con dang nghi thi cung duoc tha xuong", !nguoi.isPassenger() && !ngua.isVehicle(), nguoi.isPassenger());
			var cuaNguoi = new IllegalStateException("thu chan sap: loi cua nguoi choi");
			var xe = EntityTypes.PIG.create(w, EntitySpawnReason.COMMAND);
			kiem("chan sap: loi cua nguoi choi nem tiep nhu game goc, khong do cho con vat", !ChanSap.nhan(nguoi, cuaNguoi) && !ChanSap.nhan(xe, cuaNguoi) && !ChanSap.nghi(xe), "");
			// thú cưỡi ném lỗi lúc đặt chỗ ngồi: lỗi nổ ra trong tick của người cưỡi
			var xeHong = new net.minecraft.world.entity.animal.pig.Pig(EntityTypes.PIG, w) {
				@Override protected void positionRider(net.minecraft.world.entity.Entity k, MoveFunction f) {
					if (loiXe[0]) throw new IllegalStateException("thu chan sap: con vat dat cho ngoi");
				}
			};
			xeHong.setPos(cho.getX(), cho.getY(), cho.getZ());
			loiXe[0] = false;
			boolean len2 = cuoi(nguoi, xeHong);
			loiXe[0] = true;
			w.tickNonPassenger(xeHong);
			kiem("chan sap: con vat loi trong luot cua nguoi cuoi thi nguoi cuoi duoc tha xuong, server chay tiep", len2 && !nguoi.isPassenger() && !xeHong.isRemoved(), len2 + " " + nguoi.isPassenger());
			var chunk = w.getChunkAt(cho);
			w.setBlockAndUpdate(cho, Blocks.FURNACE.defaultBlockState());
			var be = w.getBlockEntity(cho);
			net.minecraft.world.level.block.entity.BlockEntityTicker<net.minecraft.world.level.block.entity.BlockEntity> hong = (a, b, c, d) -> {
				n[2]++;
				throw new IllegalArgumentException("thu chan sap: khoi");
			};
			var tao = Class.forName("net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity").getDeclaredConstructors()[0];
			tao.setAccessible(true);
			khoi[0] = (net.minecraft.world.level.block.entity.TickingBlockEntity) tao.newInstance(chunk, be, hong);
			n[3] = s.getTickCount();
		});
		VIEC.add(() -> choKhoi(s, cho, khoi, n));
		VIEC.add(() -> hetNghi(s, con[1], n, s.getTickCount() + ChanSap.NGHI + 5));
	}

	/** FakePlayer không chịu cưỡi, nên đặt thẳng lên lưng. */
	private static boolean cuoi(net.minecraft.world.entity.Entity nguoi, net.minecraft.world.entity.Entity xe) throws ReflectiveOperationException {
		var o = net.minecraft.world.entity.Entity.class.getDeclaredField("vehicle");
		var h = net.minecraft.world.entity.Entity.class.getDeclaredMethod("addPassenger", net.minecraft.world.entity.Entity.class);
		o.setAccessible(true);
		h.setAccessible(true);
		o.set(nguoi, xe);
		h.invoke(xe, nguoi);
		return nguoi.getVehicle() == xe && xe.isVehicle();
	}

	/** Chunk vừa nạp phải qua vài tick mới tới lượt chạy khối. */
	private static void choKhoi(MinecraftServer s, BlockPos cho, net.minecraft.world.level.block.entity.TickingBlockEntity[] khoi, int[] n) {
		ServerLevel w = s.overworld();
		w.setChunkForced(cho.getX() >> 4, cho.getZ() >> 4, true);
		khoi[0].tick();
		if (n[2] == 0 && s.getTickCount() - n[3] < 200) {
			VIEC.addFirst(() -> choKhoi(s, cho, khoi, n));
			return;
		}
		khoi[0].tick();
		kiem("chan sap: khoi nem loi thi server chay tiep, dang nghi thi khong tick, khoi con nguyen", n[2] == 1 && w.getBlockState(cho).is(Blocks.FURNACE), n[2] + " " + w.getBlockState(cho));
		w.removeBlock(cho, false);
		w.setBlockAndUpdate(cho, Blocks.FURNACE.defaultBlockState());
		kiem("chan sap: dap khoi hong, dat khoi moi dung o do thi khoi moi chay", w.getBlockEntity(cho) != null && !ChanSap.nghi(w.getBlockEntity(cho)), "");
		w.removeBlock(cho, false);
		w.setChunkForced(cho.getX() >> 4, cho.getZ() >> 4, false);
	}

	/** Hết giờ nghỉ thì thử lại; lỗi đủ số lần thì đứng yên hẳn. */
	private static void hetNghi(MinecraftServer s, LivingEntity e, int[] n, int han) {
		if (s.getTickCount() < han) {
			VIEC.addFirst(() -> hetNghi(s, e, n, han));
			return;
		}
		s.overworld().tickNonPassenger(e);
		kiem("chan sap: het 10 giay thi thu lai", n[1] == 2, n[1]);
		for (int i = n[1]; i < ChanSap.TOI_DA; i++) ChanSap.nhan(e, new IllegalStateException("thu"));
		kiem("chan sap: du 5 lan thi dung yen, trang thai noi ro", ChanSap.nghi(e) && ChanSap.dungHan() == 1 && DqToiUu.trangThai().contains("1 vật đang cho đứng yên"), DqToiUu.trangThai());
		kiem("chan sap: con co ten khong bi xoa du loi nhieu lan", !e.isRemoved(), "");
		ChanSap.quen();
		kiem("chan sap: khong con loi thi trang thai nhu cu", !ChanSap.nghi(e) && !DqToiUu.trangThai().contains("ChanSap"), DqToiUu.trangThai());
	}

	/** Van chỉ được khép sau tick 400: server vừa bật thì đợi cho đủ rồi mới thử. */
	private static void thuVan(MinecraftServer s) {
		if (s.getTickCount() > 400) van(s);
		else VIEC.addFirst(() -> thuVan(s));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		DqToiUu.LOG.info("[Thu] {} {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static List<MobCategory> ds() {
		return new ArrayList<>(List.of(MobCategory.MONSTER, MobCategory.CREATURE));
	}

	/** Một nhịp van khi đang có ngần này quái mỗi người. */
	private static List<MobCategory> nhip(MinecraftServer s, double quai, double ms) {
		var ra = DqToiUu.loc(quai, ds());
		DqToiUu.nhip(s, ms);
		return ra;
	}

	private static void van(MinecraftServer s) {
		var nguoi = s.getPlayerList();
		int goc = nguoi.getSimulationDistance();
		kiem("server vua bat: van mo het", LUC_BAT == Double.POSITIVE_INFINITY, LUC_BAT);
		// bộ chạy trước có thể vừa làm server nặng thật: cho van thời gian mở lại rồi mới bắt đầu
		for (int i = 0; i < 60 && DqToiUu.muc() != Double.POSITIVE_INFINITY; i++) nhip(s, 0, 20);
		kiem("server nhe: van mo het, khong khep", DqToiUu.muc() == Double.POSITIVE_INFINITY && !DqToiUu.dangKhep(), DqToiUu.trangThai());
		kiem("tick > 400 de van duoc phep khep", s.getTickCount() > 400, s.getTickCount());

		nhip(s, 100, 50);
		double m = DqToiUu.muc();
		kiem("nang: giu o 88% so quai dang co", Math.abs(m - 88) < 1e-9, m);
		kiem("van vua dat muc, chua chan ai: chua tinh la khep", !DqToiUu.dangKhep(), DqToiUu.trangThai());
		var ra = nhip(s, 100, 40);
		kiem("qua muc: MONSTER bi loai, va tinh la dang khep", !ra.contains(MobCategory.MONSTER) && DqToiUu.dangKhep(), ra);
		kiem("40 ms (giua 38 va 42): giu nguyen muc", DqToiUu.muc() == m, DqToiUu.muc());
		ra = nhip(s, 10, 37);
		kiem("37 ms: noi 8% (moc 38; ban cu doi duoi 34)", Math.abs(DqToiUu.muc() - m * 1.08) < 1e-9, DqToiUu.muc());
		kiem("dang noi ma khong chan ai: khong tinh la khep", ra.contains(MobCategory.MONSTER) && !DqToiUu.dangKhep(), DqToiUu.trangThai());

		m = DqToiUu.muc();
		CongTac.dat("g5.van", false);
		nhip(s, 10, 35);
		kiem("tat g5.van: 35 ms khong noi (ve moc 34)", DqToiUu.muc() == m, DqToiUu.muc());
		nhip(s, 10, 33);
		kiem("tat g5.van: 33 ms thi noi", Math.abs(DqToiUu.muc() - m * 1.08) < 1e-9, DqToiUu.muc());
		CongTac.dat("g5.van", true);

		// xuống đáy rồi bớt tầm mô phỏng
		for (int i = 0; i < 30; i++) nhip(s, 100, 60);
		kiem("nang keo dai: dung o day 25", DqToiUu.muc() == 25, DqToiUu.muc());
		kiem("o day ma van nang: tam mo phong bot 1", nguoi.getSimulationDistance() == goc - 1, nguoi.getSimulationDistance() + " / goc " + goc);
		nhip(s, 0, 60);
		kiem("bot tam mo phong thi tinh la khep du khong chan quai", DqToiUu.dangKhep(), DqToiUu.trangThai());

		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "toiuu khoa");
		kiem("/toiuu khoa: van mo het, tra tam mo phong, khong tinh la khep",
			DqToiUu.muc() == Double.POSITIVE_INFINITY && nguoi.getSimulationDistance() == goc && !DqToiUu.dangKhep(), DqToiUu.trangThai());
		for (int i = 0; i < 30; i++) ra = nhip(s, 200, 80);
		kiem("dang khoa: nang may cung khong khep, khong bot tam, moi nhom duoc sinh",
			DqToiUu.muc() == Double.POSITIVE_INFINITY && nguoi.getSimulationDistance() == goc && ra.size() == 2 && DqToiUu.trangThai().contains("khoá mở"), DqToiUu.trangThai());

		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), "toiuu tha");
		nhip(s, 100, 50);
		kiem("/toiuu tha: van khep lai nhu thuong", Math.abs(DqToiUu.muc() - 88) < 1e-9, DqToiUu.trangThai());

		for (int i = 0; i < 30; i++) nhip(s, 100, 60);
		kiem("lai xuong day va bot tam", nguoi.getSimulationDistance() == goc - 1, nguoi.getSimulationDistance());
		for (int i = 0; i < 45; i++) nhip(s, 0, 39);
		kiem("39 ms (tren 38): chua tra tam", nguoi.getSimulationDistance() == goc - 1, nguoi.getSimulationDistance());
		for (int i = 0; i < 15; i++) nhip(s, 0, 35);
		kiem("35 ms moi 45 giay: chua tra tam", nguoi.getSimulationDistance() == goc - 1, nguoi.getSimulationDistance());
		for (int i = 0; i < 30; i++) nhip(s, 0, 35);
		kiem("35 ms keo dai (ban cu doi duoi 30,4 nen giu mai): tra tam", nguoi.getSimulationDistance() == goc, nguoi.getSimulationDistance());
		for (int i = 0; i < 40; i++) nhip(s, 100, 60);
		for (int i = 0; i < 25; i++) nhip(s, 0, 35);
		kiem("vua tra lai nang ngay: lan nay doi lau gap doi, chua tra", nguoi.getSimulationDistance() == goc - 1, nguoi.getSimulationDistance());
		for (int i = 0; i < 60; i++) nhip(s, 0, 35);
		kiem("doi du thi van tra", nguoi.getSimulationDistance() == goc, nguoi.getSimulationDistance());

		for (int i = 0; i < 60 && DqToiUu.muc() != Double.POSITIVE_INFINITY; i++) nhip(s, 0, 20);
		kiem("nhe han: van mo het tro lai", DqToiUu.muc() == Double.POSITIVE_INFINITY && !DqToiUu.dangKhep(), DqToiUu.trangThai());
	}

	/** Trần quái theo từng người: người đứng máy không cần quái, người đứng máy ăn quái, người chơi thường. */
	private static void dungMay(MinecraftServer s) throws Exception {
		var w = s.overworld();
		var thuong = FakePlayer.get(w, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Thuong"));
		var it = FakePlayer.get(w, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DungIt"));
		var du = FakePlayer.get(w, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DungDu"));
		try {
			DungMay.dat(java.util.Set.of(it), java.util.Set.of());
			DqToiUu.loc(10, ds());
			kiem("nguoi thuong: khong dung toi tran cua game", DqToiUu.choSinh(thuong, MobCategory.MONSTER, 69) && DqToiUu.choSinh(thuong, MobCategory.AMBIENT, 14), "");
			kiem("dung may khong can quai: du 12 con thi thoi, khong sinh doi", DqToiUu.choSinh(it, MobCategory.MONSTER, 11) && !DqToiUu.choSinh(it, MobCategory.MONSTER, 12) && !DqToiUu.choSinh(it, MobCategory.AMBIENT, 1), "");
			kiem("dung may: thu nuoi duoc van sinh nhu thuong", DqToiUu.choSinh(it, MobCategory.CREATURE, 9), "");
			// qua đúng đường của game: LocalMobCapCalculator.canSpawn với người giả ở gần chunk
			var o = new net.minecraft.world.level.ChunkPos(0, 0);
			kiem("duong cua game: nguoi thuong 12 quai van duoc sinh", quaGame(w, thuong, o, 12), "");
			kiem("duong cua game: nguoi dung may 11 quai duoc, 12 thi thoi", quaGame(w, it, o, 11) && !quaGame(w, it, o, 12), "");
			// van khép khi có người ở máy ăn quái
			for (int i = 0; i < 3; i++) nhip(s, 100, 50);
			var ra = nhip(s, 100, 50);
			kiem("van khep, khong ai o may an quai: bo ca nhom MONSTER", !ra.contains(MobCategory.MONSTER), ra);
			DungMay.dat(java.util.Set.of(it), java.util.Set.of(du));
			ra = DqToiUu.loc(100, ds());
			kiem("van khep, co nguoi o may an quai: chi quanh ho duoc sinh", ra.contains(MobCategory.MONSTER) && DqToiUu.choSinh(du, MobCategory.MONSTER, 40) && !DqToiUu.choSinh(thuong, MobCategory.MONSTER, 1) && !DqToiUu.choSinh(it, MobCategory.MONSTER, 1), ra);
			DqToiUu.loc(1, ds());
			kiem("quai it lai: nguoi thuong duoc sinh lai", DqToiUu.choSinh(thuong, MobCategory.MONSTER, 1), "");
		} finally {
			DungMay.dat(java.util.Set.of(), java.util.Set.of());
			for (int i = 0; i < 60 && DqToiUu.muc() != Double.POSITIVE_INFINITY; i++) nhip(s, 0, 20);
		}
	}

	/** Dơi, cá thử sinh 1 trong 4 tick; thú ở xa người chạy 1 trong 4 tick, còn lại chạy đủ. */
	private static void thuaLuot(ServerLevel w) {
		int doi = 0, quai = 0, thu = 0;
		for (int x = -8; x < 8; x++) for (int z = -8; z < 8; z++) {
			if (DqToiUu.toiLuot(MobCategory.AMBIENT, x, z)) doi++;
			if (DqToiUu.toiLuot(MobCategory.MONSTER, x, z)) quai++;
			if (DqToiUu.toiLuot(MobCategory.CREATURE, x, z)) thu++;
		}
		kiem("sinh so le: doi 1/4 so chunk moi tick, quai va thu nuoi moi chunk", doi == 64 && quai == 256 && thu == 256, doi + " " + quai + " " + thu);
		var bo = EntityTypes.COW.create(w, EntitySpawnReason.COMMAND);
		var xuong = EntityTypes.SKELETON.create(w, EntitySpawnReason.COMMAND);
		var dan = EntityTypes.VILLAGER.create(w, EntitySpawnReason.COMMAND);
		for (var e : List.of(bo, xuong, dan)) e.setPos(5000, 100, 5000);
		kiem("bo o xa: chay thua", DqToiUu.chayThua(bo), "");
		kiem("quai, dan lang o xa: chay du", !DqToiUu.chayThua(xuong) && !DqToiUu.chayThua(dan), "");
		bo.setAge(-100);
		kiem("be con: chay du de lon dung gio", !DqToiUu.chayThua(bo), "");
		bo.setAge(0);
		bo.setCustomName(Component.literal("Bo"));
		kiem("thu co ten: chay du", !DqToiUu.chayThua(bo), "");
		bo.setCustomName(null);
		var soi = EntityTypes.WOLF.create(w, EntitySpawnReason.COMMAND);
		soi.setPos(5000, 100, 5000);
		boolean hoang = DqToiUu.chayThua(soi);
		soi.setOwner(FakePlayer.get(w));
		kiem("soi hoang chay thua, soi da thuan chay du", hoang && !DqToiUu.chayThua(soi), "");
		var cuu = EntityTypes.SHEEP.create(w, EntitySpawnReason.COMMAND);
		var ong = EntityTypes.BEE.create(w, EntitySpawnReason.COMMAND);
		var ga = EntityTypes.CHICKEN.create(w, EntitySpawnReason.COMMAND);
		for (var e : List.of(cuu, ong, ga)) e.setPos(5000, 100, 5000);
		boolean day = DqToiUu.chayThua(cuu);
		cuu.setSheared(true);
		kiem("cuu con long chay thua, cuu da xen va ong chay du", day && !DqToiUu.chayThua(cuu) && !DqToiUu.chayThua(ong), day);
		var vit = (net.minecraft.world.entity.Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse("untitledduckmod:duck")).create(w, EntitySpawnReason.COMMAND);
		vit.setPos(5000, 100, 5000);
		kiem("vit o xa chay du de de trung dung gio", vit.getType() != EntityTypes.PIG && !DqToiUu.chayThua(vit), vit.getType());
		ga.eggTime = 1000;
		int bot = 0, du = 0;
		for (int i = 0; i < 4; i++) {
			ga.setId(4 + i); // số 0 là "chưa cấp", getId sẽ ném lỗi
			int truoc = ga.eggTime;
			if (DqToiUu.boLuot(ga)) bot += truoc - ga.eggTime;
			else if (truoc == ga.eggTime) du++;
		}
		kiem("ga o xa bi bo luot van dem gio de trung, luot chay du thi khong dem hai lan", bot == 3 && du == 1, bot + " " + du);
		CongTac.dat("toiuu", false);
		kiem("tat toiuu: khong con nao chay thua", !DqToiUu.chayThua(bo) && DqToiUu.toiLuot(MobCategory.AMBIENT, 1, 0) && DqToiUu.toiLuot(MobCategory.AMBIENT, 2, 0), "");
		CongTac.dat("toiuu", true);
	}

	/** Hai món đồ rơi giống hệt nhau, một chạy bản tối ưu, một chạy bản gốc: tuổi, thời gian chờ nhặt, chỗ nằm phải khớp. */
	/** Chunk ép nạp chạy đủ; chunk sát nó chỉ chạy khối: đồ rơi ở đó phải gộp lại, đủ số, đúng loại. */
	private static void gopDo(MinecraftServer s, int han) {
		ServerLevel w = s.overworld();
		BlockPos chay = new BlockPos(328, 200, 328);
		BlockPos dung = chay.offset(16, 0, 0);
		w.setChunkForced(chay.getX() >> 4, chay.getZ() >> 4, true);
		if (s.getTickCount() < han && !(w.isPositionEntityTicking(chay) && w.shouldTickBlocksAt(dung))) {
			VIEC.addFirst(() -> gopDo(s, han));
			return;
		}
		kiem("gop do: dung duoc hai kieu chunk", w.isPositionEntityTicking(chay) && w.shouldTickBlocksAt(dung) && !w.isPositionEntityTicking(dung), w.isPositionEntityTicking(chay) + " " + w.shouldTickBlocksAt(dung) + " " + w.isPositionEntityTicking(dung));
		var reu = net.minecraft.world.item.Items.MOSS_BLOCK;
		var que = net.minecraft.world.item.Items.STICK;
		for (BlockPos o : new BlockPos[] {chay, dung}) for (int i = 0; i < 130; i++) net.minecraft.world.level.block.Block.popResource(w, o, new ItemStack(reu));
		int[] a = dem(w, chay, reu), b = dem(w, dung, reu);
		kiem("gop do: chunk chay du thi game tu lo, khong dung toi", a[0] == 130 && a[1] == 130, a[0] + " mon, " + a[1] + " cuc");
		kiem("gop do: chunk chi chay khoi thi 130 mon con vai cuc, khong mat mon nao", b[0] == 130 && b[1] <= 9, b[0] + " mon, " + b[1] + " cuc");
		tha(w, dung, new ItemStack(que, 5), 10);
		tha(w, dung, new ItemStack(que, 20), 10);
		int[] c = dem(w, dung, que);
		kiem("gop do: mon moi nhieu hon thi nuot mon cu", c[0] == 25 && c[1] == 1, c[0] + " mon, " + c[1] + " cuc");
		tha(w, dung, new ItemStack(que, 50), 10);
		c = dem(w, dung, que);
		kiem("gop do: qua mot chong 64 thi de rieng", c[0] == 75 && c[1] == 2, c[0] + " mon, " + c[1] + " cuc");
		ItemStack ten = new ItemStack(que);
		ten.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Thu"));
		tha(w, dung, ten, 10);
		tha(w, dung, new ItemStack(que), 40);
		tha(w, dung, new ItemStack(que), 32767);
		c = dem(w, dung, que);
		kiem("gop do: mon co ten, mon nguoi choi lam roi, mon cam nhat dung rieng", c[0] == 78 && c[1] == 5, c[0] + " mon, " + c[1] + " cuc");
		hetHan(w, dung.above(20));
		CongTac.dat("toiuu", false);
		tha(w, dung, new ItemStack(que), 10);
		CongTac.dat("toiuu", true);
		c = dem(w, dung, que);
		kiem("gop do: tat toiuu thi nhu game goc", c[0] == 79 && c[1] == 6, c[0] + " mon, " + c[1] + " cuc");
		for (BlockPos o : new BlockPos[] {chay, dung}) w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
		w.setChunkForced(chay.getX() >> 4, chay.getZ() >> 4, false);
	}

	/** Đứng hình quá 5 phút: chỉ món do khối nhả, cùng loại với món đang rơi chồng lên mới tan. */
	private static void hetHan(ServerLevel w, BlockPos o) {
		var da = net.minecraft.world.item.Items.COBBLESTONE;
		var dat = net.minecraft.world.item.Items.DIRT;
		long cu = w.getGameTime() - GopDo.HAN - 1;
		tha(w, o, new ItemStack(da, 64), 10);
		tha(w, o, new ItemStack(dat, 64), 10);
		w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(2)).forEach(x -> ((DungHinh) x).dqtoiuu$luc(cu));
		tha(w, o, new ItemStack(da, 64), 40); // người chơi làm rơi, có nằm bao lâu cũng giữ
		tha(w, o, new ItemStack(da, 64), 10);
		int[] a = dem(w, o, da), b = dem(w, o, dat);
		kiem("gop do: dung hinh qua 5 phut thi tan khi do cung loai roi chong len, do nguoi choi va do khac loai con nguyen", a[0] == 128 && a[1] == 2 && b[0] == 64, a[0] + " da, " + a[1] + " cuc, " + b[0] + " dat");
		tha(w, o, new ItemStack(da, 64), 10);
		a = dem(w, o, da);
		kiem("gop do: chua du 5 phut thi khong tan", a[0] == 192 && a[1] == 3, a[0] + " da, " + a[1] + " cuc");
		var que = net.minecraft.world.item.Items.STICK;
		tha(w, o, new ItemStack(que, 3), 40);
		tha(w, o, new ItemStack(que, 61), 10);
		var chong = w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(2), x -> x.getItem().is(que));
		kiem("gop do: chong co phan cua nguoi choi thi khong bao gio tan o day", chong.size() == 1 && chong.getFirst().getItem().getCount() == 64 && ((DungHinh) chong.getFirst()).dqtoiuu$luc() == 0, chong.size() + " cuc");
		// game tự gộp (không qua GopDo): đồ người chơi ném vào đống của máy, đống lớn hơn nên nó nhận
		var ngo = net.minecraft.world.item.Items.WHEAT;
		tha(w, o, new ItemStack(ngo, 30), 10);
		tha(w, o, new ItemStack(ngo, 5), 40);
		var ngoRoi = w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(2), x -> x.getItem().is(ngo));
		boolean hai = ngoRoi.size() == 2 && ((DungHinh) ngoRoi.getFirst()).dqtoiuu$luc() != 0;
		((dqtoiuu.mixin.ItemEntityInvoker) ngoRoi.getFirst()).dqtoiuu$gop(ngoRoi.getLast());
		w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(2), x -> x.getItem().is(ngo) && ((DungHinh) x).dqtoiuu$luc() != 0).forEach(x -> ((DungHinh) x).dqtoiuu$luc(cu));
		tha(w, o, new ItemStack(ngo, 64), 10);
		a = dem(w, o, ngo);
		kiem("gop do: nguoi choi nem vao dong cua may, game tu gop thi ca chong khong bi lam tan", hai && a[0] == 99, a[0] + " mon, " + a[1] + " cuc, luc dau hai cuc " + hai);
		w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
	}

	private static void tha(ServerLevel w, BlockPos o, ItemStack mon, int choNhat) {
		var e = new net.minecraft.world.entity.item.ItemEntity(w, o.getX() + .5, o.getY() + .5, o.getZ() + .5, mon, 0, 0, 0);
		e.setPickUpDelay(choNhat);
		w.addFreshEntity(e);
	}

	/** Số món và số thực thể đồ rơi của một loại quanh một ô. */
	private static int[] dem(ServerLevel w, BlockPos o, net.minecraft.world.item.Item loai) {
		int[] n = new int[2];
		for (var e : w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(2), x -> x.getItem().is(loai))) {
			n[0] += e.getItem().getCount();
			n[1]++;
		}
		return n;
	}

	private static void doNam(ServerLevel w) {
		var ds = new net.minecraft.world.entity.item.ItemEntity[2];
		for (int k = 0; k < 2; k++) {
			for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) w.setBlockAndUpdate(new BlockPos(8 + x + 6 * k, 199, 8 + z), Blocks.STONE.defaultBlockState());
			ds[k] = new net.minecraft.world.entity.item.ItemEntity(w, 8.5 + 6 * k, 200.5, 8.5, new ItemStack(net.minecraft.world.item.Items.STICK), 0, 0, 0);
			ds[k].setId(4_000_000); // cùng nhịp 4 tick
			ds[k].setPickUpDelay(40);
		}
		int[] lech = new int[4];
		chayDo(ds, 200, lech);
		kiem("do nam yen 200 tick: tuoi va cho nam khop ban goc", ds[0].getAge() == ds[1].getAge() && ds[0].getAge() == 200 && ds[0].getY() == ds[1].getY() && ds[0].getY() == 200, ds[0].getAge() + " " + ds[1].getAge() + " y " + ds[0].getY());
		kiem("het cho nhat cung luc", !ds[0].hasPickUpDelay() && !ds[1].hasPickUpDelay() && lech[0] == 0, "lech " + lech[0]);
		for (var d : ds) d.setDeltaMovement(0.2, 0, 0);
		chayDo(ds, 1, lech);
		kiem("bi day: chay ngay trong tick do", ds[0].getX() > 8.6 && Math.abs(ds[0].getX() + 6 - ds[1].getX()) < 1e-9 && ds[0].getY() == ds[1].getY(), ds[0].getX() + " " + ds[1].getX());
		chayDo(ds, 60, lech);
		boolean conNam = ds[0].getY() == 200 && ds[1].getY() == 200;
		for (int k = 0; k < 2; k++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) w.setBlockAndUpdate(new BlockPos(8 + x + 6 * k, 199, 8 + z), Blocks.AIR.defaultBlockState());
		chayDo(ds, 4, lech);
		kiem("mat khoi duoi chan: roi trong vong 4 tick", conNam && ds[0].getY() < 200 && ds[1].getY() < 200, ds[0].getY() + " " + ds[1].getY());
	}

	private static void chayDo(net.minecraft.world.entity.item.ItemEntity[] ds, int tick, int[] lech) {
		for (int i = 0; i < tick; i++) {
			for (int k = 0; k < 2; k++) {
				CongTac.dat("toiuu", k == 0);
				ds[k].tickCount++;
				ds[k].tick();
			}
			if (ds[0].hasPickUpDelay() != ds[1].hasPickUpDelay()) lech[0]++;
		}
		CongTac.dat("toiuu", true);
	}

	/** Dựng bộ đếm của game với một người ở gần chunk và chừng này quái, rồi hỏi còn được sinh không. */
	@SuppressWarnings("unchecked")
	private static boolean quaGame(ServerLevel w, net.minecraft.server.level.ServerPlayer p, net.minecraft.world.level.ChunkPos o, int quai) throws Exception {
		var c = new net.minecraft.world.level.LocalMobCapCalculator(w.getChunkSource().chunkMap);
		var gan = net.minecraft.world.level.LocalMobCapCalculator.class.getDeclaredField("playersNearChunk");
		gan.setAccessible(true);
		((it.unimi.dsi.fastutil.longs.Long2ObjectMap<List<net.minecraft.server.level.ServerPlayer>>) gan.get(c)).put(o.pack(), List.of(p));
		for (int i = 0; i < quai; i++) c.addMob(o, MobCategory.MONSTER);
		return c.canSpawn(MobCategory.MONSTER, o);
	}

	/** Đọc tắt ô đang cầm phải cho đúng thứ bản gốc đọc từ NBT, và chỉ tắt đúng đường dẫn đó. */
	private static void oDangCam(MinecraftServer s) throws Exception {
		var p = FakePlayer.get(s.overworld());
		var noi = new net.minecraft.server.commands.data.EntityDataAccessor(p);
		var sai = new ArrayList<Integer>();
		for (int i = 0; i < 9; i++) {
			p.getInventory().setSelectedSlot(i);
			Object[] kq = new Object[2];
			for (int k = 0; k < 2; k++) {
				CongTac.dat("toiuu", k == 1);
				kq[k] = net.minecraft.server.commands.data.DataCommands.getSingleTag(net.minecraft.commands.arguments.NbtPathArgument.NbtPath.of("SelectedItemSlot"), noi);
			}
			if (!kq[0].equals(kq[1]) || !kq[1].equals(net.minecraft.nbt.IntTag.valueOf(i))) sai.add(i);
		}
		kiem("o dang cam: doc tat giong het doc NBT, ca 9 o", sai.isEmpty(), sai);
		kiem("duong dan khac van doc NBT", net.minecraft.server.commands.data.DataCommands.getSingleTag(net.minecraft.commands.arguments.NbtPathArgument.NbtPath.of("foodLevel"), noi) != null, "");
		p.getInventory().setSelectedSlot(0);
	}

	/** Quái thả vào chunk chưa tới lượt chạy thì cách duyệt nào cũng không thấy: giữ chunk rồi đợi, tối đa 200 tick. */
	private static void choQuai(MinecraftServer s, int han, boolean giuTam) throws Exception {
		ServerLevel w = s.overworld();
		if (!w.isPositionEntityTicking(new BlockPos(8, 250, 8)) && s.getTickCount() < han) {
			VIEC.addFirst(() -> choQuai(s, han, giuTam));
			return;
		}
		chonTheoNhan(s);
		if (giuTam) w.setChunkForced(0, 0, false);
	}

	/** Bộ chọn type=#nhãn đi qua chỉ mục phải ra đúng danh sách, đúng thứ tự như duyệt hết mọi entity. */
	private static void chonTheoNhan(MinecraftServer s) throws Exception {
		ServerLevel w = s.overworld();
		List<net.minecraft.world.entity.Entity> con = new java.util.ArrayList<>();
		for (net.minecraft.world.entity.EntityType<?> l : new net.minecraft.world.entity.EntityType<?>[] {EntityTypes.PILLAGER, EntityTypes.WITCH, EntityTypes.COW, EntityTypes.VINDICATOR, EntityTypes.ZOMBIE, EntityTypes.PILLAGER}) {
			var e = l.create(w, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			e.snapTo(8.5, 250, 8.5);
			if (con.size() % 2 == 0) e.addTag("dq.thu_nhan");
			w.addFreshEntity(e);
			con.add(e);
		}
		try {
			for (String loc : new String[] {"type=#minecraft:raiders", "type=#minecraft:raiders,tag=dq.thu_nhan", "type=#minecraft:raiders,tag=!dq.thu_nhan", "tag=dq.thu_nhan,type=#minecraft:zombies", "type=!#minecraft:raiders,tag=dq.thu_nhan"}) {
				var co = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
				for (var e : w.getAllEntities()) {
					if (!e.isAlive() || loc.contains("tag=dq") && !e.entityTags().contains("dq.thu_nhan") || loc.contains("tag=!") && e.entityTags().contains("dq.thu_nhan")) continue;
					var nhan = loc.contains("zombies") ? net.minecraft.tags.EntityTypeTags.ZOMBIES : net.minecraft.tags.EntityTypeTags.RAIDERS;
					if (e.getType().builtInRegistryHolder().is(nhan) != loc.contains("type=!#")) co.add(e);
				}
				var ra = new net.minecraft.commands.arguments.selector.EntitySelectorParser(new com.mojang.brigadier.StringReader("@e[" + loc + "]"), true).parse()
					.findEntities(s.createCommandSourceStack()).stream().filter(e -> e.level() == w).toList();
				kiem("bo chon " + loc + " ra dung danh sach, dung thu tu (" + co.size() + " con)", ra.equals(co) && !co.isEmpty(), ra);
			}
		} finally {
			con.forEach(net.minecraft.world.entity.Entity::discard);
		}
	}

	/** Cung thủ Ender Zoology đuổi một đích nhảy qua lại: đếm số lần đường đi được tính lại trong 100 tick. */
	private static void cungThu(ServerLevel w) throws Exception {
		for (int x = -26; x <= 26; x++) for (int z = -26; z <= 26; z++) {
			w.getChunk(x >> 4, z >> 4);
			w.setBlockAndUpdate(new BlockPos(x, 199, z), Blocks.STONE.defaultBlockState());
			for (int y = 200; y < 203; y++) w.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
		}
		var xuong = EntityTypes.SKELETON.create(w, EntitySpawnReason.COMMAND);
		var dich = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
		xuong.setPos(0.5, 200, 0.5);
		xuong.setOnGround(true);
		xuong.setTarget(dich);
		var goal = (RangedBowAttackGoal<?>) Class.forName("fuzs.enderzoology.common.world.entity.ai.goal.RangedBowEasyAttackGoal")
			.getConstructor(Monster.class, double.class, int.class, int.class, float.class).newInstance(xuong, 1.0, 20, 60, 15f);
		int goc = demDuongTat(xuong, dich, goal);
		goal.stop();
		int moi = demDuong(xuong, dich, goal);
		kiem("cung thu, tat toiuu: tinh duong gan nhu moi tick nhu mod goc", goc >= 70 && goc >= 3 * moi, goc + "/100");
		kiem("cung thu, bat toiuu: 3 toi 10 tick mot lan", moi >= 10 && moi <= 34, moi + "/100");
		goal.stop();
		Path cu = xuong.getNavigation().getPath();
		dich.setPos(-19.5, 200, 0.5);
		goal.tick();
		kiem("cung thu: dung roi chay lai la tim duong ngay", xuong.getNavigation().getPath() != cu, xuong.getNavigation().getPath());
		// phù thuỷ: goal ném thuốc của game, đích ngoài tầm ném (cách 20 khối nên nghỉ 9 tới 15 tick)
		var phu = EntityTypes.WITCH.create(w, EntitySpawnReason.COMMAND);
		phu.setPos(0.5, 200, 0.5);
		phu.setOnGround(true);
		dich.setPos(20.5, 200, 0.5);
		phu.setTarget(dich);
		var nem = new RangedAttackGoal(phu, 1.0, 60, 10f);
		kiem("phu thuy: goal nhan dich", nem.canUse(), phu.getTarget());
		goc = demDuongTat(phu, dich, nem);
		nem.stop();
		nem.canUse(); // stop() quên đích, phải nhận lại
		moi = demDuong(phu, dich, nem);
		kiem("phu thuy, tat toiuu: tinh duong gan nhu moi tick nhu game goc", goc >= 70, goc + "/100");
		kiem("phu thuy, bat toiuu: 9 toi 15 tick mot lan", moi >= 6 && moi <= 13, moi + "/100");
		nem.stop();
		nem.canUse();
		cu = phu.getNavigation().getPath();
		dich.setPos(-19.5, 200, 0.5);
		nem.tick();
		kiem("phu thuy: dung roi chay lai la tim duong ngay", phu.getNavigation().getPath() != cu, phu.getNavigation().getPath());
		dich.setPos(5.5, 200, 0.5);
		for (int i = 0; i < 8; i++) nem.tick();
		kiem("phu thuy: trong tam thi dung lai", phu.getNavigation().getPath() == null, phu.getNavigation().getPath());
		dich.setPos(20.5, 200, 0.5);
		nem.tick();
		kiem("phu thuy: vua ra khoi tam la duoi ngay", phu.getNavigation().getPath() != null, "");
		nem.stop();
		nem.canUse();
		phu.getNavigation().stop();
		phu.setOnGround(false);
		nem.tick();
		boolean roi = phu.getNavigation().getPath() == null;
		phu.setOnGround(true);
		int doi = 0;
		while (phu.getNavigation().getPath() == null && doi < 60) {
			nem.tick();
			doi++;
		}
		kiem("phu thuy: dang roi khong bi phat them", roi && doi <= 15, roi + ", doi " + doi + " tick");
		for (int x = -26; x <= 26; x++) for (int z = -26; z <= 26; z++) w.setBlock(new BlockPos(x, 199, z), Blocks.AIR.defaultBlockState(), 2 | 16); // sàn lơ lửng này từng chặn bài thả từ trên cao của mod duan
	}

	private static int demDuongTat(Monster xuong, LivingEntity dich, Goal goal) {
		CongTac.dat("toiuu", false);
		try {
			return demDuong(xuong, dich, goal);
		} finally {
			CongTac.dat("toiuu", true);
		}
	}

	private static int demDuong(Monster xuong, LivingEntity dich, Goal goal) {
		int lan = 0;
		Path truoc = xuong.getNavigation().getPath();
		for (int i = 0; i < 100; i++) {
			double goc = i * 0.11; // đích đi vòng quanh, tick nào cũng ở ô khác
			dich.setPos(0.5 + 20 * Math.cos(goc), 200, 0.5 + 20 * Math.sin(goc));
			goal.tick();
			Path p = xuong.getNavigation().getPath();
			if (p != truoc) lan++;
			truoc = p;
		}
		return lan;
	}

	private static final class DaTraSo extends RuntimeException {}

	/** Rương giả chỉ trả lời hai câu đầu; hỏi thêm câu nào nghĩa là Lootr đã đi tra sổ. */
	private static boolean traSo(ServerLevel w, int lech) {
		var ruong = (ILootrContainerInstance) Proxy.newProxyInstance(ILootrContainerInstance.class.getClassLoader(), new Class<?>[] {ILootrContainerInstance.class},
			(p, m, a) -> switch (m.getName()) {
				case "getRandomOffset" -> lech;
				case "getDataLevel" -> w;
				default -> throw new DaTraSo();
			});
		try {
			LootrAPI.handleInstanceTick(ruong);
			return false;
		} catch (DaTraSo e) {
			return true;
		}
	}

	private static void nhipLootr(ServerLevel w) {
		int t = LootrAPI.getCurrentTicks(), tre = LootrAPI.getTickDelay();
		kiem("lootr: bo dem tick da chay", t > 0 && tre > 0, "tick " + t + ", nhip " + tre);
		var sai = new ArrayList<String>();
		int trung = 0;
		// t - tre: đúng nhịp (t chia hết cho t); t + 5 - tre: chắc chắn trật
		for (int lech : new int[] {t - tre, t + 5 - tre, 0, 1, 7, 19}) {
			boolean mong = t % (tre + lech) == 0;
			if (mong) trung++;
			if (traSo(w, lech) != mong) sai.add("lech " + lech);
			CongTac.dat("toiuu", false);
			if (!traSo(w, lech)) sai.add("tat toiuu, lech " + lech);
			CongTac.dat("toiuu", true);
		}
		kiem("lootr: chi tra so dung nhip (nhu ban goc moi lam tiep); tat toiuu thi tra moi tick", sai.isEmpty() && trung >= 1 && trung < 6, sai + " trung " + trung);
	}

	/** Bùa bị nguyền: nhớ trong một tick, tick sau thấy đúng như mod gốc. */
	private static void bua(ServerLevel w) {
		var nho = new Object[4];
		VIEC.add(() -> {
			var lop = Class.forName("moriyashiine.lostrelics.common.event.CursedAmuletEvent$UndeadNeutrality");
			var tao = lop.getDeclaredConstructor();
			tao.setAccessible(true);
			Method hoi = lop.getMethod("preventsTargeting", LivingEntity.class, LivingEntity.class);
			hoi.setAccessible(true);
			var nguoi = FakePlayer.get(w);
			var thayMa = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			Object ta = Class.forName("eu.pb4.trinkets.api.TrinketsApi").getMethod("getAttachment", LivingEntity.class).invoke(null, nguoi);
			var kho = (Map<?, ?>) Class.forName("eu.pb4.trinkets.api.TrinketAttachment").getMethod("getInventories").invoke(ta);
			Container o = (Container) kho.get("chest/necklace"); // ô của bùa theo mod
			o.setItem(0, ItemStack.EMPTY);
			nho[0] = tao.newInstance();
			nho[1] = hoi;
			nho[3] = Class.forName("moriyashiine.lostrelics.common.util.LostRelicsUtil").getMethod("hasRelic", LivingEntity.class, net.minecraft.world.item.Item.class);
			nho[2] = new Object[] {thayMa, nguoi, o};
		});
		VIEC.add(() -> {
			Container o = (Container) ((Object[]) nho[2])[2];
			kiem("bua: khong deo thi quai duoc nham", hoiBua(nho).equals("DEFAULT"), hoiBua(nho));
			o.setItem(0, new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("lost_relics:cursed_amulet"))));
			kiem("bua: trong cung tick con nho ket qua cu", hoiBua(nho).equals("DEFAULT"), hoiBua(nho));
			CongTac.dat("toiuu", false);
			kiem("bua: tat toiuu thi thay ngay nhu mod goc", hoiBua(nho).equals("TRUE"), hoiBua(nho));
			CongTac.dat("toiuu", true);
		});
		VIEC.add(() -> {
			Container o = (Container) ((Object[]) nho[2])[2];
			Object[] a = (Object[]) nho[2];
			Object that = ((Method) nho[3]).invoke(null, a[1], BuiltInRegistries.ITEM.getValue(Identifier.parse("lost_relics:cursed_amulet")));
			kiem("bua: sang tick sau thi thay bua", hoiBua(nho).equals("TRUE"), hoiBua(nho) + ", mod goc " + that);
			o.setItem(0, ItemStack.EMPTY);
		});
		VIEC.add(() -> kiem("bua: thao ra, sang tick sau quai lai nham", hoiBua(nho).equals("DEFAULT"), hoiBua(nho)));
	}

	private static String hoiBua(Object[] nho) throws Exception {
		Object[] a = (Object[]) nho[2];
		return ((Method) nho[1]).invoke(nho[0], a[0], a[1]).toString();
	}
}
