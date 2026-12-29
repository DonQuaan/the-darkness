package dqmay;

import dqchung.CongTac;
import dqchung.DungMay;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Công tắc tổng và tự bảo vệ khi lag. Phần tắt hết và nghỉ tới sáng theo công tắc "g5.may". */
final class Canh {
	/** Chỉ bộ tự kiểm đặt: mspt giả. */
	static double giaMspt = -1;
	/** Máy bị ngắt gần nhất, cho bộ tự kiểm xem thứ tự. */
	static final StringBuilder nhatKy = new StringBuilder();
	/** Chỉ bộ tự kiểm đặt: giờ giả, mili giây. */
	static long giaGio = -1;
	/** Số giây đã quá tải, đã êm, đã nặng hẳn. Cộng dồn rồi trừ dần chứ không về 0 ngay: tải thật nhấp nhô quanh ngưỡng. */
	private static double qua, em, nang;
	private static long lanTick, lanGat;
	private static double msGiua;
	/** Người đứng trong chừng này khối quanh chỗ đứng là máy không cần gạt đang chạy (lồng quái dừng khi xa quá 16). */
	private static final double GAN = 16;

	private Canh() {}

	static double mspt(MinecraftServer s) {
		return giaMspt >= 0 ? giaMspt : msGiua;
	}

	/**
	 * Trung vị 100 tick gần nhất: mười người cùng vào một lúc làm vài tick rất dài, trung bình vọt lên còn trung vị thì không. Nặng kiểu
	 * tick nhẹ xen tick rất nặng thì trung vị không thấy, nên lấy thêm 70% trung bình làm mức thấp nhất.
	 */
	static double giua(long[] ns) {
		long[] a = ns.clone();
		Arrays.sort(a);
		return Math.max(a[a.length / 2], Arrays.stream(a).average().orElse(0) * 0.7) / 1e6;
	}

