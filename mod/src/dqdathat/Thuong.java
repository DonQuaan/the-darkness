package dqdathat;

import dqchung.CongTac;
import dqchung.HoSo;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/**
 * Đối chiếu sổ thế giới (ai góp công câu nào) với hồ sơ (đã trả bao nhiêu) rồi trả phần thiếu, ghi số đã trả cùng nhịp.
 * Sổ lùi hay hồ sơ lùi đều không trả hai lần. Người chưa góp công thì không đọc, không ghi hồ sơ.
 */
final class Thuong {
	private static final String KHOA_CAU = "dathat.tra.cau", KHOA_VIEC = "dathat.tra.viec";

	private Thuong() {}

	static void dangKy() {
		Nghe.coCong = (p, khoa) -> soat(p);
	}

	static void soat(ServerPlayer p) {
		if (DqDatHat.may == null || !CongTac.bat("dathat") || !DqDatHat.dangBat || SoHat.so.ngung) return;
		UUID u = p.getUUID();
		long cau = SoHat.so.congCau.getOrDefault(u, Set.of()).stream()
			.map(SoHat.so.o::get).filter(o -> o != null && o.soNot >= VungDat.NOT_DAT).count();
		int viec = 0;
		Set<String> congViec = SoHat.so.congViec.getOrDefault(u, Set.of());
		for (Viec4 v : Viec4.values()) {
			if (congViec.contains(v.ma) && SoHat.so.viec.getOrDefault(v.ma, 0) >= VungDat.NOT_VIEC) viec |= 1 << v.ordinal();
		}
		if (cau == 0 && viec == 0) return;
		if (HoSo.phut(p) < CauHinh.phutToiThieu) return;

		long daCau = HoSo.docSo(p, KHOA_CAU), daViec = HoSo.docSo(p, KHOA_VIEC);
		long thieuCau = Math.max(0, Math.min(CauHinh.cauToiDa, cau) - daCau);
		long moiViec = viec & ~daViec;
		long tt = thieuCau * CauHinh.ttCau + (long) Long.bitCount(moiViec) * CauHinh.ttViec;
		if (tt <= 0) return;
		if (thieuCau > 0) HoSo.ghiSo(p, KHOA_CAU, daCau + thieuCau);
		if (moiViec != 0) HoSo.ghiSo(p, KHOA_VIEC, daViec | moiViec);
		long them = HoSo.congTanTinh(p, tt, "dathat");
		DqDatHat.bao(p, "Đất Biết Hát gửi lại " + them + " Tàn Tinh.");
	}
}
