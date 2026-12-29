package dqmay;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/** Số ở config/dq-may.json; vùng căn cứ đọc từ config/quantri-vungbaove.json. */
final class CauHinh {
	record Vung(String chieu, int x1, int z1, int x2, int z2) {}

	/** msptBatLai: bật lại một máy khi tải hiện tại cộng tải riêng của máy đó còn dưới mức này. */
	static double msptNgat = 48, msptBatLai = 45, giayQuaTai = 45, giayGiua = 10, giayOnDinh = 180;
	/** Trên mức này suốt giayNgatHet giây thì tắt mọi máy một lượt. */
	static double msptNgatHet = 62, giayNgatHet = 20;
	static int banKinhBao = 128, msMoiTick = 40, toiDaKhoi = 4_000_000;
	/** Số quái lồng sống cùng lúc của một máy khi không ai đứng gần. */
	static int tranLong = 24;
	static List<Vung> canCu = List.of();
	static Set<String> modPha = Set.of();

	private CauHinh() {}

	static void doc() {
		Path thuMuc = FabricLoader.getInstance().getConfigDir();
		try {
			JsonObject o = tep(thuMuc.resolve("dq-may.json"));
			msptNgat = so(o, "msptNgat", 48);
			msptBatLai = so(o, "msptBatLai", 45);
			msptNgatHet = so(o, "msptNgatHet", 62);
			giayNgatHet = so(o, "giayNgatHet", 20);
			giayQuaTai = so(o, "giayQuaTai", 45);
			giayGiua = so(o, "giayGiuaHaiMay", 10);
			giayOnDinh = so(o, "giayOnDinh", 180);
			banKinhBao = (int) so(o, "banKinhBao", 128);
			msMoiTick = Math.clamp((int) so(o, "msMoiTick", 40), 1, 900);
			tranLong = (int) so(o, "tranLong", 24);
			toiDaKhoi = (int) so(o, "toiDaKhoi", 4_000_000);
		} catch (Exception e) {
			DqMay.LOG.error("[May] dq-may.json hong, dung mac dinh: {}", e.toString());
		}
		try {
			JsonObject b = tep(thuMuc.resolve("quantri-vungbaove.json"));
			List<Vung> v = new ArrayList<>();
			if (b.has("vung")) for (var x : b.getAsJsonArray("vung")) {
				JsonObject y = x.getAsJsonObject();
				JsonArray t = y.getAsJsonArray("tu"), d = y.getAsJsonArray("den");
				v.add(new Vung(y.get("chieu").getAsString(), Math.min(t.get(0).getAsInt(), d.get(0).getAsInt()), Math.min(t.get(2).getAsInt(), d.get(2).getAsInt()),
					Math.max(t.get(0).getAsInt(), d.get(0).getAsInt()), Math.max(t.get(2).getAsInt(), d.get(2).getAsInt())));
			}
			Set<String> m = new HashSet<>();
			if (b.has("modPha")) b.getAsJsonArray("modPha").forEach(e -> m.add(e.getAsString()));
			canCu = v;
			modPha = m;
		} catch (Exception e) {
			DqMay.LOG.error("[May] khong doc duoc vung can cu: {}", e.toString());
		}
	}

	private static JsonObject tep(Path f) throws java.io.IOException {
		return Files.exists(f) ? JsonParser.parseString(Files.readString(f)).getAsJsonObject() : new JsonObject();
	}

	private static double so(JsonObject o, String ten, double macDinh) {
		return o.has(ten) ? o.get(ten).getAsDouble() : macDinh;
	}
}
