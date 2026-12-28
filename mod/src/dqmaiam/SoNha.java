package dqmaiam;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dqchung.CongTac;
import dqchung.Dia;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Sổ world/quantri/maiam.json: chỗ lò, điểm đo, chuyện nhà. Không giữ thứ gì người chơi đã trả tiền. */
final class SoNha {
	private static final int PHIEN_BAN = 1;
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");

	static final class Lo {
		int id;
		int x, y, z;
		String ten = "";
		/** null = lò trống. */
		@Nullable UUID chu;
		long lap;
		/** null = chưa đo. */
		@Nullable DoSo do_;
		/** seq của dòng chuyện mới nhất. */
		long seq;
		List<Chuyen> chuyen = new ArrayList<>();
		/** Mã khách -> số chuyện đã nghe. */
		Map<String, Integer> khach = new LinkedHashMap<>();
		long khachSau;
		Map<UUID, Khoe> khoe = new LinkedHashMap<>();
		Map<UUID, Loi> loi = new LinkedHashMap<>();
		/** Vai -> UUID thực thể đang dựng quanh lò (Vat). */
		Map<String, UUID> vat = new LinkedHashMap<>();

		BlockPos cho() {
			return new BlockPos(x, y, z);
		}
	}

	static final class DoSo {
		long luc;
		int diem;
		/** Nhóm -> các loại đã có. */
		Map<String, List<String>> nhom = new LinkedHashMap<>();
		Set<String> phong = new LinkedHashSet<>();
	}

	record Chuyen(long seq, long ngay, String ma, @Nullable UUID ai, String ten, String them) {}

	/** ten = tên người, mon = id món, tp = thành phần hình, anh = có ánh phép. */
	record Khoe(String ten, String mon, JsonObject tp, boolean anh) {}

	record Loi(String ten, long ngay, String chu) {}

	/** tu = lúc dọn vào, để chọn chủ mới. */
	record O(int lo, String ten, long tu) {}

	static final class So {
		boolean ngung;
		/** id cho lò kế tiếp. */
		int ke = 1;
		/** Số phút server đã có người chơi. */
		long phut;
		Map<Integer, Lo> lo = new LinkedHashMap<>();
		Map<UUID, O> o = new LinkedHashMap<>();
		/** Các quãng "maiam.vang" (hay cha nó) tắt, mỗi quãng {từ, đến} theo ms; đến = 0 là đang tắt. */
		List<long[]> tat = new ArrayList<>();
	}

	private static final int TOI_DA_TAT = 64;

	static So so = new So();
	/** Nội dung sổ đã ghi (hay đã đọc) gần nhất; rỗng = chưa có tệp. */
	static String daGhi = "";
	static @Nullable Path tep;

	private SoNha() {}

	static void mo(MinecraftServer s) {
		tep = s.getWorldPath(LevelResource.ROOT).resolve("quantri/maiam.json");
		doc();
	}

	static void dong() {
		tep = null;
		so = new So();
		daGhi = "";
	}

