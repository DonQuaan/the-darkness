package dqdathat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Bản nháp Bàn Soạn (chỉ trong RAM) và việc cất bài vào sổ. Mọi hàm sửa trả null khi được, không thì lý do. */
final class Soan {
	static final class Nhap {
		final List<int[]> cau = new ArrayList<>();
		/** Nốt rời đang gõ, chưa bấm "Hết câu". */
		final List<Integer> roi = new ArrayList<>();
		/** Mã của bài đang sửa; null = bài mới. */
		@Nullable String sua;

		/** Cả nháp, nốt đang gõ tính là câu cuối. */
		List<int[]> toanBo() {
			List<int[]> ra = new ArrayList<>(cau);
			if (!roi.isEmpty()) ra.add(roi.stream().mapToInt(Integer::intValue).toArray());
			return ra;
		}

		boolean trong() {
			return cau.isEmpty() && roi.isEmpty();
		}

		int soNot() {
			return toanBo().stream().mapToInt(c -> c.length).sum();
		}

		void chot() {
			if (roi.isEmpty()) return;
			List<int[]> moi = toanBo();
			roi.clear();
			cau.add(moi.getLast());
		}

		private void thay(List<int[]> moi) {
			cau.clear();
			moi.forEach(c -> cau.add(c.clone()));
			roi.clear();
		}
	}

	static final String CHUA_MO = "Đất mới chỉ cho nghe. Cả nhóm biết trọn một câu đất và một câu việc thì Bàn Soạn mở.";
	private static final String QUA_CAU = "Bài chỉ chứa được 6 câu.", QUA_NOT = "Bài chỉ chứa được 32 nốt.", TRONG = "Bản nháp còn trống.";
	private static final Map<UUID, Nhap> NHAP = new LinkedHashMap<>();

	private Soan() {}

	static void dangKy() {}

	static void xoaHet() {
		NHAP.clear();
	}

	static Nhap cua(UUID u) {
		return NHAP.computeIfAbsent(u, x -> new Nhap());
	}

	static @Nullable String them(Nhap n, int[] c) {
		n.chot();
		if (n.cau.size() >= NguPhap.CAU_NHIEU) return QUA_CAU;
		if (n.soNot() + c.length > NguPhap.NOT_NHIEU) return QUA_NOT;
		n.cau.add(c.clone());
		return null;
	}

	static @Nullable String not(Nhap n, int bac) {
		if (n.roi.isEmpty() && n.cau.size() >= NguPhap.CAU_NHIEU) return QUA_CAU;
		if (n.soNot() >= NguPhap.NOT_NHIEU) return QUA_NOT;
		n.roi.add(bac);
		return null;
	}

	static @Nullable String lat(Nhap n) {
		n.chot();
		if (n.cau.isEmpty()) return TRONG;
		n.cau.set(n.cau.size() - 1, Cau.lat(n.cau.getLast()));
		return null;
	}

	/** Kết về: một nốt bằng nốt đầu bài. */
	static @Nullable String ketVe(Nhap n) {
		n.chot();
		if (n.cau.isEmpty()) return TRONG;
		if (n.cau.getLast().length == 1) return "Bài đã có nốt kết.";
		return them(n, new int[] {n.cau.getFirst()[0]});
	}

	/** Bỏ nốt rời cuối; không còn nốt rời thì bỏ câu cuối. */
	static @Nullable String xoaCuoi(Nhap n) {
		if (!n.roi.isEmpty()) n.roi.removeLast();
		else if (!n.cau.isEmpty()) n.cau.removeLast();
		else return TRONG;
		// xoá sạch là bắt đầu bài mới, không còn sửa bài cũ
		if (n.trong()) n.sua = null;
		return null;
	}

	static @Nullable String dich(Nhap n, int lech) {
		if (n.trong()) return TRONG;
		List<int[]> moi = Cau.dich(n.toanBo(), lech);
		if (moi == null) return "Đã tới mép thang âm, không dịch thêm được.";
		n.thay(moi);
		return null;
	}

