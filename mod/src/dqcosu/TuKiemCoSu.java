package dqcosu;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.DemMs;
import dqchung.Guc;
import dqchung.HoSo;
import dqchung.Man;
import dqchung.ManHinh;
import dqchung.SoVung;
import dqchung.TreoMay;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Trọn vòng Cổ Sử qua đường người chơi (lệnh /cosu, nút của màn, gói bấm thực thể, phím G) với các lớp thật trên di tích giả quanh điểm sinh,
 * chỉ có trên server thử (cần Carpet): lệnh dq15-tukiem-cosu, kết quả ở log, dòng [Thu].
 */
final class TuKiemCoSu {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final String TEN = "CoSuTronA", TEN_B = "CoSuTronB";
	/** Khoá cha đứng trước khoá con. */
	private static final List<String> KHOA = List.of("cosu", "cosu.phap", "khu", "linh", "linh.satthuong", "maiam");
	private static final Set<String> LOAI = Set.of("the", "dong", "thanh", "muc");
	private static final int SO_DI_TICH = 30;
	private static final Comparator<String> ABC = Collator.getInstance(Locale.forLanguageTag("vi"))::compare;
	private static final Pattern MOC = Pattern.compile("^(.+): x (-?\\d+), z (-?\\d+)$");
	private static final Deque<Buoc> VIEC = new ArrayDeque<>();
	private static final List<Buoc> DON = new ArrayList<>();
	private static final List<String> NGHE = new ArrayList<>();
	private static boolean dangDon;
	private static int dem, dat, hong;

	/** i là số tick từ lúc bước bắt đầu; true = xong bước. */
	private interface Buoc {
		boolean chay(int i) throws Exception;
	}

	private interface Viec {
		void chay() throws Exception;
	}

	private TuKiemCoSu() {}

