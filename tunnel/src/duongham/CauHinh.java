package duongham;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/duongham.json: đọc một lần lúc mở game; hỏng thì dùng mặc định, không ghi đè. */
public final class CauHinh {
	public static boolean nghiengCamera = true, fov = true, dongLuc = true;
	public static float nghiengToiDa = 35;

	private CauHinh() {}

	static void doc(Path p) {
		try {
			if (!Files.exists(p)) {
				JsonObject o = new JsonObject();
				o.addProperty("nghiengCamera", nghiengCamera);
				o.addProperty("fov", fov);
				o.addProperty("dongLuc", dongLuc);
				o.addProperty("nghiengToiDa", nghiengToiDa);
				Files.createDirectories(p.getParent());
				Files.writeString(p, new GsonBuilder().setPrettyPrinting().create().toJson(o));
				return;
			}
			JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
			boolean n = o.has("nghiengCamera") ? o.get("nghiengCamera").getAsBoolean() : nghiengCamera;
			boolean f = o.has("fov") ? o.get("fov").getAsBoolean() : fov;
			boolean d = o.has("dongLuc") ? o.get("dongLuc").getAsBoolean() : dongLuc;
			float m = o.has("nghiengToiDa") ? o.get("nghiengToiDa").getAsFloat() : nghiengToiDa;
			nghiengCamera = n;
			fov = f;
			dongLuc = d;
			if (m >= 0) nghiengToiDa = Math.min(35, m);
		} catch (IOException | RuntimeException e) {
			System.err.println("[duongham] cau hinh hong, dung mac dinh: " + e);
		}
	}
}
