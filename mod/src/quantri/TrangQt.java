package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Thẻ "Máy farm" (lệnh dqmay) và "Công tắc" (lệnh congtac). Hỏi mod khác qua cây lệnh nên không phụ thuộc jar của chúng. */
final class TrangQt {
	private static final Set<String> VIEC = Set.of("ds", "thu", "dat", "go", "bat", "tat");
	// mọi chữ ghép vào lệnh đều phải khớp mẫu, kẻo chèn được lệnh khác
	private static final Pattern TEN = Pattern.compile("[A-Za-z0-9_.+-]{1,40}");
	private static final Pattern CHIEU = Pattern.compile("[a-z0-9_.-]{1,64}:[a-z0-9_./-]{1,64}");
	private static final Pattern MA = Pattern.compile("m\\d{1,9}");
	private static final Pattern KHOA = Pattern.compile("[a-z0-9_.]{1,40}");
	private static final Pattern DONG_CONG_TAC = Pattern.compile("([a-z0-9_.]{1,40}): (bật|tắt)");

	private TrangQt() {}

	/** Chạy lệnh với quyền máy chủ, trả các dòng trả lời; null nếu chưa mod nào đăng ký lệnh này. Luồng chính. */
	private static List<String> chay(MinecraftServer s, String lenh) {
		var doc = s.getCommands().suggestionBox().parse(lenh.split(" ")[0] + " ", new PanelContext(s.createCommandSourceStack()));
		if (doc.parseResults().getContext().getNodes().isEmpty()) return null;
		List<String> dong = new ArrayList<>();
		CommandSource nghe = new CommandSource() {
			@Override public void sendSystemMessage(Component c) { dong.add(c.getString()); }
			@Override public boolean acceptsSuccess() { return true; }
			@Override public boolean acceptsFailure() { return true; }
			@Override public boolean shouldInformAdmins() { return false; }
		};
		CommandSourceStack src = s.createCommandSourceStack().withSource(nghe);
		s.getCommands().performPrefixedCommand(src, lenh);
		return dong;
	}

	// ---------- Máy farm ----------
	static JsonObject may(MinecraftServer s, JsonObject b) {
		String viec = Bridge.str(b, "viec");
		if (!VIEC.contains(viec)) return loi("việc không hợp lệ");
		String lenh = "dqmay " + viec;
		if (viec.equals("thu") || viec.equals("dat")) {
			String ten = Bridge.str(b, "ten"), chieu = Bridge.str(b, "chieu");
			if (!TEN.matcher(ten).matches() || !CHIEU.matcher(chieu).matches()) return loi("tên máy hoặc chiều không hợp lệ");
			lenh += " " + ten + " " + chieu + " " + b.get("x").getAsInt() + " " + b.get("y").getAsInt() + " " + b.get("z").getAsInt();
			if (viec.equals("dat") && b.has("ep") && b.get("ep").getAsBoolean()) lenh += " ep";
		} else if (!viec.equals("ds")) {
			String id = Bridge.str(b, "id");
			if (!MA.matcher(id).matches()) return loi("mã máy không hợp lệ");
			lenh += " " + id;
		}
		if (!viec.equals("ds") && !viec.equals("thu")) Bridge.LOG.info("[Lenh] /{}", lenh);
		List<String> dong = chay(s, lenh);
		if (dong == null) return loi("Server chưa cài mod máy farm (dqmay).");
		JsonObject o = json(dong);
		if (o == null) return loi("mod máy farm không trả lời: " + String.join(" ", dong));
		if (viec.equals("ds") && o.has("may")) {
			// trạng thái "dang-*" còn trong sổ mà không việc nào chạy = dở dang (server chết giữa chừng, khôi phục bản lưu)
			String dang = mayDangLam();
			o.getAsJsonArray("may").forEach(e -> e.getAsJsonObject().addProperty("dangLam", e.getAsJsonObject().get("id").getAsString().equals(dang)));
			List<String> van = chay(s, "toiuu"); // van số quái của mod dqtoiuu
			if (van != null && !van.isEmpty()) o.addProperty("van", van.getLast());
		}
		return o;
	}

