package dqcosu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.SoVung;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chia nước, chọn nơi, bốc tham số, chỗ chôn, ghi vụ. Tất định: hạt thế giới + mã kịch bản + nơi chính,
 * di tích luôn xếp theo (x, z, id). Lời chứng: mẩu thứ năm là vật chứng, bốn mẩu đầu là lời (cùng thứ tự với nhan),
 * loại của từng lời đọc theo rang.
 */
final class VietSu {
	interface KiemCho {
		boolean duoc(int x, int z);
	}

	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	/** Số lần bốc cho mỗi nơi chính; số nơi chính thử mỗi nhịp. */
	private static final int THU = 200, NOI_CHINH_MOI_NHIP = 5;
	private static final int TOI_DA_VU_MOI_NOI = 2, TOI_DA_LOP = 6, CACH_LOI_CHUNG = 800;
	/** Quá hạn này thì dừng nhịp sau nơi chính đang thử. */
	private static final long HAN_NS = 2_000_000L;
	private static final List<String> VAI = List.of("A", "B", "C", "D", "E");
	private static final List<String> THU_TU = List.of("ABC", "ACB", "BAC", "BCA", "CAB", "CBA");
	private static final int[][] PHAN = {{1, 3}, {1, 2}, {1, 1}, {2, 1}, {3, 1}};
	/** Kịch bản sai dạng: chỉ báo một lần rồi bỏ qua. */
	private static final Set<String> HONG = ConcurrentHashMap.newKeySet();

	/** Việc bốc dở cho một nơi chính: giữ bộ sinh số và số lần đã bốc nên cắt ở đâu kết quả cũng như nhau. */
	private static final class Thu {
		SoSu.DiTich a;
		List<String> vai;
		Map<String, List<SoSu.DiTich>> ho;
		RandomSource r;
		int sai;
		@Nullable String vaiSai, vaiThat;
		int t;
	}

	/** Một lượt viết đi qua mọi kịch bản; i = kịch bản đang đặt, j = nơi chính thử tiếp. */
	private static final class Luot {
		long hat;
		SoSu.So so;
		Map<String, SoSu.DiTich> ung;
		Map<String, String> kinhDo;
		KiemCho cho;
		List<KichBan.Bo> ds;
		int i, j;
		@Nullable Thu thu;
		/** Nơi chính của kịch bản thứ chinhI; chỉ đổi khi có vụ mới, mà khi đó i cũng đổi. */
		List<SoSu.DiTich> chinh;
		int chinhI = -1;
		// phần mở lượt đang dở: di tích thô, chỉ số đã lọc tới, kết quả lọc
		List<QuetDiTich.Thay> tho;
		int k;
		Predicate<SoSu.DiTich> tranh;
		BlockPos sinh;
		Set<String> daDung;
		List<SoSu.DiTich> loc = new ArrayList<>();
		boolean daMo;
	}

	private static @Nullable Luot luot;
	private static @Nullable Map<String, String> bangLoai;

	private VietSu() {}

	/** Chạy khô cho lệnh đếm, trên luồng nền: viết được mấy vụ; âm = chưa tính. Chạy được cả khi hệ tắt. */
	static int demDuoc(long hat, List<QuetDiTich.Thay> ds) {
		return viet(hat, ds, (x, z) -> QuetDiTich.chunkDu(x >> 4, z >> 4)).vu.size();
	}

	/** Viết trọn một mạch vào sổ mới, bỏ qua kiểm nhà; không đụng SoSu. */
	static SoSu.So viet(long hat, List<QuetDiTich.Thay> ds, KiemCho cho) {
		SoSu.So so = new SoSu.So();
		vietThem(hat, so, ds, cho);
		return so;
	}

	/** Viết thêm vào sổ cho trước mọi kịch bản còn đặt được. */
	static void vietThem(long hat, SoSu.So so, List<QuetDiTich.Thay> ds, KiemCho cho) {
		Luot l = moLuot(hat, so, ds, d -> true, cho);
		mo(l, System.nanoTime(), Long.MAX_VALUE);
		boolean con = !l.ds.isEmpty();
		while (con) con = buoc(l, Integer.MAX_VALUE, Long.MAX_VALUE);
	}

	/** Như viet nhưng đi từng nhịp với hạn cho trước, cho bài thử; dem[0] = số nhịp dừng giữa một nơi chính. */
	static SoSu.So vietNgat(long hat, List<QuetDiTich.Thay> ds, KiemCho cho, long hanNs, int[] dem) {
		SoSu.So so = new SoSu.So();
		Luot l = moLuot(hat, so, ds, d -> true, cho);
		while (!mo(l, System.nanoTime(), hanNs)) {}
		boolean con = !l.ds.isEmpty();
		while (con) {
			con = buoc(l, NOI_CHINH_MOI_NHIP, hanNs);
			if (l.thu != null) dem[0]++;
		}
		return so;
	}

	/** Thử đặt MỘT kịch bản; true = còn việc. */
	static boolean tiep(MinecraftServer s) {
		if (!CongTac.bat("cosu") || SoSu.so.ngung) return false;
		long tu = System.nanoTime();
		if (luot == null || luot.so != SoSu.so) {
			ServerLevel w = s.overworld();
			luot = moLuot(w.getSeed(), SoSu.so, QuetDiTich.dungDuoc(),
				d -> SoVung.vuong(w, new BlockPos(d.mx, w.getSeaLevel(), d.mz), CauHinh.tranhNha) == null, kiemThat(w));
		}
		if (!luot.daMo && (!mo(luot, tu, HAN_NS) || !luot.ds.isEmpty() && System.nanoTime() - tu >= HAN_NS)) return true;
		int truoc = luot.so.vu.size();
		boolean con = !luot.ds.isEmpty() && buoc(luot, NOI_CHINH_MOI_NHIP, Math.max(0, HAN_NS - (System.nanoTime() - tu)));
		if (SoSu.so.vu.size() > truoc) SoSu.luu();
		if (!con) luot = null;
		return con;
	}

