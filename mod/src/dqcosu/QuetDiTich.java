package dqcosu;

import dqchung.SuatTai;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.ToLongFunction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkScanAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tìm công trình đang có thật trên đĩa của Overworld: quét tệp vùng ở luồng riêng (chỉ đọc, không nạp, không sinh chunk),
 * và nhận thêm từ chunk mới nạp. Kho chỉ sửa trên luồng server.
 */
final class QuetDiTich {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final Pattern TEN_VUNG = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");
	private static final int DAY_MOI_VUNG = 8;
	/** Vùng đọc lỗi quá ngần này lần thì thôi thử cho tới khi server dừng. */
	private static final int THU_TOI_DA = 3;

	/** {status, structures:{starts}}; null = không có chunk. */
	interface Nguon {
		@Nullable CompoundTag doc(int cx, int cz) throws Exception;
	}

	record Thay(String ct, int cx, int cz, int[] hop) {}

	record BangDem(int vung, int vungXong, int chunkDu, int chunkDo, Map<String, Integer> theoLoai, Map<String, Integer> theoHo, int dungDuoc, boolean xong) {}

	record Ct(String ten, int cap, String ho) {}

	/** Nhường nhịp giữa hai chunk. */
	interface Nghi {
		void cho() throws InterruptedException;
	}

	static final class Kho {
		/** "x,z" của các tệp vùng đã đọc xong. */
		final Set<String> vungXong = new LinkedHashSet<>();
		/** id di tích -> công trình thấy được. */
		final Map<String, Thay> ds = new LinkedHashMap<>();
		/** "x,z" vùng -> 1.024 bit chunk đủ. */
		final Map<String, long[]> du = new ConcurrentHashMap<>();
		/** "x,z" vùng -> giờ sửa (mili giây) của tệp lúc quét; không có = 0. */
		final Map<String, Long> moc = new LinkedHashMap<>();
		/** "x,z" vùng -> số chunk dở; dang là tổng. */
		final Map<String, Integer> dangVung = new LinkedHashMap<>();
		/** Vùng vừa đọc lỗi: không được coi là xong. */
		final Set<String> vungLoi = new LinkedHashSet<>();
		/** Kho đã đổi so với lần ghi sổ di tích gần nhất. */
		boolean doi;
		/** Tăng mỗi lần ds hay du đổi, để dungDuoc biết bộ đệm đã cũ. */
		long phienBan;
		/** Số chunk dở, số vùng phải đọc, số chunk đọc lỗi. */
		int dang, vung, loi;
		boolean xong;
		/** Luồng quét chết giữa chừng. */
		boolean vo;
	}

	/** Bảng công trình dùng chung với trang bản đồ. */
	static final Map<String, Ct> BANG = docBang();

	static Kho kho = new Kho();
	/** Điểm sinh, đặt trên luồng server trước khi hỏi dungDuoc. */
	static BlockPos sinh = BlockPos.ZERO;
	/** Lượt quét hiện tại chỉ để đếm (không dừng khi hệ tắt). */
	static boolean chiDem;
	/** Hệ vừa được bật: lượt quét tới đọc lại vùng có tệp đã đổi. */
	static boolean soatLai;
	/** "x,z" vùng -> số lượt đọc lỗi trong phiên này. */
	private static final Map<String, Integer> LAN_LOI = new HashMap<>();
	/** Tên luồng của lượt quét gần nhất, cho bài thử. */
	static volatile String tenLuong = "";
	private static @Nullable Thread luong;
	/** Kết quả luồng quét đã đọc mà luồng server chưa nhận. */
	private static @Nullable Kho cho;

	/** Mọi thứ quyết định kết quả dungDuoc. BANG không tính: chỉ nạp một lần. */
	private record Khoa(Kho kho, long phienBan, int so, BlockPos sinh, int capToiDa, int banKinh, int cach, List<String> ho, List<String> loaiTru) {}

	/** Kết quả dungDuoc gần nhất; chỉ đọc, ghi trên luồng server (mọi nơi gọi đều ở đó). */
	private static @Nullable Khoa khoaNho;
	private static List<Thay> nho = List.of();
	/** Số lần đã tính lại thật; bài thử chỉ đọc. */
	static int demTinhLoc;

	private QuetDiTich() {}

