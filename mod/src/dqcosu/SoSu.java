package dqcosu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import dqchung.CongTac;
import dqchung.Dia;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Sổ world/quantri/cosu.json (vụ án) và cosu-ditich.json (di tích đã quét, chunk đủ; tính lại được). Toạ độ chỉ nằm ở đây. */
final class SoSu {
	private static final int PHIEN_BAN = 1;
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");

	static final class DiTich {
		/** "x,z" của chunk gốc + "@" + ct. */
		String id;
		String ct;
		String ten;
		String ho;
		int mx, mz;
		int[] hop;
		String nuoc;
		@Nullable BlockPos hoKhai;
		int lan;
	}

	static final class Vu {
		String ma, kieu;
		int v;
		/** Vai (A, B, C, D, E) -> id di tích; A là nơi chính. */
		Map<String, String> noi = new LinkedHashMap<>();
		/** Vế -> mã lựa chọn đúng. */
		Map<String, String> that = new LinkedHashMap<>();
		/** Vế -> các mã, thứ tự đã xáo. */
		Map<String, List<String>> luaChon = new LinkedHashMap<>();
		/** Mẩu -> chỗ trống -> giá trị (gồm "" -> ràng buộc đã mã hoá). */
		Map<String, Map<String, String>> tham = new LinkedHashMap<>();
		/** Mẩu đã đào -> ai. */
		Map<String, Set<UUID>> tim = new LinkedHashMap<>();
		/** Chỗ chôn. */
		int cx, cz;
		/** Chỗ trống của câu mở, lời luận, Lời Để Lại và sách. */
		Map<String, String> loi = new LinkedHashMap<>();
		int sai;
		long khoaToi;
		TrangThai tt = TrangThai.KIN;
		Set<UUID> cong = new LinkedHashSet<>();
		/** Ai có công đúng lúc luận đúng: chỉ họ được phần luận. */
		Set<UUID> congLuan = new LinkedHashSet<>();
		int soNguoi;
		double heSai;
		@Nullable BlockPos hom;
		long xongPhut;
	}

	/** Chưa có mẩu; có mẩu; luận đúng, chờ hòm; đã khép. */
	enum TrangThai { KIN, MO, LUAN, XONG }

	static final class So {
		transient boolean ngung;
		long phut;
		Map<String, String> kinhDo = new LinkedHashMap<>();
		Map<String, DiTich> di = new LinkedHashMap<>();
		List<Vu> vu = new ArrayList<>();
		Map<String, LuatNuoc> luat = new LinkedHashMap<>();
		Map<UUID, String> ten = new LinkedHashMap<>();
	}

	static final class LuatNuoc {
		String chon;
		long doiPhut;
	}

	/** moc, dangVung thêm sau: sổ cũ không có thì đọc ra null. */
	private record TepDiTich(int v, List<String> vungXong, List<QuetDiTich.Thay> ds, Map<String, String> du, int dang, @Nullable Map<String, Long> moc, @Nullable Map<String, Integer> dangVung) {}

	private static final Gson GSON = new GsonBuilder().registerTypeAdapter(BlockPos.class, new TypeAdapter<BlockPos>() {
		@Override
		public void write(JsonWriter o, BlockPos p) throws IOException {
			o.beginArray().value(p.getX()).value(p.getY()).value(p.getZ()).endArray();
		}

		@Override
		public BlockPos read(JsonReader in) throws IOException {
			in.beginArray();
			BlockPos p = new BlockPos(in.nextInt(), in.nextInt(), in.nextInt());
			in.endArray();
			return p;
		}
	}.nullSafe()).create();

	static So so = new So();
	/** Nội dung đã ghi (hay đã đọc) gần nhất; rỗng = chưa có tệp. */
	static String daGhi = "", daGhiDiTich = "";
	/** Số lần đã mã hoá sổ di tích; bài thử chỉ đọc. */
	static int demMaDiTich;
	/** null = chưa mở sổ. */
	static @Nullable Path tep, tepDiTich;

	private SoSu() {}

