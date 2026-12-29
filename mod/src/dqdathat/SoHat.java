package dqdathat;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.Dia;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Sổ world/quantri/dathat.json: kho câu chung, công, bài, Ngấm, ô nhớ. Toạ độ chỉ nằm ở đây. */
final class SoHat {
	private static final int PHIEN_BAN = 1;
	private static final Logger LOG = LoggerFactory.getLogger("dqdathat");
	private static final Gson GSON = new Gson();

	/** Ô đất; khoá "i,j". ho và cau phải có ngay lúc tạo ô. */
	static final class O {
		String ho;
		int[] cau;
		int soNot;
		List<int[]> diemNghe = new ArrayList<>();
		/** Khoá = mã việc. */
		Map<String, Ngam1> ngam = new LinkedHashMap<>();
		Map<String, Nho> nho = new LinkedHashMap<>();
	}

	static final class Ngam1 {
		Set<String> dem = new LinkedHashSet<>();
		int soBai;
		int x, z;
		/** null = chưa có bài nào được tính. */
		@Nullable Bai bai;
		Set<UUID> cong = new LinkedHashSet<>();
	}

	static final class Nho {
		int x, z, r;
		Bai bai;
		UUID chu;
		Set<UUID> cong = new LinkedHashSet<>();
	}

	static final class Bai {
		String ten;
		List<int[]> cau = new ArrayList<>();
	}

	static final class So {
		transient boolean ngung;
		/** Số mục lạ đã bỏ lúc đọc. */
		transient int bo;
		long giay;
		/** Cạnh ô lúc sổ được lập; 0 = chưa lập. Sổ thắng cấu hình. */
		int canhO;
		Map<String, O> o = new LinkedHashMap<>();
		/** Mã việc -> số nốt. */
		Map<String, Integer> viec = new LinkedHashMap<>();
		/** Mã họ đất đã có khúc đệm. */
		Set<String> dem = new LinkedHashSet<>();
		Map<UUID, List<Bai>> bai = new LinkedHashMap<>();
		Map<UUID, Set<String>> congCau = new LinkedHashMap<>();
		Map<UUID, Set<String>> congViec = new LinkedHashMap<>();
		/** Người đã tắt tiếng. */
		Set<UUID> cam = new LinkedHashSet<>();
		Map<UUID, String> ten = new LinkedHashMap<>();
	}

	static So so = new So();
	/** Nội dung đã ghi (hay đã đọc) gần nhất; rỗng = chưa có tệp. */
	static String daGhi = "";
	/** null = chưa mở sổ. */
	static @Nullable Path tep;

	private SoHat() {}

	/** Chỉ mở khi hệ bật, và chỉ một lần cho tới khi server dừng: tắt rồi bật lại dùng tiếp bản trong RAM. */
	static void mo(MinecraftServer s) {
		if (tep != null || !CongTac.bat("dathat")) return;
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/dathat.json");
		doc();
	}

	static void dong() {
		tep = null;
		so = new So();
		daGhi = "";
	}

	/** Cạnh ô đang dùng. */
	static int canhO() {
		return so.canhO > 0 ? so.canhO : CauHinh.canhO;
	}

	/** Đọc lại sổ từ tep. Hỏng thì đổi tên .hong và ngưng hệ; còn .hong mà không có sổ thì vẫn ngưng. */
	static void doc() {
		so = new So();
		daGhi = "";
		Path hong = tep.resolveSibling(tep.getFileName() + ".hong");
		if (!Files.exists(tep)) {
			if (Files.exists(hong)) {
				so.ngung = true;
				LOG.error("[DatHat] con {} chua xu ly, he ngung; khoi phuc hoac xoa tep do roi bat lai server", hong);
			}
			return;
		}
		try {
			so = docSo(Files.readString(tep));
			if (so.bo == 0) daGhi = ghi(so);
			else {
				// giữ nguyên bản gốc để người vận hành xem lại, rồi ghi bản đã lọc
				Path cat = tep.resolveSibling(tep.getFileName() + ".loc-" + System.currentTimeMillis());
				Files.copy(tep, cat);
				LOG.error("[DatHat] bo {} muc la trong {}, ban goc cat o {}", so.bo, tep, cat);
				luu();
			}
		} catch (Exception e) {
			so = new So();
			so.ngung = true;
			LOG.error("[DatHat] {} hong, he ngung; ban hong doi ten thanh .hong", tep, e);
			try {
				// giữ bản hỏng lần trước: nó có thể là thứ duy nhất còn để khôi phục
				if (Files.exists(hong)) Files.move(hong, tep.resolveSibling(hong.getFileName() + "." + System.currentTimeMillis()));
				Files.move(tep, hong);
			} catch (IOException x) {
				LOG.error("[DatHat] khong doi ten duoc {}", tep, x);
			}
		}
	}

	/** Chỉ ghi khi nội dung đổi; chưa có gì đáng giữ thì không tạo tệp. */
	static void luu() {
		if (tep == null || so.ngung) return;
		if (daGhi.isEmpty() && so.giay == 0 && so.o.isEmpty() && so.viec.isEmpty() && so.dem.isEmpty() && so.bai.isEmpty()
			&& so.congCau.isEmpty() && so.congViec.isEmpty() && so.cam.isEmpty() && so.ten.isEmpty()) return;
		if (so.canhO <= 0) so.canhO = CauHinh.canhO;
		String moi = ghi(so);
		if (moi.equals(daGhi) && trenDia(moi)) return;
		daGhi = moi;
		Dia.viet(tep, moi);
	}

