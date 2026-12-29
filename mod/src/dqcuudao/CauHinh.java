package dqcuudao;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cấu hình dq-cuudao.json. Thiếu tệp, thiếu khoá hay khoá hỏng thì khoá đó dùng mặc định. */
final class CauHinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqcuudao");

	/** Phí và ngưỡng của một cảnh giới; o = số ô huyệt (tổng). */
	record Canh(int tuVi, int xp, int ngoc, int thoi, int o) {}

	record Boss(List<String> boss, double mau, double satThuong) {}

	private static final Map<Dao, Map<String, Double>> DIEM = new EnumMap<>(Dao.class);
	static List<String> quangThem, loaiTruMon, loaiTruDat;
	static int nguong, nguongIt, nguongDa, hoi, hoiLua;
	static int tranPhutDao, tranPhutTong;
	static double heSoMay, buGioHeSo;
	static int buGioTranDao, buGioTranTong;
	/** Đúng 3 dòng: Luyện Khí, Trúc Cơ, Kim Đan. */
	static List<Canh> canhGioi;
	static int hanGiay, choPhut, tranhNha, xa, nhipMs;
	static double phanCong;
	static Boss trucCo, kimDan;
	/** Bảng món văn kiếp ghi đè, VanKiep tự đọc. */
	static JsonObject vanKiep;

	static {
		macDinh();
	}

	private CauHinh() {}

	/** Điểm gốc của một việc; khoá lạ là lỗi lập trình. */
	static double diem(Dao d, String khoa) {
		Double v = DIEM.get(d).get(khoa);
		if (v == null) throw new IllegalArgumentException("khong co diem " + d.ma + "." + khoa);
		return v;
	}

	private static void diemMacDinh(Dao d, Object... capDoi) {
		Map<String, Double> m = new LinkedHashMap<>();
		for (int i = 0; i < capDoi.length; i += 2) m.put((String) capDoi[i], ((Number) capDoi[i + 1]).doubleValue());
		DIEM.put(d, m);
	}

	private static void macDinh() {
		diemMacDinh(Dao.KHAISON, "than", 1, "thachanh", 1, "vangnether", 1, "sat", 2, "dong", 2, "vang", 3, "dado", 3, "lapis", 3, "kimcuong", 8, "ngoc", 8,
			"codai", 20, "khac", 3, "da", 0.05);
		diemMacDinh(Dao.SATPHAT, "quai", 3, "hang", 10, "boss", 200, "raid", 150);
		diemMacDinh(Dao.VIENDU, "di", 1, "thuyen", 0.5, "bay", 0.2, "ruong", 15);
		diemMacDinh(Dao.KIENTAO, "dat", 0.4, "dua", 0.1);
		diemMacDinh(Dao.DIENVIEN, "cay", 0.3, "bidua", 0.5, "mia", 0.1, "go", 0.25);
		diemMacDinh(Dao.HOATHUC, "mon", 0.5, "banhkem", 2);
		diemMacDinh(Dao.NGUAN, "ca", 4, "boi", 1);
		diemMacDinh(Dao.NGUTHU, "sinh", 4, "thuan", 15, "cuoi", 0.4);
		diemMacDinh(Dao.PHUKHI, "ban", 4, "de", 1);
		List<String> quang = new ArrayList<>();
		for (String q : new String[] {"angelite", "bronze", "deepslate_bronze", "moonstone", "onyx", "platinum", "ruby", "sapphire", "silver", "steel", "sunstone",
			"tanzanite", "topaz", "turmaline", "uranium"}) quang.add("new_ores_26_3_neo:" + q + "_ore");
		quangThem = List.copyOf(quang);
		loaiTruMon = List.of("minecraft:honey_bottle");
		loaiTruDat = List.of("minecraft:scaffolding");
		nguong = 250;
		nguongIt = 500;
		nguongDa = 100;
		hoi = 10;
		hoiLua = 25;
		tranPhutDao = 40;
		tranPhutTong = 60;
		heSoMay = 0.2;
		buGioHeSo = 0.5;
		buGioTranDao = 800;
		buGioTranTong = 3000;
		canhGioi = List.of(new Canh(500, 100, 0, 0, 2), new Canh(3000, 1000, 16, 0, 5), new Canh(10_000, 4000, 64, 1, 10));
		hanGiay = 360;
		choPhut = 10;
		tranhNha = 48;
		xa = 64;
		phanCong = 0.9;
		nhipMs = 38;
		trucCo = new Boss(List.of("moc_tinh", "tho_mo", "pharaoh"), 0.35, 0.6);
		kimDan = new Boss(List.of("tuong_quan", "heo_vuong", "bang_vuong"), 0.7, 0.8);
		vanKiep = new JsonObject();
	}

	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		JsonObject o;
		try {
			o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
		} catch (Exception e) {
			LOG.error("[CuuDao] khong doc duoc {}, dung mac dinh: {}", tep, e.toString());
			return;
		}
		khoa(o, "diem", "diem", v -> {
			JsonObject g = v.getAsJsonObject();
			for (Dao d : Dao.values()) {
				khoa(g, d.ma, "diem." + d.ma, x -> {
					JsonObject m = x.getAsJsonObject();
					for (var e : DIEM.get(d).entrySet()) khoa(m, e.getKey(), "diem." + d.ma + "." + e.getKey(), s -> e.setValue(thuc(s, 0, 500)));
				});
			}
		});
		khoa(o, "quangThem", "quangThem", v -> quangThem = maKhoi(chuoi(v)));
		khoa(o, "loaiTruMon", "loaiTruMon", v -> loaiTruMon = chuoi(v));
		khoa(o, "loaiTruDat", "loaiTruDat", v -> loaiTruDat = chuoi(v));
		khoa(o, "tuoi", "tuoi", v -> {
			JsonObject g = v.getAsJsonObject();
			khoa(g, "nguong", "tuoi.nguong", x -> nguong = so(x, 10, 100_000));
			khoa(g, "nguongIt", "tuoi.nguongIt", x -> nguongIt = so(x, 10, 100_000));
			khoa(g, "nguongDa", "tuoi.nguongDa", x -> nguongDa = so(x, 10, 100_000));
			khoa(g, "hoi", "tuoi.hoi", x -> hoi = so(x, 0, 100_000));
			khoa(g, "hoiLua", "tuoi.hoiLua", x -> hoiLua = so(x, 0, 100_000));
		});
		khoa(o, "tranPhutDao", "tranPhutDao", v -> tranPhutDao = so(v, 1, 1000));
		khoa(o, "tranPhutTong", "tranPhutTong", v -> tranPhutTong = so(v, 1, 1000));
		khoa(o, "heSoMay", "heSoMay", v -> heSoMay = thuc(v, 0, 1));
		khoa(o, "buGio", "buGio", v -> {
			JsonObject g = v.getAsJsonObject();
			khoa(g, "heSo", "buGio.heSo", x -> buGioHeSo = thuc(x, 0, 10));
			khoa(g, "tranDao", "buGio.tranDao", x -> buGioTranDao = so(x, 0, 1_000_000));
			khoa(g, "tranTong", "buGio.tranTong", x -> buGioTranTong = so(x, 0, 10_000_000));
		});
		khoa(o, "canhGioi", "canhGioi", v -> {
			var a = v.getAsJsonArray();
			if (a.size() != 3) throw new IllegalArgumentException("canhGioi can dung 3 dong, co " + a.size());
			List<Canh> moi = new ArrayList<>();
			for (JsonElement e : a) {
				JsonObject c = e.getAsJsonObject();
				moi.add(new Canh(so(c.get("tuVi"), 0, 1_000_000_000), so(c.get("xp"), 0, 10_000_000), so(c.get("ngoc"), 0, 2304), so(c.get("thoi"), 0, 2304),
					so(c.get("o"), 0, 27)));
			}
			canhGioi = List.copyOf(moi);
		});
		khoa(o, "voKiep", "voKiep", v -> {
			JsonObject g = v.getAsJsonObject();
			khoa(g, "hanGiay", "voKiep.hanGiay", x -> hanGiay = so(x, 10, 3600));
			khoa(g, "choPhut", "voKiep.choPhut", x -> choPhut = so(x, 0, 1440));
			khoa(g, "tranhNha", "voKiep.tranhNha", x -> tranhNha = so(x, 0, 1000));
			khoa(g, "xa", "voKiep.xa", x -> xa = so(x, 8, 1000));
			khoa(g, "phanCong", "voKiep.phanCong", x -> phanCong = thuc(x, 0, 1));
			khoa(g, "nhipMs", "voKiep.nhipMs", x -> nhipMs = so(x, 1, 1000));
			khoa(g, "trucCo", "voKiep.trucCo", x -> trucCo = boss(x));
			khoa(g, "kimDan", "voKiep.kimDan", x -> kimDan = boss(x));
		});
		khoa(o, "vanKiep", "vanKiep", v -> vanKiep = v.getAsJsonObject());
	}

	private static Boss boss(JsonElement v) {
		JsonObject o = v.getAsJsonObject();
		List<String> ds = chuoi(o.get("boss"));
		if (ds.isEmpty()) throw new IllegalArgumentException("boss rong");
		return new Boss(ds, thuc(o.get("mau"), 0.1, 1.5), thuc(o.get("satThuong"), 0.1, 1.5));
	}

	/** Bỏ mã sai dạng: nơi dùng gọi Identifier trong nhịp server, không được ném. */
	private static List<String> maKhoi(List<String> ds) {
		return ds.stream().filter(m -> {
			boolean dung = Identifier.tryParse(m) != null;
			if (!dung) LOG.error("[CuuDao] quangThem: bo ma sai dang \"{}\"", m);
			return dung;
		}).toList();
	}

	private static List<String> chuoi(JsonElement v) {
		List<String> ds = new ArrayList<>();
		for (JsonElement e : v.getAsJsonArray()) {
			if (!e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("can chuoi: " + e);
			ds.add(e.getAsString());
		}
		return List.copyOf(ds);
	}

	private static void khoa(JsonObject o, String ten, String nhan, Consumer<JsonElement> ham) {
		JsonElement v = o.get(ten);
		if (v == null) return;
		try {
			ham.accept(v);
		} catch (RuntimeException e) {
			LOG.error("[CuuDao] khoa {} hong, dung mac dinh: {}", nhan, e.toString());
		}
	}

	private static double thuc(JsonElement v, double min, double max) {
		if (!v.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("can so: " + v);
		double n = v.getAsDouble();
		if (!(n >= min && n <= max)) throw new IllegalArgumentException(n + " ngoai khoang " + min + ".." + max);
		return n;
	}

	private static int so(JsonElement v, int min, int max) {
		double n = thuc(v, min, max);
		if (n != Math.rint(n)) throw new IllegalArgumentException("can so nguyen: " + n);
		return (int) n;
	}
}
