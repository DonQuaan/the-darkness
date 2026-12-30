package dqboss;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.loi.Json2;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/** Phá bộ phận và sân đổi giữa trận: chọn mảnh, góc đánh, ngưỡng nứt, chiêu yếu đi, đếm ngược, và đối chiếu dữ liệu boss thật. */
public class ThuBossBoPhan {
	public static void main(String[] a) {
		manh();
		goc();
		sanDoi();
		Kiem.moGame();
		Kiem.moKho();
		yeuDi();
		khongQua();
		choDeo();
		duLieuThat();
		Kiem.xong();
	}

	static void manh() {
		Kiem.dung("ít hơn hai món thì không có mảnh", DlBoPhan.soBoPhan(0) == 0 && DlBoPhan.soBoPhan(1) == 0, DlBoPhan.soBoPhan(1));
		Kiem.dung("2 món ra 2 mảnh, từ 3 món trở lên ra 3", DlBoPhan.soBoPhan(2) == 2 && DlBoPhan.soBoPhan(3) == 3 && DlBoPhan.soBoPhan(6) == 3, DlBoPhan.soBoPhan(6));
		for (int n = 2; n <= 8; n++) {
			int[] c = DlBoPhan.chonBoPhan(deu(n));
			boolean dung = c.length == DlBoPhan.soBoPhan(n);
			for (int i = 0; i < c.length; i++) dung &= c[i] >= 0 && c[i] < n && (i == 0 || c[i] > c[i - 1]);
			Kiem.dung("chọn mảnh từ " + n + " món: đủ số, khác nhau, trong khoảng", dung, Arrays.toString(c));
		}
		Kiem.dung("6 món thì lấy cách đều", Arrays.equals(DlBoPhan.chonBoPhan(deu(6)), new int[] {0, 2, 4}), Arrays.toString(DlBoPhan.chonBoPhan(deu(6))));
		int[] sat = DlBoPhan.chonBoPhan(new double[] {0, 2.4, 0, 2.4});
		Kiem.dung("món nằm sát trục thân không làm mảnh", Arrays.equals(sat, new int[] {1, 3}), Arrays.toString(sat));
		Kiem.dung("chỉ một món chìa ra, không món nào, hay không đeo gì thì không có mảnh", DlBoPhan.chonBoPhan(new double[] {0, 1.2, 0.1}).length == 0
			&& DlBoPhan.chonBoPhan(new double[] {0, 0}).length == 0 && DlBoPhan.chonBoPhan(new double[0]).length == 0, "");
	}

	static double[] deu(int n) {
		double[] lech = new double[n];
		Arrays.fill(lech, 1);
		return lech;
	}

	static void goc() {
		Kiem.gan("đứng phía nam (+z) là góc 0", DlBoPhan.yawToi(0, 3), 0, 1e-6);
		Kiem.gan("đứng phía tây (-x) là góc 90", DlBoPhan.yawToi(-3, 0), 90, 1e-6);
		Kiem.gan("đứng phía đông (+x) là góc -90", DlBoPhan.yawToi(3, 0), -90, 1e-6);
		Kiem.gan("lệch góc vòng qua 180", DlBoPhan.lechGoc(170, -170), 20, 1e-6);
		Kiem.gan("lệch góc nhiều vòng", DlBoPhan.lechGoc(725, 0), 5, 1e-6);
		double[] yaw = {0, 120, -120};
		boolean[] vo = new boolean[3];
		Kiem.dung("trúng mảnh quay về phía mình", DlBoPhan.manhTrung(10, yaw, vo, 50) == 0 && DlBoPhan.manhTrung(-130, yaw, vo, 50) == 2, DlBoPhan.manhTrung(10, yaw, vo, 50));
		Kiem.dung("đứng giữa hai mảnh, ngoài cửa góc thì không trúng", DlBoPhan.manhTrung(60, yaw, vo, 50) == -1, DlBoPhan.manhTrung(60, yaw, vo, 50));
		vo[0] = true;
		Kiem.dung("mảnh đã vỡ không nhận đòn nữa", DlBoPhan.manhTrung(0, yaw, vo, 50) == -1, DlBoPhan.manhTrung(0, yaw, vo, 50));
		Kiem.dung("mảnh đang không có thì bỏ qua", DlBoPhan.manhTrung(120, new double[] {0, Double.NaN, -120}, vo, 50) == -1, "");
		Kiem.dung("nứt theo phần tư, đủ ngưỡng là 4", DlBoPhan.nac(0, 60) == 0 && DlBoPhan.nac(14, 60) == 0 && DlBoPhan.nac(15, 60) == 1
			&& DlBoPhan.nac(59, 60) == 3 && DlBoPhan.nac(60, 60) == 4 && DlBoPhan.nac(500, 60) == 4, DlBoPhan.nac(59, 60));
	}