	/** Lần gọi tiep tới sẽ làm gì: 0 = bắt đầu lượt mới, 1 = mở tiếp lượt còn dở, 2 = đặt vụ. Cho bài đo. */
	static int trangThaiLuot() {
		if (luot == null || luot.so != SoSu.so) return 0;
		return luot.daMo ? 2 : 1;
	}

	/** Chỗ chôn thật: chunk đủ, không phải biển (hỏi quần xã từ hạt giống nên không sinh chunk), xa vùng tránh. */
	static KiemCho kiemThat(ServerLevel w) {
		var nguon = w.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(w.getChunkSource().randomState());
		return (x, z) -> QuetDiTich.chunkDu(x >> 4, z >> 4) && !nguon.getNoiseBiome(x >> 2, w.getSeaLevel() >> 2, z >> 2).is(BiomeTags.IS_OCEAN)
			&& SoVung.vuong(w, new BlockPos(x, w.getSeaLevel(), z), CauHinh.tranhChon) == null;
	}

	/** Tất định. di phải có sẵn nuoc (xem moLuot); thành công thì đặt tên cổ cho các nơi mới dùng. */
	static SoSu.@Nullable Vu dat(long hat, KichBan.Bo b, Map<String, SoSu.DiTich> di, List<SoSu.Vu> daCo, KiemCho cho) {
		if (!hopLe(b)) return null;
		for (SoSu.DiTich a : noiChinh(b, di, daCo)) {
			Thu th = chuanBi(hat, b, di, daCo, a);
			if (th == null) continue;
			SoSu.Vu v = bocTiep(th, hat, b, daCo, cho, System.nanoTime(), Long.MAX_VALUE);
			if (v != null) return v;
		}
		return null;
	}

	// ---------- Lượt viết ----------
	private static long cachBinh(int x, int z, int x2, int z2) {
		long dx = (long) x - x2, dz = (long) z - z2;
		return dx * dx + dz * dz;
	}

	/** Ghi lại đầu vào; việc lọc và chia nước làm ở mo(). */
	private static Luot moLuot(long hat, SoSu.So so, List<QuetDiTich.Thay> ds, Predicate<SoSu.DiTich> tranh, KiemCho cho) {
		Luot l = new Luot();
		l.hat = hat;
		l.so = so;
		l.cho = cho;
		l.tho = ds;
		l.tranh = tranh;
		l.sinh = QuetDiTich.sinh;
		l.daDung = tenDaDung(so.vu).keySet();
		return l;
	}

	/**
	 * Lọc ứng viên (cắt được giữa chừng, xét hạn mỗi 8 nơi), rồi chia kinh đô và nước. Di tích đã có trong sổ giữ nguyên đối tượng, nước, tên.
	 * false = còn dở.
	 */
	private static boolean mo(Luot l, long tu, long hanNs) {
		SoSu.So so = l.so;
		BlockPos sinh = l.sinh;
		long gan = (long) CauHinh.tranhSinh * CauHinh.tranhSinh, cach = (long) CauHinh.cachDiTich * CauHinh.cachDiTich;
		for (int dau = l.k; l.k < l.tho.size();) {
			if (l.k > dau && (l.k - dau) % 8 == 0 && System.nanoTime() - tu >= hanNs) return false;
			QuetDiTich.Thay t = l.tho.get(l.k++);
			SoSu.DiTich d = so.di.get(QuetDiTich.id(t));
			if (d == null) d = QuetDiTich.diTich(t);
			if (cachBinh(d.mx, d.mz, sinh.getX(), sinh.getZ()) < gan || !l.tranh.test(d)) continue;
			SoSu.DiTich x = d;
			// nơi mới không được chen sát nơi đã dùng trong sử
			if (!l.daDung.contains(d.id) && l.daDung.stream().anyMatch(id -> cachBinh(x.mx, x.mz, so.di.get(id).mx, so.di.get(id).mz) < cach)) continue;
			l.loc.add(d);
		}
		List<SoSu.DiTich> loc = l.loc;
		loc.sort(Comparator.<SoSu.DiTich>comparingInt(d -> d.mx).thenComparingInt(d -> d.mz).thenComparing(d -> d.id));
		l.daMo = true;
		l.ung = new LinkedHashMap<>();
		for (SoSu.DiTich d : loc) l.ung.put(d.id, d);
		if (l.ung.size() < CauHinh.toiThieu) {
			l.ds = List.of();
			return true;
		}
		l.ds = KichBan.tatCa();
		l.kinhDo = so.kinhDo.isEmpty() ? chiaKinhDo(l.hat, loc, sinh) : so.kinhDo;
		for (SoSu.DiTich d : loc) {
			if (d.nuoc != null) continue;
			long min = Long.MAX_VALUE;
			for (var e : l.kinhDo.entrySet()) {
				SoSu.DiTich k = so.di.containsKey(e.getValue()) ? so.di.get(e.getValue()) : l.ung.get(e.getValue());
				long c = cachBinh(d.mx, d.mz, k.mx, k.mz);
				if (c >= min) continue;
				min = c;
				d.nuoc = e.getKey();
			}
		}
		return true;
	}

