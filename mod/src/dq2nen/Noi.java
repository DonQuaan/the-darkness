package dq2nen;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Chỗ các hệ gọi nhau mà không phụ thuộc lớp của nhau: hệ nào làm phần đó thì gán vào đây trong dangKy(); hệ dùng thì gọi qua đây.
 * Chưa ai gán thì có bản rỗng, nên gói nào cũng biên dịch và chạy một mình được.
 */
public final class Noi {
	private Noi() {}

	/** Món đồ 2.0 theo mã (vũ khí, công cụ, nguyên liệu dạng món). Rỗng khi không có mã này. Do dq2vukhi gán. */
	public interface DungMon {
		ItemStack tao(String ma, int bac, HolderLookup.Provider so);
	}

	/** Gọi một con quái 2.0; tran khác null thì tính vào suất của trận ấy. null khi hết suất hoặc không có chỗ. Do dq2quai gán. */
	public interface GoiQuai {
		@Nullable Mob goi(String ma, ServerLevel w, Vec3 cho, @Nullable UUID tran);

		/** Mã loài 2.0 của một con đang sống, rỗng khi là quái thường (đọc thẻ dq2.quai.<mã>). */
		default String ma(Entity e) {
			for (String t : e.entityTags()) if (t.startsWith("dq2.quai.")) return t.substring(9);
			return "";
		}
	}

	/** Kết quả trận boss gọi qua GoiBoss. */
	public interface KhiXong {
		/** ha: boss bị hạ (không phải tan vì vắng người); duCong: người góp đủ sức. */
		void xong(boolean ha, Set<UUID> duCong);
	}

	/**
	 * Mở trận với boss dữ liệu. raid null: hạ được thì người góp đủ công tự nhận "thuong" và độc bản của con boss (bên gọi chỉ lo phần thưởng thêm của mình).
	 * raid khác null: không trao quà, bên gọi lo hết, trừ một Vật Chứng cho người hạ con này lần đầu do khung boss tự trao. false khi máy bận, không có chỗ hoặc công tắc nd.boss tắt. Do dqboss.DlGoi gán.
	 */
	public interface GoiBoss {
		boolean goi(String ma, ServerLevel w, Vec3 cho, double heMau, double heSatThuong, @Nullable UUID raid, KhiXong khi);

		/** Cho boss của trận raid này tan ngay (đội thua, trận huỷ); KhiXong được gọi với ha = false. */
		default void tan(UUID raid) {}
	}

	/** Vai đang mặc và bậc trang bị. Do dq2vai và dq2vukhi gán. */
	public interface TraVai {
		/** Mã vai, rỗng khi chưa nhập vai. */
		String vai(ServerPlayer p);
	}

	public interface TraBac {
		/** Bậc 1..12 của món cầm và giáp; 0 khi chưa có món 2.0 nào. */
		int bac(ServerPlayer p);
	}

	/** Uy Hiếp: hệ số khó của người này, 1 = như cũ. Do dq2uyhiep gán. */
	public interface TraThe {
		double the(ServerPlayer p);
	}

	/** Nhận câu trả lời của TimNoi.hoi. p: người hỏi, lấy lại lúc trả lời (null khi lúc hỏi không nêu ai); o: null khi không có, vừa hỏi xong hoặc server đang nặng. */
	public interface KhiTim {
		void xong(@Nullable ServerPlayer p, @Nullable BlockPos o);
	}

	/**
	 * Tìm công trình 2.0 gần nhất. maCongTrinh rỗng: công trình gần nhất mà người hỏi chưa tìm ra. Nơi chưa ai tới thì y là y của chỗ hỏi, không phải
	 * độ cao thật. Do dq2congtrinh gán.
	 */
	public interface TimNoi {
		/** Chỉ trả nơi đã biết sẵn (sổ địa chí, nơi vừa tìm ra), không bao giờ dò; null khi chưa biết. Người hỏi là người đứng gần chỗ ấy nhất. */
		@Nullable BlockPos tim(ServerLevel w, BlockPos gan, String maCongTrinh);

