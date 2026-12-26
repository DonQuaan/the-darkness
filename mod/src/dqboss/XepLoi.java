package dqboss;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Bộ xếp lời của một trận: không quá một câu mỗi 8 giây, không lặp câu, nhiều câu cùng tick thì câu ưu tiên cao nhất thắng, câu thua bị bỏ.
 * Câu chốt (ra mắt, đổi giai đoạn, thua) không xếp ở đây: Tran nói thẳng rồi báo lại bằng {@link #daNoiLuc}.
 */
final class XepLoi {
	/** Ưu tiên giảm dần. PHA, DOAN, THO: lời phụ của cách phá, Lời Đoán, khoảng thở. */
	enum Muc { GUC, SAP_THUA, PHA, DOAN, VE, ROI, DINH, THO }

	static final int NHIP = 160;

	/** Trận thua gần nhất với một boss: ai đã đánh, ai gục mấy lượt (theo thứ tự gục), máu boss còn lại, lúc nào. */
	record Thua(Set<UUID> nguoi, Map<UUID, Integer> guc, int phanTram, int luc) {
		int tongGuc() {
			return guc.values().stream().mapToInt(Integer::intValue).sum();
		}

		@Nullable UUID gucDau() {
			return guc.isEmpty() ? null : guc.keySet().iterator().next();
		}
	}

	/** Sự thật lúc câu muốn nói: điều kiện của câu đọc ở đây. */
	static final class Ca {
		@Nullable UUID ai;
		/** null thì câu có {ten} không được nói. */
		@Nullable String ten;
		/** Chiêu vừa gây đòn; null là đòn chém, phản đòn hay lôi ra. */
		@Nullable String chieu;
		boolean phan;
		/** Người gục còn đỡ dậy được (chưa chết hẳn). */
		boolean doDuoc;
		/** Số đòn người đó đã dính trong trận. */
		int trung;
		/** Số người từng ở trong trận: quá một thì câu "đánh một mình" không được nói. */
		int nguoiTung = 1;
		int soLanRoi;
		@Nullable Thua truoc;
		/** Người đang có mặt, khi quay lại. */
		Set<UUID> coMat = Set.of();
		boolean namPhut;
		int vangGiay;
	}

	/** Câu đang chờ cuối tick. */
	record Cho(Muc muc, LoiBoss.Cau cau, String chu, Set<UUID> them) {}

	private final Set<String> daNoi = new HashSet<>();
	private @Nullable Cho cho;
	private boolean daCoCau;
	private int lanCuoi;
	boolean daSapThua;
	/** Chỉ cho bộ tự kiểm: từ 0 trở lên thì thay đồng hồ của server. */
	int gioThu = -1;

	private int gio(int gioThat) {
		return gioThu >= 0 ? gioThu : gioThat;
	}

	/** Câu dùng được lúc này (hợp số người, đúng điều kiện, có đủ chỗ điền, chưa nói trong trận). */
	List<LoiBoss.Cau> dungDuoc(List<LoiBoss.Cau> kho, int nguoi, Ca ca) {
		return LoiBoss.hop(kho, nguoi).stream().filter(x -> !daNoi.contains(x.chu()) && LoiBoss.dung(x, nguoi, ca)).toList();
	}

	/** Chưa câu nào trong kho bị nói; dùng cho câu chốt và câu bỏ chạy. */
	List<LoiBoss.Cau> chuaNoi(List<LoiBoss.Cau> kho) {
		return kho.stream().filter(x -> !daNoi.contains(x.chu())).toList();
	}

	void muon(Muc muc, List<LoiBoss.Cau> kho, int nguoi, Ca ca, Set<UUID> them, RandomSource rnd) {
		if (cho != null && cho.muc().ordinal() <= muc.ordinal()) return;
		List<LoiBoss.Cau> duoc = dungDuoc(kho, nguoi, ca);
		if (duoc.isEmpty()) return;
		LoiBoss.Cau x = duoc.get(rnd.nextInt(duoc.size()));
		cho = new Cho(muc, x, LoiBoss.dien(x, ca), them);
	}

	/** Cuối tick: trả câu được nói, null nếu không có hoặc còn trong 8 giây. Câu không được nói thì bỏ luôn. */
	@Nullable Cho lay(int gioThat) {
		Cho x = cho;
		cho = null;
		if (x == null || daCoCau && gio(gioThat) - lanCuoi < NHIP) return null;
		daNoi.add(x.cau().chu());
		if (x.muc() == Muc.SAP_THUA) daSapThua = true;
		return x;
	}

	/** Câu chốt đã chọn: ghi để không lặp, và bỏ câu đang chờ. */
	void chot(LoiBoss.Cau x) {
		daNoi.add(x.chu());
		cho = null;
	}

	/** Boss vừa mở miệng (bất cứ câu gì): tính lại 8 giây. */
	void daNoiLuc(int gioThat) {
		daCoCau = true;
		lanCuoi = gio(gioThat);
	}

	/** Trận mới. */
	void xoa() {
		daNoi.clear();
		cho = null;
		daSapThua = false;
	}
}