	/** Chọn dần điểm xa nhất, bắt đầu từ cái gần điểm sinh nhất; nước nào ở kinh đô nào thì xáo theo hạt. */
	private static Map<String, String> chiaKinhDo(long hat, List<SoSu.DiTich> loc, BlockPos sinh) {
		List<SoSu.DiTich> chon = new ArrayList<>();
		chon.add(loc.stream().min(Comparator.comparingLong(d -> cachBinh(d.mx, d.mz, sinh.getX(), sinh.getZ()))).orElseThrow());
		List<KichBan.Nuoc> nuoc = KichBan.chung().nuoc();
		while (chon.size() < Math.min(nuoc.size(), loc.size())) {
			SoSu.DiTich xa = null;
			long max = -1;
			for (SoSu.DiTich d : loc) {
				long c = chon.stream().mapToLong(k -> cachBinh(d.mx, d.mz, k.mx, k.mz)).min().orElseThrow();
				if (c <= max) continue;
				max = c;
				xa = d;
			}
			chon.add(xa);
		}
		List<SoSu.DiTich> xao = xao(chon, RandomSource.create(tron(hat, "nuoc")));
		Map<String, String> ra = new LinkedHashMap<>();
		for (int i = 0; i < xao.size(); i++) ra.put(nuoc.get(i).ma(), xao.get(i).id);
		return ra;
	}

	/** Một nhịp: kịch bản đang đặt, tối đa soNoi nơi chính. false = đã đi hết. */
	private static boolean buoc(Luot l, int soNoi, long hanNs) {
		while (l.i < l.ds.size() && daViet(l.so, l.ds.get(l.i).ma())) l.i++;
		if (l.i >= l.ds.size()) return false;
		KichBan.Bo b = l.ds.get(l.i);
		if (hopLe(b)) {
			long tu = System.nanoTime();
			if (l.chinhI != l.i) {
				l.chinh = noiChinh(b, l.ung, l.so.vu);
				l.chinhI = l.i;
			}
			List<SoSu.DiTich> chinh = l.chinh;
			for (int n = 0; n < soNoi && (l.thu != null || l.j < chinh.size()); n++) {
				if (l.thu == null) l.thu = chuanBi(l.hat, b, l.ung, l.so.vu, chinh.get(l.j++));
				if (l.thu != null) {
					SoSu.Vu v = bocTiep(l.thu, l.hat, b, l.so.vu, l.cho, tu, hanNs);
					if (v != null) {
						ghi(l, v);
						l.thu = null;
						l.i++;
						l.j = 0;
						return l.i < l.ds.size();
					}
					// hết hạn giữa chừng: nhịp sau bốc tiếp đúng chỗ này
					if (l.thu.t < THU && !HONG.contains(b.ma())) return true;
					l.thu = null;
				}
				if (System.nanoTime() - tu >= hanNs) break;
			}
			if (l.j < chinh.size()) return true;
		}
		l.i++;
		l.j = 0;
		return l.i < l.ds.size();
	}

	private static boolean daViet(SoSu.So so, String ma) {
		return so.vu.stream().anyMatch(v -> v.ma.equals(ma));
	}

	/** Mỗi vụ vào sổ nguyên khối: kinh đô, các nơi trong vụ, rồi vụ. */
	private static void ghi(Luot l, SoSu.Vu v) {
		if (l.so.kinhDo.isEmpty()) {
			l.so.kinhDo.putAll(l.kinhDo);
			for (String id : l.kinhDo.values()) l.so.di.putIfAbsent(id, l.ung.get(id));
		}
		for (String id : v.noi.values()) l.so.di.putIfAbsent(id, l.ung.get(id));
		l.so.vu.add(v);
		LOG.info("[CoSu] da viet vu {} ({})", v.ma, v.kieu);
	}

	// ---------- Chọn nơi ----------
	private static int soVai(String kieu) {
		return switch (kieu) {
			case "doichieu" -> 2;
			case "thutu" -> 3;
			default -> 5;
		};
	}

	private static List<String> cacVai(KichBan.Bo b) {
		return VAI.stream().filter(x -> VAI.indexOf(x) < soVai(b.kieu()) || b.vai().containsKey(x)).toList();
	}

	private static int soMau(KichBan.Bo b, String vai) {
		return (int) b.mau().stream().filter(m -> m.o().equals(vai)).count();
	}

	/** id -> {số vụ có mẩu ở đó, số lớp}. */
	private static Map<String, int[]> tai(List<SoSu.Vu> daCo) {
		Map<String, int[]> ra = new HashMap<>();
		for (SoSu.Vu v : daCo) {
			KichBan.Bo b = KichBan.bo(v.ma);
			v.noi.forEach((vai, id) -> {
				// jar thiếu kịch bản thì coi mỗi nơi là một lớp
				int lop = b == null ? 1 : soMau(b, vai);
				if (lop == 0) return;
				int[] t = ra.computeIfAbsent(id, x -> new int[2]);
				t[0]++;
				t[1] += lop;
			});
		}
		return ra;
	}

	private static boolean conCho(Map<String, int[]> tai, String id, int lop) {
		if (lop == 0) return true;
		int[] t = tai.getOrDefault(id, new int[2]);
		return t[0] < TOI_DA_VU_MOI_NOI && t[1] + lop <= TOI_DA_LOP;
	}