	static void sanDoi() {
		Kiem.dung("hạng S tới giai đoạn cuối, có hai luật thì đổi", DlSanDoi.nenDoi("S", 3, 3, 2), "");
		Kiem.dung("chưa tới giai đoạn cuối, hạng khác, hay chỉ một luật thì không", !DlSanDoi.nenDoi("S", 2, 3, 2) && !DlSanDoi.nenDoi("A", 3, 3, 2) && !DlSanDoi.nenDoi("S", 3, 3, 1), "");
		StringBuilder ra = new StringBuilder();
		for (int tuoi = 101; tuoi <= 160; tuoi++) {
			int c = DlSanDoi.demNguoc(tuoi, 160);
			if (c >= 0) ra.append(tuoi).append(':').append(c).append(' ');
		}
		Kiem.dung("đếm ngược 2, 1 rồi đổi ở đúng tick thứ 60", ra.toString().equals("120:2 140:1 160:0 "), ra);
		Kiem.dung("trận bị gỡ nạp qua hạn thì đổi ngay khi có lại", DlSanDoi.demNguoc(999, 160) == 0, DlSanDoi.demNguoc(999, 160));
	}

	/** Hệ số sát thương của trận hạ đúng lúc chiêu yếu đang là chiêu của boss và trả lại đúng như cũ. Trận không có thế giới: chỉ đọc heSt, chieuDang. */
	static void yeuDi() {
		LoaiBoss l = new LoaiBoss("thu_manh", "Thử", 400, 5, 8, 0.27, 1.5, LoaiBoss.Kieu.BO, 0x29B6F6, BossBarColor.BLUE, EntityTypes.ZOMBIE, b -> b.soGd = 2);
		Tran t = new Tran(l, UUID.randomUUID(), null, Vec3.ZERO);
		t.heSt = 1.5;
		Chieu yeu = Chieu.dung("Yếu", 1, x -> null), khac = Chieu.dung("Khác", 1, x -> null);
		DlBoPhan.So s = new DlBoPhan.So(deu(3), "Yếu", 0.3);
		Chieu.Dien dangRa = x -> true;
		t.dang = dangRa;

		t.chieuDang = yeu;
		s.capNhat(t);
		Kiem.gan("chưa vỡ mảnh nào thì không yếu", t.heSt, 1.5, 0);
		s.vo[1] = true;
		t.chieuDang = khac;
		s.capNhat(t);
		Kiem.gan("đang ra chiêu khác thì không yếu", t.heSt, 1.5, 0);
		t.chieuDang = yeu;
		s.capNhat(t);
		s.capNhat(t);
		Kiem.gan("chiêu yếu: còn 70 %, gọi mỗi nhịp không giảm chồng", t.heSt, 1.05, 1e-9);
		t.chieuDang = khac;
		s.capNhat(t);
		Kiem.gan("boss ra chiêu khác thì trả lại đúng", t.heSt, 1.5, 0);
		t.chieuDang = yeu;
		s.capNhat(t);
		s.tra(t);
		s.tra(t);
		Kiem.gan("trận dừng giữa chiêu thì trả lại một lần", t.heSt, 1.5, 0);
		t.chieuDang = null;
		s.capNhat(t);
		Kiem.gan("chưa ra chiêu nào thì không yếu", t.heSt, 1.5, 0);
		t.chieuDang = yeu;
		s.capNhat(t);
		t.dang = null;
		s.capNhat(t);
		Kiem.gan("chiêu yếu đã dứt, không còn đạn: nhát chém thường về đủ lực", t.heSt, 1.5, 0);
		Tran bay = new Tran(l, UUID.randomUUID(), null, Vec3.ZERO);
		bay.chieuDang = yeu;
		bay.nen(x -> true);
		s.capNhat(bay);
		Kiem.gan("chiêu đã dứt mà đạn còn bay thì đạn vẫn nhẹ", bay.heSt, 0.7, 1e-9);
		s.tra(bay);
		t.dang = dangRa;
		DlBoPhan.So trong = new DlBoPhan.So(deu(2), null, 0.3);
		trong.vo[0] = true;
		t.chieuDang = yeu;
		trong.capNhat(t);
		Kiem.gan("loài không có chiêu để yếu thì vỡ mảnh không đổi sát thương", t.heSt, 1.5, 0);
	}

