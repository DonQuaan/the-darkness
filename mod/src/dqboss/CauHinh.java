package dqboss;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/** Đọc config/dq-boss.json; thiếu mục nào thì dùng mặc định, file hỏng thì dùng mặc định cả. */
final class CauHinh {
	record Rieng(boolean bat, double mau, double satThuong, float[] nguong, int banKinhSan) {}

	static double heSoMau;
	static double heSoSatThuong;
	static SucBen.So liDon = SucBen.So.GOC;
	static double mauMoiNguoi;
	/** Đội đã có người hạ boss này: mỗi bạn chưa hạ chỉ cộng thêm chừng này máu gốc. */
	static double mauMoiBanMoi;
	/** Số ngày game giữa hai lần một người nhận quà đủ của cùng một boss. */
	static int ngayQuaDu;
	static int nguoiToiDa;
	static int toiDaTran;
	static int banKinhSan;
	static int tamDanhXa;
	/** Công tắc boss15.khung: đòn phép có sát thương gốc từ mức này thì tính như đòn thường (giáp giảm được). */
	static double donManhTu;
	static int hoiMauSauGiay;
	static int bienMatSauGiay;
	/** Công tắc boss15.vang: sân vắng đủ chừng này giây thì trận đặt lại; vangCongDon = tính tổng cả trận. */
	static int datLaiSauGiay;
	static boolean vangCongDon;
	static double tranMoiDon;
	/** Công tắc boss15.loi: máu boss dưới phần này thì nói câu sắp thua. */
	static double sapThua;
	/** Công tắc boss15.choang: các mốc tính bằng tick; choangTran là phần máu tối đa. */
	static int choangItNhat;
	static int choangNhieuNhat;
	static int choangMien;
	static int choangTho;
	static double choangTran;
	static boolean tuNhien;
	static int nghiPhut;
	static double tyLeMoiPhut;
	static int giapToiThieu;
	static int baoTruocGiay;
	static int tranhBanKinh;
	static int tranhNghiThuc;
	/** Có sẵn mặc định: chơi đơn không ai đọc cấu hình mà BossApi.ganNha vẫn được hỏi. */
	static int nhieuKhoi = 12;
	static int nhieuDanLang = 3;
	static double doLanSau;
	private static final Map<String, Rieng> rieng = new HashMap<>();

	private CauHinh() {}

	static void doc() {
		Path f = FabricLoader.getInstance().getConfigDir().resolve("dq-boss.json");
		JsonObject o = new JsonObject();
		if (Files.exists(f)) {
			try {
				o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			} catch (Exception e) {
				DqBoss.LOG.error("[Boss] khong doc duoc {}, dung mac dinh: {}", f, e.toString());
			}
		}
		heSoMau = so(o, "heSoMau", 1, 0.1, 10);
		heSoSatThuong = so(o, "heSoSatThuong", 1, 0, 10);
		liDon = SucBen.So.doc(o, x -> DqBoss.LOG.error("[Boss] {}", x));
		mauMoiNguoi = so(o, "mauMoiNguoi", 0.45, 0, 2);
		mauMoiBanMoi = so(o, "mauMoiBanMoi", 0.15, 0, 2);
		nguoiToiDa = (int) so(o, "nguoiToiDa", 6, 1, 20);
		toiDaTran = (int) so(o, "toiDaTran", 3, 1, 10);
		banKinhSan = (int) so(o, "banKinhSan", 48, 24, 96);
		tamDanhXa = (int) so(o, "tamDanhXa", 36, 12, 128);
		donManhTu = so(o, "donManhTu", 18, 0, 1000);
		hoiMauSauGiay = (int) so(o, "hoiMauSauGiay", 10, 1, 600);
		bienMatSauGiay = (int) so(o, "bienMatSauGiay", 300, 10, 7200);
		datLaiSauGiay = (int) so(o, "datLaiSauGiay", 300, 10, 7200);
		vangCongDon = co(o, "vangCongDon", true);
		tranMoiDon = so(o, "tranMoiDonPhanTram", 12, 1, 100) / 100;
		sapThua = so(o, "sapThuaPhanTram", 15, 1, 99) / 100;
		choangItNhat = (int) (so(o, "choangItNhatGiay", 4, 1, 60) * 20);
		choangNhieuNhat = Math.max(choangItNhat, (int) (so(o, "choangNhieuNhatGiay", 6, 1, 60) * 20));
		choangMien = (int) (so(o, "choangMienGiay", 45, 0, 600) * 20);
		choangTho = (int) (so(o, "choangThoGiay", 4, 0, 60) * 20);
		choangTran = so(o, "choangTranPhanTram", 3, 0, 100) / 100;
		JsonObject t = con(o, "tuNhien");
		tuNhien = co(t, "bat", true);
		nghiPhut = (int) so(t, "nghiPhut", 60, 0, 100000);
		tyLeMoiPhut = so(t, "tyLeMoiPhutPhanTram", 5, 0, 100) / 100;
		giapToiThieu = (int) so(t, "giapToiThieu", 15, 0, 100);
		baoTruocGiay = (int) so(t, "baoTruocGiay", 20, 5, 120);
		tranhBanKinh = (int) so(t, "tranhBanKinh", 96, 16, 256);
		nhieuKhoi = (int) so(t, "nhieuKhoi", 12, 1, 10000);
		nhieuDanLang = (int) so(t, "nhieuDanLang", 3, 1, 1000);
		tranhNghiThuc = (int) so(con(o, "nghiThuc"), "tranhBanKinh", 40, 0, 256);
		doLanSau = so(con(o, "thuong"), "doLanSauPhanTram", 50, 0, 100) / 100;
		ngayQuaDu = (int) so(con(o, "thuong"), "quaDuSauNgay", 10, 0, 1000);
		rieng.clear();
		JsonObject b = con(o, "boss");
		for (LoaiBoss l : LoaiBoss.values()) dat(l, con(b, l.ma));
		for (LoaiBoss l : LoaiBoss.duLieu()) dat(l, con(b, l.ma));
		DqBoss.LOG.info("[Boss] {} boss bat, tu nhien: {}", rieng.values().stream().filter(Rieng::bat).count(), tuNhien);
	}