	private static Map<String, Ct> docBang() {
		try (var in = QuetDiTich.class.getResourceAsStream("/congtrinh.json")) {
			Map<String, Ct> m = new LinkedHashMap<>();
			for (var e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("ct").entrySet()) {
				var o = e.getValue().getAsJsonObject();
				m.put(e.getKey(), new Ct(o.get("ten").getAsString(), o.get("cap").getAsInt(), o.get("ho").getAsString()));
			}
			return m;
		} catch (Exception e) {
			LOG.error("[CoSu] khong doc duoc congtrinh.json, khong loc duoc di tich", e);
			return new LinkedHashMap<>();
		}
	}

	/** Công trình bắt đầu ở chunk này; null = chunk chưa đủ. */
	static @Nullable Thay[] boc(CompoundTag chunk, int cx, int cz) {
		String st = chunk.getStringOr("status", chunk.getStringOr("Status", ""));
		if (!st.equals("minecraft:full") && !st.equals("full")) return null;
		CompoundTag starts = chunk.getCompoundOrEmpty("structures").getCompoundOrEmpty("starts");
		List<Thay> ra = new ArrayList<>();
		for (String ct : starts.keySet().stream().sorted().toList()) {
			// công trình thật luôn có mảnh; bản không sinh được thì không có
			ListTag manh = starts.getCompoundOrEmpty(ct).getListOrEmpty("Children");
			int[] hop = null;
			for (int i = 0; i < manh.size(); i++) {
				int[] bb = manh.getCompoundOrEmpty(i).getIntArray("BB").orElse(null);
				if (bb == null || bb.length != 6) continue;
				if (hop == null) {
					hop = bb.clone();
					continue;
				}
				for (int k = 0; k < 3; k++) {
					hop[k] = Math.min(hop[k], bb[k]);
					hop[k + 3] = Math.max(hop[k + 3], bb[k + 3]);
				}
			}
			if (hop != null) ra.add(new Thay(ct, cx, cz, hop));
		}
		return ra.toArray(Thay[]::new);
	}

	static String id(Thay t) {
		return t.cx() + "," + t.cz() + "@" + t.ct();
	}

	/** Mốc: tâm mặt bằng của hộp gộp. */
	static SoSu.DiTich diTich(Thay t) {
		SoSu.DiTich d = new SoSu.DiTich();
		d.id = id(t);
		d.ct = t.ct();
		Ct ct = BANG.get(t.ct());
		d.ho = ct == null ? "" : ct.ho();
		d.ten = ct == null ? t.ct() : ct.ten();
		d.hop = t.hop().clone();
		d.mx = Math.floorDiv(t.hop()[0] + t.hop()[3], 2);
		d.mz = Math.floorDiv(t.hop()[2] + t.hop()[5], 2);
		return d;
	}

	// ---------- Quét ----------
	/** Đọc từng vùng chưa xong, đưa kết quả trọn vùng cho day. false = bị ngắt; vùng đang đọc dở bị bỏ. */
	static boolean chay(Nguon n, List<int[]> vung, Set<String> boQua, ToLongFunction<int[]> moc, Consumer<Kho> day, BooleanSupplier dung, Nghi nghi) {
		for (int[] v : vung) {
			String ten = v[0] + "," + v[1];
			if (boQua.contains(ten)) continue;
			Kho m = new Kho();
			// lấy trước khi đọc: tệp đổi giữa chừng thì lượt sau đọc lại
			long gio = moc.applyAsLong(v);
			for (int i = 0; i < 1024; i++) {
				if (dung.getAsBoolean()) return false;
				int cx = v[0] * 32 + (i & 31), cz = v[1] * 32 + (i >> 5);
				try {
					nghi.cho();
					CompoundTag t = n.doc(cx, cz);
					if (t == null) continue;
					Thay[] thay = boc(t, cx, cz);
					if (thay == null) {
						m.dang++;
						continue;
					}
					danhDau(m, cx, cz);
					for (Thay x : thay) m.ds.put(id(x), x);
				} catch (InterruptedException e) {
					return false;
				} catch (Exception e) {
					if (m.loi++ == 0) LOG.error("[CoSu] khong doc duoc chunk o vung {}", ten, e);
				}
			}
			if (m.loi > 0) LOG.error("[CoSu] vung {}: {} chunk doc loi", ten, m.loi);
			m.dangVung.put(ten, m.dang);
			if (m.loi > 0) m.vungLoi.add(ten);
			else {
				m.vungXong.add(ten);
				m.moc.put(ten, gio);
			}
			day.accept(m);
		}
		return true;
	}

	private static void daDoi(Kho k) {
		k.doi = true;
		k.phienBan++;
	}

