package dqdathat;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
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
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nghe và Tiếng, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-dathat-nghe, kết quả ở log, dòng [Thu]. */
final class TuKiemHatNghe {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN_A = "HatNgheA", TEN_B = "HatNgheB";
	private static final int Y = 250, CANH = 256;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;
	/** Đồng hồ giả của Nghe. */
	private static long gio;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private record Goi(int luc, UUID ai, ClientboundSoundPacket g) {}

	private TuKiemHatNghe() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dathat-nghe")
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
		LOG.info("[Thu] {} dathat-nghe: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static void toi(ServerPlayer p, int x, int y, int z) {
		p.setDeltaMovement(Vec3.ZERO);
		p.teleportTo(x + 0.5, y, z + 0.5);
	}

	/** Một lượt trọn theo đồng hồ giả, rồi cho qua luôn thời gian chờ. Trả lý do từ chối. */
	private static String nghe(MinecraftServer s, ServerPlayer p) {
		String loi = Nghe.batDau(p);
		gio += CauHinh.ngheGiay * 20L;
		Nghe.tick(s);
		gio += CauHinh.ngheCach * 20L;
		return loi;
	}

	private static int soNot(String o) {
		SoHat.O x = SoHat.so.o.get(o);
		return x == null ? 0 : x.soNot;
	}

	/** Mọi việc đủ nốt trừ những việc nêu ra (về 0). */
	private static void viecThieu(Viec4... thieu) {
		for (Viec4 v : Viec4.values()) SoHat.so.viec.put(v.ma, Arrays.asList(thieu).contains(v) ? 0 : VungDat.NOT_VIEC);
	}

	private static void moiHo() {
		for (HoDat h : HoDat.values()) SoHat.so.dem.add(h.ma);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		// góc ô: ô A ở phía đông góc này, ô B ở phía tây
		int cx = Math.floorDiv(sinh.getX(), CANH) * CANH + CANH, cz = Math.floorDiv(sinh.getZ(), CANH) * CANH;
		int ax = cx + 40, az = cz + 40;
		String oA = cx / CANH + "," + cz / CANH, oB = (cx / CANH - 1) + "," + cz / CANH;
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN_A), b = () -> s.getPlayerList().getPlayerByName(TEN_B);
		String vung = (cx - 96) + " " + cz + " " + (cx + 120) + " " + (cz + 184);

		Set<UUID> ids = new LinkedHashSet<>();
		Map<BlockPos, BlockState> khoiCu = new java.util.LinkedHashMap<>();
		List<LivingEntity> quai = new ArrayList<>();
		List<Goi> goi = new ArrayList<>();
		List<String> overlay = new ArrayList<>(), cong = new ArrayList<>();
		Path[] tam = new Path[1];
		boolean[] daDoc = new boolean[2];
		long[] gioCu = new long[1];
		Path tepThat = SoHat.tep;
		SoHat.So soThat = SoHat.so;
		String daGhiThat = SoHat.daGhi;
		var guiThat = Tieng.gui;
		var chuThat = Tieng.chu;
		var gioThat = Nghe.gio;
		var congThat = Nghe.coCong;

		BiDat dat1 = (p, khoi) -> {
			khoiCu.putIfAbsent(p, w.getBlockState(p));
			w.setBlock(p, khoi, Block.UPDATE_ALL);
		};

