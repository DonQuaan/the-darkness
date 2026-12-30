package dq2nen.loi;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Đọc JSON có mặc định. Thuần Java. */
public final class Json2 {
	private Json2() {}

	public static String chu(JsonObject o, String k, String macDinh) {
		JsonElement e = o.get(k);
		return e == null || e.isJsonNull() ? macDinh : e.getAsString();
	}

	public static double so(JsonObject o, String k, double macDinh) {
		JsonElement e = o.get(k);
		return e == null || e.isJsonNull() ? macDinh : e.getAsDouble();
	}

	public static int nguyen(JsonObject o, String k, int macDinh) {
		return (int) Math.round(so(o, k, macDinh));
	}

	public static boolean co(JsonObject o, String k, boolean macDinh) {
		JsonElement e = o.get(k);
		return e == null || e.isJsonNull() ? macDinh : e.getAsBoolean();
	}

	/** Danh sách chữ; thiếu khoá thì rỗng, một chuỗi đơn thì danh sách một phần tử. */
	public static List<String> dsChu(JsonObject o, String k) {
		List<String> ra = new ArrayList<>();
		JsonElement e = o.get(k);
		if (e instanceof JsonArray a) for (JsonElement x : a) ra.add(x.getAsString());
		else if (e != null && e.isJsonPrimitive()) ra.add(e.getAsString());
		return ra;
	}

	public static List<JsonObject> ds(JsonObject o, String k) {
		List<JsonObject> ra = new ArrayList<>();
		if (o.get(k) instanceof JsonArray a) for (JsonElement x : a) ra.add(x.getAsJsonObject());
		return ra;
	}
}
