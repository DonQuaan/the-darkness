package dqduan;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.SoDo;
import dqchung.TreoMay;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/** Sổ Bảng Dự Án (world/quantri/duan.json), số mục tiêu từng chương, mở thưởng và sang chương. Chỉ chạy trên luồng game. */
final class So {
	static final String[] LOAI = {"da", "go", "cat", "nen"};
	static final String[] TEN_LOAI = {"Đá", "Gỗ", "Cát, kính", "Đồ nén"};
	static final long NGAY_MS = 86_400_000L;
	private static final Gson GSON = new Gson();

	static final class Xay {
		int id;
		String ten = "";
		String chieu = "";
		/** {x1, y1, z1, x2, y2, z2}. */
		int[] hop = new int[6];
		String chu = "";
		List<String> ghe = new ArrayList<>();
		boolean xong;
	}

	static final class ChienTich {
		String loai = "";
		String ma = "";
		long luc;
		List<String> ai = new ArrayList<>();
	}

	/** Công trình đã ở gần ai đó (chunk đã sinh) mà chưa được tính. */
	static final class Thay {
		String c = "";
		int x, y, z;
	}

	static final class Diem {
		String chieu = "";
		int x, y, z;
		/** Loại khối lúc đặt: khối đổi thì chỗ đó thôi làm thùng hay bảng. */
		String khoi = "";
	}

	static final class DiaDiem {
		@Nullable Diem bang, thung, chuong;
	}

	static final class Tin {
		long luc;
		String chu = "";
	}

	static final class DuLieu {
		/** 1 tới 3, từ 4 trở đi là Kỳ Quan. */
		int chuong = 1;
		boolean kyQuan;
		int n = 5;
		/** Số N chủ server đặt tay (/duan n) đang đợi chương kế; 0 = tự tính lúc mở chương. */
		int nDat;
		long moLuc;
		boolean nuaGop;
		Map<String, Integer> gop = new LinkedHashMap<>();
		Map<String, Integer> gopNguoi = new LinkedHashMap<>();
		List<String> tim = new ArrayList<>();
		Map<String, Integer> timNguoi = new LinkedHashMap<>();
		Set<String> timSuotDoi = new LinkedHashSet<>();
		Set<String> timCho = new LinkedHashSet<>();
		List<ChienTich> chienTich = new ArrayList<>();
		/** Số công trình khánh thành xong trong chương này. */
		int xayDem;
		List<Xay> xay = new ArrayList<>();
		Set<String> mo = new LinkedHashSet<>();
		DiaDiem diaDiem = new DiaDiem();
		int vungNha;
		String tenKyQuan = "";
		List<String> kyQuanXong = new ArrayList<>();
		Map<String, String> ten = new LinkedHashMap<>();
		/** Boss nhóm đã hạ (ngoài raid): chỉ lần đầu mới thành chiến tích. */
		Set<String> bossNhom = new LinkedHashSet<>();
		/** Boss -> ai đã từng hạ. */
		Map<String, Set<String>> daHa = new LinkedHashMap<>();
		Map<String, Thay> thay = new LinkedHashMap<>();
		/** Người -> ngày thật (epoch) -> số phút chơi, giữ 8 ngày. */
		Map<String, Map<String, Integer>> phut = new LinkedHashMap<>();
		Map<String, String> coGiMoi = new LinkedHashMap<>();
		Map<String, Long> thayLan = new LinkedHashMap<>();
		/** Ngày thật (epoch) -> "người|người" -> số phút chơi gần nhau, giữ 4 tuần (sổ đo). */
		Map<String, Map<String, Integer>> gan = new LinkedHashMap<>();
		List<Tin> nhatKy = new ArrayList<>();
		/** Đã bắn pháo hoa giao thừa 2027: server khởi động lại trong 5 phút đầu năm cũng không bắn lần hai. */
		boolean daBanPhao;
	}

	static DuLieu d = new DuLieu();
	/** Đồ vừa góp mà túi người góp chưa được ghi đĩa: chưa đưa vào tệp (xem DqDuan, BEFORE_SAVE). */
	private static final Map<UUID, int[]> CHO = new HashMap<>();
	/** Có thay đổi chưa ghi. */
	static boolean doi;
	private static @Nullable Path tep;
	private static @Nullable ExecutorService dia;
	private static long phutTruoc;

	private So() {}