	static void khoiDong() {
		if (!BAT) return;
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			while (!VIEC.isEmpty()) {
				Buoc b = VIEC.peek();
				try {
					if (!b.chay(dem++)) return;
					if (VIEC.peek() == b) VIEC.poll();
				} catch (Throwable e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
					if (dangDon) VIEC.poll();
					else sangDon();
				}
				dem = 0;
			}
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cosu")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null || !VIEC.isEmpty()) return 0;
				dat = 0;
				hong = 0;
				dem = 0;
				dangDon = false;
				DON.clear();
				hen(c.getSource().getServer());
				c.getSource().sendSuccess(() -> Component.literal("da hen, xem log [Thu]"), false);
				return 1;
			})));
	}

	// ---------- Hàng bước ----------
	private static void sangDon() {
		dangDon = true;
		VIEC.clear();
		VIEC.addAll(DON);
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cosu: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	private static Buoc buoc(Viec v) {
		return i -> {
			v.chay();
			return true;
		};
	}

	private static void lam(Viec v) {
		VIEC.add(buoc(v));
	}

	private static void cho(int tick) {
		VIEC.add(i -> i >= tick);
	}

	private static Buoc doi(String ten, int toiDa, BooleanSupplier x) {
		return i -> {
			if (x.getAsBoolean()) return true;
			if (i < toiDa) return false;
			kiem("qua han " + toiDa + " tick: " + ten, false, i);
			if (!dangDon) sangDon();
			return true;
		};
	}

	// ---------- Đường người chơi ----------
	private static void lenhMc(MinecraftServer s, String lenh) {
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), lenh);
	}

	/** Người chơi gõ lệnh. */
	private static void go(ServerPlayer p, String lenh) {
		NGHE.clear();
		CommandSource nghe = new CommandSource() {
			@Override
			public void sendSystemMessage(Component c) {
				NGHE.add(c.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withSource(nghe), lenh);
	}

	/** Bấm một nút của màn gửi gần nhất, đúng đường chữ bấm trong chat (tối đa 5 lần mỗi giây). */
	private static void bam(ServerPlayer p, String man, String nut) {
		go(p, "dq bam " + man + " " + nut);
	}

	/** Hẹn một lần bấm nút rồi chờ qua nhịp chống bấm dồn. */
	private static void nut(Supplier<ServerPlayer> ai, String man, Supplier<String> id) {
		lam(() -> bam(ai.get(), man, id.get()));
		cho(6);
	}

	/** Đúng gói máy người chơi gửi khi bấm chuột phải. */
	private static void chuot(ServerPlayer p, UUID dich) {
		Entity e = p.level().getEntity(dich);
		if (e == null) throw new IllegalStateException("khong thay thuc the de bam");
		p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		p.connection.handleInteract(new ServerboundInteractPacket(e.getId(), InteractionHand.MAIN_HAND, new Vec3(0, 0.5, 0), false));
	}

	private static boolean coNut(ServerPlayer p) throws Exception {
		Method m = Class.forName("dqduan.Viec").getDeclaredMethod("man", ServerPlayer.class);
		m.setAccessible(true);
		for (JsonElement n : JsonParser.parseString(((Man) m.invoke(null, p)).json()).getAsJsonObject().getAsJsonArray("nut")) {
			if (n.getAsJsonObject().get("id").getAsString().equals("cosu")) return true;
		}
		return false;
	}

	/** Thực thể của hố đã dựng thì đứng ngay đó; chưa thì tới mốc cho chunk nạp. */
	private static boolean oHo(ServerPlayer p, SoSu.DiTich d) {
		UUID[] o = VatSu.cua("h:" + d.id);
		if (o == null || o[2] == null || p.level().getEntity(o[2]) == null || d.hoKhai == null) {
			if (Math.hypot(p.getX() - d.mx, p.getZ() - d.mz) > 2) p.teleportTo(d.mx + 0.5, 200, d.mz + 0.5);
			return false;
		}
		p.teleportTo(d.hoKhai.getX() + 1.5, d.hoKhai.getY(), d.hoKhai.getZ() + 0.5);
		return true;
	}

	private static boolean coHom(ServerLevel w, String ma) {
		UUID[] o = VatSu.cua("o:" + ma);
		return o != null && o[2] != null && w.getEntity(o[2]) != null;
	}

	private static int thucTheCo(ServerLevel w) {
		int n = 0;
		for (Entity e : w.getAllEntities()) if (e.entityTags().contains(VatSu.THE)) n++;
		return n;
	}

	// ---------- Đọc màn ----------
	private static List<String> chuMan(String json) {
		List<String> ra = new ArrayList<>();
		for (JsonElement k : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("khoi")) ra.add(k.getAsJsonObject().get("chu").getAsString());
		return ra;
	}

	private static Map<String, int[]> mocIn(String json) {
		Map<String, int[]> ra = new LinkedHashMap<>();
		for (String c : chuMan(json)) {
			Matcher m = MOC.matcher(c);
			if (m.matches()) ra.put(m.group(1), new int[] {Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))});
		}
		return ra;
	}

	private static boolean coSo(String chu, int n) {
		return Pattern.compile("(?<![0-9-])" + n + "(?![0-9])").matcher(chu).find();
	}

	/** Có khối nào in đủ cả x lẫn z của một chỗ chôn không. */
	private static boolean loChoChon(String json) {
		for (String c : chuMan(json)) {
			for (SoSu.Vu v : SoSu.so.vu) if (coSo(c, v.cx) && coSo(c, v.cz)) return true;
		}
		return false;
	}

	private static boolean daXep(List<String> ds) {
		return ds.equals(ds.stream().sorted(ABC).toList());
	}

	/** Nơi có tên và nơi tìm thấy mẩu trên màn một vụ đều xếp theo tên. */
	private static boolean xepTheoTen(String json) {
		List<String> noi = List.copyOf(mocIn(json).keySet());
		List<String> mau = chuMan(json).stream().filter(c -> c.startsWith("Tìm ở ")).map(c -> c.substring(6, c.indexOf(':'))).toList();
		return !noi.isEmpty() && daXep(noi) && daXep(mau);
	}

	/** Các lựa chọn về nơi và người trên màn luận xếp theo tên. */
	private static boolean luaChonXep(SoSu.Vu v, String json) {
		var khoi = JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("khoi");
		List<String> ve = List.copyOf(v.luaChon.keySet());
		int k = 0;
		boolean ok = true;
		for (JsonElement x : khoi) {
			if (!x.getAsJsonObject().has("nut")) continue;
			if (Set.of("di", "den", "noi", "nguoi", "thutu").contains(ve.get(k))) {
				List<String> nhan = new ArrayList<>();
				for (JsonElement n : x.getAsJsonObject().getAsJsonArray("nut")) nhan.add(n.getAsJsonObject().get("chu").getAsString().replace("● ", ""));
				ok &= daXep(nhan);
			}
			k++;
		}
		return ok && k == ve.size();
	}

	/** Soát màn vừa dựng: chỉ bốn loại khối, dưới 30.000 byte, 200 khối, 32 nút, không lộ chỗ chôn. */
	private static void soatMan(String ten) {
		String json = ManCoSu.jsonCuoi;
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		int khoi = o.getAsJsonArray("khoi").size(), nut = o.getAsJsonArray("nut").size();
		boolean loai = o.get("ma").getAsString().equals(ten), ngan = true;
		for (JsonElement k : o.getAsJsonArray("khoi")) {
			loai &= LOAI.contains(k.getAsJsonObject().get("loai").getAsString());
			ngan &= k.getAsJsonObject().get("chu").getAsString().length() < 2000;
			if (k.getAsJsonObject().has("nut")) nut += k.getAsJsonObject().getAsJsonArray("nut").size();
		}
		int dai = json.getBytes(StandardCharsets.UTF_8).length;
		kiem("man " + ten + " day: bon loai khoi, duoi 30000 byte, 200 khoi, 32 nut, khong lo cho chon", loai && ngan && dai < 30_000 && khoi < 200 && nut < 32 && !loChoChon(json),
			dai + " byte, " + khoi + " khoi, " + nut + " nut");
	}

	/** Chỗ trống mà Lời Để Lại phải có để tính được chỗ chôn (công thức 1.5), theo kiểu. */
	private static final Map<String, List<String>> CAN = Map.of("doichieu", List.of("A", "buoc", "huong"), "thutu", List.of("cuoi", "dautien", "buoc"),
		"duongdi", List.of("di", "den", "a", "b"), "loichung", List.of("noithat", "noisai"));
	private static final Pattern CHO_TRONG = Pattern.compile("\\{([A-Za-z0-9_]+)\\}");
	/** Bảng ngược của chữ số mà VietSu ráp vào {a}, {b}. */
	private static final List<String> CHU_SO = List.of("một", "hai", "ba", "bốn", "năm");
	private static final List<String> HUONG = List.of("bắc", "đông bắc", "đông", "đông nam", "nam", "tây nam", "tây", "tây bắc");

	private static boolean duChoTrong(KichBan.Bo b) {
		List<String> co = CHO_TRONG.matcher(b.loi()).results().map(m -> m.group(1)).toList();
		return co.containsAll(CAN.get(b.kieu()));
	}

	/** Một trong các chữ cho trước, chữ dài thử trước. */
	private static String mot(java.util.Collection<String> ds) {
		return ds.stream().sorted(Comparator.comparingInt(String::length).reversed()).map(Pattern::quote).collect(java.util.stream.Collectors.joining("|"));
	}

	/**
	 * Khớp khuôn Lời Để Lại của kịch bản với câu đã ráp trên màn: chỗ trống -> giá trị người chơi đọc được. null = câu không khớp khuôn.
	 */
	private static Map<String, String> tach(String khuon, String cau, Set<String> noi) {
		StringBuilder re = new StringBuilder();
		List<String> ten = new ArrayList<>();
		Matcher m = CHO_TRONG.matcher(khuon);
		int tu = 0;
		while (m.find()) {
			re.append(Pattern.quote(khuon.substring(tu, m.start())));
			String k = m.group(1);
			String nhom = switch (k) {
				case "A", "B", "C", "D", "E", "cuoi", "dautien", "di", "den", "noithat", "noisai" -> mot(noi);
				case "buoc" -> "\\d+";
				case "huong" -> mot(HUONG);
				case "a", "b" -> mot(CHU_SO) + "|\\d+";
				default -> ".+?";
			};
			re.append('(').append(nhom).append(')');
			ten.add(k);
			tu = m.end();
		}
		re.append(Pattern.quote(khuon.substring(tu)));
		Matcher khop = Pattern.compile(re.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL).matcher(cau);
		if (!khop.matches()) return null;
		Map<String, String> ra = new LinkedHashMap<>();
		for (int i = 0; i < ten.size(); i++) ra.put(ten.get(i), khop.group(i + 1));
		return ra;
	}

	private static int[] mocCua(Map<String, int[]> moc, String ten) {
		return moc.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(ten)).map(Map.Entry::getValue).findFirst().orElse(null);
	}

	private static int so(String chu) {
		int i = CHU_SO.indexOf(chu.toLowerCase(Locale.forLanguageTag("vi")));
		return i >= 0 ? i + 1 : Integer.parseInt(chu);
	}

	/** Chỗ chôn tính từ giá trị đọc trong câu và mốc in trên màn; null = khuôn thiếu chỗ trống hay câu ráp không khớp. */
	private static int[] tinhCho(KichBan.Bo b, String loi, Map<String, int[]> moc) {
		if (!duChoTrong(b)) return null;
		Map<String, String> g = tach(b.loi(), loi, moc.keySet());
		if (g == null) return null;
		switch (b.kieu()) {
			case "doichieu" -> {
				int[] a = mocCua(moc, g.get("A"));
				double goc = HUONG.indexOf(g.get("huong").toLowerCase(Locale.forLanguageTag("vi"))) * Math.PI / 4, dai = so(g.get("buoc"));
				return new int[] {(int) Math.round(a[0] + Math.sin(goc) * dai), (int) Math.round(a[1] - Math.cos(goc) * dai)};
			}
			case "thutu" -> {
				int[] a = mocCua(moc, g.get("cuoi")), c = mocCua(moc, g.get("dautien"));
				return doan(a, c, so(g.get("buoc")) / Math.hypot(c[0] - a[0], c[1] - a[1]));
			}
			case "duongdi" -> {
				int x = so(g.get("a")), y = so(g.get("b"));
				return doan(mocCua(moc, g.get("di")), mocCua(moc, g.get("den")), (double) x / (x + y));
			}
			case "loichung" -> {
				return doan(mocCua(moc, g.get("noithat")), mocCua(moc, g.get("noisai")), 0.5);
			}
			default -> {
				return null;
			}
		}
	}

	private static int[] doan(int[] a, int[] b, double phan) {
		return new int[] {(int) Math.round(a[0] + (b[0] - a[0]) * phan), (int) Math.round(a[1] + (b[1] - a[1]) * phan)};
	}

	// ---------- Phản chiếu, đo ----------
	private static Field truong(Class<?> lop, String ten) throws Exception {
		Field f = lop.getDeclaredField(ten);
		f.setAccessible(true);
		return f;
	}

	private static CompoundTag cay(ServerPlayer p, String ham) throws Exception {
		Method m = HoSo.class.getDeclaredMethod(ham, ServerPlayer.class);
		m.setAccessible(true);
		return (CompoundTag) m.invoke(null, p);
	}

	private static List<String> khoaCosu(ServerPlayer p) throws Exception {
		return cay(p, "cay").getCompoundOrEmpty("so").keySet().stream().filter(k -> k.startsWith("cosu")).toList();
	}

	private static long nano() throws Exception {
		truong(DemMs.class, "phutTruoc").setLong(null, Util.getMillis());
		Object d = ((Map<?, ?>) truong(DemMs.class, "HE").get(null)).get("cosu");
		return d == null ? 0 : truong(d.getClass(), "cong").getLong(d);
	}

	/** Trung bình máu và hấp thụ mất qua 40 đòn, hồi đầy trước mỗi đòn. */
	private static double don(ServerLevel w, LivingEntity nan, DamageSource s) {
		double tong = 0;
		for (int i = 0; i < 40; i++) {
			nan.setHealth(nan.getMaxHealth());
			nan.setAbsorptionAmount(nan.getMaxAbsorption());
			nan.damageCooldownTime = 0;
			double truoc = nan.getHealth() + nan.getAbsorptionAmount();
			nan.hurtServer(w, s, 8);
			tong += truoc - nan.getHealth() - nan.getAbsorptionAmount();
		}
		nan.setHealth(nan.getMaxHealth());
		return tong / 40;
	}

	/** Mọi thứ người chơi có thể làm đổi, để so trước sau. */
	private static String chup(ServerPlayer p) {
		return SoSu.ghi(SoSu.so) + "|" + ManCoSu.NHAP + "|" + HoSo.tanTinh(p) + "|" + Hom.LAN;
	}

	private static String tienDo() {
		StringBuilder t = new StringBuilder();
		for (SoSu.Vu v : SoSu.so.vu) t.append(v.ma).append(v.tt).append(v.tim).append(v.cong).append(v.hom).append(';');
		return t.toString();
	}

	/** Di tích giả thứ i: lưới quanh điểm sinh, lệch nhẹ để hướng và quãng không trùng nhau. */
	private static QuetDiTich.Thay gia(BlockPos sinh, int gx, int gz) {
		List<String> ho = CauHinh.ho;
		int i = gx * 6 + gz;
		String h = ho.get(i % ho.size());
		List<String> ct = QuetDiTich.BANG.entrySet().stream().filter(e -> e.getValue().ho().equals(h) && e.getValue().cap() >= 1 && e.getValue().cap() <= CauHinh.capToiDa
			&& !e.getKey().contains("ocean") && !CauHinh.loaiTru.contains(e.getKey())).map(Map.Entry::getKey).sorted().toList();
		if (ct.isEmpty()) throw new IllegalStateException("khong co cong trinh ho " + h);
		int x = sinh.getX() + (gx * 2 - 5) * 130 + (i * 37) % 41 - 20, z = sinh.getZ() + (gz * 2 - 5) * 130 + (i * 53) % 43 - 21;
		return new QuetDiTich.Thay(ct.get(0), x >> 4, z >> 4, new int[] {x - 4, 64, z - 4, x + 4, 70, z + 4});
	}

	private static void themDiTich(List<QuetDiTich.Thay> ds, int tu, int toi) {
		for (QuetDiTich.Thay t : ds.subList(tu, toi)) QuetDiTich.them(t.cx(), t.cz(), List.of(t));
	}

	/** Ở di tích này còn lớp của vụ đứng trước (thu, mã) nên nhát quét tới chưa phải lớp của vụ x. */
	private static boolean conLopTruoc(SoSu.Vu x, SoSu.DiTich d) {
		Comparator<SoSu.Vu> thu = Comparator.<SoSu.Vu>comparingInt(y -> KichBan.bo(y.ma).thu()).thenComparing(y -> y.ma);
		return SoSu.vuCua(d).stream().anyMatch(y -> thu.compare(y, x) < 0 && SoSu.mauO(y, d).stream().anyMatch(m -> !y.tim.containsKey(m)));
	}

	/** Người chưa quét lớp nào nộp lời luận đúng: bị từ chối, không để lại gì. Đáp án lấy từ sổ vì ở đây chỉ cần một lời chắc chắn đúng. */
	private static void nguoiNgoaiNop(ServerPlayer q, SoSu.Vu x) throws Exception {
		String cau = "Phải tự tay quét ít nhất một lớp của vụ này mới được luận.";
		String truoc = SoSu.ghi(SoSu.so);
		long tt = HoSo.tanTinh(q);
		go(q, "cosu");
		bam(q, "cosu", "xem:" + x.ma);
		bam(q, "cosuvu", "luan:" + x.ma);
		String json = ManCoSu.jsonCuoi;
		boolean khoa = false;
		for (JsonElement n : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("nut")) {
			JsonObject o = n.getAsJsonObject();
			if (o.get("id").getAsString().equals("nop:" + x.ma)) khoa = o.has("tat") && o.get("tat").getAsBoolean();
		}
		kiem("nguoi chua quet: nut Nop khoa kem dong bao", khoa && chuMan(json).contains(cau), x.ma);
		ManCoSu.NHAP.computeIfAbsent(q.getUUID(), k -> new java.util.HashMap<>()).put(x.ma, new LinkedHashMap<>(x.that));
		ManCoSu.loiCuoi = "";
		ManCoSu.bam(q, "cosuluan", "nopx:" + x.ma);
		kiem("nguoi chua quet nop loi dung: bi tu choi, vu khong luan, khong khoa, khong ghi gi", ManCoSu.loiCuoi.equals(cau) && Luan.nop(q, x, x.that) == null
			&& SoSu.ghi(SoSu.so).equals(truoc) && x.tt == SoSu.TrangThai.MO, x.tt + " " + x.sai + " " + ManCoSu.loiCuoi);
		kiem("nguoi chua quet: ho so khong co khoa cosu, khong co Tan Tinh", khoaCosu(q).isEmpty() && HoSo.tanTinh(q) == tt, khoaCosu(q) + " " + HoSo.tanTinh(q));
		ManCoSu.NHAP.remove(q.getUUID());
	}

	// ---------- Kịch bản chạy ----------
	private static void hen(MinecraftServer s) {
		ServerLevel w = s.overworld();
		BlockPos sinh = w.getRespawnData().pos();
		Supplier<ServerPlayer> a = () -> s.getPlayerList().getPlayerByName(TEN);
		Supplier<ServerPlayer> b = () -> s.getPlayerList().getPlayerByName(TEN_B);
		boolean[] cu = new boolean[KHOA.size()];
		boolean[] daLuu = new boolean[1], daTrao = new boolean[1], coTep = new boolean[2];
		Object[] giu = new Object[5];
		QuetDiTich.Kho khoThat = QuetDiTich.kho;
		BlockPos sinhThat = QuetDiTich.sinh;
		var loaCu = DqCoSu.loa;
		var loNhaCu = SoVung.loNha;
		var vungCu = SoVung.cacVung;
		var mayCu = SoVung.hopMay;
		var congTrinhCu = SoVung.hopCongTrinh;
		Path[] tam = new Path[1];
		Path goc = s.getWorldPath(LevelResource.ROOT).resolve("quantri");
		List<UUID> ids = new ArrayList<>();
		List<QuetDiTich.Thay> noi = new ArrayList<>();
		int[] giuOn = new int[2];
		long[] nano = new long[1];
		List<String> kieu = KichBan.tatCa().stream().map(KichBan.Bo::kieu).distinct().toList();
		SoSu.Vu[] muc = new SoSu.Vu[kieu.size()];
		int solo = CauHinh.ttLuan[0] + CauHinh.ttHom[0], doiNguoi = CauHinh.ttLuan[1] + CauHinh.ttHom[1];

		DON.add(buoc(() -> {
			if (!daLuu[0]) return;
			CongTac.dat("cosu", false);
		}));
		DON.add(i -> i >= 3);
		DON.add(buoc(() -> {
			VatSu.goHet();
			SoVung.khai("thu-cosu", List.of());
			DqCoSu.loa = loaCu;
			SoVung.loNha = loNhaCu;
			SoVung.cacVung = vungCu;
			SoVung.hopMay = mayCu;
			SoVung.hopCongTrinh = congTrinhCu;
			HoKhai.quenLuot();
			Hom.LAN.clear();
			if (daTrao[0]) {
				SoSu.tep = (Path) giu[0];
				SoSu.tepDiTich = (Path) giu[1];
				SoSu.so = (SoSu.So) giu[2];
				SoSu.daGhi = (String) giu[3];
				SoSu.daGhiDiTich = (String) giu[4];
				QuetDiTich.kho = khoThat;
				QuetDiTich.sinh = sinhThat;
			}
			CauHinh.doc(DqCoSu.tepCauHinh());
			if (daLuu[0]) {
				for (String k : List.of("cosu", "khu", "linh", "maiam")) CongTac.dat(k, true); // khoá con chỉ ghi đúng nghĩa khi khoá cha bật
				for (int i = KHOA.size() - 1; i >= 0; i--) CongTac.dat(KHOA.get(i), cu[i]);
			}
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				if (p == null) continue;
				if (!ids.contains(p.getUUID())) ids.add(p.getUUID());
				Guc.ep(p, false);
				CoPhap.go(p);
				TreoMay.ep(p.getUUID(), null);
				ManCoSu.XEM.remove(p.getUUID());
				ManCoSu.NHAP.remove(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getAbilities().invulnerable = false;
				p.setNoGravity(false);
				p.getInventory().clearContent();
				p.teleportTo(sinh.getX() + 0.5, sinh.getY() + 1, sinh.getZ() + 0.5);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				lenhMc(s, "player " + p.getGameProfile().name() + " kill");
			}
		}));
		DON.add(doi("nguoi gia ra", 200, () -> a.get() == null && b.get() == null));
		DON.add(buoc(() -> {
			for (UUID u : ids) {
				((Map<?, ?>) truong(HoSo.class, "BANG").get(null)).remove(u);
				Files.deleteIfExists(goc.resolve("ho-so/xuat/" + u + ".json"));
				Files.deleteIfExists(goc.resolve("ho-so/ban-sao/" + u + ".json"));
			}
			if (tam[0] != null) {
				try (var ds = Files.newDirectoryStream(tam[0])) {
					for (Path f : ds) Files.delete(f);
				}
				Files.delete(tam[0]);
			}
			if (daLuu[0]) {
				boolean[] sau = new boolean[cu.length];
				for (int i = 0; i < cu.length; i++) sau[i] = CongTac.bat(KHOA.get(i));
				kiem("cong tac ve dung nhu truoc bai", Arrays.equals(cu, sau), Arrays.toString(cu) + " " + Arrays.toString(sau));
			}
			LOG.info("[Thu] TONG: {} dat, {} hong", dat, hong);
		}));

		// ---------- Chuẩn bị, hệ tắt ----------
		lam(() -> {
			for (int i = 0; i < KHOA.size(); i++) cu[i] = CongTac.bat(KHOA.get(i));
			daLuu[0] = true;
			CongTac.dat("cosu", false);
			List<String> thieu = KichBan.tatCa().stream().filter(x -> !duChoTrong(x)).map(KichBan.Bo::ma).toList();
			kiem("noi dung: Loi De Lai cua moi kich ban du cho trong de tinh cho chon", thieu.isEmpty(), thieu);
		});
		cho(3);
		lam(() -> {
			tam[0] = Files.createTempDirectory("dq-cosu-tron");
			giu[0] = SoSu.tep;
			giu[1] = SoSu.tepDiTich;
			giu[2] = SoSu.so;
			giu[3] = SoSu.daGhi;
			giu[4] = SoSu.daGhiDiTich;
			daTrao[0] = true;
			SoSu.tep = null;
			SoSu.tepDiTich = null;
			SoSu.so = new SoSu.So();
			SoSu.daGhi = "";
			SoSu.daGhiDiTich = "";
			coTep[0] = Files.exists(goc.resolve("cosu.json"));
			coTep[1] = Files.exists(goc.resolve("cosu-ditich.json"));
			CauHinh.doc(Path.of("khong-co-tep-nay"));
			SoVung.loNha = List::of;
			SoVung.cacVung = c -> List.of();
			SoVung.hopMay = c -> List.of();
			SoVung.hopCongTrinh = c -> List.of();
			DqCoSu.loa = c -> {};
			HoKhai.quenLuot();
			Hom.LAN.clear();
			for (String ten : List.of(TEN, TEN_B)) {
				lenhMc(s, "player " + ten + " spawn at " + (sinh.getX() + 0.5) + " 200 " + (sinh.getZ() + 0.5) + " facing 0 0 in minecraft:overworld in survival");
			}
		});
		VIEC.add(doi("nguoi gia vao", 400, () -> a.get() != null && b.get() != null));
		lam(() -> {
			for (ServerPlayer p : new ServerPlayer[] {a.get(), b.get()}) {
				ids.add(p.getUUID());
				p.setGameMode(GameType.SURVIVAL);
				p.getAbilities().invulnerable = true;
				p.setNoGravity(true);
				p.teleportTo(sinh.getX() + 0.5, 200, sinh.getZ() + 0.5);
				((AttachmentTarget) p).removeAttached((AttachmentType<?>) truong(HoSo.class, "LOAI").get(null));
				cay(p, "cayGhi").putLong("phut", 60);
				TreoMay.ep(p.getUUID(), false);
				p.getInventory().clearContent();
			}
		});
		cho(40);
		lam(() -> {
			ServerPlayer p = a.get();
			int truoc = ManCoSu.lanMan;
			go(p, "cosu");
			boolean cosu = ManCoSu.lanMan == truoc && NGHE.contains("Không có lệnh này.");
			go(p, "cosu dao");
			kiem("tat: /cosu tra 'Khong co lenh nay.'", cosu && NGHE.contains("Không có lệnh này."), NGHE);
			kiem("tat: phim G khong co nut, 0 thuc the", !coNut(p) && VatSu.soBo() == 0, VatSu.soBo());
			kiem("tat: khong mo so, khong tao tep cosu*.json", SoSu.tep == null && Files.exists(goc.resolve("cosu.json")) == coTep[0]
				&& Files.exists(goc.resolve("cosu-ditich.json")) == coTep[1], SoSu.tep);
			kiem("tat: ho so nguoi gia khong co khoa cosu", khoaCosu(p).isEmpty() && khoaCosu(b.get()).isEmpty(), khoaCosu(p));
		});

		// ---------- Viết sử ----------
		lam(() -> {
			SoSu.tep = tam[0].resolve("cosu.json");
			SoSu.tepDiTich = tam[0].resolve("cosu-ditich.json");
			SoSu.so = new SoSu.So();
			QuetDiTich.kho = new QuetDiTich.Kho();
			QuetDiTich.kho.xong = true;
			QuetDiTich.sinh = sinh;
			for (int gx = 0; gx < 6; gx++) for (int gz = 0; gz < 6; gz++) noi.add(gia(sinh, gx, gz));
			noi.sort(Comparator.comparingDouble(t -> Math.hypot((t.hop()[0] + 4) - sinh.getX(), (t.hop()[2] + 4) - sinh.getZ())));
			// mọi chunk quanh lưới coi như đã đủ, để chỗ chôn nằm đâu trong lưới cũng được
			for (int x = (sinh.getX() - 1000) >> 4; x <= (sinh.getX() + 1000) >> 4; x++) {
				for (int z = (sinh.getZ() - 1000) >> 4; z <= (sinh.getZ() + 1000) >> 4; z++) QuetDiTich.them(x, z, List.of());
			}
			CongTac.dat("cosu", true);
			CongTac.dat("cosu.phap", true);
		});
		cho(5);
		lam(() -> {
			ServerPlayer p = a.get();
			QuetDiTich.kho.ds.clear();
			themDiTich(noi, 0, 5);
			go(p, "cosu");
			kiem("5 di tich: man ghi 5/6, khong vu nao, khong nut phim G", ManCoSu.jsonCuoi.contains("Mới thấy 5/6 phế tích") && !ManCoSu.jsonCuoi.contains("xem:")
				&& SoSu.so.vu.isEmpty() && !coNut(p), ManCoSu.jsonCuoi);
			themDiTich(noi, 5, 6);
			lenhMc(s, "dq15-cosu viet");
		});
		VIEC.add(doi("viet voi 6 di tich", 600, () -> !SoSu.so.vu.isEmpty()));
		cho(100);
		lam(() -> {
			kiem("them di tich thu sau: su duoc viet", !SoSu.so.vu.isEmpty(), SoSu.so.vu.size());
			themDiTich(noi, 6, SO_DI_TICH);
			lenhMc(s, "dq15-cosu viet");
			giuOn[0] = -1;
		});
		VIEC.add(i -> {
			if (SoSu.so.vu.size() != giuOn[0]) {
				giuOn[0] = SoSu.so.vu.size();
				giuOn[1] = i;
			}
			boolean du = SoSu.so.vu.stream().map(v -> v.kieu).distinct().count() == kieu.size();
			if (du && i - giuOn[1] >= 100) return true;
			if (i < 2000) return false;
			kiem("30 di tich: moi kieu co it nhat mot vu", false, SoSu.so.vu.stream().map(v -> v.ma).toList());
			sangDon();
			return true;
		});
		lam(() -> {
			for (int i = 0; i < kieu.size(); i++) {
				String k = kieu.get(i);
				muc[i] = SoSu.so.vu.stream().filter(v -> v.kieu.equals(k)).min(Comparator.comparingInt(v -> KichBan.bo(v.ma).thu())).orElseThrow();
			}
			ServerPlayer p = a.get();
			go(p, "cosu");
			kiem("su da viet: Nien Bieu 0 vu khep, vu chua ai biet", ManCoSu.jsonCuoi.contains("Đã khép 0/") && ManCoSu.jsonCuoi.contains("Vụ chưa ai biết")
				&& !ManCoSu.jsonCuoi.contains("xem:"), SoSu.so.vu.size());
			SoSu.DiTich d = SoSu.so.di.get(muc[0].noi.get(KichBan.bo(muc[0].ma).mau().get(0).o()));
			double x = d.hoKhai != null ? d.hoKhai.getX() + 0.5 : d.mx + 0.5, z = d.hoKhai != null ? d.hoKhai.getZ() + 0.5 : d.mz + 0.5;
			p.teleportTo(x + 65, 200, z);
			boolean xa = coNut(p);
			p.teleportTo(x + 64, 200, z);
			boolean gan = coNut(p);
			kiem("phim G: cach ho 64 khoi co nut, 65 khong", gan && !xa, gan + " " + xa);
		});

		// ---------- Trọn vòng mỗi kiểu ----------
		for (int n = 0; n < kieu.size(); n++) {
			int so = n;
			Supplier<SoSu.Vu> v = () -> muc[so];
			Supplier<ServerPlayer> luan = so == 1 ? b : a;
			String ten = kieu.get(so);
			boolean[] daSoat = new boolean[1];
			int[] moc = {-100, 0, -1};
			Map<String, String> dap = new LinkedHashMap<>();
			int[] diem = new int[2];
			long[] truoc = new long[3];
			boolean[] toiB = new boolean[1];

			// đào đủ mẩu bằng gói bấm thật
			VIEC.add(i -> {
				ServerPlayer p = toiB[0] ? b.get() : a.get();
				SoSu.Vu x = v.get();
				KichBan.Bo bo = KichBan.bo(x.ma);
				List<KichBan.Mau> thieu = bo.mau().stream().filter(m -> !x.tim.containsKey(m.ma())).toList();
				if (x.tim.size() != moc[2]) {
					moc[2] = x.tim.size();
					moc[1] = i;
					LOG.info("[Thu] cosu {}: co {}/{} mau", ten, x.tim.size(), bo.mau().size());
				}
				if (thieu.isEmpty()) {
					kiem(ten + ": dao du mau bang goi bam that, co cong", x.cong.contains(p.getUUID()) && x.cong.contains(a.get().getUUID()), x.tim.size());
					return true;
				}
				if (so == 0 && !daSoat[0] && !x.tim.isEmpty()) {
					daSoat[0] = true;
					go(p, "cosu");
					bam(p, "cosu", "xem:" + x.ma);
					String json = ManCoSu.jsonCuoi;
					List<String> chu = chuMan(json);
					boolean kin = thieu.stream().noneMatch(m -> chu.stream().anyMatch(c -> c.contains(KichBan.rap(m.chu(), x, m.ma()))));
					kiem("ho so chua du mau: khong lo mau chua dao, khong loi luan, khong loi de lai, khong cho chon", kin && !json.contains("Lời Để Lại")
						&& !json.contains("Lời luận") && !loChoChon(json) && xepTheoTen(json), chu.size());
					p.teleportTo(sinh.getX() + 0.5, 200, sinh.getZ() + 0.5);
					b.get().teleportTo(sinh.getX() + 0.5, 200, sinh.getZ() + 0.5);
					kiem("phim G: co cong o vu dang mo thi co nut o bat cu dau, nguoi khong cong thi khong", coNut(p) && !coNut(b.get()), "");
				}
				if (i - moc[1] > 1200) {
					kiem(ten + ": qua lau khong dao them duoc mau", false, x.tim.size() + "/" + bo.mau().size());
					sangDon();
					return true;
				}
				SoSu.DiTich d = SoSu.so.di.get(x.noi.get(thieu.get(0).o()));
				// còn đúng một lớp của vụ này (không còn lớp vụ khác nằm trên): người thứ hai thử nộp khi chưa quét, rồi tự quét lớp ấy
				if (so == 1 && !toiB[0] && thieu.size() == 1 && !conLopTruoc(x, d)) {
					nguoiNgoaiNop(b.get(), x);
					toiB[0] = true;
					return false;
				}
				if (!oHo(p, d) || i - moc[0] < 12) return false;
				moc[0] = i;
				if (!p.getMainHandItem().is(Items.BRUSH) || p.getMainHandItem().getDamageValue() > 40) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
				chuot(p, VatSu.cua("h:" + d.id)[2]);
				return false;
			});
			cho(6);

			// mở hồ sơ, chọn đáp án từ bộ giải trên các mẩu đã đào
			lam(() -> {
				truoc[0] = HoSo.tanTinh(a.get());
				truoc[1] = HoSo.tanTinh(b.get());
				go(luan.get(), "cosu");
			});
			nut(luan, "cosu", () -> "xem:" + v.get().ma);
			lam(() -> {
				SoSu.Vu x = v.get();
				String json = ManCoSu.jsonCuoi;
				List<String> chu = chuMan(json);
				boolean du = KichBan.bo(x.ma).mau().stream().allMatch(m -> chu.stream().anyMatch(c -> c.endsWith(KichBan.rap(m.chu(), x, m.ma()))));
				kiem(ten + ": ho so in du mau, moc cac noi xep theo ten, chua lo loi de lai va cho chon", du && xepTheoTen(json) && !json.contains("Lời Để Lại")
					&& !loChoChon(json), mocIn(json).keySet());
				List<Map<String, String>> ng = GiaiSu.nghiem(x, SoSu.so.di, x.tim.keySet());
				kiem(ten + ": mau da dao cho dung mot dap an", ng.size() == 1, ng.size());
				dap.putAll(ng.getFirst());
			});
			nut(luan, "cosuvu", () -> "luan:" + v.get().ma);
			lam(() -> {
				String json = ManCoSu.jsonCuoi;
				ManHinh.mo(luan.get(), "cosuluan");
				kiem(ten + ": lua chon noi va nguoi xep theo ten, on dinh giua hai lan mo", luaChonXep(v.get(), json) && json.equals(ManCoSu.jsonCuoi), "");
			});
			for (int k = 0; k < 3; k++) {
				int ve = k;
				nut(luan, "cosuluan", () -> {
					SoSu.Vu x = v.get();
					String khoa = List.copyOf(x.luaChon.keySet()).get(ve);
					return "chon:" + x.ma + ":" + ve + ":" + x.luaChon.get(khoa).indexOf(dap.get(khoa));
				});
			}

			// ---------- Sáng tạo, khán giả, gục ----------
			if (so == 0) {
				lam(() -> {
					ServerPlayer p = a.get();
					SoSu.Vu x = v.get();
					p.getAbilities().invulnerable = false;
					String khoa = x.luaChon.keySet().iterator().next();
					int sai = (x.luaChon.get(khoa).indexOf(dap.get(khoa)) + 1) % x.luaChon.get(khoa).size();
					for (String che : List.of("sang tao", "khan gia", "guc")) {
						p.setGameMode(GameType.SURVIVAL);
						ManHinh.mo(p, "cosuluan");
						p.getAbilities().invulnerable = false;
						if (che.equals("sang tao")) p.setGameMode(GameType.CREATIVE);
						else if (che.equals("khan gia")) p.setGameMode(GameType.SPECTATOR);
						else if (!Guc.ep(p, true)) kiem("cho nguoi gia guc", false, "");
						String cuoi = chup(p);
						for (String id : List.of("chon:" + x.ma + ":0:" + sai, "nop:" + x.ma, "nopx:" + x.ma, "dao", "luat:thoda:tamvoi")) ManCoSu.bam(p, "cosuluan", id);
						bam(p, "cosuluan", "nop:" + x.ma);
						go(p, "cosu dao");
						kiem(che + " bam moi nut: khong doi gi", chup(p).equals(cuoi), ManCoSu.loiCuoi);
						Guc.ep(p, false);
					}
					p.setGameMode(GameType.SURVIVAL);
					p.setHealth(p.getMaxHealth());
					p.getAbilities().invulnerable = true;
					ManHinh.mo(p, "cosuluan");
				});
				cho(25);
			}

			nut(luan, "cosuluan", () -> "nop:" + v.get().ma);
			lam(() -> kiem(ten + ": nop bam mot lan thi chua nop", v.get().tt == SoSu.TrangThai.MO && v.get().sai == 0 && ManCoSu.jsonCuoi.contains("nopx:" + v.get().ma),
				v.get().tt));
			nut(luan, "cosuluan", () -> "nopx:" + v.get().ma);
			lam(() -> {
				SoSu.Vu x = v.get();
				kiem(ten + ": nop dung bang nut", x.tt == SoSu.TrangThai.LUAN, x.tt + " " + ManCoSu.loiCuoi);
				if (so == 1) {
					ServerPlayer q = b.get();
					long them = HoSo.tanTinh(q) - truoc[1];
					long lop = x.tim.values().stream().filter(u -> u.contains(q.getUUID())).count();
					kiem("nguoi thu hai quet mot lop roi nop dung: co cong luan, muc hai nguoi", lop == 1 && x.congLuan.size() == 2 && x.congLuan.contains(q.getUUID())
						&& them == CauHinh.ttLuan[1], lop + " lop, " + x.congLuan.size() + " nguoi, " + them);
				}
				go(a.get(), "cosu");
			});

			// đọc Lời Để Lại và tính chỗ chôn từ câu chữ
			nut(a, "cosu", () -> "xem:" + v.get().ma);
			lam(() -> {
				SoSu.Vu x = v.get();
				String json = ManCoSu.jsonCuoi;
				String loi = chuMan(json).stream().filter(c -> c.startsWith("Lời Để Lại: ")).map(c -> c.substring("Lời Để Lại: ".length())).findFirst().orElse("");
				int[] c = tinhCho(KichBan.bo(x.ma), loi, mocIn(json));
				kiem(ten + ": tu cau chu va moc tren man tinh duoc cho chon", c != null, x.ma + ": " + loi);
				if (c == null) {
					sangDon();
					return;
				}
				diem[0] = c[0];
				diem[1] = c[1];
				a.get().teleportTo(c[0] + 0.5, 200, c[1] + 0.5);
			});
			VIEC.add(doi("chunk cho chon nap", 600, () -> {
				BlockPos q = new BlockPos(diem[0], 200, diem[1]);
				return w.areEntitiesLoaded(ChunkPos.pack(q)) && w.isPositionEntityTicking(q);
			}));
			lam(() -> {
				Hom.LAN.clear();
				go(a.get(), "cosu");
			});
			nut(a, "cosu", () -> "dao");
			lam(() -> kiem(ten + ": dao thu tai cho tinh duoc thi hom hien", v.get().hom != null, diem[0] + " " + diem[1] + " " + ManCoSu.loiCuoi));
			VIEC.add(doi("hom duoc dung", 200, () -> coHom(w, v.get().ma)));

			// ---------- Tắt giữa lúc đang quét hố và đang có hòm ----------
			if (so == 0 && kieu.size() > 1) {
				String[] tien = new String[1];
				Supplier<SoSu.DiTich> ho = () -> SoSu.so.di.values().stream().filter(d -> HoKhai.lopCon(d) > 0)
					.min(Comparator.comparingDouble((SoSu.DiTich d) -> -Math.hypot(d.mx - diem[0], d.mz - diem[1])).thenComparing(d -> d.id)).orElseThrow();
				SoSu.DiTich[] chon = new SoSu.DiTich[1];
				lam(() -> {
					chon[0] = ho.get();
					b.get().teleportTo(diem[0] + 0.5, 200, diem[1] + 0.5);
				});
				VIEC.add(doi("ho thu hai duoc dung", 600, () -> oHo(a.get(), chon[0])));
				lam(() -> {
					a.get().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
					chuot(a.get(), VatSu.cua("h:" + chon[0].id)[2]);
					tien[0] = tienDo();
					kiem("dang quet do va dang co hom", HoKhai.luotDo(chon[0]) == 1 && coHom(w, v.get().ma), HoKhai.luotDo(chon[0]));
					CongTac.dat("cosu", false);
				});
				cho(40);
				lam(() -> {
					kiem("tat: sach thuc the trong 2 giay", VatSu.soBo() == 0 && thucTheCo(w) == 0, VatSu.soBo() + " " + thucTheCo(w));
					CongTac.dat("cosu", true);
				});
				VIEC.add(doi("bat lai dung ho va hom", 200, () -> coHom(w, v.get().ma) && VatSu.cua("h:" + chon[0].id) != null));
				lam(() -> {
					kiem("bat lai: tien do nguyen", tienDo().startsWith(tien[0]), tienDo());
					CongTac.dat("cosu.phap", true);
					a.get().teleportTo(diem[0] + 0.5, 200, diem[1] + 0.5);
					b.get().teleportTo(sinh.getX() + 0.5, 200, sinh.getZ() + 0.5);
				});
				cho(25);
			}

			// ---------- Mở hòm ----------
			lam(() -> {
				ServerPlayer p = a.get();
				SoSu.Vu x = v.get();
				int sach = p.getInventory().countItem(Items.WRITTEN_BOOK);
				p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				chuot(p, VatSu.cua("o:" + x.ma)[2]);
				long them = HoSo.tanTinh(p) - truoc[0];
				int can = so == 1 ? doiNguoi : solo;
				kiem(ten + ": mo hom thi vu khep, dung so Tan Tinh, co them mot cuon sach", x.tt == SoSu.TrangThai.XONG && them == can
					&& p.getInventory().countItem(Items.WRITTEN_BOOK) == sach + 1 && HoSo.docSo(p, "cosu.tra." + x.ma) == 7, x.tt + " " + them + "/" + can);
				if (so == 1) kiem("nguoi thu hai nhan du phan luan va hom", HoSo.tanTinh(b.get()) - truoc[1] == doiNguoi, HoSo.tanTinh(b.get()) - truoc[1]);
				go(p, "cosu");
			});
			cho(6);
			nut(a, "cosu", () -> "luat");
			nut(a, "cosuluat", () -> {
				String nuoc = SoSu.so.di.get(v.get().noi.get("A")).nuoc;
				String ma = KichBan.chung().nuoc().stream().filter(y -> y.ma().equals(nuoc)).findFirst().orElseThrow().luat().keySet().stream().sorted().findFirst().orElseThrow();
				return "luat:" + nuoc + ":" + ma;
			});
			lam(() -> {
				SoSu.DiTich d = SoSu.so.di.get(v.get().noi.get("A"));
				boolean co = false;
				for (SoVung.Loai l : SoVung.Loai.values()) co |= SoVung.manh(Level.OVERWORLD.identifier().toString(), d.mx, d.mz, l) > 0;
				kiem(ten + ": quanh noi chinh thanh lanh tho co luat", co, d.nuoc + " " + SoSu.so.luat.keySet());
			});
			if (so == 0) {
				long[] tt = new long[1];
				String[] cuoi = new String[1];
				lam(() -> {
					ManCoSu.loiCuoi = "";
					tt[0] = HoSo.tanTinh(a.get());
					cuoi[0] = tienDo();
				});
				nut(a, "cosuluan", () -> "nopx:" + v.get().ma);
				lam(() -> kiem("nut Nop cu sau khi vu da khep: tu choi", ManCoSu.loiCuoi.contains("đã luận xong") && tienDo().startsWith(cuoi[0])
					&& HoSo.tanTinh(a.get()) == tt[0], ManCoSu.loiCuoi));
			}
			cho(10);
		}

		// ---------- Xuất, nhập hồ sơ ----------
		lam(() -> {
			ServerPlayer p = a.get();
			long tt = HoSo.tanTinh(p);
			int sach = p.getInventory().countItem(Items.WRITTEN_BOOK);
			lenhMc(s, "dq15-hoso xuat " + TEN);
			for (SoSu.Vu x : muc) HoSo.ghiSo(p, "cosu.tra." + x.ma, 0);
			lenhMc(s, "dq15-hoso nhap " + TEN);
			Thuong.soat(p);
			kiem("xuat roi nhap dq15-hoso: khong tra thuong lan hai", HoSo.tanTinh(p) == tt && p.getInventory().countItem(Items.WRITTEN_BOOK) == sach
				&& Arrays.stream(muc).allMatch(x -> HoSo.docSo(p, "cosu.tra." + x.ma) == 7), tt + " -> " + HoSo.tanTinh(p));
			SoSu.DiTich d = SoSu.so.di.get(muc[0].noi.get("A"));
			p.teleportTo(d.mx + 0.5, 200, d.mz + 0.5);
		});
		cho(40);

		// ---------- Gây, chịu và DemMs ----------
		lam(() -> {
			ServerPlayer p = a.get();
			SoSu.DiTich d = SoSu.so.di.get(muc[0].noi.get("A"));
			Map<SoVung.Loai, Double> du = new EnumMap<>(SoVung.Loai.class);
			du.putAll(Map.of(SoVung.Loai.TAM_VOI, 2.0, SoVung.Loai.KHOM, 0.3, SoVung.Loai.BUOC, 0.5, SoVung.Loai.ROI, 5.0, SoVung.Loai.LANG, 1.0, SoVung.Loai.SANG, 1.0,
				SoVung.Loai.CANH, 1.0, SoVung.Loai.DO, 1.0));
			SoVung.khai("thu-cosu", List.of(new SoVung.Vung(Level.OVERWORLD.identifier().toString(), d.mx, d.mz, CauHinh.banKinhDat, du)));
			Mob m = EntityTypes.ZOMBIE.create(w, EntitySpawnReason.COMMAND);
			m.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
			m.setNoAi(true);
			m.setNoGravity(true);
			m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
			m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
			m.setHealth(1000);
			for (String t : List.copyOf(m.entityTags())) if (t.startsWith("dqquai.hang.")) m.removeTag(t);
			w.addFreshEntity(m);
			try {
				p.getAbilities().invulnerable = false;
				for (String k : List.of("khu", "linh", "linh.satthuong", "maiam")) CongTac.dat(k, true);
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
				DamageSource gay = w.damageSources().playerAttack(p), chiu = w.damageSources().mobAttack(m);
				CongTac.dat("cosu", false);
				CoPhap.go(p);
				double g = don(w, m, gay), c = don(w, p, chiu);
				CongTac.dat("cosu", true);
				CoPhap.moiGiay(p);
				boolean coLuat = p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE).getModifier(Identifier.fromNamespaceAndPath("the-darkness", "cosu/tamvoi")) != null;
				double g2 = don(w, m, gay), c2 = don(w, p, chiu);
				kiem("khu, linh, maiam, cosu cung bat: tong gay va chiu bang luc cosu tat", coLuat && g > 0 && c > 0 && Math.abs(g2 / g - 1) <= 0.008
					&& Math.abs(c2 / c - 1) <= 0.008, coLuat + " " + g + " " + g2 + " " + c + " " + c2);
			} finally {
				for (int i = KHOA.size() - 1; i >= 2; i--) CongTac.dat(KHOA.get(i), cu[i]);
				m.discard();
				p.setHealth(p.getMaxHealth());
				p.setAbsorptionAmount(0);
				p.getAbilities().invulnerable = true;
				p.getInventory().setItem(p.getInventory().getSelectedSlot(), ItemStack.EMPTY);
			}
		});
		cho(30);
		lam(() -> nano[0] = nano());
		cho(100);
		lam(() -> {
			double ms = (nano() - nano[0]) / 1e6 / 100;
			kiem("DemMs he cosu duoi 0,2 ms moi nhip khi dung trong lanh tho du luat", ms >= 0 && ms < 0.2, ms);
			SoVung.khai("thu-cosu", List.of());
		});

		// ---------- Năm màn khi đủ 12 vụ ----------
		lam(() -> {
			ServerPlayer p = a.get();
			SoSu.So that = SoSu.so;
			try {
				String chu = SoSu.ghi(that);
				SoSu.So day = SoSu.docSo(chu);
				for (int i = 0; day.vu.size() < 12; i++) day.vu.add(SoSu.docSo(chu).vu.get(i % that.vu.size()));
				for (SoSu.Vu x : day.vu) {
					KichBan.Bo bo = KichBan.bo(x.ma);
					for (KichBan.Mau m : bo.mau()) x.tim.putIfAbsent(m.ma(), Set.of(p.getUUID()));
					x.tt = SoSu.TrangThai.XONG;
					x.cong.add(p.getUUID());
				}
				day.vu.get(0).tt = SoSu.TrangThai.LUAN;
				SoSu.so = day;
				ManHinh.mo(p, "cosu");
				soatMan("cosu");
				for (SoSu.Vu x : that.vu) {
					ManCoSu.XEM.put(p.getUUID(), x.ma);
					ManHinh.mo(p, "cosuvu");
					soatMan("cosuvu");
				}
				SoSu.Vu mo = day.vu.get(Math.min(1, that.vu.size() - 1));
				mo.tt = SoSu.TrangThai.MO;
				mo.khoaToi = 0;
				ManCoSu.XEM.put(p.getUUID(), mo.ma);
				ManHinh.mo(p, "cosuluan");
				soatMan("cosuluan");
				ManHinh.mo(p, "cosusotay");
				soatMan("cosusotay");
				ManHinh.mo(p, "cosuluat");
				soatMan("cosuluat");
			} finally {
				SoSu.so = that;
			}
		});
		lam(TuKiemCoSu::sangDon);
	}
}
