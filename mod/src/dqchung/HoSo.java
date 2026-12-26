package dqchung;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hồ sơ người chơi dùng chung: một attachment "the-darkness:ho_so", lưu cùng tệp với túi đồ. Mọi hàm gọi ở luồng server.
 * Dạng: {v:1, tt, ttdoi, phut, so:{khoá:long}, thuc:{khoá:double}, chu:{khoá:chuỗi}, he:{hệ:{...}}}.
 * Người vắng không đọc được hồ sơ, nên bảng tóm tắt (quantri/ho-so/tom-tat.json) giữ riêng số liệu để tính bắt kịp.
 */
public final class HoSo {
	static final int PHIEN_BAN = 1;
	/** Đủ từng này phút chơi thật mới được bắt kịp. */
	static final long PHUT_BAT_KIP = 180;
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");
	private static final Pattern KHOA = Pattern.compile("[a-z0-9_.]{1,48}");

	// chép khi mã hoá, giải mã để tệp đang ghi không dùng chung đối tượng với cây đang sửa
	static final AttachmentType<CompoundTag> LOAI = AttachmentRegistry.create(Identifier.fromNamespaceAndPath("the-darkness", "ho_so"),
		b -> b.persistent(CompoundTag.CODEC.xmap(CompoundTag::copy, CompoundTag::copy)).copyOnDeath());

	/** Một dòng của bảng tóm tắt: tên, Tàn Tinh cả đời, phút chơi thật, lần cuối thấy (mili giây thật). */
	record Dong(String ten, long ttdoi, long phut, long thay) {}

	static final Map<UUID, Dong> BANG = new LinkedHashMap<>();
	/** Người vừa vào, đợi cuối tick mới soát hồ sơ trống. */
	static final Set<UUID> CHO_SOAT = new LinkedHashSet<>();
	private static Path thuMuc;
	static long phutTruoc;