	// ---------- Tệp ----------
	static void mo(MinecraftServer s) {
		Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri");
		tep = goc.resolve("duan.json");
		dia = Executors.newSingleThreadExecutor(r -> {
			Thread t = new Thread(r, "dqduan-dia");
			t.setDaemon(true);
			return t;
		});
		CHO.clear();
		phutTruoc = Util.getMillis();
		boolean moi = !doc();
		if (moi) {
			d = new DuLieu();
			d.moLuc = System.currentTimeMillis();
			d.nuaGop = true; // lúc mở Bảng chưa có máy farm nào: chương 1 góp một nửa, chốt tới hết chương
		}
		docBossCu(goc, moi);
		luu();
	}

	/** false nếu chưa có sổ (hoặc hỏng: giữ bản hỏng ở .hong rồi lập sổ mới). */
	static boolean doc() {
		if (tep == null || !Files.exists(tep)) return false;
		try {
			DuLieu x = GSON.fromJson(Files.readString(tep), DuLieu.class);
			if (x == null) throw new IOException("tep rong");
			d = x;
			return true;
		} catch (Exception e) {
			DqDuan.LOG.error("[So] {} hong, giu ban hong o .hong va lap so moi", tep, e);
			try {
				Files.copy(tep, tep.resolveSibling("duan.json.hong"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
				// không chép được thì lỗi gốc đã ghi ở trên
			}
			return false;
		}
	}

	/** Boss đã hạ trước bản này: lấy từ sổ tim của mod quản trị và sổ của dqboss. Đọc một lần lúc mở thế giới. */
	private static void docBossCu(Path goc, boolean moi) {
		try {
			Path f = goc.resolve("timboss.json"); // người -> [boss]
			if (Files.exists(f)) for (var e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().entrySet())
				for (var m : e.getValue().getAsJsonArray()) ghiDaHa(m.getAsString(), e.getKey(), moi);
			f = goc.resolve("dqboss.json");
			if (Files.exists(f)) {
				var o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
				if (o.has("daHa")) for (var e : o.getAsJsonObject("daHa").entrySet()) // boss -> [người]
					for (var u : e.getValue().getAsJsonArray()) ghiDaHa(e.getKey(), u.getAsString(), moi);
			}
		} catch (Exception e) {
			DqDuan.LOG.warn("[So] khong doc duoc so boss cu: {}", e.toString());
		}
	}

	private static void ghiDaHa(String boss, String nguoi, boolean vaoNhom) {
		d.daHa.computeIfAbsent(boss, k -> new LinkedHashSet<>()).add(nguoi);
		if (vaoNhom) d.bossNhom.add(boss);
	}

	/** Chữ sẽ ghi xuống đĩa: số góp trừ phần còn chờ. */
	static String chuGhi() {
		Map<String, Integer> gop = d.gop, nguoi = d.gopNguoi;
		d.gop = new LinkedHashMap<>(gop);
		d.gopNguoi = new LinkedHashMap<>(nguoi);
		CHO.forEach((u, v) -> {
			int tong = 0;
			for (int i = 0; i < LOAI.length; i++) {
				int x = v[i];
				tong += x;
				d.gop.computeIfPresent(LOAI[i], (k, c) -> Math.max(0, c - x));
			}
			int t = tong;
			d.gopNguoi.computeIfPresent(u.toString(), (k, c) -> Math.max(0, c - t));
		});
		String ra = GSON.toJson(d);
		d.gop = gop;
		d.gopNguoi = nguoi;
		return ra;
	}

	/** Ghi trên luồng đĩa: tệp tạm rồi đổi tên, sập giữa chừng vẫn còn bản cũ. */
	static void luu() {
		if (tep == null || dia == null) return;
		doi = false;
		Path f = tep;
		String chu = chuGhi();
		dia.execute(() -> ghiAnToan(f, chu));
	}

	static void ghiAnToan(Path f, String chu) {
		try {
			Files.createDirectories(f.getParent());
			Path tam = f.resolveSibling(f.getFileName() + ".tmp");
			Files.writeString(tam, chu);
			Files.move(tam, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			DqDuan.LOG.error("[So] khong ghi duoc {}", f, e);
		}
	}

	/** Ghi một tệp khác trong world/quantri bằng cùng luồng đĩa; sau() chạy trên luồng đĩa khi đã ghi xong. */
	static void ghiCanh(String ten, String chu, Runnable sau) {
		if (tep == null || dia == null) return;
		Path f = tep.resolveSibling(ten);
		hen(() -> {
			ghiAnToan(f, chu);
			sau.run();
		});
	}

	static void hen(Runnable r) {
		if (dia != null) dia.execute(r);
	}

	/** Đợi mọi lần ghi đã hẹn xong. */
	static void ghiXong() {
		if (dia == null) return;
		try {
			dia.submit(() -> {}).get(10, TimeUnit.SECONDS);
		} catch (Exception e) {
			DqDuan.LOG.error("[So] ghi chua xong", e);
		}
	}

	static @Nullable Path tep() {
		return tep;
	}

	/** Túi người này sắp được ghi đĩa: đưa phần góp còn chờ vào sổ. */
	static void chot(UUID u) {
		if (CHO.remove(u) != null) luu();
	}

	static void chotHet() {
		CHO.clear();
		luu();
	}

	static void dong() {
		if (dia == null) return;
		ghiXong();
		dia.shutdown();
		dia = null;
		tep = null;
	}

	/** Ghi phần góp của một người; chờ tới khi túi người đó được lưu. */
	static void gop(UUID u, int loai, int so) {
		d.gop.merge(LOAI[loai], so, Integer::sum);
		d.gopNguoi.merge(u.toString(), so, Integer::sum);
		CHO.computeIfAbsent(u, k -> new int[LOAI.length])[loai] += so;
		doi = true;
	}

	// ---------- Số của chương ----------
	/** 0..3: chương 1, 2, 3, Kỳ Quan (mức chương 3). */
	private static int bac() {
		return Math.clamp(d.chuong, 1, 4) - 1;
	}

	static int mucGop() {
		int m = 1728 * d.n;
		return d.nuaGop && d.chuong == 1 ? m / 2 : m;
	}

	static int mucTim() {
		return new int[] {4, 6, 8, 8}[bac()] + d.n;
	}

	static int mucChienTich() {
		return new int[] {2, 4, 6, 6}[bac()];
	}

	static int mucXay() {
		return new int[] {1, 2, 3, 3}[bac()];
	}

	static int daGop() {
		int t = 0;
		for (String l : LOAI) t += d.gop.getOrDefault(l, 0);
		return t;
	}

	/** Bốn thanh: {đã có, mục tiêu}, theo thứ tự Góp, Tìm, Chiến tích, Xây. */
	static int[][] thanh() {
		return new int[][] {{daGop(), mucGop()}, {d.tim.size(), mucTim()}, {d.chienTich.size(), mucChienTich()}, {d.xayDem, mucXay()}};
	}

	/** Trong 7 ngày thật đầu của chương, nhóm từ 3 người: một người lấp tối đa nửa thanh Góp và nửa thanh Tìm. */
	static boolean coTran() {
		return d.n >= 3 && System.currentTimeMillis() - d.moLuc < 7 * NGAY_MS;
	}

	static String tenChuong() {
		return d.chuong <= 3 ? "Chương " + d.chuong : "Kỳ Quan «" + tenKyQuan() + "»";
	}

	static String tenKyQuan() {
		return d.tenKyQuan.isBlank() ? "số " + (d.kyQuanXong.size() + 1) : d.tenKyQuan;
	}

	static String thuong(int chuong) {
		return switch (Math.clamp(chuong, 1, 4)) {
			case 1 -> "được bay trong căn cứ";
			case 2 -> "thêm một vùng nhà được bảo vệ";
			case 3 -> "được bay ở vùng nhà mới";
			default -> "tên Kỳ Quan lên bản đồ";
		};
	}

	/** Số người chơi từ 30 phút trong 7 ngày thật. */
	static int soNguoiHoatDong() {
		long nay = System.currentTimeMillis() / NGAY_MS;
		return (int) d.phut.values().stream().filter(m -> m.entrySet().stream().filter(e -> nay - Long.parseLong(e.getKey()) < 7).mapToInt(Map.Entry::getValue).sum() >= 30).count();
	}

	/** N tự tính lúc mở chương; chương 1 đặt sẵn 5. */
	static int nTuTinh() {
		return d.chuong == 1 ? 5 : Math.clamp(soNguoiHoatDong(), 2, 10);
	}

	/** Cả ba thanh đầy thì mở thưởng và sang chương ngay; thanh chưa đầy mang nguyên phần dở sang. */
	static void kiemDay() {
		for (int lan = 0; lan < 4; lan++) { // phần mang sang có thể đã đủ cho chương mới nhỏ hơn
			int[][] t = thanh();
			boolean[] day = new boolean[4];
			int so = 0;
			for (int i = 0; i < 4; i++) if (day[i] = t[i][0] >= t[i][1]) so++;
			if (so < 3) return;
			// phần góp còn chờ vẫn nằm trong túi trên đĩa: lưu người chơi trước rồi mới ghi sang chương,
			// không thì sập lúc này là đồ vừa được tính vừa quay lại túi
			if (!CHO.isEmpty()) {
				if (DqDuan.may != null) DqDuan.may.getPlayerList().saveAll();
				CHO.clear();
			}
			int xong = d.chuong;
			String ten = tenChuong(); // đọc trước khi đổi sổ
			switch (Math.min(xong, 4)) {
				case 1 -> d.mo.add("bay.cancu");
				case 2 -> d.mo.add("vungnha");
				case 3 -> d.mo.add("bay.vungnha");
				default -> {
					d.kyQuanXong.add(tenKyQuan());
					d.tenKyQuan = "";
				}
			}
			if (day[0]) d.gop.clear();
			if (day[1]) d.tim.clear();
			if (day[2]) d.chienTich.clear();
			if (day[3]) d.xayDem -= mucXay(); // công trình khánh thành dư tính sang chương sau
			d.gopNguoi.clear(); // trần mỗi người tính theo từng chương
			d.timNguoi.clear();
			d.chuong++;
			d.kyQuan = d.chuong > 3;
			d.moLuc = System.currentTimeMillis();
			d.n = d.nDat > 0 ? d.nDat : nTuTinh();
			d.nDat = 0; // số đặt tay chỉ dùng cho một chương
			ghiNhatKy("Xong " + ten + ": " + thuong(xong) + ".");
			DqDuan.noi("★ BẢNG DỰ ÁN ĐẦY! Xong " + ten + ", cả nhóm " + thuong(xong) + ". Mở tiếp " + tenChuong() + ".", ChatFormatting.GOLD);
			if (xong == 2) DqDuan.noi("Chọn một công trình đã khánh thành làm vùng nhà mới, rồi nhờ chủ server đặt.", ChatFormatting.YELLOW);
			if (xong == 3) DqDuan.noi("Kỳ Quan: đặt tên bằng cách gõ /dq tenkyquan <tên>.", ChatFormatting.YELLOW);
			SoDo.ghi("xongChuong", null, Map.of("xong", xong));
			luu();
		}
	}

	static void ghiNhatKy(String chu) {
		Tin t = new Tin();
		t.luc = System.currentTimeMillis();
		t.chu = chu;
		d.nhatKy.add(t);
		while (d.nhatKy.size() > 30) d.nhatKy.removeFirst();
		doi = true;
	}

	static String ten(String uuid) {
		return d.ten.getOrDefault(uuid, "Một bạn");
	}

	static ResourceKey<Level> chieu(String id) {
		return ResourceKey.create(Registries.DIMENSION, Identifier.parse(id));
	}

	static String chieu(Level w) {
		return w.dimension().identifier().toString();
	}

	// ---------- Mỗi phút ----------
	static void tick(MinecraftServer s) {
		if (doi && s.getTickCount() % 20 == 0) luu();
		if (Util.getMillis() - phutTruoc < 60_000) return;
		phutTruoc = Util.getMillis();
		if (CongTac.bat("g2")) Gop.quenNhac();
		demPhut(s.getPlayerList().getPlayers());
	}

	/** Một phút chơi (không treo máy) cho mỗi người đang online. */
	static void demPhut(List<ServerPlayer> ds) {
		long nay = System.currentTimeMillis() / NGAY_MS;
		for (ServerPlayer p : ds) {
			String u = p.getUUID().toString();
			d.ten.put(u, p.getGameProfile().name());
			d.thayLan.put(u, System.currentTimeMillis());
			if (!TreoMay.dangTreo(p)) d.phut.computeIfAbsent(u, k -> new LinkedHashMap<>()).merge(Long.toString(nay), 1, Integer::sum);
			doi = true;
		}
		d.phut.values().forEach(m -> m.keySet().removeIf(k -> nay - Long.parseLong(k) > 8));
		d.phut.values().removeIf(Map::isEmpty);
		SoLieu.phut(ds, nay);
	}
}
