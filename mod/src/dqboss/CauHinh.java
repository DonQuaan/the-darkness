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
	record Rieng(boolean bat, double mau, double satThuong) {}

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
	static int hoiMauSauGiay;
	static int bienMatSauGiay;
	static double tranMoiDon;
	static boolean tuNhien;
	static int nghiPhut;
	static double tyLeMoiPhut;
	static int giapToiThieu;
	static int baoTruocGiay;
	static int tranhBanKinh;
	static int tranhNghiThuc;
	static int nhieuKhoi;
	static int nhieuDanLang;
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
		hoiMauSauGiay = (int) so(o, "hoiMauSauGiay", 10, 1, 600);
		bienMatSauGiay = (int) so(o, "bienMatSauGiay", 300, 10, 7200);
		tranMoiDon = so(o, "tranMoiDonPhanTram", 12, 1, 100) / 100;
		JsonObject t = con(o, "tuNhien");
		tuNhien = !t.has("bat") || t.get("bat").getAsBoolean();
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
		for (LoaiBoss l : LoaiBoss.values()) {
			JsonObject x = con(b, l.ma);
			rieng.put(l.ma, new Rieng(!x.has("bat") || x.get("bat").getAsBoolean(), so(x, "mau", l.mau, 20, 8000), so(x, "satThuong", 1, 0, 10)));
		}
		DqBoss.LOG.info("[Boss] {} boss bat, tu nhien: {}", rieng.values().stream().filter(Rieng::bat).count(), tuNhien);
	}

	static Rieng cua(LoaiBoss l) {
		return rieng.get(l.ma);
	}

	private static JsonObject con(JsonObject o, String k) {
		return o.has(k) && o.get(k).isJsonObject() ? o.getAsJsonObject(k) : new JsonObject();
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
