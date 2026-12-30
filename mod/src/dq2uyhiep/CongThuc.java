package dq2uyhiep;

import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Công thức Uy Hiếp, thuần Java. Quái dai và đau theo sức thật của từng người nhưng tăng chậm hơn sức đó.
 *
 * <p>C = sức đánh (ST/giây) chia mốc công; T = độ bền (máu hiệu dụng) chia mốc thủ; Dai = max(1, C^mũ), Dau = max(1, T^mũ).
 * Mũ luôn dưới 1 nên tốc độ hạ quái C^(1 - mũ) và số đòn chịu được T^(1 - mũ) đều tăng theo đồ: cởi đồ không bao giờ có lợi.
 *
 * <p>Người mốc mặc đồ netherite không phù phép, 20 máu. Hai hằng tính lại đúng cách mà đề xuất 2 đã tính cho đồ sắt (9,6 và 36):
 * <ul>
 * <li>Công: kiếm sắt 6 sát thương x 1,6 nhát mỗi giây = 9,6. Kiếm netherite 8 x 1,6 = <b>12,8</b> (canbang.json không đổi kiếm này).</li>
 * <li>Thủ, trước một đòn 8 sát thương, giáp sắt 15 điểm, cứng 0: giảm (15 - 8 / 2) / 25 = 44 %, 20 / 0,56 = 35,7, làm tròn 36.
 * Netherite 20 điểm, cứng 12: giảm (20 - 8 / (2 + 12 / 4)) / 25 = 73,6 %, 20 / 0,264 = 75,76, làm tròn <b>75,8</b>.</li>
 * </ul>
 * Phù phép, Cường Hoá, máu thêm và bậc món là phần người chơi mạnh hơn mốc, nên nằm trong C và T chứ không nằm trong mốc.
 */
public final class CongThuc {
	private CongThuc() {}

	/** Từ ngày thứ tuNgay kể từ lúc bật thì dùng số mũ này. */
	public record Buoc(double tuNgay, double mu) {}

	/** Các số trong bang/uyhiep.json. */
	public record So(double mocCong, double mocThu, double donThu, List<Buoc> lich, int cuaSoGiay, int giuPhut, double tutPhut, double mauBoQua, double donToiDa, double sanDo, double giamToiDa, double nenTu, double tranThuong, double tranBaoTruoc) {
		/** Dùng khi thiếu hoặc hỏng tệp số: không có lịch nên mọi hệ số là 1, trần nén là cả thanh máu. Người gọi so bằng == để báo lỗi. */
		public static final So TRUNG_TINH = new So(1, 1, 8, List.of(), 10, 20, 0, 2, 5000, 0, 0.995, 1, 1, 1);

		/** o: Kho2.mot("bang", "uyhiep"). Không ném lỗi; tệp thiếu hoặc số vô lý thì trả TRUNG_TINH. */
		public static So doc(@Nullable JsonObject o) {
			if (o == null) return TRUNG_TINH;
			try {
				JsonObject m = o.getAsJsonObject("moc"), d = o.getAsJsonObject("do"), n = o.getAsJsonObject("nen");
				List<Buoc> l = new ArrayList<>();
				for (JsonObject b : Json2.ds(o, "lich")) l.add(new Buoc(so(b, "tu_ngay"), so(b, "mu")));
				l.sort(Comparator.comparingDouble(Buoc::tuNgay));
				So s = new So(so(m, "cong"), so(m, "thu"), so(m, "don_thu"), List.copyOf(l), (int) so(d, "cua_so_giay"), (int) so(d, "giu_phut"), so(d, "tut_phut"), so(d, "mau_bo_qua"), so(d, "don_toi_da"), so(d, "san_do"), so(d, "giam_toi_da"), so(n, "tu"), so(n, "thuong"), so(n, "bao_truoc"));
				return s.hopLe() ? s : TRUNG_TINH;
			} catch (RuntimeException e) {
				return TRUNG_TINH;
			}
		}

		private static double so(JsonObject o, String k) {
			return Json2.so(o, k, Double.NaN);
		}

		/** Viết theo dạng "phải thoả" để NaN (khoá thiếu) cũng rớt. Mũ từ 1 trở lên bị loại vì khi đó mạnh lên không còn lợi.
		 * Hai độ dài thành cỡ mảng của từng người chơi nên có trần, gõ thừa số 0 không làm tràn bộ nhớ. */
		private boolean hopLe() {
			for (Buoc b : lich) if (!(b.tuNgay >= 0 && b.mu >= 0 && b.mu < 1)) return false;
			return !lich.isEmpty() && mocCong > 0 && mocThu > 0 && donThu > 0 && cuaSoGiay > 0 && cuaSoGiay <= 600 && giuPhut > 0 && giuPhut <= 1440 && tutPhut >= 0 && tutPhut < 1 && mauBoQua >= 0 && donToiDa > 0
				&& sanDo >= 0 && sanDo <= 1 && giamToiDa >= 0 && giamToiDa < 1 && nenTu >= 0 && nenTu < tranThuong && tranThuong <= tranBaoTruoc && tranBaoTruoc <= 1;
		}