	private static int khacHo(KichBan.Bo b, String vai, SoSu.DiTich d) {
		List<String> ho = b.vai().get(vai);
		return ho == null || ho.isEmpty() || ho.contains(d.ho) ? 0 : 1;
	}

	/** Nước ít vụ nhất, rồi đúng họ, rồi gần điểm sinh. */
	private static List<SoSu.DiTich> noiChinh(KichBan.Bo b, Map<String, SoSu.DiTich> di, List<SoSu.Vu> daCo) {
		BlockPos sinh = QuetDiTich.sinh;
		Map<String, int[]> tai = tai(daCo);
		Set<String> daChinh = ConcurrentHashMap.newKeySet();
		Map<String, Integer> theoNuoc = new HashMap<>();
		for (SoSu.Vu v : daCo) {
			daChinh.add(v.noi.get("A"));
			SoSu.DiTich a = di.get(v.noi.get("A"));
			String nuoc = a != null ? a.nuoc : v.loi.get("nuocChinh");
			theoNuoc.merge(nuoc, 1, Integer::sum);
		}
		return di.values().stream().filter(d -> !daChinh.contains(d.id) && conCho(tai, d.id, soMau(b, "A")))
			.sorted(Comparator.<SoSu.DiTich>comparingInt(d -> theoNuoc.getOrDefault(d.nuoc, 0)).thenComparingInt(d -> khacHo(b, "A", d))
				.thenComparingLong(d -> cachBinh(d.mx, d.mz, sinh.getX(), sinh.getZ())).thenComparingInt(d -> d.mx).thenComparingInt(d -> d.mz)
				.thenComparing(d -> d.id))
			.toList();
	}

	/** null = nơi chính này không đủ nơi phụ. */
	private static @Nullable Thu chuanBi(long hat, KichBan.Bo b, Map<String, SoSu.DiTich> di, List<SoSu.Vu> daCo, SoSu.DiTich a) {
		List<String> vai = cacVai(b);
		Map<String, int[]> tai = tai(daCo);
		long gan = (long) CauHinh.noiGan * CauHinh.noiGan, xa = (long) CauHinh.noiXa * CauHinh.noiXa;
		RandomSource r = RandomSource.create(tron(tron(hat, b.ma()), a.id));
		// lời chứng: chọn người nói sai rồi mới chọn nơi thật, đều trong các vai trừ nơi giữ lời sai; giữ nguyên qua mọi lần bốc
		int sai = -1;
		String vaiSai = null, vaiThat = null;
		if (b.kieu().equals("loichung")) {
			List<Integer> coTheSai = loiChoi(b).stream().filter(i -> !b.mau().get(i).o().equals("A")).toList();
			sai = coTheSai.get(r.nextInt(coTheSai.size()));
			vaiSai = b.mau().get(sai).o();
			String bo = vaiSai;
			List<String> con = vai.stream().filter(x -> !x.equals(bo)).toList();
			vaiThat = con.get(r.nextInt(con.size()));
		}
		String thatLa = vaiThat, saiO = vaiSai;
		Map<String, List<SoSu.DiTich>> ho = new LinkedHashMap<>();
		for (String x : vai.subList(1, vai.size())) {
			// nơi giữ lời sai phải đủ gần nơi thật; nơi thật khác A thì lọc lúc bốc
			boolean giuLoiSai = "A".equals(thatLa) && x.equals(saiO);
			long tran = giuLoiSai ? Math.min(xa, (long) CACH_LOI_CHUNG * CACH_LOI_CHUNG) : xa;
			List<SoSu.DiTich> ds = di.values().stream().filter(d -> {
				long c = cachBinh(d.mx, d.mz, a.mx, a.mz);
				return d != a && c >= gan && c <= tran && conCho(tai, d.id, soMau(b, x));
			}).sorted(Comparator.<SoSu.DiTich>comparingInt(d -> khacHo(b, x, d)).thenComparingLong(d -> cachBinh(d.mx, d.mz, a.mx, a.mz))
				.thenComparingInt(d -> d.mx).thenComparingInt(d -> d.mz).thenComparing(d -> d.id)).toList();
			if (ds.isEmpty()) return null;
			ho.put(x, ds);
		}
		Thu th = new Thu();
		th.a = a;
		th.vai = vai;
		th.ho = ho;
		th.r = r;
		th.sai = sai;
		th.vaiSai = vaiSai;
		th.vaiThat = vaiThat;
		return th;
	}

	/** Bốc tiếp tới khi được vụ, hết THU lần, hoặc quá hạn (xét mỗi 8 lần, mỗi lượt gọi luôn đi được ít nhất một đoạn). */
	private static SoSu.@Nullable Vu bocTiep(Thu th, long hat, KichBan.Bo b, List<SoSu.Vu> daCo, KiemCho cho, long tu, long hanNs) {
		RandomSource r = th.r;
		for (int dau = th.t; th.t < THU && !HONG.contains(b.ma());) {
			if (th.t > dau && th.t % 8 == 0 && System.nanoTime() - tu >= hanNs) return null;
			int t = th.t++;
			Map<String, SoSu.DiTich> noi = new LinkedHashMap<>();
			noi.put("A", th.a);
			for (var e : th.ho.entrySet()) {
				List<SoSu.DiTich> con = new ArrayList<>(e.getValue());
				con.removeAll(noi.values());
				// chỗ chôn ở giữa nơi thật và nơi giữ lời sai
				if (e.getKey().equals(th.vaiThat) && noi.containsKey(th.vaiSai)) {
					SoSu.DiTich l = noi.get(th.vaiSai);
					con.removeIf(d -> cachBinh(d.mx, d.mz, l.mx, l.mz) > (long) CACH_LOI_CHUNG * CACH_LOI_CHUNG);
				}
				if (con.isEmpty()) break;
				// lần đầu lấy nơi gần nhất, càng trượt càng nới
				noi.put(e.getKey(), con.get(r.nextInt(Math.min(con.size(), 1 + t / 4))));
			}
			if (noi.size() < th.vai.size()) continue;
			SoSu.Vu v = boc(hat, b, noi, daCo, cho, r, th.sai, th.vaiThat);
			if (v != null) return v;
		}
		return null;
	}

