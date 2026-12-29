package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Trọng tài tải chung: cấp suất cho hoạt động nặng, đo thời gian mỗi nhịp, bắt bớt việc khi server quá tải.
 * Công tắc "suattai" tắt: xin gì cũng được, không ai phải nhường, vẫn đếm và đo. Chỉ gọi trên luồng server.
 */
public final class SuatTai {
	/** Đứng trước thì được giữ lâu hơn khi quá tải. */
	public enum Loai { RAID, TRAN_BOSS, VUC, RE, DO_KIEP }

	/** Thẻ suất. duocChay() sai: ngừng thả quái, dừng đồng hồ; không huỷ thưởng, không kết thúc trận. */
	public static final class The {
		private final Loai loai;
		private final String ma;
		private final boolean trongRaid;
		private final BooleanSupplier conSong;
		private boolean daNhuong;

		The(Loai loai, String ma, boolean trongRaid, BooleanSupplier conSong) {
			this.loai = loai;
			this.ma = ma;
			this.trongRaid = trongRaid;
			this.conSong = conSong;
		}

		public Loai loai() {
			return loai;
		}

		public String ma() {
			return ma;
		}

		public boolean duocChay() {
			return trongRaid || !CongTac.bat("suattai") || !dangNhuong(loai);
		}

		/** Thẻ còn trong sổ (chưa trả, chưa bị dọn). */
		public boolean conGiu() {
			return SO.contains(this);
		}
	}

	private static final Logger LOG = LoggerFactory.getLogger("dqchung");
	private static final boolean THU = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final int CUA_SO = 200;
	/** Bao nhiêu nhịp hỏi một lần xem chủ thẻ còn sống không. */
	private static final int NHIP_DON = 20;
	private static final List<The> SO = new ArrayList<>();
	private static final long[] MAU = new long[CUA_SO];
	private static int soMau;
	private static int viTri;
	private static long tong;
	private static int demNhip;
	private static long dauNhip;
	/** Phần cuối nhịp (sự kiện END_SERVER_TICK) của 100 nhịp gần nhất. Game chốt số đo của nó trước sự kiện này nên không thấy việc các hệ làm ở đó. */
	private static final long[] CUOI = new long[100];
	private static final long[] GAN = new long[100];
	private static int viTriCuoi;
	private static long dauCuoi, tongCuoi;
	private static volatile long cuoiNs;
	/** Sau khi server sẵn sàng còn nạp dở nhiều thứ: chừng này mili giây đầu không đưa vào cửa sổ. */
	private static final long CHO_DAU_MS = 30_000;
	private static long choDen;
	private static final long[] XEP = new long[CUA_SO];
	/** Ba bậc nhường: 0 = Rễ và độ kiếp, 1 = Vực, 2 = trận boss. */
	private static final boolean[] NHUONG = new boolean[3];
	private static final int[] YEN = new int[3];

	// cấu hình config/dq-tai.json
	private static int toiDaNang;
	private static final double[] NGUONG = new double[3];
	private static double hoiDuoi;
	private static int hoiNhip;

	static {
		macDinh();
	}

	private SuatTai() {}

	private static void macDinh() {
		toiDaNang = 1;
		NGUONG[0] = 40;
		NGUONG[1] = 42;
		NGUONG[2] = 44;
		hoiDuoi = 2;
		hoiNhip = 100;
	}

