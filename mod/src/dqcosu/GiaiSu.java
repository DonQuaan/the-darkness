package dqcosu;

import dqchung.CongTac;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Bộ giải vét cạn: liệt kê mọi tổ hợp thoả chứng cứ. Chỉ đọc tham số đã lưu trong vụ (v.tham[mẩu][""], v.noi, v.luaChon), không đọc v.that.
 * Vế của từng kiểu: doichieu nuoc/co/thoi; thutu thutu (ba chữ vai theo thứ tự tắt)/nuoc/co; duongdi di/den (chữ vai)/phan ("a/tổng");
 * loichung nguoi (mã mẩu của lời sai)/noi (chữ vai)/co.
 */
final class GiaiSu {
	private GiaiSu() {}

	/** Chỉ dùng các mẩu cho trước. */
	static List<Map<String, String>> nghiem(SoSu.Vu v, Map<String, SoSu.DiTich> di, Set<String> mau) {
		if (!CongTac.bat("cosu")) return List.of();
		return giai(v, di, mau);
	}

	/** Như nghiem nhưng không xét công tắc: VietSu cần cả khi chạy khô lúc hệ tắt. */
	static List<Map<String, String>> giai(SoSu.Vu v, Map<String, SoSu.DiTich> di, Set<String> mau) {
		KichBan.Chung ch = KichBan.chung();
		boolean loiChung = v.kieu.equals("loichung"), duongDi = v.kieu.equals("duongdi");
		List<String> ma = new ArrayList<>();
		List<List<Predicate<Map<String, String>>>> luat = new ArrayList<>();
		for (var e : v.tham.entrySet()) {
			if (!mau.contains(e.getKey())) continue;
			List<Predicate<Map<String, String>>> ds = new ArrayList<>();
			for (String r : e.getValue().get("").split(";")) ds.add(rang(r.split("\\|"), v, di, ch));
			ma.add(e.getKey());
			luat.add(ds);
		}
		List<Map<String, String>> ra = new ArrayList<>();
		List<String> ve = List.copyOf(v.luaChon.keySet());
		int[] i = new int[ve.size()];
		Map<String, String> thu = new LinkedHashMap<>();
		while (true) {
			for (int k = 0; k < i.length; k++) thu.put(ve.get(k), v.luaChon.get(ve.get(k)).get(i[k]));
			boolean dung = !duongDi || !thu.get("di").equals(thu.get("den"));
			for (int m = 0; dung && m < ma.size(); m++) {
				boolean that = true;
				for (Predicate<Map<String, String>> p : luat.get(m)) {
					if (p.test(thu)) continue;
					that = false;
					break;
				}
				// lời chứng: đúng một lời sai; vật chứng không nằm trong các lựa chọn "ai" nên luôn phải đúng
				dung = loiChung ? that != ma.get(m).equals(thu.get("nguoi")) : that;
			}
			if (dung) ra.add(new LinkedHashMap<>(thu));
			int k = i.length - 1;
			while (k >= 0 && ++i[k] == v.luaChon.get(ve.get(k)).size()) i[k--] = 0;
			if (k < 0) return ra;
		}
	}

	private static Predicate<Map<String, String>> rang(String[] p, SoSu.Vu v, Map<String, SoSu.DiTich> di, KichBan.Chung ch) {
		return switch (KichBan.Rang.valueOf(p[0])) {
			case NUOC2 -> t -> t.get("nuoc").equals(p[1]) || t.get("nuoc").equals(p[2]);
			case NUOCKHONG -> t -> !t.get("nuoc").equals(p[1]);
			case NUOC1 -> t -> t.get("nuoc").equals(p[1]);
			case CO2 -> {
				int i = Integer.parseInt(p[1]);
				yield t -> {
					int k = thuTuCo(ch, t.get("co"));
					return k == i || k == (i + 1) % 5;
				};
			}
			case NAM -> {
				int thoi = (Integer.parseInt(p[1]) + Integer.parseInt(p[2])) / 200;
				yield t -> thuTuThoi(ch, t.get("thoi")) == thoi;
			}
			case TRUOC -> t -> t.get("thutu").indexOf(p[1]) < t.get("thutu").indexOf(p[2]);
			case HUONG -> {
				int h = Integer.parseInt(p[1]);
				yield t -> {
					SoSu.DiTich a = noi(v, di, t.get("di")), b = noi(v, di, t.get("den"));
					return huongSo(b.mx - a.mx, b.mz - a.mz) == h;
				};
			}
			case NGAY -> {
				int d = Integer.parseInt(p[1]);
				yield t -> Math.abs(quang(noi(v, di, t.get("di")), noi(v, di, t.get("den"))) - d) <= 50;
			}
			case HODI -> t -> noi(v, di, t.get("di")).ho.equals(p[1]);
			case DENKHONG -> t -> !t.get("den").equals(p[1]);
			case PHAN -> {
				int a = Integer.parseInt(p[1]), b = Integer.parseInt(p[2]);
				String s = a + "/" + (a + b);
				yield t -> t.get("phan").equals(s);
			}
			case NOI2 -> t -> t.get("noi").equals(p[1]) || t.get("noi").equals(p[2]);
		};
	}

	private static SoSu.DiTich noi(SoSu.Vu v, Map<String, SoSu.DiTich> di, String vai) {
		return di.get(v.noi.get(vai));
	}

	private static int thuTuCo(KichBan.Chung ch, String ma) {
		for (int i = 0; i < ch.co().size(); i++) if (ch.co().get(i).ma().equals(ma)) return i;
		throw new IllegalStateException("co la: " + ma);
	}

	private static int thuTuThoi(KichBan.Chung ch, String ma) {
		for (int i = 0; i < ch.thoi().size(); i++) if (ch.thoi().get(i).ma().equals(ma)) return i;
		throw new IllegalStateException("thoi la: " + ma);
	}

	/** 0 = bắc, theo chiều kim đồng hồ; cùng cách làm tròn với DqCoSu.huong. */
	static int huongSo(double dx, double dz) {
		return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8);
	}

	static double quang(SoSu.DiTich a, SoSu.DiTich b) {
		double dx = (double) a.mx - b.mx, dz = (double) a.mz - b.mz;
		return Math.sqrt(dx * dx + dz * dz);
	}
}
