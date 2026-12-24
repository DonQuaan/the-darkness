package dqchung;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Một màn hình chung: server gửi cả bố cục, client chỉ vẽ và báo nút nào được bấm. */
public final class Man {
	final String ma;
	final String tieuDe;
	final List<Khoi> khoi = new ArrayList<>();
	final List<Nut> nut = new ArrayList<>();

	/** ma: tên màn hình đã đăng ký ở ManHinh (không dấu cách). */
	public Man(String ma, String tieuDe) {
		this.ma = ma;
		this.tieuDe = tieuDe;
	}

	public Man them(Khoi k) {
		khoi.add(k);
		return this;
	}

	/** Nút ở hàng cuối màn hình. */
	public Man nut(String id, String chu) {
		return nut(new Nut(id, chu));
	}

	public Man nut(Nut n) {
		nut.add(n);
		return this;
	}

	/** JSON gửi qua kênh dq:man. */
	public String json() {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		o.addProperty("ma", ma);
		o.addProperty("tieuDe", tieuDe);
		JsonArray ds = new JsonArray();
		for (Khoi k : khoi) {
			JsonObject x = new JsonObject();
			x.addProperty("loai", k.loai);
			x.addProperty("chu", k.chu);
			if (k.mau != null) x.addProperty("mau", k.mau);
			if (k.tyLe != null) x.addProperty("tyLe", k.tyLe);
			if (k.mon != null) x.addProperty("mon", k.mon);
			if (!k.nut.isEmpty()) x.add("nut", nutJson(k.nut));
			ds.add(x);
		}
		o.add("khoi", ds);
		o.add("nut", nutJson(nut));
		return o.toString();
	}

	private static JsonArray nutJson(List<Nut> ds) {
		JsonArray a = new JsonArray();
		for (Nut n : ds) {
			JsonObject x = new JsonObject();
			x.addProperty("id", n.id());
			x.addProperty("chu", n.chu());
			if (n.tat()) x.addProperty("tat", true);
			a.add(x);
		}
		return a;
	}
}
