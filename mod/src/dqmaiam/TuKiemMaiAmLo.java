package dqmaiam;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariant;
import net.minecraft.world.entity.decoration.painting.PaintingVariants;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Lò của Mái Ấm, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-maiam-lo, kết quả ở log, dòng [Thu]. */
final class TuKiemMaiAmLo {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN_A = "MaiAmLoA", TEN_B = "MaiAmLoB";
	private static final List<String> KHOA = List.of("maiam", "maiam.nep", "maiam.vang", "maiam.khach");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static final Map<BlockPos, BlockState> CU = new LinkedHashMap<>(), CU_DUOI = new LinkedHashMap<>();
	/** Khối đồ đạc của ca đang thử; xoá giữa hai ca. */
	private static final List<BlockPos> DO = new ArrayList<>();
	private static final List<Entity> VAT = new ArrayList<>();
	private static final List<String> CHUYEN = new ArrayList<>();
	private static final Map<String, List<ItemStack>> TUI = new LinkedHashMap<>();
	private static boolean dangDon;
	private static int dem;
	private static int dat;
	private static int hong;
	private static long gioThu;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemMaiAmLo() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll(); // bước đã nhảy sang dọn thì hàng đã thay
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-maiam-lo")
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
		LOG.info("[Thu] {} maiam-lo: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static Object truong(Class<?> lop, String ten) throws Exception {
		var f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f.get(null);
	}