	// ---------- Bốc tham số ----------
	/** Chỉ số các mẩu lời chứng chọi nhau (cùng loại với "choi"). */
	private static List<Integer> loiChoi(KichBan.Bo b) {
		KichBan.Rang k = b.choi().equals("noi") ? KichBan.Rang.NOI2 : KichBan.Rang.CO2;
		List<Integer> ra = new ArrayList<>();
		for (int i = 0; i < 4 && i < b.mau().size(); i++) if (b.mau().get(i).rang().contains(k)) ra.add(i);
		return ra;
	}

	private static boolean hopLe(KichBan.Bo b) {
		if (HONG.contains(b.ma())) return false;
		List<KichBan.Rang> co = b.mau().stream().flatMap(m -> m.rang().stream()).sorted().toList();
		List<String> vai = cacVai(b);
		boolean ok = b.mau().stream().allMatch(m -> vai.contains(m.o())) && b.mau().stream().map(KichBan.Mau::ma).distinct().count() == b.mau().size();
		ok &= switch (b.kieu()) {
			case "doichieu" -> dung(co, "NUOC2 NUOCKHONG CO2 CO2 NAM");
			case "thutu" -> dung(co, "TRUOC TRUOC CO2 CO2 NUOC1");
			case "duongdi" -> dung(co, "HUONG NGAY HODI DENKHONG PHAN");
			case "loichung" -> (b.choi().equals("co") || b.choi().equals("noi")) && dung(co, b.choi().equals("co") ? "CO2 CO2 CO2 NOI2 NOI2" : "CO2 CO2 NOI2 NOI2 NOI2")
				&& b.nhan().size() == 4 && b.mau().size() == 5 && b.mau().stream().allMatch(m -> m.rang().size() == 1)
				&& b.mau().get(4).rang().getFirst() == (b.choi().equals("co") ? KichBan.Rang.CO2 : KichBan.Rang.NOI2)
				&& loiChoi(b).size() == 2 && loiChoi(b).stream().anyMatch(i -> !b.mau().get(i).o().equals("A"));
			default -> false;
		};
		if (!ok && HONG.add(b.ma())) LOG.error("[CoSu] kich ban {} sai bo cuc, khong dat duoc", b.ma());
		return ok;
	}

	private static boolean dung(List<KichBan.Rang> co, String can) {
		return co.equals(Arrays.stream(can.split(" ")).map(KichBan.Rang::valueOf).sorted().toList());
	}

	/** Ghép một ràng buộc vào mẩu: tham số đã mã hoá ở khoá "", chỗ trống ở các khoá còn lại. */
	private static void them(SoSu.Vu v, String mau, String rang, String... cho) {
		Map<String, String> m = v.tham.computeIfAbsent(mau, x -> new LinkedHashMap<>());
		m.merge("", rang, (cu, moi) -> cu + ";" + moi);
		for (int i = 0; i < cho.length; i += 2) m.put(cho[i], cho[i + 1]);
	}

	private static String vet(KichBan.Chung ch, int i, RandomSource r) {
		return ch.vet().get(i).get(r.nextInt(ch.vet().get(i).size()));
	}

	private static KichBan.Nuoc nuoc(KichBan.Chung ch, String ma) {
		return ch.nuoc().stream().filter(n -> n.ma().equals(ma)).findFirst().orElseThrow();
	}

	private static void ve(SoSu.Vu v, RandomSource r, String ten, String dung, List<String> ds) {
		v.that.put(ten, dung);
		v.luaChon.put(ten, xao(ds, r));
	}

	/** Đặt chỗ chôn cách nút (x, z) một đoạn buoc theo vectơ đơn vị (ux, uz). */
	private static void chon(SoSu.Vu v, int x, int z, double ux, double uz, double buoc) {
		v.cx = (int) Math.round(x + ux * buoc);
		v.cz = (int) Math.round(z + uz * buoc);
	}

