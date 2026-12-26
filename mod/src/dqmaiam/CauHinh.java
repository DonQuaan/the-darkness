package dqmaiam;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Cấu hình dq-maiam.json. Thiếu tệp, thiếu khoá hay khoá hỏng thì khoá đó dùng mặc định. */
final class CauHinh {
	private static final Logger LOG = LoggerFactory.getLogger("dqmaiam");

	/** 14 nhóm tiện nghi, theo thứ tự ưu tiên khi một khối khớp hai nhóm ở cùng mức. */
	static final List<String> NHOM = List.of("giuong", "ghe", "ban", "den", "tham", "cay", "sach", "bep", "nhac", "rem", "tranh", "tuong", "be", "trung");

	/** Một điều kiện của phòng: tổng số khối (theoLoai = số loại) khớp các mục phải đạt so. Mục: "@nhóm", "@chua", id, "#thẻ", mẫu có *. */
	record DieuKien(List<String> muc, int so, boolean theoLoai) {}

	static int loToiDa, cachLo, timBep, vungNgang, vungCao, doRong, doCao, doMoiNhip, doNghiGiay, doHanPhut;
	static int diemKhanhThanh, cayGiay, yenGiay, nguGiay, keGiay, keDong, chuyenToiDa, khachNghiGiay, khachCachPhut, khachOGiay, khachToiDa, nutXa;
	static double doMsToiDa, dongNguoi, vangPhutMoiGio, vangTran;
	static int[] diemLoai;
	/** "nguoi" = hình người; "chu" = chỉ chữ nổi. */
	static String khachHinh;
	/** Đúng 10 dòng, bậc 1 ở đầu. */
	static List<NangLo.Bac> bac;
	static final Map<String, List<String>> nhom = new LinkedHashMap<>();
	static final Map<String, List<String>> thucThe = new LinkedHashMap<>();
	static List<String> chua;
	static final Map<String, List<DieuKien>> phong = new LinkedHashMap<>();
	/** Khối -> nhóm của nó; dựng bằng dungBang() khi thẻ đã nạp. */
	static final Map<Block, String> traKhoi = new LinkedHashMap<>();
	/** Khối chứa đồ; dựng cùng traKhoi. */
	static final Set<Block> khoiChua = new LinkedHashSet<>();

	static {
		macDinh();
	}

	private CauHinh() {}