		/** Số mũ của ngày này, đếm từ lúc bật công tắc (ngày bật là 0). Trước bước đầu hoặc không có lịch thì 0, tức mọi hệ số là 1. */
		public double mu(double ngayBat) {
			double ra = 0;
			for (Buoc b : lich) if (ngayBat >= b.tuNgay) ra = b.mu;
			return ra;
		}

		public double c(double sucDanh) {
			return duong(sucDanh) / mocCong;
		}

		public double t(double doBen) {
			return duong(doBen) / mocThu;
		}

		/** Sức đánh để chấm: đỉnh đo được, nhưng không dưới sanDo lần sức trên giấy của món mạnh nhất đang mang (chưa nhân vai). */
		public double sucDanh(double dinhDo, double stTrenGiay) {
			return Math.max(duong(dinhDo), sanDo * duong(stTrenGiay));
		}

		/** Phần máu tối đa một đòn được lấy, cho lớp LuatDon.NEN. */
		public double tran(boolean baoTruoc) {
			return baoTruoc ? tranBaoTruoc : tranThuong;
		}

		/** Độ bền: chịu được bao nhiêu sát thương chưa giảm. giam là phần giảm sát thương gộp, 0 tới 1. */
		public double doBen(double mauToiDa, double giam) {
			return duong(mauToiDa) / (1 - Math.min(duong(giam), giamToiDa));
		}
	}

	/** Số dùng được: dương và hữu hạn; còn lại (âm, NaN, vô cực) coi là 0. */
	static double duong(double v) {
		return v > 0 && v < Double.POSITIVE_INFINITY ? v : 0;
	}

	private static double he(double tiLe, double mu) {
		double v = duong(tiLe);
		return v <= 1 ? 1 : Math.pow(v, duong(mu));
	}

	/** Quái dai gấp mấy lần với người này: chia sát thương của họ cho số này. */
	public static double dai(double c, double mu) {
		return he(c, mu);
	}

	/** Quái đánh người này đau gấp mấy lần: nhân sát thương lên họ với số này. */
	public static double dau(double t, double mu) {
		return he(t, mu);
	}

	/** Điểm để hiện: người mốc là 100. */
	public static double diem(double c, double t) {
		return 100 * Math.sqrt(duong(c) * duong(t));
	}

	/** Số giây một người có sức đánh này cần để hạ con quái có chừng ấy máu. Không có sức đánh thì vô cực, không bao giờ NaN. */
	public static double giayHa(double mauQuai, double sucDanh, So s, double mu) {
		double mau = duong(mauQuai), st = duong(sucDanh);
		return mau == 0 ? 0 : st == 0 ? Double.POSITIVE_INFINITY : mau * dai(s.c(st), mu) / st;
	}

	/** Nén một đòn: x là phần máu tối đa đòn sẽ lấy. Dưới s.nenTu giữ nguyên, trên đó cong dần tới trần 60 % (có báo trước 85 %). */
	public static double nen(double x, So s, boolean baoTruoc) {
		double v = x > 0 ? x : 0, rong = s.tran(baoTruoc) - s.nenTu;
		return v <= s.nenTu || rong <= 0 ? Math.min(v, s.tran(baoTruoc)) : s.nenTu + rong * (1 - Math.exp(-(v - s.nenTu) / rong));
	}

	/** Nén số sát thương; đòn vốn đã nặng (goc, trước các lớp 2.0) thì không bị nhẹ đi so với goc. */
	public static double nenDon(double goc, double sau, double mauToiDa, So s, boolean baoTruoc) {
		double g = duong(goc), v = duong(sau), mau = duong(mauToiDa);
		return v <= g || mau == 0 ? v : Math.max(g, nen(v / mau, s, baoTruoc) * mau);
	}

	/** Phần giảm nhờ giáp theo công thức của game, trước một đòn don sát thương. */
	public static double giamGiap(double giap, double cung, double don) {
		double a = duong(giap);
		return Math.max(a * 0.2, Math.min(20, a - duong(don) / (2 + duong(cung) / 4))) / 25;
	}

	/** Phần giảm nhờ phù phép: mỗi điểm Bảo Vệ 4 %, tối đa 20 điểm. */
	public static double giamBaoVe(double diem) {
		return Math.min(20, duong(diem)) / 25;
	}

	/**
	 * Phần giảm gộp nhờ đồ của chính mình, trước đòn mốc don. giapDo: đòn này giáp có đỡ được không. Không đỡ được mà vẫn tính giáp thì
	 * quái đau thêm trong khi giáp chẳng bớt gì, tức là cởi giáp ra lại có lợi.
	 */
	public static double giamDo(boolean giapDo, double giap, double cung, double baoVe, double bac, double don) {
		return gopGiam(giapDo ? giamGiap(giap, cung, don) : 0, giamBaoVe(baoVe), bac);
	}

	/** Gộp nhiều phần giảm nối tiếp nhau (giáp, Bảo Vệ, kháng, bậc...). */
	public static double gopGiam(double... giam) {
		double qua = 1;
		for (double g : giam) qua *= 1 - Math.min(1, duong(g));
		return 1 - qua;
	}
}
