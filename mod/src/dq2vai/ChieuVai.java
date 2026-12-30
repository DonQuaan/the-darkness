package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.Chu;
import dq2nen.Kho2;
import dq2nen.Khoi2;
import dq2nen.Nhip2;
import dq2nen.loi.HoiChieu;
import dq2nen.loi.Json2;
import dq2nen.loi.LuatDon;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/** Bấm chiêu của vai: chọn chiêu theo dáng và nhánh, hồi chiêu, trừ vạch. Phím F và lệnh /vai chieu cùng đi qua bam(). */
public final class ChieuVai {
	enum Nut { A, B, CUOI }

	public interface DaDung {
		/** maChieu: mã trong "chieu" của tệp vai, hoặc "tuyet_ky". */
		void chay(ServerPlayer p, String maVai, String maChieu);
	}

	/** Hệ khác nhân vào thời gian hồi (tinh thông, phước): 0,9 là hồi nhanh hơn 10 %. Tích bị ép trong [0,5; 1,5]. */
	public static final List<ToDoubleFunction<ServerPlayer>> HE_HOI = new CopyOnWriteArrayList<>();
	/** Gọi sau mỗi chiêu ra được. */
	public static final List<DaDung> DA_DUNG = new CopyOnWriteArrayList<>();
	/** Trước bậc VII và với món không theo nhánh nào. */
	static final double CHUA_CHON_NHANH = 0.7;
	private static final String[] LA_MA = {"0", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"};
	private static final HoiChieu HOI = new HoiChieu();
	/** Ai vừa xin miễn hồi cho chiêu đang ra; chỉ sống trong một lần bấm. */
	private static final Set<UUID> MIEN_HOI = new HashSet<>();

	private ChieuVai() {}

	// ---- phần tính, không đụng game ----

	/** xRot của game: âm là nhìn lên. Ngồi luôn là nhánh b, để người bắn quái bay vẫn chọn được chiêu khi vạch đầy. */
	static Nut chonNut(boolean ngoi, float xRot, double vach, int bac) {
		if (ngoi) return Nut.B;
		return bac >= SoVai.BAC_TUYET_KY && vach >= SoVai.VACH_DAY && xRot < -60 ? Nut.CUOI : Nut.A;
	}

	/** Hiệu quả của chiêu nhánh này khi cầm món bậc, nhánh kia; 0 là không dùng được. */
	static double hieuQua(int bac, String nhanhMon, String nhanhChieu) {
		if (bac >= 12) return 1;
		if (bac < 7 || nhanhMon.isEmpty()) return CHUA_CHON_NHANH;
		return nhanhMon.equals("hop") || nhanhMon.equals(nhanhChieu) ? 1 : 0;
	}

	/** Chiêu của một nhánh trong tệp vai, null khi tệp thiếu. */
	static @Nullable JsonObject chieu(JsonObject vai, String nhanh) {
		return Json2.ds(vai, "chieu").stream().filter(c -> Json2.chu(c, "nhanh", "").equals(nhanh)).findFirst().orElse(null);
	}

	static int hoi(int goc, double he) {
		return Math.max(10, (int) Math.round(goc * (Double.isFinite(he) ? LuatDon.kep(he, 0.5, 1.5) : 1)));
	}

	/** Rút phần hồi còn lại của một chiêu; trả số tick rút được. */
	static int bot(HoiChieu hoi, String khoa, int nay, double phan) {
		int tick = (int) Math.round(hoi.con(khoa, nay) * Math.clamp(phan, 0, 1));
		if (tick > 0) hoi.bot(khoa, nay, tick);
		return tick;
	}

	static int giay(int tick) {
		return Math.max(0, Math.ceilDiv(tick, 20));
	}

	/** "1", "2", "cuoi" (nhận cả a, b); null khi gõ khác. */
	static @Nullable Nut docNut(String chu) {
		return switch (chu) {
			case "1", "a" -> Nut.A;
			case "2", "b" -> Nut.B;
			case "cuoi", "3" -> Nut.CUOI;
			default -> null;
		};
	}

	static String laMa(int bac) {
		return LA_MA[Math.min(12, Math.max(0, bac))];
	}

	static String tenTuyetKy(JsonObject vai) {
		return vai.get("tuyet_ky") instanceof JsonObject o ? Json2.chu(o, "ten", "Tuyệt kỹ") : "Tuyệt kỹ";
	}

	// ---- phần đụng game ----

	/** Phím đổi tay. true: đã dùng phím, game không đổi tay. Vai chưa có chiêu thì trả phím lại cho game. */
	static boolean phimF(ServerPlayer p) {
		DqVai.Cam c = DqVai.cam(p);
		if (c == null || c.lop() == null) return false;
		bam(p, c, chonNut(p.isShiftKeyDown(), p.getXRot(), SoVai.vach(p), c.bac()));
		return true;
	}

	static void lenh(ServerPlayer p, String chu) {
		Nut n = docNut(chu);
		DqVai.Cam c = DqVai.cam(p);
		if (n == null) Chu.chat(p, "Gõ /vai chieu 1, /vai chieu 2 hoặc /vai chieu cuoi.", ChatFormatting.YELLOW);
		else if (c == null) Chu.chat(p, DqVai.ma(p).isEmpty() ? "Bạn chưa nhận vai nào. Gõ /vai để xem." : "Cầm vũ khí của vai " + DqVai.ten(DqVai.ma(p)) + " trên tay chính rồi thử lại.", ChatFormatting.YELLOW);
		else if (c.lop() == null) Chu.chat(p, "Vai " + DqVai.ten(c.vai()) + " chưa mở chiêu.", ChatFormatting.YELLOW);
		else bam(p, c, n);
	}

	private static void bam(ServerPlayer p, DqVai.Cam c, Nut n) {
		if (n == Nut.CUOI) cuoi(p, c);
		else nhanh(p, c, n == Nut.A ? "a" : "b");
	}

	private static void nhanh(ServerPlayer p, DqVai.Cam c, String nhanh) {
		JsonObject ch = chieu(c.duLieu(), nhanh);
		if (ch == null) {
			tuChoi(p, "Vai này chưa có chiêu ở nhánh đó.");
			return;
		}
		String ma = Json2.chu(ch, "ma", ""), ten = Json2.chu(ch, "ten", ma);
		double hq = hieuQua(c.bac(), c.nhanh(), nhanh);
		if (hq <= 0) {
			tuChoi(p, "Món này theo nhánh kia, không dùng được " + ten + ". " + (nhanh.equals("b") ? "Bấm F khi đang đứng." : "Ngồi rồi bấm F."));
			return;
		}
		String khoa = khoa(p, c.vai(), ma);
		int nay = Nhip2.tick(), con = HOI.con(khoa, nay);
		if (con > 0) {
			tuChoi(p, ten + " còn hồi " + giay(con) + " giây");
			return;
		}
		// hiện tên trước khi ra chiêu: lớp vai muốn nói rõ hơn (thiếu mục tiêu, bạn ở xa) thì dòng của nó thay dòng này
		Chu.nhanh(p, ten, ChatFormatting.AQUA);
		if (!raChieu(p, c.vai(), ma, Json2.nguyen(ch, "hoi", 200), () -> c.lop().chieu(DqVai.luot(p, c, hq), ma))) tieng(p, false);
	}

	/** Gọi chiêu của lớp vai; ra được thì bắt đầu hồi (trừ khi chiêu xin miễn) và báo cho DA_DUNG. */
	static boolean raChieu(ServerPlayer p, String vai, String ma, int hoiGoc, Supplier<Boolean> chieu) {
		MIEN_HOI.remove(p.getUUID());
		boolean duoc = DqVai.goi(vai, "ra chieu " + ma, false, chieu), mien = MIEN_HOI.remove(p.getUUID());
		if (!duoc) return false;
		if (!mien) {
			double he = 1;
			for (var f : HE_HOI) he *= heHoi(f, p);
			HOI.dung(khoa(p, vai, ma), Nhip2.tick(), hoi(hoiGoc, he));
		}
		bao(p, vai, ma);
		return true;
	}

	/** Lớp vai gọi trong chieu() rồi trả true: chiêu đã ra, được đếm như thường nhưng dùng lại được ngay. */
	static void mienHoi(ServerPlayer p) {
		MIEN_HOI.add(p.getUUID());
	}

	private static double heHoi(ToDoubleFunction<ServerPlayer> f, ServerPlayer p) {
		try {
			double h = f.applyAsDouble(p);
			return Double.isFinite(h) && h > 0 ? h : 1;
		} catch (RuntimeException e) {
			Khoi2.LOG.error("[Vai] loi khi tinh he so hoi chieu", e);
			return 1;
		}
	}

	private static void cuoi(ServerPlayer p, DqVai.Cam c) {
		String ten = tenTuyetKy(c.duLieu());
		if (c.bac() < SoVai.BAC_TUYET_KY) {
			tuChoi(p, ten + " cần vũ khí từ bậc V, món này mới bậc " + laMa(c.bac()));
			return;
		}
		if (SoVai.vach(p) < SoVai.VACH_DAY) {
			tuChoi(p, ten + " mới được " + (int) SoVai.vach(p) + "/100, đánh thêm cho đầy");
			return;
		}
		Chu.nhanh(p, ten, ChatFormatting.GOLD);
		// bản yếu ở bậc V tới VII do lớp vai tự làm theo l.bac(), nên ở đây không giảm hiệu quả lần nữa
		if (!DqVai.goi(c.vai(), "ra tuyet ky", false, () -> c.lop().tuyetKy(DqVai.luot(p, c, 1)))) {
			tieng(p, false);
			return;
		}
		SoVai.datVach(p, 0);
		bao(p, c.vai(), "tuyet_ky");
	}

	private static void bao(ServerPlayer p, String vai, String chieu) {
		for (DaDung f : DA_DUNG) {
			try {
				f.chay(p, vai, chieu);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[Vai] loi khi bao da dung chieu {}", chieu, e);
			}
		}
	}

	private static void tuChoi(ServerPlayer p, String chu) {
		Chu.nhanh(p, chu, ChatFormatting.YELLOW);
		tieng(p, false);
	}

	/** Tiếng chỉ mình người ấy nghe: chuông khi sẵn sàng, tiếng trầm khi không dùng được. */
	static void tieng(ServerPlayer p, boolean duoc) {
		if (p.connection == null) return;
		Holder<SoundEvent> t = duoc ? SoundEvents.NOTE_BLOCK_CHIME : SoundEvents.NOTE_BLOCK_BASS;
		p.connection.send(new ClientboundSoundPacket(t, SoundSource.PLAYERS, p.getX(), p.getY(), p.getZ(), 0.6F, duoc ? 1.2F : 0.7F, p.getRandom().nextLong()));
	}

	private static String khoa(ServerPlayer p, String vai, String chieu) {
		return "vai." + vai + "." + chieu + "|" + p.getUUID();
	}

	/** Số tick hồi còn lại của một chiêu, cho trang vai và bài thử. */
	public static int conHoi(ServerPlayer p, String vai, String chieu) {
		return HOI.con(khoa(p, vai, chieu), Nhip2.tick());
	}

	/** Rút phan (0 tới 1) phần hồi còn lại của mọi chiêu thuộc vai này; trả tổng số tick rút được. */
	static int botHoi(ServerPlayer p, String vai, double phan) {
		JsonObject o = Kho2.mot("vai", vai);
		int tong = 0;
		if (o != null) for (JsonObject c : Json2.ds(o, "chieu")) tong += bot(HOI, khoa(p, vai, Json2.chu(c, "ma", "")), Nhip2.tick(), phan);
		return tong;
	}

	/** Bỏ các mục đã hồi xong. Người thoát ra không được hồi sẵn, nên không xoá theo người. */
	static void don() {
		HOI.don(Nhip2.tick());
	}

	static void xoa() {
		HOI.xoa();
		MIEN_HOI.clear();
	}
}
