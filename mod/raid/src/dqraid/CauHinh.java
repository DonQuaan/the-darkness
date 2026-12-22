package dqraid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
	static int tranSong = 45;
	static double heSoMau = 1;
	static double heSoSatThuong = 1;
	static final Set<String> boQua = new HashSet<>();
	static List<Vung> vung = List.of();

	private CauHinh() {}

	static void doc() {
		Path thuMuc = FabricLoader.getInstance().getConfigDir();
		JsonObject o = tep(thuMuc.resolve("dq-raid.json"));
		try {
			if (o.has("chuKyNgay")) chuKy = Math.clamp(o.get("chuKyNgay").getAsInt(), 1, 1000);
			if (o.has("tranQuaiSong")) tranSong = Math.clamp(o.get("tranQuaiSong").getAsInt(), 8, 80);
			if (o.has("heSoMau")) heSoMau = Math.clamp(o.get("heSoMau").getAsDouble(), 0.2, 5);
			if (o.has("heSoSatThuong")) heSoSatThuong = Math.clamp(o.get("heSoSatThuong").getAsDouble(), 0.1, 5);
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