	/**
	 * Máy farm đang được dán hoặc gỡ (mã máy), null nếu rảnh: việc đó chạy nhiều tick sau khi lệnh đã trả lời. Luồng chính.
	 * Đọc thẳng dqmay.Viec.dang và dqmay.Doi.dang vì mod đó chưa có cửa hỏi; bên đó đổi tên thì bài tự kiểm báo.
	 */
	static String mayDangLam() {
		if (!FabricLoader.getInstance().isModLoaded("dqmay")) return null;
		try {
			Object viec = truong(Class.forName("dqmay.Viec"), "dang").get(null);
			String ten = "may";
			if (viec == null) { // dời máy: đồ đi từ kho này sang kho kia, bản lưu không được chụp ở giữa
				viec = truong(Class.forName("dqmay.Doi"), "dang").get(null);
				ten = "cu";
			}
			if (viec == null) return null;
			Object may = truong(viec.getClass(), ten).get(viec);
			return (String) truong(may.getClass(), "id").get(may);
		} catch (ReflectiveOperationException e) {
			Bridge.LOG.warn("Khong hoi duoc dqmay dang lam gi: {}", e.toString());
			return null;
		}
	}

	private static Field truong(Class<?> lop, String ten) throws NoSuchFieldException {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	/** Thông tin mẫu đóng trong jar dqmay, null nếu không có. Đọc tệp nên gọi ở luồng HTTP, không ở luồng game. */
	static JsonObject mau(String ten) {
		var mod = FabricLoader.getInstance().getModContainer("dqmay");
		if (mod.isEmpty() || !TEN.matcher(ten).matches()) return null;
		var tep = mod.get().findPath("data/dqmay/may/" + ten + ".json");
		if (tep.isEmpty()) return null;
		try {
			return JsonParser.parseString(Files.readString(tep.get())).getAsJsonObject();
		} catch (Exception e) {
			Bridge.LOG.warn("Khong doc duoc thong tin may {}: {}", ten, e.toString());
			return null;
		}
	}

	/** Xem thử, dán: mẫu chỉ chạy ở một chiều thì từ chối chiều khác (kể cả khi chọn "Dán đè"). Trả câu từ chối, null nếu đi tiếp. */
	static JsonObject saiChieu(JsonObject b, JsonObject mau) {
		if (mau == null || !mau.has("chieu")) return null;
		String dung = mau.get("chieu").getAsString();
		if (dung.equals(Bridge.str(b, "chieu"))) return null;
		String ten = switch (dung) {
			case "minecraft:overworld" -> "Thế giới thường";
			case "minecraft:the_nether" -> "Nether";
			case "minecraft:the_end" -> "End";
			default -> dung;
		};
		return loi("Máy này chỉ chạy ở " + ten + ".");
	}

	// Đọc khối ở chunk chưa sinh thì luồng game đứng chờ sinh đất vài giây: nạp bằng vé trước, đợi ở luồng HTTP.
	private static final TicketType VE = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);

	/** Các chunk mà hộp máy đè lên khi đặt góc ở x z của yêu cầu. */
	static List<ChunkPos> chunkHop(JsonObject b, JsonObject mau) {
		List<ChunkPos> ds = new ArrayList<>();
		if (mau == null || !mau.has("kichThuoc") || !b.has("x") || !b.has("z")) return ds;
		var k = mau.getAsJsonArray("kichThuoc");
		int x = b.get("x").getAsInt(), z = b.get("z").getAsInt();
		for (int cx = x >> 4; cx <= (x + k.get(0).getAsInt() - 1) >> 4; cx++)
			for (int cz = z >> 4; cz <= (z + k.get(2).getAsInt() - 1) >> 4; cz++) ds.add(new ChunkPos(cx, cz));
		return ds;
	}

