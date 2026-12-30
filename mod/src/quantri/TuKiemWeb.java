package quantri;

import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;

/**
 * Tự kiểm phần trang quản trị (thẻ Máy farm, Công tắc, chuông raid), chỉ trên server thử: lệnh console /quantri-tukiem-web,
 * kết quả ở log, dòng [TuKiem] web. Cần mod dqmay (mẫu thu_nho hoặc mẫu đầu tiên) và dqchung.
 */
final class TuKiemWeb {
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final int X = 3008, Y = 200, Z = 3008;
	private static final Deque<BooleanSupplier> viec = new ArrayDeque<>();
	private static int dat, hong, cho;

	private TuKiemWeb() {}

	static void lenh(CommandDispatcher<CommandSourceStack> d) {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(TuKiemWeb::tick);
		d.register(Commands.literal("quantri-tukiem-web")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.executes(c -> {
				if (c.getSource().getEntity() != null) return 0; // chỉ console và rcon
				dat = hong = cho = 0;
				viec.clear();
				MinecraftServer s = c.getSource().getServer();
				// lệnh gọi từ trong một lệnh bị game xếp hàng chạy sau, không đọc được trả lời: chạy từ tick như đường HTTP thật
				viec.add(() -> {
					kichBan(s);
					return true;
				});
				return 1;
			}));
	}

	private static void tick(MinecraftServer s) {
		var v = viec.peek();
		if (v == null) return;
		try {
			if (v.getAsBoolean()) {
				viec.poll();
				cho = 0;
			} else if (++cho > 1200) throw new IllegalStateException("qua han");
		} catch (Exception e) {
			Bridge.LOG.error("[TuKiem] web: HONG dung giua chung", e);
			viec.clear();
		}
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		Bridge.LOG.info("[TuKiem] web: {} {} [{}]", ok ? "DAT " : "HONG", ten, thay);
	}

	private static JsonObject goi(String... kv) {
		JsonObject o = new JsonObject();
		for (int i = 0; i < kv.length; i += 2) o.addProperty(kv[i], kv[i + 1]);
		return o;
	}

	private static boolean ok(JsonObject o) {
		return o.get("ok").getAsBoolean();
	}

	private static JsonObject may(MinecraftServer s, String id) {
		for (var e : TrangQt.may(s, goi("viec", "ds")).getAsJsonArray("may"))
			if (e.getAsJsonObject().get("id").getAsString().equals(id)) return e.getAsJsonObject();
		return null;
	}

