package dqchung;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bộ nhớ thói quen (công tắc "thoiquen"), lưu world/quantri/thuocbai.json. Tắt thì không ghi và mọi hàm đoán trả "không biết".
 * Mỗi sổ là các ngăn theo tuổi tính bằng trận (ngăn 0 là trận đang đánh). Chỉ gọi trên luồng server.
 */
public final class ThoiQuen {
	/** Của cả nhóm: một sổ chung cho thế giới. */
	public static final String DOI_HINH = "doi_hinh";
	/** Đếm theo trận; thoiquen() trả "co". */
	public static final String GUC_DAU = "guc_dau", DANH_DAU = "danh_dau";
	/** Khoá riêng của sổ, dấu # nên không đụng khoá người gọi. */
	private static final String TRAN = "#tran";
	private static final Pattern KHOA = Pattern.compile("[a-z0-9_]{1,24}");
	private static final int TUOI_TOI_DA = 12;
	static final int TOI_DA_NGUOI = 200;
	private static final double DU_MAU = 12;
	private static final int DU_TRAN = 3;
	private static final double TRAN_CHUNG = 0.7;
	private static final Logger LOG = LoggerFactory.getLogger("dqchung");

	private static final class So {
		long thay;
		/** Khoá "loai:luaChon" (hoặc #...) -> số lần, mỗi phần tử một tuổi. */
		final List<Map<String, Integer>> ngan = new ArrayList<>();

		void cong(String k) {
			if (ngan.isEmpty()) ngan.add(new TreeMap<>());
			ngan.getFirst().merge(k, 1, Integer::sum);
		}

		void giaDi() {
			ngan.addFirst(new TreeMap<>());
			while (ngan.size() > TUOI_TOI_DA) ngan.removeLast();
		}
	}

	private static Map<UUID, So> nguoi = new LinkedHashMap<>();
	private static So nhom = new So();
	private static long luot;
	static @Nullable Path tep;
	private static boolean ban;

	private ThoiQuen() {}

