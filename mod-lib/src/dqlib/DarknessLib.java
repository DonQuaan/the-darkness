package dqlib;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The Darkness Nightfall Lib: dữ liệu nằm sẵn trong data/ của jar, game tự nạp; lớp này báo tên, đăng lệnh tự kiểm và tổng kết sửa bảng rơi. */
public final class DarknessLib implements ModInitializer {
	static final Logger LOG = LoggerFactory.getLogger("DarknessLib");

	@Override
	public void onInitialize() {
		JsonObject ds = danhSach();
		int muc = 0;
		for (var nhom : ds.getAsJsonObject("nhom").entrySet()) muc += nhom.getValue().getAsJsonArray().size();
		int tag = 0;
		for (var nhom : ds.getAsJsonObject("tag").entrySet()) tag += nhom.getValue().getAsJsonObject().size();
		LOG.info("The Darkness Nightfall Lib {}: {} muc du lieu, {} tag", ds.get("version").getAsString(), muc, tag);
		SuaLoot.dangKy();
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> TuKiem.lenh(d));
	}

	/** Danh sách id mà jar hứa có (build.sh sinh ra từ chính dữ liệu đóng vào jar). */
	static JsonObject danhSach() {
		try (InputStream vao = DarknessLib.class.getResourceAsStream("/dqlib-kiem.json")) {
			if (vao == null) throw new IllegalStateException("jar thieu dqlib-kiem.json");
			try (Reader r = new InputStreamReader(vao, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(r).getAsJsonObject();
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