	/** Chỉ mở khi hệ bật, và chỉ một lần cho tới khi server dừng: tắt rồi bật lại dùng tiếp bản trong RAM. */
	static void mo(MinecraftServer s) {
		if (tep != null || !CongTac.bat("cosu")) return;
		Path goc = s.getWorldPath(LevelResource.ROOT);
		tep = goc.resolve("quantri/cosu.json");
		tepDiTich = goc.resolve("quantri/cosu-ditich.json");
		doc();
		docDiTich();
	}

	static void dong() {
		tep = null;
		tepDiTich = null;
		so = new So();
		daGhi = "";
		daGhiDiTich = "";
	}

	/** Đọc lại sổ vụ án từ tep. Hỏng thì đổi tên .hong và ngưng hệ; còn .hong mà không có sổ thì vẫn ngưng. */
	static void doc() {
		so = new So();
		daGhi = "";
		Path hong = tep.resolveSibling(tep.getFileName() + ".hong");
		if (!Files.exists(tep)) {
			if (Files.exists(hong)) {
				so.ngung = true;
				LOG.error("[CoSu] con {} chua xu ly, he ngung; khoi phuc hoac xoa tep do roi bat lai server", hong);
			}
			return;
		}
		try {
			so = docSo(Files.readString(tep));
			daGhi = ghi(so);
		} catch (Exception e) {
			so = new So();
			so.ngung = true;
			LOG.error("[CoSu] {} hong, he ngung; ban hong doi ten thanh .hong", tep, e);
			doiHong(tep);
		}
	}

	/** Sổ di tích chỉ là bản tính lại được: hỏng thì đổi tên rồi quét lại, hệ không ngưng. */
	static void docDiTich() {
		daGhiDiTich = "";
		if (tepDiTich == null || !Files.exists(tepDiTich)) return;
		try {
			String chu = Files.readString(tepDiTich);
			TepDiTich t = GSON.fromJson(chu, TepDiTich.class);
			if (t == null || t.v() != PHIEN_BAN) throw new IllegalStateException("phien ban la");
			QuetDiTich.Kho k = new QuetDiTich.Kho();
			for (QuetDiTich.Thay x : t.ds()) {
				if (x.ct() == null || x.hop().length != 6) throw new IllegalStateException("di tich thieu truong");
				k.ds.put(QuetDiTich.id(x), x);
			}
			t.du().forEach((ten, b64) -> {
				ByteBuffer b = ByteBuffer.wrap(Base64.getDecoder().decode(b64));
				long[] a = new long[16];
				for (int i = 0; i < 16; i++) a[i] = b.getLong();
				k.du.put(ten, a);
			});
			// RAM đã có lượt quét mới hơn thì chỉ bù chỗ thiếu, không nhận số vùng cũ
			if (QuetDiTich.kho.vungXong.isEmpty()) {
				k.vungXong.addAll(t.vungXong());
				if (t.moc() != null) k.moc.putAll(t.moc());
				if (t.dangVung() != null) k.dangVung.putAll(t.dangVung());
			}
			QuetDiTich.Kho dich = QuetDiTich.kho;
			// kho trống thì sau khi nạp nó đúng bằng tệp, không phải ghi lại
			boolean sach = !dich.doi && dich.vungXong.isEmpty() && dich.ds.isEmpty() && dich.du.isEmpty();
			QuetDiTich.gop(dich, k);
			if (sach) dich.doi = false;
			daGhiDiTich = chu;
		} catch (Exception e) {
			LOG.error("[CoSu] {} hong, quet lai; ban hong doi ten thanh .hong", tepDiTich, e);
			doiHong(tepDiTich);
			QuetDiTich.kho.doi = true;
		}
	}