	private static void kichBan(MinecraftServer s) {
		JsonObject ds = TrangQt.moTa(TrangQt.may(s, goi("viec", "ds")));
		kiem("ds may co mau, mspt", ok(ds) && !ds.getAsJsonArray("mau").isEmpty() && ds.has("mspt"), ds.get("mau"));
		String ten = ds.getAsJsonArray("mau").asList().stream().map(e -> e.getAsString()).filter("thu_nho"::equals).findAny()
			.orElseGet(() -> ds.getAsJsonArray("mau").get(0).getAsString());
		// thông tin đọc từ tệp trong jar: kiểm mẫu thật, mẫu thử "thu_*" chỉ có trong bộ nhớ của mod
		var that = ds.getAsJsonArray("mau").asList().stream().map(e -> e.getAsString()).filter(t -> !t.startsWith("thu_")).toList();
		var tt = ds.getAsJsonObject("thongTin");
		kiem("ds may kem thong tin mau (cachDung, choDung)", !that.isEmpty()
			&& that.stream().allMatch(t -> tt.has(t) && tt.getAsJsonObject(t).has("cachDung") && tt.getAsJsonObject(t).has("choDung")), that);
		kiem("van quai co dong trang thai khi co mod toiuu", !FabricLoader.getInstance().isModLoaded("dqtoiuu") || ds.has("van"), ds.get("van"));

		// chữ lạ không được ghép vào lệnh
		boolean chan = !ok(TrangQt.may(s, goi("viec", "go", "id", "m1 extra"))) && !ok(TrangQt.may(s, goi("viec", "stop")))
			&& !ok(TrangQt.may(s, goi("viec", "thu", "ten", "a b", "chieu", "minecraft:overworld")))
			&& !ok(TrangQt.may(s, goi("viec", "thu", "ten", ten, "chieu", "minecraft:overworld run stop")));
		kiem("may: tu choi viec, ten, chieu, ma la", chan, chan);

		JsonObject truoc = TrangQt.congTac(s, new JsonObject());
		int so = ok(truoc) ? truoc.getAsJsonArray("ds").size() : 0;
		kiem("cong tac: doc du bang", so >= 15, so);
		// trang lọc từng dòng theo mẫu: mẫu hẹp hơn mẫu khai khoá thì mục mới biến mất khỏi trang mà không ai biết
		int biet = dqchung.CongTac.soKhoa();
		kiem("cong tac: trang co du moi khoa", so == biet, so + "/" + biet);
		boolean g3 = dqchung.CongTac.bat("g3");
		JsonObject tat = goi("khoa", "g3");
		tat.addProperty("bat", false);
		JsonObject sau = TrangQt.congTac(s, tat);
		kiem("cong tac: tat g3 thi g3 va g3.danhtiep tat", ok(sau) && !dqchung.CongTac.bat("g3") && !dqchung.CongTac.bat("g3.danhtiep")
			&& sau.toString().contains("{\"khoa\":\"g3\",\"bat\":false}"), dqchung.CongTac.bat("g3.danhtiep"));
		JsonObject lai = goi("khoa", "g3");
		lai.addProperty("bat", g3);
		kiem("cong tac: dat lai nhu cu", ok(TrangQt.congTac(s, lai)) && dqchung.CongTac.bat("g3") == g3, g3);
		JsonObject la = goi("khoa", "khongco");
		la.addProperty("bat", false);
		JsonObject kq = TrangQt.congTac(s, la);
		kiem("cong tac: khoa la bi tu choi", !ok(kq), kq);

		var chuong = dqchung.SuKien.trangThaiRaid();
		dqchung.SuKien.napTrangThaiRaid(dqchung.SuKien.TrangThaiRaid.SANG);
		JsonObject raid = DotKich.chay(s, "trangthai");
		dqchung.SuKien.napTrangThaiRaid(chuong);
		// mod raid tự ghi "chuong" thì giữ của nó
		kiem("raid: trang thai kem chuong", raid.has("chuong") && raid.has("ngayKe"), raid.get("chuong"));

		// dán, bật, tắt, gỡ một máy thử đúng như nút trên trang
		var w = s.overworld();
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "forceload add " + X + " " + Z);
		JsonObject cho = goi("viec", "thu", "ten", ten, "chieu", "minecraft:overworld");
		cho.addProperty("x", X);
		cho.addProperty("y", Y);
		cho.addProperty("z", Z);
		String[] id = {null};
		viec.add(() -> w.getChunkSource().hasChunk(X >> 4, Z >> 4));
		viec.add(() -> {
			JsonObject thu = TrangQt.may(s, cho);
			kiem("may: xem thu", thu.has("khoiNguoiChoi"), thu);
			cho.addProperty("viec", "dat");
			cho.addProperty("ep", true);
			JsonObject d = TrangQt.may(s, cho);
			kiem("may: dan", ok(d), d);
			if (!ok(d)) viec.clear();
			else id[0] = d.get("id").getAsString();
			return true;
		});
		viec.add(() -> {
			JsonObject m = may(s, id[0]);
			return m != null && m.get("trangThai").getAsString().equals("xong");
		});
		viec.add(() -> {
			boolean bat = ok(TrangQt.may(s, goi("viec", "bat", "id", id[0]))) && may(s, id[0]).get("congTac").getAsString().equals("bat");
			boolean tatMay = ok(TrangQt.may(s, goi("viec", "tat", "id", id[0]))) && may(s, id[0]).get("congTac").getAsString().equals("tat");
			kiem("may: bat roi tat doi dung cong tac", bat && tatMay, may(s, id[0]));
			JsonObject g = TrangQt.may(s, goi("viec", "go", "id", id[0]));
			kiem("may: go", ok(g), g);
			return true;
		});
		viec.add(() -> may(s, id[0]) == null);
		viec.add(() -> {
			s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), "forceload remove " + X + " " + Z);
			Bridge.LOG.info("[TuKiem] web: xong, dat {} hong {}", dat, hong);
			return true;
		});
	}
}
