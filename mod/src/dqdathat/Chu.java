package dqdathat;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Chữ của hệ, đọc từ /dathat/chu.json trong jar. */
final class Chu {
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");

	/** Khoá lý do cho lượt nghe không ra gì: quá gần điểm đã nghe, không thấy trời, chỗ này đã biết hết. */
	static final List<String> VI = List.of("gan", "mai", "du");

	/** Khoá chữ của Soi và đất ngân. */
	static final List<String> HIEU_UNG = List.of("soi", "ngan", "nguoiTruoc", "than", "sat", "dong", "vang", "daDo", "lapis");

	record ViecChu(String ten, String goiY, String tacDung) {}

	private record Tep(Map<String, String> ho, Map<String, ViecChu> viec, Map<String, String> vi, Map<String, String> loiBai,
		Map<String, String> hieuUng) {}

	private static Tep tep;

	private Chu() {}

	static String ho(HoDat h) {
		return lay(tep().ho(), h.ma, h.ma);
	}

	static ViecChu viec(Viec4 v) {
		return lay(tep().viec(), v.ma, new ViecChu(v.ma, v.ma, v.ma));
	}

	static String vi(String khoa) {
		return lay(tep().vi(), khoa, khoa);
	}

	/** khoa = NguPhap.Doc.loi. */
	static String loiBai(String khoa) {
		return lay(tep().loiBai(), khoa, khoa);
	}

	static String hieuUng(String khoa) {
		return lay(tep().hieuUng(), khoa, khoa);
	}

	/** Thiếu chữ thì hiện khoá và ghi log: các hàm này được gọi giữa nhịp server, ném lỗi là sập. */
	private static <T> T lay(@Nullable Map<String, T> bang, String khoa, T thay) {
		T chu = bang == null ? null : bang.get(khoa);
		if (chu != null) return chu;
		LOG.error("[DatHat] chu.json thieu khoa {}", khoa);
		return thay;
	}

	private static Tep tep() {
		if (tep == null) {
			try (Reader r = new InputStreamReader(Objects.requireNonNull(Chu.class.getResourceAsStream("/dathat/chu.json"), "/dathat/chu.json"), StandardCharsets.UTF_8)) {
				tep = new Gson().fromJson(r, Tep.class);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return tep;
	}
}
