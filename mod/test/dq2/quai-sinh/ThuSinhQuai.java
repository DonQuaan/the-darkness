package dq2quai;

import chung.Kiem;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dq2nen.Kho2;
import dq2nen.Vung;
import dq2nen.loi.Json2;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobCategory;

/** Thay da và gọi quái: bảng tra từ dữ liệu thật, chọn theo vùng, thân, giờ, trần xác suất, thẻ bỏ qua, thứ tự tìm chỗ đứng. */
public class ThuSinhQuai {
	private static final int LUOT = 100_000;

	public static void main(String[] a) {
		Kiem.moGame();
		Kiem.moKho();
		Map<String, JsonObject> kho = Kho2.tatCa("quai");
		SinhQuai.Bang bang = SinhQuai.dung(kho);
		bangThat(kho, bang);
		tranThat(bang);
		trongSo();
		gioVaMau();
		theBoQua();
		haiBang(bang);
		thuTrongMien(kho, bang);
		trungLapThanDich(kho, bang);
		linhTran();
		timCho();
		dauKho();
		yenBinh(kho);
		Kiem.xong();
	}

	/** Yên bình: không loài thù địch, tinh anh nào ra, kể cả loài mượn thân thú; loài hiền, trung lập thân thú thì vẫn ra. */
	private static void yenBinh(Map<String, JsonObject> kho) {
		List<String> dichRa = new ArrayList<>(), quaiRa = new ArrayList<>(), thieu = new ArrayList<>(), kho3 = new ArrayList<>();
		int muon = 0, ra = 0;
		for (String ma : kho.keySet()) {
			SoQuai.Loai l = SoQuai.loai(ma);
			boolean duoc = GoiQuai2.raDuoc(Difficulty.PEACEFUL, l), dich = Set.of("thu_dich", "tinh_anh").contains(l.loai()), hien = l.than().isAllowedInPeaceful();
			if (duoc) ra++;
			if (duoc && dich) dichRa.add(ma);
			if (duoc && !hien) quaiRa.add(ma);
			if (!duoc && !dich && hien) thieu.add(ma);
			if (dich && hien) muon++;
			for (Difficulty d : List.of(Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD)) if (!GoiQuai2.raDuoc(d, l)) kho3.add(ma);
		}
		Kiem.dung("Yên bình: loài thù địch không ra, cả loài mượn thân thú", dichRa.isEmpty() && muon > 0, muon + " loài mượn thân thú, lọt " + dichRa);
		Kiem.dung("Yên bình: thân mà game sẽ xoá thì không thả", quaiRa.isEmpty(), quaiRa);
		Kiem.dung("Yên bình: loài hiền và trung lập thân thú vẫn ra", thieu.isEmpty() && ra > 0, ra + " loài ra được, thiếu " + thieu);
		Kiem.dung("các độ khó khác: loài nào cũng ra", kho3.isEmpty(), kho3);
	}

