package duongham;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** config/duongham.json: đọc một lần lúc mở game; hỏng thì dùng mặc định, không ghi đè. */
public final class CauHinh {
	public static boolean nghiengCamera = true, fov = true, dongLuc = true, nhacMayCham = true;
	public static float nghiengToiDa = 35;
	private static Path tep;

	private CauHinh() {}

	/** Chưa dọn phím trùng lần nào. Tệp hỏng thì coi như đã dọn: thà bỏ qua còn hơn lần nào mở game cũng gỡ phím. */
	static boolean chuaDonPhim() {
		try {
			return !JsonParser.parseString(Files.readString(tep)).getAsJsonObject().has("phimDaDon");
		} catch (IOException | RuntimeException e) {
			return false;
		}
	}

	/** Đánh dấu đã dọn, giữ nguyên các dòng khác; ghi tệp tạm rồi đổi tên. */
	static void ghiDaDonPhim() {
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			o.addProperty("phimDaDon", true);
			Path tam = tep.resolveSibling("duongham.json.tam");
			Files.writeString(tam, new GsonBuilder().setPrettyPrinting().create().toJson(o));
			Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException | RuntimeException e) {
			System.err.println("[duongham] khong ghi duoc dau don phim: " + e);
		}
	}

	static void doc(Path p) {
		tep = p;
		try {
			if (!Files.exists(p)) {
				JsonObject o = new JsonObject();
				o.addProperty("nghiengCamera", nghiengCamera);
				o.addProperty("fov", fov);
				o.addProperty("dongLuc", dongLuc);
				o.addProperty("nghiengToiDa", nghiengToiDa);
				o.addProperty("nhacMayCham", nhacMayCham);
				Files.createDirectories(p.getParent());
				Files.writeString(p, new GsonBuilder().setPrettyPrinting().create().toJson(o));
				return;
			}
			JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
			boolean n = o.has("nghiengCamera") ? o.get("nghiengCamera").getAsBoolean() : nghiengCamera;
			boolean f = o.has("fov") ? o.get("fov").getAsBoolean() : fov;
			boolean d = o.has("dongLuc") ? o.get("dongLuc").getAsBoolean() : dongLuc;
			boolean c = o.has("nhacMayCham") ? o.get("nhacMayCham").getAsBoolean() : nhacMayCham;
			float m = o.has("nghiengToiDa") ? o.get("nghiengToiDa").getAsFloat() : nghiengToiDa;
			nghiengCamera = n;
			fov = f;
			dongLuc = d;
			nhacMayCham = c;
			if (m >= 0) nghiengToiDa = Math.min(35, m);
		} catch (IOException | RuntimeException e) {
			System.err.println("[duongham] cau hinh hong, dung mac dinh: " + e);
		}
	}
}
