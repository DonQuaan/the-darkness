package dqmaiam;

import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.KinhNghiem;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm chuyện nhà, món khoe, lời nhắn, thực thể (cần Carpet): lệnh dq15-tukiem-maiam-chuyen, kết quả ở log, dòng [Thu]. */
final class TuKiemMaiAmChuyen {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "MaiAmChThu";
	private static final List<String> KHOA = List.of("maiam", "maiam.nep", "maiam.vang", "maiam.khach");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	/** UUID -> lúc được nạp vào thế giới thì sổ đã ghi nó chưa. */
	private static final Map<UUID, Boolean> LUC_NAP = new java.util.HashMap<>();
	private static boolean dangDon;
	private static int dem;
	private static int dat;
	private static int hong;

	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemMaiAmChuyen() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (!VIEC.isEmpty() && e.entityTags().contains(Vat.THE)) LUC_NAP.put(e.getUUID(), SoNha.so.lo.values().stream().anyMatch(l -> l.vat.containsValue(e.getUUID())));
		});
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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-maiam-chuyen")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				LUC_NAP.clear();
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
		LOG.info("[Thu] {} maiam-chuyen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	// ---------- tiện ích của sân thử ----------

	private static int soVat(ServerLevel w, BlockPos o) {
		return w.getEntitiesOfClass(Entity.class, new AABB(o).inflate(8), e -> e.entityTags().contains(Vat.THE) && e.isAlive()).size();
	}

	private static CompoundTag nbt(Entity e) {
		TagValueOutput ra = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, e.registryAccess());
		e.saveWithoutId(ra);
		return ra.buildResult();
	}

	private static String chuNoi(Entity e) {
		return ComponentSerialization.CODEC.parse(e.registryAccess().createSerializationContext(NbtOps.INSTANCE), nbt(e).get("text")).getOrThrow().getString();
	}

	private static ItemStack monNoi(SoNha.Lo l) {
		Entity e = Vat.cua(l, Vat.MON);
		if (e == null) return ItemStack.EMPTY;
		return ItemStack.CODEC.parse(e.registryAccess().createSerializationContext(NbtOps.INSTANCE), nbt(e).get("item")).getOrThrow();
	}

	private static Entity khoiThu(ServerLevel w, BlockPos o) {
		Entity e = EntityTypes.BLOCK_DISPLAY.create(w, EntitySpawnReason.COMMAND);
		e.snapTo(o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, 0, 0);
		return e;
	}

	/** Tính lại từng điều kiện của Vat.dung ngay trước khi gọi; rỗng = đủ cả. */
	private static List<String> thieu(ServerLevel w, SoNha.Lo l, String vai, BlockPos cho) {
		List<String> ra = new ArrayList<>();
		if (!CongTac.bat("maiam")) ra.add("maiam tat");
		if (SoNha.so.ngung) ra.add("so ngung");
		if (SoNha.so.lo.get(l.id) != l) ra.add("lo khong con trong so");
		for (BlockPos p : List.of(l.cho(), cho)) {
			if (!w.areEntitiesLoaded(ChunkPos.pack(p))) ra.add("chua nap thuc the o " + p.toShortString());
			if (!w.isPositionEntityTicking(p)) ra.add("thuc the chua chay o " + p.toShortString());
		}
		if (Vat.cua(l, vai) != null) ra.add("vai " + vai + " dang co vat song");
		return ra;
	}

	private static long soDong(SoNha.Lo l, String ma) {
		return l.chuyen.stream().filter(c -> c.ma().equals(ma)).count();
	}

	private static void giay(ServerPlayer p, int lan) {
		for (int i = 0; i < lan; i++) ChuyenNha.moiGiay(p);
	}

	private static SoNha.Lo loMoi(int id, BlockPos o, UUID chu, String tenChu) {
		SoNha.Lo l = new SoNha.Lo();
		l.id = id;
		l.x = o.getX();
		l.y = o.getY();
		l.z = o.getZ();
		l.chu = chu;
		SoNha.so.lo.put(id, l);
		SoNha.so.o.put(chu, new SoNha.O(id, tenChu, id));
		return l;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 8, 200, sinh.getZ() + 8);
		Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		boolean[] cu = new boolean[4];
		UUID[] id = new UUID[1];
		List<ItemStack> tui = new ArrayList<>();
		Map<BlockPos, BlockState> khoi = new java.util.LinkedHashMap<>();
		Path[] tam = new Path[1];
		Path tepThat = SoNha.tep;
		SoNha.So soThat = SoNha.so;
		String daGhiThat = SoNha.daGhi;
		Function<ServerPlayer, SoNha.Lo> trongCu = ChuyenNha.trongNha;
		ToIntFunction<ServerPlayer> nghiCu = ChuyenNha.nghiLien;
		LongSupplier ngayCu = ChuyenNha.ngay, gioCu = DqMaiAm.gio;
		BiConsumer<ServerPlayer, Component> noiCu = ChuyenNha.noi;
		int heCu = DqMaiAm.heSoThu;

		SoNha.Lo[] trong = new SoNha.Lo[1];
		int[] nghi = new int[1];
		long[] hom = {1000};
		List<String> noi = new ArrayList<>();
		SoNha.Lo[] lo = new SoNha.Lo[2]; // 0 = nhà mình, 1 = nhà bạn
		UUID ban = UUID.randomUUID(), chuKia = UUID.randomUUID();
		long[] truoc = new long[2];
		double[] hoi = new double[1];
		Entity[] vat = new Entity[2];
		List<String> thieu = new ArrayList<>();

		DON.add(buoc(() -> {
			Vat.goHet();
			KhachGhe.tuNhip = true;
			ChuyenNha.trongNha = trongCu;
			ChuyenNha.nghiLien = nghiCu;
			ChuyenNha.ngay = ngayCu;
			ChuyenNha.noi = noiCu;
			DqMaiAm.gio = gioCu;
			DqMaiAm.heSoThu = heCu;
			SoNha.tep = tepThat;
			SoNha.so = soThat;
			SoNha.daGhi = daGhiThat;
			khoi.forEach((p, st) -> w.setBlock(p, st, 18));
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) CongTac.dat(KHOA.get(i), cu[i]);
			CongTac.dat("maiam", cu[0]);
			ServerPlayer p = ai.get();
			if (p == null) return;
			ChuyenNha.quen(p.getUUID());
			var inv = p.getInventory();
			for (int i = 0; i < tui.size(); i++) inv.setItem(i, tui.get(i).copy());
			p.setExperienceLevels(0);
			p.setExperiencePoints(0);
			((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			lenhMc(s, "player " + TEN + " kill");
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.get() == null));
		DON.add(buoc(() -> {
			if (id[0] != null) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id[0]);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id[0] + ".json"));
			}
			if (tam[0] != null) {
				try (var ds = Files.newDirectoryStream(tam[0])) {
					for (Path f : ds) Files.delete(f);
				}
				Files.delete(tam[0]);
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("maiam");
			CongTac.dat("maiam", true);
			for (int i = 1; i < 4; i++) {
				cu[i] = CongTac.bat(KHOA.get(i));
				CongTac.dat(KHOA.get(i), false);
			}
			// maiam.khach tắt thì mỗi giây KhachGhe gỡ mọi vật vai khách không có lượt ghé, tức cả vật thử của bài này
			KhachGhe.goHet();
			KhachGhe.tuNhip = false;
			Vat.goHet();
			tam[0] = Files.createTempDirectory("dq-maiam-ch");
			SoNha.tep = tam[0].resolve("maiam.json");
			SoNha.so = new SoNha.So();
			SoNha.daGhi = "";
			ChuyenNha.trongNha = p -> trong[0];
			ChuyenNha.nghiLien = p -> nghi[0];
			ChuyenNha.ngay = () -> hom[0];
			ChuyenNha.noi = (p, c) -> noi.add(c.getString());
			for (int x = -2; x <= 2; x++) {
				for (int z = -2; z <= 2; z++) {
					BlockPos o = san.offset(x, -1, z);
					khoi.put(o, w.getBlockState(o));
					w.setBlock(o, Blocks.STONE.defaultBlockState(), 18);
				}
			}
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + san.getY() + " " + (san.getZ() + 1.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			p.teleportTo(san.getX() + 0.5, san.getY(), san.getZ() + 1.5);
			p.setGameMode(GameType.SURVIVAL);
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) tui.add(inv.getItem(i).copy());
			inv.clearContent();
			truoc[0] = KinhNghiem.co(p);
			truoc[1] = HoSo.tanTinh(p);
			hoi[0] = HoSo.docThuc(p, "maiam.hoi");
			lo[0] = loMoi(1, san, p.getUUID(), TEN);
			lo[1] = loMoi(2, san.offset(1000, 0, 0), chuKia, "ChuNhaKia");
			SoNha.so.o.put(ban, new SoNha.O(1, "BanCungNha", 50));
		});

		// ---------- sổ chuyện ----------
		lam(() -> {
			ServerPlayer p = ai.get();
			SoNha.Lo l = lo[1];
			for (int i = 0; i < 61; i++) ChuyenNha.ghi(l, "doi", p, "");
			kiem("so giu 60 dong, dong 61 day dong cu nhat, seq van tang", l.chuyen.size() == 60 && l.chuyen.getFirst().seq() == 2 && l.chuyen.getLast().seq() == 61 && l.seq == 61,
				l.chuyen.size() + " " + l.seq);
			CongTac.dat("maiam", false);
			ChuyenNha.ghi(l, "doi", p, "");
			CongTac.dat("maiam", true);
			kiem("maiam tat: khong ghi", l.seq == 61, l.seq);
			l.chuyen.clear();

			ChuyenNha.ghi(l, "doi", p, "");
			List<SoNha.Chuyen> cuTruoc = List.copyOf(l.chuyen);
			for (int i = 0; i < 30; i++) {
				ChuyenNha.ghi(l, "o", p, "");
				ChuyenNha.ghi(l, "roi", p, "");
			}
			kiem("o chung roi roi 30 lan trong mot ngay: so chi them 2 dong, chuyen cu con nguyen", l.chuyen.size() == 3 && l.chuyen.getFirst().equals(cuTruoc.getFirst())
				&& soDong(l, "o") == 1 && soDong(l, "roi") == 1 && l.seq == 64, l.chuyen.size() + " " + l.seq);
			l.chuyen.clear();

			List<String> sai = new ArrayList<>();
			for (String ma : List.of("lap", "doi", "bac", "o", "roi", "ghe", "la", "boss", "raid", "ve", "lat", "moc")) {
				int n = ChuyenNha.MAU.getOrDefault(ma, List.of()).size();
				if (n < 2) sai.add(ma + " thieu mau");
				for (int i = 0; i < n; i++) {
					String them = ma.equals("la") ? "tho_ve" : ma.equals("boss") ? "Chúa Tể Vực Sâu Ngàn Năm" : "365";
					String cau = ChuyenNha.chu(new SoNha.Chuyen(i, 1, ma, null, "Abcdefgh_1234567", them));
					if (cau.isBlank() || cau.length() >= 140 || cau.indexOf('{') >= 0) sai.add(ma + " " + i + " " + cau);
				}
			}
			kiem("moi ma co it nhat 2 mau, cau day du duoi 140 ky tu", sai.isEmpty(), sai);

			trong[0] = l;
			ChuyenNha.quen(p.getUUID());
			giay(p, 60);
			trong[0] = null;
			giay(p, 1);
			trong[0] = l;
			giay(p, 119);
			kiem("ban ghe 119 giay (dut quang khong cong don): chua ghi", soDong(l, "ghe") == 0, soDong(l, "ghe"));
			giay(p, 1);
			kiem("ban ghe du 120 giay: ghi mot dong", soDong(l, "ghe") == 1, soDong(l, "ghe"));
			trong[0] = null;
			giay(p, 1);
			trong[0] = l;
			giay(p, 130);
			kiem("ghe lai cung ngay: khong ghi them", soDong(l, "ghe") == 1, soDong(l, "ghe"));
			trong[0] = lo[0];
			giay(p, 130);
			kiem("nguoi trong nha: khong tinh la ghe", soDong(lo[0], "ghe") == 0, soDong(lo[0], "ghe"));

			ChuyenNha.bossHa("thu_boss", Set.of(ban));
			ChuyenNha.bossHa("thu_boss", Set.of(ban, p.getUUID()));
			kiem("boss: nguoi trong nha du cong thi ghi, ha lai cung ngay khong ghi", soDong(lo[0], "boss") == 1, soDong(lo[0], "boss"));
			hom[0]++;
			ChuyenNha.bossHa("thu_boss", Set.of(ban));
			kiem("boss: sang ngay ghi lai", soDong(lo[0], "boss") == 2, soDong(lo[0], "boss"));
			long tongTruoc = SoNha.so.lo.values().stream().mapToLong(x -> x.chuyen.size()).sum();
			ChuyenNha.bossHa("thu_boss_2", Set.of(UUID.randomUUID()));
			ChuyenNha.raidThang(Set.of(UUID.randomUUID()));
			long tongSau = SoNha.so.lo.values().stream().mapToLong(x -> x.chuyen.size()).sum();
			kiem("boss, raid cua nguoi khong o nha nao: 0 dong", tongTruoc == tongSau, tongTruoc + " " + tongSau);
			ChuyenNha.raidThang(Set.of(ban, p.getUUID()));
			kiem("raid: moi tran moi lo mot dong", soDong(lo[0], "raid") == 1, soDong(lo[0], "raid"));

			long nay = 10_000_000_000L;
			DqMaiAm.gio = () -> nay;
			trong[0] = lo[0];
			HoSo.ghiSo(p, "maiam.velo", 1);
			HoSo.ghiSo(p, "maiam.ve", nay - 23L * 3600 * 1000);
			giay(p, 1);
			long ve23 = soDong(lo[0], "ve");
			HoSo.ghiSo(p, "maiam.ve", nay - 25L * 3600 * 1000);
			giay(p, 3);
			kiem("ve sau 23 gio khong ghi, sau 25 gio ghi dung mot dong", ve23 == 0 && soDong(lo[0], "ve") == 1, ve23 + " " + soDong(lo[0], "ve"));

			trong[0] = null;
			giay(p, 1);
			p.setHealth(7);
			trong[0] = lo[0];
			giay(p, 1);
			long lat7 = soDong(lo[0], "lat");
			trong[0] = null;
			giay(p, 1);
			p.setHealth(6);
			trong[0] = lo[0];
			giay(p, 2);
			trong[0] = null;
			giay(p, 1);
			trong[0] = lo[0];
			giay(p, 1);
			p.setHealth(p.getMaxHealth());
			kiem("ve toi nha voi 7 mau khong ghi, 6 mau ghi mot lan trong ngay", lat7 == 0 && soDong(lo[0], "lat") == 1, lat7 + " " + soDong(lo[0], "lat"));

			lo[0].lap = hom[0] - 49;
			ChuyenNha.sangNgay(hom[0]);
			long m0 = soDong(lo[0], "moc");
			ChuyenNha.sangNgay(hom[0] + 1);
			ChuyenNha.sangNgay(hom[0] + 2);
			kiem("moc 50 ngay: ghi dung mot lan khi buoc qua", m0 == 0 && soDong(lo[0], "moc") == 1, m0 + " " + soDong(lo[0], "moc"));
		});

		// ---------- bếp kể ----------
		lam(() -> {
			ServerPlayer p = ai.get();
			SoNha.Lo l = lo[0];
			l.chuyen.clear();
			l.seq = 0;
			hom[0] += 10;
			trong[0] = l;
			HoSo.ghiSo(p, "maiam.nghelo", 1);
			HoSo.ghiSo(p, "maiam.nghe", 0);
			for (int i = 1; i <= 5; i++) l.chuyen.add(new SoNha.Chuyen(++l.seq, hom[0], "o", ban, "Ban" + i, ""));
			l.chuyen.add(new SoNha.Chuyen(++l.seq, hom[0], "bac", p.getUUID(), TEN, "2"));
			noi.clear();
			nghi[0] = 59;
			giay(p, 1);
			kiem("ke: 59 giay nghi chua ke", noi.isEmpty(), noi);
			nghi[0] = 60;
			giay(p, 1);
			kiem("ke: 60 giay dung 3 dong moi nhat, khong ke viec cua minh", noi.size() == 3 && noi.get(0).contains("Ban3") && noi.get(2).contains("Ban5")
				&& noi.stream().noneMatch(x -> x.contains(TEN)), noi);
			noi.clear();
			l.chuyen.add(new SoNha.Chuyen(++l.seq, hom[0], "o", ban, "Ban6", ""));
			giay(p, 5);
			kiem("ke: lan hai trong ngay khong ke", noi.isEmpty(), noi);
			hom[0]++;
			giay(p, 1);
			kiem("ke: sang ngay ke dong moi", noi.size() == 1 && noi.get(0).contains("Ban6"), noi);
			noi.clear();
			hom[0]++;
			giay(p, 1);
			kiem("ke: het chuyen moi thi im", noi.isEmpty(), noi);
			HoSo.ghiSo(p, "maiam.nghelo", 2);
			HoSo.ghiSo(p, "maiam.nghe", 0);
			giay(p, 1);
			kiem("don sang lo khac: khong ke chuyen cu", noi.isEmpty() && HoSo.docSo(p, "maiam.nghe") == l.seq, noi);
			nghi[0] = 0;
		});

		// ---------- lời nhắn, món khoe ----------
		lam(() -> {
			ServerPlayer p = ai.get();
			SoNha.Lo l = lo[0];
			trong[0] = null;
			kiem("ngoai moi nha: loi nhan va khoe bi tu choi", MonKhoe.nhan(p, "chao") != null && MonKhoe.khoe(p) != null && l.loi.isEmpty(), l.loi.size());
			trong[0] = l;
			MonKhoe.nhan(p, "cau cu");
			String r = MonKhoe.nhan(p, "a".repeat(61));
			kiem("loi nhan 61 ky tu cat con 60, cau moi thay cau cu", r == null && l.loi.size() == 1 && l.loi.get(p.getUUID()).chu().equals("a".repeat(60)), l.loi);
			MonKhoe.nhan(p, "§4com \"để\" phần\n}{");
			String chu = l.loi.get(p.getUUID()).chu();
			kiem("loi nhan: bo § va ky tu dieu khien, giu ngoac", chu.equals("4com \"để\" phần}{"), chu);
			kiem("loi nhan trong: tu choi, giu cau cu", MonKhoe.nhan(p, " §\n ") != null && l.loi.get(p.getUUID()).chu().equals(chu), l.loi);

			String dao = MonKhoe.sach("Nha\u202EAn", 40);
			kiem("ten co U+202E: ky tu do bi bo", dao.equals("NhaAn"), dao);
			kiem("loi nhan chi gom U+200B: bi tu choi", MonKhoe.nhan(p, "\u200B\u200B") != null && l.loi.get(p.getUUID()).chu().equals(chu), l.loi);

			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			kiem("khoe tay khong: tu choi", MonKhoe.khoe(p) != null && l.khoe.isEmpty(), l.khoe.size());
			ItemStack kiemThu = new ItemStack(Items.NETHERITE_SWORD);
			CompoundTag rieng = new CompoundTag();
			rieng.putString("dq", "huyen_thoai");
			kiemThu.set(DataComponents.CUSTOM_DATA, CustomData.of(rieng));
			kiemThu.enchant(p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 5);
			kiemThu.set(DataComponents.CUSTOM_NAME, Component.literal("Kiếm \"§\" thử"));
			p.setItemInHand(InteractionHand.MAIN_HAND, kiemThu.copy());
			String rk = MonKhoe.khoe(p);
			Vat.soat(s);
			ItemStack hien = monNoi(l);
			kiem("khoe kiem: thuc the khong CUSTOM_DATA, khong phep, chi mang thanh phan hinh", rk == null && hien.is(Items.NETHERITE_SWORD) && !hien.has(DataComponents.CUSTOM_DATA)
				&& !hien.isEnchanted() && BuiltInRegistries.DATA_COMPONENT_TYPE.stream().allMatch(t -> MonKhoe.HINH.contains(t) || Objects.equals(hien.get(t), new ItemStack(hien.getItem()).get(t))),
				rk + " " + hien.getComponentsPatch());
			kiem("mon that trong tay khong bi sua", ItemStack.matches(p.getMainHandItem(), kiemThu), p.getMainHandItem());
			Entity chuE = Vat.cua(l, Vat.CHU);
			String t = chuE == null ? "" : chuNoi(chuE);
			kiem("chu noi: ten chu nha va ten mon, con ngoac, het §", t.contains("Nhà của " + TEN) && t.contains("Kiếm \"\" thử"), t);

			ItemStack ao = new ItemStack(Items.LEATHER_CHESTPLATE);
			ao.set(DataComponents.DYED_COLOR, new DyedItemColor(0x3366CC));
			p.setItemInHand(InteractionHand.MAIN_HAND, ao);
			MonKhoe.khoe(p);
			SoNha.Khoe k = l.khoe.get(p.getUUID());
			ItemStack dung = MonKhoe.monHien(k, p.registryAccess());
			kiem("khoe mon thu hai thay mon dau, giu mau nhuom", l.khoe.size() == 1 && dung.is(Items.LEATHER_CHESTPLATE) && dung.get(DataComponents.DYED_COLOR) != null
				&& dung.get(DataComponents.DYED_COLOR).rgb() == 0x3366CC, k);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

			l.khach.put("ong_do", 3);
			DqMaiAm.heSoThu = 10;
			Vat.soat(s);
			ItemStack a = monNoi(l);
			Vat.soat(s);
			ItemStack b = monNoi(l);
			kiem("10 giay doi giua mon khoe va ky vat", a.is(Items.BOOK) != b.is(Items.BOOK) && (a.is(Items.BOOK) || a.is(Items.LEATHER_CHESTPLATE))
				&& (b.is(Items.BOOK) || b.is(Items.LEATHER_CHESTPLATE)) && soVat(w, san) == 2, a + " " + b + " " + soVat(w, san));
			MonKhoe.boKhoe(p);
			l.khach.clear();
			Vat.soat(s);
			kiem("bo khoe thi het mon noi, con chu", l.khoe.isEmpty() && Vat.cua(l, Vat.MON) == null && soVat(w, san) == 1, soVat(w, san));
			DqMaiAm.heSoThu = heCu;
		});

		// ---------- sáng tạo, rời nhà ----------
		lam(() -> {
			ServerPlayer p = ai.get();
			SoNha.Lo l = lo[0];
			trong[0] = l;
			Map<UUID, SoNha.Loi> loiCu = Map.copyOf(l.loi);
			p.setGameMode(GameType.CREATIVE);
			String r = MonKhoe.nhan(p, "nhan khi sang tao");
			p.setGameMode(GameType.SURVIVAL);
			kiem("sang tao nhan: bi tu choi, so khong doi", r != null && l.loi.equals(loiCu), r + " " + l.loi);

			SoNha.O o = SoNha.so.o.get(p.getUUID());
			SoNha.Khoe mon = new SoNha.Khoe(TEN, "minecraft:stick", new com.google.gson.JsonObject(), false);
			SoNha.Loi cau = new SoNha.Loi(TEN, hom[0], "chao");
			l.khoe.put(p.getUUID(), mon);
			l.khoe.put(ban, mon);
			l.loi.put(p.getUUID(), cau);
			l.loi.put(ban, cau);
			String roi = Bep.roi(p);
			kiem("roi nha: mon khoe va loi nhan cua nguoi do o lo cu mat, cua nguoi khac con", roi == null && !l.khoe.containsKey(p.getUUID()) && !l.loi.containsKey(p.getUUID())
				&& l.khoe.containsKey(ban) && l.loi.containsKey(ban), roi + " " + l.khoe.keySet() + " " + l.loi.keySet());
			// trả người thử về làm chủ lò cho các bước sau
			SoNha.so.o.put(p.getUUID(), o);
			l.chu = p.getUUID();
			l.khoe.clear();
			l.loi.remove(ban);
			l.loi.put(p.getUUID(), cau);
		});

		// ---------- dựng, gỡ theo khoảng cách ----------
		lam(() -> {
			ServerPlayer p = ai.get();
			SoNha.Lo l = lo[0];
			p.setGameMode(GameType.CREATIVE);
			Vat.goHet();
			p.teleportTo(san.getX() + 40.5, san.getY(), san.getZ() + 0.5);
			Vat.soat(s);
			kiem("cach 40 khoi, chua dung: khong dung", soVat(w, san) == 0, soVat(w, san));
			p.teleportTo(san.getX() + 30.5, san.getY(), san.getZ() + 0.5);
			Vat.soat(s);
			Entity e = Vat.cua(l, Vat.CHU);
			kiem("cach 30 khoi: dung", e != null && soVat(w, san) == 1, soVat(w, san));
			l.ten = "Nhà Đổi Tên";
			DqMaiAm.heSoThu = 10;
			Vat.soat(s);
			kiem("cach hon 24 khoi: khong doi noi dung", Vat.cua(l, Vat.CHU) == e, chuNoi(Vat.cua(l, Vat.CHU)));
			p.teleportTo(san.getX() + 20.5, san.getY(), san.getZ() + 0.5);
			Vat.soat(s);
			Entity moi = Vat.cua(l, Vat.CHU);
			kiem("trong 24 khoi: noi dung doi thi dung lai", moi != null && moi != e && chuNoi(moi).equals("Nhà Đổi Tên") && soVat(w, san) == 1, soVat(w, san));
			Vat.soat(s);
			kiem("noi dung khong doi: giu nguyen thuc the", Vat.cua(l, Vat.CHU) == moi, soVat(w, san));
			DqMaiAm.heSoThu = heCu;
			p.teleportTo(san.getX() + 40.5, san.getY(), san.getZ() + 0.5);
			Vat.soat(s);
			kiem("dang hien, cach 40 khoi: con", soVat(w, san) == 1, soVat(w, san));
			p.teleportTo(san.getX() + 50.5, san.getY(), san.getZ() + 0.5);
			Vat.soat(s);
			kiem("di xa hon 48 khoi: go", soVat(w, san) == 0 && l.vat.isEmpty(), soVat(w, san));
			p.teleportTo(san.getX() + 0.5, san.getY(), san.getZ() + 1.5);
			Vat.soat(s);
			Vat.soat(s);
			kiem("ve lai: dung mot bo", soVat(w, san) == 1, soVat(w, san));
			p.setGameMode(GameType.SURVIVAL);
		});

		// ---------- bốn hàm của Vat, mồ côi ----------
		// luôn để mốc giây (tick chia hết cho 20) rơi vào 3 nhịp chờ bên dưới, thay vì tuỳ lúc gọi lệnh
		VIEC.add(i -> s.getTickCount() % 20 == 17);
		lam(() -> {
			SoNha.Lo l = lo[0];
			Vat.goHet();
			l.chu = null; // Vat.soat không dựng chữ nữa, chỉ còn vật của bài
			Entity e = Vat.dung(w, l, Vat.KHACH, x -> khoiThu(x, san));
			kiem("dung: co the, ghi so TRUOC khi them vao the gioi", e != null && e.entityTags().contains(Vat.THE) && e.getUUID().equals(l.vat.get(Vat.KHACH))
				&& Boolean.TRUE.equals(LUC_NAP.get(e.getUUID())), e == null ? null : LUC_NAP.get(e.getUUID()));
			Entity hai = Vat.dung(w, l, Vat.KHACH, x -> khoiThu(x, san));
			kiem("vai dang co: tra null, khong them", hai == null && soVat(w, san) == 1, soVat(w, san));
			kiem("cua va loCua dung vai", Vat.cua(l, Vat.KHACH) == e && Vat.cua(l, Vat.MON) == null && Vat.loCua(e, Vat.KHACH) == l && Vat.loCua(e, Vat.CHU) == null
				&& Vat.loCua(ai.get(), Vat.KHACH) == null, l.vat);
			Vat.go(l, Vat.KHACH);
			Vat.go(l, Vat.KHACH);
			kiem("go: mat thuc the va xoa so", soVat(w, san) == 0 && l.vat.isEmpty() && Vat.cua(l, Vat.KHACH) == null, l.vat);
			SoNha.so.ngung = true;
			boolean n = Vat.dung(w, l, Vat.KHACH, x -> khoiThu(x, san)) == null;
			SoNha.so.ngung = false;
			CongTac.dat("maiam", false);
			boolean t = Vat.dung(w, l, Vat.KHACH, x -> khoiThu(x, san)) == null;
			CongTac.dat("maiam", true);
			boolean xa = Vat.dung(w, lo[1], Vat.KHACH, x -> khoiThu(x, lo[1].cho())) == null;
			kiem("so ngung, he tat, cho chua nap: khong dung, khong ghi so", n && t && xa && soVat(w, san) == 0 && l.vat.isEmpty() && lo[1].vat.isEmpty(), n + " " + t + " " + xa);

			Vat.dung(w, l, Vat.KHACH, x -> khoiThu(x, san));
			SoNha.so.lo.remove(l.id);
			Vat.goHet();
			SoNha.so.lo.put(l.id, l);
			kiem("lo bi xoa khoi so roi goHet: thuc the van mat", soVat(w, san) == 0, soVat(w, san));
			l.vat.clear();

			thieu.addAll(thieu(w, l, Vat.KHACH, san.above()));
			vat[0] = Vat.dung(w, l, Vat.KHACH, x -> khoiThu(x, san));
			vat[1] = khoiThu(w, san);
			vat[1].addTag(Vat.THE);
			w.addFreshEntity(vat[1]);
		});
		cho(3);
		lam(() -> kiem("mo coi bi xoa sau 2 nhip, vat co trong so thi con", vat[1].isRemoved() && vat[0] != null && vat[0].isAlive(),
			"mo coi da xoa: " + vat[1].isRemoved() + ", vat trong so: " + (vat[0] == null ? "khong dung duoc, thieu " + thieu : vat[0].isAlive() ? "con" : "mat, " + vat[0].getRemovalReason())
				+ ", so: " + lo[0].vat));

		// ---------- sổ ghi ra đĩa ----------
		lam(SoNha::luu);
		VIEC.add(doi("so ghi xong", 200, () -> {
			try {
				return Files.exists(SoNha.tep) && JsonParser.parseString(Files.readString(SoNha.tep)).equals(JsonParser.parseString(SoNha.daGhi));
			} catch (Exception e) {
				LOG.debug("[Thu] so chua ghi xong: {}", e.toString());
				return false;
			}
		}));
		lam(() -> {
			Map<String, UUID> v = Map.copyOf(SoNha.so.lo.get(1).vat);
			Map<UUID, SoNha.Loi> loi = Map.copyOf(SoNha.so.lo.get(1).loi);
			SoNha.doc();
			lo[0] = SoNha.so.lo.get(1);
			kiem("so doc lai giu vat va loi nhan co ngoac", !SoNha.so.ngung && lo[0] != null && !v.isEmpty() && lo[0].vat.equals(v) && lo[0].loi.equals(loi), v);
			CongTac.dat("maiam", false);
		});
		cho(40);
		lam(() -> {
			kiem("tat maiam: 0 thuc the trong 2 giay", soVat(w, san) == 0 && lo[0].vat.isEmpty(), soVat(w, san));
			CongTac.dat("maiam", true);
			ServerPlayer p = ai.get();
			boolean tuiTrong = true;
			var inv = p.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++) tuiTrong &= inv.getItem(i).isEmpty();
			kiem("khong thuong: XP, Tan Tinh, Hoi Am, tui khong doi", KinhNghiem.co(p) == truoc[0] && HoSo.tanTinh(p) == truoc[1] && HoSo.docThuc(p, "maiam.hoi") == hoi[0] && tuiTrong,
				KinhNghiem.co(p) + " " + HoSo.tanTinh(p) + " " + HoSo.docThuc(p, "maiam.hoi") + " " + tuiTrong);
		});
		lam(TuKiemMaiAmChuyen::sangDon);
	}
}
