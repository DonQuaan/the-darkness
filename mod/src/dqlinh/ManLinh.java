package dqlinh;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.Khoi;
import dqchung.LenhChoi;
import dqchung.Man;
import dqchung.ManHinh;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Màn "linh" và lệnh /linh. */
final class ManLinh {
	/** Cho bài thử: màn dựng gần nhất, số lần dựng và lời từ chối gần nhất. */
	static String jsonCuoi = "";
	static int lanMan;
	static String loiCuoi = "";

	private ManLinh() {}

	static void dangKy() {
		ManHinh.dangKy("linh", ManLinh::bam, p -> {
			Man m = man(p);
			lanMan++;
			jsonCuoi = m.json();
			return m;
		});
		LenhChoi.dang("linh", (p, a) -> ManHinh.mo(p, "linh"), () -> CongTac.bat("linh"));
		TuKiemLinh.khoiDong();
	}

	private static Man man(ServerPlayer p) {
		Man m = new Man("linh", "Khí Linh");
		if (!CongTac.bat("linh")) return m.them(Khoi.dong("Khí Linh đang tắt."));
		m.them(Khoi.dong("Tàn Tinh: " + HoSo.tanTinh(p)));
		List<String> chua = new ArrayList<>();
		String deo = HoSo.docChu(p, "linh.chon");
		for (LoaiLinh l : LoaiLinh.values()) {
			double d = Hon.diem(p, l);
			if (!(d > 0)) {
				chua.add(l.ten);
				continue;
			}
			int cap = Hon.cap(p, l);
			boolean tran = cap >= Hon.tranCap(p, l);
			m.them(Khoi.thanh(l.ten + ": cấp " + cap + (tran ? ", đã tới trần" : ""),
				tran ? 1 : (d - Hon.tong(cap)) / (Hon.tong(cap + 1) - Hon.tong(cap))).mon(l.icon));
			m.them(Khoi.muc("Việc ruột: " + l.viec + "."));
			if (!l.huyenThoai()) continue;
			boolean coChieu = CongTac.bat("linh.chieu"); // chiêu đang tắt thì đừng mời trả Tàn Tinh vì nó
			String chieu = !coChieu ? "Chiêu chưa mở." : "Chiêu: " + l.chieu + " (hồi " + CauHinh.hoiChieuGiay + " giây).";
			if (Hon.daThuc(p, l)) {
				if (l.ma.equals(deo)) m.them(Khoi.dong("Đang đeo. " + chieu));
				else if (!coChieu) m.them(Khoi.dong(chieu).mau("gray"));
				else m.them(Khoi.the(chieu).nut("deo:" + l.ma, "Đeo chiêu"));
			} else if (cap >= CauHinh.capChuaThuc) {
				m.them(Khoi.the("Thức I mở trần cấp " + CauHinh.capThucI + ". " + chieu).nut("thuc:" + l.ma, "Thức I, " + CauHinh.giaThucI + " Tàn Tinh"));
			}
		}
		if (!chua.isEmpty()) m.them(Khoi.dong("Chưa có hồn: " + String.join(", ", chua) + ".").mau("gray"));
		return m;
	}

	/** ManHinh chỉ cho bấm id của màn gửi gần nhất; ở đây vẫn kiểm lại theo trạng thái hiện tại. */
	private static void bam(ServerPlayer p, String nut) {
		int hai = nut.indexOf(':');
		String viec = hai < 0 ? "" : nut.substring(0, hai);
		LoaiLinh l = LoaiLinh.theoMa(nut.substring(hai + 1));
		if (!CongTac.bat("linh") || l == null) {
			bao(p, "Nút này cũ rồi, mở lại màn hình nhé.");
			return;
		}
		switch (viec) {
			case "thuc" -> {
				String vi = ThucTinh.lyDo(p, l);
				if (vi != null) loiCuoi = vi;
				ThucTinh.mo(p, l); // tự báo lý do khi từ chối
			}
			case "deo" -> {
				if (!ThucTinh.chon(p, l)) bao(p, l.ten + " chưa qua Thức I.");
			}
			default -> {
				return;
			}
		}
		ManHinh.mo(p, "linh");
	}

	private static void bao(ServerPlayer p, String t) {
		loiCuoi = t;
		p.sendSystemMessage(Component.literal(t).withStyle(x -> x.withInsertion("qt:hien")));
	}
}
