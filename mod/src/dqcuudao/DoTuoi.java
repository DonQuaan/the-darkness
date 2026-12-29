package dqcuudao;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** Độ tươi và trần phút. Chỉ nằm trong RAM: giữ qua lần thoát, mất khi server dừng. */
final class DoTuoi {
	private static final int KHOI_NHIP = 1200;

	/** Nhịp dùng cho trần phút; null = nhịp của server. Bài thử tráo. */
	static @Nullable LongSupplier nhipThu;

	private static final class Muc {
		double met;
		/** Đã làm trong phút đang đếm. */
		boolean lam;
		/** Ngưỡng ở lần hỏi gần nhất. */
		double nguong = Double.MAX_VALUE;
	}

	private static final class Tran {
		long khoi = Long.MIN_VALUE;
		final double[] dao = new double[Dao.values().length];
		double tong;
	}

	private static final Map<UUID, Map<String, Muc>> MET = new HashMap<>();
	private static final Map<UUID, Tran> TRAN = new HashMap<>();

	private DoTuoi() {}

	private static Muc muc(UUID id, Dao d, String loai) {
		return MET.computeIfAbsent(id, k -> new HashMap<>()).computeIfAbsent(d.ma + "/" + loai, k -> new Muc());
	}

	/** Mệt dưới ngưỡng: đủ điểm; dưới hai lần ngưỡng: nửa; còn lại: 20 %. */
	static double heSo(UUID id, Dao d, String loai, double nguong) {
		Muc m = muc(id, d, loai);
		m.nguong = nguong;
		return m.met < nguong ? 1 : m.met < 2 * nguong ? 0.5 : 0.2;
	}

	static void met(UUID id, Dao d, String loai, double goc) {
		Muc m = muc(id, d, loai);
		m.met += goc;
		m.lam = true;
	}

	static boolean conTuoi(UUID id, Dao d, String loai, double nguong) {
		return heSo(id, d, loai, nguong) == 1;
	}

	static double doMet(UUID id, Dao d, String loai) {
		return muc(id, d, loai).met;
	}

	/** Người này có loại nào còn mệt không (để khỏi tìm lửa trại vô ích). */
	static boolean coMet(UUID id) {
		Map<String, Muc> m = MET.get(id);
		return m != null && !m.isEmpty();
	}

	/** Đạo này có loại đang mệt và mọi loại còn nhớ đều đã quá ngưỡng. */
	static boolean dangMet(UUID id, Dao d) {
		Map<String, Muc> m = MET.get(id);
		if (m == null) return false;
		boolean co = false;
		for (var e : m.entrySet()) {
			if (!e.getKey().startsWith(d.ma + "/")) continue;
			if (e.getValue().met < e.getValue().nguong) return false;
			co = true;
		}
		return co;
	}

	/** Cắt điểm theo trần mỗi Đạo và trần tổng của khối 1.200 nhịp đang chạy, rồi ghi phần đã dùng. */
	static double kepTran(UUID id, Dao d, double diem, long nhip) {
		Tran t = TRAN.computeIfAbsent(id, k -> new Tran());
		long khoi = Math.floorDiv(nhip, KHOI_NHIP);
		if (t.khoi != khoi) {
			t.khoi = khoi;
			t.tong = 0;
			java.util.Arrays.fill(t.dao, 0);
		}
		double ra = Math.max(0, Math.min(diem, Math.min(CauHinh.tranPhutDao - t.dao[d.ordinal()], CauHinh.tranPhutTong - t.tong)));
		t.dao[d.ordinal()] += ra;
		t.tong += ra;
		return ra;
	}

	/** Một phút: bên lửa trại thì mọi loại giảm hoiLua; không thì, nếu phút này có hoạt động, loại không làm giảm mức hồi thường. */
	static void phut(ServerPlayer p, boolean lua, double hoiLua) {
		Map<String, Muc> m = MET.get(p.getUUID());
		if (m == null) return;
		boolean hoatDong = m.values().stream().anyMatch(x -> x.lam);
		for (var it = m.values().iterator(); it.hasNext();) {
			Muc x = it.next();
			if (lua) x.met -= hoiLua;
			else if (hoatDong && !x.lam) x.met -= CauHinh.hoi;
			x.lam = false;
			if (x.met <= 0) it.remove();
		}
	}

	static void xoaHet() {
		MET.clear();
		TRAN.clear();
		DauViTri.xoaNho();
	}
}
