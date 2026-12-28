package dqcosu;

import com.google.gson.Gson;
import dqchung.CongTac;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Kịch bản nằm trong jar (/cosu/*.json). Đáp án không nằm ở đây. */
final class KichBan {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final List<String> KIEU = List.of("doichieu", "thutu", "duongdi", "loichung");
	private static final Pattern CHO_TRONG = Pattern.compile("\\{([A-Za-z0-9_]+)\\}");

	enum Rang { NUOC2, NUOCKHONG, NUOC1, CO2, NAM, TRUOC, HUONG, NGAY, HODI, DENKHONG, PHAN, NOI2 }

	record Mau(String ma, String o, List<Rang> rang, String chu) {}

	record Bo(String ma, int v, int tap, String kieu, int thu, String ten, String mo, Map<String, List<String>> vai, List<Mau> mau, String luan, String loi, List<String> sach, List<String> nhan,
		String choi) {
		Bo {
			if (nhan == null) nhan = List.of();
			if (choi == null) choi = "";
		}
	}

	record Luat(String ten, String mo) {}

	record Nuoc(String ma, String ten, String mo, List<String> dau, Map<String, Luat> luat) {}

	/** chu = cụm ráp vào câu. */
	record Co(String ma, String chu) {}

	record Thoi(String ma, String ten) {}

	/** co theo thứ tự vòng 0..4; vet.get(i) = các cách tả vết i; ten = họ công trình -> tên cổ. */
	record Chung(List<Nuoc> nuoc, List<Co> co, List<List<String>> vet, List<Thoi> thoi, Map<String, List<String>> ten) {}

	private static List<Bo> ds;
	private static Chung chung;

	private KichBan() {}

	static synchronized List<Bo> tatCa() {
		if (ds != null) return ds;
		List<Bo> ra = new ArrayList<>();
		for (String k : KIEU) {
			try (Reader in = mo(k)) {
				List<Bo> tep = new ArrayList<>();
				for (Bo b : new Gson().fromJson(in, Bo[].class)) {
					soat(b, k);
					tep.add(b);
				}
				ra.addAll(tep);
			} catch (Exception e) {
				LOG.error("[CoSu] kich ban {}.json hong, bo ca tep", k, e);
			}
		}
		ra.sort(Comparator.comparingInt(Bo::tap).thenComparingInt(Bo::thu).thenComparing(Bo::ma));
		ds = List.copyOf(ra);
		LOG.info("[CoSu] nap {} kich ban, cong tac {}", ds.size(), CongTac.bat("cosu") ? "bat" : "tat");
		return ds;
	}

	static @Nullable Bo bo(String ma) {
		for (Bo b : tatCa()) if (b.ma().equals(ma)) return b;
		return null;
	}

	static synchronized Chung chung() {
		if (chung != null) return chung;
		try (Reader in = mo("chung")) {
			Chung c = new Gson().fromJson(in, Chung.class);
			if (c.nuoc().size() != 4 || c.co().size() != 5 || c.vet().size() != 5 || c.thoi().size() != 6 || c.ten().size() != 7) {
				throw new IllegalStateException("chung.json sai so muc");
			}
			chung = c;
			return c;
		} catch (Exception e) {
			throw new IllegalStateException("khong doc duoc /cosu/chung.json", e);
		}
	}

	private static Reader mo(String ten) {
		return new InputStreamReader(Objects.requireNonNull(KichBan.class.getResourceAsStream("/cosu/" + ten + ".json"), ten), StandardCharsets.UTF_8);
	}

	private static void soat(Bo b, String kieu) {
		if (!b.ma().matches("[a-z0-9_]{1,24}")) throw new IllegalStateException("ma la: " + b.ma());
		if (!b.kieu().equals(kieu)) throw new IllegalStateException(b.ma() + ": kieu " + b.kieu());
		for (Object x : new Object[] {b.ten(), b.mo(), b.vai(), b.mau(), b.luan(), b.loi(), b.sach()}) Objects.requireNonNull(x, b.ma());
		if (b.sach().size() != 3 || b.mau().isEmpty()) throw new IllegalStateException(b.ma() + ": can 3 trang sach va it nhat 1 mau");
		for (Mau m : b.mau()) {
			Objects.requireNonNull(m.ma(), b.ma());
			Objects.requireNonNull(m.chu(), b.ma());
			if (!b.vai().containsKey(m.o()) || m.rang().isEmpty() || m.rang().contains(null)) throw new IllegalStateException(b.ma() + "/" + m.ma() + ": vai hay rang la");
		}
	}

	/**
	 * Thay chỗ trống: giá trị của mẩu (v.tham) đè lên giá trị chung của vụ (v.loi). mau = null cho câu mở, lời luận, Lời Để Lại, sách.
	 * Thiếu chỗ nào thì ném lỗi.
	 */
	static String rap(String cau, SoSu.Vu v, @Nullable String mau) {
		Map<String, String> gt = new HashMap<>(v.loi);
		gt.put("cuoi_an", "nơi tắt lửa sau cùng");
		Map<String, String> rieng = mau == null ? null : v.tham.get(mau);
		if (rieng != null) gt.putAll(rieng);
		Matcher m = CHO_TRONG.matcher(cau);
		String ra = m.replaceAll(x -> {
			String s = gt.get(x.group(1));
			if (s == null) throw new IllegalStateException("vu " + v.ma + " mau " + mau + ": thieu cho trong {" + x.group(1) + "}");
			return Matcher.quoteReplacement(s);
		});
		if (ra.indexOf('{') >= 0 || ra.indexOf('}') >= 0) throw new IllegalStateException("vu " + v.ma + ": con ngoac trong cau");
		return ra;
	}
}
