package dqcosu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tự kiểm lát Nội dung chữ của Cổ Sử, chỉ có trên server thử: lệnh dq15-tukiem-cosu-chu, kết quả ở log, dòng [Thu]. Chỉ đọc kịch bản trong jar, không đụng thế giới. */
final class TuKiemCoSuChu {
	private static final Logger LOG = LoggerFactory.getLogger("dqcosu");
	private static final boolean BAT = "local-test-token-000000".equals(System.getenv("BRIDGE_TOKEN"));
	private static final List<String> KIEU = List.of("doichieu", "thutu", "duongdi", "loichung");
	private static final Pattern CHO_TRONG = Pattern.compile("\\{(\\w+)\\}");
	private static final Pattern CHU = Pattern.compile("[\\p{L}\\p{N}]+");
	private static final Pattern KY_TU_LA = Pattern.compile("[^\\p{L}\\p{N} .,:;?!«»{}_]");
	/** Chỗ trống của từng ràng buộc. */
	private static final Map<KichBan.Rang, Set<String>> CUA_RANG = Map.ofEntries(Map.entry(KichBan.Rang.NUOC2, Set.of("dau1", "dau2")),
		Map.entry(KichBan.Rang.NUOCKHONG, Set.of("dausai")), Map.entry(KichBan.Rang.NUOC1, Set.of("dau")), Map.entry(KichBan.Rang.CO2, Set.of("vet")),
		Map.entry(KichBan.Rang.NAM, Set.of("nam", "tuoi")), Map.entry(KichBan.Rang.TRUOC, Set.of("X", "Y")), Map.entry(KichBan.Rang.HUONG, Set.of("huong")),
		Map.entry(KichBan.Rang.NGAY, Set.of("ngay")), Map.entry(KichBan.Rang.HODI, Set.of("loai")), Map.entry(KichBan.Rang.DENKHONG, Set.of("X")),
		Map.entry(KichBan.Rang.PHAN, Set.of("a", "b")), Map.entry(KichBan.Rang.NOI2, Set.of("X", "Y")));
	/** Chỗ trống thêm của lời luận, Lời Để Lại và sách, ngoài tên các vai. */
	private static final Map<String, Set<String>> CUOI_VU = Map.of("doichieu", Set.of("nuoc", "co", "thoi", "namcuoi", "buoc", "huong", "dau"),
		"thutu", Set.of("cuoi", "dautien", "nuoc", "co", "buoc", "huong", "dau"), "duongdi", Set.of("di", "den", "a", "b", "nuoc"),
		"loichung", Set.of("noithat", "noisai", "nguoisai", "nuoc", "co"));
	/** Chỗ trống lộ đáp án: câu mở và mẩu không được dùng. */
	private static final Set<String> LO_DAP_AN = Set.of("nuoc", "co", "thoi", "namcuoi", "cuoi", "dautien", "di", "den", "noithat", "noisai", "nguoisai");
	private static int dat, hong;

	private TuKiemCoSuChu() {}

