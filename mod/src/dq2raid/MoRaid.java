package dq2raid;

import com.google.gson.JsonObject;
import dq2nen.Khoi2;
import dq2nen.Noi;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/**
 * Hợp đồng của raid mới: TranRaid (gói raid-khung) chạy trận và gọi ra; các gói raid khác cắm vào đây trong dangKy(), không gọi lớp của nhau.
 * Mọi hàm chạy trên luồng server. Chỗ nào chưa ai cắm thì trận vẫn chạy được bằng mặc định.
 */
public final class MoRaid {
	/** Trận nhìn từ bên ngoài. */
	public interface Tran {
		UUID id();

		ServerLevel w();

		Noi.San san();

		/** Người của trận đang chơi, đang ở trong sân, còn sống. */
		List<ServerPlayer> nguoi();

		/** Mọi người đã vào trận, kể cả đang vắng. */
		Set<UUID> doi();

		/** Đợt đang đánh, từ 1; đợt trùm là soDot(). */
		int dot();

		int soDot();

		/** Tầng sâu, từ 1. */
		int tang();

		/** Mã chiến dịch (dq2/raid/cd_*.json), rỗng là đánh thường. */
		String chienDich();

		/** Hệ chủ đạo của trận. */
		String he();

		/** Khế đang chịu (dq2/raid/khe_*.json), sửa được trước khi đợt 1 mở. */
		List<String> khe();

		/** Quái của trận còn sống. */
		int conSong();

		/** Thả một loài ở cửa thứ cua (0 tới 3, số khác thì bốc cửa); null khi hết suất. Con thả ra tính vào đợt đang đánh. */
		@Nullable Mob tha(String maQuai, int cua);

		/** Hệ số máu và sát thương của quái, trùm thả từ giờ; nhân thêm vào, ép [0,25; 20]. */
		void nhanHe(double mau, double satThuong);

		/** Điểm của một người. */
		Diem diem(UUID ai);

		/** Bỏ quái còn đang chờ thả của đợt này (chiến dịch đã phán xong); con đã ra sân thì để nguyên. */
		default void boHangCho() {}

		/** Kết thúc sớm: thua, hoặc rút lui (giữ phần). */
		void dung(KetQua kq, String lyDo);

		/** Một dòng cho cả đội trên thanh đồ. */
		void bao(String chu);

		/** Ngăn để riêng của từng gói, theo mã gói; mất khi trận xong. */
		Map<String, Object> nho();
	}

	public enum KetQua { THANG, THUA, RUT }

	/** Công góp: gay sát thương lên quái, chiu đòn đã nhận, tro hồi máu và đứng dậy giúp bạn. */
	public static final class Diem {
		public double gay;
		public double chiu;
		public double tro;
		public int ha;
	}

	/** Một đợt: danh sách mã loài thả dần, trùm (rỗng là không có). */
	public record Dot(List<String> quai, String boss) {}

	/** Trận mới được dựng thế nào: gói raid-dot trả lời; tang là tầng định đánh. */
	public record DeBai(String chienDich, String he, int soDot, String sanMa) {}

	public interface SoanDot {
		DeBai deBai(int soNguoi, int tang);

		Dot dot(Tran t, int dot);
	}

	/** Ai muốn theo dõi hay đổi luật trận thì cài cái này (luật chiến dịch, tướng, phước, công sự, khế, giữ sân). */
	public interface Nghe {
		default void batDau(Tran t) {}

		/** Mỗi 10 tick. */
		default void nhip(Tran t, int tuoi) {}

		default void moDot(Tran t, int dot) {}

		default void quaiSinh(Tran t, Mob m) {}

		default void quaiHa(Tran t, LivingEntity m, @Nullable ServerPlayer p) {}

		/** Hết quái: trả false là đợt CHƯA xong (còn việc của chiến dịch). */
		default boolean choXong(Tran t, int dot) {
			return true;
		}

		/** Xong đợt, bắt đầu nghỉ. */
		default void nghi(Tran t, int dotVuaXong) {}

		/** Đang nghỉ: trả false là cần thêm giờ (đang bầu ngã rẽ); khung chờ tối đa 30 giây. */
		default boolean nghiXong(Tran t) {
			return true;
		}

		default void nguoiChet(Tran t, ServerPlayer p) {}

		/** Trận xong, mọi người vẫn còn trong sân. */
		default void het(Tran t, KetQua kq) {}

		/** Luôn được gọi cuối cùng: dọn mọi thứ đã đặt. */
		default void don(Tran t) {}
	}

	/** Đưa người vào và về; gói raid-nguoi gán. */
	public interface VaoRa {
		/** Mời mọi người đang chơi, hết hạn thì trả danh sách đồng ý (có thể rỗng). */
		void moi(@Nullable ServerPlayer nguoiGoi, int tang, Consumer<List<ServerPlayer>> xong);

		void vao(ServerPlayer p, Tran t);

		void ve(ServerPlayer p);
	}

	public static final List<Nghe> NGHE = new ArrayList<>();
	/** null: khung tự soạn đợt đơn giản từ dữ liệu quái. */
	public static @Nullable SoanDot soan;
	/** null: khung chỉ nhận người đứng cạnh người gọi 16 khối, tự dịch chuyển. */
	public static @Nullable VaoRa vaoRa;
	/** Mở một trận; TranRaid gán. false: đang có trận, hết sân, máy bận. */
	public static MoTran mo = (ai, tang) -> false;
	/** Trận của người này, null khi không trong trận; TranRaid gán. */
	public static java.util.function.Function<UUID, @Nullable Tran> cua = u -> null;

	public interface MoTran {
		boolean mo(@Nullable ServerPlayer nguoiGoi, int tang);
	}

	private MoRaid() {}

	/** Gọi mọi người nghe, một gói lỗi không làm hỏng trận. */
	public static void phat(Consumer<Nghe> viec) {
		for (Nghe n : NGHE) {
			try {
				viec.accept(n);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi trong mot phan cua raid", e);
			}
		}
	}

	/** Mọi người nghe đều gật; ai lỗi thì coi như gật. */
	public static boolean dongY(java.util.function.Predicate<Nghe> hoi) {
		boolean ra = true;
		for (Nghe n : NGHE) {
			try {
				ra &= hoi.test(n);
			} catch (RuntimeException e) {
				Khoi2.LOG.error("[2.0] loi trong mot phan cua raid", e);
			}
		}
		return ra;
	}

	/** Dữ liệu một mục dq2/raid. */
	public static @Nullable JsonObject muc(String ma) {
		return dq2nen.Kho2.mot("raid", ma);
	}
}
