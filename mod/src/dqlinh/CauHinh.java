package dqlinh;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cấu hình dq-linh.json. Thiếu tệp, thiếu khoá hay khoá hỏng thì khoá đó dùng mặc định. */
final class CauHinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqlinh");

	static int bacDiem, capChuaThuc, capThucI, capThuong, giaThucI, hoiChieuGiay, shiftNhip, giaoChienGiay;
	static double tranPhut, heFarm, gayMoiCap, chiuMoiCap, diemQuai, diemManh, diemBoss, heViecRuot;
	/** Mã loại -> điểm mỗi lần làm đúng việc ruột. */
	static final Map<String, Double> diemViec = new LinkedHashMap<>();

	static {
		macDinh();
	}

	private CauHinh() {}

	private static void macDinh() {
		bacDiem = 60;
		tranPhut = 45;
		heFarm = 0.1;
		capChuaThuc = 10;
		capThucI = 20;
		capThuong = 10;
		gayMoiCap = 0.005;
		chiuMoiCap = 0.002;
		giaThucI = 150;
		hoiChieuGiay = 30;
		diemQuai = 5;
		diemManh = 25;
		diemBoss = 400;
		heViecRuot = 3;
		shiftNhip = 8;
		giaoChienGiay = 10;
		diemViec.clear();
		diemViec.put("moc_tinh", 1.0);
		diemViec.put("tho_mo", 3.0);
		diemViec.put("heo_vuong", 3.0);
		diemViec.put("bang_vuong", 30.0);
		diemViec.put("loi_dieu", 10.0);
		diemViec.put("hai_vuong", 15.0);
		diemViec.put("thach_ve", 5.0);
		diemViec.put("nuot_sang", 5.0);
		diemViec.put("diem_vuong", 30.0);
	}

	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		JsonObject o;
		try {
			o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
		} catch (Exception e) {
			LOG.error("[Linh] khong doc duoc {}, dung mac dinh: {}", tep, e.toString());
			return;
		}
		khoa(o, "bacDiem", v -> bacDiem = so(v, 1, 100_000));
		khoa(o, "tranPhut", v -> tranPhut = thuc(v, 0, 1_000_000));
		khoa(o, "heFarm", v -> heFarm = thuc(v, 0, 1));
		khoa(o, "capChuaThuc", v -> capChuaThuc = so(v, 0, 100));
		khoa(o, "capThucI", v -> capThucI = so(v, 0, 100));
		khoa(o, "capThuong", v -> capThuong = so(v, 0, 100));
		khoa(o, "gayMoiCap", v -> gayMoiCap = thuc(v, 0, 1));
		khoa(o, "chiuMoiCap", v -> chiuMoiCap = thuc(v, 0, 1));
		khoa(o, "giaThucI", v -> giaThucI = so(v, 0, 1_000_000));
		khoa(o, "hoiChieuGiay", v -> hoiChieuGiay = so(v, 0, 3600));
		khoa(o, "diemQuai", v -> diemQuai = thuc(v, 0, 1_000_000));
		khoa(o, "diemManh", v -> diemManh = thuc(v, 0, 1_000_000));
		khoa(o, "diemBoss", v -> diemBoss = thuc(v, 0, 1_000_000));
		khoa(o, "heViecRuot", v -> heViecRuot = thuc(v, 0, 100));
		khoa(o, "shiftNhip", v -> shiftNhip = so(v, 1, 100));
		khoa(o, "giaoChienGiay", v -> giaoChienGiay = so(v, 1, 600));
		khoa(o, "diemViec", v -> {
			Map<String, Double> m = new LinkedHashMap<>(diemViec);
			for (var e : v.getAsJsonObject().entrySet()) m.put(e.getKey(), thuc(e.getValue(), 0, 1_000_000));
			diemViec.putAll(m);
		});
	}

	private static void khoa(JsonObject o, String ten, Consumer<JsonElement> ham) {
		JsonElement v = o.get(ten);
		if (v == null) return;
		try {
			ham.accept(v);
		} catch (RuntimeException e) {
			LOG.error("[Linh] khoa {} hong, dung mac dinh: {}", ten, e.toString());
		}
	}

	private static int so(JsonElement v, int min, int max) {
		int n = v.getAsBigDecimal().intValueExact();
		if (n < min || n > max) throw new IllegalArgumentException(n + " ngoai khoang " + min + ".." + max);
		return n;
	}

	private static double thuc(JsonElement v, double min, double max) {
		double n = v.getAsBigDecimal().doubleValue();
		if (!(n >= min && n <= max)) throw new IllegalArgumentException(n + " ngoai khoang " + min + ".." + max);
		return n;
	}
}