	private static void doiHong(Path p) {
		try {
			Files.move(p, p.resolveSibling(p.getFileName() + ".hong"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException x) {
			LOG.error("[CoSu] khong doi ten duoc {}", p, x);
		}
	}

	/** Chỉ ghi khi nội dung đổi; chưa có gì đáng giữ thì không tạo tệp. */
	static void luu() {
		if (tep != null && !so.ngung && !(daGhi.isEmpty() && so.vu.isEmpty() && so.di.isEmpty() && so.luat.isEmpty() && so.phut == 0)) {
			String moi = ghi(so);
			if (!moi.equals(daGhi)) {
				daGhi = moi;
				Dia.viet(tep, moi);
			}
		}
		if (tepDiTich == null) return;
		QuetDiTich.Kho k = QuetDiTich.kho;
		// mã hoá cả sổ di tích tốn nhiều mili giây ở thế giới lớn: chỉ làm khi kho đã đổi
		if (!k.doi || daGhiDiTich.isEmpty() && k.vungXong.isEmpty() && k.ds.isEmpty() && k.du.isEmpty()) return;
		k.doi = false;
		demMaDiTich++;
		Map<String, String> du = new LinkedHashMap<>();
		k.du.keySet().stream().sorted().forEach(ten -> {
			ByteBuffer b = ByteBuffer.allocate(128);
			for (long x : k.du.get(ten)) b.putLong(x);
			du.put(ten, Base64.getEncoder().encodeToString(b.array()));
		});
		String moi = GSON.toJson(new TepDiTich(PHIEN_BAN, List.copyOf(k.vungXong), List.copyOf(k.ds.values()), du, k.dang, k.moc, k.dangVung));
		if (moi.equals(daGhiDiTich)) return;
		daGhiDiTich = moi;
		Dia.viet(tepDiTich, moi);
	}

	static String ghi(So s) {
		JsonObject o = GSON.toJsonTree(s).getAsJsonObject();
		o.addProperty("v", PHIEN_BAN);
		return o.toString();
	}

	/** Thiếu trường hay sai kiểu thì ném lỗi, cả tệp coi là hỏng. */
	static So docSo(String chu) {
		JsonObject o = JsonParser.parseString(chu).getAsJsonObject();
		if (o.get("v").getAsInt() != PHIEN_BAN) throw new IllegalStateException("phien ban la: " + o.get("v"));
		for (String k : List.of("phut", "kinhDo", "di", "vu", "luat", "ten")) Objects.requireNonNull(o.get(k), k);
		So s = GSON.fromJson(o, So.class);
		for (DiTich d : s.di.values()) {
			Objects.requireNonNull(d.id, "di.id");
			Objects.requireNonNull(d.ct, "di.ct");
			if (d.hop == null || d.hop.length != 6) throw new IllegalStateException("di.hop " + d.id);
		}
		for (Vu v : s.vu) {
			Objects.requireNonNull(v.ma, "vu.ma");
			Objects.requireNonNull(v.kieu, "vu.kieu");
			Objects.requireNonNull(v.tt, "vu.tt");
			Objects.requireNonNull(v.noi, "vu.noi");
			Objects.requireNonNull(v.that, "vu.that");
			Objects.requireNonNull(v.luaChon, "vu.luaChon");
			Objects.requireNonNull(v.tham, "vu.tham");
			Objects.requireNonNull(v.tim, "vu.tim");
			Objects.requireNonNull(v.loi, "vu.loi");
			Objects.requireNonNull(v.cong, "vu.cong");
			Objects.requireNonNull(v.congLuan, "vu.congLuan");
		}
		return s;
	}

	static @Nullable Vu vu(String ma) {
		for (Vu v : so.vu) if (v.ma.equals(ma)) return v;
		return null;
	}

	/** Các vụ có dùng di tích này. */
	static List<Vu> vuCua(DiTich d) {
		return so.vu.stream().filter(v -> v.noi.containsValue(d.id)).toList();
	}

	/** Mã các mẩu của vụ nằm ở di tích này; jar không có kịch bản thì rỗng. */
	static List<String> mauO(Vu v, DiTich d) {
		KichBan.Bo b = KichBan.bo(v.ma);
		if (b == null) return List.of();
		return b.mau().stream().filter(m -> d.id.equals(v.noi.get(m.o()))).map(KichBan.Mau::ma).toList();
	}
}