	/** Thiếu tệp hay thiếu khoá thì dùng mặc định. */
	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			if (o.has("toiDaHoatDongNang")) toiDaNang = o.get("toiDaHoatDongNang").getAsInt();
			if (o.has("nguongReDoKiepMs")) NGUONG[0] = o.get("nguongReDoKiepMs").getAsDouble();
			if (o.has("nguongVucMs")) NGUONG[1] = o.get("nguongVucMs").getAsDouble();
			if (o.has("nguongTranBossMs")) NGUONG[2] = o.get("nguongTranBossMs").getAsDouble();
			if (o.has("hoiDuoiMs")) hoiDuoi = o.get("hoiDuoiMs").getAsDouble();
			if (o.has("hoiNhip")) hoiNhip = o.get("hoiNhip").getAsInt();
		} catch (IOException | RuntimeException e) {
			LOG.error("[Tai] {} hong, dung mac dinh", tep, e);
			macDinh();
		}
	}

	// ---------- Xin và trả ----------
	/** Xin suất; null = bị từ chối. conSong do hệ xin cung cấp: trả sai thì thẻ bị dọn. */
	public static @Nullable The xin(Loai loai, String ma, BooleanSupplier conSong) {
		if (loai != Loai.RAID && CongTac.bat("suattai") && (dangNhuong(loai) || SO.stream().filter(t -> t.loai != Loai.RAID && !t.trongRaid).count() >= toiDaNang)) return null;
		return them(new The(loai, ma, false, conSong));
	}

	/** Cho hệ chỉ đếm (chưa biết chờ): bị từ chối thì ghi log nhưng vẫn vào sổ, để hệ xin sau thấy đúng tải. */
	public static The dem(Loai loai, String ma, BooleanSupplier conSong) {
		The t = xin(loai, ma, conSong);
		if (t != null) return t;
		LOG.info("[Tai] {} {} bi tu choi suat, he nay chi dem nen van chay", loai, ma);
		return them(new The(loai, ma, false, conSong));
	}

	/** Trận boss. Boss do raid gọi (goiQuaApi và đang có raid) đi theo raid: không chiếm suất, không nhường. */
	public static The demBoss(String ma, boolean goiQuaApi, BooleanSupplier conSong) {
		if (goiQuaApi && SO.stream().anyMatch(t -> t.loai == Loai.RAID)) return them(new The(Loai.TRAN_BOSS, ma, true, conSong));
		return dem(Loai.TRAN_BOSS, ma, conSong);
	}

	private static The them(The t) {
		SO.add(t);
		return t;
	}

	/** Trả suất. null, thẻ đã trả hay thẻ lạ đều bỏ qua. */
	public static void tra(@Nullable The t) {
		SO.remove(t);
	}

	/** Số thẻ loại này đang nằm trong sổ; chỉ đọc. */
	public static int soDangGiu(Loai loai) {
		return (int) SO.stream().filter(t -> t.loai == loai).count();
	}

	// ---------- Đo ----------
	private static boolean dangNhuong(Loai l) {
		return switch (l) {
			case RAID -> false;
			case TRAN_BOSS -> NHUONG[2];
			case VUC -> NHUONG[1];
			case RE, DO_KIEP -> NHUONG[0];
		};
	}

	/** Thời gian trung bình một nhịp, gồm cả việc các hệ làm ở cuối nhịp. Dùng số này để quyết định bớt tải; gọi từ luồng nào cũng được. */
	public static long nhipNs(MinecraftServer s) {
		return s.getAverageTickTimeNanos() + cuoiNs;
	}

	/** Độ dài của tối đa 100 nhịp gần nhất, gồm cả việc cuối nhịp, xếp tăng dần. Luồng nào đọc cũng được: chỉ để hiển thị. */
	public static long[] nhipGanDay() {
		return Arrays.stream(GAN.clone()).filter(v -> v > 0).sorted().toArray();
	}

	static void cuoi(long ns) {
		tongCuoi += ns - CUOI[viTriCuoi];
		CUOI[viTriCuoi] = ns;
		viTriCuoi = (viTriCuoi + 1) % CUOI.length;
		cuoiNs = tongCuoi / CUOI.length;
	}

	static double trungBinhMs() {
		return soMau == 0 ? 0 : tong / 1e6 / soMau;
	}

	/**
	 * Trung bình sau khi bỏ 5 % nhịp dài nhất, là số dùng để quyết định nhường: một nhịp vài giây (lưu thế giới, nạp chunk)
	 * không được làm cả cửa sổ 200 nhịp thành "quá tải".
	 */
	static double trungBinhCatMs() {
		if (soMau == 0) return 0;
		System.arraycopy(MAU, 0, XEP, 0, soMau);
		Arrays.sort(XEP, 0, soMau);
		int giu = soMau - soMau / 20;
		long t = 0;
		for (int i = 0; i < giu; i++) t += XEP[i];
		return t / 1e6 / giu;
	}

	static void sanSang(long bayGio) {
		choDen = bayGio + CHO_DAU_MS;
	}

	static boolean conCho(long bayGio) {
		return bayGio < choDen;
	}

	static double p95Ms() {
		if (soMau == 0) return 0;
		long[] a = Arrays.copyOf(MAU, soMau);
		Arrays.sort(a);
		return a[(int) Math.ceil(soMau * 0.95) - 1] / 1e6;
	}

	/** Cuối một nhịp dài ns nano giây. */
	static void nhip(long ns) {
		nhip(ns, Util.getMillis());
	}

	static void nhip(long ns, long bayGio) {
		if (!conCho(bayGio)) {
			tong += ns - MAU[viTri];
			MAU[viTri] = ns;
			viTri = (viTri + 1) % CUA_SO;
			if (soMau < CUA_SO) soMau++;
			// cửa sổ chưa đầy thì chưa xét: vài nhịp nặng đầu tiên không được làm ai nhường
			if (soMau == CUA_SO) xetBac();
		}
		if (++demNhip % NHIP_DON == 0) don();
		for (The t : SO) {
			boolean n = !t.duocChay();
			if (n && !t.daNhuong) LOG.info("[Tai] {} {} phai nhuong, trung binh {} ms", t.loai, t.ma, String.format(Locale.ROOT, "%.1f", trungBinhCatMs()));
			t.daNhuong = n;
		}
	}

	private static void xetBac() {
		double tb = trungBinhCatMs();
		for (int i = 0; i < NHUONG.length; i++) {
			if (tb > NGUONG[i]) {
				NHUONG[i] = true;
				YEN[i] = 0;
			} else if (NHUONG[i]) {
				if (tb > NGUONG[i] - hoiDuoi) YEN[i] = 0;
				else if (++YEN[i] >= hoiNhip) NHUONG[i] = false;
			}
		}
	}

	private static void don() {
		SO.removeIf(t -> {
			try {
				if (t.conSong.getAsBoolean()) return false;
				LOG.info("[Tai] don the {} {}: hoat dong khong con", t.loai, t.ma);
			} catch (RuntimeException e) {
				LOG.error("[Tai] the {} {} hoi con song bi loi, bo the", t.loai, t.ma, e);
			}
			return true;
		});
	}

	private static void xoaDo() {
		Arrays.fill(MAU, 0);
		Arrays.fill(NHUONG, false);
		Arrays.fill(YEN, 0);
		soMau = 0;
		viTri = 0;
		tong = 0;
		demNhip = 0;
	}

	// ---------- Đăng ký ----------
	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> doc(FabricLoader.getInstance().getConfigDir().resolve("dq-tai.json")));
		ServerLifecycleEvents.SERVER_STARTED.register(s -> sanSang(Util.getMillis()));
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			SO.clear();
			xoaDo();
			DemMs.quen();
		});
		// đầu nhịp trước mọi mod, cuối nhịp sau mọi mod: việc các hệ làm ở END_SERVER_TICK cũng phải được tính
		Identifier dau = Identifier.fromNamespaceAndPath("dqchung", "do_dau");
		Identifier cuoi = Identifier.fromNamespaceAndPath("dqchung", "do_cuoi");
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(dau, Event.DEFAULT_PHASE);
		ServerTickEvents.END_SERVER_TICK.register(dau, s -> dauCuoi = System.nanoTime());
		ServerTickEvents.START_SERVER_TICK.addPhaseOrdering(dau, Event.DEFAULT_PHASE);
		ServerTickEvents.START_SERVER_TICK.register(dau, s -> dauNhip = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, cuoi);
		ServerTickEvents.END_SERVER_TICK.register(cuoi, s -> {
			long nay = System.nanoTime();
			cuoi(nay - dauCuoi);
			if (dauNhip != 0) {
				GAN[viTriCuoi] = nay - dauNhip;
				nhip(nay - dauNhip);
			}
			DemMs.nhip();
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tai")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(c -> {
				for (String dong : baoCao()) c.getSource().sendSuccess(() -> DqChung.hien(dong, ChatFormatting.GRAY), false);
				return 1;
			})));
		TuKiemTai.khoiDong();
	}

	private static List<String> baoCao() {
		List<String> ra = new ArrayList<>();
		ra.add(String.format(Locale.ROOT, "Nhịp: trung bình thô %.1f ms, trung bình cắt đuôi %.1f ms (dùng để quyết định nhường), p95 %.1f ms (%d nhịp), riêng cuối nhịp %.2f ms. Công tắc suattai: %s.", trungBinhMs(), trungBinhCatMs(), p95Ms(), soMau, cuoiNs / 1e6, CongTac.bat("suattai") ? "bật" : "tắt"));
		ra.add("Thẻ: " + (SO.isEmpty() ? "không có" : String.join(", ", SO.stream().map(t -> t.loai + " " + t.ma + (t.trongRaid ? " (theo raid)" : "") + (t.duocChay() ? "" : " (đang nhường)")).toList())));
		List<String> bac = Arrays.stream(Loai.values()).filter(SuatTai::dangNhuong).map(Loai::name).toList();
		ra.add("Bậc đang nhường: " + (bac.isEmpty() ? "không có" : String.join(", ", bac) + (CongTac.bat("suattai") ? "" : " (công tắc tắt nên chưa áp dụng)")));
		for (Map.Entry<String, Double> e : DemMs.bang().entrySet()) ra.add(String.format(Locale.ROOT, "%s: %.3f ms/nhịp", e.getKey(), e.getValue()));
		return ra;
	}

	// ---------- Lối riêng của bài thử ----------
	/** Cất sổ, số đo, cấu hình; bắt đầu trắng với cấu hình mặc định. Gọi hàm trả về để đặt lại như cũ. */
	static Runnable thuBatDau() {
		if (!THU) throw new IllegalStateException("chi dung cho bai thu");
		List<The> so = List.copyOf(SO);
		long[] mau = MAU.clone();
		boolean[] nhuong = NHUONG.clone();
		int[] yen = YEN.clone();
		double[] nguong = NGUONG.clone();
		long t = tong;
		int n = soMau, v = viTri, d = demNhip, toiDa = toiDaNang, hn = hoiNhip;
		double hd = hoiDuoi;
		long cho = choDen;
		choDen = 0;
		SO.clear();
		xoaDo();
		macDinh();
		return () -> {
			SO.clear();
			SO.addAll(so);
			System.arraycopy(mau, 0, MAU, 0, CUA_SO);
			System.arraycopy(nhuong, 0, NHUONG, 0, NHUONG.length);
			System.arraycopy(yen, 0, YEN, 0, YEN.length);
			System.arraycopy(nguong, 0, NGUONG, 0, NGUONG.length);
			tong = t;
			soMau = n;
			viTri = v;
			demNhip = d;
			toiDaNang = toiDa;
			hoiNhip = hn;
			hoiDuoi = hd;
			choDen = cho;
		};
	}

	/** Đổ đầy cửa sổ bằng một số đo giả, chưa xét bậc. */
	static void thuDien(double ms) {
		if (!THU) throw new IllegalStateException("chi dung cho bai thu");
		Arrays.fill(MAU, (long) (ms * 1e6));
		soMau = CUA_SO;
		tong = MAU[0] * CUA_SO;
	}

	/** Trả sổ đo về trắng, không đụng sổ thẻ. */
	static void thuXoaDo() {
		if (!THU) throw new IllegalStateException("chi dung cho bai thu");
		xoaDo();
	}

	static String thuTrangThai() {
		return "cua so " + soMau + "/" + CUA_SO + " nhip, tran " + toiDaNang + " suat, dang giu " + SO.size() + " the";
	}

	static int soThe() {
		return SO.size();
	}
}
