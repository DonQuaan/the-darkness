package quantri;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dqchung.CongTac;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.FriendlyByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.api.networking.v1.context.PacketContextProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.level.storage.LevelResource;
import quantri.mixin.ServerLoginAccessor;

/**
 * Khoá tên quản trị. Server không kiểm bản quyền nên ai cũng gõ được tên của op: lúc đăng nhập, client có mod duongham ký một thử thách
 * ngẫu nhiên bằng khoá riêng Ed25519 của máy. Quyền op chỉ có tác dụng ở máy đã được xác nhận từ console hoặc trang quản trị; tên op đã
 * gắn máy thì máy khác không vào được. Hỏi ở pha đăng nhập, trước khi game ngắt phiên trùng tên, nên kẻ mạo không đá được chủ tên.
 * Công tắc "khoaten".
 */
public final class KhoaTen {
	static final String TREO = "Máy này chưa được xác nhận là của quản trị nên quyền op đang tạm tắt. Mở trang quản trị, thẻ Thành viên, bấm Xác nhận máy.";
	static final String TREO_THIEU_MOD = "Quyền op đang tạm tắt vì game của bạn chưa có gói mod mới nhất. Cài lại ở https://files.example.com rồi vào lại.";
	static final String KHAC_MAY = "Tên này là tên quản trị và đã gắn với một máy khác. Muốn chơi ở máy này: mở trang quản trị, thẻ Thành viên, bấm Đổi máy rồi vào lại.";
	static final String MAT_GOI = "Tên này là tên quản trị và đã gắn máy, mà game của bạn chưa có gói mod mới nhất. Cài lại ở https://files.example.com rồi vào lại. "
		+ "Nếu đây là máy khác: mở trang quản trị, thẻ Thành viên, bấm Đổi máy rồi vào lại.";
	private static final Identifier KENH = Identifier.fromNamespaceAndPath("dq", "khoa");
	private static final SecureRandom NGAU_NHIEN = new SecureRandom();
	/** Khoá công khai mà máy đang nối đã chứng minh được là của mình, đi theo kết nối từ lúc đăng nhập tới lúc vào thế giới. */
	private static final PacketContext.Key<String> KHOA = PacketContext.key(KENH);
	/**
	 * Người đang chơi -> khoá của máy họ, "" là không có. Mất khoá khi ra: kẻ mạo ghé qua rồi đi không để lại gì cho quản trị bấm nhầm.
	 * Op đã ra thì giữ mục "" chứ không xoá: lệnh gửi ngay trước lúc ngắt chạy sau khi người đó đã bị gỡ, xoá mục là lệnh đó có quyền op.
	 */
	static final Map<UUID, String> DANG_CHOI = new ConcurrentHashMap<>();
	/** Tên viết thường -> khoá đã xác nhận. Thay cả bảng mỗi lần đổi nên đọc được từ mọi luồng. */
	static volatile Map<String, String> gan = Map.of();
	static Path tep;

	private KhoaTen() {}

