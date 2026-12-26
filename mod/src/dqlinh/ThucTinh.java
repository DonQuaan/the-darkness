package dqlinh;

import dqchung.CongTac;
import dqchung.HoSo;
import net.minecraft.server.level.ServerPlayer;

/** Thức I và chọn chiêu đeo. */
final class ThucTinh {
	private ThucTinh() {}

	static void dangKy() {}

	/** null nếu người này mở được Thức I cho loại đó; ngược lại là lý do cho người chơi đọc. */
	static String lyDo(ServerPlayer p, LoaiLinh l) {
		if (!CongTac.bat("linh")) return "Khí Linh đang tắt.";
		if (l == null || !l.huyenThoai()) return "Món thường không có Thức I.";
		if (Hon.daThuc(p, l)) return l.ten + " đã thức rồi.";
		int cap = Hon.cap(p, l);
		if (cap < CauHinh.capChuaThuc) return "Cần hồn cấp " + CauHinh.capChuaThuc + ", bạn đang cấp " + cap + ".";
		long co = HoSo.tanTinh(p);
		return co < CauHinh.giaThucI ? "Cần " + CauHinh.giaThucI + " Tàn Tinh, bạn có " + co + "." : null;
	}

	/** Trừ Tàn Tinh và ghi cờ đã thức trong cùng một nhịp; thiếu điều kiện thì không trừ, báo lý do. */
	static boolean mo(ServerPlayer p, LoaiLinh l) {
		String vi = lyDo(p, l);
		if (vi == null && !HoSo.truTanTinh(p, CauHinh.giaThucI)) vi = "Không đủ Tàn Tinh.";
		if (vi != null) {
			p.sendOverlayMessage(Chieu.chu(vi));
			return false;
		}
		HoSo.ghiSo(p, "linh.thuc." + l.ma, 1);
		return true;
	}

	/** Đeo chiêu của một loại đã thức; l null là bỏ đeo. */
	static boolean chon(ServerPlayer p, LoaiLinh l) {
		if (l != null && (!l.huyenThoai() || !Hon.daThuc(p, l))) return false;
		HoSo.ghiChu(p, "linh.chon", l == null ? "" : l.ma);
		return true;
	}
}