	private static BlockState khoi(String id) {
		Block b = BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).orElseThrow(() -> new IllegalStateException("khong co khoi " + id));
		return b.defaultBlockState();
	}

	private static void dat(ServerLevel w, BlockPos p, BlockState st) {
		(w.dimension() == Level.OVERWORLD ? CU : CU_DUOI).putIfAbsent(p, w.getBlockState(p));
		w.setBlock(p, st, 18);
	}

	private static void doDac(ServerLevel w, BlockPos p, BlockState st) {
		dat(w, p, st);
		DO.add(p);
	}

	private static void xoaDoDac(ServerLevel w) {
		for (BlockPos p : DO) w.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
		DO.clear();
		VAT.forEach(Entity::discard);
		VAT.clear();
	}

	private static void dung(ServerPlayer p, BlockPos lo, double dx, double dz) {
		p.teleportTo(lo.getX() + 0.5 + dx, lo.getY(), lo.getZ() + 0.5 + dz);
	}

	private static List<ItemStack> chup(ServerPlayer p) {
		var inv = p.getInventory();
		List<ItemStack> ds = new ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) ds.add(inv.getItem(i).copy());
		return ds;
	}

	private static boolean nhuCu(ServerPlayer p, List<ItemStack> cu) {
		var inv = p.getInventory();
		for (int i = 0; i < cu.size(); i++) if (!ItemStack.matches(inv.getItem(i), cu.get(i))) return false;
		return true;
	}

	/** Xin đo (đã qua hạn nghỉ) rồi đợi lượt đo xong. */
	private static void do_(MinecraftServer s, String ten) {
		lam(() -> {
			gioThu += 61_000;
			DoNha.demNhip = DoNha.demNhieuNhat = DoNha.demO = 0;
			String loi = DoNha.xin(s.getPlayerList().getPlayerByName(TEN_A));
			if (loi != null) kiem("xin do (" + ten + ")", false, loi);
		});
		VIEC.add(doi("do xong: " + ten, 200, () -> !DoNha.dangDo()));
	}

	private static int diem(SoNha.Lo l) {
		return l.do_ == null ? -1 : l.do_.diem;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		ServerLevel duoi = s.getLevel(Level.NETHER);
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos lo = new BlockPos(sinh.getX() + 8, 201, sinh.getZ() - 8);
		boolean[] cu = new boolean[4];
		boolean[] daLuu = new boolean[1];
		Map<String, UUID> id = new LinkedHashMap<>();
		Path tepThat = SoNha.tep;
		SoNha.So soThat = SoNha.so;
		String daGhiThat = SoNha.daGhi;
		LongSupplier gioCu = DqMaiAm.gio;
		Bep.GhiChuyen ghiCu = Bep.ghiChuyen;
		ToDoubleFunction<MinecraftServer> msCu = DoNha.msNhip;
		Predicate<SoNha.Lo> ctCu = DoNha.trongCongTrinh;
		CU.clear();
		CU_DUOI.clear();
		DO.clear();
		VAT.clear();
		CHUYEN.clear();
		TUI.clear();

		DON.add(buoc(() -> {
			DoNha.huyHet();
			Vat.goHet();
			DqMaiAm.gio = gioCu;
			Bep.ghiChuyen = ghiCu;
			DoNha.msNhip = msCu;
			DoNha.trongCongTrinh = ctCu;
			SoNha.tep = tepThat;
			SoNha.so = soThat;
			SoNha.daGhi = daGhiThat;
			CauHinh.doc(DqMaiAm.tepCauHinh());
			CauHinh.dungBang();
			VAT.forEach(Entity::discard);
			VAT.clear();
			CU.forEach((p, st) -> w.setBlock(p, st, 18));
			CU_DUOI.forEach((p, st) -> duoi.setBlock(p, st, 18));
			CU.clear();
			CU_DUOI.clear();
			if (daLuu[0]) {
				CongTac.dat("maiam", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
				CongTac.dat("maiam", cu[0]);
			}
			for (String ten : List.of(TEN_A, TEN_B)) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				if (p == null) continue;
				List<ItemStack> tui = TUI.get(ten);
				if (tui != null) {
					var inv = p.getInventory();
					for (int i = 0; i < tui.size(); i++) inv.setItem(i, tui.get(i).copy());
					kiem("tui do tra lai nhu cu: " + ten, nhuCu(p, tui), tui.size());
				}
				p.setGameMode(GameType.SURVIVAL);
				p.setExperienceLevels(0);
				p.setExperiencePoints(0);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI"));
				lenhMc(s, "player " + ten + " kill");
			}
		}));
		DON.add(doi("nguoi gia ra", 200, () -> s.getPlayerList().getPlayerByName(TEN_A) == null && s.getPlayerList().getPlayerByName(TEN_B) == null));
		DON.add(buoc(() -> {
			for (UUID u : id.values()) {
				((Map<?, ?>) truong(HoSo.class, "BANG")).remove(u);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + u + ".json"));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			for (int i = 0; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) cu[i] = CongTac.bat(KHOA.get(i));
			daLuu[0] = true;
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), false);
			CauHinh.doc(Path.of("khong-co-tep-nay"));
			CauHinh.dungBang();
			SoNha.tep = null; // không ghi gì ra đĩa trong lúc thử
			SoNha.so = new SoNha.So();
			SoNha.daGhi = "";
			gioThu = System.currentTimeMillis();
			DqMaiAm.gio = () -> gioThu;
			Bep.ghiChuyen = (l, ma, ai, them) -> CHUYEN.add(ma + ":" + them);
			DoNha.msNhip = x -> 1;
			DoNha.trongCongTrinh = l -> false;
			DoNha.huyHet();
			for (String ten : List.of(TEN_A, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (lo.getX() + 2.5) + " " + lo.getY() + " " + (lo.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> s.getPlayerList().getPlayerByName(TEN_A) != null && s.getPlayerList().getPlayerByName(TEN_B) != null));
		lam(() -> {
			for (int x = -36; x <= 32; x++) {
				for (int z = -12; z <= 8; z++) dat(w, lo.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
			for (String ten : List.of(TEN_A, TEN_B)) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				id.put(ten, p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				dung(p, lo, 2, 0);
				TUI.put(ten, chup(p));
				p.getInventory().clearContent();
			}
		});
		cho(60);

		// ---------- Nhận lò ----------
		lam(() -> {
			ServerPlayer a = s.getPlayerList().getPlayerByName(TEN_A);
			dat(w, lo, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
			String r = Bep.nhan(a);
			kiem("nhan: bep tat bi tu choi, 0 lo", r != null && SoNha.so.lo.isEmpty(), r);
			dat(w, lo, Blocks.CAMPFIRE.defaultBlockState());
			dung(a, lo, 6, 0);
			r = Bep.nhan(a);
			kiem("nhan: cach 6 khoi bi tu choi, 0 lo", r != null && SoNha.so.lo.isEmpty(), r);
			dung(a, lo, 2, 0);
			a.setGameMode(GameType.CREATIVE);
			r = Bep.nhan(a);
			kiem("nhan: sang tao bi tu choi", r != null && SoNha.so.lo.isEmpty(), r);
			a.setGameMode(GameType.SURVIVAL);
			lenhMc(s, "execute in minecraft:the_nether run tp " + TEN_A + " " + (lo.getX() + 2.5) + " " + lo.getY() + " " + (lo.getZ() + 0.5));
		});
		VIEC.add(doi("sang nether", 400, () -> {
			ServerPlayer a = s.getPlayerList().getPlayerByName(TEN_A);
			return a.level() == duoi && duoi.getChunkSource().getChunkNow(lo.getX() >> 4, lo.getZ() >> 4) != null;
		}));
		lam(() -> {
			ServerPlayer a = s.getPlayerList().getPlayerByName(TEN_A);
			for (int x = -1; x <= 3; x++) {
				for (int z = -1; z <= 1; z++) dat(duoi, lo.offset(x, -1, z), Blocks.STONE.defaultBlockState());
			}
			dat(duoi, lo, Blocks.CAMPFIRE.defaultBlockState());
			dung(a, lo, 2, 0);
			String r = Bep.nhan(a);
			kiem("nhan: o Nether bi tu choi, 0 lo", r != null && SoNha.so.lo.isEmpty() && duoi.getBlockState(lo).is(Blocks.CAMPFIRE), r);
			lenhMc(s, "execute in minecraft:overworld run tp " + TEN_A + " " + (lo.getX() + 2.5) + " " + lo.getY() + " " + (lo.getZ() + 0.5));
		});
		VIEC.add(doi("ve overworld", 400, () -> s.getPlayerList().getPlayerByName(TEN_A).level() == w));
		cho(60);
		lam(() -> loVaNha(w, s.getPlayerList().getPlayerByName(TEN_A), s.getPlayerList().getPlayerByName(TEN_B), lo));
		lam(() -> tiepQuan(w, s.getPlayerList().getPlayerByName(TEN_A), s.getPlayerList().getPlayerByName(TEN_B), lo));
		lam(TuKiemMaiAmLo::cham);

		// ---------- Đo nhà thật ----------
		lam(() -> {
			xoaDoDac(w);
			SoNha.so = new SoNha.So();
			ServerPlayer a = s.getPlayerList().getPlayerByName(TEN_A);
			dung(a, lo, 2, 0);
			dung(s.getPlayerList().getPlayerByName(TEN_B), lo, -2, 0);
			String r = Bep.nhan(a);
			kiem("do: lap lo cho ca do", r == null && SoNha.so.lo.size() == 1, r);
		});
		cho(100);
		int[] chunk = new int[1];
		lam(() -> chunk[0] = w.getChunkSource().getLoadedChunksCount());
		do_(s, "san trong");
		lam(() -> {
			SoNha.Lo l = SoNha.so.lo.get(1);
			kiem("san chi co bep va nen: 0 diem", diem(l) == 0, l.do_ == null ? "chua do" : l.do_.nhom);
			int nhip = DoNha.demNhip, nhieu = DoNha.demNhieuNhat, o = DoNha.demO, sau = w.getChunkSource().getLoadedChunksCount();
			kiem("moi nhip khong qua 2000 o; 60025 o xong trong 31-40 nhip", nhieu > 0 && nhieu <= 2000 && nhip >= 31 && nhip <= 40 && o == 60_025, nhieu + " " + nhip + " " + o);
			kiem("so chunk dang nap khong doi", sau == chunk[0], chunk[0] + " " + sau);
			nhaMau(w, lo);
		});
		do_(s, "nha mau");
		lam(() -> {
			SoNha.Lo l = SoNha.so.lo.get(1);
			// giường 3 màu 9 + thảm 3 màu 9 + đèn 3 loại 9 + sách 2 loại 7 + cây 2 loại 7 = 41
			kiem("nha mau ra dung 41 diem, co Phong Ngu", diem(l) == 41 && l.do_.phong.equals(Set.of("ngu")), l.do_ == null ? "chua do" : l.do_.diem + " " + l.do_.nhom + " " + l.do_.phong);
			DoNha.trongCongTrinh = x -> true;
		});
		do_(s, "khanh thanh");
		lam(() -> {
			kiem("trong hop cong trinh khanh thanh +5", diem(SoNha.so.lo.get(1)) == 46, diem(SoNha.so.lo.get(1)));
			DoNha.trongCongTrinh = x -> false;
		});
		do_(s, "ngoai cong trinh");
		lam(() -> {
			kiem("ngoai cong trinh khong cong", diem(SoNha.so.lo.get(1)) == 41, diem(SoNha.so.lo.get(1)));
			xoaDoDac(w);
			BlockState thang = Blocks.OAK_STAIRS.defaultBlockState();
			doDac(w, lo.offset(3, 0, 3), thang.setValue(StairBlock.HALF, Half.TOP));
			doDac(w, lo.offset(5, 0, 3), thang);
			doDac(w, lo.offset(5, 1, 3), Blocks.STONE.defaultBlockState());
		});
		do_(s, "bac thang hong");
		lam(() -> {
			kiem("bac thang up nguoc hoac co khoi de tren: 0 diem ghe", diem(SoNha.so.lo.get(1)) == 0, diem(SoNha.so.lo.get(1)));
			doDac(w, lo.offset(7, 0, 3), Blocks.OAK_STAIRS.defaultBlockState());
		});
		do_(s, "bac thang dung");
		lam(() -> {
			kiem("bac thang nua duoi, phia tren trong: 4 diem", diem(SoNha.so.lo.get(1)) == 4, diem(SoNha.so.lo.get(1)));
			xoaDoDac(w);
			Entity ghe = EntityTypes.INTERACTION.create(w, EntitySpawnReason.COMMAND);
			ghe.snapTo(lo.getX() + 3.5, lo.getY(), lo.getZ() + 3.5, 0, 0);
			ghe.addTag("furniture");
			ghe.addTag("chair1");
			w.addFreshEntity(ghe);
			VAT.add(ghe);
		});
		do_(s, "ghe thuc the");
		lam(() -> {
			kiem("ghe thuc the mang the furniture va chair1: 4 diem", diem(SoNha.so.lo.get(1)) == 4, diem(SoNha.so.lo.get(1)));
			xoaDoDac(w);
			treoTranh(w, lo.offset(3, 1, -3), PaintingVariants.KEBAB);
			treoTranh(w, lo.offset(5, 1, -3), PaintingVariants.KEBAB);
		});
		do_(s, "hai tranh cung mau");
		lam(() -> {
			kiem("hai tranh cung mau: 4 diem", diem(SoNha.so.lo.get(1)) == 4, diem(SoNha.so.lo.get(1)));
			treoTranh(w, lo.offset(7, 1, -3), PaintingVariants.AZTEC);
		});
		do_(s, "tranh khac mau");
		lam(() -> {
			kiem("them tranh khac mau: 7 diem", diem(SoNha.so.lo.get(1)) == 7, diem(SoNha.so.lo.get(1)));
			xoaDoDac(w);
			Entity gia = EntityTypes.ARMOR_STAND.create(w, EntitySpawnReason.COMMAND);
			gia.snapTo(lo.getX() + 3.5, lo.getY(), lo.getZ() + 3.5, 0, 0);
			gia.setInvisible(true);
			w.addFreshEntity(gia);
			VAT.add(gia);
		});
		do_(s, "gia giap tang hinh");
		lam(() -> {
			kiem("gia giap tang hinh: 0 diem", diem(SoNha.so.lo.get(1)) == 0, diem(SoNha.so.lo.get(1)));
			VAT.get(0).setInvisible(false);
		});
		do_(s, "gia giap hien");
		lam(() -> {
			kiem("gia giap hien hinh: 4 diem", diem(SoNha.so.lo.get(1)) == 4, diem(SoNha.so.lo.get(1)));
			xoaDoDac(w);
			mep(w, lo);
		});
		do_(s, "mep hop");
		lam(() -> {
			SoNha.DoSo d = SoNha.so.lo.get(1).do_;
			kiem("truc x: dung mep tinh, ngoai mot o khong tinh", d != null && List.of("minecraft:blue_bed", "minecraft:red_bed").equals(d.nhom.get("giuong")), d == null ? "chua do" : d.nhom);
			kiem("truc y: dung mep tinh, ngoai mot o khong tinh", d != null && List.of("minecraft:lantern", "minecraft:soul_lantern").equals(d.nhom.get("den")), d == null ? "chua do" : d.nhom);
			kiem("truc z: dung mep tinh, ngoai mot o khong tinh", d != null && List.of("minecraft:red_carpet", "minecraft:white_carpet").equals(d.nhom.get("tham")), d == null ? "chua do" : d.nhom);
			xoaDoDac(w);
		});

		hangDoi(s, w, lo);
		lam(() -> nangLo(s.getPlayerList().getPlayerByName(TEN_A), s.getPlayerList().getPlayerByName(TEN_B), lo));
		lam(TuKiemMaiAmLo::sangDon);
	}

	/** Nhận, cách nhau, ở chung, rời, dời, đầy lò. */
	private static void loVaNha(ServerLevel w, ServerPlayer a, ServerPlayer b, BlockPos lo) {
		BlockState lua = Blocks.CAMPFIRE.defaultBlockState();
		CHUYEN.clear();
		dung(a, lo, 2, 0);
		String r = Bep.nhan(a);
		SoNha.Lo l1 = SoNha.loCua(a.getUUID());
		kiem("nhan: bep chay duoc", r == null && l1 != null && l1.cho().equals(lo) && a.getUUID().equals(l1.chu) && SoNha.so.lo.size() == 1, r);
		kiem("chay: bep chay true", Boolean.TRUE.equals(Bep.chay(l1)), Bep.chay(l1));
		dat(w, lo, lua.setValue(CampfireBlock.LIT, false));
		kiem("chay: bep tat false", Boolean.FALSE.equals(Bep.chay(l1)), Bep.chay(l1));
		dat(w, lo, lua);

		BlockPos c23 = lo.offset(23, 0, 0), c24 = lo.offset(24, 0, 0);
		dat(w, c23, lua);
		dung(b, c23, 2, 0);
		r = Bep.nhan(b);
		kiem("lo thu hai cach 23 khoi: tu choi", r != null && SoNha.so.lo.size() == 1, r);
		dat(w, c23, Blocks.AIR.defaultBlockState());
		dat(w, c24, Blocks.SOUL_CAMPFIRE.defaultBlockState());
		dung(b, c24, 2, 0);
		r = Bep.nhan(b);
		SoNha.Lo l2 = SoNha.loCua(b.getUUID());
		kiem("lo thu hai cach 24 khoi (lua linh hon): duoc", r == null && l2 != null && l2 != l1 && SoNha.so.lo.size() == 2, r);

		gioThu += 1000;
		dung(b, lo, -2, 0);
		r = Bep.oChung(b);
		kiem("o chung: hai nguoi mot lo, lo cu bot mot va thanh trong", r == null && SoNha.cuDan(l1).size() == 2 && SoNha.cuDan(l2).isEmpty() && l2.chu == null, r);
		gioThu += 1000;
		dung(b, c24, 2, 0);
		r = Bep.oChung(b);
		kiem("don sang lo khac: lo cu bot mot nguoi", r == null && SoNha.cuDan(l1).size() == 1 && SoNha.cuDan(l2).size() == 1 && b.getUUID().equals(l2.chu), r);

		// người thứ ba giả vào sau B nhưng đứng trước B trong sổ
		UUID c = UUID.randomUUID();
		SoNha.so.o.put(c, new SoNha.O(l1.id, "C", gioThu + 1_000_000_000L));
		gioThu += 1000;
		dung(b, lo, -2, 0);
		Bep.oChung(b);
		r = Bep.roi(a);
		kiem("chu roi: nguoi vao som nhat thanh chu", r == null && b.getUUID().equals(l1.chu), r);
		SoNha.so.o.remove(c);
		l1.chuyen.add(new SoNha.Chuyen(1, 1, "lap", a.getUUID(), "A", ""));
		r = Bep.roi(b);
		kiem("nguoi cuoi roi: lo trong, chuyen con", r == null && l1.chu == null && SoNha.so.lo.containsKey(l1.id) && l1.chuyen.size() == 1, r);
		dung(a, lo, 2, 0);
		r = Bep.nhan(a);
		kiem("nguoi khac nhan lai lo trong duoc", r == null && SoNha.loCua(a.getUUID()) == l1 && a.getUUID().equals(l1.chu) && l1.chuyen.size() == 1 && SoNha.so.lo.size() == 2, r);

		gioThu += 1000;
		dung(b, lo, -2, 0);
		Bep.oChung(b);
		BlockPos moi = lo.offset(0, 0, -6);
		dat(w, moi, lua);
		l1.do_ = new SoNha.DoSo();
		dung(b, moi, 0, -2);
		r = Bep.doi(b);
		kiem("doi: khong phai chu bi tu choi", r != null && l1.cho().equals(lo) && l1.do_ != null, r);
		dung(a, moi, 0, -2);
		r = Bep.doi(a);
		kiem("chu doi lo: cho moi, diem ve chua do, chuyen con", r == null && l1.cho().equals(moi) && l1.do_ == null && l1.chuyen.size() == 1, r);
		dung(a, lo, 2, 0);
		r = Bep.doi(a);
		kiem("chu doi lo ve cho cu", r == null && l1.cho().equals(lo), r);
		dat(w, moi, Blocks.AIR.defaultBlockState());
		BlockPos sat = lo.offset(6, 0, 0);
		dat(w, sat, lua);
		dung(a, sat, 2, 0);
		r = Bep.doi(a);
		kiem("doi toi cach lo khac 18 khoi: tu choi", r != null && l1.cho().equals(lo), r);
		dat(w, sat, Blocks.AIR.defaultBlockState());
		kiem("chuyen nha duoc ghi: lap, o, roi, doi", CHUYEN.containsAll(List.of("lap:", "o:", "roi:", "doi:")), CHUYEN);

		// đầy lò
		Bep.roi(b);
		SoNha.so.o.put(c, new SoNha.O(l2.id, "C", gioThu));
		l2.chu = c;
		CauHinh.loToiDa = 2;
		BlockPos xa = lo.offset(-30, 0, 0);
		dat(w, xa, lua);
		dung(b, xa, 2, 0);
		r = Bep.nhan(b);
		kiem("day lo, khong con lo trong: tu choi", r != null && SoNha.so.lo.size() == 2 && SoNha.loCua(b.getUUID()) == null, r);
		for (int i = 90; i <= 91; i++) {
			SoNha.Lo trong = new SoNha.Lo();
			trong.id = i;
			trong.x = lo.getX() + i * 100;
			SoNha.so.lo.put(i, trong);
		}
		CauHinh.loToiDa = 4;
		r = Bep.nhan(b);
		kiem("day lo: bo lo trong lau nhat", r == null && !SoNha.so.lo.containsKey(90) && SoNha.so.lo.containsKey(91) && SoNha.so.lo.size() == 4, r + " " + SoNha.so.lo.keySet());
		CauHinh.loToiDa = 200;
		dat(w, xa, Blocks.AIR.defaultBlockState());
		dat(w, c24, Blocks.AIR.defaultBlockState());
	}

	/** Bếp mới trong tầm cachLo của một lò: lò trống thì tiếp quản, lò còn người ở thì từ chối. */
	private static void tiepQuan(ServerLevel w, ServerPlayer a, ServerPlayer b, BlockPos lo) {
		SoNha.so = new SoNha.So();
		dat(w, lo, Blocks.CAMPFIRE.defaultBlockState());
		dung(a, lo, 2, 0);
		Bep.nhan(a);
		SoNha.Lo l = SoNha.loCua(a.getUUID());
		Bep.roi(a);
		l.chuyen.add(new SoNha.Chuyen(1, 1, "lap", a.getUUID(), "A", ""));
		l.do_ = new SoNha.DoSo();
		BlockPos moi = lo.offset(-10, 0, 0);
		dat(w, moi, Blocks.CAMPFIRE.defaultBlockState());
		dung(b, moi, -2, 0);
		CHUYEN.clear();
		String r = Bep.nhan(b);
		kiem("lo trong cach 10 khoi: nhan bep moi thi tiep quan lo cu", r == null && SoNha.so.lo.size() == 1 && SoNha.loCua(b.getUUID()) == l && b.getUUID().equals(l.chu)
			&& l.cho().equals(moi) && l.do_ == null && l.chuyen.size() == 1 && CHUYEN.equals(List.of("lap:")), r + " " + CHUYEN);
		dung(a, lo, 2, 0);
		r = Bep.nhan(a);
		kiem("lo con nguoi o cach 10 khoi: van tu choi", r != null && SoNha.so.lo.size() == 1 && l.cho().equals(moi) && SoNha.loCua(a.getUUID()) == null, r);
		dat(w, moi, Blocks.AIR.defaultBlockState());
	}

	private static SoNha.DoSo chamKhoi(Object... cap) {
		Map<Block, Integer> m = new LinkedHashMap<>();
		for (int i = 0; i < cap.length; i += 2) m.put(khoi((String) cap[i]).getBlock(), (Integer) cap[i + 1]);
		return DoNha.cham(m, Map.of(), false);
	}

	private static void cham() {
		int mot = chamKhoi("red_bed", 100).diem;
		int hai = chamKhoi("red_bed", 100, "blue_bed", 1).diem;
		int ba = chamKhoi("red_bed", 100, "blue_bed", 1, "green_bed", 1).diem;
		int bon = chamKhoi("red_bed", 100, "blue_bed", 1, "green_bed", 1, "white_bed", 1).diem;
		kiem("100 giuong cung mau 4; them mau 7; thu ba 9; thu tu van 9", mot == 4 && hai == 7 && ba == 9 && bon == 9, mot + " " + hai + " " + ba + " " + bon);
		kiem("Thu Phong: du thi co, bot mot ke thi mat", chamKhoi("bookshelf", 11, "lectern", 1).phong.contains("thu") && !chamKhoi("bookshelf", 10, "lectern", 1).phong.contains("thu")
			&& !chamKhoi("bookshelf", 12).phong.contains("thu"), "");
		kiem("Kho: du thi co, bot mot ruong thi mat", chamKhoi("chest", 8, "decorated_pot", 1, "skeleton_skull", 1).phong.contains("kho")
			&& !chamKhoi("chest", 7, "decorated_pot", 1, "skeleton_skull", 1).phong.contains("kho") && !chamKhoi("chest", 8, "decorated_pot", 2).phong.contains("kho"), "");
		kiem("Xuong: du thi co, bot de thi mat", chamKhoi("crafting_table", 1, "anvil", 1, "grindstone", 1).phong.contains("xuong")
			&& !chamKhoi("crafting_table", 1, "grindstone", 1).phong.contains("xuong"), "");
		kiem("Phong Ngu: du thi co, bot den thi mat", chamKhoi("red_bed", 1, "white_carpet", 1, "lantern", 1).phong.contains("ngu")
			&& !chamKhoi("red_bed", 1, "white_carpet", 1).phong.contains("ngu"), "");
	}

	private static void nhaMau(ServerLevel w, BlockPos lo) {
		String[] mon = {"red_bed", "blue_bed", "green_bed", "red_bed", "white_carpet", "red_carpet", "blue_carpet", "white_carpet", "lantern", "soul_lantern", "glowstone",
			"lantern", "bookshelf", "lectern", "bookshelf", "flower_pot", "azalea"};
		for (int i = 0; i < mon.length; i++) doDac(w, lo.offset(i - 8, 0, 5), khoi(mon[i]));
	}

	/** Mỗi trục: hai món khác loại ở đúng hai mép, hai món khác loại nữa ngay ngoài mép. */
	private static void mep(ServerLevel w, BlockPos lo) {
		doDac(w, lo.offset(24, 0, 0), khoi("red_bed"));
		doDac(w, lo.offset(-24, 0, 0), khoi("blue_bed"));
		doDac(w, lo.offset(25, 0, 0), khoi("green_bed"));
		doDac(w, lo.offset(-25, 0, 0), khoi("white_bed"));
		doDac(w, lo.offset(2, 12, 0), khoi("lantern"));
		doDac(w, lo.offset(2, -12, 0), khoi("soul_lantern"));
		doDac(w, lo.offset(2, 13, 0), khoi("glowstone"));
		doDac(w, lo.offset(2, -13, 0), khoi("sea_lantern"));
		doDac(w, lo.offset(4, 0, 24), khoi("white_carpet"));
		doDac(w, lo.offset(4, 0, -24), khoi("red_carpet"));
		doDac(w, lo.offset(4, 0, 25), khoi("blue_carpet"));
		doDac(w, lo.offset(4, 0, -25), khoi("black_carpet"));
	}

	private static void treoTranh(ServerLevel w, BlockPos cho, ResourceKey<PaintingVariant> mau) {
		doDac(w, cho.north(), Blocks.STONE.defaultBlockState());
		Painting t = new Painting(w, cho, Direction.SOUTH, w.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT).getOrThrow(mau));
		w.addFreshEntity(t);
		VAT.add(t);
	}

	/** Van tải, hạn hoãn, nghỉ giữa hai lần đo, công tắc và dời lò giữa chừng. */
	private static void hangDoi(MinecraftServer s, ServerLevel w, BlockPos lo) {
		lam(() -> {
			SoNha.so.lo.get(1).do_ = null;
			DoNha.msNhip = x -> 43;
			gioThu += 61_000;
			DoNha.demNhip = 0;
			String r = DoNha.xin(s.getPlayerList().getPlayerByName(TEN_A));
			if (r != null) kiem("xin do (43 ms)", false, r);
		});
		cho(40);
		lam(() -> {
			kiem("nhip 43 ms: dung yen", DoNha.dangDo() && DoNha.demNhip == 0 && SoNha.so.lo.get(1).do_ == null, DoNha.demNhip);
			DoNha.msNhip = x -> 41;
		});
		VIEC.add(doi("41 ms chay tiep", 200, () -> !DoNha.dangDo()));
		lam(() -> {
			ServerPlayer a = s.getPlayerList().getPlayerByName(TEN_A);
			kiem("nhip 41 ms: chay tiep toi xong", SoNha.so.lo.get(1).do_ != null, DoNha.demNhip);
			gioThu += 59_000;
			String r = DoNha.xin(a);
			kiem("do lai sau 59 giay: tu choi", r != null && !DoNha.dangDo(), r);
			gioThu += 1000;
			r = DoNha.xin(a);
			kiem("do lai sau 60 giay: duoc", r == null && DoNha.dangDo(), r);
		});
		VIEC.add(doi("do lai xong", 200, () -> !DoNha.dangDo()));
		lam(() -> {
			SoNha.so.lo.get(1).do_ = null;
			DoNha.msNhip = x -> 43;
			gioThu += 61_000;
			DoNha.xin(s.getPlayerList().getPlayerByName(TEN_A));
		});
		cho(5);
		lam(() -> {
			boolean truoc = DoNha.dangDo();
			gioThu += 61_000;
			DoNha.tick(s);
			kiem("hoan qua 60 giay: huy, khong ghi diem", truoc && !DoNha.dangDo() && SoNha.so.lo.get(1).do_ == null, truoc);
			DoNha.msNhip = x -> 1;
			String r = DoNha.xin(s.getPlayerList().getPlayerByName(TEN_A));
			kiem("do bi huy: xin do lai ngay duoc", r == null && DoNha.dangDo(), r);
		});
		cho(5);
		lam(() -> {
			kiem("dang do giua chung", DoNha.dangDo(), DoNha.demNhip);
			CongTac.dat("maiam", false);
		});
		cho(40);
		lam(() -> CongTac.dat("maiam", true));
		cho(40);
		lam(() -> {
			kiem("cong tac tat giua chung: khong ghi diem", SoNha.so.lo.get(1).do_ == null && !DoNha.dangDo(), diem(SoNha.so.lo.get(1)));
			gioThu += 61_000;
			DoNha.xin(s.getPlayerList().getPlayerByName(TEN_A));
		});
		cho(5);
		lam(() -> SoNha.so.lo.get(1).x += 1);
		cho(40);
		lam(() -> {
			kiem("lo bi doi cho giua chung: bo luot", SoNha.so.lo.get(1).do_ == null && !DoNha.dangDo(), diem(SoNha.so.lo.get(1)));
			SoNha.so.lo.get(1).x = lo.getX();
		});
	}

	private static void trangBi(ServerPlayer p, int xp, ItemStack... mon) {
		p.getInventory().clearContent();
		for (int i = 0; i < mon.length; i++) p.getInventory().setItem(i, mon[i].copy());
		p.setExperienceLevels(0);
		p.setExperiencePoints(0);
		p.giveExperiencePoints(xp);
	}

	private static void tuChoi(String ten, ServerPlayer p) {
		List<ItemStack> tui = chup(p);
		long xp = KinhNghiem.co(p);
		int bac = NangLo.bac(p), chuyen = CHUYEN.size();
		String r = NangLo.lyDo(p);
		boolean ok = NangLo.nang(p);
		kiem(ten + ": tu choi, tui va XP nguyen ven", r != null && !ok && nhuCu(p, tui) && KinhNghiem.co(p) == xp && NangLo.bac(p) == bac && CHUYEN.size() == chuyen, r);
	}

	private static void nangLo(ServerPlayer a, ServerPlayer b, BlockPos lo) {
		SoNha.Lo l = SoNha.so.lo.get(1);
		SoNha.DoSo d = new SoNha.DoSo();
		l.do_ = d;
		d.luc = gioThu;
		d.diem = 0;
		dung(a, lo, 2, 0);
		HoSo.ghiSo(a, "maiam.bac", 0);
		CHUYEN.clear();
		trangBi(a, 0, new ItemStack(Items.COBBLESTONE, 16));
		boolean ok = NangLo.nang(a);
		kiem("nang bac 1: 16 da cuoi, 0 XP", ok && NangLo.bac(a) == 1 && NangLo.dem(a, "minecraft:cobblestone") == 0, ok + " " + NangLo.bac(a));

		ItemStack go = new ItemStack(Items.OAK_LOG, 64), ngoc = new ItemStack(Items.EMERALD, 16);
		d.diem = 10;
		trangBi(a, 350, go, go, new ItemStack(Items.EMERALD, 15));
		tuChoi("thieu 1 ngoc", a);
		trangBi(a, 349, go, go, ngoc);
		tuChoi("thieu 1 XP", a);
		trangBi(a, 350, go, go, ngoc);
		d.diem = 9;
		tuChoi("tien nghi kem 1", a);
		d.diem = 10;
		d.luc = gioThu - 11 * 60_000L;
		tuChoi("lan do 11 phut truoc", a);
		d.luc = gioThu;
		ItemStack rieng = new ItemStack(Items.EMERALD);
		rieng.set(DataComponents.CUSTOM_NAME, Component.literal("Ngoc rieng"));
		trangBi(a, 350, go, go, new ItemStack(Items.EMERALD, 15), rieng);
		tuChoi("ngoc co ten rieng khong duoc tinh", a);
		trangBi(a, 350, go, go, ngoc);
		a.setGameMode(GameType.CREATIVE);
		tuChoi("sang tao", a);
		a.setGameMode(GameType.SURVIVAL);
		dung(a, lo, 20, 0);
		tuChoi("dung ngoai vung nha", a);
		dung(a, lo, 2, 0);
		trangBi(b, 350, go, go, ngoc);
		HoSo.ghiSo(b, "maiam.bac", 1);
		SoNha.so.o.remove(b.getUUID());
		tuChoi("khong o lo nay", b);

		trangBi(a, 360, go, go, new ItemStack(Items.BIRCH_LOG, 2), new ItemStack(Items.EMERALD, 17));
		ok = NangLo.nang(a);
		kiem("du: tru dung so, du giu lai", ok && NangLo.bac(a) == 2 && NangLo.dem(a, "#minecraft:logs") == 2 && NangLo.dem(a, "minecraft:emerald") == 1 && KinhNghiem.co(a) == 10,
			ok + " " + NangLo.dem(a, "#minecraft:logs") + " " + NangLo.dem(a, "minecraft:emerald") + " " + KinhNghiem.co(a));
		kiem("nang ghi chuyen bac", CHUYEN.equals(List.of("bac:1", "bac:2")), CHUYEN);
		tuChoi("bam lan hai", a);

		HoSo.ghiSo(a, "maiam.bac", 10);
		d.diem = 126;
		trangBi(a, 20_000, new ItemStack(Items.EMERALD, 64), new ItemStack(Items.NETHERITE_INGOT, 2));
		tuChoi("bac 10: khong nang nua", a);
	}
}
