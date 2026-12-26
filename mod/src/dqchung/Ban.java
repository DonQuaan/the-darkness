package dqchung;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Bản dựng nào đang chạy. Bản công khai không có tệp the-darkness-rieng.json trong jar: không biết trang tải nào, và những mục cần
 * hạ tầng của riêng một server (khoá tên quản trị) tắt sẵn. Bản của một server riêng kèm tệp đó lúc dựng.
 */
public final class Ban {
	private static final String TRANG_TAI = doc();

	private Ban() {}

	private static String doc() {
		try (InputStream in = Ban.class.getResourceAsStream("/the-darkness-rieng.json")) {
			if (in == null) return null;
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			return o.get("trangTai").getAsString();
		} catch (Exception e) {
			DqChung.LOG.warn("[Ban] tep the-darkness-rieng.json hong, coi nhu ban cong khai: {}", e.toString());
			return null;
		}
	}

	/** true: jar dựng cho một server riêng, có trang tải gói của server đó. */
	public static boolean rieng() {
		return TRANG_TAI != null;
	}

	/** Câu chỉ chỗ cài lại gói mod, dùng trong lời nhắn cho người chơi. */
	public static String caiLai() {
		return TRANG_TAI == null ? "Cài lại gói mod rồi vào lại." : "Cài lại ở " + TRANG_TAI + " rồi vào lại.";
	}
}
