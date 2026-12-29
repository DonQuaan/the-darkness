package dqcuudao;

import dqchung.CongTac;
import dqchung.HoSo;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** 27 huyệt: mặt nạ, điều kiện, số ô. thu = 1..3. Bảng tác dụng trên thuộc tính nằm ở SucDao. */
final class Huyet {
	static final String KHOA = "cuudao.huyet";
	/** Cấp Đạo cần cho huyệt 1, 2, 3. */
	static final int[] CAP_CAN = {5, 10, 20};
	/** Nhịp phải chờ sau khi đóng một huyệt mới đổi tiếp được. */
	private static final int CHO_DOI = 1200;

	/** Nhịp dùng cho thời gian chờ; null = nhịp của server. Bài thử tráo. */
	static @Nullable LongSupplier nhipThu;
	/** Nhịp lần đóng huyệt gần nhất. Giữ qua lần thoát để không né được thời gian chờ. */
	private static final Map<UUID, Long> DONG = new HashMap<>();

	private Huyet() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> xoa());
	}

	static void xoa() {
		DONG.clear();
	}

	private static int bit(Dao d, int thu) {
		return d.ordinal() * 3 + thu - 1;
	}

	/** Huyệt đang có tác dụng: đã mở, Đạo còn đủ cấp, nằm trong số ô của cảnh giới và công tắc sức bật. */
	static boolean mo(ServerPlayer p, Dao d, int thu) {
		if (!CongTac.bat("cuudao.suc")) return false;
		long mat = HoSo.docSo(p, KHOA);
		int can = bit(d, thu);
		if ((mat & 1L << can) == 0 || TuVi.cap(p, d) < CAP_CAN[thu - 1]) return false;
		int truoc = 0;
		for (int i = 0; i < can; i++) {
			if ((mat & 1L << i) != 0 && TuVi.cap(p, Dao.values()[i / 3]) >= CAP_CAN[i % 3]) truoc++;
		}
		return truoc < o(p);
	}

	/** Mở hoặc đóng; null = xong. */
	static @Nullable String bam(ServerPlayer p, Dao d, int thu) {
		if (!CongTac.bat("cuudao")) return DqCuuDao.CHUA_BAT;
		if (!TuVi.daMo(p)) return "Bạn chưa khai mở.";
		if (thu < 1 || thu > 3) return "Không có huyệt đó.";
		if (VoKiep.dang(p)) return "Đang độ kiếp, chưa đổi huyệt được.";
		UUID id = p.getUUID();
		long nhip = nhipThu != null ? nhipThu.getAsLong() : p.level().getServer().getTickCount();
		Long dong = DONG.get(id);
		if (dong != null && nhip - dong < CHO_DOI) return "Vừa đóng huyệt, chờ " + (CHO_DOI - (nhip - dong) + 19) / 20 + " giây rồi đổi tiếp.";
		long mat = HoSo.docSo(p, KHOA);
		long b = 1L << bit(d, thu);
		if ((mat & b) != 0) {
			DONG.put(id, nhip);
		} else {
			if (TuVi.cap(p, d) < CAP_CAN[thu - 1]) return "Cần " + d.ten + " cấp " + CAP_CAN[thu - 1] + ".";
			if (Long.bitCount(mat) >= o(p)) return "Hết ô huyệt, đóng bớt một huyệt hoặc lên cảnh giới.";
		}
		HoSo.ghiSo(p, KHOA, mat ^ b);
		SucDao.soat(p);
		return null;
	}

	/** Tổng số ô của cảnh giới hiện tại. */
	static int o(ServerPlayer p) {
		int canh = CanhGioi.cua(p);
		return canh <= 0 ? 0 : CauHinh.canhGioi.get(Math.min(canh, CauHinh.canhGioi.size()) - 1).o();
	}

	/** Số huyệt sát thương đang mở, 0..2. */
	static int gay(ServerPlayer p) {
		return (mo(p, Dao.SATPHAT, 2) ? 1 : 0) + (mo(p, Dao.SATPHAT, 3) ? 1 : 0);
	}
}
