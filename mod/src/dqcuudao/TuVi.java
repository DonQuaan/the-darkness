package dqcuudao;

import dqchung.CongTac;
import dqchung.DungMay;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Cửa cộng điểm duy nhất. Dữ liệu nằm trong HoSo với khoá "cuudao.*", chỉ ghi cho người đã khai mở.
 * Điểm cộng vào bộ đệm RAM, DqCuuDao xả mỗi giây.
 */
final class TuVi {
	static final String KHOA_MO = "cuudao.mo", KHOA_DIEM = "cuudao.d.";
	/** Loại độ tươi bắt đầu bằng tiền tố này (boss, raid) dùng ngưỡng NGUONG_BOSS. */
	static final String LOAI_BOSS = "boss:";
	/** Loại độ tươi chung của mọi thứ đá. */
	static final String LOAI_DA = "da";
	private static final int NGUONG_BOSS = 600;
	private static final double TRAN_TICH = 2;

	private static final Set<UUID> DA_MO = new HashSet<>();
	private static final Map<UUID, double[]> CHO = new HashMap<>();
	/** Hệ số bắt kịp, đọc lại mỗi phút. */
	private static final Map<UUID, Double> BAT_KIP = new HashMap<>();

	/** Bài thử tráo hệ số bắt kịp và hệ số của huyệt cùng chân ý; null = đo thật. */
	static @Nullable Double batKipThu, nhanThu;
	/** Gọi khi một Đạo vừa lên cấp; lát màn hình gán. */
	static BiConsumer<ServerPlayer, Dao> khiLenCap = (p, d) -> {};

	private TuVi() {}

	static boolean daMo(ServerPlayer p) {
		return DA_MO.contains(p.getUUID());
	}

	/** Đọc lại dấu khai mở từ hồ sơ (chỉ đọc). */
	static void nap(ServerPlayer p) {
		if (HoSo.docSo(p, KHOA_MO) > 0) DA_MO.add(p.getUUID());
		else DA_MO.remove(p.getUUID());
	}

	static boolean khaiMo(ServerPlayer p) {
		if (!CongTac.bat("cuudao")) return false;
		if (HoSo.docSo(p, KHOA_MO) > 0) {
			DA_MO.add(p.getUUID());
			return false;
		}
		Map<Dao, Double> bu = BuGio.tinh(p);
		HoSo.ghiSo(p, KHOA_MO, HoSo.phut(p) + 1);
		bu.forEach((d, v) -> {
			if (v > 0) HoSo.ghiThuc(p, KHOA_DIEM + d.ma, v);
		});
		DA_MO.add(p.getUUID());
		NgheStat.dangBat = true;
		return true;
	}

	private static boolean biChan(ServerPlayer p) {
		return !CongTac.bat("cuudao") || !daMo(p) || p instanceof FakePlayer || TreoMay.dangTreo(p) || p.isCreative() || p.isSpectator() || Guc.dangGuc(p);
	}

	/** goc: điểm gốc; loai: khoá độ tươi; mienTran: boss, raid, rương. Trả số thật được cộng. */
	static double cong(ServerPlayer p, Dao d, String loai, double goc, boolean mienTran) {
		return them(p, d, loai, goc, mienTran, false);
	}

	/** Điểm Sát Phạt từ quái; long_ = quái lồng (không nhân chồng với hệ số máy). */
	static double congQuai(ServerPlayer p, String loai, double goc, boolean long_) {
		return them(p, Dao.SATPHAT, loai, goc, false, long_);
	}

	private static double them(ServerPlayer p, Dao d, String loai, double goc, boolean mienTran, boolean long_) {
		if (!(goc > 0) || !Double.isFinite(goc) || biChan(p)) return 0;
		UUID id = p.getUUID();
		double may = long_ || DungMay.itQuai(p) || DungMay.canQuai(p) ? CauHinh.heSoMay : 1;
		double tuoi = DoTuoi.heSo(id, d, loai, nguong(p, d, loai));
		DoTuoi.met(id, d, loai, goc);
		double v = goc * may * tuoi;
		if (!mienTran) v = DoTuoi.kepTran(id, d, v, DoTuoi.nhipThu != null ? DoTuoi.nhipThu.getAsLong() : p.level().getServer().getTickCount());
		double batKip = batKipThu != null ? batKipThu : BAT_KIP.computeIfAbsent(id, k -> HoSo.heSoBatKip(p));
		double nhan = nhanThu != null ? nhanThu : (d == Dao.PHUKHI && Huyet.mo(p, d, 3) ? 1.25 : 1) * ChanY.nhanDiem(p, d);
		v *= Math.min(TRAN_TICH, batKip * nhan);
		if (!(v > 0)) return 0;
		int cu = cap(p, d);
		CHO.computeIfAbsent(id, k -> new double[Dao.values().length])[d.ordinal()] += v;
		if (cap(p, d) > cu) khiLenCap.accept(p, d);
		return v;
	}