	/** Đọc mục boss.<mã> vào bảng; gọi sau doc() vì lấy số chung làm mặc định. */
	static void dat(LoaiBoss l, JsonObject x) {
		rieng.put(l.ma, new Rieng(co(x, "bat", true), so(x, "mau", l.mau, 20, 8000), so(x, "satThuong", 1, 0, 10),
			nguong(l, x), (int) so(x, "banKinhSan", l.banKinh > 0 ? l.banKinh : banKinhSan, 24, 160)));
	}

	/** Đủ soGd - 1 số, giảm dần, nằm giữa 0 và 1; sai thì dùng mặc định của boss. */
	private static float[] nguong(LoaiBoss l, JsonObject x) {
		if (!x.has("nguongGiaiDoan")) return l.nguongGd;
		try {
			var ds = x.getAsJsonArray("nguongGiaiDoan");
			if (ds.size() == l.soGd - 1) {
				float[] ra = new float[ds.size()];
				float truoc = 1;
				boolean dung = true;
				for (int i = 0; i < ra.length; i++) {
					ra[i] = ds.get(i).getAsFloat();
					dung &= ra[i] > 0 && ra[i] < truoc;
					truoc = ra[i];
				}
				if (dung) return ra;
			}
		} catch (RuntimeException e) {
			// rơi xuống dòng báo lỗi chung
		}
		DqBoss.LOG.error("[Boss] {}: nguongGiaiDoan = {} khong hop le (can {} so giam dan trong khoang 0-1), dung mac dinh", l.ma, x.get("nguongGiaiDoan"), l.soGd - 1);
		return l.nguongGd;
	}

	static Rieng cua(LoaiBoss l) {
		Rieng r = rieng.get(l.ma);
		if (r == null) { // boss dữ liệu đăng ký sau lần đọc cấu hình
			dat(l, new JsonObject());
			r = rieng.get(l.ma);
		}
		return r;
	}

	private static JsonObject con(JsonObject o, String k) {
		return o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : new JsonObject();
	}

	static boolean co(JsonObject o, String k, boolean macDinh) {
		if (!o.has(k)) return macDinh;
		var v = o.get(k);
		if (v.isJsonPrimitive()) {
			// boolean thật, hoặc chuỗi "true"/"false" như trước giờ vẫn đọc được
			String s = v.getAsString().strip();
			if (s.equalsIgnoreCase("true")) return true;
			if (s.equalsIgnoreCase("false")) return false;
		}
		DqBoss.LOG.error("[Boss] {} = {} khong hop le (can true hoac false), dung {}", k, v, macDinh);
		return macDinh;
	}

	private static double so(JsonObject o, String k, double macDinh, double tu, double den) {
		if (!o.has(k)) return macDinh;
		try {
			double v = o.get(k).getAsDouble();
			if (v >= tu && v <= den) return v;
		} catch (RuntimeException e) {
			// rơi xuống dòng báo lỗi chung
		}
		DqBoss.LOG.error("[Boss] {} = {} khong hop le (tu {} den {}), dung {}", k, o.get(k), tu, den, macDinh);
		return macDinh;
	}
}
