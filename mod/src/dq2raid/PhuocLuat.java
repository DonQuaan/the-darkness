package dq2raid;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import org.jspecify.annotations.Nullable;

/**
 * Phần tính của phước giữa đợt: đọc tệp ph_*, rút ba phước, sổ chọn của một trận (nằm trong Tran.nho), hệ số của các phước đang giữ.
 * Không đụng game. Phước chồng nhiều lần là nhiều dòng giống nhau trong danh sách, nên hệ số tự nhân và số cộng tự cộng.
 */
final class PhuocLuat {
	static final String NGAN = "raid-phuoc";
	static final int SO_CHON = 3;
	/** Luật biết làm; "chi_so" là phước cộng số, các luật còn lại đổi cách đánh. */
	static final Set<String> LUAT = Set.of("chi_so", "no_lan", "roi", "xa", "khien_dung", "chay", "khom", "don_nhip", "doi_tay", "mo_hang", "dut_diem",
		"ha_hoi", "tra_khien", "day_lui", "mau_thap", "thay_ban", "tua_lung");
	/** Số chỉnh chỉ số người: nhóm nhân (1 là không đổi) và nhóm cộng (0 là không đổi). Phước nào cũng được mang, kể cả làm giá phải trả. */
	static final List<String> CHI_SO_NHAN = List.of("mau", "toc", "toc_danh");
	static final List<String> CHI_SO_CONG = List.of("mau_them", "giap", "lui");

	record Muc(String ma, String ten, String moTa, String luat, String loai, boolean chong, boolean canDoi, boolean canVai, Map<String, Double> so) {
		double so(String k, double macDinh) {
			return so.getOrDefault(k, macDinh);
		}
	}

	/** Tình huống lúc một đòn xảy ra. chuoi: số đòn liền trước đã đánh đúng con này; doiCon: vừa đánh một con khác. */
	record Tinh(double mauMinh, double mauDoi, double cach, boolean roi, boolean chay, boolean khom, boolean coNga, boolean coBan, int chuoi, boolean doiCon) {
		static final Tinh THUONG = new Tinh(1, 0.7, 5, false, false, false, false, false, 0, false);
	}

	/** Sổ của một người trong một trận. */
	static final class Nguoi {
		final List<Muc> co = new ArrayList<>();
		/** Đang chờ chọn; rỗng là không chờ. */
		List<Muc> moi = List.of();
		int dot;
		int conCho;
		// Đếm lúc đang đánh, bỏ khi người ấy thoát.
		int soDon;
		int chuoi;
		int dungYen;
		int khienLuc;
		int traLuc;
		int dayLuc;
		int lucDanh = -1;
		@Nullable UUID mucTieu;
		boolean coNga;
		boolean coBan;
		/** Đã chết trong trận và chưa về lại sân. */
		boolean boMang;
		/** Máu cộng tim vàng ngay trước đòn đang chịu; âm là chưa ghi. */
		double mauTruoc = -1;
		double x;
		double z;

		void quen() {
			soDon = chuoi = dungYen = 0;
			mucTieu = null;
			lucDanh = -1;
			coNga = coBan = false;
		}
	}

	private PhuocLuat() {}

	// ---------- Đọc và rút ----------
	static @Nullable Muc doc(JsonObject o) {
		String luat = Json2.chu(o, "luat", "");
		if (!Json2.chu(o, "kieu", "").equals("phuoc") || !LUAT.contains(luat)) return null;
		Map<String, Double> so = new LinkedHashMap<>();
		if (o.get("so") instanceof JsonObject s) for (Map.Entry<String, JsonElement> e : s.entrySet()) so.put(e.getKey(), e.getValue().getAsDouble());
		return new Muc(Json2.chu(o, "ma", ""), Json2.chu(o, "ten", ""), Json2.chu(o, "mo_ta", ""), luat, Json2.chu(o, "loai", ""),
			Json2.co(o, "chong", false), Json2.co(o, "can_doi", false), Json2.co(o, "can_vai", false), Map.copyOf(so));
	}

