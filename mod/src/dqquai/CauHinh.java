package dqquai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/** Đọc config/dq-quai.json. Mục nào hỏng thì bỏ qua mục đó và dùng số mặc định. */
final class CauHinh {
	/** Farm rơi cần quái vẫn chết như thường, xem XepHang.truocDon. */
	private static final double MAU_TRAN = 1.8;
	private static final double SAT_THUONG_TRAN = 1.5;

	/** mốc ngày -> phần trăm 5 hạng */
	static final TreeMap<Integer, double[]> tyLe = new TreeMap<>();
	static final List<Item> qua = new ArrayList<>();
	static final Set<EntityType<?>> boQua = new HashSet<>();
	static final Set<EntityType<?>> chiManh = new HashSet<>();
	static int hiemNghiGiay = 180;
	static int endNhip = 5;
	static int endThu = 40;
	static int endMoiNhip = 4;
	static int endTran = 48;
	static int endTam = 48;
	static int endDungYen = 20;
	static int xsToiDa = 1;
	static int xsPhut = 10;
	static double xsThoiGianHa = 7;
	static double xsSan = 0.13;
	static double xsTran = 0.195;
	static double xsTocDo = 1.3;
	static double xsLi = 0.6;
	static int xsXp = 25;
	static int xsNghiPhut = 20;
	static final Map<Item, Integer> xsDo = new LinkedHashMap<>();
	static double phaoHoa = 2;

	private CauHinh() {}

