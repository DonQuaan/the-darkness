package dqdathat;

import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.SoVung;
import dqchung.TreoMay;
import dqmaiam.DqMaiAm;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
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
import net.minecraft.util.Util;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Tác dụng của đất, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-dathat-hieu, kết quả ở log, dòng [Thu]. */
final class TuKiemHatHieu {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final List<String> TEN = List.of("HatHieuA", "HatHieuB", "HatHieuC", "HatHieuD");
	private static final String THE = "dq_hat_hieu";
	private static final String CHIEU = Level.OVERWORLD.identifier().toString();
	private static final int Y = 200, CANH = 256, NHIP_DO = 400;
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

	private TuKiemHatHieu() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dathat-hieu")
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
		LOG.info("[Thu] {} dathat-hieu: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static Object tao(Class<?> lop, Object... thamSo) throws Exception {
		Constructor<?> c = lop.getDeclaredConstructors()[0];
		c.setAccessible(true);
		return c.newInstance(thamSo);
	}

	private static void toi(ServerPlayer p, double x, double y, double z) {
		p.setDeltaMovement(Vec3.ZERO);
		p.teleportTo(x + 0.5, y, z + 0.5);
	}

	private static double manh(double x, double z, SoVung.Loai l) {
		return SoVung.manh(CHIEU, x, z, l);
	}

	/** Một nhịp giây với đồng hồ chạy n giây. */
	private static void giay(MinecraftServer s, int n) {
		DqDatHat.heSoThu = n;
		try {
			HieuUng.moiGiay(s);
		} finally {
			DqDatHat.heSoThu = 1;
		}
	}