	/** Ghép giúp: dùng việc có trong nháp, chưa có thì việc đầu tiên nhóm đã biết. */
	static @Nullable String ghepGiup(Nhap n, NguPhap.Kho kho, String o) {
		if (kho.dat() == null) return Chu.loiBai(NguPhap.LOI_CHUA_DAT);
		Viec4 chon = null;
		for (int[] c : n.toanBo()) {
			for (var e : kho.viec().entrySet()) {
				if (NguPhap.cungMau(c, e.getValue()) || NguPhap.cungMau(c, Cau.lat(e.getValue()))) chon = e.getKey();
			}
		}
		if (chon == null && !kho.viec().isEmpty()) chon = kho.viec().keySet().iterator().next();
		if (chon == null) return "Nhóm chưa biết trọn câu việc nào.";
		SoHat.O dat = SoHat.so.o.get(o);
		SoHat.Ngam1 ngam = dat == null ? null : dat.ngam.get(chon.ma);
		n.thay(NguPhap.ghepGiup(kho, chon, ngam == null ? java.util.Set.of() : ngam.dem));
		n.sua = null;
		return null;
	}

	/** Mã của một bài đã lưu: đổi tên hay đổi nốt thì mã đổi, nút cũ không trỏ nhầm bài. */
	static String ma(SoHat.Bai b) {
		return Integer.toHexString(31 * b.ten.hashCode() + Arrays.deepHashCode(b.cau.toArray()));
	}

	static List<SoHat.Bai> baiCua(UUID u) {
		return SoHat.so.bai.getOrDefault(u, List.of());
	}

	/** Đổi tên làm mã bài đổi: nháp đang sửa bài ấy phải theo. */
	static void doiTen(UUID u, SoHat.Bai b, String ten) {
		Nhap n = NHAP.get(u);
		boolean dangSua = n != null && ma(b).equals(n.sua);
		b.ten = ten;
		if (dangSua) n.sua = ma(b);
	}

	/** Tên bài đã lưu mà nháp đang sửa; null = bài mới. */
	static @Nullable String dangSua(UUID u) {
		String sua = cua(u).sua;
		return baiCua(u).stream().filter(b -> ma(b).equals(sua)).map(b -> b.ten).findFirst().orElse(null);
	}

	/** Cất nháp: đè lên bài đang sửa nếu bài đó còn, không thì thêm bài mới. Được thì nháp trống lại. */
	static @Nullable String luu(UUID u) {
		if (Ngam.bac() < 1) return CHUA_MO;
		Nhap n = cua(u);
		n.chot();
		if (n.cau.size() < NguPhap.CAU_IT) return "Bài cần ít nhất " + NguPhap.CAU_IT + " câu.";
		List<SoHat.Bai> ds = baiCua(u);
		int cho = -1;
		for (int i = 0; i < ds.size() && cho < 0; i++) if (ma(ds.get(i)).equals(n.sua)) cho = i;
		if (cho < 0 && ds.size() >= CauHinh.toiDaBai) return "Bạn đã giữ đủ " + CauHinh.toiDaBai + " bài, xoá bớt một bài trước.";
		SoHat.Bai b = new SoHat.Bai();
		if (cho >= 0) b.ten = ds.get(cho).ten;
		else {
			int so = 1;
			while (coTen(ds, "Bài " + so)) so++;
			b.ten = "Bài " + so;
		}
		n.cau.forEach(c -> b.cau.add(c.clone()));
		List<SoHat.Bai> ghi = SoHat.so.bai.computeIfAbsent(u, x -> new ArrayList<>());
		if (cho >= 0) ghi.set(cho, b);
		else ghi.add(b);
		SoHat.luu();
		NHAP.remove(u);
		return null;
	}

	private static boolean coTen(List<SoHat.Bai> ds, String ten) {
		return ds.stream().anyMatch(b -> b.ten.equals(ten));
	}

	static void sua(UUID u, SoHat.Bai b) {
		Nhap n = cua(u);
		n.thay(b.cau);
		n.sua = ma(b);
	}
}
