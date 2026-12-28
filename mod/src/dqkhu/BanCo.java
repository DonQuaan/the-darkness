package dqkhu;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.Dia;
import dqchung.HoSo;
import dqduan.DuAnApi;
import dqmay.MayApi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import quantri.VungBaoVe;

/** Bàn cờ các ô và sổ world/quantri/khu.json. */
final class BanCo {
	/** Một ô theo chỉ số; (0,0) là ô tâm. */
	record O(int i, int j) {}

	/** y của Rễ chưa tính vì chunk chưa từng nạp. */
	static final int CHUA_Y = Integer.MIN_VALUE;
	private static final int PHIEN_BAN = 1;
	private static final Logger LOG = LoggerFactory.getLogger("dqkhu");

	static final class ReSo {
		int x, z;
		int y = CHUA_Y;
		/** Số lần đã dời chỗ. */
		int lan;
		boolean xong;
		String cach = "";
		int diem;
	}

	static final class DenSo {
		int x, y, z, diem;
	}

	static final class OSo {
		int sau;
		/** "" còn chìm, "san" sáng sẵn, "thap" do Hải Đăng. */
		String sang = "";
		final List<ReSo> re = new ArrayList<>();
		/** Rễ đang được Cống, -1 = chưa có. */
		int cong = -1;
		final Set<UUID> tinh = new LinkedHashSet<>();
		boolean thu;
		/** Rễ xong sau cùng (chỗ hiện Thủ Khu), -1 = chưa có. */
		int cuoi = -1;
		@Nullable DenSo den;
	}

	/** Toàn bộ trạng thái; bài thử tráo cả cục. */
	static final class So {
		boolean coTam, daKhoiTao, ngung;
		int tx, tz;
		long hat;
		final Map<O, OSo> o = new LinkedHashMap<>();
		final Map<UUID, Long> no = new LinkedHashMap<>();
		/** Số dùng lúc khởi tạo, lưu trong sổ để đổi cấu hình không làm ranh giới ô dịch; 0 = chưa khởi tạo. */
		int canhO, soVanh;
		int[] soRe;
	}

	static So so = new So();
	/** Nội dung sổ đã ghi (hay đã đọc) gần nhất. */
	private static String daGhi = "";
	/** Số lần đã nhắc quản trị sổ hỏng, cho bài thử. */
	static int nhacHong;
	static @Nullable Path tep;
	static @Nullable MinecraftServer may;
	/** Người đợi trả nợ -> nhịp lúc hẹn; trả ở nhịp sau đó, khi hồ sơ đã nạp và đã soát xong. */
	private static final Map<UUID, Integer> CHO_TRA = new LinkedHashMap<>();

	/** Các nguồn "sáng sẵn"; bài thử thay được. Vùng {x1,z1,x2,z2}, hộp {x1,y1,z1,x2,y2,z2}. */
	static Function<String, List<int[]>> cacVung = VungBaoVe::cacVung;
	static Function<String, List<int[]>> hopMay = MayApi::hopMay;
	static Function<String, List<int[]>> hopCongTrinh = DuAnApi::hopCongTrinh;

	private BanCo() {}