	private HoSo() {}

	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(HoSo::mo);
		ServerLifecycleEvents.SERVER_STARTED.register(s -> phutTruoc = Util.getMillis());
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			for (ServerPlayer p : s.getPlayerList().getPlayers()) {
				tomTat(p);
				saoLuu(p);
			}
			vietBang();
		});
		ServerTickEvents.END_SERVER_TICK.register(HoSo::cuoiNhip);
		ServerPlayerEvents.LEAVE.register(p -> {
			tomTat(p);
			vietBang();
			saoLuu(p);
		});
		// mã cũ bỏ attachment lạ; chỉ báo cho quản trị, không tự nhập để khỏi nhân đôi khi có người cố ý
		// soát ở cuối tick: người giả của Carpet được nạp dữ liệu sau sự kiện JOIN, lúc đó hồ sơ còn trống
		ServerPlayerEvents.JOIN.register(p -> CHO_SOAT.add(p.getUUID()));
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			var goc = Commands.literal("dq15-hoso").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS));
			for (String viec : List.of("xem", "xuat", "nhap")) {
				var ten = Commands.argument("ten", StringArgument.word()).executes(c -> lenh(c, viec));
				if (viec.equals("nhap")) ten.then(Commands.literal("bansao").executes(c -> lenh(c, "bansao")).then(Commands.literal("de").executes(c -> lenh(c, "bansao-de"))));
				goc.then(Commands.literal(viec).then(ten));
			}
			d.register(goc);
		});
		TuKiemHoSo.khoiDong();
	}

	static void cuoiNhip(MinecraftServer s) {
		// soát trước nhịp phút, để phút mới cộng không làm hồ sơ trống thành "có dữ liệu"
		for (UUID id : CHO_SOAT) {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null && rong(p)) giuBanSao(p);
		}
		CHO_SOAT.clear();
		if (Util.getMillis() - phutTruoc >= 60_000) {
			phutTruoc = Util.getMillis();
			nhipPhut(s);
		}
	}

	// ---- đọc, ghi theo khoá ----

	/** Số nguyên dài theo khoá "hệ.tên"; chưa có thì 0. */
	public static long docSo(ServerPlayer p, String khoa) {
		return muc(p, "so", khoa).getLongOr(khoa, 0);
	}

	public static void ghiSo(ServerPlayer p, String khoa, long giaTri) {
		mucGhi(p, "so", khoa).putLong(khoa, giaTri);
	}

	/** Cộng dồn (kẹp ở hai đầu kiểu long), trả giá trị mới. */
	public static long congSo(ServerPlayer p, String khoa, long them) {
		long moi = congKep(docSo(p, khoa), them);
		ghiSo(p, khoa, moi);
		return moi;
	}

	public static double docThuc(ServerPlayer p, String khoa) {
		return muc(p, "thuc", khoa).getDoubleOr(khoa, 0);
	}

	/** Chỉ nhận số hữu hạn: NaN và vô cực không xuất, nhập lại được. */
	public static void ghiThuc(ServerPlayer p, String khoa, double giaTri) {
		if (!Double.isFinite(giaTri)) throw new IllegalArgumentException("so thuc khong huu han: " + khoa);
		mucGhi(p, "thuc", khoa).putDouble(khoa, giaTri);
	}

	/** Chưa có thì chuỗi rỗng. */
	public static String docChu(ServerPlayer p, String khoa) {
		return muc(p, "chu", khoa).getStringOr(khoa, "");
	}

	public static void ghiChu(ServerPlayer p, String khoa, String giaTri) {
		mucGhi(p, "chu", khoa).putString(khoa, giaTri);
	}

	/** Nhánh riêng của một hệ, sửa trực tiếp là được lưu. Đừng giữ tham chiếu qua lần thoát hay lần nhập hồ sơ. */
	public static CompoundTag nhanh(ServerPlayer p, String he) {
		CompoundTag cha = mucGhi(p, "he", he);
		return cha.getCompound(he).orElseGet(() -> {
			CompoundTag con = new CompoundTag();
			cha.put(he, con);
			return con;
		});
	}

	// ---- Tàn Tinh, phút chơi ----

	public static long tanTinh(ServerPlayer p) {
		return cay(p).getLongOr("tt", 0);
	}

	/** Tàn Tinh đã kiếm cả đời (đã tính hệ số bắt kịp), tiêu không làm giảm. */
	public static long tanTinhCaDoi(ServerPlayer p) {
		return cay(p).getLongOr("ttdoi", 0);
	}

	/** Phút chơi thật (không treo máy). */
	public static long phut(ServerPlayer p) {
		return cay(p).getLongOr("phut", 0);
	}

	public static double heSoBatKip(ServerPlayer p) {
		return heSo(BANG.values().stream().map(Dong::ttdoi).toList(), tanTinhCaDoi(p), phut(p));
	}

	/** Mốc là trung bình ba người cao nhất: dưới 50 % được 2; dưới 80 % được 1,5; còn lại 1. So bằng số nguyên cho đúng ở mép. */
	static double heSo(Collection<Long> caBang, long ttdoi, long phut) {
		if (phut < PHUT_BAT_KIP || caBang.size() < 3) return 1;
		BigInteger tong = caBang.stream().sorted((a, b) -> Long.compare(b, a)).limit(3).map(BigInteger::valueOf).reduce(BigInteger.ZERO, BigInteger::add);
		if (tong.signum() <= 0) return 1;
		BigInteger tt = BigInteger.valueOf(ttdoi);
		// tt < 50 % của tong/3 <=> 6tt < tong; tt < 80 % <=> 15tt < 4tong
		if (tt.multiply(BigInteger.valueOf(6)).compareTo(tong) < 0) return 2;
		if (tt.multiply(BigInteger.valueOf(15)).compareTo(tong.multiply(BigInteger.valueOf(4))) < 0) return 1.5;
		return 1;
	}

	/** Cộng Tàn Tinh có hệ số bắt kịp, trả số thực được cộng (trước khi kẹp trần). so âm là lỗi lập trình. */
	public static long congTanTinh(ServerPlayer p, long so, String nguon) {
		if (so < 0) throw new IllegalArgumentException("cong Tan Tinh am: " + so);
		if (so == 0) return 0;
		double he = heSoBatKip(p);
		long them = he == 1 ? so : Math.round(so * he);
		CompoundTag c = cayGhi(p);
		c.putLong("tt", congKep(c.getLongOr("tt", 0), them));
		c.putLong("ttdoi", congKep(c.getLongOr("ttdoi", 0), them));
		// chơi đơn không mở sổ đo: ghi vào sẽ chỉ dồn mãi trong RAM
		if (SoDo.tep != null) SoDo.ghi("tantinh", p.getUUID(), Map.of("so", them, "goc", so, "heso", he, "nguon", nguon));
		return them;
	}

	/** Thiếu thì không trừ, trả false. */
	public static boolean truTanTinh(ServerPlayer p, long so) {
		if (so < 0) throw new IllegalArgumentException("tru Tan Tinh am: " + so);
		long co = tanTinh(p);
		if (co < so) return false;
		if (so > 0) cayGhi(p).putLong("tt", co - so);
		return true;
	}

	/** Một phút: người không treo máy được tính, rồi chốt bảng tóm tắt. */
	static void nhipPhut(MinecraftServer s) {
		List<ServerPlayer> ds = s.getPlayerList().getPlayers();
		for (ServerPlayer p : ds) {
			if (!TreoMay.dangTreo(p)) {
				CompoundTag c = cayGhi(p);
				c.putLong("phut", congKep(c.getLongOr("phut", 0), 1));
			}
			tomTat(p);
		}
		if (!ds.isEmpty()) vietBang();
	}

	// ---- bên trong ----

	// javac thuần không thấy giao diện Fabric cấy vào ServerPlayer nên phải ép kiểu
	static AttachmentTarget gan(ServerPlayer p) {
		return (AttachmentTarget) p;
	}

	/** Đọc không tạo hồ sơ. */
	static CompoundTag cay(ServerPlayer p) {
		CompoundTag c = gan(p).getAttached(LOAI);
		return c != null ? c : new CompoundTag();
	}

	static CompoundTag cayGhi(ServerPlayer p) {
		return gan(p).getAttachedOrCreate(LOAI, () -> {
			CompoundTag c = new CompoundTag();
			c.putInt("v", PHIEN_BAN);
			return c;
		});
	}

	private static void kiemKhoa(String khoa) {
		if (khoa == null || !KHOA.matcher(khoa).matches()) throw new IllegalArgumentException("khoa ho so sai: " + khoa);
	}

	private static CompoundTag muc(ServerPlayer p, String ten, String khoa) {
		kiemKhoa(khoa);
		return cay(p).getCompoundOrEmpty(ten);
	}

	private static CompoundTag mucGhi(ServerPlayer p, String ten, String khoa) {
		kiemKhoa(khoa);
		CompoundTag cha = cayGhi(p);
		return cha.getCompound(ten).orElseGet(() -> {
			CompoundTag con = new CompoundTag();
			cha.put(ten, con);
			return con;
		});
	}

	static long congKep(long a, long b) {
		long r = a + b;
		return ((a ^ r) & (b ^ r)) < 0 ? (a < 0 ? Long.MIN_VALUE : Long.MAX_VALUE) : r;
	}

	// ---- bảng tóm tắt ----

	static Path tepBang() {
		return thuMuc.resolve("tom-tat.json");
	}

	private static void mo(MinecraftServer s) {
		thuMuc = s.getWorldPath(LevelResource.ROOT).resolve("quantri/ho-so");
		BANG.clear();
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tepBang())).getAsJsonObject();
			for (var e : o.entrySet()) {
				JsonObject d = e.getValue().getAsJsonObject();
				BANG.put(UUID.fromString(e.getKey()), new Dong(d.get("ten").getAsString(), d.get("tanTinhCaDoi").getAsLong(), d.get("phut").getAsLong(), d.get("lanCuoiThay").getAsLong()));
			}
		} catch (NoSuchFileException e) {
			// thế giới chưa có bảng
		} catch (IOException | RuntimeException e) {
			// bảng hỏng: cất sang bên để còn xem lại, rồi dựng lại dần từ người vào
			LOG.error("[HoSo] khong doc duoc {}", tepBang(), e);
			BANG.clear();
			try {
				Files.move(tepBang(), thuMuc.resolve("tom-tat.json.hong"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e2) {
				LOG.error("[HoSo] khong cat duoc bang hong", e2);
			}
		}
	}

	private static void tomTat(ServerPlayer p) {
		BANG.put(p.getUUID(), new Dong(p.getGameProfile().name(), tanTinhCaDoi(p), phut(p), System.currentTimeMillis()));
	}

	private static void vietBang() {
		JsonObject o = new JsonObject();
		BANG.forEach((id, d) -> {
			JsonObject m = new JsonObject();
			m.addProperty("ten", d.ten());
			m.addProperty("tanTinhCaDoi", d.ttdoi());
			m.addProperty("phut", d.phut());
			m.addProperty("lanCuoiThay", d.thay());
			o.add(id.toString(), m);
		});
		Dia.viet(tepBang(), new GsonBuilder().setPrettyPrinting().create().toJson(o));
	}

	// ---- xuất, nhập, bản sao ----

	static Path tepXuat(UUID id) {
		return thuMuc.resolve("xuat/" + id + ".json");
	}

	static Path tepBanSao(UUID id) {
		return thuMuc.resolve("ban-sao/" + id + ".json");
	}

	/** Bản sao cất riêng lúc vào với hồ sơ trống, để lần rời sau không ghi đè mất. */
	static Path tepGiu(UUID id) {
		return thuMuc.resolve("ban-sao/giu/" + id + ".json");
	}

	static Path tepDaNhap(UUID id) {
		return thuMuc.resolve("ban-sao/giu/" + id + ".da-nhap.json");
	}

	static Path thuMucGiu() {
		return thuMuc.resolve("ban-sao/giu");
	}

	static Path thuMucTruocNhap() {
		return thuMuc.resolve("ban-sao/truoc-nhap");
	}

	/** Tên chưa dùng dạng <uuid><giữa><mili giây>[-n].json trong một thư mục: tệp cất đi không bao giờ đè nhau. */
	private static Path tepMoi(Path dir, UUID id, String giua) {
		long luc = System.currentTimeMillis();
		Path t = dir.resolve(id + giua + luc + ".json");
		for (int n = 1; Files.exists(t); n++) t = dir.resolve(id + giua + luc + "-" + n + ".json");
		return t;
	}

	/** Cây trong một tệp xuất; null nếu không đọc được. */
	private static CompoundTag docCay(Path tep) {
		try {
			return TagParser.parseCompoundFully(JsonParser.parseString(Files.readString(tep)).getAsJsonObject().get("hoSo").getAsString());
		} catch (Exception e) {
			return null;
		}
	}

	/** a nhiều tiến độ hơn b: so Tàn Tinh cả đời rồi phút chơi (cả hai chỉ tăng). Tệp không đọc được coi là kém nhất. */
	private static boolean hon(Path a, Path b) {
		CompoundTag ca = docCay(a), cb = docCay(b);
		if (ca == null) return false;
		if (cb == null) return true;
		int so = Long.compare(ca.getLongOr("ttdoi", 0), cb.getLongOr("ttdoi", 0));
		return so != 0 ? so > 0 : ca.getLongOr("phut", 0) > cb.getLongOr("phut", 0);
	}

	/**
	 * Người vào với hồ sơ trống mà còn bản sao: cất bản sao sang tệp giữ để lần rời sau không ghi đè.
	 * Tệp giữ luôn là bản nhiều tiến độ nhất; bản kém hơn đổi tên thành <uuid>.cu-<lúc>.json, không xoá bản nào.
	 */
	private static void giuBanSao(ServerPlayer p) {
		UUID id = p.getUUID();
		Path sao = tepBanSao(id), giu = tepGiu(id);
		if (Files.exists(sao)) {
			try {
				Files.createDirectories(giu.getParent());
				if (Files.exists(giu)) {
					boolean thay = hon(sao, giu);
					Files.move(thay ? giu : sao, tepMoi(thuMucGiu(), id, ".cu-"));
					if (thay) Files.move(sao, giu);
				} else Files.move(sao, giu);
			} catch (IOException e) {
				LOG.error("[HoSo] khong cat rieng duoc ban sao {}", sao, e);
			}
		}
		Path con = Files.exists(giu) ? giu : sao;
		if (!Files.exists(con)) return;
		String ten = p.getGameProfile().name();
		LOG.warn("[HoSo] {} vào với hồ sơ trống nhưng có bản sao {}: xem bằng dq15-hoso xem, khôi phục bằng dq15-hoso nhap {} bansao", ten, con, ten);
	}

	/**
	 * Nhập từ tệp giữ nếu có, không thì từ bản sao thường; kết quả như nhap.
	 * Hồ sơ đang có dữ liệu thì từ chối trừ khi ep: nhập đè sẽ hoàn lại thứ đã tiêu và xoá thứ vừa kiếm.
	 */
	private static String nhapBanSao(ServerPlayer p, boolean ep) {
		if (!ep && !ganRong(p)) return "ho so dang co du lieu (Tan Tinh " + tanTinh(p) + ", ca doi " + tanTinhCaDoi(p) + "); them 'de' o cuoi lenh neu van muon ghi de";
		Path giu = tepGiu(p.getUUID());
		if (!Files.exists(giu)) return nhap(p, tepBanSao(p.getUUID()));
		String loi = nhap(p, giu);
		if (loi == null) {
			try {
				Files.move(giu, tepDaNhap(p.getUUID()), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				LOG.error("[HoSo] da nhap nhung khong doi ten duoc {}", giu, e);
			}
		}
		return loi;
	}

	/** Chưa có gì đáng giữ: không Tàn Tinh, không dữ liệu của hệ nào (phút chơi không tính). */
	static boolean ganRong(ServerPlayer p) {
		CompoundTag c = cay(p);
		if (c.getLongOr("tt", 0) != 0 || c.getLongOr("ttdoi", 0) != 0) return false;
		for (String k : List.of("so", "thuc", "chu")) {
			if (!c.getCompoundOrEmpty(k).isEmpty()) return false;
		}
		CompoundTag he = c.getCompoundOrEmpty("he");
		for (String k : he.keySet()) {
			if (!he.getCompoundOrEmpty(k).isEmpty()) return false;
		}
		return true;
	}

	/** Chưa có gì ngoài số phiên bản. */
	static boolean rong(ServerPlayer p) {
		return cay(p).keySet().stream().allMatch("v"::equals);
	}

	/** Hồ sơ rỗng thì để yên bản sao cũ. */
	private static void saoLuu(ServerPlayer p) {
		if (rong(p)) return;
		try {
			xuat(p, tepBanSao(p.getUUID()));
		} catch (IOException e) {
			LOG.error("[HoSo] khong ghi duoc ban sao cua {}", p.getStringUUID(), e);
		}
	}

	/** Ghi ngay (không qua luồng đĩa) để lệnh báo đúng thành hay bại. Cây nằm ở trường "hoSo" dạng SNBT, giữ đúng kiểu. */
	static Path xuat(ServerPlayer p, Path tep) throws IOException {
		JsonObject o = new JsonObject();
		o.addProperty("phienBan", PHIEN_BAN);
		o.addProperty("uuid", p.getStringUUID());
		o.addProperty("ten", p.getGameProfile().name());
		o.addProperty("hoSo", cayGhi(p).toString());
		Files.createDirectories(tep.getParent());
		Path tam = tep.resolveSibling(tep.getFileName() + ".tmp");
		Files.writeString(tam, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o));
		Files.move(tam, tep, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		return tep;
	}

	/** null = đã nhập; khác null = lý do từ chối, hồ sơ giữ nguyên. Kiểm hết rồi mới thay cả cây một lần. */
	static String nhap(ServerPlayer p, Path tep) {
		CompoundTag c;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
			if (o.get("phienBan").getAsInt() != PHIEN_BAN) return "sai phien ban";
			if (!p.getStringUUID().equals(o.get("uuid").getAsString())) return "tep cua nguoi khac";
			c = TagParser.parseCompoundFully(o.get("hoSo").getAsString());
		} catch (NoSuchFileException e) {
			return "khong co tep";
		} catch (Exception e) {
			LOG.warn("[HoSo] tep nhap hong cua {}", p.getStringUUID(), e);
			return "tep hong: " + e.getMessage();
		}
		String loi = soat(c);
		if (loi != null) return loi;
		// hồ sơ sắp bị thay được cất lại trước, để nhập nhầm còn lấy lại được
		if (!rong(p)) {
			try {
				xuat(p, tepMoi(thuMucTruocNhap(), p.getUUID(), "-"));
			} catch (IOException e) {
				LOG.error("[HoSo] khong cat duoc ho so hien tai cua {}", p.getStringUUID(), e);
				return "khong cat duoc ho so hien tai: " + e.getMessage();
			}
		}
		gan(p).setAttached(LOAI, c);
		tomTat(p);
		vietBang();
		return null;
	}

	/** Cây có đúng dạng phiên bản này không; null = đúng. */
	private static String soat(CompoundTag c) {
		if (c.getIntOr("v", -1) != PHIEN_BAN) return "sai phien ban trong cay";
		for (String k : c.keySet()) {
			Tag t = c.get(k);
			boolean ok = switch (k) {
				case "v" -> true;
				case "tt", "ttdoi", "phut" -> t instanceof LongTag l && l.longValue() >= 0;
				case "so" -> dungKieu(t, LongTag.class);
				case "thuc" -> dungKieu(t, DoubleTag.class);
				case "chu" -> dungKieu(t, StringTag.class);
				case "he" -> dungKieu(t, CompoundTag.class);
				default -> false;
			};
			if (!ok) return "truong sai: " + k;
		}
		return null;
	}

	private static boolean dungKieu(Tag t, Class<? extends Tag> kieu) {
		return t instanceof CompoundTag m && m.keySet().stream().allMatch(k -> KHOA.matcher(k).matches() && kieu.isInstance(m.get(k)));
	}

	private static int lenh(CommandContext<CommandSourceStack> c, String viec) {
		String ten = StringArgument.getString(c, "ten");
		CommandSourceStack nguon = c.getSource();
		ServerPlayer p = nguon.getServer().getPlayerList().getPlayerByName(ten);
		if (p == null) {
			// người vắng chỉ còn số liệu trong bảng tóm tắt
			if (viec.equals("xem")) {
				for (Dong d : BANG.values()) {
					if (d.ten().equalsIgnoreCase(ten)) {
						nguon.sendSuccess(() -> Component.literal(d.ten() + " (vang): Tan Tinh ca doi " + d.ttdoi() + ", phut " + d.phut()), false);
						return 1;
					}
				}
			}
			nguon.sendFailure(Component.literal(ten + " khong online"));
			return 0;
		}
		String bao;
		switch (viec) {
			case "xem" -> bao = ten + ": Tan Tinh " + tanTinh(p) + ", ca doi " + tanTinhCaDoi(p) + ", phut " + phut(p) + ", he so " + heSoBatKip(p) + ", " + cay(p);
			case "xuat" -> {
				try {
					bao = "da xuat " + xuat(p, tepXuat(p.getUUID()));
				} catch (IOException e) {
					LOG.error("[HoSo] khong xuat duoc ho so {}", ten, e);
					nguon.sendFailure(Component.literal("khong xuat duoc: " + e.getMessage()));
					return 0;
				}
			}
			default -> {
				String loi = viec.startsWith("bansao") ? nhapBanSao(p, viec.endsWith("-de")) : nhap(p, tepXuat(p.getUUID()));
				if (loi != null) {
					nguon.sendFailure(Component.literal("tu choi nhap: " + loi));
					return 0;
				}
				bao = "da nhap ho so " + ten;
			}
		}
		nguon.sendSuccess(() -> Component.literal(bao), !viec.equals("xem") && !viec.equals("xuat"));
		return 1;
	}
}
