package dq2nen;

import com.google.gson.JsonObject;
import dq2nen.loi.DocThuMuc;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/** Dữ liệu 2.0 trong jar: dq2/&lt;loại&gt;/&lt;mã&gt;.json, đọc một lần lúc khởi động, không đổi khi đang chạy. */
public final class Kho2 {
	private static Map<String, Map<String, JsonObject>> kho = Map.of();

	private Kho2() {}

	static void doc() {
		Path goc = FabricLoader.getInstance().getModContainer("the-darkness").flatMap(m -> m.findPath("dq2")).orElse(null);
		if (goc != null) nap(goc);
	}

	/** Đọc cả cây dq2; tệp hỏng bị bỏ và ghi vào Khoi2.HONG. Bài thử ngoài game gọi thẳng với mod/res/dq2. */
	public static void nap(Path goc) {
		kho = DocThuMuc.doc(goc, (ten, loi) -> {
			Khoi2.HONG.put(ten, loi);
			Khoi2.LOG.error("[2.0] tep du lieu hong {}: {}", ten, loi);
		});
	}

	/** Mọi mục của một loại, xếp theo mã; chưa có loại này thì rỗng. */
	public static Map<String, JsonObject> tatCa(String loai) {
		return kho.getOrDefault(loai, Map.of());
	}

	public static @Nullable JsonObject mot(String loai, String ma) {
		return tatCa(loai).get(ma);
	}

	public static Set<String> cacLoai() {
		return kho.keySet();
	}

	static int tong() {
		return kho.values().stream().mapToInt(Map::size).sum();
	}
}