	static void dangKy() {
		ServerPlayerEvents.JOIN.register(p -> {
			if (may == null) return;
			CHO_TRA.put(p.getUUID(), may.getTickCount());
			if (so.ngung && CongTac.bat("khu") && may.getPlayerList().isOp(p.nameAndId())) {
				nhacHong++;
				p.sendSystemMessage(Component.literal("Sổ Màn Đêm đang hỏng, hệ đang ngưng. Xem log server.").withStyle(x -> x.withInsertion("qt:hien")));
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(BanCo::traNo);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			may = null;
			tep = null;
			so = new So();
			CHO_TRA.clear();
		});
		TuKiemBanCo.khoiDong();
	}

	static void mo(MinecraftServer s) {
		may = s;
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/khu.json");
		doc();
		if (so.daKhoiTao && (so.canhO != CauHinh.canhO || so.soVanh != CauHinh.soVanh || !Arrays.equals(so.soRe, CauHinh.soRe))) {
			LOG.warn("[Khu] cau hinh canhO/soVanh/soRe ({} {} {}) khac so ({} {} {}), van dung so trong so", CauHinh.canhO, CauHinh.soVanh, Arrays.toString(CauHinh.soRe),
				so.canhO, so.soVanh, Arrays.toString(so.soRe));
		}
	}

	/** Đọc lại sổ từ tep. Hỏng thì đổi tên .hong và ngưng hệ; còn .hong mà không có sổ thì vẫn ngưng. */
	static void doc() {
		so = new So();
		daGhi = "";
		Path hong = tep.resolveSibling(tep.getFileName() + ".hong");
		if (!Files.exists(tep)) {
			if (Files.exists(hong)) {
				so.ngung = true;
				LOG.error("[Khu] con {} chua xu ly, he ngung; khoi phuc hoac xoa tep do roi bat lai server", hong);
			}
			return;
		}
		try {
			so = docSo(JsonParser.parseString(Files.readString(tep)).getAsJsonObject());
			daGhi = ghi().toString();
		} catch (Exception e) {
			so.ngung = true;
			LOG.error("[Khu] {} hong, he ngung; ban hong doi ten thanh .hong", tep, e);
			try {
				// giữ bản hỏng lần trước: nó có thể là thứ duy nhất còn để khôi phục
				if (Files.exists(hong)) Files.move(hong, tep.resolveSibling(hong.getFileName() + "." + System.currentTimeMillis()));
				Files.move(tep, hong);
			} catch (IOException x) {
				LOG.error("[Khu] khong doi ten duoc {}", tep, x);
			}
		}
	}

	static void luu() {
		if (!coDeGhi()) return;
		daGhi = ghi().toString();
		Dia.viet(tep, daGhi);
	}

	private static boolean coDeGhi() {
		return tep != null && !so.ngung && (so.coTam || !so.no.isEmpty());
	}

	/** Game chỉ lưu người vừa thoát: sổ có thay đổi thì lưu mọi túi trước rồi mới ghi, để hai bên cùng một thời điểm. */
	static void luuKhiThoat(MinecraftServer s) {
		if (!coDeGhi() || ghi().toString().equals(daGhi)) return;
		s.getPlayerList().saveAll();
		luu();
	}

	static boolean sanSang() {
		return may != null && !so.ngung && so.daKhoiTao;
	}

	/** Đặt tâm mới (lệnh dq15-khu tam); bàn cờ cũ bỏ, khởi tạo lại ở nhịp sau. */
	static void datTam(int x, int z) {
		if (so.ngung) return;
		Re.goHet();
		so.coTam = true;
		so.daKhoiTao = false;
		so.tx = x;
		so.tz = z;
		so.o.clear();
	}

	static void khoiTao(MinecraftServer s) {
		if (tep == null || so.ngung || so.daKhoiTao || !CongTac.bat("khu")) return;
		ServerLevel w = s.overworld();
		if (!so.coTam) {
			if (!CauHinh.tam.equals("diemsinh")) LOG.warn("[Khu] khoa tam khac \"diemsinh\" khong dung duoc, lay diem sinh; dat tam bang dq15-khu tam");
			var sinh = w.getRespawnData().pos();
			so.tx = sinh.getX();
			so.tz = sinh.getZ();
			so.coTam = true;
		}
		so.hat = RandomSource.create(w.getSeed()).nextLong();
		so.canhO = CauHinh.canhO;
		so.soVanh = CauHinh.soVanh;
		so.soRe = CauHinh.soRe.clone();

		String chieu = Level.OVERWORLD.identifier().toString();
		List<int[]> hop = new ArrayList<>(cacVung.apply(chieu));
		for (var ds : List.of(hopMay.apply(chieu), hopCongTrinh.apply(chieu)))
			for (int[] h : ds) hop.add(new int[] {h[0], h[2], h[3], h[5]});

		int v = so.soVanh, canh = so.canhO;
		Map<O, OSo> ban = new LinkedHashMap<>();
		List<O> cham = new ArrayList<>();
		for (int j = -v; j <= v; j++) {
			for (int i = -v; i <= v; i++) {
				if (i == 0 && j == 0) continue;
				O o = new O(i, j);
				OSo os = new OSo();
				os.sau = Math.max(Math.abs(i), Math.abs(j));
				ban.put(o, os);
				int x = gocX(i), z = gocZ(j);
				if (hop.stream().anyMatch(h -> h[0] <= x + canh - 1 && h[2] >= x && h[1] <= z + canh - 1 && h[3] >= z)) cham.add(o);
			}
		}
		cham.sort(Comparator.<O>comparingInt(o -> o.i() * o.i() + o.j() * o.j()).thenComparingInt(O::j).thenComparingInt(O::i));
		for (O o : cham.subList(0, Math.min(cham.size(), CauHinh.sangSanToiDa))) ban.get(o).sang = "san";
		ban.forEach((o, os) -> {
			if (!os.sang.isEmpty()) return;
			for (int k = 0; k < so.soRe[os.sau - 1]; k++) {
				int[] c = Re.chon(w, o, k, 0);
				ReSo r = new ReSo();
				r.x = c[0];
				r.z = c[1];
				os.re.add(r);
			}
		});
		so.o.clear();
		so.o.putAll(ban);
		so.daKhoiTao = true;
		LOG.info("[Khu] khoi tao ban co: {} o, {} o sang san", ban.size(), Math.min(cham.size(), CauHinh.sangSanToiDa));
	}

	static int canhO() {
		return so.canhO > 0 ? so.canhO : CauHinh.canhO;
	}

	/** Cạnh tây của cột ô i. */
	static int gocX(int i) {
		return so.tx - canhO() / 2 + i * canhO();
	}

	/** Cạnh bắc của hàng ô j. */
	static int gocZ(int j) {
		return so.tz - canhO() / 2 + j * canhO();
	}

	/** null khi chưa khởi tạo, hệ ngưng hay ngoài bàn cờ. */
	static @Nullable O oCua(int x, int z) {
		if (so.ngung || !so.daKhoiTao) return null;
		O o = new O(Math.floorDiv(x - gocX(0), canhO()), Math.floorDiv(z - gocZ(0), canhO()));
		return o.i() == 0 && o.j() == 0 || so.o.containsKey(o) ? o : null;
	}

	static @Nullable OSo oSo(O o) {
		return so.o.get(o);
	}

	static boolean chim(ServerPlayer p) {
		if (!CongTac.bat("khu") || p.level().dimension() != Level.OVERWORLD) return false;
		O o = oCua(p.blockPosition().getX(), p.blockPosition().getZ());
		OSo os = o == null ? null : so.o.get(o);
		return os != null && os.sang.isEmpty();
	}

	static int soSang() {
		if (!CongTac.bat("khu") || so.ngung) return 0;
		return (int) so.o.values().stream().filter(os -> !os.sang.isEmpty()).count();
	}

	static boolean moDuoc(O o) {
		if (!CongTac.bat("khu") || so.ngung) return false;
		OSo os = so.o.get(o);
		if (os == null || !os.sang.isEmpty()) return false;
		return sang(o.i() - 1, o.j()) || sang(o.i() + 1, o.j()) || sang(o.i(), o.j() - 1) || sang(o.i(), o.j() + 1);
	}

	private static boolean sang(int i, int j) {
		if (i == 0 && j == 0) return true;
		OSo os = so.o.get(new O(i, j));
		return os != null && !os.sang.isEmpty();
	}

	static void xongRe(O o, int i, String cach) {
		OSo os = so.o.get(o);
		if (os == null || i < 0 || i >= os.re.size() || os.re.get(i).xong) return;
		os.re.get(i).xong = true;
		os.re.get(i).cach = cach;
		os.cuoi = i;
		Re.go(o, i);
	}

	static void thapSang(O o) {
		OSo os = so.o.get(o);
		if (os == null || !os.sang.isEmpty()) return;
		os.sang = "thap";
		for (int i = 0; i < os.re.size(); i++) Re.go(o, i);
	}

	/** Ghi nợ Tàn Tinh, trả ở cuối tick sau khi người đó vào (đang ở trong thì tick sau). */
	static void no(UUID u, long tt) {
		if (tt < 0) throw new IllegalArgumentException("no Tan Tinh am: " + tt);
		if (tt == 0) return;
		if (so.ngung) {
			LOG.error("[Khu] he dang ngung, khong ghi duoc no {} Tan Tinh cho {}", tt, u);
			return;
		}
		so.no.merge(u, tt, Long::sum);
		if (may != null && may.getPlayerList().getPlayer(u) != null) CHO_TRA.put(u, may.getTickCount());
	}

	private static void traNo(MinecraftServer s) {
		if (CHO_TRA.isEmpty()) return;
		for (var it = CHO_TRA.entrySet().iterator(); it.hasNext();) {
			var e = it.next();
			ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			// hệ tắt hay ngưng thì giữ hẹn, bật lại là trả
			if (s.getTickCount() <= e.getValue() || so.ngung || !CongTac.bat("khu")) continue;
			Long tt = so.no.remove(e.getKey());
			if (tt != null) HoSo.congTanTinh(p, tt, "khu");
			it.remove();
		}
	}

	// ---------- Sổ ----------
	static JsonObject ghi() {
		JsonObject g = new JsonObject();
		g.addProperty("v", PHIEN_BAN);
		if (so.coTam) {
			JsonObject t = new JsonObject();
			t.addProperty("x", so.tx);
			t.addProperty("z", so.tz);
			g.add("tam", t);
		}
		if (so.daKhoiTao) {
			g.addProperty("hat", so.hat);
			g.addProperty("canhO", so.canhO);
			g.addProperty("soVanh", so.soVanh);
			JsonArray soRe = new JsonArray();
			for (int n : so.soRe) soRe.add(n);
			g.add("soRe", soRe);
			JsonObject o = new JsonObject();
			so.o.forEach((k, os) -> o.add(k.i() + "," + k.j(), ghiO(os)));
			g.add("o", o);
		}
		JsonObject no = new JsonObject();
		so.no.forEach((u, tt) -> no.addProperty(u.toString(), tt));
		g.add("no", no);
		return g;
	}

	private static JsonObject ghiO(OSo os) {
		JsonObject o = new JsonObject();
		o.addProperty("sau", os.sau);
		o.addProperty("sang", os.sang);
		JsonArray re = new JsonArray();
		for (ReSo r : os.re) {
			JsonObject j = new JsonObject();
			j.addProperty("x", r.x);
			if (r.y != CHUA_Y) j.addProperty("y", r.y);
			j.addProperty("z", r.z);
			j.addProperty("lan", r.lan);
			j.addProperty("xong", r.xong);
			j.addProperty("cach", r.cach);
			j.addProperty("diem", r.diem);
			re.add(j);
		}
		o.add("re", re);
		o.addProperty("cong", os.cong);
		JsonArray tinh = new JsonArray();
		for (UUID u : os.tinh) tinh.add(u.toString());
		o.add("tinh", tinh);
		o.addProperty("thu", os.thu);
		o.addProperty("cuoi", os.cuoi);
		if (os.den != null) {
			JsonObject d = new JsonObject();
			d.addProperty("x", os.den.x);
			d.addProperty("y", os.den.y);
			d.addProperty("z", os.den.z);
			d.addProperty("diem", os.den.diem);
			o.add("den", d);
		}
		return o;
	}

	/** Thiếu trường hay sai kiểu thì ném lỗi: cả tệp coi là hỏng. */
	private static So docSo(JsonObject g) {
		if (g.get("v").getAsInt() != PHIEN_BAN) throw new IllegalStateException("phien ban la: " + g.get("v"));
		So s = new So();
		if (g.has("tam")) {
			JsonObject t = g.getAsJsonObject("tam");
			s.tx = t.get("x").getAsInt();
			s.tz = t.get("z").getAsInt();
			s.coTam = true;
		}
		if (g.has("o")) {
			if (!s.coTam) throw new IllegalStateException("co o ma khong co tam");
			s.hat = g.get("hat").getAsLong();
			// sổ ghi trước khi có ba khoá này thì lấy theo cấu hình
			s.canhO = g.has("canhO") ? g.get("canhO").getAsInt() : CauHinh.canhO;
			s.soVanh = g.has("soVanh") ? g.get("soVanh").getAsInt() : CauHinh.soVanh;
			s.soRe = CauHinh.soRe.clone();
			if (g.has("soRe")) {
				JsonArray a = g.getAsJsonArray("soRe");
				s.soRe = new int[] {a.get(0).getAsInt(), a.get(1).getAsInt()};
			}
			for (var e : g.getAsJsonObject("o").entrySet()) {
				String[] k = e.getKey().split(",");
				if (k.length != 2) throw new IllegalStateException("khoa o sai: " + e.getKey());
				s.o.put(new O(Integer.parseInt(k[0]), Integer.parseInt(k[1])), docO(e.getValue().getAsJsonObject()));
			}
			s.daKhoiTao = true;
		}
		for (var e : g.getAsJsonObject("no").entrySet()) s.no.put(UUID.fromString(e.getKey()), e.getValue().getAsLong());
		return s;
	}

	private static OSo docO(JsonObject o) {
		OSo os = new OSo();
		os.sau = o.get("sau").getAsInt();
		os.sang = o.get("sang").getAsString();
		for (JsonElement e : o.getAsJsonArray("re")) {
			JsonObject j = e.getAsJsonObject();
			ReSo r = new ReSo();
			r.x = j.get("x").getAsInt();
			if (j.has("y")) r.y = j.get("y").getAsInt();
			r.z = j.get("z").getAsInt();
			r.lan = j.get("lan").getAsInt();
			r.xong = j.get("xong").getAsBoolean();
			r.cach = j.get("cach").getAsString();
			r.diem = j.get("diem").getAsInt();
			os.re.add(r);
		}
		os.cong = o.get("cong").getAsInt();
		for (JsonElement e : o.getAsJsonArray("tinh")) os.tinh.add(UUID.fromString(e.getAsString()));
		os.thu = o.get("thu").getAsBoolean();
		os.cuoi = o.get("cuoi").getAsInt();
		if (o.has("den")) {
			JsonObject d = o.getAsJsonObject("den");
			DenSo den = new DenSo();
			den.x = d.get("x").getAsInt();
			den.y = d.get("y").getAsInt();
			den.z = d.get("z").getAsInt();
			den.diem = d.get("diem").getAsInt();
			os.den = den;
		}
		return os;
	}
}