	private static SoSu.@Nullable Vu boc(long hat, KichBan.Bo b, Map<String, SoSu.DiTich> noi, List<SoSu.Vu> daCo, KiemCho cho, RandomSource r, int sai,
		@Nullable String noiThat) {
		KichBan.Chung ch = KichBan.chung();
		SoSu.Vu v = new SoSu.Vu();
		v.ma = b.ma();
		v.kieu = b.kieu();
		v.v = b.v();
		noi.forEach((vai, d) -> v.noi.put(vai, d.id));
		SoSu.DiTich a = noi.get("A");
		Map<String, String> ten = datTen(hat, ch, noi, daCo);
		v.loi.putAll(ten);
		List<String> maCo = ch.co().stream().map(KichBan.Co::ma).toList(), maNuoc = ch.nuoc().stream().map(KichBan.Nuoc::ma).toList();
		List<String> vai = List.copyOf(noi.keySet());
		String nuocDung = a.nuoc;
		String dau = null;
		int buoc = 0, huong = 0, k = -1;
		switch (b.kieu()) {
			case "doichieu" -> {
				KichBan.Nuoc n = nuoc(ch, nuocDung);
				List<String> khac = maNuoc.stream().filter(x -> !x.equals(a.nuoc)).toList();
				KichBan.Nuoc w = nuoc(ch, khac.get(r.nextInt(khac.size())));
				dau = n.dau().get(r.nextInt(n.dau().size()));
				String dauSai = w.dau().get(r.nextInt(w.dau().size()));
				boolean dao = r.nextBoolean();
				k = r.nextInt(5);
				List<Integer> vets = xao(List.of((k + 4) % 5, k), r);
				int thoi = 1 + r.nextInt(5);
				int cuoi = thoi * 200 + 10 + r.nextInt(181), nam = thoi * 200 - 10 - r.nextInt(111);
				int c = 0;
				for (KichBan.Mau m : b.mau()) {
					for (KichBan.Rang rang : m.rang()) {
						switch (rang) {
							case NUOC2 -> them(v, m.ma(), "NUOC2|" + (dao ? w : n).ma() + "|" + (dao ? n : w).ma(), "dau1", dao ? dauSai : dau, "dau2", dao ? dau : dauSai);
							case NUOCKHONG -> them(v, m.ma(), "NUOCKHONG|" + w.ma(), "dausai", dauSai);
							case CO2 -> them(v, m.ma(), "CO2|" + vets.get(c), "vet", vet(ch, vets.get(c++), r));
							case NAM -> them(v, m.ma(), "NAM|" + nam + "|" + (cuoi - nam), "nam", "" + nam, "tuoi", "" + (cuoi - nam));
							default -> throw new IllegalStateException(rang.name());
						}
					}
				}
				buoc = 40 + 10 * r.nextInt(9);
				huong = r.nextInt(8);
				chon(v, a.mx, a.mz, Math.sin(huong * Math.PI / 4), -Math.cos(huong * Math.PI / 4), buoc);
				v.loi.put("thoi", ch.thoi().get(thoi).ten());
				v.loi.put("namcuoi", "" + cuoi);
				ve(v, r, "nuoc", nuocDung, maNuoc);
				ve(v, r, "co", maCo.get(k), maCo);
				ve(v, r, "thoi", ch.thoi().get(thoi).ma(), ch.thoi().stream().map(KichBan.Thoi::ma).toList());
			}
			case "thutu" -> {
				String thuTu = THU_TU.get(r.nextInt(THU_TU.size()));
				String dauTien = thuTu.substring(0, 1), giua = thuTu.substring(1, 2), sau = thuTu.substring(2);
				SoSu.DiTich f = noi.get(dauTien), l = noi.get(sau);
				double quang = GiaiSu.quang(l, f);
				int tran = Math.min(150, (int) (quang / 2) / 10 * 10);
				if (tran < 60) return null;
				buoc = 60 + 10 * r.nextInt((tran - 60) / 10 + 1);
				chon(v, l.mx, l.mz, (f.mx - l.mx) / quang, (f.mz - l.mz) / quang, buoc);
				huong = GiaiSu.huongSo(f.mx - l.mx, f.mz - l.mz);
				nuocDung = l.nuoc;
				KichBan.Nuoc n = nuoc(ch, nuocDung);
				dau = n.dau().get(r.nextInt(n.dau().size()));
				k = r.nextInt(5);
				List<Integer> vets = xao(List.of((k + 4) % 5, k), r);
				List<List<String>> noiTiep = xao(List.of(List.of(dauTien, giua), List.of(giua, sau)), r);
				int c = 0, q = 0;
				for (KichBan.Mau m : b.mau()) {
					for (KichBan.Rang rang : m.rang()) {
						switch (rang) {
							case TRUOC -> {
								List<String> cap = noiTiep.get(q++);
								them(v, m.ma(), "TRUOC|" + cap.get(0) + "|" + cap.get(1), "X", ten.get(cap.get(0)), "Y", ten.get(cap.get(1)));
							}
							case CO2 -> them(v, m.ma(), "CO2|" + vets.get(c), "vet", vet(ch, vets.get(c++), r));
							case NUOC1 -> them(v, m.ma(), "NUOC1|" + nuocDung, "dau", dau);
							default -> throw new IllegalStateException(rang.name());
						}
					}
				}
				v.loi.put("cuoi", ten.get(sau));
				v.loi.put("dautien", ten.get(dauTien));
				ve(v, r, "thutu", thuTu, THU_TU);
				ve(v, r, "nuoc", nuocDung, maNuoc);
				ve(v, r, "co", maCo.get(k), maCo);
			}
			case "duongdi" -> {
				String di = vai.get(r.nextInt(vai.size()));
				List<String> khac = vai.stream().filter(x -> !x.equals(di)).toList();
				String den = khac.get(r.nextInt(khac.size()));
				SoSu.DiTich f = noi.get(di), l = noi.get(den);
				String loai = loaiChu(bangLoai(), f.ho);
				double quang = GiaiSu.quang(f, l);
				int d = Math.max(100, (int) Math.round(quang / 100) * 100);
				if (Math.abs(quang - d) > 50) return null;
				int h = GiaiSu.huongSo(l.mx - f.mx, l.mz - f.mz);
				List<String> khacDen = vai.stream().filter(x -> !x.equals(den)).toList();
				String khong = khacDen.get(r.nextInt(khacDen.size()));
				int[] p = PHAN[r.nextInt(PHAN.length)];
				for (KichBan.Mau m : b.mau()) {
					for (KichBan.Rang rang : m.rang()) {
						switch (rang) {
							case HUONG -> them(v, m.ma(), "HUONG|" + h, "huong", tenHuong(h));
							case NGAY -> them(v, m.ma(), "NGAY|" + d, "ngay", ngayDuong(d));
							case HODI -> them(v, m.ma(), "HODI|" + f.ho, "loai", loai);
							case DENKHONG -> them(v, m.ma(), "DENKHONG|" + khong, "X", ten.get(khong));
							case PHAN -> them(v, m.ma(), "PHAN|" + p[0] + "|" + p[1], "a", chu(p[0]), "b", chu(p[1]));
							default -> throw new IllegalStateException(rang.name());
						}
					}
				}
				double phan = (double) p[0] / (p[0] + p[1]);
				chon(v, f.mx, f.mz, l.mx - f.mx, l.mz - f.mz, phan);
				buoc = (int) Math.round(quang * phan / 10) * 10;
				huong = h;
				nuocDung = f.nuoc;
				v.loi.put("a", chu(p[0]));
				v.loi.put("b", chu(p[1]));
				v.loi.put("di", ten.get(di));
				v.loi.put("den", ten.get(den));
				ve(v, r, "di", di, vai);
				ve(v, r, "den", den, vai);
				ve(v, r, "phan", p[0] + "/" + (p[0] + p[1]), Arrays.stream(PHAN).map(x -> x[0] + "/" + (x[0] + x[1])).toList());
			}
			case "loichung" -> {
				boolean veCo = b.choi().equals("co");
				List<Integer> choi = loiChoi(b);
				int that = choi.get(0) == sai ? choi.get(1) : choi.get(0);
				List<Integer> conLai = xao(List.of(0, 1, 2, 3).stream().filter(i -> !choi.contains(i)).toList(), r);
				String vaiSai = b.mau().get(sai).o();
				List<String> xa = new ArrayList<>(xao(vai.stream().filter(x -> !x.equals(noiThat)).toList(), r));
				// dạng "noi": lời sai (vị trí 1, 2) tránh chỉ vào chính nơi tìm thấy nó
				int cho1 = xa.indexOf(vaiSai);
				if (cho1 == 1 || cho1 == 2) Collections.swap(xa, cho1, r.nextBoolean() ? 0 : 3);
				k = r.nextInt(5);
				Map<Integer, String[]> noi2 = new HashMap<>();
				Map<Integer, Integer> vet2 = new HashMap<>();
				if (veCo) {
					vet2.put(that, k);
					vet2.put(sai, (k + 2) % 5);
					noi2.put(conLai.get(0), new String[] {noiThat, xa.get(0)});
					noi2.put(conLai.get(1), new String[] {noiThat, xa.get(1)});
					vet2.put(4, (k + 4) % 5);
				} else {
					noi2.put(that, new String[] {noiThat, xa.get(0)});
					noi2.put(sai, new String[] {xa.get(1), xa.get(2)});
					vet2.put(conLai.get(0), k);
					vet2.put(conLai.get(1), (k + 4) % 5);
					noi2.put(4, new String[] {noiThat, xa.get(3)});
				}
				for (int i = 0; i < 5; i++) {
					String ma = b.mau().get(i).ma();
					if (vet2.containsKey(i)) {
						them(v, ma, "CO2|" + vet2.get(i), "vet", vet(ch, vet2.get(i), r));
					} else {
						List<String> cap = xao(List.of(noi2.get(i)), r);
						them(v, ma, "NOI2|" + cap.get(0) + "|" + cap.get(1), "X", ten.get(cap.get(0)), "Y", ten.get(cap.get(1)));
					}
				}
				SoSu.DiTich g = noi.get(noiThat), l = noi.get(vaiSai);
				double quang = GiaiSu.quang(g, l);
				if (quang > CACH_LOI_CHUNG || quang == 0) return null;
				chon(v, g.mx, g.mz, l.mx - g.mx, l.mz - g.mz, 0.5);
				buoc = (int) Math.round(quang / 20) * 10;
				huong = GiaiSu.huongSo(l.mx - g.mx, l.mz - g.mz);
				nuocDung = g.nuoc;
				v.loi.put("noithat", ten.get(noiThat));
				v.loi.put("noisai", ten.get(vaiSai));
				v.loi.put("nguoisai", b.nhan().get(sai));
				ve(v, r, "nguoi", b.mau().get(sai).ma(), b.mau().subList(0, 4).stream().map(KichBan.Mau::ma).toList());
				ve(v, r, "noi", noiThat, vai);
				ve(v, r, "co", maCo.get(k), maCo);
			}
			default -> throw new IllegalStateException(b.kieu());
		}
		if (!cho.duoc(v.cx, v.cz)) return null;
		KichBan.Nuoc n = nuoc(ch, nuocDung);
		v.loi.put("nuoc", n.ten());
		v.loi.put("dau", dau != null ? dau : n.dau().get(r.nextInt(n.dau().size())));
		if (k >= 0) v.loi.put("co", ch.co().get(k).chu());
		v.loi.put("buoc", "" + buoc);
		v.loi.put("huong", tenHuong(huong));
		v.loi.put("nuocChinh", a.nuoc);
		List<Map<String, String>> ng = GiaiSu.giai(v, theoId(noi), v.tham.keySet());
		if (ng.size() != 1 || !ng.getFirst().equals(v.that)) return null;
		if (!rapThu(b, v)) return null;
		noi.forEach((x, d) -> d.ten = ten.get(x));
		return v;
	}

