package duongham;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

/**
 * Đọc gói dq:man. Server quyết bố cục, client chỉ vẽ: thiếu hay sai kiểu trường nào thì bỏ trường đó,
 * loại khối lạ thì bỏ khối đó, chữ không đọc được thì trả null. Không bao giờ ném lỗi ra ngoài.
 */
final class DuLieu {
	private static final int TOI_DA_KHOI = 200, TOI_DA_NUT = 32, TOI_DA_CHU = 2000;

	record Nut(String id, String chu, boolean tat) {}

	/** tyLe < 0: không có thanh; mon null: không có biểu tượng. */
	record Khoi(String loai, String chu, int mau, double tyLe, String mon, List<Nut> nut) {}

	record Man(String ma, String tieuDe, List<Khoi> khoi, List<Nut> nut) {}

	private DuLieu() {}

	static Man doc(String json) {
		try {
			JsonObject o = JsonParser.parseString(json).getAsJsonObject();
			String ma = chu(o, "ma");
			if (ma == null) return null;
			List<Khoi> khoi = new ArrayList<>();
			for (JsonElement e : mang(o, "khoi")) {
				if (khoi.size() >= TOI_DA_KHOI || !e.isJsonObject()) continue;
				JsonObject k = e.getAsJsonObject();
				String loai = chu(k, "loai");
				if (loai == null || !(loai.equals("the") || loai.equals("dong") || loai.equals("thanh") || loai.equals("muc"))) continue;
				String chu = chu(k, "chu");
				khoi.add(new Khoi(loai, chu == null ? "" : chu, mau(chu(k, "mau")), loai.equals("thanh") ? tyLe(k) : -1, chu(k, "mon"), nut(k)));
			}
			String tieuDe = chu(o, "tieuDe");
			return new Man(ma, tieuDe == null ? "" : tieuDe, khoi, nut(o));
		} catch (RuntimeException | StackOverflowError e) {
			return null;
		}
	}

	private static List<Nut> nut(JsonObject o) {
		List<Nut> ra = new ArrayList<>();
		for (JsonElement e : mang(o, "nut")) {
			if (ra.size() >= TOI_DA_NUT || !e.isJsonObject()) continue;
			JsonObject n = e.getAsJsonObject();
			String id = chu(n, "id"), chu = chu(n, "chu");
			if (id == null || id.isEmpty() || id.length() > 100 || chu == null) continue;
			ra.add(new Nut(id, chu, n.get("tat") instanceof JsonPrimitive p && p.isBoolean() && p.getAsBoolean()));
		}
		return ra;
	}

	private static JsonArray mang(JsonObject o, String ten) {
		return o.get(ten) instanceof JsonArray a ? a : new JsonArray();
	}

	private static String chu(JsonObject o, String ten) {
		if (!(o.get(ten) instanceof JsonPrimitive p) || !p.isString()) return null;
		String s = p.getAsString();
		return s.length() > TOI_DA_CHU ? s.substring(0, TOI_DA_CHU) : s;
	}

	private static double tyLe(JsonObject o) {
		if (!(o.get("tyLe") instanceof JsonPrimitive p) || !p.isNumber()) return 0;
		double d = p.getAsDouble();
		return Double.isNaN(d) ? 0 : Math.max(0, Math.min(1, d));
	}

	/** Tên màu chat thành ARGB; không có hay lạ thì trắng. */
	static int mau(String ten) {
		return ten == null ? 0xFFFFFFFF : switch (ten) {
			case "gold" -> 0xFFFFAA00;
			case "yellow" -> 0xFFFFFF55;
			case "green" -> 0xFF55FF55;
			case "dark_green" -> 0xFF22BB22;
			case "aqua" -> 0xFF55FFFF;
			case "dark_aqua" -> 0xFF22BBBB;
			case "blue" -> 0xFF7A8CFF;
			case "red" -> 0xFFFF5555;
			case "dark_red" -> 0xFFDD3333;
			case "light_purple" -> 0xFFFF77FF;
			case "dark_purple" -> 0xFFBB55DD;
			case "gray" -> 0xFFAAAAAA;
			case "dark_gray" -> 0xFF777777;
			default -> 0xFFFFFFFF;
		};
	}
}
