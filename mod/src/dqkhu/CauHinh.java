package dqkhu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cấu hình dq-khu.json. Thiếu tệp, thiếu khoá hay khoá hỏng thì khoá đó dùng mặc định. */
final class CauHinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");

	/** Phần thêm sát thương và máu thêm (nửa tim = 1) khi đã sáng đủ số ô. */
	record Phuc(double satThuong, int mau) {}

	static String tam;
	static int canhO, soVanh, sangSanToiDa, tranhNha, dungRe, goRe, vong, tranQuai, trongGiay, choLaiGiay;
	static int congDiem, haiDangDiem, tinhGiay, tinhGiayNhom, tinhBanKinh, thuKhuGiay, denToiDa, denXp, denTt;
	/** Các cặp dưới đây: phần tử 0 là vành 1, phần tử 1 là vành 2. */
	static int[] soRe, chienGiay, ttRe, ttThuKhu, thuKhuMau, buNgay;
	/** Số ô sáng tối thiểu -> phúc. */
	static final TreeMap<Integer, Phuc> phuc = new TreeMap<>();
	/** Id món hoặc "#tag" -> điểm x10. */
	static final Map<String, Integer> diemHang = new LinkedHashMap<>();

	static {
		macDinh();
	}

	private CauHinh() {}

	private static void macDinh() {
		tam = "diemsinh";
		canhO = 512;
		soVanh = 2;
		soRe = new int[] {2, 3};
		sangSanToiDa = 4;
		tranhNha = 48;
		dungRe = 96;
		goRe = 120;
		chienGiay = new int[] {90, 120};
		vong = 24;
		tranQuai = 8;
		trongGiay = 30;
		choLaiGiay = 60;
		congDiem = 600;
		haiDangDiem = 1500;
		tinhGiay = 360;
		tinhGiayNhom = 240;
		tinhBanKinh = 8;
		ttRe = new int[] {40, 45};
		ttThuKhu = new int[] {52, 85};
		thuKhuMau = new int[] {150, 250};
		thuKhuGiay = 300;
		buNgay = new int[] {0, 10};
		phuc.clear();
		phuc.put(3, new Phuc(0.01, 0));
		phuc.put(8, new Phuc(0.02, 2));
		phuc.put(20, new Phuc(0.04, 2));
		denToiDa = 5;
		denXp = 200;
		denTt = 160;
		diemHang.clear();
		for (String k : new String[] {"minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate", "minecraft:cobbled_deepslate", "#minecraft:sand"}) diemHang.put(k, 2);
		for (String k : new String[] {"minecraft:rotten_flesh", "minecraft:bone", "minecraft:string", "minecraft:gunpowder", "minecraft:spider_eye"}) diemHang.put(k, 6);
		diemHang.put("minecraft:arrow", 4); // dân làng đổi 1 ngọc lục bảo lấy 16 tên: để cao thì gỗ, que, ngọc, tên là lời
		diemHang.put("minecraft:bone_meal", 2); // một xương (6) ra ba bột: bột phải dưới một phần ba xương, không thì chế là lời
		diemHang.put("minecraft:slime_ball", 15);
		diemHang.put("#minecraft:logs", 20);
		diemHang.put("minecraft:blaze_rod", 40);
		diemHang.put("minecraft:ender_pearl", 200);
	}

	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		JsonObject o;
		try {
			o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
		} catch (Exception e) {
			LOG.error("[Khu] khong doc duoc {}, dung mac dinh: {}", tep, e.toString());
			return;
		}
		khoa(o, "tam", v -> {
			if (!v.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("phai la chuoi");
			tam = v.getAsString();
		});
		khoa(o, "canhO", v -> canhO = so(v, 64, 4096));
		khoa(o, "soVanh", v -> soVanh = so(v, 1, 2));
		khoa(o, "soRe", v -> soRe = cap(v, 1, 4));
		khoa(o, "sangSanToiDa", v -> sangSanToiDa = so(v, 0, 24));
		khoa(o, "tranhNha", v -> tranhNha = so(v, 0, 256));
		khoa(o, "dungRe", v -> dungRe = so(v, 16, 256));
		khoa(o, "goRe", v -> goRe = so(v, 16, 512));
		khoa(o, "chienGiay", v -> chienGiay = cap(v, 10, 3600));
		khoa(o, "vong", v -> vong = so(v, 8, 64));
		khoa(o, "tranQuai", v -> tranQuai = so(v, 1, 32));
		khoa(o, "trongGiay", v -> trongGiay = so(v, 1, 600));
		khoa(o, "choLaiGiay", v -> choLaiGiay = so(v, 0, 3600));
		khoa(o, "congDiem", v -> congDiem = so(v, 1, 1_000_000));
		khoa(o, "haiDangDiem", v -> haiDangDiem = so(v, 1, 1_000_000));
		khoa(o, "tinhGiay", v -> tinhGiay = so(v, 1, 3600));
		khoa(o, "tinhGiayNhom", v -> tinhGiayNhom = so(v, 1, 3600));
		khoa(o, "tinhBanKinh", v -> tinhBanKinh = so(v, 1, 32));
		khoa(o, "ttRe", v -> ttRe = cap(v, 0, 100_000));
		khoa(o, "ttThuKhu", v -> ttThuKhu = cap(v, 0, 100_000));
		khoa(o, "thuKhuMau", v -> thuKhuMau = cap(v, 1, 1000));
		khoa(o, "thuKhuGiay", v -> thuKhuGiay = so(v, 10, 3600));
		khoa(o, "buNgay", v -> buNgay = cap(v, 0, 1000));
		khoa(o, "phuc", v -> {
			TreeMap<Integer, Phuc> m = new TreeMap<>();
			for (var e : v.getAsJsonObject().entrySet()) {
				JsonArray a = e.getValue().getAsJsonArray();
				double st = a.get(0).getAsDouble();
				if (a.size() != 2 || !(st >= 0 && st <= 1)) throw new IllegalArgumentException("phuc sai: " + e.getKey());
				m.put(Integer.parseInt(e.getKey()), new Phuc(st, so(a.get(1), 0, 20)));
			}
			phuc.clear();
			phuc.putAll(m);
		});
		khoa(o, "denToiDa", v -> denToiDa = so(v, 0, 10));
		khoa(o, "denXp", v -> denXp = so(v, 0, 100_000));
		khoa(o, "denTt", v -> denTt = so(v, 0, 100_000));
		khoa(o, "diemHang", v -> {
			Map<String, Integer> m = new LinkedHashMap<>();
			for (var e : v.getAsJsonObject().entrySet()) m.put(e.getKey(), so(e.getValue(), 1, 100_000));
			diemHang.clear();
			diemHang.putAll(m);
		});
	}

	private static void khoa(JsonObject o, String ten, Consumer<JsonElement> ham) {
		JsonElement v = o.get(ten);
		if (v == null) return;
		try {
			ham.accept(v);
		} catch (RuntimeException e) {
			LOG.error("[Khu] khoa {} hong, dung mac dinh: {}", ten, e.toString());
		}
	}

	private static int so(JsonElement v, int min, int max) {
		int n = v.getAsBigDecimal().intValueExact();
		if (n < min || n > max) throw new IllegalArgumentException(n + " ngoai khoang " + min + ".." + max);
		return n;
	}

	private static int[] cap(JsonElement v, int min, int max) {
		JsonArray a = v.getAsJsonArray();
		if (a.size() != 2) throw new IllegalArgumentException("can 2 so");
		return new int[] {so(a.get(0), min, max), so(a.get(1), min, max)};
	}
}