	/** Mọi boss dữ liệu đều mang khongQua nên không được xét cờ ấy: chỉ trận có mã riêng (raid, thử lửa, cơ chế) mới không rơi. */
	static void khongQua() {
		LoaiBoss l = new LoaiBoss("thu_roi", "Thử", 400, 5, 8, 0.27, 1.5, LoaiBoss.Kieu.BO, 0x29B6F6, BossBarColor.BLUE, EntityTypes.ZOMBIE, b -> b.soGd = 2);
		Tran t = new Tran(l, UUID.randomUUID(), null, Vec3.ZERO);
		t.khongQua = true;
		Kiem.dung("trận thường: mảnh vỡ rơi Than Hồn và Tro Canh", DlBoPhan.manhRoi(t).equals(List.of("than_hon", "tro_canh")), DlBoPhan.manhRoi(t));
		t.khongRoi = true;
		Kiem.dung("trận thử lửa: mảnh vỡ không rơi gì", DlBoPhan.manhRoi(t).isEmpty(), DlBoPhan.manhRoi(t));
		String thuong = DlBoPhan.loiMo("Thử", 3, "Chém", false), lua = DlBoPhan.loiMo("Thử", 3, "Chém", true), trong = DlBoPhan.loiMo("Thử", 2, null, true);
		Kiem.dung("lời vào trận thường hứa nguyên liệu", thuong.endsWith("tới khi mảnh vỡ để lấy nguyên liệu và làm chiêu Chém yếu đi."), thuong);
		Kiem.dung("lời vào trận thử lửa không hứa nguyên liệu", !lua.contains("lấy nguyên liệu") && lua.contains("làm chiêu Chém yếu đi. Trận này mảnh vỡ không rơi nguyên liệu."), lua);
		Kiem.dung("không có chiêu để yếu thì câu vẫn trọn", trong.endsWith("tới khi mảnh vỡ. Trận này mảnh vỡ không rơi nguyên liệu."), trong);
	}

	/** Mảnh trúng phải là mảnh người chơi nhìn thấy ở phía mình, kể cả thân có chỗ đeo lệch tâm. */
	static void choDeo() {
		for (double yaw : new double[] {0, 90, -135, 179}) Kiem.gan("chỗ đeo giữa lưng: góc mảnh là góc quay của khối (" + yaw + ")",
			DlBoPhan.lechGoc(DlBoPhan.yawManh(0, 0, yaw, 1), yaw), 0, 1e-6);
		Kiem.gan("chỗ đeo lệch +x xa hơn tầm chìa: khối quay về -x vẫn nằm phía +x", DlBoPhan.yawManh(1.7, 0, 90, 1), -90, 1e-6);
		Kiem.gan("khối về đúng tâm thân thì lấy góc quay", DlBoPhan.yawManh(1, 0, 90, 1), 90, 1e-6);

		EntityAttachments deo = EntityTypes.HAPPY_GHAST.getDimensions().attachments();
		List<JsonObject> ts = Json2.ds(Kho2.mot("boss", "nether_van_mau"), "trang_suc");
		double nua = EntityTypes.HAPPY_GHAST.getWidth() / 2, lechNhat = 0, hoNhat = 99;
		int sai = 0;
		for (int quay = 0; quay < 360; quay += 4) for (int than = 0; than < 360; than += 45) {
			double[] that = new double[ts.size()], tinh = new double[ts.size()];
			for (int i = 0; i < that.length; i++) {
				double lech = Json2.so(ts.get(i), "lech", 0), yaw = 360.0 * i / that.length + quay;
				Vec3 ghe = deo.getClamped(EntityAttachment.PASSENGER, i, than), o = ghe.add(Vec3.directionFromRotation(0, (float) yaw).scale(lech));
				that[i] = DlBoPhan.yawToi(o.x, o.z);
				tinh[i] = DlBoPhan.yawManh(ghe.x, ghe.z, yaw, lech);
				lechNhat = Math.max(lechNhat, DlBoPhan.lechGoc(yaw, that[i]));
				if (Json2.chu(ts.get(i), "khoi", "").endsWith("glass")) {
					double nuaKhoi = Json2.so(ts.get(i), "co", 0) / 2;
					// đi hết đáy khối, đổi về hệ trục của thân: điểm nào cũng phải nằm ngoài thân
					for (double u = -1; u <= 1; u += 0.25) for (double v = -1; v <= 1; v += 0.25) {
						Vec3 r = o.add(new Vec3(u * nuaKhoi, 0, v * nuaKhoi).yRot((float) -Math.toRadians(yaw))).yRot((float) Math.toRadians(than));
						hoNhat = Math.min(hoNhat, Math.max(Math.abs(r.x), Math.abs(r.z)) - nua);
					}
				}
			}
			// đứng đúng phía từng mảnh thì trúng chính mảnh ấy, hoặc mảnh khác đang nằm cùng phía
			for (int i = 0; i < that.length; i++) {
				int k = DlBoPhan.manhTrung(that[i], tinh, new boolean[that.length], 50);
				if (k < 0 || DlBoPhan.lechGoc(that[k], that[i]) > 0.01) sai++;
			}
		}
		Kiem.dung("thân happy_ghast: đứng phía nào thì trúng mảnh phía ấy", sai == 0 && lechNhat > 50, "góc quay của khối lệch chỗ thật tới " + Math.round(lechNhat) + " độ");
		Kiem.dung("Vân Mẫu: khối kính quay hết vòng không chỗ nào ăn vào thân", hoNhat > 0, "gần nhất còn hở " + hoNhat);
	}

