package dq2raid;

import dq2raid.MoRaid.KetQua;
import java.util.List;
import java.util.UUID;

/**
 * Đồng hồ của một trận raid: CHO (sân và người) -> DEM -> DOT 1, NGHI, DOT 2, NGHI... -> TRUM -> HET -> XONG. Thuần Java, không biết gì về game:
 * hỏi và báo ra ngoài qua {@link Ngoai}. Mọi hạn giờ tính bằng tick. Hỏi dotXong, nghiXong chỉ khi thật cần, vì hai câu ấy chạy qua mọi gói đang nghe.
 */
final class MayTrang {
	enum Gd { CHO, DEM, DOT, NGHI, TRUM, HET, XONG }

	static final int GIAY = 20;
	/** Sân chưa dán xong sau chừng này thì huỷ. */
	static final int HAN_SAN = 60 * GIAY;
	/** Lời mời có hạn 60 giây của riêng nó; dư nửa phút rồi mới coi là không ai trả lời. */
	static final int HAN_MOI = 90 * GIAY;
	static final int DEM = 20 * GIAY;
	static final int NGHI = 15 * GIAY;
	static final int NGHI_TOI_DA = 30 * GIAY;
	static final int HET = 15 * GIAY;
	/** Sân không còn ai đứng được chừng này thì thua. */
	static final int VANG = 60 * GIAY;
	/** Một đợt kéo dài hơn chừng này thì thua: chặn trận treo mãi vì một con kẹt hay một việc không ai làm. */
	static final int HAN_DOT = 20 * 60 * GIAY;
	static final int TOP = 4;
	/** Hai tốp quái cách nhau chừng này. */
	static final int GIAN_TOP = 3 * GIAY;

	/** Phía game. Hàm báo được gọi SAU khi máy đã sang bước mới, nên gọi dung() ngay trong đó cũng được. */
	interface Ngoai {
		boolean sanXong();

		/** Đã có danh sách người đi. */
		boolean moiXong();

		int soNguoi();

		/** Đợt đang đánh đã hết việc. */
		boolean dotXong();

		/** Không ai cần thêm giờ nghỉ. */
		boolean nghiXong();

		void vaoSan();

		void moDot(int dot);

		void nghi(int dotVuaXong);

		void het(KetQua kq, String lyDo);

		/** Trận bỏ khi chưa ai vào sân. */
		void huy(String lyDo);

		/** Hết giờ xem kết quả: đưa người về, dọn. */
		void xong();
	}

	/** Việc của khung mà các gói raid cần thêm ngoài hợp đồng Tran; Tran không cài phần này thì các gói tự bỏ qua. */
	interface Khung {
		/** Còn trong sân lúc này, kể cả đang gục, chờ hồi sinh hay ngồi xem. */
		boolean conTrongSan(UUID ai);

		/** Lần đứng dậy này đã rõ nhờ ai (đồ của mình, hay đã báo qua congDo): thôi đoán theo người đứng gần. */
		void tuDay(UUID ai);
	}

	private final Ngoai n;
	private final int soDot;
	private Gd gd = Gd.CHO;
	private int dot;
	private int tuoi;
	private int vang;

	MayTrang(int soDot, Ngoai n) {
		this.soDot = Math.max(1, soDot);
		this.n = n;
	}

	Gd gd() {
		return gd;
	}

	/** 0 khi chưa đợt nào mở. */
	int dot() {
		return dot;
	}

	int soDot() {
		return soDot;
	}

	boolean dangDanh() {
		return gd == Gd.DOT || gd == Gd.TRUM;
	}

	/** Người đã vào sân và trận chưa ngã ngũ. */
	boolean dangChoi() {
		return gd == Gd.DEM || gd == Gd.NGHI || dangDanh();
	}

	/** Số giây còn lại của bước có đồng hồ; bước không có thì 0. */
	int conGiay() {
		int han = switch (gd) {
			case DEM -> DEM;
			case NGHI -> tuoi < NGHI ? NGHI : NGHI_TOI_DA;
			case DOT, TRUM -> HAN_DOT;
			case HET -> HET;
			default -> tuoi;
		};
		return Math.ceilDiv(Math.max(0, han - tuoi), GIAY);
	}

	/** Sân đang trống thì còn mấy giây nữa là thua; có người thì 0. */
	int conVang() {
		return vang == 0 ? 0 : Math.ceilDiv(Math.max(0, VANG - vang), GIAY);
	}

	/** buoc: số tick từ lần gọi trước. */
	void nhip(int buoc) {
		if (gd == Gd.XONG) return;
		if (dangChoi()) {
			if (n.soNguoi() == 0) { // đồng hồ của đợt đứng yên khi sân trống
				vang += buoc;
				if (vang >= VANG) ketThuc(KetQua.THUA, "Không còn ai đứng trong sân.");
				return;
			}
			vang = 0;
		}
		tuoi += buoc;
		switch (gd) {
			case CHO -> cho();
			case DEM -> {
				if (tuoi >= DEM) moDot();
			}
			case DOT, TRUM -> danh();
			case NGHI -> {
				if (tuoi >= NGHI_TOI_DA || tuoi >= NGHI && n.nghiXong() && gd == Gd.NGHI) moDot();
			}
			case HET -> {
				if (tuoi < HET) return;
				sang(Gd.XONG);
				n.xong();
			}
			case XONG -> { }
		}
	}

	/** Kết thúc sớm. false: trận đã ngã ngũ từ trước, lời này không đổi được gì. */
	boolean dung(KetQua kq, String lyDo) {
		if (gd == Gd.HET || gd == Gd.XONG) return false;
		if (gd == Gd.CHO) {
			sang(Gd.XONG);
			n.huy(lyDo);
		} else ketThuc(kq, lyDo);
		return true;
	}