	public static void dangKy() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> mo(s.getWorldPath(LevelResource.ROOT).resolve("quantri/thuocbai.json")));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> luu());
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (s.getTickCount() % 1200 == 0) luu();
		});
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> {
			var goc = Commands.literal("dq15-thoiquen").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_ADMINS));
			for (String viec : List.of("xem", "xoa"))
				goc.then(Commands.literal(viec).then(Commands.argument("ten", StringArgument.word()).executes(c -> lenh(c, viec))));
			d.register(goc);
		});
		TuKiemThoiQuen.khoiDong();
	}

	private static boolean bat() {
		return CongTac.bat("thoiquen");
	}

	// ---------- Ghi ----------
	public static void ghi(UUID u, String loai, String luaChon) {
		kiemKhoa(loai);
		kiemKhoa(luaChon);
		if (theoTran(loai) || loai.equals(DOI_HINH))
			throw new IllegalArgumentException("loai khong ghi theo nguoi: " + loai);
		if (!bat()) return;
		soCua(u).cong(loai + ":" + luaChon);
		ban = true;
	}

	public static void ghiNhom(String loai, String luaChon) {
		kiemKhoa(loai);
		kiemKhoa(luaChon);
		if (!loai.equals(DOI_HINH)) throw new IllegalArgumentException("loai khong phai cua nhom: " + loai);
		if (!bat()) return;
		nhom.cong(loai + ":" + luaChon);
		ban = true;
	}

	/** Một trận vừa xong: cộng số trận cho người có mặt rồi tăng tuổi mọi mẫu của họ và của sổ nhóm. */
	public static void ghiTran(Collection<UUID> coMat, @Nullable UUID gucDau, @Nullable UUID danhDau) {
		if (!bat() || coMat.isEmpty()) return;
		for (UUID u : coMat) {
			So so = soCua(u);
			so.cong(TRAN);
			if (u.equals(gucDau)) so.cong("#" + GUC_DAU);
			if (u.equals(danhDau)) so.cong("#" + DANH_DAU);
			so.giaDi();
		}
		nhom.giaDi();
		ban = true;
		luu();
	}

	public static boolean xoa(UUID u) {
		if (nguoi.remove(u) == null) return false;
		ban = true;
		luu();
		return true;
	}

	private static So soCua(UUID u) {
		So so = nguoi.get(u);
		if (so == null) {
			so = new So();
			nguoi.put(u, so);
		}
		so.thay = ++luot;
		catBot();
		return so;
	}

	private static void catBot() {
		while (nguoi.size() > TOI_DA_NGUOI)
			nguoi.entrySet().stream().min(Comparator.comparingLong(e -> e.getValue().thay)).ifPresent(e -> nguoi.remove(e.getKey()));
	}

	// ---------- Đoán ----------
	/** Lựa chọn đã thuộc (đủ mẫu và chiếm từ 60 %). Loại "doi_hinh" đọc sổ nhóm, u không dùng. */
	public static Optional<String> thuoc(UUID u, String loai) {
		kiemKhoa(loai);
		if (!bat()) return Optional.empty();
		if (theoTran(loai)) {
			int co = dem(u, TRAN), trung = dem(u, "#" + loai);
			return co >= DU_TRAN && trung * 5 >= co * 3 ? Optional.of("co") : Optional.empty();
		}
		double tong = 0, nhat = 0;
		String chon = null;
		for (var e : trongSo(u, loai).entrySet()) {
			tong += e.getValue();
			if (e.getValue() > nhat) {
				nhat = e.getValue();
				chon = e.getKey();
			}
		}
		return tong >= DU_MAU && nhat * 5 >= tong * 3 ? Optional.ofNullable(chon) : Optional.empty();
	}

	public static double xacSuat(UUID u, String loai, double tranRieng) {
		if (thuoc(u, loai).isEmpty()) return 0;
		// loại theo trận: đặc tả không nêu công thức, chọn 40 % ở trận thứ 3 và cộng 4 điểm mỗi trận
		double p = theoTran(loai) ? 0.4 + 0.04 * (soMau(u, loai) - DU_TRAN) : 0.4 + 0.01 * (soMau(u, loai) - DU_MAU);
		return Math.clamp(p, 0, Math.min(Math.max(tranRieng, 0), TRAN_CHUNG));
	}

	/** Trúng xác suất thì trả lựa chọn đã thuộc; còn lại rỗng, người gọi tự bốc ngẫu nhiên. */
	public static Optional<String> doan(RandomSource r, UUID u, String loai, double tranRieng) {
		double p = xacSuat(u, loai, tranRieng);
		return p > 0 && r.nextDouble() < p ? thuoc(u, loai) : Optional.empty();
	}

	/** Loại theo lần: tổng trọng số còn lại. Loại theo trận: số trận có mặt còn nhớ. */
	public static double soMau(UUID u, String loai) {
		kiemKhoa(loai);
		if (theoTran(loai)) return dem(u, TRAN);
		return trongSo(u, loai).values().stream().mapToDouble(Double::doubleValue).sum();
	}

	/** Trọng số còn lại của một lựa chọn (loại theo lần). */
	public static double soMau(UUID u, String loai, String luaChon) {
		kiemKhoa(loai);
		return trongSo(u, loai).getOrDefault(luaChon, 0.0);
	}

	/** Loại theo trận: số trận còn nhớ mà người này đúng là người đầu tiên. */
	public static int soTranDau(UUID u, String loai) {
		kiemKhoa(loai);
		return dem(u, "#" + loai);
	}

	private static boolean theoTran(String loai) {
		return loai.equals(GUC_DAU) || loai.equals(DANH_DAU);
	}

	private static int dem(UUID u, String k) {
		So so = nguoi.get(u);
		return so == null ? 0 : so.ngan.stream().mapToInt(n -> n.getOrDefault(k, 0)).sum();
	}

	private static Map<String, Double> trongSo(UUID u, String loai) {
		So so = loai.equals(DOI_HINH) ? nhom : nguoi.get(u);
		Map<String, Double> ra = new TreeMap<>();
		if (so == null) return ra;
		String dau = loai + ":";
		for (int tuoi = 0; tuoi < so.ngan.size(); tuoi++) {
			double he = Math.pow(0.5, tuoi / 3);
			for (var e : so.ngan.get(tuoi).entrySet())
				if (e.getKey().startsWith(dau)) ra.merge(e.getKey().substring(dau.length()), e.getValue() * he, Double::sum);
		}
		return ra;
	}

	private static void kiemKhoa(String k) {
		if (k == null || !KHOA.matcher(k).matches()) throw new IllegalArgumentException("khoa thoi quen sai: " + k);
	}

	// ---------- Đĩa ----------
	static void mo(Path t) {
		tep = t;
		nguoi = new LinkedHashMap<>();
		nhom = new So();
		luot = 0;
		ban = false;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(t)).getAsJsonObject();
			luot = o.get("luot").getAsLong();
			nhom = docSo(o.getAsJsonObject("nhom"));
			for (var e : o.getAsJsonObject("nguoi").entrySet()) nguoi.put(UUID.fromString(e.getKey()), docSo(e.getValue().getAsJsonObject()));
			catBot();
		} catch (NoSuchFileException e) {
			// thế giới chưa có sổ
		} catch (IOException | RuntimeException e) {
			LOG.error("[ThoiQuen] khong doc duoc {}", t, e);
			nguoi = new LinkedHashMap<>();
			nhom = new So();
			luot = 0;
			try {
				Files.move(t, t.resolveSibling(t.getFileName() + ".hong"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e2) {
				LOG.error("[ThoiQuen] khong cat duoc tep hong", e2);
			}
		}
	}

	private static So docSo(JsonObject o) {
		So so = new So();
		so.thay = o.get("thay").getAsLong();
		for (JsonElement n : o.getAsJsonArray("ngan")) {
			if (so.ngan.size() >= TUOI_TOI_DA) break;
			Map<String, Integer> m = new TreeMap<>();
			for (var e : n.getAsJsonObject().entrySet()) m.put(e.getKey(), e.getValue().getAsInt());
			so.ngan.add(m);
		}
		return so;
	}

	private static JsonObject vietSo(So so) {
		JsonObject o = new JsonObject();
		o.addProperty("thay", so.thay);
		JsonArray a = new JsonArray();
		for (var n : so.ngan) {
			JsonObject m = new JsonObject();
			n.forEach(m::addProperty);
			a.add(m);
		}
		o.add("ngan", a);
		return o;
	}

	/** Ghi qua luồng đĩa, chỉ khi có thay đổi. */
	static void luu() {
		if (!ban || tep == null) return;
		ban = false;
		JsonObject o = new JsonObject();
		o.addProperty("luot", luot);
		o.add("nhom", vietSo(nhom));
		JsonObject ds = new JsonObject();
		nguoi.forEach((u, so) -> ds.add(u.toString(), vietSo(so)));
		o.add("nguoi", ds);
		Dia.viet(tep, o.toString());
	}

	static int soNguoi() {
		return nguoi.size();
	}

	static boolean coNguoi(UUID u) {
		return nguoi.containsKey(u);
	}

	/** Chỉ cho bộ tự kiểm: sang một sổ trống không gắn tệp; chạy Runnable trả về để lấy lại sổ thật. */
	public static Runnable thuBatDau() {
		var cuNguoi = nguoi;
		var cuNhom = nhom;
		var cuLuot = luot;
		var cuTep = tep;
		var cuBan = ban;
		nguoi = new LinkedHashMap<>();
		nhom = new So();
		luot = 0;
		tep = null;
		ban = false;
		return () -> {
			nguoi = cuNguoi;
			nhom = cuNhom;
			luot = cuLuot;
			tep = cuTep;
			ban = cuBan;
		};
	}

	// ---------- Lệnh ----------
	private static int lenh(CommandContext<CommandSourceStack> c, String viec) {
		String ten = StringArgument.getString(c, "ten");
		MinecraftServer s = c.getSource().getServer();
		ServerPlayer p = s.getPlayerList().getPlayerByName(ten);
		UUID u = p != null ? p.getUUID() : HoSo.BANG.entrySet().stream().filter(e -> e.getValue().ten().equalsIgnoreCase(ten)).map(Map.Entry::getKey).findFirst().orElse(null);
		if (u == null) {
			c.getSource().sendFailure(Component.literal("khong biet nguoi choi " + ten));
			return 0;
		}
		if (viec.equals("xoa")) {
			boolean co = xoa(u);
			c.getSource().sendSuccess(() -> Component.literal(co ? "da xoa thoi quen cua " + ten : ten + " chua co mau nao"), true);
			return 1;
		}
		List<String> ra = new ArrayList<>();
		ra.add("Thoi quen cua " + ten + (bat() ? "" : " (cong tac thoiquen tat: khong ghi, khong doan)"));
		for (String loai : List.of("huong_ne", "khoang_cach", "moc_thuoc", "cuu_ngay", "do_ne", DOI_HINH, GUC_DAU, DANH_DAU))
			ra.add(String.format(Locale.ROOT, "%s: %.2f mau, da thuoc: %s", loai, soMau(u, loai), thuoc(u, loai).orElse("-")));
		for (String x : ra) c.getSource().sendSuccess(() -> Component.literal(x), false);
		return 1;
	}
}