	static void gop(Kho dich, Kho them) {
		if (!them.vungXong.isEmpty() || !them.vungLoi.isEmpty() || !them.ds.isEmpty() || !them.du.isEmpty()) daDoi(dich);
		dich.vungXong.removeAll(them.vungLoi);
		them.vungLoi.forEach(dich.moc::remove);
		dich.vungLoi.addAll(them.vungLoi);
		dich.vungLoi.removeAll(them.vungXong);
		dich.vungXong.addAll(them.vungXong);
		dich.moc.putAll(them.moc);
		dich.dangVung.putAll(them.dangVung);
		dich.dang = dich.dangVung.values().stream().mapToInt(Integer::intValue).sum();
		dich.ds.putAll(them.ds);
		them.du.forEach((k, a) -> {
			long[] b = dich.du.computeIfAbsent(k, x -> new long[16]);
			for (int i = 0; i < 16; i++) b[i] |= a[i];
		});
		dich.loi += them.loi;
		dich.vung = Math.max(dich.vung, them.vung);
	}

	private static void danhDau(Kho k, int cx, int cz) {
		int i = (cz & 31) << 5 | cx & 31;
		k.du.computeIfAbsent((cx >> 5) + "," + (cz >> 5), x -> new long[16])[i >> 6] |= 1L << i;
	}

	static boolean chunkDu(int cx, int cz) {
		long[] a = kho.du.get((cx >> 5) + "," + (cz >> 5));
		int i = (cz & 31) << 5 | cx & 31;
		return a != null && (a[i >> 6] & 1L << i) != 0;
	}

	/** Gọi trên luồng server. Đang quét rồi mà chiDem = false thì lượt đó thành lượt thật. */
	static void batDau(MinecraftServer s, boolean demThoi) {
		sinh = s.overworld().getRespawnData().pos();
		if (dangQuet()) {
			if (!demThoi) chiDem = false;
			return;
		}
		chiDem = demThoi;
		kho.xong = false;
		kho.vo = false;
		kho.loi = 0;
		ChunkScanAccess may = s.overworld().getChunkSource().chunkScanner();
		Path goc = s.getWorldPath(LevelResource.ROOT).resolve("dimensions/minecraft/overworld/region");
		Set<String> daXong = new LinkedHashSet<>(kho.vungXong);
		Map<String, Long> mocCu = new HashMap<>(kho.moc);
		Map<String, Integer> lanLoi = new HashMap<>(LAN_LOI);
		boolean soat = soatLai;
		int lamMs = CauHinh.quetLamMs, nghiMs = CauHinh.quetNghiMs;
		long tranNs = CauHinh.quetMsToiDa * 1_000_000L;
		Kho moi = new Kho();
		Thread t = new Thread(() -> lam(s, may, goc, (vung, dia) -> boQua(daXong, mocCu, dia, soat, lanLoi), moi, lamMs, nghiMs, tranNs), "cosu-quet");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		cho = moi;
		luong = t;
		t.start();
	}

	private static void lam(MinecraftServer s, ChunkScanAccess may, Path goc, BiFunction<List<int[]>, Map<String, Long>, Set<String>> chon, Kho ra, int lamMs, int nghiMs, long tranNs) {
		tenLuong = Thread.currentThread().getName();
		try {
			List<int[]> vung = lietKe(goc);
			synchronized (ra) {
				ra.vung = vung.size();
			}
			Map<String, Long> dia = new HashMap<>();
			for (int[] v : vung) dia.put(v[0] + "," + v[1], moc(goc, v));
			long[] tu = {System.nanoTime()};
			Nghi nghi = () -> {
				while (SuatTai.nhipNs(s) > tranNs) Thread.sleep(1000);
				if (System.nanoTime() - tu[0] < lamMs * 1_000_000L) return;
				Thread.sleep(nghiMs);
				tu[0] = System.nanoTime();
			};
			int[] dem = {0};
			Nguon n = (cx, cz) -> {
				var thu = new CollectFields(new FieldSelector("structures", CompoundTag.TYPE, "starts"), new FieldSelector(StringTag.TYPE, "status"),
					new FieldSelector(StringTag.TYPE, "Status"));
				may.scanChunk(new ChunkPos(cx, cz), thu).get(20, TimeUnit.SECONDS);
				return thu.getResult() instanceof CompoundTag t && (t.contains("status") || t.contains("Status")) ? t : null;
			};
			boolean het = chay(n, vung, chon.apply(vung, dia), v -> dia.get(v[0] + "," + v[1]), m -> {
				synchronized (ra) {
					gop(ra, m);
				}
				if (++dem[0] % DAY_MOI_VUNG == 0) s.execute(() -> rut(ra));
			}, Thread.currentThread()::isInterrupted, nghi);
			if (!het) return;
			synchronized (ra) {
				ra.xong = true;
			}
		} catch (Throwable e) {
			LOG.error("[CoSu] luong quet di tich hong", e);
			synchronized (ra) {
				ra.vo = true;
			}
		}
		s.execute(() -> rut(ra));
	}

