package dq2uyhiep;

import dq2nen.Chu;
import dq2nen.Nhip2;
import dq2nen.So2;
import dqchung.Khoi;
import dqchung.Man;
import dqchung.Nut;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/** Trang "Uy Hiếp" trong Sổ Thắp Đêm: điểm của bạn, vì sao, mất bao lâu hạ một con xác sống, và nút đặt khế khó. */
final class TrangUyHiep {
	/**
	 * Những con số của một người lúc mở trang. yen: số tick từ lần cuối đánh hay bị đánh.
	 * khe: máy chủ có bật khế khó không; cho: số tick chơi còn phải chờ để nâng nấc.
	 */
	record Xem(CongThuc.So so, double sucDanh, double doBen, double mu, int nac, int tang, int yen, boolean khe, int cho) {}

	private TrangUyHiep() {}

	static void ve(ServerPlayer p, Man m) {
		ve(m, DqUyHiep.xem(p));
	}

	static void bam(ServerPlayer p, String id) {
		int n = KheKho.nacTuNut(id);
		if (n < 0) return;
		int cu = DqUyHiep.nac(p);
		// trang cũ còn mở lúc máy chủ tắt khế, hay bấm lại đúng nấc đang có: không ghi gì, chỉ mở lại trang
		if (DqUyHiep.coKhe() && n != cu) {
			int cho = n > cu ? DqUyHiep.choNang(p) : 0;
			if (!KheKho.doiDuoc(Nhip2.tuGiaoChien(p))) Chu.nhanh(p, "Đợi yên 30 giây rồi mới đổi khế được.", ChatFormatting.YELLOW);
			else if (cho > 0) Chu.nhanh(p, KheKho.chuCho(cho), ChatFormatting.YELLOW);
			else {
				DqUyHiep.datNac(p, n);
				Chu.nhanh(p, n == 0 ? "Đã bỏ khế khó." : "Đã đặt khế khó nấc " + n + ".", ChatFormatting.GOLD);
			}
		}
		So2.moTrang(p, DqUyHiep.TRANG);
	}

	/** Số một chữ số lẻ, viết dấu phẩy kiểu Việt. */
	static String le(double v, int chuSo) {
		return String.format(java.util.Locale.ROOT, "%." + chuSo + "f", v).replace('.', ',');
	}

	private static long phanTram(double he) {
		return Math.round((he - 1) * 100);
	}

