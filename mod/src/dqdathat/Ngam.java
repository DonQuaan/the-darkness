package dqdathat;

import dqchung.CongTac;
import dqchung.HoSo;
import dqchung.SoDo;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Đếm Ngấm, đóng dấu, gỡ, bậc Tai. Bậc tính thẳng từ sổ, không lưu. */
final class Ngam {
	/** Gọi sau mỗi lần ô nhớ đổi. L5 gán. */
	static Runnable doiNho = () -> {};

	private Ngam() {}

	static void dangKy() {}

	/** Bậc Tai 0..4 của cả nhóm: theo số câu đất đủ và số câu việc đủ. */
	static int bac() {
		long cau = SoHat.so.o.values().stream().filter(o -> o.soNot >= VungDat.NOT_DAT).count();
		long viec = SoHat.so.viec.values().stream().filter(n -> n >= VungDat.NOT_VIEC).count();
		int bac = 0;
		for (int t = 1; t <= 4; t++) if (cau >= CauHinh.bacCau[t - 1] && viec >= CauHinh.bacViec[t - 1]) bac = t;
		return bac;
	}

	static int banKinhDien(int bac) {
		return bac <= 0 ? 0 : CauHinh.banKinhBac[Math.min(bac, 4) - 1];
	}

	/** Số ô nhớ tối đa của cả nhóm ở bậc hiện tại. */
	static int soONho() {
		int bac = bac();
		return bac <= 0 ? 0 : CauHinh.oNhoBac[bac - 1];
	}

	/** Một bài vừa diễn trọn ở ô o: bài lật thì gỡ, bài thuận đủ điều kiện thì ngấm thêm. */
	static void xongBai(ServerPlayer p, String o, NguPhap.Doc d, SoHat.Bai b, BlockPos cho) {
		if (!CongTac.bat("dathat.ngam") || SoHat.so.ngung || d.loi() != null || d.viec() == null) return;
		SoHat.O dat = SoHat.so.o.get(o);
		if (dat == null) return;
		if (d.lat()) {
			go(p, dat, d.viec());
			return;
		}
		String ma = d.viec().ma;
		if (dat.nho.containsKey(ma)) return;
		SoHat.Ngam1 n = dat.ngam.get(ma);
		if (n != null && n.soBai >= CauHinh.baiCanDu) return;
		if (!NguPhap.tinhNgam(d, n == null ? Set.of() : n.dem)) return;
		if (n == null) {
			n = new SoHat.Ngam1();
			dat.ngam.put(ma, n);
		}
		for (HoDat h : d.dem()) n.dem.add(h.ma);
		n.soBai++;
		n.x = cho.getX();
		n.z = cho.getZ();
		n.bai = chep(b);
		// người diễn bài mới nhất đứng cuối: đóng dấu thì bài ấy mang tên họ
		n.cong.remove(p.getUUID());
		n.cong.add(p.getUUID());
		SoHat.luu();
		DqDatHat.bao(p, "Đất ngấm " + n.soBai + "/" + CauHinh.baiCanDu + ".");
	}

	/** Người đã góp công hoặc op mới gỡ được. */
	private static void go(ServerPlayer p, SoHat.O dat, Viec4 v) {
		SoHat.Nho nho = dat.nho.get(v.ma);
		SoHat.Ngam1 n = dat.ngam.get(v.ma);
		if (nho == null && n == null) return;
		UUID u = p.getUUID();
		boolean duoc = nho != null && nho.cong.contains(u) || n != null && n.cong.contains(u) || DqDatHat.may.getPlayerList().isOp(p.nameAndId());
		if (!duoc) {
			DqDatHat.bao(p, "Chỉ người đã góp công mới gỡ được điều đất đang nhớ.");
			return;
		}
		dat.ngam.remove(v.ma);
		if (dat.nho.remove(v.ma) != null) doiNho.run();
		SoHat.luu();
		DqDatHat.bao(p, "Đất đã quên việc này.");
	}

	/** null = đã đóng dấu; khác null = lý do từ chối (không trừ, không đổi gì). */
	static @Nullable String dongDau(ServerPlayer p, String o, Viec4 v) {
		if (DqDatHat.may == null || !CongTac.bat("dathat.ngam") || !DqDatHat.dangBat || SoHat.so.ngung) return "Đóng dấu đang tắt.";
		if (!DqDatHat.duDieuKien(p)) return "Lúc này bạn chưa đóng dấu được.";
		if (!VungDat.khoa(p.blockPosition()).equals(o)) return "Phải đứng trong vùng đất đó.";
		SoHat.O dat = SoHat.so.o.get(o);
		if (dat == null) return "Đất này chưa ngấm đủ.";
		if (dat.nho.containsKey(v.ma)) return "Đất đã nhớ việc này rồi.";
		SoHat.Ngam1 n = dat.ngam.get(v.ma);
		if (n == null || n.soBai < CauHinh.baiCanDu || n.bai == null) return "Đất này chưa ngấm đủ.";
		int bac = bac();
		if (dat.nho.size() >= (bac >= 4 ? 2 : 1)) return "Vùng đất này chưa nhớ thêm được việc nữa.";
		if (SoHat.so.o.values().stream().mapToInt(x -> x.nho.size()).sum() >= soONho()) return "Nhóm đã dùng hết số ô nhớ của bậc Tai này.";
		if (!HoSo.truTanTinh(p, CauHinh.phiDau)) return "Cần " + CauHinh.phiDau + " Tàn Tinh để đóng dấu.";

		SoHat.Nho nho = new SoHat.Nho();
		nho.x = n.x;
		nho.z = n.z;
		nho.r = banKinhDien(bac) / 2;
		nho.bai = n.bai;
		List<UUID> cong = new ArrayList<>(n.cong);
		nho.chu = cong.isEmpty() ? p.getUUID() : cong.getLast();
		nho.cong = new LinkedHashSet<>(n.cong);
		nho.cong.add(p.getUUID());
		dat.nho.put(v.ma, nho);
		dat.ngam.remove(v.ma);
		doiNho.run();
		SoHat.luu();
		if (SoDo.dangMo()) SoDo.ghi("hatnho", p.getUUID(), Map.of("viec", v.ma, "r", nho.r));
		return null;
	}

	/** Bản chép để sửa bài đã lưu không đổi điều đất nhớ. */
	private static SoHat.Bai chep(SoHat.Bai b) {
		SoHat.Bai ra = new SoHat.Bai();
		ra.ten = b.ten;
		b.cau.forEach(c -> ra.cau.add(c.clone()));
		return ra;
	}
}