	static List<Muc> kho(Collection<JsonObject> tep) {
		List<Muc> ra = new ArrayList<>();
		for (JsonObject o : tep) if (doc(o) instanceof Muc m) ra.add(m);
		return ra;
	}

	/** Còn nhận thêm được: chưa có, hoặc chồng được mà chưa đủ số lần ghi ở toi_da_chong (thiếu khoá thì không giới hạn). */
	static boolean conNhan(Muc m, List<Muc> daCo) {
		int n = Collections.frequency(daCo, m);
		return n == 0 || m.chong && n < m.so("toi_da_chong", Double.MAX_VALUE);
	}

	/** Ba phước khác loại: bỏ phước đã có (trừ phước còn chồng được), phước cần đồng đội khi đi một mình, phước cần vai khi chưa theo vai. */
	static List<Muc> rut(List<Muc> kho, List<Muc> daCo, int soNguoi, boolean coVai, RandomGenerator r) {
		List<Muc> con = new ArrayList<>(kho);
		con.removeIf(m -> !conNhan(m, daCo) || m.canDoi && soNguoi < 2 || m.canVai && !coVai);
		List<Muc> ra = new ArrayList<>();
		Set<String> loai = new HashSet<>();
		while (ra.size() < SO_CHON && !con.isEmpty()) {
			Muc m = con.remove(r.nextInt(con.size()));
			if (loai.add(m.loai)) ra.add(m);
		}
		return ra;
	}

	// ---------- Sổ của trận ----------
	@SuppressWarnings("unchecked")
	static Map<UUID, Nguoi> so(MoRaid.Tran t) {
		return (Map<UUID, Nguoi>) t.nho().computeIfAbsent(NGAN, k -> new HashMap<UUID, Nguoi>());
	}

	static @Nullable Nguoi cua(MoRaid.Tran t, UUID ai) {
		return t.nho().get(NGAN) instanceof Map<?, ?> m && m.get(ai) instanceof Nguoi n ? n : null;
	}

	/** Phát ba phước cho từng người; lượt cũ còn treo thì bốc nốt trước. */
	static void moi(MoRaid.Tran t, int dot, Collection<UUID> ai, List<Muc> kho, int cho, Predicate<UUID> coVai, RandomGenerator r) {
		for (UUID u : ai) {
			Nguoi n = so(t).computeIfAbsent(u, k -> new Nguoi());
			boc(n, r);
			n.moi = rut(kho, n.co, t.doi().size(), coVai.test(u), r);
			n.dot = dot;
			n.conCho = cho;
		}
	}

	/** null: lượt ấy đã qua hoặc số thứ tự lạ. */
	static @Nullable Muc chon(Nguoi n, int dot, int i) {
		if (dot != n.dot || i < 0 || i >= n.moi.size()) return null;
		Muc m = n.moi.get(i);
		n.co.add(m);
		n.moi = List.of();
		return m;
	}

	static @Nullable Muc boc(Nguoi n, RandomGenerator r) {
		return n.moi.isEmpty() ? null : chon(n, n.dot, r.nextInt(n.moi.size()));
	}

	/** Trừ giờ chờ; ai hết giờ thì bốc giúp. Trả những phước vừa bốc. */
	static Map<UUID, Muc> troi(MoRaid.Tran t, int buoc, RandomGenerator r) {
		Map<UUID, Muc> ra = new LinkedHashMap<>();
		so(t).forEach((u, n) -> {
			if (n.moi.isEmpty()) return;
			n.conCho -= buoc;
			if (n.conCho <= 0 && boc(n, r) instanceof Muc m) ra.put(u, m);
		});
		return ra;
	}

	static boolean xong(MoRaid.Tran t, Collection<UUID> ai) {
		return ai.stream().allMatch(u -> cua(t, u) instanceof Nguoi n ? n.moi.isEmpty() : true);
	}

	// ---------- Đồng đội và đòn chịu ----------
	/** Đồng đội tính là ngã: đang gục, đang chết, hoặc đã bỏ mạng mà chưa về lại sân. Rút lui giữa trận không tính. */
	static boolean nga(boolean song, boolean guc, boolean trongSan, boolean daChet) {
		return guc || !song || daChet && !trongSan;
	}

