package dq2vai;

import com.google.gson.JsonObject;
import dq2nen.LopDon;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Một vai, khai ở dq2/vai/&lt;mã&gt;.json ("lop": "dq2vai.VaiXxx"). Khung (dq2vai.DqVai) lo: nhận vai theo vũ khí đang cầm, hồi chiêu, vạch tuyệt kỹ 0..100,
 * hệ số nền của vai (phần nền cho đội đã giảm khi trùng vai), thông báo. Lớp của vai chỉ viết phần chiêu.
 */
public interface Vai {
	/**
	 * Một lần bấm chiêu. hieuQua chỉ gồm bậc và nhánh, CHƯA giảm khi trùng vai: chiêu nào cho lợi lên bạn (hồi máu, che chắn, tăng đòn)
	 * thì lớp vai tự nhân SoVai.phanChoBan(p) vào phần cho bạn. doi: đồng đội ở gần, không gồm chính mình, có cả người đang gục.
	 */
	record Luot(ServerPlayer p, JsonObject vai, int bac, String nhanh, double hieuQua, List<ServerPlayer> doi) {
		/** Sát thương gốc của chiêu: goc của món cầm x he x hieuQua. */
		public double st(double he) {
			return dq2nen.GayDon.goc(p) * he * hieuQua;
		}
	}

	/** Chiêu theo mã trong "chieu" của tệp vai; true là đã ra chiêu (khung bắt đầu hồi), false là không dùng được lúc này. */
	boolean chieu(Luot l, String maChieu);

	/** Chiêu cuối khi vạch đầy; khung đã trừ vạch nếu trả true. */
	boolean tuyetKy(Luot l);

	/** Mỗi 10 tick khi đang là vai này. */
	default void nhip(Luot l) {}

	/** Điểm vạch cộng thêm khi đánh trúng; khung đã nhân theo "vach" của tệp vai cho phần chung. st là số TRƯỚC giáp; máu mất thật thì hỏi LopDon.vuaMat(nan). */
	default double danhTrung(Luot l, LivingEntity nan, DamageSource s, float st) {
		return 0;
	}

	/** Điểm vạch cộng thêm khi bị đánh. st là số TRƯỚC giáp, 0 khi đỡ trọn; máu mất thật thì hỏi LopDon.vuaMat(l.p()). */
	default double biDanh(Luot l, LivingEntity ke, float st, boolean chan) {
		return 0;
	}

	/** Hệ số nhất thời (dấu, cuồng nộ) nhân vào lớp VAI, trong [0,5; 1,6]. */
	default double he(ServerPlayer p, LopDon.Don d) {
		return 1;
	}

	/** Người này rời vai hay thoát: xoá trạng thái. */
	default void roi(ServerPlayer p) {}
}