	/** Giữ vé các chunk này và trả lời hứa "đã nạp xong". Luồng chính. */
	static CompletableFuture<?> nap(MinecraftServer s, String chieu, List<ChunkPos> ds) {
		ServerLevel w = chieuCua(s, chieu);
		if (w == null) return CompletableFuture.completedFuture(null);
		return CompletableFuture.allOf(ds.stream().map(c -> w.getChunkSource().addTicketAndLoadWithRadius(VE, c, 0)).toArray(CompletableFuture[]::new));
	}

	static void nha(MinecraftServer s, String chieu, List<ChunkPos> ds) {
		ServerLevel w = chieuCua(s, chieu);
		if (w != null) ds.forEach(c -> w.getChunkSource().removeTicketWithRadius(VE, c, 0));
	}

	private static ServerLevel chieuCua(MinecraftServer s, String chieu) {
		return CHIEU.matcher(chieu).matches() ? s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(chieu))) : null;
	}

	/** Thêm cách dùng, chỗ đứng... đóng trong jar dqmay. Đọc tệp nên gọi ở luồng HTTP, không ở luồng game. */
	static JsonObject moTa(JsonObject o) {
		if (!o.has("mau")) return o;
		if (!FabricLoader.getInstance().isModLoaded("dqmay")) return o;
		Set<String> ten = new LinkedHashSet<>();
		o.getAsJsonArray("mau").forEach(e -> ten.add(e.getAsString()));
		o.getAsJsonArray("may").forEach(e -> ten.add(e.getAsJsonObject().get("ten").getAsString()));
		JsonObject tt = new JsonObject();
		for (String t : ten) {
			JsonObject m = mau(t);
			if (m != null) tt.add(t, m);
		}
		o.add("thongTin", tt);
		return o;
	}

	// ---------- Công tắc ----------
	/** Có khoa thì đặt trước, rồi luôn trả cả bảng: {ok, ds:[{khoa, bat}]}. */
	static JsonObject congTac(MinecraftServer s, JsonObject b) {
		if (b.has("khoa")) {
			String khoa = Bridge.str(b, "khoa");
			if (!KHOA.matcher(khoa).matches() || !b.has("bat")) return loi("khoá công tắc không hợp lệ");
			String viec = b.get("bat").getAsBoolean() ? "bat" : "tat";
			List<String> dong = chay(s, "congtac " + khoa + " " + viec);
			if (dong != null && (dong.isEmpty() || !DONG_CONG_TAC.matcher(dong.getLast()).matches())) return loi("không có công tắc «" + khoa + "»");
		}
		List<String> dong = chay(s, "congtac");
		if (dong == null) return loi("Server chưa cài mod dùng chung (dqchung).");
		JsonArray ds = new JsonArray();
		for (String d : dong) {
			var m = DONG_CONG_TAC.matcher(d);
			if (!m.matches()) continue;
			JsonObject k = new JsonObject();
			k.addProperty("khoa", m.group(1));
			k.addProperty("bat", m.group(2).equals("bật"));
			ds.add(k);
		}
		JsonObject o = new JsonObject();
		o.addProperty("ok", true);
		o.add("ds", ds);
		return o;
	}

	/** Dòng cuối cùng là JSON (lệnh của mod nhà in đúng một dòng). */
	private static JsonObject json(List<String> dong) {
		for (int i = dong.size() - 1; i >= 0; i--) {
			String t = dong.get(i).strip();
			if (!t.startsWith("{")) continue;
			try {
				JsonElement e = JsonParser.parseString(t);
				return e.getAsJsonObject();
			} catch (RuntimeException e) {
				return null;
			}
		}
		return null;
	}

	private static JsonObject loi(String t) {
		JsonObject o = new JsonObject();
		o.addProperty("ok", false);
		o.addProperty("loi", t);
		return o;
	}
}
