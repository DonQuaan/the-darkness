package dqdathat;

import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.SoVung;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import dqmaiam.DqMaiAm;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nền của Đất Biết Hát, chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-dathat-nen, kết quả ở log, dòng [Thu]. */
final class TuKiemHatNen {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "HatNenThu";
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

	private TuKiemHatNen() {}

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
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-dathat-nen")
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
		LOG.info("[Thu] {} dathat-nen: {} ({})", ok ? "DAT " : "HONG", ten, thay);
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

	private static Object tao(Class<?> lop, Object... ts) throws Exception {
		Constructor<?> c = lop.getDeclaredConstructors()[0];
		c.setAccessible(true);
		return c.newInstance(ts);
	}

	private static String hoSo(ServerPlayer p) throws Exception {
		Method cay = HoSo.class.getDeclaredMethod("cay", ServerPlayer.class);
		cay.setAccessible(true);
		return cay.invoke(null, p).toString();
	}

	/** Tên, cỡ, giờ sửa của mọi tệp dathat* trong world/quantri. */
	private static Map<String, String> tepHat(MinecraftServer s) throws IOException {
		Map<String, String> m = new TreeMap<>();
		Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri");
		if (!Files.isDirectory(goc)) return m;
		try (var ds = Files.newDirectoryStream(goc, "dathat*")) {
			for (Path p : ds) m.put(p.getFileName().toString(), Files.size(p) + " " + Files.getLastModifiedTime(p));
		}
		return m;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, List<SoVung.Vung>> soVung() throws Exception {
		return (Map<String, List<SoVung.Vung>>) truong(SoVung.class, "SO").get(null);
	}

	private static void hen(MinecraftServer s) {
		BlockPos sinh = s.overworld().getRespawnData().pos();
		BlockPos san = new BlockPos(sinh.getX() + 320, 200, sinh.getZ() - 320);
		java.util.function.Supplier<ServerPlayer> ai = () -> s.getPlayerList().getPlayerByName(TEN);
		UUID[] id = new UUID[1];
		Path[] tam = new Path[1];
		/** dathat, dathat.ngam, dathat.behai, maiam. */
		boolean[] cu = new boolean[4];
		boolean[] daDoc = new boolean[1];
		Path tepThat = SoHat.tep;
		SoHat.So soThat = SoHat.so;
		String daGhiThat = SoHat.daGhi;

		DON.add(buoc(() -> {
			SoHat.tep = tepThat;
			SoHat.so = soThat;
			SoHat.daGhi = daGhiThat;
			// nhịp sau tự mở lại nếu hệ đang bật
			DqDatHat.dangBat = false;
			CauHinh.doc(DqDatHat.tepCauHinh());
			ServerPlayer p = ai.get();
			if (p != null) {
				id[0] = p.getUUID();
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + TEN + " kill");
			}
			if (daDoc[0]) {
				CongTac.dat("dathat", true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				CongTac.dat("dathat.ngam", cu[1]);
				CongTac.dat("dathat.behai", cu[2]);
				CongTac.dat("dathat", cu[0]);
				CongTac.dat("maiam", cu[3]);
			}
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

		Map<String, String> tepTruoc = new LinkedHashMap<>();
		lam(() -> {
			cu[0] = CongTac.bat("dathat");
			cu[3] = CongTac.bat("maiam");
			CongTac.dat("dathat", true);
			cu[1] = CongTac.bat("dathat.ngam");
			cu[2] = CongTac.bat("dathat.behai");
			daDoc[0] = true;
			tam[0] = Files.createTempDirectory("dq-dathat");

			Method macDinh = CongTac.class.getDeclaredMethod("macDinh", String.class);
			macDinh.setAccessible(true);
			List<?> khoa = (List<?>) truong(CongTac.class, "KHOA").get(null);
			List<String> ba = List.of("dathat", "dathat.ngam", "dathat.behai");
			boolean tat = true;
			for (String k : ba) tat &= !(boolean) macDinh.invoke(null, k);
			kiem("ba khoa tat san", tat && khoa.containsAll(ba), tat);
			CongTac.dat("dathat.ngam", true);
			CongTac.dat("dathat.behai", true);
			boolean truoc = CongTac.bat("dathat.ngam") && CongTac.bat("dathat.behai");
			CongTac.dat("dathat", false);
			kiem("tat dathat thi ngam va behai tat theo", truoc && !CongTac.bat("dathat.ngam") && !CongTac.bat("dathat.behai"), truoc);

			// chưa mở sổ: nếu hệ tắt mà vẫn mở hay ghi thì sẽ lộ ở tệp thật
			SoHat.luu();
			SoHat.tep = null;
			SoHat.so = new SoHat.So();
			SoHat.daGhi = "";
			tepTruoc.putAll(tepHat(s));
			lenhMc(s, "player " + TEN + " spawn at " + (san.getX() + 0.5) + " " + (san.getY() + 1) + " " + (san.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in creative");
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> ai.get() != null));
		cho(40);
		lam(() -> {
			ServerPlayer p = ai.get();
			id[0] = p.getUUID();
			String h = hoSo(p);
			String chieu = "minecraft:overworld";
			double manh = 0;
			for (SoVung.Loai l : List.of(SoVung.Loai.TU, SoVung.Loai.SOI, SoVung.Loai.AM_DAT, SoVung.Loai.LANG)) manh = Math.max(manh, SoVung.manh(chieu, san.getX(), san.getZ(), l));
			Map<String, String> sau = tepHat(s);
			kiem("he tat 40 nhip: khong tep dathat, ho so khong co khoa dathat, SoVung.manh = 0",
				sau.equals(tepTruoc) && SoHat.tep == null && !DqDatHat.dangBat && !h.contains("dathat") && !soVung().containsKey("dathat") && manh == 0, sau.keySet() + " " + h + " " + manh);
		});

		lam(() -> cauHinh(tam[0]));

		SoHat.So[] mau = new SoHat.So[1];
		lam(() -> {
			SoHat.tep = tam[0].resolve("dathat.json");
			SoHat.so = new SoHat.So();
			SoHat.daGhi = "";
			mau[0] = SoHat.so;
			dienSo(mau[0]);
			SoHat.luu();
		});
		VIEC.add(doi("so ghi xong", 200, () -> Files.exists(tam[0].resolve("dathat.json"))));
		lam(() -> {
			SoHat.doc();
			SoHat.So d = SoHat.so;
			SoHat.O o = d.o.get("-3,-7");
			boolean khop = !d.ngung && d != mau[0] && SoHat.ghi(d).equals(SoHat.ghi(mau[0])) && o != null && o.diemNghe.getFirst()[0] == -1500
				&& o.ngam.get("lang").bai.ten.equals("Khúc Gió Đầm Lầy") && o.nho.get("tu").r == 16;
			kiem("so luu roi doc bang nhau (o toa do am, ten co dau, du truong)", khop, SoHat.ghi(d));

			// canhO trong sổ thắng cấu hình
			CauHinh.canhO = 256;
			int tuSo = SoHat.canhO();
			SoHat.so = new SoHat.So();
			int moi = SoHat.canhO();
			CauHinh.canhO = 512;
			kiem("canhO trong so thang cau hinh", tuSo == 512 && moi == 256, tuSo + " " + moi);

			Files.writeString(SoHat.tep, "{hong");
			SoHat.doc();
			boolean coHong = Files.exists(tam[0].resolve("dathat.json.hong"));
			boolean ngung = SoHat.so.ngung;
			SoHat.so.giay = 9;
			SoHat.luu();
			kiem("so hong: co .hong, ngung", coHong && ngung, coHong + " " + ngung);
		});
		cho(20);
		lam(() -> kiem("so hong: khong ghi de", !Files.exists(tam[0].resolve("dathat.json")), "dathat.json"));
		lam(() -> mucLa(tam[0]));
		cho(20);
		lam(() -> {
			SoHat.tep = tam[0].resolve("ghi.json");
			SoHat.so = new SoHat.So();
			SoHat.so.giay = 5;
			SoHat.daGhi = "";
			SoHat.luu();
		});
		cho(20);
		// giả lần ghi hỏng: tệp không có trên đĩa mà RAM tưởng đã ghi
		lam(() -> {
			Files.delete(SoHat.tep);
			SoHat.luu();
		});
		cho(20);
		lam(() -> kiem("ghi hong thi lan luu sau ghi lai du noi dung khong doi", Files.exists(SoHat.tep), SoHat.tep.getFileName()));
		lam(() -> {
			SoHat.tep = tam[0].resolve("hai.json");
			for (String noi : new String[] {"{hong1", "{hong2"}) {
				Files.writeString(SoHat.tep, noi);
				SoHat.doc();
			}
			List<String> giu = new ArrayList<>();
			try (var tep = Files.newDirectoryStream(tam[0], "hai.json.hong*")) {
				for (Path f : tep) giu.add(Files.readString(f));
			}
			kiem("so hong lan hai: giu ca hai ban", giu.size() == 2 && giu.contains("{hong1") && giu.contains("{hong2"), giu);
		});

		lam(() -> hoDat(s));
		lam(TuKiemHatNen::chu);
		lam(() -> napTuDat(ai.get()));
		lam(() -> vung(san));
		lam(TuKiemHatNen::sangDon);
	}

	private static void cauHinh(Path tam) throws Exception {
		Path tep = tam.resolve("dq-dathat.json");
		CauHinh.canhO = 1;
		CauHinh.doc(tep);
		boolean thieu = CauHinh.canhO == 512 && CauHinh.lechYen == 1.5 && CauHinh.phiDau == 40 && CauHinh.banKinhBac[3] == 64;
		kiem("thieu tep cau hinh ra mac dinh", thieu, CauHinh.canhO);
		Files.writeString(tep, "{\"canhO\":\"x\",\"ngheGiay\":-1,\"bacCau\":[1],\"phiDau\":7}");
		CauHinh.doc(tep);
		kiem("khoa hong ra mac dinh, khoa dung duoc nhan", CauHinh.canhO == 512 && CauHinh.ngheGiay == 12 && CauHinh.bacCau.length == 4 && CauHinh.phiDau == 7,
			CauHinh.canhO + " " + CauHinh.ngheGiay + " " + CauHinh.phiDau);
		CauHinh.doc(tam.resolve("khong-co.json"));
	}

	private static SoHat.Bai bai(String ten) {
		SoHat.Bai b = new SoHat.Bai();
		b.ten = ten;
		b.cau.add(new int[] {3, 4, 5, 4, 3});
		b.cau.add(new int[] {3});
		return b;
	}

	private static void dienSo(SoHat.So so) {
		UUID u = new UUID(1, 2);
		so.giay = 77;
		SoHat.O o = new SoHat.O();
		o.ho = "damlay";
		o.cau = new int[] {3, 4, 4, 5, 4};
		o.soNot = 5;
		o.diemNghe.add(new int[] {-1500, -3400});
		SoHat.Ngam1 n = new SoHat.Ngam1();
		n.dem.add("rung");
		n.soBai = 1;
		n.x = -1490;
		n.z = -3410;
		n.bai = bai("Khúc Gió Đầm Lầy");
		n.cong.add(u);
		o.ngam.put("lang", n);
		SoHat.Nho nho = new SoHat.Nho();
		nho.x = -1480;
		nho.z = -3420;
		nho.r = 16;
		nho.bai = bai("Ngân Mãi");
		nho.chu = u;
		nho.cong.add(u);
		o.nho.put("tu", nho);
		so.o.put("-3,-7", o);
		so.viec.put("lang", 4);
		so.dem.add("rung");
		so.bai.put(u, new ArrayList<>(List.of(bai("Bài Một"))));
		so.congCau.put(u, new java.util.LinkedHashSet<>(List.of("-3,-7")));
		so.congViec.put(u, new java.util.LinkedHashSet<>(List.of("lang")));
		so.cam.add(u);
		so.ten.put(u, "Người Thử");
	}

	/** Sổ đúng cú pháp nhưng có giá trị lạ: bỏ đúng mục lạ, giữ phần còn lại, cất bản gốc. */
	private static void mucLa(Path tam) throws Exception {
		SoHat.So sach = new SoHat.So();
		dienSo(sach);
		var g = JsonParser.parseString(SoHat.ghi(sach)).getAsJsonObject();
		var os = g.getAsJsonObject("o");
		var o = os.getAsJsonObject("-3,-7");
		var hoLa = o.deepCopy();
		hoLa.addProperty("ho", "sao");
		os.add("1,1", hoLa);
		var notLa = o.deepCopy();
		notLa.addProperty("soNot", 9);
		os.add("2,2", notLa);
		o.getAsJsonObject("nho").add("bay", o.getAsJsonObject("nho").get("tu").deepCopy());
		o.getAsJsonObject("ngam").add("bay", o.getAsJsonObject("ngam").get("lang").deepCopy());
		g.getAsJsonObject("viec").addProperty("bay", 1);
		g.getAsJsonArray("dem").add("sao");
		var ds = g.getAsJsonObject("bai").entrySet().iterator().next().getValue().getAsJsonArray();
		ds.add(JsonParser.parseString("{\"ten\":\"La\",\"cau\":[[99]]}"));
		os.add("abc", o.deepCopy());
		String la = new UUID(3, 4).toString();
		for (String bang : new String[] {"congCau", "congViec", "ten"}) g.getAsJsonObject(bang).add(la, com.google.gson.JsonNull.INSTANCE);
		SoHat.tep = tam.resolve("la.json");
		Files.writeString(SoHat.tep, g.toString());
		SoHat.doc();
		SoHat.So d = SoHat.so;
		SoHat.O con = d.o.get("-3,-7");
		boolean cat;
		try (var tep = Files.newDirectoryStream(tam, "la.json.loc-*")) {
			cat = tep.iterator().hasNext();
		}
		kiem("so co muc la: bo dung muc do, khong ngung, cat ban goc", !d.ngung && d.bo == 11 && cat && d.o.keySet().equals(java.util.Set.of("-3,-7"))
			&& con.nho.keySet().equals(java.util.Set.of("tu")) && con.ngam.keySet().equals(java.util.Set.of("lang")) && d.viec.keySet().equals(java.util.Set.of("lang"))
			&& d.dem.equals(java.util.Set.of("rung")) && d.bai.values().iterator().next().size() == 1, d.bo + " " + cat + " " + SoHat.ghi(d));
		kiem("khoa o khong phai so,so thi bo", !d.o.containsKey("abc") && d.o.containsKey("-3,-7"), d.o.keySet());
		UUID ai = new UUID(3, 4);
		kiem("congCau, congViec co gia tri null thi bo", !d.congCau.containsKey(ai) && !d.congViec.containsKey(ai) && d.congCau.containsKey(new UUID(1, 2)), d.congCau.keySet());
		kiem("ten null thi bo", !d.ten.containsKey(ai) && d.ten.containsKey(new UUID(1, 2)), d.ten.keySet());
	}

	private static void hoDat(MinecraftServer s) {
		var bang = s.registryAccess().lookupOrThrow(Registries.BIOME);
		Map<ResourceKey<Biome>, HoDat> mong = new LinkedHashMap<>();
		mong.put(Biomes.PLAINS, HoDat.DONGCO);
		mong.put(Biomes.SWAMP, HoDat.DAMLAY);
		mong.put(Biomes.OCEAN, HoDat.NUOC);
		mong.put(Biomes.SNOWY_PLAINS, HoDat.TUYET);
		mong.put(Biomes.DESERT, HoDat.KHONONG);
		mong.put(Biomes.FOREST, HoDat.RUNG);
		List<String> sai = new ArrayList<>();
		mong.forEach((k, h) -> {
			HoDat ra = HoDat.cua(bang.getOrThrow(k));
			if (ra != h) sai.add(k.identifier() + " -> " + ra);
		});
		kiem("HoDat.cua: sau quan xa mau dung ho", sai.isEmpty(), sai);
		Map<HoDat, Integer> dem = new LinkedHashMap<>();
		bang.listElements().forEach(b -> dem.merge(HoDat.cua(b), 1, Integer::sum));
		long tong = bang.listElements().count();
		kiem("HoDat.cua: moi quan xa trong registry ra mot ho", dem.values().stream().mapToInt(Integer::intValue).sum() == tong && tong > 0, tong + " quan xa: " + dem);
	}

	private static void chu() throws Exception {
		List<String> thieu = new ArrayList<>();
		for (HoDat h : HoDat.values()) if (Chu.ho(h).isBlank() || Chu.ho(h).equals(h.ma)) thieu.add(h.ma);
		for (Viec4 v : Viec4.values()) {
			Chu.ViecChu c = Chu.viec(v);
			if (c.ten().isBlank() || c.ten().equals(v.ma) || c.goiY().isBlank() || c.tacDung().isBlank()) thieu.add(v.ma);
		}
		for (String k : Chu.VI) if (Chu.vi(k).isBlank() || Chu.vi(k).equals(k)) thieu.add(k);
		for (String k : NguPhap.LOI) if (Chu.loiBai(k).isBlank() || Chu.loiBai(k).equals(k)) thieu.add(k);
		for (String k : Chu.HIEU_UNG) if (Chu.hieuUng(k).isBlank() || Chu.hieuUng(k).equals(k)) thieu.add(k);
		Field tep = truong(Chu.class, "tep");
		Object that = tep.get(null);
		try {
			tep.set(null, tao(Class.forName("dqdathat.Chu$Tep"), Map.of(), Map.of(), Map.of(), Map.of(), null));
			String ra = Chu.hieuUng("than") + " " + Chu.vi("mai") + " " + Chu.ho(HoDat.NUOC) + " " + Chu.viec(Viec4.SOI).ten();
			kiem("chu.json thieu khoa hay thieu ca muc: hien khoa, khong nem", ra.equals("than mai nuoc soi"), ra);
		} finally {
			tep.set(null, that);
		}
		kiem("chu.json du 7 ho, 4 viec, moi khoa loi", thieu.isEmpty() && HoDat.values().length == 7 && Viec4.values().length == 4, thieu);
		try (var vao = Chu.class.getResourceAsStream("/dathat/chu.json")) {
			String t = new String(vao.readAllBytes(), StandardCharsets.UTF_8);
			JsonParser.parseString(t);
			kiem("chu.json NFC, khong dau doan", Normalizer.isNormalized(t, Normalizer.Form.NFC) && t.indexOf('§') < 0, t.length());
		}
	}

	/** Tráo sổ Mái Ấm và trả lại ngay trong một bước, nên sổ tạm không bao giờ được ghi ra đĩa. */
	@SuppressWarnings("unchecked")
	private static void napTuDat(ServerPlayer p) throws Exception {
		Class<?> soNha = Class.forName("dqmaiam.SoNha");
		Class<?> hoiAm = Class.forName("dqmaiam.HoiAm");
		Field so = truong(soNha, "so");
		Object that = so.get(null);
		Map<UUID, Object> nguoi = (Map<UUID, Object>) truong(hoiAm, "NGUOI").get(null);
		Object ttCu = nguoi.remove(p.getUUID());
		try {
			Object thu = tao(Class.forName("dqmaiam.SoNha$So"));
			so.set(null, thu);
			CongTac.dat("maiam", false);
			boolean tat = DqMaiAm.napTuDat(p, 1);
			kiem("napTuDat: maiam tat thi false", !tat, tat);
			CongTac.dat("maiam", true);
			boolean khongNha = DqMaiAm.napTuDat(p, 1);
			String h = hoSo(p);
			kiem("napTuDat: chua co nha thi false, khong tao khoa maiam", !khongNha && !h.contains("maiam"), h);

			Object lo = tao(Class.forName("dqmaiam.SoNha$Lo"));
			truong(lo.getClass(), "id").set(lo, 1);
			((Map<Integer, Object>) truong(thu.getClass(), "lo").get(thu)).put(1, lo);
			((Map<UUID, Object>) truong(thu.getClass(), "o").get(thu)).put(p.getUUID(), tao(Class.forName("dqmaiam.SoNha$O"), 1, TEN, 0L));
			HoSo.ghiSo(p, "maiam.bac", 5);
			Method bang = Class.forName("dqmaiam.NangLo").getDeclaredMethod("bang", int.class);
			bang.setAccessible(true);
			Object bac1 = bang.invoke(null, 1), bac5 = bang.invoke(null, 5);
			Method nap = bac1.getClass().getDeclaredMethod("nap"), tran = bac1.getClass().getDeclaredMethod("tran");
			nap.setAccessible(true);
			tran.setAccessible(true);
			int moiGiay = (int) nap.invoke(bac1), toiDa = (int) tran.invoke(bac5) * 60;

			HoSo.ghiThuc(p, "maiam.hoi", 0);
			boolean duoc = DqMaiAm.napTuDat(p, 2);
			double co = HoSo.docThuc(p, "maiam.hoi");
			kiem("napTuDat: co nha thi tang dung muc bac 1", duoc && co == Math.min(toiDa, 2.0 * moiGiay), duoc + " " + co + " " + moiGiay);
			HoSo.ghiThuc(p, "maiam.hoi", toiDa - 0.5);
			boolean sat = DqMaiAm.napTuDat(p, 100);
			double sau = HoSo.docThuc(p, "maiam.hoi");
			boolean day = DqMaiAm.napTuDat(p, 1);
			kiem("napTuDat: khong qua tran cua nguoi do, day roi thi false", sat && sau == toiDa && !day, sau + " " + toiDa + " " + day);

			Method cua = hoiAm.getDeclaredMethod("cua", UUID.class);
			cua.setAccessible(true);
			Object tt = cua.invoke(null, p.getUUID());
			truong(tt.getClass(), "lo").set(tt, lo);
			HoSo.ghiThuc(p, "maiam.hoi", 0);
			boolean nghi = DqMaiAm.napTuDat(p, 1);
			kiem("napTuDat: dang nghi o lo thi false", !nghi && HoSo.docThuc(p, "maiam.hoi") == 0, nghi);
		} finally {
			so.set(null, that);
			nguoi.remove(p.getUUID());
			if (ttCu != null) nguoi.put(p.getUUID(), ttCu);
		}
	}

	private static void vung(BlockPos san) throws Exception {
		List<SoVung.Vung> datCu = soVung().get("dathat"), suCu = soVung().get("cosu");
		try {
			List<SoVung.Vung> ds = List.of(new SoVung.Vung("minecraft:overworld", san.getX(), san.getZ(), 16, Map.of(SoVung.Loai.LANG, 1.0)));
			SoVung.khai("dathat", ds);
			SoVung.khai("cosu", ds);
			double hai = SoVung.manh("minecraft:overworld", san.getX(), san.getZ(), SoVung.Loai.LANG);
			SoVung.khai("dathat", List.of());
			double con = SoVung.manh("minecraft:overworld", san.getX(), san.getZ(), SoVung.Loai.LANG);
			kiem("SoVung: dathat va cosu cung LANG manh = 1; rut dathat thi cosu con", hai == 1 && con == 1 && soVung().containsKey("cosu") && !soVung().containsKey("dathat"), hai + " " + con);
		} finally {
			SoVung.khai("dathat", datCu == null ? List.of() : datCu);
			SoVung.khai("cosu", suCu == null ? List.of() : suCu);
		}
	}
}
