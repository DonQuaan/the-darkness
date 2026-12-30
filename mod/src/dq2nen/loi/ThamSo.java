package dq2nen.loi;

import com.google.gson.JsonObject;
import java.util.Map;
import java.util.TreeMap;

/**
 * Tham số của một chiêu, một nết, một dòng vũ khí: số trong tệp nội dung ("so") đè lên mặc định trong tệp khai của khuôn
 * (dq2/modun, dq2/net, dq2/dong: "so": {tên: {"mac":, "tu":, "den":}}). Ngoài khoảng cho phép thì bị ép về biên. Thuần Java.
 */
public final class ThamSo {
	private final Map<String, Double> gia = new TreeMap<>();
	public final int rgb;

	public ThamSo(JsonObject khai, JsonObject dat, int rgb) {
		this.rgb = rgb;
		JsonObject k = khai.has("so") ? khai.getAsJsonObject("so") : new JsonObject();
		for (String ten : dat.keySet()) if (!k.has(ten)) throw new IllegalArgumentException("khong co tham so " + ten + " trong khuon " + Json2.chu(khai, "ma", "?"));
		for (var e : k.entrySet()) {
			JsonObject x = e.getValue().getAsJsonObject();
			double v = Json2.so(dat, e.getKey(), x.get("mac").getAsDouble());
			gia.put(e.getKey(), Math.max(x.get("tu").getAsDouble(), Math.min(x.get("den").getAsDouble(), v)));
		}
	}

	public double so(String ten) {
		Double v = gia.get(ten);
		if (v == null) throw new IllegalArgumentException("khuon khong khai tham so " + ten);
		return v;
	}

	public int nguyen(String ten) {
		return (int) Math.round(so(ten));
	}

	public boolean co(String ten) {
		return gia.containsKey(ten);
	}
}