	/** Giờ sửa của tệp vùng; 0 = không còn tệp. */
	static long moc(Path goc, int[] v) {
		return goc.resolve("r." + v[0] + "." + v[1] + ".mca").toFile().lastModified();
	}

	/**
	 * Vùng không phải đọc: đã xong (soat thì còn phải đúng giờ sửa đã ghi), hoặc đã lỗi quá số lần thử trong phiên.
	 * dia = giờ sửa hiện tại của các tệp vùng.
	 */
	static Set<String> boQua(Set<String> daXong, Map<String, Long> mocCu, Map<String, Long> dia, boolean soat, Map<String, Integer> lanLoi) {
		Set<String> ra = new LinkedHashSet<>();
		for (String v : daXong) if (!soat || mocCu.getOrDefault(v, 0L).equals(dia.getOrDefault(v, 0L))) ra.add(v);
		lanLoi.forEach((v, n) -> {
			if (n >= THU_TOI_DA) ra.add(v);
		});
		return ra;
	}

	/**
	 * Hệ vừa được bật. Còn kịch bản chờ thì quét lại những vùng đã đổi; đủ vụ rồi thì không quét gì.
	 * Kho chưa quét vùng nào mà đã đánh dấu xong thì không có gì để soát.
	 */
	static void batLai(boolean conCho) {
		if (!conCho) {
			if (!dangQuet()) kho.xong = true;
			return;
		}
		if (kho.vungXong.isEmpty() && kho.xong) return;
		dung();
		soatLai = true;
		kho.xong = false;
	}

