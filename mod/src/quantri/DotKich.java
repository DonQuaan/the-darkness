package quantri;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/** Cầu nối trang quản trị với mod đột kích (lệnh "dqraid <việc>" in đúng một dòng JSON). */
final class DotKich {
	private static final Set<String> VIEC = Set.of("trangthai", "batdau", "xoa");

	private DotKich() {}

	static JsonObject chay(MinecraftServer s, String viec) {
		if (!VIEC.contains(viec)) return loi("việc không hợp lệ: chỉ nhận trangthai, batdau, xoa");
		if (!coLenh(s)) return loi("Server chưa cài mod đột kích (dqraid).");
		List<String> dong = new ArrayList<>();
		CommandSource nghe = new CommandSource() {
			@Override public void sendSystemMessage(Component c) { dong.add(c.getString()); }
			@Override public boolean acceptsSuccess() { return true; }
			@Override public boolean acceptsFailure() { return true; }
			@Override public boolean shouldInformAdmins() { return false; }
		};
		CommandSourceStack src = s.createCommandSourceStack().withSource(nghe);
		if (!viec.equals("trangthai")) Bridge.LOG.info("[Lenh] /dqraid {}", viec);
		s.getCommands().performPrefixedCommand(src, "dqraid " + viec);
		for (int i = dong.size() - 1; i >= 0; i--) {
			String t = dong.get(i).strip();
			if (!t.startsWith("{")) continue;
			try {
				return chuong(JsonParser.parseString(t).getAsJsonObject());
			} catch (RuntimeException e) {
				return loi("mod đột kích trả dữ liệu hỏng");
			}
		}
		return loi("mod đột kích không trả lời: " + String.join(" ", dong));
	}

	/** Trạng thái chuông (NGU, SANG, BAO, DANH) nếu mod raid có chuông mà chưa tự ghi: nó đã báo khác NGU, hoặc khai cần dqchung. */
	private static JsonObject chuong(JsonObject o) {
		FabricLoader f = FabricLoader.getInstance();
		if (o.has("chuong") || !f.isModLoaded("dqchung")) return o;
		var t = dqchung.SuKien.trangThaiRaid();
		boolean co = t != dqchung.SuKien.TrangThaiRaid.NGU || f.getModContainer("dqraid").stream()
			.anyMatch(m -> m.getMetadata().getDependencies().stream().anyMatch(d -> d.getModId().equals("dqchung")));
		if (co) o.addProperty("chuong", t.name());
		return o;
	}

	private static boolean coLenh(MinecraftServer s) {
		var doc = s.getCommands().suggestionBox().parse("dqraid ", new PanelContext(s.createCommandSourceStack()));
		return !doc.parseResults().getContext().getNodes().isEmpty();
	}

	private static JsonObject loi(String t) {
		JsonObject o = new JsonObject();
		o.addProperty("ok", false);
		o.addProperty("loi", t);
		o.addProperty("dangCo", false);
		return o;
	}
}
