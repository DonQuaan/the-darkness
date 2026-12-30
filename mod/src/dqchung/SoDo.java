package dqchung;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Sổ đo world/quantri/sodo.jsonl, mỗi dòng một sự kiện, gộp ghi mỗi phút ở luồng riêng. Công tắc "sodo". */
public final class SoDo {
	private static final Gson GSON = new Gson();
	private static final ConcurrentLinkedQueue<String> CHO = new ConcurrentLinkedQueue<>();
	static volatile Path tep;
	static volatile long ngay;

	private SoDo() {}

	/** Ghi một sự kiện; ai và duLieu được để null. Khoá có sẵn trong mọi dòng: t (mili giây thật), ngay (ngày game), su, ai. */
	public static void ghi(String su, UUID ai, Map<String, ?> duLieu) {
		if (!CongTac.bat("sodo")) return;
		if (tep == null) return; // chơi đơn không mở sổ đo: đừng dồn dòng vào hàng chờ không ai xả
		JsonObject o = new JsonObject();
		o.addProperty("t", System.currentTimeMillis());
		o.addProperty("ngay", ngay);
		o.addProperty("su", su);
		if (ai != null) o.addProperty("ai", ai.toString());
		if (duLieu != null) duLieu.forEach((k, v) -> o.add(k, GSON.toJsonTree(v)));
		CHO.add(o.toString());
	}

	/** Sổ đo đã mở chưa: chơi đơn không mở, ghi vào chỉ dồn mãi trong RAM. */
	public static boolean dangMo() {
		return tep != null;
	}

	static void mo(MinecraftServer s) {
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/sodo.jsonl");
	}

	/** Chỉ chạy trên luồng đĩa. Ghi hỏng thì bỏ mẻ này: sổ đo không đáng để giữ mãi trong RAM. */
	static void xa() {
		if (tep == null || CHO.isEmpty()) return;
		StringBuilder b = new StringBuilder();
		for (String d; (d = CHO.poll()) != null;) b.append(d).append('\n');
		try {
			Dia.noi(tep, b.toString());
		} catch (IOException | RuntimeException e) {
			DqChung.LOG.error("[SoDo] khong ghi duoc {}", tep, e); // ném ra ngoài thì lịch mỗi phút chết hẳn
		}
	}
}