	/** Đọc lại sổ từ tep. Hỏng thì đổi tên .hong và ngưng hệ; còn .hong mà không có sổ thì vẫn ngưng. */
	static void doc() {
		so = new So();
		daGhi = "";
		Path hong = tep.resolveSibling(tep.getFileName() + ".hong");
		if (!Files.exists(tep)) {
			if (Files.exists(hong)) {
				so.ngung = true;
				LOG.error("[MaiAm] con {} chua xu ly, he ngung; khoi phuc hoac xoa tep do roi bat lai server", hong);
			}
			return;
		}
		try {
			so = docSo(JsonParser.parseString(Files.readString(tep)).getAsJsonObject());
			daGhi = ghi().toString();
		} catch (Exception e) {
			so = new So();
			so.ngung = true;
			LOG.error("[MaiAm] {} hong, he ngung; ban hong doi ten thanh .hong", tep, e);
			try {
				Files.move(tep, hong, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException x) {
				LOG.error("[MaiAm] khong doi ten duoc {}", tep, x);
			}
		}
	}

	/** Chỉ ghi khi nội dung đổi; chưa có gì đáng giữ thì không tạo tệp. */
	static void luu() {
		if (tep == null || so.ngung || daGhi.isEmpty() && so.lo.isEmpty() && so.o.isEmpty() && so.phut == 0) return;
		String moi = ghi().toString();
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

	/** Gọi mỗi nhịp giây: mở hay đóng một quãng tắt khi công tắc đổi. Chỉ ghi vào sổ, không đụng hồ sơ người chơi. */
	static void moc(boolean bat, long nay) {
		long[] cuoi = so.tat.isEmpty() ? null : so.tat.getLast();
		if (bat != (cuoi != null && cuoi[1] == 0)) return;
		if (bat) {
			cuoi[1] = nay;
			if (nay <= cuoi[0]) so.tat.removeLast();
		} else {
			so.tat.add(new long[] {nay, 0});
			if (so.tat.size() > TOI_DA_TAT) { // gộp hai quãng cũ nhất: thà tính thiếu hơn trả bù
				so.tat.get(1)[0] = so.tat.get(0)[0];
				so.tat.removeFirst();
			}
		}
		luu();
	}

	/** Số ms hệ tắt nằm trong quãng [tu, den]. */
	static long msTat(long tu, long den) {
		long ms = 0;
		for (long[] k : so.tat) ms += Math.max(0, Math.min(den, k[1] == 0 ? den : k[1]) - Math.max(tu, k[0]));
		return ms;
	}

	static void nhacHong(MinecraftServer s, ServerPlayer p) {
		if (so.ngung && CongTac.bat("maiam") && s.getPlayerList().isOp(p.nameAndId())) {
			p.sendSystemMessage(Component.literal("Sổ Mái Ấm đang hỏng, hệ đang ngưng. Xem log server.").withStyle(x -> x.withInsertion("qt:hien")));
		}
	}

	static @Nullable Lo loCua(UUID u) {
		O o = so.o.get(u);
		return o == null ? null : so.lo.get(o.lo());
	}

	/** Người ở lò này, người vào sớm nhất đứng đầu. */
	static List<UUID> cuDan(Lo l) {
		return so.o.entrySet().stream().filter(e -> e.getValue().lo() == l.id)
			.sorted(Comparator.comparingLong((Map.Entry<UUID, O> e) -> e.getValue().tu())).map(Map.Entry::getKey).toList();
	}

	/** Lò gần nhất cách điểm này không quá ngang (theo mặt bằng) và cao; người gọi tự soát chiều Overworld. */
	static @Nullable Lo loGan(double x, double y, double z, double ngang, double cao) {
		Lo gan = null;
		double min = Double.MAX_VALUE;
		for (Lo l : so.lo.values()) {
			double dx = x - (l.x + 0.5), dy = y - l.y, dz = z - (l.z + 0.5);
			double mat = dx * dx + dz * dz;
			if (mat > ngang * ngang || Math.abs(dy) > cao || mat + dy * dy >= min) continue;
			min = mat + dy * dy;
			gan = l;
		}
		return gan;
	}

	// ---------- Ghi ----------
	static JsonObject ghi() {
		JsonObject g = new JsonObject();
		g.addProperty("v", PHIEN_BAN);
		g.addProperty("ke", so.ke);
		g.addProperty("phut", so.phut);
		JsonObject lo = new JsonObject();
		so.lo.forEach((id, l) -> lo.add(Integer.toString(id), ghiLo(l)));
		g.add("lo", lo);
		JsonObject o = new JsonObject();
		so.o.forEach((u, x) -> {
			JsonObject j = new JsonObject();
			j.addProperty("lo", x.lo());
			j.addProperty("ten", x.ten());
			j.addProperty("tu", x.tu());
			o.add(u.toString(), j);
		});
		g.add("o", o);
		if (!so.tat.isEmpty()) {
			JsonArray tat = new JsonArray();
			for (long[] k : so.tat) {
				JsonArray x = new JsonArray();
				x.add(k[0]);
				x.add(k[1]);
				tat.add(x);
			}
			g.add("tat", tat);
		}
		return g;
	}

	private static JsonObject ghiLo(Lo l) {
		JsonObject j = new JsonObject();
		j.addProperty("x", l.x);
		j.addProperty("y", l.y);
		j.addProperty("z", l.z);
		j.addProperty("ten", l.ten);
		if (l.chu != null) j.addProperty("chu", l.chu.toString());
		j.addProperty("lap", l.lap);
		if (l.do_ != null) {
			JsonObject d = new JsonObject();
			d.addProperty("luc", l.do_.luc);
			d.addProperty("diem", l.do_.diem);
			JsonObject nhom = new JsonObject();
			l.do_.nhom.forEach((k, v) -> nhom.add(k, mang(v)));
			d.add("nhom", nhom);
			d.add("phong", mang(l.do_.phong));
			j.add("do", d);
		}
		j.addProperty("seq", l.seq);
		JsonArray chuyen = new JsonArray();
		for (Chuyen c : l.chuyen) {
			JsonObject x = new JsonObject();
			x.addProperty("seq", c.seq());
			x.addProperty("ngay", c.ngay());
			x.addProperty("ma", c.ma());
			if (c.ai() != null) x.addProperty("ai", c.ai().toString());
			x.addProperty("ten", c.ten());
			x.addProperty("them", c.them());
			chuyen.add(x);
		}
		j.add("chuyen", chuyen);
		JsonObject khach = new JsonObject();
		l.khach.forEach(khach::addProperty);
		j.add("khach", khach);
		j.addProperty("khachSau", l.khachSau);
		JsonObject khoe = new JsonObject();
		l.khoe.forEach((u, k) -> {
			JsonObject x = new JsonObject();
			x.addProperty("ten", k.ten());
			x.addProperty("mon", k.mon());
			x.add("tp", k.tp().deepCopy());
			x.addProperty("anh", k.anh());
			khoe.add(u.toString(), x);
		});
		j.add("khoe", khoe);
		JsonObject loi = new JsonObject();
		l.loi.forEach((u, k) -> {
			JsonObject x = new JsonObject();
			x.addProperty("ten", k.ten());
			x.addProperty("ngay", k.ngay());
			x.addProperty("chu", k.chu());
			loi.add(u.toString(), x);
		});
		j.add("loi", loi);
		if (!l.vat.isEmpty()) {
			JsonObject vat = new JsonObject();
			l.vat.forEach((vai, u) -> vat.addProperty(vai, u.toString()));
			j.add("vat", vat);
		}
		return j;
	}

	private static JsonArray mang(Iterable<String> ds) {
		JsonArray a = new JsonArray();
		for (String s : ds) a.add(s);
		return a;
	}

	// ---------- Đọc: thiếu trường hay sai kiểu thì ném lỗi, cả tệp coi là hỏng ----------
	private static So docSo(JsonObject g) {
		if (g.get("v").getAsInt() != PHIEN_BAN) throw new IllegalStateException("phien ban la: " + g.get("v"));
		So s = new So();
		s.ke = g.get("ke").getAsInt();
		s.phut = g.get("phut").getAsLong();
		for (var e : g.getAsJsonObject("lo").entrySet()) {
			int id = Integer.parseInt(e.getKey());
			s.lo.put(id, docLo(id, e.getValue().getAsJsonObject()));
		}
		for (var e : g.getAsJsonObject("o").entrySet()) {
			JsonObject j = e.getValue().getAsJsonObject();
			s.o.put(UUID.fromString(e.getKey()), new O(j.get("lo").getAsInt(), j.get("ten").getAsString(), j.get("tu").getAsLong()));
		}
		// sổ cũ hay chưa từng tắt thì không có khoá này
		if (g.has("tat")) for (JsonElement e : g.getAsJsonArray("tat")) {
			JsonArray x = e.getAsJsonArray();
			s.tat.add(new long[] {x.get(0).getAsLong(), x.get(1).getAsLong()});
		}
		return s;
	}

	private static Lo docLo(int id, JsonObject j) {
		Lo l = new Lo();
		l.id = id;
		l.x = j.get("x").getAsInt();
		l.y = j.get("y").getAsInt();
		l.z = j.get("z").getAsInt();
		l.ten = j.get("ten").getAsString();
		if (j.has("chu")) l.chu = UUID.fromString(j.get("chu").getAsString());
		l.lap = j.get("lap").getAsLong();
		if (j.has("do")) {
			JsonObject d = j.getAsJsonObject("do");
			DoSo so = new DoSo();
			so.luc = d.get("luc").getAsLong();
			so.diem = d.get("diem").getAsInt();
			for (var e : d.getAsJsonObject("nhom").entrySet()) {
				List<String> loai = new ArrayList<>();
				for (JsonElement x : e.getValue().getAsJsonArray()) loai.add(x.getAsString());
				so.nhom.put(e.getKey(), loai);
			}
			for (JsonElement x : d.getAsJsonArray("phong")) so.phong.add(x.getAsString());
			l.do_ = so;
		}
		l.seq = j.get("seq").getAsLong();
		for (JsonElement e : j.getAsJsonArray("chuyen")) {
			JsonObject x = e.getAsJsonObject();
			l.chuyen.add(new Chuyen(x.get("seq").getAsLong(), x.get("ngay").getAsLong(), x.get("ma").getAsString(), x.has("ai") ? UUID.fromString(x.get("ai").getAsString()) : null,
				x.get("ten").getAsString(), x.get("them").getAsString()));
		}
		for (var e : j.getAsJsonObject("khach").entrySet()) l.khach.put(e.getKey(), e.getValue().getAsInt());
		l.khachSau = j.get("khachSau").getAsLong();
		for (var e : j.getAsJsonObject("khoe").entrySet()) {
			JsonObject x = e.getValue().getAsJsonObject();
			l.khoe.put(UUID.fromString(e.getKey()), new Khoe(x.get("ten").getAsString(), x.get("mon").getAsString(), x.getAsJsonObject("tp"), x.get("anh").getAsBoolean()));
		}
		for (var e : j.getAsJsonObject("loi").entrySet()) {
			JsonObject x = e.getValue().getAsJsonObject();
			l.loi.put(UUID.fromString(e.getKey()), new Loi(x.get("ten").getAsString(), x.get("ngay").getAsLong(), x.get("chu").getAsString()));
		}
		// sổ chưa có thực thể nào thì không có khoá này
		if (j.has("vat")) for (var e : j.getAsJsonObject("vat").entrySet()) l.vat.put(e.getKey(), UUID.fromString(e.getValue().getAsString()));
		return l;
	}
}
