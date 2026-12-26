package dqlinh;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.TreoMay;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Điểm và cấp hồn của (người, loại). Điểm nằm trong HoSo; trần phút và hệ số bắt kịp chỉ nhớ trong RAM. */
final class Hon {
	private static final int PHUT = 1200;
	/** {tick mở phút, điểm đã nhận trong phút đó}. Giữ cả khi người chơi thoát, để vào lại không được trần mới. */
	private static final Map<UUID, Map<LoaiLinh, double[]>> DA_NHAN = new HashMap<>();
	/** {tick lấy, hệ số bắt kịp}. */
	private static final Map<UUID, double[]> HE = new HashMap<>();

	/** Cho bài thử: dòng lên cấp gần nhất và số lần đã nhắc Thức I. */
	static String lenCapCuoi = "";
	static int soNhac;

	private Hon() {}

	static double diem(ServerPlayer p, LoaiLinh l) {
		return HoSo.docThuc(p, "linh.d." + l.ma);
	}

	/** Ghi thẳng số điểm (lệnh quản trị, bài thử). */
	static void dat(ServerPlayer p, LoaiLinh l, double diem) {
		HoSo.ghiThuc(p, "linh.d." + l.ma, diem);
	}

	static boolean daThuc(ServerPlayer p, LoaiLinh l) {
		return HoSo.docSo(p, "linh.thuc." + l.ma) != 0;
	}

	static int tranCap(ServerPlayer p, LoaiLinh l) {
		if (!l.huyenThoai()) return CauHinh.capThuong;
		return daThuc(p, l) ? CauHinh.capThucI : CauHinh.capChuaThuc;
	}

	static int cap(ServerPlayer p, LoaiLinh l) {
		double d = diem(p, l);
		int tran = tranCap(p, l), n = 0;
		while (n < tran && d >= tong(n + 1)) n++;
		return n;
	}

	/** Tổng điểm để tới cấp n (lên cấp k tốn bacDiem x k). */
	static double tong(int n) {
		return (double) CauHinh.bacDiem * n * (n + 1) / 2;
	}

	/** Cộng điểm hồn, trả số thực được cộng. mienTran: không tính vào trần mỗi phút (boss). Điểm dư ở trần cấp bị bỏ. */
	static double cong(ServerPlayer p, LoaiLinh l, double diem, boolean mienTran) {
		if (!CongTac.bat("linh") || !(diem > 0) || p.isCreative() || p.isSpectator() || TreoMay.dangTreo(p)) return 0;
		int nay = p.level().getServer().getTickCount();
		if (!mienTran) {
			double[] o = DA_NHAN.computeIfAbsent(p.getUUID(), x -> new EnumMap<>(LoaiLinh.class)).computeIfAbsent(l, x -> new double[] {nay, 0});
			if (nay - o[0] >= PHUT) {
				o[0] = nay;
				o[1] = 0;
			}
			diem = Math.min(diem, CauHinh.tranPhut - o[1]);
			if (!(diem > 0)) return 0;
			o[1] += diem;
		}
		double[] he = HE.get(p.getUUID());
		if (he == null || nay - he[0] >= PHUT) HE.put(p.getUUID(), he = new double[] {nay, HoSo.heSoBatKip(p)});
		double cu = diem(p, l);
		double moi = Math.max(cu, Math.min(cu + diem * he[1], tong(tranCap(p, l))));
		if (moi != cu) {
			int truoc = cap(p, l);
			dat(p, l, moi);
			baoLenCap(p, l, truoc);
		}
		return moi - cu;
	}

	/** Lên cấp: một dòng trên thanh hành động. Vừa chạm cấp Thức I mà chưa thức: nhắc một lần trong chat. */
	private static void baoLenCap(ServerPlayer p, LoaiLinh l, int truoc) {
		int sau = cap(p, l);
		if (sau <= truoc) return;
		lenCapCuoi = "Hồn " + l.ten + " lên cấp " + sau;
		p.sendOverlayMessage(Chieu.chu(lenCapCuoi));
		if (l.huyenThoai() && !daThuc(p, l) && truoc < CauHinh.capChuaThuc && sau >= CauHinh.capChuaThuc) {
			soNhac++;
			p.sendSystemMessage(Chieu.chu(l.ten + " đã đủ cấp. Gõ /linh để Thức I."));
		}
	}

	/** Quên trần phút và hệ số của một người (bài thử). */
	static void quen(UUID ai) {
		DA_NHAN.remove(ai);
		HE.remove(ai);
	}

	static void quenHet() {
		DA_NHAN.clear();
		HE.clear();
	}
}