	static ServerLevel chieu(MinecraftServer s, String c) {
		return s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(c)));
	}

	/** true/false = cần gạt đang bật/tắt; null = không có công tắc, chunk chưa nạp hoặc cần gạt đã mất. */
	static Boolean dangBat(MinecraftServer s, So.May m) {
		BlockPos p = m.cong();
		ServerLevel w = chieu(s, m.chieu);
		if (p == null || w == null || !w.getChunkSource().hasChunk(p.getX() >> 4, p.getZ() >> 4)) return null;
		BlockState b = w.getBlockState(p);
		return b.getBlock() instanceof LeverBlock ? b.getValue(LeverBlock.POWERED) : null;
	}

	/** Gạt như người chơi. Trả về lỗi, null nếu được. */
	static String gat(MinecraftServer s, So.May m, boolean bat) {
		if (!"xong".equals(m.trangThai)) return "may chua dat xong";
		Boolean dang = dangBat(s, m);
		if (dang == null && m.congTac != null && Mau.chayXa(m.ten) && chieu(s, m.chieu) != null) { // máy chạy xa thì gạt từ xa cũng được
			chieu(s, m.chieu).getChunk(m.congTac[0] >> 4, m.congTac[2] >> 4);
			dang = dangBat(s, m);
		}
		if (dang == null) return m.congTac == null ? "may khong co cong tac" : "chunk chua nap hoac mat can gat";
		if (dang != bat) {
			ServerLevel w = chieu(s, m.chieu);
			BlockState b = w.getBlockState(m.cong());
			((LeverBlock) b.getBlock()).pull(b, w, m.cong(), null);
		}
		m.bat = bat; // chunk có thể nhả ngay sau đó, LongQuai hỏi lại thì không đọc được cần nữa
		return null;
	}

	/** Số thứ tự của "tối" hiện tại: đổi lúc 6 giờ sáng giờ Việt Nam (UTC+7, lùi 6 giờ là UTC+1). */
	static long toi() {
		return toi(giaGio >= 0 ? giaGio : System.currentTimeMillis());
	}

	static long toi(long ms) {
		return Math.floorDiv(ms + 3_600_000L, 86_400_000L);
	}

	/** Bị ngắt từ hai lần trong tối nay: không tự bật lại nữa. */
	static boolean nghiToiSang(So.May m) {
		return CongTac.bat("g5.may") && m.soNgat >= 2 && m.toiNgat == toi();
	}

	/** Có người chơi (không phải khán giả) đứng gần chỗ đứng; mẫu không khai chỗ đứng thì gần hộp máy. */
	static boolean coNguoi(MinecraftServer s, So.May m) {
		ServerLevel w = chieu(s, m.chieu);
		if (w == null) return false;
		for (ServerPlayer p : w.players()) if (!p.isSpectator() && gan(m, p)) return true;
		return false;
	}

	private static boolean gan(So.May m, ServerPlayer p) {
		return (m.cho != null ? p.distanceToSqr(m.cho[0] + 0.5, m.cho[1], m.cho[2] + 0.5) : cach(m, p)) <= GAN * GAN;
	}

	/** Bình phương khoảng cách từ người chơi tới hộp máy. */
	private static double cach(So.May m, ServerPlayer p) {
		double dx = Math.max(0, Math.max(m.x - p.getX(), p.getX() - m.x - m.dx)), dy = Math.max(0, Math.max(m.y - p.getY(), p.getY() - m.y - m.dy)), dz = Math.max(0, Math.max(m.z - p.getZ(), p.getZ() - m.z - m.dz));
		return dx * dx + dy * dy + dz * dz;
	}

	static void datLai() {
		qua = em = nang = 0;
		lanTick = lanGat = 0;
		nhatKy.setLength(0);
	}

	/** Ai đang đứng ở máy đang chạy, chia theo máy cần hay không cần quái tự nhiên; đứng giữa hai máy thì tính là cần. */
	static void dungMay(MinecraftServer s) {
		Set<ServerPlayer> it = new HashSet<>(), du = new HashSet<>();
		if (CongTac.bat("g5.itquai")) for (So.May m : So.may.values()) {
			if (!"xong".equals(m.trangThai) || m.congTac != null && !Boolean.TRUE.equals(dangBat(s, m))) continue;
			ServerLevel w = chieu(s, m.chieu);
			if (w != null) for (ServerPlayer p : w.players()) if (!p.isSpectator() && gan(m, p)) (Mau.canQuai(m.ten) ? du : it).add(p);
		}
		it.removeAll(du);
		DungMay.dat(it, du);
	}

	private static double dem(boolean tang, double co, double dt, double tran) {
		return Math.clamp(tang ? co + dt : co - dt, 0, tran);
	}

	static void tick(MinecraftServer s) {
		if (s.getTickCount() % 10 == 0) {
			msGiua = giua(s.getTickTimesNanos());
			dungMay(s);
		}
		long nay = System.nanoTime();
		double dt = lanTick == 0 ? 0 : Math.min((nay - lanTick) / 1e9, 1); // một tick khựng rất lâu cũng chỉ tính một giây
		lanTick = nay;
		if (So.may.isEmpty() || Viec.dang != null) {
			qua = em = nang = 0; // lag do đang đặt máy không tính
			return;
		}
		double ms = mspt(s);
		qua = dem(ms > CauHinh.msptNgat, qua, dt, CauHinh.giayQuaTai);
		em = dem(ms < CauHinh.msptBatLai, em, dt, CauHinh.giayOnDinh);
		nang = dem(ms > CauHinh.msptNgatHet && CongTac.bat("g5.may"), nang, dt, CauHinh.giayNgatHet);
		if (s.getTickCount() % 20 == 0) for (So.May m : So.may.values()) if (m.ngatLag && Boolean.TRUE.equals(dangBat(s, m))) { // người chơi tự bật lại
			m.ngatLag = false;
			So.luu();
		}
		if (nang >= CauHinh.giayNgatHet) { // nặng quá: không đợi nhịp từng máy
			nang = 0;
			for (So.May m : So.may.values()) if ("xong".equals(m.trangThai) && Boolean.TRUE.equals(dangBat(s, m)) && doi(s, m, false, ms)) lanGat = nay;
			return;
		}
		if (nay - lanGat < CauHinh.giayGiua * 1e9) return;
		boolean ngat = qua >= CauHinh.giayQuaTai && ms > CauHinh.msptNgat;
		if (!ngat && em < CauHinh.giayOnDinh) return;
		Comparator<So.May> theoNang = Comparator.comparingDouble(m -> m.msptThem);
		var chon = So.may.values().stream()
			.filter(m -> "xong".equals(m.trangThai) && (ngat ? Boolean.TRUE.equals(dangBat(s, m)) : m.ngatLag && ms + m.msptThem < CauHinh.msptBatLai && !nghiToiSang(m) && Boolean.FALSE.equals(dangBat(s, m))))
			.sorted(ngat ? theoNang.reversed() : theoNang).findFirst().orElse(null);
		if (chon == null || !doi(s, chon, !ngat, ms)) return;
		lanGat = nay;
		if (!ngat) em = Math.max(0, em - 30); // máy vừa bật chưa chạy hết công suất: êm thêm nửa phút rồi mới bật máy kế
	}

	/** Bộ canh ngắt (bat = false) hoặc bật lại một máy; false nếu không gạt được. */
	private static boolean doi(MinecraftServer s, So.May m, boolean bat, double ms) {
		if (gat(s, m, bat) != null) return false;
		m.ngatLag = !bat;
		if (!bat) {
			long t = toi();
			if (m.toiNgat != t) {
				m.toiNgat = t;
				m.soNgat = 0;
			}
			m.soNgat++;
			em = 0; // êm tính lại từ lần ngắt này, không lấy phần êm dồn từ trước lúc nặng
		}
		So.luu();
		nhatKy.append(bat ? "+" : "-").append(m.id).append(' ');
		DqMay.LOG.info("[May] {} may {} ({}), mspt {}, lan ngat trong toi {}", bat ? "bat lai" : "ngat", m.id, m.ten, Math.round(ms), m.soNgat);
		String ten = "«" + Mau.tenHien(m.ten) + "»";
		bao(s, m, bat ? "Server đã mượt, máy " + ten + " chạy lại."
			: nghiToiSang(m) ? "Server nặng nhiều lần, máy " + ten + " nghỉ tới 6 giờ sáng."
			: "Server đang nặng nên máy " + ten + " tạm tắt. Hết nặng máy tự chạy lại.");
		return true;
	}

	private static void bao(MinecraftServer s, So.May m, String cau) {
		ServerLevel w = chieu(s, m.chieu);
		double r = CauHinh.banKinhBao;
		for (ServerPlayer p : w.players()) {
			if (cach(m, p) <= r * r) p.sendSystemMessage(Component.literal(cau).withStyle(t -> t.withColor(ChatFormatting.YELLOW).withInsertion("qt:hien")));
		}
	}
}