	static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> mo(s.getWorldPath(LevelResource.ROOT).resolve("quantri/khoa-ten.json")));
		ServerLoginConnectionEvents.QUERY_START.register((may, s, gui, cho) -> {
			if (!CongTac.bat("khoaten")) return;
			String ten = ((ServerLoginAccessor) may).quantri$ten();
			byte[] thu = new byte[32];
			NGAU_NHIEN.nextBytes(thu);
			// giữ cửa bằng việc chờ này: Fabric coi câu hỏi là xong ngay trước khi gọi hàm nhận, không chờ thì có khe hở để lọt qua
			CompletableFuture<Void> xong = new CompletableFuture<>();
			cho.waitFor(xong);
			ServerLoginNetworking.registerReceiver(may, KENH, (sv, m, hieu, tra, cho2, gui2) -> {
				String khoa = hieu ? khoaCua(ten, thu, tra.readUtf(512)) : ""; // client không có mod trả "không hiểu" ngay
				sv.execute(() -> {
					String loi = tuChoi(sv.getPlayerList(), ten, khoa);
					if (loi == null) {
						((PacketContextProvider) m).getPacketContext().set(KHOA, khoa);
						xong.complete(null);
						return;
					}
					Bridge.LOG.warn("[KhoaTen] tu choi ten quan tri {}: {}", ten, khoa.isEmpty() ? "khong co khoa" : "khac may");
					m.disconnect(Component.literal(loi));
				});
			});
			FriendlyByteBuf hoi = FriendlyByteBufs.create();
			hoi.writeByteArray(thu);
			gui.sendPacket(KENH, hoi);
		});
		ServerPlayConnectionEvents.JOIN.register((h, gui, s) -> nhac(s.getPlayerList(), h.player));
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("khoaten").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS))
			.then(Commands.literal("ds").executes(c -> lenh(c.getSource(), "ds", "", null)))
			.then(Commands.literal("duyet").then(Commands.argument("ten", StringArgument.word()).executes(c -> lenh(c.getSource(), "duyet", StringArgument.getString(c, "ten"), null))
				.then(Commands.argument("ma", StringArgument.word()).executes(c -> lenh(c.getSource(), "duyet", StringArgument.getString(c, "ten"), StringArgument.getString(c, "ma"))))))
			.then(Commands.literal("go").then(Commands.argument("ten", StringArgument.word()).executes(c -> lenh(c.getSource(), "go", StringArgument.getString(c, "ten"), null))))));
		TuKiemKhoaTen.dangKy();
	}

	// ---------- Lúc đăng nhập ----------
	/** Dữ liệu được ký: nhãn riêng + tên + thử thách, chữ ký không dùng lại được cho việc khác. Client phải ghép y hệt. */
	static byte[] duLieuKy(String ten, byte[] thu) {
		byte[] dau = ("dq-khoa-ten-1\n" + thuong(ten) + "\n").getBytes(StandardCharsets.UTF_8);
		byte[] ra = Arrays.copyOf(dau, dau.length + thu.length);
		System.arraycopy(thu, 0, ra, dau.length, thu.length);
		return ra;
	}

	/** Khoá công khai trong câu trả lời "khoá chữ-ký" (base64), "" nếu chữ ký không đúng. */
	static String khoaCua(String ten, byte[] thu, String tra) {
		String[] p = tra.split(" ");
		if (p.length != 2) return "";
		try {
			byte[] cong = Base64.getDecoder().decode(p[0]);
			Signature s = Signature.getInstance("Ed25519");
			s.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(cong)));
			s.update(duLieuKy(ten, thu));
			return s.verify(Base64.getDecoder().decode(p[1])) ? Base64.getEncoder().encodeToString(cong) : "";
		} catch (GeneralSecurityException | IllegalArgumentException e) {
			return "";
		}
	}

	/** Câu từ chối, null là cho vào. Chỉ chặn tên op đã gắn máy (kể cả viết hoa thường khác); tên op chưa gắn vẫn vào chơi, quyền treo. */
	static String tuChoi(PlayerList ds, String ten, String khoa) {
		String g = gan.get(thuong(ten));
		if (g == null || g.equals(khoa) || !trungOp(ds, ten)) return null;
		return khoa.isEmpty() ? MAT_GOI : KHAC_MAY;
	}

	/** Gọi ngay trước khi game xếp người vào thế giới, trước mọi lần hỏi quyền. */
	public static void vao(PlayerList ds, Connection noi, ServerPlayer p) {
		String k = ((PacketContextProvider) noi).getPacketContext().get(KHOA);
		DANG_CHOI.put(p.getUUID(), k == null ? "" : k);
		doiMucOp(ds, p.nameAndId());
	}

	public static void ra(PlayerList ds, NameAndId ai) {
		if (laOp(ds, ai)) DANG_CHOI.put(ai.id(), "");
		else DANG_CHOI.remove(ai.id());
	}

	// ---------- Quyền ----------
	/** Đang chơi ở máy chưa xác nhận: coi như không phải op ở mọi chỗ kiểm quyền. */
	public static boolean treo(NameAndId ai) {
		String k = DANG_CHOI.get(ai.id());
		return k != null && CongTac.bat("khoaten") && (k.isEmpty() || !k.equals(gan.get(thuong(ai.name()))));
	}

	/** Có tên trong danh sách op, dù quyền đang treo. */
	public static boolean laOp(PlayerList ds, NameAndId ai) {
		return ds.getOps().get(ai) != null;
	}

	/** Tên này trùng tên một op, không kể hoa thường. */
	public static boolean trungOp(PlayerList ds, String ten) {
		return Arrays.stream(ds.getOps().getUserList()).anyMatch(ten::equalsIgnoreCase);
	}

	/** Máy của một op: "gan" đã xác nhận, "cho" đang chơi và chờ xác nhận, "chua", null nếu không phải op hoặc đã tắt công tắc. */
	static String trangThai(PlayerList ds, NameAndId ai) {
		if (!CongTac.bat("khoaten") || !laOp(ds, ai)) return null;
		if (gan.containsKey(thuong(ai.name()))) return "gan";
		return DANG_CHOI.getOrDefault(ai.id(), "").isEmpty() ? "chua" : "cho";
	}

	/** Nói cho op đang bị treo quyền biết vì sao và phải làm gì. */
	public static void nhac(PlayerList ds, ServerPlayer p) {
		if (p == null || !laOp(ds, p.nameAndId()) || !treo(p.nameAndId())) return;
		String k = DANG_CHOI.get(p.getUUID());
		p.sendSystemMessage(DoKho.hien(k.isEmpty() ? TREO_THIEU_MOD : TREO + " Mã máy: " + ma(k) + ".", ChatFormatting.YELLOW));
	}

	/** Mã ngắn của khoá để người duyệt so màn hình game với trang quản trị: duyệt đúng máy đang nhìn thấy, không phải máy vừa chen vào cùng tên. */
	static String ma(String khoa) {
		try {
			return java.util.HexFormat.of().withUpperCase().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(khoa.getBytes(StandardCharsets.UTF_8)), 0, 3);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e); // máy Java nào cũng có SHA-256
		}
	}

	/** Mã của máy đang chờ xác nhận, null nếu không có máy nào chờ. */
	static String maCho(PlayerList ds, NameAndId ai) {
		return "cho".equals(trangThai(ds, ai)) ? ma(DANG_CHOI.get(ai.id())) : null;
	}

	// ---------- /op và /deop ----------
	/** Tên gõ ở lệnh /op -> đúng người từng vào: game không nhớ tên đó nữa thì tính UUID theo bản viết thường, cấp vào chỗ không ai dùng. */
	public static Collection<NameAndId> dungTen(PlayerList ds, Collection<NameAndId> ai) {
		return ai.stream().map(a -> ds.getPlayer(a.id()) != null ? a : Members.tim(a)).toList();
	}

	/** Console hoặc trang quản trị vừa trao quyền: máy người đó đang chơi được xác nhận luôn. */
	public static void traoQuyen(NameAndId ai) {
		String k = DANG_CHOI.getOrDefault(ai.id(), "");
		if (!k.isEmpty() && CongTac.bat("khoaten")) doi(ai.name(), k);
	}

	/** /op tên chưa từng vào cũng ra UUID bản viết thường: lần đầu người đó vào thì chuyển mục op sang UUID thật, quyền treo tới khi xác nhận máy. */
	private static void doiMucOp(PlayerList ds, NameAndId ai) {
		NameAndId cu = NameAndId.createOffline(thuong(ai.name()));
		if (cu.id().equals(ai.id()) || !laOp(ds, cu) || laOp(ds, ai)
			|| Files.exists(ds.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(cu.id() + ".dat"))) return;
		ds.getOps().remove(cu);
		ds.op(ai);
		Bridge.LOG.info("[KhoaTen] muc op {} chuyen sang {}", cu.name(), ai);
	}

	/** Gỡ op: gỡ nốt mọi mục cùng tên viết hoa thường khác (game gỡ theo UUID nên sót), rồi mới quên máy đã gắn. */
	public static void goOp(PlayerList ds, NameAndId ai) {
		for (ServerOpListEntry e : List.copyOf(ds.getOps().getEntries())) {
			NameAndId n = e.getUser();
			if (n == null || !n.name().equalsIgnoreCase(ai.name())) continue;
			ds.getOps().remove(n);
			ServerPlayer p = ds.getPlayer(n.id());
			if (p != null) ds.sendPlayerPermissionLevel(p);
		}
		doi(ai.name(), null);
	}

	// ---------- Lệnh /khoaten ----------
	/** Chỉ console, RCON, trang quản trị: kẻ mạo tên op không tự duyệt được, op khác trong game cũng không duyệt hộ được. */
	private static int lenh(CommandSourceStack c, String viec, String ten, String ma) throws CommandSyntaxException {
		if (c.getEntity() != null) throw loi("Lệnh này chỉ chạy được từ trang quản trị hoặc console.");
		if (viec.equals("duyet")) return duyet(c, ten, ma);
		if (viec.equals("go")) return go(c, ten);
		c.sendSuccess(() -> Component.literal(ds(c.getServer().getPlayerList()).toString()), false);
		return 1;
	}

	private static ServerPlayer opDangChoi(PlayerList ds, String ten) {
		return ds.getPlayers().stream().filter(p -> p.getGameProfile().name().equalsIgnoreCase(ten) && laOp(ds, p.nameAndId())).findFirst().orElse(null);
	}

	private static int duyet(CommandSourceStack c, String ten, String ma) throws CommandSyntaxException {
		PlayerList ds = c.getServer().getPlayerList();
		ServerPlayer p = opDangChoi(ds, ten);
		String k = p == null ? "" : DANG_CHOI.getOrDefault(p.getUUID(), ""), g = gan.get(thuong(ten));
		if (p == null) throw loi("Không có quản trị nào tên " + ten + " đang chơi. Vào game bằng máy cần xác nhận rồi bấm lại.");
		if (g != null && !g.equals(k)) throw loi(ten + " đã gắn với một máy khác. Bấm Đổi máy trước, rồi vào lại.");
		if (k.isEmpty()) throw loi("Máy của " + ten + " chưa có gói mod mới nhất nên chưa xác nhận được. Cài lại ở https://files.example.com rồi vào lại.");
		if (ma != null && !ma.equalsIgnoreCase(ma(k))) throw loi("Máy đang chơi bằng tên " + ten + " vừa đổi, mã không còn là " + ma + ". Tải lại trang và so mã với màn hình game rồi bấm lại.");
		doi(ten, k);
		ds.sendPlayerPermissionLevel(p); // gửi lại mức quyền và cây lệnh, khỏi phải vào lại
		p.sendSystemMessage(DoKho.hien("✦ Máy này đã được xác nhận, quyền op của bạn đang bật.", ChatFormatting.GREEN));
		c.sendSuccess(() -> Component.literal("Đã xác nhận máy của " + ten + "."), false);
		return 1;
	}

	private static int go(CommandSourceStack c, String ten) throws CommandSyntaxException {
		if (!gan.containsKey(thuong(ten))) throw loi(ten + " chưa gắn máy nào.");
		doi(ten, null);
		PlayerList ds = c.getServer().getPlayerList();
		ServerPlayer p = opDangChoi(ds, ten);
		if (p != null) {
			ds.sendPlayerPermissionLevel(p);
			nhac(ds, p);
		}
		c.sendSuccess(() -> Component.literal("Đã gỡ máy cũ của " + ten + ". Vào game bằng máy mới rồi bấm Xác nhận máy."), false);
		return 1;
	}

	/** Ném lỗi chứ không trả 0: trang quản trị chỉ biết lệnh hỏng qua đường này. */
	private static CommandSyntaxException loi(String cau) {
		return new SimpleCommandExceptionType(Component.literal(cau)).create();
	}

	private static JsonObject ds(PlayerList ds) {
		JsonObject o = new JsonObject();
		o.addProperty("bat", CongTac.bat("khoaten"));
		JsonArray op = new JsonArray();
		for (ServerOpListEntry e : ds.getOps().getEntries()) {
			JsonObject x = new JsonObject();
			x.addProperty("ten", e.getUser().name());
			x.addProperty("may", trangThai(ds, e.getUser()));
			x.addProperty("ma", maCho(ds, e.getUser()));
			x.addProperty("dangChoi", ds.getPlayer(e.getUser().id()) != null);
			op.add(x);
		}
		o.add("op", op);
		return o;
	}

	/** Tên các quản trị đang chơi ở máy chờ xác nhận, cho dòng nhắc ở đầu trang quản trị. */
	static JsonArray dangCho(PlayerList ds) {
		JsonArray ra = new JsonArray();
		for (ServerPlayer p : ds.getPlayers()) if ("cho".equals(trangThai(ds, p.nameAndId()))) ra.add(p.getGameProfile().name());
		return ra;
	}

	// ---------- Sổ khoá world/quantri/khoa-ten.json ----------
	static String thuong(String ten) {
		return ten.toLowerCase(Locale.ROOT);
	}

	/** Tệp hỏng thì đổi tên .hong và coi như chưa gắn ai: op vẫn vào được, quyền treo tới khi xác nhận lại. */
	static synchronized void mo(Path t) {
		tep = t;
		Map<String, String> m = new TreeMap<>();
		if (Files.exists(t)) {
			try {
				for (var e : JsonParser.parseString(Files.readString(t)).getAsJsonObject().entrySet()) m.put(e.getKey(), e.getValue().getAsString());
			} catch (IOException | RuntimeException e) {
				Bridge.LOG.error("[KhoaTen] {} hong, coi nhu chua gan may nao; ban hong doi ten thanh .hong", t, e);
				m.clear();
				try {
					Files.move(t, t.resolveSibling("khoa-ten.json.hong"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// lần gắn sau sẽ ghi đè
				}
			}
		}
		gan = m;
	}

	/** khoa = null: quên máy đã gắn. */
	static synchronized void doi(String ten, String khoa) {
		Map<String, String> m = new TreeMap<>(gan);
		if (java.util.Objects.equals(khoa == null ? m.remove(thuong(ten)) : m.put(thuong(ten), khoa), khoa)) return;
		gan = m;
		Bridge.LOG.info("[KhoaTen] {} ten quan tri {}", khoa == null ? "go may khoi" : "gan may cho", ten);
		JsonObject o = new JsonObject();
		m.forEach(o::addProperty);
		try {
			Files.createDirectories(tep.getParent());
			Path tam = tep.resolveSibling("khoa-ten.json.tmp");
			Files.writeString(tam, o.toString());
			Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Bridge.LOG.error("[KhoaTen] khong ghi duoc {}: lan khoi dong sau phai xac nhan may lai", tep, e);
		}
	}
}