	private static void macDinh() {
		loToiDa = 200;
		cachLo = 24;
		timBep = 5;
		vungNgang = 16;
		vungCao = 8;
		doRong = 49;
		doCao = 25;
		doMoiNhip = 2000;
		doNghiGiay = 60;
		doHanPhut = 10;
		doMsToiDa = 42;
		diemLoai = new int[] {4, 3, 2};
		diemKhanhThanh = 5;
		cayGiay = 10;
		yenGiay = 120;
		nguGiay = 60;
		dongNguoi = 1.5;
		vangPhutMoiGio = 10;
		vangTran = 0.5;
		keGiay = 60;
		keDong = 3;
		chuyenToiDa = 60;
		khachNghiGiay = 180;
		khachCachPhut = 60;
		khachOGiay = 300;
		khachToiDa = 3;
		khachHinh = "nguoi";
		nutXa = 64;
		bac = List.of(
			dong(0, 0, 60, 1, 3, 0.25, 4, Map.of("minecraft:cobblestone", 16)),
			dong(10, 350, 75, 1, 3, 0.25, 4, Map.of("#minecraft:logs", 128, "minecraft:emerald", 16)),
			dong(20, 700, 90, 1, 3, 0.25, 4, Map.of("#minecraft:logs", 256, "minecraft:emerald", 32)),
			dong(32, 1600, 110, 2, 4, 0.35, 6, Map.of("minecraft:emerald", 64, "minecraft:slime_block", 16)),
			dong(45, 2650, 130, 2, 4, 0.35, 6, Map.of("minecraft:emerald", 128, "minecraft:slime_block", 32)),
			dong(60, 4400, 150, 2, 4, 0.35, 6, Map.of("minecraft:emerald", 192, "minecraft:slime_block", 48)),
			dong(75, 6500, 170, 2, 4, 0.35, 6, Map.of("minecraft:emerald", 256, "minecraft:netherite_ingot", 1)),
			dong(88, 9000, 190, 3, 6, 0.5, 8, Map.of("minecraft:emerald", 384, "minecraft:netherite_ingot", 1)),
			dong(101, 12000, 215, 3, 6, 0.5, 8, Map.of("minecraft:emerald", 512, "minecraft:netherite_ingot", 2)),
			dong(115, 15500, 240, 3, 6, 0.5, 8, Map.of("minecraft:emerald", 768, "minecraft:netherite_ingot", 2)));
		nhom.clear();
		nhom("giuong", "#minecraft:beds");
		nhom("ghe", "#minecraft:stairs");
		nhom("ban", "minecraft:crafting_table", "minecraft:cartography_table", "minecraft:fletching_table", "minecraft:smithing_table", "minecraft:loom");
		nhom("den", "#minecraft:lanterns", "#minecraft:candles", "minecraft:sea_lantern", "minecraft:glowstone", "minecraft:shroomlight", "minecraft:end_rod",
			"minecraft:redstone_lamp", "beautify:lamp_*");
		nhom("tham", "#minecraft:wool_carpets", "minecraft:moss_carpet", "farmersdelight:canvas_rug", "farmersdelight:full_tatami_mat");
		nhom("cay", "#minecraft:flower_pots", "minecraft:azalea", "minecraft:flowering_azalea", "minecraft:big_dripleaf", "beautify:hanging_pot");
		nhom("sach", "#c:bookshelves", "minecraft:chiseled_bookshelf", "minecraft:lectern", "beautify:bookstack");
		nhom("bep", "minecraft:furnace", "minecraft:smoker", "minecraft:cauldron", "farmersdelight:stove", "farmersdelight:cooking_pot", "farmersdelight:cutting_board",
			"farmersdelight:skillet", "cookingforblockheads:oven", "cookingforblockheads:fridge", "cookingforblockheads:sink", "cookingforblockheads:toaster");
		nhom("nhac", "minecraft:note_block", "minecraft:jukebox", "minecraft:bell", "xercamusic:*");
		nhom("rem", "#minecraft:banners", "beautify:*_blinds", "shutterup:*");
		nhom("tranh");
		nhom("tuong", "#minecraft:copper_golem_statues", "#minecraft:skulls");
		nhom("be", "minecraft:water_cauldron", "minecraft:conduit", "minecraft:sea_pickle", "#minecraft:corals", "minecraft:kelp", "minecraft:seagrass", "minecraft:lily_pad");
		nhom("trung", "minecraft:decorated_pot", "#minecraft:wooden_shelves", "minecraft:dragon_egg", "minecraft:lodestone", "minecraft:beacon", "blahaj:*");
		thucThe.clear();
		thucThe.put("tranh", List.of("minecraft:painting", "minecraft:item_frame", "minecraft:glow_item_frame", "exposure:photograph_frame", "exposure:glass_photograph_frame",
			"xercapaint:canvas"));
		thucThe.put("tuong", List.of("minecraft:armor_stand", "strawstatues:straw_statue"));
		chua = List.of("minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "#minecraft:shulker_boxes", "#minecraft:copper_chests");
		phong.clear();
		phong.put("thu", List.of(dk(12, false, "@sach"), dk(1, false, "minecraft:lectern")));
		phong.put("kho", List.of(dk(8, false, "@chua"), dk(2, true, "@trung", "@tuong")));
		phong.put("xuong", List.of(dk(1, false, "minecraft:crafting_table"), dk(1, false, "#minecraft:anvil"), dk(1, false, "minecraft:grindstone", "minecraft:smithing_table")));
		phong.put("ngu", List.of(dk(1, false, "@giuong"), dk(1, false, "@tham"), dk(1, false, "@den")));
	}

	private static NangLo.Bac dong(int tienNghi, int xp, int tran, int o, int nap, double suc, int mau, Map<String, Integer> nop) {
		return new NangLo.Bac(tienNghi, nop, xp, tran, o, nap, suc, mau);
	}

	private static void nhom(String ten, String... muc) {
		nhom.put(ten, List.of(muc));
	}

	private static DieuKien dk(int so, boolean theoLoai, String... muc) {
		return new DieuKien(List.of(muc), so, theoLoai);
	}

	static void doc(Path tep) {
		macDinh();
		if (!Files.exists(tep)) return;
		JsonObject o;
		try {
			o = JsonParser.parseString(Files.readString(tep)).getAsJsonObject();
		} catch (Exception e) {
			LOG.error("[MaiAm] khong doc duoc {}, dung mac dinh: {}", tep, e.toString());
			return;
		}
		khoa(o, "loToiDa", v -> loToiDa = so(v, 1, 10_000));
		khoa(o, "cachLo", v -> cachLo = so(v, 0, 1000));
		khoa(o, "timBep", v -> timBep = so(v, 1, 16));
		khoa(o, "vungNgang", v -> vungNgang = so(v, 1, 64));
		khoa(o, "vungCao", v -> vungCao = so(v, 1, 64));
		khoa(o, "doRong", v -> doRong = so(v, 1, 97));
		khoa(o, "doCao", v -> doCao = so(v, 1, 65));
		khoa(o, "doMoiNhip", v -> doMoiNhip = so(v, 1, 100_000));
		khoa(o, "doNghiGiay", v -> doNghiGiay = so(v, 0, 3600));
		khoa(o, "doHanPhut", v -> doHanPhut = so(v, 1, 1440));
		khoa(o, "doMsToiDa", v -> doMsToiDa = thuc(v, 0, 1000));
		khoa(o, "diemLoai", v -> {
			var a = v.getAsJsonArray();
			int[] moi = new int[a.size()];
			for (int i = 0; i < moi.length; i++) moi[i] = so(a.get(i), 0, 100);
			diemLoai = moi;
		});
		khoa(o, "diemKhanhThanh", v -> diemKhanhThanh = so(v, 0, 100));
		khoa(o, "bac", v -> {
			var a = v.getAsJsonArray();
			if (a.size() != 10) throw new IllegalArgumentException("bac can dung 10 dong, co " + a.size());
			List<NangLo.Bac> moi = new ArrayList<>();
			for (JsonElement e : a) moi.add(docBac(e.getAsJsonObject()));
			bac = List.copyOf(moi);
		});
		khoa(o, "cayGiay", v -> cayGiay = so(v, 1, 600));
		khoa(o, "yenGiay", v -> yenGiay = so(v, 1, 3600));
		khoa(o, "nguGiay", v -> nguGiay = so(v, 1, 3600));
		khoa(o, "dongNguoi", v -> dongNguoi = thuc(v, 1, 10));
		khoa(o, "vangPhutMoiGio", v -> vangPhutMoiGio = thuc(v, 0, 600));
		khoa(o, "vangTran", v -> vangTran = thuc(v, 0, 1));
		khoa(o, "keGiay", v -> keGiay = so(v, 1, 3600));
		khoa(o, "keDong", v -> keDong = so(v, 0, 20));
		khoa(o, "chuyenToiDa", v -> chuyenToiDa = so(v, 1, 1000));
		khoa(o, "khachNghiGiay", v -> khachNghiGiay = so(v, 1, 3600));
		khoa(o, "khachCachPhut", v -> khachCachPhut = so(v, 0, 100_000));
		khoa(o, "khachOGiay", v -> khachOGiay = so(v, 1, 3600));
		khoa(o, "khachToiDa", v -> khachToiDa = so(v, 0, 100));
		khoa(o, "khachHinh", v -> {
			String h = v.getAsString();
			if (!h.equals("nguoi") && !h.equals("chu")) throw new IllegalArgumentException("khachHinh la nguoi hoac chu: " + h);
			khachHinh = h;
		});
		khoa(o, "nutXa", v -> nutXa = so(v, 0, 10_000));
		khoa(o, "nhom", v -> nhom.putAll(docNhom(v.getAsJsonObject())));
		khoa(o, "thucThe", v -> thucThe.putAll(docNhom(v.getAsJsonObject())));
		khoa(o, "chua", v -> chua = chuoi(v));
		khoa(o, "phong", v -> {
			Map<String, List<DieuKien>> moi = new LinkedHashMap<>();
			for (var e : v.getAsJsonObject().entrySet()) {
				if (!phong.containsKey(e.getKey())) throw new IllegalArgumentException("phong la: " + e.getKey());
				List<DieuKien> ds = new ArrayList<>();
				for (JsonElement x : e.getValue().getAsJsonArray()) {
					JsonObject d = x.getAsJsonObject();
					ds.add(new DieuKien(chuoi(d.get("muc")), so(d.get("so"), 1, 100_000), d.has("loai") && d.get("loai").getAsBoolean()));
				}
				moi.put(e.getKey(), List.copyOf(ds));
			}
			phong.putAll(moi);
		});
	}

	private static NangLo.Bac docBac(JsonObject d) {
		Map<String, Integer> nop = new LinkedHashMap<>();
		for (var e : d.getAsJsonObject("nop").entrySet()) nop.put(e.getKey(), so(e.getValue(), 1, 100_000));
		return new NangLo.Bac(so(d.get("tienNghi"), 0, 1000), nop, so(d.get("xp"), 0, 10_000_000), so(d.get("tran"), 1, 100_000), so(d.get("o"), 1, 4),
			so(d.get("nap"), 0, 1000), thuc(d.get("suc"), 0, 1), so(d.get("mau"), 0, 100));
	}

	private static Map<String, List<String>> docNhom(JsonObject g) {
		Map<String, List<String>> m = new LinkedHashMap<>();
		for (var e : g.entrySet()) {
			if (!NHOM.contains(e.getKey())) throw new IllegalArgumentException("nhom la: " + e.getKey());
			m.put(e.getKey(), chuoi(e.getValue()));
		}
		return m;
	}

	private static List<String> chuoi(JsonElement v) {
		List<String> ds = new ArrayList<>();
		for (JsonElement e : v.getAsJsonArray()) ds.add(e.getAsString());
		return List.copyOf(ds);
	}

	/** Dựng bảng tra: id ghi thẳng thắng thẻ, thẻ thắng mẫu có *; cùng mức thì nhóm đứng trước thắng. Id lạ bị bỏ qua. */
	static void dungBang() {
		traKhoi.clear();
		for (int muc = 0; muc < 3; muc++) {
			for (String ten : NHOM) {
				for (String m : nhom.getOrDefault(ten, List.of())) {
					if (mucCua(m) == muc) for (Block b : khop(m)) traKhoi.putIfAbsent(b, ten);
				}
			}
		}
		khoiChua.clear();
		for (String m : chua) khoiChua.addAll(khop(m));
	}

	/** 0 = id ghi thẳng, 1 = thẻ, 2 = mẫu có *. */
	private static int mucCua(String m) {
		if (m.startsWith("#")) return 1;
		return m.indexOf('*') >= 0 ? 2 : 0;
	}

	/** Các khối khớp một mục: id, "#thẻ" hoặc mẫu có *. Id lạ hay sai dạng thì rỗng. */
	static Set<Block> khop(String m) {
		Set<Block> ra = new LinkedHashSet<>();
		if (m.startsWith("#")) {
			Identifier the = Identifier.tryParse(m.substring(1));
			if (the != null) BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, the)).forEach(h -> ra.add(h.value()));
		} else if (m.indexOf('*') >= 0) {
			StringBuilder regex = new StringBuilder();
			for (String doan : m.split("\\*", -1)) regex.append(regex.isEmpty() ? "" : ".*").append(Pattern.quote(doan));
			Pattern mau = Pattern.compile(regex.toString());
			for (Block b : BuiltInRegistries.BLOCK) if (mau.matcher(BuiltInRegistries.BLOCK.getKey(b).toString()).matches()) ra.add(b);
		} else {
			Identifier id = Identifier.tryParse(m);
			if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(ra::add);
		}
		return ra;
	}

	private static void khoa(JsonObject o, String ten, Consumer<JsonElement> ham) {
		JsonElement v = o.get(ten);
		if (v == null) return;
		try {
			ham.accept(v);
		} catch (RuntimeException e) {
			LOG.error("[MaiAm] khoa {} hong, dung mac dinh: {}", ten, e.toString());
		}
	}

	private static int so(JsonElement v, int min, int max) {
		int n = v.getAsBigDecimal().intValueExact();
		if (n < min || n > max) throw new IllegalArgumentException(n + " ngoai khoang " + min + ".." + max);
		return n;
	}

	private static double thuc(JsonElement v, double min, double max) {
		double n = v.getAsBigDecimal().doubleValue();
		if (!(n >= min && n <= max)) throw new IllegalArgumentException(n + " ngoai khoang " + min + ".." + max);
		return n;
	}
}