	/** Máu và tim vàng mất thật của đòn vừa chịu; truoc âm là đòn bị đỡ trọn, không đi qua lớp đòn. */
	static double mat(double truoc, double sau) {
		return truoc < 0 ? 0 : Math.max(0, truoc - sau);
	}

	// ---------- Đếm đòn và hệ số ----------
	/** Đòn quét kèm: cùng nhịp với đòn chính mà trúng con khác. Không tính là một đòn mới. */
	static boolean laQuet(Nguoi n, UUID muc, int nay) {
		return nay == n.lucDanh && !muc.equals(n.mucTieu);
	}

	/** Ghi một đòn thường vào sổ; false khi chỉ là đòn quét kèm. */
	static boolean ghiDon(Nguoi n, UUID muc, int nay) {
		if (laQuet(n, muc, nay)) return false;
		n.chuoi = muc.equals(n.mucTieu) ? n.chuoi + 1 : 1;
		n.mucTieu = muc;
		n.lucDanh = nay;
		n.soDon++;
		return true;
	}

	/** Hệ số đòn mình đánh ra. */
	static double gay(List<Muc> co, Tinh t) {
		double v = 1;
		for (Muc m : co) v *= switch (m.luat) {
			case "chi_so" -> m.so("gay", 1);
			case "mau_thap" -> t.mauMinh < m.so("nguong", 0) ? m.so("gay", 1) : 1;
			case "thay_ban" -> t.coNga ? m.so("gay", 1) : 1;
			case "mo_hang" -> m.so(t.mauDoi >= 0.999 ? "gay" : "sau", 1);
			case "dut_diem" -> t.mauDoi < m.so("nguong", 0) ? m.so("gay", 1) : t.mauDoi >= 0.999 ? m.so("day", 1) : 1;
			case "xa" -> t.cach >= m.so("xa", 99) ? m.so("gay", 1) : t.cach < m.so("gan", 0) ? m.so("phat", 1) : 1;
			case "don_nhip" -> 1 + m.so("moi", 0) * Math.min(t.chuoi, m.so("toi_da", 0));
			case "doi_tay" -> t.doiCon ? m.so("gay", 1) : t.chuoi > 0 ? m.so("cung", 1) : 1;
			case "roi" -> m.so(t.roi ? "gay" : "dat", 1);
			case "khom" -> t.khom ? m.so("gay", 1) : 1;
			default -> 1;
		};
		return v;
	}

	/** Hệ số đòn mình phải chịu. */
	static double chiu(List<Muc> co, Tinh t) {
		double v = 1;
		for (Muc m : co) v *= switch (m.luat) {
			case "chi_so" -> m.so("chiu", 1);
			case "thay_ban" -> t.coNga ? m.so("chiu", 1) : 1;
			case "chay" -> m.so(t.chay ? "chiu" : "dung", 1);
			case "khom" -> t.khom ? m.so("chiu", 1) : 1;
			case "tua_lung" -> m.so(t.coBan ? "chiu" : "le", 1);
			default -> 1;
		};
		return v;
	}

	/** Hệ số thời gian hồi chiêu vai lúc vừa ra chiêu. */
	static double hoi(List<Muc> co, double mauMinh) {
		double v = 1;
		for (Muc m : co) if (m.luat.equals("chi_so") || m.luat.equals("mau_thap") && mauMinh < m.so("nguong", 0)) v *= m.so("hoi", 1);
		return v;
	}

	static double loc(List<Muc> co) {
		return nhan(co, "loc");
	}

	static double nhan(List<Muc> co, String k) {
		double v = 1;
		for (Muc m : co) v *= m.so(k, 1);
		return v;
	}

	static double cong(List<Muc> co, String k) {
		double v = 0;
		for (Muc m : co) v += m.so(k, 0);
		return v;
	}

	/** Đòn thứ dem (đếm từ 1) có rơi đúng nhịp moi không. */
	static boolean dungNhip(int dem, double moi) {
		return moi >= 1 && dem > 0 && dem % (int) moi == 0;
	}
}