	private static Map<String, SoSu.DiTich> theoId(Map<String, SoSu.DiTich> noi) {
		Map<String, SoSu.DiTich> m = new HashMap<>();
		for (SoSu.DiTich d : noi.values()) m.put(d.id, d);
		return m;
	}

	/** Câu nào cũng phải ráp được; thiếu chỗ trống là lỗi nội dung, kịch bản đó bị bỏ. */
	private static boolean rapThu(KichBan.Bo b, SoSu.Vu v) {
		try {
			for (String c : List.of(b.mo(), b.luan(), b.loi())) KichBan.rap(c, v, null);
			for (String c : b.sach()) KichBan.rap(c, v, null);
			for (KichBan.Mau m : b.mau()) KichBan.rap(m.chu(), v, m.ma());
			return true;
		} catch (IllegalStateException e) {
			if (HONG.add(b.ma())) LOG.error("[CoSu] kich ban {} khong rap duoc", b.ma(), e);
			return false;
		}
	}

	// ---------- Tên, chữ, ngẫu nhiên ----------
	/** Bảng "loai" của chung.json: họ -> cụm danh từ. KichBan.Chung chưa có trường này nên đọc thẳng tệp; thiếu bảng thì rỗng. */
	private static synchronized Map<String, String> bangLoai() {
		if (bangLoai != null) return bangLoai;
		try (var in = VietSu.class.getResourceAsStream("/cosu/chung.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in, "chung.json"), StandardCharsets.UTF_8)).getAsJsonObject();
			Map<String, String> m = new HashMap<>();
			if (o.has("loai")) o.getAsJsonObject("loai").entrySet().forEach(e -> m.put(e.getKey(), e.getValue().getAsString()));
			bangLoai = Map.copyOf(m);
		} catch (IOException e) {
			throw new UncheckedIOException("khong doc duoc /cosu/chung.json", e);
		}
		return bangLoai;
	}

	/** Họ không có trong bảng thì dùng mã họ làm chữ tạm. */
	static String loaiChu(Map<String, String> bang, String ho) {
		return bang.getOrDefault(ho, ho);
	}

	/** id -> tên cổ, lấy từ các vụ đã viết. */
	private static Map<String, String> tenDaDung(List<SoSu.Vu> daCo) {
		Map<String, String> m = new HashMap<>();
		for (SoSu.Vu v : daCo) v.noi.forEach((vai, id) -> m.put(id, v.loi.get(vai)));
		return m;
	}

	/** vai -> tên. Nơi đã có tên giữ nguyên; nơi mới bốc theo họ, không trùng; hết tên thì thêm đuôi. */
	private static Map<String, String> datTen(long hat, KichBan.Chung ch, Map<String, SoSu.DiTich> noi, List<SoSu.Vu> daCo) {
		Map<String, String> cu = tenDaDung(daCo), ra = new LinkedHashMap<>();
		Set<String> dung = ConcurrentHashMap.newKeySet();
		dung.addAll(cu.values());
		noi.forEach((vai, d) -> {
			String t = cu.get(d.id);
			if (t == null) {
				List<String> ds = ch.ten().getOrDefault(d.ho, List.of("Phế Tích"));
				int dau = RandomSource.create(tron(tron(hat, "ten"), d.id)).nextInt(ds.size());
				List<String> duoi = List.of("", " Thượng", " Hạ", " Trung", " Ngoài", " Trong");
				for (int i = 0; t == null; i++) {
					String thu = ds.get((dau + i) % ds.size()) + (i / ds.size() < duoi.size() ? duoi.get(i / ds.size()) : " " + i);
					if (dung.add(thu)) t = thu;
				}
			}
			ra.put(vai, t);
		});
		return ra;
	}

	private static String tenHuong(int h) {
		return DqCoSu.huong(Math.sin(h * Math.PI / 4), -Math.cos(h * Math.PI / 4));
	}

	/** Số đếm bằng chữ, 1..999. */
	private static String chu(int n) {
		String[] dv = {"", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"};
		if (n < 10) return dv[n];
		if (n >= 100) return dv[n / 100 % 10] + " trăm" + (n % 100 == 0 ? "" : n % 100 < 10 ? " linh " + dv[n % 10] : " " + chu(n % 100));
		String chuc = n < 20 ? "mười" : dv[n / 10] + " mươi";
		int d = n % 10;
		if (d == 0) return chuc;
		return chuc + " " + (d == 5 ? "lăm" : d == 1 && n > 20 ? "mốt" : dv[d]);
	}

	/** d khối (bội của 100), một ngày đường 200 khối. */
	static String ngayDuong(int d) {
		int nua = d / 100;
		if (nua == 1) return "nửa ngày";
		return chu(nua / 2) + " ngày" + (nua % 2 == 1 ? " rưỡi" : "");
	}

	private static <T> List<T> xao(List<T> ds, RandomSource r) {
		List<T> ra = new ArrayList<>(ds);
		for (int i = ra.size() - 1; i > 0; i--) ra.set(i, ra.set(r.nextInt(i + 1), ra.get(i)));
		return ra;
	}

	/** Trộn ổn định giữa các lần chạy (String.hashCode được đặc tả, bước cuối của splitmix64). */
	static long tron(long h, String s) {
		long z = h * 0x9E3779B97F4A7C15L + s.hashCode();
		z = (z ^ z >>> 30) * 0xbf58476d1ce4e5b9L;
		z = (z ^ z >>> 27) * 0x94d049bb133111ebL;
		return z ^ z >>> 31;
	}
}
