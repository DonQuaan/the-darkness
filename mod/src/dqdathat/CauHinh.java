package dqdathat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cấu hình dq-dathat.json. Thiếu tệp, thiếu khoá hay khoá hỏng thì khoá đó dùng mặc định. */
final class CauHinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");

	static int canhO, cachDiemNghe, ngheGiay, ngheCach;
	static double lechYen;
	static int nhipNot, dienLech, dienHoi, dienToiDa, ngheDuoc;
	/** Theo bậc Tai 1..4. */
	static int[] bacCau, bacViec, oNhoBac, banKinhBac;
	static int tamPhut, theoPhut, theoBanKinh, baiCanDu, phiDau;
	static int tuTam, tuToiDa, soiTam, soiCach, amMoiGiay;
	static int ttCau, cauToiDa, ttViec, phutToiThieu, nganCach, toiDaBai;

	static {
		macDinh();
	}

	private CauHinh() {}

	private static void macDinh() {
		canhO = 512;
		cachDiemNghe = 64;
		ngheGiay = 12;
		ngheCach = 20;
		lechYen = 1.5;
		nhipNot = 8;
		dienLech = 4;
		dienHoi = 30;
		dienToiDa = 4;
		ngheDuoc = 24;
		bacCau = new int[] {1, 4, 8, 16};
		bacViec = new int[] {1, 2, 3, 4};
		oNhoBac = new int[] {0, 2, 6, 12};
		banKinhBac = new int[] {24, 32, 48, 64};
		tamPhut = 10;
		theoPhut = 5;
		theoBanKinh = 24;
		baiCanDu = 3;
		phiDau = 40;
		tuTam = 16;
		tuToiDa = 8;
		soiTam = 8;
		soiCach = 60;
		amMoiGiay = 1;
		ttCau = 12;
		cauToiDa = 30;
		ttViec = 30;
		phutToiThieu = 60;
		nganCach = 1800;
		toiDaBai = 8;
	}

	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		JsonObject o;
		try {
			o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
		} catch (Exception e) {
			LOG.error("[DatHat] khong doc duoc {}, dung mac dinh: {}", tep, e.toString());
			return;
		}
		khoa(o, "canhO", v -> canhO = so(v, 16, 100_000));
		khoa(o, "cachDiemNghe", v -> cachDiemNghe = so(v, 0, 10_000));
		khoa(o, "ngheGiay", v -> ngheGiay = so(v, 1, 600));
		khoa(o, "ngheCach", v -> ngheCach = so(v, 0, 3600));
		khoa(o, "lechYen", v -> lechYen = thuc(v, 0, 64));
		khoa(o, "nhipNot", v -> nhipNot = so(v, 1, 200));
		khoa(o, "dienLech", v -> dienLech = so(v, 0, 64));
		khoa(o, "dienHoi", v -> dienHoi = so(v, 0, 3600));
		khoa(o, "dienToiDa", v -> dienToiDa = so(v, 1, 100));
		khoa(o, "ngheDuoc", v -> ngheDuoc = so(v, 1, 256));
		khoa(o, "bacCau", v -> bacCau = bonSo(v));
		khoa(o, "bacViec", v -> bacViec = bonSo(v));
		khoa(o, "oNhoBac", v -> oNhoBac = bonSo(v));
		khoa(o, "banKinhBac", v -> banKinhBac = bonSo(v));
		khoa(o, "tamPhut", v -> tamPhut = so(v, 1, 10_000));
		khoa(o, "theoPhut", v -> theoPhut = so(v, 1, 10_000));
		khoa(o, "theoBanKinh", v -> theoBanKinh = so(v, 1, 1000));
		khoa(o, "baiCanDu", v -> baiCanDu = so(v, 1, 100));
		khoa(o, "phiDau", v -> phiDau = so(v, 0, 1_000_000));
		khoa(o, "tuTam", v -> tuTam = so(v, 1, 128));
		khoa(o, "tuToiDa", v -> tuToiDa = so(v, 0, 100));
		khoa(o, "soiTam", v -> soiTam = so(v, 1, 16));
		khoa(o, "soiCach", v -> soiCach = so(v, 0, 3600));
		khoa(o, "amMoiGiay", v -> amMoiGiay = so(v, 0, 60));
		khoa(o, "ttCau", v -> ttCau = so(v, 0, 1_000_000));
		khoa(o, "cauToiDa", v -> cauToiDa = so(v, 0, 100_000));
		khoa(o, "ttViec", v -> ttViec = so(v, 0, 1_000_000));
		khoa(o, "phutToiThieu", v -> phutToiThieu = so(v, 0, 100_000));
		khoa(o, "nganCach", v -> nganCach = so(v, 0, 1_000_000));
		khoa(o, "toiDaBai", v -> toiDaBai = so(v, 1, 8));
		LOG.info("[DatHat] da doc {}", tep);
	}

	private static void khoa(JsonObject o, String ten, Consumer<JsonElement> ham) {
		JsonElement v = o.get(ten);
		if (v == null) return;
		try {
			ham.accept(v);
		} catch (RuntimeException e) {
			LOG.error("[DatHat] khoa {} hong, dung mac dinh: {}", ten, e.toString());
		}
	}

	private static int[] bonSo(JsonElement v) {
		var a = v.getAsJsonArray();
		if (a.size() != 4) throw new IllegalArgumentException("can dung 4 so, co " + a.size());
		return new int[] {so(a.get(0), 0, 100_000), so(a.get(1), 0, 100_000), so(a.get(2), 0, 100_000), so(a.get(3), 0, 100_000)};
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