	private static HieuUng.Tam tam(ServerPlayer p, Viec4 v, int r, boolean theo) {
		return new HieuUng.Tam(p.getUUID(), v, p.getBlockX(), p.getBlockZ(), r, 600, theo);
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		int cx = sinh.getX() + 320, cz = sinh.getZ() + 320;
		BlockPos troi = new BlockPos(cx - 12, Y + 1, cz - 12), mai = new BlockPos(cx + 12, Y + 1, cz - 12);
		String vung = (cx - 24) + " " + (cz - 24) + " " + (cx + 72) + " " + (cz + 24);
		List<Supplier<ServerPlayer>> ai = TEN.stream().<Supplier<ServerPlayer>>map(t -> () -> s.getPlayerList().getPlayerByName(t)).toList();
		Supplier<ServerPlayer> a = ai.get(0), b = ai.get(1);

		Set<UUID> ids = new LinkedHashSet<>();
		Map<BlockPos, BlockState> khoiCu = new LinkedHashMap<>();
		List<Entity> vat = new ArrayList<>();
		List<ClientboundSoundPacket> goi = new ArrayList<>();
		List<String> overlay = new ArrayList<>();
		Path[] tam = new Path[1];
		/** dathat, dathat.ngam. */
		boolean[] cu = new boolean[2];
		boolean[] daDoc = new boolean[1];
		Path tepThat = SoHat.tep;
		SoHat.So soThat = SoHat.so;
		String daGhiThat = SoHat.daGhi;
		var guiThat = Tieng.gui;
		var chuThat = Tieng.chu;
		var nhipThat = HieuUng.nhipNs;

		BiDat dat1 = (p, khoi) -> {
			khoiCu.putIfAbsent(p, w.getBlockState(p));
			w.setBlock(p, khoi, Block.UPDATE_ALL);
		};

		DON.add(buoc(() -> {
			for (Entity e : vat) {
				if (e instanceof Animal x) x.removeLeash();
				e.discard();
			}
			khoiCu.forEach((p, st) -> w.setBlock(p, st, Block.UPDATE_ALL));
			Tieng.xoaHet();
			HieuUng.xoaHet();
			SoVung.khai("dathat", List.of());
			Tieng.gui = guiThat;
			Tieng.chu = chuThat;
			HieuUng.nhipNs = nhipThat;
			DqDatHat.heSoThu = 1;
			SoHat.tep = tepThat;
			SoHat.so = soThat;
			SoHat.daGhi = daGhiThat;
			// nhịp sau tự mở lại nếu hệ đang bật
			DqDatHat.dangBat = false;
			CauHinh.doc(DqDatHat.tepCauHinh());
			for (String ten : TEN) {
				ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
				if (p == null) continue;
				Guc.ep(p, false);
				TreoMay.ep(p.getUUID(), null);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + ten + " kill");
			}
			if (daDoc[0]) {
				CongTac.dat("dathat", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				CongTac.dat("dathat.ngam", cu[1]);
				CongTac.dat("dathat", cu[0]);
			}
			lenhMc(s, "forceload remove " + vung);
		}));
		DON.add(doi("nguoi gia ra", 200, () -> ai.stream().allMatch(x -> x.get() == null)));
		DON.add(buoc(() -> {
			for (UUID id : ids) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(id);
				Files.deleteIfExists(s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so/ban-sao/" + id + ".json"));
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
			LOG.info("[Thu] XONG dathat-hieu: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("dathat");
			tam[0] = Files.createTempDirectory("dq-dathat-hieu");
			// tráo sổ trước khi bật để hệ không đụng sổ thật
			SoHat.tep = tam[0].resolve("dathat.json");
			SoHat.so = new SoHat.So();
			SoHat.so.canhO = CANH;
			SoHat.daGhi = "";
			CongTac.dat("dathat", true);
			cu[1] = CongTac.bat("dathat.ngam");
			daDoc[0] = true;
			CongTac.dat("dathat.ngam", true);
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			Tieng.gui = (p, g) -> goi.add((ClientboundSoundPacket) g);
			Tieng.chu = (p, c) -> overlay.add(c.getString());
			HieuUng.nhipNs = () -> 0;
			HieuUng.xoaHet();
			lenhMc(s, "forceload add " + vung);
			lenhMc(s, "weather clear");
			for (String ten : TEN) {
				lenhMc(s, "player " + ten + " spawn at " + (cx + 0.5) + " " + (Y + 1) + " " + (cz + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.stream().allMatch(x -> x.get() != null)));
		lam(() -> {
			for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) dat1.dat(new BlockPos(cx + x, Y, cz + z), Blocks.STONE.defaultBlockState());
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) dat1.dat(mai.offset(x, 4, z), Blocks.STONE.defaultBlockState());
			for (var x : ai) {
				ServerPlayer p = x.get();
				ids.add(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getAbilities().invulnerable = true;
				toi(p, cx, Y + 1, cz);
				TreoMay.ep(p.getUUID(), false);
			}
		});
		cho(60);

		// ---------- Lặng tạm, đồng hồ ----------
		lam(() -> {
			ServerPlayer p = a.get();
			HieuUng.xoaHet();
			int x = p.getBlockX(), z = p.getBlockZ();
			Dien.apDung.accept(p, tam(p, Viec4.LANG, 24, false));
			double trong = manh(x + 24, z, SoVung.Loai.LANG), ngoai = manh(x + 25, z, SoVung.Loai.LANG);
			kiem("Lang tam: trong ban kinh manh = 1, ra mot khoi = 0", trong == 1 && ngoai == 0, trong + " " + ngoai);
			for (var y : ai) TreoMay.ep(y.get().getUUID(), true);
			giay(s, 600);
			double dung = manh(x, z, SoVung.Loai.LANG);
			for (var y : ai) TreoMay.ep(y.get().getUUID(), false);
			giay(s, 599);
			double con = manh(x, z, SoVung.Loai.LANG);
			giay(s, 1);
			double het = manh(x, z, SoVung.Loai.LANG);
			kiem("dong ho dung khi moi nguoi treo may; het gio thi 0", dung == 1 && con == 1 && het == 0, dung + " " + con + " " + het);

			Dien.apDung.accept(p, tam(p, Viec4.LANG, 24, false));
			Dien.apDung.accept(p, tam(p, Viec4.TU, 24, false));
			double lang = manh(x, z, SoVung.Loai.LANG), tu = manh(x, z, SoVung.Loai.TU);
			kiem("cung nguoi dien bai moi: con mot tac dung tam", lang == 0 && tu == 1, lang + " " + tu);
			String o = VungDat.khoa(p.blockPosition());
			Dien.tat.accept("9999,9999", Viec4.TU);
			Dien.tat.accept(o, Viec4.LANG);
			double giu = manh(x, z, SoVung.Loai.TU);
			Dien.tat.accept(o, Viec4.TU);
			kiem("bai lat tat dung viec dung o", giu == 1 && manh(x, z, SoVung.Loai.TU) == 0, giu + " " + manh(x, z, SoVung.Loai.TU));
		});

		// ---------- Vùng theo người ----------
		lam(() -> {
			ServerPlayer p = a.get();
			HieuUng.xoaHet();
			int x = p.getBlockX(), z = p.getBlockZ();
			HieuUng.them(p, tam(p, Viec4.LANG, 24, true));
			toi(p, x + 50, Y + 1, z);
			HieuUng.moiGiay(s);
			double moi = manh(x + 50, z, SoVung.Loai.LANG), cuCho = manh(x, z, SoVung.Loai.LANG);
			toi(p, x, Y + 1, z);
			kiem("vung theo nguoi: di 50 khoi thi vung di theo", moi == 1 && cuCho == 0, moi + " " + cuCho);
			HieuUng.roi(p.getUUID());
			kiem("vung theo nguoi: thoat thi mat", manh(x + 50, z, SoVung.Loai.LANG) == 0, manh(x + 50, z, SoVung.Loai.LANG));
		});

		// ---------- Sinh quái ----------
		lam(() -> {
			HieuUng.them(a.get(), new HieuUng.Tam(a.get().getUUID(), Viec4.LANG, cx, cz, 32, 600, false));
			int ngoai = sinhDuoc(w, troi);
			kiem("200 luot thu sinh quai ngoai troi: 0 con", ngoai == 0, ngoai);
			int duoi = sinhDuoc(w, mai);
			kiem("duoi mai van sinh duoc khi co Lang", !w.canSeeSky(mai) && duoi > 0, w.canSeeSky(mai) + " " + duoi);
			CongTac.dat("dathat", false);
		});
		cho(20);
		lam(() -> {
			double tong = 0;
			for (SoVung.Loai l : List.of(SoVung.Loai.LANG, SoVung.Loai.TU, SoVung.Loai.SOI, SoVung.Loai.AM_DAT)) tong += manh(cx, cz, l);
			kiem("tat dathat: trong 1 giay manh moi loai cua he = 0", tong == 0, tong);
			int ngoai = sinhDuoc(w, troi);
			kiem("tat dathat: ngoai troi sinh duoc", ngoai > 0, ngoai);
			CongTac.dat("dathat", true);
			CongTac.dat("dathat.ngam", true);
		});
		cho(5);

		// ---------- Ô nhớ và đất ngân ----------
		lam(() -> {
			ServerPlayer p = a.get(), q = b.get();
			HieuUng.xoaHet();
			Tieng.xoaHet();
			SoHat.O o = new SoHat.O();
			o.ho = HoDat.DONGCO.ma;
			o.cau = new int[] {0, 1, 2, 3, 4};
			SoHat.Nho n = new SoHat.Nho();
			n.x = cx;
			n.z = cz;
			n.r = 16;
			n.chu = p.getUUID();
			n.bai = new SoHat.Bai();
			n.bai.ten = "Khúc Sớm";
			n.bai.cau = List.of(new int[] {0, 1, 2});
			o.nho.put(Viec4.LANG.ma, n);
			String khoa = VungDat.khoa(new BlockPos(cx, Y, cz));
			SoHat.so.o.put(khoa, o);
			SoHat.so.ten.put(p.getUUID(), TEN.get(0));

			// nạp lại từ nội dung đã ghi
			SoHat.so = SoHat.docSo(SoHat.ghi(SoHat.so));
			double truoc = manh(cx, cz, SoVung.Loai.LANG);
			Ngam.doiNho.run();
			double sau = manh(cx + 16, cz, SoVung.Loai.LANG);
			kiem("o nho dung lai tu so sau khi nap lai", truoc == 0 && sau == 1 && manh(cx + 17, cz, SoVung.Loai.LANG) == 0, truoc + " " + sau);
			CongTac.dat("dathat.ngam", false);
			HieuUng.moiGiay(s);
			double rut = manh(cx, cz, SoVung.Loai.LANG);
			CongTac.dat("dathat.ngam", true);
			HieuUng.moiGiay(s);
			kiem("dathat.ngam tat thi rut, bat lai thi co", rut == 0 && manh(cx, cz, SoVung.Loai.LANG) == 1, rut + " " + manh(cx, cz, SoVung.Loai.LANG));

			// bắt đầu lại phần đất ngân: hai người ra ngoài rồi bước vào, B đã tắt tiếng
			HieuUng.xoaHet();
			Tieng.xoaHet();
			SoHat.so.cam.add(q.getUUID());
			toi(p, cx + 18, Y + 1, cz);
			toi(q, cx + 18, Y + 1, cz);
			// hai người còn lại đứng ngoài suốt phần này
			for (int k = 2; k < 4; k++) toi(ai.get(k).get(), cx + 18, Y + 1, cz);
			HieuUng.moiGiay(s);
			overlay.clear();
			goi.clear();
			toi(p, cx, Y + 1, cz);
			toi(q, cx, Y + 1, cz);
			HieuUng.moiGiay(s);
			HieuUng.moiGiay(s);
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			String mong = "Đất đang ngân «Khúc Sớm» của " + TEN.get(0);
			// ba nốt, chỉ cho A: B tắt tiếng không nhận gì
			kiem("dat ngan: buoc vao nghe dung mot lan, nguoi tat tieng khong", overlay.equals(List.of(mong)) && goi.size() == 3, overlay + " " + goi.size());
			toi(p, cx + 18, Y + 1, cz);
			HieuUng.moiGiay(s);
			toi(p, cx, Y + 1, cz);
			HieuUng.moiGiay(s);
			kiem("dat ngan: quay lai trong 30 phut thi khong", overlay.size() == 1, overlay);
			toi(p, cx + 18, Y + 1, cz);
			HieuUng.moiGiay(s);
			toi(p, cx, Y + 1, cz);
			giay(s, CauHinh.nganCach);
			kiem("dat ngan: qua 30 phut thi nghe lai", overlay.size() == 2, overlay);

			// đang nghe hay đang diễn thì đất không ngân chen vào
			SoHat.O dat = SoHat.so.o.get(VungDat.khoa(new BlockPos(cx, Y, cz)));
			dat.soNot = VungDat.NOT_DAT;
			SoHat.so.viec.put(Viec4.LANG.ma, VungDat.NOT_VIEC);
			List<String> ra = new java.util.ArrayList<>();
			for (String ban : new String[] {"nghe", "dien"}) {
				toi(p, cx + 18, Y + 1, cz);
				HieuUng.moiGiay(s);
				toi(p, cx, Y + 1, cz);
				int truoc = overlay.size();
				String loi = ban.equals("nghe") ? Nghe.batDau(p) : Dien.batDau(p, dat.nho.get(Viec4.LANG.ma).bai);
				giay(s, CauHinh.nganCach);
				int ban1 = overlay.size() - truoc;
				Nghe.huy(p.getUUID());
				Dien.xoaHet();
				HieuUng.moiGiay(s);
				ra.add(ban + " " + (loi == null) + " " + ban1 + " " + (overlay.size() - truoc));
			}
			kiem("dat ngan: dang nghe hay dang dien thi khong, xong thi co", ra.equals(List.of("nghe true 0 1", "dien true 0 1")), ra);
			SoHat.so.o.clear();
			SoHat.so.cam.clear();
			Ngam.doiNho.run();
			Tieng.xoaHet();
		});

		// ---------- Tụ ----------
		lam(() -> {
			HieuUng.xoaHet();
			toi(a.get(), cx, Y + 1, cz);
			for (int k = 1; k < 4; k++) toi(ai.get(k).get(), cx - 16, Y + 1, cz + 16);
			for (int k = 0; k < 10; k++) trieuHoi(s, "minecraft:cow", cx + 6, Y + 1, cz - 5 + k);
			trieuHoi(s, "minecraft:wolf", cx - 6, Y + 1, cz);
			vat.addAll(w.getEntitiesOfClass(Animal.class, a.get().getBoundingBox().inflate(20), e -> e.entityTags().contains(THE)));
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			List<Animal> bo = vat.stream().filter(e -> e.getType() == EntityTypes.COW).map(e -> (Animal) e).toList();
			TamableAnimal soi = vat.stream().filter(e -> e instanceof TamableAnimal).map(e -> (TamableAnimal) e).findFirst().orElseThrow();
			kiem("san thu Tu: du 10 bo va 1 soi", bo.size() == 10, bo.size());
			toi(p, cx, Y + 1, cz);
			HieuUng.them(p, tam(p, Viec4.TU, 24, false));

			datThu(bo, soi, cx, cz);
			HieuUng.moiGiay(s);
			long dung = bo.stream().filter(x -> x.getNavigation().isDone()).count();
			kiem("Tu: khong khom thi dung yen", dung == 10, dung);

			p.setShiftKeyDown(true);
			datThu(bo, soi, cx, cz);
			soi.tame(p);
			HieuUng.moiGiay(s);
			List<Animal> di = bo.stream().filter(x -> !x.getNavigation().isDone()).toList();
			kiem("Tu: khom thi bo di lai gan, toi da 8", di.size() == 8 && di.stream().allMatch(x -> x.getNavigation().getTargetPos().closerThan(p.blockPosition(), 2.5)),
				di.size() + " " + di.stream().map(x -> x.getNavigation().getTargetPos()).toList());
			kiem("Tu: soi thuan dung yen", soi.getNavigation().isDone(), soi.isTame());

			// chỉ còn ba con: buộc dây, có tên, ngoài vùng (vùng bán kính 8, con thứ ba cách 12)
			HieuUng.them(p, tam(p, Viec4.TU, 8, false));
			datThu(bo, soi, cx, cz);
			for (int k = 3; k < 10; k++) bo.get(k).teleportTo(cx - 18, Y + 1, cz - 18);
			bo.get(0).setLeashedTo(b.get(), true);
			bo.get(1).setCustomName(Component.literal("Bong"));
			bo.get(2).teleportTo(cx + 12.5, Y + 1, cz + 0.5);
			HieuUng.moiGiay(s);
			kiem("Tu: buoc day, co ten, ngoai vung thi dung yen", bo.subList(0, 3).stream().allMatch(x -> x.getNavigation().isDone()),
				bo.subList(0, 3).stream().map(x -> x.getNavigation().isDone()).toList());
			bo.get(2).teleportTo(cx + 6.5, Y + 1, cz + 0.5);
			HieuUng.nhipNs = () -> 50_000_000L;
			HieuUng.moiGiay(s);
			boolean cham = bo.get(2).getNavigation().isDone();
			HieuUng.nhipNs = () -> 0;
			HieuUng.moiGiay(s);
			kiem("Tu: server cham thi bo luot, het cham thi chay", cham && !bo.get(2).getNavigation().isDone(), cham);
			p.setShiftKeyDown(false);
			bo.get(0).removeLeash();
		});

		// ---------- Soi ----------
		lam(() -> {
			ServerPlayer p = a.get();
			HieuUng.xoaHet();
			toi(p, cx, Y + 1, cz);
			p.setShiftKeyDown(true);
			HieuUng.them(p, tam(p, Viec4.SOI, 24, false));
			BlockPos o = p.blockPosition(), sat = o.offset(0, 0, 5), xa = o.offset(9, 0, 0);
			Map<BlockPos, BlockState> truoc = new LinkedHashMap<>();
			dat1.dat(o.offset(3, 0, 0), Blocks.DIAMOND_ORE.defaultBlockState());
			dat1.dat(xa, Blocks.IRON_ORE.defaultBlockState());
			goi.clear();
			overlay.clear();
			for (int k = 0; k < 5; k++) HieuUng.moiGiay(s);
			kiem("Soi: chi co kim cuong, va sat cach 9 khoi: khong", goi.isEmpty() && overlay.isEmpty(), goi.size() + " " + overlay);

			dat1.dat(sat, Blocks.IRON_ORE.defaultBlockState());
			for (BlockPos q : BlockPos.betweenClosed(o.offset(-8, -8, -8), o.offset(9, 8, 8))) truoc.put(q.immutable(), w.getBlockState(q));
			giay(s, CauHinh.soiCach);
			ClientboundSoundPacket g = goi.size() == 1 ? goi.getFirst() : null;
			boolean dung = g != null && BlockPos.containing(g.getX(), g.getY(), g.getZ()).equals(sat);
			kiem("Soi: quang sat cach 5 khoi: mot goi tieng tai dung khoi do", dung, goi.size() + " " + (g == null ? "" : g.getX() + " " + g.getZ()));
			kiem("Soi: overlay goi ten quang, khong chu so", overlay.equals(List.of("Đất đáp: quặng sắt.")) && overlay.getFirst().chars().noneMatch(Character::isDigit), overlay);
			for (int k = 0; k < 3; k++) HieuUng.moiGiay(s);
			kiem("Soi: lan hai trong 60 giay khong", goi.size() == 1, goi.size());
			kiem("Soi: khong khoi nao doi", truoc.entrySet().stream().allMatch(e -> w.getBlockState(e.getKey()) == e.getValue()), truoc.size());
			p.setShiftKeyDown(false);
		});

		// ---------- Ấm ----------
		lam(() -> am(s, a.get()));

		// ---------- Tải ----------
		List<Double> mau = new ArrayList<>();
		long[] truocNs = new long[1];
		lam(() -> {
			HieuUng.xoaHet();
			Viec4[] viec = Viec4.values();
			for (int k = 0; k < 4; k++) {
				ServerPlayer p = ai.get(k).get();
				toi(p, cx + (k < 2 ? -4 : 4), Y + 1, cz + (k % 2 == 0 ? -4 : 4));
				p.setShiftKeyDown(viec[k] == Viec4.TU || viec[k] == Viec4.SOI);
				HieuUng.them(p, tam(p, viec[k], 32, false));
			}
		});
		cho(5);
		VIEC.add(i -> {
			// hoãn kỳ chốt của DemMs để số cộng dồn không bị đặt lại giữa chừng
			truong(DemMs.class, "phutTruoc").setLong(null, Util.getMillis());
			Object d = ((Map<?, ?>) truong(DemMs.class, "HE").get(null)).get("dathat");
			long nay = truong(d.getClass(), "cong").getLong(d);
			if (i > 0) mau.add((nay - truocNs[0]) / 1e6);
			truocNs[0] = nay;
			return i >= NHIP_DO;
		});
		lam(() -> {
			double[] x = mau.stream().mapToDouble(Double::doubleValue).sorted().toArray();
			double tb = Arrays.stream(x).average().orElseThrow(), giua = x[x.length / 2], p95 = x[x.length * 95 / 100];
			kiem("4 nguoi du bon viec: DemMs dathat trung binh va trung vi duoi 0,3 ms", tb < 0.3 && giua < 0.3,
				"tb " + tb + " ms, trung vi " + giua + ", p95 " + p95 + ", " + x.length + " nhip");
			for (var y : ai) y.get().setShiftKeyDown(false);
		});
		lam(TuKiemHatHieu::sangDon);
	}

	private static void trieuHoi(MinecraftServer s, String loai, int x, int y, int z) {
		lenhMc(s, "summon " + loai + " " + (x + 0.5) + " " + y + " " + (z + 0.5) + " {PersistenceRequired:1b,Tags:[\"" + THE + "\"]}");
	}

	/** Đưa thú về chỗ cũ (cách người 6 tới 8 khối) và xoá đường đi đang có. */
	private static void datThu(List<Animal> bo, Animal soi, int cx, int cz) {
		for (int k = 0; k < bo.size(); k++) bo.get(k).teleportTo(cx + 6.5, Y + 1, cz - 5 + k + 0.5);
		soi.teleportTo(cx - 6 + 0.5, Y + 1, cz + 0.5);
		bo.forEach(x -> x.getNavigation().stop());
		soi.getNavigation().stop();
	}

	/** Tráo sổ Mái Ấm và trả lại ngay trong một bước, nên sổ tạm không bao giờ được ghi ra đĩa. */
	@SuppressWarnings("unchecked")
	private static void am(MinecraftServer s, ServerPlayer p) throws Exception {
		Class<?> soNha = Class.forName("dqmaiam.SoNha");
		Field so = truong(soNha, "so");
		Object that = so.get(null);
		Map<UUID, Object> nguoi = (Map<UUID, Object>) truong(Class.forName("dqmaiam.HoiAm"), "NGUOI").get(null);
		Object ttCu = nguoi.remove(p.getUUID());
		boolean maiam = CongTac.bat("maiam");
		try {
			Object thu = tao(Class.forName("dqmaiam.SoNha$So"));
			so.set(null, thu);
			CongTac.dat("maiam", true);
			HieuUng.xoaHet();
			BlockPos o = p.blockPosition();
			HieuUng.them(p, tam(p, Viec4.AM, 24, false));
			p.setTicksFrozen(100);
			HieuUng.moiGiay(s);
			kiem("Am: cong ve 0", p.getTicksFrozen() == 0, p.getTicksFrozen());

			Object lo = tao(Class.forName("dqmaiam.SoNha$Lo"));
			truong(lo.getClass(), "id").set(lo, 1);
			((Map<Integer, Object>) truong(thu.getClass(), "lo").get(thu)).put(1, lo);
			((Map<UUID, Object>) truong(thu.getClass(), "o").get(thu)).put(p.getUUID(), tao(Class.forName("dqmaiam.SoNha$O"), 1, TEN.get(0), 0L));
			HoSo.ghiSo(p, "maiam.bac", 5);
			Method bang = Class.forName("dqmaiam.NangLo").getDeclaredMethod("bang", int.class);
			bang.setAccessible(true);
			Object bac1 = bang.invoke(null, 1);
			Method nap = bac1.getClass().getDeclaredMethod("nap");
			nap.setAccessible(true);
			int muc = (int) nap.invoke(bac1) * CauHinh.amMoiGiay;

			HoSo.ghiThuc(p, "maiam.hoi", 0);
			HieuUng.moiGiay(s);
			double mot = HoSo.docThuc(p, "maiam.hoi");
			HieuUng.moiGiay(s);
			double hai = HoSo.docThuc(p, "maiam.hoi");
			kiem("Am: co nha, dung yen: moi giay nap mot giay", muc > 0 && mot == muc && hai == 2 * muc, mot + " " + hai + " " + muc);
			toi(p, o.getX() + 1, o.getY(), o.getZ());
			HieuUng.moiGiay(s);
			kiem("Am: dang di thi khong nap", HoSo.docThuc(p, "maiam.hoi") == hai, HoSo.docThuc(p, "maiam.hoi"));

			// đứng lại một nhịp rồi giả lần lượt từng trạng thái chưa được nạp
			HieuUng.moiGiay(s);
			double co = HoSo.docThuc(p, "maiam.hoi");
			Method cua = Class.forName("dqmaiam.HoiAm").getDeclaredMethod("cua", UUID.class);
			cua.setAccessible(true);
			Object tt = cua.invoke(null, p.getUUID());
			Field giayCay = truong(tt.getClass(), "giayCay"), yen = truong(tt.getClass(), "yen"), dung = truong(tt.getClass(), "dung");
			List<Double> ra = new java.util.ArrayList<>();
			for (int[] c : new int[][] {{1, 100_000, 0}, {0, 0, 0}, {0, 100_000, 100_000}, {0, 100_000, 0}}) {
				giayCay.set(tt, c[0]);
				yen.set(tt, c[1]);
				dung.set(tt, c[2]);
				HieuUng.moiGiay(s);
				ra.add(HoSo.docThuc(p, "maiam.hoi") - co);
			}
			kiem("Am: dang cay, vua danh xong, nhin mot cho qua lau thi khong nap; yen du thi nap", ra.equals(List.of(0.0, 0.0, 0.0, (double) muc)), ra);
		} finally {
			so.set(null, that);
			nguoi.remove(p.getUUID());
			if (ttCu != null) nguoi.put(p.getUUID(), ttCu);
			CongTac.dat("maiam", maiam);
		}
	}

	/** Số lượt trong 200 mà hàm kiểm chỗ sinh thật của game cho một quái vào chỗ này, lúc trời tối. */
	private static int sinhDuoc(ServerLevel w, BlockPos cho) throws Exception {
		StructureManager sm = w.structureManager();
		ChunkGenerator gen = w.getChunkSource().getGenerator();
		Method ds = NaturalSpawner.class.getDeclaredMethod("mobsAt", ServerLevel.class, StructureManager.class, ChunkGenerator.class, MobCategory.class, BlockPos.class);
		ds.setAccessible(true);
		WeightedList<?> co = (WeightedList<?>) ds.invoke(null, w, sm, gen, MobCategory.MONSTER, cho);
		MobSpawnSettings.SpawnerData mau = co.unwrap().stream().map(x -> (MobSpawnSettings.SpawnerData) ((Weighted<?>) x).value())
			.filter(x -> x.type() == EntityTypes.ZOMBIE).findFirst().orElseThrow(() -> new IllegalStateException("quan xa o san thu khong co xac song"));
		Method hop = NaturalSpawner.class.getDeclaredMethod("isValidSpawnPostitionForType", ServerLevel.class, MobCategory.class, StructureManager.class, ChunkGenerator.class,
			MobSpawnSettings.SpawnerData.class, BlockPos.MutableBlockPos.class, double.class);
		hop.setAccessible(true);
		Field toi = Level.class.getDeclaredField("skyDarken");
		toi.setAccessible(true);
		int cu = toi.getInt(w), duoc = 0;
		toi.setInt(w, 11);
		try {
			for (int i = 0; i < 200; i++) {
				if ((Boolean) hop.invoke(null, w, MobCategory.MONSTER, sm, gen, mau, cho.mutable(), 900.0)) duoc++;
			}
		} finally {
			toi.setInt(w, cu);
		}
		return duoc;
	}

	private interface BiDat {
		void dat(BlockPos p, BlockState khoi);
	}
}