	static void ve(Man m, Xem x) {
		CongThuc.So so = x.so();
		double c = so.c(x.sucDanh()), t = so.t(x.doBen());
		double dai = CongThuc.dai(c, x.mu()) * KheKho.daiKhe(x.nac());
		double dau = CongThuc.dau(t, x.mu()) * KheKho.dauKhe(x.nac()) * KheKho.dauSau(x.tang());

		m.them(Khoi.the("Điểm Uy Hiếp của bạn: " + Math.round(CongThuc.diem(c, t))).mon("minecraft:shield"));
		m.them(Khoi.dong("100 điểm là mức của người mặc đồ netherite chưa phù phép, chém kiếm netherite liền tay."));
		m.them(Khoi.dong("Sức đánh: " + le(x.sucDanh(), 1) + " sát thương mỗi giây, bằng " + le(c, 2) + " lần mốc.").mon("minecraft:iron_sword"));
		m.them(Khoi.dong("Tính theo 10 giây bạn đánh hăng nhất, và không thấp hơn " + Math.round(so.sanDo() * 100) + " % sức của vũ khí mạnh nhất trên thanh đồ."));
		m.them(Khoi.dong("Độ bền: chịu được " + Math.round(x.doBen()) + " sát thương nhờ máu, giáp và Bảo Vệ, bằng " + le(t, 2) + " lần mốc.").mon("minecraft:iron_chestplate"));
		m.them(Khoi.dong("Số cao nhất được giữ " + so.giuPhut() + " phút chơi rồi mới tụt dần, nên cởi đồ một lúc không làm quái nhẹ đi."));
		m.them(Khoi.the("Với bạn, quái dai gấp " + le(dai, 2) + " lần và đánh đau gấp " + le(dau, 2) + " lần.").mau("gold"));
		m.them(Khoi.dong("Đòn phép xuyên qua giáp, nên với đòn phép quái chỉ đau thêm theo máu, Bảo Vệ và bậc món của bạn, không theo giáp."));

		if (x.mu() < so.mu(Double.MAX_VALUE)) m.them(Khoi.dong("Uy Hiếp mới mở nên quái chưa theo hết sức của bạn. Trong khoảng " + Math.round(so.lich().getLast().tuNgay()) + " ngày game đầu, quái sẽ theo sát dần."));

		if (x.sucDanh() > 0) {
			double nay = CongThuc.giayHa(KheKho.MAU_XAC_SONG, x.sucDanh(), so, x.mu()) * KheKho.daiKhe(x.nac());
			double gapDoi = CongThuc.giayHa(KheKho.MAU_XAC_SONG, 2 * x.sucDanh(), so, x.mu()) * KheKho.daiKhe(x.nac());
			m.them(Khoi.muc("Hạ một con xác sống thường: khoảng " + le(nay, 1) + " giây nếu đánh liên tục (ước tính).").mon("minecraft:zombie_head"));
			m.them(Khoi.dong("Sức đánh gấp đôi thì còn khoảng " + le(gapDoi, 1) + " giây. Quái khó lên chậm hơn bạn mạnh lên, nên mạnh lên vẫn hạ nhanh hơn.").mau("green"));
		} else m.them(Khoi.muc("Chưa đo được sức đánh. Cầm vũ khí lên thanh đồ hoặc đánh vài con quái rồi mở lại.").mon("minecraft:zombie_head"));
		m.them(Khoi.dong("Giáp và máu tốt hơn vẫn giúp bạn chịu được nhiều đòn hơn.").mau("green"));

		if (x.khe()) {
			m.them(Khoi.the("Khế khó: nấc " + x.nac() + " trên " + KheKho.NAC_TOI_DA + ".").mon("minecraft:paper"));
			m.them(Khoi.dong("Mỗi nấc: quái đau thêm " + phanTram(KheKho.dauKhe(1)) + " %, dai thêm " + phanTram(KheKho.daiKhe(1))
				+ " %, nguyên liệu rơi cho bạn nhiều thêm " + phanTram(KheKho.nguyenLieuKhe(1)) + " %."));
		} else m.them(Khoi.dong("Khế khó đang tắt trên máy chủ này.").mon("minecraft:paper"));
		m.them(Khoi.dong(x.tang() > 0
			? "Bạn đang ở tầng sâu " + x.tang() + ": quái đau thêm " + phanTram(KheKho.dauSau(x.tang())) + " %, nguyên liệu nhiều thêm " + phanTram(KheKho.nguyenLieuSau(x.tang())) + " %."
			: "Dưới y = 0, cứ sâu thêm " + KheKho.CAO_MOI_TANG + " khối thì quái đau thêm " + phanTram(KheKho.dauSau(1)) + " % và nguyên liệu nhiều thêm " + phanTram(KheKho.nguyenLieuSau(1)) + " %."));
		if (!x.khe()) return;
		boolean doi = KheKho.doiDuoc(x.yen());
		if (!doi) m.them(Khoi.dong("Bạn vừa giao chiến, còn " + (KheKho.YEN_DE_DOI - x.yen() + 19) / 20 + " giây nữa mới đổi được khế.").mau("yellow"));
		if (x.cho() > 0 && x.nac() < KheKho.NAC_TOI_DA) m.them(Khoi.dong(KheKho.chuCho(x.cho())).mau("yellow"));
		for (int i = 0; i <= KheKho.NAC_TOI_DA; i++) m.nut(new Nut("khe:" + i, "Nấc " + i, i == x.nac() || !doi || i > x.nac() && x.cho() > 0));
	}
}
