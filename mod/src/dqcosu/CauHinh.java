package dqcosu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cấu hình dq-cosu.json. Thiếu tệp, thiếu khoá hay khoá hỏng thì khoá đó dùng mặc định. */
final class CauHinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");

	static List<String> ho, loaiTru;
	static int capToiDa, toiThieu, banKinh, cachDiTich, noiGan, noiXa, tranhNha, tranhSinh, tranhChon, quetLamMs, quetNghiMs, quetMsToiDa;
	static int luotMoiLop, cachLuot, dungHo, goHo, khoaPhut, banKinhChon, daoCachGiay, phutToiThieu, banKinhDat, banKinhDat3, giaDoiLuat, doiLuatPhut, nutXa;
	static double giamSai, saiThap;
	/** TT theo số người có công: 1, 2, từ 3. */
	static int[] ttLuan, ttHom;

	static {
		macDinh();
	}

	private CauHinh() {}

	private static void macDinh() {
		ho = List.of("thap", "tan_tich", "den_co", "trai_nha", "bang", "phu_thuy", "illager");
		loaiTru = List.of("mvs:beach_bar", "mvs:bench");
		capToiDa = 2;
		toiThieu = 6;
		banKinh = 4000;
		cachDiTich = 96;
		noiGan = 200;
		noiXa = 1500;
		tranhNha = 48;
		tranhSinh = 96;
		tranhChon = 24;
		quetLamMs = 50;
		quetNghiMs = 50;
		quetMsToiDa = 40;
		luotMoiLop = 4;
		cachLuot = 10;
		dungHo = 48;
		goHo = 64;
		khoaPhut = 20;
		giamSai = 0.2;
		saiThap = 0.4;
		banKinhChon = 12;
		daoCachGiay = 30;
		ttLuan = new int[] {200, 140, 110};
		ttHom = new int[] {100, 70, 55};
		phutToiThieu = 60;
		banKinhDat = 128;
		banKinhDat3 = 192;
		giaDoiLuat = 60;
		doiLuatPhut = 20;
		nutXa = 64;
	}

	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		JsonObject o;
		try {
			o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
		} catch (Exception e) {
			LOG.error("[CoSu] khong doc duoc {}, dung mac dinh: {}", tep, e.toString());
			return;
		}
		khoa(o, "ho", v -> ho = chuoi(v));
		khoa(o, "loaiTru", v -> loaiTru = chuoi(v));
		khoa(o, "capToiDa", v -> capToiDa = so(v, 1, 5));
		khoa(o, "toiThieu", v -> toiThieu = so(v, 1, 1000));
		khoa(o, "banKinh", v -> banKinh = so(v, 100, 1_000_000));
		khoa(o, "cachDiTich", v -> cachDiTich = so(v, 0, 10_000));
		khoa(o, "noiGan", v -> noiGan = so(v, 0, 100_000));
		khoa(o, "noiXa", v -> noiXa = so(v, 1, 100_000));
		khoa(o, "tranhNha", v -> tranhNha = so(v, 0, 1000));
		khoa(o, "tranhSinh", v -> tranhSinh = so(v, 0, 10_000));
		khoa(o, "tranhChon", v -> tranhChon = so(v, 0, 1000));
		khoa(o, "quetLamMs", v -> quetLamMs = so(v, 1, 1000));
		khoa(o, "quetNghiMs", v -> quetNghiMs = so(v, 0, 10_000));
		khoa(o, "quetMsToiDa", v -> quetMsToiDa = so(v, 1, 1000));
		khoa(o, "luotMoiLop", v -> luotMoiLop = so(v, 1, 100));
		khoa(o, "cachLuot", v -> cachLuot = so(v, 1, 200));
		khoa(o, "dungHo", v -> dungHo = so(v, 8, 256));
		khoa(o, "goHo", v -> goHo = so(v, 8, 512));
		khoa(o, "khoaPhut", v -> khoaPhut = so(v, 0, 10_000));
		khoa(o, "giamSai", v -> giamSai = thuc(v, 0, 1));
		khoa(o, "saiThap", v -> saiThap = thuc(v, 0, 1));
		khoa(o, "banKinhChon", v -> banKinhChon = so(v, 1, 256));
		khoa(o, "daoCachGiay", v -> daoCachGiay = so(v, 0, 3600));
		khoa(o, "ttLuan", v -> ttLuan = baSo(v));
		khoa(o, "ttHom", v -> ttHom = baSo(v));
		khoa(o, "phutToiThieu", v -> phutToiThieu = so(v, 0, 100_000));
		khoa(o, "banKinhDat", v -> banKinhDat = so(v, 1, 10_000));
		khoa(o, "banKinhDat3", v -> banKinhDat3 = so(v, 1, 10_000));
		khoa(o, "giaDoiLuat", v -> giaDoiLuat = so(v, 0, 1_000_000));
		khoa(o, "doiLuatPhut", v -> doiLuatPhut = so(v, 0, 10_000));
		khoa(o, "nutXa", v -> nutXa = so(v, 1, 10_000));
		LOG.info("[CoSu] da doc {}, cong tac {}", tep, CongTac.bat("cosu") ? "bat" : "tat");
	}

	private static void khoa(JsonObject o, String ten, Consumer<JsonElement> ham) {
		JsonElement v = o.get(ten);
		if (v == null) return;
		try {
			ham.accept(v);
		} catch (RuntimeException e) {
			LOG.error("[CoSu] khoa {} hong, dung mac dinh: {}", ten, e.toString());
		}
	}

	private static List<String> chuoi(JsonElement v) {
		List<String> ds = new ArrayList<>();
		for (JsonElement e : v.getAsJsonArray()) {
			if (!e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("can chuoi: " + e);
			ds.add(e.getAsString());
		}
		return List.copyOf(ds);
	}

	private static int[] baSo(JsonElement v) {
		var a = v.getAsJsonArray();
		if (a.size() != 3) throw new IllegalArgumentException("can dung 3 so, co " + a.size());
		return new int[] {so(a.get(0), 0, 1_000_000), so(a.get(1), 0, 1_000_000), so(a.get(2), 0, 1_000_000)};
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
