package dqdathat;

import dqchung.CongTac;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Diễn, Ngấm, thưởng, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-dathat-dien, kết quả ở log, dòng [Thu]. */
final class TuKiemHatDien {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String[] TEN = {"HatDienA", "HatDienB", "HatDienC", "HatDienD", "HatDienE"};
	private static final int Y = 250, CANH = 256;
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	/** Các bước dọn: một bước hỏng thì bỏ phần còn lại và nhảy thẳng vào đây. */
	private static final List<Buoc> DON = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;
	/** Đồng hồ giả của Dien. */
	private static long gio;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemHatDien() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dathat-dien")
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
		LOG.info("[Thu] {} dathat-dien: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	/** Hồ sơ thật của người giả: phút và nhánh cây chỉ mở trong gói dqchung. */
	private static CompoundTag cayHoSo(ServerPlayer p, String ham) throws Exception {
		Method m = HoSo.class.getDeclaredMethod(ham, ServerPlayer.class);
		m.setAccessible(true);
		return (CompoundTag) m.invoke(null, p);
	}

	private static void toi(ServerPlayer p, double x, double z) {
		p.setDeltaMovement(Vec3.ZERO);
		p.teleportTo(x + 0.5, Y, z + 0.5);
	}

	/** Một buổi trọn theo đồng hồ giả, rồi cho qua luôn thời gian hồi. Trả lý do từ chối. */
	private static String dien(MinecraftServer s, ServerPlayer p, SoHat.Bai b) {
		String loi = Dien.batDau(p, b);
		xongNot(s);
		return loi;
	}

	private static void xongNot(MinecraftServer s) {
		gio += 2000;
		Dien.tick(s);
		gio += CauHinh.dienHoi * 20L;
	}

	/** Diễn một buổi theo từng nhịp đồng hồ giả, be khác null thì p[1] hoà giọng. Mỗi gói: {người, nhịp, cao độ x1000}. */
	private static List<int[]> dienNghe(MinecraftServer s, ServerPlayer[] p, SoHat.Bai b, SoHat.Bai be) {
		List<int[]> goi = new ArrayList<>();
		int[] nhip = new int[1];
		Dien.xoaHet();
		Tieng.xoaHet();
		Tieng.gui = (q, g) -> goi.add(new int[] {java.util.Arrays.asList(p).indexOf(q), nhip[0], Math.round(((ClientboundSoundPacket) g).getPitch() * 1000)});
		Dien.batDau(p[0], b);
		if (be != null) Dien.hoaGiong(p[1], be);
		for (; nhip[0] < 400; nhip[0]++) {
			Dien.tick(s);
			Tieng.tick();
			gio++;
		}
		gio += CauHinh.dienHoi * 20L;
		return goi;
	}

	private static int dem(List<int[]> goi, int ai) {
		return (int) goi.stream().filter(g -> g[0] == ai).count();
	}

	private static SoHat.Bai bai(int[]... cau) {
		SoHat.Bai b = new SoHat.Bai();
		b.ten = "thử";
		for (int[] c : cau) b.cau.add(c.clone());
		return b;
	}

	private static SoHat.O cauDu(String khoa, int[] cau) {
		SoHat.O o = new SoHat.O();
		o.ho = HoDat.DONGCO.ma;
		o.cau = cau;
		o.soNot = VungDat.NOT_DAT;
		SoHat.so.o.put(khoa, o);
		return o;
	}

	/** Sổ có đúng cau câu đất đủ (kể cả ô đang đứng), viec câu việc đủ, mọi khúc đệm. Trả ô đang đứng. */
	private static SoHat.O soMoi(String oA, int[] dat0, int cau, int viec) {
		SoHat.so.o.clear();
		SoHat.so.viec.clear();
		SoHat.so.dem.clear();
		SoHat.O a = cauDu(oA, dat0);
		for (int i = 1; i < cau; i++) cauDu((1000 + i) + ",1000", dat0);
		for (int i = 0; i < viec; i++) SoHat.so.viec.put(Viec4.values()[i].ma, VungDat.NOT_VIEC);
		for (HoDat h : HoDat.values()) SoHat.so.dem.add(h.ma);
		return a;
	}

	private static void dat1(ServerLevel w, Map<BlockPos, BlockState> cu, BlockPos p, BlockState khoi) {
		cu.putIfAbsent(p, w.getBlockState(p));
		w.setBlock(p, khoi, Block.UPDATE_ALL);
	}

	private static void traKhoi(ServerLevel w, Map<BlockPos, BlockState> cu) {
		cu.forEach((p, st) -> w.setBlock(p, st, Block.UPDATE_ALL));
		cu.clear();
	}

	private static SoHat.Nho nhoGia(SoHat.Bai b) {
		SoHat.Nho n = new SoHat.Nho();
		n.bai = b;
		n.chu = new UUID(1, 1);
		return n;
	}

	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		int cx = Math.floorDiv(w.getRespawnData().pos().getX(), CANH) * CANH + CANH, cz = Math.floorDiv(w.getRespawnData().pos().getZ(), CANH) * CANH;
		int ax = cx + 40, az = cz + 40;
		String oA = cx / CANH + "," + cz / CANH;
		String vung = cx + " " + cz + " " + (cx + 120) + " " + (cz + 120);
		long seed = w.getSeed();
		int[] datCau = Cau.cauDat(seed, cx / CANH, cz / CANH, HoDat.DONGCO);
		int[] lang = Cau.cauViec(seed, Viec4.LANG), ket = {datCau[0]}, khac = {datCau[0] == 0 ? 1 : 0};
		SoHat.Bai thuong = bai(datCau, lang, ket);
		SoHat.Bai[] dem3 = new SoHat.Bai[3];
		for (int k = 0; k < 3; k++) dem3[k] = bai(datCau, lang, Cau.cauDem(seed, HoDat.values()[k]), ket);

		ServerPlayer[] p = new ServerPlayer[TEN.length];
		Set<UUID> ids = new LinkedHashSet<>();
		List<HieuUng.Tam> ap = new ArrayList<>();
		List<String> tatGoi = new ArrayList<>();
		int[] doiNho = new int[1];
		Path[] tam = new Path[1];
		boolean[] cu = new boolean[3], daDoc = new boolean[1];
		Path tepThat = SoHat.tep;
		SoHat.So soThat = SoHat.so;
		String daGhiThat = SoHat.daGhi;
		var guiThat = Tieng.gui;
		var gioThat = Dien.gio;
		var apThat = Dien.apDung;
		var tatThat = Dien.tat;
		var nhoThat = Ngam.doiNho;
		Map<BlockPos, BlockState> khoiCu = new java.util.LinkedHashMap<>();

		DON.add(buoc(() -> {
			Dien.xoaHet();
			Tieng.xoaHet();
			Tieng.gui = guiThat;
			Dien.gio = gioThat;
			Dien.apDung = apThat;
			Dien.tat = tatThat;
			Ngam.doiNho = nhoThat;
			traKhoi(w, khoiCu);
			SoHat.tep = tepThat;
			SoHat.so = soThat;
			SoHat.daGhi = daGhiThat;
			// nhịp sau tự mở lại nếu hệ đang bật
			DqDatHat.dangBat = false;
			CauHinh.doc(DqDatHat.tepCauHinh());
			for (String ten : TEN) {
				ServerPlayer q = s.getPlayerList().getPlayerByName(ten);
				if (q == null) continue;
				lenhMc(s, "deop " + ten);
				TreoMay.ep(q.getUUID(), null);
				((AttachmentTarget) q).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + ten + " kill");
			}
			if (daDoc[0]) {
				CongTac.dat("dathat", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				CongTac.dat("dathat.ngam", cu[1]);
				CongTac.dat("dathat.behai", cu[2]);
				CongTac.dat("dathat", cu[0]);
			}
			lenhMc(s, "forceload remove " + vung);
		}));
		DON.add(doi("nguoi gia ra", 200, () -> java.util.Arrays.stream(TEN).allMatch(t -> s.getPlayerList().getPlayerByName(t) == null)));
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
			LOG.info("[Thu] XONG dathat-dien: {} dat, {} hong", dat, hong);
		}));

		lam(() -> {
			cu[0] = CongTac.bat("dathat");
			CongTac.dat("dathat", true);
			cu[1] = CongTac.bat("dathat.ngam");
			cu[2] = CongTac.bat("dathat.behai");
			daDoc[0] = true;
			tam[0] = Files.createTempDirectory("dq-dathat-dien");
			// tráo sổ trước để hệ không đụng sổ thật
			SoHat.tep = tam[0].resolve("dathat.json");
			SoHat.so = new SoHat.So();
			SoHat.so.canhO = CANH;
			SoHat.daGhi = "";
			CongTac.dat("dathat.ngam", true);
			CongTac.dat("dathat.behai", true);
			CauHinh.doc(tam[0].resolve("khong-co.json"));
			gio = 1_000_000;
			Dien.xoaHet();
			Dien.gio = () -> gio;
			Dien.apDung = (q, t) -> ap.add(t);
			Dien.tat = (o, v) -> tatGoi.add(o + " " + v.ma);
			Ngam.doiNho = () -> doiNho[0]++;
			Tieng.gui = (q, g) -> {};
			lenhMc(s, "forceload add " + vung);
			for (String ten : TEN) lenhMc(s, "player " + ten + " spawn at " + (ax + 0.5) + " " + Y + " " + (az + 0.5) + " facing 0 0 in minecraft:overworld in survival");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> java.util.Arrays.stream(TEN).allMatch(t -> s.getPlayerList().getPlayerByName(t) != null)));
		lam(() -> {
			for (int k = 0; k < TEN.length; k++) {
				p[k] = s.getPlayerList().getPlayerByName(TEN[k]);
				ids.add(p[k].getUUID());
				p[k].setGameMode(GameType.SURVIVAL);
				p[k].getAbilities().invulnerable = true;
				p[k].setNoGravity(true);
				toi(p[k], ax, az);
				TreoMay.ep(p[k].getUUID(), false);
			}
		});
		VIEC.add(i -> i >= 60);

		// ---------- Bậc ----------
		lam(() -> {
			int[][] ca = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {1, 1, 1}, {3, 2, 1}, {4, 1, 1}, {4, 2, 2}, {7, 3, 2}, {8, 2, 2}, {8, 3, 3}, {15, 4, 3}, {16, 3, 3}, {16, 4, 4}};
			int[] oNho = {0, 0, 2, 6, 12}, banKinh = {0, 24, 32, 48, 64};
			List<String> sai = new ArrayList<>();
			for (int[] c : ca) {
				soMoi(oA, datCau, Math.max(1, c[0]), c[1]);
				if (c[0] == 0) SoHat.so.o.clear();
				int bac = Ngam.bac();
				if (bac != c[2] || Ngam.soONho() != oNho[c[2]] || Ngam.banKinhDien(bac) != banKinh[c[2]]) sai.add(c[0] + "/" + c[1] + "->" + bac + " " + Ngam.soONho() + " " + Ngam.banKinhDien(bac));
			}
			kiem("bac, o nho, ban kinh dung o moi moc va moc thieu mot", sai.isEmpty(), sai);
		});

		// ---------- Diễn ----------
		lam(() -> {
			soMoi(oA, datCau, 1, 1);
			ap.clear();
			String l1 = dien(s, p[0], thuong);
			HieuUng.Tam t = ap.size() == 1 ? ap.getFirst() : null;
			kiem("dien tron: apDung mot lan, dung viec, tam, ban kinh, 600 giay", l1 == null && t != null && t.viec() == Viec4.LANG && t.x() == ax && t.z() == az && t.r() == 24 && t.conGiay() == 600 && !t.theo(), l1 + " " + ap);
			ap.clear();
			dien(s, p[0], bai(datCau, lang, lang, ket));
			kiem("nhac lai: 1200 giay", ap.size() == 1 && ap.getFirst().conGiay() == 1200, ap);
			ap.clear();
			String loi = dien(s, p[0], bai(datCau, ket));
			kiem("bai loi ngu phap van dan, khong tac dung", loi == null && ap.isEmpty(), loi + " " + ap);

			ap.clear();
			SoHat.O o = soMoi(oA, datCau, 1, 1);
			Dien.batDau(p[0], dem3[0]);
			toi(p[0], ax + 5, az);
			xongNot(s);
			toi(p[0], ax, az);
			kiem("roi 5 khoi truoc not cuoi: khong apDung, khong Ngam", ap.isEmpty() && o.ngam.isEmpty(), ap.size() + " " + o.ngam.keySet());
			Dien.batDau(p[0], dem3[0]);
			toi(p[0], ax + 3, az);
			xongNot(s);
			toi(p[0], ax, az);
			kiem("lech 3 khoi: duoc", ap.size() == 1 && o.ngam.containsKey("lang"), ap.size() + " " + o.ngam.keySet());

			Dien.xoaHet();
			String dau = Dien.batDau(p[0], thuong), hai = Dien.batDau(p[0], thuong);
			kiem("tu choi: dang dien", dau == null && hai != null, hai);
			gio += 2000;
			Dien.tick(s);
			Dien.xoaHet();
			Dien.batDau(p[0], thuong);
			Dien.huy(p[0].getUUID());
			String som = Dien.batDau(p[0], thuong);
			kiem("tu choi: chua du 30 giay", som != null && !Dien.dang(p[0].getUUID()), som);
			Dien.xoaHet();
			List<String> nhieu = new ArrayList<>();
			for (ServerPlayer q : p) nhieu.add(Dien.batDau(q, thuong));
			kiem("buoi thu 5 cua server: tu choi", nhieu.subList(0, 4).stream().allMatch(java.util.Objects::isNull) && nhieu.get(4) != null, nhieu);
			Dien.xoaHet();
		});

		lam(() -> {
			SoHat.Bai lung = bai(datCau, lang, khac);
			soMoi(oA, datCau, 1, 1);
			ap.clear();
			dien(s, p[0], lung);
			kiem("bo lung o bac 1: dung yen", ap.size() == 1 && !ap.getFirst().theo() && ap.getFirst().conGiay() == 600, ap);
			soMoi(oA, datCau, 4, 2);
			ap.clear();
			dien(s, p[0], lung);
			HieuUng.Tam t = ap.size() == 1 ? ap.getFirst() : null;
			kiem("bo lung o bac 2: theo, 300 giay, ban kinh 24", t != null && t.theo() && t.conGiay() == 300 && t.r() == 24, ap);
		});

		// ---------- Tiếng của buổi diễn ----------
		lam(() -> {
			soMoi(oA, datCau, 1, 1);
			Dien.xoaHet();
			Tieng.xoaHet();
			toi(p[1], ax + 24, az);
			toi(p[2], ax + 25, az);
			SoHat.so.cam.add(p[3].getUUID());
			List<int[]> goi = dienNghe(s, p, thuong, null);
			List<Integer> nhip = goi.stream().filter(g -> g[0] == 0).map(g -> g[1]).toList();
			List<Integer> cao = goi.stream().filter(g -> g[0] == 0).map(g -> g[2]).toList();
			List<Integer> mong = thuong.cau.stream().flatMapToInt(java.util.Arrays::stream).mapToObj(b -> Math.round(NoteBlock.getPitchFromNote(Cau.not(b)) * 1000)).toList();
			kiem("buoi dien phat dung not, cach 8 nhip, giua hai cau 16", nhip.equals(List.of(0, 8, 16, 24, 32, 48, 56, 64, 72, 88)) && cao.equals(mong), nhip + " " + cao);
			kiem("nghe: nguoi cach 24 khoi nhan du, 25 khoi va nguoi tat tieng khong", dem(goi, 1) == 10 && dem(goi, 2) == 0 && dem(goi, 3) == 0,
				dem(goi, 1) + " " + dem(goi, 2) + " " + dem(goi, 3));
			SoHat.so.cam.clear();
			toi(p[1], ax, az);
			toi(p[2], ax, az);
			kiem("bai loi ngu phap van co tieng", dem(dienNghe(s, p, bai(datCau, ket), null), 0) == 6, "");
			soMoi(oA, datCau, 8, 3);
			int hai = dem(dienNghe(s, p, thuong, thuong), 0);
			kiem("be hai dan chong: nghe du ca hai bai", hai == 20, hai);
			Tieng.gui = (q, g) -> {};
		});

		lam(() -> {
			SoHat.Bai nguoc = bai(datCau, Cau.lat(lang), ket);
			soMoi(oA, datCau, 1, 1);
			Dien.xoaHet();
			String mot = Dien.batDau(p[0], nguoc);
			boolean dang = Dien.dang(p[0].getUUID());
			soMoi(oA, datCau, 4, 2);
			Dien.xoaHet();
			String hai = Dien.batDau(p[0], nguoc);
			Dien.xoaHet();
			kiem("bai lat: bac 1 bi tu choi, bac 2 duoc", mot != null && !dang && hai == null, mot + " | " + hai);
		});

		lam(() -> {
			Field tepDo = truong(dqchung.SoDo.class, "tep");
			Collection<?> hang = (Collection<?>) truong(dqchung.SoDo.class, "CHO").get(null);
			Object cuTep = tepDo.get(null);
			boolean sodo = CongTac.bat("sodo");
			CongTac.dat("sodo", true);
			SoHat.O o = soMoi(oA, datCau, 4, 2);
			SoHat.Ngam1 n = new SoHat.Ngam1();
			n.soBai = CauHinh.baiCanDu;
			n.bai = thuong;
			o.ngam.put("lang", n);
			HoSo.congTanTinh(p[1], 40, "thu");
			Dien.xoaHet();
			try {
				tepDo.set(null, null);
				int truoc = hang.size();
				String dau = Ngam.dongDau(p[1], oA, Viec4.LANG);
				dien(s, p[0], thuong);
				int sau = hang.size();
				kiem("so do chua mo: dong dau va buoi dien khong don dong vao RAM", dau == null && sau == truoc, dau + " " + truoc + " " + sau);
			} finally {
				tepDo.set(null, cuTep);
				CongTac.dat("sodo", sodo);
			}
		});

		// ---------- Ngấm ----------
		lam(() -> {
			SoHat.O o = soMoi(oA, datCau, 1, 1);
			List<Integer> so = new ArrayList<>();
			for (SoHat.Bai b : dem3) {
				dien(s, p[0], b);
				so.add(o.ngam.get("lang").soBai);
			}
			kiem("ba bai voi ba dem: 1, 2, 3", so.equals(List.of(1, 2, 3)), so);
			o = soMoi(oA, datCau, 1, 1);
			for (int k = 0; k < 10; k++) dien(s, p[0], dem3[0]);
			kiem("bai cu dien 10 lan: van 1/3", o.ngam.get("lang").soBai == 1, o.ngam.get("lang").soBai);
			o = soMoi(oA, datCau, 1, 1);
			CongTac.dat("dathat.ngam", false);
			ap.clear();
			dien(s, p[0], dem3[0]);
			CongTac.dat("dathat.ngam", true);
			kiem("dathat.ngam tat: tac dung tam chay, khong dem", ap.size() == 1 && o.ngam.isEmpty(), ap.size() + " " + o.ngam.keySet());
		});

		// ---------- Đóng dấu ----------
		lam(() -> {
			SoHat.O o = soMoi(oA, datCau, 4, 2);
			dien(s, p[0], dem3[0]);
			dien(s, p[0], dem3[1]);
			HoSo.congTanTinh(p[1], 100, "thu");
			long co = HoSo.tanTinh(p[1]);
			String chua = Ngam.dongDau(p[1], oA, Viec4.LANG);
			dien(s, p[0], dem3[2]);
			HoSo.truTanTinh(p[1], co - 39);
			String thieu = Ngam.dongDau(p[1], oA, Viec4.LANG);
			kiem("dong dau: chua 3/3 tu choi, thieu TT tu choi khong tru", chua != null && thieu != null && HoSo.tanTinh(p[1]) == 39 && o.nho.isEmpty(), chua + " | " + thieu + " " + HoSo.tanTinh(p[1]));
			HoSo.congTanTinh(p[1], 61, "thu");
			doiNho[0] = 0;
			String duoc = Ngam.dongDau(p[1], oA, Viec4.LANG);
			SoHat.Nho n = o.nho.get("lang");
			kiem("du: tru dung 40, ban kinh bang nua, xoa Ngam, goi doiNho", duoc == null && HoSo.tanTinh(p[1]) == 60 && n != null && n.r == 16 && n.x == ax && n.z == az
				&& n.chu.equals(p[0].getUUID()) && n.cong.contains(p[1].getUUID()) && o.ngam.isEmpty() && doiNho[0] == 1, duoc + " " + HoSo.tanTinh(p[1]) + " " + (n == null ? null : n.r));
			String lai = Ngam.dongDau(p[1], oA, Viec4.LANG);
			kiem("bam lai: khong tru lan hai", lai != null && HoSo.tanTinh(p[1]) == 60, lai + " " + HoSo.tanTinh(p[1]));

			// gỡ bằng bài lật
			SoHat.Bai lat = bai(datCau, Cau.lat(lang), ket);
			tatGoi.clear();
			ap.clear();
			dien(s, p[2], lat);
			kiem("bai lat: nguoi la khong go duoc", o.nho.containsKey("lang") && ap.isEmpty() && tatGoi.equals(List.of(oA + " lang")), o.nho.keySet() + " " + tatGoi);
			boolean khoaTen = CongTac.bat("khoaten");
			CongTac.dat("khoaten", false); // khoá này treo quyền op ở máy chưa xác nhận
			try {
				lenhMc(s, "op " + TEN[3]);
				dien(s, p[3], lat);
			} finally {
				lenhMc(s, "deop " + TEN[3]);
				CongTac.dat("khoaten", khoaTen);
			}
			kiem("bai lat: op go duoc", o.nho.isEmpty(), o.nho.keySet());
			for (SoHat.Bai b : dem3) dien(s, p[0], b);
			Ngam.dongDau(p[1], oA, Viec4.LANG);
			boolean coNho = o.nho.containsKey("lang");
			dien(s, p[0], lat);
			kiem("bai lat: nguoi co cong go duoc, Ngam ve 0", coNho && o.nho.isEmpty() && o.ngam.isEmpty(), coNho + " " + o.nho.keySet());
		});

		// ---------- Giới hạn ô nhớ ----------
		lam(() -> {
			HoSo.congTanTinh(p[0], 200, "thu");
			SoHat.O o = soMoi(oA, datCau, 4, 2);
			for (SoHat.Bai b : dem3) dien(s, p[0], b);
			SoHat.so.o.get("1001,1000").nho.put("lang", nhoGia(thuong));
			SoHat.so.o.get("1002,1000").nho.put("lang", nhoGia(thuong));
			long co = HoSo.tanTinh(p[0]);
			String loi = Ngam.dongDau(p[0], oA, Viec4.LANG);
			kiem("bac 2 da 2 o nho: o thu ba bi tu choi", loi != null && o.nho.isEmpty() && HoSo.tanTinh(p[0]) == co, loi);
			SoHat.so.o.get("1001,1000").nho.clear();
			SoHat.so.o.get("1002,1000").nho.clear();
			o.nho.put("tu", nhoGia(thuong));
			String hai = Ngam.dongDau(p[0], oA, Viec4.LANG);
			for (int i = 4; i < 16; i++) cauDu((1000 + i) + ",1000", datCau);
			SoHat.so.viec.put("soi", VungDat.NOT_VIEC);
			SoHat.so.viec.put("am", VungDat.NOT_VIEC);
			String bac4 = Ngam.dongDau(p[0], oA, Viec4.LANG);
			kiem("o da co 1 viec: tu choi viec hai toi bac 4", hai != null && bac4 == null && o.nho.size() == 2, hai + " | " + bac4);
		});

		// ---------- Bè hai ----------
		lam(() -> {
			int[][] bon = thuong.cau.stream().map(c -> java.util.Arrays.stream(c).map(x -> x > 7 ? x - 3 : x + 3).toArray()).toArray(int[][]::new);
			SoHat.Bai hoa = bai(bon);
			double tiLe = NguPhap.thuan(thuong.cau, hoa.cau);
			List<String> kq = new ArrayList<>();
			// bậc, bài bè, xa bao nhiêu, số nốt đã đàn trước khi vào, công tắc bè, bè rời
			Object[][] ca = {{3, hoa, 0, 1, true, false}, {3, thuong, 0, 1, true, false}, {3, hoa, 17, 1, true, false}, {3, hoa, 0, 3, true, false},
				{2, hoa, 0, 1, true, false}, {3, hoa, 0, 1, false, false}, {3, hoa, 0, 1, true, true}};
			for (Object[] c : ca) {
				soMoi(oA, datCau, (int) c[0] == 3 ? 8 : 4, (int) c[0]);
				CongTac.dat("dathat.behai", (boolean) c[4]);
				Dien.xoaHet();
				ap.clear();
				toi(p[0], ax, az);
				toi(p[1], ax + (int) c[2], az);
				Dien.batDau(p[0], thuong);
				gio += ((int) c[3] - 1) * (long) CauHinh.nhipNot + 1;
				Dien.tick(s);
				String loi = Dien.hoaGiong(p[1], (SoHat.Bai) c[1]);
				if ((boolean) c[5]) toi(p[1], ax + 5, az);
				xongNot(s);
				kq.add((loi == null ? "vao " : "tu choi ") + (ap.size() == 1 ? ap.getFirst().conGiay() : -1));
			}
			CongTac.dat("dathat.behai", true);
			toi(p[1], ax, az);
			long mong = Math.round(600 * (1 + 0.5 * tiLe));
			kiem("be hai thuan: 600 x (1 + 0,5 x ti le)", tiLe > 0.5 && kq.get(0).equals("vao " + mong), tiLe + " " + kq.get(0));
			kiem("trung han, qua 16 khoi, sau not thu ba, bac 2, cong tac tat: khong doi", kq.subList(1, 6).equals(List.of("vao 600", "tu choi 600", "tu choi 600", "tu choi 600", "tu choi 600")), kq);
			kiem("be roi: nguoi dien van co tac dung goc", kq.get(6).equals("vao 600"), kq.get(6));
		});

		// ---------- Thưởng ----------
		lam(() -> {
			ServerPlayer q = p[4];
			((AttachmentTarget) q).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
			UUID u = q.getUUID();
			SoHat.O o = soMoi(oA, datCau, 3, 1);
			SoHat.so.congCau.clear();
			SoHat.so.congViec.clear();
			cayHoSo(q, "cayGhi").putLong("phut", 120);
			Thuong.soat(q);
			kiem("nguoi khong cong: 0 TT, khong khoa dathat", HoSo.tanTinh(q) == 0 && !cayHoSo(q, "cay").toString().contains("dathat"), HoSo.tanTinh(q));
			SoHat.so.congCau.put(u, new LinkedHashSet<>(List.of(oA, "1001,1000")));
			SoHat.so.congViec.put(u, new LinkedHashSet<>(List.of("lang", "tu")));
			cayHoSo(q, "cayGhi").putLong("phut", 59);
			Thuong.soat(q);
			long truoc = HoSo.tanTinh(q);
			cayHoSo(q, "cayGhi").putLong("phut", 60);
			for (int k = 0; k < 10; k++) Thuong.soat(q);
			// "tu" chưa đủ nốt nên chỉ một việc
			kiem("chua 60 phut chua tra; du thi 12 moi cau, 30 moi viec, soat 10 lan tra mot lan", truoc == 0 && HoSo.tanTinh(q) == 54, truoc + " " + HoSo.tanTinh(q));
			HoSo.ghiSo(q, "dathat.tra.cau", 1);
			Thuong.soat(q);
			kiem("lui ho so: tra lai dung phan thieu", HoSo.tanTinh(q) == 66, HoSo.tanTinh(q));
			SoHat.so.congCau.put(u, new LinkedHashSet<>(List.of(oA)));
			Thuong.soat(q);
			SoHat.so.congCau.put(u, new LinkedHashSet<>(List.of(oA, "1001,1000")));
			Thuong.soat(q);
			kiem("lui so: khong tra hai lan", HoSo.tanTinh(q) == 66, HoSo.tanTinh(q));
			Set<String> nhieu = new LinkedHashSet<>();
			for (int i = 0; i < 31; i++) {
				cauDu((2000 + i) + ",2000", o.cau);
				nhieu.add((2000 + i) + ",2000");
			}
			SoHat.so.congCau.put(u, nhieu);
			Thuong.soat(q);
			kiem("cau thu 31 khong tra", HoSo.tanTinh(q) == 66 + 28 * 12 && HoSo.docSo(q, "dathat.tra.cau") == 30, HoSo.tanTinh(q) + " " + HoSo.docSo(q, "dathat.tra.cau"));
		});

		// ---------- Từ chối diễn, đóng dấu ngoài ô ----------
		lam(() -> {
			soMoi(oA, datCau, 4, 2);
			toi(p[0], ax, az);
			List<String> lot = new ArrayList<>();
			for (String ca : new String[] {"sang tao", "khan gia", "guc", "treo may", "bac 0"}) {
				Dien.xoaHet();
				if (ca.equals("sang tao")) p[0].setGameMode(GameType.CREATIVE);
				if (ca.equals("khan gia")) p[0].setGameMode(GameType.SPECTATOR);
				if (ca.equals("guc") && !Guc.ep(p[0], true)) lot.add("khong danh guc duoc");
				if (ca.equals("treo may")) TreoMay.ep(p[0].getUUID(), true);
				if (ca.equals("bac 0")) SoHat.so.o.clear();
				if (Dien.batDau(p[0], thuong) == null || Dien.dang(p[0].getUUID())) lot.add(ca);
				Guc.ep(p[0], false);
				TreoMay.ep(p[0].getUUID(), false);
				p[0].setGameMode(GameType.SURVIVAL);
				p[0].getAbilities().invulnerable = true;
				p[0].setNoGravity(true);
			}
			Dien.xoaHet();
			kiem("tu choi dien: sang tao, khan gia, guc, treo may, bac 0", lot.isEmpty(), lot);

			soMoi(oA, datCau, 4, 2);
			SoHat.O kia = SoHat.so.o.get("1001,1000");
			SoHat.Ngam1 n = new SoHat.Ngam1();
			n.soBai = CauHinh.baiCanDu;
			n.bai = thuong;
			kia.ngam.put("lang", n);
			HoSo.congTanTinh(p[1], 100, "thu");
			long co = HoSo.tanTinh(p[1]);
			String loi = Ngam.dongDau(p[1], "1001,1000", Viec4.LANG);
			kiem("dong dau khi dung ngoai o: tu choi, khong tru TT", loi != null && HoSo.tanTinh(p[1]) == co && kia.nho.isEmpty(), loi);
			lenhMc(s, "execute in minecraft:the_nether run tp " + TEN[0] + " 0 " + Y + " 0");
		});
		VIEC.add(doi("sang Nether", 200, () -> p[0].level().dimension() == net.minecraft.world.level.Level.NETHER));
		lam(() -> {
			Dien.xoaHet();
			String loi = Dien.batDau(p[0], thuong);
			Dien.xoaHet();
			kiem("tu choi dien: Nether", loi != null && loi.contains("Thế Giới Thường"), loi);
			lenhMc(s, "execute in minecraft:overworld run tp " + TEN[0] + " " + (ax + 0.5) + " " + Y + " " + (az + 0.5));
		});
		VIEC.add(doi("ve Overworld", 200, () -> p[0].level().dimension() == net.minecraft.world.level.Level.OVERWORLD));
		VIEC.add(i -> i >= 20);

		// ---------- Mái và nước ----------
		lam(() -> {
			toi(p[0], ax, az);
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) dat1(w, khoiCu, p[0].blockPosition().offset(x, 3, z), Blocks.STONE.defaultBlockState());
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			soMoi(oA, datCau, 4, 3);
			Dien.xoaHet();
			String lang1 = Dien.batDau(p[0], thuong);
			Dien.xoaHet();
			String soi = Dien.batDau(p[0], bai(datCau, Cau.cauViec(seed, Viec4.SOI), ket));
			Dien.xoaHet();
			kiem("duoi mai: bai Lang bi tu choi, bai Soi duoc", lang1 != null && soi == null, lang1 + " | " + soi);
			traKhoi(w, khoiCu);
			BlockPos o = p[0].blockPosition();
			dat1(w, khoiCu, o.below(), Blocks.STONE.defaultBlockState());
			for (BlockPos q : new BlockPos[] {o.north(), o.south(), o.east(), o.west()}) dat1(w, khoiCu, q, Blocks.GLASS.defaultBlockState());
			dat1(w, khoiCu, o, Blocks.WATER.defaultBlockState());
		});
		VIEC.add(i -> i >= 40);
		lam(() -> {
			BlockPos o = p[0].blockPosition();
			boolean ngam = !w.getFluidState(o).isEmpty() && !w.canSeeSky(o);
			Dien.xoaHet();
			String loi = Dien.batDau(p[0], thuong);
			Dien.xoaHet();
			kiem("ngam nuoc: van dien duoc", ngam && loi == null, ngam + " " + loi);
			traKhoi(w, khoiCu);
		});
		VIEC.add(i -> i >= 5);
		lam(TuKiemHatDien::sangDon);
	}
}
