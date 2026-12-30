package dq2uyhiep;

import java.util.Collection;

/**
 * Phần thuần của việc nối Uy Hiếp vào game: khế khó tự chọn, tầng độ sâu, đòn nào thì theo luật (KIEN-TRUC 9.2) và mấy phép tính chỉ số đồ.
 * Không đụng game nên thử được ngoài server.
 */
final class KheKho {
	static final int NAC_TOI_DA = 5;
	static final double DAU_MOI_NAC = 0.15, DAI_MOI_NAC = 0.20, NL_MOI_NAC = 0.12;
	static final int CAO_MOI_TANG = 16;
	static final double DAU_MOI_TANG = 0.04, NL_MOI_TANG = 0.06, SAU_TOI_DA = 0.24;
	/** Đổi khế chỉ khi đã yên chừng này tick (30 giây). */
	static final int YEN_DE_DOI = 600;
	/** Nâng nấc còn phải chơi thêm chừng này tick (10 phút) kể từ lần đổi trước; hạ nấc thì không phải chờ. */
	static final int HOI_NANG = 12000;
	/** Máu con xác sống thường, dùng để ước tính thời gian hạ. */
	static final double MAU_XAC_SONG = 20;
	/** Đánh dồn hơn hai nhát mỗi giây thì nhát sau bị nửa giây bất tử của quái nuốt. */
	static final double NHAT_TOI_DA = 2;

	private KheKho() {}

	// ---------- Khế khó ----------

	static int nac(long v) {
		return (int) Math.clamp(v, 0L, (long) NAC_TOI_DA);
	}

	static double daiKhe(int nac) {
		return 1 + DAI_MOI_NAC * nac(nac);
	}

	static double dauKhe(int nac) {
		return 1 + DAU_MOI_NAC * nac(nac);
	}

	static double nguyenLieuKhe(int nac) {
		return 1 + NL_MOI_NAC * nac(nac);
	}

	static boolean doiDuoc(int tuGiaoChien) {
		return tuGiaoChien >= YEN_DE_DOI;
	}

	/** Nấc đang có hiệu lực: máy chủ tắt khế thì coi là 0, số trong hồ sơ vẫn giữ nguyên. */
	static int nacDung(boolean khe, long trongHoSo) {
		return khe ? nac(trongHoSo) : 0;
	}

	/**
	 * Số tick chơi còn phải chờ để được nâng nấc. luc: giờ chơi ở lần đổi khế trước, 0 là chưa đổi lần nào; nay: giờ chơi lúc này.
	 * Giờ chơi nhỏ hơn mốc đã ghi (thống kê bị đặt lại, hồ sơ chuyển sang thế giới khác) thì không bắt chờ.
	 */
	static int choNang(long luc, long nay) {
		return luc <= 0 || nay < luc ? 0 : (int) Math.max(0, HOI_NANG - (nay - luc));
	}

	/** Câu báo khi còn trong thời gian hồi, làm tròn lên phút. */
	static String chuCho(int cho) {
		return "Còn " + (cho + 1199) / 1200 + " phút chơi nữa mới nâng khế được, hạ thì lúc nào yên cũng được.";
	}

	/** Nấc ghi trong mã nút "khe:0" tới "khe:5"; mã khác thì -1. */
	static int nacTuNut(String id) {
		for (int i = 0; i <= NAC_TOI_DA; i++) if (id.equals("khe:" + i)) return i;
		return -1;
	}

	// ---------- Độ sâu ----------

	/** Tầng sâu của độ cao y: 0 khi y từ 0 trở lên, rồi mỗi 16 khối một tầng (-1 tới -16 là tầng 1). */
	static int tang(int y) {
		return y >= 0 ? 0 : (int) ((CAO_MOI_TANG - 1L - y) / CAO_MOI_TANG);
	}

	static double dauSau(int tang) {
		return 1 + Math.min(SAU_TOI_DA, DAU_MOI_TANG * Math.max(0, tang));
	}