	static void duLieuThat() {
		int xet = 0, khongChieu = 0, saiManh = 0;
		for (Map.Entry<String, JsonObject> e : Kho2.tatCa("boss").entrySet()) {
			JsonObject o = e.getValue();
			if (!Json2.chu(o, "hang", "B").matches("[AS]")) continue;
			xet++;
			int k = DlBoPhan.chonBoPhan(Json2.ds(o, "trang_suc").stream().mapToDouble(x -> Json2.so(x, "lech", 0.8)).toArray()).length;
			if (k < 2 || k > 3) saiManh++;
			if (DlBoPhan.chieuLamYeu(Json2.ds(o, "chieu"), x -> true, m -> {
				JsonObject md = Kho2.mot("modun", m);
				return md == null ? "" : Json2.chu(md, "vai", "");
			}) == null) khongChieu++;
		}
		Kiem.dung("mọi boss hạng A, S có 2 hoặc 3 mảnh", xet > 0 && saiManh == 0, saiManh + "/" + xet);
		Kiem.dung("mọi boss hạng A, S có một chiêu để làm yếu", khongChieu == 0, khongChieu + "/" + xet);

		List<JsonObject> ds = List.of(JsonParser.parseString("{\"ten\":\"a\",\"modun\":\"giu\"}").getAsJsonObject(),
			JsonParser.parseString("{\"ten\":\"b\",\"ghep\":[\"giu\",\"danh\"]}").getAsJsonObject(),
			JsonParser.parseString("{\"ten\":\"c\",\"modun\":\"danh\"}").getAsJsonObject());
		JsonObject dau = DlBoPhan.chieuLamYeu(ds, x -> true, m -> m.equals("danh") ? "st" : "giu");
		Kiem.dung("chiêu ghép có khuôn đánh cũng tính, lấy chiêu đứng trước", dau != null && dau.get("ten").getAsString().equals("b"), dau);
		dau = DlBoPhan.chieuLamYeu(ds, x -> !x.equals("b"), m -> m.equals("danh") ? "st" : "giu");
		Kiem.dung("chiêu không được nạp thì lấy chiêu đánh kế", dau != null && dau.get("ten").getAsString().equals("c"), dau);
		List<JsonObject> khongDanh = List.of(JsonParser.parseString("{\"ten\":\"a\",\"modun\":\"giu\",\"st\":3}").getAsJsonObject(),
			JsonParser.parseString("{\"ten\":\"b\",\"modun\":\"giu\",\"st\":13}").getAsJsonObject(),
			JsonParser.parseString("{\"ten\":\"c\",\"modun\":\"giu\",\"st\":0}").getAsJsonObject());
		dau = DlBoPhan.chieuLamYeu(khongDanh, x -> true, m -> "giu");
		Kiem.dung("không có chiêu vai st thì lấy chiêu đau nhất", dau != null && dau.get("ten").getAsString().equals("b"), dau);
		Kiem.dung("không chiêu nào gây sát thương thì thôi", DlBoPhan.chieuLamYeu(khongDanh.subList(2, 3), x -> true, m -> "giu") == null, "");
	}
}