		DON.add(buoc(() -> {
			khoiCu.forEach((p, st) -> w.setBlock(p, st, Block.UPDATE_ALL));
			quai.forEach(LivingEntity::discard);
			Tieng.xoaHet();
			Nghe.xoaHet();
			Tieng.gui = guiThat;
			Tieng.chu = chuThat;
			Nghe.gio = gioThat;
			Nghe.coCong = congThat;
			SoHat.tep = tepThat;
			SoHat.so = soThat;
			SoHat.daGhi = daGhiThat;
			// nhịp sau tự mở lại nếu hệ đang bật
			DqDatHat.dangBat = false;
			CauHinh.doc(DqDatHat.tepCauHinh());
			for (String ten : List.of(TEN_A, TEN_B)) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				if (p == null) continue;
				Guc.ep(p, false);
				TreoMay.ep(p.getUUID(), null);
				p.setGameMode(GameType.SURVIVAL);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + ten + " kill");
			}
			if (daDoc[0]) CongTac.dat("dathat", daDoc[1]);
			if (gioCu[0] != 0) lenhMc(s, "time set " + gioCu[0]);
			lenhMc(s, "forceload remove " + vung);
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID id : ids) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id);
				Files.deleteIfExists(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id + ".json"));
			}
			if (tam[0] != null) {
				try (var ds = Files.newDirectoryStream(tam[0])) {
					for (Path f : ds) Files.delete(f);
				} catch (IOException e) {
					LOG.error("[Thu] khong xoa duoc {}", tam[0], e);
					throw e;
				}
				Files.delete(tam[0]);
			}
			LOG.info("[Thu] XONG dathat-nghe: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			daDoc[1] = CongTac.bat("dathat");
			daDoc[0] = true;
			gioCu[0] = w.getOverworldClockTime();
			tam[0] = Files.createTempDirectory("dq-dathat-nghe");
			// tráo sổ trước khi bật để hệ không đụng sổ thật
			SoHat.tep = tam[0].resolve("dathat.json");
			SoHat.so = new SoHat.So();
			SoHat.so.canhO = CANH;
			SoHat.daGhi = "";
			CongTac.dat("dathat", true);
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			gio = 1_000_000;
			Nghe.xoaHet();
			Nghe.gio = () -> gio;
			Nghe.coCong = (p, k) -> cong.add(p.getGameProfile().name() + " " + k);
			Tieng.gui = (p, g) -> goi.add(new Goi(s.getTickCount(), p.getUUID(), (ClientboundSoundPacket) g));
			Tieng.chu = (p, c) -> overlay.add(c.getString());
			lenhMc(s, "forceload add " + vung);
			lenhMc(s, "time set " + (gioCu[0] / 24000 * 24000 + 6000));
			lenhMc(s, "weather clear");
			for (String ten : List.of(TEN_A, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (ax + 0.5) + " " + Y + " " + (az + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		lam(() -> {
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				ids.add(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getAbilities().invulnerable = true;
				p.setNoGravity(true);
				toi(p, ax, Y, az);
				TreoMay.ep(p.getUUID(), false);
			}
		});
		cho(60);

		// ---------- Tiếng ----------
		int[] cau = {0, 1, 2, 3, 4};
		lam(() -> {
			Tieng.xoaHet();
			goi.clear();
			SoHat.so.cam.add(b.get().getUUID());
			Tieng.hen(List.of(a.get(), b.get()), a.get().position(), HoDat.DONGCO, List.of(cau), 1);
		});
		cho(50);
		lam(() -> {
			boolean dung = goi.size() == 5;
			for (int k = 0; dung && k < 5; k++) {
				Goi g = goi.get(k);
				dung = g.ai().equals(a.get().getUUID()) && g.g().getSource() == SoundSource.RECORDS && g.g().getPitch() == NoteBlock.getPitchFromNote(Cau.not(cau[k]))
					&& (k == 0 || g.luc() - goi.get(k - 1).luc() == 8);
			}
			kiem("Tieng: 5 not ra 5 goi cach 8 nhip, dung cao do, nguon RECORDS, nguoi trong cam khong nhan", dung,
				goi.size() + " " + goi.stream().map(g -> g.luc() + ":" + g.g().getPitch()).toList());
			SoHat.so.cam.clear();
			goi.clear();
			Tieng.hen(List.of(a.get()), a.get().position(), HoDat.DONGCO, List.of(cau), 1);
			Tieng.huy(a.get().getUUID());
		});
		cho(50);
		lam(() -> kiem("Tieng: huy thi im", goi.isEmpty(), goi.size()));

		// ---------- Ô ----------
		lam(() -> {
			int truoc = w.getChunkSource().getLoadedChunksCount();
			HoDat h1 = VungDat.hoO(w, 400, -400), h2 = VungDat.hoO(w, 400, -400);
			int sau = w.getChunkSource().getLoadedChunksCount();
			kiem("hoO hai lan bang nhau, khong nap chunk", h1 != null && h1 == h2 && truoc == sau, h1 + " " + truoc + " " + sau);
			kiem("khoa o voi toa do -1 la -1", VungDat.khoa(new BlockPos(-1, 0, -1)).equals("-1,-1"), VungDat.khoa(new BlockPos(-1, 0, -1)));
		});

		// ---------- Câu Đất ----------
		lam(() -> {
			viecThieu();
			moiHo();
			Tieng.xoaHet();
			overlay.clear();
			cong.clear();
			ServerPlayer p = a.get();
			String loi = nghe(s, p);
			kiem("luot dau cua ca nhom: 5 not", loi == null && soNot(oA) == 5 && cong.equals(List.of(TEN_A + " cau:" + oA)), loi + " " + soNot(oA) + " " + cong);
		});
		cho(60);
		lam(() -> {
			SoHat.O o = SoHat.so.o.get(oA);
			List<String> mong = new ArrayList<>();
			for (int k = 1; k <= 5; k++) mong.add("♪ " + Cau.thanh(Arrays.copyOf(o.cau, k)));
			kiem("moi not moi co dong overlay thanh cao thap", overlay.equals(mong) && mong.get(4).length() > mong.get(0).length(), overlay);
		});

		lam(() -> {
			ServerPlayer p = a.get();
			int bx = cx - 8, bz = cz + 40;
			toi(p, bx, Y, bz);
			nghe(s, p);
			int l1 = soNot(oB);
			toi(p, bx - 63, Y, bz);
			nghe(s, p);
			int gan = soNot(oB);
			toi(p, bx - 64, Y, bz);
			nghe(s, p);
			int l2 = soNot(oB);
			boolean chuaDu = VungDat.kho(w, p.blockPosition()).dat() == null;
			toi(p, bx - 64, Y, bz + 64);
			nghe(s, p);
			int l3 = soNot(oB);
			kiem("o thu hai: 2, roi 2, roi 1", l1 == 2 && l2 == 4 && l3 == 5, l1 + " " + l2 + " " + l3);
			kiem("cach diem cu 63 khoi khong them not; 64 thi co", gan == 2 && l2 == 4, gan + " " + l2);
			kiem("kho khong chua cau dat chua du not, du thi co", chuaDu && VungDat.kho(w, p.blockPosition()).dat() != null, chuaDu);
		});

		// ---------- Đứng yên ----------
		lam(() -> {
			SoHat.so.o.clear();
			cong.clear();
			ServerPlayer p = a.get();
			toi(p, ax, Y, az);
			String truoc = SoHat.ghi(SoHat.so);
			String loi = Nghe.batDau(p);
			toi(p, ax + 2, Y, az);
			Nghe.tick(s);
			boolean huy = !Nghe.dang(p.getUUID());
			gio += CauHinh.ngheGiay * 20L;
			Nghe.tick(s);
			gio += CauHinh.ngheCach * 20L;
			kiem("di 2 khoi giua chung: huy, so khong doi, khong cong", loi == null && huy && SoHat.ghi(SoHat.so).equals(truoc) && cong.isEmpty(), loi + " " + huy + " " + cong);

			toi(p, ax, Y, az);
			Nghe.batDau(p);
			toi(p, ax + 1, Y, az);
			gio += CauHinh.ngheGiay * 20L;
			Nghe.tick(s);
			gio += CauHinh.ngheCach * 20L;
			kiem("lech 1 khoi van duoc", soNot(oA) == 5, soNot(oA));
		});

		// ---------- Từ chối ----------
		lam(() -> {
			ServerPlayer p = a.get();
			toi(p, ax, Y, az);
			p.setGameMode(GameType.CREATIVE);
			tuChoi("sang tao", p);
			p.setGameMode(GameType.SPECTATOR);
			tuChoi("khan gia", p);
			p.setGameMode(GameType.SURVIVAL);
			p.getAbilities().invulnerable = true;
			boolean guc = Guc.ep(p, true);
			String loi = Nghe.batDau(p);
			Guc.ep(p, false);
			kiem("tu choi: guc", guc && loi != null && !Nghe.dang(p.getUUID()), guc + " " + loi);
			TreoMay.ep(p.getUUID(), true);
			tuChoi("treo may", p);
			TreoMay.ep(p.getUUID(), false);
			String dau = Nghe.batDau(p), hai = Nghe.batDau(p);
			kiem("tu choi: dang nghe do", dau == null && hai != null, hai);
			gio += CauHinh.ngheGiay * 20L;
			Nghe.tick(s);
			String som = Nghe.batDau(p);
			kiem("tu choi: chua du 20 giay", som != null && !Nghe.dang(p.getUUID()), som);
			gio += CauHinh.ngheCach * 20L;
			lenhMc(s, "execute in minecraft:the_nether run tp " + TEN_A + " 0 " + Y + " 0");
		});
		VIEC.add(doi("sang Nether", 200, () -> a.get() != null && a.get().level().dimension() == net.minecraft.world.level.Level.NETHER));
		lam(() -> {
			tuChoi("Nether", a.get());
			lenhMc(s, "execute in minecraft:overworld run tp " + TEN_A + " " + (ax + 0.5) + " " + Y + " " + (az + 0.5));
		});
		VIEC.add(doi("ve Overworld", 200, () -> a.get() != null && a.get().level().dimension() == net.minecraft.world.level.Level.OVERWORLD));

		// ---------- Mái và Soi ----------
		lam(() -> {
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) dat1.dat(new BlockPos(ax + x, Y + 3, az + z), Blocks.STONE.defaultBlockState());
			SoHat.so.o.clear();
			toi(a.get(), ax, Y, az);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			viecThieu(Viec4.SOI);
			String loi = nghe(s, p);
			kiem("duoi mai: khong not dat, Soi tren y 20 khong tinh", loi == null && !w.canSeeSky(p.blockPosition()) && soNot(oA) == 0 && SoHat.so.viec.get("soi") == 0,
				w.canSeeSky(p.blockPosition()) + " " + soNot(oA) + " " + SoHat.so.viec);
			toi(p, ax, 10, az);
			nghe(s, p);
			kiem("Soi o y <= 20 khong thay troi van nghe duoc", SoHat.so.viec.get("soi") == 2, p.getY() + " " + SoHat.so.viec);
			toi(p, ax, Y, az);
			khoiCu.forEach((q, st) -> w.setBlock(q, st, Block.UPDATE_ALL));
			khoiCu.clear();
		});
		cho(40);

		// ---------- Bốn nguồn việc ----------
		lam(() -> {
			ServerPlayer p = a.get();
			BlockPos o = p.blockPosition();
			Set<Viec4> tu = Set.of(Viec4.TU), am = Set.of(Viec4.AM);
			boolean ngay = VungDat.nguon(w, p, Set.of(Viec4.LANG)) == null;
			kiem("Lang: ban ngay khong phai nguon", ngay, w.isDarkOutside());
			dat1.dat(o.offset(9, 0, 0), Blocks.BEE_NEST.defaultBlockState());
			Viec4 xaOng = VungDat.nguon(w, p, tu);
			dat1.dat(o.offset(8, 0, 0), Blocks.BEE_NEST.defaultBlockState());
			Viec4 ganOng = VungDat.nguon(w, p, tu);
			kiem("Tu: to ong 8 khoi co, 9 khoi khong", xaOng == null && ganOng == Viec4.TU, xaOng + " " + ganOng);
			BlockPos lua = o.offset(0, -1, 3);
			dat1.dat(lua, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
			Viec4 tat = VungDat.nguon(w, p, am);
			w.setBlock(lua, Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_ALL);
			Viec4 chay = VungDat.nguon(w, p, am);
			kiem("Am: lua trai chay co, lua tat khong", tat == null && chay == Viec4.AM, tat + " " + chay);
			khoiCu.forEach((q, st) -> w.setBlock(q, st, Block.UPDATE_ALL));
			khoiCu.clear();
			lenhMc(s, "time set " + (gioCu[0] / 24000 * 24000 + 18000));
		});
		cho(10);
		lam(() -> {
			ServerPlayer p = a.get();
			Viec4 dem1 = VungDat.nguon(w, p, Set.of(Viec4.LANG));
			lenhMc(s, "summon minecraft:zombie " + (p.getX() + 23) + " " + p.getY() + " " + p.getZ() + " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
			quai.addAll(w.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(30), e -> e instanceof Enemy));
			Viec4 coQuai = VungDat.nguon(w, p, Set.of(Viec4.LANG));
			quai.forEach(LivingEntity::discard);
			kiem("Lang: dem yen co, co quai 23 khoi thi khong", dem1 == Viec4.LANG && !quai.isEmpty() && coQuai == null, dem1 + " " + quai.size() + " " + coQuai);
		});
		cho(2);

		// ---------- Thứ tự ưu tiên, công, đệm ----------
		lam(() -> {
			ServerPlayer p = a.get();
			toi(p, ax, Y, az);
			SoHat.so.o.clear();
			SoHat.so.dem.clear();
			viecThieu(Viec4.LANG);
			cong.clear();
			nghe(s, p);
			int v1 = SoHat.so.viec.get("lang"), d1 = soNot(oA);
			boolean chuaCo = !VungDat.kho(w, p.blockPosition()).viec().containsKey(Viec4.LANG);
			nghe(s, p);
			int v2 = SoHat.so.viec.get("lang"), d2 = soNot(oA), m2 = SoHat.so.dem.size();
			kiem("hai luot du 4 not viec, kho khong chua cau chua du", v1 == 2 && v2 == 4 && chuaCo && VungDat.kho(w, p.blockPosition()).viec().containsKey(Viec4.LANG), v1 + " " + v2);
			nghe(s, p);
			int d3 = soNot(oA), m3 = SoHat.so.dem.size();
			nghe(s, p);
			String ho = VungDat.hoCho(w, p.blockPosition()).ma;
			kiem("viec truoc dat, dat truoc dem; moi luot mot thu", d1 == 0 && d2 == 0 && m2 == 0 && d3 == 5 && m3 == 0 && SoHat.so.dem.size() == 1,
				d1 + " " + d2 + " " + m2 + " " + d3 + " " + m3 + " " + SoHat.so.dem);
			kiem("dem lay theo quan xa cho dung", SoHat.so.dem.equals(Set.of(ho)) && VungDat.kho(w, p.blockPosition()).dem().keySet().stream().allMatch(h -> h.ma.equals(ho)),
				ho + " " + SoHat.so.dem);
		});
		cho(2);
		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			SoHat.so.o.clear();
			SoHat.so.congCau.clear();
			viecThieu();
			moiHo();
			toi(p, ax, Y, az);
			toi(q, ax, Y, az);
			cong.clear();
			Nghe.xoaHet();
			String l1 = Nghe.batDau(p), l2 = Nghe.batDau(q);
			gio += CauHinh.ngheGiay * 20L;
			Nghe.tick(s);
			SoHat.O o = SoHat.so.o.get(oA);
			boolean caHai = SoHat.so.congCau.getOrDefault(p.getUUID(), Set.of()).contains(oA) && SoHat.so.congCau.getOrDefault(q.getUUID(), Set.of()).contains(oA);
			kiem("hai nguoi cung cho: not tang mot lan, ca hai co cong, coCong dung khoa",
				l1 == null && l2 == null && o != null && o.soNot == 5 && o.diemNghe.size() == 1 && caHai && cong.equals(List.of(TEN_A + " cau:" + oA, TEN_B + " cau:" + oA)),
				l1 + " " + l2 + " " + (o == null ? null : o.soNot + "/" + o.diemNghe.size()) + " " + cong);
		});

		// ---------- Ngâm nước (ngồi thuyền, lội) ----------
		lam(() -> {
			toi(b.get(), ax + 6, Y, az);
			toi(a.get(), ax, Y, az);
			BlockPos o = a.get().blockPosition();
			dat1.dat(o.below(), Blocks.STONE.defaultBlockState());
			for (BlockPos q : new BlockPos[] {o.north(), o.south(), o.east(), o.west()}) dat1.dat(q, Blocks.GLASS.defaultBlockState());
			dat1.dat(o, Blocks.WATER.defaultBlockState());
			dat1.dat(o.offset(0, 0, 3), Blocks.BEE_NEST.defaultBlockState());
			BlockPos phien = o.offset(-5, 0, 0);
			dat1.dat(phien.below(), Blocks.STONE.defaultBlockState());
			for (BlockPos q : new BlockPos[] {phien.north(), phien.south(), phien.east(), phien.west()}) dat1.dat(q, Blocks.GLASS.defaultBlockState());
			dat1.dat(phien, Blocks.STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true));
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			BlockPos o = p.blockPosition();
			boolean ngam = !w.getFluidState(o).isEmpty() && !w.canSeeSky(o);
			Viec4 nguon = VungDat.nguon(w, p, Set.of(Viec4.TU));
			SoHat.so.o.clear();
			viecThieu();
			moiHo();
			Nghe.xoaHet();
			String loi = nghe(s, p);
			kiem("ngam nuoc (thuyen, loi): van nghe duoc cau dat va nguon viec", ngam && nguon == Viec4.TU && loi == null && soNot(oA) == 5,
				ngam + " " + nguon + " " + loi + " " + soNot(oA));
			BlockPos phien = o.offset(-5, 0, 0);
			kiem("phien ngam nuoc ngoai troi van thay troi", !w.canSeeSky(phien) && VungDat.thayTroi(w, phien), w.canSeeSky(phien) + " " + w.getBlockState(phien));
			khoiCu.forEach((q, st) -> w.setBlock(q, st, Block.UPDATE_ALL));
			khoiCu.clear();
		});
		cho(5);

		// ---------- Ưu đãi lượt đầu: hai ô cùng lúc ----------
		lam(() -> {
			SoHat.so.o.clear();
			viecThieu();
			moiHo();
			toi(a.get(), ax, Y, az);
			toi(b.get(), cx - 40, Y, az);
			Nghe.xoaHet();
			String l1 = Nghe.batDau(a.get()), l2 = Nghe.batDau(b.get());
			gio += CauHinh.ngheGiay * 20L;
			Nghe.tick(s);
			int mot = soNot(oA), hai = soNot(oB);
			kiem("uu dai luot dau chi cho mot o: o kia 2 not", l1 == null && l2 == null && mot + hai == 7 && Math.max(mot, hai) == 5, l1 + " " + l2 + " " + mot + " " + hai);
			toi(b.get(), ax + 6, Y, az);
		});

		// ---------- Sổ đo chưa mở (chơi đơn) ----------
		lam(() -> {
			Field tepDo = dqchung.SoDo.class.getDeclaredField("tep"), hang = dqchung.SoDo.class.getDeclaredField("CHO");
			tepDo.setAccessible(true);
			hang.setAccessible(true);
			Object cu = tepDo.get(null);
			boolean sodo = CongTac.bat("sodo");
			CongTac.dat("sodo", true);
			SoHat.so.o.clear();
			toi(a.get(), ax, Y, az);
			Nghe.xoaHet();
			try {
				tepDo.set(null, null);
				int truoc = ((java.util.Collection<?>) hang.get(null)).size();
				String loi = nghe(s, a.get());
				int sau = ((java.util.Collection<?>) hang.get(null)).size();
				kiem("so do chua mo: luot nghe khong don dong vao RAM", loi == null && soNot(oA) == 5 && sau == truoc, loi + " " + truoc + " " + sau);
			} finally {
				tepDo.set(null, cu);
				CongTac.dat("sodo", sodo);
			}
		});
		lam(TuKiemHatNghe::sangDon);
	}

	private static void tuChoi(String ten, ServerPlayer p) {
		String loi = Nghe.batDau(p);
		kiem("tu choi: " + ten, loi != null && !Nghe.dang(p.getUUID()), loi);
	}

	private interface BiDat {
		void dat(BlockPos p, BlockState khoi);
	}
}
