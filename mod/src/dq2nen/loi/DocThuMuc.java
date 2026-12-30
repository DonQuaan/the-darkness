package dq2nen.loi;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/** Đọc cây dq2/&lt;loại&gt;/&lt;mã&gt;.json (trong jar hay thư mục thường). Mã trong tệp phải trùng tên tệp. Thuần Java. */
public final class DocThuMuc {
	private DocThuMuc() {}

	public static Map<String, Map<String, JsonObject>> doc(Path goc, BiConsumer<String, String> hong) {
		Map<String, Map<String, JsonObject>> ra = new TreeMap<>();
		try (var loai = Files.list(goc)) {
			for (Path l : loai.filter(Files::isDirectory).toList()) {
				String tenLoai = ten(l);
				Map<String, JsonObject> muc = new TreeMap<>();
				try (var tep = Files.list(l)) {
					for (Path f : tep.filter(x -> x.toString().endsWith(".json")).toList()) {
						String ma = ten(f).substring(0, ten(f).length() - 5);
						try {
							JsonObject o = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
							if (!ma.equals(Json2.chu(o, "ma", ma))) throw new IllegalStateException("ma trong tep la " + Json2.chu(o, "ma", ""));
							muc.put(ma, o);
						} catch (IOException | RuntimeException e) {
							hong.accept(tenLoai + "/" + ma, e.toString());
						}
					}
				}
				ra.put(tenLoai, Collections.unmodifiableMap(muc));
			}
		} catch (IOException e) {
			hong.accept(goc.toString(), e.toString());
		}
		return Collections.unmodifiableMap(ra);
	}

	/** Đường dẫn trong jar có thể mang dấu gạch chéo ở cuối. */
	private static String ten(Path p) {
		String s = p.getFileName().toString();
		return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
	}
}
