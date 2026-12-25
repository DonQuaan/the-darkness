package duongham;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** So thư mục mods với danh sách mới nhất của server; thiếu gì thì mời chạy bộ cài trước khi vào. */
public final class KiemMod implements ClientModInitializer {
	private static final String GOC = "https://pack.example.com";
	/** ?cai: trang tự tải bộ cài về ngay. */
	public static final URI TRANG = URI.create(GOC + "/?cai");
	private static final URI DANH_SACH = URI.create(System.getProperty("duongham.goi", GOC + "/goi.json"));
	private static final long CU = 5 * 60_000;

	/** null = chưa biết (mất mạng, chưa tải xong): cứ cho vào. */
	private static volatile List<String> thieu;
	private static volatile long luc;
	/** Lần kết nối gần nhất có phải tới server này không. */
	public static volatile boolean dangVao;
	private static boolean boQua;

	@Override
	public void onInitializeClient() {
		CauHinh.doc(FabricLoader.getInstance().getConfigDir().resolve("duongham.json"));
		Goi.khoiDong();
		KhoaTen.khoiDong();
		Phim.khoiDong();
		MeoDo.khoiDong();
		lamMoi();
	}

	private static void lamMoi() {
		luc = System.currentTimeMillis();
		Path game = FabricLoader.getInstance().getGameDir();
		Thread.ofVirtual().start(() -> {
			try (HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()) {
				var r = http.send(HttpRequest.newBuilder(DANH_SACH).timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.ofString());
				if (r.statusCode() == 200) thieu = so(JsonParser.parseString(r.body()).getAsJsonObject(), game);
			} catch (IOException | RuntimeException e) {
				System.err.println("[duongham] khong doc duoc danh sach mod: " + e);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
	}

	static List<String> so(JsonObject goi, Path game) throws IOException {
		List<String> ra = new ArrayList<>();
		for (JsonElement e : goi.getAsJsonArray("files")) {
			JsonObject f = e.getAsJsonObject();
			if (f.has("tuyChon")) continue; // gói hình, shader, cấu hình: thiếu vẫn vào được
			String path = f.get("path").getAsString();
			Path p = game.resolve(path);
			if (!Files.isRegularFile(p) || Files.size(p) != f.get("size").getAsLong()) ra.add(path.substring(path.indexOf('/') + 1));
		}
		return ra;
	}

	/** Danh sách mod thiếu nếu cần chặn lại hỏi; rỗng thì vào thẳng. */
	public static List<String> canHoi() {
		if (System.currentTimeMillis() - luc > CU) lamMoi();
		List<String> t = thieu;
		if (boQua || t == null) {
			boQua = false;
			return List.of();
		}
		return t;
	}

	/** Câu tiêu đề của màn cảnh báo. Không tách "thiếu" với "khác bản": tên tệp có số bản nên bản cũ nào cũng thành thiếu. */
	public static String tieuDe(int tong) {
		return "Gói mod của bạn chưa phải bản mới nhất (" + tong + " tệp cần cập nhật)";
	}

	public static void vanVao() {
		boQua = true;
	}

	/** Gửi kèm khi nối: du | thieu-<số> | chua-ro. */
	static String ma() {
		List<String> t = thieu;
		return t == null ? "chua-ro" : t.isEmpty() ? "du" : "thieu-" + t.size();
	}
}