	private void cho() {
		boolean san = n.sanXong();
		if (san && n.moiXong()) {
			sang(Gd.DEM);
			n.vaoSan();
		} else if (!san && tuoi >= HAN_SAN) dung(KetQua.RUT, "Sân dựng quá lâu nên trận này bỏ. Thử gọi lại sau ít phút.");
		else if (tuoi >= HAN_MOI) dung(KetQua.RUT, "Chờ lâu quá không ai trả lời, trận này bỏ.");
	}

	private void danh() {
		int luc = dot;
		boolean xong = n.dotXong();
		if (!dangDanh() || dot != luc) return; // câu hỏi vừa rồi đã tự kết thúc trận
		if (xong) {
			if (dot >= soDot) ketThuc(KetQua.THANG, "");
			else {
				sang(Gd.NGHI);
				n.nghi(dot);
			}
		} else if (tuoi >= HAN_DOT) ketThuc(KetQua.THUA, "Đợt này kéo quá 20 phút, quân địch đã tràn qua.");
	}

	private void moDot() {
		dot++;
		sang(dot >= soDot ? Gd.TRUM : Gd.DOT);
		n.moDot(dot);
	}

	private void ketThuc(KetQua kq, String lyDo) {
		sang(Gd.HET);
		n.het(kq, lyDo);
	}

	private void sang(Gd g) {
		gd = g;
		tuoi = 0;
		vang = 0;
	}

	// ---------- Số thuần của trận ----------
	/** Rời trận sớm mà góp từ chừng này mức trung bình mỗi người của đội trở lên thì vẫn có phần. */
	static final double GOP_IT_NHAT = 0.2;

	static double cong(MoRaid.Diem d) {
		return d.gay + d.chiu + d.tro;
	}

	/** Đỡ một người gục dậy tính bằng chừng này điểm trợ. */
	static final double TRO_DO_DAY = 20;

	/** Đã biết chắc ai đỡ ai: cộng điểm cho đúng người đỡ, dù đứng xa. false: hai người không cùng ở trong sân của trận này. */
	static boolean congDo(MoRaid.Tran t, UUID nguoiDo, UUID nguoiDay) {
		if (nguoiDo.equals(nguoiDay) || !t.doi().contains(nguoiDo) || !t.doi().contains(nguoiDay)) return false;
		if (t instanceof Khung k) {
			if (!k.conTrongSan(nguoiDo) || !k.conTrongSan(nguoiDay)) return false; // có tên trong đội mà đang ở ngoài sân: đỡ nhau ngoài đó không phải công của trận
			k.tuDay(nguoiDay);
		}
		t.diem(nguoiDo).tro += TRO_DO_DAY;
		return true;
	}

	/** cong: phần của người ấy; tong: của cả đội so người. */
	static boolean duGop(double cong, double tong, int so) {
		return cong > 0 && so > 0 && cong >= GOP_IT_NHAT * tong / so;
	}

	/** Ai được chia phần lúc hết trận: còn trong sân, hoặc đã góp đủ sức trước khi rời hay rớt mạng. */
	static List<UUID> duPhan(MoRaid.Tran t) {
		if (!(t instanceof Khung k)) return List.copyOf(t.doi());
		double tong = t.doi().stream().mapToDouble(u -> cong(t.diem(u))).sum();
		return t.doi().stream().filter(u -> k.conTrongSan(u) || duGop(cong(t.diem(u)), tong, t.doi().size())).toList();
	}

	/**
	 * Kết quả của trận bị cắt vì máy tắt. Máy chủ riêng tắt lúc còn người trong sân thì không phải lỗi của đội: như rút lui.
	 * Chơi đơn thì chính người chơi đóng thế giới, còn sân trống thì đội đã bỏ đi: như thua, để thoát game không lời hơn đánh tới cùng.
	 */
	static KetQua khiTatMay(boolean mayRieng, boolean conNguoi) {
		return mayRieng && conNguoi ? KetQua.RUT : KetQua.THUA;
	}

	/** Số quái một đợt khi chưa ai soạn: 12 tới 30, thêm theo người, đợt và tầng. */
	static int soQuai(int nguoi, int dot, int tang) {
		return Math.clamp(8 + 2L * dot + 4L * Math.max(1, nguoi) + Math.max(0, tang - 1) / 2, 12, 30);
	}

	/** Số quái cùng sống một lúc theo số người, trong trần 30 của SuatQuai. */
	static int songCungLuc(int nguoi) {
		return Math.min(30, 14 + 8 * Math.max(0, nguoi));
	}

	/** Nhân thêm vào hệ số của quái, ép vào khoảng hợp đồng cho phép; số lạ thì bỏ qua. */
	static double nhanHe(double cu, double them) {
		return Double.isFinite(them) && them > 0 ? Math.clamp(cu * them, 0.25, 20) : cu;
	}

	/** Một tốp bốn con ra liền; tốp sau đợi đủ GIAN_TOP, hoặc ra ngay khi sân đã sạch. tuTop: số tick từ lúc tốp trước ra hết. */
	static boolean duocTha(int daTha, int tuTop, int conSong) {
		return daTha % TOP != 0 || daTha == 0 || conSong == 0 || tuTop >= GIAN_TOP;
	}

	/** Mỗi tốp ra một cửa rồi đổi cửa, để thấy được hướng địch tới. truot: số lần vừa thả hụt, mỗi lần thử sang cửa khác. */
	static int cuaThu(int dot, int daTha, int truot, int soCua) {
		return soCua <= 0 ? -1 : Math.floorMod(dot + daTha / TOP + truot, soCua);
	}
}