	/** Ngưỡng tươi của một loại, đã tính huyệt "tươi +50 %". */
	static double nguong(ServerPlayer p, Dao d, String loai) {
		if (loai.startsWith(LOAI_BOSS)) return NGUONG_BOSS;
		double n = switch (d) {
			case VIENDU, NGUAN, NGUTHU, PHUKHI -> CauHinh.nguongIt;
			case KHAISON -> loai.equals(LOAI_DA) ? CauHinh.nguongDa : CauHinh.nguong;
			default -> CauHinh.nguong;
		};
		int huyet = switch (d) {
			case DIENVIEN, HOATHUC, PHUKHI -> 1;
			case NGUTHU -> 3;
			default -> 0;
		};
		return huyet > 0 && Huyet.mo(p, d, huyet) ? n * 1.5 : n;
	}

	/** HoSo cộng bộ đệm. */
	static double diem(ServerPlayer p, Dao d) {
		double[] c = CHO.get(p.getUUID());
		return HoSo.docThuc(p, KHOA_DIEM + d.ma) + (c == null ? 0 : c[d.ordinal()]);
	}

	static int cap(ServerPlayer p, Dao d) {
		return Dao.cap(diem(p, d));
	}

	static double tong(ServerPlayer p) {
		double t = 0;
		for (Dao d : Dao.values()) t += diem(p, d);
		return t;
	}

	/** Ghi bộ đệm xuống HoSo; hệ đang tắt thì vứt. */
	static void xa(ServerPlayer p) {
		double[] c = CHO.remove(p.getUUID());
		// hồ sơ vừa bị nhập đè bằng bản chưa khai mở (chưa tới nhịp giây) thì không ghi điểm đệm vào đó
		if (c == null || !CongTac.bat("cuudao") || HoSo.docSo(p, KHOA_MO) <= 0) return;
		for (Dao d : Dao.values()) {
			if (c[d.ordinal()] > 0) HoSo.ghiThuc(p, KHOA_DIEM + d.ma, HoSo.docThuc(p, KHOA_DIEM + d.ma) + c[d.ordinal()]);
		}
	}

	/** Quản trị đặt lại điểm: bỏ phần đang đệm của Đạo đó. */
	static void dat(ServerPlayer p, Dao d, double diem) {
		double[] c = CHO.get(p.getUUID());
		if (c != null) c[d.ordinal()] = 0;
		HoSo.ghiThuc(p, KHOA_DIEM + d.ma, diem);
	}

	static void docLaiBatKip(UUID id) {
		BAT_KIP.remove(id);
	}

	static boolean coAiMo(List<ServerPlayer> ds) {
		for (ServerPlayer p : ds) if (daMo(p)) return true;
		return false;
	}

	static void quen(UUID id) {
		DA_MO.remove(id);
		CHO.remove(id);
		BAT_KIP.remove(id);
	}

	static void vutBoDem() {
		CHO.clear();
	}

	static void xoaHet() {
		DA_MO.clear();
		CHO.clear();
		BAT_KIP.clear();
	}

	/** Cho câu báo của lệnh quản trị. */
	static String tomTat(ServerPlayer p) {
		StringBuilder t = new StringBuilder("khai mở phút " + HoSo.docSo(p, KHOA_MO) + ", cảnh " + HoSo.docSo(p, "cuudao.canh"));
		for (Dao d : Dao.values()) t.append(", ").append(d.ma).append(' ').append(Math.round(diem(p, d) * 100) / 100.0);
		return t.toString();
	}
}