	private static void bangThat(Map<String, JsonObject> kho, SinhQuai.Bang bang) {
		Set<String> trongBang = new HashSet<>(), thieuThan = new HashSet<>();
		List<String> saiCho = new ArrayList<>();
		int tong = 0;
		for (boolean dich : new boolean[] {true, false}) {
			for (var e : (dich ? bang.dich() : bang.lanh()).entrySet()) {
				for (SinhQuai.Muc m : e.getValue()) {
					tong++;
					trongBang.add(m.ma());
					JsonObject o = kho.get(m.ma());
					String loai = Json2.chu(o, "loai", ""), than = Json2.chu(o, "than", "");
					boolean laDich = loai.equals("thu_dich") || loai.equals("tinh_anh") || loai.equals("trung_lap") && SinhQuai.THAN_DICH.contains(than);
					if (laDich != dich || !e.getKey().equals(SinhQuai.khoa(Json2.chu(o, "vung", ""), than)) || m.nang() != SinhQuai.nang(Json2.chu(o, "do_hiem", ""))) saiCho.add(m.ma());
					if (!BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.withDefaultNamespace(than))) thieuThan.add(than);
				}
			}
		}
		Kiem.dung("mọi loài trong dữ liệu vào bảng đúng một lần", kho.size() >= 260 && tong == kho.size() && trongBang.size() == kho.size(), tong + " mục, " + kho.size() + " loài");
		Kiem.dung("mỗi loài nằm đúng bảng, đúng vùng và thân, đúng trọng số", saiCho.isEmpty(), saiCho);
		Kiem.dung("thân nào trong bảng cũng là thực thể có thật", thieuThan.isEmpty(), thieuThan);
		List<String> trong = new ArrayList<>();
		for (String v : Vung.TAT) {
			boolean co = bang.dich().entrySet().stream().filter(e -> e.getKey().startsWith(v + "|")).flatMap(e -> e.getValue().stream())
				.anyMatch(m -> Json2.chu(kho.get(m.ma()), "loai", "").equals("thu_dich"));
			if (!co) trong.add(v);
		}
		Kiem.dung("vùng nào cũng có ít nhất một loài thu_dich", Vung.TAT.size() == 13 && trong.isEmpty(), trong);
	}

	/** Số lần đổi trên LUOT lượt với các số ngẫu nhiên rải đều. */
	private static int dem(List<SinhQuai.Muc> ds, boolean dich, SinhQuai.Canh c) {
		int n = 0;
		for (int i = 0; i < LUOT; i++) if (SinhQuai.chon(ds, dich, c, (i + 0.5) / LUOT) != null) n++;
		return n;
	}

	private static SinhQuai.Canh canh(boolean mien, boolean dem) {
		return new SinhQuai.Canh(mien, true, dem, 0);
	}

	private static void tranThat(SinhQuai.Bang bang) {
		int goc = 0, mien = 0, lanh = 0;
		for (boolean toi : new boolean[] {false, true}) {
			for (List<SinhQuai.Muc> ds : bang.dich().values()) {
				goc = Math.max(goc, dem(ds, true, canh(false, toi)));
				mien = Math.max(mien, dem(ds, true, canh(true, toi)));
			}
			for (List<SinhQuai.Muc> ds : bang.lanh().values()) lanh = Math.max(lanh, dem(ds, false, canh(false, toi)));
		}
		Kiem.dung("chiều gốc: không thân nào ở vùng nào bị đổi quá 30 %", goc > 0 && goc <= LUOT * 30 / 100, goc + "/" + LUOT);
		Kiem.dung("Miền Thắp Đêm: không quá 70 %", mien == LUOT * 70 / 100, mien + "/" + LUOT);
		Kiem.dung("loài lành: không quá 4 % thú", lanh == LUOT * 4 / 100, lanh + "/" + LUOT);

		// bốc ngẫu nhiên thật trên cả bảng, như trong game
		Random r = new Random(2026);
		List<List<SinhQuai.Muc>> tat = new ArrayList<>(bang.dich().values());
		int doi = 0;
		for (int i = 0; i < LUOT; i++) if (SinhQuai.chon(tat.get(r.nextInt(tat.size())), true, canh(false, r.nextBoolean()), r.nextDouble()) != null) doi++;
		Kiem.dung("100.000 con sinh ngẫu nhiên: tỉ lệ đổi chung dưới trần", doi > 0 && doi < LUOT * 30 / 100, doi + "/" + LUOT);
	}

	private static void trongSo() {
		List<SinhQuai.Muc> ds = List.of(muc("a", 8, "moi", 20), muc("b", 3, "moi", 20), muc("c", 1, "moi", 20));
		Map<String, Integer> ra = new LinkedHashMap<>();
		for (int i = 0; i < LUOT; i++) {
			String m = SinhQuai.chon(ds, true, canh(false, false), (i + 0.5) / LUOT);
			if (m != null) ra.merge(m, 1, Integer::sum);
		}
		Kiem.dung("dưới trần: xác suất bằng tổng trọng số, chia 8 : 3 : 1", ra.equals(Map.of("a", 8000, "b", 3000, "c", 1000)), ra);
		ra.clear();
		for (int i = 0; i < LUOT; i++) {
			String m = SinhQuai.chon(ds, false, canh(true, false), (i + 0.5) / LUOT);
			if (m != null) ra.merge(m, 1, Integer::sum);
		}
		Kiem.dung("loài lành luôn 4 %, kể cả trong Miền", ra.values().stream().mapToInt(Integer::intValue).sum() == 4000 && ra.get("a") > ra.get("b") && ra.get("b") > ra.get("c"), ra);
		List<SinhQuai.Muc> nhieu = new ArrayList<>();
		for (int i = 0; i < 6; i++) nhieu.add(muc("m" + i, 8, "moi", 20));
		Set<String> gap = new HashSet<>();
		for (int i = 0; i < LUOT; i++) {
			String m = SinhQuai.chon(nhieu, true, canh(false, false), (i + 0.5) / LUOT);
			if (m != null) gap.add(m);
		}
		Kiem.dung("vượt trần thì vẫn 30 % và loài nào cũng còn cơ hội", dem(nhieu, true, canh(false, false)) == 30_000 && gap.size() == 6, gap);
		Kiem.dung("không có loài thì không đổi", SinhQuai.chon(List.of(), true, canh(true, false), 0) == null && SinhQuai.chon(List.of(), false, canh(false, false), 0) == null, "");
		Kiem.dung("số ngẫu nhiên từ ngưỡng trở lên thì giữ nguyên", SinhQuai.chon(ds, true, canh(false, false), 0.12) == null && "c".equals(SinhQuai.chon(ds, true, canh(false, false), 0.1199999)), "");
		Kiem.dung("trọng số theo độ hiếm", SinhQuai.nang("thuong") == 8 && SinhQuai.nang("it") == 3 && SinhQuai.nang("hiem") == 2 && SinhQuai.nang("") == 0, "");
	}

	private static SinhQuai.Muc muc(String ma, int nang, String gio, double mau) {
		return new SinhQuai.Muc(ma, nang, gio, mau);
	}

	private static void gioVaMau() {
		List<SinhQuai.Muc> ds = List.of(muc("toi", 8, "dem", 30), muc("sang", 3, "ngay", 16), muc("luon", 1, "moi", 20));
		Kiem.dung("ban đêm chỉ loài đêm và loài mọi giờ", tap(ds, new SinhQuai.Canh(false, true, true, 0)).equals(Set.of("toi", "luon")), "");
		Kiem.dung("ban ngày chỉ loài ngày và loài mọi giờ", tap(ds, new SinhQuai.Canh(false, true, false, 0)).equals(Set.of("sang", "luon")), "");
		Kiem.dung("chiều không có ngày đêm thì giờ nào cũng hợp", tap(ds, new SinhQuai.Canh(false, false, false, 0)).equals(Set.of("toi", "sang", "luon")), "");
		Kiem.dung("loài không hợp giờ không góp vào xác suất", dem(ds, true, canh(false, true)) == 9000 && dem(ds, true, canh(false, false)) == 4000, "");
		Kiem.dung("chỗ kín: chỉ loài không ít máu hơn thân gốc", tap(ds, new SinhQuai.Canh(false, false, false, 20)).equals(Set.of("toi", "luon")), "");
		SinhQuai.Bang hong = SinhQuai.dung(Map.of("q_hong", JsonParser.parseString("{\"loai\":\"thu_dich\",\"vung\":\"sa_mac\",\"than\":\"husk\",\"do_hiem\":\"it\",\"chi_so\":5}").getAsJsonObject()));
		Kiem.dung("tệp sai kiểu bị bỏ, không ném", hong.tra(true, "sa_mac", "husk").isEmpty(), "");
	}

	private static Set<String> tap(List<SinhQuai.Muc> ds, SinhQuai.Canh c) {
		Set<String> ra = new HashSet<>();
		for (int i = 0; i < 1000; i++) {
			String m = SinhQuai.chon(ds, true, c, i / 10_000.0);
			if (m != null) ra.add(m);
		}
		// phần còn lại của dải xác suất
		for (double x = 0.1; x < 0.3; x += 0.001) {
			String m = SinhQuai.chon(ds, true, c, x);
			if (m != null) ra.add(m);
		}
		return ra;
	}

	private static void theBoQua() {
		Map<String, Boolean> can = new HashMap<>();
		for (String t : List.of("quantri.spawner", "dqboss", "dqboss.linh", "dqraid.quai", "dqmay.xe", "dq2raid", "dq2.quai.q_x", "dq2.giu.x")) can.put(t, true);
		for (String t : List.of("dqquai.tinhnhue", "dqkhu.linh", "quantri.khac")) can.put(t, false);
		List<String> sai = new ArrayList<>();
		can.forEach((t, bo) -> {
			if (SinhQuai.boQua(List.of(t)) != bo) sai.add(t);
		});
		Kiem.dung("con lồng, boss, raid, máy, quái 2.0 thì không thay da", sai.isEmpty() && !SinhQuai.boQua(List.of()), sai);
	}

	/** Đường chọn đúng như trong game: bảng thù địch trước, con trung tính mới xét thêm bảng lành. */
	private static void haiBang(SinhQuai.Bang that) {
		String k = SinhQuai.khoa("v", "t");
		SinhQuai.Bang b = new SinhQuai.Bang(Map.of(k, List.of(muc("du1", 16, "dem", 40), muc("du2", 16, "dem", 40))), Map.of(k, List.of(muc("lanh", 8, "moi", 40))));
		Map<String, Integer> ra = new HashMap<>();
		for (int i = 0; i < LUOT; i++) {
			String m = SinhQuai.chonCho(b, "v", "t", true, true, canh(false, true), (i + 0.5) / LUOT);
			if (m != null) ra.merge(m.startsWith("du") ? "du" : m, 1, Integer::sum);
		}
		Kiem.dung("quái trung tính có loài thù địch hợp cảnh: không cộng thêm loài lành", ra.equals(Map.of("du", 30_000)), ra);
		Kiem.dung("hết loài thù địch hợp giờ thì con trung tính mới được loài lành", "lanh".equals(SinhQuai.chonCho(b, "v", "t", true, true, canh(false, false), 0.039))
			&& SinhQuai.chonCho(b, "v", "t", true, true, canh(false, false), 0.041) == null, "");
		Kiem.dung("quái địch thường không bao giờ thành loài lành", SinhQuai.chonCho(b, "v", "t", true, false, canh(false, false), 0) == null, "");
		Kiem.dung("thú chỉ xét bảng lành", "lanh".equals(SinhQuai.chonCho(b, "v", "t", false, false, canh(false, true), 0)), "");
		int lon = 0;
		Set<String> khoaHet = new HashSet<>(that.dich().keySet());
		khoaHet.addAll(that.lanh().keySet());
		for (String key : khoaHet) {
			String[] p = key.split("\\|");
			for (boolean toi : new boolean[] {false, true}) {
				int n = 0;
				for (int i = 0; i < 10_000; i++) if (SinhQuai.chonCho(that, p[0], p[1], true, true, canh(false, toi), (i + 0.5) / 10_000) != null) n++;
				lon = Math.max(lon, n);
			}
		}
		Kiem.dung("dữ liệu thật, qua cả hai bảng: không con nào ở chiều gốc quá 30 %", lon > 0 && lon <= 3000, lon + "/10000");
	}

	/** Đếm mã ra được trên n lượt rải đều. */
	private static Map<String, Integer> ra(SinhQuai.Bang b, String vung, String than, boolean dich, boolean trungTinh, SinhQuai.Canh c, int n) {
		Map<String, Integer> ra = new HashMap<>();
		for (int i = 0; i < n; i++) {
			String m = SinhQuai.chonCho(b, vung, than, dich, trungTinh, c, (i + 0.5) / n);
			if (m != null) ra.merge(m, 1, Integer::sum);
		}
		return ra;
	}

	private static boolean thuDich(Map<String, JsonObject> kho, String ma) {
		String l = Json2.chu(kho.get(ma), "loai", "");
		return l.equals("thu_dich") || l.equals("tinh_anh");
	}

	/** Thú hiền của game: trong Miền Thắp Đêm thành được loài thù địch cùng thân, ở ba chiều gốc thì không bao giờ. */
	private static void thuTrongMien(Map<String, JsonObject> kho, SinhQuai.Bang that) {
		Map<String, Integer> soi = ra(that, "nui_bang", "wolf", false, true, canh(true, true), LUOT);
		Kiem.dung("sói ở núi băng trong Miền ra được Sói Bờm Sương", soi.containsKey("q_nui_bang_soi_dong_tuyet"), soi);
		String k = SinhQuai.khoa("v", "t");
		SinhQuai.Bang b = new SinhQuai.Bang(Map.of(k, List.of(muc("du1", 8, "dem", 30), muc("du2", 8, "dem", 30))), Map.of(k, List.of(muc("lanh", 8, "moi", 30))));
		Map<String, Integer> mien = ra(b, "v", "t", false, false, canh(true, true), LUOT);
		Kiem.dung("trong Miền: 35 % thành loài thù địch, chia đều theo trọng số", Math.abs(mien.get("du1") - 17_500) <= 1 && Math.abs(mien.get("du2") - 17_500) <= 1, mien);
		Kiem.dung("phần trượt vẫn xét bảng lành với đúng 4 %", Math.abs(mien.get("lanh") - 2_600) <= 1, mien);
		Kiem.dung("loài thù địch không hợp giờ thì thú chỉ còn bảng lành", ra(b, "v", "t", false, false, canh(true, false), LUOT).equals(Map.of("lanh", 4_000)), "");
		Kiem.dung("vùng không có loài nào cùng thân thì giữ nguyên", ra(b, "v", "khac", false, false, canh(true, true), 1000).isEmpty(), "");
		Set<String> lot = new HashSet<>(), tim = new HashSet<>();
		for (String key : that.dich().keySet()) {
			String[] p = key.split("\\|");
			for (boolean toi : new boolean[] {false, true}) {
				for (String ma : ra(that, p[0], p[1], false, false, canh(false, toi), 2_000).keySet()) if (thuDich(kho, ma)) lot.add(ma);
				for (String ma : ra(that, p[0], p[1], false, false, canh(true, toi), 2_000).keySet()) if (thuDich(kho, ma)) tim.add(ma);
			}
		}
		Kiem.dung("ba chiều gốc: không con thú nào thành loài thù địch", lot.isEmpty(), lot);
		Kiem.dung("trong Miền: ong, ếch, vẹt, cáo, sói thù địch đều có đường ra", tim.containsAll(kho.keySet().stream().filter(ma -> thuDich(kho, ma)
			&& Set.of("bee", "frog", "parrot", "fox", "wolf").contains(Json2.chu(kho.get(ma), "than", ""))).toList()), tim.size());
	}

	/** Loài trung lập mặc trên thân quái địch của game phải ra được khi con quái ấy sinh. */
	private static void trungLapThanDich(Map<String, JsonObject> kho, SinhQuai.Bang that) {
		Set<String> khongRa = new HashSet<>(), thieu = new HashSet<>();
		int so = 0;
		for (var e : kho.entrySet()) {
			String loai = Json2.chu(e.getValue(), "loai", ""), than = Json2.chu(e.getValue(), "than", ""), vung = Json2.chu(e.getValue(), "vung", "");
			if (!loai.equals("trung_lap") && !loai.equals("hien")) continue;
			boolean quaiDich = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(than)).getCategory() == MobCategory.MONSTER;
			if (quaiDich != SinhQuai.THAN_DICH.contains(than) || quaiDich && loai.equals("hien")) thieu.add(e.getKey());
			if (!quaiDich) continue;
			so++;
			boolean trungTinh = than.equals("enderman") || than.equals("zombified_piglin"), ngay = false;
			for (boolean toi : new boolean[] {false, true}) ngay |= ra(that, vung, than, true, trungTinh, canh(false, toi), 10_000).containsKey(e.getKey());
			if (!ngay) khongRa.add(e.getKey());
		}
		Kiem.dung("mọi loài trung lập trên thân quái địch đều có đường ra", so >= 7 && khongRa.isEmpty(), so + " loài, kẹt " + khongRa);
		Kiem.dung("danh sách thân quái địch khớp phân loại của game", thieu.isEmpty(), thieu);
		Map<String, Integer> bo = ra(that, "sa_mac", "silverfish", true, false, canh(false, false), 10_000);
		Kiem.dung("bọ bạc ở sa mạc ra được Trùng Giáp Đồng", bo.containsKey("q_sa_mac_bo_hung_dong"), bo);
	}

	private static void linhTran() {
		Kiem.dung("gọi từ trận khu thì không thay da", SinhQuai.linhTran(Stream.of("dq2quai.SinhQuai", "dqquai.XepHang", "dqkhu.TranKhu")), "");
		Kiem.dung("bộ sinh tự nhiên thì vẫn thay da", !SinhQuai.linhTran(Stream.of("dq2quai.SinhQuai", "dqquai.XepHang", "net.minecraft.world.level.NaturalSpawner",
			"net.minecraft.world.level.levelgen.PhantomSpawner", "dqquai.TheEnd")), "");
	}

	/** Hồ sâu hai khối quanh điểm cho, bờ ở x >= 3: thân kỵ nước phải lên bờ, thân khác vẫn đứng ngay đáy hồ. */
	private static void dauKho() {
		Map<String, int[]> ra = new HashMap<>();
		for (String than : List.of("zombie", "husk", "zombie_villager", "skeleton", "drowned", "zombified_piglin")) {
			var t = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(than));
			ra.put(than, GoiQuai2.tim(GoiQuai2.LECH, o -> o[1] == 0 && !GoiQuai2.ngapDau(t, 60, t.getDimensions().eyeHeight(), y -> o[0] < 3 && (y == 60 || y == 61))));
		}
		Kiem.dung("zombie, husk, zombie_villager không đứng chỗ nước ngang đầu, lên bờ gần nhất", List.of("zombie", "husk", "zombie_villager").stream().allMatch(t -> ra.get(t) != null && ra.get(t)[0] == 3), "");
		Kiem.dung("thân khác giữ nguyên chỗ được cho", List.of("skeleton", "drowned", "zombified_piglin").stream().allMatch(t -> ra.get(t) != null && ra.get(t)[0] == 0), "");
		var husk = net.minecraft.world.entity.EntityTypes.HUSK;
		double mat = husk.getDimensions().eyeHeight();
		Kiem.dung("nước ngang chân thì vẫn đứng được", !GoiQuai2.ngapDau(husk, 60, mat, y -> y == 60), mat);
		Kiem.dung("con phóng to thì xét đúng tầm mắt của nó", !GoiQuai2.ngapDau(husk, 60, mat * 1.5, y -> y <= 61) && GoiQuai2.ngapDau(husk, 60, mat * 1.5, y -> y <= 62), mat * 1.5);
		Kiem.dung("cả hồ sâu thì không có chỗ, không đặt bừa", GoiQuai2.tim(GoiQuai2.LECH, o -> !GoiQuai2.ngapDau(husk, 60 + o[1], mat, y -> true)) == null, "");
	}

	private static void timCho() {
		List<int[]> ds = GoiQuai2.LECH;
		Set<String> khac = new HashSet<>();
		boolean trongTam = true, tang = true;
		int truoc = 0;
		for (int[] o : ds) {
			int d = o[0] * o[0] + o[1] * o[1] + o[2] * o[2];
			trongTam &= d <= 36;
			tang &= d >= truoc;
			truoc = d;
			khac.add(o[0] + "," + o[1] + "," + o[2]);
		}
		Kiem.dung("các ô tìm chỗ nằm trong 6 khối, không trùng, gần trước xa sau", trongTam && tang && khac.size() == ds.size() && truoc == 36, ds.size() + " ô");
		int[] dau = GoiQuai2.tim(ds, o -> true);
		Kiem.dung("điểm được cho đứng được thì lấy đúng nó", dau != null && dau[0] == 0 && dau[1] == 0 && dau[2] == 0, "");
		int[] san = GoiQuai2.tim(ds, o -> o[1] == -2);
		Kiem.dung("sàn thấp hơn 2 khối thì xuống đúng 2", san != null && san[0] == 0 && san[1] == -2 && san[2] == 0, "");
		Kiem.dung("không ô nào đứng được thì rỗng", GoiQuai2.tim(ds, o -> false) == null && GoiQuai2.tim(ds, o -> o[0] > 6) == null, "");
	}
}
