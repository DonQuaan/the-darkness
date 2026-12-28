package dqraid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import dqboss.SucBen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/** Đọc config/dq-raid.json và vùng nhà ở config/quantri-vungbaove.json. Thiếu hay hỏng thì dùng mặc định. */
final class CauHinh {
	record Vung(String chieu, int x1, int z1, int x2, int z2) {
		/** Cách vùng bao xa theo mặt ngang (0 = ở trong). */
		double cach(double x, double z) {
			return Math.hypot(Math.max(0, Math.max(x1 - x, x - x2)), Math.max(0, Math.max(z1 - z, z - z2)));
		}
	}

	static int chuKy = 10;
	/** Luật chuông: mỗi raid đã đánh thì đợi lâu thêm chừng này ngày. */
	static int chuKyThem = 2;
	/** Đợi lâu nhất chừng này ngày, 0 = không trần. */
	static int chuKyTran = 30;
	static int tranSong = 45;
	static double heSoMau = 1;
	static double heSoSatThuong = 1;
	static final Set<String> boQua = new HashSet<>();
	/** Loài nặng đô: mỗi đợt không quá chừng này con, và cả phiên raid không quá chừng này con sống cùng lúc. */
	private static final Map<String, Integer> TRAN_GOC = Map.of("minecraft:ravager", 2, "minecraft:evoker", 2, "minecraft:ghast", 3, BeQuai.WARDEN, 1,
		"minecraft:shulker", 3, "minecraft:guardian", 2, "minecraft:phantom", 6, "minecraft:piglin_brute", 3, "minecraft:breeze", 3, "minecraft:illusioner", 2);
	static final Map<String, Integer> tranLoai = new HashMap<>(TRAN_GOC);
	static int wardenTuNguoi = 2;
	/** Số raid liền nhau (tính cả raid đang đánh) không lặp trùm, không lặp chủ đề quái; 0 = không tránh. */
	static int tranhTrum = 3;
	static int tranhChuDe = 2;
	/** Đợt được bốc chủ đề khó hơn chủ đề theo thứ tự của nó tối đa chừng này bậc; 0 = đúng thứ tự. */
	static int cuaSoChuDe = 2;
	/** Số giây đợi quái vừa bị gỡ nạp theo chunk trở lại trước khi thả con khác thay. */
	static int doiNapLai = 10;
	static SucBen.So liDon = SucBen.So.GOC;
	static List<Vung> vung = List.of();

	private CauHinh() {}

	/** Số ngày chờ chuông sáng lại khi đã đánh soRaid raid. Trần thấp hơn mức gốc thì lấy mức gốc. */
	static int chuKyCua(int soRaid) {
		int n = chuKy + chuKyThem * Math.max(0, soRaid);
		return chuKyTran > 0 ? Math.min(n, Math.max(chuKy, chuKyTran)) : n;
	}

	static void doc() {
		Path thuMuc = FabricLoader.getInstance().getConfigDir();
		JsonObject o = tep(thuMuc.resolve("dq-raid.json"));
		try {
			if (o.has("chuKyNgay")) chuKy = Math.clamp(o.get("chuKyNgay").getAsInt(), 1, 1000);
			if (o.has("chuKyThemNgay")) chuKyThem = Math.clamp(o.get("chuKyThemNgay").getAsInt(), 0, 100);
			if (o.has("chuKyTranNgay")) chuKyTran = Math.clamp(o.get("chuKyTranNgay").getAsInt(), 0, 1000);
			if (o.has("tranQuaiSong")) tranSong = Math.clamp(o.get("tranQuaiSong").getAsInt(), 8, 80);
			if (o.has("heSoMau")) heSoMau = Math.clamp(o.get("heSoMau").getAsDouble(), 0.2, 5);
			if (o.has("heSoSatThuong")) heSoSatThuong = Math.clamp(o.get("heSoSatThuong").getAsDouble(), 0.1, 5);
			liDon = SucBen.So.doc(o, x -> DqRaid.LOG.error("[Raid] {}", x));
			if (o.has("wardenTuNguoi")) wardenTuNguoi = Math.clamp(o.get("wardenTuNguoi").getAsInt(), 1, 99);
			if (o.has("tranhLapTrumRaid")) tranhTrum = Math.clamp(o.get("tranhLapTrumRaid").getAsInt(), 0, 16);
			if (o.has("tranhLapChuDeRaid")) tranhChuDe = Math.clamp(o.get("tranhLapChuDeRaid").getAsInt(), 0, 16);
			if (o.has("cuaSoChuDe")) cuaSoChuDe = Math.clamp(o.get("cuaSoChuDe").getAsInt(), 0, 8);
			if (o.has("doiNapLaiGiay")) doiNapLai = Math.clamp(o.get("doiNapLaiGiay").getAsInt(), 0, 600);
			tranLoai.clear();
			tranLoai.putAll(TRAN_GOC);
			if (o.has("tranLoai")) o.getAsJsonObject("tranLoai").entrySet().forEach(x -> tranLoai.put(x.getKey(), Math.clamp(x.getValue().getAsInt(), 0, 80)));
			boQua.clear();
			if (o.has("boQua")) o.getAsJsonArray("boQua").forEach(x -> boQua.add(x.getAsString()));
		} catch (RuntimeException e) {
			DqRaid.LOG.error("[Raid] dq-raid.json sai kieu, dung mac dinh phan con lai: {}", e.toString());
		}
		List<Vung> v = new ArrayList<>();
		try {
			JsonObject b = tep(thuMuc.resolve("quantri-vungbaove.json"));
			if (b.has("vung")) for (var x : b.getAsJsonArray("vung")) {
				JsonObject y = x.getAsJsonObject();
				var t = y.getAsJsonArray("tu");
				var d = y.getAsJsonArray("den");
				v.add(new Vung(y.get("chieu").getAsString(), Math.min(t.get(0).getAsInt(), d.get(0).getAsInt()), Math.min(t.get(2).getAsInt(), d.get(2).getAsInt()),
					Math.max(t.get(0).getAsInt(), d.get(0).getAsInt()), Math.max(t.get(2).getAsInt(), d.get(2).getAsInt())));
			}
		} catch (RuntimeException e) {
			DqRaid.LOG.error("[Raid] quantri-vungbaove.json hong: {}", e.toString());
		}
		vung = v;
		DqRaid.LOG.info("[Raid] chu ky {} ngay, {} vung nha", chuKy, vung.size());
	}

	private static JsonObject tep(Path f) {
		if (!Files.exists(f)) return new JsonObject();
		try {
			return JsonParser.parseString(Files.readString(f)).getAsJsonObject();
		} catch (Exception e) {
			DqRaid.LOG.error("[Raid] khong doc duoc {}: {}", f, e.toString());
			return new JsonObject();
		}
	}
}