	static void doc() {
		Path thuMuc = FabricLoader.getInstance().getConfigDir();
		tyLe.clear();
		qua.clear();
		boQua.clear();
		chiManh.clear();
		xsDo.clear();
		tyLe.put(1, new double[] {20, 75, 5, 0, 0});
		JsonObject o = tep(thuMuc.resolve("dq-quai.json"));
		thu("tyLe", () -> o.getAsJsonObject("tyLe").entrySet().forEach(e -> {
			double[] v = chuanHoa(e.getValue().getAsJsonArray());
			if (v == null) DqQuai.LOG.error("[CauHinh] moc {} = {} co tong khong hop le, bo qua moc nay", e.getKey(), e.getValue());
			else tyLe.put(Integer.parseInt(e.getKey()), v);
		}));
		for (Hang h : Hang.values()) {
			if (h == Hang.THUONG) continue;
			thu("hang." + h.ten(), () -> {
				JsonObject x = o.getAsJsonObject("hang").getAsJsonObject(h.ten());
				h.mau = Math.clamp(x.get("mau").getAsDouble(), 0.3, MAU_TRAN);
				h.satThuong = Math.clamp(x.get("satThuong").getAsDouble(), 0.1, SAT_THUONG_TRAN);
				h.tocDo = Math.clamp(x.get("tocDo").getAsDouble(), 0.5, 1.3);
				h.co = Math.clamp(x.get("co").getAsDouble(), 0.8, 1.25);
				h.xpHeSo = Math.clamp(x.get("xpHeSo").getAsDouble(), 1, 20);
				h.xpSan = Math.clamp(x.get("xpSan").getAsInt(), 0, 200);
				h.rot = Math.clamp(x.get("rot").getAsDouble(), 0, 3);
				h.qua = x.get("qua").getAsDouble();
				h.kimCuong = x.has("kimCuong") ? x.get("kimCuong").getAsDouble() : 0;
				h.sach = x.has("sach") ? x.get("sach").getAsDouble() : 0;
				h.sachBang = x.has("sachBang") ? Identifier.parse(x.get("sachBang").getAsString()) : null;
				JsonElement d = o.getAsJsonObject("tyLeDocDon").get(h.ten());
				h.docDon = d == null ? 0 : d.getAsDouble();
			});
		}
		thu("qua", () -> o.getAsJsonArray("qua").forEach(x -> qua.add(item(x.getAsString()))));
		thu("boQua", () -> o.getAsJsonArray("boQua").forEach(x -> BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(x.getAsString())).ifPresent(boQua::add)));
		thu("chiManh", () -> o.getAsJsonArray("chiManh").forEach(x -> BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(x.getAsString())).ifPresent(chiManh::add)));
		thu("hiemNghiGiay", () -> hiemNghiGiay = Math.max(0, o.get("hiemNghiGiay").getAsInt()));
		thu("theEnd", () -> {
			JsonObject x = o.getAsJsonObject("theEnd");
			endNhip = Math.clamp(x.get("nhip").getAsInt(), 0, 200);
			endThu = Math.clamp(x.get("thu").getAsInt(), 1, 128);
			endMoiNhip = Math.clamp(x.get("moiNhip").getAsInt(), 1, 10);
			endTran = Math.clamp(x.get("tran").getAsInt(), 0, 100);
			endTam = Math.clamp(x.get("tam").getAsInt(), 24, 96);
			endDungYen = Math.clamp(x.get("dungYen").getAsInt(), 0, 600);
		});
		// boss trong danh sách của quantri: loài nào cứ gặp là boss (không kèm điều kiện) thì không xếp hạng
		JsonObject b = tep(thuMuc.resolve("quantri-boss.json"));
		thu("quantri-boss", () -> b.getAsJsonArray("boss").forEach(x -> {
			JsonObject y = x.getAsJsonObject();
			if (y.has("the") || y.has("ten") || y.has("mauTu") || y.has("nbt")) return;
			BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(y.get("loai").getAsString())).ifPresent(boQua::add);
		}));
		thu("xacSong", () -> {
			JsonObject x = o.getAsJsonObject("xacSong");
			xsToiDa = Math.clamp(x.get("toiDaMoiNguoi").getAsInt(), 1, 5);
			xsPhut = Math.clamp(x.get("phut").getAsInt(), 1, 120);
			xsThoiGianHa = Math.clamp(x.get("thoiGianHa").getAsDouble(), 2, 30);
			xsSan = Math.clamp(x.get("san").getAsDouble(), 0, 0.3);
			xsTran = Math.clamp(x.get("tran").getAsDouble(), xsSan, 0.4);
			xsTocDo = Math.clamp(x.get("tocDo").getAsDouble(), 0.5, 1.5);
			xsLi = Math.clamp(x.get("li").getAsDouble(), 0, 1);
			JsonObject t = x.getAsJsonObject("thuong");
			xsXp = Math.clamp(t.get("xp").getAsInt(), 0, 200);
			xsNghiPhut = Math.max(0, t.get("nghiPhut").getAsInt());
			t.getAsJsonObject("do").entrySet().forEach(e -> xsDo.put(item(e.getKey()), Math.clamp(e.getValue().getAsInt(), 1, 64)));
		});
		thu("phaoHoa", () -> phaoHoa = Math.clamp(o.getAsJsonObject("phaoHoa").get("heSo").getAsDouble(), 1, 4));
		DqQuai.LOG.info("[CauHinh] {} moc ngay, bo qua {} loai, phao hoa x{}", tyLe.size(), boQua.size(), phaoHoa);
	}

	/** Đưa 5 số về phần trăm; null nếu tổng không dương hoặc vô hạn (chia ra sẽ thành NaN). */
	static double[] chuanHoa(JsonArray a) {
		double[] v = new double[5];
		double tong = 0;
		for (int i = 0; i < 5; i++) tong += v[i] = Math.max(0, a.get(i).getAsDouble());
		if (!(tong > 0 && Double.isFinite(tong))) return null;
		for (int i = 0; i < 5; i++) v[i] *= 100 / tong;
		return v;
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).orElseThrow(() -> new IllegalArgumentException("khong co " + id));
	}

	private static JsonObject tep(Path f) {
		try {
			return JsonParser.parseString(Files.readString(f)).getAsJsonObject();
		} catch (Exception e) {
			DqQuai.LOG.error("[CauHinh] khong doc duoc {}: {}", f, e.toString());
			return new JsonObject();
		}
	}

	private static void thu(String muc, Runnable r) {
		try {
			r.run();
		} catch (RuntimeException e) {
			DqQuai.LOG.error("[CauHinh] muc {} hong, dung so mac dinh: {}", muc, e.toString());
		}
	}

	/** Phần trăm 5 hạng ở một ngày: nội suy thẳng giữa hai mốc, ngoài hai đầu thì đứng yên. */
	static double[] tyLe(int ngay) {
		var duoi = tyLe.floorEntry(ngay);
		var tren = tyLe.ceilingEntry(ngay);
		if (duoi == null) return tren.getValue();
		if (tren == null || tren.getKey().equals(duoi.getKey())) return duoi.getValue();
		double t = (double) (ngay - duoi.getKey()) / (tren.getKey() - duoi.getKey());
		double[] v = new double[5];
		for (int i = 0; i < 5; i++) v[i] = duoi.getValue()[i] * (1 - t) + tren.getValue()[i] * t;
		return v;
	}
}