	static void khoiDong() {
		if (!BAT) return;
		CommandRegistrationCallback.EVENT.register((d, r, moi) -> d.register(Commands.literal("dq15-tukiem-cosu-chu")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_OWNERS)).executes(c -> {
				if (c.getSource().getEntity() != null) return 0;
				dat = 0;
				hong = 0;
				try {
					chay();
				} catch (Exception e) {
					hong++;
					LOG.error("[Thu] HONG: nem loi {}", e.toString(), e);
				}
				LOG.info("[Thu] XONG cosu-chu: {} dat, {} hong", dat, hong);
				c.getSource().sendSuccess(() -> Component.literal("xong, xem log [Thu]"), false);
				return 1;
			})));
	}

	private static void kiem(String ten, boolean ok, Object thay) {
		if (ok) dat++;
		else hong++;
		LOG.info("[Thu] {} cosu-chu: {} ({})", ok ? "DAT " : "HONG", ten, thay);
	}

	/** Không lỗi nào mới đạt; có lỗi thì in hết. */
	private static void khongLoi(String ten, List<String> loi) {
		kiem(ten, loi.isEmpty(), loi.isEmpty() ? "0 loi" : loi);
	}

	private static void chay() throws Exception {
		List<KichBan.Bo> tap = KichBan.tatCa().stream().filter(b -> b.tap() == 1).toList();
		KichBan.Chung ch = KichBan.chung();

		boolean du = tap.size() == 12 && KIEU.stream().allMatch(k -> tap.stream().filter(b -> b.kieu().equals(k)).count() == 3)
			&& KichBan.tatCa().stream().map(KichBan.Bo::ma).distinct().count() == KichBan.tatCa().size();
		kiem("12 kich ban, moi kieu 3, ma khong trung", du, tap.stream().map(KichBan.Bo::ma).toList());
		boolean xen = tap.size() == 12 && IntStream.range(0, 12).allMatch(i -> tap.get(i).thu() == i + 1 && tap.get(i).kieu().equals(KIEU.get(i % 4)));
		kiem("thu 1-12 du va bon kieu xen ke", xen, tap.stream().map(b -> b.thu() + " " + b.kieu()).toList());

		khongLoi("bo cuc mau va rang buoc dung cua tung kieu", gom(tap, (b, ra) -> {
			if (!boCuc(b)) ra.accept(b.ma());
		}));
		khongLoi("doi mot rang bat ky la hong bo cuc", gom(tap, (b, ra) -> {
			for (int i = 0; i < b.mau().size(); i++) {
				if (boCuc(doiRang(b, i))) ra.accept(b.ma() + "/" + b.mau().get(i).ma());
			}
		}));
		khongLoi("loi chung: 12 nguoi khac nhau, co ca hai dang choi", loiChung(tap));

		khongLoi("cho trong cua mau khop du va dung voi rang buoc", gom(tap, (b, ra) -> {
			for (KichBan.Mau m : b.mau()) {
				Set<String> can = new HashSet<>(), co = cho(m.chu());
				for (KichBan.Rang r : m.rang()) can.addAll(CUA_RANG.get(r));
				if (b.kieu().equals("thutu") && m.o().equals("C")) can.add("cuoi_an");
				if (!co.equals(can)) ra.accept(b.ma() + "/" + m.ma() + " co " + co + " can " + can);
			}
		}));
		khongLoi("cho trong cua loi luan, Loi De Lai, sach deu hop le", gom(tap, (b, ra) -> {
			Set<String> duoc = new HashSet<>(b.vai().keySet());
			duoc.addAll(CUOI_VU.get(b.kieu()));
			List<String> cau = new ArrayList<>(b.sach());
			cau.add(b.luan());
			cau.add(b.loi());
			for (String c : cau) if (!duoc.containsAll(cho(c))) ra.accept(b.ma() + ": " + c);
		}));
		khongLoi("Loi De Lai du cho trong de tim ra cho chon", gom(tap, (b, ra) -> {
			Set<String> co = cho(b.loi());
			boolean ok = switch (b.kieu()) {
				case "doichieu" -> co.containsAll(Set.of("A", "buoc", "huong"));
				case "thutu" -> co.containsAll(Set.of("cuoi", "dautien", "buoc"));
				case "duongdi" -> co.containsAll(Set.of("di", "den", "a", "b"));
				default -> co.containsAll(Set.of("noithat", "noisai"));
			};
			if (!ok) ra.accept(b.ma() + " " + co);
		}));

		List<String> cam = new ArrayList<>(List.of("cháy", "giặc", "dịch", "hạn", "lũ"));
		ch.nuoc().forEach(n -> cam.add(thuong(n.ten())));
		ch.thoi().forEach(t -> cam.add(thuong(t.ten())));
		khongLoi("mo va mau khong lo dap an", gom(tap, (b, ra) -> {
			if (!b.vai().keySet().containsAll(cho(b.mo()))) ra.accept(b.ma() + "/mo " + cho(b.mo()));
			List<String> cau = new ArrayList<>(List.of(b.mo()));
			b.mau().forEach(m -> cau.add(m.chu()));
			for (String c : cau) {
				for (String x : cam) if (coTu(c, x)) ra.accept(b.ma() + " co \"" + x + "\": " + c);
				for (String x : cho(c)) if (LO_DAP_AN.contains(x)) ra.accept(b.ma() + " dung {" + x + "}: " + c);
			}
		}));
		// vai A, B của loichung chỉ là nơi tìm thấy giấy tờ; nơi thật có chỗ trống riêng
		khongLoi("ba vu loichung: luan hoac loi co {noithat}; mo va mau khong co", gom(tap.stream().filter(b -> b.kieu().equals("loichung")).toList(), (b, ra) -> {
			if (!cho(b.luan() + b.loi()).contains("noithat")) ra.accept(b.ma() + ": luan va loi thieu {noithat}");
			if (cho(b.mo()).contains("noithat") || b.mau().stream().anyMatch(m -> cho(m.chu()).contains("noithat"))) ra.accept(b.ma() + ": mo hay mau lo {noithat}");
		}));
		kiem("bay cua chinh bai: \"nước lũ\" bi bat, \"lũy đá\" thi khong", coTu("Gặp nước lũ.", "lũ") && !coTu("Trên lũy đá.", "lũ"), "");

		Map<String, String> dai = daiNhat(ch);
		Map<String, Integer> nhat = new HashMap<>();
		khongLoi("rap gia tri dai nhat van khong vuot bang 4.1", gom(tap, (b, ra) -> {
			SoSu.Vu v = new SoSu.Vu();
			v.ma = b.ma();
			v.loi.putAll(dai);
			if (!b.nhan().isEmpty()) v.loi.put("nguoisai", daiNhat(b.nhan()));
			doDai(b.ma(), "ten", b.ten(), 24, nhat, ra);
			doDai(b.ma(), "mo", KichBan.rap(b.mo(), v, null), 180, nhat, ra);
			for (KichBan.Mau m : b.mau()) doDai(b.ma() + "/" + m.ma(), "mau", KichBan.rap(m.chu(), v, m.ma()), 260, nhat, ra);
			doDai(b.ma(), "luan", KichBan.rap(b.luan(), v, null), 320, nhat, ra);
			doDai(b.ma(), "loi", KichBan.rap(b.loi(), v, null), 220, nhat, ra);
			for (String c : b.sach()) doDai(b.ma(), "sach", KichBan.rap(c, v, null), 230, nhat, ra);
			for (String c : b.nhan()) doDai(b.ma(), "nhan", c, 24, nhat, ra);
		}));
		LOG.info("[Thu] dai nhat do duoc: {}", nhat);

		khongLoi("khong ky tu la, khong hai dau cach, cau nao cung ket bang dau cau, NFC", gom(tap, (b, ra) -> {
			sach(b.ten(), false, ra);
			for (String c : b.nhan()) sach(c, false, ra);
			List<String> cau = new ArrayList<>(List.of(b.mo(), b.luan(), b.loi()));
			cau.addAll(b.sach());
			b.mau().forEach(m -> cau.add(m.chu()));
			for (String c : cau) sach(c, true, ra);
		}));
		khongLoi("khong hai mau nao giong nhau qua 60%", giongNhau(tap));
		xetChung(ch);
	}

	private interface Xet {
		void xet(KichBan.Bo b, Consumer<String> ra);
	}

	private static List<String> gom(List<KichBan.Bo> ds, Xet x) {
		List<String> ra = new ArrayList<>();
		// không có kịch bản nào thì mọi câu "với mọi" đều đúng rỗng: phải tính là hỏng
		if (ds.isEmpty()) ra.add("khong co kich ban");
		for (KichBan.Bo b : ds) x.xet(b, ra::add);
		return ra;
	}

	// ---------- Bố cục ----------
	private static boolean boCuc(KichBan.Bo b) {
		String can = switch (b.kieu()) {
			case "doichieu" -> "A[NUOC2] A[CO2] B[NUOCKHONG, CO2] B[NAM]";
			case "thutu" -> "A[TRUOC] B[TRUOC] C[CO2] C[NUOC1, CO2]";
			case "duongdi" -> "A[HUONG] A[NGAY] B[HODI] B[DENKHONG] B[PHAN]";
			// hai lời chọi nhau cùng nằm ở B: nơi thật không bao giờ là nơi tìm thấy lời sai
			case "loichung" -> switch (b.choi()) {
				case "co" -> "A[NOI2] A[NOI2] B[CO2] B[CO2] B[CO2]";
				case "noi" -> "A[CO2] A[CO2] B[NOI2] B[NOI2] B[NOI2]";
				default -> "";
			};
			default -> "";
		};
		String co = String.join(" ", b.mau().stream().map(m -> m.o() + m.rang()).toList());
		boolean ma = IntStream.range(0, b.mau().size()).allMatch(i -> b.mau().get(i).ma().equals("m" + (i + 1)));
		String vai = switch (b.kieu()) {
			case "doichieu" -> "AB";
			case "thutu" -> "ABC";
			default -> "ABCDE";
		};
		return co.equals(can) && ma && String.join("", b.vai().keySet().stream().sorted().toList()).equals(vai);
	}

	/** Bản chép của b, mẩu thứ i đổi ràng buộc đầu tiên sang cái kế tiếp. */
	private static KichBan.Bo doiRang(KichBan.Bo b, int i) {
		List<KichBan.Mau> mau = new ArrayList<>(b.mau());
		KichBan.Mau m = mau.get(i);
		List<KichBan.Rang> rang = new ArrayList<>(m.rang());
		KichBan.Rang[] het = KichBan.Rang.values();
		rang.set(0, het[(rang.getFirst().ordinal() + 1) % het.length]);
		mau.set(i, new KichBan.Mau(m.ma(), m.o(), rang, m.chu()));
		return new KichBan.Bo(b.ma(), b.v(), b.tap(), b.kieu(), b.thu(), b.ten(), b.mo(), b.vai(), mau, b.luan(), b.loi(), b.sach(), b.nhan(), b.choi());
	}

	private static List<String> loiChung(List<KichBan.Bo> tap) {
		List<String> ra = new ArrayList<>();
		Set<String> nguoi = new HashSet<>(), choi = new HashSet<>();
		for (KichBan.Bo b : tap) {
			if (!b.kieu().equals("loichung")) continue;
			choi.add(b.choi());
			if (b.nhan().size() != 4) ra.add(b.ma() + ": " + b.nhan().size() + " nguoi chung");
			for (int i = 0; i < b.nhan().size(); i++) {
				if (!nguoi.add(b.nhan().get(i))) ra.add("trung " + b.nhan().get(i));
				// thứ tự nhan phải khớp bốn mẩu đầu, nếu không lời luận sẽ gọi nhầm người
				if (!b.mau().get(i).chu().startsWith(b.nhan().get(i) + ": «")) ra.add(b.ma() + ": mau " + (i + 1) + " khong phai loi " + b.nhan().get(i));
			}
		}
		if (!choi.equals(Set.of("co", "noi"))) ra.add("dang choi: " + choi);
		return ra;
	}

	// ---------- Chữ ----------
	private static Set<String> cho(String cau) {
		Set<String> ra = new HashSet<>();
		Matcher m = CHO_TRONG.matcher(cau);
		while (m.find()) ra.add(m.group(1));
		return ra;
	}

	private static String thuong(String s) {
		return s.toLowerCase(Locale.ROOT);
	}

	/** Có đúng cụm từ này, không tính khi nó chỉ là một khúc của từ khác. */
	private static boolean coTu(String cau, String tu) {
		return Pattern.compile("(?<!\\p{L})" + Pattern.quote(tu) + "(?!\\p{L})").matcher(thuong(cau)).find();
	}

	private static void sach(String c, boolean laCau, Consumer<String> ra) {
		if (!Normalizer.isNormalized(c, Normalizer.Form.NFC)) ra.accept("chua NFC: " + c);
		if (KY_TU_LA.matcher(c).find()) ra.accept("ky tu la: " + c);
		if (c.contains("  ") || !c.equals(c.strip())) ra.accept("dau cach thua: " + c);
		if (laCau && !(c.endsWith(".") || c.endsWith("?") || c.endsWith("!") || c.endsWith(".»") || c.endsWith("?»") || c.endsWith("!»"))) ra.accept("thieu dau ket: " + c);
	}

	private static void doDai(String ma, String phan, String c, int tran, Map<String, Integer> nhat, Consumer<String> ra) {
		nhat.merge(phan, c.length(), Math::max);
		if (c.length() > tran) ra.accept(ma + " " + phan + " " + c.length() + "/" + tran);
	}

	private static String daiNhat(Collection<String> ds) {
		return ds.stream().max(Comparator.comparingInt(String::length)).orElseThrow();
	}

	/** Mọi chỗ trống mang giá trị dài nhất VietSu có thể ráp. */
	private static Map<String, String> daiNhat(KichBan.Chung ch) throws Exception {
		Map<String, String> m = new HashMap<>();
		String noi = daiNhat(ch.ten().values().stream().flatMap(List::stream).toList()) + " Thượng";
		for (String x : List.of("A", "B", "C", "D", "E", "X", "Y", "di", "den", "cuoi", "dautien", "noithat", "noisai")) m.put(x, noi);
		String dau = daiNhat(ch.nuoc().stream().flatMap(n -> n.dau().stream()).toList());
		for (String x : List.of("dau", "dau1", "dau2", "dausai")) m.put(x, dau);
		m.put("vet", daiNhat(ch.vet().stream().flatMap(List::stream).toList()));
		m.put("nuoc", daiNhat(ch.nuoc().stream().map(KichBan.Nuoc::ten).toList()));
		m.put("co", daiNhat(ch.co().stream().map(KichBan.Co::chu).toList()));
		m.put("thoi", daiNhat(ch.thoi().stream().map(KichBan.Thoi::ten).toList()));
		m.put("loai", daiNhat(loai().values()));
		m.put("ngay", daiNhat(IntStream.rangeClosed(1, 30).mapToObj(i -> VietSu.ngayDuong(i * 100)).toList()));
		m.put("huong", "đông nam");
		m.put("nam", "1190");
		m.put("tuoi", "310");
		m.put("namcuoi", "1190");
		m.put("buoc", "150");
		m.put("a", "một");
		m.put("b", "một");
		return m;
	}

	private static List<String> giongNhau(List<KichBan.Bo> tap) {
		List<String> ten = new ArrayList<>(), ra = new ArrayList<>();
		List<Set<String>> cum = new ArrayList<>();
		for (KichBan.Bo b : tap) {
			for (KichBan.Mau m : b.mau()) {
				ten.add(b.ma() + "/" + m.ma());
				cum.add(cumBa(m.chu()));
			}
		}
		for (int i = 0; i < cum.size(); i++) {
			for (int j = 0; j < i; j++) {
				Set<String> chung = new HashSet<>(cum.get(i));
				chung.retainAll(cum.get(j));
				double g = (double) chung.size() / Math.max(1, Math.min(cum.get(i).size(), cum.get(j).size()));
				if (g > 0.6) ra.add(ten.get(j) + " va " + ten.get(i) + " " + Math.round(g * 100) + "%");
			}
		}
		return ra;
	}

	private static Set<String> cumBa(String c) {
		List<String> tu = CHU.matcher(thuong(c)).results().map(x -> x.group()).toList();
		Set<String> ra = new HashSet<>();
		for (int i = 0; i + 2 < tu.size(); i++) ra.add(String.join(" ", tu.subList(i, i + 3)));
		return ra;
	}

	// ---------- chung.json ----------
	/** Đọc thẳng từ tệp, để bài thử không phụ thuộc lớp nào đang giữ bảng này. */
	private static Map<String, String> loai() throws Exception {
		try (Reader in = new InputStreamReader(TuKiemCoSuChu.class.getResourceAsStream("/cosu/chung.json"), StandardCharsets.UTF_8)) {
			JsonObject o = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("loai");
			Map<String, String> ra = new HashMap<>();
			if (o != null) o.entrySet().forEach(e -> ra.put(e.getKey(), e.getValue().getAsString()));
			return ra;
		}
	}

	private static void xetChung(KichBan.Chung ch) throws Exception {
		List<String> dau = ch.nuoc().stream().flatMap(n -> n.dau().stream()).toList();
		boolean nuoc = ch.nuoc().size() == 4 && ch.nuoc().stream().allMatch(n -> n.dau().size() == 3 && n.luat().size() == 2) && new HashSet<>(dau).size() == 12;
		kiem("chung: 4 nuoc x 3 dau khac nhau, moi nuoc 2 luat", nuoc, dau);
		List<String> vet = ch.vet().stream().flatMap(List::stream).toList();
		kiem("chung: 5 vet x 2 cach ta khac nhau", ch.vet().size() == 5 && ch.vet().stream().allMatch(v -> v.size() == 2) && new HashSet<>(vet).size() == 10, vet.size());
		List<String> ten = ch.ten().values().stream().flatMap(List::stream).toList();
		boolean ho = ch.ten().keySet().equals(Set.copyOf(CauHinh.ho)) && ch.ten().values().stream().allMatch(x -> x.size() == 12);
		kiem("chung: 7 ho x 12 ten, khong trung trong ca bang", ho && ten.size() == 84 && new HashSet<>(ten).size() == 84, ten.size());
		Map<String, String> loai = loai();
		boolean l = loai.keySet().equals(ch.ten().keySet()) && new HashSet<>(loai.values()).size() == 7 && loai.values().stream().allMatch(x -> x.length() <= 18 && x.equals(thuong(x)));
		kiem("chung: bang loai du 7 ho, chu thuong, toi da 18 ky tu", l, loai);

		List<String> loi = new ArrayList<>();
		for (KichBan.Nuoc n : ch.nuoc()) {
			sach(n.mo(), true, loi::add);
			if (n.mo().length() > 240) loi.add(n.ma() + " " + n.mo().length() + "/240");
			for (KichBan.Luat x : n.luat().values()) {
				sach(x.mo(), true, loi::add);
				if (x.mo().length() > 120) loi.add(x.ten() + " " + x.mo().length() + "/120");
			}
		}
		for (List<String> ds : List.of(dau, vet, ten, List.copyOf(loai.values()))) {
			for (String c : ds) {
				sach(c, false, loi::add);
				if (c.length() > 90) loi.add(c);
			}
		}
		khongLoi("chung: chu sach va khong qua dai", loi);
	}
}