	static double nguyenLieuSau(int tang) {
		return 1 + Math.min(SAU_TOI_DA, NL_MOI_TANG * Math.max(0, tang));
	}

	static double heNguyenLieu(int nac, int tang) {
		return nguyenLieuKhe(nac) * nguyenLieuSau(tang);
	}

	// ---------- Lọc đòn ----------

	/**
	 * Con này có theo luật Uy Hiếp không: là quái (thù địch, hoặc mang thẻ boss, raid, quái 2.0), không ra từ lồng,
	 * không phải Xác Sống (giữ luật riêng), không phải máy.
	 */
	static boolean laQuai(boolean thuDich, Collection<String> the) {
		boolean quai = thuDich;
		for (String t : the) {
			if (t.equals("quantri.spawner") || t.equals("dqquai.xacsong") || t.startsWith("dqmay.")) return false;
			quai |= t.startsWith("dqboss") || t.startsWith("dqraid") || t.startsWith("dq2.quai.") || t.startsWith("dq2.thu");
		}
		return quai;
	}

	/**
	 * Hệ số của một đòn: người đánh thì chia cho dai, người bị đánh thì nhân dau. Không phải quái thì 1.
	 * Con còn mauBoQua máu trở xuống không bị chia, để farm vẫn vét được.
	 */
	static double heDon(boolean nguoiDanh, boolean quai, double mauCon, double mauBoQua, double dai, double dau) {
		if (!quai) return 1;
		if (!nguoiDanh) return dau;
		return mauCon > mauBoQua && dai > 0 ? 1 / dai : 1;
	}

	/**
	 * Đòn có được trần của chiêu báo trước không. phepHoacDanh: nguồn là phép gián tiếp hoặc quái đánh, hai nguồn mà chiêu của boss dùng;
	 * đòn phản gai thì không. Chỉ thân boss (thẻ đúng "dqboss", quái phụ "dqboss.linh" thì không) mới có chiêu; nhát chém thường
	 * được gắn thẻ tạm "dq2.chem" đúng lúc chém nên không tính.
	 */
	static boolean baoTruoc(boolean phepHoacDanh, Collection<String> the) {
		return phepHoacDanh && the.contains("dqboss") && !the.contains("dq2.chem");
	}

	/** Trần cho lớp NEN; vô cực nghĩa là lớp này không nói gì. */
	static double tranNen(boolean nguoiDanh, boolean quai, boolean baoTruoc, CongThuc.So so) {
		return nguoiDanh || !quai ? Double.POSITIVE_INFINITY : so.tran(baoTruoc);
	}

	// ---------- Chỉ số đồ ----------

	/** Gộp ba loại cộng thêm thuộc tính đúng thứ tự của game: cộng thẳng, nhân theo gốc, rồi nhân theo tổng. */
	static double gop(double goc, double congThang, double nhanGoc, double nhanTong) {
		return (goc + congThang) * (1 + nhanGoc) * nhanTong;
	}

	/**
	 * Phần máu tối đa cộng tạm, không tính vào độ bền: đồng đội cho (Trao Tế Lực), phước trong trận raid, thưởng ngủ ngon, hiệu ứng.
	 * Đỉnh giữ 20 phút, nên tính vào là quái còn đau theo số máu người đó đã mất.
	 */
	static boolean mauTam(String kho, String duong) {
		return kho.equals("the-darkness") && (duong.startsWith("trao_te_luc_") || duong.startsWith("raid2_phuoc_") || duong.equals("ngu_ngon"))
			|| kho.equals("minecraft") && duong.startsWith("effect.");
	}

	/** Sát thương mỗi giây trên giấy; bén là cấp phù phép Sắc Bén. */
	static double satGiay(double moiNhat, int ben, double nhatMoiGiay) {
		return CongThuc.duong(moiNhat + (ben > 0 ? 0.5 * ben + 0.5 : 0)) * Math.min(CongThuc.duong(nhatMoiGiay), NHAT_TOI_DA);
	}
}