	/** Dia.viet không báo lại khi ghi hỏng, nên nội dung không đổi thì soát tệp; thiếu hay khác là ghi lại. */
	private static boolean trenDia(String noiDung) {
		try {
			return Files.readString(tep).equals(noiDung);
		} catch (IOException e) {
			return false; // lần ghi lại mà vẫn hỏng thì Dia ghi log
		}
	}

	static String ghi(So s) {
		JsonObject o = GSON.toJsonTree(s).getAsJsonObject();
		o.addProperty("v", PHIEN_BAN);
		return o.toString();
	}

	/** Thiếu trường hay sai kiểu thì ném lỗi, cả tệp coi là hỏng. */
	static So docSo(String chu) {
		JsonObject g = JsonParser.parseString(chu).getAsJsonObject();
		if (g.get("v").getAsInt() != PHIEN_BAN) throw new IllegalStateException("phien ban la: " + g.get("v"));
		for (String k : List.of("giay", "canhO", "o", "viec", "dem", "bai", "congCau", "congViec", "cam", "ten")) Objects.requireNonNull(g.get(k), k);
		So s = GSON.fromJson(g, So.class);
		s.o.forEach((k, o) -> {
			Objects.requireNonNull(o.ho, "o.ho " + k);
			Objects.requireNonNull(o.cau, "o.cau " + k);
			Objects.requireNonNull(o.diemNghe, "o.diemNghe " + k);
			for (Ngam1 n : o.ngam.values()) {
				Objects.requireNonNull(n.dem, "ngam.dem " + k);
				Objects.requireNonNull(n.cong, "ngam.cong " + k);
				if (n.bai != null) soatBai(n.bai);
			}
			for (Nho n : o.nho.values()) {
				Objects.requireNonNull(n.chu, "nho.chu " + k);
				Objects.requireNonNull(n.cong, "nho.cong " + k);
				soatBai(n.bai);
			}
		});
		s.bai.values().forEach(ds -> ds.forEach(SoHat::soatBai));
		s.bo = loc(s);
		return s;
	}

	/** Bỏ mục mang giá trị lạ (sửa tay sai, hay jar cũ đọc sổ bản mới): để lại thì ném lỗi giữa nhịp server. Trả số mục đã bỏ. */
	private static int loc(So s) {
		Set<String> viec = Arrays.stream(Viec4.values()).map(v -> v.ma).collect(Collectors.toSet());
		Set<String> ho = Arrays.stream(HoDat.values()).map(h -> h.ma).collect(Collectors.toSet());
		// khoá ô được tách ra hai số giữa nhịp: bỏ cả ô trước, khỏi đếm thêm mục lạ bên trong nó
		int bo = bo(s.o.keySet(), k -> k.matches("-?[0-9]{1,9},-?[0-9]{1,9}"));
		bo += bo(s.o.values(), o -> ho.contains(o.ho) && o.cau.length == VungDat.NOT_DAT && cauDung(o.cau) && o.soNot >= 0 && o.soNot <= VungDat.NOT_DAT);
		for (O o : s.o.values()) {
			bo += bo(o.diemNghe, d -> d != null && d.length == 2);
			bo += bo(o.ngam.entrySet(), e -> viec.contains(e.getKey()) && (e.getValue().bai == null || baiDung(e.getValue().bai)));
			bo += bo(o.nho.entrySet(), e -> viec.contains(e.getKey()) && baiDung(e.getValue().bai));
			for (Ngam1 n : o.ngam.values()) bo += bo(n.dem, ho::contains);
		}
		bo += bo(s.viec.entrySet(), e -> viec.contains(e.getKey()) && e.getValue() != null && e.getValue() >= 0 && e.getValue() <= VungDat.NOT_VIEC);
		bo += bo(s.dem, ho::contains);
		for (List<Bai> ds : s.bai.values()) bo += bo(ds, SoHat::baiDung);
		// giá trị null ở ba bảng dưới thì ném lúc trả thưởng hay lúc đất ngân
		bo += bo(s.congCau.values(), Objects::nonNull);
		bo += bo(s.congViec.values(), Objects::nonNull);
		bo += bo(s.ten.values(), Objects::nonNull);
		return bo;
	}

	private static <T> int bo(Collection<T> c, Predicate<T> dung) {
		int truoc = c.size();
		c.removeIf(dung.negate());
		return truoc - c.size();
	}

	private static boolean cauDung(int[] c) {
		return c != null && c.length > 0 && Arrays.stream(c).allMatch(x -> x >= 0 && x <= Cau.CAO_NHAT);
	}

	private static boolean baiDung(Bai b) {
		return !b.cau.isEmpty() && b.cau.stream().allMatch(SoHat::cauDung);
	}

	private static void soatBai(Bai b) {
		Objects.requireNonNull(b, "bai");
		Objects.requireNonNull(b.ten, "bai.ten");
		Objects.requireNonNull(b.cau, "bai.cau");
	}
}