	static List<int[]> lietKe(Path goc) throws IOException {
		if (!Files.isDirectory(goc)) return List.of();
		try (var ds = Files.list(goc)) {
			return ds.map(p -> TEN_VUNG.matcher(p.getFileName().toString())).filter(java.util.regex.Matcher::matches)
				.map(m -> new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))})
				.sorted(Comparator.<int[]>comparingInt(v -> v[0]).thenComparingInt(v -> v[1])).toList();
		}
	}

	/** Luồng server nhận phần đã đọc; lượt cũ đã bỏ thì thôi. */
	private static void rut(Kho tu) {
		if (tu != cho) return;
		boolean het;
		synchronized (tu) {
			gop(kho, tu);
			kho.xong |= tu.xong;
			kho.vo |= tu.vo;
			het = tu.xong || tu.vo;
			if (tu.xong) soatLai = false;
			for (String v : tu.vungLoi) LAN_LOI.merge(v, 1, Integer::sum);
			tu.vungXong.clear();
			tu.vungLoi.clear();
			tu.moc.clear();
			tu.dangVung.clear();
			tu.ds.clear();
			tu.du.clear();
			tu.dang = 0;
			tu.loi = 0;
		}
		if (het) {
			luong = null;
			cho = null;
			LOG.info("[CoSu] quet di tich xong: {}/{} vung, {} cong trinh, {} chunk loi", kho.vungXong.size(), kho.vung, kho.ds.size(), kho.loi);
		}
		if (!chiDem && CongTac.bat("cosu")) SoSu.luu();
	}

	/** Ngắt trong 5 giây; vùng đã đọc xong được giữ. */
	static void dung() {
		Thread t = luong;
		if (t == null) return;
		t.interrupt();
		try {
			t.join(5000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		if (t.isAlive()) LOG.error("[CoSu] luong quet chua dung sau 5 giay");
		if (cho != null) rut(cho);
		luong = null;
		cho = null;
	}

	static boolean dangQuet() {
		return luong != null;
	}

	/** Bỏ mọi thứ trong RAM. */
	static void xoa() {
		dung();
		kho = new Kho();
		sinh = BlockPos.ZERO;
		soatLai = false;
		khoaNho = null;
		nho = List.of();
		LAN_LOI.clear();
		tenLuong = "";
	}

	// ---------- Chunk mới ----------
	static void nap(ServerLevel w, LevelChunk k) {
		if (!CongTac.bat("cosu") || w.dimension() != Level.OVERWORLD) return;
		Registry<Structure> dk = w.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		int cx = k.getPos().x(), cz = k.getPos().z();
		List<Thay> ds = new ArrayList<>();
		for (var e : k.getAllStarts().entrySet()) {
			Identifier ma = dk.getKey(e.getKey());
			Thay t = ma == null ? null : tuStart(ma.toString(), e.getValue(), cx, cz);
			if (t != null) ds.add(t);
		}
		them(cx, cz, ds);
	}

	/** null = bản không sinh được. */
	static @Nullable Thay tuStart(String ct, StructureStart st, int cx, int cz) {
		if (st.getPieces().isEmpty()) return null;
		BoundingBox b = BoundingBox.encapsulatingBoxes(st.getPieces().stream().map(m -> m.getBoundingBox()).toList()).orElseThrow();
		return new Thay(ct, cx, cz, new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
	}

	/** Ghi nhận một chunk đủ; true = có di tích chưa có trong kho. */
	static boolean them(int cx, int cz, List<Thay> ds) {
		boolean moi = false, doi = !chunkDu(cx, cz);
		danhDau(kho, cx, cz);
		for (Thay t : ds) {
			Thay cu = kho.ds.put(id(t), t);
			moi |= cu == null;
			doi |= cu == null || !Arrays.equals(cu.hop(), t.hop());
		}
		if (doi) daDoi(kho);
		return moi;
	}

	// ---------- Lọc ----------
	private static boolean loaiTru(String ct) {
		return CauHinh.loaiTru.stream().anyMatch(m -> Pattern.matches(Arrays.stream(m.split("\\*", -1)).map(Pattern::quote).collect(Collectors.joining(".*")), ct));
	}

	/** Đúng loại, trong tầm, chunk chứa mốc đã đủ, cách nhau đủ xa; thứ tự (x, z, id). */
	static List<Thay> dungDuoc() {
		Khoa khoa = new Khoa(kho, kho.phienBan, kho.ds.size(), sinh, CauHinh.capToiDa, CauHinh.banKinh, CauHinh.cachDiTich, CauHinh.ho, CauHinh.loaiTru);
		if (!khoa.equals(khoaNho)) {
			nho = locLai();
			khoaNho = khoa;
			demTinhLoc++;
		}
		return nho;
	}

	private static List<Thay> locLai() {
		record O(Thay t, int x, int z) {}
		List<O> loc = new ArrayList<>();
		long ban = CauHinh.banKinh, cach = CauHinh.cachDiTich;
		for (Thay t : kho.ds.values()) {
			Ct ct = BANG.get(t.ct());
			if (ct == null || ct.cap() < 1 || ct.cap() > CauHinh.capToiDa || !CauHinh.ho.contains(ct.ho()) || t.ct().contains("ocean") || loaiTru(t.ct())) continue;
			SoSu.DiTich d = diTich(t);
			long dx = d.mx - sinh.getX(), dz = d.mz - sinh.getZ();
			if (dx * dx + dz * dz > ban * ban || !chunkDu(d.mx >> 4, d.mz >> 4)) continue;
			loc.add(new O(t, d.mx, d.mz));
		}
		loc.sort(Comparator.comparingInt(O::x).thenComparingInt(O::z).thenComparing(o -> id(o.t())));
		List<O> giu = new ArrayList<>();
		for (O o : loc) {
			boolean vuong = false;
			// giu xếp theo x tăng dần: lùi tới mục cách quá xa theo x là đủ
			for (int i = giu.size() - 1; i >= 0 && !vuong; i--) {
				long dx = (long) o.x() - giu.get(i).x(), dz = (long) o.z() - giu.get(i).z();
				if (dx >= cach) break;
				vuong = dx * dx + dz * dz < cach * cach;
			}
			if (!vuong) giu.add(o);
		}
		return giu.stream().map(O::t).toList();
	}

	static BangDem bang() {
		Map<String, Integer> loai = new TreeMap<>(), ho = new TreeMap<>();
		for (Thay t : kho.ds.values()) {
			loai.merge(t.ct(), 1, Integer::sum);
			Ct ct = BANG.get(t.ct());
			ho.merge(ct == null ? "?" : ct.ho(), 1, Integer::sum);
		}
		int du = 0;
		for (long[] a : kho.du.values()) for (long x : a) du += Long.bitCount(x);
		return new BangDem(kho.vung, kho.vungXong.size(), du, kho.dang, loai, ho, dungDuoc().size(), kho.xong);
	}
}