		/**
		 * Biết sẵn thì trả lời ngay trong lúc gọi, chưa biết thì dò ở luồng nền. Trả true khi câu trả lời còn phải đợi (vài tick tới vài giây): nơi gọi nói một câu
		 * chờ. Người ấy đang có lượt dò dở thì lượt này bị bỏ, cũng trả true, nên bấm dồn không xếp chồng.
		 * khi chạy trên luồng game, nhiều nhất một lần; KHÔNG chạy khi người hỏi đã thoát, đã chết, đã sang chiều khác hoặc server đang tắt. Vì vậy chỉ trừ tiền,
		 * tính lượt hay đặt hồi ở trong khi.
		 */
		default boolean hoi(@Nullable ServerPlayer ai, ServerLevel w, BlockPos gan, String maCongTrinh, KhiTim khi) {
			khi.xong(ai, tim(w, gan, maCongTrinh));
			return false;
		}
	}

	/** Mượn một sân đấu ở thapdem:san; maSan là mã trong dq2/bang/san.json, rỗng thì bốc ngẫu nhiên. null khi hết sân hoặc chiều chưa có. KHÔNG đưa người vào. Do dq2congtrinh gán. */
	public interface MuonSan {
		@Nullable San muon(ServerLevel tu, String maSan);
	}

	/** Một sân đang mượn; tra() dọn sạch và trả chỗ. Sân dán dần qua nhiều tick: chờ xong() rồi mới đưa người vào. */
	public interface San {
		ServerLevel w();

		Vec3 tam();

		/** Mã sân trong dq2/bang/san.json. */
		String ma();

		/** Đã dán xong, đứng vào được. */
		boolean xong();

		/** Bốn cửa thả quái, toạ độ thật. */
		List<Vec3> cua();

		/** Bốn bệ hồi sinh, toạ độ thật. */
		List<Vec3> be();

		void tra();
	}

	/** Người bước vào hoặc rời một công trình 2.0 (dq2congtrinh.ChiMuc phát, trong nhịp 40 tick). */
	public interface OCongTrinh {
		/** ma: mã trong dq2/congtrinh; hop: hộp công trình; khoa: mã riêng của đúng công trình ấy, giữ nguyên qua các lần mở server. */
		void chay(ServerPlayer p, String ma, BoundingBox hop, int quay, String khoa);
	}

	/** quay: số lần quay 90 độ theo chiều kim đồng hồ của khuôn (0 tới 3), để đổi "moc" trong tệp ra toạ độ thật. */
	public static final List<OCongTrinh> VAO_CONG_TRINH = new CopyOnWriteArrayList<>();
	public static final List<OCongTrinh> RA_CONG_TRINH = new CopyOnWriteArrayList<>();

	/** Khối nào trả true thì vụ nổ không phá (rương đang khoá, sân đấu). Hỏi cho từng khối của vụ nổ nên phải rẻ; dq2nen.mixin.NoKhoiTamMixin gọi. */
	public static final List<BiPredicate<ServerLevel, BlockPos>> CHAN_NO = new CopyOnWriteArrayList<>();
	private static volatile boolean daBaoNo;

	/** Có ai chặn nổ cho khối này không. Một bên hỏng thì coi như bên ấy không chặn, chỉ ghi log lần đầu. */
	public static boolean chanNo(ServerLevel w, BlockPos o) {
		for (var f : CHAN_NO) {
			try {
				if (f.test(w, o)) return true;
			} catch (RuntimeException e) {
				if (!daBaoNo) Khoi2.LOG.error("[2.0] mot ben chan no bi loi, coi nhu khong chan", e);
				daBaoNo = true;
			}
		}
		return false;
	}

	public static DungMon mon = (ma, bac, so) -> ItemStack.EMPTY;
	public static GoiQuai quai = (ma, w, cho, tran) -> null;
	public static GoiBoss boss = (ma, w, cho, heMau, heSt, raid, khi) -> false;
	public static TraVai vai = p -> "";
	public static TraBac bac = p -> 0;
	public static TraThe the = p -> 1;
	public static TimNoi noi = (w, gan, ma) -> null;
	public static MuonSan san = (tu, ma) -> null;
}
